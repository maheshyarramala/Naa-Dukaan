package com.example.data.repository

import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.BatchStockMovementEntity
import com.example.data.local.entity.ProductBatchEntity
import com.example.data.local.model.BatchMovementType
import java.math.BigDecimal
import java.math.RoundingMode

internal class ExpiredBatchAllocationException(
    val productName: String,
    val batchCode: String,
    val expiryDate: Long,
) : RuntimeException()

internal data class FefoAllocationResult(
    val weightedUnitCostPaise: Long,
    val applicableMrpPaise: Long?,
    val usedExpiredBatch: Boolean,
    val allocatedBatchCount: Int = 1,
)

data class FefoBatchSlice(
    val batchId: String,
    val batchCode: String,
    val quantityMilli: Long,
    val unitCostPaise: Long,
    val mrpPaise: Long?,
    val expiryDate: Long?,
    val isExpired: Boolean,
)

data class FefoAllocationPreview(
    val weightedUnitCostPaise: Long,
    val applicableMrpPaise: Long?,
    val slices: List<FefoBatchSlice>,
    val usesExpiredBatch: Boolean,
) {
    val allocatedBatchCount: Int get() = slices.size
}

internal object BatchHelper {

    /**
     * Pure read-only FEFO allocation preview using the exact same ordering & BigDecimal weighting
     * as [allocateFefoInTx]. Used by POS to display live actual weighted batch cost, batch MRP,
     * and profit/loss before checkout — automatically recalculating whenever quantity or batches change.
     */
    fun previewFefoAllocation(
        batches: List<ProductBatchEntity>,
        fallbackUnitCostPaise: Long,
        productMrpPaise: Long?,
        requestedQtyMilli: Long,
        now: Long = System.currentTimeMillis(),
    ): FefoAllocationPreview {
        val activeWithStock = batches.filter { it.isActive && it.remainingQuantityMilli > 0L }
        val fallbackMrp = productMrpPaise?.takeIf { it > 0L }
        if (requestedQtyMilli <= 0L || activeWithStock.isEmpty()) {
            return FefoAllocationPreview(
                weightedUnitCostPaise = fallbackUnitCostPaise,
                applicableMrpPaise = fallbackMrp,
                slices = emptyList(),
                usesExpiredBatch = false,
            )
        }

        val ordered = sortFefoBatches(activeWithStock, now)
        var remaining = requestedQtyMilli
        var totalCostProduct = BigDecimal.ZERO
        var strictestBatchMrp: Long? = null
        var usesExpired = false
        val slices = mutableListOf<FefoBatchSlice>()

        for (batch in ordered) {
            if (remaining <= 0L) break
            val available = batch.remainingQuantityMilli
            if (available <= 0L) continue
            val takeMilli = minOf(remaining, available)
            val isExpired = batch.isExpiredAt(now)
            if (isExpired) usesExpired = true

            val batchMrp = batch.mrpPaise?.takeIf { it > 0L }
            if (batchMrp != null) {
                strictestBatchMrp = if (strictestBatchMrp == null) batchMrp else minOf(strictestBatchMrp, batchMrp)
            }

            slices.add(
                FefoBatchSlice(
                    batchId = batch.id,
                    batchCode = batch.batchCode,
                    quantityMilli = takeMilli,
                    unitCostPaise = batch.purchasePricePaise,
                    mrpPaise = batchMrp,
                    expiryDate = batch.expiryDate,
                    isExpired = isExpired,
                )
            )
            totalCostProduct = totalCostProduct.add(
                BigDecimal.valueOf(takeMilli).multiply(BigDecimal.valueOf(batch.purchasePricePaise))
            )
            remaining -= takeMilli
        }

        if (remaining > 0L) {
            totalCostProduct = totalCostProduct.add(
                BigDecimal.valueOf(remaining).multiply(BigDecimal.valueOf(fallbackUnitCostPaise))
            )
        }

        val weightedUnitCost = totalCostProduct
            .divide(BigDecimal.valueOf(requestedQtyMilli), 0, RoundingMode.HALF_UP)
            .longValueExact()

        return FefoAllocationPreview(
            weightedUnitCostPaise = weightedUnitCost,
            applicableMrpPaise = strictestBatchMrp ?: fallbackMrp,
            slices = slices,
            usesExpiredBatch = usesExpired,
        )
    }

