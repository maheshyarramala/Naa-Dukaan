package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.ItemDiscountType
import com.example.data.local.model.ProductUnit
import java.util.UUID

@Entity(
    tableName = "sale_items",
    foreignKeys = [
        ForeignKey(
            entity = SaleEntity::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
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
        Index(value = ["saleId"]),
        Index(value = ["productId"]),
        Index(value = ["variantId"]),
    ],
)
data class SaleItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val saleId: String,
    val productId: String?,
    val productNameSnapshot: String,
    val productTeluguNameSnapshot: String = "",
    val unit: ProductUnit = ProductUnit.PIECE,
    val unitPricePaise: Long,
    val regularUnitPricePaise: Long = unitPricePaise,
    val manualUnitPricePaise: Long = unitPricePaise,
    val itemDiscountType: ItemDiscountType = ItemDiscountType.NONE,
    val itemDiscountPercentBps: Int = 0,
    val itemDiscountUnitPaise: Long = 0L,
    val itemDiscountLinePaise: Long = 0L,
    val mrpSnapshotPaise: Long? = null,
    val purchasePriceSnapshotPaise: Long = 0L,
    val quantityMilli: Long,
    val returnedQuantityMilli: Long = 0L,
    val gstRateBps: Int = 0,
    val taxPaise: Long = 0L,
    val isTaxInclusive: Boolean = false,
    val belowCostConfirmed: Boolean = false,
    val lineTotalPaise: Long,
    val variantId: String? = null,
    val variantSkuSnapshot: String = "",
    val sizeLabelSnapshot: String = "",
    val colorNameSnapshot: String = "",
    val colorHexSnapshot: String = "",
    val variantBarcodeSnapshot: String = "",
    val exchangedQuantityMilli: Long = 0L,
) {
    @get:Ignore
    val remainingReturnableMilli: Long
        get() = (quantityMilli - returnedQuantityMilli - exchangedQuantityMilli).coerceAtLeast(0L)

    @get:Ignore
    val variantDisplayLabel: String
        get() = listOf(sizeLabelSnapshot, colorNameSnapshot)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
}
