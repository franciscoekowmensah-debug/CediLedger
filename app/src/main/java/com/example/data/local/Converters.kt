package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.EntryKind
import com.example.data.model.FinancialProvider
import com.example.data.model.RuleDirection
import com.example.data.model.SyncState
import com.example.data.model.TransactionSource
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType

class LedgerConverters {
    @TypeConverter fun fromProvider(v: FinancialProvider): String = v.name
    @TypeConverter fun toProvider(v: String): FinancialProvider = FinancialProvider.fromRaw(v)

    @TypeConverter fun fromEntryKind(v: EntryKind): String = v.name
    @TypeConverter fun toEntryKind(v: String): EntryKind = EntryKind.fromRaw(v)

    @TypeConverter fun fromTxType(v: TransactionType): String = v.name
    @TypeConverter fun toTxType(v: String): TransactionType = TransactionType.fromRaw(v)

    @TypeConverter fun fromTxStatus(v: TransactionStatus): String = v.name
    @TypeConverter fun toTxStatus(v: String): TransactionStatus = TransactionStatus.fromRaw(v)

    @TypeConverter fun fromTxSource(v: TransactionSource): String = v.name
    @TypeConverter fun toTxSource(v: String): TransactionSource = TransactionSource.fromRaw(v)

    @TypeConverter fun fromDirection(v: RuleDirection): String = v.name
    @TypeConverter fun toDirection(v: String): RuleDirection = RuleDirection.fromRaw(v)

    @TypeConverter fun fromSyncState(v: SyncState): String = v.name
    @TypeConverter fun toSyncState(v: String): SyncState = SyncState.fromRaw(v)
}
