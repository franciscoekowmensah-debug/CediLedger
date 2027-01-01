package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.BudgetEntity
import com.example.data.local.CediLedgerDatabase
import com.example.data.local.ParserRuleEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.model.EntryKind
import com.example.data.model.FinancialProvider
import com.example.data.model.LedgerCategories
import com.example.data.model.MoneyFormatter
import com.example.data.model.RuleDirection
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.repository.CloudSyncSummary
import com.example.data.repository.LedgerRepository
import com.example.sms.BudgetAlertNotifier
import com.example.sms.InboxScanSummary
import com.example.sms.ParseOutcome
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

enum class ActivityFilter(val label: String) {
    ALL("All"),
    EXPENSES("Expenses"),
    INCOME("Income"),
    FEES("Fees & E-Levy"),
    TRANSFERS("Transfers"),
    REVIEW("Needs Review")
}

data class ProviderBalance(
    val provider: FinancialProvider,
    val balancePesewas: Long,
    val lastUpdatedMillis: Long
)

data class BudgetProgress(
    val budget: BudgetEntity,
    val spentPesewas: Long,
    val ratio: Float,
    val status: BudgetStatus
)

enum class BudgetStatus { ON_TRACK, NEAR_LIMIT, EXCEEDED }

data class MonthlyTrendPoint(
    val monthKey: String,
    val shortLabel: String,
    val incomePesewas: Long,
    val expensePesewas: Long,
    val feesPesewas: Long
)

data class CategorySpend(
    val category: String,
    val amountPesewas: Long
)

data class LedgerUiState(
    val selectedMonthKey: String = MoneyFormatter.currentMonthKey(),
    val transactions: List<TransactionEntity> = emptyList(),
    val budgets: List<BudgetProgress> = emptyList(),
    val rules: List<ParserRuleEntity> = emptyList(),
    val settings: UserSettingsEntity? = null,
    val monthIncomePesewas: Long = 0L,
    val monthExpensePesewas: Long = 0L,
    val monthFeesPesewas: Long = 0L,
    val monthELevyPesewas: Long = 0L,
    val monthNetPesewas: Long = 0L,
    val needsReviewCount: Int = 0,
    val pendingSyncCount: Int = 0,
    val providerBalances: List<ProviderBalance> = emptyList(),
    val feeBreakdownByProvider: List<Pair<FinancialProvider, Long>> = emptyList(),
    val categorySpends: List<CategorySpend> = emptyList(),
    val sixMonthTrend: List<MonthlyTrendPoint> = emptyList(),
    val budgetAlerts: List<BudgetProgress> = emptyList(),
    val isSyncing: Boolean = false,
    val isScanning: Boolean = false,
    val lastParseOutcome: ParseOutcome? = null
)

