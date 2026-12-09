package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.LocaleHelper
import java.util.UUID

@Entity(
    tableName = "product_categories",
    indices = [
        Index(value = ["sortOrder"]),
        Index(value = ["englishName"]),
        Index(value = ["parentCategoryId"]),
    ],
)
data class ProductCategoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val englishName: String,
    val teluguName: String,
    val isDefault: Boolean = false,
    val sortOrder: Int = 100,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val parentCategoryId: String? = null,
) {
    fun displayName(languageCode: String): String {
        return if (languageCode == LocaleHelper.LANG_TELUGU) {
            teluguName.ifBlank { englishName }
        } else {
            englishName.ifBlank { teluguName }
        }
    }
}

object DefaultCategories {
    val legacyGroceryCategoryIds: Set<String> = setOf(
        "cat_rice",
        "cat_pulses",
        "cat_cooking_oil",
        "cat_sugar_salt",
        "cat_spices",
        "cat_snacks",
        "cat_biscuits",
        "cat_beverages",
        "cat_dairy",
        "cat_personal_care",
        "cat_household",
    )

    val seedList: List<ProductCategoryEntity> = listOf(
        ProductCategoryEntity("cat_mens_shirts", "Men's Shirts", "పురుషుల షర్టులు", isDefault = true, sortOrder = 1),
        ProductCategoryEntity("cat_mens_trousers", "Men's Trousers & Jeans", "పురుషుల ప్యాంట్లు & జీన్స్", isDefault = true, sortOrder = 2),
        ProductCategoryEntity("cat_mens_tshirts", "Men's T-Shirts", "పురుషుల టీ-షర్టులు", isDefault = true, sortOrder = 3),
        ProductCategoryEntity("cat_mens_ethnic", "Men's Ethnic Wear", "పురుషుల ఎత్నిక్ దుస్తులు", isDefault = true, sortOrder = 4),
        ProductCategoryEntity("cat_womens_sarees", "Women's Sarees", "మహిళల చీరలు", isDefault = true, sortOrder = 5),
        ProductCategoryEntity("cat_womens_kurtis", "Women's Kurtis & Tops", "మహిళల కుర్తీలు & టాప్స్", isDefault = true, sortOrder = 6),
        ProductCategoryEntity("cat_womens_dress_materials", "Dress Materials & Suits", "డ్రెస్ మెటీరియల్స్ & సూట్లు", isDefault = true, sortOrder = 7),
        ProductCategoryEntity("cat_womens_bottomwear", "Women's Bottomwear", "మహిళల బాటమ్‌వేర్", isDefault = true, sortOrder = 8),
        ProductCategoryEntity("cat_kids_wear", "Kids' Wear", "పిల్లల దుస్తులు", isDefault = true, sortOrder = 9),
        ProductCategoryEntity("cat_winter_outerwear", "Winter & Outerwear", "శీతాకాలం & జాకెట్లు", isDefault = true, sortOrder = 10),
        ProductCategoryEntity("cat_innerwear_loungewear", "Innerwear & Loungewear", "ఇన్నర్‌వేర్ & నైట్‌వేర్", isDefault = true, sortOrder = 11),
        ProductCategoryEntity("cat_other", "Accessories & Fabrics", "యాక్సెసరీలు & ఫ్యాబ్రిక్స్", isDefault = true, sortOrder = 12),
    )

    fun seedSqlStatements(): List<String> = seedList.map { cat ->
        val escapedEn = cat.englishName.replace("'", "''")
        val escapedTe = cat.teluguName.replace("'", "''")
        """
        INSERT OR IGNORE INTO product_categories
        (id, englishName, teluguName, isDefault, sortOrder, isActive, createdAt, updatedAt)
        VALUES ('${cat.id}', '$escapedEn', '$escapedTe', 1, ${cat.sortOrder}, 1, 0, 0)
        """.trimIndent()
    }
}
