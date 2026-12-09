package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.SyncStatus
import java.util.UUID

/**
 * First-class garment size/colour exchange header linked to the original sale.
 * Original sales are never physically deleted; every exchange preserves full financial
 * difference settlement and variant stock auditability.
 */
@Entity(
    tableName = "sales_exchanges",
    foreignKeys = [
        ForeignKey(
            entity = SaleEntity::class,
            parentColumns = ["id"],
            childColumns = ["originalSaleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["originalSaleId"]),
        Index(value = ["customerId"]),
        Index(value = ["exchangeTimestamp"]),
        Index(value = ["idempotencyKey"], unique = true),
    ],
)
data class SalesExchangeEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val exchangeNumber: String,
    val originalSaleId: String,
    val invoiceNumberSnapshot: String,
    val customerId: String? = null,
    val customerNameSnapshot: String = "",
    val returnedValuePaise: Long,
    val replacementValuePaise: Long,
    /** Positive = customer pays extra; Negative = shop refunds/credits customer; Zero = even exchange. */
    val priceDifferencePaise: Long,
    val additionalPaidPaise: Long = 0L,
    val refundGivenPaise: Long = 0L,
    val creditAdjustedPaise: Long = 0L,
    val creditAddedPaise: Long = 0L,
    val settlementMethod: PaymentMethod = PaymentMethod.NONE,
    val reason: String = "",
    val notes: String = "",
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val exchangeTimestamp: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)

/**
 * Line-level record of an exchanged garment: tracks both the returned original variant
 * (and whether it was resalable or damaged) and the exact replacement variant issued.
 */
@Entity(
    tableName = "sales_exchange_items",
    foreignKeys = [
        ForeignKey(
            entity = SalesExchangeEntity::class,
            parentColumns = ["id"],
            childColumns = ["exchangeId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SaleItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["originalSaleItemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["exchangeId"]),
        Index(value = ["originalSaleItemId"]),
        Index(value = ["returnedVariantId"]),
        Index(value = ["replacementVariantId"]),
    ],
)
data class SalesExchangeItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val exchangeId: String,
    val originalSaleItemId: String,
    val returnedProductId: String? = null,
    val returnedVariantId: String? = null,
    val returnedProductNameSnapshot: String,
    val returnedSizeLabelSnapshot: String = "",
    val returnedColorNameSnapshot: String = "",
    val returnedColorHexSnapshot: String = "",
    val returnedSkuSnapshot: String = "",
    val returnedQuantityMilli: Long,
    val returnedUnitPricePaise: Long,
    val returnedLineValuePaise: Long,
    val returnedItemResalable: Boolean = true,
    val replacementProductId: String? = null,
    val replacementVariantId: String? = null,
    val replacementProductNameSnapshot: String,
    val replacementSizeLabelSnapshot: String = "",
    val replacementColorNameSnapshot: String = "",
    val replacementColorHexSnapshot: String = "",
    val replacementSkuSnapshot: String = "",
    val replacementBarcodeSnapshot: String = "",
    val replacementQuantityMilli: Long,
    val replacementUnitPricePaise: Long,
    val replacementUnitCostSnapshotPaise: Long = 0L,
    val replacementLineValuePaise: Long,
) {
    @get:Ignore
    val returnedVariantLabel: String
        get() = listOf(returnedSizeLabelSnapshot, returnedColorNameSnapshot)
            .filter { it.isNotBlank() }
            .joinToString(" • ")

    @get:Ignore
    val replacementVariantLabel: String
        get() = listOf(replacementSizeLabelSnapshot, replacementColorNameSnapshot)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
}

/**
 * Quarantine ledger for damaged or non-resalable returned/exchanged garments.
 * Items recorded here NEVER increase available saleable inventory.
 */
@Entity(
    tableName = "damaged_stock_records",
    indices = [
        Index(value = ["productId"]),
        Index(value = ["variantId"]),
        Index(value = ["saleId"]),
        Index(value = ["sourceId"]),
        Index(value = ["timestamp"]),
    ],
)
data class DamagedStockRecordEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val productId: String? = null,
    val variantId: String? = null,
    val productNameSnapshot: String,
    val sizeLabelSnapshot: String = "",
    val colorNameSnapshot: String = "",
    val skuSnapshot: String = "",
    val quantityMilli: Long,
    val unitCostSnapshotPaise: Long = 0L,
    /** "SALES_RETURN" or "SALES_EXCHANGE" */
    val sourceType: String,
    val sourceId: String,
    val saleId: String? = null,
    val reason: String = "",
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
) {
    @get:Ignore
    val variantDisplayLabel: String
        get() = listOf(sizeLabelSnapshot, colorNameSnapshot)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
}
