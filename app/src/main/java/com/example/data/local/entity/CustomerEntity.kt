package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.SyncStatus
import java.util.UUID

@Entity(
    tableName = "customers",
    indices = [
        Index(value = ["name"]),
        Index(value = ["mobileNumber"]),
        Index(value = ["isArchived"]),
        Index(value = ["isArchived", "name"]),
    ],
)
data class CustomerEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val mobileNumber: String = "",
    val address: String = "",
    val openingBalancePaise: Long = 0L,
    val notes: String = "",
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)
