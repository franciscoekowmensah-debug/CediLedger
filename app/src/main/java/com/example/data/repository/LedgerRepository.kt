package com.example.data.repository

import android.content.Context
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
import com.example.data.model.SyncState
import com.example.data.model.TransactionSource
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.remote.FirestoreSyncRepository
import com.example.sms.DefaultGhanaRules
import com.example.sms.InboxScanSummary
import com.example.sms.ParseOutcome
import com.example.sms.SmsInboxScanner
import com.example.sms.SmsParsingEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

data class CloudSyncSummary(
    val pushedCount: Int,
    val pulledCount: Int,
    val failedCount: Int,
    val errorMessage: String? = null
)

class LedgerRepository(
    private val context: Context,
    private val db: CediLedgerDatabase,
    private val cloudSync: FirestoreSyncRepository
) {
    private val txDao = db.transactionDao()
    private val budgetDao = db.budgetDao()
    private val ruleDao = db.parserRuleDao()
    private val settingsDao = db.userSettingsDao()

    fun observeTransactions(userId: String): Flow<List<TransactionEntity>> =
        txDao.observeTransactions(userId)

    fun observeBudgetsForMonth(userId: String, monthKey: String): Flow<List<BudgetEntity>> =
        budgetDao.observeBudgetsForMonth(userId, monthKey)

    fun observeRules(userId: String): Flow<List<ParserRuleEntity>> =
        ruleDao.observeRules(userId)

    fun observeSettings(userId: String): Flow<UserSettingsEntity?> =
        settingsDao.observeSettings(userId)

    fun observePendingSyncCount(userId: String): Flow<Int> =
        txDao.observePendingCount(userId)

    suspend fun ensureSeededForUser(userId: String) = withContext(Dispatchers.IO) {
        // Adopt any SMS caught by BroadcastReceiver before sign-in completed
        txDao.claimLocalTransactions(userId)

        val defaults = DefaultGhanaRules.buildDefaultRules(userId)
        val existingById = ruleDao.getAllRules(userId).associateBy { it.id }
        val toUpsert = mutableListOf<ParserRuleEntity>()
        for (defaultRule in defaults) {
            val existing = existingById[defaultRule.id]
            if (existing == null) {
                toUpsert.add(defaultRule)
            } else if (
                existing.builtIn &&
                DefaultGhanaRules.legacyRegexByRuleId[defaultRule.id]?.contains(existing.regexPattern) == true
            ) {
                toUpsert.add(
                    defaultRule.copy(
                        enabled = existing.enabled,
                        priority = existing.priority,
                        updatedAtMillis = System.currentTimeMillis(),
                        syncState = SyncState.PENDING
                    )
                )
            }
        }
        if (toUpsert.isNotEmpty()) {
            ruleDao.upsertAll(toUpsert)
        }
        if (settingsDao.getSettings(userId) == null) {
            settingsDao.upsert(
                UserSettingsEntity(
                    userId = userId,
                    ownPhoneNumbersPipe = "",
                    ownAccountSuffixesPipe = "",
                    ownNameAliasesPipe = "",
                    otpKeywordsPipe = LedgerCategories.defaultOtpKeywords.joinToString("|"),
                    updatedAtMillis = System.currentTimeMillis(),
                    syncState = SyncState.PENDING
                )
            )
        }
    }

    suspend fun saveManualTransaction(
        userId: String,
        type: TransactionType,
        provider: FinancialProvider,
        amountPesewas: Long,
        feePesewas: Long,
        eLevyPesewas: Long,
        counterparty: String,
        category: String,
        reference: String?,
        note: String?,
        occurredAtMillis: Long
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            val parentId = UUID.randomUUID().toString()
            val entries = mutableListOf<TransactionEntity>()

            entries.add(
                TransactionEntity(
                    id = parentId,
                    userId = userId,
                    parentTransactionId = null,
                    entryKind = EntryKind.PRINCIPAL,
                    type = type,
                    status = TransactionStatus.CONFIRMED,
                    source = TransactionSource.MANUAL,
                    provider = provider,
                    amountPesewas = amountPesewas,
                    currency = "GHS",
                    counterparty = counterparty.ifBlank { provider.displayName }.take(150),
                    category = if (type == TransactionType.TRANSFER) LedgerCategories.TRANSFERS else category.ifBlank { "Other" },
                    reference = reference?.trim()?.takeIf { it.isNotEmpty() }?.take(150),
                    note = note?.trim()?.takeIf { it.isNotEmpty() }?.take(480),
                    occurredAtMillis = occurredAtMillis,
                    updatedAtMillis = now,
                    syncState = SyncState.PENDING,
                    deletedFlag = false
                )
            )

            if (feePesewas > 0L) {
                entries.add(
                    TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        userId = userId,
                        parentTransactionId = parentId,
                        entryKind = EntryKind.FEE,
                        type = TransactionType.DEBIT,
                        status = TransactionStatus.CONFIRMED,
                        source = TransactionSource.MANUAL,
                        provider = provider,
                        amountPesewas = feePesewas,
                        currency = "GHS",
                        counterparty = "${provider.shortCode} Service Fee",
                        category = LedgerCategories.FEES_AND_ELEVY,
                        note = "Linked to ${counterparty.ifBlank { provider.displayName }}",
                        occurredAtMillis = occurredAtMillis,
                        updatedAtMillis = now,
                        syncState = SyncState.PENDING,
                        deletedFlag = false
                    )
                )
            }

            if (eLevyPesewas > 0L) {
                entries.add(
                    TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        userId = userId,
                        parentTransactionId = parentId,
                        entryKind = EntryKind.E_LEVY,
                        type = TransactionType.DEBIT,
                        status = TransactionStatus.CONFIRMED,
                        source = TransactionSource.MANUAL,
                        provider = provider,
                        amountPesewas = eLevyPesewas,
                        currency = "GHS",
                        counterparty = "E-Levy / Tax Charge",
                        category = LedgerCategories.FEES_AND_ELEVY,
                        note = "Linked to ${counterparty.ifBlank { provider.displayName }}",
                        occurredAtMillis = occurredAtMillis,
                        updatedAtMillis = now,
                        syncState = SyncState.PENDING,
                        deletedFlag = false
                    )
                )
            }

            txDao.upsertAll(entries)
            Result.success(entries.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateTransaction(updated: TransactionEntity) = withContext(Dispatchers.IO) {
        txDao.upsert(
            updated.copy(
                updatedAtMillis = System.currentTimeMillis(),
                syncState = SyncState.PENDING
            )
        )
    }

    suspend fun deleteTransaction(userId: String, txId: String) = withContext(Dispatchers.IO) {
        txDao.softDeleteWithChildren(userId, txId, System.currentTimeMillis())
    }

    suspend fun deleteTransactions(userId: String, txIds: Collection<String>) = withContext(Dispatchers.IO) {
        if (txIds.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        // Chunk to stay safely below SQLite's 999 bind parameter limit (ids appear twice in query)
        txIds.toList().chunked(400).forEach { chunk ->
            txDao.softDeleteBatchWithChildren(userId, chunk, now)
        }
    }

    suspend fun testSms(
        userId: String,
        sender: String,
        body: String
    ): ParseOutcome = withContext(Dispatchers.IO) {
        val rules = ruleDao.getAllRules(userId)
        val settings = settingsDao.getSettings(userId)
        SmsParsingEngine.parseSms(
            userId = userId,
            sender = sender,
            body = body,
            occurredAtMillis = System.currentTimeMillis(),
            source = TransactionSource.SMS_PASTED,
            rules = rules,
            settings = settings
        )
    }

    suspend fun saveParsedOutcome(outcome: ParseOutcome): Result<Int> = withContext(Dispatchers.IO) {
        when (outcome) {
            is ParseOutcome.Matched -> {
                txDao.upsertAll(outcome.allEntries)
                Result.success(outcome.allEntries.size)
            }
            is ParseOutcome.NeedsReview -> {
                txDao.upsert(outcome.draft)
                Result.success(1)
            }
            is ParseOutcome.BlockedOtp -> Result.failure(
                IllegalStateException("Blocked OTP/authentication SMS cannot be saved.")
            )
            is ParseOutcome.IgnoredByRule -> Result.failure(
                IllegalStateException("Message matched an IGNORE rule and was skipped.")
            )
            is ParseOutcome.IgnoredNonFinancial -> Result.failure(
                IllegalStateException("Non-financial sender was ignored.")
            )
        }
    }

    suspend fun scanDeviceInbox(userId: String, lookbackDays: Int?): InboxScanSummary =
        SmsInboxScanner.scanInbox(context, userId, lookbackDays)

    suspend fun upsertBudget(
        userId: String,
        category: String,
        monthKey: String,
        limitPesewas: Long,
        alertThresholdPercent: Int
    ) = withContext(Dispatchers.IO) {
        val safeCat = category.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        val id = "budget-$safeCat-$monthKey"
        budgetDao.upsert(
            BudgetEntity(
                id = id,
                userId = userId,
                category = category,
                monthKey = monthKey,
                limitPesewas = limitPesewas,
                alertThresholdPercent = alertThresholdPercent.coerceIn(10, 100),
                updatedAtMillis = System.currentTimeMillis(),
                syncState = SyncState.PENDING
            )
        )
    }

    suspend fun deleteBudget(userId: String, budgetId: String) = withContext(Dispatchers.IO) {
        budgetDao.deleteById(userId, budgetId)
        cloudSync.deleteRemoteBudget(userId, budgetId)
    }

    suspend fun upsertRule(
        userId: String,
        id: String?,
        provider: FinancialProvider,
        senderAliases: List<String>,
        patternName: String,
        regexPattern: String,
        direction: RuleDirection,
        sampleSms: String?,
        enabled: Boolean,
        builtIn: Boolean,
        priority: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val validation = SmsParsingEngine.validateRegex(regexPattern)
        if (validation.isFailure) return@withContext validation
        val ruleId = id?.takeIf { it.isNotBlank() } ?: "rule-custom-${UUID.randomUUID()}"
        ruleDao.upsert(
            ParserRuleEntity(
                id = ruleId,
                userId = userId,
                provider = provider,
                senderAliasesPipe = senderAliases.joinToString("|"),
                patternName = patternName.trim().ifBlank { "${provider.shortCode} Rule" }.take(100),
                regexPattern = regexPattern.trim(),
                direction = direction,
                sampleSms = sampleSms?.trim()?.takeIf { it.isNotEmpty() },
                enabled = enabled,
                builtIn = builtIn,
                priority = priority.coerceIn(0, 1000),
                updatedAtMillis = System.currentTimeMillis(),
                syncState = SyncState.PENDING
            )
        )
        Result.success(Unit)
    }

    suspend fun toggleRule(rule: ParserRuleEntity, enabled: Boolean) = withContext(Dispatchers.IO) {
        ruleDao.upsert(
            rule.copy(
                enabled = enabled,
                updatedAtMillis = System.currentTimeMillis(),
                syncState = SyncState.PENDING
            )
        )
    }

    suspend fun deleteRule(userId: String, ruleId: String) = withContext(Dispatchers.IO) {
        ruleDao.deleteById(userId, ruleId)
    }

    suspend fun resetDefaultRules(userId: String) = withContext(Dispatchers.IO) {
        ruleDao.upsertAll(DefaultGhanaRules.buildDefaultRules(userId))
    }

    suspend fun saveSettings(
        userId: String,
        ownPhoneNumbers: List<String>,
        ownAccountSuffixes: List<String>,
        ownNameAliases: List<String>,
        otpKeywords: List<String>
    ) = withContext(Dispatchers.IO) {
        val current = settingsDao.getSettings(userId)
        settingsDao.upsert(
            UserSettingsEntity(
                userId = userId,
                ownPhoneNumbersPipe = ownPhoneNumbers.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("|"),
                ownAccountSuffixesPipe = ownAccountSuffixes.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("|"),
                ownNameAliasesPipe = ownNameAliases.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("|"),
                otpKeywordsPipe = otpKeywords.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("|"),
                lastInboxScanMillis = current?.lastInboxScanMillis ?: 0L,
                lastCloudSyncMillis = current?.lastCloudSyncMillis ?: 0L,
                updatedAtMillis = System.currentTimeMillis(),
                syncState = SyncState.PENDING
            )
        )
    }

    suspend fun syncWithCloud(userId: String): CloudSyncSummary = withContext(Dispatchers.IO) {
        var pushed = 0
        var pulled = 0
        var failed = 0
        var lastError: String? = null

        // 1. Push pending local transactions
        for (tx in txDao.getPendingSync(userId)) {
            val res = cloudSync.pushTransaction(userId, tx)
            if (res.isSuccess) {
                txDao.markSynced(tx.id)
                pushed++
            } else {
                failed++
                lastError = res.exceptionOrNull()?.localizedMessage
            }
        }

        // 2. Push pending budgets
        for (budget in budgetDao.getPendingSync(userId)) {
            val res = cloudSync.pushBudget(userId, budget)
            if (res.isSuccess) {
                budgetDao.markSynced(budget.id)
                pushed++
            } else {
                failed++
                lastError = res.exceptionOrNull()?.localizedMessage
            }
        }

        // 3. Push pending rules
        for (rule in ruleDao.getPendingSync(userId)) {
            val res = cloudSync.pushRule(userId, rule)
            if (res.isSuccess) {
                ruleDao.markSynced(rule.id)
                pushed++
            } else {
                failed++
                lastError = res.exceptionOrNull()?.localizedMessage
            }
        }

        // 4. Push pending settings
        val localSettings = settingsDao.getSettings(userId)
        if (localSettings != null && localSettings.syncState == SyncState.PENDING) {
            val res = cloudSync.pushSettings(userId, localSettings)
            if (res.isSuccess) {
                settingsDao.markSynced(userId)
                pushed++
            } else {
                failed++
                lastError = res.exceptionOrNull()?.localizedMessage
            }
        }

        // 5. Pull remote state & merge using last-write-wins updatedAtMillis
        val pullResult = cloudSync.pullAll(userId)
        if (pullResult.isSuccess) {
            val remote = pullResult.getOrThrow()
            for (rTx in remote.transactions) {
                val local = txDao.getById(rTx.id)
                if (local == null || rTx.updatedAtMillis > local.updatedAtMillis) {
                    txDao.upsert(rTx)
                    pulled++
                }
            }
            for (rBudget in remote.budgets) {
                val local = budgetDao.getById(rBudget.id)
                if (local == null || rBudget.updatedAtMillis > local.updatedAtMillis) {
                    budgetDao.upsert(rBudget)
                    pulled++
                }
            }
            for (rRule in remote.rules) {
                val local = ruleDao.getById(rRule.id)
                if (local == null || rRule.updatedAtMillis > local.updatedAtMillis) {
                    ruleDao.upsert(rRule)
                    pulled++
                }
            }
            remote.settings?.let { rSettings ->
                val cur = settingsDao.getSettings(userId)
                if (cur == null || rSettings.updatedAtMillis > cur.updatedAtMillis) {
                    settingsDao.upsert(
                        rSettings.copy(
                            lastInboxScanMillis = cur?.lastInboxScanMillis ?: 0L,
                            lastCloudSyncMillis = System.currentTimeMillis()
                        )
                    )
                    pulled++
                } else {
                    settingsDao.upsert(cur.copy(lastCloudSyncMillis = System.currentTimeMillis()))
                }
            } ?: run {
                settingsDao.getSettings(userId)?.let { cur ->
                    if (failed == 0) {
                        settingsDao.upsert(cur.copy(lastCloudSyncMillis = System.currentTimeMillis()))
                    }
                }
            }
        } else {
            failed++
            lastError = pullResult.exceptionOrNull()?.localizedMessage ?: lastError
        }

        CloudSyncSummary(
            pushedCount = pushed,
            pulledCount = pulled,
            failedCount = failed,
            errorMessage = lastError
        )
    }

    suspend fun exportCsv(userId: String): String = withContext(Dispatchers.IO) {
        val items = txDao.getAllActive(userId)
        val sb = StringBuilder()
        sb.appendLine("Date,Provider,EntryKind,Type,Status,AmountGHS,Counterparty,Category,Reference,Note,Source")
        for (tx in items) {
            fun esc(s: String?): String = "\"${s.orEmpty().replace("\"", "\"\"")}\""
            sb.appendLine(
                listOf(
                    esc(MoneyFormatter.formatDateTime(tx.occurredAtMillis)),
                    esc(tx.provider.displayName),
                    tx.entryKind.name,
                    tx.type.name,
                    tx.status.name,
                    MoneyFormatter.formatPlainAmount(tx.amountPesewas),
                    esc(tx.counterparty),
                    esc(tx.category),
                    esc(tx.reference),
                    esc(tx.note),
                    tx.source.name
                ).joinToString(",")
            )
        }
        sb.toString()
    }

    suspend fun exportJson(userId: String): String = withContext(Dispatchers.IO) {
        val items = txDao.getAllActive(userId)
        val arr = org.json.JSONArray()
        for (tx in items) {
            arr.put(
                org.json.JSONObject().apply {
                    put("id", tx.id)
                    put("parentTransactionId", tx.parentTransactionId)
                    put("entryKind", tx.entryKind.name)
                    put("type", tx.type.name)
                    put("status", tx.status.name)
                    put("source", tx.source.name)
                    put("provider", tx.provider.name)
                    put("amountPesewas", tx.amountPesewas)
                    put("amountGhs", MoneyFormatter.formatPlainAmount(tx.amountPesewas))
                    put("balanceAfterPesewas", tx.balanceAfterPesewas)
                    put("currency", tx.currency)
                    put("counterparty", tx.counterparty)
                    put("category", tx.category)
                    put("reference", tx.reference)
                    put("note", tx.note)
                    put("occurredAtMillis", tx.occurredAtMillis)
                }
            )
        }
        arr.toString(2)
    }
}
