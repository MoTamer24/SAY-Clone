package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    suspend fun getAllSnapshot(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transactions: List<TransactionEntity>)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query(
        """
        SELECT * FROM transactions
        WHERE type = :type
          AND ABS(amount - :amount) < 0.001
          AND timestamp BETWEEN :minTimestamp AND :maxTimestamp
        LIMIT 1
        """
    )
    suspend fun findRecentDuplicate(
        amount: Double,
        type: TransactionType,
        minTimestamp: Long,
        maxTimestamp: Long
    ): TransactionEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM transactions WHERE dedupHash = :hash)")
    suspend fun existsByDedupHash(hash: String): Boolean

    @Query("DELETE FROM transactions")
    suspend fun clearAll()
}

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY lastUpdated DESC, name ASC")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts")
    suspend fun getAllSnapshot(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: AccountEntity)

    @Query("DELETE FROM accounts WHERE name = :name")
    suspend fun deleteByName(name: String)

    @Query("DELETE FROM accounts")
    suspend fun clearAll()
}
