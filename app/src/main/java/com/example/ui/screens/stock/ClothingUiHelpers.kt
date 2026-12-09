package com.example.ui.screens.stock

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.data.repository.FailureReason

/**
 * Shared presets and visual swatch utilities for Naa Dukaan Clothing Store catalog UI.
 */
object ClothingCatalogPresets {
    val genderCollections: List<Pair<String, Int>> = listOf(
        "Men" to R.string.clothing_gender_men,
        "Women" to R.string.clothing_gender_women,
        "Kids" to R.string.clothing_gender_kids,
        "Boys" to R.string.clothing_gender_boys,
        "Girls" to R.string.clothing_gender_girls,
        "Unisex" to R.string.clothing_gender_unisex,
    )

    val fabrics: List<String> = listOf(
        "Cotton",
        "Pure Silk",
        "Denim",
        "Linen",
        "Polyester",
        "Rayon",
        "Georgette",
        "Chiffon",
        "Wool",
        "Cotton Blend",
    )

    val patterns: List<String> = listOf(
        "Solid",
        "Printed",
        "Checked",
        "Striped",
        "Embroidered",
        "Floral",
        "Self Design",
        "Zari Border",
    )

    val seasons: List<Pair<String, Int>> = listOf(
        "All-Season" to R.string.clothing_season_all,
        "Casual" to R.string.clothing_season_casual,
        "Formal" to R.string.clothing_season_formal,
        "Festive" to R.string.clothing_season_festive,
        "Wedding" to R.string.clothing_season_wedding,
        "Summer" to R.string.clothing_season_summer,
        "Winter" to R.string.clothing_season_winter,
        "Ethnic" to R.string.clothing_season_ethnic,
    )

    val gstSlabsBps: List<Int> = listOf(0, 500, 1200, 1800)

    val quickSwatchHexPalette: List<String> = listOf(
        "#111827",
        "#F9FAFB",
        "#1E3A5F",
        "#2563EB",
        "#0EA5E9",
        "#DC2626",
        "#7F1D1D",
        "#EA580C",
        "#EAB308",
        "#15803D",
        "#0D9488",
        "#7C3AED",
        "#EC4899",
        "#D6C5A9",
        "#78350F",
        "#6B7280",
    )
}

fun parseHexColorSafe(hex: String, fallback: Color = Color(0xFF1F2937)): Color {
    val clean = hex.trim().removePrefix("#")
    val expanded = when (clean.length) {
        3 -> "${clean[0]}${clean[0]}${clean[1]}${clean[1]}${clean[2]}${clean[2]}"
        6 -> clean
        else -> return fallback
    }
    return runCatching {
        val rgb = expanded.toLong(16)
        Color(0xFF000000L or rgb)
    }.getOrDefault(fallback)
}

@Composable
fun ColorSwatchDot(
    hexCode: String,
    imageUri: String = "",
    size: Dp = 18.dp,
    modifier: Modifier = Modifier,
) {
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    if (imageUri.isNotBlank()) {
        Image(
            painter = rememberAsyncImagePainter(model = imageUri),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .border(1.dp, borderColor, CircleShape),
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(parseHexColorSafe(hexCode))
                .border(1.dp, borderColor, CircleShape),
        )
    }
}

@StringRes
fun clothingFailureMessageRes(reason: FailureReason): Int = when (reason) {
    FailureReason.EmptyName -> R.string.error_empty_name
    FailureReason.InvalidAmount -> R.string.error_invalid_amount
    FailureReason.InvalidQuantity -> R.string.error_invalid_quantity
    FailureReason.MissingReason -> R.string.error_missing_reason
    FailureReason.StockBelowZero -> R.string.error_stock_below_zero
    FailureReason.DuplicateBarcode -> R.string.error_duplicate_barcode
    is FailureReason.DuplicateSku -> R.string.clothing_error_duplicate_sku
    is FailureReason.DuplicateVariantCombination -> R.string.clothing_error_duplicate_variant
    FailureReason.InvalidColorHex -> R.string.clothing_error_invalid_hex
    is FailureReason.DuplicateOptionName -> R.string.clothing_error_duplicate_option
    FailureReason.DefaultOptionProtected -> R.string.clothing_error_default_protected
    FailureReason.OptionInUse -> R.string.clothing_error_option_in_use
    FailureReason.VariantNotFound -> R.string.clothing_error_variant_not_found
    else -> R.string.error_generic
}
