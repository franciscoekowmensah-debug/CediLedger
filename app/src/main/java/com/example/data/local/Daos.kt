package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE userId = :userId AND deletedFlag = 0 ORDER BY occurredAtMillis DESC, entryKind ASC")
    fun observeTransactions(userId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE userId = :userId AND deletedFlag = 0 AND entryKind = 'PRINCIPAL' ORDER BY occurredAtMillis DESC")
    fun observePrincipals(userId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE userId = :userId AND deletedFlag = 0 AND status = 'NEEDS_REVIEW' ORDER BY occurredAtMillis DESC")
    fun observeNeedsReview(userId: String): Flow<List<TransactionEntity>>

    @Query("SELECT COUNT(*) FROM transactions WHERE userId = :userId AND deletedFlag = 0 AND smsFingerprint = :fingerprint")
    suspend fun countByFingerprint(userId: String, fingerprint: String): Int

    @Query("SELECT * FROM transactions WHERE userId = :userId AND syncState = 'PENDING'")
    suspend fun getPendingSync(userId: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE parentTransactionId = :parentId AND deletedFlag = 0")
    suspend fun getChildren(parentId: String): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<TransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: TransactionEntity)

    @Query("UPDATE transactions SET deletedFlag = 1, updatedAtMillis = :now, syncState = 'PENDING' WHERE (id = :id OR parentTransactionId = :id) AND userId = :userId")
    suspend fun softDeleteWithChildren(userId: String, id: String, now: Long)

    @Query("UPDATE transactions SET deletedFlag = 1, updatedAtMillis = :now, syncState = 'PENDING' WHERE userId = :userId AND (id IN (:ids) OR parentTransactionId IN (:ids))")
    suspend fun softDeleteBatchWithChildren(userId: String, ids: List<String>, now: Long)

    @Query("UPDATE transactions SET syncState = 'SYNCED' WHERE id = :id")
    suspend fun markSynced(id: String)

    @Query("UPDATE transactions SET userId = :newUserId, syncState = 'PENDING' WHERE userId = 'local'")
    suspend fun claimLocalTransactions(newUserId: String)

    @Query("SELECT COUNT(*) FROM transactions WHERE userId = :userId AND syncState = 'PENDING'")
    fun observePendingCount(userId: String): Flow<Int>

    @Query("SELECT * FROM transactions WHERE userId = :userId AND deletedFlag = 0 ORDER BY occurredAtMillis DESC")
    suspend fun getAllActive(userId: String): List<TransactionEntity>
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE userId = :userId ORDER BY category ASC")
    fun observeBudgets(userId: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE userId = :userId AND monthKey = :monthKey ORDER BY CASE WHEN category = 'OVERALL' THEN 0 ELSE 1 END, category ASC")
    fun observeBudgetsForMonth(userId: String, monthKey: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE userId = :userId AND syncState = 'PENDING'")
    suspend fun getPendingSync(userId: String): List<BudgetEntity>

    @Query("SELECT * FROM budgets WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): BudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: BudgetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(budgets: List<BudgetEntity>)

    @Query("DELETE FROM budgets WHERE id = :id AND userId = :userId")
    suspend fun deleteById(userId: String, id: String)

    @Query("UPDATE budgets SET syncState = 'SYNCED' WHERE id = :id")
    suspend fun markSynced(id: String)
}

@Dao
interface ParserRuleDao {
    @Query("SELECT * FROM parser_rules WHERE userId = :userId ORDER BY priority ASC, provider ASC")
    fun observeRules(userId: String): Flow<List<ParserRuleEntity>>

    @Query("SELECT * FROM parser_rules WHERE userId = :userId AND enabled = 1 ORDER BY priority ASC")
    suspend fun getEnabledRules(userId: String): List<ParserRuleEntity>

    @Query("SELECT * FROM parser_rules WHERE userId = :userId")
    suspend fun getAllRules(userId: String): List<ParserRuleEntity>

    @Query("SELECT * FROM parser_rules WHERE userId = :userId AND syncState = 'PENDING'")
    suspend fun getPendingSync(userId: String): List<ParserRuleEntity>

    @Query("SELECT * FROM parser_rules WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ParserRuleEntity?

    @Query("SELECT COUNT(*) FROM parser_rules WHERE userId = :userId")
    suspend fun countForUser(userId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: ParserRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rules: List<ParserRuleEntity>)

    @Query("DELETE FROM parser_rules WHERE id = :id AND userId = :userId")
    suspend fun deleteById(userId: String, id: String)

    @Query("UPDATE parser_rules SET syncState = 'SYNCED' WHERE id = :id")
    suspend fun markSynced(id: String)
}

@Dao
interface UserSettingsDao {
    @Query("SELECT * FROM user_settings WHERE userId = :userId LIMIT 1")
    fun observeSettings(userId: String): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE userId = :userId LIMIT 1")
    suspend fun getSettings(userId: String): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: UserSettingsEntity)

    @Update
    suspend fun update(settings: UserSettingsEntity)

    @Query("UPDATE user_settings SET syncState = 'SYNCED' WHERE userId = :userId")
    suspend fun markSynced(userId: String)
}
