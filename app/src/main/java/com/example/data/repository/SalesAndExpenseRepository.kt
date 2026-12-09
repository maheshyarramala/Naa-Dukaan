package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.PosPricingEngine
import com.example.core.QuantityFormatter
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.AccountTransactionEntity
import com.example.data.local.entity.CustomerLedgerEntity
import com.example.data.local.entity.DamagedStockRecordEntity
import com.example.data.local.entity.DefaultExpenseCategories
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.FinancialLedgerEntryEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.SaleItemEntity
import com.example.data.local.entity.SalesExchangeEntity
import com.example.data.local.entity.SalesExchangeItemEntity
import com.example.data.local.entity.SalesReturnEntity
import com.example.data.local.entity.SalesReturnItemEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.entity.VariantStockMovementEntity
import com.example.data.local.model.AccountTxDirection
import com.example.data.local.model.AccountTxSourceType
import com.example.data.local.model.ExpenseCategory
import com.example.data.local.model.FinancialDirection
import com.example.data.local.model.FinancialTransactionType
import com.example.data.local.model.ItemDiscountType
import com.example.data.local.model.LedgerDirection
import com.example.data.local.model.LedgerEntryType
import com.example.data.local.model.PaymentDirection
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.SaleStatus
import com.example.data.local.model.SaleType
import com.example.data.local.model.StockMovementType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class PosCartItemInput(
    val productId: String,
    val quantityMilli: Long,
    val unitPriceOverridePaise: Long? = null,
    val manualUnitPricePaise: Long? = null,
    val itemDiscountType: ItemDiscountType = ItemDiscountType.NONE,
    val itemDiscountValuePaise: Long = 0L,
    val itemDiscountPercentBps: Int = 0,
    val variantId: String? = null,
)

data class PosPaymentSplitInput(
    val paymentMethod: PaymentMethod,
    val amountPaise: Long,
    val referenceNumber: String = "",
)

data class PosSaleRequest(
    val items: List<PosCartItemInput>,
    val customerId: String? = null,
    val discountPaise: Long = 0L,
    val paymentSplits: List<PosPaymentSplitInput> = emptyList(),
    val creditAmountPaise: Long = 0L,
    val notes: String = "",
    val stockReason: String = "POS Sale",
    val allowExpiredBatchOverride: Boolean = false,
    val isTaxInclusive: Boolean? = null,
    val allowBelowCostConfirmation: Boolean = false,
    val allowZeroPriceConfirmation: Boolean = false,
    val idempotencyKey: String = UUID.randomUUID().toString(),
)

data class ReturnItemInput(
    val saleItemId: String,
    val returnQuantityMilli: Long,
    val isResalable: Boolean = true,
    val conditionNotes: String = "",
)

data class SalesReturnRequest(
    val saleId: String,
    val items: List<ReturnItemInput>,
    val refundMethod: PaymentMethod = PaymentMethod.CASH,
    val reason: String,
    val notes: String = "",
    val idempotencyKey: String = UUID.randomUUID().toString(),
)

data class ExchangeItemInput(
    val originalSaleItemId: String,
    val returnQuantityMilli: Long,
    val replacementProductId: String,
    val replacementVariantId: String? = null,
    val replacementQuantityMilli: Long = returnQuantityMilli,
    val replacementUnitPriceOverridePaise: Long? = null,
    val returnedItemResalable: Boolean = true,
    val conditionNotes: String = "",
)

data class SalesExchangeRequest(
    val originalSaleId: String,
    val items: List<ExchangeItemInput>,
    val settlementMethod: PaymentMethod = PaymentMethod.CASH,
    val chargeDifferenceToCredit: Boolean = false,
    val reason: String,
    val notes: String = "",
    val idempotencyKey: String = UUID.randomUUID().toString(),
)

data class SalesExchangeWithItems(
    val exchange: SalesExchangeEntity,
    val items: List<SalesExchangeItemEntity>,
)

data class SaleWithDetails(
    val sale: SaleEntity,
    val items: List<SaleItemEntity>,
    val payments: List<PaymentEntity>,
    val returns: List<SalesReturnEntity>,
    val returnItems: List<SalesReturnItemEntity> = emptyList(),
    val exchanges: List<SalesExchangeWithItems> = emptyList(),
)

class SalesAndExpenseRepository(private val db: NaaKiranaDatabase) {
    private val saleDao = db.saleDao()
    private val saleItemDao = db.saleItemDao()
    private val paymentDao = db.paymentDao()
    private val salesReturnDao = db.salesReturnDao()
    private val salesExchangeDao = db.salesExchangeDao()
    private val damagedStockDao = db.damagedStockDao()
    private val expenseDao = db.expenseDao()
    private val productDao = db.productDao()
    private val variantDao = db.productVariantDao()
    private val variantMovementDao = db.variantStockMovementDao()
    private val movementDao = db.stockMovementDao()
    private val customerDao = db.customerDao()
    private val ledgerDao = db.customerLedgerDao()
    private val settingsDao = db.appSettingsDao()
    private val accountDao = db.financialAccountDao()
    private val accountTxDao = db.accountTransactionDao()
    private val financialLedgerDao = db.financialLedgerDao()

    fun observeSalesTotalSince(sinceMillis: Long): Flow<Long> =
        saleDao.observeSalesTotalSince(sinceMillis)

    fun observeReturnsTotalSince(sinceMillis: Long): Flow<Long> =
        salesReturnDao.observeReturnsTotalSince(sinceMillis)

    fun observeRecentSales(sinceMillis: Long = 0L, limit: Int = 25): Flow<List<SaleEntity>> =
        saleDao.observeRecentSales(sinceMillis, limit)

    fun observeAllSales(): Flow<List<SaleEntity>> =
        saleDao.observeAllSales()

    fun observeAllSaleItems(): Flow<List<SaleItemEntity>> =
        saleItemDao.observeAllSaleItems()

    fun observeAllReturns(): Flow<List<SalesReturnEntity>> =
        salesReturnDao.observeAllReturns()

    fun observeAllExchanges(): Flow<List<SalesExchangeEntity>> =
        salesExchangeDao.observeAllExchanges()

    fun observeAllExchangeItems(): Flow<List<SalesExchangeItemEntity>> =
        salesExchangeDao.observeAllExchangeItems()

    fun observeAllDamagedStockRecords(): Flow<List<DamagedStockRecordEntity>> =
        damagedStockDao.observeAllDamagedRecords()

    fun observeSaleDetail(saleId: String): Flow<SaleWithDetails?> {
        val coreFlow = combine(
            saleDao.observeSaleById(saleId),
            saleItemDao.observeItemsForSale(saleId),
            paymentDao.observePaymentsForSale(saleId),
            salesReturnDao.observeReturnsForSale(saleId),
        ) { sale, items, payments, returns ->
            Triple(sale, items, payments to returns)
        }
        val extraFlow = combine(
            salesReturnDao.observeReturnItemsForSale(saleId),
            salesExchangeDao.observeExchangesForSale(saleId),
            salesExchangeDao.observeExchangeItemsForSale(saleId),
        ) { returnItems, exchanges, exchangeItems ->
            val itemsByExchange = exchangeItems.groupBy { it.exchangeId }
            val exchangesWithItems = exchanges.map { ex ->
                SalesExchangeWithItems(ex, itemsByExchange[ex.id].orEmpty())
            }
            returnItems to exchangesWithItems
        }
        return combine(coreFlow, extraFlow) { (sale, items, payRet), (returnItems, exchanges) ->
            sale?.let {
                SaleWithDetails(
                    sale = it,
                    items = items,
                    payments = payRet.first,
                    returns = payRet.second,
                    returnItems = returnItems,
                    exchanges = exchanges,
                )
            }
        }
    }

    suspend fun getSaleWithDetailsOnce(saleId: String): SaleWithDetails? {
        val sale = saleDao.getSaleById(saleId) ?: return null
        val items = saleItemDao.getItemsForSaleOnce(saleId)
        val payments = paymentDao.getPaymentsForSaleOnce(saleId)
        val returns = salesReturnDao.getReturnsForSaleOnce(saleId)
        val returnItems = salesReturnDao.getReturnItemsForSaleOnce(saleId)
        val exchanges = salesExchangeDao.getExchangesForSaleOnce(saleId).map { ex ->
            SalesExchangeWithItems(ex, salesExchangeDao.getItemsForExchangeOnce(ex.id))
        }
        return SaleWithDetails(
            sale = sale,
            items = items,
            payments = payments,
            returns = returns,
            returnItems = returnItems,
            exchanges = exchanges,
        )
    }

    fun observeTotalExpensesSince(sinceMillis: Long): Flow<Long> =
        expenseDao.observeTotalExpensesSince(sinceMillis)

    fun observeRecentExpenses(sinceMillis: Long = 0L, limit: Int = 25): Flow<List<ExpenseEntity>> =
        expenseDao.observeRecentExpenses(sinceMillis, limit)

