package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.PaymentDirection
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.SyncStatus
import java.util.UUID

@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = SaleEntity::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["saleId"]),
        Index(value = ["customerId"]),
        Index(value = ["timestamp"]),
    ],
)
data class PaymentEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val saleId: String? = null,
    val customerId: String? = null,
    val paymentMethod: PaymentMethod,
    val amountPaise: Long,
    val direction: PaymentDirection = PaymentDirection.INFLOW,
    val referenceNumber: String = "",
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)
