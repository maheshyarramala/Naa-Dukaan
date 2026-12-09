package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.AccountTransactionEntity
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.entity.FinancialLedgerEntryEntity
import com.example.data.local.entity.ProductBatchEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.PurchaseItemEntity
import com.example.data.local.entity.PurchaseReturnEntity
import com.example.data.local.entity.PurchaseReturnItemEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.entity.SupplierLedgerEntity
import com.example.data.local.entity.SupplierPaymentEntity
import com.example.data.local.entity.VariantStockMovementEntity
import com.example.data.local.model.AccountTxDirection
import com.example.data.local.model.AccountTxSourceType
import com.example.data.local.model.FinancialDirection
import com.example.data.local.model.FinancialTransactionType
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.PurchasePaymentStatus
import com.example.data.local.model.PurchaseReturnReason
import com.example.data.local.model.PurchaseStatus
import com.example.data.local.model.StockMovementType
import com.example.data.local.model.SupplierLedgerDirection
import com.example.data.local.model.SupplierLedgerType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class PurchaseItemInput(
    val productId: String,
    val quantityMilli: Long,
    val purchasePricePaise: Long,
    val discountPaise: Long = 0L,
    val gstRateBps: Int = 0,
    val taxPaise: Long? = null,
    val batchCode: String = "",
    val expiryDate: Long? = null,
    val mrpPaise: Long? = null,
    val variantId: String? = null,
    val additionalCostPaise: Long = 0L,
    val sellingPricePaise: Long? = null,
    val updateVariantPricing: Boolean = false,
    val supplierSku: String = "",
    val barcode: String = "",
    val isTaxInclusive: Boolean? = null,
)

data class PurchaseRequest(
    val supplierId: String?,
    val supplierNameFallback: String = "",
    val supplierInvoiceNumber: String = "",
    val items: List<PurchaseItemInput>,
    val discountPaise: Long = 0L,
    val additionalChargesPaise: Long = 0L,
    val paidAmountPaise: Long = 0L,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val accountId: String? = null,
    val notes: String = "",
    val purchaseTimestamp: Long = System.currentTimeMillis(),
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val dueDate: Long? = null,
    val invoiceImageUri: String = "",
    val isTaxInclusive: Boolean = false,
)

data class PurchaseReturnItemInput(
    val purchaseItemId: String,
    val returnQuantityMilli: Long,
)

data class PurchaseReturnRequest(
    val purchaseId: String,
    val items: List<PurchaseReturnItemInput>,
    val reasonType: PurchaseReturnReason,
    val reasonNotes: String = "",
    val refundMethod: PaymentMethod = PaymentMethod.CASH,
    val refundAccountId: String? = null,
    val preferSupplierCredit: Boolean = false,
    val idempotencyKey: String = UUID.randomUUID().toString(),
)

data class PurchaseWithDetails(
    val purchase: PurchaseEntity,
    val items: List<PurchaseItemEntity>,
    val returns: List<PurchaseReturnEntity>,
    val payments: List<SupplierPaymentEntity>,
    val batches: List<ProductBatchEntity> = emptyList(),
    val returnItems: List<PurchaseReturnItemEntity> = emptyList(),
)

class PurchaseRepository(private val db: NaaKiranaDatabase) {
    private val purchaseDao = db.purchaseDao()
    private val purchaseReturnDao = db.purchaseReturnDao()
    private val supplierDao = db.supplierDao()
    private val supplierLedgerDao = db.supplierLedgerDao()
    private val supplierPaymentDao = db.supplierPaymentDao()
    private val productDao = db.productDao()
    private val variantDao = db.productVariantDao()
    private val variantMovementDao = db.variantStockMovementDao()
    private val movementDao = db.stockMovementDao()
    private val accountDao = db.financialAccountDao()
    private val accountTxDao = db.accountTransactionDao()
    private val financialLedgerDao = db.financialLedgerDao()
    private val settingsDao = db.appSettingsDao()

    fun observeAllPurchases(): Flow<List<PurchaseEntity>> =
        purchaseDao.observeAllPurchases()

    fun observeAllPurchaseItems(): Flow<List<PurchaseItemEntity>> =
        purchaseDao.observeAllPurchaseItems()

    fun observeAllReturns(): Flow<List<PurchaseReturnEntity>> =
        purchaseReturnDao.observeAllReturns()

    fun observePurchasesForSupplier(supplierId: String): Flow<List<PurchaseEntity>> =
        purchaseDao.observePurchasesForSupplier(supplierId)

    fun observeReturnsForSupplier(supplierId: String): Flow<List<PurchaseReturnEntity>> =
        purchaseReturnDao.observeReturnsForSupplier(supplierId)

    fun observePurchaseWithDetails(purchaseId: String): Flow<PurchaseWithDetails?> {
        val coreFlow = combine(
            purchaseDao.observePurchaseById(purchaseId),
            purchaseDao.observeItemsForPurchase(purchaseId),
            purchaseReturnDao.observeReturnsForPurchase(purchaseId),
            supplierPaymentDao.observePaymentsForPurchase(purchaseId),
            db.productBatchDao().observeBatchesForPurchase(purchaseId),
        ) { purchase, items, returns, payments, batches ->
            purchase?.let { PurchaseWithDetails(it, items, returns, payments, batches) }
        }
        return combine(
            coreFlow,
            purchaseReturnDao.observeReturnItemsForPurchase(purchaseId),
        ) { base, returnItems ->
            base?.copy(returnItems = returnItems)
        }
    }

    suspend fun getPurchaseWithDetailsOnce(purchaseId: String): PurchaseWithDetails? {
        val purchase = purchaseDao.getPurchaseById(purchaseId) ?: return null
        val items = purchaseDao.getItemsForPurchaseOnce(purchaseId)
        val returns = purchaseReturnDao.getReturnsForPurchaseOnce(purchaseId)
        val payments = supplierPaymentDao.getPaymentsForPurchaseOnce(purchaseId)
        val batches = db.productBatchDao().getBatchesForPurchaseOnce(purchaseId)
        val returnItems = purchaseReturnDao.getReturnItemsForPurchaseOnce(purchaseId)
        return PurchaseWithDetails(purchase, items, returns, payments, batches, returnItems)
    }

