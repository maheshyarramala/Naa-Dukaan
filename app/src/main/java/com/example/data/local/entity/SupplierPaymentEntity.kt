package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.SyncStatus
import java.util.UUID

@Entity(
    tableName = "supplier_payments",
    foreignKeys = [
        ForeignKey(
            entity = SupplierEntity::class,
            parentColumns = ["id"],
            childColumns = ["supplierId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = PurchaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["supplierId"]),
        Index(value = ["purchaseId"]),
        Index(value = ["accountId"]),
        Index(value = ["paymentTimestamp"]),
        Index(value = ["idempotencyKey"], unique = true),
    ],
)
data class SupplierPaymentEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val paymentNumber: String,
    val supplierId: String,
    val purchaseId: String? = null,
    val accountId: String = DefaultFinancialAccounts.CASH_ID,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val amountPaise: Long,
    val isAdvance: Boolean = false,
    val referenceNumber: String = "",
    val notes: String = "",
    val isReversed: Boolean = false,
    val reversalOfPaymentId: String? = null,
    val replacedByPaymentId: String? = null,
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val paymentTimestamp: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)
