package com.example.ui.screens.transactions

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.data.repository.FailureReason
import com.example.data.repository.TransactionDisplayStatus
import com.example.data.repository.UnifiedTransactionSummary
import com.example.data.repository.UnifiedTransactionType
import com.example.ui.components.KiranaCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalKiranaColors

@StringRes
fun UnifiedTransactionType.labelRes(): Int = when (this) {
    UnifiedTransactionType.SALE -> R.string.p61_type_sale
    UnifiedTransactionType.SALES_RETURN -> R.string.p61_type_sales_return
    UnifiedTransactionType.PURCHASE -> R.string.p61_type_purchase
    UnifiedTransactionType.PURCHASE_RETURN -> R.string.p61_type_purchase_return
    UnifiedTransactionType.CUSTOMER_PAYMENT -> R.string.p61_type_customer_payment
    UnifiedTransactionType.CUSTOMER_UDHAAR -> R.string.p61_type_customer_udhaar
    UnifiedTransactionType.SUPPLIER_PAYMENT -> R.string.p61_type_supplier_payment
    UnifiedTransactionType.EXPENSE -> R.string.p61_type_expense
    UnifiedTransactionType.ACCOUNT_TRANSFER -> R.string.p61_type_transfer
    UnifiedTransactionType.STOCK_ADJUSTMENT -> R.string.p61_type_stock_adjustment
}

fun UnifiedTransactionType.iconVector(): ImageVector = when (this) {
    UnifiedTransactionType.SALE -> Icons.Default.ShoppingBag
    UnifiedTransactionType.SALES_RETURN -> Icons.AutoMirrored.Filled.AssignmentReturn
    UnifiedTransactionType.PURCHASE -> Icons.Default.LocalShipping
    UnifiedTransactionType.PURCHASE_RETURN -> Icons.AutoMirrored.Filled.AssignmentReturn
    UnifiedTransactionType.CUSTOMER_PAYMENT -> Icons.Default.Payments
    UnifiedTransactionType.CUSTOMER_UDHAAR -> Icons.AutoMirrored.Filled.ReceiptLong
    UnifiedTransactionType.SUPPLIER_PAYMENT -> Icons.Default.Payments
    UnifiedTransactionType.EXPENSE -> Icons.Default.Receipt
    UnifiedTransactionType.ACCOUNT_TRANSFER -> Icons.Default.CompareArrows
    UnifiedTransactionType.STOCK_ADJUSTMENT -> Icons.Default.Inventory2
}

@StringRes
fun TransactionDisplayStatus.labelRes(): Int = when (this) {
    TransactionDisplayStatus.ACTIVE -> R.string.p61_status_active
    TransactionDisplayStatus.PARTIAL_RETURN -> R.string.p61_status_partial_return
    TransactionDisplayStatus.FULL_RETURN -> R.string.p61_status_full_return
    TransactionDisplayStatus.CANCELLED -> R.string.p61_status_cancelled
    TransactionDisplayStatus.REVERSED -> R.string.p61_status_reversed
}

@Composable
fun TransactionStatusPill(status: TransactionDisplayStatus) {
    val semantic = LocalKiranaColors.current
    val (bg, fg) = when (status) {
        TransactionDisplayStatus.ACTIVE -> semantic.creditBg to semantic.creditFg
        TransactionDisplayStatus.PARTIAL_RETURN -> semantic.warningBg to semantic.warningFg
        TransactionDisplayStatus.FULL_RETURN -> semantic.warningBg to semantic.warningFg
        TransactionDisplayStatus.CANCELLED -> semantic.debitBg to semantic.debitFg
        TransactionDisplayStatus.REVERSED -> semantic.debitBg to semantic.debitFg
    }
    StatusBadge(
        text = stringResource(status.labelRes()),
        backgroundColor = bg,
        contentColor = fg,
    )
}

