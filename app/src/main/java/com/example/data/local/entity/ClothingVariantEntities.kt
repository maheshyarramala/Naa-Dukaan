package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.LocaleHelper
import com.example.core.QuantityFormatter
import com.example.data.local.model.StockMovementType
import com.example.data.local.model.SyncStatus
import java.util.UUID

/**
 * Configurable clothing size system (e.g., Standard XS-XXXL, Numeric Waist 28-42, Free Size, or owner-created custom systems).
 */
@Entity(
    tableName = "size_systems",
    indices = [
        Index(value = ["code"], unique = true),
        Index(value = ["sortOrder"]),
    ],
)
data class SizeSystemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val code: String,
    val name: String,
    val teluguName: String = "",
    val isDefault: Boolean = false,
    val sortOrder: Int = 100,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun displayName(languageCode: String): String {
        return if (languageCode == LocaleHelper.LANG_TELUGU && teluguName.isNotBlank()) {
            teluguName
        } else {
            name.ifBlank { teluguName }
        }
    }
}

/**
 * Individual size value belonging to a [SizeSystemEntity] (e.g., XS, S, M, L, XL, 28, 30, Free Size, or custom).
 */
@Entity(
    tableName = "size_options",
    foreignKeys = [
        ForeignKey(
            entity = SizeSystemEntity::class,
            parentColumns = ["id"],
            childColumns = ["sizeSystemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["sizeSystemId"]),
        Index(value = ["sizeSystemId", "label"], unique = true),
        Index(value = ["sortOrder"]),
    ],
)
data class SizeOptionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val sizeSystemId: String,
    val label: String,
    val teluguLabel: String = "",
    val sortOrder: Int = 100,
    val isDefault: Boolean = false,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun displayLabel(languageCode: String): String {
        return if (languageCode == LocaleHelper.LANG_TELUGU && teluguLabel.isNotBlank()) {
            teluguLabel
        } else {
            label
        }
    }
}

/**
 * Reusable garment colour definition with hex colour swatch and optional swatch image URI.
 */
@Entity(
    tableName = "color_options",
    indices = [
        Index(value = ["name"], unique = true),
        Index(value = ["sortOrder"]),
    ],
)
data class ColorOptionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val teluguName: String = "",
    val hexCode: String = "#111827",
    val imageUri: String = "",
    val isDefault: Boolean = false,
    val sortOrder: Int = 100,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun displayName(languageCode: String): String {
        return if (languageCode == LocaleHelper.LANG_TELUGU && teluguName.isNotBlank()) {
            teluguName
        } else {
            name.ifBlank { teluguName }
        }
    }
}

/**
 * Independently identifiable Size × Colour SKU variant of a clothing [ProductEntity].
 * Each variant holds its own SKU, barcode, purchase cost, selling price, MRP, stock quantity, and low-stock threshold.
 * All monetary amounts are stored as integer paise [Long]; quantities as integer milli-units [Long] (1_000L = 1 piece).
 */
@Entity(
    tableName = "product_variants",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SizeOptionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sizeOptionId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = ColorOptionEntity::class,
            parentColumns = ["id"],
            childColumns = ["colorOptionId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["productId"]),
        Index(value = ["sizeOptionId"]),
        Index(value = ["colorOptionId"]),
        Index(value = ["sku"]),
        Index(value = ["barcode"]),
        Index(value = ["productId", "sizeLabel", "colorName"], unique = true),
        Index(value = ["productId", "isActive"]),
    ],
)
data class ProductVariantEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val productId: String,
    val sizeOptionId: String? = null,
    val sizeLabel: String,
    val colorOptionId: String? = null,
    val colorName: String,
    val colorHex: String = "#111827",
    val colorImageUri: String = "",
    val sku: String = "",
    val barcode: String = "",
    val purchasePricePaise: Long,
    val sellingPricePaise: Long,
    val mrpPaise: Long? = null,
    val availableQuantityMilli: Long = 0L,
    val lowStockThresholdMilli: Long = 3_000L,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
) {
    @get:Ignore
    val variantLabel: String
        get() = listOf(colorName.trim(), sizeLabel.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" / ")

    @get:Ignore
    val isOutOfStock: Boolean
        get() = availableQuantityMilli <= 0L

    @get:Ignore
    val isLowStock: Boolean
        get() = availableQuantityMilli <= lowStockThresholdMilli

    @get:Ignore
    val stockValuationPaise: Long
        get() = QuantityFormatter.calculateStockValuationPaise(purchasePricePaise, availableQuantityMilli)
}