    private fun sortFefoBatches(
        batches: List<ProductBatchEntity>,
        now: Long,
    ): List<ProductBatchEntity> {
        val freshWithExpiry = batches
            .filter { it.expiryDate != null && !it.isExpiredAt(now) }
            .sortedWith(
                compareBy<ProductBatchEntity> { it.expiryDate!! }
                    .thenBy { it.purchaseDate }
                    .thenBy { it.createdAt }
            )
        val freshNoExpiry = batches
            .filter { it.expiryDate == null }
            .sortedWith(
                compareBy<ProductBatchEntity> { it.purchaseDate }
                    .thenBy { it.createdAt }
            )
        val expiredBatches = batches
            .filter { it.isExpiredAt(now) }
            .sortedWith(
                compareBy<ProductBatchEntity> { it.expiryDate!! }
                    .thenBy { it.purchaseDate }
                    .thenBy { it.createdAt }
            )
        return freshWithExpiry + freshNoExpiry + expiredBatches
    }

    suspend fun createBatchInTx(
        db: NaaKiranaDatabase,
        productId: String,
        purchaseId: String?,
        batchCode: String,
        purchasePricePaise: Long,
        mrpPaise: Long? = null,
        quantityMilli: Long,
        manufactureDate: Long? = null,
        expiryDate: Long? = null,
        purchaseDate: Long,
        supplierId: String?,
        movementType: BatchMovementType,
        referenceTransactionId: String?,
        notes: String = "",
        timestamp: Long = System.currentTimeMillis(),
    ): ProductBatchEntity {
        val batchDao = db.productBatchDao()
        val cleanCode = batchCode.trim().ifBlank { "BATCH-${timestamp % 100000}" }
        val batch = ProductBatchEntity(
            productId = productId,
            purchaseId = purchaseId,
            batchCode = cleanCode,
            purchasePricePaise = purchasePricePaise.coerceAtLeast(0L),
            mrpPaise = mrpPaise?.takeIf { it > 0L },
            initialQuantityMilli = quantityMilli,
            remainingQuantityMilli = quantityMilli,
            manufactureDate = manufactureDate,
            expiryDate = expiryDate,
            purchaseDate = purchaseDate,
            supplierId = supplierId,
            notes = notes.trim(),
            isActive = true,
            createdAt = timestamp,
            updatedAt = timestamp,
        )
        batchDao.insertBatch(batch)
        batchDao.insertMovement(
            BatchStockMovementEntity(
                batchId = batch.id,
                productId = productId,
                movementType = movementType,
                quantityDeltaMilli = quantityMilli,
                previousRemainingMilli = 0L,
                newRemainingMilli = quantityMilli,
                referenceTransactionId = referenceTransactionId,
                unitCostSnapshotPaise = purchasePricePaise.coerceAtLeast(0L),
                notes = notes.trim(),
                timestamp = timestamp,
            )
        )
        return batch
    }

