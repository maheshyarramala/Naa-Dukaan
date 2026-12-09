package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.ExpenseCategory
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.SyncStatus
import java.util.UUID

@Entity(
    tableName = "expenses",
    indices = [
        Index(value = ["expenseTimestamp"]),
        Index(value = ["category"]),
        Index(value = ["categoryId"]),
        Index(value = ["accountId"]),
        Index(value = ["isReversed"]),
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["isReversed", "expenseTimestamp"]),
    ],
)
data class ExpenseEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val categoryId: String = DefaultExpenseCategories.fromLegacyCategory(category),
    val categoryNameSnapshot: String = "",
    val amountPaise: Long,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val accountId: String = DefaultFinancialAccounts.accountIdForPaymentMethod(paymentMethod),
    val referenceNumber: String = "",
    val receiptImageUri: String = "",
    val notes: String = "",
    val isReversed: Boolean = false,
    val reversalOfExpenseId: String? = null,
    val replacedByExpenseId: String? = null,
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val expenseTimestamp: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)
