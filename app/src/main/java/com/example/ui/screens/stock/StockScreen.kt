package com.example.ui.screens.stock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.rememberAsyncImagePainter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.text.KeyboardOptions
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.QuantityFormatter
import com.example.data.local.entity.ProductCategoryEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductVariantEntity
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
import com.example.ui.viewmodel.StockFilterMode
import com.example.ui.viewmodel.StockListUiState

@Composable
fun StockScreen(
    uiState: StockListUiState,
    languageCode: String,
    scannedBarcode: String?,
    onConsumeScannedBarcode: () -> Unit,
    onSearchChange: (String) -> Unit,
    onScanBarcode: () -> Unit,
    onCategoryChange: (String?) -> Unit,
    onSizeFilterChange: (String?) -> Unit = {},
    onColorFilterChange: (String?) -> Unit = {},
    onStockFilterChange: (StockFilterMode) -> Unit,
    onManageCategories: () -> Unit,
    onManageSizesColors: () -> Unit = {},
    onOpenLowStockReport: () -> Unit = {},
    onAddProduct: () -> Unit,
    onProductClick: (String) -> Unit,
    onOpenBatches: () -> Unit = {},
    onQuickAddStock: (
        productId: String,
        quantityMilli: Long,
        reason: String,
        onResult: (OperationResult<ProductEntity>) -> Unit,
    ) -> Unit = { _, _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(scannedBarcode) {
        if (!scannedBarcode.isNullOrBlank()) {
            onSearchChange(scannedBarcode)
            onConsumeScannedBarcode()
        }
    }

    var quickAddProduct by remember { mutableStateOf<ProductEntity?>(null) }
    val categoryById = uiState.categories.associateBy { it.id }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.stock_title),
                actions = {
                    IconButton(
                        onClick = onManageSizesColors,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("stock_sizes_colors_button"),
                    ) {
                        Icon(
                            Icons.Default.Palette,
                            contentDescription = stringResource(R.string.clothing_size_color_manager_title),
                        )
                    }
                    IconButton(
                        onClick = onOpenBatches,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("stock_batches_button"),
                    ) {
                        Icon(
                            Icons.Default.DateRange,
                            contentDescription = stringResource(R.string.batches_screen_title),
                        )
                    }
                    IconButton(
                        onClick = onAddProduct,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("stock_add_product_button"),
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = stringResource(R.string.add_product_title),
                        )
                    }
                    IconButton(
                        onClick = onManageCategories,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("stock_categories_button"),
                    ) {
                        Icon(
                            Icons.Default.Category,
                            contentDescription = stringResource(R.string.stock_manage_categories),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddProduct,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("fab_add_product"),
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_product_title))
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("stock_lazy_column"),
            contentPadding = PaddingValues(bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Inventory Dashboard Summary
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InventoryMiniStatCard(
                            label = stringResource(R.string.stock_dashboard_total_products),
                            value = uiState.activeCount.toString(),
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        InventoryMiniStatCard(
                            label = stringResource(R.string.stock_dashboard_valuation),
                            value = CurrencyFormatter.formatPaise(uiState.totalStockValuationPaise),
                            accent = KiranaCreditGreen,
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("stock_valuation_card"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InventoryMiniStatCard(
                            label = stringResource(R.string.stock_dashboard_total_qty),
                            value = QuantityFormatter.formatMilliUnits(uiState.totalStockUnitsMilli),
                            accent = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        InventoryMiniStatCard(
                            label = stringResource(R.string.stock_filter_low),
                            value = uiState.lowStockCount.toString(),
                            accent = KiranaWarningAmber,
                            modifier = Modifier.weight(0.8f),
                        )
                        InventoryMiniStatCard(
                            label = stringResource(R.string.stock_dashboard_out_of_stock),
                            value = uiState.outOfStockCount.toString(),
                            accent = KiranaDebitRed,
                            modifier = Modifier.weight(0.8f),
                        )
                    }

                    // Variant Low-Stock Report CTA Banner
                    val variantAlertCount = uiState.lowStockVariantsCount + uiState.outOfStockVariantsCount
                    OutlinedButton(
                        onClick = onOpenLowStockReport,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("stock_low_stock_report_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = if (variantAlertCount > 0) KiranaWarningAmber else MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (variantAlertCount > 0) {
                                stringResource(R.string.stock_low_stock_report_with_count, variantAlertCount)
                            } else {
                                stringResource(R.string.low_stock_report_title)
                            },
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            // Search Bar with Barcode Scanner Trigger
            item {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text(stringResource(R.string.stock_search_hint)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        Row {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.action_clear))
                                }
                            }
                            IconButton(
                                onClick = onScanBarcode,
                                modifier = Modifier.testTag("stock_scan_barcode_button"),
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = stringResource(R.string.cd_scan_barcode))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("stock_search_input"),
                )
            }

            // Stock status filter chips
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = uiState.stockFilterMode == StockFilterMode.ALL,
                            onClick = { onStockFilterChange(StockFilterMode.ALL) },
                            label = { Text("${stringResource(R.string.stock_filter_all)} (${uiState.activeCount})") },
                        )
                    }
                    item {
                        FilterChip(
                            selected = uiState.stockFilterMode == StockFilterMode.LOW_STOCK,
                            onClick = {
                                onStockFilterChange(
                                    if (uiState.stockFilterMode == StockFilterMode.LOW_STOCK) {
                                        StockFilterMode.ALL
                                    } else StockFilterMode.LOW_STOCK
                                )
                            },
                            leadingIcon = { Icon(Icons.Default.WarningAmber, contentDescription = null) },
                            label = { Text("${stringResource(R.string.stock_filter_low)} (${uiState.lowStockCount})") },
                            modifier = Modifier.testTag("stock_low_filter_chip"),
                        )
                    }
                    item {
                        FilterChip(
                            selected = uiState.stockFilterMode == StockFilterMode.OUT_OF_STOCK,
                            onClick = {
                                onStockFilterChange(
                                    if (uiState.stockFilterMode == StockFilterMode.OUT_OF_STOCK) {
                                        StockFilterMode.ALL
                                    } else StockFilterMode.OUT_OF_STOCK
                                )
                            },
                            label = { Text("${stringResource(R.string.stock_filter_out)} (${uiState.outOfStockCount})") },
                        )
                    }
                    item {
                        FilterChip(
                            selected = uiState.stockFilterMode == StockFilterMode.INACTIVE,
                            onClick = {
                                onStockFilterChange(
                                    if (uiState.stockFilterMode == StockFilterMode.INACTIVE) {
                                        StockFilterMode.ALL
                                    } else StockFilterMode.INACTIVE
                                )
                            },
                            label = { Text(stringResource(R.string.stock_filter_inactive)) },
                        )
                    }
                }
            }

            // Category Filter Chips
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = uiState.selectedCategoryId == null,
                            onClick = { onCategoryChange(null) },
                            label = { Text(stringResource(R.string.stock_filter_all)) },
                        )
                    }
                    items(uiState.categories, key = { it.id }) { category ->
                        FilterChip(
                            selected = uiState.selectedCategoryId == category.id,
                            onClick = {
                                onCategoryChange(if (uiState.selectedCategoryId == category.id) null else category.id)
                            },
                            label = { Text(category.displayName(languageCode)) },
                        )
                    }
                }
            }

            // Size Filter Chips (Clothing Variants)
            if (uiState.availableSizeFilters.isNotEmpty()) {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        item {
                            Text(
                                text = "${stringResource(R.string.clothing_size_label)}:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        item {
                            FilterChip(
                                selected = uiState.selectedSizeFilter == null,
                                onClick = { onSizeFilterChange(null) },
                                label = { Text(stringResource(R.string.stock_filter_all)) },
                                modifier = Modifier.testTag("stock_size_filter_all"),
                            )
                        }
                        items(uiState.availableSizeFilters, key = { "sz_$it" }) { size ->
                            FilterChip(
                                selected = uiState.selectedSizeFilter.equals(size, ignoreCase = true),
                                onClick = {
                                    onSizeFilterChange(
                                        if (uiState.selectedSizeFilter.equals(size, ignoreCase = true)) null else size
                                    )
                                },
                                label = { Text(size) },
                                modifier = Modifier.testTag("stock_size_filter_$size"),
                            )
                        }
                    }
                }
            }

            // Colour Filter Chips (Clothing Variants)
            if (uiState.availableColorFilters.isNotEmpty()) {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        item {
                            Text(
                                text = "${stringResource(R.string.clothing_color_label)}:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        item {
                            FilterChip(
                                selected = uiState.selectedColorFilter == null,
                                onClick = { onColorFilterChange(null) },
                                label = { Text(stringResource(R.string.stock_filter_all)) },
                                modifier = Modifier.testTag("stock_color_filter_all"),
                            )
                        }
                        items(uiState.availableColorFilters, key = { "clr_${it.colorName}" }) { choice ->
                            FilterChip(
                                selected = uiState.selectedColorFilter.equals(choice.colorName, ignoreCase = true),
                                onClick = {
                                    onColorFilterChange(
                                        if (uiState.selectedColorFilter.equals(choice.colorName, ignoreCase = true)) {
                                            null
                                        } else choice.colorName
                                    )
                                },
                                leadingIcon = {
                                    ColorSwatchDot(
                                        hexCode = choice.colorHex,
                                        imageUri = "",
                                        size = 12.dp,
                                    )
                                },
                                label = { Text(choice.colorName) },
                                modifier = Modifier.testTag("stock_color_filter_${choice.colorName}"),
                            )
                        }
                    }
                }
            }

            // Fast Moving Insights (when available and unfiltered)
            if (uiState.fastMovingProducts.isNotEmpty() && uiState.searchQuery.isBlank()) {
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.TrendingUp, contentDescription = null, tint = KiranaCreditGreen)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.stock_fast_moving),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(uiState.fastMovingProducts, key = { "fast_${it.product.id}" }) { stat ->
                                KiranaCard(onClick = { onProductClick(stat.product.id) }) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = stat.product.displayName(languageCode),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${QuantityFormatter.formatMilliUnits(stat.soldMilli)} ${stat.product.unit.shortCode}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = KiranaCreditGreen,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Product List
            if (uiState.products.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        EmptyStateCard(
                            icon = Icons.Default.Inventory2,
                            title = stringResource(R.string.stock_empty_title),
                            description = stringResource(R.string.stock_empty_desc),
                            action = {
                                Button(
                                    onClick = onAddProduct,
                                    modifier = Modifier.testTag("stock_empty_add_product_button"),
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.add_product_title))
                                }
                            },
                        )
                    }
                }
            } else {
                items(uiState.products, key = { it.id }) { product ->
                    val prodVariants = uiState.variantsByProductId[product.id].orEmpty()
                    ProductListCard(
                        product = product,
                        category = categoryById[product.categoryId],
                        variants = prodVariants,
                        languageCode = languageCode,
                        onClick = { onProductClick(product.id) },
                        onQuickAddStock = {
                            if (product.hasVariants && prodVariants.isNotEmpty()) {
                                onProductClick(product.id)
                            } else {
                                quickAddProduct = product
                            }
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            // Recent Stock Changes
            if (uiState.recentMovements.isNotEmpty() && uiState.searchQuery.isBlank()) {
                item {
                    Text(
                        text = stringResource(R.string.stock_recent_changes),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
                items(uiState.recentMovements.take(5), key = { "rm_${it.movement.id}" }) { item ->
                    val isAdd = item.movement.quantityDeltaMilli >= 0L
                    val color = if (isAdd) KiranaCreditGreen else KiranaDebitRed
                    val sign = if (isAdd) "+" else ""
                    KiranaCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        onClick = { onProductClick(item.movement.productId) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.productName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${stringResource(item.movement.movementType.labelRes)} • ${item.movement.reason}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "$sign${QuantityFormatter.formatMilliUnits(item.movement.quantityDeltaMilli)} ${item.unit.shortCode}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = color,
                            )
                        }
                    }
                }
            }
        }
    }

    quickAddProduct?.let { target ->
        QuickStockAddDialog(
            product = target,
            languageCode = languageCode,
            onDismiss = { quickAddProduct = null },
            onConfirm = { qtyMilli, reason ->
                onQuickAddStock(target.id, qtyMilli, reason) { res ->
                    if (res is OperationResult.Success) {
                        quickAddProduct = null
                    }
                }
            },
        )
    }
}

@Composable
private fun InventoryMiniStatCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    KiranaCard(modifier = modifier) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProductListCard(
    product: ProductEntity,
    category: ProductCategoryEntity?,
    variants: List<ProductVariantEntity>,
    languageCode: String,
    onClick: () -> Unit,
    onQuickAddStock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val distinctColors = remember(variants) {
        variants.distinctBy { it.colorName.lowercase() }
    }
    val distinctSizes = remember(variants) {
        variants.map { it.sizeLabel }.filter { it.isNotBlank() }.distinct()
    }
    val hasLowVariant = variants.any { it.isLowStock }

    KiranaCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("product_card_${product.id}"),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (product.imageUri.isNotBlank()) {
                        Image(
                            painter = rememberAsyncImagePainter(model = product.imageUri),
                            contentDescription = product.displayName(languageCode),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = product.displayName(languageCode),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = buildString {
                                append(category?.displayName(languageCode) ?: stringResource(product.category.labelRes))
                                if (product.subcategoryName.isNotBlank()) append(" / ${product.subcategoryName}")
                                if (product.brand.isNotBlank()) append(" • ${product.brand}")
                                if (product.fabricMaterial.isNotBlank()) append(" • ${product.fabricMaterial}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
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
                    product.isLowStock || hasLowVariant -> StatusBadge(
                        text = stringResource(R.string.stock_low_badge),
                        backgroundColor = KiranaWarningContainer,
                        contentColor = KiranaWarningAmber,
                    )
                    else -> StatusBadge(
                        text = "${QuantityFormatter.formatMilliUnits(product.availableQuantityMilli)} ${product.unit.shortCode}",
                        backgroundColor = KiranaCreditContainer,
                        contentColor = KiranaCreditGreen,
                    )
                }
            }

            if (variants.isNotEmpty() || product.sku.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (distinctColors.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            distinctColors.take(5).forEach { colorVariant ->
                                ColorSwatchDot(
                                    hexCode = colorVariant.colorHex,
                                    imageUri = colorVariant.colorImageUri,
                                    size = 14.dp,
                                )
                            }
                            if (distinctColors.size > 5) {
                                Text(
                                    text = "+${distinctColors.size - 5}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (distinctSizes.isNotEmpty()) {
                        Text(
                            text = distinctSizes.take(5).joinToString(", ") +
                                if (distinctSizes.size > 5) " +${distinctSizes.size - 5}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    if (variants.isNotEmpty()) {
                        StatusBadge(
                            text = stringResource(R.string.clothing_variants_count_badge, variants.size),
                            backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    } else if (product.sku.isNotBlank()) {
                        Text(
                            text = "SKU: ${product.sku}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            R.string.stock_available,
                            QuantityFormatter.formatMilliUnits(product.availableQuantityMilli),
                            product.unit.shortCode,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            product.isOutOfStock -> KiranaDebitRed
                            product.isLowStock -> KiranaWarningAmber
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = FontWeight.Medium,
                    )
                    val productValuationPaise = remember(product, variants) {
                        if (product.hasVariants && variants.isNotEmpty()) {
                            variants.sumOf { it.stockValuationPaise }
                        } else {
                            product.stockValuationPaise
                        }
                    }
                    Text(
                        text = "${stringResource(R.string.stock_sell_price, CurrencyFormatter.formatPaise(product.sellingPricePaise))}/${product.unit.shortCode}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(
                            R.string.stock_valuation_label,
                            CurrencyFormatter.formatPaise(productValuationPaise),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = onQuickAddStock,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("quick_add_stock_${product.id}"),
                ) {
                    Text(
                        text = if (product.hasVariants && variants.isNotEmpty()) {
                            stringResource(R.string.stock_manage_variants_cta)
                        } else {
                            stringResource(R.string.stock_quick_add_button)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickStockAddDialog(
    product: ProductEntity,
    languageCode: String,
    onDismiss: () -> Unit,
    onConfirm: (quantityMilli: Long, reason: String) -> Unit,
) {
    var qtyText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val defaultReason = stringResource(R.string.stock_move_manual_adjustment)
    val errQty = stringResource(R.string.error_invalid_quantity)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "${stringResource(R.string.stock_quick_add_button)} • ${product.displayName(languageCode)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(
                        R.string.stock_available,
                        QuantityFormatter.formatMilliUnits(product.availableQuantityMilli),
                        product.unit.shortCode,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it; errorMsg = null },
                    label = { Text(stringResource(R.string.stock_adjust_qty_label, product.unit.shortCode)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_stock_qty_input"),
                    shape = RoundedCornerShape(12.dp),
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(stringResource(R.string.stock_adjust_reason_label)) },
                    placeholder = { Text(defaultReason) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val qtyMilli = QuantityFormatter.parseToMilliUnits(qtyText)
                            if (qtyMilli == null || qtyMilli <= 0L) {
                                errorMsg = errQty
                                return@Button
                            }
                            onConfirm(qtyMilli, reason.trim().ifBlank { defaultReason })
                        },
                        modifier = Modifier.testTag("quick_stock_confirm_button"),
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            }
        }
    }
}
