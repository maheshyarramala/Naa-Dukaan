package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.SaleStatus
import com.example.data.local.model.SaleType
import com.example.data.local.model.SyncStatus
import java.util.UUID

@Entity(
    tableName = "sales",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["customerId"]),
        Index(value = ["productId"]),
        Index(value = ["saleTimestamp"]),
        Index(value = ["invoiceNumber"]),
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["status", "saleTimestamp"]),
        Index(value = ["customerId", "saleTimestamp"]),
    ],
)
data class SaleEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val invoiceNumber: String = "",
    val customerId: String? = null,
    val customerNameSnapshot: String = "",
    val productId: String? = null,
    val productNameSnapshot: String = "",
    val quantityMilli: Long = 1_000L,
    val subtotalPaise: Long = 0L,
    val itemDiscountTotalPaise: Long = 0L,
    val discountPaise: Long = 0L,
    val taxPaise: Long = 0L,
    val isTaxInclusive: Boolean = false,
    val totalAmountPaise: Long,
    val paidAmountPaise: Long = totalAmountPaise,
    val creditAmountPaise: Long = 0L,
    val saleType: SaleType,
    val paymentMethod: PaymentMethod,
    val status: SaleStatus = SaleStatus.COMPLETED,
    val description: String = "",
    val notes: String = "",
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val saleTimestamp: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)
