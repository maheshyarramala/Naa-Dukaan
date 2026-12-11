# Naa Dukaan (నా దుకాణ్)

**మీ బట్టల షాప్ లెక్కలు… ఇక మీ చేతుల్లోనే!**
*Your clothing store inventory, POS billing, Udhaar ledger & accounts — right in your hands.*

**Naa Dukaan** is a native, 100% offline-first Android retail management application built in Kotlin and Jetpack Compose for Indian clothing and retail shop owners, with full bilingual support in **Telugu (తెలుగు)** and **English**.

- **Package ID:** `com.maheshyarramala.naadukaan`
- **Minimum Android Version:** Android 7.0 (API 24) · **Target SDK:** Android 16 (API 36)
- **Core Promise:** Offline-first, zero ads, exact rupee/paise accounting, and your shop data stays on your device (and your own Google Drive when you choose to back up).

---

## Download APK

Download the latest versioned `.apk` directly from the **[GitHub Releases](../../releases)** tab:

1. Open **[Releases](../../releases)** and select the latest version (e.g., `Naa Dukaan v1.0.0`).
2. Under **Assets**, download `NaaDukaan-v<version>-<code>-release.apk` (or `-debug.apk` if signing secrets aren't configured yet).
3. Verify integrity optionally with `SHA256SUMS.txt` and install on your Android device.

---

## Features

### 1. Bilingual Experience (Telugu & English) & Shop Profile
- **Live Language Switching:** Switch instantly between **తెలుగు** and **English** across the entire app while preserving your Telugu or English customer, product, supplier, and expense names.
- **Guided 4-Step Shop Setup:** Welcome onboarding, language picker, shop details setup, and custom **shop profile photo** upload via the zero-permission Android Photo Picker.
- **Smart Home Dashboard:** Real-time summary cards for Sales, Customer Udhaar, Supplier Payables, Low Stock alerts, Collections, Expenses, Gross Profit, and Stock Valuation, plus quick actions and recent activity.

### 2. Clothing & Garment Inventory Management
- **Variant Matrix (Size, Color, Brand, Fabric & Season):** Manage men's clothing and apparel products with custom size systems (S–XXL, waist/chest sizes, etc.), color options, brand, fabric, season, HSN/GST, barcode/SKU, and product photos.
- **Exact Accounting Arithmetic:** Uses integer milli-units (`1 unit = 1,000 milli-units`) and exact `Long` paise currency math — zero floating-point rounding bugs.
- **Batch, Expiry & Stock Controls:** Optional batch/expiry tracking with automatic **FEFO (First-Expiry-First-Out)** deduction, quick restock actions, damaged/write-off stock recording, and full stock movement history.

### 3. Fast POS Billing, Barcode Scanner & Receipts
- **Speedy Counter Billing:** Search by name or scan barcodes with **CameraX + ML Kit**, filter by category/size/color, customize manual selling prices and item/bill discounts, and accept **Split Payments** (Cash + UPI + Card + Customer Udhaar).
- **Sales Returns & Garment Exchanges:** Process partial or full returns and size/item exchanges directly from sale details, automatically adjusting stock, accounts, and customer balances.
- **Receipts & Printing:** Generate **Thermal 80mm PDF** and **A4 Invoice PDF** receipts, print via Android `PrintManager`, share formatted text receipts, or send directly via **WhatsApp**.

### 4. Customer Udhaar (Khata) Ledger & Reminders
- **Immutable Audit Ledger:** Complete customer CRUD with append-only ledger entries (`Opening Balance`, `Credit Purchase`, `Manual Debit`, `Payment Received`, `Adjustment`, `Reversal`) and safe transaction edit/cancel/reverse workflows.
- **One-Tap Collection & Statements:** Direct phone call shortcut, editable Telugu/English **WhatsApp payment reminders**, and date-range **Customer Statement PDF** & text export.

### 5. Suppliers, Purchases, Expenses & Cash/Bank Accounts
- **Suppliers & Multi-Item Purchases:** Track supplier payables, enter multi-item purchase bills with **weighted-average purchase cost** recalculation, record supplier payments, and process purchase returns.
- **Shop Expenses:** Categorized daily shop expenses with customizable bilingual categories and optional receipt photo attachments.
- **Cash, UPI, Bank & Card Accounts:** Track real-time balances across all payment accounts and record atomic 2-legged **Internal Account Transfers** (excluded from P&L and operating cash flow).

### 6. Owner Control Center, Business Intelligence & Daily Cash Closing
- **Profit & Loss & Financial Reports:** Filter across 8 presets (`Today`, `Yesterday`, `This Week`, `7 Days`, `This Month`, `Previous Month`, `All Time`, `Custom Range`) with real P&L summaries (Net Sales, COGS, Gross Profit, Shop Expenses, Net Profit).
- **Owner Control Center (BI):** Dedicated analytics screens for **Business Health**, **Clothing Size/Color/Brand Performance**, **Product Profitability**, **Inventory Intelligence & Smart Reorder Suggestions**, **Customer & Supplier Insights**, **Expense Intelligence**, and **Advanced Report Exports**.
- **Daily Cash Closing:** Reconcile expected vs. counted drawer cash at day-end with variance tracking and closing audit history.

### 7. Per-User Google Drive Backup, Local Backup & Nightly 9:00 PM Auto-Backup
- **Checksum-Protected JSON Backups:** Export and restore all Room tables and app preferences with **SHA-256 checksum verification**, schema validation, preview confirmation, database integrity check (`PRAGMA integrity_check`), and an automatic pre-restore local safety snapshot.
- **Your Own Google Drive Backup & Restore:** Save backups directly to and restore directly from **your own Google Drive** via Android Storage Access Framework (SAF) and direct Google Drive handoff — your data is never uploaded to any third-party developer server.
- **Nightly 9:00 PM Auto-Backup & Smart Alerts:** Built-in `WorkManager` scheduler runs an automatic safety backup every night at **9:00 PM** and delivers timely local notifications for customer dues, supplier dues, low stock, and daily summaries (with first-launch Android 13+ notification permission prompt).

### 8. App Security & Privacy
- **App Lock:** Protect your shop ledger with a custom **PIN** and optional **Biometric Unlock** (`BiometricPrompt`) with configurable auto-lock timing.
- **Built-in Legal & Transparency:** Includes in-app **Privacy Policy**, **Terms & Conditions**, and **About Us** screens under Settings.

### 9. Free-Forever Core & Optional Pro Upgrade
- **Always Free Core:** POS billing, Udhaar Khata, garment inventory, suppliers, purchases, expenses, accounts, PDF receipts, WhatsApp sharing, and local/Drive backup are free forever with zero ads.
- **Google Play Billing (`billing-ktx`):** Optional **Pro Monthly**, **Pro Yearly**, and **Lifetime Unlock** plans with localized pricing and purchase restoration.

---

## Tech Stack & Architecture

- **UI & Language:** Kotlin, Jetpack Compose, Material 3, Type-safe Navigation Compose, Bundled **Noto Sans Telugu** & **Plus Jakarta Sans** fonts.
- **Architecture:** MVVM + Clean Repository Pattern + Manual Constructor Dependency Injection (`AppContainer`).
- **Local Storage:** Room SQLite **v10** (40 entities with non-destructive migrations), Jetpack DataStore Preferences.
- **Background & Hardware:** `WorkManager` (nightly 9:00 PM auto-backup & payment/stock reminders), CameraX + ML Kit Barcode Scanning, Coil, BiometricPrompt, Google Play Billing 8.0.0.

---

## Automated CI/CD & Versioned Releases (GitHub Actions)

This repository includes two GitHub Actions workflows:

1. **Robolectric & Build CI (`.github/workflows/robolectric-ci.yml`)**
   - Runs on every push and pull request to `main` / `master`.
   - Executes all **27 JVM & Robolectric test suites**, uploads test reports, and verifies Debug APK + Release Kotlin compilation.

2. **Versioned APK/AAB Build & Publish (`.github/workflows/release-build-publish.yml`)**
   - **Automatic on push to `main` / `master`:** Automatically bumps the SemVer patch tag (`v1.0.0`, `v1.0.1`, ...), builds the versioned APK, generates `SHA256SUMS.txt`, and publishes a **GitHub Release**.
   - **Tag-based releases:** Push any SemVer tag (e.g. `git tag v1.2.0 && git push origin v1.2.0`) to build and release that exact version.
   - **Manual releases (`Actions -> Versioned APK/AAB Build & Publish -> Run workflow`):** Specify custom `version_name`, optional `version_code`, and optional Google Play upload track (`internal`, `alpha`, `beta`, `production`).

### Optional GitHub Repository Secrets (for Play Store Signed Releases)
Without secrets, the release workflow publishes a versioned installable Debug APK to GitHub Releases. To publish Play Store–signed Release APKs and AABs, add these secrets under **Settings → Secrets and variables → Actions**:

| Secret Name | Purpose |
| --- | --- |
| `KEYSTORE_BASE64` | Base64-encoded upload keystore (`.jks`) |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password (key alias: `upload`) |
| `PLAY_SERVICE_ACCOUNT_JSON` | *(Optional)* Google Play Console service account JSON for automated AAB upload |

---

## Building Locally

```bash
# Run the full JVM & Robolectric unit/UI test suite
./gradlew :app:testDebugUnitTest

# Build the Debug APK
./gradlew :app:assembleDebug

# Build a custom-versioned Debug APK
./gradlew :app:assembleDebug -PappVersionName=1.0.0 -PappVersionCode=10000
```

---

## Credits & Contact

- **Developer:** **Mahesh_Yarramala**
- **Email:** [devops.maheshbabu@gmail.com](mailto:devops.maheshbabu@gmail.com)
- **Instagram:** [@mahesh.yarramala](https://www.instagram.com/mahesh.yarramala)
