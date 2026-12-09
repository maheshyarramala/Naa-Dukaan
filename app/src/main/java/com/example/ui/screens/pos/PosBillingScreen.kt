package com.example.ui.screens.pos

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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.QuantityFormatter
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.model.ItemDiscountType
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductUnit
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.data.repository.PosPaymentSplitInput
import com.example.data.repository.SaleWithDetails
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer
import com.example.ui.viewmodel.PosCartItem
import com.example.ui.viewmodel.PosPaymentMode
import com.example.ui.viewmodel.PosScanResolution
import com.example.ui.viewmodel.PosUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PosBillingScreen(
    uiState: PosUiState,
    languageCode: String,
    scannedBarcode: String?,
    onConsumeScannedBarcode: () -> Unit,
    onLookupBarcode: suspend (String) -> ProductEntity?,
    onResolveBarcodeOrSku: (suspend (String) -> PosScanResolution)? = null,
    onBack: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenSalesHistory: () -> Unit,
    onCreateProductWithBarcode: (String) -> Unit,
    onViewReceipt: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onCategoryChange: (String?) -> Unit,
    onAddOrIncrementProduct: (ProductEntity, Long) -> Unit,
    onAddOrIncrementVariant: (ProductEntity, ProductVariantEntity, Long) -> Boolean = { _, _, _ -> false },
    onSetCartQuantity: (String, Long) -> Unit,
    onRemoveFromCart: (String) -> Unit,
    onUpdateItemPricing: (
        cartKey: String,
        manualUnitPricePaise: Long,
        discountType: ItemDiscountType,
        fixedDiscountUnitPaise: Long,
        discountPercentBps: Int,
        belowCostConfirmed: Boolean,
        zeroPriceConfirmed: Boolean,
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onResetItemPricing: (String) -> Unit = {},
    onSetDiscount: (String, Long) -> Unit,
    onSelectCustomer: (String?) -> Unit,
    onQuickAddCustomer: (
        name: String,
        mobile: String,
        address: String,
        onResult: (OperationResult<CustomerEntity>) -> Unit,
    ) -> Unit = { _, _, _, _ -> },
    onSetPaymentMode: (PosPaymentMode) -> Unit,
    onSetSplitCash: (String) -> Unit,
    onSetSplitUpi: (String) -> Unit,
    onSetSplitBank: (String) -> Unit = {},
    onSetSplitCard: (String) -> Unit,
    onSetSplitCredit: (String) -> Unit,
    onSetNotes: (String) -> Unit,
    onClearCart: () -> Unit,
    onSubmitSale: (
        stockReason: String,
        paymentSplits: List<PosPaymentSplitInput>,
        creditAmountPaise: Long,
        allowExpiredBatchOverride: Boolean,
        allowBelowCostConfirmation: Boolean,
        allowZeroPriceConfirmation: Boolean,
        onResult: (OperationResult<SaleWithDetails>) -> Unit,
    ) -> Unit,
) {
    var weightPickerProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var weightPickerInitialMilli by remember { mutableStateOf<Long?>(null) }
    var variantSelectorProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showQuickAddCustomer by remember { mutableStateOf(false) }
    var editingPriceCartKey by remember { mutableStateOf<String?>(null) }
    var unknownBarcode by remember { mutableStateOf<String?>(null) }
    var savedSaleDetails by remember { mutableStateOf<SaleWithDetails?>(null) }
    var customerMenuExpanded by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var expiredOverridePrompt by remember { mutableStateOf<FailureReason.ExpiredBatchRequiresOverride?>(null) }
    var belowCostConfirmPrompt by remember { mutableStateOf<FailureReason.BelowCostRequiresConfirmation?>(null) }
    var zeroPriceConfirmPrompt by remember { mutableStateOf<FailureReason.ZeroPriceRequiresConfirmation?>(null) }
    var pendingSplits by remember { mutableStateOf<List<PosPaymentSplitInput>>(emptyList()) }
    var pendingCreditPaise by remember { mutableStateOf(0L) }
    var pendingAllowExpired by remember { mutableStateOf(false) }
    var pendingAllowBelowCost by remember { mutableStateOf(false) }
    var pendingAllowZeroPrice by remember { mutableStateOf(false) }

    val context = LocalContext.current

    LaunchedEffect(scannedBarcode) {
        if (!scannedBarcode.isNullOrBlank()) {
            val resolver = onResolveBarcodeOrSku
            if (resolver != null) {
                when (val res = resolver(scannedBarcode)) {
                    is PosScanResolution.VariantAdded -> {
                        errorMessage = null
                    }
                    is PosScanResolution.LegacyProductAdded -> {
                        errorMessage = null
                    }
                    is PosScanResolution.ProductNeedsVariantSelection -> {
                        variantSelectorProduct = res.product
                        errorMessage = null
                    }
                    is PosScanResolution.VariantInactive -> {
                        errorMessage = context.getString(
                            R.string.p3_scan_variant_inactive,
                            res.product.displayName(languageCode),
                            res.variant.variantLabel,
                        )
                    }
                    is PosScanResolution.VariantOutOfStock -> {
                        errorMessage = context.getString(
                            R.string.p3_scan_variant_out_of_stock,
                            res.product.displayName(languageCode),
                            res.variant.variantLabel,
                        )
                    }
                    is PosScanResolution.VariantStockLimitReached -> {
                        errorMessage = context.getString(R.string.p3_variant_stock_limit_reached)
                    }
                    is PosScanResolution.ProductInactive -> {
                        errorMessage = context.getString(
                            R.string.p3_scan_product_inactive,
                            res.product.displayName(languageCode),
                        )
                    }
                    is PosScanResolution.NotFound -> {
                        unknownBarcode = res.scannedCode
                    }
                }
            } else {
                val found = onLookupBarcode(scannedBarcode)
                if (found != null) {
                    onAddOrIncrementProduct(found, QuantityFormatter.MILLI_PER_UNIT)
                    errorMessage = null
                } else {
                    unknownBarcode = scannedBarcode
                }
            }
            onConsumeScannedBarcode()
        }
    }
    val errEmptyCart = stringResource(R.string.pos_cart_empty)
    val errCustomerRequired = stringResource(R.string.error_customer_required_credit)
    val errDiscount = stringResource(R.string.pos_discount_error)
    val errDuplicate = stringResource(R.string.error_duplicate_submission)
    val errInvalidSplit = stringResource(R.string.pos_error_invalid_split)
    val errSaveBillFailed = stringResource(R.string.pos_error_save_bill_failed)
    val stockReason = stringResource(R.string.stock_move_sale)

    fun handleSubmitResult(
        res: OperationResult<SaleWithDetails>,
        splits: List<PosPaymentSplitInput>,
        creditPaise: Long,
        allowExpired: Boolean,
        allowBelowCost: Boolean,
        allowZeroPrice: Boolean,
    ) {
        when (res) {
            is OperationResult.Success -> {
                pendingAllowExpired = false
                pendingAllowBelowCost = false
                pendingAllowZeroPrice = false
                savedSaleDetails = res.data
            }
            is OperationResult.Error -> {
                when (val reason = res.reason) {
                    is FailureReason.ExpiredBatchRequiresOverride -> {
                        pendingSplits = splits
                        pendingCreditPaise = creditPaise
                        pendingAllowExpired = allowExpired
                        pendingAllowBelowCost = allowBelowCost
                        pendingAllowZeroPrice = allowZeroPrice
                        expiredOverridePrompt = reason
                    }
                    is FailureReason.BelowCostRequiresConfirmation -> {
                        pendingSplits = splits
                        pendingCreditPaise = creditPaise
                        pendingAllowExpired = allowExpired
                        pendingAllowBelowCost = allowBelowCost
                        pendingAllowZeroPrice = allowZeroPrice
                        belowCostConfirmPrompt = reason
                    }
                    is FailureReason.ZeroPriceRequiresConfirmation -> {
                        pendingSplits = splits
                        pendingCreditPaise = creditPaise
                        pendingAllowExpired = allowExpired
                        pendingAllowBelowCost = allowBelowCost
                        pendingAllowZeroPrice = allowZeroPrice
                        zeroPriceConfirmPrompt = reason
                    }
                    is FailureReason.PriceExceedsMrp -> {
                        errorMessage = context.getString(
                            R.string.p62_err_price_exceeds_mrp_item,
                            reason.productName,
                            CurrencyFormatter.formatPaise(reason.mrpPaise, true),
                        )
                    }
                    is FailureReason.MrpRequiredForManualPricing -> {
                        errorMessage = context.getString(R.string.p62_err_mrp_required_item, reason.productName)
                    }
                    is FailureReason.ItemDiscountExceedsPrice -> {
                        errorMessage = context.getString(R.string.p62_err_discount_exceeds_price)
                    }
                    is FailureReason.InsufficientStockMilli -> {
                        errorMessage = context.getString(
                            R.string.pos_error_insufficient_stock,
                            reason.productName,
                            QuantityFormatter.formatMilliUnits(reason.availableMilli),
                        )
                    }
                    FailureReason.VariantRequired -> errorMessage = context.getString(R.string.p3_error_variant_required)
                    FailureReason.VariantInactive -> errorMessage = context.getString(R.string.p3_error_variant_inactive)
                    FailureReason.VariantOutOfStock -> errorMessage = context.getString(R.string.p3_variant_stock_limit_reached)
                    FailureReason.DuplicateSubmission -> errorMessage = errDuplicate
                    FailureReason.CustomerNotFound -> errorMessage = errCustomerRequired
                    FailureReason.DiscountExceedsSubtotal -> errorMessage = errDiscount
                    else -> errorMessage = errSaveBillFailed
                }
            }
        }
    }

    val selectedCustomer = uiState.customers.find { it.customer.id == uiState.selectedCustomerId }
    val grandTotalPaise = uiState.billSummary.grandTotalPaise

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.new_sale_title),
                onBack = onBack,
                actions = {
                    if (uiState.cartItems.isNotEmpty()) {
                        TextButton(onClick = onClearCart) {
                            Text(stringResource(R.string.pos_clear_cart))
                        }
                    }
                    IconButton(
                        onClick = onOpenSalesHistory,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("pos_sales_history_button"),
                    ) {
                        Icon(Icons.Default.History, contentDescription = stringResource(R.string.sales_history_title))
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.pos_grand_total),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = CurrencyFormatter.formatPaise(grandTotalPaise, true),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Button(
                            enabled = !uiState.isSubmitting && uiState.cartItems.isNotEmpty(),
                            onClick = {
                                if (uiState.cartItems.isEmpty()) {
                                    errorMessage = errEmptyCart
                                    return@Button
                                }
                                if (uiState.discountPaise > uiState.billSummary.subtotalAfterItemDiscountsPaise) {
                                    errorMessage = errDiscount
                                    return@Button
                                }
                                val invalidItem = uiState.cartItems.firstOrNull { !it.pricing.isValid }
                                if (invalidItem != null) {
                                    val p = invalidItem.pricing
                                    errorMessage = when (p.validationIssue) {
                                        com.example.core.PosPricingEngine.ValidationIssue.EXCEEDS_MRP -> context.getString(
                                            R.string.p62_err_price_exceeds_mrp_item,
                                            invalidItem.product.displayName(languageCode),
                                            CurrencyFormatter.formatPaise(p.applicableMrpPaise ?: 0L, true),
                                        )
                                        com.example.core.PosPricingEngine.ValidationIssue.MRP_REQUIRED_FOR_INCREASE ->
                                            context.getString(R.string.p62_err_mrp_required_item, invalidItem.product.displayName(languageCode))
                                        else -> context.getString(R.string.p62_err_discount_exceeds_price)
                                    }
                                    return@Button
                                }
                                val (splits, creditPaise) = when (uiState.paymentMode) {
                                    PosPaymentMode.CASH -> (if (grandTotalPaise > 0L) listOf(
                                        PosPaymentSplitInput(PaymentMethod.CASH, grandTotalPaise)
                                    ) else emptyList()) to 0L
                                    PosPaymentMode.UPI -> (if (grandTotalPaise > 0L) listOf(
                                        PosPaymentSplitInput(PaymentMethod.UPI, grandTotalPaise)
                                    ) else emptyList()) to 0L
                                    PosPaymentMode.BANK -> (if (grandTotalPaise > 0L) listOf(
                                        PosPaymentSplitInput(PaymentMethod.BANK_TRANSFER, grandTotalPaise)
                                    ) else emptyList()) to 0L
                                    PosPaymentMode.CARD -> (if (grandTotalPaise > 0L) listOf(
                                        PosPaymentSplitInput(PaymentMethod.CARD, grandTotalPaise)
                                    ) else emptyList()) to 0L
                                    PosPaymentMode.CREDIT -> {
                                        if (grandTotalPaise > 0L && uiState.selectedCustomerId == null) {
                                            errorMessage = errCustomerRequired
                                            return@Button
                                        }
                                        emptyList<PosPaymentSplitInput>() to grandTotalPaise
                                    }
                                    PosPaymentMode.SPLIT -> {
                                        val c = CurrencyFormatter.parseRupeesToPaise(uiState.splitCashInput.ifBlank { "0" }) ?: -1L
                                        val u = CurrencyFormatter.parseRupeesToPaise(uiState.splitUpiInput.ifBlank { "0" }) ?: -1L
                                        val b = CurrencyFormatter.parseRupeesToPaise(uiState.splitBankInput.ifBlank { "0" }) ?: -1L
                                        val card = CurrencyFormatter.parseRupeesToPaise(uiState.splitCardInput.ifBlank { "0" }) ?: -1L
                                        val cred = CurrencyFormatter.parseRupeesToPaise(uiState.splitCreditInput.ifBlank { "0" }) ?: -1L
                                        if (c < 0L || u < 0L || b < 0L || card < 0L || cred < 0L) {
                                            errorMessage = errInvalidSplit
                                            return@Button
                                        }
                                        if (cred > 0L && uiState.selectedCustomerId == null) {
                                            errorMessage = errCustomerRequired
                                            return@Button
                                        }
                                        val list = buildList {
                                            if (c > 0L) add(PosPaymentSplitInput(PaymentMethod.CASH, c))
                                            if (u > 0L) add(PosPaymentSplitInput(PaymentMethod.UPI, u))
                                            if (b > 0L) add(PosPaymentSplitInput(PaymentMethod.BANK_TRANSFER, b))
                                            if (card > 0L) add(PosPaymentSplitInput(PaymentMethod.CARD, card))
                                        }
                                        val sumAll = c + u + b + card + cred
                                        if (sumAll != grandTotalPaise) {
                                            errorMessage = context.getString(
                                                R.string.pos_error_split_mismatch,
                                                CurrencyFormatter.formatPaise(sumAll, true),
                                                CurrencyFormatter.formatPaise(grandTotalPaise, true),
                                            )
                                            return@Button
                                        }
                                        list to cred
                                    }
                                }
                                errorMessage = null
                                onSubmitSale(stockReason, splits, creditPaise, false, false, false) { res ->
                                    handleSubmitResult(
                                        res = res,
                                        splits = splits,
                                        creditPaise = creditPaise,
                                        allowExpired = false,
                                        allowBelowCost = false,
                                        allowZeroPrice = false,
                                    )
                                }
                            },
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("pos_save_bill_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.pos_save_bill),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("pos_billing_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Search & Barcode Scanner
            item {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text(stringResource(R.string.pos_search_hint)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        Row {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.action_clear))
                                }
                            }
                            IconButton(
                                onClick = onOpenScanner,
                                modifier = Modifier.testTag("pos_scan_barcode_button"),
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = stringResource(R.string.cd_scan_barcode))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pos_search_input"),
                )
            }

            // Category Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = uiState.selectedCategoryId == null,
                            onClick = { onCategoryChange(null) },
                            label = { Text(stringResource(R.string.stock_filter_all)) },
                        )
                    }
                    items(uiState.categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = uiState.selectedCategoryId == cat.id,
                            onClick = {
                                onCategoryChange(if (uiState.selectedCategoryId == cat.id) null else cat.id)
                            },
                            label = { Text(cat.displayName(languageCode)) },
                        )
                    }
                }
            }

            // Product Catalog Cards (compact horizontal/vertical grid-like list capped cleanly)
            items(uiState.products.take(12), key = { "prod_${it.id}" }) { product ->
                val productVariants = uiState.variantsByProduct[product.id].orEmpty()
                val hasVariants = product.hasVariants || productVariants.isNotEmpty()
                PosProductCard(
                    product = product,
                    variantCount = productVariants.count { it.isActive },
                    languageCode = languageCode,
                    onQuickAdd = {
                        if (hasVariants) {
                            variantSelectorProduct = product
                        } else if (product.unit.supportsWeightPresets) {
                            weightPickerProduct = product
                            weightPickerInitialMilli = null
                        } else {
                            onAddOrIncrementProduct(product, QuantityFormatter.MILLI_PER_UNIT)
                        }
                        errorMessage = null
                    },
                    onOpenWeightPicker = {
                        weightPickerProduct = product
                        weightPickerInitialMilli = null
                    },
                )
            }

            // Cart Section Header
            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = stringResource(R.string.pos_cart_title, uiState.cartItems.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (uiState.cartItems.isEmpty()) {
                item {
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.pos_cart_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(uiState.cartItems, key = { "cart_${it.cartKey}" }) { item ->
                    PosCartRow(
                        item = item,
                        languageCode = languageCode,
                        onDecrement = {
                            val step = if (item.variant == null && item.product.unit.supportsWeightPresets) 250L else 1_000L
                            onSetCartQuantity(item.cartKey, item.quantityMilli - step)
                        },
                        onIncrement = {
                            val v = item.variant
                            if (v != null) {
                                val ok = onAddOrIncrementVariant(item.product, v, QuantityFormatter.MILLI_PER_UNIT)
                                if (!ok) {
                                    errorMessage = context.getString(R.string.p3_variant_stock_limit_reached)
                                } else {
                                    errorMessage = null
                                }
                            } else {
                                val step = if (item.product.unit.supportsWeightPresets) 250L else 1_000L
                                onAddOrIncrementProduct(item.product, step)
                            }
                        },
                        onEditQuantity = {
                            if (item.variant == null) {
                                weightPickerProduct = item.product
                                weightPickerInitialMilli = item.quantityMilli
                            }
                        },
                        onEditPrice = {
                            editingPriceCartKey = item.cartKey
                            errorMessage = null
                        },
                        onRemove = { onRemoveFromCart(item.cartKey) },
                    )
                }

                // Bill Summary Card
                item {
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SummaryLine(
                                label = stringResource(R.string.pos_subtotal),
                                value = CurrencyFormatter.formatPaise(uiState.billSummary.subtotalPaise, true),
                            )
                            if (uiState.billSummary.itemDiscountTotalPaise > 0L) {
                                SummaryLine(
                                    label = stringResource(R.string.p62_item_discounts_total),
                                    value = "-${CurrencyFormatter.formatPaise(uiState.billSummary.itemDiscountTotalPaise, true)}",
                                    valueColor = KiranaCreditGreen,
                                )
                            }
                            OutlinedTextField(
                                value = uiState.discountInput,
                                onValueChange = { raw ->
                                    val parsed = if (raw.isBlank()) 0L else CurrencyFormatter.parseRupeesToPaise(raw) ?: 0L
                                    onSetDiscount(raw, parsed)
                                },
                                label = { Text(stringResource(R.string.p62_bill_discount_label)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pos_discount_input"),
                                shape = RoundedCornerShape(12.dp),
                            )
                            if (uiState.billSummary.taxPaise > 0L) {
                                val taxModeTag = stringResource(
                                    if (uiState.billSummary.isTaxInclusive) R.string.p62_gst_inclusive_tag
                                    else R.string.p62_gst_exclusive_tag
                                )
                                SummaryLine(
                                    label = "${stringResource(R.string.pos_tax)} ($taxModeTag)",
                                    value = CurrencyFormatter.formatPaise(uiState.billSummary.taxPaise, true),
                                )
                            }
                            val billProfit = uiState.billSummary.estimatedProfitPaise
                            val billIsProfit = billProfit >= 0L
                            SummaryLine(
                                label = stringResource(
                                    if (billIsProfit) R.string.p62_est_bill_profit else R.string.p62_est_bill_loss
                                ),
                                value = "${if (billIsProfit) "+" else "-"}${CurrencyFormatter.formatPaise(kotlin.math.abs(billProfit), true)}",
                                valueColor = if (billIsProfit) KiranaCreditGreen else KiranaDebitRed,
                            )
                            HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.pos_grand_total),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = CurrencyFormatter.formatPaise(uiState.billSummary.grandTotalPaise, true),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }

                // Payment Section & Customer Selection
                item {
                    KiranaCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pos_payment_section"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.pos_payment_section),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val modeChips = listOf(
                                    PosPaymentMode.CASH to R.string.pos_pay_cash,
                                    PosPaymentMode.UPI to R.string.pos_pay_upi,
                                    PosPaymentMode.BANK to R.string.pos_pay_bank,
                                    PosPaymentMode.CARD to R.string.pos_pay_card,
                                    PosPaymentMode.CREDIT to R.string.pos_pay_credit,
                                    PosPaymentMode.SPLIT to R.string.pos_pay_split,
                                )
                                modeChips.forEach { (mode, labelRes) ->
                                    FilterChip(
                                        selected = uiState.paymentMode == mode,
                                        onClick = {
                                            onSetPaymentMode(mode)
                                            errorMessage = null
                                        },
                                        label = { Text(stringResource(labelRes)) },
                                        modifier = Modifier.testTag("pos_pay_${mode.name.lowercase()}"),
                                    )
                                }
                            }

                            // Customer selector + Inline Quick Add Customer button
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ExposedDropdownMenuBox(
                                    expanded = customerMenuExpanded,
                                    onExpandedChange = { customerMenuExpanded = it },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    OutlinedTextField(
                                        value = selectedCustomer?.customer?.name
                                            ?: stringResource(R.string.walk_in_customer),
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text(stringResource(R.string.sale_select_customer)) },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerMenuExpanded) },
                                        modifier = Modifier
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                            .fillMaxWidth()
                                            .testTag("pos_customer_dropdown"),
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    ExposedDropdownMenu(
                                        expanded = customerMenuExpanded,
                                        onDismissRequest = { customerMenuExpanded = false },
                                    ) {
                                        if (uiState.paymentMode != PosPaymentMode.CREDIT) {
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.walk_in_customer)) },
                                                onClick = {
                                                    onSelectCustomer(null)
                                                    customerMenuExpanded = false
                                                },
                                            )
                                        }
                                        uiState.customers.forEach { item ->
                                            DropdownMenuItem(
                                                text = { Text(item.customer.name) },
                                                onClick = {
                                                    onSelectCustomer(item.customer.id)
                                                    customerMenuExpanded = false
                                                    errorMessage = null
                                                },
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { showQuickAddCustomer = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("pos_quick_add_customer_btn"),
                                ) {
                                    Icon(
                                        Icons.Default.PersonAdd,
                                        contentDescription = stringResource(R.string.p3_quick_add_customer_title),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }

                            if (uiState.paymentMode == PosPaymentMode.SPLIT) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = uiState.splitCashInput,
                                        onValueChange = onSetSplitCash,
                                        label = { Text(stringResource(R.string.pos_pay_cash)) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pos_split_cash"),
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    OutlinedTextField(
                                        value = uiState.splitUpiInput,
                                        onValueChange = onSetSplitUpi,
                                        label = { Text(stringResource(R.string.pos_pay_upi)) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pos_split_upi"),
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = uiState.splitBankInput,
                                        onValueChange = onSetSplitBank,
                                        label = { Text(stringResource(R.string.pos_pay_bank)) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pos_split_bank"),
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    OutlinedTextField(
                                        value = uiState.splitCardInput,
                                        onValueChange = onSetSplitCard,
                                        label = { Text(stringResource(R.string.pos_pay_card)) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pos_split_card"),
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                }
                                OutlinedTextField(
                                    value = uiState.splitCreditInput,
                                    onValueChange = onSetSplitCredit,
                                    label = { Text(stringResource(R.string.pos_pay_credit)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pos_split_credit"),
                                    shape = RoundedCornerShape(12.dp),
                                )
                            }

                            OutlinedTextField(
                                value = uiState.notes,
                                onValueChange = onSetNotes,
                                label = { Text(stringResource(R.string.label_notes)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (weightPickerProduct != null) {
        val prod = weightPickerProduct!!
        WeightQuantityDialog(
            product = prod,
            languageCode = languageCode,
            initialQuantityMilli = weightPickerInitialMilli,
            onDismiss = { weightPickerProduct = null },
            onConfirm = { qtyMilli ->
                if (weightPickerInitialMilli != null) {
                    onSetCartQuantity(prod.id, qtyMilli)
                } else {
                    onAddOrIncrementProduct(prod, qtyMilli)
                }
                weightPickerProduct = null
                errorMessage = null
            },
        )
    }

    if (unknownBarcode != null) {
        val code = unknownBarcode!!
        AlertDialog(
            onDismissRequest = { unknownBarcode = null },
            title = { Text(stringResource(R.string.scanner_unknown_title)) },
            text = { Text(stringResource(R.string.scanner_unknown_desc, code)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        unknownBarcode = null
                        onCreateProductWithBarcode(code)
                    }
                ) {
                    Text(stringResource(R.string.scanner_create_product))
                }
            },
            dismissButton = {
                TextButton(onClick = { unknownBarcode = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (savedSaleDetails != null) {
        val details = savedSaleDetails!!
        AlertDialog(
            onDismissRequest = { savedSaleDetails = null },
            icon = { Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = KiranaCreditGreen) },
            title = { Text(stringResource(R.string.pos_bill_success_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${stringResource(R.string.receipt_invoice_no)}: ${details.sale.invoiceNumber}")
                    Text(
                        "${stringResource(R.string.pos_grand_total)}: ${CurrencyFormatter.formatPaise(details.sale.totalAmountPaise, true)}",
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val saleId = details.sale.id
                        savedSaleDetails = null
                        onViewReceipt(saleId)
                    },
                    modifier = Modifier.testTag("pos_generate_receipt_button"),
                ) {
                    Text(stringResource(R.string.pos_generate_receipt))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { savedSaleDetails = null },
                    modifier = Modifier.testTag("pos_new_bill_button"),
                ) {
                    Text(stringResource(R.string.pos_new_bill))
                }
            },
        )
    }

    if (variantSelectorProduct != null) {
        val prod = variantSelectorProduct!!
        val variants = uiState.variantsByProduct[prod.id].orEmpty()
        val cartQtyByVariant = uiState.cartItems
            .filter { it.variant != null }
            .associate { it.variant!!.id to it.quantityMilli }
        PosVariantSelectorDialog(
            product = prod,
            variants = variants,
            cartQtyByVariantId = cartQtyByVariant,
            languageCode = languageCode,
            onSelectVariant = { variant ->
                onAddOrIncrementVariant(prod, variant, QuantityFormatter.MILLI_PER_UNIT)
            },
            onDismiss = { variantSelectorProduct = null },
        )
    }

    if (showQuickAddCustomer) {
        PosQuickAddCustomerDialog(
            onDismiss = { showQuickAddCustomer = false },
            onCreateCustomer = { name, mobile, address, setErr ->
                onQuickAddCustomer(name, mobile, address) { res ->
                    when (res) {
                        is OperationResult.Success -> {
                            showQuickAddCustomer = false
                            errorMessage = null
                        }
                        is OperationResult.Error -> {
                            setErr(context.getString(R.string.error_generic_save_failed))
                        }
                    }
                }
            },
        )
    }

    val editingPriceItem = editingPriceCartKey?.let { key ->
        uiState.cartItems.firstOrNull { it.cartKey == key }
    }
    if (editingPriceItem != null) {
        PosItemPricingDialog(
            item = editingPriceItem,
            languageCode = languageCode,
            isTaxInclusive = uiState.isTaxInclusivePricing,
            onDismiss = { editingPriceCartKey = null },
            onReset = {
                onResetItemPricing(editingPriceItem.cartKey)
                editingPriceCartKey = null
                errorMessage = null
            },
            onSave = { manualPaise, discType, fixedDiscPaise, pctBps, belowCostOk, zeroPriceOk ->
                onUpdateItemPricing(
                    editingPriceItem.cartKey,
                    manualPaise,
                    discType,
                    fixedDiscPaise,
                    pctBps,
                    belowCostOk,
                    zeroPriceOk,
                )
                editingPriceCartKey = null
                errorMessage = null
            },
        )
    }

    if (expiredOverridePrompt != null) {
        val expiredInfo = expiredOverridePrompt!!
        val expDateStr = com.example.core.LocaleHelper.formatShortDate(expiredInfo.expiryDate, languageCode)
        AlertDialog(
            onDismissRequest = { expiredOverridePrompt = null },
            modifier = Modifier.testTag("pos_expired_override_dialog"),
            title = { Text(stringResource(R.string.pos_expired_override_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.pos_expired_override_desc,
                        expiredInfo.productName,
                        expiredInfo.batchCode.ifBlank { "BATCH" },
                        expDateStr,
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        expiredOverridePrompt = null
                        onSubmitSale(
                            stockReason,
                            pendingSplits,
                            pendingCreditPaise,
                            true,
                            pendingAllowBelowCost,
                            pendingAllowZeroPrice,
                        ) { res ->
                            handleSubmitResult(
                                res = res,
                                splits = pendingSplits,
                                creditPaise = pendingCreditPaise,
                                allowExpired = true,
                                allowBelowCost = pendingAllowBelowCost,
                                allowZeroPrice = pendingAllowZeroPrice,
                            )
                        }
                    },
                    modifier = Modifier.testTag("pos_expired_override_confirm_btn"),
                ) {
                    Text(stringResource(R.string.pos_expired_override_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { expiredOverridePrompt = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (belowCostConfirmPrompt != null) {
        val info = belowCostConfirmPrompt!!
        AlertDialog(
            onDismissRequest = { belowCostConfirmPrompt = null },
            modifier = Modifier.testTag("pos_below_cost_confirm_dialog"),
            title = { Text(stringResource(R.string.p62_below_cost_dialog_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.p62_below_cost_dialog_desc,
                        info.productName,
                        CurrencyFormatter.formatPaise(info.finalUnitPricePaise, true),
                        CurrencyFormatter.formatPaise(info.unitCostPaise, true),
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        belowCostConfirmPrompt = null
                        onSubmitSale(
                            stockReason,
                            pendingSplits,
                            pendingCreditPaise,
                            pendingAllowExpired,
                            true,
                            pendingAllowZeroPrice,
                        ) { res ->
                            handleSubmitResult(
                                res = res,
                                splits = pendingSplits,
                                creditPaise = pendingCreditPaise,
                                allowExpired = pendingAllowExpired,
                                allowBelowCost = true,
                                allowZeroPrice = pendingAllowZeroPrice,
                            )
                        }
                    },
                    modifier = Modifier.testTag("pos_below_cost_confirm_btn"),
                ) {
                    Text(stringResource(R.string.p62_confirm_sell_below_cost))
                }
            },
            dismissButton = {
                TextButton(onClick = { belowCostConfirmPrompt = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (zeroPriceConfirmPrompt != null) {
        val info = zeroPriceConfirmPrompt!!
        AlertDialog(
            onDismissRequest = { zeroPriceConfirmPrompt = null },
            modifier = Modifier.testTag("pos_zero_price_confirm_dialog"),
            title = { Text(stringResource(R.string.p62_zero_price_dialog_title)) },
            text = {
                Text(stringResource(R.string.p62_zero_price_dialog_desc, info.productName))
            },
            confirmButton = {
                Button(
                    onClick = {
                        zeroPriceConfirmPrompt = null
                        onSubmitSale(
                            stockReason,
                            pendingSplits,
                            pendingCreditPaise,
                            pendingAllowExpired,
                            pendingAllowBelowCost,
                            true,
                        ) { res ->
                            handleSubmitResult(
                                res = res,
                                splits = pendingSplits,
                                creditPaise = pendingCreditPaise,
                                allowExpired = pendingAllowExpired,
                                allowBelowCost = pendingAllowBelowCost,
                                allowZeroPrice = true,
                            )
                        }
                    },
                    modifier = Modifier.testTag("pos_zero_price_confirm_btn"),
                ) {
                    Text(stringResource(R.string.p62_confirm_zero_price))
                }
            },
            dismissButton = {
                TextButton(onClick = { zeroPriceConfirmPrompt = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun PosProductCard(
    product: ProductEntity,
    variantCount: Int = 0,
    languageCode: String,
    onQuickAdd: () -> Unit,
    onOpenWeightPicker: () -> Unit,
) {
    KiranaCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pos_product_${product.id}"),
        onClick = onQuickAdd,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (product.imageUri.isNotBlank()) {
                AsyncImage(
                    model = product.imageUri,
                    contentDescription = product.displayName(languageCode),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
            } else if (product.hasVariants || variantCount > 0) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Checkroom,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.displayName(languageCode),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${CurrencyFormatter.formatPaise(product.sellingPricePaise)}/${product.unit.shortCode}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (product.mrpPaise != null && product.mrpPaise > 0L) {
                        Text(
                            text = "${stringResource(R.string.p62_mrp_short)} ${CurrencyFormatter.formatPaise(product.mrpPaise)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusBadge(
                        text = "${QuantityFormatter.formatMilliUnits(product.availableQuantityMilli)} ${product.unit.shortCode}",
                        backgroundColor = when {
                            product.isOutOfStock -> KiranaDebitContainer
                            product.isLowStock -> KiranaWarningContainer
                            else -> KiranaCreditContainer
                        },
                        contentColor = when {
                            product.isOutOfStock -> KiranaDebitRed
                            product.isLowStock -> KiranaWarningAmber
                            else -> KiranaCreditGreen
                        },
                    )
                }
                if (variantCount > 0) {
                    Text(
                        text = stringResource(R.string.p3_variants_available_count, variantCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (variantCount == 0 && !product.hasVariants && product.unit.supportsWeightPresets) {
                    IconButton(
                        onClick = onOpenWeightPicker,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Default.Scale, contentDescription = stringResource(R.string.pos_weight_title))
                    }
                }
                OutlinedButton(
                    onClick = onQuickAdd,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("pos_add_btn_${product.id}"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        stringResource(
                            if (product.hasVariants || variantCount > 0) R.string.p3_select_size_color_short
                            else R.string.pos_add_to_cart
                        )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PosCartRow(
    item: PosCartItem,
    languageCode: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onEditQuantity: () -> Unit,
    onEditPrice: () -> Unit,
    onRemove: () -> Unit,
) {
    val p = item.pricing
    val isProfit = p.estimatedLineProfitPaise >= 0L
    val cardBg = when {
        p.isBelowCost -> KiranaDebitContainer.copy(alpha = 0.22f)
        p.isDiscounted -> KiranaCreditContainer.copy(alpha = 0.20f)
        else -> MaterialTheme.colorScheme.surface
    }

    KiranaCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pos_cart_item_${item.cartKey}"),
        containerColor = cardBg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Row 1: Product name, variant badge, qty stepper, delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.product.displayName(languageCode),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.variant != null) {
                        val v = item.variant
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 2.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(parseColorHexSafe(v.colorHex))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                            )
                            Text(
                                text = buildString {
                                    append(v.variantLabel)
                                    if (v.sku.isNotBlank()) append(" • ${v.sku}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(
                        text = "${stringResource(R.string.p62_regular_price_short)}: ${CurrencyFormatter.formatPaise(p.regularUnitPricePaise)} • ${stringResource(R.string.p62_batch_cost_short)}: ${CurrencyFormatter.formatPaise(p.actualBatchUnitCostPaise)} • ${stringResource(R.string.p62_mrp_short)}: ${
                            p.applicableMrpPaise?.let { CurrencyFormatter.formatPaise(it) }
                                ?: stringResource(R.string.p62_mrp_not_set)
                        }",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onDecrement,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = null)
                    }
                    TextButton(
                        onClick = onEditQuantity,
                        modifier = Modifier.testTag("pos_cart_qty_${item.cartKey}"),
                    ) {
                        Text(
                            text = "${QuantityFormatter.formatMilliUnits(item.quantityMilli)} ${item.product.unit.shortCode}",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    IconButton(
                        onClick = onIncrement,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                    }
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = KiranaDebitRed,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Row 2: Pricing badges (Manual price, Discount, Below-cost / Profit)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (p.manualUnitPricePaise != p.regularUnitPricePaise) {
                    StatusBadge(
                        text = "${stringResource(R.string.p62_manual_price_short)}: ${CurrencyFormatter.formatPaise(p.manualUnitPricePaise)}",
                        backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                    )
                }
                if (p.isDiscounted) {
                    val discBadge = if (p.discountType == ItemDiscountType.PERCENTAGE) {
                        "${stringResource(R.string.p62_discount_short)} ${QuantityFormatter.formatBpsAsInput(p.discountPercentBps)}% (-${CurrencyFormatter.formatPaise(p.itemDiscountLinePaise)})"
                    } else {
                        "${stringResource(R.string.p62_discount_short)} -${CurrencyFormatter.formatPaise(p.unitDiscountPaise)}/${item.product.unit.shortCode}"
                    }
                    StatusBadge(
                        text = discBadge,
                        backgroundColor = KiranaCreditContainer,
                        contentColor = KiranaCreditGreen,
                    )
                }
                if (p.isBelowCost) {
                    StatusBadge(
                        text = stringResource(R.string.p62_below_cost_badge),
                        backgroundColor = KiranaDebitContainer,
                        contentColor = KiranaDebitRed,
                    )
                }
                StatusBadge(
                    text = "${stringResource(if (isProfit) R.string.p62_profit_short else R.string.p62_loss_short)} ${if (isProfit) "+" else "-"}${CurrencyFormatter.formatPaise(kotlin.math.abs(p.estimatedLineProfitPaise))}",
                    backgroundColor = if (isProfit) KiranaCreditContainer else KiranaDebitContainer,
                    contentColor = if (isProfit) KiranaCreditGreen else KiranaDebitRed,
                )
            }

            // Row 3: Final payable price, Line total & One-tap Edit Price/Discount action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${stringResource(R.string.p62_final_price_short)}: ${CurrencyFormatter.formatPaise(p.finalUnitPricePaise, true)}/${item.product.unit.shortCode}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = CurrencyFormatter.formatPaise(item.lineSubtotalPaise, true),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                OutlinedButton(
                    onClick = onEditPrice,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("pos_cart_edit_price_${item.cartKey}"),
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.p62_edit_price_action),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeightQuantityDialog(
    product: ProductEntity,
    languageCode: String,
    initialQuantityMilli: Long?,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    var qtyText by remember {
        mutableStateOf(
            if (initialQuantityMilli != null) {
                QuantityFormatter.formatMilliUnitsAsInput(initialQuantityMilli)
            } else {
                "1"
            }
        )
    }

    val presets: List<Pair<String, Long>> = when (product.unit) {
        ProductUnit.KG -> listOf(
            "100g" to 100L,
            "250g" to 250L,
            "500g" to 500L,
            "750g" to 750L,
            "1kg" to 1_000L,
            "1.5kg" to 1_500L,
        )
        ProductUnit.LITRE -> listOf(
            "100ml" to 100L,
            "250ml" to 250L,
            "500ml" to 500L,
            "750ml" to 750L,
            "1L" to 1_000L,
            "1.5L" to 1_500L,
        )
        ProductUnit.GRAM -> listOf(
            "100g" to 100_000L,
            "250g" to 250_000L,
            "500g" to 500_000L,
            "750g" to 750_000L,
        )
        ProductUnit.ML -> listOf(
            "100ml" to 100_000L,
            "250ml" to 250_000L,
            "500ml" to 500_000L,
            "750ml" to 750_000L,
        )
        else -> listOf(
            "1" to 1_000L,
            "2" to 2_000L,
            "5" to 5_000L,
            "10" to 10_000L,
        )
    }

    val parsedMilli = QuantityFormatter.parseToMilliUnits(qtyText) ?: 0L
    val previewTotal = QuantityFormatter.calculateLineAmountPaise(product.sellingPricePaise, parsedMilli)

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        title = { Text("${product.displayName(languageCode)} • ${stringResource(R.string.pos_weight_title)}") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    presets.chunked(3).forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowPresets.forEach { (label, milli) ->
                                FilterChip(
                                    selected = parsedMilli == milli,
                                    onClick = { qtyText = QuantityFormatter.formatMilliUnitsAsInput(milli) },
                                    label = { Text(label, maxLines = 1) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("weight_preset_$label"),
                                )
                            }
                            repeat(3 - rowPresets.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text(stringResource(R.string.pos_custom_qty_label, product.unit.shortCode)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weight_custom_qty_input"),
                )
                Text(
                    text = "${stringResource(R.string.pos_grand_total)}: ${CurrencyFormatter.formatPaise(previewTotal, true)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = parsedMilli > 0L,
                onClick = { onConfirm(parsedMilli) },
                modifier = Modifier.testTag("weight_confirm_button"),
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun SummaryLine(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
        )
    }
}
