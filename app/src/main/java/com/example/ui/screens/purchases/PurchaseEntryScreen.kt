package com.example.ui.screens.purchases

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.core.QuantityFormatter
import com.example.data.local.entity.AccountWithBalance
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.entity.SupplierWithBalance
import com.example.data.local.model.PaymentMethod
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.data.repository.PurchaseWithDetails
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.screens.stock.ColorSwatchDot
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.viewmodel.PurchaseEntryDraftLine
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PurchaseEntryScreen(
    editingDetails: PurchaseWithDetails?,
    preselectedSupplierId: String?,
    suppliers: List<SupplierWithBalance>,
    products: List<ProductEntity>,
    variantsByProductId: Map<String, List<ProductVariantEntity>> = emptyMap(),
    accounts: List<AccountWithBalance>,
    languageCode: String,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onCreateNewProduct: () -> Unit,
    onQuickAddSupplier: (
        name: String,
        businessName: String,
        phone: String,
        onResult: (OperationResult<SupplierEntity>) -> Unit,
    ) -> Unit = { _, _, _, _ -> },
    onSavePurchase: (
        editingPurchaseId: String?,
        supplierId: String?,
        supplierNameFallback: String,
        supplierInvoiceNumber: String,
        lines: List<PurchaseEntryDraftLine>,
        discountPaise: Long,
        additionalChargesPaise: Long,
        paidAmountPaise: Long,
        paymentMethod: PaymentMethod,
        accountId: String?,
        notes: String,
        purchaseTimestamp: Long,
        idempotencyKey: String,
        dueDate: Long?,
        invoiceImageUri: String,
        isTaxInclusive: Boolean,
        onResult: (OperationResult<PurchaseWithDetails>) -> Unit,
    ) -> Unit,
) {
    val isEdit = editingDetails != null
    var initialized by rememberSaveable { mutableStateOf(false) }
    var selectedSupplierId by rememberSaveable { mutableStateOf(preselectedSupplierId) }
    var supplierInvoiceNo by rememberSaveable { mutableStateOf("") }
    var invoiceTimestamp by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var dueDateMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var invoiceImageUri by rememberSaveable { mutableStateOf("") }
    var isTaxInclusive by rememberSaveable { mutableStateOf(false) }
    var productSearch by rememberSaveable { mutableStateOf("") }
    var discountText by rememberSaveable { mutableStateOf("") }
    var chargesText by rememberSaveable { mutableStateOf("") }
    var paidText by rememberSaveable { mutableStateOf("") }
    var selectedAccountId by rememberSaveable { mutableStateOf(DefaultFinancialAccounts.CASH_ID) }
    var notes by rememberSaveable { mutableStateOf("") }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var showSupplierDialog by remember { mutableStateOf(false) }
    var showInvoiceDatePicker by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }
    var matrixProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var expiryPickerLineId by remember { mutableStateOf<String?>(null) }
    val submissionKey = rememberSaveable { UUID.randomUUID().toString() }

    val draftLines = remember { mutableStateListOf<PurchaseEntryDraftLine>() }
    val qtyInputs = remember { mutableStateMapOf<String, String>() }
    val rateInputs = remember { mutableStateMapOf<String, String>() }
    val discInputs = remember { mutableStateMapOf<String, String>() }

    // Zero-permission Android Photo Picker guarded for Robolectric Compose test safety
    val activityResultOwner = LocalActivityResultRegistryOwner.current
    val invoicePhotoLauncher = if (activityResultOwner != null) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            if (uri != null) {
                invoiceImageUri = uri.toString()
            }
        }
    } else null

    LaunchedEffect(editingDetails, products, variantsByProductId) {
        if (editingDetails != null && !initialized && products.isNotEmpty()) {
            val p = editingDetails.purchase
            selectedSupplierId = p.supplierId
            supplierInvoiceNo = p.supplierInvoiceNumber
            invoiceTimestamp = p.purchaseTimestamp
            dueDateMillis = p.dueDate
            invoiceImageUri = p.invoiceImageUri
            isTaxInclusive = p.isTaxInclusive
            discountText = if (p.discountPaise > 0L) CurrencyFormatter.formatPaiseAsInput(p.discountPaise) else ""
            chargesText = if (p.additionalChargesPaise > 0L) CurrencyFormatter.formatPaiseAsInput(p.additionalChargesPaise) else ""
            paidText = if (p.paidAmountPaise > 0L) CurrencyFormatter.formatPaiseAsInput(p.paidAmountPaise) else ""
            selectedAccountId = p.accountId ?: DefaultFinancialAccounts.CASH_ID
            notes = p.notes

            val productById = products.associateBy { it.id }
            val allVariantsById = variantsByProductId.values.flatten().associateBy { it.id }
            val remainingBatches = editingDetails.batches.toMutableList()
            draftLines.clear()
            editingDetails.items.forEach { item ->
                val prod = item.productId?.let { productById[it] } ?: ProductEntity(
                    id = item.productId ?: UUID.randomUUID().toString(),
                    name = item.productNameSnapshot,
                    teluguName = item.productTeluguNameSnapshot,
                    purchasePricePaise = item.purchasePricePaise,
                    sellingPricePaise = item.sellingPricePaiseSnapshot ?: item.purchasePricePaise,
                    availableQuantityMilli = 0L,
                    unit = item.unit,
                )
                val matchedVariant = item.variantId?.let { allVariantsById[it] }
                val matchedBatchIdx = remainingBatches.indexOfFirst {
                    it.productId == prod.id && it.initialQuantityMilli == item.quantityMilli
                }.takeIf { it >= 0 } ?: remainingBatches.indexOfFirst { it.productId == prod.id }
                val matchedBatch = if (matchedBatchIdx >= 0) remainingBatches.removeAt(matchedBatchIdx) else null

                val lineId = UUID.randomUUID().toString()
                draftLines.add(
                    PurchaseEntryDraftLine(
                        lineId = lineId,
                        product = prod,
                        quantityMilli = item.quantityMilli,
                        purchasePricePaise = item.purchasePricePaise,
                        discountPaise = item.discountPaise,
                        gstRateBps = item.gstRateBps,
                        batchCode = matchedBatch?.batchCode ?: "",
                        expiryDate = matchedBatch?.expiryDate,
                        variant = matchedVariant,
                        additionalCostPaise = item.additionalCostPaise,
                        mrpPaise = item.mrpPaiseSnapshot,
                        sellingPricePaise = item.sellingPricePaiseSnapshot,
                        updateVariantPricing = false,
                        supplierSku = item.supplierSkuSnapshot,
                        barcode = item.barcodeSnapshot,
                        isTaxInclusive = item.isTaxInclusive || p.isTaxInclusive,
                    )
                )
                qtyInputs[lineId] = QuantityFormatter.formatMilliUnitsAsInput(item.quantityMilli)
                rateInputs[lineId] = CurrencyFormatter.formatPaiseAsInput(item.purchasePricePaise)
                discInputs[lineId] = if (item.discountPaise > 0L) CurrencyFormatter.formatPaiseAsInput(item.discountPaise) else ""
            }
            initialized = true
        }
    }

    // Keep draft lines synchronized when user switches Tax Exclusive <-> Tax Inclusive
    fun updateTaxMode(inclusive: Boolean) {
        isTaxInclusive = inclusive
        for (i in draftLines.indices) {
            draftLines[i] = draftLines[i].copy(isTaxInclusive = inclusive)
        }
    }

    val selectedSupplier = suppliers.firstOrNull { it.supplier.id == selectedSupplierId }
    val selectedAccount = accounts.firstOrNull { it.account.id == selectedAccountId } ?: accounts.firstOrNull()

    val matchingProducts = remember(products, variantsByProductId, productSearch) {
        val q = productSearch.trim().lowercase()
        if (q.isBlank()) products.take(12)
        else products.filter { p ->
            val pVars = variantsByProductId[p.id].orEmpty()
            p.name.lowercase().contains(q) ||
                p.teluguName.lowercase().contains(q) ||
                p.englishName.lowercase().contains(q) ||
                p.brand.lowercase().contains(q) ||
                p.sku.lowercase().contains(q) ||
                p.barcode.lowercase().contains(q) ||
                pVars.any { v ->
                    v.sku.lowercase().contains(q) ||
                        v.barcode.lowercase().contains(q) ||
                        v.sizeLabel.lowercase().contains(q) ||
                        v.colorName.lowercase().contains(q)
                }
        }.take(15)
    }

    val subtotalPaise = draftLines.sumOf { it.lineNetBeforeTaxPaise }
    val taxPaise = draftLines.sumOf { it.lineTaxPaise }
    val totalQtyMilli = draftLines.sumOf { it.quantityMilli }
    val discountPaise = CurrencyFormatter.parseRupeesToPaise(discountText.ifBlank { "0" }) ?: 0L
    val chargesPaise = CurrencyFormatter.parseRupeesToPaise(chargesText.ifBlank { "0" }) ?: 0L
    val grandTotalPaise = (subtotalPaise + taxPaise - discountPaise + chargesPaise).coerceAtLeast(0L)
    val paidPaise = CurrencyFormatter.parseRupeesToPaise(paidText.ifBlank { "0" }) ?: 0L
    val duePaise = (grandTotalPaise - paidPaise).coerceAtLeast(0L)

    val walkInSupplierLabel = stringResource(R.string.purchase_walkin_supplier)
    val errNoItems = stringResource(R.string.error_purchase_no_items)
    val errPaidExceeds = stringResource(R.string.error_purchase_paid_exceeds_total)
    val errInvalidAmt = stringResource(R.string.error_invalid_amount)
    val errInvalidQty = stringResource(R.string.error_invalid_quantity)
    val errDuplicate = stringResource(R.string.error_duplicate_submission)
    val errSupplierReq = stringResource(R.string.purchase_supplier_required_for_credit)

    fun addLegacyProductLine(product: ProductEntity) {
        val existingIdx = draftLines.indexOfFirst { it.product.id == product.id && it.variant == null }
        if (existingIdx >= 0) {
            val existing = draftLines[existingIdx]
            val newQty = existing.quantityMilli + 1_000L
            draftLines[existingIdx] = existing.copy(quantityMilli = newQty)
            qtyInputs[existing.lineId] = QuantityFormatter.formatMilliUnitsAsInput(newQty)
        } else {
            val lineId = UUID.randomUUID().toString()
            val buyPrice = product.purchasePricePaise.takeIf { it > 0L } ?: product.sellingPricePaise
            draftLines.add(
                PurchaseEntryDraftLine(
                    lineId = lineId,
                    product = product,
                    quantityMilli = 1_000L,
                    purchasePricePaise = buyPrice,
                    discountPaise = 0L,
                    gstRateBps = product.gstRateBps,
                    mrpPaise = product.mrpPaise,
                    sellingPricePaise = product.sellingPricePaise,
                    isTaxInclusive = isTaxInclusive,
                )
            )
            qtyInputs[lineId] = "1"
            rateInputs[lineId] = CurrencyFormatter.formatPaiseAsInput(buyPrice)
            discInputs[lineId] = ""
        }
        errorMessage = null
    }

    fun onPickProduct(product: ProductEntity) {
        val productVariants = variantsByProductId[product.id].orEmpty().filter { it.isActive }
        if (productVariants.isNotEmpty()) {
            matrixProduct = product
        } else {
            addLegacyProductLine(product)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KiranaTopBar(
                title = stringResource(if (isEdit) R.string.purchase_edit_title else R.string.purchase_new_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("purchase_entry_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Supplier Picker Card
            item {
                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("purchase_supplier_picker"),
                    onClick = { showSupplierDialog = true },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.purchase_select_supplier),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = selectedSupplier?.supplier?.name ?: walkInSupplierLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            selectedSupplier?.supplier?.businessName?.takeIf { it.isNotBlank() }?.let { biz ->
                                Text(
                                    text = biz,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (selectedSupplier != null) {
                            Text(
                                text = CurrencyFormatter.formatPaise(selectedSupplier.outstandingBalancePaise),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // Invoice Number + Invoice Date & Optional Due Date + Tax Mode + Attachment
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = supplierInvoiceNo,
                            onValueChange = { supplierInvoiceNo = it },
                            label = { Text(stringResource(R.string.purchase_supplier_invoice)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("purchase_invoice_no_input"),
                            shape = RoundedCornerShape(12.dp),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { showInvoiceDatePicker = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("purchase_invoice_date_button"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.purchase_invoice_date_label),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                    Text(
                                        text = LocaleHelper.formatShortDate(invoiceTimestamp, languageCode),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { showDueDatePicker = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("purchase_due_date_button"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.purchase_due_date_label),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                    Text(
                                        text = dueDateMillis?.let { LocaleHelper.formatShortDate(it, languageCode) }
                                            ?: stringResource(R.string.purchase_due_date_optional),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (dueDateMillis != null) {
                                    IconButton(
                                        onClick = { dueDateMillis = null },
                                        modifier = Modifier.size(24.dp),
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear), modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }

                        // Tax Mode Selector (Exclusive vs Inclusive)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilterChip(
                                selected = !isTaxInclusive,
                                onClick = { updateTaxMode(false) },
                                label = { Text(stringResource(R.string.purchase_tax_exclusive)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("purchase_tax_exclusive_chip"),
                            )
                            FilterChip(
                                selected = isTaxInclusive,
                                onClick = { updateTaxMode(true) },
                                label = { Text(stringResource(R.string.purchase_tax_inclusive)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("purchase_tax_inclusive_chip"),
                            )
                        }

                        // Optional Invoice Attachment via zero-permission Photo Picker
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = {
                                    invoicePhotoLauncher?.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("purchase_attach_invoice_button"),
                            ) {
                                Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (invoiceImageUri.isBlank()) {
                                        stringResource(R.string.purchase_attach_invoice)
                                    } else {
                                        stringResource(R.string.purchase_change_invoice_photo)
                                    }
                                )
                            }
                            if (invoiceImageUri.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Image(
                                        painter = rememberAsyncImagePainter(model = invoiceImageUri),
                                        contentDescription = stringResource(R.string.purchase_invoice_attachment_label),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                    )
                                    IconButton(
                                        onClick = { invoiceImageUri = "" },
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Product Search & Picker
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = productSearch,
                        onValueChange = { productSearch = it },
                        placeholder = { Text(stringResource(R.string.purchase_add_product_hint)) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("purchase_product_search_input"),
                        shape = RoundedCornerShape(14.dp),
                    )
                    OutlinedButton(
                        onClick = onCreateNewProduct,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("purchase_new_product_button"),
                    ) {
                        Text(stringResource(R.string.purchase_create_new_product))
                    }
                }
            }

            if (matchingProducts.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(matchingProducts, key = { it.id }) { prod ->
                            val variantCount = variantsByProductId[prod.id].orEmpty().count { it.isActive }
                            FilterChip(
                                selected = draftLines.any { it.product.id == prod.id },
                                onClick = { onPickProduct(prod) },
                                leadingIcon = {
                                    Icon(
                                        if (variantCount > 0) Icons.Default.GridView else Icons.Default.Add,
                                        contentDescription = null,
                                    )
                                },
                                label = {
                                    val labelSuffix = if (variantCount > 0) {
                                        stringResource(R.string.clothing_variants_count_badge, variantCount)
                                    } else {
                                        CurrencyFormatter.formatPaise(prod.purchasePricePaise)
                                    }
                                    Text(
                                        "${prod.displayName(languageCode)} ($labelSuffix)",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag("purchase_pick_product_${prod.id}"),
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.purchase_items_title, draftLines.size),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (totalQtyMilli > 0L) {
                        StatusBadge(
                            text = stringResource(
                                R.string.purchase_total_qty_badge,
                                QuantityFormatter.formatMilliUnits(totalQtyMilli),
                            ),
                            backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            if (draftLines.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.GridView,
                        title = stringResource(R.string.purchase_items_empty),
                        description = stringResource(R.string.purchase_items_empty_clothing_hint),
                    )
                }
            } else {
                items(draftLines, key = { it.lineId }) { line ->
                    val idx = draftLines.indexOfFirst { it.lineId == line.lineId }
                    val tagSuffix = line.variant?.id ?: line.product.id
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = line.product.displayName(languageCode),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (line.variant != null) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            ColorSwatchDot(hexCode = line.variant.colorHex, size = 13.dp)
                                            StatusBadge(
                                                text = line.variant.variantLabel,
                                                backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                            if (line.variant.sku.isNotBlank()) {
                                                Text(
                                                    text = line.variant.sku,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = CurrencyFormatter.formatPaise(line.lineTotalPaise),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                IconButton(
                                    onClick = {
                                        if (idx >= 0) draftLines.removeAt(idx)
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = stringResource(R.string.action_delete))
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = qtyInputs[line.lineId] ?: "",
                                    onValueChange = { txt ->
                                        qtyInputs[line.lineId] = txt
                                        val q = QuantityFormatter.parseToMilliUnits(txt)
                                        if (q != null && q >= 0L && idx >= 0) {
                                            draftLines[idx] = draftLines[idx].copy(quantityMilli = q)
                                        }
                                        errorMessage = null
                                    },
                                    label = { Text(stringResource(R.string.purchase_line_qty, line.product.unit.shortCode)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("purchase_line_qty_$tagSuffix"),
                                    shape = RoundedCornerShape(10.dp),
                                )
                                OutlinedTextField(
                                    value = rateInputs[line.lineId] ?: "",
                                    onValueChange = { txt ->
                                        rateInputs[line.lineId] = txt
                                        val r = CurrencyFormatter.parseRupeesToPaise(txt.ifBlank { "0" })
                                        if (r != null && r >= 0L && idx >= 0) {
                                            draftLines[idx] = draftLines[idx].copy(purchasePricePaise = r)
                                        }
                                        errorMessage = null
                                    },
                                    label = { Text(stringResource(R.string.purchase_line_rate)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("purchase_line_rate_$tagSuffix"),
                                    shape = RoundedCornerShape(10.dp),
                                )
                                OutlinedTextField(
                                    value = discInputs[line.lineId] ?: "",
                                    onValueChange = { txt ->
                                        discInputs[line.lineId] = txt
                                        val d = CurrencyFormatter.parseRupeesToPaise(txt.ifBlank { "0" })
                                        if (d != null && d >= 0L && idx >= 0) {
                                            draftLines[idx] = draftLines[idx].copy(discountPaise = d)
                                        }
                                    },
                                    label = { Text(stringResource(R.string.purchase_line_discount)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(0.9f),
                                    shape = RoundedCornerShape(10.dp),
                                )
                            }

                            if (line.variant != null) {
                                // Clothing variant details summary + quick re-open matrix button
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = buildString {
                                            line.mrpPaise?.let { append("${stringResource(R.string.clothing_mrp_short)}: ${CurrencyFormatter.formatPaise(it)}") }
                                            line.sellingPricePaise?.let {
                                                if (isNotEmpty()) append(" • ")
                                                append("${stringResource(R.string.clothing_selling_price_short)}: ${CurrencyFormatter.formatPaise(it)}")
                                            }
                                            if (line.additionalCostPaise > 0L) {
                                                if (isNotEmpty()) append(" • ")
                                                append("+${CurrencyFormatter.formatPaise(line.additionalCostPaise)}")
                                            }
                                            if (line.gstRateBps > 0) {
                                                if (isNotEmpty()) append(" • ")
                                                append("GST ${QuantityFormatter.formatGstRate(line.gstRateBps)}")
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        onClick = { matrixProduct = line.product },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text(stringResource(R.string.purchase_matrix_edit_cta))
                                    }
                                }
                            } else {
                                // Legacy non-variant batch/expiry fields preserved for backward compatibility
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedTextField(
                                        value = line.batchCode,
                                        onValueChange = { code ->
                                            if (idx >= 0) {
                                                draftLines[idx] = draftLines[idx].copy(batchCode = code)
                                            }
                                        },
                                        label = { Text(stringResource(R.string.batch_code_optional_label)) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("purchase_line_batch_${line.product.id}"),
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                    OutlinedButton(
                                        onClick = { expiryPickerLineId = line.lineId },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("purchase_line_pick_expiry_${line.product.id}"),
                                    ) {
                                        Icon(Icons.Default.CalendarMonth, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = line.expiryDate?.let {
                                                LocaleHelper.formatShortDate(it, languageCode)
                                            } ?: stringResource(R.string.batch_pick_expiry_date),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                }
                                val todayStartMs = remember { LocaleHelper.startOfTodayMillis() }
                                val isPastExpiry = line.expiryDate != null && line.expiryDate < todayStartMs
                                if (isPastExpiry) {
                                    Text(
                                        text = stringResource(R.string.batch_expiry_past_warning),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = KiranaDebitRed,
                                        modifier = Modifier.testTag("purchase_line_past_expiry_warn_${line.product.id}"),
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    val dayMs = 86_400_000L
                                    FilterChip(
                                        selected = line.expiryDate == null,
                                        onClick = {
                                            if (idx >= 0) draftLines[idx] = draftLines[idx].copy(expiryDate = null)
                                        },
                                        label = { Text(stringResource(R.string.batch_no_expiry)) },
                                    )
                                    listOf(
                                        30 to R.string.batch_expiry_30d,
                                        90 to R.string.batch_expiry_90d,
                                        180 to R.string.batch_expiry_180d,
                                    ).forEach { (days, res) ->
                                        val targetMs = todayStartMs + days.toLong() * dayMs
                                        val isPresetSelected = line.expiryDate != null &&
                                            kotlin.math.abs(line.expiryDate - targetMs) < dayMs
                                        FilterChip(
                                            selected = isPresetSelected,
                                            onClick = {
                                                if (idx >= 0) {
                                                    draftLines[idx] = draftLines[idx].copy(expiryDate = targetMs)
                                                }
                                            },
                                            label = { Text(stringResource(res)) },
                                            modifier = Modifier.testTag("purchase_line_expiry_${days}d_${line.product.id}"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bill Summary, Charges, Payment & Notes Card
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = discountText,
                                onValueChange = { discountText = it },
                                label = { Text(stringResource(R.string.pos_discount)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                            )
                            OutlinedTextField(
                                value = chargesText,
                                onValueChange = { chargesText = it },
                                label = { Text(stringResource(R.string.purchase_additional_charges)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                            )
                        }

                        HorizontalDivider()

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.pos_subtotal))
                            Text(CurrencyFormatter.formatPaise(subtotalPaise))
                        }
                        if (taxPaise > 0L) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    if (isTaxInclusive) {
                                        "${stringResource(R.string.pos_tax)} (${stringResource(R.string.purchase_tax_inclusive_short)})"
                                    } else stringResource(R.string.pos_tax)
                                )
                                Text(CurrencyFormatter.formatPaise(taxPaise))
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.pos_grand_total), fontWeight = FontWeight.Bold)
                            Text(
                                text = CurrencyFormatter.formatPaise(grandTotalPaise),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        OutlinedTextField(
                            value = paidText,
                            onValueChange = { paidText = it; errorMessage = null },
                            label = { Text(stringResource(R.string.purchase_paid_amount)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("purchase_paid_input"),
                            shape = RoundedCornerShape(12.dp),
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = paidPaise == grandTotalPaise && grandTotalPaise > 0L,
                                onClick = { paidText = CurrencyFormatter.formatPaiseAsInput(grandTotalPaise) },
                                label = {
                                    Text(
                                        stringResource(
                                            R.string.purchase_pay_full_chip,
                                            CurrencyFormatter.formatPaise(grandTotalPaise),
                                        )
                                    )
                                },
                            )
                            FilterChip(
                                selected = paidPaise == 0L,
                                onClick = { paidText = "0" },
                                label = { Text(stringResource(R.string.purchase_pay_zero_chip)) },
                            )
                        }

                        if (paidPaise > 0L) {
                            Text(
                                text = stringResource(R.string.accounts_select_label),
                                style = MaterialTheme.typography.labelMedium,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(accounts, key = { it.account.id }) { ab ->
                                    FilterChip(
                                        selected = selectedAccount?.account?.id == ab.account.id,
                                        onClick = { selectedAccountId = ab.account.id },
                                        label = { Text(ab.account.displayName(languageCode)) },
                                    )
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.purchase_balance_due))
                            Text(
                                text = CurrencyFormatter.formatPaise(duePaise),
                                fontWeight = FontWeight.Bold,
                                color = if (duePaise > 0L) KiranaDebitRed else KiranaCreditGreen,
                            )
                        }

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text(stringResource(R.string.label_notes)) },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                        )
                    }
                }
            }

            if (errorMessage != null) {
                item {
                    KiranaCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Text(
                            text = errorMessage!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        if (draftLines.isEmpty()) {
                            errorMessage = errNoItems
                            return@Button
                        }
                        if (draftLines.any { it.quantityMilli <= 0L }) {
                            errorMessage = errInvalidQty
                            return@Button
                        }
                        val paidParsed = CurrencyFormatter.parseRupeesToPaise(paidText.ifBlank { "0" })
                        if (paidParsed == null || paidParsed < 0L) {
                            errorMessage = errInvalidAmt
                            return@Button
                        }
                        if (paidParsed > grandTotalPaise) {
                            errorMessage = errPaidExceeds
                            return@Button
                        }
                        if (grandTotalPaise - paidParsed > 0L && selectedSupplier == null) {
                            errorMessage = errSupplierReq
                            return@Button
                        }
                        val acct = selectedAccount
                        val method = if (paidParsed > 0L) {
                            acct?.account?.preferredPaymentMethod() ?: PaymentMethod.CASH
                        } else PaymentMethod.NONE

                        onSavePurchase(
                            editingDetails?.purchase?.id,
                            selectedSupplier?.supplier?.id,
                            selectedSupplier?.supplier?.name ?: walkInSupplierLabel,
                            supplierInvoiceNo,
                            draftLines.toList(),
                            discountPaise,
                            chargesPaise,
                            paidParsed,
                            method,
                            if (paidParsed > 0L) acct?.account?.id ?: DefaultFinancialAccounts.CASH_ID else null,
                            notes,
                            invoiceTimestamp,
                            submissionKey,
                            dueDateMillis,
                            invoiceImageUri,
                            isTaxInclusive,
                        ) { res ->
                            when (res) {
                                is OperationResult.Success -> onBack()
                                is OperationResult.Error -> {
                                    errorMessage = when (res.reason) {
                                        FailureReason.PaymentExceedsPurchaseTotal -> errPaidExceeds
                                        FailureReason.DuplicateSubmission -> errDuplicate
                                        FailureReason.SupplierNotFound -> errSupplierReq
                                        is FailureReason.DependentTransactionsExist -> res.reason.detail
                                        else -> errInvalidAmt
                                    }
                                }
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_purchase_button"),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(stringResource(R.string.purchase_save_cta), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }

    // Clothing Size × Colour Bulk Purchase Matrix Dialog
    matrixProduct?.let { targetProduct ->
        val prodVariants = variantsByProductId[targetProduct.id].orEmpty()
        val existingForProduct = draftLines.filter { it.product.id == targetProduct.id }
        ClothingPurchaseMatrixDialog(
            product = targetProduct,
            variants = prodVariants,
            existingLines = existingForProduct,
            isTaxInclusive = isTaxInclusive,
            languageCode = languageCode,
            onDismiss = { matrixProduct = null },
            onConfirm = { newProductLines ->
                // Replace all existing variant lines for this product with the newly confirmed matrix entries
                draftLines.removeAll { it.product.id == targetProduct.id }
                newProductLines.forEach { newLine ->
                    draftLines.add(newLine)
                    qtyInputs[newLine.lineId] = QuantityFormatter.formatMilliUnitsAsInput(newLine.quantityMilli)
                    rateInputs[newLine.lineId] = CurrencyFormatter.formatPaiseAsInput(newLine.purchasePricePaise)
                    discInputs[newLine.lineId] = if (newLine.discountPaise > 0L) {
                        CurrencyFormatter.formatPaiseAsInput(newLine.discountPaise)
                    } else ""
                }
                errorMessage = null
                matrixProduct = null
            },
        )
    }

    // Supplier Picker + Inline Quick Add Supplier Dialog
    if (showSupplierDialog) {
        var showCreateSupplierForm by remember { mutableStateOf(false) }
        var newSupName by remember { mutableStateOf("") }
        var newSupBiz by remember { mutableStateOf("") }
        var newSupPhone by remember { mutableStateOf("") }
        var newSupErr by remember { mutableStateOf<String?>(null) }
        val errNameRequired = stringResource(R.string.error_name_required)

        Dialog(
            onDismissRequest = { showSupplierDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.supplier_payment_choose_supplier),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        TextButton(
                            onClick = { showCreateSupplierForm = !showCreateSupplierForm; newSupErr = null },
                            modifier = Modifier.testTag("purchase_quick_add_supplier_button"),
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.suppliers_add_title))
                        }
                    }

                    if (showCreateSupplierForm) {
                        OutlinedTextField(
                            value = newSupName,
                            onValueChange = { newSupName = it; newSupErr = null },
                            label = { Text(stringResource(R.string.supplier_name_label)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("purchase_new_supplier_name_input"),
                            shape = RoundedCornerShape(10.dp),
                        )
                        OutlinedTextField(
                            value = newSupBiz,
                            onValueChange = { newSupBiz = it },
                            label = { Text(stringResource(R.string.supplier_business_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                        )
                        OutlinedTextField(
                            value = newSupPhone,
                            onValueChange = { newSupPhone = it },
                            label = { Text(stringResource(R.string.customer_mobile_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                        )
                        if (newSupErr != null) {
                            Text(newSupErr!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = { showCreateSupplierForm = false }) {
                                Text(stringResource(R.string.action_cancel))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (newSupName.isBlank()) {
                                        newSupErr = errNameRequired
                                        return@Button
                                    }
                                    onQuickAddSupplier(newSupName, newSupBiz, newSupPhone) { res ->
                                        when (res) {
                                            is OperationResult.Success -> {
                                                selectedSupplierId = res.data.id
                                                showCreateSupplierForm = false
                                                showSupplierDialog = false
                                            }
                                            is OperationResult.Error -> {
                                                newSupErr = errNameRequired
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("purchase_new_supplier_save_button"),
                            ) {
                                Text(stringResource(R.string.action_save))
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item {
                                KiranaCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    containerColor = if (selectedSupplierId == null) KiranaCreditContainer else MaterialTheme.colorScheme.surface,
                                    onClick = {
                                        selectedSupplierId = null
                                        showSupplierDialog = false
                                    },
                                ) {
                                    Text(
                                        text = walkInSupplierLabel,
                                        modifier = Modifier.padding(12.dp),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            items(suppliers, key = { it.supplier.id }) { s ->
                                KiranaCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    containerColor = if (selectedSupplierId == s.supplier.id) KiranaCreditContainer else MaterialTheme.colorScheme.surface,
                                    onClick = {
                                        selectedSupplierId = s.supplier.id
                                        showSupplierDialog = false
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(s.supplier.name, fontWeight = FontWeight.SemiBold)
                                        Text(CurrencyFormatter.formatPaise(s.outstandingBalancePaise))
                                    }
                                }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { showSupplierDialog = false }) {
                                Text(stringResource(R.string.action_close))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInvoiceDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = invoiceTimestamp)
        DatePickerDialog(
            onDismissRequest = { showInvoiceDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { invoiceTimestamp = it }
                        showInvoiceDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showInvoiceDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDueDatePicker) {
        val initialDue = dueDateMillis ?: (invoiceTimestamp + 30L * 86_400_000L)
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialDue)
        DatePickerDialog(
            onDismissRequest = { showDueDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dueDateMillis = datePickerState.selectedDateMillis
                        showDueDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDueDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (expiryPickerLineId != null) {
        val targetLineIdx = draftLines.indexOfFirst { it.lineId == expiryPickerLineId }
        val initialMillis = draftLines.getOrNull(targetLineIdx)?.expiryDate
            ?: (LocaleHelper.startOfTodayMillis() + 30L * 86_400_000L)
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { expiryPickerLineId = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = datePickerState.selectedDateMillis
                        if (picked != null && targetLineIdx >= 0 && targetLineIdx < draftLines.size) {
                            draftLines[targetLineIdx] = draftLines[targetLineIdx].copy(expiryDate = picked)
                        }
                        expiryPickerLineId = null
                    },
                    modifier = Modifier.testTag("purchase_expiry_picker_confirm"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { expiryPickerLineId = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
