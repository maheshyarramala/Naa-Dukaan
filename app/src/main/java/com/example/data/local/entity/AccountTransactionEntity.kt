package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.AccountTxDirection
import com.example.data.local.model.AccountTxSourceType
import java.util.UUID

@Entity(
    tableName = "account_transactions",
    foreignKeys = [
        ForeignKey(
            entity = FinancialAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["accountId"]),
        Index(value = ["sourceId"]),
        Index(value = ["timestamp"]),
        Index(value = ["sourceType"]),
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["accountId", "isReversed", "timestamp"]),
    ],
)
data class AccountTransactionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val accountId: String,
    val direction: AccountTxDirection,
    val amountPaise: Long,
    val sourceType: AccountTxSourceType,
    val sourceId: String,
    val counterpartyAccountId: String? = null,
    val description: String = "",
    val referenceNumber: String = "",
    val isReversed: Boolean = false,
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
)