    suspend fun allocateFefoInTx(
        db: NaaKiranaDatabase,
        productId: String,
        productName: String,
        fallbackUnitCostPaise: Long,
        productMrpPaise: Long? = null,
        requestedQtyMilli: Long,
        allowExpiredOverride: Boolean,
        referenceSaleId: String,
        now: Long,
    ): FefoAllocationResult {
        val fallbackMrp = productMrpPaise?.takeIf { it > 0L }
        if (requestedQtyMilli <= 0L) {
            return FefoAllocationResult(
                weightedUnitCostPaise = fallbackUnitCostPaise,
                applicableMrpPaise = fallbackMrp,
                usedExpiredBatch = false,
                allocatedBatchCount = 0,
            )
        }
        val batchDao = db.productBatchDao()
        val batches = batchDao.getFefoAllocatableBatchesOnce(productId)
            .filter { it.remainingQuantityMilli > 0L }
        if (batches.isEmpty()) {
            return FefoAllocationResult(
                weightedUnitCostPaise = fallbackUnitCostPaise,
                applicableMrpPaise = fallbackMrp,
                usedExpiredBatch = false,
                allocatedBatchCount = 0,
            )
        }

        // 1. Prioritize unexpired batches with an expiry date (earliest expiry first).
        val freshWithExpiry = batches
            .filter { it.expiryDate != null && !it.isExpiredAt(now) }
            .sortedWith(
                compareBy<ProductBatchEntity> { it.expiryDate!! }
                    .thenBy { it.purchaseDate }
                    .thenBy { it.createdAt }
            )
        // 2. Next, unexpired batches without an expiry date (FIFO by purchase date).
        val freshNoExpiry = batches
            .filter { it.expiryDate == null }
            .sortedWith(
                compareBy<ProductBatchEntity> { it.purchaseDate }
                    .thenBy { it.createdAt }
            )
        // 3. Finally, expired batches (earliest expiry first) — ONLY considered if fresh stock is insufficient.
        val expiredBatches = batches
            .filter { it.isExpiredAt(now) }
            .sortedWith(
                compareBy<ProductBatchEntity> { it.expiryDate!! }
                    .thenBy { it.purchaseDate }
                    .thenBy { it.createdAt }
            )

        val eligibleFresh = freshWithExpiry + freshNoExpiry
        val totalFreshAvailableMilli = eligibleFresh.sumOf { it.remainingQuantityMilli }

        if (totalFreshAvailableMilli < requestedQtyMilli && expiredBatches.isNotEmpty() && !allowExpiredOverride) {
            val firstExpired = expiredBatches.first()
            throw ExpiredBatchAllocationException(
                productName = productName,
                batchCode = firstExpired.batchCode.ifBlank { "BATCH" },
                expiryDate = firstExpired.expiryDate ?: now,
            )
        }

        val orderedBatches = if (totalFreshAvailableMilli >= requestedQtyMilli) {
            eligibleFresh
        } else {
            eligibleFresh + expiredBatches
        }

        var remainingToAllocate = requestedQtyMilli
        var totalCostProduct = BigDecimal.ZERO
        var strictestBatchMrp: Long? = null
        var usedExpired = false
        var allocatedCount = 0

        for (batch in orderedBatches) {
            if (remainingToAllocate <= 0L) break
            val available = batch.remainingQuantityMilli
            if (available <= 0L) continue

            val isExpired = batch.isExpiredAt(now)
            if (isExpired) usedExpired = true

            val batchMrp = batch.mrpPaise?.takeIf { it > 0L }
            if (batchMrp != null) {
                strictestBatchMrp = if (strictestBatchMrp == null) batchMrp else minOf(strictestBatchMrp, batchMrp)
            }

            val takeMilli = minOf(remainingToAllocate, available)
            val newRemaining = available - takeMilli
            batchDao.updateBatch(
                batch.copy(
                    remainingQuantityMilli = newRemaining,
                    updatedAt = now,
                )
            )
            batchDao.insertMovement(
                BatchStockMovementEntity(
                    batchId = batch.id,
                    productId = productId,
                    movementType = if (isExpired) BatchMovementType.EXPIRED_SALE_OVERRIDE else BatchMovementType.SALE_FEFO,
                    quantityDeltaMilli = -takeMilli,
                    previousRemainingMilli = available,
                    newRemainingMilli = newRemaining,
                    referenceTransactionId = referenceSaleId,
                    unitCostSnapshotPaise = batch.purchasePricePaise,
                    notes = batch.batchCode,
                    timestamp = now,
                )
            )
            totalCostProduct = totalCostProduct.add(
                BigDecimal.valueOf(takeMilli).multiply(BigDecimal.valueOf(batch.purchasePricePaise))
            )
            allocatedCount += 1
            remainingToAllocate -= takeMilli
        }

        if (remainingToAllocate > 0L) {
            totalCostProduct = totalCostProduct.add(
                BigDecimal.valueOf(remainingToAllocate).multiply(BigDecimal.valueOf(fallbackUnitCostPaise))
            )
        }

        val weightedUnitCost = totalCostProduct
            .divide(BigDecimal.valueOf(requestedQtyMilli), 0, RoundingMode.HALF_UP)
            .longValueExact()

        return FefoAllocationResult(
            weightedUnitCostPaise = weightedUnitCost,
            applicableMrpPaise = strictestBatchMrp ?: fallbackMrp,
            usedExpiredBatch = usedExpired,
            allocatedBatchCount = allocatedCount,
        )
    }

