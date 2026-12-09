package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.PurchaseReturnReason
import com.example.data.local.model.SyncStatus
import java.util.UUID

@Entity(
    tableName = "purchase_returns",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SupplierEntity::class,
            parentColumns = ["id"],
            childColumns = ["supplierId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["purchaseId"]),
        Index(value = ["supplierId"]),
        Index(value = ["returnTimestamp"]),
        Index(value = ["idempotencyKey"], unique = true),
    ],
)
data class PurchaseReturnEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val returnNumber: String,
    val purchaseId: String,
    val purchaseNumberSnapshot: String,
    val supplierId: String? = null,
    val supplierNameSnapshot: String = "",
    val totalReturnPaise: Long,
    val supplierCreditAdjustedPaise: Long = 0L,
    val refundReceivedPaise: Long = 0L,
    val refundAccountId: String? = null,
    val refundMethod: PaymentMethod = PaymentMethod.NONE,
    val reasonType: PurchaseReturnReason = PurchaseReturnReason.DAMAGED_GOODS,
    val reasonNotes: String = "",
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val returnTimestamp: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)

@Entity(
    tableName = "purchase_return_items",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseReturnEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseReturnId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = PurchaseItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseItemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["purchaseReturnId"]),
        Index(value = ["purchaseItemId"]),
        Index(value = ["productId"]),
        Index(value = ["variantId"]),
    ],
)
data class PurchaseReturnItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val purchaseReturnId: String,
    val purchaseItemId: String,
    val productId: String?,
    val productNameSnapshot: String,
    val unit: ProductUnit = ProductUnit.PIECE,
    val unitCostPaise: Long,
    val returnedQuantityMilli: Long,
    val returnAmountPaise: Long,
    val variantId: String? = null,
    val variantSkuSnapshot: String = "",
    val sizeLabelSnapshot: String = "",
    val colorNameSnapshot: String = "",
    val colorHexSnapshot: String = "",
) {
    val variantDisplayLabel: String
        get() = listOf(sizeLabelSnapshot.trim(), colorNameSnapshot.trim())
            .filter { it.isNotBlank() }
            .joinToString(" • ")
}
