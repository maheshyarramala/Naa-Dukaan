package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.PurchasePaymentStatus
import com.example.data.local.model.PurchaseStatus
import com.example.data.local.model.SyncStatus
import java.util.UUID

@Entity(
    tableName = "purchases",
    foreignKeys = [
        ForeignKey(
            entity = SupplierEntity::class,
            parentColumns = ["id"],
            childColumns = ["supplierId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["supplierId"]),
        Index(value = ["purchaseNumber"]),
        Index(value = ["purchaseTimestamp"]),
        Index(value = ["paymentStatus"]),
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["status", "purchaseTimestamp"]),
        Index(value = ["supplierId", "purchaseTimestamp"]),
    ],
)
data class PurchaseEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val purchaseNumber: String,
    val supplierInvoiceNumber: String = "",
    val supplierId: String? = null,
    val supplierNameSnapshot: String = "",
    val subtotalPaise: Long = 0L,
    val discountPaise: Long = 0L,
    val taxPaise: Long = 0L,
    val additionalChargesPaise: Long = 0L,
    val totalAmountPaise: Long = 0L,
    val paidAmountPaise: Long = 0L,
    val creditAmountPaise: Long = 0L,
    val paymentStatus: PurchasePaymentStatus = PurchasePaymentStatus.UNPAID,
    val paymentMethod: PaymentMethod = PaymentMethod.NONE,
    val accountId: String? = null,
    val status: PurchaseStatus = PurchaseStatus.COMPLETED,
    val notes: String = "",
    val replacedByPurchaseId: String? = null,
    val reversalOfPurchaseId: String? = null,
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val purchaseTimestamp: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val dueDate: Long? = null,
    val invoiceImageUri: String = "",
    val isTaxInclusive: Boolean = false,
)

@Entity(
    tableName = "purchase_items",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["purchaseId"]),
        Index(value = ["productId"]),
        Index(value = ["variantId"]),
    ],
)
data class PurchaseItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val purchaseId: String,
    val productId: String?,
    val productNameSnapshot: String,
    val productTeluguNameSnapshot: String = "",
    val unit: ProductUnit = ProductUnit.PIECE,
    val quantityMilli: Long,
    val returnedQuantityMilli: Long = 0L,
    val purchasePricePaise: Long,
    val discountPaise: Long = 0L,
    val gstRateBps: Int = 0,
    val taxPaise: Long = 0L,
    val lineTotalPaise: Long,
    val variantId: String? = null,
    val variantSkuSnapshot: String = "",
    val sizeLabelSnapshot: String = "",
    val colorNameSnapshot: String = "",
    val colorHexSnapshot: String = "",
    val mrpPaiseSnapshot: Long? = null,
    val sellingPricePaiseSnapshot: Long? = null,
    val additionalCostPaise: Long = 0L,
    val supplierSkuSnapshot: String = "",
    val barcodeSnapshot: String = "",
    val isTaxInclusive: Boolean = false,
) {
    val remainingReturnableMilli: Long
        get() = (quantityMilli - returnedQuantityMilli).coerceAtLeast(0L)

    val variantDisplayLabel: String
        get() = listOf(sizeLabelSnapshot.trim(), colorNameSnapshot.trim())
            .filter { it.isNotBlank() }
            .joinToString(" • ")
}
