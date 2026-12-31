package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.EntryKind
import com.example.data.model.FinancialProvider
import com.example.data.model.RuleDirection
import com.example.data.model.SyncState
import com.example.data.model.TransactionSource
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["smsFingerprint"]),
        Index(value = ["parentTransactionId"]),
        Index(value = ["occurredAtMillis"]),
        Index(value = ["userId", "deletedFlag"])
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val parentTransactionId: String? = null,
    val entryKind: EntryKind = EntryKind.PRINCIPAL,
    val type: TransactionType = TransactionType.DEBIT,
    val status: TransactionStatus = TransactionStatus.CONFIRMED,
    val source: TransactionSource = TransactionSource.MANUAL,
    val provider: FinancialProvider = FinancialProvider.MTN_MOMO,
    val amountPesewas: Long = 0L,
    val balanceAfterPesewas: Long? = null,
    val currency: String = "GHS",
    val counterparty: String? = null,
    val category: String = "Other",
    val reference: String? = null,
    val note: String? = null,
    val smsSender: String? = null,
    val sanitizedExcerpt: String? = null,
    val smsFingerprint: String? = null,
    val occurredAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncState: SyncState = SyncState.PENDING,
    val deletedFlag: Boolean = false
)

@Entity(
    tableName = "budgets",
    indices = [Index(value = ["userId", "monthKey", "category"], unique = true)]
)
data class BudgetEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val category: String,
    val monthKey: String,
    val limitPesewas: Long,
    val alertThresholdPercent: Int = 80,
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncState: SyncState = SyncState.PENDING
)

@Entity(tableName = "parser_rules")
data class ParserRuleEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val provider: FinancialProvider,
    val senderAliasesPipe: String,
    val patternName: String,
    val regexPattern: String,
    val direction: RuleDirection = RuleDirection.AUTO,
    val sampleSms: String? = null,
    val enabled: Boolean = true,
    val builtIn: Boolean = false,
    val priority: Int = 50,
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncState: SyncState = SyncState.PENDING
) {
    val senderAliases: List<String>
        get() = senderAliasesPipe.split("|").map { it.trim() }.filter { it.isNotEmpty() }
}

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val userId: String,
    val ownPhoneNumbersPipe: String = "",
    val ownAccountSuffixesPipe: String = "",
    val ownNameAliasesPipe: String = "",
    val otpKeywordsPipe: String = "",
    val lastInboxScanMillis: Long = 0L,
    val lastCloudSyncMillis: Long = 0L,
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncState: SyncState = SyncState.PENDING
) {
    val ownPhoneNumbers: List<String>
        get() = ownPhoneNumbersPipe.split("|").map { it.trim() }.filter { it.isNotEmpty() }
    val ownAccountSuffixes: List<String>
        get() = ownAccountSuffixesPipe.split("|").map { it.trim() }.filter { it.isNotEmpty() }
    val ownNameAliases: List<String>
        get() = ownNameAliasesPipe.split("|").map { it.trim() }.filter { it.isNotEmpty() }
    val otpKeywords: List<String>
        get() = otpKeywordsPipe.split("|").map { it.trim() }.filter { it.isNotEmpty() }
}
