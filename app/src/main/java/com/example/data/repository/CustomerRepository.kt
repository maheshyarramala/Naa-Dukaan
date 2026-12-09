package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.AccountTransactionEntity
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.CustomerLedgerEntity
import com.example.data.local.entity.CustomerWithBalance
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.entity.FinancialLedgerEntryEntity
import com.example.data.local.entity.LedgerEntryWithCustomer
import com.example.data.local.model.AccountTxDirection
import com.example.data.local.model.AccountTxSourceType
import com.example.data.local.model.FinancialDirection
import com.example.data.local.model.FinancialTransactionType
import com.example.data.local.model.LedgerDirection
import com.example.data.local.model.LedgerEntryType
import com.example.data.local.model.PaymentMethod
import kotlinx.coroutines.flow.Flow
import java.util.UUID

data class PaymentReceipt(
    val entry: CustomerLedgerEntity,
    val updatedOutstandingPaise: Long,
)

enum class CustomerRemovalResult {
    DELETED_CLEANLY,
    ARCHIVED_WITH_HISTORY,
}

class CustomerRepository(private val db: NaaKiranaDatabase) {
    private val customerDao = db.customerDao()
    private val ledgerDao = db.customerLedgerDao()
    private val accountDao = db.financialAccountDao()
    private val accountTxDao = db.accountTransactionDao()
    private val financialLedgerDao = db.financialLedgerDao()

    fun observeCustomersWithBalance(): Flow<List<CustomerWithBalance>> =
        customerDao.observeCustomersWithBalance()

    fun observeCustomerWithBalance(customerId: String): Flow<CustomerWithBalance?> =
        customerDao.observeCustomerWithBalance(customerId)

    fun observeLedgerForCustomer(customerId: String): Flow<List<CustomerLedgerEntity>> =
        ledgerDao.observeLedgerForCustomer(customerId)

    fun observeReversedEntryIds(customerId: String): Flow<List<String>> =
        ledgerDao.observeReversedEntryIds(customerId)

    fun observeTotalCustomerUdhaarPaise(): Flow<Long> =
        customerDao.observeTotalCustomerUdhaarPaise()

    fun observePaymentsCollectedSince(sinceMillis: Long): Flow<Long> =
        ledgerDao.observePaymentsCollectedSince(sinceMillis)

    fun observeRecentLedgerEntries(sinceMillis: Long = 0L, limit: Int = 25): Flow<List<LedgerEntryWithCustomer>> =
        ledgerDao.observeRecentLedgerEntries(sinceMillis, limit)

    fun observeCustomerPurchaseStats(customerId: String) =
        customerDao.observeCustomerPurchaseStats(customerId)

    fun observeSalesForCustomer(customerId: String): Flow<List<com.example.data.local.entity.SaleEntity>> =
        db.saleDao().observeSalesForCustomer(customerId)

    suspend fun getCustomerWithBalanceOnce(customerId: String): CustomerWithBalance? =
        customerDao.getCustomerWithBalanceOnce(customerId)

    suspend fun getLedgerOnce(customerId: String): List<CustomerLedgerEntity> =
        ledgerDao.getLedgerForCustomerOnce(customerId)

