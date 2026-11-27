package com.example.data

import androidx.room.withTransaction
import com.example.parser.AccountKindResolver
import com.example.parser.ParsedTransaction
import kotlinx.coroutines.flow.Flow
import java.security.MessageDigest

class FinanceRepository(
    private val database: MasaryDatabase,
    private val transactionDao: TransactionDao = database.transactionDao(),
    private val accountDao: AccountDao = database.accountDao()
) {
    val transactions: Flow<List<TransactionEntity>> = transactionDao.observeAll()
    val accounts: Flow<List<AccountEntity>> = accountDao.observeAll()

    /**
     * Persists an automatically captured transaction (SMS or Notification) with:
     * 1) Exact dedupHash check (prevents re-importing same SMS)
     * 2) 10-second deduplication window for identical amount & type (prevents SMS + Notification duplicates)
     */
    suspend fun saveCapturedTransaction(
        parsed: ParsedTransaction,
        timestamp: Long,
        source: CaptureSource,
        rawMessage: String,
        dedupHash: String? = null
    ): Boolean {
        return database.withTransaction {
            if (dedupHash != null && transactionDao.existsByDedupHash(dedupHash)) {
                return@withTransaction false
            }

            // 10-second deduplication check for identical amount & type
            val windowMs = 10_000L
            val duplicate = transactionDao.findRecentDuplicate(
                amount = parsed.amount,
                type = parsed.type,
                minTimestamp = timestamp - windowMs,
                maxTimestamp = timestamp + windowMs
            )
            if (duplicate != null) {
                // If existing duplicate lacked remainingBalance and the new one has it, enrich it!
                if (duplicate.remainingBalance == null && parsed.remainingBalance != null) {
                    transactionDao.update(duplicate.copy(remainingBalance = parsed.remainingBalance))
                    upsertAccountFromBalance(
                        accountName = duplicate.accountName,
                        kind = parsed.accountKind,
                        remainingBalance = parsed.remainingBalance,
                        timestamp = timestamp
                    )
                }
                return@withTransaction false
            }

            val entity = TransactionEntity(
                amount = parsed.amount,
                type = parsed.type,
                accountName = parsed.accountName,
                merchant = parsed.merchant,
                category = parsed.category,
                remainingBalance = parsed.remainingBalance,
                timestamp = timestamp,
                rawMessage = rawMessage,
                source = source,
                dedupHash = dedupHash
            )
            transactionDao.insert(entity)

            upsertAccountFromBalance(
                accountName = parsed.accountName,
                kind = parsed.accountKind,
                remainingBalance = parsed.remainingBalance,
                timestamp = timestamp
            )
            true
        }
    }

    suspend fun saveManualTransaction(
        existingId: Long? = null,
        amount: Double,
        type: TransactionType,
        accountName: String,
        merchant: String,
        category: TransactionCategory,
        remainingBalance: Double?,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val cleanAccount = accountName.trim().ifEmpty { "Cash" }
        val cleanMerchant = merchant.trim().ifEmpty {
            if (type == TransactionType.INCOME) "Cash Income" else "Cash Expense"
        }
        val kind = AccountKindResolver.resolve(cleanAccount)

        database.withTransaction {
            if (existingId != null && existingId > 0L) {
                val existing = transactionDao.getAllSnapshot().find { it.id == existingId }
                val updated = TransactionEntity(
                    id = existingId,
                    amount = amount,
                    type = type,
                    accountName = cleanAccount,
                    merchant = cleanMerchant,
                    category = category,
                    remainingBalance = remainingBalance,
                    timestamp = existing?.timestamp ?: timestamp,
                    rawMessage = existing?.rawMessage,
                    source = existing?.source ?: CaptureSource.MANUAL,
                    dedupHash = existing?.dedupHash
                )
                transactionDao.update(updated)
            } else {
                val existingAccount = accountDao.getByName(cleanAccount)
                val computedBalance = when {
                    remainingBalance != null -> remainingBalance
                    cleanAccount.equals("Cash", ignoreCase = true) -> {
                        val base = existingAccount?.latestBalance ?: 0.0
                        if (type == TransactionType.INCOME) base + amount else (base - amount)
                    }
                    else -> existingAccount?.latestBalance
                }

                val entity = TransactionEntity(
                    amount = amount,
                    type = type,
                    accountName = cleanAccount,
                    merchant = cleanMerchant,
                    category = category,
                    remainingBalance = computedBalance,
                    timestamp = timestamp,
                    source = CaptureSource.MANUAL
                )
                transactionDao.insert(entity)

                accountDao.upsert(
                    AccountEntity(
                        name = cleanAccount,
                        latestBalance = computedBalance,
                        lastUpdated = maxOf(existingAccount?.lastUpdated ?: 0L, timestamp),
                        accountKind = kind
                    )
                )
                return@withTransaction
            }

            if (remainingBalance != null) {
                upsertAccountFromBalance(
                    accountName = cleanAccount,
                    kind = kind,
                    remainingBalance = remainingBalance,
                    timestamp = timestamp
                )
            }
        }
    }

    suspend fun deleteTransaction(id: Long) {
        transactionDao.deleteById(id)
    }

    suspend fun getAllTransactionsSnapshot(): List<TransactionEntity> =
        transactionDao.getAllSnapshot()

    suspend fun getAllAccountsSnapshot(): List<AccountEntity> =
        accountDao.getAllSnapshot()

    suspend fun restoreFromBackup(
        importedTransactions: List<TransactionEntity>,
        importedAccounts: List<AccountEntity>
    ): Int {
        var addedCount = 0
        database.withTransaction {
            val existingHashes = transactionDao.getAllSnapshot().mapNotNull { it.dedupHash }.toMutableSet()
            for (tx in importedTransactions) {
                val hash = tx.dedupHash ?: computeDedupHash(
                    sender = tx.accountName,
                    timestamp = tx.timestamp,
                    body = "${tx.amount}:${tx.type.name}:${tx.merchant}"
                )
                if (existingHashes.add(hash)) {
                    transactionDao.insert(tx.copy(id = 0L, dedupHash = hash))
                    addedCount++
                }
            }
            for (acc in importedAccounts) {
                val current = accountDao.getByName(acc.name)
                if (current == null || acc.lastUpdated >= current.lastUpdated) {
                    accountDao.upsert(acc)
                }
            }
            // Ensure any accounts referenced in transactions exist
            for (tx in importedTransactions) {
                val current = accountDao.getByName(tx.accountName)
                if (current == null) {
                    accountDao.upsert(
                        AccountEntity(
                            name = tx.accountName,
                            latestBalance = tx.remainingBalance,
                            lastUpdated = tx.timestamp,
                            accountKind = AccountKindResolver.resolve(tx.accountName)
                        )
                    )
                }
            }
        }
        return addedCount
    }

    private suspend fun upsertAccountFromBalance(
        accountName: String,
        kind: AccountKind,
        remainingBalance: Double?,
        timestamp: Long
    ) {
        val existing = accountDao.getByName(accountName)
        if (existing == null) {
            accountDao.upsert(
                AccountEntity(
                    name = accountName,
                    latestBalance = remainingBalance,
                    lastUpdated = timestamp,
                    accountKind = kind
                )
            )
        } else {
            val shouldUpdateBalance = remainingBalance != null && timestamp >= existing.lastUpdated
            accountDao.upsert(
                existing.copy(
                    latestBalance = if (shouldUpdateBalance) remainingBalance else existing.latestBalance,
                    lastUpdated = maxOf(existing.lastUpdated, timestamp)
                )
            )
        }
    }

    companion object {
        fun computeDedupHash(sender: String, timestamp: Long, body: String): String {
            val raw = "${sender.trim().lowercase()}|$timestamp|${body.trim()}"
            val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
