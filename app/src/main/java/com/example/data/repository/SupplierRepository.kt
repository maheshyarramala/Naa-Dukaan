package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.AccountTransactionEntity
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.entity.FinancialLedgerEntryEntity
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.entity.SupplierLedgerEntity
import com.example.data.local.entity.SupplierPaymentEntity
import com.example.data.local.entity.SupplierWithBalance
import com.example.data.local.model.AccountTxDirection
import com.example.data.local.model.AccountTxSourceType
import com.example.data.local.model.FinancialDirection
import com.example.data.local.model.FinancialTransactionType
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.PurchasePaymentStatus
import com.example.data.local.model.SupplierLedgerDirection
import com.example.data.local.model.SupplierLedgerType
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class SupplierRemovalResult {
    DELETED_CLEANLY,
    ARCHIVED_WITH_HISTORY,
}

data class SupplierPaymentReceipt(
    val payment: SupplierPaymentEntity,
    val supplierName: String,
    val updatedOutstandingPaise: Long,
)

class SupplierRepository(private val db: NaaKiranaDatabase) {
    private val supplierDao = db.supplierDao()
    private val ledgerDao = db.supplierLedgerDao()
    private val paymentDao = db.supplierPaymentDao()
    private val purchaseDao = db.purchaseDao()
    private val accountDao = db.financialAccountDao()
    private val accountTxDao = db.accountTransactionDao()
    private val financialLedgerDao = db.financialLedgerDao()

    fun observeSuppliersWithBalance(): Flow<List<SupplierWithBalance>> =
        supplierDao.observeSuppliersWithBalance()

    fun observeSupplierWithBalance(supplierId: String): Flow<SupplierWithBalance?> =
        supplierDao.observeSupplierWithBalance(supplierId)

    fun observeTotalSupplierOutstandingPaise(): Flow<Long> =
        supplierDao.observeTotalSupplierOutstandingPaise()

    fun observeLedgerForSupplier(supplierId: String): Flow<List<SupplierLedgerEntity>> =
        ledgerDao.observeLedgerForSupplier(supplierId)

    fun observeReversedLedgerIds(supplierId: String): Flow<List<String>> =
        ledgerDao.observeReversedEntryIds(supplierId)

    fun observePaymentsForSupplier(supplierId: String): Flow<List<SupplierPaymentEntity>> =
        paymentDao.observePaymentsForSupplier(supplierId)

    fun observeAllSupplierPayments(): Flow<List<SupplierPaymentEntity>> =
        paymentDao.observeAllPayments()

    suspend fun getSupplierWithBalanceOnce(supplierId: String): SupplierWithBalance? =
        supplierDao.getSupplierWithBalanceOnce(supplierId)

