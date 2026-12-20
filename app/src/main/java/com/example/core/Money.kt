package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Decimal-safe monetary arithmetic helpers.
 * All amounts are stored in integer minor units (paise = INR * 100).
 * All quantities are stored in milli-units (qty * 1000) to support kg/L/m cleanly.
 * All tax/discount percentages are stored in basis points (18% = 1800 bps).
 */
object Money {
    val HUNDRED = BigDecimal("100")
    val THOUSAND = BigDecimal("1000")
    val TEN_THOUSAND = BigDecimal("10000")

    fun parseRupeesToPaise(input: String): Long? {
        val cleaned = input.trim().replace(",", "").replace("₹", "").trim()
        if (cleaned.isEmpty()) return 0L
        return runCatching {
            BigDecimal(cleaned)
                .multiply(HUNDRED)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        }.getOrNull()
    }

    fun parseQtyToMilli(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return runCatching {
            BigDecimal(cleaned)
                .multiply(THOUSAND)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        }.getOrNull()
    }

    fun parsePercentToBps(input: String): Int? {
        val cleaned = input.trim().replace("%", "").trim()
        if (cleaned.isEmpty()) return 0
        return runCatching {
            BigDecimal(cleaned)
                .multiply(HUNDRED)
                .setScale(0, RoundingMode.HALF_UP)
                .intValueExact()
        }.getOrNull()
    }

    fun paiseToBigDecimal(paise: Long): BigDecimal =
        BigDecimal.valueOf(paise).divide(HUNDRED, 2, RoundingMode.HALF_UP)

    fun paiseToPlainRupees(paise: Long): String {
        val bd = paiseToBigDecimal(paise).stripTrailingZeros()
        return if (bd.scale() < 0) bd.setScale(0, RoundingMode.UNNECESSARY).toPlainString()
        else bd.toPlainString()
    }

    fun qtyMilliToString(qtyMilli: Long): String {
        val bd = BigDecimal.valueOf(qtyMilli).divide(THOUSAND, 3, RoundingMode.HALF_UP).stripTrailingZeros()
        return if (bd.scale() < 0) bd.setScale(0, RoundingMode.UNNECESSARY).toPlainString()
        else bd.toPlainString()
    }

    fun bpsToPercentString(bps: Int): String {
        val bd = BigDecimal.valueOf(bps.toLong()).divide(HUNDRED, 2, RoundingMode.HALF_UP).stripTrailingZeros()
        return if (bd.scale() < 0) bd.setScale(0, RoundingMode.UNNECESSARY).toPlainString()
        else bd.toPlainString()
    }

