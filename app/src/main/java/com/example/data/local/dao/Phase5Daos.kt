package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.CashClosingAuditEntity
import com.example.data.local.entity.DailyCashClosingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CashClosingDao {
    @Query("SELECT * FROM daily_cash_closings ORDER BY dayStartMillis DESC, updatedAt DESC")
    fun observeAllClosings(): Flow<List<DailyCashClosingEntity>>

    @Query("SELECT * FROM daily_cash_closings WHERE businessDateKey = :dateKey LIMIT 1")
    fun observeClosingByDateKey(dateKey: String): Flow<DailyCashClosingEntity?>

    @Query("SELECT * FROM daily_cash_closings WHERE businessDateKey = :dateKey LIMIT 1")
    suspend fun getClosingByDateKeyOnce(dateKey: String): DailyCashClosingEntity?

    @Query("SELECT * FROM daily_cash_closings ORDER BY dayStartMillis DESC")
    suspend fun getAllClosingsOnce(): List<DailyCashClosingEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertClosing(closing: DailyCashClosingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClosings(closings: List<DailyCashClosingEntity>)

    @Update
    suspend fun updateClosing(closing: DailyCashClosingEntity)

    @Query("SELECT * FROM cash_closing_audits WHERE closingId = :closingId ORDER BY timestamp DESC")
    fun observeAuditsForClosing(closingId: String): Flow<List<CashClosingAuditEntity>>

    @Query("SELECT * FROM cash_closing_audits ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecentAudits(limit: Int = 100): Flow<List<CashClosingAuditEntity>>

    @Query("SELECT * FROM cash_closing_audits WHERE closingId = :closingId ORDER BY timestamp DESC")
    suspend fun getAuditsForClosingOnce(closingId: String): List<CashClosingAuditEntity>

    @Query("SELECT * FROM cash_closing_audits ORDER BY timestamp DESC")
    suspend fun getAllAuditsOnce(): List<CashClosingAuditEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAudit(audit: CashClosingAuditEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAudits(audits: List<CashClosingAuditEntity>)

    @Query("DELETE FROM cash_closing_audits")
    suspend fun deleteAllAudits()

    @Query("DELETE FROM daily_cash_closings")
    suspend fun deleteAllClosings()
}