@Composable
fun UnifiedTransactionRowCard(
    item: UnifiedTransactionSummary,
    languageCode: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rowTestTag: String? = null,
) {
    val semantic = LocalKiranaColors.current
    val (bg, fg) = when (item.type) {
        UnifiedTransactionType.SALE,
        UnifiedTransactionType.CUSTOMER_PAYMENT,
        UnifiedTransactionType.PURCHASE_RETURN,
        -> semantic.creditBg to semantic.creditFg

        UnifiedTransactionType.EXPENSE,
        UnifiedTransactionType.PURCHASE,
        UnifiedTransactionType.SUPPLIER_PAYMENT,
        UnifiedTransactionType.SALES_RETURN,
        -> semantic.debitBg to semantic.debitFg

        UnifiedTransactionType.CUSTOMER_UDHAAR -> semantic.warningBg to semantic.warningFg
        UnifiedTransactionType.ACCOUNT_TRANSFER,
        UnifiedTransactionType.STOCK_ADJUSTMENT,
        -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }

    val isVoided = item.status == TransactionDisplayStatus.CANCELLED ||
        item.status == TransactionDisplayStatus.REVERSED

    val amountPrefix = when (item.isInflow) {
        true -> "+"
        false -> "-"
        null -> ""
    }
    val amountColor: Color = when {
        isVoided -> MaterialTheme.colorScheme.onSurfaceVariant
        item.isInflow == true -> semantic.creditFg
        item.isInflow == false -> semantic.debitFg
        else -> MaterialTheme.colorScheme.onSurface
    }

    val cardModifier = if (rowTestTag != null) {
        modifier.fillMaxWidth().testTag(rowTestTag)
    } else {
        modifier.fillMaxWidth()
    }

    KiranaCard(
        modifier = cardModifier,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = item.type.iconVector(),
                    contentDescription = stringResource(item.type.labelRes()),
                    tint = fg,
                    modifier = Modifier.size(21.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.title.ifBlank { stringResource(item.type.labelRes()) },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.status != TransactionDisplayStatus.ACTIVE) {
                        TransactionStatusPill(item.status)
                    }
                }
                val metaParts = buildList {
                    add(stringResource(item.type.labelRes()))
                    if (item.referenceNumber.isNotBlank()) add(item.referenceNumber)
                    if (item.subtitle.isNotBlank() && item.subtitle != item.title && item.subtitle != item.referenceNumber) {
                        add(item.subtitle)
                    }
                }
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = LocaleHelper.formatDateTime(item.timestamp, languageCode),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                val primaryValue = if (item.type == UnifiedTransactionType.STOCK_ADJUSTMENT && item.quantityBadge.isNotBlank()) {
                    item.quantityBadge
                } else {
                    "$amountPrefix${CurrencyFormatter.formatPaise(item.amountPaise)}"
                }
                Text(
                    text = primaryValue,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = amountColor,
                    textDecoration = if (isVoided) TextDecoration.LineThrough else TextDecoration.None,
                )
                if (item.accountName.isNotBlank()) {
                    Text(
                        text = item.accountName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun failureReasonMessage(reason: FailureReason): String = when (reason) {
    is FailureReason.DependentTransactionsExist -> reason.detail
    FailureReason.MissingReason -> stringResource(R.string.p61_err_reason_required)
    FailureReason.AlreadyReversed, FailureReason.SaleAlreadyCancelled, FailureReason.PurchaseAlreadyCancelled ->
        stringResource(R.string.p61_err_already_cancelled)
    FailureReason.InvalidAmount -> stringResource(R.string.error_invalid_amount)
    FailureReason.EmptyName -> stringResource(R.string.error_name_required)
    FailureReason.SameAccountTransfer -> stringResource(R.string.p61_err_same_account)
    FailureReason.DefaultCategoryProtected -> stringResource(R.string.p61_cat_default_protected)
    FailureReason.CategoryInUse -> stringResource(R.string.p61_cat_in_use_msg)
    FailureReason.CannotReassignToSameCategory -> stringResource(R.string.p61_cat_same_target_err)
    FailureReason.TargetCategoryInactive -> stringResource(R.string.p61_cat_target_inactive_err)
    is FailureReason.InsufficientStockMilli ->
        "${reason.productName}: ${stringResource(R.string.error_insufficient_stock)}"
    FailureReason.InvalidSplitPayment -> stringResource(R.string.p61_err_payment_mismatch)
    is FailureReason.Unexpected -> reason.message
    else -> stringResource(R.string.p61_err_operation_failed)
}