    suspend fun restoreSaleBatchesInTx(
        db: NaaKiranaDatabase,
        productId: String,
        referenceSaleId: String,
        qtyToRestoreMilli: Long,
        fallbackUnitCostPaise: Long,
        reason: String,
        now: Long,
    ) {
        if (qtyToRestoreMilli <= 0L) return
        val batchDao = db.productBatchDao()
        val allRefMovements = batchDao.getMovementsForReferenceOnce(referenceSaleId)
            .filter { it.productId == productId }
        val saleMovements = allRefMovements.filter { it.quantityDeltaMilli < 0L }
        val alreadyRestoredByBatch = allRefMovements
            .filter { it.quantityDeltaMilli > 0L }
            .groupBy { it.batchId }
            .mapValues { (_, list) -> list.sumOf { it.quantityDeltaMilli } }
            .toMutableMap()

        var remaining = qtyToRestoreMilli
        for (move in saleMovements.asReversed()) {
            if (remaining <= 0L) break
            val batch = batchDao.getBatchById(move.batchId) ?: continue
            val alreadyRestored = alreadyRestoredByBatch[batch.id] ?: 0L
            val remainingRestorableForMove = (-move.quantityDeltaMilli - alreadyRestored).coerceAtLeast(0L)
            val maxRestorable = (batch.initialQuantityMilli - batch.remainingQuantityMilli).coerceAtLeast(0L)
            val restoreHere = minOf(remaining, maxRestorable, remainingRestorableForMove)
            if (restoreHere > 0L) {
                val prev = batch.remainingQuantityMilli
                val next = prev + restoreHere
                batchDao.updateBatch(
                    batch.copy(remainingQuantityMilli = next, isActive = true, updatedAt = now)
                )
                batchDao.insertMovement(
                    BatchStockMovementEntity(
                        batchId = batch.id,
                        productId = productId,
                        movementType = BatchMovementType.SALES_RETURN,
                        quantityDeltaMilli = restoreHere,
                        previousRemainingMilli = prev,
                        newRemainingMilli = next,
                        referenceTransactionId = referenceSaleId,
                        unitCostSnapshotPaise = batch.purchasePricePaise,
                        notes = reason,
                        timestamp = now,
                    )
                )
                alreadyRestoredByBatch[batch.id] = alreadyRestored + restoreHere
                remaining -= restoreHere
            }
        }

        if (remaining > 0L) {
            createBatchInTx(
                db = db,
                productId = productId,
                purchaseId = null,
                batchCode = "RET-${now % 10000}",
                purchasePricePaise = fallbackUnitCostPaise,
                quantityMilli = remaining,
                purchaseDate = now,
                supplierId = null,
                movementType = BatchMovementType.SALES_RETURN,
                referenceTransactionId = referenceSaleId,
                notes = reason,
                timestamp = now,
            )
        }
    }

    suspend fun deductFromBatchesInTx(
        db: NaaKiranaDatabase,
        productId: String,
        qtyToDeductMilli: Long,
        preferredPurchaseId: String?,
        movementType: BatchMovementType,
        referenceTransactionId: String?,
        notes: String,
        now: Long,
    ) {
        if (qtyToDeductMilli <= 0L) return
        val batchDao = db.productBatchDao()
        val purchaseBatches = if (!preferredPurchaseId.isNullOrBlank()) {
            batchDao.getBatchesForPurchaseOnce(preferredPurchaseId)
                .filter { it.productId == productId && it.remainingQuantityMilli > 0L }
        } else emptyList()

        val otherBatches = batchDao.getFefoAllocatableBatchesOnce(productId)
            .filter { b -> purchaseBatches.none { it.id == b.id } }

        val ordered = purchaseBatches + otherBatches
        var remaining = qtyToDeductMilli
        for (batch in ordered) {
            if (remaining <= 0L) break
            val prev = batch.remainingQuantityMilli
            if (prev <= 0L) continue
            val take = minOf(remaining, prev)
            val next = prev - take
            batchDao.updateBatch(batch.copy(remainingQuantityMilli = next, updatedAt = now))
            batchDao.insertMovement(
                BatchStockMovementEntity(
                    batchId = batch.id,
                    productId = productId,
                    movementType = movementType,
                    quantityDeltaMilli = -take,
                    previousRemainingMilli = prev,
                    newRemainingMilli = next,
                    referenceTransactionId = referenceTransactionId,
                    unitCostSnapshotPaise = batch.purchasePricePaise,
                    notes = notes,
                    timestamp = now,
                )
            )
            remaining -= take
        }
    }
}
