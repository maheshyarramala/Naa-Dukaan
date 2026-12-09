package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.SyncStatus
import java.util.UUID

@Entity(
    tableName = "sales_returns",
    foreignKeys = [
        ForeignKey(
            entity = SaleEntity::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["saleId"]),
        Index(value = ["returnTimestamp"]),
        Index(value = ["idempotencyKey"], unique = true),
    ],
)
data class SalesReturnEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val returnNumber: String,
    val saleId: String,
    val invoiceNumberSnapshot: String,
    val customerId: String? = null,
    val customerNameSnapshot: String = "",
    val totalRefundPaise: Long,
    val cashOrUpiRefundPaise: Long = 0L,
    val creditAdjustedPaise: Long = 0L,
    val refundMethod: PaymentMethod = PaymentMethod.CASH,
    val reason: String,
    val notes: String = "",
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val returnTimestamp: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)
