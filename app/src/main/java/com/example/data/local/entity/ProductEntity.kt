package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.LocaleHelper
import com.example.core.QuantityFormatter
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.SyncStatus
import java.util.UUID

@Entity(
    tableName = "products",
    indices = [
        Index(value = ["name"]),
        Index(value = ["category"]),
        Index(value = ["categoryId"]),
        Index(value = ["barcode"]),
        Index(value = ["sku"]),
        Index(value = ["subcategoryId"]),
        Index(value = ["availableQuantityMilli"]),
        Index(value = ["isActive"]),
        Index(value = ["isActive", "name"]),
        Index(value = ["isActive", "categoryId"]),
        Index(value = ["isActive", "availableQuantityMilli"]),
    ],
)
data class ProductEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val teluguName: String = "",
    val englishName: String = "",
    val category: ProductCategory = ProductCategory.OTHER,
    val categoryId: String = category.defaultCategoryId,
    val brand: String = "",
    val barcode: String = "",
    val purchasePricePaise: Long,
    val sellingPricePaise: Long,
    val mrpPaise: Long? = null,
    val availableQuantityMilli: Long,
    val unit: ProductUnit = ProductUnit.PIECE,
    val minStockMilli: Long = 5_000L,
    val supplierId: String? = null,
    val imageUri: String = "",
    val gstRateBps: Int = 0,
    val hsnCode: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val sku: String = "",
    val subcategoryId: String? = null,
    val subcategoryName: String = "",
    val description: String = "",
    val fabricMaterial: String = "",
    val patternDesign: String = "",
    val genderCollection: String = "",
    val seasonOccasion: String = "",
    val galleryImageUrisJson: String = "[]",
    val hasVariants: Boolean = false,
) {
    @get:Ignore
    val availableQuantity: Double
        get() = availableQuantityMilli / 1000.0

    @get:Ignore
    val minStockLevel: Double
        get() = minStockMilli / 1000.0

    val isOutOfStock: Boolean
        get() = availableQuantityMilli <= 0L

    val isLowStock: Boolean
        get() = availableQuantityMilli <= minStockMilli

    val stockValuationPaise: Long
        get() = QuantityFormatter.calculateStockValuationPaise(purchasePricePaise, availableQuantityMilli)

    fun displayName(languageCode: String): String {
        return when {
            languageCode == LocaleHelper.LANG_TELUGU && teluguName.isNotBlank() -> teluguName
            languageCode == LocaleHelper.LANG_ENGLISH && englishName.isNotBlank() -> englishName
            else -> name
        }
    }
}
