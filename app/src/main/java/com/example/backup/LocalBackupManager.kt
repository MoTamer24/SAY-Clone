package com.example.backup

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.AccountEntity
import com.example.data.AccountKind
import com.example.data.CaptureSource
import com.example.data.FinanceRepository
import com.example.data.TransactionCategory
import com.example.data.TransactionEntity
import com.example.data.TransactionType
import com.example.parser.AccountKindResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupResult(
    val success: Boolean,
    val message: String,
    val fileName: String? = null
)

object LocalBackupManager {

    private val fileStampFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)

    suspend fun exportJsonToDownloads(
        context: Context,
        repository: FinanceRepository
    ): BackupResult = withContext(Dispatchers.IO) {
        runCatching {
            val transactions = repository.getAllTransactionsSnapshot()
            val accounts = repository.getAllAccountsSnapshot()

            val root = JSONObject().apply {
                put("app", "Masary")
                put("version", 1)
                put("exportedAt", System.currentTimeMillis())

                put("accounts", JSONArray().apply {
                    accounts.forEach { acc ->
                        put(JSONObject().apply {
                            put("name", acc.name)
                            put("latestBalance", acc.latestBalance ?: JSONObject.NULL)
                            put("lastUpdated", acc.lastUpdated)
                            put("accountKind", acc.accountKind.name)
                        })
                    }
                })

                put("transactions", JSONArray().apply {
                    transactions.forEach { tx ->
                        put(JSONObject().apply {
                            put("amount", tx.amount)
                            put("type", tx.type.name)
                            put("accountName", tx.accountName)
                            put("merchant", tx.merchant)
                            put("category", tx.category.name)
                            put("remainingBalance", tx.remainingBalance ?: JSONObject.NULL)
                            put("timestamp", tx.timestamp)
                            put("source", tx.source.name)
                            put("rawMessage", tx.rawMessage ?: JSONObject.NULL)
                            put("dedupHash", tx.dedupHash ?: JSONObject.NULL)
                        })
                    }
                })
            }

            val fileName = "masary_backup_${fileStampFormat.format(Date())}.json"
            writeToDownloads(
                context = context,
                fileName = fileName,
                mimeType = "application/json",
                content = root.toString(2)
            )
            BackupResult(
                success = true,
                message = "Saved ${transactions.size} transactions to Downloads/$fileName",
                fileName = fileName
            )
        }.getOrElse { error ->
            BackupResult(
                success = false,
                message = error.localizedMessage ?: "Failed to export JSON backup"
            )
        }
    }

    suspend fun exportCsvToDownloads(
        context: Context,
        repository: FinanceRepository
    ): BackupResult = withContext(Dispatchers.IO) {
        runCatching {
            val transactions = repository.getAllTransactionsSnapshot()
            val sb = StringBuilder()
            sb.appendLine("timestamp,type,amount,accountName,merchant,category,remainingBalance,source")
            for (tx in transactions) {
                sb.append(tx.timestamp).append(',')
                sb.append(tx.type.name).append(',')
                sb.append(tx.amount).append(',')
                sb.append(escapeCsv(tx.accountName)).append(',')
                sb.append(escapeCsv(tx.merchant)).append(',')
                sb.append(tx.category.name).append(',')
                sb.append(tx.remainingBalance?.toString() ?: "").append(',')
                sb.append(tx.source.name).append('\n')
            }

            val fileName = "masary_export_${fileStampFormat.format(Date())}.csv"
            writeToDownloads(
                context = context,
                fileName = fileName,
                mimeType = "text/csv",
                content = sb.toString()
            )
            BackupResult(
                success = true,
                message = "Saved ${transactions.size} rows to Downloads/$fileName",
                fileName = fileName
            )
        }.getOrElse { error ->
            BackupResult(
                success = false,
                message = error.localizedMessage ?: "Failed to export CSV"
            )
        }
    }

    suspend fun importFromUri(
        context: Context,
        repository: FinanceRepository,
        uri: Uri
    ): BackupResult = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: return@withContext BackupResult(false, "Unable to read selected file.")

            val trimmed = text.trim()
            if (trimmed.isEmpty()) {
                return@withContext BackupResult(false, "Selected backup file is empty.")
            }

            if (trimmed.startsWith("{")) {
                importJsonString(trimmed, repository)
            } else {
                importCsvString(trimmed, repository)
            }
        }.getOrElse { error ->
            BackupResult(
                success = false,
                message = error.localizedMessage ?: "Invalid backup file format."
            )
        }
    }

    private suspend fun importJsonString(
        jsonString: String,
        repository: FinanceRepository
    ): BackupResult {
        val root = JSONObject(jsonString)
        val accountsList = mutableListOf<AccountEntity>()
        val txList = mutableListOf<TransactionEntity>()

        val accArray = root.optJSONArray("accounts")
        if (accArray != null) {
            for (i in 0 until accArray.length()) {
                val obj = accArray.getJSONObject(i)
                val name = obj.optString("name").trim()
                if (name.isEmpty()) continue
                val bal = if (obj.isNull("latestBalance")) null else obj.optDouble("latestBalance")
                val updated = obj.optLong("lastUpdated", System.currentTimeMillis())
                val kind = runCatching {
                    AccountKind.valueOf(obj.optString("accountKind"))
                }.getOrDefault(AccountKindResolver.resolve(name))
                accountsList.add(AccountEntity(name, bal, updated, kind))
            }
        }

        val txArray = root.optJSONArray("transactions") ?: JSONArray()
        for (i in 0 until txArray.length()) {
            val obj = txArray.getJSONObject(i)
            val amount = obj.optDouble("amount", -1.0)
            if (amount <= 0.0 || amount.isNaN()) continue
            val type = runCatching { TransactionType.valueOf(obj.optString("type")) }
                .getOrDefault(TransactionType.EXPENSE)
            val accountName = obj.optString("accountName", "Cash").ifBlank { "Cash" }
            val merchant = obj.optString("merchant", "Imported").ifBlank { "Imported" }
            val category = runCatching { TransactionCategory.valueOf(obj.optString("category")) }
                .getOrDefault(TransactionCategory.Other)
            val balance = if (obj.isNull("remainingBalance")) null else obj.optDouble("remainingBalance")
            val timestamp = obj.optLong("timestamp", System.currentTimeMillis())
            val source = runCatching { CaptureSource.valueOf(obj.optString("source")) }
                .getOrDefault(CaptureSource.MANUAL)
            val rawMessage = if (obj.isNull("rawMessage")) null else obj.optString("rawMessage")
            val hash = if (obj.isNull("dedupHash")) null else obj.optString("dedupHash")

            txList.add(
                TransactionEntity(
                    amount = amount,
                    type = type,
                    accountName = accountName,
                    merchant = merchant,
                    category = category,
                    remainingBalance = balance,
                    timestamp = timestamp,
                    rawMessage = rawMessage,
                    source = source,
                    dedupHash = hash
                )
            )
        }

        val restored = repository.restoreFromBackup(txList, accountsList)
        return BackupResult(
            success = true,
            message = "Restored $restored new transaction(s) from JSON backup."
        )
    }

    private suspend fun importCsvString(
        csvString: String,
        repository: FinanceRepository
    ): BackupResult {
        val lines = csvString.lines().filter { it.isNotBlank() }
        if (lines.size <= 1) {
            return BackupResult(false, "CSV contains no transaction rows.")
        }

        val txList = mutableListOf<TransactionEntity>()
        // Skip header row
        for (line in lines.drop(1)) {
            val cols = parseCsvLine(line)
            if (cols.size < 6) continue
            val timestamp = cols[0].toLongOrNull() ?: System.currentTimeMillis()
            val type = runCatching { TransactionType.valueOf(cols[1].trim()) }
                .getOrDefault(TransactionType.EXPENSE)
            val amount = cols[2].toDoubleOrNull() ?: continue
            if (amount <= 0.0) continue
            val accountName = cols[3].ifBlank { "Cash" }
            val merchant = cols[4].ifBlank { "Imported" }
            val category = runCatching { TransactionCategory.valueOf(cols[5].trim()) }
                .getOrDefault(TransactionCategory.Other)
            val remainingBalance = cols.getOrNull(6)?.toDoubleOrNull()
            val source = runCatching { CaptureSource.valueOf(cols.getOrNull(7)?.trim().orEmpty()) }
                .getOrDefault(CaptureSource.MANUAL)

            txList.add(
                TransactionEntity(
                    amount = amount,
                    type = type,
                    accountName = accountName,
                    merchant = merchant,
                    category = category,
                    remainingBalance = remainingBalance,
                    timestamp = timestamp,
                    source = source
                )
            )
        }

        val restored = repository.restoreFromBackup(txList, emptyList())
        return BackupResult(
            success = true,
            message = "Imported $restored new transaction(s) from CSV."
        )
    }

    private fun writeToDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        content: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Unable to create file in Downloads")
            resolver.openOutputStream(uri)?.use { stream ->
                stream.write(content.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open Downloads output stream")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } else {
            @Suppress("DEPRECATION")
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!downloadsDir.exists()) downloadsDir.mkdirs()
            val outFile = File(downloadsDir, fileName)
            outFile.writeText(content, Charsets.UTF_8)
        }
    }

    private fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                    current.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if (ch == ',' && !inQuotes) {
                result.add(current.toString())
                current.clear()
            } else {
                current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }
}
