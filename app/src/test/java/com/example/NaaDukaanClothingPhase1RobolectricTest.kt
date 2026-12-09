package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocaleHelper
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.DefaultCategories
import com.example.data.local.entity.DefaultColorOptions
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.entity.DefaultSizeSystems
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.StockMovementType
import com.example.data.preferences.SettingsPreferences
import com.example.data.repository.AccountsRepository
import com.example.data.repository.BackupEnvelopeDto
import com.example.data.repository.BackupPayloadDto
import com.example.data.repository.BackupRepository
import com.example.data.repository.CatalogLookupMatch
import com.example.data.repository.ClothingCatalogRepository
import com.example.data.repository.ClothingProductRequest
import com.example.data.repository.ClothingVariantInput
import com.example.data.repository.CustomerRepository
import com.example.data.repository.FailureReason
import com.example.data.repository.FinancialAccountDto
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OperationResult
import com.example.data.repository.PosCartItemInput
import com.example.data.repository.PosPaymentSplitInput
import com.example.data.repository.PosSaleRequest
import com.example.data.repository.ProductCategoryDto
import com.example.data.repository.PurchaseItemInput
import com.example.data.repository.PurchaseRepository
import com.example.data.repository.PurchaseRequest
import com.example.data.repository.SalesAndExpenseRepository
import com.example.data.repository.ShopRepository
import com.example.data.repository.SupplierRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NaaDukaanClothingPhase1RobolectricTest {

    private lateinit var context: Context
    private lateinit var db: NaaKiranaDatabase
    private lateinit var prefs: SettingsPreferences
    private lateinit var catalogRepo: ClothingCatalogRepository
    private lateinit var inventoryRepo: InventoryRepository
    private lateinit var salesRepo: SalesAndExpenseRepository
    private lateinit var customerRepo: CustomerRepository
    private lateinit var supplierRepo: SupplierRepository
    private lateinit var purchaseRepo: PurchaseRepository
    private lateinit var accountsRepo: AccountsRepository
    private lateinit var shopRepo: ShopRepository
    private lateinit var backupRepo: BackupRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NaaKiranaDatabase::class.java)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        prefs = SettingsPreferences(context)
        catalogRepo = ClothingCatalogRepository(db)
        inventoryRepo = InventoryRepository(db)
        salesRepo = SalesAndExpenseRepository(db)
        customerRepo = CustomerRepository(db)
        supplierRepo = SupplierRepository(db)
        purchaseRepo = PurchaseRepository(db)
        accountsRepo = AccountsRepository(db)
        shopRepo = ShopRepository(db, prefs)
        backupRepo = BackupRepository(context, db, prefs)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `1_clothing_product_creation_with_full_attributes_gallery_and_subcategory`() = runTest {
        val subcatRes = catalogRepo.addSubcategory(
            parentCategoryId = "cat_mens_shirts",
            englishName = "Formal Shirts",
            teluguName = "ఫార్మల్ షర్టులు",
        )
        assertTrue(subcatRes is OperationResult.Success)
        val subcat = (subcatRes as OperationResult.Success).data
        assertEquals("cat_mens_shirts", subcat.parentCategoryId)

        val created = catalogRepo.createClothingProduct(
            ClothingProductRequest(
                name = "Men's Oxford Cotton Shirt",
                teluguName = "పురుషుల ఆక్స్‌ఫర్డ్ కాటన్ షర్ట్",
                englishName = "Men's Oxford Cotton Shirt",
                brand = "Raymond",
                categoryId = "cat_mens_shirts",
                subcategoryId = subcat.id,
                subcategoryName = subcat.englishName,
                description = "100% breathable combed cotton tailored shirt",
                sku = "RAY-OXF-001",
                barcode = "8901122334455",
                fabricMaterial = "Cotton",
                patternDesign = "Solid",
                genderCollection = "Men",
                seasonOccasion = "Formal",
                purchasePricePaise = 65_000L,
                sellingPricePaise = 119_900L,
                mrpPaise = 149_900L,
                openingQuantityMilli = 12_000L,
                unit = ProductUnit.PIECE,
                minStockMilli = 3_000L,
                imageUri = "content://media/shirt_front.jpg",
                galleryImageUris = listOf(
                    "content://media/shirt_front.jpg",
                    "content://media/shirt_back.jpg",
                    "content://media/shirt_closeup.jpg",
                ),
                gstRateBps = 1200,
                hsnCode = "6205",
                isActive = true,
            ),
        )
        assertTrue(created is OperationResult.Success)
        val saved = (created as OperationResult.Success).data.product
        assertEquals("Raymond", saved.brand)
        assertEquals("RAY-OXF-001", saved.sku)
        assertEquals("Cotton", saved.fabricMaterial)
        assertEquals("Solid", saved.patternDesign)
        assertEquals("Men", saved.genderCollection)
        assertEquals("Formal", saved.seasonOccasion)
        assertEquals(subcat.id, saved.subcategoryId)
        assertEquals(149_900L, saved.mrpPaise)
        assertEquals(1200, saved.gstRateBps)
        assertEquals("6205", saved.hsnCode)
        assertEquals(12_000L, saved.availableQuantityMilli)
        assertEquals(3, catalogRepo.decodeGalleryUris(saved.galleryImageUrisJson).size)
        assertFalse(saved.hasVariants)

        // Lookup by SKU and barcode
        val skuMatch = catalogRepo.findByBarcodeOrSku("ray-oxf-001")
        assertTrue(skuMatch is CatalogLookupMatch.ProductMatch)
        assertEquals(saved.id, (skuMatch as CatalogLookupMatch.ProductMatch).product.id)

        val barcodeMatch = catalogRepo.findByBarcodeOrSku("8901122334455")
        assertTrue(barcodeMatch is CatalogLookupMatch.ProductMatch)
    }

    @Test
    fun `2_multiple_size_systems_and_custom_sizes_crud_and_protection`() = runTest {
        val systems = catalogRepo.observeSizeSystemsWithOptions().first()
        assertEquals(DefaultSizeSystems.systems.size, systems.size)

        val alpha = systems.first { it.system.id == DefaultSizeSystems.SYSTEM_ALPHA_ID }
        assertEquals(listOf("XS", "S", "M", "L", "XL", "XXL", "XXXL"), alpha.sizes.map { it.label })

        val numeric = systems.first { it.system.id == DefaultSizeSystems.SYSTEM_NUMERIC_ID }
        assertEquals(listOf("28", "30", "32", "34", "36", "38", "40", "42"), numeric.sizes.map { it.label })

        val free = systems.first { it.system.id == DefaultSizeSystems.SYSTEM_FREE_ID }
        assertEquals(listOf("Free Size"), free.sizes.map { it.label })

        // Add custom size system and custom sizes
        val kidsSys = (catalogRepo.addSizeSystem("Kids Age", "పిల్లల వయసు") as OperationResult.Success).data
        assertFalse(kidsSys.isDefault)

        val size4Y = (catalogRepo.addSizeOption(kidsSys.id, "4-5Y", "4-5 ఏళ్ళు") as OperationResult.Success).data
        val size6Y = (catalogRepo.addSizeOption(kidsSys.id, "6-7Y", "6-7 ఏళ్ళు") as OperationResult.Success).data
        assertEquals("4-5Y", size4Y.label)
        assertEquals("6-7Y", size6Y.label)

        // Duplicate size label in same system rejected
        val dupSize = catalogRepo.addSizeOption(kidsSys.id, "4-5y")
        assertTrue(dupSize is OperationResult.Error && dupSize.reason is FailureReason.DuplicateOptionName)

        // Default size system and default size protected
        val delDefaultSys = catalogRepo.deleteCustomSizeSystem(DefaultSizeSystems.SYSTEM_ALPHA_ID)
        assertTrue(delDefaultSys is OperationResult.Error && delDefaultSys.reason == FailureReason.DefaultOptionProtected)
        val delDefaultSize = catalogRepo.deleteCustomSizeOption("sz_alpha_m")
        assertTrue(delDefaultSize is OperationResult.Error && delDefaultSize.reason == FailureReason.DefaultOptionProtected)

        // Custom unused size & system can be deleted
        assertTrue(catalogRepo.deleteCustomSizeOption(size6Y.id) is OperationResult.Success)
        assertTrue(catalogRepo.deleteCustomSizeSystem(kidsSys.id) is OperationResult.Success)
    }

    @Test
    fun `3_multiple_colors_hex_validation_custom_color_and_swatch_image`() = runTest {
        val seededColors = catalogRepo.observeActiveColors().first()
        assertEquals(DefaultColorOptions.seedList.size, seededColors.size)
        assertTrue(seededColors.any { it.name == "Black" && it.teluguName == "నలుపు" })
        assertTrue(seededColors.any { it.name == "Blue" && it.teluguName == "నీలం" })

        // Invalid hex rejected
        val badHex = catalogRepo.addColorOption("Emerald", "పచ్చ", "ZZZZZZ")
        assertTrue(badHex is OperationResult.Error && badHex.reason == FailureReason.InvalidColorHex)

        // 3-digit shorthand normalized to 6-digit uppercase hex + optional image URI
        val teal = (catalogRepo.addColorOption(
            name = "Peacock Teal",
            teluguName = "నెమలి రంగు",
            hexCode = "#089",
            imageUri = "content://media/swatch_teal.jpg",
        ) as OperationResult.Success).data
        assertEquals("#008899", teal.hexCode)
        assertEquals("content://media/swatch_teal.jpg", teal.imageUri)

        // Duplicate color name rejected (case-insensitive)
        val dup = catalogRepo.addColorOption("peacock teal", "", "#008899")
        assertTrue(dup is OperationResult.Error && dup.reason is FailureReason.DuplicateOptionName)

        // Update color
        val updated = (catalogRepo.updateColorOption(
            colorId = teal.id,
            name = "Royal Teal",
            teluguName = "రాయల్ టీల్",
            hexCode = "#0D9488",
            imageUri = "content://media/swatch_teal_v2.jpg",
        ) as OperationResult.Success).data
        assertEquals("Royal Teal", updated.name)
        assertEquals("#0D9488", updated.hexCode)

        // Default color protected from delete
        val defDel = catalogRepo.deleteCustomColorOption("clr_black")
        assertTrue(defDel is OperationResult.Error && defDel.reason == FailureReason.DefaultOptionProtected)

        // Unused custom color can be deleted
        assertTrue(catalogRepo.deleteCustomColorOption(teal.id) is OperationResult.Success)
    }

    @Test
    fun `4_variant_combinations_independent_stock_and_duplicate_combo_validation`() = runTest {
        val systems = catalogRepo.observeSizeSystemsWithOptions().first()
        val alphaSizes = systems.first { it.system.id == DefaultSizeSystems.SYSTEM_ALPHA_ID }.sizes
        val sizeM = alphaSizes.first { it.label == "M" }
        val sizeL = alphaSizes.first { it.label == "L" }
        val colors = catalogRepo.observeActiveColors().first()
        val black = colors.first { it.name == "Black" }
        val blue = colors.first { it.name == "Blue" }

        val generated = ClothingCatalogRepository.generateVariantCombinations(
            selectedSizes = listOf(sizeM, sizeL),
            selectedColors = listOf(black, blue),
            baseSkuPrefix = "MCS",
            productName = "Men's Cotton Shirt",
            defaultPurchasePaise = 50_000L,
            defaultSellingPaise = 89_900L,
            defaultMrpPaise = 99_900L,
            defaultLowStockMilli = 3_000L,
        )
        assertEquals(4, generated.size)

        // Assign distinct opening stock: Black/M=5, Black/L=8, Blue/M=4, Blue/L=6 -> total 23 pieces
        val configuredVariants = generated.map { v ->
            val qty = when ("${v.colorName}/${v.sizeLabel}") {
                "Black/M" -> 5_000L
                "Black/L" -> 8_000L
                "Blue/M" -> 4_000L
                "Blue/L" -> 6_000L
                else -> 0L
            }
            v.copy(
                availableQuantityMilli = qty,
                barcode = "8909${v.colorName.take(4).uppercase()}${v.sizeLabel}",
            )
        }

        val res = catalogRepo.createClothingProduct(
            ClothingProductRequest(
                name = "Men's Cotton Shirt",
                teluguName = "పురుషుల కాటన్ షర్ట్",
                englishName = "Men's Cotton Shirt",
                brand = "Allen Solly",
                categoryId = "cat_mens_shirts",
                sku = "MCS-PARENT",
                fabricMaterial = "Cotton",
                patternDesign = "Solid",
                genderCollection = "Men",
                purchasePricePaise = 50_000L,
                sellingPricePaise = 89_900L,
                mrpPaise = 99_900L,
                unit = ProductUnit.PIECE,
                variants = configuredVariants,
            ),
        )
        assertTrue(res is OperationResult.Success)
        val created = (res as OperationResult.Success).data
        assertTrue(created.product.hasVariants)
        assertEquals(23_000L, created.product.availableQuantityMilli)
        assertEquals(4, created.variants.size)

        val persisted = catalogRepo.getVariantsForProductOnce(created.product.id)
        assertEquals(5_000L, persisted.first { it.colorName == "Black" && it.sizeLabel == "M" }.availableQuantityMilli)
        assertEquals(8_000L, persisted.first { it.colorName == "Black" && it.sizeLabel == "L" }.availableQuantityMilli)
        assertEquals(4_000L, persisted.first { it.colorName == "Blue" && it.sizeLabel == "M" }.availableQuantityMilli)
        assertEquals(6_000L, persisted.first { it.colorName == "Blue" && it.sizeLabel == "L" }.availableQuantityMilli)

        // Lookup by variant barcode resolves to exact variant
        val blackM = persisted.first { it.colorName == "Black" && it.sizeLabel == "M" }
        val lookup = catalogRepo.findByBarcodeOrSku(blackM.barcode)
        assertTrue(lookup is CatalogLookupMatch.VariantMatch)
        assertEquals(blackM.id, (lookup as CatalogLookupMatch.VariantMatch).variant.id)

        // Duplicate (size, color) combination rejected
        val dupCombo = catalogRepo.createClothingProduct(
            ClothingProductRequest(
                name = "Duplicate Combo Shirt",
                purchasePricePaise = 40_000L,
                sellingPricePaise = 70_000L,
                variants = listOf(
                    ClothingVariantInput(
                        sizeLabel = "M",
                        colorName = "Black",
                        sku = "DUP-1",
                        purchasePricePaise = 40_000L,
                        sellingPricePaise = 70_000L,
                        availableQuantityMilli = 2_000L,
                    ),
                    ClothingVariantInput(
                        sizeLabel = "m",
                        colorName = "black",
                        sku = "DUP-2",
                        purchasePricePaise = 40_000L,
                        sellingPricePaise = 70_000L,
                        availableQuantityMilli = 3_000L,
                    ),
                ),
            ),
        )
        assertTrue(dupCombo is OperationResult.Error && dupCombo.reason is FailureReason.DuplicateVariantCombination)
    }

    @Test
    fun `5_duplicate_sku_and_barcode_validation_across_products_and_variants`() = runTest {
        val first = (catalogRepo.createClothingProduct(
            ClothingProductRequest(
                name = "Denim Jeans",
                sku = "JNS-BASE",
                barcode = "8901000000001",
                purchasePricePaise = 80_000L,
                sellingPricePaise = 140_000L,
                variants = listOf(
                    ClothingVariantInput(
                        sizeLabel = "32",
                        colorName = "Navy Blue",
                        sku = "JNS-NVY-32",
                        barcode = "8901000000032",
                        purchasePricePaise = 80_000L,
                        sellingPricePaise = 140_000L,
                        availableQuantityMilli = 6_000L,
                    ),
                ),
            ),
        ) as OperationResult.Success).data

        // 1. Duplicate variant SKU inside same request
        val dupInRequest = catalogRepo.createClothingProduct(
            ClothingProductRequest(
                name = "Kurti Set",
                purchasePricePaise = 50_000L,
                sellingPricePaise = 90_000L,
                variants = listOf(
                    ClothingVariantInput(
                        sizeLabel = "S",
                        colorName = "Red",
                        sku = "KRT-SAME",
                        purchasePricePaise = 50_000L,
                        sellingPricePaise = 90_000L,
                    ),
                    ClothingVariantInput(
                        sizeLabel = "M",
                        colorName = "Red",
                        sku = "krt-same",
                        purchasePricePaise = 50_000L,
                        sellingPricePaise = 90_000L,
                    ),
                ),
            ),
        )
        assertTrue(dupInRequest is OperationResult.Error && dupInRequest.reason is FailureReason.DuplicateSku)

        // 2. Duplicate SKU colliding with existing variant SKU
        val dupAcrossVariants = catalogRepo.createClothingProduct(
            ClothingProductRequest(
                name = "Another Jeans",
                sku = "JNS-NVY-32",
                purchasePricePaise = 70_000L,
                sellingPricePaise = 120_000L,
                openingQuantityMilli = 4_000L,
            ),
        )
        assertTrue(dupAcrossVariants is OperationResult.Error && dupAcrossVariants.reason is FailureReason.DuplicateSku)

        // 3. Duplicate barcode colliding with existing variant barcode
        val dupBarcode = catalogRepo.createClothingProduct(
            ClothingProductRequest(
                name = "Another Shirt",
                purchasePricePaise = 50_000L,
                sellingPricePaise = 90_000L,
                variants = listOf(
                    ClothingVariantInput(
                        sizeLabel = "L",
                        colorName = "White",
                        sku = "SHT-WHT-L",
                        barcode = "8901000000032",
                        purchasePricePaise = 50_000L,
                        sellingPricePaise = 90_000L,
                    ),
                ),
            ),
        )
        assertTrue(dupBarcode is OperationResult.Error && dupBarcode.reason == FailureReason.DuplicateBarcode)

        // 4. Updating variant with duplicate parent barcode rejected
        val variantId = first.variants.first().id
        val dupOnEdit = catalogRepo.updateVariantPricingAndCodes(
            variantId = variantId,
            purchasePricePaise = 80_000L,
            sellingPricePaise = 140_000L,
            mrpPaise = 159_900L,
            sku = "JNS-NVY-32",
            barcode = "8901000000001",
            lowStockThresholdMilli = 2_000L,
        )
        assertTrue(dupOnEdit is OperationResult.Error && dupOnEdit.reason == FailureReason.DuplicateBarcode)
    }

    @Test
    fun `6_variant_stock_adjustment_parent_sync_audit_history_and_negative_stock_block`() = runTest {
        val created = (catalogRepo.createClothingProduct(
            ClothingProductRequest(
                name = "Silk Kurti",
                purchasePricePaise = 60_000L,
                sellingPricePaise = 105_000L,
                variants = listOf(
                    ClothingVariantInput(
                        sizeLabel = "M",
                        colorName = "Maroon",
                        sku = "KRT-MRN-M",
                        purchasePricePaise = 60_000L,
                        sellingPricePaise = 105_000L,
                        availableQuantityMilli = 5_000L,
                        lowStockThresholdMilli = 2_000L,
                    ),
                    ClothingVariantInput(
                        sizeLabel = "L",
                        colorName = "Maroon",
                        sku = "KRT-MRN-L",
                        purchasePricePaise = 60_000L,
                        sellingPricePaise = 105_000L,
                        availableQuantityMilli = 7_000L,
                        lowStockThresholdMilli = 2_000L,
                    ),
                ),
            ),
        ) as OperationResult.Success).data

        val varM = created.variants.first { it.sizeLabel == "M" }
        val varL = created.variants.first { it.sizeLabel == "L" }
        assertEquals(12_000L, created.product.availableQuantityMilli)

        // Add +3 pcs to Maroon / M
        val added = catalogRepo.adjustVariantStock(
            variantId = varM.id,
            movementType = StockMovementType.PURCHASE,
            quantityMilli = 3_000L,
            reason = "Restocked Maroon M",
        )
        assertTrue(added is OperationResult.Success)
        assertEquals(8_000L, (added as OperationResult.Success).data.availableQuantityMilli)
        assertEquals(15_000L, inventoryRepo.getProductById(created.product.id)!!.availableQuantityMilli)

        // Subtract -2 pcs damage on Maroon / M -> 6 pcs left; Maroon / L unchanged (7 pcs)
        val damaged = catalogRepo.adjustVariantStock(
            variantId = varM.id,
            movementType = StockMovementType.DAMAGE,
            quantityMilli = 2_000L,
            reason = "Stain damage",
        )
        assertTrue(damaged is OperationResult.Success)
        assertEquals(6_000L, (damaged as OperationResult.Success).data.availableQuantityMilli)
        assertEquals(7_000L, db.productVariantDao().getVariantById(varL.id)!!.availableQuantityMilli)
        assertEquals(13_000L, inventoryRepo.getProductById(created.product.id)!!.availableQuantityMilli)

        // Attempt to subtract 10 pcs when only 6 pcs exist -> MUST fail with StockBelowZero
        val belowZero = catalogRepo.adjustVariantStock(
            variantId = varM.id,
            movementType = StockMovementType.MANUAL_ADJUSTMENT,
            quantityMilli = 10_000L,
            reason = "Count correction",
            isAdditionOverride = false,
        )
        assertTrue(belowZero is OperationResult.Error && belowZero.reason == FailureReason.StockBelowZero)
        assertEquals(6_000L, db.productVariantDao().getVariantById(varM.id)!!.availableQuantityMilli)

        // Verify both variant_stock_movements and stock_movements have snapshots
        val variantMoves = catalogRepo.observeVariantMovements(varM.id).first()
        assertEquals(3, variantMoves.size)
        val productMoves = inventoryRepo.observeMovementsForProduct(created.product.id).first()
        assertTrue(productMoves.any { it.variantId == varM.id && it.variantLabelSnapshot == "Maroon / M" })
    }

    @Test
    fun `7_variant_price_changes_preserve_completed_sale_historical_snapshots`() = runTest {
        val created = (catalogRepo.createClothingProduct(
            ClothingProductRequest(
                name = "Cotton Polo T-Shirt",
                purchasePricePaise = 35_000L,
                sellingPricePaise = 59_900L,
                mrpPaise = 69_900L,
                gstRateBps = 0,
                variants = listOf(
                    ClothingVariantInput(
                        sizeLabel = "L",
                        colorName = "Green",
                        sku = "POLO-GRN-L",
                        purchasePricePaise = 35_000L,
                        sellingPricePaise = 59_900L,
                        mrpPaise = 69_900L,
                        availableQuantityMilli = 10_000L,
                    ),
                ),
            ),
        ) as OperationResult.Success).data
        val product = created.product
        val variant = created.variants.first()

        // Complete a sale at original ₹599 price
        val saleRes = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = product.id,
                        quantityMilli = 2_000L,
                        variantId = variant.id,
                    ),
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 119_800L)),
            ),
        )
        assertTrue(saleRes is OperationResult.Success)
        val saleId = (saleRes as OperationResult.Success).data.sale.id

        // Change variant selling price to ₹749 and MRP to ₹899
        val priceEdit = catalogRepo.updateVariantPricingAndCodes(
            variantId = variant.id,
            purchasePricePaise = 42_000L,
            sellingPricePaise = 74_900L,
            mrpPaise = 89_900L,
            sku = "POLO-GRN-L-NEW",
            barcode = "8907777777777",
            lowStockThresholdMilli = 4_000L,
        )
        assertTrue(priceEdit is OperationResult.Success)
        val updatedVar = (priceEdit as OperationResult.Success).data
        assertEquals(74_900L, updatedVar.sellingPricePaise)
        assertEquals(89_900L, updatedVar.mrpPaise)
        assertEquals("POLO-GRN-L-NEW", updatedVar.sku)

        // Historical completed sale item snapshot MUST stay at ₹599 (59_900 paise)
        val historicalSale = salesRepo.getSaleWithDetailsOnce(saleId)!!
        assertEquals(59_900L, historicalSale.items.first().unitPricePaise)
        assertEquals(119_800L, historicalSale.sale.totalAmountPaise)
    }

    @Test
    fun `8_non_destructive_database_migration_v7_to_v8_preserves_all_data`() = runTest {
        val dbName = "naa_dukaan_migration_v7_to_v8_${System.nanoTime()}.db"
        context.deleteDatabase(dbName)

        val tempDb = Room.databaseBuilder(context, NaaKiranaDatabase::class.java, dbName)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        val seededCustomer = (CustomerRepository(tempDb).addCustomer(
            name = "Lakshmi Garments Customer",
            mobileNumber = "9848001122",
            address = "Vijayawada",
            openingBalancePaise = 25_000L,
            notes = "",
            openingDescription = "Opening",
        ) as OperationResult.Success).data
        val legacyProduct = (InventoryRepository(tempDb).addProductExact(
            name = "Legacy Saree",
            categoryId = "cat_rice",
            purchasePricePaise = 120_000L,
            sellingPricePaise = 180_000L,
            mrpPaise = 200_000L,
            initialQuantityMilli = 5_000L,
            unit = ProductUnit.PIECE,
            gstRateBps = 0,
            openingReason = "Opening",
        ) as OperationResult.Success).data
        val legacySale = (SalesAndExpenseRepository(tempDb).createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(legacyProduct.id, 1_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 180_000L)),
            ),
        ) as OperationResult.Success).data.sale
        tempDb.close()

        // Strip v8 tables & columns on raw SQLite to simulate a genuine v7 database file
        val dbFile = context.getDatabasePath(dbName)
        val raw = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE)
        raw.execSQL("PRAGMA foreign_keys = OFF")
        raw.execSQL("DROP TABLE IF EXISTS `variant_stock_movements`")
        raw.execSQL("DROP TABLE IF EXISTS `product_variants`")
        raw.execSQL("DROP TABLE IF EXISTS `color_options`")
        raw.execSQL("DROP TABLE IF EXISTS `size_options`")
        raw.execSQL("DROP TABLE IF EXISTS `size_systems`")
        raw.execSQL("DROP INDEX IF EXISTS `index_product_categories_parentCategoryId`")
        raw.execSQL("DROP INDEX IF EXISTS `index_products_sku`")
        raw.execSQL("DROP INDEX IF EXISTS `index_products_subcategoryId`")
        raw.execSQL("DROP INDEX IF EXISTS `index_stock_movements_variantId`")
        raw.execSQL("DROP INDEX IF EXISTS `index_sale_items_variantId`")
        raw.execSQL("DROP INDEX IF EXISTS `index_purchase_items_variantId`")
        raw.execSQL("DROP INDEX IF EXISTS `index_purchase_return_items_variantId`")

        // Seed legacy grocery categories and strip exact v8 columns from affected tables to form a true v7 DB
        raw.execSQL("DELETE FROM `product_categories`")
        raw.execSQL("ALTER TABLE `product_categories` DROP COLUMN `parentCategoryId`")
        raw.execSQL(
            """
            INSERT INTO `product_categories` (`id`,`englishName`,`teluguName`,`sortOrder`,`isDefault`,`isActive`,`createdAt`,`updatedAt`)
            VALUES ('cat_rice','Rice','బియ్యం',1,1,1,1000,1000),
                   ('cat_cooking_oil','Cooking Oil','వంట నూనె',2,1,1,1000,1000)
            """.trimIndent(),
        )
        listOf(
            "sku",
            "subcategoryId",
            "subcategoryName",
            "description",
            "fabricMaterial",
            "patternDesign",
            "genderCollection",
            "seasonOccasion",
            "galleryImageUrisJson",
            "hasVariants",
        ).forEach { col ->
            raw.execSQL("ALTER TABLE `products` DROP COLUMN `$col`")
        }
        raw.execSQL("ALTER TABLE `stock_movements` DROP COLUMN `variantId`")
        raw.execSQL("ALTER TABLE `stock_movements` DROP COLUMN `variantLabelSnapshot`")
        listOf("variantId", "variantSkuSnapshot", "sizeLabelSnapshot", "colorNameSnapshot").forEach { col ->
            raw.execSQL("ALTER TABLE `sale_items` DROP COLUMN `$col`")
            raw.execSQL("ALTER TABLE `purchase_items` DROP COLUMN `$col`")
        }
        listOf("dueDate", "invoiceImageUri", "isTaxInclusive").forEach { col ->
            raw.execSQL("ALTER TABLE `purchases` DROP COLUMN `$col`")
        }
        listOf(
            "colorHexSnapshot",
            "mrpPaiseSnapshot",
            "sellingPricePaiseSnapshot",
            "additionalCostPaise",
            "supplierSkuSnapshot",
            "barcodeSnapshot",
            "isTaxInclusive",
        ).forEach { col ->
            raw.execSQL("ALTER TABLE `purchase_items` DROP COLUMN `$col`")
        }
        listOf(
            "variantId",
            "variantSkuSnapshot",
            "sizeLabelSnapshot",
            "colorNameSnapshot",
            "colorHexSnapshot",
        ).forEach { col ->
            raw.execSQL("ALTER TABLE `purchase_return_items` DROP COLUMN `$col`")
        }
        raw.execSQL("DROP TABLE IF EXISTS `sales_exchange_items`")
        raw.execSQL("DROP TABLE IF EXISTS `sales_exchanges`")
        raw.execSQL("DROP TABLE IF EXISTS `damaged_stock_records`")
        raw.execSQL("DROP INDEX IF EXISTS `index_sales_return_items_variantId`")
        listOf("colorHexSnapshot", "variantBarcodeSnapshot", "exchangedQuantityMilli").forEach { col ->
            raw.execSQL("ALTER TABLE `sale_items` DROP COLUMN `$col`")
        }
        listOf(
            "variantId",
            "variantSkuSnapshot",
            "sizeLabelSnapshot",
            "colorNameSnapshot",
            "colorHexSnapshot",
            "isResalable",
            "conditionNotes",
        ).forEach { col ->
            raw.execSQL("ALTER TABLE `sales_return_items` DROP COLUMN `$col`")
        }

        raw.execSQL("PRAGMA user_version = 7")
        raw.execSQL("PRAGMA foreign_keys = ON")
        raw.close()

        // Re-open with Room v10 passing MIGRATION_7_8 + MIGRATION_8_9 + MIGRATION_9_10 — Room validates entire v10 schema strictly!
        val migrated = Room.databaseBuilder(context, NaaKiranaDatabase::class.java, dbName)
            .addMigrations(
                NaaKiranaDatabase.MIGRATION_7_8,
                NaaKiranaDatabase.MIGRATION_8_9,
                NaaKiranaDatabase.MIGRATION_9_10,
            )
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()

        // 1. Existing business records preserved 100%
        assertEquals(25_000L, CustomerRepository(migrated).getCustomerWithBalanceOnce(seededCustomer.id)!!.outstandingPaise)
        val preservedProd = InventoryRepository(migrated).getProductById(legacyProduct.id)!!
        assertEquals(4_000L, preservedProd.availableQuantityMilli)
        assertEquals("cat_rice", preservedProd.categoryId)
        assertNotNull(SalesAndExpenseRepository(migrated).getSaleWithDetailsOnce(legacySale.id))

        // 2. Unused legacy grocery category softly deactivated, referenced legacy category kept active
        val catOil = migrated.productCategoryDao().getCategoryById("cat_cooking_oil")!!
        assertFalse(catOil.isActive)
        val catRice = migrated.productCategoryDao().getCategoryById("cat_rice")!!
        assertTrue(catRice.isActive)

        // 3. Clothing categories, size systems, sizes, and colors seeded cleanly
        assertNotNull(migrated.productCategoryDao().getCategoryById("cat_mens_shirts"))
        assertEquals(DefaultSizeSystems.systems.size, migrated.backupDao().getAllSizeSystems().size)
        assertEquals(DefaultSizeSystems.options.size, migrated.sizeOptionDao().getAllOnce().size)
        assertEquals(DefaultColorOptions.seedList.size, migrated.colorOptionDao().getAllOnce().size)

        // 4. SQLite PRAGMA integrity_check healthy at schema v10
        val integrity = BackupRepository(context, migrated, prefs).runDatabaseIntegrityCheck()
        assertTrue(integrity.isHealthy)
        assertEquals(10, integrity.schemaVersion)

        migrated.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `9_backup_and_restore_clothing_variants_and_v6_backward_compatibility`() = runTest {
        shopRepo.completeOnboarding(
            shopName = "Sri Lakshmi Silks",
            ownerName = "Ramesh",
            mobileNumber = "9848123456",
            address = "Guntur",
            languageCode = LocaleHelper.LANG_TELUGU,
        )
        val customSys = (catalogRepo.addSizeSystem("Blouse Sizes", "బ్లౌజ్ సైజులు") as OperationResult.Success).data
        val customSize = (catalogRepo.addSizeOption(customSys.id, "36B", "36B") as OperationResult.Success).data
        val customColor = (catalogRepo.addColorOption("Magenta", "మెజెంటా", "#DB2777") as OperationResult.Success).data

        val created = (catalogRepo.createClothingProduct(
            ClothingProductRequest(
                name = "Kanchipuram Silk Saree",
                teluguName = "కాంచీపురం పట్టు చీర",
                brand = "Nalli",
                categoryId = "cat_sarees",
                fabricMaterial = "Pure Silk",
                patternDesign = "Zari Border",
                genderCollection = "Women",
                seasonOccasion = "Wedding",
                purchasePricePaise = 450_000L,
                sellingPricePaise = 699_900L,
                mrpPaise = 799_900L,
                galleryImageUris = listOf("content://media/saree1.jpg", "content://media/saree2.jpg"),
                variants = listOf(
                    ClothingVariantInput(
                        sizeOptionId = customSize.id,
                        sizeLabel = customSize.label,
                        colorOptionId = customColor.id,
                        colorName = customColor.name,
                        colorHex = customColor.hexCode,
                        sku = "KSS-MAG-36B",
                        barcode = "8909998887776",
                        purchasePricePaise = 450_000L,
                        sellingPricePaise = 699_900L,
                        mrpPaise = 799_900L,
                        availableQuantityMilli = 3_000L,
                    ),
                ),
            ),
        ) as OperationResult.Success).data

        catalogRepo.adjustVariantStock(
            variantId = created.variants.first().id,
            movementType = StockMovementType.PURCHASE,
            quantityMilli = 2_000L,
            reason = "New wedding stock",
        )

        val (exportedJson, _) = (backupRepo.exportBackupToJson() as OperationResult.Success).data
        val preview = (backupRepo.validateBackupJson(exportedJson) as OperationResult.Success).data
        assertEquals(BackupRepository.CURRENT_SCHEMA_VERSION, preview.schemaVersion)
        assertEquals(1, preview.productsCount)

        val restoreRes = backupRepo.restoreFromJson(exportedJson)
        assertTrue(restoreRes is OperationResult.Success)

        val restoredProd = inventoryRepo.getProductById(created.product.id)!!
        assertEquals("Pure Silk", restoredProd.fabricMaterial)
        assertEquals(5_000L, restoredProd.availableQuantityMilli)
        assertEquals(2, catalogRepo.decodeGalleryUris(restoredProd.galleryImageUrisJson).size)

        val restoredVariants = catalogRepo.getVariantsForProductOnce(created.product.id)
        assertEquals(1, restoredVariants.size)
        assertEquals("KSS-MAG-36B", restoredVariants.first().sku)
        assertEquals(5_000L, restoredVariants.first().availableQuantityMilli)
        assertEquals(2, catalogRepo.observeVariantMovements(restoredVariants.first().id).first().size)
        assertNotNull(db.sizeSystemDao().getById(customSys.id))
        assertNotNull(db.colorOptionDao().getById(customColor.id))

        // Backward-compatible restore of legacy v6 backup envelope (app = "NaaKirana", schemaVersion = 6)
        val v6Payload = BackupPayloadDto(
            productCategories = DefaultCategories.seedList.map {
                ProductCategoryDto(
                    id = it.id,
                    englishName = it.englishName,
                    teluguName = it.teluguName,
                    sortOrder = it.sortOrder,
                    isDefault = it.isDefault,
                    isActive = it.isActive,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt,
                )
            },
            financialAccounts = DefaultFinancialAccounts.seedList.map {
                FinancialAccountDto(
                    id = it.id,
                    name = it.name,
                    teluguName = it.teluguName,
                    type = it.type.name,
                    openingBalancePaise = 0L,
                    isDefault = true,
                    isActive = true,
                    sortOrder = it.sortOrder,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt,
                )
            },
        )
        val rawJson = Json { encodeDefaults = true }
        val checksum = sha256Hex(rawJson.encodeToString(v6Payload))
        val v6Envelope = BackupEnvelopeDto(
            app = "NaaKirana",
            schemaVersion = 6,
            createdAt = System.currentTimeMillis(),
            recordCount = v6Payload.totalRecordCount(),
            checksumSha256 = checksum,
            payload = v6Payload,
        )
        val v6Restore = backupRepo.restoreFromJson(rawJson.encodeToString(v6Envelope))
        assertTrue(v6Restore is OperationResult.Success)
        assertEquals(DefaultSizeSystems.systems.size, db.backupDao().getAllSizeSystems().size)
        assertEquals(DefaultColorOptions.seedList.size, db.colorOptionDao().getAllOnce().size)
    }

    @Test
    fun `10_existing_accounting_engine_regression_with_clothing_products`() = runTest {
        val garmentWithVariants = (catalogRepo.createClothingProduct(
            ClothingProductRequest(
                name = "Formal Trousers",
                categoryId = "cat_trousers_jeans",
                purchasePricePaise = 70_000L,
                sellingPricePaise = 120_000L,
                mrpPaise = 149_900L,
                gstRateBps = 0,
                variants = listOf(
                    ClothingVariantInput(
                        sizeLabel = "32",
                        colorName = "Grey",
                        sku = "TRS-GRY-32",
                        purchasePricePaise = 70_000L,
                        sellingPricePaise = 120_000L,
                        availableQuantityMilli = 10_000L,
                    ),
                ),
            ),
        ) as OperationResult.Success).data
        val garment = garmentWithVariants.product
        val garmentVariant = garmentWithVariants.variants.first()

        val customer = (customerRepo.addCustomer(
            name = "Srinivas",
            mobileNumber = "9848999999",
            address = "Hyderabad",
            openingBalancePaise = 0L,
            notes = "",
            openingDescription = "Opening",
        ) as OperationResult.Success).data

        val supplier = (supplierRepo.addSupplier(
            name = "Surat Textile Wholesale",
            phoneNumber = "9900112233",
            address = "Surat",
            openingBalancePaise = 0L,
        ) as OperationResult.Success).data

        // 1. Purchase 5 pcs on credit (₹3,500), ₹1,000 paid cash, ₹2,500 supplier payable
        val purchaseRes = purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = supplier.id,
                supplierInvoiceNumber = "STW-101",
                items = listOf(
                    PurchaseItemInput(
                        productId = garment.id,
                        variantId = garmentVariant.id,
                        quantityMilli = 5_000L,
                        purchasePricePaise = 70_000L,
                    ),
                ),
                paidAmountPaise = 100_000L,
                paymentMethod = PaymentMethod.CASH,
                accountId = DefaultFinancialAccounts.CASH_ID,
            ),
        )
        assertTrue(purchaseRes is OperationResult.Success)
        assertEquals(250_000L, supplierRepo.getSupplierWithBalanceOnce(supplier.id)!!.outstandingBalancePaise)

        // 2. Credit sale of 2 pcs (₹2,400) to Srinivas + ₹1,000 partial UPI collection
        val saleRes = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(garment.id, 2_000L, variantId = garmentVariant.id)),
                customerId = customer.id,
                creditAmountPaise = 240_000L,
            ),
        )
        assertTrue(saleRes is OperationResult.Success)
        assertEquals(240_000L, customerRepo.getCustomerWithBalanceOnce(customer.id)!!.outstandingPaise)

        val paymentRes = customerRepo.recordPayment(
            customerId = customer.id,
            amountPaise = 100_000L,
            paymentMethod = PaymentMethod.UPI,
            description = "Part payment",
        )
        assertTrue(paymentRes is OperationResult.Success)
        assertEquals(140_000L, customerRepo.getCustomerWithBalanceOnce(customer.id)!!.outstandingPaise)

        // Verify Cash & UPI account balances and Sale COGS/Profit consistency
        val cashBal = accountsRepo.observeAccountWithBalance(DefaultFinancialAccounts.CASH_ID).first()!!.currentBalancePaise
        val upiBal = accountsRepo.observeAccountWithBalance(DefaultFinancialAccounts.UPI_ID).first()!!.currentBalancePaise
        assertEquals(-100_000L, cashBal)
        assertEquals(100_000L, upiBal)

        val saleWithDetails = (saleRes as OperationResult.Success).data
        assertEquals(240_000L, saleWithDetails.sale.totalAmountPaise)
        assertEquals(140_000L, saleWithDetails.items.sumOf { it.purchasePriceSnapshotPaise * it.quantityMilli / 1_000L })
    }

    private fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
