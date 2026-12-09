package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.StockMovementType
import com.example.data.local.model.SyncStatus
import java.util.UUID

@Entity(
    tableName = "stock_movements",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["productId"]),
        Index(value = ["variantId"]),
        Index(value = ["timestamp"]),
        Index(value = ["referenceTransactionId"]),
    ],
)
data class StockMovementEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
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
    val variantId: String? = null,
    val variantLabelSnapshot: String = "",
) {
    @get:Ignore
    val quantityDelta: Double
        get() = quantityDeltaMilli / 1000.0

    @get:Ignore
    val quantityAfter: Double
        get() = newStockMilli / 1000.0
}
