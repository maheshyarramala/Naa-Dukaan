package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.LocaleHelper
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.AccountTransactionEntity
import com.example.data.local.entity.CashClosingAuditAction
import com.example.data.local.entity.CashClosingAuditEntity
import com.example.data.local.entity.CashClosingStatus
import com.example.data.local.entity.DailyCashClosingEntity
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.model.AccountTxDirection
import com.example.data.local.model.AccountTxSourceType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DailyCashSummary(
    val businessDateKey: String = "",
    val dayStartMillis: Long = 0L,
    val dayEndMillis: Long = 0L,
    val openingCashPaise: Long = 0L,
    val cashSalesPaise: Long = 0L,
    val cashCustomerCollectionsPaise: Long = 0L,
    val cashPurchaseRefundsPaise: Long = 0L,
    val cashTransfersInPaise: Long = 0L,
    val otherCashInflowsPaise: Long = 0L,
    val cashPurchasesPaise: Long = 0L,
    val cashSupplierPaymentsPaise: Long = 0L,
    val cashExpensesPaise: Long = 0L,
    val cashSalesRefundsPaise: Long = 0L,
    val cashTransfersOutPaise: Long = 0L,
    val otherCashOutflowsPaise: Long = 0L,
    val totalInflowsPaise: Long = 0L,
    val totalOutflowsPaise: Long = 0L,
    val expectedClosingPaise: Long = 0L,
    val transactionCount: Int = 0,
    val existingClosing: DailyCashClosingEntity? = null,
    val audits: List<CashClosingAuditEntity> = emptyList(),
)

/**
 * Module 5B — Daily Cash Closing & Reconciliation Repository.
 *
 * Accounting integrity guarantees:
 * - Reads opening balance and cash movements exclusively from FinancialAccount(CASH_ID) and AccountTransactionEntity.
 * - Expected closing cash = Opening cash + Cash inflows - Cash outflows.
 * - Saving or reopening a cash closing NEVER creates artificial sales, expenses, or financial ledger entries.
 * - Duplicate closing submissions for an already-CLOSED business day are rejected atomically.
 * - Reopening requires an explicit reason and writes an immutable CashClosingAuditEntity record.
 */
class CashClosingRepository(private val db: NaaKiranaDatabase) {

    private val accountDao = db.financialAccountDao()
    private val accountTxDao = db.accountTransactionDao()
    private val closingDao = db.cashClosingDao()

    fun observeAllClosings(): Flow<List<DailyCashClosingEntity>> = closingDao.observeAllClosings()

    fun observeRecentAudits(limit: Int = 100): Flow<List<CashClosingAuditEntity>> =
        closingDao.observeRecentAudits(limit)

    fun observeDayCashSummary(dayTimestamp: Long): Flow<DailyCashSummary> {
        val dayStart = LocaleHelper.startOfTodayMillis(dayTimestamp)
        val dayEnd = LocaleHelper.endOfDayMillis(dayTimestamp)
        val dateKey = formatBusinessDateKey(dayStart)

        return combine(
            accountDao.observeAccountWithBalance(DefaultFinancialAccounts.CASH_ID),
            accountTxDao.observeNetMovementBefore(DefaultFinancialAccounts.CASH_ID, dayStart),
            accountTxDao.observeTransactionsForAccountInRange(DefaultFinancialAccounts.CASH_ID, dayStart, dayEnd),
            closingDao.observeClosingByDateKey(dateKey),
            closingDao.observeRecentAudits(200),
        ) { cashAccount, netBefore, dayTxs, existing, allAudits ->
            val openingBase = cashAccount?.account?.openingBalancePaise ?: 0L
            val audits = if (existing != null) {
                allAudits.filter { it.closingId == existing.id }
            } else {
                emptyList()
            }
            buildSummary(
                dateKey = dateKey,
                dayStart = dayStart,
                dayEnd = dayEnd,
                openingCashPaise = openingBase + netBefore,
                dayTransactions = dayTxs,
                existingClosing = existing,
                audits = audits,
            )
        }
    }

