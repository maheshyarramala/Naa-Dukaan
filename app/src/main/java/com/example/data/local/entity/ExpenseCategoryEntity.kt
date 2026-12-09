package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.LocaleHelper
import com.example.data.local.model.ExpenseCategory

@Entity(
    tableName = "expense_categories",
    indices = [
        Index(value = ["sortOrder"]),
        Index(value = ["englishName"]),
    ],
)
data class ExpenseCategoryEntity(
    @PrimaryKey val id: String,
    val englishName: String,
    val teluguName: String,
    val legacyCategory: ExpenseCategory = ExpenseCategory.OTHER,
    val isDefault: Boolean = false,
    val sortOrder: Int = 100,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun displayName(languageCode: String): String =
        if (languageCode == LocaleHelper.LANG_TELUGU) {
            teluguName.ifBlank { englishName }
        } else {
            englishName.ifBlank { teluguName }
        }
}

object DefaultExpenseCategories {
    val seedList: List<ExpenseCategoryEntity> by lazy {
        val now = 1700000000000L
        listOf(
            ExpenseCategoryEntity("exp_cat_rent", "Shop Rent", "షాప్ అద్దె", ExpenseCategory.RENT, true, 1, true, now, now),
            ExpenseCategoryEntity("exp_cat_electricity", "Electricity", "కరెంట్ బిల్లు", ExpenseCategory.ELECTRICITY, true, 2, true, now, now),
            ExpenseCategoryEntity("exp_cat_water", "Water", "నీటి ఖర్చు", ExpenseCategory.OTHER, true, 3, true, now, now),
            ExpenseCategoryEntity("exp_cat_salary", "Employee Salary", "సిబ్బంది జీతం", ExpenseCategory.STAFF, true, 4, true, now, now),
            ExpenseCategoryEntity("exp_cat_transport", "Transportation", "రవాణా ఖర్చు", ExpenseCategory.TRANSPORT, true, 5, true, now, now),
            ExpenseCategoryEntity("exp_cat_packaging", "Packaging", "ప్యాకింగ్ ఖర్చు", ExpenseCategory.SUPPLIES, true, 6, true, now, now),
            ExpenseCategoryEntity("exp_cat_internet", "Internet and Phone", "ఇంటర్నెట్ & ఫోన్", ExpenseCategory.OTHER, true, 7, true, now, now),
            ExpenseCategoryEntity("exp_cat_maintenance", "Maintenance", "మరమ్మతు ఖర్చు", ExpenseCategory.OTHER, true, 8, true, now, now),
            ExpenseCategoryEntity("exp_cat_cleaning", "Cleaning", "శుభ్రత ఖర్చు", ExpenseCategory.OTHER, true, 9, true, now, now),
            ExpenseCategoryEntity("exp_cat_supplies", "Shop Supplies", "షాప్ సామగ్రి", ExpenseCategory.SUPPLIES, true, 10, true, now, now),
            ExpenseCategoryEntity("exp_cat_bank_charges", "Bank Charges", "బ్యాంక్ ఛార్జీలు", ExpenseCategory.OTHER, true, 11, true, now, now),
            ExpenseCategoryEntity("exp_cat_other", "Other", "ఇతర ఖర్చులు", ExpenseCategory.OTHER, true, 12, true, now, now),
        )
    }

    fun fromLegacyCategory(category: ExpenseCategory): String = when (category) {
        ExpenseCategory.RENT -> "exp_cat_rent"
        ExpenseCategory.ELECTRICITY -> "exp_cat_electricity"
        ExpenseCategory.TRANSPORT -> "exp_cat_transport"
        ExpenseCategory.STAFF -> "exp_cat_salary"
        ExpenseCategory.SUPPLIES -> "exp_cat_supplies"
        ExpenseCategory.OTHER -> "exp_cat_other"
    }

    fun seedSqlStatements(): List<String> = seedList.map { c ->
        val en = c.englishName.replace("'", "''")
        val te = c.teluguName.replace("'", "''")
        "INSERT OR IGNORE INTO `expense_categories` (`id`, `englishName`, `teluguName`, `legacyCategory`, `isDefault`, `sortOrder`, `isActive`, `createdAt`, `updatedAt`) " +
            "VALUES ('${c.id}', '$en', '$te', '${c.legacyCategory.name}', 1, ${c.sortOrder}, 1, ${c.createdAt}, ${c.updatedAt})"
    }
}
