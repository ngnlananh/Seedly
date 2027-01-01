package com.seedly.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.seedly.app.data.local.entity.XpTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface XpTransactionDao {

    /** Trả về -1 nếu đã có giao dịch cùng mã (không ghi đè). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(transaction: XpTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIfAbsent(transactions: List<XpTransactionEntity>)

    @Query("SELECT * FROM xp_transactions")
    suspend fun getAll(): List<XpTransactionEntity>

    @Query("DELETE FROM xp_transactions")
    suspend fun deleteAll()

    @Query(
        "SELECT COALESCE(SUM(amount), 0) FROM xp_transactions " +
            "WHERE source = :source AND date = :date AND status = 'VALID'"
    )
    suspend fun sumFor(source: String, date: String): Int

    @Query("SELECT COALESCE(SUM(amount), 0) FROM xp_transactions WHERE status = 'VALID'")
    fun observeTotal(): Flow<Int>
}
