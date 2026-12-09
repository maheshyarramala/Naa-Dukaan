package com.example.data.local.model

import androidx.annotation.StringRes
import com.example.R

enum class LedgerEntryType(@param:StringRes val labelRes: Int) {
    OPENING_BALANCE(R.string.ledger_type_opening),
    CREDIT_PURCHASE(R.string.ledger_type_credit_purchase),
    MANUAL_DEBIT(R.string.ledger_type_manual_debit),
    PAYMENT_RECEIVED(R.string.ledger_type_payment),
    ADJUSTMENT(R.string.ledger_type_adjustment),
    REVERSAL(R.string.ledger_type_reversal),
}

enum class LedgerDirection {
    DEBIT,
    CREDIT,
}

enum class PaymentMethod(@param:StringRes val labelRes: Int) {
    NONE(R.string.label_optional),
    CASH(R.string.payment_method_cash),
    UPI(R.string.payment_method_upi),
    BANK_TRANSFER(R.string.payment_method_bank),
    CARD(R.string.payment_method_card),
    OTHER(R.string.payment_method_other),
}

enum class ProductUnit(
    @param:StringRes val labelRes: Int,
    val shortCode: String,
    val supportsWeightPresets: Boolean = false,
) {
    PIECE(R.string.unit_piece, "pcs"),
    SET(R.string.unit_set, "set"),
    PACKET(R.string.unit_packet, "pkt"),
    BOX(R.string.unit_box, "box"),
    METER(R.string.unit_meter, "m"),
    KG(R.string.unit_kg, "kg", supportsWeightPresets = true),
    GRAM(R.string.unit_gram, "g", supportsWeightPresets = true),
    LITRE(R.string.unit_litre, "L", supportsWeightPresets = true),
    ML(R.string.unit_ml, "ml", supportsWeightPresets = true),
    DOZEN(R.string.unit_dozen, "dz");

    companion object {
        val clothingUnits: List<ProductUnit> = listOf(PIECE, SET, PACKET, BOX, METER, DOZEN)
    }
}

enum class ProductCategory(@param:StringRes val labelRes: Int, val defaultCategoryId: String) {
    GRAINS(R.string.cat_grains, "cat_rice"),
    OILS(R.string.cat_oils, "cat_cooking_oil"),
    DAIRY(R.string.cat_dairy, "cat_dairy"),
    SNACKS(R.string.cat_snacks, "cat_snacks"),
    SPICES(R.string.cat_spices, "cat_spices"),
    PERSONAL(R.string.cat_personal, "cat_personal_care"),
    OTHER(R.string.cat_other, "cat_other"),
}

enum class StockMovementType(
    @param:StringRes val labelRes: Int,
    val isAddition: Boolean,
    val allowsSignChoice: Boolean = false,
) {
    OPENING_STOCK(R.string.stock_move_opening, true),
    SALE(R.string.stock_move_sale, false),
    PURCHASE(R.string.stock_move_purchase, true),
    SALES_RETURN(R.string.stock_move_sales_return, true),
    PURCHASE_RETURN(R.string.stock_move_purchase_return, false),
    DAMAGE(R.string.stock_move_damage, false),
    EXPIRED(R.string.stock_move_expired, false),
    MANUAL_ADJUSTMENT(R.string.stock_move_manual_adjustment, true, allowsSignChoice = true),
    EXCHANGE_IN(R.string.stock_move_exchange_in, true),
    EXCHANGE_OUT(R.string.stock_move_exchange_out, false),
}

enum class SaleType {
    CASH_SALE,
    CREDIT_SALE,
    SPLIT_SALE,
}

enum class SaleStatus(@param:StringRes val labelRes: Int) {
    COMPLETED(R.string.sale_status_completed),
    PARTIALLY_RETURNED(R.string.sale_status_partially_returned),
    FULLY_RETURNED(R.string.sale_status_fully_returned),
    CANCELLED(R.string.sale_status_cancelled),
}

enum class ItemDiscountType {
    NONE,
    FIXED_AMOUNT,
    PERCENTAGE,
}

enum class PaymentDirection {
    INFLOW,
    REFUND_OUTFLOW,
}

enum class ExpenseCategory(@param:StringRes val labelRes: Int) {
    RENT(R.string.expense_cat_rent),
    ELECTRICITY(R.string.expense_cat_electricity),
    TRANSPORT(R.string.expense_cat_transport),
    STAFF(R.string.expense_cat_staff),
    SUPPLIES(R.string.expense_cat_supplies),
    OTHER(R.string.expense_cat_other),
}

enum class SupplierLedgerType(@param:StringRes val labelRes: Int) {
    OPENING_BALANCE(R.string.supplier_ledger_opening),
    PURCHASE_BILL(R.string.supplier_ledger_purchase),
    PAYMENT_MADE(R.string.supplier_ledger_payment),
    PURCHASE_RETURN(R.string.supplier_ledger_return),
    ADJUSTMENT(R.string.supplier_ledger_adjustment),
    REVERSAL(R.string.supplier_ledger_reversal),
}

enum class SupplierLedgerDirection {
    CREDIT, // Increases supplier payable balance
    DEBIT,  // Reduces supplier payable balance
}

enum class PurchasePaymentStatus(@param:StringRes val labelRes: Int) {
    PAID(R.string.purchase_pay_status_paid),
    PARTIAL(R.string.purchase_pay_status_partial),
    UNPAID(R.string.purchase_pay_status_unpaid),
}

enum class PurchaseStatus(@param:StringRes val labelRes: Int) {
    COMPLETED(R.string.purchase_status_completed),
    PARTIALLY_RETURNED(R.string.purchase_status_partially_returned),
    FULLY_RETURNED(R.string.purchase_status_fully_returned),
    CANCELLED(R.string.purchase_status_cancelled),
}

