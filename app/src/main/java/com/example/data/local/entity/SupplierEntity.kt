package com.example.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.SyncStatus
import java.util.UUID

@Entity(
    tableName = "suppliers",
    indices = [
        Index(value = ["name"]),
        Index(value = ["phoneNumber"]),
        Index(value = ["isActive"]),
    ],
)
data class SupplierEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val businessName: String = "",
    val phoneNumber: String = "",
    val whatsappNumber: String = "",
    val address: String = "",
    val openingBalancePaise: Long = 0L,
    val notes: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)

data class SupplierWithBalance(
    @Embedded val supplier: SupplierEntity,
    val outstandingBalancePaise: Long,
    val totalPurchasesPaise: Long,
    val totalPaymentsPaise: Long,
    val totalReturnsPaise: Long = 0L,
)
