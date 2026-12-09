package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.dao.AccountCashFlowAggregate
import com.example.data.local.entity.AccountTransactionEntity
import com.example.data.local.entity.AccountWithBalance
import com.example.data.local.entity.FinancialAccountEntity
import com.example.data.local.entity.FinancialLedgerEntryEntity
import com.example.data.local.model.AccountTxDirection
import com.example.data.local.model.AccountTxSourceType
import com.example.data.local.model.FinancialAccountType
import com.example.data.local.model.FinancialDirection
import com.example.data.local.model.FinancialTransactionType
import com.example.data.local.model.PaymentMethod
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class AccountsRepository(private val db: NaaKiranaDatabase) {
    private val accountDao = db.financialAccountDao()
    private val txDao = db.accountTransactionDao()
    private val financialLedgerDao = db.financialLedgerDao()

    fun observeActiveAccountsWithBalance(): Flow<List<AccountWithBalance>> =
        accountDao.observeActiveAccountsWithBalance()

    fun observeAccountWithBalance(accountId: String): Flow<AccountWithBalance?> =
        accountDao.observeAccountWithBalance(accountId)

    fun observeTransactionsForAccount(accountId: String): Flow<List<AccountTransactionEntity>> =
        txDao.observeTransactionsForAccount(accountId)

    fun observeTransactionsInRange(startMillis: Long, endMillis: Long): Flow<List<AccountTransactionEntity>> =
        txDao.observeTransactionsInRange(startMillis, endMillis)

    fun observeOperatingCashFlowByAccountInRange(
        startMillis: Long,
        endMillis: Long,
    ): Flow<List<AccountCashFlowAggregate>> =
        txDao.observeOperatingCashFlowByAccountInRange(startMillis, endMillis)

    suspend fun getActiveAccountsOnce(): List<FinancialAccountEntity> =
        accountDao.getActiveAccountsOnce()

    suspend fun addBankOrCustomAccount(
        name: String,
        teluguName: String = "",
        type: FinancialAccountType = FinancialAccountType.BANK,
        bankName: String = "",
        accountNumberLast4: String = "",
        openingBalancePaise: Long = 0L,
    ): OperationResult<FinancialAccountEntity> {
        if (name.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        if (openingBalancePaise < 0L) return OperationResult.Error(FailureReason.InvalidAmount)

        val now = System.currentTimeMillis()
        val sort = accountDao.getMaxSortOrder() + 1
        val account = FinancialAccountEntity(
            id = "acc_${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            teluguName = teluguName.trim().ifBlank { name.trim() },
            type = type,
            bankName = bankName.trim(),
            accountNumberLast4 = accountNumberLast4.trim(),
            openingBalancePaise = openingBalancePaise,
            isDefault = false,
            isActive = true,
            sortOrder = sort,
            createdAt = now,
            updatedAt = now,
        )
        accountDao.insertAccount(account)
        return OperationResult.Success(account)
    }

    suspend fun updateAccountOpeningOrMetadata(
        accountId: String,
        name: String,
        teluguName: String,
        bankName: String,
        accountNumberLast4: String,
        openingBalancePaise: Long,
    ): OperationResult<FinancialAccountEntity> {
        if (name.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        if (openingBalancePaise < 0L) return OperationResult.Error(FailureReason.InvalidAmount)

        val existing = accountDao.getAccountById(accountId)
            ?: return OperationResult.Error(FailureReason.AccountNotFound)
        val updated = existing.copy(
            name = name.trim(),
            teluguName = teluguName.trim().ifBlank { name.trim() },
            bankName = bankName.trim(),
            accountNumberLast4 = accountNumberLast4.trim(),
            openingBalancePaise = openingBalancePaise,
            updatedAt = System.currentTimeMillis(),
        )
        accountDao.updateAccount(updated)
        return OperationResult.Success(updated)
    }

    /**
     * Atomic 2-legged internal transfer (e.g., Cash -> Bank, UPI -> Bank).
     * Excluded from P&L income/expense totals because it is a balance sheet transfer.
     */
    suspend fun transferBetweenAccounts(
        fromAccountId: String,
        toAccountId: String,
        amountPaise: Long,
        notes: String = "",
        referenceNumber: String = "",
        timestamp: Long = System.currentTimeMillis(),
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): OperationResult<Unit> {
        if (amountPaise <= 0L) return OperationResult.Error(FailureReason.InvalidAmount)
        if (fromAccountId == toAccountId) return OperationResult.Error(FailureReason.SameAccountTransfer)

        return try {
            db.withTransaction {
                if (txDao.findByIdempotencyKey("tr_out_$idempotencyKey") != null) {
                    throw IllegalStateException("DUPLICATE_SUBMISSION")
                }
                val fromAcc = accountDao.getAccountById(fromAccountId)
                    ?: throw IllegalStateException("ACCOUNT_NOT_FOUND")
                val toAcc = accountDao.getAccountById(toAccountId)
                    ?: throw IllegalStateException("ACCOUNT_NOT_FOUND")

                val now = System.currentTimeMillis()
                val transferId = UUID.randomUUID().toString()
                val desc = buildString {
                    append("${fromAcc.name} -> ${toAcc.name}")
                    if (notes.isNotBlank()) append(" • ${notes.trim()}")
                }

                txDao.insertTransactions(
                    listOf(
                        AccountTransactionEntity(
                            accountId = fromAcc.id,
                            direction = AccountTxDirection.OUTFLOW,
                            amountPaise = amountPaise,
                            sourceType = AccountTxSourceType.TRANSFER_OUT,
                            sourceId = transferId,
                            counterpartyAccountId = toAcc.id,
                            description = desc,
                            referenceNumber = referenceNumber.trim(),
                            idempotencyKey = "tr_out_$idempotencyKey",
                            timestamp = timestamp,
                            createdAt = now,
                        ),
                        AccountTransactionEntity(
                            accountId = toAcc.id,
                            direction = AccountTxDirection.INFLOW,
                            amountPaise = amountPaise,
                            sourceType = AccountTxSourceType.TRANSFER_IN,
                            sourceId = transferId,
                            counterpartyAccountId = fromAcc.id,
                            description = desc,
                            referenceNumber = referenceNumber.trim(),
                            idempotencyKey = "tr_in_$idempotencyKey",
                            timestamp = timestamp,
                            createdAt = now,
                        ),
                    )
                )

                financialLedgerDao.insertEntry(
                    FinancialLedgerEntryEntity(
                        transactionType = FinancialTransactionType.ACCOUNT_TRANSFER,
                        sourceId = transferId,
                        direction = FinancialDirection.CREDIT,
                        amountPaise = amountPaise,
                        paymentMethod = PaymentMethod.BANK_TRANSFER,
                        accountId = toAcc.id,
                        partyId = fromAcc.id,
                        partyName = fromAcc.name,
                        description = desc,
                        idempotencyKey = "fl_tr_$idempotencyKey",
                        timestamp = timestamp,
                        createdAt = now,
                    )
                )
            }
            OperationResult.Success(Unit)
        } catch (e: IllegalStateException) {
            when (e.message) {
                "DUPLICATE_SUBMISSION" -> OperationResult.Error(FailureReason.DuplicateSubmission)
                "ACCOUNT_NOT_FOUND" -> OperationResult.Error(FailureReason.AccountNotFound)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    fun observeAllTransfers(): Flow<List<AccountTransactionEntity>> =
        txDao.observeTransferOutTransactions()

    /**
     * Atomically reverses BOTH legs (TRANSFER_OUT and TRANSFER_IN) of an account transfer.
     * Preserves P&L neutrality while restoring exact source and destination balances.
     */
    suspend fun reverseTransfer(
        transferId: String,
        reason: String = "Reversed",
    ): OperationResult<Unit> {
        if (reason.isBlank()) return OperationResult.Error(FailureReason.MissingReason)
        return try {
            db.withTransaction {
                reverseTransferInternal(transferId = transferId, reason = reason.trim())
            }
            OperationResult.Success(Unit)
        } catch (e: IllegalStateException) {
            when (e.message) {
                "ENTRY_NOT_FOUND" -> OperationResult.Error(FailureReason.EntryNotFound)
                "ALREADY_REVERSED" -> OperationResult.Error(FailureReason.AlreadyReversed)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    /**
     * Atomically reverses both original transfer legs and posts a replacement 2-legged transfer.
     */
    suspend fun editTransferSafely(
        originalTransferId: String,
        newFromAccountId: String,
        newToAccountId: String,
        newAmountPaise: Long,
        newNotes: String = "",
        newReferenceNumber: String = "",
        newTimestamp: Long = System.currentTimeMillis(),
    ): OperationResult<String> {
        if (newAmountPaise <= 0L) return OperationResult.Error(FailureReason.InvalidAmount)
        if (newFromAccountId == newToAccountId) return OperationResult.Error(FailureReason.SameAccountTransfer)

        return try {
            val newTransferId = db.withTransaction {
                val fromAcc = accountDao.getAccountById(newFromAccountId)
                    ?: throw IllegalStateException("ACCOUNT_NOT_FOUND")
                val toAcc = accountDao.getAccountById(newToAccountId)
                    ?: throw IllegalStateException("ACCOUNT_NOT_FOUND")

                reverseTransferInternal(
                    transferId = originalTransferId,
                    reason = "Edited -> ${fromAcc.name} -> ${toAcc.name}",
                )

                val now = System.currentTimeMillis()
                val replacementId = UUID.randomUUID().toString()
                val replacementKey = UUID.randomUUID().toString()
                val desc = buildString {
                    append("${fromAcc.name} -> ${toAcc.name}")
                    if (newNotes.isNotBlank()) append(" • ${newNotes.trim()}")
                }

                txDao.insertTransactions(
                    listOf(
                        AccountTransactionEntity(
                            accountId = fromAcc.id,
                            direction = AccountTxDirection.OUTFLOW,
                            amountPaise = newAmountPaise,
                            sourceType = AccountTxSourceType.TRANSFER_OUT,
                            sourceId = replacementId,
                            counterpartyAccountId = toAcc.id,
                            description = desc,
                            referenceNumber = newReferenceNumber.trim(),
                            idempotencyKey = "tr_out_$replacementKey",
                            timestamp = newTimestamp,
                            createdAt = now,
                        ),
                        AccountTransactionEntity(
                            accountId = toAcc.id,
                            direction = AccountTxDirection.INFLOW,
                            amountPaise = newAmountPaise,
                            sourceType = AccountTxSourceType.TRANSFER_IN,
                            sourceId = replacementId,
                            counterpartyAccountId = fromAcc.id,
                            description = desc,
                            referenceNumber = newReferenceNumber.trim(),
                            idempotencyKey = "tr_in_$replacementKey",
                            timestamp = newTimestamp,
                            createdAt = now,
                        ),
                    )
                )

                financialLedgerDao.insertEntry(
                    FinancialLedgerEntryEntity(
                        transactionType = FinancialTransactionType.ACCOUNT_TRANSFER,
                        sourceId = replacementId,
                        direction = FinancialDirection.CREDIT,
                        amountPaise = newAmountPaise,
                        paymentMethod = PaymentMethod.BANK_TRANSFER,
                        accountId = toAcc.id,
                        partyId = fromAcc.id,
                        partyName = fromAcc.name,
                        description = desc,
                        idempotencyKey = "fl_tr_$replacementKey",
                        timestamp = newTimestamp,
                        createdAt = now,
                    )
                )
                replacementId
            }
            OperationResult.Success(newTransferId)
        } catch (e: IllegalStateException) {
            when (e.message) {
                "ENTRY_NOT_FOUND" -> OperationResult.Error(FailureReason.EntryNotFound)
                "ALREADY_REVERSED" -> OperationResult.Error(FailureReason.AlreadyReversed)
                "ACCOUNT_NOT_FOUND" -> OperationResult.Error(FailureReason.AccountNotFound)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    private suspend fun reverseTransferInternal(
        transferId: String,
        reason: String,
    ) {
        val legs = txDao.getTransactionsBySourceIdOnce(transferId)
        val outLeg = legs.firstOrNull { it.sourceType == AccountTxSourceType.TRANSFER_OUT }
            ?: throw IllegalStateException("ENTRY_NOT_FOUND")
        val inLeg = legs.firstOrNull { it.sourceType == AccountTxSourceType.TRANSFER_IN }
            ?: throw IllegalStateException("ENTRY_NOT_FOUND")

        if (outLeg.isReversed || inLeg.isReversed || txDao.findByIdempotencyKey("tr_rev_out_$transferId") != null) {
            throw IllegalStateException("ALREADY_REVERSED")
        }

        val now = System.currentTimeMillis()
        txDao.markTransferLegsReversed(transferId)

        // Reverse OUTFLOW on source account with INFLOW, and INFLOW on destination account with OUTFLOW
        txDao.insertTransactions(
            listOf(
                AccountTransactionEntity(
                    accountId = outLeg.accountId,
                    direction = AccountTxDirection.INFLOW,
                    amountPaise = outLeg.amountPaise,
                    sourceType = AccountTxSourceType.REVERSAL,
                    sourceId = transferId,
                    counterpartyAccountId = inLeg.accountId,
                    description = "$reason: ${outLeg.description}",
                    referenceNumber = outLeg.referenceNumber,
                    isReversed = true,
                    idempotencyKey = "tr_rev_out_$transferId",
                    timestamp = now,
                    createdAt = now,
                ),
                AccountTransactionEntity(
                    accountId = inLeg.accountId,
                    direction = AccountTxDirection.OUTFLOW,
                    amountPaise = inLeg.amountPaise,
                    sourceType = AccountTxSourceType.REVERSAL,
                    sourceId = transferId,
                    counterpartyAccountId = outLeg.accountId,
                    description = "$reason: ${inLeg.description}",
                    referenceNumber = inLeg.referenceNumber,
                    isReversed = true,
                    idempotencyKey = "tr_rev_in_$transferId",
                    timestamp = now,
                    createdAt = now,
                ),
            )
        )

        financialLedgerDao.insertEntry(
            FinancialLedgerEntryEntity(
                transactionType = FinancialTransactionType.REVERSAL,
                sourceId = transferId,
                direction = FinancialDirection.DEBIT,
                amountPaise = outLeg.amountPaise,
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                accountId = inLeg.accountId,
                partyId = outLeg.accountId,
                partyName = "",
                description = "$reason: ${outLeg.description}",
                isReversal = true,
                reversedEntryId = transferId,
                idempotencyKey = "fl_rev_tr_$transferId",
                timestamp = now,
                createdAt = now,
            )
        )
    }
}
