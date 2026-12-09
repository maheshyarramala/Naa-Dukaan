package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.room.withTransaction
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.AccountTransactionEntity
import com.example.data.local.entity.AppSettingsEntity
import com.example.data.local.entity.BackupMetadataEntity
import com.example.data.local.entity.BatchStockMovementEntity
import com.example.data.local.entity.CashClosingAuditAction
import com.example.data.local.entity.CashClosingAuditEntity
import com.example.data.local.entity.CashClosingStatus
import com.example.data.local.entity.ColorOptionEntity
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.DailyCashClosingEntity
import com.example.data.local.entity.DamagedStockRecordEntity
import com.example.data.local.entity.CustomerLedgerEntity
import com.example.data.local.entity.DefaultCategories
import com.example.data.local.entity.DefaultColorOptions
import com.example.data.local.entity.DefaultExpenseCategories
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.entity.DefaultSizeSystems
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.FinancialAccountEntity
import com.example.data.local.entity.FinancialLedgerEntryEntity
import com.example.data.local.entity.NotificationHistoryEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.ProductBatchEntity
import com.example.data.local.entity.ProductCategoryEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.PurchaseItemEntity
import com.example.data.local.entity.PurchaseReturnEntity
import com.example.data.local.entity.PurchaseReturnItemEntity
import com.example.data.local.entity.ReminderSettingsEntity
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.SaleItemEntity
import com.example.data.local.entity.SalesExchangeEntity
import com.example.data.local.entity.SalesExchangeItemEntity
import com.example.data.local.entity.SalesReturnEntity
import com.example.data.local.entity.SalesReturnItemEntity
import com.example.data.local.entity.ShopEntity
import com.example.data.local.entity.SizeOptionEntity
import com.example.data.local.entity.SizeSystemEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.entity.SubscriptionEntitlementEntity
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.entity.SupplierLedgerEntity
import com.example.data.local.entity.SupplierPaymentEntity
import com.example.data.local.entity.VariantStockMovementEntity
import com.example.data.local.model.AccountTxDirection
import com.example.data.local.model.AccountTxSourceType
import com.example.data.local.model.BackupStatus
import com.example.data.local.model.BackupType
import com.example.data.local.model.BatchMovementType
import com.example.data.local.model.BillingPlanTier
import com.example.data.local.model.EntitlementStatus
import com.example.data.local.model.ExpenseCategory
import com.example.data.local.model.FinancialAccountType
import com.example.data.local.model.FinancialDirection
import com.example.data.local.model.FinancialTransactionType
import com.example.data.local.model.ItemDiscountType
import com.example.data.local.model.LedgerDirection
import com.example.data.local.model.LedgerEntryType
import com.example.data.local.model.PaymentDirection
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.PurchasePaymentStatus
import com.example.data.local.model.PurchaseReturnReason
import com.example.data.local.model.PurchaseStatus
import com.example.data.local.model.ReminderCategory
import com.example.data.local.model.SaleStatus
import com.example.data.local.model.SaleType
import com.example.data.local.model.StockMovementType
import com.example.data.local.model.SupplierLedgerDirection
import com.example.data.local.model.SupplierLedgerType
import com.example.data.local.model.SyncStatus
import com.example.data.preferences.SettingsPreferences
import com.example.data.worker.KiranaReminderWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.util.UUID

data class ValidatedBackupPreview(
    val appVersionName: String = "1.0",
    val schemaVersion: Int,
    val createdAt: Long,
    val recordCount: Int,
    val checksumSha256: String,
    val customersCount: Int,
    val productsCount: Int,
    val salesCount: Int,
    val purchasesCount: Int,
    val suppliersCount: Int,
    val expensesCount: Int = 0,
    val cashClosingsCount: Int = 0,
    val exchangesCount: Int = 0,
    val damagedRecordsCount: Int = 0,
    val attachmentsCount: Int = 0,
    val fileSizeBytes: Long = 0L,
    val envelope: BackupEnvelopeDto,
)

data class DatabaseIntegrityReport(
    val isHealthy: Boolean,
    val pragmaResult: String,
    val schemaVersion: Int,
    val databaseFileSizeBytes: Long,
    val customersCount: Int,
    val productsCount: Int,
    val salesCount: Int,
    val purchasesCount: Int,
    val suppliersCount: Int,
    val expensesCount: Int,
    val cashClosingsCount: Int,
    val checkedAtMillis: Long = System.currentTimeMillis(),
) {
    val totalCoreRecords: Int
        get() = customersCount + productsCount + salesCount + purchasesCount +
            suppliersCount + expensesCount + cashClosingsCount
}

interface CloudBackupProvider {
    val isConfigured: Boolean
    val providerName: String
    suspend fun uploadEncryptedBackup(backupJson: String): OperationResult<Unit>
    suspend fun fetchLatestBackup(): OperationResult<String>
}

class UnconfiguredFirebaseBackupProvider : CloudBackupProvider {
    override val isConfigured: Boolean = false
    override val providerName: String = "Firebase Cloud Backup"

    override suspend fun uploadEncryptedBackup(backupJson: String): OperationResult<Unit> =
        OperationResult.Error(FailureReason.CloudBackupNotConfigured)

    override suspend fun fetchLatestBackup(): OperationResult<String> =
        OperationResult.Error(FailureReason.CloudBackupNotConfigured)
}