class LedgerViewModel(
    private val appContext: Context,
    private val repository: LedgerRepository,
    val currentUserId: String
) : ViewModel() {

    private val _selectedMonthKey = MutableStateFlow(MoneyFormatter.currentMonthKey())
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    private val _isScanning = MutableStateFlow(false)
    private val _lastParseOutcome = MutableStateFlow<ParseOutcome?>(null)

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _exportEvents = MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 4)
    val exportEvents: SharedFlow<Pair<String, String>> = _exportEvents.asSharedFlow()

    // Track already-notified budget alert IDs in session to avoid spam
    private val notifiedAlertKeys = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            repository.ensureSeededForUser(currentUserId)
            // Attempt quiet initial cloud sync pull/push when signed in
            syncCloud(silent = true)
        }
    }

    val uiState: StateFlow<LedgerUiState> = combine(
        _selectedMonthKey,
        repository.observeTransactions(currentUserId),
        repository.observeRules(currentUserId),
        repository.observeSettings(currentUserId),
        repository.observePendingSyncCount(currentUserId),
    ) { monthKey, allTxs, rules, settings, pendingCount ->
        BaseData(monthKey, allTxs, rules, settings, pendingCount)
    }.combine(
        repository.observeBudgetsForMonth(currentUserId, MoneyFormatter.currentMonthKey())
    ) { base, currentMonthBudgets ->
        base to currentMonthBudgets
    }.combine(
        combine(_isSyncing, _isScanning, _lastParseOutcome) { s1, s2, p -> Triple(s1, s2, p) }
    ) { (base, currentMonthBudgets), (syncing, scanning, lastParse) ->
        computeUiState(base, currentMonthBudgets, syncing, scanning, lastParse)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = LedgerUiState()
    )

    private data class BaseData(
        val monthKey: String,
        val allTxs: List<TransactionEntity>,
        val rules: List<ParserRuleEntity>,
        val settings: UserSettingsEntity?,
        val pendingCount: Int
    )

    private fun computeUiState(
        base: BaseData,
        budgetsRaw: List<BudgetEntity>,
        syncing: Boolean,
        scanning: Boolean,
        lastParse: ParseOutcome?
    ): LedgerUiState {
        val monthKey = base.monthKey
        val allTxs = base.allTxs

        val monthConfirmed = allTxs.filter {
            MoneyFormatter.currentMonthKey(it.occurredAtMillis) == monthKey &&
                it.status == TransactionStatus.CONFIRMED
        }

        val income = monthConfirmed
            .filter { it.entryKind == EntryKind.PRINCIPAL && it.type == TransactionType.CREDIT }
            .sumOf { it.amountPesewas }

        val principalExpenses = monthConfirmed
            .filter { it.entryKind == EntryKind.PRINCIPAL && it.type == TransactionType.DEBIT }
            .sumOf { it.amountPesewas }

        val fees = monthConfirmed
            .filter { it.entryKind == EntryKind.FEE }
            .sumOf { it.amountPesewas }

        val eLevy = monthConfirmed
            .filter { it.entryKind == EntryKind.E_LEVY }
            .sumOf { it.amountPesewas }

        val totalOutflow = principalExpenses + fees + eLevy
        val netFlow = income - totalOutflow

        val needsReviewCount = allTxs.count { it.status == TransactionStatus.NEEDS_REVIEW }

        // Latest known balance per provider
        val providerBalances = allTxs
            .filter { it.balanceAfterPesewas != null }
            .groupBy { it.provider }
            .mapNotNull { (provider, list) ->
                val latest = list.maxByOrNull { it.occurredAtMillis } ?: return@mapNotNull null
                ProviderBalance(
                    provider = provider,
                    balancePesewas = latest.balanceAfterPesewas ?: return@mapNotNull null,
                    lastUpdatedMillis = latest.occurredAtMillis
                )
            }
            .sortedByDescending { it.lastUpdatedMillis }

        // Fee & E-Levy breakdown by provider (current month)
        val feeBreakdown = monthConfirmed
            .filter { it.entryKind == EntryKind.FEE || it.entryKind == EntryKind.E_LEVY }
            .groupBy { it.provider }
            .map { (provider, list) -> provider to list.sumOf { it.amountPesewas } }
            .sortedByDescending { it.second }

        // Spending by category (current month, excluding transfers)
        val categorySpendMap = mutableMapOf<String, Long>()
        for (tx in monthConfirmed) {
            if (tx.type == TransactionType.DEBIT) {
                val key = if (tx.entryKind != EntryKind.PRINCIPAL) LedgerCategories.FEES_AND_ELEVY else tx.category
                categorySpendMap[key] = (categorySpendMap[key] ?: 0L) + tx.amountPesewas
            }
        }
        val categorySpends = categorySpendMap.entries
            .map { CategorySpend(it.key, it.value) }
            .sortedByDescending { it.amountPesewas }

        // Budget progress
        val budgetProgress = budgetsRaw.map { budget ->
            val spent = if (budget.category == LedgerCategories.OVERALL) {
                totalOutflow
            } else {
                categorySpendMap[budget.category] ?: 0L
            }
            val ratio = if (budget.limitPesewas > 0) spent.toFloat() / budget.limitPesewas.toFloat() else 0f
            val status = when {
                ratio >= 1f -> BudgetStatus.EXCEEDED
                ratio * 100f >= budget.alertThresholdPercent -> BudgetStatus.NEAR_LIMIT
                else -> BudgetStatus.ON_TRACK
            }
            BudgetProgress(budget, spent, ratio, status)
        }

        val alerts = budgetProgress.filter { it.status != BudgetStatus.ON_TRACK }

        // Fire one-time local notification for newly crossed thresholds
        for (alert in alerts) {
            val key = "${alert.budget.id}:${alert.status.name}"
            if (notifiedAlertKeys.add(key)) {
                val label = if (alert.budget.category == LedgerCategories.OVERALL) "Overall Monthly Budget" else alert.budget.category
                val pct = (alert.ratio * 100).toInt()
                val title = if (alert.status == BudgetStatus.EXCEEDED) "Budget Exceeded: $label" else "Budget Alert: $label"
                val msg = "You've spent ${MoneyFormatter.formatGhs(alert.spentPesewas)} of ${MoneyFormatter.formatGhs(alert.budget.limitPesewas)} ($pct%)."
                BudgetAlertNotifier.postAlert(appContext, alert.budget.id.hashCode(), title, msg)
            }
        }

        // 6-month trend
        val cal = Calendar.getInstance()
        val trendKeys = (5 downTo 0).map { offset ->
            val c = cal.clone() as Calendar
            c.add(Calendar.MONTH, -offset)
            MoneyFormatter.currentMonthKey(c.timeInMillis)
        }
        val sixMonthTrend = trendKeys.map { mk ->
            val list = allTxs.filter {
                MoneyFormatter.currentMonthKey(it.occurredAtMillis) == mk &&
                    it.status == TransactionStatus.CONFIRMED
            }
            val inc = list.filter { it.entryKind == EntryKind.PRINCIPAL && it.type == TransactionType.CREDIT }
                .sumOf { it.amountPesewas }
            val exp = list.filter { it.entryKind == EntryKind.PRINCIPAL && it.type == TransactionType.DEBIT }
                .sumOf { it.amountPesewas }
            val fee = list.filter { it.entryKind != EntryKind.PRINCIPAL }
                .sumOf { it.amountPesewas }
            MonthlyTrendPoint(
                monthKey = mk,
                shortLabel = MoneyFormatter.formatShortMonth(mk),
                incomePesewas = inc,
                expensePesewas = exp,
                feesPesewas = fee
            )
        }

        return LedgerUiState(
            selectedMonthKey = monthKey,
            transactions = allTxs,
            budgets = budgetProgress,
            rules = base.rules,
            settings = base.settings,
            monthIncomePesewas = income,
            monthExpensePesewas = principalExpenses,
            monthFeesPesewas = fees,
            monthELevyPesewas = eLevy,
            monthNetPesewas = netFlow,
            needsReviewCount = needsReviewCount,
            pendingSyncCount = base.pendingCount,
            providerBalances = providerBalances,
            feeBreakdownByProvider = feeBreakdown,
            categorySpends = categorySpends,
            sixMonthTrend = sixMonthTrend,
            budgetAlerts = alerts,
            isSyncing = syncing,
            isScanning = scanning,
            lastParseOutcome = lastParse
        )
    }

    fun selectPreviousMonth() {
        shiftMonth(-1)
    }

    fun selectNextMonth() {
        shiftMonth(1)
    }

    private fun shiftMonth(delta: Int) {
        val parts = _selectedMonthKey.value.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return
        val month = parts.getOrNull(1)?.toIntOrNull() ?: return
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        _selectedMonthKey.value = MoneyFormatter.currentMonthKey(cal.timeInMillis)
    }

    fun saveManualTransaction(
        type: TransactionType,
        provider: FinancialProvider,
        amountPesewas: Long,
        feePesewas: Long,
        eLevyPesewas: Long,
        counterparty: String,
        category: String,
        reference: String?,
        note: String?,
        occurredAtMillis: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            val res = repository.saveManualTransaction(
                userId = currentUserId,
                type = type,
                provider = provider,
                amountPesewas = amountPesewas,
                feePesewas = feePesewas,
                eLevyPesewas = eLevyPesewas,
                counterparty = counterparty,
                category = category,
                reference = reference,
                note = note,
                occurredAtMillis = occurredAtMillis
            )
            res.onSuccess { count ->
                val suffix = if (count > 1) " (+ ${count - 1} linked fee/E-Levy ${if (count - 1 == 1) "entry" else "entries"})" else ""
                _snackbarEvents.emit("Saved transaction$suffix")
                syncCloud(silent = true)
            }.onFailure { err ->
                _snackbarEvents.emit("Could not save: ${err.localizedMessage}")
            }
        }
    }

    fun updateTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repository.updateTransaction(tx)
            _snackbarEvents.emit("Transaction updated")
            syncCloud(silent = true)
        }
    }

    fun deleteTransaction(txId: String) {
        viewModelScope.launch {
            repository.deleteTransaction(currentUserId, txId)
            _snackbarEvents.emit("Deleted transaction & linked charges")
            syncCloud(silent = true)
        }
    }

    fun deleteTransactions(txIds: Collection<String>) {
        if (txIds.isEmpty()) return
        viewModelScope.launch {
            val count = txIds.size
            repository.deleteTransactions(currentUserId, txIds)
            _snackbarEvents.emit("Deleted $count ${if (count == 1) "entry" else "entries"} & linked charges")
            syncCloud(silent = true)
        }
    }

    fun testSmsInput(sender: String, body: String) {
        viewModelScope.launch {
            if (sender.isBlank() || body.isBlank()) {
                _snackbarEvents.emit("Enter both sender ID and SMS text to test.")
                return@launch
            }
            _lastParseOutcome.value = repository.testSms(currentUserId, sender, body)
        }
    }

    fun clearParsePreview() {
        _lastParseOutcome.value = null
    }

    fun saveLastParsedOutcome() {
        val outcome = _lastParseOutcome.value ?: return
        viewModelScope.launch {
            repository.saveParsedOutcome(outcome)
                .onSuccess { count ->
                    _snackbarEvents.emit(
                        when (outcome) {
                            is ParseOutcome.Matched -> "Saved $count ${if (count == 1) "entry" else "entries"} to ledger"
                            is ParseOutcome.NeedsReview -> "Saved to Needs Review queue"
                            else -> "Saved"
                        }
                    )
                    _lastParseOutcome.value = null
                    syncCloud(silent = true)
                }
                .onFailure { err ->
                    _snackbarEvents.emit(err.localizedMessage ?: "Cannot save this message")
                }
        }
    }

    fun scanInbox(lookbackDays: Int?) {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            val summary: InboxScanSummary = repository.scanDeviceInbox(currentUserId, lookbackDays)
            _isScanning.value = false
            val msg = if (summary.errorMessage != null) {
                summary.errorMessage
            } else {
                buildString {
                    append("Scanned ${summary.scannedCount} SMS · Imported ${summary.importedCount}")
                    if (summary.feesSplitCount > 0) append(" (${summary.feesSplitCount} fees/E-Levy split)")
                    if (summary.flaggedReviewCount > 0) append(" · ${summary.flaggedReviewCount} review")
                    if (summary.blockedOtpCount > 0) append(" · ${summary.blockedOtpCount} OTPs blocked")
                    if (summary.ignoredPromoCount > 0) append(" · ${summary.ignoredPromoCount} ignored")
                    if (summary.skippedDuplicateCount > 0) append(" · ${summary.skippedDuplicateCount} dupes skipped")
                }
            }
            _snackbarEvents.emit(msg)
            if (summary.importedCount > 0 || summary.flaggedReviewCount > 0) {
                syncCloud(silent = true)
            }
        }
    }

    fun saveBudget(category: String, limitPesewas: Long, alertThresholdPercent: Int) {
        viewModelScope.launch {
            repository.upsertBudget(
                userId = currentUserId,
                category = category,
                monthKey = MoneyFormatter.currentMonthKey(),
                limitPesewas = limitPesewas,
                alertThresholdPercent = alertThresholdPercent
            )
            _snackbarEvents.emit("Budget saved for ${if (category == LedgerCategories.OVERALL) "Overall" else category}")
            syncCloud(silent = true)
        }
    }

    fun deleteBudget(budgetId: String) {
        viewModelScope.launch {
            repository.deleteBudget(currentUserId, budgetId)
            _snackbarEvents.emit("Budget removed")
        }
    }

    fun saveRule(
        id: String?,
        provider: FinancialProvider,
        senderAliases: List<String>,
        patternName: String,
        regexPattern: String,
        direction: RuleDirection,
        sampleSms: String?,
        enabled: Boolean,
        builtIn: Boolean,
        priority: Int,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.upsertRule(
                userId = currentUserId,
                id = id,
                provider = provider,
                senderAliases = senderAliases,
                patternName = patternName,
                regexPattern = regexPattern,
                direction = direction,
                sampleSms = sampleSms,
                enabled = enabled,
                builtIn = builtIn,
                priority = priority
            )
            if (res.isSuccess) {
                _snackbarEvents.emit("Parser rule saved")
                syncCloud(silent = true)
            }
            onResult(res)
        }
    }

    fun toggleRule(rule: ParserRuleEntity, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleRule(rule, enabled)
            syncCloud(silent = true)
        }
    }

    fun deleteRule(ruleId: String) {
        viewModelScope.launch {
            repository.deleteRule(currentUserId, ruleId)
            _snackbarEvents.emit("Rule deleted")
        }
    }

    fun resetDefaultRules() {
        viewModelScope.launch {
            repository.resetDefaultRules(currentUserId)
            _snackbarEvents.emit("Restored built-in Ghana sender rules")
            syncCloud(silent = true)
        }
    }

    fun saveSettings(
        ownPhoneNumbers: List<String>,
        ownAccountSuffixes: List<String>,
        ownNameAliases: List<String>,
        otpKeywords: List<String>
    ) {
        viewModelScope.launch {
            repository.saveSettings(
                userId = currentUserId,
                ownPhoneNumbers = ownPhoneNumbers,
                ownAccountSuffixes = ownAccountSuffixes,
                ownNameAliases = ownNameAliases,
                otpKeywords = otpKeywords
            )
            _snackbarEvents.emit("Safety & self-transfer rules updated")
            syncCloud(silent = true)
        }
    }

    fun syncCloud(silent: Boolean = false) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            val summary: CloudSyncSummary = repository.syncWithCloud(currentUserId)
            _isSyncing.value = false
            if (!silent) {
                val msg = if (summary.failedCount > 0) {
                    "Sync partial: ${summary.errorMessage ?: "${summary.failedCount} item(s) pending"}"
                } else {
                    "Cloud backup synced · ${summary.pushedCount} up, ${summary.pulledCount} down"
                }
                _snackbarEvents.emit(msg)
            }
        }
    }

    fun exportCsv() {
        viewModelScope.launch {
            val csv = repository.exportCsv(currentUserId)
            _exportEvents.emit("CediLedger_Transactions.csv" to csv)
        }
    }

    fun exportJson() {
        viewModelScope.launch {
            val json = repository.exportJson(currentUserId)
            _exportEvents.emit("CediLedger_Backup.json" to json)
        }
    }

    companion object {
        fun provideFactory(
            application: Application,
            currentUserId: String
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val db = CediLedgerDatabase.getInstance(application)
                val cloudSync = FirestoreSyncRepository(application)
                val repo = LedgerRepository(application, db, cloudSync)
                return LedgerViewModel(application, repo, currentUserId) as T
            }
        }
    }
}
