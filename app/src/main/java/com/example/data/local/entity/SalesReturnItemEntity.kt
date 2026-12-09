package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.ProductUnit
import java.util.UUID

@Entity(
    tableName = "sales_return_items",
    foreignKeys = [
        ForeignKey(
            entity = SalesReturnEntity::class,
            parentColumns = ["id"],
            childColumns = ["salesReturnId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SaleItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["saleItemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["salesReturnId"]),
        Index(value = ["saleItemId"]),
        Index(value = ["variantId"]),
    ],
)
data class SalesReturnItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val salesReturnId: String,
    val saleItemId: String,
    val productId: String?,
    val productNameSnapshot: String,
    val unit: ProductUnit = ProductUnit.PIECE,
    val unitPricePaise: Long,
    val returnedQuantityMilli: Long,
    val refundAmountPaise: Long,
    val variantId: String? = null,
    val variantSkuSnapshot: String = "",
    val sizeLabelSnapshot: String = "",
    val colorNameSnapshot: String = "",
    val colorHexSnapshot: String = "",
    val isResalable: Boolean = true,
    val conditionNotes: String = "",
) {
    @get:Ignore
    val variantDisplayLabel: String
        get() = listOf(sizeLabelSnapshot, colorNameSnapshot)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
}