    suspend fun computeDayCashSummaryOnce(dayTimestamp: Long): DailyCashSummary {
        val dayStart = LocaleHelper.startOfTodayMillis(dayTimestamp)
        val dayEnd = LocaleHelper.endOfDayMillis(dayTimestamp)
        val dateKey = formatBusinessDateKey(dayStart)
        val cashAccount = accountDao.getAccountById(DefaultFinancialAccounts.CASH_ID)
        val netBefore = accountTxDao.getNetMovementBeforeOnce(DefaultFinancialAccounts.CASH_ID, dayStart)
        val dayTxs = accountTxDao.getTransactionsForAccountInRangeOnce(DefaultFinancialAccounts.CASH_ID, dayStart, dayEnd)
        val existing = closingDao.getClosingByDateKeyOnce(dateKey)
        val audits = if (existing != null) closingDao.getAuditsForClosingOnce(existing.id) else emptyList()
        return buildSummary(
            dateKey = dateKey,
            dayStart = dayStart,
            dayEnd = dayEnd,
            openingCashPaise = (cashAccount?.openingBalancePaise ?: 0L) + netBefore,
            dayTransactions = dayTxs,
            existingClosing = existing,
            audits = audits,
        )
    }

    /**
     * Atomically saves a daily cash closing for the calendar day of [dayTimestamp].
     * Rejects duplicate submissions if the day is already CLOSED.
     * Re-closes if the day was previously REOPENED, appending a RECLOSED audit record.
     */
    suspend fun saveDailyClosing(
        dayTimestamp: Long,
        actualCountedPaise: Long,
        notes: String = "",
    ): OperationResult<DailyCashClosingEntity> {
        if (actualCountedPaise < 0L) {
            return OperationResult.Error(FailureReason.InvalidAmount)
        }
        val dayStart = LocaleHelper.startOfTodayMillis(dayTimestamp)
        val dayEnd = LocaleHelper.endOfDayMillis(dayTimestamp)
        val dateKey = formatBusinessDateKey(dayStart)

        return try {
            val saved = db.withTransaction {
                val existing = closingDao.getClosingByDateKeyOnce(dateKey)
                if (existing != null && existing.status == CashClosingStatus.CLOSED) {
                    throw IllegalStateException("ALREADY_CLOSED")
                }

                val cashAccount = accountDao.getAccountById(DefaultFinancialAccounts.CASH_ID)
                val netBefore = accountTxDao.getNetMovementBeforeOnce(DefaultFinancialAccounts.CASH_ID, dayStart)
                val dayTxs = accountTxDao.getTransactionsForAccountInRangeOnce(
                    DefaultFinancialAccounts.CASH_ID,
                    dayStart,
                    dayEnd,
                )
                val summary = buildSummary(
                    dateKey = dateKey,
                    dayStart = dayStart,
                    dayEnd = dayEnd,
                    openingCashPaise = (cashAccount?.openingBalancePaise ?: 0L) + netBefore,
                    dayTransactions = dayTxs,
                    existingClosing = existing,
                    audits = emptyList(),
                )
                val differencePaise = actualCountedPaise - summary.expectedClosingPaise
                val now = System.currentTimeMillis()
                val cleanNotes = notes.trim()

                if (existing == null) {
                    val entity = DailyCashClosingEntity(
                        businessDateKey = dateKey,
                        dayStartMillis = dayStart,
                        dayEndMillis = dayEnd,
                        cashAccountId = DefaultFinancialAccounts.CASH_ID,
                        openingCashPaise = summary.openingCashPaise,
                        cashSalesPaise = summary.cashSalesPaise,
                        cashCustomerCollectionsPaise = summary.cashCustomerCollectionsPaise,
                        cashPurchaseRefundsPaise = summary.cashPurchaseRefundsPaise,
                        cashTransfersInPaise = summary.cashTransfersInPaise,
                        otherCashInflowsPaise = summary.otherCashInflowsPaise,
                        cashPurchasesPaise = summary.cashPurchasesPaise,
                        cashSupplierPaymentsPaise = summary.cashSupplierPaymentsPaise,
                        cashExpensesPaise = summary.cashExpensesPaise,
                        cashSalesRefundsPaise = summary.cashSalesRefundsPaise,
                        cashTransfersOutPaise = summary.cashTransfersOutPaise,
                        otherCashOutflowsPaise = summary.otherCashOutflowsPaise,
                        totalInflowsPaise = summary.totalInflowsPaise,
                        totalOutflowsPaise = summary.totalOutflowsPaise,
                        expectedClosingPaise = summary.expectedClosingPaise,
                        actualCountedPaise = actualCountedPaise,
                        differencePaise = differencePaise,
                        status = CashClosingStatus.CLOSED,
                        notes = cleanNotes,
                        reopenCount = 0,
                        closedAt = now,
                        updatedAt = now,
                    )
                    closingDao.insertClosing(entity)
                    closingDao.insertAudit(
                        CashClosingAuditEntity(
                            closingId = entity.id,
                            businessDateKey = dateKey,
                            action = CashClosingAuditAction.CLOSED,
                            expectedClosingPaise = summary.expectedClosingPaise,
                            actualCountedPaise = actualCountedPaise,
                            differencePaise = differencePaise,
                            reasonNotes = cleanNotes,
                            timestamp = now,
                        )
                    )
                    entity
                } else {
                    val reclosed = existing.copy(
                        openingCashPaise = summary.openingCashPaise,
                        cashSalesPaise = summary.cashSalesPaise,
                        cashCustomerCollectionsPaise = summary.cashCustomerCollectionsPaise,
                        cashPurchaseRefundsPaise = summary.cashPurchaseRefundsPaise,
                        cashTransfersInPaise = summary.cashTransfersInPaise,
                        otherCashInflowsPaise = summary.otherCashInflowsPaise,
                        cashPurchasesPaise = summary.cashPurchasesPaise,
                        cashSupplierPaymentsPaise = summary.cashSupplierPaymentsPaise,
                        cashExpensesPaise = summary.cashExpensesPaise,
                        cashSalesRefundsPaise = summary.cashSalesRefundsPaise,
                        cashTransfersOutPaise = summary.cashTransfersOutPaise,
                        otherCashOutflowsPaise = summary.otherCashOutflowsPaise,
                        totalInflowsPaise = summary.totalInflowsPaise,
                        totalOutflowsPaise = summary.totalOutflowsPaise,
                        expectedClosingPaise = summary.expectedClosingPaise,
                        actualCountedPaise = actualCountedPaise,
                        differencePaise = differencePaise,
                        status = CashClosingStatus.CLOSED,
                        notes = cleanNotes,
                        closedAt = now,
                        updatedAt = now,
                    )
                    closingDao.updateClosing(reclosed)
                    closingDao.insertAudit(
                        CashClosingAuditEntity(
                            closingId = reclosed.id,
                            businessDateKey = dateKey,
                            action = CashClosingAuditAction.RECLOSED,
                            expectedClosingPaise = summary.expectedClosingPaise,
                            actualCountedPaise = actualCountedPaise,
                            differencePaise = differencePaise,
                            reasonNotes = cleanNotes,
                            timestamp = now,
                        )
                    )
                    reclosed
                }
            }
            OperationResult.Success(saved)
        } catch (e: IllegalStateException) {
            if (e.message == "ALREADY_CLOSED") {
                OperationResult.Error(FailureReason.DuplicateSubmission)
            } else {
                OperationResult.Error(FailureReason.Unexpected(e.message ?: "Cash closing failed"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Cash closing failed"))
        }
    }

    /**
     * Reopens an already-CLOSED business day with an explicit reason and preserves full audit history.
     */
    suspend fun reopenClosedDay(
        businessDateKey: String,
        reason: String,
    ): OperationResult<DailyCashClosingEntity> {
        val cleanReason = reason.trim()
        if (cleanReason.isEmpty()) {
            return OperationResult.Error(FailureReason.EmptyName)
        }
        return try {
            val reopened = db.withTransaction {
                val existing = closingDao.getClosingByDateKeyOnce(businessDateKey)
                    ?: throw IllegalStateException("NOT_FOUND")
                if (existing.status != CashClosingStatus.CLOSED) {
                    throw IllegalStateException("ALREADY_REOPENED")
                }
                val now = System.currentTimeMillis()
                val updated = existing.copy(
                    status = CashClosingStatus.REOPENED,
                    reopenCount = existing.reopenCount + 1,
                    updatedAt = now,
                )
                closingDao.updateClosing(updated)
                closingDao.insertAudit(
                    CashClosingAuditEntity(
                        closingId = existing.id,
                        businessDateKey = businessDateKey,
                        action = CashClosingAuditAction.REOPENED,
                        expectedClosingPaise = existing.expectedClosingPaise,
                        actualCountedPaise = existing.actualCountedPaise,
                        differencePaise = existing.differencePaise,
                        reasonNotes = cleanReason,
                        timestamp = now,
                    )
                )
                updated
            }
            OperationResult.Success(reopened)
        } catch (e: IllegalStateException) {
            when (e.message) {
                "NOT_FOUND" -> OperationResult.Error(FailureReason.Unexpected("Cash closing record not found"))
                "ALREADY_REOPENED" -> OperationResult.Error(FailureReason.DuplicateSubmission)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Reopen failed"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Reopen failed"))
        }
    }

    suspend fun getAuditsForClosingOnce(closingId: String): List<CashClosingAuditEntity> =
        closingDao.getAuditsForClosingOnce(closingId)

    companion object {
        fun formatBusinessDateKey(dayTimestamp: Long): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(LocaleHelper.startOfTodayMillis(dayTimestamp)))

        internal fun buildSummary(
            dateKey: String,
            dayStart: Long,
            dayEnd: Long,
            openingCashPaise: Long,
            dayTransactions: List<AccountTransactionEntity>,
            existingClosing: DailyCashClosingEntity?,
            audits: List<CashClosingAuditEntity>,
        ): DailyCashSummary {
            var cashSales = 0L
            var cashCustCollections = 0L
            var cashPurchaseRefunds = 0L
            var cashTransfersIn = 0L
            var otherInflows = 0L

            var cashPurchases = 0L
            var cashSupplierPayments = 0L
            var cashExpenses = 0L
            var cashSalesRefunds = 0L
            var cashTransfersOut = 0L
            var otherOutflows = 0L

            dayTransactions.forEach { tx ->
                when (tx.direction) {
                    AccountTxDirection.INFLOW -> when (tx.sourceType) {
                        AccountTxSourceType.SALE_PAYMENT,
                        AccountTxSourceType.EXCHANGE_PAYMENT -> cashSales += tx.amountPaise
                        AccountTxSourceType.CUSTOMER_COLLECTION -> cashCustCollections += tx.amountPaise
                        AccountTxSourceType.PURCHASE_RETURN_REFUND -> cashPurchaseRefunds += tx.amountPaise
                        AccountTxSourceType.TRANSFER_IN -> cashTransfersIn += tx.amountPaise
                        else -> otherInflows += tx.amountPaise
                    }

                    AccountTxDirection.OUTFLOW -> when (tx.sourceType) {
                        AccountTxSourceType.PURCHASE_PAYMENT -> cashPurchases += tx.amountPaise
                        AccountTxSourceType.SUPPLIER_PAYMENT -> cashSupplierPayments += tx.amountPaise
                        AccountTxSourceType.EXPENSE -> cashExpenses += tx.amountPaise
                        AccountTxSourceType.SALES_RETURN_REFUND,
                        AccountTxSourceType.EXCHANGE_REFUND -> cashSalesRefunds += tx.amountPaise
                        AccountTxSourceType.TRANSFER_OUT -> cashTransfersOut += tx.amountPaise
                        else -> otherOutflows += tx.amountPaise
                    }
                }
            }

            val totalInflows = cashSales + cashCustCollections + cashPurchaseRefunds + cashTransfersIn + otherInflows
            val totalOutflows = cashPurchases + cashSupplierPayments + cashExpenses + cashSalesRefunds + cashTransfersOut + otherOutflows
            val expectedClosing = openingCashPaise + totalInflows - totalOutflows

            return DailyCashSummary(
                businessDateKey = dateKey,
                dayStartMillis = dayStart,
                dayEndMillis = dayEnd,
                openingCashPaise = openingCashPaise,
                cashSalesPaise = cashSales,
                cashCustomerCollectionsPaise = cashCustCollections,
                cashPurchaseRefundsPaise = cashPurchaseRefunds,
                cashTransfersInPaise = cashTransfersIn,
                otherCashInflowsPaise = otherInflows,
                cashPurchasesPaise = cashPurchases,
                cashSupplierPaymentsPaise = cashSupplierPayments,
                cashExpensesPaise = cashExpenses,
                cashSalesRefundsPaise = cashSalesRefunds,
                cashTransfersOutPaise = cashTransfersOut,
                otherCashOutflowsPaise = otherOutflows,
                totalInflowsPaise = totalInflows,
                totalOutflowsPaise = totalOutflows,
                expectedClosingPaise = expectedClosing,
                transactionCount = dayTransactions.size,
                existingClosing = existingClosing,
                audits = audits,
            )
        }
    }
}