class BackupRepository(
    private val context: Context,
    private val db: NaaKiranaDatabase,
    private val prefs: SettingsPreferences,
    val cloudBackupProvider: CloudBackupProvider = UnconfiguredFirebaseBackupProvider(),
) {
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    private val canonicalJson = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        prettyPrint = false
    }

    fun observeBackupHistory(): Flow<List<BackupMetadataEntity>> =
        db.backupMetadataDao().observeRecentBackups(30)

    suspend fun exportBackupToJson(recordMetadata: Boolean = true): OperationResult<Pair<String, BackupMetadataEntity>> {
        return try {
            val now = System.currentTimeMillis()
            val userPrefs = prefs.prefsFlow.first()
            val backupDao = db.backupDao()

            val payload = db.withTransaction {
                BackupPayloadDto(
                    userPrefs = BackupUserPrefsDto(
                        languageCode = userPrefs.languageCode,
                        isOnboardingCompleted = userPrefs.isOnboardingCompleted,
                        isDemoMode = userPrefs.isDemoMode,
                        allowNegativeStock = userPrefs.allowNegativeStock,
                        isTaxInclusivePricing = userPrefs.isTaxInclusivePricing,
                    ),
                    shops = backupDao.getAllShops().map {
                        ShopDto(it.id, it.shopName, it.ownerName, it.mobileNumber, it.address, it.createdAt, it.updatedAt, it.syncStatus.name)
                    },
                    appSettings = backupDao.getAllAppSettings().map {
                        AppSettingsDto(it.id, it.languageCode, it.isOnboardingCompleted, it.isDemoMode, it.allowNegativeStock, it.isTaxInclusivePricing, it.lastSyncedAt, it.updatedAt)
                    },
                    customers = backupDao.getAllCustomers().map {
                        CustomerDto(it.id, it.name, it.mobileNumber, it.address, it.openingBalancePaise, it.notes, it.isArchived, it.createdAt, it.updatedAt, it.syncStatus.name)
                    },
                    customerLedger = backupDao.getAllCustomerLedger().map {
                        CustomerLedgerDto(it.id, it.customerId, it.type.name, it.direction.name, it.amountPaise, it.description, it.paymentMethod.name, it.referenceNumber, it.notes, it.relatedEntryId, it.idempotencyKey, it.transactionTimestamp, it.createdAt, it.syncStatus.name)
                    },
                    productCategories = backupDao.getAllProductCategories().map {
                        ProductCategoryDto(it.id, it.englishName, it.teluguName, it.isDefault, it.sortOrder, it.isActive, it.createdAt, it.updatedAt, it.parentCategoryId)
                    },
                    products = backupDao.getAllProducts().map {
                        ProductDto(
                            id = it.id,
                            name = it.name,
                            teluguName = it.teluguName,
                            englishName = it.englishName,
                            category = it.category.name,
                            categoryId = it.categoryId,
                            brand = it.brand,
                            barcode = it.barcode,
                            purchasePricePaise = it.purchasePricePaise,
                            sellingPricePaise = it.sellingPricePaise,
                            mrpPaise = it.mrpPaise,
                            availableQuantityMilli = it.availableQuantityMilli,
                            unit = it.unit.name,
                            minStockMilli = it.minStockMilli,
                            supplierId = it.supplierId,
                            imageUri = it.imageUri,
                            gstRateBps = it.gstRateBps,
                            hsnCode = it.hsnCode,
                            isActive = it.isActive,
                            createdAt = it.createdAt,
                            updatedAt = it.updatedAt,
                            syncStatus = it.syncStatus.name,
                            sku = it.sku,
                            subcategoryId = it.subcategoryId,
                            subcategoryName = it.subcategoryName,
                            description = it.description,
                            fabricMaterial = it.fabricMaterial,
                            patternDesign = it.patternDesign,
                            genderCollection = it.genderCollection,
                            seasonOccasion = it.seasonOccasion,
                            galleryImageUrisJson = it.galleryImageUrisJson,
                            hasVariants = it.hasVariants,
                        )
                    },
                    stockMovements = backupDao.getAllStockMovements().map {
                        StockMovementDto(it.id, it.productId, it.movementType.name, it.quantityDeltaMilli, it.previousStockMilli, it.newStockMilli, it.referenceTransactionId, it.reason, it.notes, it.timestamp, it.syncStatus.name, it.variantId, it.variantLabelSnapshot)
                    },
                    sales = backupDao.getAllSales().map {
                        SaleDto(it.id, it.invoiceNumber, it.customerId, it.customerNameSnapshot, it.productId, it.productNameSnapshot, it.quantityMilli, it.subtotalPaise, it.itemDiscountTotalPaise, it.discountPaise, it.taxPaise, it.isTaxInclusive, it.totalAmountPaise, it.paidAmountPaise, it.creditAmountPaise, it.saleType.name, it.paymentMethod.name, it.status.name, it.description, it.notes, it.idempotencyKey, it.saleTimestamp, it.createdAt, it.updatedAt, it.syncStatus.name)
                    },
                    saleItems = backupDao.getAllSaleItems().map {
                        SaleItemDto(
                            id = it.id,
                            saleId = it.saleId,
                            productId = it.productId,
                            productNameSnapshot = it.productNameSnapshot,
                            productTeluguNameSnapshot = it.productTeluguNameSnapshot,
                            unit = it.unit.name,
                            unitPricePaise = it.unitPricePaise,
                            regularUnitPricePaise = it.regularUnitPricePaise,
                            manualUnitPricePaise = it.manualUnitPricePaise,
                            itemDiscountType = it.itemDiscountType.name,
                            itemDiscountPercentBps = it.itemDiscountPercentBps,
                            itemDiscountUnitPaise = it.itemDiscountUnitPaise,
                            itemDiscountLinePaise = it.itemDiscountLinePaise,
                            mrpSnapshotPaise = it.mrpSnapshotPaise,
                            purchasePriceSnapshotPaise = it.purchasePriceSnapshotPaise,
                            quantityMilli = it.quantityMilli,
                            returnedQuantityMilli = it.returnedQuantityMilli,
                            gstRateBps = it.gstRateBps,
                            taxPaise = it.taxPaise,
                            isTaxInclusive = it.isTaxInclusive,
                            belowCostConfirmed = it.belowCostConfirmed,
                            lineTotalPaise = it.lineTotalPaise,
                            variantId = it.variantId,
                            variantSkuSnapshot = it.variantSkuSnapshot,
                            sizeLabelSnapshot = it.sizeLabelSnapshot,
                            colorNameSnapshot = it.colorNameSnapshot,
                            colorHexSnapshot = it.colorHexSnapshot,
                            variantBarcodeSnapshot = it.variantBarcodeSnapshot,
                            exchangedQuantityMilli = it.exchangedQuantityMilli,
                        )
                    },
                    payments = backupDao.getAllPayments().map {
                        PaymentDto(it.id, it.saleId, it.customerId, it.paymentMethod.name, it.amountPaise, it.direction.name, it.referenceNumber, it.notes, it.timestamp, it.syncStatus.name)
                    },
                    salesReturns = backupDao.getAllSalesReturns().map {
                        SalesReturnDto(it.id, it.returnNumber, it.saleId, it.invoiceNumberSnapshot, it.customerId, it.customerNameSnapshot, it.totalRefundPaise, it.cashOrUpiRefundPaise, it.creditAdjustedPaise, it.refundMethod.name, it.reason, it.notes, it.idempotencyKey, it.returnTimestamp, it.syncStatus.name)
                    },
                    salesReturnItems = backupDao.getAllSalesReturnItems().map {
                        SalesReturnItemDto(
                            id = it.id,
                            salesReturnId = it.salesReturnId,
                            saleItemId = it.saleItemId,
                            productId = it.productId,
                            productNameSnapshot = it.productNameSnapshot,
                            unit = it.unit.name,
                            unitPricePaise = it.unitPricePaise,
                            returnedQuantityMilli = it.returnedQuantityMilli,
                            refundAmountPaise = it.refundAmountPaise,
                            variantId = it.variantId,
                            variantSkuSnapshot = it.variantSkuSnapshot,
                            sizeLabelSnapshot = it.sizeLabelSnapshot,
                            colorNameSnapshot = it.colorNameSnapshot,
                            colorHexSnapshot = it.colorHexSnapshot,
                            isResalable = it.isResalable,
                            conditionNotes = it.conditionNotes,
                        )
                    },
                    suppliers = backupDao.getAllSuppliers().map {
                        SupplierDto(it.id, it.name, it.businessName, it.phoneNumber, it.whatsappNumber, it.address, it.openingBalancePaise, it.notes, it.isActive, it.createdAt, it.updatedAt, it.syncStatus.name)
                    },
                    supplierLedger = backupDao.getAllSupplierLedger().map {
                        SupplierLedgerDto(it.id, it.supplierId, it.type.name, it.direction.name, it.amountPaise, it.description, it.paymentMethod.name, it.referenceTransactionId, it.relatedEntryId, it.notes, it.idempotencyKey, it.transactionTimestamp, it.createdAt, it.syncStatus.name)
                    },
                    purchases = backupDao.getAllPurchases().map {
                        PurchaseDto(
                            id = it.id,
                            purchaseNumber = it.purchaseNumber,
                            supplierInvoiceNumber = it.supplierInvoiceNumber,
                            supplierId = it.supplierId,
                            supplierNameSnapshot = it.supplierNameSnapshot,
                            subtotalPaise = it.subtotalPaise,
                            discountPaise = it.discountPaise,
                            taxPaise = it.taxPaise,
                            additionalChargesPaise = it.additionalChargesPaise,
                            totalAmountPaise = it.totalAmountPaise,
                            paidAmountPaise = it.paidAmountPaise,
                            creditAmountPaise = it.creditAmountPaise,
                            paymentStatus = it.paymentStatus.name,
                            paymentMethod = it.paymentMethod.name,
                            accountId = it.accountId,
                            status = it.status.name,
                            notes = it.notes,
                            replacedByPurchaseId = it.replacedByPurchaseId,
                            reversalOfPurchaseId = it.reversalOfPurchaseId,
                            idempotencyKey = it.idempotencyKey,
                            purchaseTimestamp = it.purchaseTimestamp,
                            createdAt = it.createdAt,
                            updatedAt = it.updatedAt,
                            syncStatus = it.syncStatus.name,
                            dueDate = it.dueDate,
                            invoiceImageUri = it.invoiceImageUri,
                            isTaxInclusive = it.isTaxInclusive,
                        )
                    },
                    purchaseItems = backupDao.getAllPurchaseItems().map {
                        PurchaseItemDto(
                            id = it.id,
                            purchaseId = it.purchaseId,
                            productId = it.productId,
                            productNameSnapshot = it.productNameSnapshot,
                            productTeluguNameSnapshot = it.productTeluguNameSnapshot,
                            unit = it.unit.name,
                            quantityMilli = it.quantityMilli,
                            returnedQuantityMilli = it.returnedQuantityMilli,
                            purchasePricePaise = it.purchasePricePaise,
                            discountPaise = it.discountPaise,
                            gstRateBps = it.gstRateBps,
                            taxPaise = it.taxPaise,
                            lineTotalPaise = it.lineTotalPaise,
                            variantId = it.variantId,
                            variantSkuSnapshot = it.variantSkuSnapshot,
                            sizeLabelSnapshot = it.sizeLabelSnapshot,
                            colorNameSnapshot = it.colorNameSnapshot,
                            colorHexSnapshot = it.colorHexSnapshot,
                            mrpPaiseSnapshot = it.mrpPaiseSnapshot,
                            sellingPricePaiseSnapshot = it.sellingPricePaiseSnapshot,
                            additionalCostPaise = it.additionalCostPaise,
                            supplierSkuSnapshot = it.supplierSkuSnapshot,
                            barcodeSnapshot = it.barcodeSnapshot,
                            isTaxInclusive = it.isTaxInclusive,
                        )
                    },
                    supplierPayments = backupDao.getAllSupplierPayments().map {
                        SupplierPaymentDto(it.id, it.paymentNumber, it.supplierId, it.purchaseId, it.accountId, it.paymentMethod.name, it.amountPaise, it.isAdvance, it.referenceNumber, it.notes, it.isReversed, it.reversalOfPaymentId, it.replacedByPaymentId, it.idempotencyKey, it.paymentTimestamp, it.createdAt, it.updatedAt, it.syncStatus.name)
                    },
                    purchaseReturns = backupDao.getAllPurchaseReturns().map {
                        PurchaseReturnDto(it.id, it.returnNumber, it.purchaseId, it.purchaseNumberSnapshot, it.supplierId, it.supplierNameSnapshot, it.totalReturnPaise, it.supplierCreditAdjustedPaise, it.refundReceivedPaise, it.refundAccountId, it.refundMethod.name, it.reasonType.name, it.reasonNotes, it.idempotencyKey, it.returnTimestamp, it.syncStatus.name)
                    },
                    purchaseReturnItems = backupDao.getAllPurchaseReturnItems().map {
                        PurchaseReturnItemDto(
                            id = it.id,
                            purchaseReturnId = it.purchaseReturnId,
                            purchaseItemId = it.purchaseItemId,
                            productId = it.productId,
                            productNameSnapshot = it.productNameSnapshot,
                            unit = it.unit.name,
                            unitCostPaise = it.unitCostPaise,
                            returnedQuantityMilli = it.returnedQuantityMilli,
                            returnAmountPaise = it.returnAmountPaise,
                            variantId = it.variantId,
                            variantSkuSnapshot = it.variantSkuSnapshot,
                            sizeLabelSnapshot = it.sizeLabelSnapshot,
                            colorNameSnapshot = it.colorNameSnapshot,
                            colorHexSnapshot = it.colorHexSnapshot,
                        )
                    },
                    expenseCategories = backupDao.getAllExpenseCategories().map {
                        ExpenseCategoryDto(it.id, it.englishName, it.teluguName, it.legacyCategory.name, it.isDefault, it.sortOrder, it.isActive, it.createdAt, it.updatedAt)
                    },
                    expenses = backupDao.getAllExpenses().map {
                        ExpenseDto(it.id, it.title, it.category.name, it.categoryId, it.categoryNameSnapshot, it.amountPaise, it.paymentMethod.name, it.accountId, it.referenceNumber, it.receiptImageUri, it.notes, it.isReversed, it.reversalOfExpenseId, it.replacedByExpenseId, it.idempotencyKey, it.expenseTimestamp, it.createdAt, it.updatedAt, it.syncStatus.name)
                    },
                    financialAccounts = backupDao.getAllFinancialAccounts().map {
                        FinancialAccountDto(it.id, it.name, it.teluguName, it.type.name, it.bankName, it.accountNumberLast4, it.openingBalancePaise, it.isDefault, it.isActive, it.sortOrder, it.createdAt, it.updatedAt)
                    },
                    accountTransactions = backupDao.getAllAccountTransactions().map {
                        AccountTransactionDto(it.id, it.accountId, it.direction.name, it.amountPaise, it.sourceType.name, it.sourceId, it.counterpartyAccountId, it.description, it.referenceNumber, it.isReversed, it.idempotencyKey, it.timestamp, it.createdAt)
                    },
                    financialLedger = backupDao.getAllFinancialLedger().map {
                        FinancialLedgerDto(it.id, it.transactionType.name, it.sourceId, it.direction.name, it.amountPaise, it.paymentMethod.name, it.accountId, it.partyId, it.partyName, it.description, it.isReversal, it.reversedEntryId, it.idempotencyKey, it.timestamp, it.createdAt)
                    },
                    productBatches = backupDao.getAllProductBatches().map {
                        ProductBatchDto(it.id, it.productId, it.purchaseId, it.batchCode, it.purchasePricePaise, it.mrpPaise, it.initialQuantityMilli, it.remainingQuantityMilli, it.manufactureDate, it.expiryDate, it.purchaseDate, it.supplierId, it.notes, it.isActive, it.createdAt, it.updatedAt)
                    },
                    batchMovements = backupDao.getAllBatchMovements().map {
                        BatchMovementDto(it.id, it.batchId, it.productId, it.movementType.name, it.quantityDeltaMilli, it.previousRemainingMilli, it.newRemainingMilli, it.referenceTransactionId, it.unitCostSnapshotPaise, it.notes, it.timestamp)
                    },
                    reminderSettings = backupDao.getAllReminderSettings().map {
                        ReminderSettingsDto(it.id, it.notificationsEnabled, it.dueRemindersEnabled, it.supplierDueRemindersEnabled, it.lowStockAlertsEnabled, it.expiryAlertsEnabled, it.dailySummaryEnabled, it.weeklySummaryEnabled, it.reminderHour, it.reminderMinute, it.frequencyDays, it.expiryWarningDays, it.minimumDueThresholdPaise, it.updatedAt)
                    },
                    notificationHistory = backupDao.getAllNotificationHistory().map {
                        NotificationHistoryDto(it.id, it.category.name, it.title, it.message, it.targetRoute, it.relatedEntityId, it.isRead, it.createdAt)
                    },
                    subscriptions = backupDao.getAllSubscriptions().map {
                        SubscriptionDto(it.id, it.planTier.name, it.status.name, it.productId, it.purchaseTokenHash, it.verificationHash, it.startsAt, it.expiresAt, it.lastVerifiedAt, it.source, it.updatedAt)
                    },
                    dailyCashClosings = db.cashClosingDao().getAllClosingsOnce().map {
                        DailyCashClosingDto(it.id, it.businessDateKey, it.dayStartMillis, it.dayEndMillis, it.cashAccountId, it.openingCashPaise, it.cashSalesPaise, it.cashCustomerCollectionsPaise, it.cashPurchaseRefundsPaise, it.cashTransfersInPaise, it.otherCashInflowsPaise, it.cashPurchasesPaise, it.cashSupplierPaymentsPaise, it.cashExpensesPaise, it.cashSalesRefundsPaise, it.cashTransfersOutPaise, it.otherCashOutflowsPaise, it.totalInflowsPaise, it.totalOutflowsPaise, it.expectedClosingPaise, it.actualCountedPaise, it.differencePaise, it.status.name, it.notes, it.reopenCount, it.closedAt, it.updatedAt)
                    },
                    cashClosingAudits = db.cashClosingDao().getAllAuditsOnce().map {
                        CashClosingAuditDto(it.id, it.closingId, it.businessDateKey, it.action.name, it.expectedClosingPaise, it.actualCountedPaise, it.differencePaise, it.reasonNotes, it.timestamp)
                    },
                    sizeSystems = backupDao.getAllSizeSystems().map {
                        SizeSystemDto(it.id, it.code, it.name, it.teluguName, it.isDefault, it.sortOrder, it.isActive, it.createdAt, it.updatedAt)
                    },
                    sizeOptions = backupDao.getAllSizeOptions().map {
                        SizeOptionDto(it.id, it.sizeSystemId, it.label, it.teluguLabel, it.sortOrder, it.isDefault, it.isActive, it.createdAt, it.updatedAt)
                    },
                    colorOptions = backupDao.getAllColorOptions().map {
                        ColorOptionDto(it.id, it.name, it.teluguName, it.hexCode, it.imageUri, it.isDefault, it.sortOrder, it.isActive, it.createdAt, it.updatedAt)
                    },
                    productVariants = backupDao.getAllProductVariants().map {
                        ProductVariantDto(it.id, it.productId, it.sizeOptionId, it.sizeLabel, it.colorOptionId, it.colorName, it.colorHex, it.colorImageUri, it.sku, it.barcode, it.purchasePricePaise, it.sellingPricePaise, it.mrpPaise, it.availableQuantityMilli, it.lowStockThresholdMilli, it.isActive, it.createdAt, it.updatedAt, it.syncStatus.name)
                    },
                    variantStockMovements = backupDao.getAllVariantStockMovements().map {
                        VariantStockMovementDto(it.id, it.variantId, it.productId, it.movementType.name, it.quantityDeltaMilli, it.previousStockMilli, it.newStockMilli, it.referenceTransactionId, it.reason, it.notes, it.timestamp, it.syncStatus.name)
                    },
                    salesExchanges = backupDao.getAllSalesExchanges().map {
                        SalesExchangeDto(
                            id = it.id,
                            exchangeNumber = it.exchangeNumber,
                            originalSaleId = it.originalSaleId,
                            invoiceNumberSnapshot = it.invoiceNumberSnapshot,
                            customerId = it.customerId,
                            customerNameSnapshot = it.customerNameSnapshot,
                            returnedValuePaise = it.returnedValuePaise,
                            replacementValuePaise = it.replacementValuePaise,
                            priceDifferencePaise = it.priceDifferencePaise,
                            additionalPaidPaise = it.additionalPaidPaise,
                            refundGivenPaise = it.refundGivenPaise,
                            creditAdjustedPaise = it.creditAdjustedPaise,
                            creditAddedPaise = it.creditAddedPaise,
                            settlementMethod = it.settlementMethod.name,
                            reason = it.reason,
                            notes = it.notes,
                            idempotencyKey = it.idempotencyKey,
                            exchangeTimestamp = it.exchangeTimestamp,
                            syncStatus = it.syncStatus.name,
                        )
                    },
                    salesExchangeItems = backupDao.getAllSalesExchangeItems().map {
                        SalesExchangeItemDto(
                            id = it.id,
                            exchangeId = it.exchangeId,
                            originalSaleItemId = it.originalSaleItemId,
                            returnedProductId = it.returnedProductId,
                            returnedVariantId = it.returnedVariantId,
                            returnedProductNameSnapshot = it.returnedProductNameSnapshot,
                            returnedSizeLabelSnapshot = it.returnedSizeLabelSnapshot,
                            returnedColorNameSnapshot = it.returnedColorNameSnapshot,
                            returnedColorHexSnapshot = it.returnedColorHexSnapshot,
                            returnedSkuSnapshot = it.returnedSkuSnapshot,
                            returnedQuantityMilli = it.returnedQuantityMilli,
                            returnedUnitPricePaise = it.returnedUnitPricePaise,
                            returnedLineValuePaise = it.returnedLineValuePaise,
                            returnedItemResalable = it.returnedItemResalable,
                            replacementProductId = it.replacementProductId,
                            replacementVariantId = it.replacementVariantId,
                            replacementProductNameSnapshot = it.replacementProductNameSnapshot,
                            replacementSizeLabelSnapshot = it.replacementSizeLabelSnapshot,
                            replacementColorNameSnapshot = it.replacementColorNameSnapshot,
                            replacementColorHexSnapshot = it.replacementColorHexSnapshot,
                            replacementSkuSnapshot = it.replacementSkuSnapshot,
                            replacementBarcodeSnapshot = it.replacementBarcodeSnapshot,
                            replacementQuantityMilli = it.replacementQuantityMilli,
                            replacementUnitPricePaise = it.replacementUnitPricePaise,
                            replacementUnitCostSnapshotPaise = it.replacementUnitCostSnapshotPaise,
                            replacementLineValuePaise = it.replacementLineValuePaise,
                        )
                    },
                    damagedStockRecords = backupDao.getAllDamagedStockRecords().map {
                        DamagedStockRecordDto(
                            id = it.id,
                            productId = it.productId,
                            variantId = it.variantId,
                            productNameSnapshot = it.productNameSnapshot,
                            sizeLabelSnapshot = it.sizeLabelSnapshot,
                            colorNameSnapshot = it.colorNameSnapshot,
                            skuSnapshot = it.skuSnapshot,
                            quantityMilli = it.quantityMilli,
                            unitCostSnapshotPaise = it.unitCostSnapshotPaise,
                            sourceType = it.sourceType,
                            sourceId = it.sourceId,
                            saleId = it.saleId,
                            reason = it.reason,
                            notes = it.notes,
                            timestamp = it.timestamp,
                            syncStatus = it.syncStatus.name,
                        )
                    },
                )
            }

            // Collect readable local/content URI attachments safely (size-bounded + SHA-256 verified)
            val (attachments, skippedAttachmentCount) = withContext(Dispatchers.IO) {
                collectAttachmentsForBackup(payload)
            }
            val finalPayload = if (attachments.isNotEmpty()) {
                payload.copy(attachments = attachments)
            } else {
                payload
            }

            val (checksum, count, encoded) = withContext(Dispatchers.Default) {
                val cksum = computePayloadChecksum(finalPayload)
                val cnt = finalPayload.totalRecordCount()
                val env = BackupEnvelopeDto(
                    appVersionName = com.example.BuildConfig.VERSION_NAME,
                    schemaVersion = CURRENT_SCHEMA_VERSION,
                    createdAt = now,
                    recordCount = cnt,
                    checksumSha256 = cksum,
                    payload = finalPayload,
                )
                Triple(cksum, cnt, json.encodeToString(env))
            }
            val fileName = "NaaDukaan_Backup_$now.json"
            val attachmentSummary = buildString {
                append("Local JSON backup")
                if (attachments.isNotEmpty()) append(" (${attachments.size} attachments)")
                if (skippedAttachmentCount > 0) append(" ($skippedAttachmentCount skipped)")
            }
            val meta = BackupMetadataEntity(
                backupType = BackupType.LOCAL_JSON_SAF,
                status = BackupStatus.SUCCESS,
                schemaVersion = CURRENT_SCHEMA_VERSION,
                checksumSha256 = checksum,
                recordCount = count,
                fileName = fileName,
                fileSizeBytes = encoded.toByteArray(Charsets.UTF_8).size.toLong(),
                notes = attachmentSummary,
                createdAt = now,
            )
            if (recordMetadata) {
                db.backupMetadataDao().insertBackup(meta)
            }
            OperationResult.Success(encoded to meta)
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Backup export failed"))
        }
    }

    suspend fun exportToUri(uri: Uri): OperationResult<BackupMetadataEntity> {
        val exported = exportBackupToJson(recordMetadata = false)
        if (exported is OperationResult.Error) return exported
        val (encoded, meta) = (exported as OperationResult.Success).data
        return try {
            withContext(Dispatchers.IO) {
                val outStream = try {
                    context.contentResolver.openOutputStream(uri, "wt")
                } catch (_: Exception) {
                    context.contentResolver.openOutputStream(uri)
                }
                outStream?.use { out ->
                    out.write(encoded.toByteArray(Charsets.UTF_8))
                    out.flush()
                } ?: throw IllegalStateException("Unable to open destination file")
            }
            db.backupMetadataDao().insertBackup(meta.copy(status = BackupStatus.SUCCESS))
            OperationResult.Success(meta)
        } catch (e: Exception) {
            val errorDetail = e.message ?: "Failed writing backup file"
            try {
                db.backupMetadataDao().insertBackup(
                    meta.copy(
                        status = BackupStatus.FAILED,
                        notes = "Export failed: $errorDetail",
                    )
                )
            } catch (_: Exception) {
                // Ignore metadata failure if DB is busy
            }
            OperationResult.Error(FailureReason.Unexpected(errorDetail))
        }
    }

    suspend fun readUriText(uri: Uri): OperationResult<String> {
        return try {
            val content = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: throw IllegalStateException("Unable to read selected file")
            }
            OperationResult.Success(content)
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.InvalidBackupFile(e.message ?: "Unreadable file"))
        }
    }

    fun validateBackupJson(rawJson: String): OperationResult<ValidatedBackupPreview> {
        if (rawJson.isBlank()) {
            return OperationResult.Error(FailureReason.InvalidBackupFile("Empty file"))
        }
        return try {
            val envelope = json.decodeFromString<BackupEnvelopeDto>(rawJson)
            if (envelope.app != "NaaKirana" && envelope.app != "NaaDukaan") {
                return OperationResult.Error(FailureReason.InvalidBackupFile("Unrecognized backup header"))
            }
            if (envelope.schemaVersion < 1 || envelope.schemaVersion > CURRENT_SCHEMA_VERSION) {
                return OperationResult.Error(FailureReason.UnsupportedBackupVersion(envelope.schemaVersion))
            }
            val actualChecksum = computePayloadChecksum(envelope.payload)
            val legacyRawPayloadChecksum = if (envelope.schemaVersion < CURRENT_SCHEMA_VERSION) {
                computeRawPayloadChecksum(rawJson)
            } else {
                null
            }
            val legacyV4Checksum = if (
                envelope.schemaVersion < CURRENT_SCHEMA_VERSION &&
                envelope.payload.dailyCashClosings.isEmpty() &&
                envelope.payload.cashClosingAudits.isEmpty()
            ) {
                computeLegacyV4PayloadChecksum(envelope.payload)
            } else {
                null
            }
            val checksumMatches = envelope.checksumSha256.equals(actualChecksum, ignoreCase = true) ||
                (legacyRawPayloadChecksum != null && envelope.checksumSha256.equals(legacyRawPayloadChecksum, ignoreCase = true)) ||
                (legacyV4Checksum != null && envelope.checksumSha256.equals(legacyV4Checksum, ignoreCase = true))
            if (!checksumMatches) {
                return OperationResult.Error(FailureReason.InvalidBackupFile("Checksum mismatch"))
            }
            val p = envelope.payload
            val structuralError = validateStructuralIntegrity(p)
            if (structuralError != null) {
                return OperationResult.Error(FailureReason.InvalidBackupFile(structuralError))
            }
            OperationResult.Success(
                ValidatedBackupPreview(
                    appVersionName = envelope.appVersionName.ifBlank { "1.0" },
                    schemaVersion = envelope.schemaVersion,
                    createdAt = envelope.createdAt,
                    recordCount = p.totalRecordCount(),
                    checksumSha256 = envelope.checksumSha256,
                    customersCount = p.customers.size,
                    productsCount = p.products.size,
                    salesCount = p.sales.size,
                    purchasesCount = p.purchases.size,
                    suppliersCount = p.suppliers.size,
                    expensesCount = p.expenses.size,
                    cashClosingsCount = p.dailyCashClosings.size,
                    exchangesCount = p.salesExchanges.size,
                    damagedRecordsCount = p.damagedStockRecords.size,
                    attachmentsCount = p.attachments.size,
                    fileSizeBytes = rawJson.toByteArray(Charsets.UTF_8).size.toLong(),
                    envelope = envelope,
                )
            )
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.InvalidBackupFile(e.message ?: "Malformed JSON"))
        }
    }

    private fun validateStructuralIntegrity(p: BackupPayloadDto): String? {
        if (p.sales.any { it.totalAmountPaise < 0L || it.paidAmountPaise < 0L || it.creditAmountPaise < 0L }) {
            return "Invalid negative monetary amount in sales"
        }
        if (p.purchases.any { it.totalAmountPaise < 0L || it.paidAmountPaise < 0L }) {
            return "Invalid negative monetary amount in purchases"
        }
        if (p.expenses.any { it.amountPaise < 0L }) {
            return "Invalid negative monetary amount in expenses"
        }
        val saleIds = p.sales.mapTo(HashSet(p.sales.size)) { it.id }
        if (p.saleItems.any { it.saleId !in saleIds }) {
            return "Corrupted backup: sale item references missing sale"
        }
        val saleItemIds = p.saleItems.mapTo(HashSet(p.saleItems.size)) { it.id }
        val exchangeIds = p.salesExchanges.mapTo(HashSet(p.salesExchanges.size)) { it.id }
        if (p.salesExchanges.any { it.originalSaleId !in saleIds }) {
            return "Corrupted backup: sales exchange references missing sale"
        }
        if (p.salesExchangeItems.any { it.exchangeId !in exchangeIds || it.originalSaleItemId !in saleItemIds }) {
            return "Corrupted backup: sales exchange item references missing exchange or sale item"
        }
        val purchaseIds = p.purchases.mapTo(HashSet(p.purchases.size)) { it.id }
        if (p.purchaseItems.any { it.purchaseId !in purchaseIds }) {
            return "Corrupted backup: purchase item references missing purchase"
        }
        val customerIds = p.customers.mapTo(HashSet(p.customers.size)) { it.id }
        if (p.customerLedger.any { it.customerId !in customerIds }) {
            return "Corrupted backup: customer ledger references missing customer"
        }
        val supplierIds = p.suppliers.mapTo(HashSet(p.suppliers.size)) { it.id }
        if (p.supplierLedger.any { it.supplierId !in supplierIds }) {
            return "Corrupted backup: supplier ledger references missing supplier"
        }
        val productIds = p.products.mapTo(HashSet(p.products.size)) { it.id }
        if (p.productVariants.any { it.productId !in productIds }) {
            return "Corrupted backup: product variant references missing product"
        }
        if (p.productVariants.any { it.purchasePricePaise < 0L || it.sellingPricePaise < 0L }) {
            return "Invalid negative monetary amount in product variants"
        }
        val variantIds = p.productVariants.mapTo(HashSet(p.productVariants.size)) { it.id }
        if (p.variantStockMovements.any { it.variantId !in variantIds }) {
            return "Corrupted backup: variant stock movement references missing variant"
        }
        for (att in p.attachments) {
            val decoded = try {
                Base64.decode(att.base64Data, Base64.DEFAULT)
            } catch (_: Exception) {
                return "Corrupted backup: invalid base64 attachment payload"
            }
            val actualHash = sha256HexBytes(decoded)
            if (!actualHash.equals(att.sha256, ignoreCase = true)) {
                return "Corrupted backup: attachment SHA-256 mismatch"
            }
        }
        return null
    }

    suspend fun runDatabaseIntegrityCheck(): DatabaseIntegrityReport = withContext(Dispatchers.IO) {
        val pragmaResult = try {
            db.openHelper.readableDatabase.query("PRAGMA integrity_check").use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) ?: "unknown" else "empty"
            }
        } catch (e: Exception) {
            "error: ${e.message ?: "check failed"}"
        }
        val backupDao = db.backupDao()
        val customersCount = backupDao.getAllCustomers().size
        val productsCount = backupDao.getAllProducts().size
        val salesCount = backupDao.getAllSales().size
        val purchasesCount = backupDao.getAllPurchases().size
        val suppliersCount = backupDao.getAllSuppliers().size
        val expensesCount = backupDao.getAllExpenses().size
        val cashClosingsCount = db.cashClosingDao().getAllClosingsOnce().size
        val dbFile = context.getDatabasePath(NaaKiranaDatabase.DATABASE_NAME)
        val sizeBytes = if (dbFile != null && dbFile.exists()) dbFile.length() else 0L
        DatabaseIntegrityReport(
            isHealthy = pragmaResult.equals("ok", ignoreCase = true),
            pragmaResult = pragmaResult,
            schemaVersion = db.openHelper.readableDatabase.version,
            databaseFileSizeBytes = sizeBytes,
            customersCount = customersCount,
            productsCount = productsCount,
            salesCount = salesCount,
            purchasesCount = purchasesCount,
            suppliersCount = suppliersCount,
            expensesCount = expensesCount,
            cashClosingsCount = cashClosingsCount,
        )
    }

    suspend fun createSafetySnapshotInFilesDir(): File? {
        return try {
            val exported = exportBackupToJson(recordMetadata = false)
            if (exported is OperationResult.Success) {
                val (raw, meta) = exported.data
                val dir = File(context.filesDir, "safety_backups").apply { mkdirs() }
                val file = File(dir, "pre_restore_safety_${System.currentTimeMillis()}.json")
                withContext(Dispatchers.IO) {
                    file.writeText(raw, Charsets.UTF_8)
                }
                db.backupMetadataDao().insertBackup(
                    meta.copy(
                        backupType = BackupType.LOCAL_SAFETY_SNAPSHOT,
                        fileName = file.name,
                        notes = "Automatic pre-restore safety snapshot",
                    )
                )
                file
            } else null
        } catch (_: Exception) {
            null
        }
    }

    fun getLatestSafetySnapshotFile(): File? {
        val dir = File(context.filesDir, "safety_backups")
        if (!dir.exists() || !dir.isDirectory) return null
        return dir.listFiles { f -> f.isFile && f.name.endsWith(".json") && f.length() > 0L }
            ?.maxByOrNull { it.lastModified() }
    }

    suspend fun restoreFromLatestSafetySnapshot(): OperationResult<BackupMetadataEntity> {
        val snapshotFile = getLatestSafetySnapshotFile()
            ?: return OperationResult.Error(FailureReason.InvalidBackupFile("No safety snapshot available"))
        val raw = try {
            withContext(Dispatchers.IO) { snapshotFile.readText(Charsets.UTF_8) }
        } catch (e: Exception) {
            return OperationResult.Error(FailureReason.InvalidBackupFile(e.message ?: "Unable to read safety snapshot"))
        }
        return restoreFromJson(rawJson = raw, createSafetySnapshot = false)
    }

    suspend fun restoreFromJson(
        rawJson: String,
        createSafetySnapshot: Boolean = true,
    ): OperationResult<BackupMetadataEntity> {
        val validated = validateBackupJson(rawJson)
        if (validated is OperationResult.Error) return validated
        val preview = (validated as OperationResult.Success).data
        val now = System.currentTimeMillis()
        val p = normalizePayloadForCurrentSchema(
            schemaVersion = preview.schemaVersion,
            payload = preview.envelope.payload,
            now = now,
        )

        // Preserve local safety copy before wiping and replacing data
        if (createSafetySnapshot) {
            createSafetySnapshotInFilesDir()
        }

        // Restore embedded attachments safely before DB transaction and build URI remap table
        val attachmentUriRemap: Map<String, String> = if (p.attachments.isNotEmpty()) {
            withContext(Dispatchers.IO) { restoreAttachmentsToFilesDir(p.attachments) }
        } else {
            emptyMap()
        }

        return try {
            val backupDao = db.backupDao()
            db.withTransaction {
                // Child tables first, parents last
                db.cashClosingDao().deleteAllAudits()
                db.cashClosingDao().deleteAllClosings()
                db.reminderDao().deleteAllHistory()
                db.productBatchDao().deleteAllMovements()
                db.productBatchDao().deleteAllBatches()
                db.financialLedgerDao().deleteAll()
                db.accountTransactionDao().deleteAll()
                db.purchaseReturnDao().deleteAllItems()
                db.purchaseReturnDao().deleteAllReturns()
                db.supplierPaymentDao().deleteAll()
                db.purchaseDao().deleteAllItems()
                db.purchaseDao().deleteAllPurchases()
                db.supplierLedgerDao().deleteAll()
                db.supplierDao().deleteAll()
                backupDao.deleteAllDamagedStockRecords()
                backupDao.deleteAllSalesExchangeItems()
                backupDao.deleteAllSalesExchanges()
                db.salesReturnDao().deleteAllItems()
                db.salesReturnDao().deleteAllReturns()
                db.paymentDao().deleteAll()
                db.saleItemDao().deleteAll()
                db.saleDao().deleteAll()
                db.expenseDao().deleteAll()
                db.stockMovementDao().deleteAll()
                backupDao.deleteAllVariantStockMovements()
                backupDao.deleteAllProductVariants()
                db.productDao().deleteAll()
                backupDao.deleteAllSizeOptions()
                backupDao.deleteAllSizeSystems()
                backupDao.deleteAllColorOptions()
                db.customerLedgerDao().deleteAll()
                db.customerDao().deleteAll()
                backupDao.deleteAllProductCategories()
                backupDao.deleteAllExpenseCategories()
                backupDao.deleteAllFinancialAccounts()
                backupDao.deleteAllShops()
                backupDao.deleteAllAppSettings()

                // Reinsert in parent -> child order
                backupDao.insertShops(
                    p.shops.map {
                        ShopEntity(it.id, it.shopName, it.ownerName, it.mobileNumber, it.address, it.createdAt, it.updatedAt, parseEnum(it.syncStatus, SyncStatus.PENDING))
                    }
                )
                backupDao.insertAppSettings(
                    p.appSettings.map {
                        AppSettingsEntity(it.id, it.languageCode, it.isOnboardingCompleted, it.isDemoMode, it.allowNegativeStock, it.isTaxInclusivePricing, it.lastSyncedAt, it.updatedAt)
                    }
                )
                backupDao.insertProductCategories(
                    p.productCategories.map {
                        ProductCategoryEntity(it.id, it.englishName, it.teluguName, it.isDefault, it.sortOrder, it.isActive, it.createdAt, it.updatedAt, it.parentCategoryId)
                    }.ifEmpty { DefaultCategories.seedList }
                )
                backupDao.insertSizeSystems(
                    p.sizeSystems.map {
                        SizeSystemEntity(it.id, it.code, it.name, it.teluguName, it.isDefault, it.sortOrder, it.isActive, it.createdAt, it.updatedAt)
                    }.ifEmpty { DefaultSizeSystems.systems }
                )
                backupDao.insertSizeOptions(
                    p.sizeOptions.map {
                        SizeOptionEntity(it.id, it.sizeSystemId, it.label, it.teluguLabel, it.sortOrder, it.isDefault, it.isActive, it.createdAt, it.updatedAt)
                    }.ifEmpty { DefaultSizeSystems.options }
                )
                backupDao.insertColorOptions(
                    p.colorOptions.map {
                        ColorOptionEntity(it.id, it.name, it.teluguName, it.hexCode, it.imageUri, it.isDefault, it.sortOrder, it.isActive, it.createdAt, it.updatedAt)
                    }.ifEmpty { DefaultColorOptions.seedList }
                )
                backupDao.insertExpenseCategories(
                    p.expenseCategories.map {
                        ExpenseCategoryEntity(it.id, it.englishName, it.teluguName, parseEnum(it.legacyCategory, ExpenseCategory.OTHER), it.isDefault, it.sortOrder, it.isActive, it.createdAt, it.updatedAt)
                    }.ifEmpty { DefaultExpenseCategories.seedList }
                )
                backupDao.insertFinancialAccounts(
                    p.financialAccounts.map {
                        FinancialAccountEntity(it.id, it.name, it.teluguName, parseEnum(it.type, FinancialAccountType.CASH), it.bankName, it.accountNumberLast4, it.openingBalancePaise, it.isDefault, it.isActive, it.sortOrder, it.createdAt, it.updatedAt)
                    }.ifEmpty { DefaultFinancialAccounts.seedList }
                )
                backupDao.insertCustomers(
                    p.customers.map {
                        CustomerEntity(it.id, it.name, it.mobileNumber, it.address, it.openingBalancePaise, it.notes, it.isArchived, it.createdAt, it.updatedAt, parseEnum(it.syncStatus, SyncStatus.PENDING))
                    }
                )
                backupDao.insertCustomerLedger(
                    p.customerLedger.map {
                        CustomerLedgerEntity(it.id, it.customerId, parseEnum(it.type, LedgerEntryType.ADJUSTMENT), parseEnum(it.direction, LedgerDirection.DEBIT), it.amountPaise, it.description, parseEnum(it.paymentMethod, PaymentMethod.NONE), it.referenceNumber, it.notes, it.relatedEntryId, it.idempotencyKey, it.transactionTimestamp, it.createdAt, parseEnum(it.syncStatus, SyncStatus.PENDING))
                    }
                )
                backupDao.insertSuppliers(
                    p.suppliers.map {
                        SupplierEntity(it.id, it.name, it.businessName, it.phoneNumber, it.whatsappNumber, it.address, it.openingBalancePaise, it.notes, it.isActive, it.createdAt, it.updatedAt, parseEnum(it.syncStatus, SyncStatus.PENDING))
                    }
                )
                backupDao.insertSupplierLedger(
                    p.supplierLedger.map {
                        SupplierLedgerEntity(it.id, it.supplierId, parseEnum(it.type, SupplierLedgerType.ADJUSTMENT), parseEnum(it.direction, SupplierLedgerDirection.CREDIT), it.amountPaise, it.description, parseEnum(it.paymentMethod, PaymentMethod.NONE), it.referenceTransactionId, it.relatedEntryId, it.notes, it.idempotencyKey, it.transactionTimestamp, it.createdAt, parseEnum(it.syncStatus, SyncStatus.PENDING))
                    }
                )
                backupDao.insertProducts(
                    p.products.map {
                        ProductEntity(
                            id = it.id,
                            name = it.name,
                            teluguName = it.teluguName,
                            englishName = it.englishName,
                            category = parseEnum(it.category, ProductCategory.OTHER),
                            categoryId = it.categoryId,
                            brand = it.brand,
                            barcode = it.barcode,
                            purchasePricePaise = it.purchasePricePaise,
                            sellingPricePaise = it.sellingPricePaise,
                            mrpPaise = it.mrpPaise,
                            availableQuantityMilli = it.availableQuantityMilli,
                            unit = parseEnum(it.unit, ProductUnit.PIECE),
                            minStockMilli = it.minStockMilli,
                            supplierId = it.supplierId,
                            imageUri = attachmentUriRemap[it.imageUri] ?: it.imageUri,
                            gstRateBps = it.gstRateBps,
                            hsnCode = it.hsnCode,
                            isActive = it.isActive,
                            createdAt = it.createdAt,
                            updatedAt = it.updatedAt,
                            syncStatus = parseEnum(it.syncStatus, SyncStatus.PENDING),
                            sku = it.sku,
                            subcategoryId = it.subcategoryId,
                            subcategoryName = it.subcategoryName,
                            description = it.description,
                            fabricMaterial = it.fabricMaterial,
                            patternDesign = it.patternDesign,
                            genderCollection = it.genderCollection,
                            seasonOccasion = it.seasonOccasion,
                            galleryImageUrisJson = it.galleryImageUrisJson,
                            hasVariants = it.hasVariants,
                        )
                    }
                )
                backupDao.insertProductVariants(
                    p.productVariants.map {
                        ProductVariantEntity(
                            id = it.id,
                            productId = it.productId,
                            sizeOptionId = it.sizeOptionId,
                            sizeLabel = it.sizeLabel,
                            colorOptionId = it.colorOptionId,
                            colorName = it.colorName,
                            colorHex = it.colorHex,
                            colorImageUri = attachmentUriRemap[it.colorImageUri] ?: it.colorImageUri,
                            sku = it.sku,
                            barcode = it.barcode,
                            purchasePricePaise = it.purchasePricePaise,
                            sellingPricePaise = it.sellingPricePaise,
                            mrpPaise = it.mrpPaise,
                            availableQuantityMilli = it.availableQuantityMilli,
                            lowStockThresholdMilli = it.lowStockThresholdMilli,
                            isActive = it.isActive,
                            createdAt = it.createdAt,
                            updatedAt = it.updatedAt,
                            syncStatus = parseEnum(it.syncStatus, SyncStatus.PENDING),
                        )
                    }
                )
                backupDao.insertVariantStockMovements(
                    p.variantStockMovements.map {
                        VariantStockMovementEntity(
                            id = it.id,
                            variantId = it.variantId,
                            productId = it.productId,
                            movementType = parseEnum(it.movementType, StockMovementType.MANUAL_ADJUSTMENT),
                            quantityDeltaMilli = it.quantityDeltaMilli,
                            previousStockMilli = it.previousStockMilli,
                            newStockMilli = it.newStockMilli,
                            referenceTransactionId = it.referenceTransactionId,
                            reason = it.reason,
                            notes = it.notes,
                            timestamp = it.timestamp,
                            syncStatus = parseEnum(it.syncStatus, SyncStatus.PENDING),
                        )
                    }
                )
                backupDao.insertStockMovements(
                    p.stockMovements.map {
                        StockMovementEntity(it.id, it.productId, parseEnum(it.movementType, StockMovementType.MANUAL_ADJUSTMENT), it.quantityDeltaMilli, it.previousStockMilli, it.newStockMilli, it.referenceTransactionId, it.reason, it.notes, it.timestamp, parseEnum(it.syncStatus, SyncStatus.PENDING), it.variantId, it.variantLabelSnapshot)
                    }
                )
                backupDao.insertSales(
                    p.sales.map {
                        SaleEntity(it.id, it.invoiceNumber, it.customerId, it.customerNameSnapshot, it.productId, it.productNameSnapshot, it.quantityMilli, it.subtotalPaise, it.itemDiscountTotalPaise, it.discountPaise, it.taxPaise, it.isTaxInclusive, it.totalAmountPaise, it.paidAmountPaise, it.creditAmountPaise, parseEnum(it.saleType, SaleType.CASH_SALE), parseEnum(it.paymentMethod, PaymentMethod.CASH), parseEnum(it.status, SaleStatus.COMPLETED), it.description, it.notes, it.idempotencyKey, it.saleTimestamp, it.createdAt, it.updatedAt, parseEnum(it.syncStatus, SyncStatus.PENDING))
                    }
                )
                backupDao.insertSaleItems(
                    p.saleItems.map {
                        SaleItemEntity(
                            id = it.id,
                            saleId = it.saleId,
                            productId = it.productId,
                            productNameSnapshot = it.productNameSnapshot,
                            productTeluguNameSnapshot = it.productTeluguNameSnapshot,
                            unit = parseEnum(it.unit, ProductUnit.PIECE),
                            unitPricePaise = it.unitPricePaise,
                            regularUnitPricePaise = it.regularUnitPricePaise ?: it.unitPricePaise,
                            manualUnitPricePaise = it.manualUnitPricePaise ?: it.unitPricePaise,
                            itemDiscountType = parseEnum(it.itemDiscountType, ItemDiscountType.NONE),
                            itemDiscountPercentBps = it.itemDiscountPercentBps,
                            itemDiscountUnitPaise = it.itemDiscountUnitPaise,
                            itemDiscountLinePaise = it.itemDiscountLinePaise,
                            mrpSnapshotPaise = it.mrpSnapshotPaise,
                            purchasePriceSnapshotPaise = it.purchasePriceSnapshotPaise,
                            quantityMilli = it.quantityMilli,
                            returnedQuantityMilli = it.returnedQuantityMilli,
                            gstRateBps = it.gstRateBps,
                            taxPaise = it.taxPaise,
                            isTaxInclusive = it.isTaxInclusive,
                            belowCostConfirmed = it.belowCostConfirmed,
                            lineTotalPaise = it.lineTotalPaise,
                            variantId = it.variantId,
                            variantSkuSnapshot = it.variantSkuSnapshot,
                            sizeLabelSnapshot = it.sizeLabelSnapshot,
                            colorNameSnapshot = it.colorNameSnapshot,
                            colorHexSnapshot = it.colorHexSnapshot,
                            variantBarcodeSnapshot = it.variantBarcodeSnapshot,
                            exchangedQuantityMilli = it.exchangedQuantityMilli,
                        )
                    }
                )
                backupDao.insertPayments(
                    p.payments.map {
                        PaymentEntity(it.id, it.saleId, it.customerId, parseEnum(it.paymentMethod, PaymentMethod.CASH), it.amountPaise, parseEnum(it.direction, PaymentDirection.INFLOW), it.referenceNumber, it.notes, it.timestamp, parseEnum(it.syncStatus, SyncStatus.PENDING))
                    }
                )
                backupDao.insertSalesReturns(
                    p.salesReturns.map {
                        SalesReturnEntity(it.id, it.returnNumber, it.saleId, it.invoiceNumberSnapshot, it.customerId, it.customerNameSnapshot, it.totalRefundPaise, it.cashOrUpiRefundPaise, it.creditAdjustedPaise, parseEnum(it.refundMethod, PaymentMethod.CASH), it.reason, it.notes, it.idempotencyKey, it.returnTimestamp, parseEnum(it.syncStatus, SyncStatus.PENDING))
                    }
                )
                backupDao.insertSalesReturnItems(
                    p.salesReturnItems.map {
                        SalesReturnItemEntity(
                            id = it.id,
                            salesReturnId = it.salesReturnId,
                            saleItemId = it.saleItemId,
                            productId = it.productId,
                            productNameSnapshot = it.productNameSnapshot,
                            unit = parseEnum(it.unit, ProductUnit.PIECE),
                            unitPricePaise = it.unitPricePaise,
                            returnedQuantityMilli = it.returnedQuantityMilli,
                            refundAmountPaise = it.refundAmountPaise,
                            variantId = it.variantId,
                            variantSkuSnapshot = it.variantSkuSnapshot,
                            sizeLabelSnapshot = it.sizeLabelSnapshot,
                            colorNameSnapshot = it.colorNameSnapshot,
                            colorHexSnapshot = it.colorHexSnapshot,
                            isResalable = it.isResalable,
                            conditionNotes = it.conditionNotes,
                        )
                    }
                )
                backupDao.insertSalesExchanges(
                    p.salesExchanges.map {
                        SalesExchangeEntity(
                            id = it.id,
                            exchangeNumber = it.exchangeNumber,
                            originalSaleId = it.originalSaleId,
                            invoiceNumberSnapshot = it.invoiceNumberSnapshot,
                            customerId = it.customerId,
                            customerNameSnapshot = it.customerNameSnapshot,
                            returnedValuePaise = it.returnedValuePaise,
                            replacementValuePaise = it.replacementValuePaise,
                            priceDifferencePaise = it.priceDifferencePaise,
                            additionalPaidPaise = it.additionalPaidPaise,
                            refundGivenPaise = it.refundGivenPaise,
                            creditAdjustedPaise = it.creditAdjustedPaise,
                            creditAddedPaise = it.creditAddedPaise,
                            settlementMethod = parseEnum(it.settlementMethod, PaymentMethod.NONE),
                            reason = it.reason,
                            notes = it.notes,
                            idempotencyKey = it.idempotencyKey,
                            exchangeTimestamp = it.exchangeTimestamp,
                            syncStatus = parseEnum(it.syncStatus, SyncStatus.PENDING),
                        )
                    }
                )
                backupDao.insertSalesExchangeItems(
                    p.salesExchangeItems.map {
                        SalesExchangeItemEntity(
                            id = it.id,
                            exchangeId = it.exchangeId,
                            originalSaleItemId = it.originalSaleItemId,
                            returnedProductId = it.returnedProductId,
                            returnedVariantId = it.returnedVariantId,
                            returnedProductNameSnapshot = it.returnedProductNameSnapshot,
                            returnedSizeLabelSnapshot = it.returnedSizeLabelSnapshot,
                            returnedColorNameSnapshot = it.returnedColorNameSnapshot,
                            returnedColorHexSnapshot = it.returnedColorHexSnapshot,
                            returnedSkuSnapshot = it.returnedSkuSnapshot,
                            returnedQuantityMilli = it.returnedQuantityMilli,
                            returnedUnitPricePaise = it.returnedUnitPricePaise,
                            returnedLineValuePaise = it.returnedLineValuePaise,
                            returnedItemResalable = it.returnedItemResalable,
                            replacementProductId = it.replacementProductId,
                            replacementVariantId = it.replacementVariantId,
                            replacementProductNameSnapshot = it.replacementProductNameSnapshot,
                            replacementSizeLabelSnapshot = it.replacementSizeLabelSnapshot,
                            replacementColorNameSnapshot = it.replacementColorNameSnapshot,
                            replacementColorHexSnapshot = it.replacementColorHexSnapshot,
                            replacementSkuSnapshot = it.replacementSkuSnapshot,
                            replacementBarcodeSnapshot = it.replacementBarcodeSnapshot,
                            replacementQuantityMilli = it.replacementQuantityMilli,
                            replacementUnitPricePaise = it.replacementUnitPricePaise,
                            replacementUnitCostSnapshotPaise = it.replacementUnitCostSnapshotPaise,
                            replacementLineValuePaise = it.replacementLineValuePaise,
                        )
                    }
                )
                backupDao.insertDamagedStockRecords(
                    p.damagedStockRecords.map {
                        DamagedStockRecordEntity(
                            id = it.id,
                            productId = it.productId,
                            variantId = it.variantId,
                            productNameSnapshot = it.productNameSnapshot,
                            sizeLabelSnapshot = it.sizeLabelSnapshot,
                            colorNameSnapshot = it.colorNameSnapshot,
                            skuSnapshot = it.skuSnapshot,
                            quantityMilli = it.quantityMilli,
                            unitCostSnapshotPaise = it.unitCostSnapshotPaise,
                            sourceType = it.sourceType,
                            sourceId = it.sourceId,
                            saleId = it.saleId,
                            reason = it.reason,
                            notes = it.notes,
                            timestamp = it.timestamp,
                            syncStatus = parseEnum(it.syncStatus, SyncStatus.PENDING),
                        )
                    }
                )
                backupDao.insertPurchases(
                    p.purchases.map {
                        PurchaseEntity(
                            id = it.id,
                            purchaseNumber = it.purchaseNumber,
                            supplierInvoiceNumber = it.supplierInvoiceNumber,
                            supplierId = it.supplierId,
                            supplierNameSnapshot = it.supplierNameSnapshot,
                            subtotalPaise = it.subtotalPaise,
                            discountPaise = it.discountPaise,
                            taxPaise = it.taxPaise,
                            additionalChargesPaise = it.additionalChargesPaise,
                            totalAmountPaise = it.totalAmountPaise,
                            paidAmountPaise = it.paidAmountPaise,
                            creditAmountPaise = it.creditAmountPaise,
                            paymentStatus = parseEnum(it.paymentStatus, PurchasePaymentStatus.UNPAID),
                            paymentMethod = parseEnum(it.paymentMethod, PaymentMethod.NONE),
                            accountId = it.accountId,
                            status = parseEnum(it.status, PurchaseStatus.COMPLETED),
                            notes = it.notes,
                            replacedByPurchaseId = it.replacedByPurchaseId,
                            reversalOfPurchaseId = it.reversalOfPurchaseId,
                            idempotencyKey = it.idempotencyKey,
                            purchaseTimestamp = it.purchaseTimestamp,
                            createdAt = it.createdAt,
                            updatedAt = it.updatedAt,
                            syncStatus = parseEnum(it.syncStatus, SyncStatus.PENDING),
                            dueDate = it.dueDate,
                            invoiceImageUri = attachmentUriRemap[it.invoiceImageUri] ?: it.invoiceImageUri,
                            isTaxInclusive = it.isTaxInclusive,
                        )
                    }
                )
                backupDao.insertPurchaseItems(
                    p.purchaseItems.map {
                        PurchaseItemEntity(
                            id = it.id,
                            purchaseId = it.purchaseId,
                            productId = it.productId,
                            productNameSnapshot = it.productNameSnapshot,
                            productTeluguNameSnapshot = it.productTeluguNameSnapshot,
                            unit = parseEnum(it.unit, ProductUnit.PIECE),
                            quantityMilli = it.quantityMilli,
                            returnedQuantityMilli = it.returnedQuantityMilli,
                            purchasePricePaise = it.purchasePricePaise,
                            discountPaise = it.discountPaise,
                            gstRateBps = it.gstRateBps,
                            taxPaise = it.taxPaise,
                            lineTotalPaise = it.lineTotalPaise,
                            variantId = it.variantId,
                            variantSkuSnapshot = it.variantSkuSnapshot,
                            sizeLabelSnapshot = it.sizeLabelSnapshot,
                            colorNameSnapshot = it.colorNameSnapshot,
                            colorHexSnapshot = it.colorHexSnapshot,
                            mrpPaiseSnapshot = it.mrpPaiseSnapshot,
                            sellingPricePaiseSnapshot = it.sellingPricePaiseSnapshot,
                            additionalCostPaise = it.additionalCostPaise,
                            supplierSkuSnapshot = it.supplierSkuSnapshot,
                            barcodeSnapshot = it.barcodeSnapshot,
                            isTaxInclusive = it.isTaxInclusive,
                        )
                    }
                )
                backupDao.insertSupplierPayments(
                    p.supplierPayments.map {
                        SupplierPaymentEntity(it.id, it.paymentNumber, it.supplierId, it.purchaseId, it.accountId, parseEnum(it.paymentMethod, PaymentMethod.CASH), it.amountPaise, it.isAdvance, it.referenceNumber, it.notes, it.isReversed, it.reversalOfPaymentId, it.replacedByPaymentId, it.idempotencyKey, it.paymentTimestamp, it.createdAt, it.updatedAt, parseEnum(it.syncStatus, SyncStatus.PENDING))
                    }
                )
                backupDao.insertPurchaseReturns(
                    p.purchaseReturns.map {
                        PurchaseReturnEntity(it.id, it.returnNumber, it.purchaseId, it.purchaseNumberSnapshot, it.supplierId, it.supplierNameSnapshot, it.totalReturnPaise, it.supplierCreditAdjustedPaise, it.refundReceivedPaise, it.refundAccountId, parseEnum(it.refundMethod, PaymentMethod.NONE), parseEnum(it.reasonType, PurchaseReturnReason.OTHER), it.reasonNotes, it.idempotencyKey, it.returnTimestamp, parseEnum(it.syncStatus, SyncStatus.PENDING))
                    }
                )
                backupDao.insertPurchaseReturnItems(
                    p.purchaseReturnItems.map {
                        PurchaseReturnItemEntity(
                            id = it.id,
                            purchaseReturnId = it.purchaseReturnId,
                            purchaseItemId = it.purchaseItemId,
                            productId = it.productId,
                            productNameSnapshot = it.productNameSnapshot,
                            unit = parseEnum(it.unit, ProductUnit.PIECE),
                            unitCostPaise = it.unitCostPaise,
                            returnedQuantityMilli = it.returnedQuantityMilli,
                            returnAmountPaise = it.returnAmountPaise,
                            variantId = it.variantId,
                            variantSkuSnapshot = it.variantSkuSnapshot,
                            sizeLabelSnapshot = it.sizeLabelSnapshot,
                            colorNameSnapshot = it.colorNameSnapshot,
                            colorHexSnapshot = it.colorHexSnapshot,
                        )
                    }
                )
                backupDao.insertExpenses(
                    p.expenses.map {
                        ExpenseEntity(
                            id = it.id,
                            title = it.title,
                            category = parseEnum(it.category, ExpenseCategory.OTHER),
                            categoryId = it.categoryId,
                            categoryNameSnapshot = it.categoryNameSnapshot,
                            amountPaise = it.amountPaise,
                            paymentMethod = parseEnum(it.paymentMethod, PaymentMethod.CASH),
                            accountId = it.accountId,
                            referenceNumber = it.referenceNumber,
                            receiptImageUri = attachmentUriRemap[it.receiptImageUri] ?: it.receiptImageUri,
                            notes = it.notes,
                            isReversed = it.isReversed,
                            reversalOfExpenseId = it.reversalOfExpenseId,
                            replacedByExpenseId = it.replacedByExpenseId,
                            idempotencyKey = it.idempotencyKey,
                            expenseTimestamp = it.expenseTimestamp,
                            createdAt = it.createdAt,
                            updatedAt = it.updatedAt,
                            syncStatus = parseEnum(it.syncStatus, SyncStatus.PENDING),
                        )
                    }
                )
                backupDao.insertAccountTransactions(
                    p.accountTransactions.map {
                        AccountTransactionEntity(it.id, it.accountId, parseEnum(it.direction, AccountTxDirection.INFLOW), it.amountPaise, parseEnum(it.sourceType, AccountTxSourceType.ADJUSTMENT), it.sourceId, it.counterpartyAccountId, it.description, it.referenceNumber, it.isReversed, it.idempotencyKey, it.timestamp, it.createdAt)
                    }
                )
                backupDao.insertFinancialLedger(
                    p.financialLedger.map {
                        FinancialLedgerEntryEntity(it.id, parseEnum(it.transactionType, FinancialTransactionType.ADJUSTMENT), it.sourceId, parseEnum(it.direction, FinancialDirection.DEBIT), it.amountPaise, parseEnum(it.paymentMethod, PaymentMethod.NONE), it.accountId, it.partyId, it.partyName, it.description, it.isReversal, it.reversedEntryId, it.idempotencyKey, it.timestamp, it.createdAt)
                    }
                )
                backupDao.insertProductBatches(
                    p.productBatches.map {
                        ProductBatchEntity(it.id, it.productId, it.purchaseId, it.batchCode, it.purchasePricePaise, it.mrpPaise, it.initialQuantityMilli, it.remainingQuantityMilli, it.manufactureDate, it.expiryDate, it.purchaseDate, it.supplierId, it.notes, it.isActive, it.createdAt, it.updatedAt)
                    }
                )
                backupDao.insertBatchMovements(
                    p.batchMovements.map {
                        BatchStockMovementEntity(it.id, it.batchId, it.productId, parseEnum(it.movementType, BatchMovementType.MANUAL_ADJUSTMENT), it.quantityDeltaMilli, it.previousRemainingMilli, it.newRemainingMilli, it.referenceTransactionId, it.unitCostSnapshotPaise, it.notes, it.timestamp)
                    }
                )
                backupDao.insertReminderSettings(
                    p.reminderSettings.map {
                        ReminderSettingsEntity(it.id, it.notificationsEnabled, it.dueRemindersEnabled, it.supplierDueRemindersEnabled, it.lowStockAlertsEnabled, it.expiryAlertsEnabled, it.dailySummaryEnabled, it.weeklySummaryEnabled, it.reminderHour, it.reminderMinute, it.frequencyDays, it.expiryWarningDays, it.minimumDueThresholdPaise, it.updatedAt)
                    }.ifEmpty { listOf(ReminderSettingsEntity()) }
                )
                backupDao.insertNotificationHistory(
                    p.notificationHistory.map {
                        NotificationHistoryEntity(it.id, parseEnum(it.category, ReminderCategory.DAILY_SUMMARY), it.title, it.message, it.targetRoute, it.relatedEntityId, it.isRead, it.createdAt)
                    }
                )
                backupDao.insertSubscriptions(
                    p.subscriptions.map {
                        SubscriptionEntitlementEntity(it.id, parseEnum(it.planTier, BillingPlanTier.FREE), parseEnum(it.status, EntitlementStatus.FREE), it.productId, it.purchaseTokenHash, it.verificationHash, it.startsAt, it.expiresAt, it.lastVerifiedAt, it.source, it.updatedAt)
                    }.ifEmpty { listOf(SubscriptionEntitlementEntity()) }
                )
                db.cashClosingDao().insertClosings(
                    p.dailyCashClosings.map {
                        DailyCashClosingEntity(it.id, it.businessDateKey, it.dayStartMillis, it.dayEndMillis, it.cashAccountId, it.openingCashPaise, it.cashSalesPaise, it.cashCustomerCollectionsPaise, it.cashPurchaseRefundsPaise, it.cashTransfersInPaise, it.otherCashInflowsPaise, it.cashPurchasesPaise, it.cashSupplierPaymentsPaise, it.cashExpensesPaise, it.cashSalesRefundsPaise, it.cashTransfersOutPaise, it.otherCashOutflowsPaise, it.totalInflowsPaise, it.totalOutflowsPaise, it.expectedClosingPaise, it.actualCountedPaise, it.differencePaise, parseEnum(it.status, CashClosingStatus.CLOSED), it.notes, it.reopenCount, it.closedAt, it.updatedAt)
                    }
                )
                db.cashClosingDao().insertAudits(
                    p.cashClosingAudits.map {
                        CashClosingAuditEntity(it.id, it.closingId, it.businessDateKey, parseEnum(it.action, CashClosingAuditAction.CLOSED), it.expectedClosingPaise, it.actualCountedPaise, it.differencePaise, it.reasonNotes, it.timestamp)
                    }
                )

                // Post-restore record-count verification inside transaction (rolls back on any discrepancy)
                check(backupDao.getAllCustomers().size == p.customers.size) { "Customer restore verification mismatch" }
                check(backupDao.getAllProducts().size == p.products.size) { "Product restore verification mismatch" }
                check(backupDao.getAllProductVariants().size == p.productVariants.size) { "Product variant restore verification mismatch" }
                check(backupDao.getAllSales().size == p.sales.size) { "Sales restore verification mismatch" }
                check(backupDao.getAllSalesExchanges().size == p.salesExchanges.size) { "Sales exchange restore verification mismatch" }
                check(backupDao.getAllDamagedStockRecords().size == p.damagedStockRecords.size) { "Damaged stock restore verification mismatch" }
                check(backupDao.getAllPurchases().size == p.purchases.size) { "Purchase restore verification mismatch" }
                check(backupDao.getAllSuppliers().size == p.suppliers.size) { "Supplier restore verification mismatch" }
                check(backupDao.getAllExpenses().size == p.expenses.size) { "Expense restore verification mismatch" }
                check(db.cashClosingDao().getAllClosingsOnce().size == p.dailyCashClosings.size) { "Cash closing restore verification mismatch" }
            }

            prefs.setLanguage(p.userPrefs.languageCode)
            prefs.setOnboardingCompleted(p.userPrefs.isOnboardingCompleted)
            prefs.setDemoMode(p.userPrefs.isDemoMode)
            prefs.setAllowNegativeStock(p.userPrefs.allowNegativeStock)
            prefs.setTaxInclusivePricing(p.userPrefs.isTaxInclusivePricing)

            // Re-sync WorkManager reminder schedule with restored settings
            try {
                val restoredSettings = db.reminderDao().getSettingsOnce() ?: ReminderSettingsEntity()
                if (restoredSettings.notificationsEnabled) {
                    KiranaReminderWorker.schedule(context, restoredSettings, replaceExisting = true)
                } else {
                    KiranaReminderWorker.cancel(context)
                }
            } catch (_: Exception) {
                // Safe fallback in isolated test environments without WorkManager initialized
            }

            val meta = BackupMetadataEntity(
                backupType = if (createSafetySnapshot) BackupType.LOCAL_JSON_SAF else BackupType.LOCAL_SAFETY_SNAPSHOT,
                status = BackupStatus.VERIFIED_RESTORE,
                schemaVersion = preview.schemaVersion,
                checksumSha256 = preview.checksumSha256,
                recordCount = preview.recordCount,
                fileName = "Restored_${preview.createdAt}.json",
                fileSizeBytes = rawJson.toByteArray(Charsets.UTF_8).size.toLong(),
                notes = if (preview.schemaVersion < CURRENT_SCHEMA_VERSION) {
                    "Atomic restore completed (upgraded v${preview.schemaVersion} -> v$CURRENT_SCHEMA_VERSION)"
                } else {
                    "Atomic restore completed"
                },
                createdAt = now,
            )
            db.backupMetadataDao().insertBackup(meta)
            OperationResult.Success(meta)
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Restore failed"))
        }
    }

    /**
     * Normalizes older supported backup schema payloads (v1..v3) to match v4 invariants:
     * - Backfills opening product batches for positive-stock products when productBatches is empty.
     * - Ensures default reminder settings & free subscription rows exist.
     */
    internal fun normalizePayloadForCurrentSchema(
        schemaVersion: Int,
        payload: BackupPayloadDto,
        now: Long = System.currentTimeMillis(),
    ): BackupPayloadDto {
        if (schemaVersion >= CURRENT_SCHEMA_VERSION) return payload

        val migratedBatches = if (payload.productBatches.isEmpty()) {
            payload.products
                .filter { it.availableQuantityMilli > 0L }
                .map { prod ->
                    ProductBatchDto(
                        id = "opening_${prod.id}",
                        productId = prod.id,
                        purchaseId = null,
                        batchCode = "OPENING",
                        purchasePricePaise = prod.purchasePricePaise,
                        mrpPaise = prod.mrpPaise,
                        initialQuantityMilli = prod.availableQuantityMilli,
                        remainingQuantityMilli = prod.availableQuantityMilli,
                        manufactureDate = null,
                        expiryDate = null,
                        purchaseDate = prod.createdAt.takeIf { it > 0L } ?: now,
                        supplierId = prod.supplierId,
                        notes = "Migrated opening stock from backup v$schemaVersion",
                        isActive = prod.isActive,
                        createdAt = now,
                        updatedAt = now,
                    )
                }
        } else {
            payload.productBatches
        }

        val migratedMovements = if (payload.batchMovements.isEmpty() && migratedBatches.isNotEmpty()) {
            migratedBatches.map { b ->
                BatchMovementDto(
                    id = UUID.randomUUID().toString(),
                    batchId = b.id,
                    productId = b.productId,
                    movementType = BatchMovementType.OPENING.name,
                    quantityDeltaMilli = b.initialQuantityMilli,
                    previousRemainingMilli = 0L,
                    newRemainingMilli = b.remainingQuantityMilli,
                    referenceTransactionId = null,
                    unitCostSnapshotPaise = b.purchasePricePaise,
                    notes = "Migrated opening batch from backup v$schemaVersion",
                    timestamp = now,
                )
            }
        } else {
            payload.batchMovements
        }

        return payload.copy(
            productBatches = migratedBatches,
            batchMovements = migratedMovements,
        )
    }

    private fun computePayloadChecksum(payload: BackupPayloadDto): String {
        val raw = canonicalJson.encodeToString(payload)
        return sha256Hex(raw)
    }

    private fun computeRawPayloadChecksum(rawEnvelopeJson: String): String? {
        return try {
            val root = kotlinx.serialization.json.Json.parseToJsonElement(rawEnvelopeJson)
            val payloadEl = (root as? kotlinx.serialization.json.JsonObject)?.get("payload") ?: return null
            val canonicalRaw = canonicalJson.encodeToString(
                kotlinx.serialization.json.JsonElement.serializer(),
                payloadEl,
            )
            sha256Hex(canonicalRaw)
        } catch (_: Exception) {
            null
        }
    }

    private fun computeLegacyV4PayloadChecksum(payload: BackupPayloadDto): String {
        val rawV5 = canonicalJson.encodeToString(payload)
        val rawV4 = rawV5.replace(",\"dailyCashClosings\":[],\"cashClosingAudits\":[]", "")
        return sha256Hex(rawV4)
    }

    private fun collectAttachmentsForBackup(payload: BackupPayloadDto): Pair<List<BackupAttachmentDto>, Int> {
        val candidates = mutableListOf<Triple<String, String, Pair<String, String>>>()
        payload.products.forEach { if (it.imageUri.isNotBlank()) candidates.add(Triple("PRODUCT", it.id, "imageUri" to it.imageUri)) }
        payload.productVariants.forEach { if (it.colorImageUri.isNotBlank()) candidates.add(Triple("VARIANT", it.id, "colorImageUri" to it.colorImageUri)) }
        payload.purchases.forEach { if (it.invoiceImageUri.isNotBlank()) candidates.add(Triple("PURCHASE", it.id, "invoiceImageUri" to it.invoiceImageUri)) }
        payload.expenses.forEach { if (it.receiptImageUri.isNotBlank()) candidates.add(Triple("EXPENSE", it.id, "receiptImageUri" to it.receiptImageUri)) }

        val seenUris = HashSet<String>()
        val result = mutableListOf<BackupAttachmentDto>()
        var totalBytes = 0L
        var skipped = 0

        for ((ownerType, ownerId, fieldAndUri) in candidates) {
            val (fieldName, uriStr) = fieldAndUri
            if (!seenUris.add(uriStr)) continue
            val bytesAndMime = readAttachmentBytes(uriStr)
            if (bytesAndMime == null) {
                skipped++
                continue
            }
            val (bytes, mimeType) = bytesAndMime
            if (bytes.isEmpty() || bytes.size > MAX_SINGLE_ATTACHMENT_BYTES || totalBytes + bytes.size > MAX_TOTAL_ATTACHMENTS_BYTES) {
                skipped++
                continue
            }
            totalBytes += bytes.size
            val hash = sha256HexBytes(bytes)
            result.add(
                BackupAttachmentDto(
                    id = "att_${hash.take(12)}_${result.size}",
                    ownerType = ownerType,
                    ownerId = ownerId,
                    fieldName = fieldName,
                    originalUri = uriStr,
                    mimeType = mimeType,
                    sha256 = hash,
                    sizeBytes = bytes.size.toLong(),
                    base64Data = Base64.encodeToString(bytes, Base64.NO_WRAP),
                )
            )
        }
        return result to skipped
    }

    private fun readAttachmentBytes(uriStr: String): Pair<ByteArray, String>? {
        return try {
            val uri = Uri.parse(uriStr)
            when (uri.scheme?.lowercase()) {
                "file" -> {
                    val file = File(uri.path ?: return null)
                    if (!file.exists() || !file.isFile || file.length() > MAX_SINGLE_ATTACHMENT_BYTES) return null
                    val bytes = file.readBytes()
                    val mime = guessMimeFromPath(file.name)
                    bytes to mime
                }
                "content" -> {
                    val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                        val buffer = java.io.ByteArrayOutputStream()
                        val chunk = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val read = input.read(chunk)
                            if (read <= 0) break
                            total += read
                            if (total > MAX_SINGLE_ATTACHMENT_BYTES) return null
                            buffer.write(chunk, 0, read)
                        }
                        buffer.toByteArray()
                    } ?: return null
                    bytes to mime
                }
                null, "" -> {
                    val file = File(uriStr)
                    if (!file.exists() || !file.isFile || file.length() > MAX_SINGLE_ATTACHMENT_BYTES) return null
                    file.readBytes() to guessMimeFromPath(file.name)
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun restoreAttachmentsToFilesDir(attachments: List<BackupAttachmentDto>): Map<String, String> {
        val outDir = File(context.filesDir, "restored_attachments").apply { mkdirs() }
        val remap = LinkedHashMap<String, String>(attachments.size)
        for (att in attachments) {
            try {
                val decoded = Base64.decode(att.base64Data, Base64.DEFAULT)
                if (!sha256HexBytes(decoded).equals(att.sha256, ignoreCase = true)) continue
                val ext = extensionForMime(att.mimeType)
                val safeName = "${att.ownerType.lowercase()}_${att.sha256.take(16)}.$ext"
                val dest = File(outDir, safeName)
                dest.writeBytes(decoded)
                remap[att.originalUri] = Uri.fromFile(dest).toString()
            } catch (_: Exception) {
                // Non-fatal: retain original URI reference if writing fails
            }
        }
        return remap
    }

    private fun guessMimeFromPath(name: String): String = when {
        name.endsWith(".png", ignoreCase = true) -> "image/png"
        name.endsWith(".webp", ignoreCase = true) -> "image/webp"
        name.endsWith(".pdf", ignoreCase = true) -> "application/pdf"
        name.endsWith(".jpg", ignoreCase = true) || name.endsWith(".jpeg", ignoreCase = true) -> "image/jpeg"
        else -> "application/octet-stream"
    }

    private fun extensionForMime(mime: String): String = when {
        mime.contains("png", ignoreCase = true) -> "png"
        mime.contains("webp", ignoreCase = true) -> "webp"
        mime.contains("pdf", ignoreCase = true) -> "pdf"
        mime.contains("jpeg", ignoreCase = true) || mime.contains("jpg", ignoreCase = true) -> "jpg"
        else -> "bin"
    }

    private fun sha256Hex(raw: String): String = sha256HexBytes(raw.toByteArray(Charsets.UTF_8))

    private fun sha256HexBytes(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private inline fun <reified T : Enum<T>> parseEnum(value: String, fallback: T): T =
        try {
            enumValueOf<T>(value)
        } catch (_: Exception) {
            fallback
        }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 9
        private const val MAX_SINGLE_ATTACHMENT_BYTES = 2 * 1024 * 1024 // 2 MB per file
        private const val MAX_TOTAL_ATTACHMENTS_BYTES = 12 * 1024 * 1024 // 12 MB total embedded
    }
}
