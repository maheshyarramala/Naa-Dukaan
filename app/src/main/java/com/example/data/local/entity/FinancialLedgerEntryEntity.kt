package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.FinancialDirection
import com.example.data.local.model.FinancialTransactionType
import com.example.data.local.model.PaymentMethod
import java.util.UUID

@Entity(
    tableName = "financial_ledger",
    indices = [
        Index(value = ["transactionType"]),
        Index(value = ["sourceId"]),
        Index(value = ["timestamp"]),
        Index(value = ["accountId"]),
        Index(value = ["partyId"]),
        Index(value = ["idempotencyKey"], unique = true),
    ],
)
data class FinancialLedgerEntryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val transactionType: FinancialTransactionType,
    val sourceId: String,
    val direction: FinancialDirection,
    val amountPaise: Long,
    val paymentMethod: PaymentMethod = PaymentMethod.NONE,
    val accountId: String? = null,
    val partyId: String? = null,
    val partyName: String = "",
    val description: String = "",
    val isReversal: Boolean = false,
    val reversedEntryId: String? = null,
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
)