    suspend fun recordPurchase(request: PurchaseRequest): OperationResult<PurchaseWithDetails> {
        if (request.items.isEmpty()) return OperationResult.Error(FailureReason.EmptyCart)
        if (request.discountPaise < 0L || request.additionalChargesPaise < 0L || request.paidAmountPaise < 0L) {
            return OperationResult.Error(FailureReason.InvalidAmount)
        }
        if (request.items.any { it.quantityMilli <= 0L }) {
            return OperationResult.Error(FailureReason.InvalidQuantity)
        }
        if (request.items.any {
                it.purchasePricePaise < 0L ||
                    it.discountPaise < 0L ||
                    it.additionalCostPaise < 0L ||
                    (it.mrpPaise != null && it.mrpPaise <= 0L) ||
                    (it.sellingPricePaise != null && it.sellingPricePaise < 0L)
            }
        ) {
            return OperationResult.Error(FailureReason.InvalidAmount)
        }

        return try {
            val details = db.withTransaction {
                recordPurchaseInternal(request, reversalOfPurchaseId = null)
            }
            OperationResult.Success(details)
        } catch (e: IllegalStateException) {
            OperationResult.Error(mapFailure(e.message))
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    suspend fun editPurchaseSafely(
        originalPurchaseId: String,
        replacementRequest: PurchaseRequest,
    ): OperationResult<PurchaseWithDetails> {
        if (replacementRequest.items.isEmpty()) return OperationResult.Error(FailureReason.EmptyCart)
        if (replacementRequest.discountPaise < 0L || replacementRequest.additionalChargesPaise < 0L || replacementRequest.paidAmountPaise < 0L) {
            return OperationResult.Error(FailureReason.InvalidAmount)
        }
        if (replacementRequest.items.any { it.quantityMilli <= 0L }) {
            return OperationResult.Error(FailureReason.InvalidQuantity)
        }
        if (replacementRequest.items.any {
                it.purchasePricePaise < 0L ||
                    it.discountPaise < 0L ||
                    it.additionalCostPaise < 0L
            }
        ) {
            return OperationResult.Error(FailureReason.InvalidAmount)
        }

        return try {
            val details = db.withTransaction {
                val orig = purchaseDao.getPurchaseById(originalPurchaseId)
                    ?: throw IllegalStateException("PURCHASE_NOT_FOUND")
                if (orig.status == PurchaseStatus.CANCELLED) {
                    throw IllegalStateException("PURCHASE_CANCELLED")
                }
                val returns = purchaseReturnDao.getReturnsForPurchaseOnce(orig.id)
                if (returns.isNotEmpty()) {
                    throw DependentTransactionException(
                        "Cannot edit purchase ${orig.purchaseNumber}: ${returns.size} purchase return(s) already exist."
                    )
                }
                val separatePayments = supplierPaymentDao.getPaymentsForPurchaseOnce(orig.id)
                    .filter { !it.isReversed && it.idempotencyKey != "spay_pur_${orig.id}" }
                if (separatePayments.isNotEmpty()) {
                    throw DependentTransactionException(
                        "Cannot edit purchase ${orig.purchaseNumber}: ${separatePayments.size} separate supplier payment(s) are linked. Reverse those payment(s) first."
                    )
                }
                val savedReplacement = recordPurchaseInternal(
                    request = replacementRequest,
                    reversalOfPurchaseId = orig.id,
                )
                cancelPurchaseInternal(
                    purchaseId = orig.id,
                    reason = "Edited -> ${savedReplacement.purchase.purchaseNumber}",
                    replacedByPurchaseId = savedReplacement.purchase.id,
                )
                savedReplacement
            }
            OperationResult.Success(details)
        } catch (e: DependentTransactionException) {
            OperationResult.Error(FailureReason.DependentTransactionsExist(e.detail))
        } catch (e: InsufficientStockMilliException) {
            OperationResult.Error(FailureReason.InsufficientStockMilli(e.availableMilli, e.productName))
        } catch (e: IllegalStateException) {
            OperationResult.Error(mapFailure(e.message))
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    suspend fun cancelPurchase(
        purchaseId: String,
        reason: String = "Cancelled",
    ): OperationResult<PurchaseEntity> {
        return try {
            val cancelled = db.withTransaction {
                cancelPurchaseInternal(purchaseId, reason.ifBlank { "Cancelled" }, replacedByPurchaseId = null)
            }
            OperationResult.Success(cancelled)
        } catch (e: DependentTransactionException) {
            OperationResult.Error(FailureReason.DependentTransactionsExist(e.detail))
        } catch (e: InsufficientStockMilliException) {
            OperationResult.Error(FailureReason.InsufficientStockMilli(e.availableMilli, e.productName))
        } catch (e: IllegalStateException) {
            OperationResult.Error(mapFailure(e.message))
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    suspend fun processPurchaseReturn(request: PurchaseReturnRequest): OperationResult<PurchaseReturnEntity> {
        val nonZero = request.items.filter { it.returnQuantityMilli > 0L }
        if (nonZero.isEmpty()) return OperationResult.Error(FailureReason.InvalidQuantity)

        return try {
            val savedReturn = db.withTransaction {
                if (purchaseReturnDao.findByIdempotencyKey(request.idempotencyKey) != null) {
                    throw IllegalStateException("DUPLICATE_SUBMISSION")
                }
                val purchase = purchaseDao.getPurchaseById(request.purchaseId)
                    ?: throw IllegalStateException("PURCHASE_NOT_FOUND")
                if (purchase.status == PurchaseStatus.CANCELLED) {
                    throw IllegalStateException("PURCHASE_CANCELLED")
                }

                val allowNegative = settingsDao.getSettingsOnce()?.allowNegativeStock ?: false
                val now = System.currentTimeMillis()
                val returnId = UUID.randomUUID().toString()
                val dateKey = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now))
                val prefix = "PRET-$dateKey-"
                val seq = purchaseReturnDao.countReturnsWithPrefix("$prefix%") + 1
                val returnNumber = "$prefix${seq.toString().padStart(4, '0')}"

                val existingItems = purchaseDao.getItemsForPurchaseOnce(purchase.id)
                val itemMap = existingItems.associateBy { it.id }

                // Aggregate requested return quantities per purchaseItemId, variantId, and non-variant productId
                // for a pure read-only pre-check before mutating any row.
                val requestedByPurchaseItem = LinkedHashMap<String, Long>()
                val requestedByVariant = LinkedHashMap<String, Long>()
                val requestedByLegacyProduct = LinkedHashMap<String, Long>()
                for (input in nonZero) {
                    val pItem = itemMap[input.purchaseItemId]
                        ?: throw IllegalStateException("ENTRY_NOT_FOUND")
                    val accumulated = (requestedByPurchaseItem[pItem.id] ?: 0L) + input.returnQuantityMilli
                    if (accumulated > pItem.remainingReturnableMilli) {
                        throw IllegalStateException("EXCEEDS_RETURNABLE")
                    }
                    requestedByPurchaseItem[pItem.id] = accumulated

                    if (!pItem.variantId.isNullOrBlank()) {
                        requestedByVariant[pItem.variantId] =
                            (requestedByVariant[pItem.variantId] ?: 0L) + input.returnQuantityMilli
                    } else if (!pItem.productId.isNullOrBlank()) {
                        requestedByLegacyProduct[pItem.productId] =
                            (requestedByLegacyProduct[pItem.productId] ?: 0L) + input.returnQuantityMilli
                    }
                }

                // Pure read-only variant & product stock availability pre-check
                for ((vid, qtyNeeded) in requestedByVariant) {
                    val variant = variantDao.getVariantById(vid)
                        ?: throw IllegalStateException("VARIANT_NOT_FOUND")
                    if (!allowNegative && variant.availableQuantityMilli < qtyNeeded) {
                        val product = productDao.getProductById(variant.productId)
                        val label = buildString {
                            append(product?.name ?: "")
                            if (isNotEmpty()) append(" • ")
                            append(variant.variantLabel)
                        }
                        throw InsufficientStockMilliException(variant.availableQuantityMilli, label)
                    }
                }
                for ((pid, qtyNeeded) in requestedByLegacyProduct) {
                    val product = productDao.getProductById(pid)
                    if (product != null && !allowNegative && product.availableQuantityMilli < qtyNeeded) {
                        throw InsufficientStockMilliException(product.availableQuantityMilli, product.name)
                    }
                }

                val returnItems = mutableListOf<PurchaseReturnItemEntity>()
                var totalReturnPaise = 0L

                for ((purchaseItemId, returnQtyMilli) in requestedByPurchaseItem) {
                    val pItem = itemMap[purchaseItemId]!!

                    val itemReturnAmount = if (returnQtyMilli == pItem.quantityMilli && pItem.returnedQuantityMilli == 0L) {
                        pItem.lineTotalPaise
                    } else {
                        BigDecimal.valueOf(pItem.lineTotalPaise)
                            .multiply(BigDecimal.valueOf(returnQtyMilli))
                            .divide(BigDecimal.valueOf(pItem.quantityMilli), 0, RoundingMode.HALF_UP)
                            .longValueExact()
                    }
                    totalReturnPaise += itemReturnAmount

                    // Deduct exact variant stock (and reconcile parent stock) OR legacy product stock
                    if (!pItem.variantId.isNullOrBlank()) {
                        val variant = variantDao.getVariantById(pItem.variantId)
                            ?: throw IllegalStateException("VARIANT_NOT_FOUND")
                        val prevVarMilli = variant.availableQuantityMilli
                        val newVarMilli = prevVarMilli - returnQtyMilli
                        variantDao.updateStock(variant.id, newVarMilli, now)
                        variantMovementDao.insert(
                            VariantStockMovementEntity(
                                variantId = variant.id,
                                productId = variant.productId,
                                movementType = StockMovementType.PURCHASE_RETURN,
                                quantityDeltaMilli = -returnQtyMilli,
                                previousStockMilli = prevVarMilli,
                                newStockMilli = newVarMilli,
                                referenceTransactionId = returnId,
                                reason = "$returnNumber (${purchase.purchaseNumber})",
                                notes = request.reasonNotes.trim(),
                                timestamp = now,
                            )
                        )

                        val parentProduct = productDao.getProductById(variant.productId)
                        if (parentProduct != null) {
                            val prevParentMilli = parentProduct.availableQuantityMilli
                            val reconciledParentMilli = variantDao.getTotalActiveStockMilliForProduct(parentProduct.id)
                            productDao.updateQuantityMilli(parentProduct.id, reconciledParentMilli, now)
                            movementDao.insertMovement(
                                StockMovementEntity(
                                    productId = parentProduct.id,
                                    movementType = StockMovementType.PURCHASE_RETURN,
                                    quantityDeltaMilli = reconciledParentMilli - prevParentMilli,
                                    previousStockMilli = prevParentMilli,
                                    newStockMilli = reconciledParentMilli,
                                    referenceTransactionId = returnId,
                                    reason = "$returnNumber (${purchase.purchaseNumber})",
                                    notes = request.reasonNotes.trim(),
                                    timestamp = now,
                                    variantId = variant.id,
                                    variantLabelSnapshot = variant.variantLabel,
                                )
                            )
                            BatchHelper.deductFromBatchesInTx(
                                db = db,
                                productId = parentProduct.id,
                                qtyToDeductMilli = returnQtyMilli,
                                preferredPurchaseId = purchase.id,
                                movementType = com.example.data.local.model.BatchMovementType.PURCHASE_RETURN,
                                referenceTransactionId = returnId,
                                notes = "$returnNumber (${purchase.purchaseNumber}) • ${variant.variantLabel}",
                                now = now,
                            )
                        }
                    } else if (!pItem.productId.isNullOrBlank()) {
                        val product = productDao.getProductById(pItem.productId)
                        if (product != null) {
                            val prevMilli = product.availableQuantityMilli
                            val newMilli = prevMilli - returnQtyMilli
                            productDao.updateQuantityMilli(product.id, newMilli, now)
                            movementDao.insertMovement(
                                StockMovementEntity(
                                    productId = product.id,
                                    movementType = StockMovementType.PURCHASE_RETURN,
                                    quantityDeltaMilli = -returnQtyMilli,
                                    previousStockMilli = prevMilli,
                                    newStockMilli = newMilli,
                                    referenceTransactionId = returnId,
                                    reason = "$returnNumber (${purchase.purchaseNumber})",
                                    notes = request.reasonNotes.trim(),
                                    timestamp = now,
                                )
                            )
                            BatchHelper.deductFromBatchesInTx(
                                db = db,
                                productId = product.id,
                                qtyToDeductMilli = returnQtyMilli,
                                preferredPurchaseId = purchase.id,
                                movementType = com.example.data.local.model.BatchMovementType.PURCHASE_RETURN,
                                referenceTransactionId = returnId,
                                notes = "$returnNumber (${purchase.purchaseNumber})",
                                now = now,
                            )
                        }
                    }

                    purchaseDao.updateItem(
                        pItem.copy(returnedQuantityMilli = pItem.returnedQuantityMilli + returnQtyMilli)
                    )

                    returnItems.add(
                        PurchaseReturnItemEntity(
                            purchaseReturnId = returnId,
                            purchaseItemId = pItem.id,
                            productId = pItem.productId,
                            productNameSnapshot = pItem.productNameSnapshot,
                            unit = pItem.unit,
                            unitCostPaise = pItem.purchasePricePaise,
                            returnedQuantityMilli = returnQtyMilli,
                            returnAmountPaise = itemReturnAmount,
                            variantId = pItem.variantId,
                            variantSkuSnapshot = pItem.variantSkuSnapshot,
                            sizeLabelSnapshot = pItem.sizeLabelSnapshot,
                            colorNameSnapshot = pItem.colorNameSnapshot,
                            colorHexSnapshot = pItem.colorHexSnapshot,
                        )
                    )
                }

                // Allocate between unpaid supplier credit due, optional supplier credit/advance, and refund inflow
                val remainingCreditOnBill = purchase.creditAmountPaise.coerceAtLeast(0L)
                val supplierCreditAdjusted = when {
                    purchase.supplierId.isNullOrBlank() -> 0L
                    request.preferSupplierCredit -> totalReturnPaise
                    remainingCreditOnBill > 0L -> minOf(totalReturnPaise, remainingCreditOnBill)
                    else -> 0L
                }
                val billCreditReduction = minOf(supplierCreditAdjusted, remainingCreditOnBill)
                val refundReceived = (totalReturnPaise - supplierCreditAdjusted).coerceAtLeast(0L)

                val refundMethod = if (refundReceived > 0L) {
                    if (request.refundMethod == PaymentMethod.NONE) PaymentMethod.CASH else request.refundMethod
                } else PaymentMethod.NONE
                val resolvedRefundAccountId = if (refundReceived > 0L) {
                    request.refundAccountId?.takeIf { accountDao.getAccountById(it) != null }
                        ?: DefaultFinancialAccounts.accountIdForPaymentMethod(refundMethod)
                } else null

                val purchaseReturn = PurchaseReturnEntity(
                    id = returnId,
                    returnNumber = returnNumber,
                    purchaseId = purchase.id,
                    purchaseNumberSnapshot = purchase.purchaseNumber,
                    supplierId = purchase.supplierId,
                    supplierNameSnapshot = purchase.supplierNameSnapshot,
                    totalReturnPaise = totalReturnPaise,
                    supplierCreditAdjustedPaise = supplierCreditAdjusted,
                    refundReceivedPaise = refundReceived,
                    refundAccountId = resolvedRefundAccountId,
                    refundMethod = refundMethod,
                    reasonType = request.reasonType,
                    reasonNotes = request.reasonNotes.trim(),
                    idempotencyKey = request.idempotencyKey,
                    returnTimestamp = now,
                )
                purchaseReturnDao.insertReturn(purchaseReturn)
                purchaseReturnDao.insertReturnItems(returnItems)

                if (supplierCreditAdjusted > 0L && !purchase.supplierId.isNullOrBlank()) {
                    supplierLedgerDao.insertEntry(
                        SupplierLedgerEntity(
                            supplierId = purchase.supplierId,
                            type = SupplierLedgerType.PURCHASE_RETURN,
                            direction = SupplierLedgerDirection.DEBIT,
                            amountPaise = supplierCreditAdjusted,
                            description = "Return $returnNumber (${purchase.purchaseNumber})",
                            paymentMethod = PaymentMethod.NONE,
                            referenceTransactionId = returnId,
                            notes = request.reasonNotes.trim(),
                            idempotencyKey = "sleg_pret_$returnId",
                            transactionTimestamp = now,
                            createdAt = now,
                        )
                    )
                }

                if (refundReceived > 0L && resolvedRefundAccountId != null) {
                    accountTxDao.insertTransaction(
                        AccountTransactionEntity(
                            accountId = resolvedRefundAccountId,
                            direction = AccountTxDirection.INFLOW,
                            amountPaise = refundReceived,
                            sourceType = AccountTxSourceType.PURCHASE_RETURN_REFUND,
                            sourceId = returnId,
                            description = "Return $returnNumber (${purchase.supplierNameSnapshot})",
                            idempotencyKey = "atx_pret_$returnId",
                            timestamp = now,
                            createdAt = now,
                        )
                    )
                }

                financialLedgerDao.insertEntry(
                    FinancialLedgerEntryEntity(
                        transactionType = FinancialTransactionType.PURCHASE_RETURN,
                        sourceId = returnId,
                        direction = FinancialDirection.CREDIT,
                        amountPaise = totalReturnPaise,
                        paymentMethod = refundMethod,
                        accountId = resolvedRefundAccountId,
                        partyId = purchase.supplierId,
                        partyName = purchase.supplierNameSnapshot,
                        description = "Return $returnNumber (${purchase.purchaseNumber})",
                        idempotencyKey = "fl_pret_$returnId",
                        timestamp = now,
                        createdAt = now,
                    )
                )

                val refreshedItems = purchaseDao.getItemsForPurchaseOnce(purchase.id)
                val allReturned = refreshedItems.all { it.remainingReturnableMilli == 0L }
                val newStatus = if (allReturned) PurchaseStatus.FULLY_RETURNED else PurchaseStatus.PARTIALLY_RETURNED
                val newCredit = (purchase.creditAmountPaise - billCreditReduction).coerceAtLeast(0L)
                val newPayStatus = when {
                    newCredit == 0L -> PurchasePaymentStatus.PAID
                    purchase.paidAmountPaise > 0L -> PurchasePaymentStatus.PARTIAL
                    else -> PurchasePaymentStatus.UNPAID
                }
                purchaseDao.updatePurchase(
                    purchase.copy(
                        creditAmountPaise = newCredit,
                        paymentStatus = newPayStatus,
                        status = newStatus,
                        updatedAt = now,
                    )
                )
                purchaseReturn
            }
            OperationResult.Success(savedReturn)
        } catch (e: InsufficientStockMilliException) {
            OperationResult.Error(FailureReason.InsufficientStockMilli(e.availableMilli, e.productName))
        } catch (e: IllegalStateException) {
            OperationResult.Error(mapFailure(e.message))
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    private suspend fun recordPurchaseInternal(
        request: PurchaseRequest,
        reversalOfPurchaseId: String?,
    ): PurchaseWithDetails {
        if (purchaseDao.findByIdempotencyKey(request.idempotencyKey) != null) {
            throw IllegalStateException("DUPLICATE_SUBMISSION")
        }

        val supplier = if (!request.supplierId.isNullOrBlank()) {
            supplierDao.getSupplierById(request.supplierId)
                ?: throw IllegalStateException("SUPPLIER_NOT_FOUND")
        } else null
        val supplierName = supplier?.name ?: request.supplierNameFallback.trim()

        val now = System.currentTimeMillis()
        val purchaseId = UUID.randomUUID().toString()
        val dateKey = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(request.purchaseTimestamp))
        val prefix = "PUR-$dateKey-"
        val seq = purchaseDao.countPurchasesWithPrefix("$prefix%") + 1
        val purchaseNumber = "$prefix${seq.toString().padStart(4, '0')}"

        var subtotalPaise = 0L
        var totalTaxPaise = 0L
        val builtItems = mutableListOf<PurchaseItemEntity>()

        for (input in request.items) {
            val product = productDao.getProductById(input.productId)
                ?: throw IllegalStateException("PRODUCT_NOT_FOUND")

            val variant: ProductVariantEntity? = if (!input.variantId.isNullOrBlank()) {
                val loaded = variantDao.getVariantById(input.variantId)
                    ?: throw IllegalStateException("VARIANT_NOT_FOUND")
                if (loaded.productId != product.id) {
                    throw IllegalStateException("VARIANT_NOT_FOUND")
                }
                loaded
            } else {
                if (product.hasVariants && variantDao.countActiveVariantsForProduct(product.id) > 0) {
                    throw IllegalStateException("VARIANT_REQUIRED")
                }
                null
            }

            val lineTaxInclusive = input.isTaxInclusive ?: request.isTaxInclusive
            val computed = computePurchaseLineAmounts(
                quantityMilli = input.quantityMilli,
                purchasePricePaise = input.purchasePricePaise,
                discountPaise = input.discountPaise,
                additionalCostPaise = input.additionalCostPaise,
                gstRateBps = input.gstRateBps,
                explicitTaxPaise = input.taxPaise,
                isTaxInclusive = lineTaxInclusive,
            )

            subtotalPaise += computed.taxablePaise
            totalTaxPaise += computed.taxPaise

            builtItems.add(
                PurchaseItemEntity(
                    purchaseId = purchaseId,
                    productId = product.id,
                    productNameSnapshot = product.name,
                    productTeluguNameSnapshot = product.teluguName,
                    unit = product.unit,
                    quantityMilli = input.quantityMilli,
                    purchasePricePaise = input.purchasePricePaise,
                    discountPaise = input.discountPaise,
                    gstRateBps = input.gstRateBps,
                    taxPaise = computed.taxPaise,
                    lineTotalPaise = computed.lineTotalPaise,
                    variantId = variant?.id,
                    variantSkuSnapshot = variant?.sku.orEmpty(),
                    sizeLabelSnapshot = variant?.sizeLabel.orEmpty(),
                    colorNameSnapshot = variant?.colorName.orEmpty(),
                    colorHexSnapshot = variant?.colorHex.orEmpty(),
                    mrpPaiseSnapshot = input.mrpPaise ?: variant?.mrpPaise ?: product.mrpPaise,
                    sellingPricePaiseSnapshot = input.sellingPricePaise ?: variant?.sellingPricePaise ?: product.sellingPricePaise,
                    additionalCostPaise = input.additionalCostPaise,
                    supplierSkuSnapshot = input.supplierSku.trim(),
                    barcodeSnapshot = input.barcode.trim().ifBlank { variant?.barcode ?: product.barcode },
                    isTaxInclusive = lineTaxInclusive,
                )
            )
        }

        if (request.discountPaise > subtotalPaise + if (request.isTaxInclusive) totalTaxPaise else 0L) {
            throw IllegalStateException("DISCOUNT_EXCEEDS_SUBTOTAL")
        }

        val grandTotalPaise = (subtotalPaise - request.discountPaise + totalTaxPaise + request.additionalChargesPaise)
            .coerceAtLeast(0L)

        if (request.paidAmountPaise > grandTotalPaise) {
            throw IllegalStateException("PAYMENT_EXCEEDS_TOTAL")
        }

        val creditAmountPaise = (grandTotalPaise - request.paidAmountPaise).coerceAtLeast(0L)
        if (creditAmountPaise > 0L && supplier == null) {
            throw IllegalStateException("SUPPLIER_NOT_FOUND")
        }

        val paymentStatus = when {
            request.paidAmountPaise >= grandTotalPaise -> PurchasePaymentStatus.PAID
            request.paidAmountPaise > 0L -> PurchasePaymentStatus.PARTIAL
            else -> PurchasePaymentStatus.UNPAID
        }
        val effectiveMethod = if (request.paidAmountPaise > 0L) {
            if (request.paymentMethod == PaymentMethod.NONE) PaymentMethod.CASH else request.paymentMethod
        } else PaymentMethod.NONE

        val resolvedAccountId = if (request.paidAmountPaise > 0L) {
            request.accountId?.takeIf { accountDao.getAccountById(it) != null }
                ?: DefaultFinancialAccounts.accountIdForPaymentMethod(effectiveMethod)
        } else null

        val purchase = PurchaseEntity(
            id = purchaseId,
            purchaseNumber = purchaseNumber,
            supplierInvoiceNumber = request.supplierInvoiceNumber.trim(),
            supplierId = supplier?.id,
            supplierNameSnapshot = supplierName,
            subtotalPaise = subtotalPaise,
            discountPaise = request.discountPaise,
            taxPaise = totalTaxPaise,
            additionalChargesPaise = request.additionalChargesPaise,
            totalAmountPaise = grandTotalPaise,
            paidAmountPaise = request.paidAmountPaise,
            creditAmountPaise = creditAmountPaise,
            paymentStatus = paymentStatus,
            paymentMethod = effectiveMethod,
            accountId = resolvedAccountId,
            status = PurchaseStatus.COMPLETED,
            notes = request.notes.trim(),
            reversalOfPurchaseId = reversalOfPurchaseId,
            idempotencyKey = request.idempotencyKey,
            purchaseTimestamp = request.purchaseTimestamp,
            createdAt = now,
            updatedAt = now,
            dueDate = request.dueDate,
            invoiceImageUri = request.invoiceImageUri.trim(),
            isTaxInclusive = request.isTaxInclusive,
        )

        purchaseDao.insertPurchase(purchase)
        purchaseDao.insertItems(builtItems)

        // Update exact variant or legacy product stock + weighted average purchase cost & record movements
        val itemsGrossSum = builtItems.sumOf { it.lineTotalPaise }.coerceAtLeast(1L)
        val netBillAdjustment = request.additionalChargesPaise - request.discountPaise
        val createdBatches = mutableListOf<ProductBatchEntity>()

        builtItems.forEachIndexed { idx, item ->
            val pid = item.productId ?: return@forEachIndexed
            val input = request.items.getOrNull(idx)
            val product = productDao.getProductById(pid)!!

            val allocatedExtra = if (netBillAdjustment != 0L) {
                BigDecimal.valueOf(netBillAdjustment)
                    .multiply(BigDecimal.valueOf(item.lineTotalPaise))
                    .divide(BigDecimal.valueOf(itemsGrossSum), 0, RoundingMode.HALF_UP)
                    .longValueExact()
            } else 0L
            val effectiveLineTotal = (item.lineTotalPaise + allocatedExtra).coerceAtLeast(0L)
            val effectiveUnitCost = BigDecimal.valueOf(effectiveLineTotal)
                .multiply(BigDecimal.valueOf(1_000L))
                .divide(BigDecimal.valueOf(item.quantityMilli), 0, RoundingMode.HALF_UP)
                .longValueExact()

            if (!item.variantId.isNullOrBlank()) {
                val variant = variantDao.getVariantById(item.variantId)
                    ?: throw IllegalStateException("VARIANT_NOT_FOUND")
                val prevVarMilli = variant.availableQuantityMilli
                val newVarMilli = prevVarMilli + item.quantityMilli
                val oldPosVarQty = prevVarMilli.coerceAtLeast(0L)
                val newVarAvgCostPaise = if (oldPosVarQty <= 0L) {
                    effectiveUnitCost
                } else {
                    val oldVal = BigDecimal.valueOf(oldPosVarQty).multiply(BigDecimal.valueOf(variant.purchasePricePaise))
                    val newVal = BigDecimal.valueOf(item.quantityMilli).multiply(BigDecimal.valueOf(effectiveUnitCost))
                    oldVal.add(newVal)
                        .divide(BigDecimal.valueOf(oldPosVarQty + item.quantityMilli), 0, RoundingMode.HALF_UP)
                        .longValueExact()
                }

                // Update ONLY this variant's MRP / selling price / barcode when explicitly requested
                val updatedMrp = if (input?.updateVariantPricing == true && input.mrpPaise != null && input.mrpPaise > 0L) {
                    input.mrpPaise
                } else {
                    variant.mrpPaise
                }
                val updatedSellingPrice = if (input?.updateVariantPricing == true && input.sellingPricePaise != null && input.sellingPricePaise >= 0L) {
                    input.sellingPricePaise
                } else {
                    variant.sellingPricePaise
                }
                val requestedBarcode = input?.barcode?.trim().orEmpty()
                val updatedBarcode = if (requestedBarcode.isNotEmpty() && requestedBarcode != variant.barcode) {
                    val existingByBarcode = variantDao.findByBarcode(requestedBarcode, excludeVariantId = variant.id)
                    if (existingByBarcode == null) requestedBarcode else variant.barcode
                } else {
                    variant.barcode
                }

                variantDao.updateVariant(
                    variant.copy(
                        purchasePricePaise = newVarAvgCostPaise,
                        sellingPricePaise = updatedSellingPrice,
                        mrpPaise = updatedMrp,
                        barcode = updatedBarcode,
                        availableQuantityMilli = newVarMilli,
                        updatedAt = now,
                    )
                )

                variantMovementDao.insert(
                    VariantStockMovementEntity(
                        variantId = variant.id,
                        productId = product.id,
                        movementType = StockMovementType.PURCHASE,
                        quantityDeltaMilli = item.quantityMilli,
                        previousStockMilli = prevVarMilli,
                        newStockMilli = newVarMilli,
                        referenceTransactionId = purchaseId,
                        reason = "Purchase $purchaseNumber",
                        notes = supplierName,
                        timestamp = request.purchaseTimestamp,
                    )
                )

                // Reconcile parent product stock & average cost strictly from active variants
                val prevParentMilli = product.availableQuantityMilli
                val activeVariants = variantDao.getVariantsForProductOnce(product.id).filter { it.isActive }
                val reconciledParentQtyMilli = activeVariants.sumOf { it.availableQuantityMilli }
                val reconciledParentAvgCost = computeWeightedVariantCostPaise(activeVariants, product.purchasePricePaise)
                productDao.updatePurchaseCostAndQuantityMilli(
                    productId = product.id,
                    newPurchasePricePaise = reconciledParentAvgCost,
                    newQuantityMilli = reconciledParentQtyMilli,
                    supplierId = supplier?.id,
                    updatedAt = now,
                )

                movementDao.insertMovement(
                    StockMovementEntity(
                        productId = product.id,
                        movementType = StockMovementType.PURCHASE,
                        quantityDeltaMilli = reconciledParentQtyMilli - prevParentMilli,
                        previousStockMilli = prevParentMilli,
                        newStockMilli = reconciledParentQtyMilli,
                        referenceTransactionId = purchaseId,
                        reason = "Purchase $purchaseNumber",
                        notes = supplierName,
                        timestamp = request.purchaseTimestamp,
                        variantId = variant.id,
                        variantLabelSnapshot = variant.variantLabel,
                    )
                )
            } else {
                val prevMilli = product.availableQuantityMilli
                val newMilli = prevMilli + item.quantityMilli
                val oldPosQty = prevMilli.coerceAtLeast(0L)
                val newAvgCostPaise = if (oldPosQty <= 0L) {
                    effectiveUnitCost
                } else {
                    val oldVal = BigDecimal.valueOf(oldPosQty).multiply(BigDecimal.valueOf(product.purchasePricePaise))
                    val newVal = BigDecimal.valueOf(item.quantityMilli).multiply(BigDecimal.valueOf(effectiveUnitCost))
                    oldVal.add(newVal)
                        .divide(BigDecimal.valueOf(oldPosQty + item.quantityMilli), 0, RoundingMode.HALF_UP)
                        .longValueExact()
                }

                productDao.updatePurchaseCostAndQuantityMilli(
                    productId = product.id,
                    newPurchasePricePaise = newAvgCostPaise,
                    newQuantityMilli = newMilli,
                    supplierId = supplier?.id,
                    updatedAt = now,
                )
                movementDao.insertMovement(
                    StockMovementEntity(
                        productId = product.id,
                        movementType = StockMovementType.PURCHASE,
                        quantityDeltaMilli = item.quantityMilli,
                        previousStockMilli = prevMilli,
                        newStockMilli = newMilli,
                        referenceTransactionId = purchaseId,
                        reason = "Purchase $purchaseNumber",
                        notes = supplierName,
                        timestamp = request.purchaseTimestamp,
                    )
                )
            }

            val batch = BatchHelper.createBatchInTx(
                db = db,
                productId = product.id,
                purchaseId = purchaseId,
                batchCode = input?.batchCode?.takeIf { it.isNotBlank() } ?: purchaseNumber,
                purchasePricePaise = effectiveUnitCost,
                mrpPaise = input?.mrpPaise?.takeIf { it > 0L } ?: item.mrpPaiseSnapshot ?: product.mrpPaise,
                quantityMilli = item.quantityMilli,
                expiryDate = input?.expiryDate,
                purchaseDate = request.purchaseTimestamp,
                supplierId = supplier?.id,
                movementType = com.example.data.local.model.BatchMovementType.PURCHASE,
                referenceTransactionId = purchaseId,
                notes = buildString {
                    append(supplierName)
                    if (item.variantDisplayLabel.isNotBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append(item.variantDisplayLabel)
                    }
                },
                timestamp = now,
            )
            createdBatches.add(batch)
        }

        // Supplier ledger: full purchase bill increases payable (CREDIT)
        if (supplier != null) {
            supplierLedgerDao.insertEntry(
                SupplierLedgerEntity(
                    supplierId = supplier.id,
                    type = SupplierLedgerType.PURCHASE_BILL,
                    direction = SupplierLedgerDirection.CREDIT,
                    amountPaise = grandTotalPaise,
                    description = purchaseNumber + if (request.supplierInvoiceNumber.isNotBlank()) " (${request.supplierInvoiceNumber.trim()})" else "",
                    paymentMethod = PaymentMethod.NONE,
                    referenceTransactionId = purchaseId,
                    notes = request.notes.trim(),
                    idempotencyKey = "sleg_pur_$purchaseId",
                    transactionTimestamp = request.purchaseTimestamp,
                    createdAt = now,
                )
            )
        }

        val immediatePayments = mutableListOf<SupplierPaymentEntity>()
        if (request.paidAmountPaise > 0L && resolvedAccountId != null) {
            if (supplier != null) {
                val payId = UUID.randomUUID().toString()
                val payPrefix = "SPAY-$dateKey-"
                val paySeq = supplierPaymentDao.countPaymentsWithPrefix("$payPrefix%") + 1
                val payNumber = "$payPrefix${paySeq.toString().padStart(4, '0')}"

                val spay = SupplierPaymentEntity(
                    id = payId,
                    paymentNumber = payNumber,
                    supplierId = supplier.id,
                    purchaseId = purchaseId,
                    accountId = resolvedAccountId,
                    paymentMethod = effectiveMethod,
                    amountPaise = request.paidAmountPaise,
                    isAdvance = false,
                    referenceNumber = request.supplierInvoiceNumber.trim(),
                    notes = "Paid with $purchaseNumber",
                    idempotencyKey = "spay_pur_$purchaseId",
                    paymentTimestamp = request.purchaseTimestamp,
                    createdAt = now,
                    updatedAt = now,
                )
                supplierPaymentDao.insertPayment(spay)
                immediatePayments.add(spay)

                supplierLedgerDao.insertEntry(
                    SupplierLedgerEntity(
                        supplierId = supplier.id,
                        type = SupplierLedgerType.PAYMENT_MADE,
                        direction = SupplierLedgerDirection.DEBIT,
                        amountPaise = request.paidAmountPaise,
                        description = "$payNumber ($purchaseNumber)",
                        paymentMethod = effectiveMethod,
                        referenceTransactionId = payId,
                        idempotencyKey = "sleg_pay_$payId",
                        transactionTimestamp = request.purchaseTimestamp,
                        createdAt = now,
                    )
                )
            }

            accountTxDao.insertTransaction(
                AccountTransactionEntity(
                    accountId = resolvedAccountId,
                    direction = AccountTxDirection.OUTFLOW,
                    amountPaise = request.paidAmountPaise,
                    sourceType = AccountTxSourceType.PURCHASE_PAYMENT,
                    sourceId = purchaseId,
                    description = "$purchaseNumber • $supplierName",
                    referenceNumber = request.supplierInvoiceNumber.trim(),
                    idempotencyKey = "atx_pur_$purchaseId",
                    timestamp = request.purchaseTimestamp,
                    createdAt = now,
                )
            )
        }

        financialLedgerDao.insertEntry(
            FinancialLedgerEntryEntity(
                transactionType = FinancialTransactionType.PURCHASE,
                sourceId = purchaseId,
                direction = FinancialDirection.DEBIT,
                amountPaise = grandTotalPaise,
                paymentMethod = effectiveMethod,
                accountId = resolvedAccountId,
                partyId = supplier?.id,
                partyName = supplierName,
                description = purchaseNumber,
                idempotencyKey = "fl_pur_$purchaseId",
                timestamp = request.purchaseTimestamp,
                createdAt = now,
            )
        )

        return PurchaseWithDetails(purchase, builtItems, emptyList(), immediatePayments, createdBatches)
    }

    private suspend fun cancelPurchaseInternal(
        purchaseId: String,
        reason: String,
        replacedByPurchaseId: String?,
    ): PurchaseEntity {
        val purchase = purchaseDao.getPurchaseById(purchaseId)
            ?: throw IllegalStateException("PURCHASE_NOT_FOUND")
        if (purchase.status == PurchaseStatus.CANCELLED) {
            throw IllegalStateException("PURCHASE_CANCELLED")
        }
        val allowNegative = settingsDao.getSettingsOnce()?.allowNegativeStock ?: false
        val now = System.currentTimeMillis()
        val items = purchaseDao.getItemsForPurchaseOnce(purchaseId)

        // Aggregate remaining unreturned stock per variant / legacy product for pure read-only pre-check
        val neededByVariant = LinkedHashMap<String, Long>()
        val neededByLegacyProduct = LinkedHashMap<String, Long>()
        for (item in items) {
            val remaining = item.remainingReturnableMilli
            if (remaining <= 0L) continue
            if (!item.variantId.isNullOrBlank()) {
                neededByVariant[item.variantId] = (neededByVariant[item.variantId] ?: 0L) + remaining
            } else if (!item.productId.isNullOrBlank()) {
                neededByLegacyProduct[item.productId] = (neededByLegacyProduct[item.productId] ?: 0L) + remaining
            }
        }

        // Pure read-only stock pre-check first (negative-stock guard takes priority with zero partial mutations)
        for ((vid, remaining) in neededByVariant) {
            val variant = variantDao.getVariantById(vid)
            if (variant != null && !allowNegative && variant.availableQuantityMilli < remaining) {
                val product = productDao.getProductById(variant.productId)
                val label = listOfNotNull(product?.name, variant.variantLabel).joinToString(" • ")
                throw InsufficientStockMilliException(variant.availableQuantityMilli, label)
            }
        }
        for ((pid, remaining) in neededByLegacyProduct) {
            val product = productDao.getProductById(pid)
            if (product != null && !allowNegative && product.availableQuantityMilli < remaining) {
                throw InsufficientStockMilliException(product.availableQuantityMilli, product.name)
            }
        }

        // Dependent transaction guard: block cancellation if separate supplier payments are still active
        val separatePayments = supplierPaymentDao.getPaymentsForPurchaseOnce(purchase.id)
            .filter { !it.isReversed && it.idempotencyKey != "spay_pur_${purchase.id}" }
        if (separatePayments.isNotEmpty()) {
            throw DependentTransactionException(
                "Cannot cancel purchase ${purchase.purchaseNumber}: ${separatePayments.size} separate supplier payment(s) are linked. Reverse those payment(s) first."
            )
        }

        for (item in items) {
            val remaining = item.remainingReturnableMilli
            if (remaining <= 0L) continue
            if (!item.variantId.isNullOrBlank()) {
                val variant = variantDao.getVariantById(item.variantId)
                if (variant != null) {
                    val prevVarMilli = variant.availableQuantityMilli
                    val newVarMilli = prevVarMilli - remaining
                    variantDao.updateStock(variant.id, newVarMilli, now)
                    variantMovementDao.insert(
                        VariantStockMovementEntity(
                            variantId = variant.id,
                            productId = variant.productId,
                            movementType = StockMovementType.MANUAL_ADJUSTMENT,
                            quantityDeltaMilli = -remaining,
                            previousStockMilli = prevVarMilli,
                            newStockMilli = newVarMilli,
                            referenceTransactionId = purchase.id,
                            reason = "Purchase Cancelled: ${purchase.purchaseNumber}",
                            notes = reason,
                            timestamp = now,
                        )
                    )
                    val product = productDao.getProductById(variant.productId)
                    if (product != null) {
                        val prevParentMilli = product.availableQuantityMilli
                        val reconciledParentMilli = variantDao.getTotalActiveStockMilliForProduct(product.id)
                        productDao.updateQuantityMilli(product.id, reconciledParentMilli, now)
                        movementDao.insertMovement(
                            StockMovementEntity(
                                productId = product.id,
                                movementType = StockMovementType.MANUAL_ADJUSTMENT,
                                quantityDeltaMilli = reconciledParentMilli - prevParentMilli,
                                previousStockMilli = prevParentMilli,
                                newStockMilli = reconciledParentMilli,
                                referenceTransactionId = purchase.id,
                                reason = "Purchase Cancelled: ${purchase.purchaseNumber}",
                                notes = reason,
                                timestamp = now,
                                variantId = variant.id,
                                variantLabelSnapshot = variant.variantLabel,
                            )
                        )
                        BatchHelper.deductFromBatchesInTx(
                            db = db,
                            productId = product.id,
                            qtyToDeductMilli = remaining,
                            preferredPurchaseId = purchase.id,
                            movementType = com.example.data.local.model.BatchMovementType.MANUAL_ADJUSTMENT,
                            referenceTransactionId = purchase.id,
                            notes = "Cancelled ${purchase.purchaseNumber} • ${variant.variantLabel}",
                            now = now,
                        )
                    }
                }
            } else if (!item.productId.isNullOrBlank()) {
                val product = productDao.getProductById(item.productId)
                if (product != null) {
                    val prevMilli = product.availableQuantityMilli
                    val newMilli = prevMilli - remaining
                    productDao.updateQuantityMilli(product.id, newMilli, now)
                    movementDao.insertMovement(
                        StockMovementEntity(
                            productId = product.id,
                            movementType = StockMovementType.MANUAL_ADJUSTMENT,
                            quantityDeltaMilli = -remaining,
                            previousStockMilli = prevMilli,
                            newStockMilli = newMilli,
                            referenceTransactionId = purchase.id,
                            reason = "Purchase Cancelled: ${purchase.purchaseNumber}",
                            notes = reason,
                            timestamp = now,
                        )
                    )
                    BatchHelper.deductFromBatchesInTx(
                        db = db,
                        productId = product.id,
                        qtyToDeductMilli = remaining,
                        preferredPurchaseId = purchase.id,
                        movementType = com.example.data.local.model.BatchMovementType.MANUAL_ADJUSTMENT,
                        referenceTransactionId = purchase.id,
                        notes = "Cancelled ${purchase.purchaseNumber}",
                        now = now,
                    )
                }
            }
        }

        val priorReturns = purchaseReturnDao.getReturnsForPurchaseOnce(purchase.id)
        val priorReturnCreditAdjusted = priorReturns.sumOf { it.supplierCreditAdjustedPaise }
        val priorReturnRefundReceived = priorReturns.sumOf { it.refundReceivedPaise }
        val priorReturnTotal = priorReturns.sumOf { it.totalReturnPaise }

        // Reverse remaining unreturned supplier ledger bill liability
        val remainingSupplierBillReversal = (purchase.totalAmountPaise - priorReturnCreditAdjusted).coerceAtLeast(0L)
        if (!purchase.supplierId.isNullOrBlank() && remainingSupplierBillReversal > 0L) {
            supplierLedgerDao.insertEntry(
                SupplierLedgerEntity(
                    supplierId = purchase.supplierId,
                    type = SupplierLedgerType.REVERSAL,
                    direction = SupplierLedgerDirection.DEBIT,
                    amountPaise = remainingSupplierBillReversal,
                    description = "$reason: ${purchase.purchaseNumber}",
                    referenceTransactionId = purchase.id,
                    idempotencyKey = "sleg_rev_pur_${purchase.id}",
                    transactionTimestamp = now,
                    createdAt = now,
                )
            )
        }

        // Refund remaining unrefunded account outflow for immediate purchase payment (if any)
        val remainingPaidRefund = (purchase.paidAmountPaise - priorReturnRefundReceived).coerceAtLeast(0L)
        if (remainingPaidRefund > 0L && !purchase.accountId.isNullOrBlank()) {
            if (!purchase.supplierId.isNullOrBlank()) {
                val spay = supplierPaymentDao.findByIdempotencyKey("spay_pur_${purchase.id}")
                if (spay != null && !spay.isReversed) {
                    val spayReverseAmt = minOf(spay.amountPaise, remainingPaidRefund)
                    supplierPaymentDao.updatePayment(spay.copy(isReversed = true, updatedAt = now))
                    supplierLedgerDao.insertEntry(
                        SupplierLedgerEntity(
                            supplierId = purchase.supplierId,
                            type = SupplierLedgerType.REVERSAL,
                            direction = SupplierLedgerDirection.CREDIT,
                            amountPaise = spayReverseAmt,
                            description = "Rev ${spay.paymentNumber} (${purchase.purchaseNumber})",
                            referenceTransactionId = spay.id,
                            idempotencyKey = "sleg_rev_spay_${spay.id}",
                            transactionTimestamp = now,
                            createdAt = now,
                        )
                    )
                }
            }

            accountTxDao.insertTransaction(
                AccountTransactionEntity(
                    accountId = purchase.accountId,
                    direction = AccountTxDirection.INFLOW,
                    amountPaise = remainingPaidRefund,
                    sourceType = AccountTxSourceType.REVERSAL,
                    sourceId = purchase.id,
                    description = "$reason: ${purchase.purchaseNumber}",
                    isReversed = true,
                    idempotencyKey = "atx_rev_pur_${purchase.id}",
                    timestamp = now,
                    createdAt = now,
                )
            )
        }

        val remainingFinancialReversal = (purchase.totalAmountPaise - priorReturnTotal).coerceAtLeast(0L)
        if (remainingFinancialReversal > 0L) {
            financialLedgerDao.insertEntry(
                FinancialLedgerEntryEntity(
                    transactionType = FinancialTransactionType.REVERSAL,
                    sourceId = purchase.id,
                    direction = FinancialDirection.CREDIT,
                    amountPaise = remainingFinancialReversal,
                    paymentMethod = purchase.paymentMethod,
                    accountId = purchase.accountId,
                    partyId = purchase.supplierId,
                    partyName = purchase.supplierNameSnapshot,
                    description = "$reason: ${purchase.purchaseNumber}",
                    isReversal = true,
                    reversedEntryId = purchase.id,
                    idempotencyKey = "fl_rev_pur_${purchase.id}",
                    timestamp = now,
                    createdAt = now,
                )
            )
        }

        val cancelled = purchase.copy(
            status = PurchaseStatus.CANCELLED,
            replacedByPurchaseId = replacedByPurchaseId,
            notes = if (purchase.notes.isBlank()) reason else "${purchase.notes} | $reason",
            updatedAt = now,
        )
        purchaseDao.updatePurchase(cancelled)
        return cancelled
    }

    private fun computeWeightedVariantCostPaise(
        activeVariants: List<ProductVariantEntity>,
        fallbackPaise: Long,
    ): Long {
        val positiveStock = activeVariants.filter { it.availableQuantityMilli > 0L }
        if (positiveStock.isNotEmpty()) {
            val totalQty = positiveStock.sumOf { it.availableQuantityMilli }
            if (totalQty > 0L) {
                var totalWeighted = BigDecimal.ZERO
                for (v in positiveStock) {
                    totalWeighted = totalWeighted.add(
                        BigDecimal.valueOf(v.availableQuantityMilli)
                            .multiply(BigDecimal.valueOf(v.purchasePricePaise))
                    )
                }
                return totalWeighted
                    .divide(BigDecimal.valueOf(totalQty), 0, RoundingMode.HALF_UP)
                    .longValueExact()
            }
        }
        val withCost = activeVariants.filter { it.purchasePricePaise > 0L }
        if (withCost.isNotEmpty()) {
            return withCost.sumOf { it.purchasePricePaise } / withCost.size
        }
        return fallbackPaise
    }

    private fun mapFailure(msg: String?): FailureReason = when (msg) {
        "DUPLICATE_SUBMISSION" -> FailureReason.DuplicateSubmission
        "SUPPLIER_NOT_FOUND" -> FailureReason.SupplierNotFound
        "PRODUCT_NOT_FOUND" -> FailureReason.ProductNotFound
        "VARIANT_NOT_FOUND" -> FailureReason.VariantNotFound
        "VARIANT_REQUIRED" -> FailureReason.VariantRequired
        "PURCHASE_NOT_FOUND" -> FailureReason.PurchaseNotFound
        "PURCHASE_CANCELLED" -> FailureReason.PurchaseAlreadyCancelled
        "DISCOUNT_EXCEEDS_SUBTOTAL" -> FailureReason.DiscountExceedsSubtotal
        "PAYMENT_EXCEEDS_TOTAL" -> FailureReason.PaymentExceedsPurchaseTotal
        "ENTRY_NOT_FOUND" -> FailureReason.EntryNotFound
        "EXCEEDS_RETURNABLE" -> FailureReason.ExceedsReturnableQuantity
        else -> FailureReason.Unexpected(msg ?: "Error")
    }

    private class InsufficientStockMilliException(val availableMilli: Long, val productName: String) : RuntimeException()
    private class DependentTransactionException(val detail: String) : RuntimeException()

    companion object {
        data class ComputedPurchaseLine(
            val taxablePaise: Long,
            val taxPaise: Long,
            val lineTotalPaise: Long,
        )

        /**
         * Exact integer-paise BigDecimal purchase line calculation supporting both
         * tax-exclusive and tax-inclusive GST modes with zero floating-point arithmetic.
         */
        fun computePurchaseLineAmounts(
            quantityMilli: Long,
            purchasePricePaise: Long,
            discountPaise: Long = 0L,
            additionalCostPaise: Long = 0L,
            gstRateBps: Int = 0,
            explicitTaxPaise: Long? = null,
            isTaxInclusive: Boolean = false,
        ): ComputedPurchaseLine {
            val grossLine = BigDecimal.valueOf(quantityMilli)
                .multiply(BigDecimal.valueOf(purchasePricePaise))
                .divide(BigDecimal.valueOf(1_000L), 0, RoundingMode.HALF_UP)
                .longValueExact()
            val netAfterDiscount = (grossLine - discountPaise).coerceAtLeast(0L)
            val baseWithAdditional = (netAfterDiscount + additionalCostPaise).coerceAtLeast(0L)

            if (explicitTaxPaise != null) {
                return if (isTaxInclusive) {
                    val tax = explicitTaxPaise.coerceIn(0L, baseWithAdditional)
                    ComputedPurchaseLine(
                        taxablePaise = baseWithAdditional - tax,
                        taxPaise = tax,
                        lineTotalPaise = baseWithAdditional,
                    )
                } else {
                    val tax = explicitTaxPaise.coerceAtLeast(0L)
                    ComputedPurchaseLine(
                        taxablePaise = baseWithAdditional,
                        taxPaise = tax,
                        lineTotalPaise = baseWithAdditional + tax,
                    )
                }
            }

            if (gstRateBps <= 0) {
                return ComputedPurchaseLine(
                    taxablePaise = baseWithAdditional,
                    taxPaise = 0L,
                    lineTotalPaise = baseWithAdditional,
                )
            }

            return if (isTaxInclusive) {
                val divisor = BigDecimal.valueOf(10_000L + gstRateBps.toLong())
                val taxable = BigDecimal.valueOf(baseWithAdditional)
                    .multiply(BigDecimal.valueOf(10_000L))
                    .divide(divisor, 0, RoundingMode.HALF_UP)
                    .longValueExact()
                val tax = (baseWithAdditional - taxable).coerceAtLeast(0L)
                ComputedPurchaseLine(
                    taxablePaise = taxable,
                    taxPaise = tax,
                    lineTotalPaise = baseWithAdditional,
                )
            } else {
                val tax = BigDecimal.valueOf(baseWithAdditional)
                    .multiply(BigDecimal.valueOf(gstRateBps.toLong()))
                    .divide(BigDecimal.valueOf(10_000L), 0, RoundingMode.HALF_UP)
                    .longValueExact()
                ComputedPurchaseLine(
                    taxablePaise = baseWithAdditional,
                    taxPaise = tax,
                    lineTotalPaise = baseWithAdditional + tax,
                )
            }
        }
    }
}
