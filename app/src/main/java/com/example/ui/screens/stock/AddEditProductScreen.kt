package com.example.ui.screens.stock

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.QuantityFormatter
import com.example.data.local.entity.ColorOptionEntity
import com.example.data.local.entity.ProductCategoryEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.entity.SizeOptionEntity
import com.example.data.local.entity.SupplierWithBalance
import com.example.data.local.model.ProductUnit
import com.example.data.repository.ClothingCatalogRepository
import com.example.data.repository.ClothingProductRequest
import com.example.data.repository.ClothingProductWithVariants
import com.example.data.repository.OperationResult
import com.example.data.repository.SizeSystemWithOptions
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditProductScreen(
    existingProduct: ProductEntity?,
    existingVariants: List<ProductVariantEntity> = emptyList(),
    existingGalleryUris: List<String> = emptyList(),
    categories: List<ProductCategoryEntity>,
    sizeSystems: List<SizeSystemWithOptions> = emptyList(),
    colorOptions: List<ColorOptionEntity> = emptyList(),
    languageCode: String,
    initialBarcode: String?,
    scannedBarcode: String?,
    isEditMode: Boolean,
    isSubmitting: Boolean,
    suppliers: List<SupplierWithBalance> = emptyList(),
    onBack: () -> Unit,
    onScanBarcode: () -> Unit,
    onManageCategories: () -> Unit,
    onManageSizesColors: () -> Unit = {},
    onQuickAddSize: (systemId: String, label: String, teluguLabel: String, onDone: (OperationResult<SizeOptionEntity>) -> Unit) -> Unit = { _, _, _, _ -> },
    onQuickAddColor: (name: String, teluguName: String, hexCode: String, onDone: (OperationResult<ColorOptionEntity>) -> Unit) -> Unit = { _, _, _, _ -> },
    onConsumeScannedBarcode: () -> Unit,
    onSaveClothingProduct: (ClothingProductRequest, (OperationResult<ClothingProductWithVariants>) -> Unit) -> Unit,
) {
    val activeCategories = remember(categories) {
        categories.filter { it.isActive && it.parentCategoryId == null }
            .ifEmpty { categories.filter { it.parentCategoryId == null } }
    }

    var name by remember(existingProduct?.id) { mutableStateOf(existingProduct?.name ?: "") }
    var teluguName by remember(existingProduct?.id) { mutableStateOf(existingProduct?.teluguName ?: "") }
    var englishName by remember(existingProduct?.id) { mutableStateOf(existingProduct?.englishName ?: "") }
    var brand by remember(existingProduct?.id) { mutableStateOf(existingProduct?.brand ?: "") }
    var selectedCategoryId by remember(existingProduct?.id, activeCategories) {
        mutableStateOf(
            existingProduct?.categoryId
                ?: activeCategories.firstOrNull()?.id
                ?: "cat_mens_shirts"
        )
    }
    var subcategoryName by remember(existingProduct?.id) { mutableStateOf(existingProduct?.subcategoryName ?: "") }
    var description by remember(existingProduct?.id) { mutableStateOf(existingProduct?.description ?: "") }
    var sku by remember(existingProduct?.id) { mutableStateOf(existingProduct?.sku ?: "") }
    var barcode by remember(existingProduct?.id, initialBarcode) {
        mutableStateOf(existingProduct?.barcode?.ifBlank { initialBarcode ?: "" } ?: (initialBarcode ?: ""))
    }
    var fabricMaterial by remember(existingProduct?.id) { mutableStateOf(existingProduct?.fabricMaterial ?: "") }
    var patternDesign by remember(existingProduct?.id) { mutableStateOf(existingProduct?.patternDesign ?: "") }
    var genderCollection by remember(existingProduct?.id) { mutableStateOf(existingProduct?.genderCollection ?: "") }
    var seasonOccasion by remember(existingProduct?.id) { mutableStateOf(existingProduct?.seasonOccasion ?: "") }
    var galleryUris by remember(existingProduct?.id, existingGalleryUris) {
        val initial = buildList {
            if (!existingProduct?.imageUri.isNullOrBlank()) add(existingProduct!!.imageUri)
            existingGalleryUris.forEach { if (it.isNotBlank() && it !in this) add(it) }
        }
        mutableStateOf(initial)
    }

    var purchasePriceText by remember(existingProduct?.id) {
        mutableStateOf(
            existingProduct?.let { CurrencyFormatter.formatPaiseAsInput(it.purchasePricePaise) } ?: ""
        )
    }
    var sellingPriceText by remember(existingProduct?.id) {
        mutableStateOf(
            existingProduct?.let { CurrencyFormatter.formatPaiseAsInput(it.sellingPricePaise) } ?: ""
        )
    }
    var mrpText by remember(existingProduct?.id) {
        mutableStateOf(
            existingProduct?.mrpPaise?.let { CurrencyFormatter.formatPaiseAsInput(it) } ?: ""
        )
    }
    var initialQtyText by remember(existingProduct?.id) {
        mutableStateOf(
            existingProduct?.let { QuantityFormatter.formatMilliUnits(it.availableQuantityMilli) } ?: "0"
        )
    }
    var minStockText by remember(existingProduct?.id) {
        mutableStateOf(
            existingProduct?.let { QuantityFormatter.formatMilliUnits(it.minStockMilli) } ?: "5"
        )
    }
    var selectedUnit by remember(existingProduct?.id) {
        mutableStateOf(existingProduct?.unit ?: ProductUnit.PIECE)
    }
    var gstRateBps by remember(existingProduct?.id) {
        mutableIntStateOf(existingProduct?.gstRateBps ?: 500)
    }
    var hsnCode by remember(existingProduct?.id) { mutableStateOf(existingProduct?.hsnCode ?: "") }
    var selectedSupplierId by remember(existingProduct?.id) { mutableStateOf(existingProduct?.supplierId) }
    var isActive by remember(existingProduct?.id) { mutableStateOf(existingProduct?.isActive ?: true) }

    // Variant matrix builder state
    var selectedSizeIds by remember(existingProduct?.id, existingVariants) {
        mutableStateOf(existingVariants.mapNotNull { it.sizeOptionId }.toSet())
    }
    var selectedColorIds by remember(existingProduct?.id, existingVariants) {
        mutableStateOf(existingVariants.mapNotNull { it.colorOptionId }.toSet())
    }
    var variantDrafts by remember(existingProduct?.id, existingVariants) {
        mutableStateOf(
            existingVariants.filter { it.isActive }.map { v ->
                EditableVariantDraft(
                    id = v.id,
                    sizeOptionId = v.sizeOptionId,
                    sizeLabel = v.sizeLabel,
                    colorOptionId = v.colorOptionId,
                    colorName = v.colorName,
                    colorHex = v.colorHex,
                    colorImageUri = v.colorImageUri,
                    sku = v.sku,
                    barcode = v.barcode,
                    purchaseText = CurrencyFormatter.formatPaiseAsInput(v.purchasePricePaise),
                    sellingText = CurrencyFormatter.formatPaiseAsInput(v.sellingPricePaise),
                    mrpText = v.mrpPaise?.let { CurrencyFormatter.formatPaiseAsInput(it) } ?: "",
                    qtyText = QuantityFormatter.formatMilliUnits(v.availableQuantityMilli),
                    minStockText = QuantityFormatter.formatMilliUnits(v.lowStockThresholdMilli),
                    isActive = v.isActive,
                )
            }
        )
    }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    // Zero-permission Android Photo Picker for multi-image product gallery
    val activityResultRegistryOwner = LocalActivityResultRegistryOwner.current
    val galleryPickerLauncher = if (activityResultRegistryOwner != null) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6),
        ) { uris ->
            if (uris.isNotEmpty()) {
                val merged = (galleryUris + uris.map { it.toString() }).distinct().take(6)
                galleryUris = merged
            }
        }
    } else null

    LaunchedEffect(scannedBarcode) {
        if (!scannedBarcode.isNullOrBlank()) {
            barcode = scannedBarcode
            onConsumeScannedBarcode()
        }
    }

    val openingReasonDefault = stringResource(R.string.stock_move_opening)
    val allSizeOptions = remember(sizeSystems) { sizeSystems.flatMap { it.sizes } }
    val subcategoriesForSelected = remember(categories, selectedCategoryId) {
        categories.filter { it.isActive && it.parentCategoryId == selectedCategoryId }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KiranaTopBar(
                title = stringResource(if (isEditMode) R.string.edit_product_title else R.string.add_product_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .testTag("add_edit_product_scroll"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Section 1: Garment Details
            KiranaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.clothing_section_basic_details),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; errorRes = null },
                        label = { Text(stringResource(R.string.product_name_label)) },
                        placeholder = { Text(stringResource(R.string.clothing_product_name_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_name_input"),
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = teluguName,
                            onValueChange = { teluguName = it },
                            label = { Text(stringResource(R.string.product_telugu_name_label)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("product_telugu_name_input"),
                        )
                        OutlinedTextField(
                            value = englishName,
                            onValueChange = { englishName = it },
                            label = { Text(stringResource(R.string.product_english_name_label)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("product_english_name_input"),
                        )
                    }

                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it },
                        label = { Text(stringResource(R.string.product_brand_label)) },
                        placeholder = { Text(stringResource(R.string.clothing_brand_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_brand_input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.product_category_label),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        TextButton(onClick = onManageCategories) {
                            Icon(Icons.Default.Category, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.stock_manage_categories))
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        activeCategories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategoryId == cat.id,
                                onClick = { selectedCategoryId = cat.id },
                                label = { Text(cat.displayName(languageCode)) },
                            )
                        }
                    }

                    if (subcategoriesForSelected.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            subcategoriesForSelected.forEach { sub ->
                                FilterChip(
                                    selected = subcategoryName.equals(sub.englishName, ignoreCase = true),
                                    onClick = { subcategoryName = sub.englishName },
                                    label = { Text(sub.displayName(languageCode)) },
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = subcategoryName,
                        onValueChange = { subcategoryName = it },
                        label = { Text(stringResource(R.string.clothing_subcategory_label)) },
                        placeholder = { Text(stringResource(R.string.clothing_subcategory_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_subcategory_input"),
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(stringResource(R.string.clothing_description_label)) },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_description_input"),
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sku,
                            onValueChange = { sku = it; errorRes = null },
                            label = { Text(stringResource(R.string.clothing_sku_label)) },
                            placeholder = { Text("SHIRT-001") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("product_sku_input"),
                        )
                        OutlinedTextField(
                            value = barcode,
                            onValueChange = { barcode = it; errorRes = null },
                            label = { Text(stringResource(R.string.product_barcode_label)) },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(
                                    onClick = onScanBarcode,
                                    modifier = Modifier.testTag("product_scan_barcode_button"),
                                ) {
                                    Icon(Icons.Default.QrCodeScanner, contentDescription = stringResource(R.string.cd_scan_barcode))
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("product_barcode_input"),
                        )
                    }
                }
            }

            // Section 2: Garment Attributes (Gender, Fabric, Pattern, Season)
            KiranaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.clothing_section_attributes),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )

                    Text(
                        text = stringResource(R.string.clothing_gender_label),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ClothingCatalogPresets.genderCollections.forEach { (key, labelRes) ->
                            FilterChip(
                                selected = genderCollection.equals(key, ignoreCase = true),
                                onClick = {
                                    genderCollection = if (genderCollection.equals(key, ignoreCase = true)) "" else key
                                },
                                label = { Text(stringResource(labelRes)) },
                                modifier = Modifier.testTag("gender_chip_$key"),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = fabricMaterial,
                        onValueChange = { fabricMaterial = it },
                        label = { Text(stringResource(R.string.clothing_fabric_label)) },
                        placeholder = { Text(stringResource(R.string.clothing_fabric_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_fabric_input"),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ClothingCatalogPresets.fabrics.take(6).forEach { fab ->
                            FilterChip(
                                selected = fabricMaterial.equals(fab, ignoreCase = true),
                                onClick = { fabricMaterial = fab },
                                label = { Text(fab) },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = patternDesign,
                        onValueChange = { patternDesign = it },
                        label = { Text(stringResource(R.string.clothing_pattern_label)) },
                        placeholder = { Text(stringResource(R.string.clothing_pattern_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_pattern_input"),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ClothingCatalogPresets.patterns.take(6).forEach { pat ->
                            FilterChip(
                                selected = patternDesign.equals(pat, ignoreCase = true),
                                onClick = { patternDesign = pat },
                                label = { Text(pat) },
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.clothing_season_label),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ClothingCatalogPresets.seasons.forEach { (key, labelRes) ->
                            FilterChip(
                                selected = seasonOccasion.equals(key, ignoreCase = true),
                                onClick = {
                                    seasonOccasion = if (seasonOccasion.equals(key, ignoreCase = true)) "" else key
                                },
                                label = { Text(stringResource(labelRes)) },
                            )
                        }
                    }
                }
            }

            // Section 3: Product Photo Gallery (Zero-permission Photo Picker)
            KiranaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.clothing_gallery_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        OutlinedButton(
                            onClick = {
                                galleryPickerLauncher?.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("product_pick_gallery_button"),
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.clothing_add_photos_cta))
                        }
                    }

                    if (galleryUris.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(vertical = 4.dp),
                        ) {
                            itemsIndexed(galleryUris) { idx, uri ->
                                Box(modifier = Modifier.size(84.dp)) {
                                    Image(
                                        painter = rememberAsyncImagePainter(model = uri),
                                        contentDescription = stringResource(R.string.clothing_gallery_photo_cd, idx + 1),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .border(
                                                width = if (idx == 0) 2.dp else 1.dp,
                                                color = if (idx == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                shape = RoundedCornerShape(12.dp),
                                            ),
                                    )
                                    IconButton(
                                        onClick = { galleryUris = galleryUris.filterIndexed { i, _ -> i != idx } },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.6f)),
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = stringResource(R.string.action_delete),
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section 4: Default Pricing, GST & Stock Settings
            KiranaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.clothing_section_pricing_gst),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = purchasePriceText,
                            onValueChange = { purchasePriceText = it; errorRes = null },
                            label = { Text(stringResource(R.string.product_purchase_price_label)) },
                            prefix = { Text("₹") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("product_purchase_price_input"),
                        )
                        OutlinedTextField(
                            value = sellingPriceText,
                            onValueChange = { sellingPriceText = it; errorRes = null },
                            label = { Text(stringResource(R.string.product_selling_price_label)) },
                            prefix = { Text("₹") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("product_selling_price_input"),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = mrpText,
                            onValueChange = { mrpText = it; errorRes = null },
                            label = { Text(stringResource(R.string.p62_mrp_label_optional)) },
                            prefix = { Text("₹") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("product_mrp_input"),
                        )
                        OutlinedTextField(
                            value = hsnCode,
                            onValueChange = { hsnCode = it },
                            label = { Text(stringResource(R.string.product_hsn_label)) },
                            placeholder = { Text("6205") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Text(
                        text = stringResource(R.string.product_gst_label),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ClothingCatalogPresets.gstSlabsBps.forEach { bps ->
                            FilterChip(
                                selected = gstRateBps == bps,
                                onClick = { gstRateBps = bps },
                                label = { Text("${bps / 100}%") },
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.product_unit_label),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ProductUnit.clothingUnits.forEach { unit ->
                            FilterChip(
                                selected = selectedUnit == unit,
                                onClick = { selectedUnit = unit },
                                label = { Text("${stringResource(unit.labelRes)} (${unit.shortCode})") },
                            )
                        }
                    }

                    // Show single-product opening stock only when no variants are generated
                    if (!isEditMode && variantDrafts.isEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = initialQtyText,
                                onValueChange = { initialQtyText = it; errorRes = null },
                                label = { Text(stringResource(R.string.product_quantity_label)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("product_qty_input"),
                            )
                            OutlinedTextField(
                                value = minStockText,
                                onValueChange = { minStockText = it },
                                label = { Text(stringResource(R.string.product_min_stock_label)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = minStockText,
                            onValueChange = { minStockText = it },
                            label = { Text(stringResource(R.string.product_min_stock_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (suppliers.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.product_supplier_label),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = selectedSupplierId == null,
                                onClick = { selectedSupplierId = null },
                                label = { Text(stringResource(R.string.supplier_none)) },
                            )
                            suppliers.forEach { swb ->
                                FilterChip(
                                    selected = selectedSupplierId == swb.supplier.id,
                                    onClick = { selectedSupplierId = swb.supplier.id },
                                    label = { Text(swb.supplier.name) },
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.product_active_status),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        Switch(checked = isActive, onCheckedChange = { isActive = it })
                    }
                }
            }

            // Section 5: Size × Colour Variant Matrix
            ClothingVariantMatrixSection(
                sizeSystems = sizeSystems,
                colors = colorOptions,
                selectedSizeIds = selectedSizeIds,
                selectedColorIds = selectedColorIds,
                variantDrafts = variantDrafts,
                languageCode = languageCode,
                isEditMode = isEditMode,
                onToggleSize = { id ->
                    selectedSizeIds = if (id in selectedSizeIds) selectedSizeIds - id else selectedSizeIds + id
                },
                onToggleColor = { id ->
                    selectedColorIds = if (id in selectedColorIds) selectedColorIds - id else selectedColorIds + id
                },
                onGenerateCombinations = {
                    val chosenSizes = allSizeOptions.filter { it.id in selectedSizeIds }
                    val chosenColors = colorOptions.filter { it.id in selectedColorIds }
                    val defaultCostPaise = CurrencyFormatter.parseRupeesToPaise(purchasePriceText) ?: 0L
                    val defaultSellPaise = CurrencyFormatter.parseRupeesToPaise(sellingPriceText) ?: 0L
                    val defaultMrpPaise = if (mrpText.isBlank()) null else CurrencyFormatter.parseRupeesToPaise(mrpText)
                    val defaultMinMilli = QuantityFormatter.parseToMilliUnits(minStockText) ?: 3_000L

                    val existingInputs = variantDrafts.map {
                        it.toInput(defaultCostPaise, defaultSellPaise, defaultMrpPaise)
                    }
                    val generated = ClothingCatalogRepository.generateVariantCombinations(
                        selectedSizes = chosenSizes,
                        selectedColors = chosenColors,
                        baseSkuPrefix = sku,
                        productName = name,
                        defaultPurchasePaise = defaultCostPaise,
                        defaultSellingPaise = defaultSellPaise,
                        defaultMrpPaise = defaultMrpPaise,
                        defaultLowStockMilli = defaultMinMilli,
                        existingDrafts = existingInputs,
                    )
                    variantDrafts = generated.map { g ->
                        EditableVariantDraft(
                            id = g.id,
                            sizeOptionId = g.sizeOptionId,
                            sizeLabel = g.sizeLabel,
                            colorOptionId = g.colorOptionId,
                            colorName = g.colorName,
                            colorHex = g.colorHex,
                            colorImageUri = g.colorImageUri,
                            sku = g.sku,
                            barcode = g.barcode,
                            purchaseText = if (g.purchasePricePaise > 0L) CurrencyFormatter.formatPaiseAsInput(g.purchasePricePaise) else purchasePriceText,
                            sellingText = if (g.sellingPricePaise > 0L) CurrencyFormatter.formatPaiseAsInput(g.sellingPricePaise) else sellingPriceText,
                            mrpText = g.mrpPaise?.let { CurrencyFormatter.formatPaiseAsInput(it) } ?: mrpText,
                            qtyText = QuantityFormatter.formatMilliUnits(g.availableQuantityMilli),
                            minStockText = QuantityFormatter.formatMilliUnits(g.lowStockThresholdMilli),
                            isActive = g.isActive,
                        )
                    }
                },
                onApplyDefaultPricingToAll = {
                    variantDrafts = variantDrafts.map { d ->
                        d.copy(
                            purchaseText = purchasePriceText,
                            sellingText = sellingPriceText,
                            mrpText = mrpText,
                        )
                    }
                },
                onUpdateDraft = { index, updated ->
                    variantDrafts = variantDrafts.toMutableList().also { it[index] = updated }
                    errorRes = null
                },
                onRemoveDraft = { index ->
                    variantDrafts = variantDrafts.filterIndexed { i, _ -> i != index }
                },
                onOpenSizeColorManager = onManageSizesColors,
                onQuickAddSize = onQuickAddSize,
                onQuickAddColor = onQuickAddColor,
            )

            errorRes?.let { res ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = KiranaDebitContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_error_banner"),
                ) {
                    Text(
                        text = stringResource(res),
                        color = KiranaDebitRed,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Button(
                onClick = {
                    val resolvedName = name.trim().ifBlank { teluguName.trim().ifBlank { englishName.trim() } }
                    if (resolvedName.isBlank()) {
                        errorRes = R.string.error_empty_name
                        return@Button
                    }
                    val purchasePaise = CurrencyFormatter.parseRupeesToPaise(purchasePriceText) ?: 0L
                    val sellingPaise = CurrencyFormatter.parseRupeesToPaise(sellingPriceText)
                    if (sellingPaise == null || sellingPaise < 0L || purchasePaise < 0L) {
                        errorRes = R.string.error_invalid_amount
                        return@Button
                    }
                    val mrpPaise = if (mrpText.isBlank()) null else CurrencyFormatter.parseRupeesToPaise(mrpText)
                    if (mrpText.isNotBlank() && (mrpPaise == null || mrpPaise <= 0L)) {
                        errorRes = R.string.error_invalid_amount
                        return@Button
                    }
                    val minMilli = QuantityFormatter.parseToMilliUnits(minStockText) ?: 5_000L
                    val openingMilli = QuantityFormatter.parseToMilliUnits(initialQtyText)
                    if (!isEditMode && variantDrafts.isEmpty() && (openingMilli == null || openingMilli < 0L)) {
                        errorRes = R.string.error_invalid_quantity
                        return@Button
                    }

                    val variantInputs = variantDrafts.map { d ->
                        d.toInput(
                            fallbackPurchasePaise = purchasePaise,
                            fallbackSellingPaise = sellingPaise,
                            fallbackMrpPaise = mrpPaise,
                        )
                    }

                    val request = ClothingProductRequest(
                        productId = if (isEditMode) existingProduct?.id else null,
                        name = resolvedName,
                        teluguName = teluguName.trim(),
                        englishName = englishName.trim(),
                        brand = brand.trim(),
                        categoryId = selectedCategoryId,
                        subcategoryId = subcategoriesForSelected.firstOrNull {
                            it.englishName.equals(subcategoryName.trim(), ignoreCase = true)
                        }?.id,
                        subcategoryName = subcategoryName.trim(),
                        description = description.trim(),
                        sku = sku.trim(),
                        barcode = barcode.trim(),
                        fabricMaterial = fabricMaterial.trim(),
                        patternDesign = patternDesign.trim(),
                        genderCollection = genderCollection.trim(),
                        seasonOccasion = seasonOccasion.trim(),
                        purchasePricePaise = purchasePaise,
                        sellingPricePaise = sellingPaise,
                        mrpPaise = mrpPaise,
                        openingQuantityMilli = openingMilli ?: 0L,
                        unit = selectedUnit,
                        minStockMilli = minMilli,
                        supplierId = selectedSupplierId,
                        imageUri = galleryUris.firstOrNull().orEmpty(),
                        galleryImageUris = galleryUris,
                        gstRateBps = gstRateBps,
                        hsnCode = hsnCode.trim(),
                        isActive = isActive,
                        variants = variantInputs,
                        openingReason = openingReasonDefault,
                    )

                    onSaveClothingProduct(request) { res ->
                        when (res) {
                            is OperationResult.Success -> onBack()
                            is OperationResult.Error -> errorRes = clothingFailureMessageRes(res.reason)
                        }
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_product_button"),
            ) {
                Text(
                    text = stringResource(R.string.action_save),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
