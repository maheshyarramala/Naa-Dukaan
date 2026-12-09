package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

enum class CashClosingStatus {
    CLOSED,
    REOPENED,
}

enum class CashClosingAuditAction {
    CLOSED,
    REOPENED,
    RECLOSED,
}

/**
 * Daily physical cash reconciliation record for a business day (yyyy-MM-dd).
 * Strictly isolated from income/expense/sales accounting — reconciliation variances are tracked
 * here as physical cash differences without mutating historical ledger transactions.
 */
@Entity(
    tableName = "daily_cash_closings",
    indices = [
        Index(value = ["businessDateKey"], unique = true),
        Index(value = ["dayStartMillis"]),
        Index(value = ["status"]),
    ],
)
data class DailyCashClosingEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val businessDateKey: String, // yyyy-MM-dd in local calendar
    val dayStartMillis: Long,
    val dayEndMillis: Long,
    val cashAccountId: String = DefaultFinancialAccounts.CASH_ID,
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
    val actualCountedPaise: Long = 0L,
    val differencePaise: Long = 0L, // actualCountedPaise - expectedClosingPaise (<0 shortage, >0 excess)
    val status: CashClosingStatus = CashClosingStatus.CLOSED,
    val notes: String = "",
    val reopenCount: Int = 0,
    val closedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

/**
 * Immutable audit trail entry recorded whenever a daily cash closing is saved, reopened, or reclosed.
 */
@Entity(
    tableName = "cash_closing_audits",
    foreignKeys = [
        ForeignKey(
            entity = DailyCashClosingEntity::class,
            parentColumns = ["id"],
            childColumns = ["closingId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["closingId"]),
        Index(value = ["businessDateKey"]),
        Index(value = ["timestamp"]),
    ],
)
data class CashClosingAuditEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val closingId: String,
    val businessDateKey: String,
    val action: CashClosingAuditAction,
    val expectedClosingPaise: Long,
    val actualCountedPaise: Long,
    val differencePaise: Long,
    val reasonNotes: String = "",
    val timestamp: Long = System.currentTimeMillis(),
)