enum class PurchaseReturnReason(@param:StringRes val labelRes: Int) {
    DAMAGED_GOODS(R.string.purchase_return_reason_damaged),
    EXPIRED_GOODS(R.string.purchase_return_reason_expired),
    WRONG_PRODUCT(R.string.purchase_return_reason_wrong),
    EXCESS_QUANTITY(R.string.purchase_return_reason_excess),
    QUALITY_ISSUE(R.string.purchase_return_reason_quality),
    OTHER(R.string.purchase_return_reason_other),
}

enum class FinancialAccountType(@param:StringRes val labelRes: Int) {
    CASH(R.string.account_type_cash),
    UPI(R.string.account_type_upi),
    BANK(R.string.account_type_bank),
    CARD_OTHER(R.string.account_type_card_other),
}

enum class AccountTxDirection {
    INFLOW,
    OUTFLOW,
}

enum class AccountTxSourceType(@param:StringRes val labelRes: Int) {
    OPENING_BALANCE(R.string.account_tx_opening),
    SALE_PAYMENT(R.string.account_tx_sale),
    SALES_RETURN_REFUND(R.string.account_tx_sale_refund),
    CUSTOMER_COLLECTION(R.string.account_tx_customer_collection),
    PURCHASE_PAYMENT(R.string.account_tx_purchase_payment),
    SUPPLIER_PAYMENT(R.string.account_tx_supplier_payment),
    PURCHASE_RETURN_REFUND(R.string.account_tx_purchase_refund),
    EXPENSE(R.string.account_tx_expense),
    TRANSFER_IN(R.string.account_tx_transfer_in),
    TRANSFER_OUT(R.string.account_tx_transfer_out),
    ADJUSTMENT(R.string.account_tx_adjustment),
    REVERSAL(R.string.account_tx_reversal),
    EXCHANGE_PAYMENT(R.string.account_tx_exchange_payment),
    EXCHANGE_REFUND(R.string.account_tx_exchange_refund),
}

enum class FinancialTransactionType(@param:StringRes val labelRes: Int) {
    SALE(R.string.fin_tx_sale),
    SALES_RETURN(R.string.fin_tx_sales_return),
    CUSTOMER_PAYMENT(R.string.fin_tx_customer_payment),
    PURCHASE(R.string.fin_tx_purchase),
    PURCHASE_RETURN(R.string.fin_tx_purchase_return),
    SUPPLIER_PAYMENT(R.string.fin_tx_supplier_payment),
    EXPENSE(R.string.fin_tx_expense),
    ACCOUNT_TRANSFER(R.string.fin_tx_transfer),
    OPENING_BALANCE(R.string.fin_tx_opening),
    ADJUSTMENT(R.string.fin_tx_adjustment),
    REVERSAL(R.string.fin_tx_reversal),
    SALES_EXCHANGE(R.string.fin_tx_sales_exchange),
}

enum class FinancialDirection {
    DEBIT,
    CREDIT,
}

enum class SyncStatus {
    PENDING,
    SYNCED,
}

enum class BatchMovementType(@param:StringRes val labelRes: Int) {
    OPENING(R.string.batch_move_opening),
    PURCHASE(R.string.batch_move_purchase),
    SALE_FEFO(R.string.batch_move_sale_fefo),
    EXPIRED_SALE_OVERRIDE(R.string.batch_move_expired_override),
    SALES_RETURN(R.string.batch_move_sales_return),
    PURCHASE_RETURN(R.string.batch_move_purchase_return),
    DAMAGE_WRITE_OFF(R.string.batch_move_damage_write_off),
    EXPIRY_WRITE_OFF(R.string.batch_move_expiry_write_off),
    MANUAL_ADJUSTMENT(R.string.batch_move_manual),
}

enum class ReminderCategory(@param:StringRes val labelRes: Int) {
    CUSTOMER_DUE(R.string.reminder_cat_customer_due),
    SUPPLIER_DUE(R.string.reminder_cat_supplier_due),
    OUT_OF_STOCK(R.string.reminder_cat_out_of_stock),
    LOW_STOCK(R.string.reminder_cat_low_stock),
    EXPIRY_ALERT(R.string.reminder_cat_expiry),
    DAILY_SUMMARY(R.string.reminder_cat_daily_summary),
    WEEKLY_SUMMARY(R.string.reminder_cat_weekly_summary),
}

enum class BackupType(@param:StringRes val labelRes: Int) {
    LOCAL_JSON_SAF(R.string.backup_type_local_saf),
    LOCAL_SAFETY_SNAPSHOT(R.string.backup_type_safety),
    CLOUD_SYNC(R.string.backup_type_cloud),
}

enum class BackupStatus(@param:StringRes val labelRes: Int) {
    SUCCESS(R.string.backup_status_success),
    FAILED(R.string.backup_status_failed),
    VERIFIED_RESTORE(R.string.backup_status_restored),
}

enum class EntitlementStatus(@param:StringRes val labelRes: Int) {
    FREE(R.string.entitlement_status_free),
    PENDING_VERIFICATION(R.string.entitlement_status_pending),
    ACTIVE(R.string.entitlement_status_active),
    EXPIRED(R.string.entitlement_status_expired),
    CANCELLED(R.string.entitlement_status_cancelled),
}

enum class BillingPlanTier(@param:StringRes val labelRes: Int) {
    FREE(R.string.plan_tier_free),
    PREMIUM_MONTHLY(R.string.plan_tier_monthly),
    PREMIUM_ANNUAL(R.string.plan_tier_annual),
    PREMIUM_LIFETIME(R.string.plan_tier_lifetime),
}
