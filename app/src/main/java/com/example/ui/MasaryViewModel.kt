package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MasaryApplication
import com.example.backup.LocalBackupManager
import com.example.capture.CapturePermissionsState
import com.example.capture.PastSmsImporter
import com.example.capture.PermissionUtils
import com.example.data.AccountEntity
import com.example.data.TransactionCategory
import com.example.data.TransactionEntity
import com.example.data.TransactionType
import com.example.parser.EgyptianBankParser
import com.example.parser.ParsedTransaction
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategorySpending(
    val category: TransactionCategory,
    val amount: Double,
    val percentage: Float
)

enum class ActivityFilterType { ALL, EXPENSE, INCOME }

data class MasaryUiState(
    val accounts: List<AccountEntity> = emptyList(),
    val allTransactions: List<TransactionEntity> = emptyList(),
    val filteredTransactions: List<TransactionEntity> = emptyList(),
    val totalNetBalance: Double = 0.0,
    val monthlyIncome: Double = 0.0,
    val monthlyExpense: Double = 0.0,
    val categoryBreakdown: List<CategorySpending> = emptyList(),
    val permissions: CapturePermissionsState = CapturePermissionsState(),
    val isImportingSms: Boolean = false,
    val isBackupBusy: Boolean = false,
    val selectedAccountFilter: String? = null,
    val searchQuery: String = "",
    val activityFilterType: ActivityFilterType = ActivityFilterType.ALL
)

sealed interface ParserTestResult {
    data object Idle : ParserTestResult
    data object DiscardedOtpOrNonFinance : ParserTestResult
    data class Matched(val parsed: ParsedTransaction) : ParserTestResult
}

class MasaryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as MasaryApplication).repository

    private val permissionsState = MutableStateFlow(PermissionUtils.readPermissionState(application))
    private val isImportingSms = MutableStateFlow(false)
    private val isBackupBusy = MutableStateFlow(false)
    private val selectedAccountFilter = MutableStateFlow<String?>(null)
    private val searchQuery = MutableStateFlow("")
    private val activityFilterType = MutableStateFlow(ActivityFilterType.ALL)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    private val _parserTestResult = MutableStateFlow<ParserTestResult>(ParserTestResult.Idle)
    val parserTestResult: StateFlow<ParserTestResult> = _parserTestResult.asStateFlow()

    private val filterParams = combine(
        selectedAccountFilter,
        searchQuery,
        activityFilterType,
        isImportingSms,
        isBackupBusy
    ) { account, query, typeFilter, importing, backingUp ->
        FilterAndBusy(account, query, typeFilter, importing, backingUp)
    }

    val uiState: StateFlow<MasaryUiState> = combine(
        repository.accounts,
        repository.transactions,
        permissionsState,
        filterParams
    ) { accounts, transactions, perms, params ->
        val monthStart = FormatUtils.startOfCurrentMonthMillis()
        val monthTx = transactions.filter { it.timestamp >= monthStart }
        val monthlyIncome = monthTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val monthlyExpense = monthTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }

        val totalNetBalance = accounts.sumOf { it.latestBalance ?: 0.0 }

        val breakdown = if (monthlyExpense > 0.0) {
            monthTx
                .filter { it.type == TransactionType.EXPENSE }
                .groupBy { it.category }
                .map { (cat, list) ->
                    val sum = list.sumOf { it.amount }
                    CategorySpending(
                        category = cat,
                        amount = sum,
                        percentage = (sum / monthlyExpense).toFloat().coerceIn(0f, 1f)
                    )
                }
                .sortedByDescending { it.amount }
        } else {
            emptyList()
        }

        val queryLower = params.query.trim().lowercase()
        val filtered = transactions.filter { tx ->
            val matchesAccount = params.account == null || tx.accountName.equals(params.account, ignoreCase = true)
            val matchesType = when (params.typeFilter) {
                ActivityFilterType.ALL -> true
                ActivityFilterType.EXPENSE -> tx.type == TransactionType.EXPENSE
                ActivityFilterType.INCOME -> tx.type == TransactionType.INCOME
            }
            val matchesQuery = queryLower.isEmpty() ||
                tx.merchant.lowercase().contains(queryLower) ||
                tx.accountName.lowercase().contains(queryLower) ||
                tx.category.displayName.lowercase().contains(queryLower) ||
                (tx.rawMessage?.lowercase()?.contains(queryLower) == true)
            matchesAccount && matchesType && matchesQuery
        }

        MasaryUiState(
            accounts = accounts,
            allTransactions = transactions,
            filteredTransactions = filtered,
            totalNetBalance = totalNetBalance,
            monthlyIncome = monthlyIncome,
            monthlyExpense = monthlyExpense,
            categoryBreakdown = breakdown,
            permissions = perms,
            isImportingSms = params.importing,
            isBackupBusy = params.backingUp,
            selectedAccountFilter = params.account,
            searchQuery = params.query,
            activityFilterType = params.typeFilter
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MasaryUiState(permissions = PermissionUtils.readPermissionState(application))
    )

    fun refreshPermissions() {
        permissionsState.value = PermissionUtils.readPermissionState(getApplication())
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setActivityFilterType(filter: ActivityFilterType) {
        activityFilterType.value = filter
    }

    fun toggleAccountFilter(accountName: String?) {
        selectedAccountFilter.value = if (selectedAccountFilter.value == accountName) null else accountName
    }

    fun importPastSms() {
        if (isImportingSms.value) return
        val perms = PermissionUtils.readPermissionState(getApplication())
        permissionsState.value = perms
        if (!perms.smsReadGranted) {
            _events.tryEmit("Please grant SMS permission first to scan your inbox.")
            return
        }

        viewModelScope.launch {
            isImportingSms.value = true
            try {
                val summary = PastSmsImporter.importInbox(getApplication(), repository)
                val msg = if (summary.importedCount > 0) {
                    "Imported ${summary.importedCount} transaction(s) across ${summary.accountsFound.size} account(s) (scanned ${summary.scannedMessages} SMS)."
                } else {
                    "Scanned ${summary.scannedMessages} SMS — no new bank transactions found (${summary.skippedDuplicates} duplicates skipped)."
                }
                _events.emit(msg)
            } catch (e: Exception) {
                _events.emit("SMS scan failed: ${e.localizedMessage ?: "Unknown error"}")
            } finally {
                isImportingSms.value = false
            }
        }
    }

    fun saveTransaction(
        existingId: Long?,
        amount: Double,
        type: TransactionType,
        accountName: String,
        merchant: String,
        category: TransactionCategory,
        remainingBalance: Double?
    ) {
        viewModelScope.launch {
            repository.saveManualTransaction(
                existingId = existingId,
                amount = amount,
                type = type,
                accountName = accountName,
                merchant = merchant,
                category = category,
                remainingBalance = remainingBalance
            )
            _events.emit(if (existingId != null) "Transaction updated." else "Transaction saved.")
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            repository.deleteTransaction(id)
            _events.emit("Transaction deleted.")
        }
    }

    fun exportJson() {
        if (isBackupBusy.value) return
        viewModelScope.launch {
            isBackupBusy.value = true
            val result = LocalBackupManager.exportJsonToDownloads(getApplication(), repository)
            isBackupBusy.value = false
            _events.emit(result.message)
        }
    }

    fun exportCsv() {
        if (isBackupBusy.value) return
        viewModelScope.launch {
            isBackupBusy.value = true
            val result = LocalBackupManager.exportCsvToDownloads(getApplication(), repository)
            isBackupBusy.value = false
            _events.emit(result.message)
        }
    }

    fun importBackup(uri: Uri) {
        if (isBackupBusy.value) return
        viewModelScope.launch {
            isBackupBusy.value = true
            val result = LocalBackupManager.importFromUri(getApplication(), repository, uri)
            isBackupBusy.value = false
            _events.emit(result.message)
        }
    }

    fun testOfflineParser(sender: String, message: String) {
        val parsed = EgyptianBankParser.parse(rawBody = message, senderOrPackage = sender)
        _parserTestResult.value = if (parsed != null) {
            ParserTestResult.Matched(parsed)
        } else {
            ParserTestResult.DiscardedOtpOrNonFinance
        }
    }

    private data class FilterAndBusy(
        val account: String?,
        val query: String,
        val typeFilter: ActivityFilterType,
        val importing: Boolean,
        val backingUp: Boolean
    )
}
