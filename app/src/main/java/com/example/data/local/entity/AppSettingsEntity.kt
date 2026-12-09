package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.core.LocaleHelper

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: String = SINGLETON_ID,
    val languageCode: String = LocaleHelper.LANG_TELUGU,
    val isOnboardingCompleted: Boolean = false,
    val isDemoMode: Boolean = false,
    val allowNegativeStock: Boolean = false,
    val isTaxInclusivePricing: Boolean = false,
    val lastSyncedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val SINGLETON_ID = "default_settings"
    }
}