    suspend fun addSupplier(
        name: String,
        businessName: String = "",
        phoneNumber: String = "",
        whatsappNumber: String = "",
        address: String = "",
        openingBalancePaise: Long = 0L,
        notes: String = "",
        openingDescription: String = "Opening Balance",
    ): OperationResult<SupplierEntity> {
        if (name.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        if (openingBalancePaise < 0L) return OperationResult.Error(FailureReason.InvalidAmount)

        val now = System.currentTimeMillis()
        val supplierId = UUID.randomUUID().toString()
        val supplier = SupplierEntity(
            id = supplierId,
            name = name.trim(),
            businessName = businessName.trim(),
            phoneNumber = phoneNumber.trim(),
            whatsappNumber = whatsappNumber.trim(),
            address = address.trim(),
            openingBalancePaise = openingBalancePaise,
            notes = notes.trim(),
            createdAt = now,
            updatedAt = now,
        )

        db.withTransaction {
            supplierDao.insertSupplier(supplier)
            if (openingBalancePaise > 0L) {
                ledgerDao.insertEntry(
                    SupplierLedgerEntity(
                        supplierId = supplierId,
                        type = SupplierLedgerType.OPENING_BALANCE,
                        direction = SupplierLedgerDirection.CREDIT,
                        amountPaise = openingBalancePaise,
                        description = openingDescription,
                        paymentMethod = PaymentMethod.NONE,
                        notes = notes.trim(),
                        idempotencyKey = "sup_open_$supplierId",
                        transactionTimestamp = now,
                        createdAt = now,
                    )
                )
            }
        }
        return OperationResult.Success(supplier)
    }

    suspend fun updateSupplier(
        supplierId: String,
        name: String,
        businessName: String,
        phoneNumber: String,
        whatsappNumber: String,
        address: String,
        notes: String,
    ): OperationResult<SupplierEntity> {
        if (name.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        val existing = supplierDao.getSupplierById(supplierId)
            ?: return OperationResult.Error(FailureReason.SupplierNotFound)

        val updated = existing.copy(
            name = name.trim(),
            businessName = businessName.trim(),
            phoneNumber = phoneNumber.trim(),
            whatsappNumber = whatsappNumber.trim(),
            address = address.trim(),
            notes = notes.trim(),
            updatedAt = System.currentTimeMillis(),
        )
        supplierDao.updateSupplier(updated)
        return OperationResult.Success(updated)
    }

    suspend fun recordSupplierPayment(
        supplierId: String,
        amountPaise: Long,
        accountId: String,
        paymentMethod: PaymentMethod,
        purchaseId: String? = null,
        isAdvance: Boolean = false,
        referenceNumber: String = "",
        notes: String = "",
        paymentTimestamp: Long = System.currentTimeMillis(),
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): OperationResult<SupplierPaymentReceipt> {
        if (amountPaise <= 0L) return OperationResult.Error(FailureReason.InvalidAmount)

        return try {
            val receipt = db.withTransaction {
                if (paymentDao.findByIdempotencyKey(idempotencyKey) != null) {
                    throw IllegalStateException("DUPLICATE_SUBMISSION")
                }
                val supplier = supplierDao.getSupplierById(supplierId)
                    ?: throw IllegalStateException("SUPPLIER_NOT_FOUND")
                val resolvedAccountId = accountDao.getAccountById(accountId)?.id
                    ?: DefaultFinancialAccounts.accountIdForPaymentMethod(paymentMethod)

                val linkedPurchase = if (!purchaseId.isNullOrBlank()) {
                    purchaseDao.getPurchaseById(purchaseId)
                        ?: throw IllegalStateException("PURCHASE_NOT_FOUND")
                } else null

                if (linkedPurchase != null && amountPaise > linkedPurchase.creditAmountPaise && !isAdvance) {
                    throw IllegalStateException("EXCEEDS_PURCHASE_DUE")
                }

                val now = System.currentTimeMillis()
                val paymentId = UUID.randomUUID().toString()
                val dateKey = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(paymentTimestamp))
                val prefix = "SPAY-$dateKey-"
                val seq = paymentDao.countPaymentsWithPrefix("$prefix%") + 1
                val paymentNumber = "$prefix${seq.toString().padStart(4, '0')}"

                val payment = SupplierPaymentEntity(
                    id = paymentId,
                    paymentNumber = paymentNumber,
                    supplierId = supplierId,
                    purchaseId = linkedPurchase?.id,
                    accountId = resolvedAccountId,
                    paymentMethod = if (paymentMethod == PaymentMethod.NONE) PaymentMethod.CASH else paymentMethod,
                    amountPaise = amountPaise,
                    isAdvance = isAdvance,
                    referenceNumber = referenceNumber.trim(),
                    notes = notes.trim(),
                    idempotencyKey = idempotencyKey,
                    paymentTimestamp = paymentTimestamp,
                    createdAt = now,
                    updatedAt = now,
                )
                paymentDao.insertPayment(payment)

                val desc = buildString {
                    append(paymentNumber)
                    if (linkedPurchase != null) append(" (${linkedPurchase.purchaseNumber})")
                    if (isAdvance) append(" • Advance")
                }

                // 1. Reduce supplier liability in supplier_ledger (DEBIT)
                ledgerDao.insertEntry(
                    SupplierLedgerEntity(
                        supplierId = supplierId,
                        type = SupplierLedgerType.PAYMENT_MADE,
                        direction = SupplierLedgerDirection.DEBIT,
                        amountPaise = amountPaise,
                        description = desc,
                        paymentMethod = payment.paymentMethod,
                        referenceTransactionId = paymentId,
                        notes = notes.trim(),
                        idempotencyKey = "sleg_pay_$paymentId",
                        transactionTimestamp = paymentTimestamp,
                        createdAt = now,
                    )
                )

                // 2. Update linked purchase paid/credit amounts if linked
                if (linkedPurchase != null) {
                    applyPaymentToPurchase(linkedPurchase, amountPaise, now)
                }

                // 3. Account outflow
                accountTxDao.insertTransaction(
                    AccountTransactionEntity(
                        accountId = resolvedAccountId,
                        direction = AccountTxDirection.OUTFLOW,
                        amountPaise = amountPaise,
                        sourceType = AccountTxSourceType.SUPPLIER_PAYMENT,
                        sourceId = paymentId,
                        description = "${supplier.name} • $desc",
                        referenceNumber = referenceNumber.trim(),
                        idempotencyKey = "atx_spay_$paymentId",
                        timestamp = paymentTimestamp,
                        createdAt = now,
                    )
                )

                // 4. Unified financial ledger
                financialLedgerDao.insertEntry(
                    FinancialLedgerEntryEntity(
                        transactionType = FinancialTransactionType.SUPPLIER_PAYMENT,
                        sourceId = paymentId,
                        direction = FinancialDirection.DEBIT,
                        amountPaise = amountPaise,
                        paymentMethod = payment.paymentMethod,
                        accountId = resolvedAccountId,
                        partyId = supplierId,
                        partyName = supplier.name,
                        description = desc,
                        idempotencyKey = "fl_spay_$paymentId",
                        timestamp = paymentTimestamp,
                        createdAt = now,
                    )
                )

                val updatedOutstanding = ledgerDao.getSupplierOutstandingOnce(supplierId)
                SupplierPaymentReceipt(
                    payment = payment,
                    supplierName = supplier.name,
                    updatedOutstandingPaise = updatedOutstanding,
                )
            }
            OperationResult.Success(receipt)
        } catch (e: IllegalStateException) {
            when (e.message) {
                "DUPLICATE_SUBMISSION" -> OperationResult.Error(FailureReason.DuplicateSubmission)
                "SUPPLIER_NOT_FOUND" -> OperationResult.Error(FailureReason.SupplierNotFound)
                "PURCHASE_NOT_FOUND" -> OperationResult.Error(FailureReason.PurchaseNotFound)
                "EXCEEDS_PURCHASE_DUE" -> OperationResult.Error(FailureReason.PaymentExceedsPurchaseTotal)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    suspend fun reverseSupplierPayment(
        paymentId: String,
        reversalReason: String = "Reversed",
    ): OperationResult<Unit> {
        return try {
            db.withTransaction {
                reversePaymentInternal(paymentId, replacedByPaymentId = null, reason = reversalReason)
            }
            OperationResult.Success(Unit)
        } catch (e: IllegalStateException) {
            when (e.message) {
                "PAYMENT_NOT_FOUND" -> OperationResult.Error(FailureReason.PaymentNotFound)
                "ALREADY_REVERSED" -> OperationResult.Error(FailureReason.AlreadyReversed)
                "AUTO_PURCHASE_PAYMENT" -> OperationResult.Error(
                    FailureReason.DependentTransactionsExist(
                        "This payment is linked directly to a purchase invoice. Edit or cancel the purchase instead."
                    )
                )
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    suspend fun editSupplierPaymentSafely(
        originalPaymentId: String,
        newAmountPaise: Long,
        newAccountId: String,
        newPaymentMethod: PaymentMethod,
        newPurchaseId: String?,
        newIsAdvance: Boolean,
        newReferenceNumber: String,
        newNotes: String,
        newTimestamp: Long,
    ): OperationResult<SupplierPaymentReceipt> {
        if (newAmountPaise <= 0L) return OperationResult.Error(FailureReason.InvalidAmount)
        return try {
            val replacement = db.withTransaction {
                val orig = paymentDao.getPaymentById(originalPaymentId)
                    ?: throw IllegalStateException("PAYMENT_NOT_FOUND")
                if (orig.isReversed) throw IllegalStateException("ALREADY_REVERSED")
                if (orig.idempotencyKey.startsWith("spay_pur_")) {
                    throw IllegalStateException("AUTO_PURCHASE_PAYMENT")
                }

                val supplier = supplierDao.getSupplierById(orig.supplierId)
                    ?: throw IllegalStateException("SUPPLIER_NOT_FOUND")
                val resolvedAccountId = accountDao.getAccountById(newAccountId)?.id
                    ?: DefaultFinancialAccounts.accountIdForPaymentMethod(newPaymentMethod)

                val newPaymentId = UUID.randomUUID().toString()
                reversePaymentInternal(originalPaymentId, replacedByPaymentId = newPaymentId, reason = "Edited")

                val now = System.currentTimeMillis()
                val dateKey = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(newTimestamp))
                val prefix = "SPAY-$dateKey-"
                val seq = paymentDao.countPaymentsWithPrefix("$prefix%") + 1
                val paymentNumber = "$prefix${seq.toString().padStart(4, '0')}"

                val linkedPurchase = if (!newPurchaseId.isNullOrBlank()) purchaseDao.getPurchaseById(newPurchaseId) else null
                val method = if (newPaymentMethod == PaymentMethod.NONE) PaymentMethod.CASH else newPaymentMethod

                val updatedPayment = SupplierPaymentEntity(
                    id = newPaymentId,
                    paymentNumber = paymentNumber,
                    supplierId = orig.supplierId,
                    purchaseId = linkedPurchase?.id,
                    accountId = resolvedAccountId,
                    paymentMethod = method,
                    amountPaise = newAmountPaise,
                    isAdvance = newIsAdvance,
                    referenceNumber = newReferenceNumber.trim(),
                    notes = newNotes.trim(),
                    paymentTimestamp = newTimestamp,
                    createdAt = now,
                    updatedAt = now,
                )
                paymentDao.insertPayment(updatedPayment)

                val desc = buildString {
                    append(paymentNumber)
                    if (linkedPurchase != null) append(" (${linkedPurchase.purchaseNumber})")
                }

                ledgerDao.insertEntry(
                    SupplierLedgerEntity(
                        supplierId = orig.supplierId,
                        type = SupplierLedgerType.PAYMENT_MADE,
                        direction = SupplierLedgerDirection.DEBIT,
                        amountPaise = newAmountPaise,
                        description = desc,
                        paymentMethod = method,
                        referenceTransactionId = newPaymentId,
                        notes = newNotes.trim(),
                        idempotencyKey = "sleg_pay_$newPaymentId",
                        transactionTimestamp = newTimestamp,
                        createdAt = now,
                    )
                )

                if (linkedPurchase != null) {
                    applyPaymentToPurchase(linkedPurchase, newAmountPaise, now)
                }

                accountTxDao.insertTransaction(
                    AccountTransactionEntity(
                        accountId = resolvedAccountId,
                        direction = AccountTxDirection.OUTFLOW,
                        amountPaise = newAmountPaise,
                        sourceType = AccountTxSourceType.SUPPLIER_PAYMENT,
                        sourceId = newPaymentId,
                        description = "${supplier.name} • $desc",
                        referenceNumber = newReferenceNumber.trim(),
                        idempotencyKey = "atx_spay_$newPaymentId",
                        timestamp = newTimestamp,
                        createdAt = now,
                    )
                )

                financialLedgerDao.insertEntry(
                    FinancialLedgerEntryEntity(
                        transactionType = FinancialTransactionType.SUPPLIER_PAYMENT,
                        sourceId = newPaymentId,
                        direction = FinancialDirection.DEBIT,
                        amountPaise = newAmountPaise,
                        paymentMethod = method,
                        accountId = resolvedAccountId,
                        partyId = orig.supplierId,
                        partyName = supplier.name,
                        description = desc,
                        idempotencyKey = "fl_spay_$newPaymentId",
                        timestamp = newTimestamp,
                        createdAt = now,
                    )
                )

                SupplierPaymentReceipt(
                    payment = updatedPayment,
                    supplierName = supplier.name,
                    updatedOutstandingPaise = ledgerDao.getSupplierOutstandingOnce(orig.supplierId),
                )
            }
            OperationResult.Success(replacement)
        } catch (e: IllegalStateException) {
            when (e.message) {
                "PAYMENT_NOT_FOUND" -> OperationResult.Error(FailureReason.PaymentNotFound)
                "ALREADY_REVERSED" -> OperationResult.Error(FailureReason.AlreadyReversed)
                "AUTO_PURCHASE_PAYMENT" -> OperationResult.Error(
                    FailureReason.DependentTransactionsExist(
                        "This payment is linked directly to a purchase invoice. Edit or cancel the purchase instead."
                    )
                )
                "SUPPLIER_NOT_FOUND" -> OperationResult.Error(FailureReason.SupplierNotFound)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    private suspend fun reversePaymentInternal(
        paymentId: String,
        replacedByPaymentId: String?,
        reason: String,
    ) {
        val orig = paymentDao.getPaymentById(paymentId)
            ?: throw IllegalStateException("PAYMENT_NOT_FOUND")
        if (orig.isReversed) throw IllegalStateException("ALREADY_REVERSED")
        if (orig.idempotencyKey.startsWith("spay_pur_")) {
            throw IllegalStateException("AUTO_PURCHASE_PAYMENT")
        }

        val now = System.currentTimeMillis()
        val supplier = supplierDao.getSupplierById(orig.supplierId)
        val revId = UUID.randomUUID().toString()

        paymentDao.updatePayment(
            orig.copy(
                isReversed = true,
                replacedByPaymentId = replacedByPaymentId,
                updatedAt = now,
            )
        )
        paymentDao.insertPayment(
            SupplierPaymentEntity(
                id = revId,
                paymentNumber = "REV-${orig.paymentNumber}",
                supplierId = orig.supplierId,
                purchaseId = orig.purchaseId,
                accountId = orig.accountId,
                paymentMethod = orig.paymentMethod,
                amountPaise = orig.amountPaise,
                isAdvance = orig.isAdvance,
                referenceNumber = orig.referenceNumber,
                notes = reason,
                isReversed = true,
                reversalOfPaymentId = orig.id,
                idempotencyKey = "rev_spay_${orig.id}",
                paymentTimestamp = now,
                createdAt = now,
                updatedAt = now,
            )
        )

        ledgerDao.insertEntry(
            SupplierLedgerEntity(
                supplierId = orig.supplierId,
                type = SupplierLedgerType.REVERSAL,
                direction = SupplierLedgerDirection.CREDIT,
                amountPaise = orig.amountPaise,
                description = "$reason: ${orig.paymentNumber}",
                paymentMethod = orig.paymentMethod,
                referenceTransactionId = revId,
                relatedEntryId = orig.id,
                idempotencyKey = "sleg_rev_spay_${orig.id}",
                transactionTimestamp = now,
                createdAt = now,
            )
        )

        if (!orig.purchaseId.isNullOrBlank()) {
            val purchase = purchaseDao.getPurchaseById(orig.purchaseId)
            if (purchase != null) {
                val priorReturnCreditAdj = db.purchaseReturnDao().getReturnsForPurchaseOnce(purchase.id)
                    .sumOf { it.supplierCreditAdjustedPaise }
                val newPaid = (purchase.paidAmountPaise - orig.amountPaise).coerceAtLeast(0L)
                val newCredit = (purchase.totalAmountPaise - priorReturnCreditAdj - newPaid).coerceAtLeast(0L)
                val newStatus = when {
                    newCredit == 0L -> PurchasePaymentStatus.PAID
                    newPaid > 0L -> PurchasePaymentStatus.PARTIAL
                    else -> PurchasePaymentStatus.UNPAID
                }
                purchaseDao.updatePurchase(
                    purchase.copy(
                        paidAmountPaise = newPaid,
                        creditAmountPaise = newCredit,
                        paymentStatus = newStatus,
                        updatedAt = now,
                    )
                )
            }
        }

        accountTxDao.insertTransaction(
            AccountTransactionEntity(
                accountId = orig.accountId,
                direction = AccountTxDirection.INFLOW,
                amountPaise = orig.amountPaise,
                sourceType = AccountTxSourceType.REVERSAL,
                sourceId = revId,
                description = "$reason: ${orig.paymentNumber}",
                isReversed = true,
                idempotencyKey = "atx_rev_spay_${orig.id}",
                timestamp = now,
                createdAt = now,
            )
        )

        financialLedgerDao.insertEntry(
            FinancialLedgerEntryEntity(
                transactionType = FinancialTransactionType.REVERSAL,
                sourceId = revId,
                direction = FinancialDirection.CREDIT,
                amountPaise = orig.amountPaise,
                paymentMethod = orig.paymentMethod,
                accountId = orig.accountId,
                partyId = orig.supplierId,
                partyName = supplier?.name ?: "",
                description = "$reason: ${orig.paymentNumber}",
                isReversal = true,
                reversedEntryId = orig.id,
                idempotencyKey = "fl_rev_spay_${orig.id}",
                timestamp = now,
                createdAt = now,
            )
        )
    }

    private suspend fun applyPaymentToPurchase(purchase: PurchaseEntity, payPaise: Long, now: Long) {
        val newCredit = (purchase.creditAmountPaise - payPaise).coerceAtLeast(0L)
        val newPaid = (purchase.paidAmountPaise + payPaise).coerceAtMost(purchase.totalAmountPaise)
        val newStatus = when {
            newCredit == 0L -> PurchasePaymentStatus.PAID
            newPaid > 0L -> PurchasePaymentStatus.PARTIAL
            else -> PurchasePaymentStatus.UNPAID
        }
        purchaseDao.updatePurchase(
            purchase.copy(
                paidAmountPaise = newPaid,
                creditAmountPaise = newCredit,
                paymentStatus = newStatus,
                updatedAt = now,
            )
        )
    }

    suspend fun removeOrArchiveSupplier(supplierId: String): OperationResult<SupplierRemovalResult> {
        return try {
            val result = db.withTransaction {
                val supplier = supplierDao.getSupplierById(supplierId)
                    ?: throw IllegalStateException("SUPPLIER_NOT_FOUND")
                val outstanding = ledgerDao.getSupplierOutstandingOnce(supplierId)
                if (outstanding != 0L) {
                    throw OutstandingBalanceException(supplier.name, outstanding)
                }
                val ledger = ledgerDao.getLedgerForSupplierOnce(supplierId)
                val purchases = purchaseDao.getPurchasesForSupplierOnce(supplierId)
                if (ledger.isEmpty() && purchases.isEmpty()) {
                    supplierDao.deleteSupplierById(supplierId)
                    SupplierRemovalResult.DELETED_CLEANLY
                } else {
                    supplierDao.archiveSupplier(supplierId, System.currentTimeMillis())
                    SupplierRemovalResult.ARCHIVED_WITH_HISTORY
                }
            }
            OperationResult.Success(result)
        } catch (e: OutstandingBalanceException) {
            OperationResult.Error(FailureReason.SupplierHasOutstanding(e.name, e.outstandingPaise))
        } catch (e: IllegalStateException) {
            if (e.message == "SUPPLIER_NOT_FOUND") {
                OperationResult.Error(FailureReason.SupplierNotFound)
            } else {
                OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    private class OutstandingBalanceException(val name: String, val outstandingPaise: Long) : RuntimeException()
}
