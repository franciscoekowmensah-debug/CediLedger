package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.BudgetEntity
import com.example.data.local.ParserRuleEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.model.EntryKind
import com.example.data.model.FinancialProvider
import com.example.data.model.RuleDirection
import com.example.data.model.SyncState
import com.example.data.model.TransactionSource
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class SyncPullResult(
    val transactions: List<TransactionEntity>,
    val budgets: List<BudgetEntity>,
    val rules: List<ParserRuleEntity>,
    val settings: UserSettingsEntity?
)

class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before syncing.")
        check(uid == expectedUserId) { "Signed-in account changed; aborting sync." }
        return uid
    }

    private fun sanitizeDocId(rawId: String): String =
        rawId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128).ifEmpty { "doc" }

    private suspend fun upsertDocument(
        docRef: DocumentReference,
        createPayload: Map<String, Any>,
        updatePayload: Map<String, Any>,
        path: String
    ) {
        val snapshot = docRef.get().await()
        if (snapshot.exists()) {
            docRef.update(updatePayload).await()
        } else {
            docRef.set(createPayload).await()
        }
    }

    suspend fun pushTransaction(userId: String, tx: TransactionEntity): Result<Unit> {
        val safeId = sanitizeDocId(tx.id)
        val path = "users/$userId/transactions/$safeId"
        return try {
            val uid = requireUserId(userId)
            val mutableFields = mutableMapOf<String, Any?>(
                "parentTransactionId" to tx.parentTransactionId?.take(128),
                "entryKind" to tx.entryKind.name,
                "type" to tx.type.name,
                "status" to tx.status.name,
                "source" to tx.source.name,
                "provider" to tx.provider.name,
                "amountPesewas" to tx.amountPesewas.coerceAtLeast(0L),
                "balanceAfterPesewas" to tx.balanceAfterPesewas?.coerceAtLeast(0L),
                "currency" to "GHS",
                "counterparty" to tx.counterparty?.take(160),
                "category" to tx.category.ifBlank { "Other" }.take(60),
                "reference" to tx.reference?.take(160),
                "note" to tx.note?.take(500),
                "smsSender" to tx.smsSender?.take(80),
                "sanitizedExcerpt" to tx.sanitizedExcerpt?.take(800),
                "smsFingerprint" to tx.smsFingerprint?.take(128),
                "occurredAtMillis" to tx.occurredAtMillis.coerceAtLeast(0L),
                "updatedAtMillis" to tx.updatedAtMillis.coerceAtLeast(0L),
                "deletedFlag" to tx.deletedFlag,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanUpdate = mutableFields.filterValues { it != null }.mapValues { it.value!! }
            val cleanCreate = cleanUpdate + mapOf(
                "userId" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val docRef = db.collection("users").document(uid).collection("transactions").document(safeId)
            upsertDocument(docRef, cleanCreate, cleanUpdate, path)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushBudget(userId: String, budget: BudgetEntity): Result<Unit> {
        val safeId = sanitizeDocId(budget.id)
        val path = "users/$userId/budgets/$safeId"
        return try {
            val uid = requireUserId(userId)
            val updateMap = mapOf<String, Any>(
                "category" to budget.category.ifBlank { "Other" }.take(60),
                "monthKey" to budget.monthKey,
                "limitPesewas" to budget.limitPesewas.coerceAtLeast(100L),
                "alertThresholdPercent" to budget.alertThresholdPercent.coerceIn(10, 100),
                "updatedAtMillis" to budget.updatedAtMillis.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val createMap = updateMap + mapOf(
                "userId" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
            val docRef = db.collection("users").document(uid).collection("budgets").document(safeId)
            upsertDocument(docRef, createMap, updateMap, path)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRemoteBudget(userId: String, budgetId: String): Result<Unit> {
        val safeId = sanitizeDocId(budgetId)
        val path = "users/$userId/budgets/$safeId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("budgets").document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun pushRule(userId: String, rule: ParserRuleEntity): Result<Unit> {
        val safeId = sanitizeDocId(rule.id)
        val path = "users/$userId/parserRules/$safeId"
        return try {
            val uid = requireUserId(userId)
            val updateMap = mutableMapOf<String, Any?>(
                "provider" to rule.provider.name,
                "senderAliases" to rule.senderAliases.take(20),
                "patternName" to rule.patternName.ifBlank { "Custom Rule" }.take(100),
                "regexPattern" to rule.regexPattern.take(1500),
                "direction" to rule.direction.name,
                "sampleSms" to rule.sampleSms?.take(1000),
                "enabled" to rule.enabled,
                "builtIn" to rule.builtIn,
                "priority" to rule.priority.coerceIn(0, 1000),
                "updatedAtMillis" to rule.updatedAtMillis.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! }
            val createMap = updateMap + mapOf(
                "userId" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
            val docRef = db.collection("users").document(uid).collection("parserRules").document(safeId)
            upsertDocument(docRef, createMap, updateMap, path)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushSettings(userId: String, settings: UserSettingsEntity): Result<Unit> {
        val path = "users/$userId/settings/preferences"
        return try {
            val uid = requireUserId(userId)
            val updateMap = mapOf<String, Any>(
                "ownPhoneNumbers" to settings.ownPhoneNumbers.take(30),
                "ownAccountSuffixes" to settings.ownAccountSuffixes.take(30),
                "ownNameAliases" to settings.ownNameAliases.take(20),
                "otpKeywords" to settings.otpKeywords.take(40),
                "updatedAtMillis" to settings.updatedAtMillis.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val createMap = updateMap + mapOf(
                "userId" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
            val docRef = db.collection("users").document(uid).collection("settings").document("preferences")
            upsertDocument(docRef, createMap, updateMap, path)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pullAll(userId: String): Result<SyncPullResult> {
        val basePath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userDoc = db.collection("users").document(uid)

            val txSnap = userDoc.collection("transactions").get().await()
            val txs = txSnap.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                TransactionEntity(
                    id = doc.id,
                    userId = uid,
                    parentTransactionId = data["parentTransactionId"] as? String,
                    entryKind = EntryKind.fromRaw(data["entryKind"] as? String),
                    type = TransactionType.fromRaw(data["type"] as? String),
                    status = TransactionStatus.fromRaw(data["status"] as? String),
                    source = TransactionSource.fromRaw(data["source"] as? String),
                    provider = FinancialProvider.fromRaw(data["provider"] as? String),
                    amountPesewas = (data["amountPesewas"] as? Number)?.toLong() ?: 0L,
                    balanceAfterPesewas = (data["balanceAfterPesewas"] as? Number)?.toLong(),
                    currency = (data["currency"] as? String) ?: "GHS",
                    counterparty = data["counterparty"] as? String,
                    category = (data["category"] as? String) ?: "Other",
                    reference = data["reference"] as? String,
                    note = data["note"] as? String,
                    smsSender = data["smsSender"] as? String,
                    sanitizedExcerpt = data["sanitizedExcerpt"] as? String,
                    smsFingerprint = data["smsFingerprint"] as? String,
                    occurredAtMillis = (data["occurredAtMillis"] as? Number)?.toLong() ?: 0L,
                    updatedAtMillis = (data["updatedAtMillis"] as? Number)?.toLong() ?: 0L,
                    syncState = SyncState.SYNCED,
                    deletedFlag = (data["deletedFlag"] as? Boolean) ?: false
                )
            }

            val budgetSnap = userDoc.collection("budgets").get().await()
            val budgets = budgetSnap.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                BudgetEntity(
                    id = doc.id,
                    userId = uid,
                    category = (data["category"] as? String) ?: return@mapNotNull null,
                    monthKey = (data["monthKey"] as? String) ?: return@mapNotNull null,
                    limitPesewas = (data["limitPesewas"] as? Number)?.toLong() ?: return@mapNotNull null,
                    alertThresholdPercent = (data["alertThresholdPercent"] as? Number)?.toInt() ?: 80,
                    updatedAtMillis = (data["updatedAtMillis"] as? Number)?.toLong() ?: 0L,
                    syncState = SyncState.SYNCED
                )
            }

            val ruleSnap = userDoc.collection("parserRules").get().await()
            val rules = ruleSnap.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                val aliases = (data["senderAliases"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                ParserRuleEntity(
                    id = doc.id,
                    userId = uid,
                    provider = FinancialProvider.fromRaw(data["provider"] as? String),
                    senderAliasesPipe = aliases.joinToString("|"),
                    patternName = (data["patternName"] as? String) ?: "Rule",
                    regexPattern = (data["regexPattern"] as? String) ?: return@mapNotNull null,
                    direction = RuleDirection.fromRaw(data["direction"] as? String),
                    sampleSms = data["sampleSms"] as? String,
                    enabled = (data["enabled"] as? Boolean) ?: true,
                    builtIn = (data["builtIn"] as? Boolean) ?: false,
                    priority = (data["priority"] as? Number)?.toInt() ?: 50,
                    updatedAtMillis = (data["updatedAtMillis"] as? Number)?.toLong() ?: 0L,
                    syncState = SyncState.SYNCED
                )
            }

            val prefDoc = userDoc.collection("settings").document("preferences").get().await()
            val settings = prefDoc.data?.let { data ->
                UserSettingsEntity(
                    userId = uid,
                    ownPhoneNumbersPipe = ((data["ownPhoneNumbers"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()).joinToString("|"),
                    ownAccountSuffixesPipe = ((data["ownAccountSuffixes"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()).joinToString("|"),
                    ownNameAliasesPipe = ((data["ownNameAliases"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()).joinToString("|"),
                    otpKeywordsPipe = ((data["otpKeywords"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()).joinToString("|"),
                    updatedAtMillis = (data["updatedAtMillis"] as? Number)?.toLong() ?: 0L,
                    syncState = SyncState.SYNCED
                )
            }

            Result.success(SyncPullResult(txs, budgets, rules, settings))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, basePath)
            Result.failure(e)
        }
    }
}
