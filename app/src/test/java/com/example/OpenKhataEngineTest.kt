package com.example

import com.example.core.DiscountType
import com.example.core.GstCalculator
import com.example.core.LineCalculationInput
import com.example.core.Money
import com.example.core.TaxTreatment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenKhataEngineTest {

    @Test
    fun `indian number formatting groups lakhs and crores accurately`() {
        assertEquals("₹0.00", Money.formatInr(0L))
        assertEquals("₹999.50", Money.formatInr(99_950L))
        assertEquals("₹12,345.67", Money.formatInr(1_234_567L))
        assertEquals("₹1,23,456.78", Money.formatInr(12_345_678L))
        assertEquals("₹12,34,56,789.00", Money.formatInr(12_345_678_900L))
        assertEquals("-₹1,00,000.00", Money.formatInr(-10_000_000L))
    }

    @Test
    fun `indian words conversion formats rupees and paise`() {
        assertEquals("Rupees Twelve Thousand Three Hundred Forty Five Only", Money.toIndianWords(1_234_500L))
        assertEquals("Rupees One Lakh and Fifty Paise Only", Money.toIndianWords(10_000_050L))
    }

    @Test
    fun `gstin validator checks length format and state code`() {
        val valid = GstCalculator.validateGstin("29AABCK1234F1Z5")
        assertTrue(valid.isValid)
        assertEquals("29", valid.stateCode)
        assertEquals("Karnataka", valid.stateName)
        assertEquals("AABCK1234F", valid.pan)

        assertFalse(GstCalculator.validateGstin("29SHORT").isValid)
        assertFalse(GstCalculator.validateGstin("99AABCK1234F1Z5").isValid)
        assertFalse(GstCalculator.validateGstin("INVALID12345678").isValid)
    }

    @Test
    fun `intra-state exclusive gst splits cgst and sgst equally`() {
        val result = GstCalculator.calculateDocument(
            items = listOf(
                LineCalculationInput("Printer", "8443", qtyMilli = 2000L, unitPricePaise = 100_000L, taxRateBps = 1800),
            ),
            taxTreatment = TaxTreatment.INTRA_STATE,
            autoRoundOff = false,
        )
        assertEquals(200_000L, result.taxableTotalPaise)
        assertEquals(18_000L, result.cgstTotalPaise)
        assertEquals(18_000L, result.sgstTotalPaise)
        assertEquals(0L, result.igstTotalPaise)
        assertEquals(236_000L, result.grandTotalPaise)
    }

    @Test
    fun `inter-state inclusive gst extracts taxable base cleanly`() {
        val result = GstCalculator.calculateDocument(
            items = listOf(
                LineCalculationInput("Item", "4823", qtyMilli = 1000L, unitPricePaise = 11_800L, taxRateBps = 1800, taxInclusive = true),
            ),
            taxTreatment = TaxTreatment.INTER_STATE,
            autoRoundOff = false,
        )
        assertEquals(10_000L, result.taxableTotalPaise)
        assertEquals(0L, result.cgstTotalPaise)
        assertEquals(0L, result.sgstTotalPaise)
        assertEquals(1_800L, result.igstTotalPaise)
        assertEquals(11_800L, result.grandTotalPaise)
    }

    @Test
    fun `item discount and doc discount with odd paisa rounding balance`() {
        val result = GstCalculator.calculateDocument(
            items = listOf(
                LineCalculationInput("A", "0901", qtyMilli = 3000L, unitPricePaise = 33_333L, discountType = DiscountType.PERCENT, discountValue = 500L, taxRateBps = 500),
                LineCalculationInput("B", "8471", qtyMilli = 1000L, unitPricePaise = 10_000L, taxRateBps = 1800, cessRateBps = 100),
            ),
            taxTreatment = TaxTreatment.INTRA_STATE,
            docDiscountType = DiscountType.FIXED,
            docDiscountValue = 500L,
            shippingPaise = 2_500L,
            autoRoundOff = true,
        )
        val lineSumTax = result.lines.sumOf { it.cgstPaise + it.sgstPaise + it.igstPaise + it.cessPaise }
        assertEquals(lineSumTax, result.totalTaxPaise)
        assertEquals(
            result.taxableTotalPaise + result.totalTaxPaise + result.shippingPaise + result.roundOffPaise,
            result.grandTotalPaise,
        )
        assertEquals(0L, result.grandTotalPaise % 100L)
    }

    @Test
    fun `non-gst and bill of supply apply zero tax`() {
        val res = GstCalculator.calculateDocument(
            items = listOf(LineCalculationInput("Goods", "1001", 1000L, 50_000L, taxRateBps = 1800)),
            taxTreatment = TaxTreatment.BILL_OF_SUPPLY,
            autoRoundOff = false,
        )
        assertEquals(0L, res.totalTaxPaise)
        assertEquals(50_000L, res.grandTotalPaise)
    }
}
