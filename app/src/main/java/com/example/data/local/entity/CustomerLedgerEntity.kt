package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.LedgerDirection
import com.example.data.local.model.LedgerEntryType
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.SyncStatus
import java.util.UUID

@Entity(
    tableName = "customer_ledger",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["customerId"]),
        Index(value = ["transactionTimestamp"]),
        Index(value = ["type"]),
        Index(value = ["relatedEntryId"]),
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["customerId", "transactionTimestamp"]),
    ],
)
data class CustomerLedgerEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val customerId: String,
    val type: LedgerEntryType,
    val direction: LedgerDirection,
    val amountPaise: Long,
    val description: String,
    val paymentMethod: PaymentMethod = PaymentMethod.NONE,
    val referenceNumber: String = "",
    val notes: String = "",
    val relatedEntryId: String? = null,
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val transactionTimestamp: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)
