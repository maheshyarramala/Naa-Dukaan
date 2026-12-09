package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.SupplierLedgerDirection
import com.example.data.local.model.SupplierLedgerType
import com.example.data.local.model.SyncStatus
import java.util.UUID

@Entity(
    tableName = "supplier_ledger",
    foreignKeys = [
        ForeignKey(
            entity = SupplierEntity::class,
            parentColumns = ["id"],
            childColumns = ["supplierId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["supplierId"]),
        Index(value = ["transactionTimestamp"]),
        Index(value = ["referenceTransactionId"]),
        Index(value = ["relatedEntryId"]),
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["supplierId", "transactionTimestamp"]),
    ],
)
data class SupplierLedgerEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val supplierId: String,
    val type: SupplierLedgerType,
    val direction: SupplierLedgerDirection,
    val amountPaise: Long,
    val description: String,
    val paymentMethod: PaymentMethod = PaymentMethod.NONE,
    val referenceTransactionId: String? = null,
    val relatedEntryId: String? = null,
    val notes: String = "",
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val transactionTimestamp: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)