/**
 * Immutable audit log of stock movements for an individual clothing [ProductVariantEntity].
 */
@Entity(
    tableName = "variant_stock_movements",
    foreignKeys = [
        ForeignKey(
            entity = ProductVariantEntity::class,
            parentColumns = ["id"],
            childColumns = ["variantId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["variantId"]),
        Index(value = ["productId"]),
        Index(value = ["timestamp"]),
        Index(value = ["referenceTransactionId"]),
    ],
)
data class VariantStockMovementEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val variantId: String,
    val productId: String,
    val movementType: StockMovementType,
    val quantityDeltaMilli: Long,
    val previousStockMilli: Long,
    val newStockMilli: Long,
    val referenceTransactionId: String? = null,
    val reason: String,
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)

/**
 * System reference defaults for clothing size systems and size options (non-business metadata, zero demo products).
 */
object DefaultSizeSystems {
    const val SYSTEM_ALPHA_ID = "sys_standard_alpha"
    const val SYSTEM_NUMERIC_ID = "sys_numeric_waist"
    const val SYSTEM_FREE_ID = "sys_free_size"

    val systems: List<SizeSystemEntity> = listOf(
        SizeSystemEntity(
            id = SYSTEM_ALPHA_ID,
            code = "ALPHA",
            name = "Standard Apparel (XS–XXXL)",
            teluguName = "సాధారణ సైజులు (XS–XXXL)",
            isDefault = true,
            sortOrder = 1,
        ),
        SizeSystemEntity(
            id = SYSTEM_NUMERIC_ID,
            code = "NUMERIC_WAIST",
            name = "Numeric / Waist (28–42)",
            teluguName = "నంబర్ / నడుము సైజులు (28–42)",
            isDefault = true,
            sortOrder = 2,
        ),
        SizeSystemEntity(
            id = SYSTEM_FREE_ID,
            code = "FREE_SIZE",
            name = "Free Size",
            teluguName = "ఫ్రీ సైజ్",
            isDefault = true,
            sortOrder = 3,
        ),
    )

    val options: List<SizeOptionEntity> = listOf(
        // Alpha sizes
        SizeOptionEntity("sz_alpha_xs", SYSTEM_ALPHA_ID, "XS", "XS", sortOrder = 1, isDefault = true),
        SizeOptionEntity("sz_alpha_s", SYSTEM_ALPHA_ID, "S", "S", sortOrder = 2, isDefault = true),
        SizeOptionEntity("sz_alpha_m", SYSTEM_ALPHA_ID, "M", "M", sortOrder = 3, isDefault = true),
        SizeOptionEntity("sz_alpha_l", SYSTEM_ALPHA_ID, "L", "L", sortOrder = 4, isDefault = true),
        SizeOptionEntity("sz_alpha_xl", SYSTEM_ALPHA_ID, "XL", "XL", sortOrder = 5, isDefault = true),
        SizeOptionEntity("sz_alpha_xxl", SYSTEM_ALPHA_ID, "XXL", "XXL", sortOrder = 6, isDefault = true),
        SizeOptionEntity("sz_alpha_xxxl", SYSTEM_ALPHA_ID, "XXXL", "XXXL", sortOrder = 7, isDefault = true),
        // Numeric waist sizes
        SizeOptionEntity("sz_num_28", SYSTEM_NUMERIC_ID, "28", "28", sortOrder = 1, isDefault = true),
        SizeOptionEntity("sz_num_30", SYSTEM_NUMERIC_ID, "30", "30", sortOrder = 2, isDefault = true),
        SizeOptionEntity("sz_num_32", SYSTEM_NUMERIC_ID, "32", "32", sortOrder = 3, isDefault = true),
        SizeOptionEntity("sz_num_34", SYSTEM_NUMERIC_ID, "34", "34", sortOrder = 4, isDefault = true),
        SizeOptionEntity("sz_num_36", SYSTEM_NUMERIC_ID, "36", "36", sortOrder = 5, isDefault = true),
        SizeOptionEntity("sz_num_38", SYSTEM_NUMERIC_ID, "38", "38", sortOrder = 6, isDefault = true),
        SizeOptionEntity("sz_num_40", SYSTEM_NUMERIC_ID, "40", "40", sortOrder = 7, isDefault = true),
        SizeOptionEntity("sz_num_42", SYSTEM_NUMERIC_ID, "42", "42", sortOrder = 8, isDefault = true),
        // Free Size
        SizeOptionEntity("sz_free", SYSTEM_FREE_ID, "Free Size", "ఫ్రీ సైజ్", sortOrder = 1, isDefault = true),
    )

    fun seedSqlStatements(): List<String> {
        val sysStmts = systems.map { sys ->
            val en = sys.name.replace("'", "''")
            val te = sys.teluguName.replace("'", "''")
            val code = sys.code.replace("'", "''")
            """
            INSERT OR IGNORE INTO `size_systems`
            (`id`, `code`, `name`, `teluguName`, `isDefault`, `sortOrder`, `isActive`, `createdAt`, `updatedAt`)
            VALUES ('${sys.id}', '$code', '$en', '$te', 1, ${sys.sortOrder}, 1, 0, 0)
            """.trimIndent()
        }
        val optStmts = options.map { opt ->
            val lbl = opt.label.replace("'", "''")
            val te = opt.teluguLabel.replace("'", "''")
            """
            INSERT OR IGNORE INTO `size_options`
            (`id`, `sizeSystemId`, `label`, `teluguLabel`, `sortOrder`, `isDefault`, `isActive`, `createdAt`, `updatedAt`)
            VALUES ('${opt.id}', '${opt.sizeSystemId}', '$lbl', '$te', ${opt.sortOrder}, 1, 1, 0, 0)
            """.trimIndent()
        }
        return sysStmts + optStmts
    }
}

/**
 * System reference defaults for garment colours (non-business metadata, zero demo products).
 */
object DefaultColorOptions {
    val seedList: List<ColorOptionEntity> = listOf(
        ColorOptionEntity("clr_black", "Black", "నలుపు", "#111827", isDefault = true, sortOrder = 1),
        ColorOptionEntity("clr_white", "White", "తెలుపు", "#F9FAFB", isDefault = true, sortOrder = 2),
        ColorOptionEntity("clr_navy", "Navy Blue", "నేవీ బ్లూ", "#1E3A5F", isDefault = true, sortOrder = 3),
        ColorOptionEntity("clr_blue", "Blue", "నీలం", "#2563EB", isDefault = true, sortOrder = 4),
        ColorOptionEntity("clr_red", "Red", "ఎరుపు", "#DC2626", isDefault = true, sortOrder = 5),
        ColorOptionEntity("clr_maroon", "Maroon", "మెరూన్", "#7F1D1D", isDefault = true, sortOrder = 6),
        ColorOptionEntity("clr_green", "Green", "ఆకుపచ్చ", "#15803D", isDefault = true, sortOrder = 7),
        ColorOptionEntity("clr_yellow", "Yellow", "పసుపు", "#EAB308", isDefault = true, sortOrder = 8),
        ColorOptionEntity("clr_grey", "Grey", "బూడిద", "#6B7280", isDefault = true, sortOrder = 9),
        ColorOptionEntity("clr_beige", "Beige", "బీజ్", "#D6C5A9", isDefault = true, sortOrder = 10),
        ColorOptionEntity("clr_pink", "Pink", "గులాబీ", "#EC4899", isDefault = true, sortOrder = 11),
        ColorOptionEntity("clr_brown", "Brown", "గోధుమ", "#78350F", isDefault = true, sortOrder = 12),
    )

    fun seedSqlStatements(): List<String> = seedList.map { clr ->
        val en = clr.name.replace("'", "''")
        val te = clr.teluguName.replace("'", "''")
        val hex = clr.hexCode.replace("'", "''")
        """
        INSERT OR IGNORE INTO `color_options`
        (`id`, `name`, `teluguName`, `hexCode`, `imageUri`, `isDefault`, `sortOrder`, `isActive`, `createdAt`, `updatedAt`)
        VALUES ('${clr.id}', '$en', '$te', '$hex', '', 1, ${clr.sortOrder}, 1, 0, 0)
        """.trimIndent()
    }
}
