# Naa Kirana (నా కిరాణా) — Phase 1, Phase 2, Phase 3 & Phase 4

**మీ షాప్ లెక్కలు… ఇక మీ చేతుల్లోనే!**

Naa Kirana is a native, offline-first Android retail and financial management application built in Kotlin and Jetpack Compose for individual Indian Kirana and grocery store owners.

## Key Features

### Phase 1 Foundation (Preserved)
- **Bilingual Experience (Telugu Primary & English Secondary):** Immediate live switching between తెలుగు (`res/values-te/strings.xml`) and English (`res/values/strings.xml`), preserving Telugu customer, supplier, expense, and product names regardless of UI language.
- **4-Step Shop Onboarding:** Welcome branding, language selection, shop profile setup, and persistent completion stored via Room + DataStore (fixed duplicate IME inset padding so soft-keyboard input on Step 3 renders cleanly).
- **Home Dashboard & Demo Mode:** Real-time Room-backed summary cards (Sales, Customer Udhaar, Supplier Due, Low Stock, Collections, Expenses, Gross Profit, Stock Valuation), quick actions, recent activity stream, and optional Demo Data Mode.
- **Customer Management & Udhaar Ledger:** Full customer CRUD with archiving/deletion protection, immutable append-only ledger (`OPENING_BALANCE`, `CREDIT_PURCHASE`, `MANUAL_DEBIT`, `PAYMENT_RECEIVED`, `ADJUSTMENT`, `REVERSAL`), exact `Long` paise arithmetic, and Android Share Sheet statement export.

### Phase 2 (Advanced Inventory, POS Billing & Automatic Stock Accounting)
- **Upgraded Product Management & 12 Bilingual Categories:**
  - Optional Telugu and English names, brand, barcode, GST rate (basis points), HSN code, active/inactive POS visibility toggle, product photo via Android Photo Picker (`PickVisualMedia`), and 8 units (`PIECE`, `PACKET`, `BOX`, `KG`, `GRAM`, `LITRE`, `ML`, `DOZEN`).
  - Exact integer milli-unit quantities (`1 unit = 1,000 milli-units`) and `BigDecimal` / `Long` paise arithmetic — zero floating-point rounding bugs.
  - **Friction-Free Quick Product & Stock Entry:** Only Product Name and Selling Price are required (Purchase Price, Initial Stock, and Min Stock default safely if left blank), with visible inline error feedback, inline `+ Stock` quick-restock buttons directly on `StockScreen`, and `QuickStockAddDialog`.
- **Fast POS Billing, Weight Presets & Returns:**
  - Search/barcode scan, category chips, weight presets (`100g`–`1.5kg` / `ml`–`L`), split payments (Cash + UPI + Card + Customer Credit), configurable negative-stock rule, partial/full `SalesReturnEntity` processing, sale cancellation/reversal, and Thermal 80mm / A4 PDF + `PrintManager` receipts.

### Phase 3 (Suppliers, Purchases, Expenses, Accounts & Financial Reports)
- **Supplier Management & Ledger (`SuppliersScreen`, `SupplierDetailScreen`, `SupplierLedgerScreen`):**
  - Full supplier CRUD (`SupplierEntity`: name, business name, phone, WhatsApp, address, opening payable, notes), derived payable balances from `SupplierLedgerEntity`, purchase & payment history, and safe archive/delete protection (blocked if outstanding payable != 0).
  - Supplier payments (`SupplierPaymentScreen`) against specific purchase bills or on-account/advance, with safe payment reversal/replacement that restores bill dues and refunds financial accounts without altering historical rows.
- **Multi-Item Purchase Entry & Returns (`PurchaseHistoryScreen`, `PurchaseEntryScreen`, `PurchaseDetailScreen`):**
  - Multi-item decimal quantity purchases (`0.50 kg`, `1.25 L`), item discounts, GST, bill-level discounts, transport/extra charges, and paid/partial/unpaid split tracking.
  - **Weighted-Average Purchase Cost:** Uses `BigDecimal` (`RoundingMode.HALF_UP`) across existing positive stock + incoming purchase quantity including proportional bill charges/discounts, updating `StockMovementEntity(PURCHASE)` and `SupplierLedgerEntity(PURCHASE_BILL)` atomically.
  - Safe purchase editing (replacement + cancellation reversal) and partial/full **Purchase Returns** (`PurchaseReturnEntity`) blocking over-returns, deducting inventory via `StockMovementType.PURCHASE_RETURN`, and allocating credit-note adjustment vs cash/bank refund inflow.
- **Shop Expenses & Dynamic Categories (`ExpensesScreen`, `AddEditExpenseScreen`, `ExpenseCategoriesScreen`):**
  - Expense entry linked to accounts (`Cash`, `UPI`, `Bank Account`, `Card / Other`) and optional receipt photo via `PickVisualMedia`.
  - 12 seeded Telugu/English Kirana expense categories + custom category CRUD with `DefaultCategoryProtected` / `CategoryInUse` safeguards, and immutable reversal-based safe editing/deleting.
- **Cash, UPI & Bank Accounts (`AccountsScreen`, `AccountDetailScreen`):**
  - Real-time liquid balances (`openingBalancePaise + inflows - outflows`), custom bank/wallet creation, opening balance editing, and 2-legged atomic **Internal Account Transfers** (`TRANSFER_OUT` / `TRANSFER_IN`) excluded from operating cash flow and P&L calculations.
