package com.example.ui.screens.pos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.QuantityFormatter
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer

internal fun parseColorHexSafe(hex: String): Color {
    return try {
        val clean = hex.trim().let { if (it.startsWith("#")) it else "#$it" }
        Color(android.graphics.Color.parseColor(clean))
    } catch (_: Exception) {
        Color(0xFF374151)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PosVariantSelectorDialog(
    product: ProductEntity,
    variants: List<ProductVariantEntity>,
    cartQtyByVariantId: Map<String, Long>,
    languageCode: String,
    onSelectVariant: (ProductVariantEntity) -> Boolean,
    onDismiss: () -> Unit,
) {
    var selectedColorFilter by remember(product.id) { mutableStateOf<String?>(null) }
    var feedbackMessage by remember(product.id) { mutableStateOf<String?>(null) }

    val distinctColors = remember(variants) {
        variants
            .filter { it.colorName.isNotBlank() }
            .distinctBy { it.colorName.lowercase() }
            .map { it.colorName to it.colorHex }
    }
    val filteredVariants = remember(variants, selectedColorFilter) {
        if (selectedColorFilter == null) {
            variants
        } else {
            variants.filter { it.colorName.equals(selectedColorFilter, ignoreCase = true) }
        }
    }

    val stockLimitMsg = stringResource(R.string.p3_variant_stock_limit_reached)
    val addedMsg = stringResource(R.string.p3_variant_added_to_cart)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("pos_variant_selector_dialog"),
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Header with garment thumbnail & product title
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (product.imageUri.isNotBlank()) {
                        AsyncImage(
                            model = product.imageUri,
                            contentDescription = product.displayName(languageCode),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Default.Checkroom,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = product.displayName(languageCode),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val meta = listOf(product.brand, product.fabricMaterial, product.genderCollection)
                            .filter { it.isNotBlank() }
                            .joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close))
                    }
                }

                Text(
                    text = stringResource(R.string.p3_select_variant_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Colour filter chips when multiple colours exist
                if (distinctColors.size > 1) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = selectedColorFilter == null,
                            onClick = { selectedColorFilter = null },
                            label = { Text(stringResource(R.string.stock_filter_all)) },
                        )
                        distinctColors.forEach { (colorName, colorHex) ->
                            FilterChip(
                                selected = selectedColorFilter.equals(colorName, ignoreCase = true),
                                onClick = {
                                    selectedColorFilter = if (selectedColorFilter.equals(colorName, ignoreCase = true)) null else colorName
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(parseColorHexSafe(colorHex))
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                                    )
                                },
                                label = { Text(colorName) },
                            )
                        }
                    }
                }

                if (feedbackMessage != null) {
                    Text(
                        text = feedbackMessage!!,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                HorizontalDivider()

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filteredVariants, key = { it.id }) { variant ->
                        val inCartMilli = cartQtyByVariantId[variant.id] ?: 0L
                        val canAddMore = variant.isActive &&
                            variant.availableQuantityMilli > 0L &&
                            (inCartMilli + QuantityFormatter.MILLI_PER_UNIT) <= variant.availableQuantityMilli
                        val pricePaise = if (variant.sellingPricePaise > 0L) variant.sellingPricePaise else product.sellingPricePaise
                        val mrpPaise = variant.mrpPaise ?: product.mrpPaise

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (!variant.isActive || variant.availableQuantityMilli <= 0L) {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pos_variant_option_${variant.id}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(parseColorHexSafe(variant.colorHex))
                                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                                        )
                                        Text(
                                            text = variant.variantLabel.ifBlank { stringResource(R.string.p3_default_variant) },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (inCartMilli > 0L) {
                                            StatusBadge(
                                                text = stringResource(
                                                    R.string.p3_in_cart_badge,
                                                    QuantityFormatter.formatMilliUnits(inCartMilli),
                                                ),
                                                backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = CurrencyFormatter.formatPaise(pricePaise, true),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        if (mrpPaise != null && mrpPaise > 0L) {
                                            Text(
                                                text = "${stringResource(R.string.p62_mrp_short)} ${CurrencyFormatter.formatPaise(mrpPaise)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        val (badgeBg, badgeFg, badgeText) = when {
                                            !variant.isActive -> Triple(
                                                KiranaDebitContainer,
                                                KiranaDebitRed,
                                                stringResource(R.string.p3_variant_inactive_badge),
                                            )
                                            variant.availableQuantityMilli <= 0L -> Triple(
                                                KiranaDebitContainer,
                                                KiranaDebitRed,
                                                stringResource(R.string.stock_out_of_stock),
                                            )
                                            variant.isLowStock -> Triple(
                                                KiranaWarningContainer,
                                                KiranaWarningAmber,
                                                "${QuantityFormatter.formatMilliUnits(variant.availableQuantityMilli)} ${product.unit.shortCode}",
                                            )
                                            else -> Triple(
                                                KiranaCreditContainer,
                                                KiranaCreditGreen,
                                                "${QuantityFormatter.formatMilliUnits(variant.availableQuantityMilli)} ${product.unit.shortCode}",
                                            )
                                        }
                                        StatusBadge(text = badgeText, backgroundColor = badgeBg, contentColor = badgeFg)
                                    }

                                    val codeInfo = listOfNotNull(
                                        variant.sku.takeIf { it.isNotBlank() }?.let { "SKU: $it" },
                                        variant.barcode.takeIf { it.isNotBlank() }?.let { "BC: $it" },
                                    ).joinToString(" • ")
                                    if (codeInfo.isNotBlank()) {
                                        Text(
                                            text = codeInfo,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                OutlinedButton(
                                    enabled = canAddMore,
                                    onClick = {
                                        val ok = onSelectVariant(variant)
                                        feedbackMessage = if (ok) addedMsg else stockLimitMsg
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("pos_variant_add_${variant.id}"),
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.pos_add_to_cart))
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("pos_variant_done_button"),
                    ) {
                        Text(stringResource(R.string.action_done))
                    }
                }
            }
        }
    }
}

@Composable
fun PosQuickAddCustomerDialog(
    onDismiss: () -> Unit,
    onCreateCustomer: (name: String, mobile: String, address: String, onError: (String) -> Unit) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val errNameRequired = stringResource(R.string.error_name_required)

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("pos_quick_add_customer_dialog"),
        title = { Text(stringResource(R.string.p3_quick_add_customer_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text(stringResource(R.string.customer_name_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_customer_name_input"),
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it; errorMsg = null },
                    label = { Text(stringResource(R.string.customer_mobile_hint)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_customer_mobile_input"),
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(stringResource(R.string.customer_address_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        errorMsg = errNameRequired
                        return@Button
                    }
                    onCreateCustomer(name.trim(), mobile.trim(), address.trim()) { err ->
                        errorMsg = err
                    }
                },
                modifier = Modifier.testTag("quick_customer_save_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
