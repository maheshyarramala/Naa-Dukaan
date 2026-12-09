package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.local.model.SyncStatus
import java.util.UUID

@Entity(tableName = "shops")
data class ShopEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val shopName: String,
    val ownerName: String,
    val mobileNumber: String = "",
    val address: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)