    /**
     * Format minor units using Indian numbering system (lakhs & crores):
     * e.g., 123456789 paise -> ₹12,34,567.89
     */
    fun formatInr(
        paise: Long,
        symbol: String = "₹",
        showDecimals: Boolean = true,
        indianGrouping: Boolean = true,
    ): String {
        val negative = paise < 0
        val abs = if (paise == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(paise)
        val rupees = abs / 100L
        val remPaise = abs % 100L

        val intPart = if (indianGrouping) formatIndianDigits(rupees.toString())
        else formatInternationalDigits(rupees.toString())

        val sign = if (negative) "-" else ""
        return if (showDecimals) {
            "$sign$symbol$intPart.${remPaise.toString().padStart(2, '0')}"
        } else {
            val roundedRupees = if (remPaise >= 50) rupees + 1 else rupees
            val rInt = if (indianGrouping) formatIndianDigits(roundedRupees.toString())
            else formatInternationalDigits(roundedRupees.toString())
            "$sign$symbol$rInt"
        }
    }

    /** Short compact Indian format for KPI cards / charts (e.g., ₹1.24L, ₹3.5Cr). */
    fun formatCompactInr(paise: Long, symbol: String = "₹"): String {
        val negative = paise < 0
        val rupees = BigDecimal.valueOf(kotlin.math.abs(paise)).divide(HUNDRED, 2, RoundingMode.HALF_UP)
        val sign = if (negative) "-" else ""
        val crore = BigDecimal("10000000")
        val lakh = BigDecimal("100000")
        val thousand = BigDecimal("1000")
        return when {
            rupees >= crore -> "$sign$symbol${rupees.divide(crore, 2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()}Cr"
            rupees >= lakh -> "$sign$symbol${rupees.divide(lakh, 2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()}L"
            rupees >= thousand -> "$sign$symbol${rupees.divide(thousand, 1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()}K"
            else -> formatInr(paise, symbol = symbol, showDecimals = paise % 100L != 0L)
        }
    }

    private fun formatIndianDigits(digits: String): String {
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val rest = digits.dropLast(3)
        val groupedRest = StringBuilder()
        var count = 0
        for (i in rest.length - 1 downTo 0) {
            if (count > 0 && count % 2 == 0) groupedRest.append(',')
            groupedRest.append(rest[i])
            count++
        }
        return "${groupedRest.reverse()},$lastThree"
    }

    private fun formatInternationalDigits(digits: String): String {
        if (digits.length <= 3) return digits
        val sb = StringBuilder()
        var count = 0
        for (i in digits.length - 1 downTo 0) {
            if (count > 0 && count % 3 == 0) sb.append(',')
            sb.append(digits[i])
            count++
        }
        return sb.reverse().toString()
    }

    /** Convert paise to Indian currency words for tax invoices. */
    fun toIndianWords(paise: Long, currencyName: String = "Rupees"): String {
        if (paise == 0L) return "$currencyName Zero Only"
        val abs = kotlin.math.abs(paise)
        val rupees = abs / 100L
        val remPaise = abs % 100L
        val prefix = if (paise < 0) "Minus " else ""
        val rupeeWords = convertIndianNumber(rupees)
        return if (remPaise > 0) {
            "$prefix$currencyName $rupeeWords and ${convertIndianNumber(remPaise)} Paise Only"
        } else {
            "$prefix$currencyName $rupeeWords Only"
        }
    }

    private val ones = arrayOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
        "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
        "Seventeen", "Eighteen", "Nineteen",
    )
    private val tens = arrayOf("", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety")

    private fun twoDigits(n: Int): String = when {
        n < 20 -> ones[n]
        n % 10 == 0 -> tens[n / 10]
        else -> "${tens[n / 10]} ${ones[n % 10]}"
    }

    private fun convertIndianNumber(num: Long): String {
        if (num == 0L) return "Zero"
        val parts = mutableListOf<String>()
        var n = num
        val crore = n / 10_000_000L
        if (crore > 0) {
            parts += "${convertIndianNumber(crore)} Crore"
            n %= 10_000_000L
        }
        val lakh = (n / 100_000L).toInt()
        if (lakh > 0) {
            parts += "${twoDigits(lakh)} Lakh"
            n %= 100_000L
        }
        val thousand = (n / 1_000L).toInt()
        if (thousand > 0) {
            parts += "${twoDigits(thousand)} Thousand"
            n %= 1_000L
        }
        val hundred = (n / 100L).toInt()
        if (hundred > 0) {
            parts += "${ones[hundred]} Hundred"
            n %= 100L
        }
        if (n > 0) {
            parts += twoDigits(n.toInt())
        }
        return parts.joinToString(" ")
    }

    fun roundToNearestRupee(paise: Long): Pair<Long, Long> {
        val rem = paise % 100L
        val rounded = when {
            rem >= 50L -> paise + (100L - rem)
            rem <= -50L -> paise - (100L + rem)
            else -> paise - rem
        }
        return rounded to (rounded - paise)
    }

    fun formatDate(millis: Long, pattern: String = "dd MMM yyyy"): String =
        SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(millis))

    fun startOfTodayMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMillis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun startOfMonthMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMillis
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun currentIndianFinancialYearLabel(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMillis
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) // 0-indexed: April = 3
        val startYear = if (month >= Calendar.APRIL) year else year - 1
        val endYearShort = (startYear + 1) % 100
        return "${startYear % 100}${endYearShort.toString().padStart(2, '0')}"
    }
}
