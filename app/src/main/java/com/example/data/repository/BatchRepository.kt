package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.BatchStockMovementEntity
import com.example.data.local.entity.ProductBatchEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.model.BatchMovementType
import com.example.data.local.model.StockMovementType
import kotlinx.coroutines.flow.Flow

class BatchRepository(private val db: NaaKiranaDatabase) {
    private val batchDao = db.productBatchDao()
    private val productDao = db.productDao()
    private val movementDao = db.stockMovementDao()

    fun observeAllActiveBatches(): Flow<List<ProductBatchEntity>> =
        batchDao.observeAllActiveWithStock()

    fun observeBatchesForProduct(productId: String): Flow<List<ProductBatchEntity>> =
        batchDao.observeBatchesForProduct(productId)

    fun observeExpiringOrExpiredBatches(warningDays: Int): Flow<List<ProductBatchEntity>> {
        val threshold = System.currentTimeMillis() + warningDays.coerceAtLeast(0).toLong() * 86_400_000L
        return batchDao.observeExpiringOrExpiredBatches(threshold)
    }

    fun observeMovementsForBatch(batchId: String): Flow<List<BatchStockMovementEntity>> =
        batchDao.observeMovementsForBatch(batchId)

    suspend fun writeOffBatch(
        batchId: String,
        asExpired: Boolean,
        notes: String,
    ): OperationResult<ProductBatchEntity> {
        return try {
            val updated = db.withTransaction {
                val batch = batchDao.getBatchById(batchId)
                    ?: throw IllegalStateException("ENTRY_NOT_FOUND")
                val writeOffQty = batch.remainingQuantityMilli
                if (writeOffQty <= 0L) {
                    throw IllegalStateException("INVALID_QTY")
                }
                val product = productDao.getProductById(batch.productId)
                    ?: throw IllegalStateException("PRODUCT_NOT_FOUND")
                val now = System.currentTimeMillis()
                val newBatch = batch.copy(
                    remainingQuantityMilli = 0L,
                    isActive = false,
                    updatedAt = now,
                )
                batchDao.updateBatch(newBatch)
                batchDao.insertMovement(
                    BatchStockMovementEntity(
                        batchId = batch.id,
                        productId = batch.productId,
                        movementType = if (asExpired) BatchMovementType.EXPIRY_WRITE_OFF else BatchMovementType.DAMAGE_WRITE_OFF,
                        quantityDeltaMilli = -writeOffQty,
                        previousRemainingMilli = writeOffQty,
                        newRemainingMilli = 0L,
                        referenceTransactionId = batch.id,
                        unitCostSnapshotPaise = batch.purchasePricePaise,
                        notes = notes.trim(),
                        timestamp = now,
                    )
                )

                val prevProductStock = product.availableQuantityMilli
                val newProductStock = (prevProductStock - writeOffQty).coerceAtLeast(0L)
                productDao.updateQuantityMilli(product.id, newProductStock, now)
                movementDao.insertMovement(
                    StockMovementEntity(
                        productId = product.id,
                        movementType = if (asExpired) StockMovementType.EXPIRED else StockMovementType.DAMAGE,
                        quantityDeltaMilli = -(prevProductStock - newProductStock),
                        previousStockMilli = prevProductStock,
                        newStockMilli = newProductStock,
                        referenceTransactionId = batch.id,
                        reason = batch.batchCode,
                        notes = notes.trim(),
                        timestamp = now,
                    )
                )
                newBatch
            }
            OperationResult.Success(updated)
        } catch (e: IllegalStateException) {
            when (e.message) {
                "ENTRY_NOT_FOUND" -> OperationResult.Error(FailureReason.EntryNotFound)
                "INVALID_QTY" -> OperationResult.Error(FailureReason.InvalidQuantity)
                "PRODUCT_NOT_FOUND" -> OperationResult.Error(FailureReason.ProductNotFound)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }
}
