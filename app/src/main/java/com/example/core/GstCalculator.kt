package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode

enum class TaxTreatment(val label: String) {
    INTRA_STATE("Intra-State (CGST+SGST)"),
    INTER_STATE("Inter-State (IGST)"),
    NON_GST("Non-GST"),
    BILL_OF_SUPPLY("Bill of Supply (Exempt)");

    companion object {
        fun fromKey(key: String?): TaxTreatment =
            entries.firstOrNull { it.name == key } ?: INTRA_STATE
    }
}

enum class DiscountType {
    PERCENT,
    FIXED;

    companion object {
        fun fromKey(key: String?): DiscountType =
            entries.firstOrNull { it.name == key } ?: PERCENT
    }
}

data class LineCalculationInput(
    val description: String,
    val hsnSac: String,
    val qtyMilli: Long,
    val unitPricePaise: Long,
    val discountType: DiscountType = DiscountType.PERCENT,
    /** When PERCENT: basis points (e.g., 500 = 5%). When FIXED: paise. */
    val discountValue: Long = 0L,
    /** Total GST rate in basis points (e.g., 1800 = 18%). */
    val taxRateBps: Int = 1800,
    /** Cess rate in basis points (e.g., 100 = 1%). */
    val cessRateBps: Int = 0,
    val taxInclusive: Boolean = false,
)

data class LineCalculationResult(
    val grossAmountPaise: Long,
    val itemDiscountPaise: Long,
    val docDiscountSharePaise: Long,
    val taxablePaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long,
    val igstPaise: Long,
    val cessPaise: Long,
    val totalTaxPaise: Long,
    val lineTotalPaise: Long,
)

data class DocumentTotalsResult(
    val lines: List<LineCalculationResult>,
    val grossSubtotalPaise: Long,
    val totalItemDiscountPaise: Long,
    val docDiscountPaise: Long,
    val taxableTotalPaise: Long,
    val cgstTotalPaise: Long,
    val sgstTotalPaise: Long,
    val igstTotalPaise: Long,
    val cessTotalPaise: Long,
    val totalTaxPaise: Long,
    val shippingPaise: Long,
    val roundOffPaise: Long,
    val grandTotalPaise: Long,
)

data class GstinValidationResult(
    val isValid: Boolean,
    val stateCode: String? = null,
    val stateName: String? = null,
    val pan: String? = null,
    val error: String? = null,
)

/**
 * Pure Kotlin Indian GST calculation engine using BigDecimal precision.
 * All GSTIN validation, inclusive/exclusive math, intra/inter-state split,
 * cess, item & document discounts, and optional rupee rounding are deterministic.
 */
object GstCalculator {
    private val GSTIN_REGEX = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$")
    private val TEN_THOUSAND = BigDecimal("10000")
    private val THOUSAND = BigDecimal("1000")

    val STANDARD_GST_SLABS_BPS = listOf(0, 500, 1200, 1800, 2800)

    fun validateGstin(raw: String): GstinValidationResult {
        val clean = raw.trim().uppercase()
        if (clean.isEmpty()) return GstinValidationResult(isValid = false, error = "GSTIN is empty")
        if (clean.length != 15) return GstinValidationResult(isValid = false, error = "GSTIN must be 15 characters")
        if (!GSTIN_REGEX.matches(clean)) return GstinValidationResult(isValid = false, error = "Invalid GSTIN format")
        val stateCode = clean.substring(0, 2)
        val state = IndianStates.findByCode(stateCode)
            ?: return GstinValidationResult(isValid = false, error = "Unknown state code: $stateCode")
        return GstinValidationResult(
            isValid = true,
            stateCode = state.code,
            stateName = state.name,
            pan = clean.substring(2, 12),
        )
    }

    /**
     * Suggest tax treatment based on organization & party state codes.
     * Note: UI always allows explicit override before finalizing.
     */
    fun suggestTaxTreatment(
        orgStateCode: String?,
        partyStateCode: String?,
        isGstEnabled: Boolean,
        isBillOfSupply: Boolean = false,
    ): TaxTreatment {
        if (!isGstEnabled) return TaxTreatment.NON_GST
        if (isBillOfSupply) return TaxTreatment.BILL_OF_SUPPLY
        val o = orgStateCode?.trim()?.padStart(2, '0').orEmpty()
        val p = partyStateCode?.trim()?.padStart(2, '0').orEmpty()
        if (o.isEmpty() || p.isEmpty()) return TaxTreatment.INTRA_STATE
        return if (o == p) TaxTreatment.INTRA_STATE else TaxTreatment.INTER_STATE
    }

