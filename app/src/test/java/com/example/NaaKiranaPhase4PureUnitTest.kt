package com.example

import com.example.core.StatementPdfGenerator
import com.example.core.WhatsAppShareHelper
import com.example.data.local.entity.CustomerLedgerEntity
import com.example.data.local.entity.SaleEntity
import com.example.data.local.model.LedgerDirection
import com.example.data.local.model.LedgerEntryType
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.SaleStatus
import com.example.data.local.model.SaleType
import com.example.data.repository.AnalyticsRepository
import com.example.data.worker.KiranaReminderWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class NaaKiranaPhase4PureUnitTest {

    private val dayMs = 86_400_000L

    @Test
    fun overdue_aging_fifo_settles_oldest_debits_first_and_ignores_customer_updatedAt() {
        val now = 1_750_000_000_000L
        val entries = listOf(
            CustomerLedgerEntity(
                id = "d1",
                customerId = "c1",
                type = LedgerEntryType.CREDIT_PURCHASE,
                direction = LedgerDirection.DEBIT,
                amountPaise = 50_000L, // ₹500 — 40 days old
                description = "Old Udhaar",
                transactionTimestamp = now - 40L * dayMs,
                createdAt = now - 40L * dayMs,
            ),
            CustomerLedgerEntity(
                id = "p1",
                customerId = "c1",
                type = LedgerEntryType.PAYMENT_RECEIVED,
                direction = LedgerDirection.CREDIT,
                amountPaise = 20_000L, // ₹200 paid recently
                description = "Partial payment",
                paymentMethod = PaymentMethod.CASH,
                transactionTimestamp = now - 2L * dayMs,
                createdAt = now - 2L * dayMs,
            ),
        )

        val overdue = AnalyticsRepository.computeCustomerOverduePaise(
            entries = entries,
            nowMillis = now,
            overdueThresholdMs = 30L * dayMs,
        )
        assertEquals(30_000L, overdue)
    }

    @Test
    fun overdue_aging_excludes_reversed_entries_and_returns_zero_when_cleared() {
        val now = 1_750_000_000_000L
        val entries = listOf(
            CustomerLedgerEntity(
                id = "d_rev",
                customerId = "c1",
                type = LedgerEntryType.CREDIT_PURCHASE,
                direction = LedgerDirection.DEBIT,
                amountPaise = 100_000L,
                description = "Reversed old debit",
                transactionTimestamp = now - 50L * dayMs,
                createdAt = now - 50L * dayMs,
            ),
            CustomerLedgerEntity(
                id = "rev_1",
                customerId = "c1",
                type = LedgerEntryType.REVERSAL,
                direction = LedgerDirection.CREDIT,
                amountPaise = 100_000L,
                description = "Reversal",
                relatedEntryId = "d_rev",
                transactionTimestamp = now - 49L * dayMs,
                createdAt = now - 49L * dayMs,
            ),
            CustomerLedgerEntity(
                id = "d_old",
                customerId = "c1",
                type = LedgerEntryType.OPENING_BALANCE,
                direction = LedgerDirection.DEBIT,
                amountPaise = 40_000L,
                description = "Opening",
                transactionTimestamp = now - 45L * dayMs,
                createdAt = now - 45L * dayMs,
            ),
            CustomerLedgerEntity(
                id = "p_full",
                customerId = "c1",
                type = LedgerEntryType.PAYMENT_RECEIVED,
                direction = LedgerDirection.CREDIT,
                amountPaise = 40_000L,
                description = "Settled",
                transactionTimestamp = now - 1L * dayMs,
                createdAt = now - 1L * dayMs,
            ),
        )

        val overdue = AnalyticsRepository.computeCustomerOverduePaise(entries, now, 30L * dayMs)
        assertEquals(0L, overdue)
    }

    @Test
    fun overdue_aging_multiple_debits_mixed_old_and_recent() {
        val now = 1_750_000_000_000L
        val oldDebit = CustomerLedgerEntity(
            id = "d_old",
            customerId = "c1",
            type = LedgerEntryType.CREDIT_PURCHASE,
            direction = LedgerDirection.DEBIT,
            amountPaise = 40_000L, // ₹400 — 40 days old
            description = "Old",
            transactionTimestamp = now - 40L * dayMs,
            createdAt = now - 40L * dayMs,
        )
        val recentDebit = CustomerLedgerEntity(
            id = "d_recent",
            customerId = "c1",
            type = LedgerEntryType.CREDIT_PURCHASE,
            direction = LedgerDirection.DEBIT,
            amountPaise = 30_000L, // ₹300 — 10 days old (not overdue yet)
            description = "Recent",
            transactionTimestamp = now - 10L * dayMs,
            createdAt = now - 10L * dayMs,
        )
        val pay400 = CustomerLedgerEntity(
            id = "p400",
            customerId = "c1",
            type = LedgerEntryType.PAYMENT_RECEIVED,
            direction = LedgerDirection.CREDIT,
            amountPaise = 40_000L,
            description = "Pay 400",
            transactionTimestamp = now - 5L * dayMs,
            createdAt = now - 5L * dayMs,
        )
        // FIFO clears the 40-day-old ₹400 completely; remaining ₹300 is only 10 days old -> ₹0 overdue
        assertEquals(
            0L,
            AnalyticsRepository.computeCustomerOverduePaise(listOf(oldDebit, recentDebit, pay400), now, 30L * dayMs),
        )

        val pay150 = pay400.copy(id = "p150", amountPaise = 15_000L)
        // FIFO clears ₹150 of the 40-day-old ₹400 -> ₹250 overdue
        assertEquals(
            25_000L,
            AnalyticsRepository.computeCustomerOverduePaise(listOf(oldDebit, recentDebit, pay150), now, 30L * dayMs),
        )
    }

    @Test
    fun reminder_initial_delay_later_same_day_and_next_day_rollover() {
        val baseCal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 8, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMillis = baseCal.timeInMillis

        // Target 10:00 today -> 1.5 hours = 5,400,000 ms
        val sameDayDelay = KiranaReminderWorker.computeInitialDelayMillis(10, 0, nowMillis)
        assertEquals(90L * 60_000L, sameDayDelay)

        // Target 08:00 (already passed today at 08:30) -> rolls over to 08:00 tomorrow = 23.5 hours
        val nextDayDelay = KiranaReminderWorker.computeInitialDelayMillis(8, 0, nowMillis)
        assertEquals((23L * 60L + 30L) * 60_000L, nextDayDelay)

        // Exact current minute (08:30) -> rolls over 24 hours so periodic work doesn't fire immediately in a loop
        val exactSameTimeDelay = KiranaReminderWorker.computeInitialDelayMillis(8, 30, nowMillis)
        assertEquals(24L * 60L * 60_000L, exactSameTimeDelay)
    }

    @Test
    fun whatsapp_phone_normalization_indian_formats() {
        assertEquals("919848012345", WhatsAppShareHelper.normalizeIndianWhatsAppPhone("9848012345"))
        assertEquals("919848012345", WhatsAppShareHelper.normalizeIndianWhatsAppPhone("09848012345"))
        assertEquals("919848012345", WhatsAppShareHelper.normalizeIndianWhatsAppPhone("+91 98480-12345"))
        assertEquals("919848012345", WhatsAppShareHelper.normalizeIndianWhatsAppPhone("919848012345"))
        assertNull(WhatsAppShareHelper.normalizeIndianWhatsAppPhone(""))
        assertNull(WhatsAppShareHelper.normalizeIndianWhatsAppPhone("   "))
        assertNull(WhatsAppShareHelper.normalizeIndianWhatsAppPhone("12345"))
    }

    @Test
    fun statement_summary_keeps_ledger_balance_exact_and_includes_period_pos_sales() {
        val t0 = 1_750_000_000_000L
        val start = t0 + 10L * dayMs
        val end = t0 + 30L * dayMs

        val ledger = listOf(
            CustomerLedgerEntity(
                id = "l1",
                customerId = "c1",
                type = LedgerEntryType.OPENING_BALANCE,
                direction = LedgerDirection.DEBIT,
                amountPaise = 20_000L, // ₹200 opening before period
                description = "Opening",
                transactionTimestamp = t0 + 1L * dayMs,
                createdAt = t0 + 1L * dayMs,
            ),
            CustomerLedgerEntity(
                id = "l2",
                customerId = "c1",
                type = LedgerEntryType.CREDIT_PURCHASE,
                direction = LedgerDirection.DEBIT,
                amountPaise = 50_000L, // ₹500 credit inside period
                description = "Credit bill",
                transactionTimestamp = t0 + 15L * dayMs,
                createdAt = t0 + 15L * dayMs,
            ),
            CustomerLedgerEntity(
                id = "l3",
                customerId = "c1",
                type = LedgerEntryType.PAYMENT_RECEIVED,
                direction = LedgerDirection.CREDIT,
                amountPaise = 30_000L, // ₹300 payment inside period
                description = "Cash paid",
                transactionTimestamp = t0 + 20L * dayMs,
                createdAt = t0 + 20L * dayMs,
            ),
        )

        val sales = listOf(
            SaleEntity(
                id = "s_cash",
                invoiceNumber = "INV-1001",
                customerId = "c1",
                customerNameSnapshot = "Raju",
                totalAmountPaise = 25_000L,
                paidAmountPaise = 25_000L,
                creditAmountPaise = 0L,
                saleType = SaleType.CASH_SALE,
                paymentMethod = PaymentMethod.CASH,
                status = SaleStatus.COMPLETED,
                saleTimestamp = t0 + 18L * dayMs,
            ),
            SaleEntity(
                id = "s_cancelled",
                invoiceNumber = "INV-1002",
                customerId = "c1",
                customerNameSnapshot = "Raju",
                totalAmountPaise = 99_000L,
                paidAmountPaise = 99_000L,
                creditAmountPaise = 0L,
                saleType = SaleType.CASH_SALE,
                paymentMethod = PaymentMethod.UPI,
                status = SaleStatus.CANCELLED,
                saleTimestamp = t0 + 19L * dayMs,
            ),
            SaleEntity(
                id = "s_outside",
                invoiceNumber = "INV-0999",
                customerId = "c1",
                customerNameSnapshot = "Raju",
                totalAmountPaise = 15_000L,
                paidAmountPaise = 15_000L,
                creditAmountPaise = 0L,
                saleType = SaleType.CASH_SALE,
                paymentMethod = PaymentMethod.CASH,
                status = SaleStatus.COMPLETED,
                saleTimestamp = t0 + 2L * dayMs,
            ),
        )

        val summary = StatementPdfGenerator.buildStatementSummary(
            allLedgerEntries = ledger,
            startMillis = start,
            endMillis = end,
            customerSales = sales,
        )

        assertEquals(20_000L, summary.openingBalancePaise)
        assertEquals(50_000L, summary.periodDebitPaise)
        assertEquals(30_000L, summary.periodCreditPaise)
        // Udhaar closing balance remains 200 + 500 - 300 = ₹400 (unaffected by Cash POS sale)
        assertEquals(40_000L, summary.closingBalancePaise)
        assertEquals(2, summary.entriesInPeriod.size)
        // Active in-period Cash POS sale is captured cleanly; cancelled & out-of-period excluded
        assertEquals(1, summary.periodPosSales.size)
        assertEquals("INV-1001", summary.periodPosSales.first().invoiceNumber)
        assertEquals(25_000L, summary.periodPosPaidPaise)
        assertTrue(summary.periodPosSales.none { it.status == SaleStatus.CANCELLED })
    }

    @Test
    fun currency_and_quantity_exact_integer_math_no_floating_point_drift() {
        // ₹123.45 -> 12_345 paise; ₹0.05 -> 5 paise; signed values supported; >2 decimals & non-numeric rejected
        assertEquals(12_345L, com.example.core.CurrencyFormatter.parseRupeesToPaise("123.45"))
        assertEquals(5L, com.example.core.CurrencyFormatter.parseRupeesToPaise("0.05"))
        assertEquals(100_000L, com.example.core.CurrencyFormatter.parseRupeesToPaise("1000"))
        assertEquals(-5_000L, com.example.core.CurrencyFormatter.parseRupeesToPaise("-50"))
        assertNull(com.example.core.CurrencyFormatter.parseRupeesToPaise("12.345"))
        assertNull(com.example.core.CurrencyFormatter.parseRupeesToPaise("abc"))

        // Milli-unit exact quantity parsing: 2.5 kg -> 2500 milli; 0.250 kg -> 250 milli; >3 decimals rejected
        assertEquals(2_500L, com.example.core.QuantityFormatter.parseToMilliUnits("2.5"))
        assertEquals(250L, com.example.core.QuantityFormatter.parseToMilliUnits("0.25"))
        assertEquals(1_000L, com.example.core.QuantityFormatter.parseToMilliUnits("1"))
        assertEquals(-1_000L, com.example.core.QuantityFormatter.parseToMilliUnits("-1"))
        assertNull(com.example.core.QuantityFormatter.parseToMilliUnits("1.2345"))
        assertNull(com.example.core.QuantityFormatter.parseToMilliUnits("xyz"))

        // Exact line total & GST math: ₹60.00/kg * 0.500 kg = ₹30.00 (3000 paise); 5% GST on ₹30.00 = ₹1.50 (150 paise)
        assertEquals(3_000L, com.example.core.QuantityFormatter.calculateLineAmountPaise(6_000L, 500L))
        assertEquals(150L, com.example.core.QuantityFormatter.calculateGstPaise(3_000L, 500))
    }

    @Test
    fun product_batch_expiry_predicates_and_product_stock_valuation_exact_paise() {
        val now = 1_750_000_000_000L
        val expiredBatch = com.example.data.local.entity.ProductBatchEntity(
            productId = "p1",
            batchCode = "B-EXP",
            purchasePricePaise = 4_000L,
            initialQuantityMilli = 5_000L,
            remainingQuantityMilli = 2_000L,
            expiryDate = now - 1L * dayMs,
            purchaseDate = now - 30L * dayMs,
        )
        val expiringSoonBatch = expiredBatch.copy(
            id = "b2",
            batchCode = "B-SOON",
            expiryDate = now + 3L * dayMs,
        )
        val freshBatch = expiredBatch.copy(
            id = "b3",
            batchCode = "B-FRESH",
            expiryDate = now + 45L * dayMs,
        )
        val noExpiryBatch = expiredBatch.copy(
            id = "b4",
            batchCode = "B-NONE",
            expiryDate = null,
        )

        assertTrue(expiredBatch.isExpiredAt(now))
        assertTrue(!expiringSoonBatch.isExpiredAt(now) && expiringSoonBatch.isExpiringSoonAt(7, now))
        assertTrue(!freshBatch.isExpiredAt(now) && !freshBatch.isExpiringSoonAt(7, now))
        assertTrue(!noExpiryBatch.isExpiredAt(now) && !noExpiryBatch.isExpiringSoonAt(7, now))

        // Stock valuation: 2.5 kg @ ₹45.50/kg = 2500 * 4550 / 1000 = 11375 paise (₹113.75 exact)
        val product = com.example.data.local.entity.ProductEntity(
            id = "p1",
            name = "Dal",
            purchasePricePaise = 4_550L,
            sellingPricePaise = 5_500L,
            availableQuantityMilli = 2_500L,
            minStockMilli = 3_000L,
        )
        assertEquals(11_375L, product.stockValuationPaise)
        assertTrue(product.isLowStock)
        assertTrue(!product.isOutOfStock)

        val outProduct = product.copy(availableQuantityMilli = 0L)
        assertTrue(outProduct.isOutOfStock)
        assertEquals(0L, outProduct.stockValuationPaise)
    }
}
