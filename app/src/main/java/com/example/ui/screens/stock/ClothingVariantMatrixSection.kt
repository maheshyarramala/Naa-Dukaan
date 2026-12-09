package com.example.ui.screens.stock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.QuantityFormatter
import com.example.data.local.entity.ColorOptionEntity
import com.example.data.local.entity.SizeOptionEntity
import com.example.data.repository.ClothingCatalogRepository
import com.example.data.repository.ClothingVariantInput
import com.example.data.repository.OperationResult
import com.example.data.repository.SizeSystemWithOptions
import com.example.ui.components.KiranaCard

data class EditableVariantDraft(
    val id: String? = null,
    val sizeOptionId: String? = null,
    val sizeLabel: String,
    val colorOptionId: String? = null,
    val colorName: String,
    val colorHex: String,
    val colorImageUri: String = "",
    val sku: String = "",
    val barcode: String = "",
    val purchaseText: String = "",
    val sellingText: String = "",
    val mrpText: String = "",
    val qtyText: String = "0",
    val minStockText: String = "3",
    val isActive: Boolean = true,
) {
    fun toInput(
        fallbackPurchasePaise: Long,
        fallbackSellingPaise: Long,
        fallbackMrpPaise: Long?,
    ): ClothingVariantInput {
        val costPaise = CurrencyFormatter.parseRupeesToPaise(purchaseText) ?: fallbackPurchasePaise
        val sellPaise = CurrencyFormatter.parseRupeesToPaise(sellingText) ?: fallbackSellingPaise
        val parsedMrp = if (mrpText.isBlank()) fallbackMrpPaise else CurrencyFormatter.parseRupeesToPaise(mrpText)
        val qtyMilli = QuantityFormatter.parseToMilliUnits(qtyText) ?: 0L
        val minMilli = QuantityFormatter.parseToMilliUnits(minStockText) ?: 3_000L
        return ClothingVariantInput(
            id = id,
            sizeOptionId = sizeOptionId,
            sizeLabel = sizeLabel,
            colorOptionId = colorOptionId,
            colorName = colorName,
            colorHex = colorHex,
            colorImageUri = colorImageUri,
            sku = sku,
            barcode = barcode,
            purchasePricePaise = costPaise,
            sellingPricePaise = sellPaise,
            mrpPaise = parsedMrp,
            availableQuantityMilli = qtyMilli,
            lowStockThresholdMilli = minMilli,
            isActive = isActive,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClothingVariantMatrixSection(
    sizeSystems: List<SizeSystemWithOptions>,
    colors: List<ColorOptionEntity>,
    selectedSizeIds: Set<String>,
    selectedColorIds: Set<String>,
    variantDrafts: List<EditableVariantDraft>,
    languageCode: String,
    isEditMode: Boolean,
    onToggleSize: (String) -> Unit,
    onToggleColor: (String) -> Unit,
    onGenerateCombinations: () -> Unit,
    onApplyDefaultPricingToAll: () -> Unit,
    onUpdateDraft: (Int, EditableVariantDraft) -> Unit,
    onRemoveDraft: (Int) -> Unit,
    onOpenSizeColorManager: () -> Unit,
    onQuickAddSize: (systemId: String, label: String, teluguLabel: String, onDone: (OperationResult<SizeOptionEntity>) -> Unit) -> Unit,
    onQuickAddColor: (name: String, teluguName: String, hexCode: String, onDone: (OperationResult<ColorOptionEntity>) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeSystemId by remember(sizeSystems) {
        mutableStateOf(sizeSystems.firstOrNull()?.system?.id ?: "")
    }
    var showAddSizeDialog by remember { mutableStateOf(false) }
    var showAddColorDialog by remember { mutableStateOf(false) }

    val activeSystem = sizeSystems.firstOrNull { it.system.id == activeSystemId } ?: sizeSystems.firstOrNull()
    val comboPreviewCount = selectedSizeIds.size * selectedColorIds.size

    KiranaCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.clothing_variants_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.clothing_variants_section_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = onOpenSizeColorManager,
                    modifier = Modifier.testTag("product_open_size_color_manager"),
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.clothing_manage_sizes_colors_short))
                }
            }

            // Size system switcher
            if (sizeSystems.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.clothing_select_size_system),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    sizeSystems.forEach { sysWithOpts ->
                        FilterChip(
                            selected = activeSystem?.system?.id == sysWithOpts.system.id,
                            onClick = { activeSystemId = sysWithOpts.system.id },
                            label = { Text(sysWithOpts.system.displayName(languageCode)) },
                            modifier = Modifier.testTag("size_system_chip_${sysWithOpts.system.code}"),
                        )
                    }
                }
            }

            // Sizes multi-select chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.clothing_select_sizes, selectedSizeIds.size),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                if (activeSystem != null) {
                    TextButton(
                        onClick = { showAddSizeDialog = true },
                        modifier = Modifier.testTag("quick_add_custom_size_button"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(stringResource(R.string.clothing_custom_size_cta))
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                activeSystem?.sizes.orEmpty().forEach { size ->
                    FilterChip(
                        selected = size.id in selectedSizeIds,
                        onClick = { onToggleSize(size.id) },
                        label = { Text(size.displayLabel(languageCode), fontWeight = FontWeight.Medium) },
                        modifier = Modifier.testTag("variant_size_chip_${size.label}"),
                    )
                }
            }

            HorizontalDivider()

            // Colours multi-select chips with live hex swatches
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.clothing_select_colors, selectedColorIds.size),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                TextButton(
                    onClick = { showAddColorDialog = true },
                    modifier = Modifier.testTag("quick_add_custom_color_button"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(stringResource(R.string.clothing_custom_color_cta))
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                colors.forEach { color ->
                    FilterChip(
                        selected = color.id in selectedColorIds,
                        onClick = { onToggleColor(color.id) },
                        leadingIcon = {
                            ColorSwatchDot(
                                hexCode = color.hexCode,
                                imageUri = color.imageUri,
                                size = 16.dp,
                            )
                        },
                        label = { Text(color.displayName(languageCode)) },
                        modifier = Modifier.testTag("variant_color_chip_${color.name}"),
                    )
                }
            }

            // Generate Combinations CTA
            Button(
                onClick = onGenerateCombinations,
                enabled = comboPreviewCount > 0,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("generate_variants_button"),
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (comboPreviewCount > 0) {
                        stringResource(R.string.clothing_generate_combinations_count, comboPreviewCount)
                    } else {
                        stringResource(R.string.clothing_generate_combinations)
                    },
                    fontWeight = FontWeight.SemiBold,
                )
            }

            // Editable generated variants
            if (variantDrafts.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.clothing_generated_variants_header, variantDrafts.size),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    TextButton(
                        onClick = onApplyDefaultPricingToAll,
                        modifier = Modifier.testTag("apply_default_prices_variants_button"),
                    ) {
                        Text(stringResource(R.string.clothing_apply_default_prices))
                    }
                }

                variantDrafts.forEachIndexed { index, draft ->
                    VariantDraftEditorCard(
                        index = index,
                        draft = draft,
                        isExistingVariant = isEditMode && draft.id != null,
                        onChange = { updated -> onUpdateDraft(index, updated) },
                        onRemove = { onRemoveDraft(index) },
                    )
                }
            }
        }
    }

    if (showAddSizeDialog && activeSystem != null) {
        QuickAddSizeDialog(
            systemName = activeSystem.system.displayName(languageCode),
            onDismiss = { showAddSizeDialog = false },
            onSave = { label, teLabel ->
                onQuickAddSize(activeSystem.system.id, label, teLabel) { res ->
                    if (res is OperationResult.Success) {
                        onToggleSize(res.data.id)
                        showAddSizeDialog = false
                    }
                }
            },
        )
    }

    if (showAddColorDialog) {
        QuickAddColorDialog(
            onDismiss = { showAddColorDialog = false },
            onSave = { name, teName, hex ->
                onQuickAddColor(name, teName, hex) { res ->
                    if (res is OperationResult.Success) {
                        onToggleColor(res.data.id)
                        showAddColorDialog = false
                    }
                }
            },
        )
    }
}

