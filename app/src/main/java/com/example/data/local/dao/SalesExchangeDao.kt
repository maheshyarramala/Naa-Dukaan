package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.DamagedStockRecordEntity
import com.example.data.local.entity.SalesExchangeEntity
import com.example.data.local.entity.SalesExchangeItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SalesExchangeDao {
    @Query("SELECT * FROM sales_exchanges ORDER BY exchangeTimestamp DESC")
    fun observeAllExchanges(): Flow<List<SalesExchangeEntity>>

    @Query("SELECT * FROM sales_exchanges WHERE originalSaleId = :saleId ORDER BY exchangeTimestamp DESC")
    fun observeExchangesForSale(saleId: String): Flow<List<SalesExchangeEntity>>

    @Query("SELECT * FROM sales_exchanges WHERE originalSaleId = :saleId ORDER BY exchangeTimestamp DESC")
    suspend fun getExchangesForSaleOnce(saleId: String): List<SalesExchangeEntity>

    @Query("SELECT * FROM sales_exchange_items ORDER BY id ASC")
    fun observeAllExchangeItems(): Flow<List<SalesExchangeItemEntity>>

    @Query("SELECT * FROM sales_exchange_items WHERE exchangeId = :exchangeId")
    suspend fun getItemsForExchangeOnce(exchangeId: String): List<SalesExchangeItemEntity>

    @Query(
        """
        SELECT sei.* FROM sales_exchange_items sei
        INNER JOIN sales_exchanges se ON se.id = sei.exchangeId
        WHERE se.originalSaleId = :saleId
        """
    )
    fun observeExchangeItemsForSale(saleId: String): Flow<List<SalesExchangeItemEntity>>

    @Query("SELECT * FROM sales_exchanges WHERE idempotencyKey = :key LIMIT 1")
    suspend fun findByIdempotencyKey(key: String): SalesExchangeEntity?

    @Query("SELECT COUNT(*) FROM sales_exchanges WHERE exchangeNumber LIKE :prefix")
    suspend fun countExchangesWithPrefix(prefix: String): Int

    @Query("SELECT COUNT(*) FROM sales_exchanges WHERE originalSaleId = :saleId")
    suspend fun countExchangesForSale(saleId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExchange(exchange: SalesExchangeEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExchangeItems(items: List<SalesExchangeItemEntity>)

    @Query("DELETE FROM sales_exchange_items")
    suspend fun deleteAllItems()

    @Query("DELETE FROM sales_exchanges")
    suspend fun deleteAllExchanges()
}

@Dao
interface DamagedStockDao {
    @Query("SELECT * FROM damaged_stock_records ORDER BY timestamp DESC")
    fun observeAllDamagedRecords(): Flow<List<DamagedStockRecordEntity>>

    @Query("SELECT * FROM damaged_stock_records WHERE saleId = :saleId ORDER BY timestamp DESC")
    fun observeDamagedRecordsForSale(saleId: String): Flow<List<DamagedStockRecordEntity>>

    @Query("SELECT * FROM damaged_stock_records ORDER BY timestamp DESC")
    suspend fun getAllDamagedRecordsOnce(): List<DamagedStockRecordEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRecord(record: DamagedStockRecordEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRecords(records: List<DamagedStockRecordEntity>)

    @Query("DELETE FROM damaged_stock_records")
    suspend fun deleteAll()
}
