package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.BackupStatus
import com.example.data.local.model.BackupType
import com.example.data.local.model.BatchMovementType
import com.example.data.local.model.BillingPlanTier
import com.example.data.local.model.EntitlementStatus
import com.example.data.local.model.ReminderCategory
import java.util.UUID

@Entity(
    tableName = "product_batches",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [
        Index(value = ["productId"]),
        Index(value = ["purchaseId"]),
        Index(value = ["expiryDate"]),
        Index(value = ["isActive"]),
        Index(value = ["productId", "isActive", "expiryDate"]),
    ],
)
data class ProductBatchEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val productId: String,
    val purchaseId: String? = null,
    val batchCode: String = "",
    val purchasePricePaise: Long,
    val mrpPaise: Long? = null,
    val initialQuantityMilli: Long,
    val remainingQuantityMilli: Long,
    val manufactureDate: Long? = null,
    val expiryDate: Long? = null,
    val purchaseDate: Long = System.currentTimeMillis(),
    val supplierId: String? = null,
    val notes: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun isExpiredAt(now: Long = System.currentTimeMillis()): Boolean =
        expiryDate != null && expiryDate < now

    fun isExpiringSoonAt(warningDays: Int, now: Long = System.currentTimeMillis()): Boolean {
        val exp = expiryDate ?: return false
        if (exp < now) return false
        val threshold = now + warningDays.toLong() * 86_400_000L
        return exp <= threshold
    }
}

@Entity(
    tableName = "batch_stock_movements",
    indices = [
        Index(value = ["batchId"]),
        Index(value = ["productId"]),
        Index(value = ["referenceTransactionId"]),
        Index(value = ["timestamp"]),
    ],
)
data class BatchStockMovementEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val batchId: String,
    val productId: String,
    val movementType: BatchMovementType,
    val quantityDeltaMilli: Long,
    val previousRemainingMilli: Long,
    val newRemainingMilli: Long,
    val referenceTransactionId: String? = null,
    val unitCostSnapshotPaise: Long = 0L,
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "reminder_settings")
data class ReminderSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val notificationsEnabled: Boolean = true,
    val dueRemindersEnabled: Boolean = true,
    val supplierDueRemindersEnabled: Boolean = true,
    val lowStockAlertsEnabled: Boolean = true,
    val expiryAlertsEnabled: Boolean = true,
    val dailySummaryEnabled: Boolean = true,
    val weeklySummaryEnabled: Boolean = true,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val frequencyDays: Int = 1,
    val expiryWarningDays: Int = 7,
    val minimumDueThresholdPaise: Long = 10000L,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "notification_history",
    indices = [
        Index(value = ["category"]),
        Index(value = ["createdAt"]),
    ],
)
data class NotificationHistoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val category: ReminderCategory,
    val title: String,
    val message: String,
    val targetRoute: String = "",
    val relatedEntityId: String? = null,
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "backup_metadata")
data class BackupMetadataEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val backupType: BackupType,
    val status: BackupStatus,
    val schemaVersion: Int,
    val checksumSha256: String,
    val recordCount: Int,
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "subscription_entitlements")
data class SubscriptionEntitlementEntity(
    @PrimaryKey val id: Int = 1,
    val planTier: BillingPlanTier = BillingPlanTier.FREE,
    val status: EntitlementStatus = EntitlementStatus.FREE,
    val productId: String? = null,
    val purchaseTokenHash: String? = null,
    val verificationHash: String = "",
    val startsAt: Long? = null,
    val expiresAt: Long? = null,
    val lastVerifiedAt: Long = 0L,
    val source: String = "LOCAL_FREE",
    val updatedAt: Long = System.currentTimeMillis(),
)
