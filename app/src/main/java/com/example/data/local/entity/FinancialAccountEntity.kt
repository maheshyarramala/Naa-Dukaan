package com.example.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.LocaleHelper
import com.example.data.local.model.FinancialAccountType
import com.example.data.local.model.PaymentMethod

@Entity(
    tableName = "financial_accounts",
    indices = [
        Index(value = ["type"]),
        Index(value = ["sortOrder"]),
        Index(value = ["isActive"]),
    ],
)
data class FinancialAccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val teluguName: String = "",
    val type: FinancialAccountType,
    val bankName: String = "",
    val accountNumberLast4: String = "",
    val openingBalancePaise: Long = 0L,
    val isDefault: Boolean = false,
    val isActive: Boolean = true,
    val sortOrder: Int = 100,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun displayName(languageCode: String): String =
        if (languageCode == LocaleHelper.LANG_TELUGU) {
            teluguName.ifBlank { name }
        } else {
            name.ifBlank { teluguName }
        }

    fun preferredPaymentMethod(): PaymentMethod = when (type) {
        FinancialAccountType.CASH -> PaymentMethod.CASH
        FinancialAccountType.UPI -> PaymentMethod.UPI
        FinancialAccountType.BANK -> PaymentMethod.BANK_TRANSFER
        FinancialAccountType.CARD_OTHER -> PaymentMethod.CARD
    }
}

data class AccountWithBalance(
    @Embedded val account: FinancialAccountEntity,
    val currentBalancePaise: Long,
    val totalInflowPaise: Long,
    val totalOutflowPaise: Long,
)

object DefaultFinancialAccounts {
    const val CASH_ID = "acc_cash"
    const val UPI_ID = "acc_upi"
    const val BANK_ID = "acc_bank"
    const val CARD_ID = "acc_card"

    val seedList: List<FinancialAccountEntity> by lazy {
        val now = 1700000000000L
        listOf(
            FinancialAccountEntity(CASH_ID, "Cash", "నగదు", FinancialAccountType.CASH, "", "", 0L, true, true, 1, now, now),
            FinancialAccountEntity(UPI_ID, "UPI", "యూపీఐ (UPI)", FinancialAccountType.UPI, "", "", 0L, true, true, 2, now, now),
            FinancialAccountEntity(BANK_ID, "Bank Account", "బ్యాంక్ ఖాతా", FinancialAccountType.BANK, "", "", 0L, true, true, 3, now, now),
            FinancialAccountEntity(CARD_ID, "Card / Other", "కార్డు / ఇతర", FinancialAccountType.CARD_OTHER, "", "", 0L, true, true, 4, now, now),
        )
    }

    fun accountIdForPaymentMethod(method: PaymentMethod): String = when (method) {
        PaymentMethod.CASH -> CASH_ID
        PaymentMethod.UPI -> UPI_ID
        PaymentMethod.BANK_TRANSFER -> BANK_ID
        PaymentMethod.CARD, PaymentMethod.OTHER -> CARD_ID
        PaymentMethod.NONE -> CASH_ID
    }

    fun seedSqlStatements(): List<String> = seedList.map { a ->
        val name = a.name.replace("'", "''")
        val te = a.teluguName.replace("'", "''")
        "INSERT OR IGNORE INTO `financial_accounts` (`id`, `name`, `teluguName`, `type`, `bankName`, `accountNumberLast4`, `openingBalancePaise`, `isDefault`, `isActive`, `sortOrder`, `createdAt`, `updatedAt`) " +
            "VALUES ('${a.id}', '$name', '$te', '${a.type.name}', '', '', 0, 1, 1, ${a.sortOrder}, ${a.createdAt}, ${a.updatedAt})"
    }
}
