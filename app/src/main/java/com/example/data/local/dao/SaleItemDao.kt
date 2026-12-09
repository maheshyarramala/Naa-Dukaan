package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.SaleItemEntity
import kotlinx.coroutines.flow.Flow

data class ProductSalesAggregate(
    val productId: String,
    val productName: String,
    val netSoldMilli: Long,
    val netSalesPaise: Long,
)

@Dao
interface SaleItemDao {
    @Query("SELECT * FROM sale_items WHERE saleId = :saleId")
    fun observeItemsForSale(saleId: String): Flow<List<SaleItemEntity>>

    @Query("SELECT * FROM sale_items WHERE saleId = :saleId")
    suspend fun getItemsForSaleOnce(saleId: String): List<SaleItemEntity>

    @Query("SELECT * FROM sale_items")
    fun observeAllSaleItems(): Flow<List<SaleItemEntity>>

    @Query("SELECT * FROM sale_items WHERE id = :itemId LIMIT 1")
    suspend fun getItemById(itemId: String): SaleItemEntity?

    @Query(
        """
        SELECT sale_items.productId AS productId,
               MAX(sale_items.productNameSnapshot) AS productName,
               COALESCE(SUM(sale_items.quantityMilli - sale_items.returnedQuantityMilli), 0) AS netSoldMilli,
               COALESCE(SUM(CASE WHEN sale_items.quantityMilli > 0 THEN ((sale_items.quantityMilli - sale_items.returnedQuantityMilli) * sale_items.lineTotalPaise + (sale_items.quantityMilli / 2)) / sale_items.quantityMilli ELSE 0 END), 0) AS netSalesPaise
        FROM sale_items
        INNER JOIN sales ON sales.id = sale_items.saleId
        WHERE sale_items.productId IS NOT NULL
          AND sales.status != 'CANCELLED'
          AND sales.saleTimestamp >= :sinceMillis
        GROUP BY sale_items.productId
        ORDER BY netSoldMilli DESC
        """
    )
    fun observeProductSalesSince(sinceMillis: Long): Flow<List<ProductSalesAggregate>>

    @Query(
        """
        SELECT sale_items.productId AS productId,
               MAX(sale_items.productNameSnapshot) AS productName,
               COALESCE(SUM(sale_items.quantityMilli - sale_items.returnedQuantityMilli), 0) AS netSoldMilli,
               COALESCE(SUM(CASE WHEN sale_items.quantityMilli > 0 THEN ((sale_items.quantityMilli - sale_items.returnedQuantityMilli) * sale_items.lineTotalPaise + (sale_items.quantityMilli / 2)) / sale_items.quantityMilli ELSE 0 END), 0) AS netSalesPaise
        FROM sale_items
        INNER JOIN sales ON sales.id = sale_items.saleId
        WHERE sale_items.productId IS NOT NULL
          AND sales.status != 'CANCELLED'
          AND sales.saleTimestamp BETWEEN :startMillis AND :endMillis
        GROUP BY sale_items.productId
        ORDER BY netSoldMilli DESC
        """
    )
    fun observeProductSalesInRange(startMillis: Long, endMillis: Long): Flow<List<ProductSalesAggregate>>

    @Query(
        """
        SELECT COALESCE(SUM(
            ((sale_items.quantityMilli - sale_items.returnedQuantityMilli) * sale_items.purchasePriceSnapshotPaise + 500) / 1000
        ), 0)
        FROM sale_items
        INNER JOIN sales ON sales.id = sale_items.saleId
        WHERE sales.status != 'CANCELLED'
          AND sales.saleTimestamp BETWEEN :startMillis AND :endMillis
        """
    )
    fun observeCogsInRange(startMillis: Long, endMillis: Long): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertItems(items: List<SaleItemEntity>)

    @Update
    suspend fun updateItem(item: SaleItemEntity)

    @Query("DELETE FROM sale_items")
    suspend fun deleteAll()
}