    fun calculateDocument(
        items: List<LineCalculationInput>,
        taxTreatment: TaxTreatment,
        docDiscountType: DiscountType = DiscountType.FIXED,
        docDiscountValue: Long = 0L,
        shippingPaise: Long = 0L,
        autoRoundOff: Boolean = true,
    ): DocumentTotalsResult {
        if (items.isEmpty()) {
            val netShipping = shippingPaise.coerceAtLeast(0L)
            val (rounded, roundOff) = if (autoRoundOff) Money.roundToNearestRupee(netShipping) else netShipping to 0L
            return DocumentTotalsResult(
                lines = emptyList(),
                grossSubtotalPaise = 0L,
                totalItemDiscountPaise = 0L,
                docDiscountPaise = 0L,
                taxableTotalPaise = 0L,
                cgstTotalPaise = 0L,
                sgstTotalPaise = 0L,
                igstTotalPaise = 0L,
                cessTotalPaise = 0L,
                totalTaxPaise = 0L,
                shippingPaise = netShipping,
                roundOffPaise = roundOff,
                grandTotalPaise = rounded,
            )
        }

        // Step 1: Gross line amount and item-level discount
        val lineGrossList = items.map { item ->
            BigDecimal.valueOf(item.unitPricePaise.coerceAtLeast(0L))
                .multiply(BigDecimal.valueOf(item.qtyMilli.coerceAtLeast(0L)))
                .divide(THOUSAND, 0, RoundingMode.HALF_UP)
                .longValueExact()
        }

        val lineItemDiscountList = items.mapIndexed { idx, item ->
            val gross = lineGrossList[idx]
            val rawDisc = when (item.discountType) {
                DiscountType.PERCENT -> BigDecimal.valueOf(gross)
                    .multiply(BigDecimal.valueOf(item.discountValue.coerceAtLeast(0L)))
                    .divide(TEN_THOUSAND, 0, RoundingMode.HALF_UP)
                    .longValueExact()
                DiscountType.FIXED -> item.discountValue.coerceAtLeast(0L)
            }
            rawDisc.coerceAtMost(gross)
        }

        val afterItemDiscountList = items.indices.map { i -> lineGrossList[i] - lineItemDiscountList[i] }
        val totalAfterItemDiscount = afterItemDiscountList.sum()

        // Step 2: Document-level discount distributed proportionally across lines
        val docDiscountTotal = when (docDiscountType) {
            DiscountType.PERCENT -> BigDecimal.valueOf(totalAfterItemDiscount)
                .multiply(BigDecimal.valueOf(docDiscountValue.coerceAtLeast(0L)))
                .divide(TEN_THOUSAND, 0, RoundingMode.HALF_UP)
                .longValueExact()
            DiscountType.FIXED -> docDiscountValue.coerceAtLeast(0L)
        }.coerceAtMost(totalAfterItemDiscount)

        val lineDocDiscountShares = LongArray(items.size)
        if (docDiscountTotal > 0L && totalAfterItemDiscount > 0L) {
            var allocated = 0L
            for (i in items.indices) {
                val share = if (i == items.lastIndex) {
                    (docDiscountTotal - allocated).coerceAtLeast(0L)
                } else {
                    BigDecimal.valueOf(docDiscountTotal)
                        .multiply(BigDecimal.valueOf(afterItemDiscountList[i]))
                        .divide(BigDecimal.valueOf(totalAfterItemDiscount), 0, RoundingMode.HALF_UP)
                        .longValueExact()
                        .coerceAtMost(afterItemDiscountList[i])
                }
                lineDocDiscountShares[i] = share
                allocated += share
            }
        }

        // Step 3: Per-line tax extraction (inclusive or exclusive)
        val applyTax = taxTreatment == TaxTreatment.INTRA_STATE || taxTreatment == TaxTreatment.INTER_STATE
        val results = items.mapIndexed { i, item ->
            val netLineBase = (afterItemDiscountList[i] - lineDocDiscountShares[i]).coerceAtLeast(0L)
            val effectiveGstBps = if (applyTax) item.taxRateBps.coerceAtLeast(0) else 0
            val effectiveCessBps = if (applyTax) item.cessRateBps.coerceAtLeast(0) else 0
            val totalRateBps = effectiveGstBps + effectiveCessBps

            val taxablePaise: Long
            val gstPaise: Long
            val cessPaise: Long

            if (!applyTax || totalRateBps == 0) {
                taxablePaise = netLineBase
                gstPaise = 0L
                cessPaise = 0L
            } else if (item.taxInclusive) {
                val divisor = TEN_THOUSAND.add(BigDecimal.valueOf(totalRateBps.toLong()))
                taxablePaise = BigDecimal.valueOf(netLineBase)
                    .multiply(TEN_THOUSAND)
                    .divide(divisor, 0, RoundingMode.HALF_UP)
                    .longValueExact()
                val combinedTax = (netLineBase - taxablePaise).coerceAtLeast(0L)
                cessPaise = if (effectiveCessBps > 0) {
                    BigDecimal.valueOf(taxablePaise)
                        .multiply(BigDecimal.valueOf(effectiveCessBps.toLong()))
                        .divide(TEN_THOUSAND, 0, RoundingMode.HALF_UP)
                        .longValueExact()
                        .coerceAtMost(combinedTax)
                } else 0L
                gstPaise = (combinedTax - cessPaise).coerceAtLeast(0L)
            } else {
                taxablePaise = netLineBase
                gstPaise = BigDecimal.valueOf(taxablePaise)
                    .multiply(BigDecimal.valueOf(effectiveGstBps.toLong()))
                    .divide(TEN_THOUSAND, 0, RoundingMode.HALF_UP)
                    .longValueExact()
                cessPaise = if (effectiveCessBps > 0) {
                    BigDecimal.valueOf(taxablePaise)
                        .multiply(BigDecimal.valueOf(effectiveCessBps.toLong()))
                        .divide(TEN_THOUSAND, 0, RoundingMode.HALF_UP)
                        .longValueExact()
                } else 0L
            }

            val cgstPaise: Long
            val sgstPaise: Long
            val igstPaise: Long
            when (taxTreatment) {
                TaxTreatment.INTRA_STATE -> {
                    cgstPaise = gstPaise / 2L
                    sgstPaise = gstPaise - cgstPaise
                    igstPaise = 0L
                }
                TaxTreatment.INTER_STATE -> {
                    cgstPaise = 0L
                    sgstPaise = 0L
                    igstPaise = gstPaise
                }
                else -> {
                    cgstPaise = 0L
                    sgstPaise = 0L
                    igstPaise = 0L
                }
            }

            val totalTax = cgstPaise + sgstPaise + igstPaise + cessPaise
            LineCalculationResult(
                grossAmountPaise = lineGrossList[i],
                itemDiscountPaise = lineItemDiscountList[i],
                docDiscountSharePaise = lineDocDiscountShares[i],
                taxablePaise = taxablePaise,
                cgstPaise = cgstPaise,
                sgstPaise = sgstPaise,
                igstPaise = igstPaise,
                cessPaise = cessPaise,
                totalTaxPaise = totalTax,
                lineTotalPaise = taxablePaise + totalTax,
            )
        }

        val grossSubtotal = results.sumOf { it.grossAmountPaise }
        val totalItemDiscount = results.sumOf { it.itemDiscountPaise }
        val taxableTotal = results.sumOf { it.taxablePaise }
        val cgstTotal = results.sumOf { it.cgstPaise }
        val sgstTotal = results.sumOf { it.sgstPaise }
        val igstTotal = results.sumOf { it.igstPaise }
        val cessTotal = results.sumOf { it.cessPaise }
        val totalTax = cgstTotal + sgstTotal + igstTotal + cessTotal
        val safeShipping = shippingPaise.coerceAtLeast(0L)
        val unroundedGrand = taxableTotal + totalTax + safeShipping
        val (finalGrand, roundOff) = if (autoRoundOff) Money.roundToNearestRupee(unroundedGrand) else unroundedGrand to 0L

        return DocumentTotalsResult(
            lines = results,
            grossSubtotalPaise = grossSubtotal,
            totalItemDiscountPaise = totalItemDiscount,
            docDiscountPaise = docDiscountTotal,
            taxableTotalPaise = taxableTotal,
            cgstTotalPaise = cgstTotal,
            sgstTotalPaise = sgstTotal,
            igstTotalPaise = igstTotal,
            cessTotalPaise = cessTotal,
            totalTaxPaise = totalTax,
            shippingPaise = safeShipping,
            roundOffPaise = roundOff,
            grandTotalPaise = finalGrand,
        )
    }
}