@Composable
private fun VariantDraftEditorCard(
    index: Int,
    draft: EditableVariantDraft,
    isExistingVariant: Boolean,
    onChange: (EditableVariantDraft) -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("variant_draft_card_$index"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ColorSwatchDot(hexCode = draft.colorHex, imageUri = draft.colorImageUri, size = 20.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${draft.colorName} / ${draft.sizeLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("variant_remove_btn_$index"),
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.action_delete),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft.qtyText,
                    onValueChange = { onChange(draft.copy(qtyText = it)) },
                    label = { Text(stringResource(R.string.clothing_variant_stock_label)) },
                    enabled = !isExistingVariant,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("variant_qty_input_$index"),
                )
                OutlinedTextField(
                    value = draft.minStockText,
                    onValueChange = { onChange(draft.copy(minStockText = it)) },
                    label = { Text(stringResource(R.string.clothing_variant_low_stock_short)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("variant_min_stock_input_$index"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft.purchaseText,
                    onValueChange = { onChange(draft.copy(purchaseText = it)) },
                    label = { Text(stringResource(R.string.clothing_cost_short)) },
                    prefix = { Text("₹") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("variant_cost_input_$index"),
                )
                OutlinedTextField(
                    value = draft.sellingText,
                    onValueChange = { onChange(draft.copy(sellingText = it)) },
                    label = { Text(stringResource(R.string.clothing_sell_short)) },
                    prefix = { Text("₹") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("variant_sell_input_$index"),
                )
                OutlinedTextField(
                    value = draft.mrpText,
                    onValueChange = { onChange(draft.copy(mrpText = it)) },
                    label = { Text(stringResource(R.string.clothing_mrp_short)) },
                    prefix = { Text("₹") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("variant_mrp_input_$index"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft.sku,
                    onValueChange = { onChange(draft.copy(sku = it)) },
                    label = { Text(stringResource(R.string.clothing_sku_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("variant_sku_input_$index"),
                )
                OutlinedTextField(
                    value = draft.barcode,
                    onValueChange = { onChange(draft.copy(barcode = it)) },
                    label = { Text(stringResource(R.string.product_barcode_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("variant_barcode_input_$index"),
                )
            }
        }
    }
}

@Composable
private fun QuickAddSizeDialog(
    systemName: String,
    onDismiss: () -> Unit,
    onSave: (label: String, teluguLabel: String) -> Unit,
) {
    var label by remember { mutableStateOf("") }
    var teLabel by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        title = { Text("${stringResource(R.string.clothing_add_size_dialog_title)} ($systemName)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.clothing_size_label_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_size_label_input"),
                )
                OutlinedTextField(
                    value = teLabel,
                    onValueChange = { teLabel = it },
                    label = { Text(stringResource(R.string.clothing_size_telugu_optional)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = label.isNotBlank(),
                onClick = { onSave(label.trim(), teLabel.trim()) },
                modifier = Modifier.testTag("quick_size_save_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickAddColorDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, teluguName: String, hexCode: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var teName by remember { mutableStateOf("") }
    var hexCode by remember { mutableStateOf("#2563EB") }
    val validHex = ClothingCatalogRepository.normalizeHexColor(hexCode) != null

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        title = { Text(stringResource(R.string.clothing_add_color_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.clothing_color_name_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_color_name_input"),
                )
                OutlinedTextField(
                    value = teName,
                    onValueChange = { teName = it },
                    label = { Text(stringResource(R.string.clothing_color_telugu_optional)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = hexCode,
                    onValueChange = { hexCode = it },
                    label = { Text(stringResource(R.string.clothing_color_hex_label)) },
                    leadingIcon = { ColorSwatchDot(hexCode = hexCode, size = 20.dp) },
                    isError = !validHex,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_color_hex_input"),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ClothingCatalogPresets.quickSwatchHexPalette.forEach { preset ->
                        val selected = preset.equals(hexCode.trim(), ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(parseHexColorSafe(preset))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape,
                                )
                                .clickable { hexCode = preset },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && validHex,
                onClick = { onSave(name.trim(), teName.trim(), hexCode.trim()) },
                modifier = Modifier.testTag("quick_color_save_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
