package com.example.ui.screens.stock

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.core.QuantityFormatter
import com.example.data.local.entity.ProductBatchEntity
import com.example.data.local.entity.ProductCategoryEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.model.StockMovementType
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductDetailScreen(
    product: ProductEntity?,
    category: ProductCategoryEntity?,
    movements: List<StockMovementEntity>,
    languageCode: String,
    isSubmitting: Boolean,
    batches: List<ProductBatchEntity> = emptyList(),
    variants: List<ProductVariantEntity> = emptyList(),
    galleryUris: List<String> = emptyList(),
    onOpenAllBatches: () -> Unit = {},
    onBack: () -> Unit,
    onEditProduct: (String) -> Unit,
    onAdjustStock: (
        productId: String,
        movementType: StockMovementType,
        quantityMilli: Long,
        isAdditionOverride: Boolean?,
        reason: String,
        notes: String,
        onResult: (OperationResult<*>) -> Unit,
    ) -> Unit,
    onAdjustVariantStock: (
        variantId: String,
        movementType: StockMovementType,
        quantityMilli: Long,
        reason: String,
        notes: String,
        isAdditionOverride: Boolean?,
        onResult: (OperationResult<ProductVariantEntity>) -> Unit,
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onUpdateVariantPricing: (
        variantId: String,
        purchasePricePaise: Long,
        sellingPricePaise: Long,
        mrpPaise: Long?,
        sku: String,
        barcode: String,
        lowStockThresholdMilli: Long,
        colorImageUri: String?,
        isActive: Boolean,
        onResult: (OperationResult<ProductVariantEntity>) -> Unit,
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
) {
    var showAdjustDialog by remember { mutableStateOf(false) }
    var adjustTargetVariant by remember { mutableStateOf<ProductVariantEntity?>(null) }
    var editTargetVariant by remember { mutableStateOf<ProductVariantEntity?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KiranaTopBar(
                title = product?.displayName(languageCode) ?: stringResource(R.string.product_details_title),
                onBack = onBack,
                actions = {
                    if (product != null) {
                        IconButton(
                            onClick = { onEditProduct(product.id) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit))
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (product == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.stock_empty_title))
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("product_detail_lazy_column"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                if (product.imageUri.isNotBlank()) {
                                    Image(
                                        painter = rememberAsyncImagePainter(model = product.imageUri),
                                        contentDescription = product.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                }
                                Column {
                                    Text(
                                        text = category?.displayName(languageCode)
                                            ?: stringResource(product.category.labelRes),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (product.brand.isNotBlank()) {
                                        Text(
                                            text = product.brand,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            when {
                                !product.isActive -> StatusBadge(
                                    text = stringResource(R.string.stock_inactive_badge),
                                    backgroundColor = KiranaDebitContainer,
                                    contentColor = KiranaDebitRed,
                                )
                                product.isOutOfStock -> StatusBadge(
                                    text = stringResource(R.string.stock_out_badge),
                                    backgroundColor = KiranaDebitContainer,
                                    contentColor = KiranaDebitRed,
                                )
                                product.isLowStock -> StatusBadge(
                                    text = stringResource(R.string.stock_low_badge),
                                    backgroundColor = KiranaWarningContainer,
                                    contentColor = KiranaWarningAmber,
                                )
                            }
                        }

                        Text(
                            text = "${QuantityFormatter.formatMilliUnits(product.availableQuantityMilli)} ${product.unit.shortCode}",
                            style = MaterialTheme.typography.displaySmall,
                            color = when {
                                product.isOutOfStock -> KiranaDebitRed
                                product.isLowStock -> KiranaWarningAmber
                                else -> KiranaCreditGreen
                            },
                        )

                        Text(
                            text = stringResource(
                                R.string.stock_min_level,
                                QuantityFormatter.formatMilliUnits(product.minStockMilli),
                                product.unit.shortCode,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Text(
                            text = stringResource(
                                R.string.stock_valuation_label,
                                CurrencyFormatter.formatPaise(product.stockValuationPaise),
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.stock_buy_price,
                                    CurrencyFormatter.formatPaise(product.purchasePricePaise),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = stringResource(
                                    R.string.stock_sell_price,
                                    CurrencyFormatter.formatPaise(product.sellingPricePaise),
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        if (galleryUris.size > 1) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                items(galleryUris, key = { it }) { uri ->
                                    Image(
                                        painter = rememberAsyncImagePainter(model = uri),
                                        contentDescription = product.displayName(languageCode),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                }
                            }
                        }

                        val clothingAttributes = remember(product) {
                            buildList {
                                if (product.subcategoryName.isNotBlank()) add(product.subcategoryName)
                                if (product.genderCollection.isNotBlank()) add(product.genderCollection)
                                if (product.fabricMaterial.isNotBlank()) add(product.fabricMaterial)
                                if (product.patternDesign.isNotBlank()) add(product.patternDesign)
                                if (product.seasonOccasion.isNotBlank()) add(product.seasonOccasion)
                                if (product.sku.isNotBlank()) add("SKU: ${product.sku}")
                            }
                        }
                        if (clothingAttributes.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                clothingAttributes.forEach { attr ->
                                    StatusBadge(
                                        text = attr,
                                        backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                        }

                        if (product.description.isNotBlank()) {
                            Text(
                                text = product.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (product.barcode.isNotBlank() || product.gstRateBps > 0 || product.hsnCode.isNotBlank() || product.mrpPaise != null) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                product.mrpPaise?.let { mrp ->
                                    Text(
                                        text = "${stringResource(R.string.clothing_mrp_short)}: ${CurrencyFormatter.formatPaise(mrp)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (product.barcode.isNotBlank()) {
                                    Text(
                                        text = stringResource(R.string.product_barcode_value, product.barcode),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (product.gstRateBps > 0) {
                                    Text(
                                        text = stringResource(
                                            R.string.product_gst_value,
                                            QuantityFormatter.formatGstRate(product.gstRateBps),
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (product.hsnCode.isNotBlank()) {
                                    Text(
                                        text = stringResource(R.string.product_hsn_value, product.hsnCode),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        if (variants.isEmpty()) {
                            Button(
                                onClick = { showAdjustDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("product_adjust_stock_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.product_adjust_stock))
                            }
                        }
                    }
                }
            }

            // Clothing Size × Colour Variants Section
            if (variants.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_variants_section"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.clothing_variants_detail_header, variants.size),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        TextButton(onClick = { onEditProduct(product.id) }) {
                            Text(stringResource(R.string.action_edit))
                        }
                    }
                }
                // Variant Inventory Summary Table: Size | Colour | Available Stock | Cost | Selling Price | MRP
                item {
                    VariantInventoryTable(
                        variants = variants,
                        unitShort = product.unit.shortCode,
                    )
                }
                items(variants, key = { "var_${it.id}" }) { variant ->
                    ProductVariantDetailCard(
                        variant = variant,
                        unitShort = product.unit.shortCode,
                        onAdjustStock = { adjustTargetVariant = variant },
                        onEditPricing = { editTargetVariant = variant },
                    )
                }
            }

            // Legacy Expiry Batches (only shown when expiry-tracked batches exist)
            val expiryBatches = batches.filter { it.expiryDate != null }
            if (expiryBatches.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.product_batches_section, expiryBatches.size),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        TextButton(
                            onClick = onOpenAllBatches,
                            modifier = Modifier.testTag("product_view_batches_button"),
                        ) {
                            Text(stringResource(R.string.batches_manage_cta))
                        }
                    }
                }
                items(expiryBatches, key = { "batch_${it.id}" }) { batch ->
                    val now = System.currentTimeMillis()
                    val isExp = batch.isExpiredAt(now)
                    val isSoon = batch.isExpiringSoonAt(7, now)
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = batch.batchCode.ifBlank { "BATCH" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${QuantityFormatter.formatMilliUnits(batch.remainingQuantityMilli)} / ${
                                        QuantityFormatter.formatMilliUnits(batch.initialQuantityMilli)
                                    } ${product.unit.shortCode} • ${CurrencyFormatter.formatPaise(batch.purchasePricePaise)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            val expiry = batch.expiryDate
                            when {
                                expiry == null -> StatusBadge(
                                    text = stringResource(R.string.batch_no_expiry),
                                    backgroundColor = KiranaCreditContainer,
                                    contentColor = KiranaCreditGreen,
                                )
                                isExp -> StatusBadge(
                                    text = "${stringResource(R.string.batch_expired_badge)} (${LocaleHelper.formatShortDate(expiry, languageCode)})",
                                    backgroundColor = KiranaDebitContainer,
                                    contentColor = KiranaDebitRed,
                                )
                                isSoon -> StatusBadge(
                                    text = "${stringResource(R.string.batch_expiring_soon_badge)} (${LocaleHelper.formatShortDate(expiry, languageCode)})",
                                    backgroundColor = KiranaWarningContainer,
                                    contentColor = KiranaWarningAmber,
                                )
                                else -> StatusBadge(
                                    text = LocaleHelper.formatShortDate(expiry, languageCode),
                                    backgroundColor = KiranaCreditContainer,
                                    contentColor = KiranaCreditGreen,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.product_movement_history),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (movements.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.History,
                        title = stringResource(R.string.product_no_movements),
                        description = "",
                    )
                }
            } else {
                items(movements, key = { it.id }) { move ->
                    StockMovementCard(move, product.unit.shortCode, languageCode)
                }
            }
        }
    }

    if (showAdjustDialog && product != null) {
        StockAdjustmentDialog(
            product = product,
            isSubmitting = isSubmitting,
            onDismiss = { showAdjustDialog = false },
            onConfirm = { type, qtyMilli, isAddOverride, reason, notes, setError ->
                onAdjustStock(product.id, type, qtyMilli, isAddOverride, reason, notes) { res ->
                    when (res) {
                        is OperationResult.Success -> showAdjustDialog = false
                        is OperationResult.Error -> setError(res.reason)
                    }
                }
            },
        )
    }

    adjustTargetVariant?.let { target ->
        if (product != null) {
            VariantStockAdjustmentDialog(
                variant = target,
                unitShortCode = product.unit.shortCode,
                isSubmitting = isSubmitting,
                onDismiss = { adjustTargetVariant = null },
                onConfirm = { movementType, quantityMilli, isAdditionOverride, reason, notes, onResult ->
                    onAdjustVariantStock(
                        target.id,
                        movementType,
                        quantityMilli,
                        reason,
                        notes,
                        isAdditionOverride,
                        onResult,
                    )
                },
            )
        }
    }

    editTargetVariant?.let { target ->
        EditVariantPricingDialog(
            variant = target,
            isSubmitting = isSubmitting,
            onDismiss = { editTargetVariant = null },
            onSave = { costPaise, sellPaise, mrpPaise, sku, barcode, minStockMilli, isActive, onResult ->
                onUpdateVariantPricing(
                    target.id,
                    costPaise,
                    sellPaise,
                    mrpPaise,
                    sku,
                    barcode,
                    minStockMilli,
                    null,
                    isActive,
                    onResult,
                )
            },
        )
    }
}

@Composable
private fun VariantInventoryTable(
    variants: List<ProductVariantEntity>,
    unitShort: String,
) {
    KiranaCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("product_variant_inventory_table"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.clothing_size_label),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(58.dp),
                )
                Text(
                    text = stringResource(R.string.clothing_color_label),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(100.dp),
                )
                Text(
                    text = stringResource(R.string.variant_table_col_stock),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(72.dp),
                )
                Text(
                    text = stringResource(R.string.clothing_cost_short),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(74.dp),
                )
                Text(
                    text = stringResource(R.string.clothing_selling_price_short),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(74.dp),
                )
                Text(
                    text = stringResource(R.string.clothing_mrp_short),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(74.dp),
                )
            }
            HorizontalDivider()
            variants.forEach { variant ->
                val stockColor = when {
                    variant.isOutOfStock -> KiranaDebitRed
                    variant.isLowStock -> KiranaWarningAmber
                    else -> KiranaCreditGreen
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = variant.sizeLabel.ifBlank { "-" },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(58.dp),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.width(100.dp),
                    ) {
                        ColorSwatchDot(
                            hexCode = variant.colorHex,
                            imageUri = variant.colorImageUri,
                            size = 12.dp,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = variant.colorName.ifBlank { "-" },
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "${QuantityFormatter.formatMilliUnits(variant.availableQuantityMilli)} $unitShort",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = stockColor,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(72.dp),
                    )
                    Text(
                        text = CurrencyFormatter.formatPaise(variant.purchasePricePaise),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(74.dp),
                    )
                    Text(
                        text = CurrencyFormatter.formatPaise(variant.sellingPricePaise),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(74.dp),
                    )
                    Text(
                        text = variant.mrpPaise?.let { CurrencyFormatter.formatPaise(it) } ?: "-",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(74.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductVariantDetailCard(
    variant: ProductVariantEntity,
    unitShort: String,
    onAdjustStock: () -> Unit,
    onEditPricing: () -> Unit,
) {
    KiranaCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("variant_card_${variant.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    ColorSwatchDot(
                        hexCode = variant.colorHex,
                        imageUri = variant.colorImageUri,
                        size = 22.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = variant.variantLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        val codes = buildString {
                            if (variant.sku.isNotBlank()) append("SKU: ${variant.sku}")
                            if (variant.barcode.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(variant.barcode)
                            }
                        }
                        if (codes.isNotBlank()) {
                            Text(
                                text = codes,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                when {
                    !variant.isActive -> StatusBadge(
                        text = stringResource(R.string.stock_inactive_badge),
                        backgroundColor = KiranaDebitContainer,
                        contentColor = KiranaDebitRed,
                    )
                    variant.isOutOfStock -> StatusBadge(
                        text = stringResource(R.string.stock_out_badge),
                        backgroundColor = KiranaDebitContainer,
                        contentColor = KiranaDebitRed,
                    )
                    variant.isLowStock -> StatusBadge(
                        text = "${QuantityFormatter.formatMilliUnits(variant.availableQuantityMilli)} $unitShort",
                        backgroundColor = KiranaWarningContainer,
                        contentColor = KiranaWarningAmber,
                    )
                    else -> StatusBadge(
                        text = "${QuantityFormatter.formatMilliUnits(variant.availableQuantityMilli)} $unitShort",
                        backgroundColor = KiranaCreditContainer,
                        contentColor = KiranaCreditGreen,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = buildString {
                        append("${stringResource(R.string.clothing_cost_short)}: ${CurrencyFormatter.formatPaise(variant.purchasePricePaise)}")
                        variant.mrpPaise?.let {
                            append(" • ${stringResource(R.string.clothing_mrp_short)}: ${CurrencyFormatter.formatPaise(it)}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = CurrencyFormatter.formatPaise(variant.sellingPricePaise),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onAdjustStock,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("variant_adjust_btn_${variant.id}"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.clothing_adjust_stock_short),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                OutlinedButton(
                    onClick = onEditPricing,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("variant_edit_btn_${variant.id}"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.clothing_edit_price_sku_cta),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun StockMovementCard(
    move: StockMovementEntity,
    unitShort: String,
    languageCode: String,
) {
    val isAdd = move.quantityDeltaMilli >= 0L
    val color = if (isAdd) KiranaCreditGreen else KiranaDebitRed
    val bg = if (isAdd) KiranaCreditContainer else KiranaDebitContainer
    val sign = if (isAdd) "+" else ""

    KiranaCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusBadge(
                        text = stringResource(move.movementType.labelRes),
                        backgroundColor = bg,
                        contentColor = color,
                    )
                    if (move.variantLabelSnapshot.isNotBlank()) {
                        StatusBadge(
                            text = move.variantLabelSnapshot,
                            backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = move.reason,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "${QuantityFormatter.formatMilliUnits(move.previousStockMilli)} -> ${QuantityFormatter.formatMilliUnits(move.newStockMilli)} $unitShort • ${
                        LocaleHelper.formatDateTime(move.timestamp, languageCode)
                    }",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$sign${QuantityFormatter.formatMilliUnits(move.quantityDeltaMilli)} $unitShort",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = color,
                )
                Text(
                    text = "= ${QuantityFormatter.formatMilliUnits(move.newStockMilli)} $unitShort",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StockAdjustmentDialog(
    product: ProductEntity,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        type: StockMovementType,
        qtyMilli: Long,
        isAddOverride: Boolean?,
        reason: String,
        notes: String,
        setError: (FailureReason) -> Unit,
    ) -> Unit,
) {
    var moveType by remember { mutableStateOf(StockMovementType.PURCHASE) }
    var manualIsAddition by remember { mutableStateOf(true) }
    var qtyText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val errQty = stringResource(R.string.error_invalid_quantity)
    val errReason = stringResource(R.string.error_reason_required)
    val errBelowZero = stringResource(R.string.error_stock_below_zero)

    val selectableTypes = listOf(
        StockMovementType.PURCHASE,
        StockMovementType.SALES_RETURN,
        StockMovementType.PURCHASE_RETURN,
        StockMovementType.DAMAGE,
        StockMovementType.EXPIRED,
        StockMovementType.MANUAL_ADJUSTMENT,
    )

    val defaultReasonLabel = stringResource(moveType.labelRes)

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        title = { Text(stringResource(R.string.stock_adjust_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(stringResource(R.string.stock_adjust_type), style = MaterialTheme.typography.labelLarge)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    selectableTypes.chunked(2).forEach { rowTypes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            rowTypes.forEach { t ->
                                FilterChip(
                                    selected = moveType == t,
                                    onClick = { moveType = t; errorMsg = null },
                                    label = { Text(stringResource(t.labelRes), maxLines = 1) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("adjust_type_${t.name}"),
                                )
                            }
                            if (rowTypes.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                if (moveType.allowsSignChoice) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = manualIsAddition,
                            onClick = { manualIsAddition = true; errorMsg = null },
                            label = { Text(stringResource(R.string.stock_adjust_add_chip)) },
                            modifier = Modifier.weight(1f),
                        )
                        FilterChip(
                            selected = !manualIsAddition,
                            onClick = { manualIsAddition = false; errorMsg = null },
                            label = { Text(stringResource(R.string.stock_adjust_sub_chip)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it; errorMsg = null },
                    label = { Text(stringResource(R.string.stock_adjust_qty_label, product.unit.shortCode)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stock_adjust_qty_input"),
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it; errorMsg = null },
                    label = { Text(stringResource(R.string.stock_adjust_reason_label)) },
                    placeholder = { Text(defaultReasonLabel) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stock_adjust_reason_input"),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.label_notes)) },
                    singleLine = true,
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
            TextButton(
                enabled = !isSubmitting,
                onClick = {
                    val qtyMilli = QuantityFormatter.parseToMilliUnits(qtyText)
                    if (qtyMilli == null || qtyMilli <= 0L) {
                        errorMsg = errQty
                        return@TextButton
                    }
                    val finalReason = reason.trim().ifBlank { defaultReasonLabel }
                    val signOverride = if (moveType.allowsSignChoice) manualIsAddition else null
                    onConfirm(moveType, qtyMilli, signOverride, finalReason, notes) { failure ->
                        errorMsg = when (failure) {
                            FailureReason.StockBelowZero -> errBelowZero
                            FailureReason.MissingReason -> errReason
                            else -> errQty
                        }
                    }
                },
                modifier = Modifier.testTag("confirm_stock_adjust_button"),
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