    /**
     * Phase 2 full atomic multi-item POS checkout:
     * - Exact integer/BigDecimal math for quantities (milli-units), GST (bps), discount, and split payments.
     * - Prevents negative stock unless explicitly allowed in Settings.
     * - Prevents duplicate submissions via unique idempotencyKey.
     * - Updates stock, creates StockMovementEntity (SALE), SaleEntity, SaleItemEntity, PaymentEntity,
     *   and CustomerLedgerEntity (for any credit portion) inside one Room transaction.
     */
    suspend fun createPosSale(request: PosSaleRequest): OperationResult<SaleWithDetails> {
        if (request.items.isEmpty()) return OperationResult.Error(FailureReason.EmptyCart)
        if (request.items.any { it.quantityMilli <= 0L }) {
            return OperationResult.Error(FailureReason.InvalidQuantity)
        }
        if (request.discountPaise < 0L || request.creditAmountPaise < 0L) {
            return OperationResult.Error(FailureReason.InvalidAmount)
        }
        if (request.creditAmountPaise > 0L && request.customerId.isNullOrBlank()) {
            return OperationResult.Error(FailureReason.CustomerNotFound)
        }
        if (request.paymentSplits.any { it.amountPaise < 0L || (it.amountPaise > 0L && it.paymentMethod == PaymentMethod.NONE) }) {
            return OperationResult.Error(FailureReason.InvalidSplitPayment)
        }

        return try {
            val savedDetails = db.withTransaction {
                createPosSaleInternal(request)
            }
            OperationResult.Success(savedDetails)
        } catch (e: ExpiredBatchAllocationException) {
            OperationResult.Error(
                FailureReason.ExpiredBatchRequiresOverride(
                    productName = e.productName,
                    batchCode = e.batchCode,
                    expiryDate = e.expiryDate,
                )
            )
        } catch (e: PriceExceedsMrpException) {
            OperationResult.Error(
                FailureReason.PriceExceedsMrp(
                    productName = e.productName,
                    enteredPricePaise = e.enteredPricePaise,
                    mrpPaise = e.mrpPaise,
                )
            )
        } catch (e: MrpRequiredForManualPricingException) {
            OperationResult.Error(FailureReason.MrpRequiredForManualPricing(e.productName))
        } catch (e: ItemDiscountExceedsPriceException) {
            OperationResult.Error(FailureReason.ItemDiscountExceedsPrice(e.productName))
        } catch (e: BelowCostRequiresConfirmationException) {
            OperationResult.Error(
                FailureReason.BelowCostRequiresConfirmation(
                    productName = e.productName,
                    finalUnitPricePaise = e.finalUnitPricePaise,
                    unitCostPaise = e.unitCostPaise,
                )
            )
        } catch (e: ZeroPriceRequiresConfirmationException) {
            OperationResult.Error(FailureReason.ZeroPriceRequiresConfirmation(e.productName))
        } catch (e: InsufficientStockMilliException) {
            OperationResult.Error(FailureReason.InsufficientStockMilli(e.availableMilli, e.productName))
        } catch (e: IllegalStateException) {
            when (e.message) {
                "DUPLICATE_SUBMISSION" -> OperationResult.Error(FailureReason.DuplicateSubmission)
                "CUSTOMER_NOT_FOUND" -> OperationResult.Error(FailureReason.CustomerNotFound)
                "PRODUCT_NOT_FOUND" -> OperationResult.Error(FailureReason.ProductNotFound)
                "VARIANT_REQUIRED" -> OperationResult.Error(FailureReason.VariantRequired)
                "VARIANT_NOT_FOUND" -> OperationResult.Error(FailureReason.VariantNotFound)
                "VARIANT_INACTIVE" -> OperationResult.Error(FailureReason.VariantInactive)
                "DISCOUNT_EXCEEDS_SUBTOTAL" -> OperationResult.Error(FailureReason.DiscountExceedsSubtotal)
                "INVALID_SPLIT_PAYMENT" -> OperationResult.Error(FailureReason.InvalidSplitPayment)
                "INVALID_AMOUNT" -> OperationResult.Error(FailureReason.InvalidAmount)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    /**
     * Phase 6.1 atomic Sale edit:
     * - Blocks editing if the sale is already cancelled or has dependent sales returns.
     * - Inside ONE Room transaction, reverses the original sale completely (restoring FEFO batches,
     *   stock, customer credit ledger, split payment accounts, and financial ledger) and creates
     *   the revised replacement sale cleanly with audit linkage.
     */
    suspend fun editSaleSafely(
        originalSaleId: String,
        replacementRequest: PosSaleRequest,
        editReason: String = "Edited",
    ): OperationResult<SaleWithDetails> {
        if (replacementRequest.items.isEmpty()) return OperationResult.Error(FailureReason.EmptyCart)
        if (replacementRequest.items.any { it.quantityMilli <= 0L }) {
            return OperationResult.Error(FailureReason.InvalidQuantity)
        }
        if (replacementRequest.discountPaise < 0L || replacementRequest.creditAmountPaise < 0L) {
            return OperationResult.Error(FailureReason.InvalidAmount)
        }
        if (replacementRequest.creditAmountPaise > 0L && replacementRequest.customerId.isNullOrBlank()) {
            return OperationResult.Error(FailureReason.CustomerNotFound)
        }
        if (replacementRequest.paymentSplits.any { it.amountPaise < 0L || (it.amountPaise > 0L && it.paymentMethod == PaymentMethod.NONE) }) {
            return OperationResult.Error(FailureReason.InvalidSplitPayment)
        }

        return try {
            val savedDetails = db.withTransaction {
                val orig = saleDao.getSaleById(originalSaleId)
                    ?: throw IllegalStateException("SALE_NOT_FOUND")
                if (orig.status == SaleStatus.CANCELLED) {
                    throw IllegalStateException("SALE_CANCELLED")
                }
                val returns = salesReturnDao.getReturnsForSaleOnce(orig.id)
                if (returns.isNotEmpty()) {
                    throw DependentTransactionException(
                        "Cannot edit ${orig.invoiceNumber}: ${returns.size} sales return(s) already exist. Use Sales Return or Cancel Sale instead."
                    )
                }
                val exchangeCount = salesExchangeDao.countExchangesForSale(orig.id)
                if (exchangeCount > 0) {
                    throw DependentTransactionException(
                        "Cannot edit ${orig.invoiceNumber}: $exchangeCount size/colour exchange(s) already exist on this invoice."
                    )
                }

                // 1. Reverse original sale (restores exact FEFO batches, stock, customer credit & split payments)
                val cancelReason = if (editReason.isBlank()) "Edited" else editReason.trim()
                cancelOrReverseSaleInternal(orig.id, cancelReason)

                // 2. Post replacement sale atomically with audit link in notes
                val auditPrefix = "Edited from ${orig.invoiceNumber}"
                val mergedNotes = if (replacementRequest.notes.isBlank()) {
                    auditPrefix
                } else {
                    "$auditPrefix • ${replacementRequest.notes.trim()}"
                }
                val replacement = createPosSaleInternal(
                    replacementRequest.copy(notes = mergedNotes)
                )

                // 3. Link replacement invoice number back onto cancelled original sale notes for full audit trail
                val cancelledOrig = saleDao.getSaleById(orig.id)
                if (cancelledOrig != null) {
                    saleDao.updateSale(
                        cancelledOrig.copy(
                            notes = "${cancelledOrig.notes} | Replaced by ${replacement.sale.invoiceNumber}",
                            updatedAt = System.currentTimeMillis(),
                        )
                    )
                }
                replacement
            }
            OperationResult.Success(savedDetails)
        } catch (e: DependentTransactionException) {
            OperationResult.Error(FailureReason.DependentTransactionsExist(e.detail))
        } catch (e: ExpiredBatchAllocationException) {
            OperationResult.Error(
                FailureReason.ExpiredBatchRequiresOverride(
                    productName = e.productName,
                    batchCode = e.batchCode,
                    expiryDate = e.expiryDate,
                )
            )
        } catch (e: PriceExceedsMrpException) {
            OperationResult.Error(
                FailureReason.PriceExceedsMrp(
                    productName = e.productName,
                    enteredPricePaise = e.enteredPricePaise,
                    mrpPaise = e.mrpPaise,
                )
            )
        } catch (e: MrpRequiredForManualPricingException) {
            OperationResult.Error(FailureReason.MrpRequiredForManualPricing(e.productName))
        } catch (e: ItemDiscountExceedsPriceException) {
            OperationResult.Error(FailureReason.ItemDiscountExceedsPrice(e.productName))
        } catch (e: BelowCostRequiresConfirmationException) {
            OperationResult.Error(
                FailureReason.BelowCostRequiresConfirmation(
                    productName = e.productName,
                    finalUnitPricePaise = e.finalUnitPricePaise,
                    unitCostPaise = e.unitCostPaise,
                )
            )
        } catch (e: ZeroPriceRequiresConfirmationException) {
            OperationResult.Error(FailureReason.ZeroPriceRequiresConfirmation(e.productName))
        } catch (e: InsufficientStockMilliException) {
            OperationResult.Error(FailureReason.InsufficientStockMilli(e.availableMilli, e.productName))
        } catch (e: IllegalStateException) {
            when (e.message) {
                "SALE_NOT_FOUND" -> OperationResult.Error(FailureReason.SaleNotFound)
                "SALE_CANCELLED" -> OperationResult.Error(FailureReason.SaleAlreadyCancelled)
                "DUPLICATE_SUBMISSION" -> OperationResult.Error(FailureReason.DuplicateSubmission)
                "CUSTOMER_NOT_FOUND" -> OperationResult.Error(FailureReason.CustomerNotFound)
                "PRODUCT_NOT_FOUND" -> OperationResult.Error(FailureReason.ProductNotFound)
                "VARIANT_REQUIRED" -> OperationResult.Error(FailureReason.VariantRequired)
                "VARIANT_NOT_FOUND" -> OperationResult.Error(FailureReason.VariantNotFound)
                "VARIANT_INACTIVE" -> OperationResult.Error(FailureReason.VariantInactive)
                "DISCOUNT_EXCEEDS_SUBTOTAL" -> OperationResult.Error(FailureReason.DiscountExceedsSubtotal)
                "INVALID_SPLIT_PAYMENT" -> OperationResult.Error(FailureReason.InvalidSplitPayment)
                "INVALID_AMOUNT" -> OperationResult.Error(FailureReason.InvalidAmount)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    private suspend fun createPosSaleInternal(request: PosSaleRequest): SaleWithDetails {
                if (saleDao.findByIdempotencyKey(request.idempotencyKey) != null) {
                    throw IllegalStateException("DUPLICATE_SUBMISSION")
                }

                val now = System.currentTimeMillis()
                val settings = settingsDao.getSettingsOnce()
                val allowNegative = settings?.allowNegativeStock ?: false
                val isTaxInclusive = request.isTaxInclusive ?: settings?.isTaxInclusivePricing ?: false

                var customerName = ""
                if (!request.customerId.isNullOrBlank()) {
                    val customer = customerDao.getCustomerById(request.customerId)
                        ?: throw IllegalStateException("CUSTOMER_NOT_FOUND")
                    customerName = customer.name
                }

                val saleId = UUID.randomUUID().toString()
                val dateKey = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now))
                val prefix = "NK-$dateKey-"
                val seq = saleDao.countInvoicesWithPrefix("$prefix%") + 1
                val invoiceNumber = "$prefix${seq.toString().padStart(4, '0')}"

                // First pass: resolve products & variants and validate aggregated stock before mutating anything
                data class ResolvedCartLine(
                    val input: PosCartItemInput,
                    val product: com.example.data.local.entity.ProductEntity,
                    val variant: ProductVariantEntity?,
                )

                val resolvedItems = mutableListOf<ResolvedCartLine>()
                val totalQtyByVariant = linkedMapOf<String, Long>()
                val totalQtyByLegacyProduct = linkedMapOf<String, Long>()
                val variantCache = linkedMapOf<String, ProductVariantEntity>()

                for (item in request.items) {
                    val product = productDao.getProductById(item.productId)
                        ?: throw IllegalStateException("PRODUCT_NOT_FOUND")
                    val hasVariants = product.hasVariants || variantDao.countActiveVariantsForProduct(product.id) > 0

                    val resolvedVariant: ProductVariantEntity? = if (!item.variantId.isNullOrBlank()) {
                        val v = variantCache.getOrPut(item.variantId) {
                            variantDao.getVariantById(item.variantId)
                                ?: throw IllegalStateException("VARIANT_NOT_FOUND")
                        }
                        if (v.productId != product.id) {
                            throw IllegalStateException("VARIANT_NOT_FOUND")
                        }
                        if (!v.isActive) {
                            throw IllegalStateException("VARIANT_INACTIVE")
                        }
                        totalQtyByVariant[v.id] = (totalQtyByVariant[v.id] ?: 0L) + item.quantityMilli
                        v
                    } else if (hasVariants) {
                        throw IllegalStateException("VARIANT_REQUIRED")
                    } else {
                        totalQtyByLegacyProduct[product.id] = (totalQtyByLegacyProduct[product.id] ?: 0L) + item.quantityMilli
                        null
                    }
                    resolvedItems.add(ResolvedCartLine(item, product, resolvedVariant))
                }

                // Strictly block negative stock for clothing variants (even if legacy allowNegativeStock is toggled)
                for ((variantId, reqQtyMilli) in totalQtyByVariant) {
                    val v = variantCache[variantId] ?: variantDao.getVariantById(variantId)
                        ?: throw IllegalStateException("VARIANT_NOT_FOUND")
                    if (v.availableQuantityMilli < reqQtyMilli) {
                        val prodName = productDao.getProductById(v.productId)?.name.orEmpty()
                        throw InsufficientStockMilliException(
                            v.availableQuantityMilli,
                            if (prodName.isNotBlank()) "$prodName (${v.variantLabel})" else v.variantLabel,
                        )
                    }
                }

                for ((productId, reqQtyMilli) in totalQtyByLegacyProduct) {
                    val product = productDao.getProductById(productId)
                        ?: throw IllegalStateException("PRODUCT_NOT_FOUND")
                    if (!allowNegative && product.availableQuantityMilli < reqQtyMilli) {
                        throw InsufficientStockMilliException(product.availableQuantityMilli, product.name)
                    }
                }

                // Second pass: allocate cost & MRP (variant-level for clothing, FEFO batch for legacy products)
                // and validate item-wise manual pricing, MRP, discounts & confirmations
                data class EvaluatedLine(
                    val input: PosCartItemInput,
                    val product: com.example.data.local.entity.ProductEntity,
                    val variant: ProductVariantEntity?,
                    val unitCostPaise: Long,
                    val pricing: PosPricingEngine.ItemPricingResult,
                )

                val evaluatedLines = mutableListOf<EvaluatedLine>()
                var totalQuantityMilli = 0L

                for (resolved in resolvedItems) {
                    val item = resolved.input
                    val product = resolved.product
                    val variant = resolved.variant
                    val displayName = if (variant != null) "${product.name} (${variant.variantLabel})" else product.name

                    val regularPricePaise: Long
                    val actualUnitCostPaise: Long
                    val applicableMrpPaise: Long?

                    if (variant != null) {
                        regularPricePaise = variant.sellingPricePaise
                        actualUnitCostPaise = variant.purchasePricePaise
                        applicableMrpPaise = variant.mrpPaise ?: product.mrpPaise
                    } else {
                        val alloc = BatchHelper.allocateFefoInTx(
                            db = db,
                            productId = product.id,
                            productName = product.name,
                            fallbackUnitCostPaise = product.purchasePricePaise,
                            requestedQtyMilli = item.quantityMilli,
                            allowExpiredOverride = request.allowExpiredBatchOverride,
                            referenceSaleId = saleId,
                            now = now,
                            productMrpPaise = product.mrpPaise,
                        )
                        regularPricePaise = product.sellingPricePaise
                        actualUnitCostPaise = alloc.weightedUnitCostPaise
                        applicableMrpPaise = alloc.applicableMrpPaise
                    }

                    val manualUnitPrice = item.manualUnitPricePaise
                        ?: item.unitPriceOverridePaise
                        ?: regularPricePaise

                    val pricing = PosPricingEngine.evaluateItem(
                        PosPricingEngine.ItemPricingInput(
                            regularUnitPricePaise = regularPricePaise,
                            manualUnitPricePaise = manualUnitPrice,
                            discountType = item.itemDiscountType,
                            fixedDiscountUnitPaise = item.itemDiscountValuePaise,
                            discountPercentBps = item.itemDiscountPercentBps,
                            quantityMilli = item.quantityMilli,
                            actualBatchUnitCostPaise = actualUnitCostPaise,
                            applicableMrpPaise = applicableMrpPaise,
                            gstRateBps = product.gstRateBps,
                            isTaxInclusive = isTaxInclusive,
                        )
                    )

                    when (pricing.validationIssue) {
                        null -> Unit
                        PosPricingEngine.ValidationIssue.NEGATIVE_PRICE,
                        PosPricingEngine.ValidationIssue.NEGATIVE_DISCOUNT,
                        PosPricingEngine.ValidationIssue.INVALID_PERCENTAGE,
                        -> throw IllegalStateException("INVALID_AMOUNT")
                        PosPricingEngine.ValidationIssue.EXCEEDS_MRP -> throw PriceExceedsMrpException(
                            productName = displayName,
                            enteredPricePaise = manualUnitPrice,
                            mrpPaise = pricing.applicableMrpPaise ?: 0L,
                        )
                        PosPricingEngine.ValidationIssue.MRP_REQUIRED_FOR_INCREASE ->
                            throw MrpRequiredForManualPricingException(displayName)
                        PosPricingEngine.ValidationIssue.DISCOUNT_EXCEEDS_PRICE ->
                            throw ItemDiscountExceedsPriceException(displayName)
                    }

                    if (pricing.isZeroPrice && !request.allowZeroPriceConfirmation) {
                        throw ZeroPriceRequiresConfirmationException(displayName)
                    }
                    if (pricing.isBelowCost && !pricing.isZeroPrice && !request.allowBelowCostConfirmation) {
                        throw BelowCostRequiresConfirmationException(
                            productName = displayName,
                            finalUnitPricePaise = pricing.finalUnitPricePaise,
                            unitCostPaise = actualUnitCostPaise,
                        )
                    }

                    totalQuantityMilli += item.quantityMilli
                    evaluatedLines.add(EvaluatedLine(item, product, variant, actualUnitCostPaise, pricing))
                }

                val subtotalAfterItemDiscounts = evaluatedLines.sumOf { it.pricing.netLineAfterItemDiscountPaise }
                if (request.discountPaise > subtotalAfterItemDiscounts) {
                    throw IllegalStateException("DISCOUNT_EXCEEDS_SUBTOTAL")
                }

                val bill = PosPricingEngine.computeBill(
                    items = evaluatedLines.map { it.pricing to it.product.gstRateBps },
                    billDiscountPaise = request.discountPaise,
                    isTaxInclusive = isTaxInclusive,
                )

                val grandTotalPaise = bill.grandTotalPaise
                if (grandTotalPaise < 0L || (grandTotalPaise == 0L && !request.allowZeroPriceConfirmation)) {
                    throw IllegalStateException("INVALID_AMOUNT")
                }

                val saleItems = evaluatedLines.mapIndexed { idx, line ->
                    val breakdown = bill.lineBreakdowns[idx]
                    val pricing = line.pricing
                    val product = line.product
                    val variant = line.variant
                    SaleItemEntity(
                        saleId = saleId,
                        productId = product.id,
                        productNameSnapshot = product.name,
                        productTeluguNameSnapshot = product.teluguName,
                        unit = product.unit,
                        unitPricePaise = pricing.finalUnitPricePaise,
                        regularUnitPricePaise = pricing.regularUnitPricePaise,
                        manualUnitPricePaise = pricing.manualUnitPricePaise,
                        itemDiscountType = pricing.discountType,
                        itemDiscountPercentBps = pricing.discountPercentBps,
                        itemDiscountUnitPaise = pricing.unitDiscountPaise,
                        itemDiscountLinePaise = pricing.itemDiscountLinePaise,
                        mrpSnapshotPaise = pricing.applicableMrpPaise,
                        isTaxInclusive = isTaxInclusive,
                        belowCostConfirmed = pricing.isBelowCost,
                        purchasePriceSnapshotPaise = line.unitCostPaise,
                        quantityMilli = line.input.quantityMilli,
                        returnedQuantityMilli = 0L,
                        gstRateBps = product.gstRateBps,
                        taxPaise = breakdown.taxPaise,
                        lineTotalPaise = breakdown.lineTotalPaise,
                        variantId = variant?.id,
                        variantSkuSnapshot = variant?.sku.orEmpty(),
                        sizeLabelSnapshot = variant?.sizeLabel.orEmpty(),
                        colorNameSnapshot = variant?.colorName.orEmpty(),
                        colorHexSnapshot = variant?.colorHex.orEmpty(),
                        variantBarcodeSnapshot = variant?.barcode.orEmpty(),
                        exchangedQuantityMilli = 0L,
                    )
                }

                val validSplits = request.paymentSplits.filter { it.amountPaise > 0L }
                val paidTotalPaise = validSplits.sumOf { it.amountPaise }
                if (paidTotalPaise + request.creditAmountPaise != grandTotalPaise) {
                    throw IllegalStateException("INVALID_SPLIT_PAYMENT")
                }

                val saleType = when {
                    grandTotalPaise == 0L -> SaleType.CASH_SALE
                    request.creditAmountPaise == grandTotalPaise -> SaleType.CREDIT_SALE
                    request.creditAmountPaise > 0L || validSplits.size > 1 -> SaleType.SPLIT_SALE
                    else -> SaleType.CASH_SALE
                }
                val primaryMethod = validSplits.maxByOrNull { it.amountPaise }?.paymentMethod ?: PaymentMethod.NONE

                // Build concise description
                val summaryDesc = buildString {
                    append(invoiceNumber)
                    if (saleItems.isNotEmpty()) {
                        append(" • ")
                        append(saleItems.first().productNameSnapshot)
                        if (saleItems.first().variantDisplayLabel.isNotBlank()) {
                            append(" (")
                            append(saleItems.first().variantDisplayLabel)
                            append(")")
                        }
                        if (saleItems.size > 1) {
                            append(" +${saleItems.size - 1}")
                        }
                    }
                }

                val firstItem = saleItems.firstOrNull()
                val sale = SaleEntity(
                    id = saleId,
                    invoiceNumber = invoiceNumber,
                    customerId = request.customerId,
                    customerNameSnapshot = customerName,
                    productId = if (saleItems.size == 1) firstItem?.productId else null,
                    productNameSnapshot = if (saleItems.size == 1) firstItem?.productNameSnapshot ?: "" else summaryDesc,
                    quantityMilli = totalQuantityMilli,
                    subtotalPaise = bill.grossSubtotalPaise,
                    itemDiscountTotalPaise = bill.itemDiscountTotalPaise,
                    discountPaise = bill.billDiscountPaise,
                    taxPaise = bill.totalTaxPaise,
                    isTaxInclusive = isTaxInclusive,
                    totalAmountPaise = grandTotalPaise,
                    paidAmountPaise = paidTotalPaise,
                    creditAmountPaise = request.creditAmountPaise,
                    saleType = saleType,
                    paymentMethod = primaryMethod,
                    status = SaleStatus.COMPLETED,
                    description = summaryDesc,
                    notes = request.notes.trim(),
                    idempotencyKey = request.idempotencyKey,
                    saleTimestamp = now,
                    createdAt = now,
                    updatedAt = now,
                )

                // Insert Sale + Items
                saleDao.insertSale(sale)
                saleItemDao.insertItems(saleItems)

                // Deduct variant stock & record VariantStockMovementEntity + reconciled parent StockMovementEntity
                val touchedVariantProducts = LinkedHashSet<String>()
                for ((variantId, reqQtyMilli) in totalQtyByVariant) {
                    val variant = variantDao.getVariantById(variantId)!!
                    val prevVarMilli = variant.availableQuantityMilli
                    val newVarMilli = (prevVarMilli - reqQtyMilli).coerceAtLeast(0L)
                    variantDao.updateStock(variant.id, newVarMilli, now)
                    variantMovementDao.insert(
                        VariantStockMovementEntity(
                            variantId = variant.id,
                            productId = variant.productId,
                            movementType = StockMovementType.SALE,
                            quantityDeltaMilli = -reqQtyMilli,
                            previousStockMilli = prevVarMilli,
                            newStockMilli = newVarMilli,
                            referenceTransactionId = saleId,
                            reason = "${request.stockReason} ($invoiceNumber)",
                            notes = customerName,
                            timestamp = now,
                        )
                    )
                    val product = productDao.getProductById(variant.productId)
                    if (product != null) {
                        val prevProdMilli = product.availableQuantityMilli
                        val newProdMilli = (prevProdMilli - reqQtyMilli).coerceAtLeast(0L)
                        productDao.updateQuantityMilli(product.id, newProdMilli, now)
                        movementDao.insertMovement(
                            StockMovementEntity(
                                productId = product.id,
                                movementType = StockMovementType.SALE,
                                quantityDeltaMilli = -reqQtyMilli,
                                previousStockMilli = prevProdMilli,
                                newStockMilli = newProdMilli,
                                referenceTransactionId = saleId,
                                reason = "${request.stockReason} ($invoiceNumber)",
                                notes = customerName,
                                timestamp = now,
                                variantId = variant.id,
                                variantLabelSnapshot = variant.variantLabel,
                            )
                        )
                        touchedVariantProducts.add(product.id)
                    }
                }
                // Reconcile parent stock strictly to SUM(active variants)
                for (productId in touchedVariantProducts) {
                    val reconciledStock = variantDao.getTotalActiveStockMilliForProduct(productId)
                    productDao.updateQuantityMilli(productId, reconciledStock, now)
                }

                // Deduct stock & record StockMovements for legacy non-variant products
                for ((productId, reqQtyMilli) in totalQtyByLegacyProduct) {
                    val product = productDao.getProductById(productId)!!
                    val prevMilli = product.availableQuantityMilli
                    val newMilli = prevMilli - reqQtyMilli
                    productDao.updateQuantityMilli(productId, newMilli, now)
                    movementDao.insertMovement(
                        StockMovementEntity(
                            productId = productId,
                            movementType = StockMovementType.SALE,
                            quantityDeltaMilli = -reqQtyMilli,
                            previousStockMilli = prevMilli,
                            newStockMilli = newMilli,
                            referenceTransactionId = saleId,
                            reason = "${request.stockReason} ($invoiceNumber)",
                            notes = customerName,
                            timestamp = now,
                        )
                    )
                }

                // Insert Payments for each paid split
                val paymentEntities = validSplits.map { split ->
                    PaymentEntity(
                        saleId = saleId,
                        customerId = request.customerId,
                        paymentMethod = split.paymentMethod,
                        amountPaise = split.amountPaise,
                        direction = PaymentDirection.INFLOW,
                        referenceNumber = split.referenceNumber.trim(),
                        notes = invoiceNumber,
                        timestamp = now,
                    )
                }
                if (paymentEntities.isNotEmpty()) {
                    paymentDao.insertPayments(paymentEntities)
                    accountDao.insertSeeds(DefaultFinancialAccounts.seedList)
                    paymentEntities.forEach { p ->
                        val accId = DefaultFinancialAccounts.accountIdForPaymentMethod(p.paymentMethod)
                        accountTxDao.insertTransaction(
                            AccountTransactionEntity(
                                accountId = accId,
                                direction = AccountTxDirection.INFLOW,
                                amountPaise = p.amountPaise,
                                sourceType = AccountTxSourceType.SALE_PAYMENT,
                                sourceId = saleId,
                                description = summaryDesc,
                                referenceNumber = p.referenceNumber,
                                idempotencyKey = "atx_sale_${p.id}",
                                timestamp = now,
                                createdAt = now,
                            )
                        )
                    }
                }

                financialLedgerDao.insertEntry(
                    FinancialLedgerEntryEntity(
                        transactionType = FinancialTransactionType.SALE,
                        sourceId = saleId,
                        direction = FinancialDirection.CREDIT,
                        amountPaise = grandTotalPaise,
                        paymentMethod = primaryMethod,
                        accountId = if (paidTotalPaise > 0L) DefaultFinancialAccounts.accountIdForPaymentMethod(primaryMethod) else null,
                        partyId = request.customerId,
                        partyName = customerName,
                        description = summaryDesc,
                        idempotencyKey = "fl_sale_$saleId",
                        timestamp = now,
                        createdAt = now,
                    )
                )

                // Insert Customer Credit Ledger entry if creditAmountPaise > 0
                if (request.creditAmountPaise > 0L && !request.customerId.isNullOrBlank()) {
                    ledgerDao.insertEntry(
                        CustomerLedgerEntity(
                            customerId = request.customerId,
                            type = LedgerEntryType.CREDIT_PURCHASE,
                            direction = LedgerDirection.DEBIT,
                            amountPaise = request.creditAmountPaise,
                            description = summaryDesc,
                            paymentMethod = PaymentMethod.NONE,
                            notes = request.notes.trim(),
                            idempotencyKey = "pos_credit_${saleId}",
                            transactionTimestamp = now,
                            createdAt = now,
                        )
                    )
                }

                return SaleWithDetails(
                    sale = sale,
                    items = saleItems,
                    payments = paymentEntities,
                    returns = emptyList(),
                )
    }

    /**
     * Backward-compatible Phase 1 quick sale method (now populating invoiceNumber, SaleItemEntity, and PaymentEntity).
     */
    suspend fun recordSale(
        totalAmountPaise: Long,
        saleType: SaleType,
        paymentMethod: PaymentMethod,
        customerId: String?,
        productId: String?,
        quantity: Double,
        description: String,
        notes: String = "",
        saleStockReason: String,
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): OperationResult<SaleEntity> {
        if (totalAmountPaise <= 0L) return OperationResult.Error(FailureReason.InvalidAmount)
        val qtyMilli = QuantityFormatter.fromLegacyDouble(quantity)
        if (productId != null && qtyMilli <= 0L) {
            return OperationResult.Error(FailureReason.InvalidQuantity)
        }
        if (saleType == SaleType.CREDIT_SALE && customerId == null) {
            return OperationResult.Error(FailureReason.CustomerNotFound)
        }

        return try {
            val savedSale = db.withTransaction {
                if (saleDao.findByIdempotencyKey(idempotencyKey) != null) {
                    throw IllegalStateException("DUPLICATE_SUBMISSION")
                }

                val now = System.currentTimeMillis()
                val allowNegative = settingsDao.getSettingsOnce()?.allowNegativeStock ?: false
                var customerName = ""
                if (customerId != null) {
                    val customer = customerDao.getCustomerById(customerId)
                        ?: throw IllegalStateException("CUSTOMER_NOT_FOUND")
                    customerName = customer.name
                }

                val saleId = UUID.randomUUID().toString()
                val dateKey = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now))
                val prefix = "NK-$dateKey-"
                val seq = saleDao.countInvoicesWithPrefix("$prefix%") + 1
                val invoiceNumber = "$prefix${seq.toString().padStart(4, '0')}"

                var productName = ""
                var unit = com.example.data.local.model.ProductUnit.PIECE
                var unitPrice = totalAmountPaise
                var purchasePrice = 0L
                var productMrp: Long? = null

                if (productId != null) {
                    val product = productDao.getProductById(productId)
                        ?: throw IllegalStateException("PRODUCT_NOT_FOUND")
                    if (!allowNegative && product.availableQuantityMilli < qtyMilli) {
                        throw InsufficientStockException(product.availableQuantity)
                    }
                    val alloc = BatchHelper.allocateFefoInTx(
                        db = db,
                        productId = product.id,
                        productName = product.name,
                        fallbackUnitCostPaise = product.purchasePricePaise,
                        requestedQtyMilli = qtyMilli,
                        allowExpiredOverride = false,
                        referenceSaleId = saleId,
                        now = now,
                        productMrpPaise = product.mrpPaise,
                    )
                    productName = product.name
                    unit = product.unit
                    unitPrice = product.sellingPricePaise
                    purchasePrice = alloc.weightedUnitCostPaise
                    productMrp = alloc.applicableMrpPaise
                    val prevMilli = product.availableQuantityMilli
                    val newMilli = prevMilli - qtyMilli
                    productDao.updateQuantityMilli(product.id, newMilli, now)
                    movementDao.insertMovement(
                        StockMovementEntity(
                            productId = product.id,
                            movementType = StockMovementType.SALE,
                            quantityDeltaMilli = -qtyMilli,
                            previousStockMilli = prevMilli,
                            newStockMilli = newMilli,
                            referenceTransactionId = saleId,
                            reason = saleStockReason,
                            notes = description.trim(),
                            timestamp = now,
                        )
                    )
                }

                val resolvedDesc = when {
                    description.isNotBlank() -> description.trim()
                    productName.isNotBlank() -> productName
                    else -> invoiceNumber
                }
                val paidAmount = if (saleType == SaleType.CREDIT_SALE) 0L else totalAmountPaise
                val creditAmount = if (saleType == SaleType.CREDIT_SALE) totalAmountPaise else 0L

                val sale = SaleEntity(
                    id = saleId,
                    invoiceNumber = invoiceNumber,
                    customerId = customerId,
                    customerNameSnapshot = customerName,
                    productId = productId,
                    productNameSnapshot = productName,
                    quantityMilli = if (productId != null) qtyMilli else 1_000L,
                    subtotalPaise = totalAmountPaise,
                    itemDiscountTotalPaise = 0L,
                    discountPaise = 0L,
                    taxPaise = 0L,
                    isTaxInclusive = false,
                    totalAmountPaise = totalAmountPaise,
                    paidAmountPaise = paidAmount,
                    creditAmountPaise = creditAmount,
                    saleType = saleType,
                    paymentMethod = if (saleType == SaleType.CREDIT_SALE) PaymentMethod.NONE else paymentMethod,
                    status = SaleStatus.COMPLETED,
                    description = resolvedDesc,
                    notes = notes.trim(),
                    idempotencyKey = idempotencyKey,
                    saleTimestamp = now,
                    createdAt = now,
                    updatedAt = now,
                )
                saleDao.insertSale(sale)

                saleItemDao.insertItems(
                    listOf(
                        SaleItemEntity(
                            saleId = saleId,
                            productId = productId,
                            productNameSnapshot = productName.ifBlank { resolvedDesc },
                            unit = unit,
                            unitPricePaise = unitPrice,
                            regularUnitPricePaise = unitPrice,
                            manualUnitPricePaise = unitPrice,
                            mrpSnapshotPaise = productMrp,
                            purchasePriceSnapshotPaise = purchasePrice,
                            quantityMilli = if (productId != null) qtyMilli else 1_000L,
                            lineTotalPaise = totalAmountPaise,
                        )
                    )
                )

                if (paidAmount > 0L && paymentMethod != PaymentMethod.NONE) {
                    val payEntity = PaymentEntity(
                        saleId = saleId,
                        customerId = customerId,
                        paymentMethod = paymentMethod,
                        amountPaise = paidAmount,
                        direction = PaymentDirection.INFLOW,
                        notes = invoiceNumber,
                        timestamp = now,
                    )
                    paymentDao.insertPayment(payEntity)
                    val accId = DefaultFinancialAccounts.accountIdForPaymentMethod(paymentMethod)
                    accountDao.insertSeeds(DefaultFinancialAccounts.seedList)
                    accountTxDao.insertTransaction(
                        AccountTransactionEntity(
                            accountId = accId,
                            direction = AccountTxDirection.INFLOW,
                            amountPaise = paidAmount,
                            sourceType = AccountTxSourceType.SALE_PAYMENT,
                            sourceId = saleId,
                            description = resolvedDesc,
                            idempotencyKey = "atx_sale_${payEntity.id}",
                            timestamp = now,
                            createdAt = now,
                        )
                    )
                }

                financialLedgerDao.insertEntry(
                    FinancialLedgerEntryEntity(
                        transactionType = FinancialTransactionType.SALE,
                        sourceId = saleId,
                        direction = FinancialDirection.CREDIT,
                        amountPaise = totalAmountPaise,
                        paymentMethod = if (saleType == SaleType.CREDIT_SALE) PaymentMethod.NONE else paymentMethod,
                        accountId = if (paidAmount > 0L) DefaultFinancialAccounts.accountIdForPaymentMethod(paymentMethod) else null,
                        partyId = customerId,
                        partyName = customerName,
                        description = resolvedDesc,
                        idempotencyKey = "fl_sale_$saleId",
                        timestamp = now,
                        createdAt = now,
                    )
                )

                if (saleType == SaleType.CREDIT_SALE && customerId != null) {
                    ledgerDao.insertEntry(
                        CustomerLedgerEntity(
                            customerId = customerId,
                            type = LedgerEntryType.CREDIT_PURCHASE,
                            direction = LedgerDirection.DEBIT,
                            amountPaise = totalAmountPaise,
                            description = resolvedDesc,
                            paymentMethod = PaymentMethod.NONE,
                            notes = notes.trim(),
                            idempotencyKey = "sale_$idempotencyKey",
                            transactionTimestamp = now,
                            createdAt = now,
                        )
                    )
                }
                sale
            }
            OperationResult.Success(savedSale)
        } catch (e: ExpiredBatchAllocationException) {
            OperationResult.Error(
                FailureReason.ExpiredBatchRequiresOverride(
                    productName = e.productName,
                    batchCode = e.batchCode,
                    expiryDate = e.expiryDate,
                )
            )
        } catch (e: InsufficientStockException) {
            OperationResult.Error(FailureReason.InsufficientStock(e.available))
        } catch (e: IllegalStateException) {
            when (e.message) {
                "DUPLICATE_SUBMISSION" -> OperationResult.Error(FailureReason.DuplicateSubmission)
                "CUSTOMER_NOT_FOUND" -> OperationResult.Error(FailureReason.CustomerNotFound)
                "PRODUCT_NOT_FOUND" -> OperationResult.Error(FailureReason.ProductNotFound)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    /**
     * Partial or full sales return:
     * - Prevents returning more than sold minus previously returned.
     * - Restores returned stock with SALES_RETURN StockMovementEntity.
     * - Adjusts customer credit ledger if the sale had unreversed credit, and records refund outflow for paid balance.
     */
    suspend fun processSalesReturn(request: SalesReturnRequest): OperationResult<SalesReturnEntity> {
        if (request.reason.isBlank()) return OperationResult.Error(FailureReason.MissingReason)
        val nonZeroItems = request.items.filter { it.returnQuantityMilli > 0L }
        if (nonZeroItems.isEmpty()) return OperationResult.Error(FailureReason.InvalidQuantity)

        return try {
            val savedReturn = db.withTransaction {
                if (salesReturnDao.findByIdempotencyKey(request.idempotencyKey) != null) {
                    throw IllegalStateException("DUPLICATE_SUBMISSION")
                }
                val sale = saleDao.getSaleById(request.saleId)
                    ?: throw IllegalStateException("SALE_NOT_FOUND")
                if (sale.status == SaleStatus.CANCELLED) {
                    throw IllegalStateException("SALE_CANCELLED")
                }

                val now = System.currentTimeMillis()
                val returnId = UUID.randomUUID().toString()
                val dateKey = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now))
                val prefix = "RET-$dateKey-"
                val seq = salesReturnDao.countReturnsWithPrefix("$prefix%") + 1
                val returnNumber = "$prefix${seq.toString().padStart(4, '0')}"

                val existingItems = saleItemDao.getItemsForSaleOnce(sale.id)
                val itemMap = existingItems.associateBy { it.id }

                val returnItems = mutableListOf<SalesReturnItemEntity>()
                var totalRefundPaise = 0L

                for (input in nonZeroItems) {
                    val saleItem = itemMap[input.saleItemId]
                        ?: throw IllegalStateException("ENTRY_NOT_FOUND")
                    if (input.returnQuantityMilli > saleItem.remainingReturnableMilli) {
                        throw IllegalStateException("EXCEEDS_RETURNABLE")
                    }

                    val itemRefund = if (
                        input.returnQuantityMilli == saleItem.quantityMilli &&
                        saleItem.returnedQuantityMilli == 0L &&
                        saleItem.exchangedQuantityMilli == 0L
                    ) {
                        saleItem.lineTotalPaise
                    } else {
                        BigDecimal.valueOf(saleItem.lineTotalPaise)
                            .multiply(BigDecimal.valueOf(input.returnQuantityMilli))
                            .divide(BigDecimal.valueOf(saleItem.quantityMilli), 0, RoundingMode.HALF_UP)
                            .longValueExact()
                    }
                    totalRefundPaise += itemRefund

                    val updatedSaleItem = saleItem.copy(
                        returnedQuantityMilli = saleItem.returnedQuantityMilli + input.returnQuantityMilli
                    )
                    saleItemDao.updateItem(updatedSaleItem)

                    if (input.isResalable) {
                        // Resalable garment: restore exact variant stock (or legacy product stock)
                        if (!saleItem.variantId.isNullOrBlank()) {
                            val variant = variantDao.getVariantById(saleItem.variantId)
                            if (variant != null) {
                                val prevVarMilli = variant.availableQuantityMilli
                                val newVarMilli = prevVarMilli + input.returnQuantityMilli
                                variantDao.updateStock(variant.id, newVarMilli, now)
                                variantMovementDao.insert(
                                    VariantStockMovementEntity(
                                        variantId = variant.id,
                                        productId = variant.productId,
                                        movementType = StockMovementType.SALES_RETURN,
                                        quantityDeltaMilli = input.returnQuantityMilli,
                                        previousStockMilli = prevVarMilli,
                                        newStockMilli = newVarMilli,
                                        referenceTransactionId = returnId,
                                        reason = "${request.reason.trim()} ($returnNumber)",
                                        notes = sale.invoiceNumber,
                                        timestamp = now,
                                    )
                                )
                                val product = productDao.getProductById(variant.productId)
                                if (product != null) {
                                    val prevProdMilli = product.availableQuantityMilli
                                    val reconciled = variantDao.getTotalActiveStockMilliForProduct(product.id)
                                    productDao.updateQuantityMilli(product.id, reconciled, now)
                                    movementDao.insertMovement(
                                        StockMovementEntity(
                                            productId = product.id,
                                            movementType = StockMovementType.SALES_RETURN,
                                            quantityDeltaMilli = input.returnQuantityMilli,
                                            previousStockMilli = prevProdMilli,
                                            newStockMilli = reconciled,
                                            referenceTransactionId = returnId,
                                            reason = "${request.reason.trim()} ($returnNumber)",
                                            notes = sale.invoiceNumber,
                                            timestamp = now,
                                            variantId = variant.id,
                                            variantLabelSnapshot = saleItem.variantDisplayLabel.ifBlank { variant.variantLabel },
                                        )
                                    )
                                }
                            }
                        } else if (saleItem.productId != null) {
                            val product = productDao.getProductById(saleItem.productId)
                            if (product != null) {
                                val prevMilli = product.availableQuantityMilli
                                val newMilli = prevMilli + input.returnQuantityMilli
                                productDao.updateQuantityMilli(product.id, newMilli, now)
                                movementDao.insertMovement(
                                    StockMovementEntity(
                                        productId = product.id,
                                        movementType = StockMovementType.SALES_RETURN,
                                        quantityDeltaMilli = input.returnQuantityMilli,
                                        previousStockMilli = prevMilli,
                                        newStockMilli = newMilli,
                                        referenceTransactionId = returnId,
                                        reason = "${request.reason.trim()} ($returnNumber)",
                                        notes = sale.invoiceNumber,
                                        timestamp = now,
                                    )
                                )
                                BatchHelper.restoreSaleBatchesInTx(
                                    db = db,
                                    productId = product.id,
                                    referenceSaleId = sale.id,
                                    qtyToRestoreMilli = input.returnQuantityMilli,
                                    fallbackUnitCostPaise = saleItem.purchasePriceSnapshotPaise,
                                    reason = "Return $returnNumber",
                                    now = now,
                                )
                            }
                        }
                    } else {
                        // Damaged / non-resalable garment: quarantine in damaged_stock_records; NEVER increase saleable stock!
                        damagedStockDao.insertRecord(
                            DamagedStockRecordEntity(
                                productId = saleItem.productId,
                                variantId = saleItem.variantId,
                                productNameSnapshot = saleItem.productNameSnapshot,
                                sizeLabelSnapshot = saleItem.sizeLabelSnapshot,
                                colorNameSnapshot = saleItem.colorNameSnapshot,
                                skuSnapshot = saleItem.variantSkuSnapshot,
                                quantityMilli = input.returnQuantityMilli,
                                unitCostSnapshotPaise = saleItem.purchasePriceSnapshotPaise,
                                sourceType = "SALES_RETURN",
                                sourceId = returnId,
                                saleId = sale.id,
                                reason = request.reason.trim(),
                                notes = input.conditionNotes.trim().ifBlank { request.notes.trim() },
                                timestamp = now,
                            )
                        )
                    }

                    returnItems.add(
                        SalesReturnItemEntity(
                            salesReturnId = returnId,
                            saleItemId = saleItem.id,
                            productId = saleItem.productId,
                            productNameSnapshot = saleItem.productNameSnapshot,
                            unit = saleItem.unit,
                            unitPricePaise = saleItem.unitPricePaise,
                            returnedQuantityMilli = input.returnQuantityMilli,
                            refundAmountPaise = itemRefund,
                            variantId = saleItem.variantId,
                            variantSkuSnapshot = saleItem.variantSkuSnapshot,
                            sizeLabelSnapshot = saleItem.sizeLabelSnapshot,
                            colorNameSnapshot = saleItem.colorNameSnapshot,
                            colorHexSnapshot = saleItem.colorHexSnapshot,
                            isResalable = input.isResalable,
                            conditionNotes = input.conditionNotes.trim(),
                        )
                    )
                }

                // Allocate refund between credit ledger reversal (up to unadjusted credit) and cash/UPI/Bank refund
                val prevReturnCreditAdjusted = salesReturnDao.getReturnsForSaleOnce(sale.id)
                    .sumOf { it.creditAdjustedPaise }
                val prevExchanges = salesExchangeDao.getExchangesForSaleOnce(sale.id)
                val prevExchangeCreditNet = prevExchanges.sumOf { it.creditAdjustedPaise - it.creditAddedPaise }
                val remainingCredit = (sale.creditAmountPaise - prevReturnCreditAdjusted - prevExchangeCreditNet).coerceAtLeast(0L)
                val creditAdjustPaise = if (!sale.customerId.isNullOrBlank() && remainingCredit > 0L) {
                    minOf(totalRefundPaise, remainingCredit)
                } else 0L
                val cashRefundPaise = (totalRefundPaise - creditAdjustPaise).coerceAtLeast(0L)

                val salesReturn = SalesReturnEntity(
                    id = returnId,
                    returnNumber = returnNumber,
                    saleId = sale.id,
                    invoiceNumberSnapshot = sale.invoiceNumber,
                    customerId = sale.customerId,
                    customerNameSnapshot = sale.customerNameSnapshot,
                    totalRefundPaise = totalRefundPaise,
                    cashOrUpiRefundPaise = cashRefundPaise,
                    creditAdjustedPaise = creditAdjustPaise,
                    refundMethod = request.refundMethod,
                    reason = request.reason.trim(),
                    notes = request.notes.trim(),
                    idempotencyKey = request.idempotencyKey,
                    returnTimestamp = now,
                )
                salesReturnDao.insertReturn(salesReturn)
                salesReturnDao.insertReturnItems(returnItems)

                if (creditAdjustPaise > 0L && !sale.customerId.isNullOrBlank()) {
                    val originalSaleCreditEntry = ledgerDao.findByIdempotencyKey("pos_credit_${sale.id}")
                        ?: ledgerDao.findByIdempotencyKey("sale_${sale.idempotencyKey}")
                    ledgerDao.insertEntry(
                        CustomerLedgerEntity(
                            customerId = sale.customerId,
                            type = LedgerEntryType.ADJUSTMENT,
                            direction = LedgerDirection.CREDIT,
                            amountPaise = creditAdjustPaise,
                            description = "Return $returnNumber (${sale.invoiceNumber})",
                            paymentMethod = PaymentMethod.NONE,
                            relatedEntryId = originalSaleCreditEntry?.id,
                            notes = request.reason.trim(),
                            idempotencyKey = "ret_credit_$returnId",
                            transactionTimestamp = now,
                            createdAt = now,
                        )
                    )
                }

                if (cashRefundPaise > 0L) {
                    val effectiveRefundMethod = if (request.refundMethod == PaymentMethod.NONE) PaymentMethod.CASH else request.refundMethod
                    val refundPay = PaymentEntity(
                        saleId = sale.id,
                        customerId = sale.customerId,
                        paymentMethod = effectiveRefundMethod,
                        amountPaise = cashRefundPaise,
                        direction = PaymentDirection.REFUND_OUTFLOW,
                        notes = "Return $returnNumber",
                        timestamp = now,
                    )
                    paymentDao.insertPayment(refundPay)
                    accountDao.insertSeeds(DefaultFinancialAccounts.seedList)
                    accountTxDao.insertTransaction(
                        AccountTransactionEntity(
                            accountId = DefaultFinancialAccounts.accountIdForPaymentMethod(effectiveRefundMethod),
                            direction = AccountTxDirection.OUTFLOW,
                            amountPaise = cashRefundPaise,
                            sourceType = AccountTxSourceType.SALES_RETURN_REFUND,
                            sourceId = returnId,
                            description = "Return $returnNumber (${sale.invoiceNumber})",
                            idempotencyKey = "atx_sret_$returnId",
                            timestamp = now,
                            createdAt = now,
                        )
                    )
                }

                val resolvedLedgerRefundMethod = if (cashRefundPaise > 0L) {
                    if (request.refundMethod == PaymentMethod.NONE) PaymentMethod.CASH else request.refundMethod
                } else PaymentMethod.NONE
                financialLedgerDao.insertEntry(
                    FinancialLedgerEntryEntity(
                        transactionType = FinancialTransactionType.SALES_RETURN,
                        sourceId = returnId,
                        direction = FinancialDirection.DEBIT,
                        amountPaise = totalRefundPaise,
                        paymentMethod = resolvedLedgerRefundMethod,
                        accountId = if (cashRefundPaise > 0L) DefaultFinancialAccounts.accountIdForPaymentMethod(resolvedLedgerRefundMethod) else null,
                        partyId = sale.customerId,
                        partyName = sale.customerNameSnapshot,
                        description = "Return $returnNumber (${sale.invoiceNumber})",
                        idempotencyKey = "fl_sret_$returnId",
                        timestamp = now,
                        createdAt = now,
                    )
                )

                val refreshedItems = saleItemDao.getItemsForSaleOnce(sale.id)
                val allReturned = refreshedItems.all { it.remainingReturnableMilli == 0L }
                val newStatus = if (allReturned) SaleStatus.FULLY_RETURNED else SaleStatus.PARTIALLY_RETURNED
                saleDao.updateSale(sale.copy(status = newStatus, updatedAt = now))

                salesReturn
            }
            OperationResult.Success(savedReturn)
        } catch (e: IllegalStateException) {
            when (e.message) {
                "DUPLICATE_SUBMISSION" -> OperationResult.Error(FailureReason.DuplicateSubmission)
                "SALE_NOT_FOUND" -> OperationResult.Error(FailureReason.SaleNotFound)
                "SALE_CANCELLED" -> OperationResult.Error(FailureReason.SaleAlreadyCancelled)
                "ENTRY_NOT_FOUND" -> OperationResult.Error(FailureReason.EntryNotFound)
                "EXCEEDS_RETURNABLE" -> OperationResult.Error(FailureReason.ExceedsReturnableQuantity)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    /**
     * Phase 3 atomic Clothing Size & Colour Exchange:
     * - Links directly to the original sale without ever deleting original records.
     * - Validates remaining returnable/exchangeable qty and replacement variant active/stock status.
     * - Restores returned variant if resalable, or quarantines it in damaged_stock_records if damaged.
     * - Deducts replacement variant stock and reconciles parent product stock(s).
     * - Calculates exact integer paise price difference (replacement - returned) and settles:
     *   - > 0: Additional payment (Cash/UPI/Bank/Card) or Customer Credit.
     *   - < 0: Credit adjustment first (if customer has remaining sale credit), then refund outflow.
     *   - == 0: Even exchange with full audit trail and zero monetary transfer.
     * - Prevents duplicate submissions via unique idempotencyKey.
     */
    suspend fun processSalesExchange(request: SalesExchangeRequest): OperationResult<SalesExchangeWithItems> {
        if (request.reason.isBlank()) return OperationResult.Error(FailureReason.MissingReason)
        if (request.items.isEmpty()) return OperationResult.Error(FailureReason.ExchangeRequiresReplacement)
        if (request.items.any { it.returnQuantityMilli <= 0L || it.replacementQuantityMilli <= 0L }) {
            return OperationResult.Error(FailureReason.InvalidQuantity)
        }

        return try {
            val saved = db.withTransaction {
                if (salesExchangeDao.findByIdempotencyKey(request.idempotencyKey) != null) {
                    throw IllegalStateException("DUPLICATE_SUBMISSION")
                }
                val sale = saleDao.getSaleById(request.originalSaleId)
                    ?: throw IllegalStateException("SALE_NOT_FOUND")
                if (sale.status == SaleStatus.CANCELLED) {
                    throw IllegalStateException("SALE_CANCELLED")
                }

                val now = System.currentTimeMillis()
                val exchangeId = UUID.randomUUID().toString()
                val dateKey = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now))
                val prefix = "EXC-$dateKey-"
                val seq = salesExchangeDao.countExchangesWithPrefix("$prefix%") + 1
                val exchangeNumber = "$prefix${seq.toString().padStart(4, '0')}"

                val saleItemsById = saleItemDao.getItemsForSaleOnce(sale.id).associateBy { it.id }

                data class ValidatedExchangeLine(
                    val input: ExchangeItemInput,
                    val origSaleItem: SaleItemEntity,
                    val replacementProduct: com.example.data.local.entity.ProductEntity,
                    val replacementVariant: ProductVariantEntity?,
                    val returnedLineValuePaise: Long,
                    val replacementUnitPricePaise: Long,
                    val replacementUnitCostPaise: Long,
                    val replacementLineValuePaise: Long,
                )

                val validatedLines = mutableListOf<ValidatedExchangeLine>()
                val requestedReturnQtyBySaleItem = linkedMapOf<String, Long>()
                val resalableRestoreByVariant = linkedMapOf<String, Long>()
                val replacementDemandByVariant = linkedMapOf<String, Long>()
                val replacementDemandByLegacyProd = linkedMapOf<String, Long>()

                for (input in request.items) {
                    val origItem = saleItemsById[input.originalSaleItemId]
                        ?: throw IllegalStateException("ENTRY_NOT_FOUND")
                    val cumulativeReturn = (requestedReturnQtyBySaleItem[origItem.id] ?: 0L) + input.returnQuantityMilli
                    if (cumulativeReturn > origItem.remainingReturnableMilli) {
                        throw IllegalStateException("EXCEEDS_RETURNABLE")
                    }
                    requestedReturnQtyBySaleItem[origItem.id] = cumulativeReturn

                    if (input.returnedItemResalable && !origItem.variantId.isNullOrBlank()) {
                        resalableRestoreByVariant[origItem.variantId] =
                            (resalableRestoreByVariant[origItem.variantId] ?: 0L) + input.returnQuantityMilli
                    }

                    val replProduct = productDao.getProductById(input.replacementProductId)
                        ?: throw IllegalStateException("PRODUCT_NOT_FOUND")
                    val replHasVariants = replProduct.hasVariants || variantDao.countActiveVariantsForProduct(replProduct.id) > 0
                    val replVariant: ProductVariantEntity? = if (!input.replacementVariantId.isNullOrBlank()) {
                        val v = variantDao.getVariantById(input.replacementVariantId)
                            ?: throw IllegalStateException("VARIANT_NOT_FOUND")
                        if (v.productId != replProduct.id) throw IllegalStateException("VARIANT_NOT_FOUND")
                        if (!v.isActive) throw IllegalStateException("VARIANT_INACTIVE")
                        replacementDemandByVariant[v.id] =
                            (replacementDemandByVariant[v.id] ?: 0L) + input.replacementQuantityMilli
                        v
                    } else if (replHasVariants) {
                        throw IllegalStateException("VARIANT_REQUIRED")
                    } else {
                        replacementDemandByLegacyProd[replProduct.id] =
                            (replacementDemandByLegacyProd[replProduct.id] ?: 0L) + input.replacementQuantityMilli
                        null
                    }

                    val returnedValue = if (
                        input.returnQuantityMilli == origItem.quantityMilli &&
                        origItem.returnedQuantityMilli == 0L &&
                        origItem.exchangedQuantityMilli == 0L
                    ) {
                        origItem.lineTotalPaise
                    } else {
                        BigDecimal.valueOf(origItem.lineTotalPaise)
                            .multiply(BigDecimal.valueOf(input.returnQuantityMilli))
                            .divide(BigDecimal.valueOf(origItem.quantityMilli), 0, RoundingMode.HALF_UP)
                            .longValueExact()
                    }

                    val defaultReplPrice = replVariant?.sellingPricePaise ?: replProduct.sellingPricePaise
                    val replUnitPrice = input.replacementUnitPriceOverridePaise ?: defaultReplPrice
                    if (replUnitPrice < 0L) throw IllegalStateException("INVALID_AMOUNT")
                    val replMrp = replVariant?.mrpPaise ?: replProduct.mrpPaise
                    if (replMrp != null && replMrp > 0L && replUnitPrice > replMrp) {
                        val label = if (replVariant != null) "${replProduct.name} (${replVariant.variantLabel})" else replProduct.name
                        throw PriceExceedsMrpException(label, replUnitPrice, replMrp)
                    }

                    val replBaseLine = QuantityFormatter.calculateLineAmountPaise(replUnitPrice, input.replacementQuantityMilli)
                    val replLineValue = if (!sale.isTaxInclusive && replProduct.gstRateBps > 0) {
                        replBaseLine + QuantityFormatter.calculateGstPaise(replBaseLine, replProduct.gstRateBps)
                    } else {
                        replBaseLine
                    }
                    val replUnitCost = replVariant?.purchasePricePaise ?: replProduct.purchasePricePaise

                    validatedLines.add(
                        ValidatedExchangeLine(
                            input = input,
                            origSaleItem = origItem,
                            replacementProduct = replProduct,
                            replacementVariant = replVariant,
                            returnedLineValuePaise = returnedValue,
                            replacementUnitPricePaise = replUnitPrice,
                            replacementUnitCostPaise = replUnitCost,
                            replacementLineValuePaise = replLineValue,
                        )
                    )
                }

                // Validate replacement variant stock strictly
                for ((variantId, demandMilli) in replacementDemandByVariant) {
                    val v = variantDao.getVariantById(variantId)
                        ?: throw IllegalStateException("VARIANT_NOT_FOUND")
                    val restoredSameVariant = resalableRestoreByVariant[variantId] ?: 0L
                    if (v.availableQuantityMilli + restoredSameVariant < demandMilli) {
                        val prodName = productDao.getProductById(v.productId)?.name.orEmpty()
                        throw InsufficientStockMilliException(
                            v.availableQuantityMilli,
                            if (prodName.isNotBlank()) "$prodName (${v.variantLabel})" else v.variantLabel,
                        )
                    }
                }
                for ((productId, demandMilli) in replacementDemandByLegacyProd) {
                    val prod = productDao.getProductById(productId)
                        ?: throw IllegalStateException("PRODUCT_NOT_FOUND")
                    if (prod.availableQuantityMilli < demandMilli) {
                        throw InsufficientStockMilliException(prod.availableQuantityMilli, prod.name)
                    }
                }

                val returnedTotalPaise = validatedLines.sumOf { it.returnedLineValuePaise }
                val replacementTotalPaise = validatedLines.sumOf { it.replacementLineValuePaise }
                val priceDifferencePaise = replacementTotalPaise - returnedTotalPaise

                if (priceDifferencePaise > 0L && request.chargeDifferenceToCredit && sale.customerId.isNullOrBlank()) {
                    throw IllegalStateException("CUSTOMER_NOT_FOUND")
                }

                // Compute financial settlement breakdown
                var additionalPaidPaise = 0L
                var creditAddedPaise = 0L
                var creditAdjustedPaise = 0L
                var refundGivenPaise = 0L
                var effectiveSettlementMethod = PaymentMethod.NONE

                if (priceDifferencePaise > 0L) {
                    if (request.chargeDifferenceToCredit) {
                        creditAddedPaise = priceDifferencePaise
                    } else {
                        effectiveSettlementMethod =
                            if (request.settlementMethod == PaymentMethod.NONE) PaymentMethod.CASH else request.settlementMethod
                        additionalPaidPaise = priceDifferencePaise
                    }
                } else if (priceDifferencePaise < 0L) {
                    val refundDue = -priceDifferencePaise
                    val prevReturnCreditAdjusted = salesReturnDao.getReturnsForSaleOnce(sale.id)
                        .sumOf { it.creditAdjustedPaise }
                    val prevExchanges = salesExchangeDao.getExchangesForSaleOnce(sale.id)
                    val prevExchangeCreditNet = prevExchanges.sumOf { it.creditAdjustedPaise - it.creditAddedPaise }
                    val remainingCredit = (sale.creditAmountPaise - prevReturnCreditAdjusted - prevExchangeCreditNet).coerceAtLeast(0L)
                    creditAdjustedPaise = if (!sale.customerId.isNullOrBlank() && remainingCredit > 0L) {
                        minOf(refundDue, remainingCredit)
                    } else 0L
                    refundGivenPaise = (refundDue - creditAdjustedPaise).coerceAtLeast(0L)
                    if (refundGivenPaise > 0L) {
                        effectiveSettlementMethod =
                            if (request.settlementMethod == PaymentMethod.NONE) PaymentMethod.CASH else request.settlementMethod
                    }
                }

                val exchangeEntity = SalesExchangeEntity(
                    id = exchangeId,
                    exchangeNumber = exchangeNumber,
                    originalSaleId = sale.id,
                    invoiceNumberSnapshot = sale.invoiceNumber,
                    customerId = sale.customerId,
                    customerNameSnapshot = sale.customerNameSnapshot,
                    returnedValuePaise = returnedTotalPaise,
                    replacementValuePaise = replacementTotalPaise,
                    priceDifferencePaise = priceDifferencePaise,
                    additionalPaidPaise = additionalPaidPaise,
                    refundGivenPaise = refundGivenPaise,
                    creditAdjustedPaise = creditAdjustedPaise,
                    creditAddedPaise = creditAddedPaise,
                    settlementMethod = effectiveSettlementMethod,
                    reason = request.reason.trim(),
                    notes = request.notes.trim(),
                    idempotencyKey = request.idempotencyKey,
                    exchangeTimestamp = now,
                )

                // Apply item-level updates, stock mutations, and build SalesExchangeItemEntity rows
                val touchedVariantProducts = LinkedHashSet<String>()
                val exchangeItems = mutableListOf<SalesExchangeItemEntity>()

                for (line in validatedLines) {
                    val freshOrigItem = saleItemDao.getItemsForSaleOnce(sale.id).first { it.id == line.origSaleItem.id }
                    saleItemDao.updateItem(
                        freshOrigItem.copy(
                            exchangedQuantityMilli = freshOrigItem.exchangedQuantityMilli + line.input.returnQuantityMilli
                        )
                    )

                    // 1) Handle returned garment stock (resalable -> restore; damaged -> quarantine)
                    if (line.input.returnedItemResalable) {
                        if (!freshOrigItem.variantId.isNullOrBlank()) {
                            val retVariant = variantDao.getVariantById(freshOrigItem.variantId)
                            if (retVariant != null) {
                                val prevVar = retVariant.availableQuantityMilli
                                val nextVar = prevVar + line.input.returnQuantityMilli
                                variantDao.updateStock(retVariant.id, nextVar, now)
                                variantMovementDao.insert(
                                    VariantStockMovementEntity(
                                        variantId = retVariant.id,
                                        productId = retVariant.productId,
                                        movementType = StockMovementType.EXCHANGE_IN,
                                        quantityDeltaMilli = line.input.returnQuantityMilli,
                                        previousStockMilli = prevVar,
                                        newStockMilli = nextVar,
                                        referenceTransactionId = exchangeId,
                                        reason = "Exchange In $exchangeNumber (${sale.invoiceNumber})",
                                        notes = request.reason.trim(),
                                        timestamp = now,
                                    )
                                )
                                val prod = productDao.getProductById(retVariant.productId)
                                if (prod != null) {
                                    val prevProd = prod.availableQuantityMilli
                                    val nextProd = prevProd + line.input.returnQuantityMilli
                                    productDao.updateQuantityMilli(prod.id, nextProd, now)
                                    movementDao.insertMovement(
                                        StockMovementEntity(
                                            productId = prod.id,
                                            movementType = StockMovementType.EXCHANGE_IN,
                                            quantityDeltaMilli = line.input.returnQuantityMilli,
                                            previousStockMilli = prevProd,
                                            newStockMilli = nextProd,
                                            referenceTransactionId = exchangeId,
                                            reason = "Exchange In $exchangeNumber (${sale.invoiceNumber})",
                                            notes = request.reason.trim(),
                                            timestamp = now,
                                            variantId = retVariant.id,
                                            variantLabelSnapshot = freshOrigItem.variantDisplayLabel.ifBlank { retVariant.variantLabel },
                                        )
                                    )
                                    touchedVariantProducts.add(prod.id)
                                }
                            }
                        } else if (freshOrigItem.productId != null) {
                            val prod = productDao.getProductById(freshOrigItem.productId)
                            if (prod != null) {
                                val prevProd = prod.availableQuantityMilli
                                val nextProd = prevProd + line.input.returnQuantityMilli
                                productDao.updateQuantityMilli(prod.id, nextProd, now)
                                movementDao.insertMovement(
                                    StockMovementEntity(
                                        productId = prod.id,
                                        movementType = StockMovementType.EXCHANGE_IN,
                                        quantityDeltaMilli = line.input.returnQuantityMilli,
                                        previousStockMilli = prevProd,
                                        newStockMilli = nextProd,
                                        referenceTransactionId = exchangeId,
                                        reason = "Exchange In $exchangeNumber (${sale.invoiceNumber})",
                                        notes = request.reason.trim(),
                                        timestamp = now,
                                    )
                                )
                            }
                        }
                    } else {
                        damagedStockDao.insertRecord(
                            DamagedStockRecordEntity(
                                productId = freshOrigItem.productId,
                                variantId = freshOrigItem.variantId,
                                productNameSnapshot = freshOrigItem.productNameSnapshot,
                                sizeLabelSnapshot = freshOrigItem.sizeLabelSnapshot,
                                colorNameSnapshot = freshOrigItem.colorNameSnapshot,
                                skuSnapshot = freshOrigItem.variantSkuSnapshot,
                                quantityMilli = line.input.returnQuantityMilli,
                                unitCostSnapshotPaise = freshOrigItem.purchasePriceSnapshotPaise,
                                sourceType = "SALES_EXCHANGE",
                                sourceId = exchangeId,
                                saleId = sale.id,
                                reason = request.reason.trim(),
                                notes = line.input.conditionNotes.trim().ifBlank { request.notes.trim() },
                                timestamp = now,
                            )
                        )
                    }

                    // 2) Deduct replacement garment stock
                    val replVariant = line.replacementVariant
                    if (replVariant != null) {
                        val freshReplVar = variantDao.getVariantById(replVariant.id)!!
                        val prevVar = freshReplVar.availableQuantityMilli
                        val nextVar = (prevVar - line.input.replacementQuantityMilli).coerceAtLeast(0L)
                        variantDao.updateStock(freshReplVar.id, nextVar, now)
                        variantMovementDao.insert(
                            VariantStockMovementEntity(
                                variantId = freshReplVar.id,
                                productId = freshReplVar.productId,
                                movementType = StockMovementType.EXCHANGE_OUT,
                                quantityDeltaMilli = -line.input.replacementQuantityMilli,
                                previousStockMilli = prevVar,
                                newStockMilli = nextVar,
                                referenceTransactionId = exchangeId,
                                reason = "Exchange Out $exchangeNumber (${sale.invoiceNumber})",
                                notes = request.reason.trim(),
                                timestamp = now,
                            )
                        )
                        val prod = productDao.getProductById(freshReplVar.productId)
                        if (prod != null) {
                            val prevProd = prod.availableQuantityMilli
                            val nextProd = (prevProd - line.input.replacementQuantityMilli).coerceAtLeast(0L)
                            productDao.updateQuantityMilli(prod.id, nextProd, now)
                            movementDao.insertMovement(
                                StockMovementEntity(
                                    productId = prod.id,
                                    movementType = StockMovementType.EXCHANGE_OUT,
                                    quantityDeltaMilli = -line.input.replacementQuantityMilli,
                                    previousStockMilli = prevProd,
                                    newStockMilli = nextProd,
                                    referenceTransactionId = exchangeId,
                                    reason = "Exchange Out $exchangeNumber (${sale.invoiceNumber})",
                                    notes = request.reason.trim(),
                                    timestamp = now,
                                    variantId = freshReplVar.id,
                                    variantLabelSnapshot = freshReplVar.variantLabel,
                                )
                            )
                            touchedVariantProducts.add(prod.id)
                        }
                    } else {
                        val freshReplProd = productDao.getProductById(line.replacementProduct.id)!!
                        val prevProd = freshReplProd.availableQuantityMilli
                        val nextProd = (prevProd - line.input.replacementQuantityMilli).coerceAtLeast(0L)
                        productDao.updateQuantityMilli(freshReplProd.id, nextProd, now)
                        movementDao.insertMovement(
                            StockMovementEntity(
                                productId = freshReplProd.id,
                                movementType = StockMovementType.EXCHANGE_OUT,
                                quantityDeltaMilli = -line.input.replacementQuantityMilli,
                                previousStockMilli = prevProd,
                                newStockMilli = nextProd,
                                referenceTransactionId = exchangeId,
                                reason = "Exchange Out $exchangeNumber (${sale.invoiceNumber})",
                                notes = request.reason.trim(),
                                timestamp = now,
                            )
                        )
                    }

                    exchangeItems.add(
                        SalesExchangeItemEntity(
                            exchangeId = exchangeId,
                            originalSaleItemId = freshOrigItem.id,
                            returnedProductId = freshOrigItem.productId,
                            returnedVariantId = freshOrigItem.variantId,
                            returnedProductNameSnapshot = freshOrigItem.productNameSnapshot,
                            returnedSizeLabelSnapshot = freshOrigItem.sizeLabelSnapshot,
                            returnedColorNameSnapshot = freshOrigItem.colorNameSnapshot,
                            returnedColorHexSnapshot = freshOrigItem.colorHexSnapshot,
                            returnedSkuSnapshot = freshOrigItem.variantSkuSnapshot,
                            returnedQuantityMilli = line.input.returnQuantityMilli,
                            returnedUnitPricePaise = freshOrigItem.unitPricePaise,
                            returnedLineValuePaise = line.returnedLineValuePaise,
                            returnedItemResalable = line.input.returnedItemResalable,
                            replacementProductId = line.replacementProduct.id,
                            replacementVariantId = replVariant?.id,
                            replacementProductNameSnapshot = line.replacementProduct.name,
                            replacementSizeLabelSnapshot = replVariant?.sizeLabel.orEmpty(),
                            replacementColorNameSnapshot = replVariant?.colorName.orEmpty(),
                            replacementColorHexSnapshot = replVariant?.colorHex.orEmpty(),
                            replacementSkuSnapshot = replVariant?.sku.orEmpty(),
                            replacementBarcodeSnapshot = replVariant?.barcode.orEmpty(),
                            replacementQuantityMilli = line.input.replacementQuantityMilli,
                            replacementUnitPricePaise = line.replacementUnitPricePaise,
                            replacementUnitCostSnapshotPaise = line.replacementUnitCostPaise,
                            replacementLineValuePaise = line.replacementLineValuePaise,
                        )
                    )
                }

                // Reconcile parent stock for all affected variant products
                for (productId in touchedVariantProducts) {
                    val reconciled = variantDao.getTotalActiveStockMilliForProduct(productId)
                    productDao.updateQuantityMilli(productId, reconciled, now)
                }

                salesExchangeDao.insertExchange(exchangeEntity)
                salesExchangeDao.insertExchangeItems(exchangeItems)

                // Post financial difference to payments, financial accounts, central ledger, and customer ledger
                accountDao.insertSeeds(DefaultFinancialAccounts.seedList)
                if (priceDifferencePaise > 0L) {
                    if (creditAddedPaise > 0L && !sale.customerId.isNullOrBlank()) {
                        ledgerDao.insertEntry(
                            CustomerLedgerEntity(
                                customerId = sale.customerId,
                                type = LedgerEntryType.CREDIT_PURCHASE,
                                direction = LedgerDirection.DEBIT,
                                amountPaise = creditAddedPaise,
                                description = "Exchange $exchangeNumber (${sale.invoiceNumber})",
                                paymentMethod = PaymentMethod.NONE,
                                notes = request.reason.trim(),
                                idempotencyKey = "exc_credit_add_$exchangeId",
                                transactionTimestamp = now,
                                createdAt = now,
                            )
                        )
                    }
                    if (additionalPaidPaise > 0L) {
                        val accId = DefaultFinancialAccounts.accountIdForPaymentMethod(effectiveSettlementMethod)
                        paymentDao.insertPayment(
                            PaymentEntity(
                                saleId = sale.id,
                                customerId = sale.customerId,
                                paymentMethod = effectiveSettlementMethod,
                                amountPaise = additionalPaidPaise,
                                direction = PaymentDirection.INFLOW,
                                notes = "Exchange $exchangeNumber",
                                timestamp = now,
                            )
                        )
                        accountTxDao.insertTransaction(
                            AccountTransactionEntity(
                                accountId = accId,
                                direction = AccountTxDirection.INFLOW,
                                amountPaise = additionalPaidPaise,
                                sourceType = AccountTxSourceType.EXCHANGE_PAYMENT,
                                sourceId = exchangeId,
                                description = "Exchange $exchangeNumber (${sale.invoiceNumber})",
                                idempotencyKey = "atx_exc_in_$exchangeId",
                                timestamp = now,
                                createdAt = now,
                            )
                        )
                    }
                    financialLedgerDao.insertEntry(
                        FinancialLedgerEntryEntity(
                            transactionType = FinancialTransactionType.SALES_EXCHANGE,
                            sourceId = exchangeId,
                            direction = FinancialDirection.CREDIT,
                            amountPaise = priceDifferencePaise,
                            paymentMethod = effectiveSettlementMethod,
                            accountId = if (additionalPaidPaise > 0L) DefaultFinancialAccounts.accountIdForPaymentMethod(effectiveSettlementMethod) else null,
                            partyId = sale.customerId,
                            partyName = sale.customerNameSnapshot,
                            description = "Exchange $exchangeNumber (${sale.invoiceNumber})",
                            idempotencyKey = "fl_exc_$exchangeId",
                            timestamp = now,
                            createdAt = now,
                        )
                    )
                } else if (priceDifferencePaise < 0L) {
                    val refundDue = -priceDifferencePaise
                    if (creditAdjustedPaise > 0L && !sale.customerId.isNullOrBlank()) {
                        val originalSaleCreditEntry = ledgerDao.findByIdempotencyKey("pos_credit_${sale.id}")
                            ?: ledgerDao.findByIdempotencyKey("sale_${sale.idempotencyKey}")
                        ledgerDao.insertEntry(
                            CustomerLedgerEntity(
                                customerId = sale.customerId,
                                type = LedgerEntryType.ADJUSTMENT,
                                direction = LedgerDirection.CREDIT,
                                amountPaise = creditAdjustedPaise,
                                description = "Exchange $exchangeNumber (${sale.invoiceNumber})",
                                paymentMethod = PaymentMethod.NONE,
                                relatedEntryId = originalSaleCreditEntry?.id,
                                notes = request.reason.trim(),
                                idempotencyKey = "exc_credit_adj_$exchangeId",
                                transactionTimestamp = now,
                                createdAt = now,
                            )
                        )
                    }
                    if (refundGivenPaise > 0L) {
                        val accId = DefaultFinancialAccounts.accountIdForPaymentMethod(effectiveSettlementMethod)
                        paymentDao.insertPayment(
                            PaymentEntity(
                                saleId = sale.id,
                                customerId = sale.customerId,
                                paymentMethod = effectiveSettlementMethod,
                                amountPaise = refundGivenPaise,
                                direction = PaymentDirection.REFUND_OUTFLOW,
                                notes = "Exchange $exchangeNumber",
                                timestamp = now,
                            )
                        )
                        accountTxDao.insertTransaction(
                            AccountTransactionEntity(
                                accountId = accId,
                                direction = AccountTxDirection.OUTFLOW,
                                amountPaise = refundGivenPaise,
                                sourceType = AccountTxSourceType.EXCHANGE_REFUND,
                                sourceId = exchangeId,
                                description = "Exchange $exchangeNumber (${sale.invoiceNumber})",
                                idempotencyKey = "atx_exc_out_$exchangeId",
                                timestamp = now,
                                createdAt = now,
                            )
                        )
                    }
                    financialLedgerDao.insertEntry(
                        FinancialLedgerEntryEntity(
                            transactionType = FinancialTransactionType.SALES_EXCHANGE,
                            sourceId = exchangeId,
                            direction = FinancialDirection.DEBIT,
                            amountPaise = refundDue,
                            paymentMethod = effectiveSettlementMethod,
                            accountId = if (refundGivenPaise > 0L) DefaultFinancialAccounts.accountIdForPaymentMethod(effectiveSettlementMethod) else null,
                            partyId = sale.customerId,
                            partyName = sale.customerNameSnapshot,
                            description = "Exchange $exchangeNumber (${sale.invoiceNumber})",
                            idempotencyKey = "fl_exc_$exchangeId",
                            timestamp = now,
                            createdAt = now,
                        )
                    )
                }

                saleDao.updateSale(sale.copy(updatedAt = now))
                SalesExchangeWithItems(exchangeEntity, exchangeItems)
            }
            OperationResult.Success(saved)
        } catch (e: PriceExceedsMrpException) {
            OperationResult.Error(FailureReason.PriceExceedsMrp(e.productName, e.enteredPricePaise, e.mrpPaise))
        } catch (e: InsufficientStockMilliException) {
            OperationResult.Error(FailureReason.InsufficientStockMilli(e.availableMilli, e.productName))
        } catch (e: IllegalStateException) {
            when (e.message) {
                "DUPLICATE_SUBMISSION" -> OperationResult.Error(FailureReason.DuplicateSubmission)
                "SALE_NOT_FOUND" -> OperationResult.Error(FailureReason.SaleNotFound)
                "SALE_CANCELLED" -> OperationResult.Error(FailureReason.SaleAlreadyCancelled)
                "ENTRY_NOT_FOUND" -> OperationResult.Error(FailureReason.EntryNotFound)
                "EXCEEDS_RETURNABLE" -> OperationResult.Error(FailureReason.ExceedsReturnableQuantity)
                "PRODUCT_NOT_FOUND" -> OperationResult.Error(FailureReason.ProductNotFound)
                "VARIANT_REQUIRED" -> OperationResult.Error(FailureReason.VariantRequired)
                "VARIANT_NOT_FOUND" -> OperationResult.Error(FailureReason.VariantNotFound)
                "VARIANT_INACTIVE" -> OperationResult.Error(FailureReason.VariantInactive)
                "CUSTOMER_NOT_FOUND" -> OperationResult.Error(FailureReason.CustomerNotFound)
                "INVALID_AMOUNT" -> OperationResult.Error(FailureReason.InvalidAmount)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    /**
     * Reverses/cancels a sale safely without deleting historical records:
     * Restores all remaining unreturned stock (variant-aware), reverses remaining credit ledger amount,
     * and records refund payment outflow for paid amounts.
     */
    suspend fun cancelOrReverseSale(
        saleId: String,
        reason: String,
    ): OperationResult<SaleEntity> {
        if (reason.isBlank()) return OperationResult.Error(FailureReason.MissingReason)

        return try {
            val updated = db.withTransaction {
                cancelOrReverseSaleInternal(saleId, reason)
            }
            OperationResult.Success(updated)
        } catch (e: DependentTransactionException) {
            OperationResult.Error(FailureReason.DependentTransactionsExist(e.detail))
        } catch (e: IllegalStateException) {
            when (e.message) {
                "SALE_NOT_FOUND" -> OperationResult.Error(FailureReason.SaleNotFound)
                "SALE_CANCELLED" -> OperationResult.Error(FailureReason.SaleAlreadyCancelled)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    private suspend fun cancelOrReverseSaleInternal(
        saleId: String,
        reason: String,
    ): SaleEntity {
                val sale = saleDao.getSaleById(saleId)
                    ?: throw IllegalStateException("SALE_NOT_FOUND")
                if (sale.status == SaleStatus.CANCELLED) {
                    throw IllegalStateException("SALE_CANCELLED")
                }
                val exchangeCount = salesExchangeDao.countExchangesForSale(saleId)
                if (exchangeCount > 0) {
                    throw DependentTransactionException(
                        "Cannot cancel ${sale.invoiceNumber}: $exchangeCount size/colour exchange(s) exist on this sale."
                    )
                }

                val now = System.currentTimeMillis()
                val items = saleItemDao.getItemsForSaleOnce(saleId)
                val touchedVariantProducts = LinkedHashSet<String>()

                for (item in items) {
                    val remaining = item.remainingReturnableMilli
                    if (remaining > 0L) {
                        saleItemDao.updateItem(item.copy(returnedQuantityMilli = item.quantityMilli - item.exchangedQuantityMilli))
                        if (!item.variantId.isNullOrBlank()) {
                            val variant = variantDao.getVariantById(item.variantId)
                            if (variant != null) {
                                val prevVar = variant.availableQuantityMilli
                                val newVar = prevVar + remaining
                                variantDao.updateStock(variant.id, newVar, now)
                                variantMovementDao.insert(
                                    VariantStockMovementEntity(
                                        variantId = variant.id,
                                        productId = variant.productId,
                                        movementType = StockMovementType.SALES_RETURN,
                                        quantityDeltaMilli = remaining,
                                        previousStockMilli = prevVar,
                                        newStockMilli = newVar,
                                        referenceTransactionId = sale.id,
                                        reason = "Sale Cancelled: ${sale.invoiceNumber}",
                                        notes = reason.trim(),
                                        timestamp = now,
                                    )
                                )
                                val product = productDao.getProductById(variant.productId)
                                if (product != null) {
                                    val prevProd = product.availableQuantityMilli
                                    val newProd = prevProd + remaining
                                    productDao.updateQuantityMilli(product.id, newProd, now)
                                    movementDao.insertMovement(
                                        StockMovementEntity(
                                            productId = product.id,
                                            movementType = StockMovementType.SALES_RETURN,
                                            quantityDeltaMilli = remaining,
                                            previousStockMilli = prevProd,
                                            newStockMilli = newProd,
                                            referenceTransactionId = sale.id,
                                            reason = "Sale Cancelled: ${sale.invoiceNumber}",
                                            notes = reason.trim(),
                                            timestamp = now,
                                            variantId = variant.id,
                                            variantLabelSnapshot = item.variantDisplayLabel.ifBlank { variant.variantLabel },
                                        )
                                    )
                                    touchedVariantProducts.add(product.id)
                                }
                            }
                        } else if (item.productId != null) {
                            val product = productDao.getProductById(item.productId)
                            if (product != null) {
                                val prevMilli = product.availableQuantityMilli
                                val newMilli = prevMilli + remaining
                                productDao.updateQuantityMilli(product.id, newMilli, now)
                                movementDao.insertMovement(
                                    StockMovementEntity(
                                        productId = product.id,
                                        movementType = StockMovementType.SALES_RETURN,
                                        quantityDeltaMilli = remaining,
                                        previousStockMilli = prevMilli,
                                        newStockMilli = newMilli,
                                        referenceTransactionId = sale.id,
                                        reason = "Sale Cancelled: ${sale.invoiceNumber}",
                                        notes = reason.trim(),
                                        timestamp = now,
                                    )
                                )
                                BatchHelper.restoreSaleBatchesInTx(
                                    db = db,
                                    productId = product.id,
                                    referenceSaleId = sale.id,
                                    qtyToRestoreMilli = remaining,
                                    fallbackUnitCostPaise = item.purchasePriceSnapshotPaise,
                                    reason = "Cancelled ${sale.invoiceNumber}",
                                    now = now,
                                )
                            }
                        }
                    }
                }
                for (productId in touchedVariantProducts) {
                    val reconciled = variantDao.getTotalActiveStockMilliForProduct(productId)
                    productDao.updateQuantityMilli(productId, reconciled, now)
                }

                // Reverse unrefunded paid amounts per original payment method / account
                val existingPayments = paymentDao.getPaymentsForSaleOnce(saleId)
                val totalNetPaid = existingPayments.sumOf {
                    if (it.direction == PaymentDirection.INFLOW) it.amountPaise else -it.amountPaise
                }.coerceAtLeast(0L)

                if (totalNetPaid > 0L) {
                    val inflowOrder = LinkedHashMap<PaymentMethod, Long>()
                    val refByMethod = HashMap<PaymentMethod, String>()
                    val priorRefundByMethod = HashMap<PaymentMethod, Long>()

                    for (p in existingPayments) {
                        val method = if (p.paymentMethod == PaymentMethod.NONE) PaymentMethod.CASH else p.paymentMethod
                        if (p.direction == PaymentDirection.INFLOW) {
                            inflowOrder[method] = (inflowOrder[method] ?: 0L) + p.amountPaise
                            if (p.referenceNumber.isNotBlank() && !refByMethod.containsKey(method)) {
                                refByMethod[method] = p.referenceNumber
                            }
                        } else {
                            priorRefundByMethod[method] = (priorRefundByMethod[method] ?: 0L) + p.amountPaise
                        }
                    }

                    // First deduct refunds that already occurred on the same method
                    val netByMethod = LinkedHashMap<PaymentMethod, Long>()
                    for ((method, inflow) in inflowOrder) {
                        val sameMethodRefund = priorRefundByMethod[method] ?: 0L
                        val net = (inflow - sameMethodRefund).coerceAtLeast(0L)
                        if (net > 0L) {
                            netByMethod[method] = net
                        }
                    }

                    // If any prior return was refunded via a different payment method, deduct excess cleanly
                    var excessPriorRefund = (netByMethod.values.sum() - totalNetPaid).coerceAtLeast(0L)
                    if (excessPriorRefund > 0L) {
                        for (method in netByMethod.keys.toList()) {
                            if (excessPriorRefund <= 0L) break
                            val curr = netByMethod[method] ?: 0L
                            val deduct = minOf(curr, excessPriorRefund)
                            netByMethod[method] = curr - deduct
                            excessPriorRefund -= deduct
                        }
                    }

                    val refundsToPost = netByMethod.filterValues { it > 0L }.ifEmpty {
                        val fallbackMethod = if (sale.paymentMethod == PaymentMethod.NONE) PaymentMethod.CASH else sale.paymentMethod
                        linkedMapOf(fallbackMethod to totalNetPaid)
                    }

                    for ((method, refundAmt) in refundsToPost) {
                        val origRef = refByMethod[method].orEmpty()
                        val accountId = DefaultFinancialAccounts.accountIdForPaymentMethod(method)
                        val atxKey = "atx_cancel_sale_${saleId}_${method.name}"
                        if (accountTxDao.findByIdempotencyKey(atxKey) != null) continue

                        paymentDao.insertPayment(
                            PaymentEntity(
                                saleId = saleId,
                                customerId = sale.customerId,
                                paymentMethod = method,
                                amountPaise = refundAmt,
                                direction = PaymentDirection.REFUND_OUTFLOW,
                                referenceNumber = origRef,
                                notes = "Sale Cancelled: ${sale.invoiceNumber}",
                                timestamp = now,
                            )
                        )
                        accountTxDao.insertTransaction(
                            AccountTransactionEntity(
                                accountId = accountId,
                                direction = AccountTxDirection.OUTFLOW,
                                amountPaise = refundAmt,
                                sourceType = AccountTxSourceType.REVERSAL,
                                sourceId = saleId,
                                description = "Sale Cancelled: ${sale.invoiceNumber}",
                                referenceNumber = origRef,
                                isReversed = true,
                                idempotencyKey = atxKey,
                                timestamp = now,
                                createdAt = now,
                            )
                        )
                    }
                }

                val priorReturns = salesReturnDao.getReturnsForSaleOnce(saleId)
                val priorReturnedTotal = priorReturns.sumOf { it.totalRefundPaise }
                val remainingSaleReversalPaise = (sale.totalAmountPaise - priorReturnedTotal).coerceAtLeast(0L)

                if (remainingSaleReversalPaise > 0L) {
                    financialLedgerDao.insertEntry(
                        FinancialLedgerEntryEntity(
                            transactionType = FinancialTransactionType.REVERSAL,
                            sourceId = saleId,
                            direction = FinancialDirection.DEBIT,
                            amountPaise = remainingSaleReversalPaise,
                            paymentMethod = sale.paymentMethod,
                            accountId = if (totalNetPaid > 0L) DefaultFinancialAccounts.accountIdForPaymentMethod(sale.paymentMethod) else null,
                            partyId = sale.customerId,
                            partyName = sale.customerNameSnapshot,
                            description = "Sale Cancelled: ${sale.invoiceNumber}",
                            isReversal = true,
                            reversedEntryId = saleId,
                            idempotencyKey = "fl_cancel_sale_$saleId",
                            timestamp = now,
                            createdAt = now,
                        )
                    )
                }

                // Reverse remaining unadjusted customer credit if applicable
                val prevCreditAdjusted = priorReturns.sumOf { it.creditAdjustedPaise }
                val remainingCredit = (sale.creditAmountPaise - prevCreditAdjusted).coerceAtLeast(0L)
                if (remainingCredit > 0L && !sale.customerId.isNullOrBlank()) {
                    val originalSaleCreditEntry = ledgerDao.findByIdempotencyKey("pos_credit_${sale.id}")
                        ?: ledgerDao.findByIdempotencyKey("sale_${sale.idempotencyKey}")
                    ledgerDao.insertEntry(
                        CustomerLedgerEntity(
                            customerId = sale.customerId,
                            type = LedgerEntryType.REVERSAL,
                            direction = LedgerDirection.CREDIT,
                            amountPaise = remainingCredit,
                            description = "Cancelled ${sale.invoiceNumber}",
                            paymentMethod = PaymentMethod.NONE,
                            relatedEntryId = originalSaleCreditEntry?.id,
                            notes = reason.trim(),
                            idempotencyKey = "cancel_sale_$saleId",
                            transactionTimestamp = now,
                            createdAt = now,
                        )
                    )
                }

                val cancelledSale = sale.copy(
                    status = SaleStatus.CANCELLED,
                    notes = if (sale.notes.isBlank()) reason.trim() else "${sale.notes} | Cancelled: ${reason.trim()}",
                    updatedAt = now,
                )
                saleDao.updateSale(cancelledSale)
                return cancelledSale
    }

    suspend fun recordExpense(
        title: String,
        category: ExpenseCategory,
        amountPaise: Long,
        paymentMethod: PaymentMethod,
        notes: String = "",
    ): OperationResult<ExpenseEntity> {
        if (title.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        if (amountPaise <= 0L) return OperationResult.Error(FailureReason.InvalidAmount)

        val now = System.currentTimeMillis()
        val effectiveMethod = if (paymentMethod == PaymentMethod.NONE) PaymentMethod.CASH else paymentMethod
        val catId = DefaultExpenseCategories.fromLegacyCategory(category)
        val accId = DefaultFinancialAccounts.accountIdForPaymentMethod(effectiveMethod)
        val expense = ExpenseEntity(
            title = title.trim(),
            category = category,
            categoryId = catId,
            categoryNameSnapshot = category.name,
            amountPaise = amountPaise,
            paymentMethod = effectiveMethod,
            accountId = accId,
            notes = notes.trim(),
            expenseTimestamp = now,
            createdAt = now,
            updatedAt = now,
        )
        db.withTransaction {
            expenseDao.insertExpense(expense)
            accountTxDao.insertTransaction(
                AccountTransactionEntity(
                    accountId = accId,
                    direction = AccountTxDirection.OUTFLOW,
                    amountPaise = amountPaise,
                    sourceType = AccountTxSourceType.EXPENSE,
                    sourceId = expense.id,
                    description = expense.title,
                    idempotencyKey = "atx_exp_${expense.id}",
                    timestamp = now,
                    createdAt = now,
                )
            )
            financialLedgerDao.insertEntry(
                FinancialLedgerEntryEntity(
                    transactionType = FinancialTransactionType.EXPENSE,
                    sourceId = expense.id,
                    direction = FinancialDirection.DEBIT,
                    amountPaise = amountPaise,
                    paymentMethod = effectiveMethod,
                    accountId = accId,
                    description = expense.title,
                    idempotencyKey = "fl_exp_${expense.id}",
                    timestamp = now,
                    createdAt = now,
                )
            )
        }
        return OperationResult.Success(expense)
    }

    private class InsufficientStockException(val available: Double) : RuntimeException()
    private class InsufficientStockMilliException(val availableMilli: Long, val productName: String) : RuntimeException()
    private class DependentTransactionException(val detail: String) : RuntimeException()
    private class PriceExceedsMrpException(
        val productName: String,
        val enteredPricePaise: Long,
        val mrpPaise: Long,
    ) : RuntimeException()
    private class MrpRequiredForManualPricingException(val productName: String) : RuntimeException()
    private class ItemDiscountExceedsPriceException(val productName: String) : RuntimeException()
    private class BelowCostRequiresConfirmationException(
        val productName: String,
        val finalUnitPricePaise: Long,
        val unitCostPaise: Long,
    ) : RuntimeException()
    private class ZeroPriceRequiresConfirmationException(val productName: String) : RuntimeException()
}