    suspend fun addCustomer(
        name: String,
        mobileNumber: String,
        address: String,
        openingBalancePaise: Long,
        notes: String,
        openingDescription: String,
    ): OperationResult<CustomerEntity> {
        if (name.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        if (openingBalancePaise < 0L) return OperationResult.Error(FailureReason.InvalidAmount)

        val now = System.currentTimeMillis()
        val customerId = UUID.randomUUID().toString()
        val customer = CustomerEntity(
            id = customerId,
            name = name.trim(),
            mobileNumber = mobileNumber.trim(),
            address = address.trim(),
            openingBalancePaise = openingBalancePaise,
            notes = notes.trim(),
            createdAt = now,
            updatedAt = now,
        )

        db.withTransaction {
            customerDao.insertCustomer(customer)
            if (openingBalancePaise > 0L) {
                ledgerDao.insertEntry(
                    CustomerLedgerEntity(
                        customerId = customerId,
                        type = LedgerEntryType.OPENING_BALANCE,
                        direction = LedgerDirection.DEBIT,
                        amountPaise = openingBalancePaise,
                        description = openingDescription,
                        paymentMethod = PaymentMethod.NONE,
                        notes = notes.trim(),
                        transactionTimestamp = now,
                        createdAt = now,
                    )
                )
            }
        }
        return OperationResult.Success(customer)
    }

    suspend fun updateCustomer(
        customerId: String,
        name: String,
        mobileNumber: String,
        address: String,
        notes: String,
    ): OperationResult<CustomerEntity> {
        if (name.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        val existing = customerDao.getCustomerById(customerId)
            ?: return OperationResult.Error(FailureReason.CustomerNotFound)

        val updated = existing.copy(
            name = name.trim(),
            mobileNumber = mobileNumber.trim(),
            address = address.trim(),
            notes = notes.trim(),
            updatedAt = System.currentTimeMillis(),
        )
        customerDao.updateCustomer(updated)
        return OperationResult.Success(updated)
    }

    suspend fun addLedgerEntry(
        customerId: String,
        type: LedgerEntryType,
        direction: LedgerDirection,
        amountPaise: Long,
        description: String,
        paymentMethod: PaymentMethod = PaymentMethod.NONE,
        referenceNumber: String = "",
        notes: String = "",
        transactionTimestamp: Long = System.currentTimeMillis(),
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): OperationResult<CustomerLedgerEntity> {
        if (amountPaise <= 0L) return OperationResult.Error(FailureReason.InvalidAmount)
        return try {
            val entry = db.withTransaction {
                customerDao.getCustomerById(customerId)
                    ?: throw IllegalStateException("CUSTOMER_NOT_FOUND")
                if (ledgerDao.findByIdempotencyKey(idempotencyKey) != null) {
                    throw IllegalStateException("DUPLICATE_SUBMISSION")
                }
                val newEntry = CustomerLedgerEntity(
                    customerId = customerId,
                    type = type,
                    direction = direction,
                    amountPaise = amountPaise,
                    description = description.trim(),
                    paymentMethod = paymentMethod,
                    referenceNumber = referenceNumber.trim(),
                    notes = notes.trim(),
                    idempotencyKey = idempotencyKey,
                    transactionTimestamp = transactionTimestamp,
                    createdAt = System.currentTimeMillis(),
                )
                ledgerDao.insertEntry(newEntry)
                newEntry
            }
            OperationResult.Success(entry)
        } catch (e: IllegalStateException) {
            when (e.message) {
                "CUSTOMER_NOT_FOUND" -> OperationResult.Error(FailureReason.CustomerNotFound)
                "DUPLICATE_SUBMISSION" -> OperationResult.Error(FailureReason.DuplicateSubmission)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    suspend fun recordPayment(
        customerId: String,
        amountPaise: Long,
        paymentMethod: PaymentMethod,
        description: String,
        referenceNumber: String = "",
        notes: String = "",
        allowAdvancePayment: Boolean = false,
        transactionTimestamp: Long = System.currentTimeMillis(),
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): OperationResult<PaymentReceipt> {
        if (amountPaise <= 0L) return OperationResult.Error(FailureReason.InvalidAmount)

        return try {
            val receipt = db.withTransaction {
                val customer = customerDao.getCustomerById(customerId)
                    ?: throw IllegalStateException("CUSTOMER_NOT_FOUND")

                if (ledgerDao.findByIdempotencyKey(idempotencyKey) != null) {
                    throw IllegalStateException("DUPLICATE_SUBMISSION")
                }

                val currentOutstanding = ledgerDao.getCustomerOutstandingOnce(customerId)
                if (!allowAdvancePayment && amountPaise > currentOutstanding) {
                    throw OverpayException(amountPaise, currentOutstanding)
                }

                val now = System.currentTimeMillis()
                val effectiveMethod = if (paymentMethod == PaymentMethod.NONE) PaymentMethod.CASH else paymentMethod
                val entry = CustomerLedgerEntity(
                    customerId = customerId,
                    type = LedgerEntryType.PAYMENT_RECEIVED,
                    direction = LedgerDirection.CREDIT,
                    amountPaise = amountPaise,
                    description = description.trim(),
                    paymentMethod = effectiveMethod,
                    referenceNumber = referenceNumber.trim(),
                    notes = notes.trim(),
                    idempotencyKey = idempotencyKey,
                    transactionTimestamp = transactionTimestamp,
                    createdAt = now,
                )
                ledgerDao.insertEntry(entry)

                val accountId = DefaultFinancialAccounts.accountIdForPaymentMethod(effectiveMethod)
                accountDao.insertSeeds(DefaultFinancialAccounts.seedList)
                accountTxDao.insertTransaction(
                    AccountTransactionEntity(
                        accountId = accountId,
                        direction = AccountTxDirection.INFLOW,
                        amountPaise = amountPaise,
                        sourceType = AccountTxSourceType.CUSTOMER_COLLECTION,
                        sourceId = entry.id,
                        description = "${customer.name} • ${entry.description}",
                        referenceNumber = referenceNumber.trim(),
                        idempotencyKey = "atx_cl_${entry.id}",
                        timestamp = transactionTimestamp,
                        createdAt = now,
                    )
                )
                financialLedgerDao.insertEntry(
                    FinancialLedgerEntryEntity(
                        transactionType = FinancialTransactionType.CUSTOMER_PAYMENT,
                        sourceId = entry.id,
                        direction = FinancialDirection.CREDIT,
                        amountPaise = amountPaise,
                        paymentMethod = effectiveMethod,
                        accountId = accountId,
                        partyId = customerId,
                        partyName = customer.name,
                        description = entry.description,
                        idempotencyKey = "fl_cl_${entry.id}",
                        timestamp = transactionTimestamp,
                        createdAt = now,
                    )
                )

                val updatedBalance = ledgerDao.getCustomerOutstandingOnce(customerId)
                PaymentReceipt(entry = entry, updatedOutstandingPaise = updatedBalance)
            }
            OperationResult.Success(receipt)
        } catch (e: OverpayException) {
            OperationResult.Error(
                FailureReason.PaymentExceedsDue(e.paymentPaise, e.outstandingPaise)
            )
        } catch (e: IllegalStateException) {
            when (e.message) {
                "CUSTOMER_NOT_FOUND" -> OperationResult.Error(FailureReason.CustomerNotFound)
                "DUPLICATE_SUBMISSION" -> OperationResult.Error(FailureReason.DuplicateSubmission)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    suspend fun reverseLedgerEntry(
        entryId: String,
        reversalDescriptionPrefix: String,
    ): OperationResult<CustomerLedgerEntity> {
        return try {
            val reversal = db.withTransaction {
                val original = ledgerDao.getEntryById(entryId)
                    ?: throw IllegalStateException("ENTRY_NOT_FOUND")
                if (original.type == LedgerEntryType.REVERSAL) {
                    throw IllegalStateException("ALREADY_REVERSED")
                }
                if (ledgerDao.isEntryReversed(entryId)) {
                    throw IllegalStateException("ALREADY_REVERSED")
                }
                if (isSaleLinkedLedgerEntry(original)) {
                    throw IllegalStateException("SALE_LINKED")
                }
                val oppositeDirection = if (original.direction == LedgerDirection.DEBIT) {
                    LedgerDirection.CREDIT
                } else {
                    LedgerDirection.DEBIT
                }
                val now = System.currentTimeMillis()
                val rev = CustomerLedgerEntity(
                    customerId = original.customerId,
                    type = LedgerEntryType.REVERSAL,
                    direction = oppositeDirection,
                    amountPaise = original.amountPaise,
                    description = "$reversalDescriptionPrefix: ${original.description}".trim(),
                    paymentMethod = original.paymentMethod,
                    relatedEntryId = original.id,
                    notes = original.notes,
                    transactionTimestamp = now,
                    createdAt = now,
                )
                ledgerDao.insertEntry(rev)

                if (original.type == LedgerEntryType.PAYMENT_RECEIVED) {
                    val effectiveMethod = if (original.paymentMethod == PaymentMethod.NONE) PaymentMethod.CASH else original.paymentMethod
                    val accountId = DefaultFinancialAccounts.accountIdForPaymentMethod(effectiveMethod)
                    val customer = customerDao.getCustomerById(original.customerId)
                    accountDao.insertSeeds(DefaultFinancialAccounts.seedList)
                    accountTxDao.insertTransaction(
                        AccountTransactionEntity(
                            accountId = accountId,
                            direction = AccountTxDirection.OUTFLOW,
                            amountPaise = original.amountPaise,
                            sourceType = AccountTxSourceType.REVERSAL,
                            sourceId = rev.id,
                            description = rev.description,
                            isReversed = true,
                            idempotencyKey = "atx_cl_rev_${rev.id}",
                            timestamp = now,
                            createdAt = now,
                        )
                    )
                    financialLedgerDao.insertEntry(
                        FinancialLedgerEntryEntity(
                            transactionType = FinancialTransactionType.REVERSAL,
                            sourceId = rev.id,
                            direction = FinancialDirection.DEBIT,
                            amountPaise = original.amountPaise,
                            paymentMethod = effectiveMethod,
                            accountId = accountId,
                            partyId = original.customerId,
                            partyName = customer?.name ?: "",
                            description = rev.description,
                            isReversal = true,
                            reversedEntryId = original.id,
                            idempotencyKey = "fl_cl_rev_${rev.id}",
                            timestamp = now,
                            createdAt = now,
                        )
                    )
                }
                rev
            }
            OperationResult.Success(reversal)
        } catch (e: IllegalStateException) {
            when (e.message) {
                "ENTRY_NOT_FOUND" -> OperationResult.Error(FailureReason.EntryNotFound)
                "ALREADY_REVERSED" -> OperationResult.Error(FailureReason.AlreadyReversed)
                "SALE_LINKED" -> OperationResult.Error(
                    FailureReason.DependentTransactionsExist("Linked to a Sale invoice; cancel or edit the parent Sale instead.")
                )
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    /**
     * Atomically reverses an existing customer payment (ledger + account inflow + financial ledger)
     * and records the edited replacement payment inside a single Room transaction.
     */
    suspend fun editCustomerPaymentSafely(
        originalEntryId: String,
        newAmountPaise: Long,
        newPaymentMethod: PaymentMethod,
        newDescription: String,
        newReferenceNumber: String = "",
        newNotes: String = "",
        allowAdvancePayment: Boolean = true,
        newTimestamp: Long = System.currentTimeMillis(),
    ): OperationResult<PaymentReceipt> {
        if (newAmountPaise <= 0L) return OperationResult.Error(FailureReason.InvalidAmount)
        return try {
            val receipt = db.withTransaction {
                val original = ledgerDao.getEntryById(originalEntryId)
                    ?: throw IllegalStateException("ENTRY_NOT_FOUND")
                if (original.type != LedgerEntryType.PAYMENT_RECEIVED) {
                    throw IllegalStateException("ENTRY_NOT_FOUND")
                }
                if (ledgerDao.isEntryReversed(originalEntryId)) {
                    throw IllegalStateException("ALREADY_REVERSED")
                }
                val customer = customerDao.getCustomerById(original.customerId)
                    ?: throw IllegalStateException("CUSTOMER_NOT_FOUND")

                val now = System.currentTimeMillis()
                // 1. Reverse original payment across customer ledger, account tx, and financial ledger
                val rev = CustomerLedgerEntity(
                    customerId = original.customerId,
                    type = LedgerEntryType.REVERSAL,
                    direction = LedgerDirection.DEBIT,
                    amountPaise = original.amountPaise,
                    description = "Edited: ${original.description}".trim(),
                    paymentMethod = original.paymentMethod,
                    relatedEntryId = original.id,
                    notes = original.notes,
                    transactionTimestamp = now,
                    createdAt = now,
                )
                ledgerDao.insertEntry(rev)

                val origMethod = if (original.paymentMethod == PaymentMethod.NONE) PaymentMethod.CASH else original.paymentMethod
                val origAccountId = DefaultFinancialAccounts.accountIdForPaymentMethod(origMethod)
                accountDao.insertSeeds(DefaultFinancialAccounts.seedList)
                accountTxDao.insertTransaction(
                    AccountTransactionEntity(
                        accountId = origAccountId,
                        direction = AccountTxDirection.OUTFLOW,
                        amountPaise = original.amountPaise,
                        sourceType = AccountTxSourceType.REVERSAL,
                        sourceId = rev.id,
                        description = rev.description,
                        isReversed = true,
                        idempotencyKey = "atx_cl_rev_${rev.id}",
                        timestamp = now,
                        createdAt = now,
                    )
                )
                financialLedgerDao.insertEntry(
                    FinancialLedgerEntryEntity(
                        transactionType = FinancialTransactionType.REVERSAL,
                        sourceId = rev.id,
                        direction = FinancialDirection.DEBIT,
                        amountPaise = original.amountPaise,
                        paymentMethod = origMethod,
                        accountId = origAccountId,
                        partyId = original.customerId,
                        partyName = customer.name,
                        description = rev.description,
                        isReversal = true,
                        reversedEntryId = original.id,
                        idempotencyKey = "fl_cl_rev_${rev.id}",
                        timestamp = now,
                        createdAt = now,
                    )
                )

                // Check overpayment against restored outstanding if advance is disallowed
                val restoredOutstanding = ledgerDao.getCustomerOutstandingOnce(original.customerId)
                if (!allowAdvancePayment && newAmountPaise > restoredOutstanding) {
                    throw OverpayException(newAmountPaise, restoredOutstanding)
                }

                // 2. Insert replacement payment across customer ledger, account tx, and financial ledger
                val effectiveMethod = if (newPaymentMethod == PaymentMethod.NONE) PaymentMethod.CASH else newPaymentMethod
                val replacement = CustomerLedgerEntity(
                    customerId = original.customerId,
                    type = LedgerEntryType.PAYMENT_RECEIVED,
                    direction = LedgerDirection.CREDIT,
                    amountPaise = newAmountPaise,
                    description = newDescription.trim().ifBlank { original.description },
                    paymentMethod = effectiveMethod,
                    referenceNumber = newReferenceNumber.trim(),
                    notes = newNotes.trim(),
                    relatedEntryId = original.id,
                    transactionTimestamp = newTimestamp,
                    createdAt = now,
                )
                ledgerDao.insertEntry(replacement)

                val newAccountId = DefaultFinancialAccounts.accountIdForPaymentMethod(effectiveMethod)
                accountTxDao.insertTransaction(
                    AccountTransactionEntity(
                        accountId = newAccountId,
                        direction = AccountTxDirection.INFLOW,
                        amountPaise = newAmountPaise,
                        sourceType = AccountTxSourceType.CUSTOMER_COLLECTION,
                        sourceId = replacement.id,
                        description = "${customer.name} • ${replacement.description}",
                        referenceNumber = newReferenceNumber.trim(),
                        idempotencyKey = "atx_cl_${replacement.id}",
                        timestamp = newTimestamp,
                        createdAt = now,
                    )
                )
                financialLedgerDao.insertEntry(
                    FinancialLedgerEntryEntity(
                        transactionType = FinancialTransactionType.CUSTOMER_PAYMENT,
                        sourceId = replacement.id,
                        direction = FinancialDirection.CREDIT,
                        amountPaise = newAmountPaise,
                        paymentMethod = effectiveMethod,
                        accountId = newAccountId,
                        partyId = original.customerId,
                        partyName = customer.name,
                        description = replacement.description,
                        idempotencyKey = "fl_cl_${replacement.id}",
                        timestamp = newTimestamp,
                        createdAt = now,
                    )
                )

                val updatedBalance = ledgerDao.getCustomerOutstandingOnce(original.customerId)
                PaymentReceipt(entry = replacement, updatedOutstandingPaise = updatedBalance)
            }
            OperationResult.Success(receipt)
        } catch (e: OverpayException) {
            OperationResult.Error(FailureReason.PaymentExceedsDue(e.paymentPaise, e.outstandingPaise))
        } catch (e: IllegalStateException) {
            when (e.message) {
                "ENTRY_NOT_FOUND" -> OperationResult.Error(FailureReason.EntryNotFound)
                "ALREADY_REVERSED" -> OperationResult.Error(FailureReason.AlreadyReversed)
                "CUSTOMER_NOT_FOUND" -> OperationResult.Error(FailureReason.CustomerNotFound)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    /**
     * Atomically reverses a standalone manual udhaar debit (not linked to a Sale invoice)
     * and posts the replacement entry inside a single transaction.
     */
    suspend fun editManualUdhaarSafely(
        originalEntryId: String,
        newAmountPaise: Long,
        newDescription: String,
        newNotes: String = "",
        newTimestamp: Long = System.currentTimeMillis(),
    ): OperationResult<CustomerLedgerEntity> {
        if (newAmountPaise <= 0L) return OperationResult.Error(FailureReason.InvalidAmount)
        return try {
            val replacement = db.withTransaction {
                val original = ledgerDao.getEntryById(originalEntryId)
                    ?: throw IllegalStateException("ENTRY_NOT_FOUND")
                if (original.type == LedgerEntryType.REVERSAL || ledgerDao.isEntryReversed(originalEntryId)) {
                    throw IllegalStateException("ALREADY_REVERSED")
                }
                if (isSaleLinkedLedgerEntry(original)) {
                    throw IllegalStateException("SALE_LINKED")
                }

                val now = System.currentTimeMillis()
                val oppositeDirection = if (original.direction == LedgerDirection.DEBIT) {
                    LedgerDirection.CREDIT
                } else {
                    LedgerDirection.DEBIT
                }
                ledgerDao.insertEntry(
                    CustomerLedgerEntity(
                        customerId = original.customerId,
                        type = LedgerEntryType.REVERSAL,
                        direction = oppositeDirection,
                        amountPaise = original.amountPaise,
                        description = "Edited: ${original.description}".trim(),
                        paymentMethod = original.paymentMethod,
                        relatedEntryId = original.id,
                        notes = original.notes,
                        transactionTimestamp = now,
                        createdAt = now,
                    )
                )

                val updated = CustomerLedgerEntity(
                    customerId = original.customerId,
                    type = original.type,
                    direction = original.direction,
                    amountPaise = newAmountPaise,
                    description = newDescription.trim().ifBlank { original.description },
                    paymentMethod = original.paymentMethod,
                    referenceNumber = original.referenceNumber,
                    relatedEntryId = original.id,
                    notes = newNotes.trim(),
                    transactionTimestamp = newTimestamp,
                    createdAt = now,
                )
                ledgerDao.insertEntry(updated)
                updated
            }
            OperationResult.Success(replacement)
        } catch (e: IllegalStateException) {
            when (e.message) {
                "ENTRY_NOT_FOUND" -> OperationResult.Error(FailureReason.EntryNotFound)
                "ALREADY_REVERSED" -> OperationResult.Error(FailureReason.AlreadyReversed)
                "SALE_LINKED" -> OperationResult.Error(
                    FailureReason.DependentTransactionsExist("Linked to a Sale invoice; edit or cancel the Sale instead.")
                )
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    suspend fun removeOrArchiveCustomer(customerId: String): OperationResult<CustomerRemovalResult> {
        return try {
            val result = db.withTransaction {
                val customer = customerDao.getCustomerById(customerId)
                    ?: throw IllegalStateException("CUSTOMER_NOT_FOUND")
                val outstanding = ledgerDao.getCustomerOutstandingOnce(customerId)
                if (outstanding != 0L) {
                    throw OutstandingBalanceException(customer.name, outstanding)
                }
                val entries = ledgerDao.getLedgerForCustomerOnce(customerId)
                if (entries.isEmpty()) {
                    customerDao.deleteCustomerById(customerId)
                    CustomerRemovalResult.DELETED_CLEANLY
                } else {
                    customerDao.archiveCustomer(customerId, System.currentTimeMillis())
                    CustomerRemovalResult.ARCHIVED_WITH_HISTORY
                }
            }
            OperationResult.Success(result)
        } catch (e: OutstandingBalanceException) {
            OperationResult.Error(FailureReason.CustomerHasOutstanding(e.name, e.outstandingPaise))
        } catch (e: IllegalStateException) {
            if (e.message == "CUSTOMER_NOT_FOUND") {
                OperationResult.Error(FailureReason.CustomerNotFound)
            } else {
                OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    companion object {
        fun isSaleLinkedLedgerEntry(entry: CustomerLedgerEntity): Boolean =
            entry.idempotencyKey.startsWith("pos_credit_") || entry.idempotencyKey.startsWith("sale_")
    }

    private class OverpayException(val paymentPaise: Long, val outstandingPaise: Long) : RuntimeException()
    private class OutstandingBalanceException(val name: String, val outstandingPaise: Long) : RuntimeException()
}