- **Profit & Loss & Financial Reports (`ReportsScreen`):**
  - 8 date filters (`Today`, `Yesterday`, `This Week`, `7 Days`, `This Month`, `Previous Month`, `All Time`, `Custom DateRangePicker`).
  - Real calculated P&L Summary (`Net Sales`, `Estimated COGS`, `Gross Profit`, `Shop Expenses`, `Net Profit Estimate`), Collections & Payables, Operating Cash Inflow/Outflow per account, Category Expense Breakdown, Best-Selling Products, and Unified `FinancialLedgerEntryEntity` stream — without double-counting credit sales, customer udhaar collections, purchases, or internal transfers.

### Phase 4 (Customer Engagement, Smart Inventory, Business Intelligence, Backup & Entitlements)
- **Customer Engagement & WhatsApp (`CustomerDetailScreen`, `SaleDetailScreen`, `WhatsAppShareHelper`, `StatementPdfGenerator`):**
  - Purchase metrics strip (bill count, total purchase value, last purchase date), direct phone dialer (`ACTION_DIAL`), editable Telugu/English WhatsApp payment reminder dialog (`wa.me/<phone>` or Share Sheet fallback), date-range Customer Statement PDF & text export, and user-initiated WhatsApp receipt sharing.
- **Payment Reminders & Local Notifications (`RemindersScreen`, `ReminderRepository`, `KiranaReminderWorker`):**
  - `WorkManager` + `NotificationManager` channels for Customer Dues, Supplier Dues, Low Stock, Expiring/Expired Batches, and Daily/Weekly Business Summaries.
  - Android 13+ (`POST_NOTIFICATIONS`) permission prompt card, per-category toggles, configurable frequency & expiry warning thresholds, manual `Run Check Now`, and persistent `NotificationHistoryEntity` log.
- **Smart Inventory & Batch/Expiry Tracking (`BatchesScreen`, `ProductDetailScreen`, `AddEditProductScreen`, `PurchaseEntryScreen`):**
  - Optional batch codes & expiry dates on opening stock and purchase items (`ProductBatchEntity` & `BatchStockMovementEntity`).
  - **Automatic FEFO (First-Expiry-First-Out) Deduction:** POS billing allocates earliest-expiring non-expired stock first with weighted-average COGS snapshot; blocks expired batches unless the owner explicitly confirms an in-UI override (`pos_expired_override_dialog`); restores batches on sales returns; supports batch-level Expired/Damage write-offs (`BatchesScreen`).
- **Business Intelligence & Smart Reorder (`InsightsScreen`, `AnalyticsRepository`):**
  - Live Room-computed KPIs (Net Revenue, Period Growth %, Bill Count, Avg Bill Value, Cash vs Digital vs Credit split, Gross/Net Profit & Margin %, Expense Ratio %), custom `Canvas` daily trend chart, weekday sales distribution, Top Revenue / Top Margin / Fast / Slow / Non-Moving (30-day) product tabs, Category breakdown, Customer & Supplier intelligence, Expiry/Dead-stock risk valuation, and 30-day velocity-based **Smart Reorder Suggestions** (advisory only).
- **Offline-First Local Backup & Restore (`BackupRestoreScreen`, `BackupRepository`):**
  - Storage Access Framework (SAF) JSON export (`CreateDocument`) & import (`OpenDocument`) covering all Room tables + DataStore preferences, verified with canonical **SHA-256 checksum**, schema version validation, preview confirmation dialog, automatic pre-restore `LOCAL_SAFETY_SNAPSHOT` saved in `filesDir/safety_backups`, and atomic `@Transaction` database restore.
  - **Honest External Integration Status:** `UnconfiguredFirebaseBackupProvider` explicitly reports `CloudBackupNotConfigured` until Firebase project configuration & cloud storage rules are connected.
- **Free-Forever Core & Entitlement Architecture (`PremiumScreen`, `SubscriptionRepository`):**
  - Core Kirana operations (POS, Khata, Inventory/Batches, Suppliers/Purchases, Expenses/Accounts, Core Reports/PDF, WhatsApp Share, Local JSON Backup/Restore) are **always free forever** (`isCoreFreeForever = true`) with zero ads.
  - Local SHA-256 entitlement integrity verification (`TAMPER_RESET_FREE` on forged DB tampering) and `UnconfiguredPlayBillingGateway` that honestly reports `BillingNotConfigured` until Google Play Billing Console SKUs and server verification are configured.

## Tech Stack & Architecture

- **Language & UI:** Kotlin, Jetpack Compose, Material 3, Navigation Compose (`@Serializable` type-safe routes), CameraX, ML Kit Barcode Scanning, Coil, Noto Sans Telugu & Plus Jakarta Sans bundled fonts.
- **Architecture:** MVVM + Clean Repository Pattern + Manual Constructor DI (`AppContainer`).
- **Persistence:** Room SQLite v4 (`NaaKiranaDatabase`) with explicit non-destructive `MIGRATION_1_2`, `MIGRATION_2_3`, and `MIGRATION_3_4` (preserving all historical Phase 1–3 data and migrating positive stock into Opening Batches), `@Transaction` atomicity, Jetpack DataStore Preferences, and WorkManager (`SyncStatusWorker`, `KiranaReminderWorker`).

## Verification

- **Unit & Robolectric Test Suite (`gradle :app:testDebugUnitTest`):** **44/44 tests passed** across 10 suites (`NaaKiranaPhase4RobolectricTest`, `NaaKiranaPhase4UiRobolectricTest`, `NaaKiranaPhase3RobolectricTest`, `NaaKiranaPhase3UiRobolectricTest`, `NaaKiranaPhase2RobolectricTest`, `NaaKiranaPhase2UiRobolectricTest`, `NaaKiranaRepositoryRobolectricTest`, `NaaKiranaUiRobolectricTest`, `ExampleRobolectricTest`, `ExampleUnitTest`).
- **Build & Test Commands:**
  ```bash
  gradle :app:testDebugUnitTest
  gradle :app:assembleDebug
  ```
