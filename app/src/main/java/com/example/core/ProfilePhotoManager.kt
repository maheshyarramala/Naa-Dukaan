package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Saves and removes the shop/owner profile photo inside private app storage
 * using zero-permission Android Photo Picker URIs.
 */
object ProfilePhotoManager {
    private const val PROFILE_DIR = "profile"
    private const val MAX_DIMENSION = 512

    suspend fun saveProfilePhotoFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val profileDir = File(context.filesDir, PROFILE_DIR).apply { mkdirs() }
            // Delete any older profile photo files first so storage stays clean
            profileDir.listFiles()?.forEach { old ->
                if (old.isFile && old.name.startsWith("shop_profile_")) {
                    old.delete()
                }
            }
            val targetFile = File(profileDir, "shop_profile_${System.currentTimeMillis()}.jpg")
            // Verify canonical path confinement inside app filesDir
            val baseCanonical = profileDir.canonicalPath + File.separator
            if (!targetFile.canonicalPath.startsWith(baseCanonical)) {
                return@withContext null
            }

            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@withContext null

            val scaled = scaleDownIfNeeded(decoded, MAX_DIMENSION)
            FileOutputStream(targetFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            if (scaled !== decoded) {
                scaled.recycle()
            }
            decoded.recycle()
            targetFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    suspend fun clearProfilePhoto(context: Context, currentPath: String) = withContext(Dispatchers.IO) {
        try {
            val profileDir = File(context.filesDir, PROFILE_DIR)
            if (currentPath.isNotBlank()) {
                val candidate = File(currentPath)
                val baseCanonical = profileDir.canonicalPath + File.separator
                if (candidate.canonicalPath.startsWith(baseCanonical) && candidate.exists()) {
                    candidate.delete()
                }
            }
        } catch (_: Exception) {
            // Safe cleanup fallback
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDim && height <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / width.toFloat(), maxDim.toFloat() / height.toFloat())
        val newW = (width * ratio).toInt().coerceAtLeast(1)
        val newH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
