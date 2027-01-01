package com.ameshjayaweera.creditor.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** Money is always held as whole cents (Long), so repeated payments never drift the way doubles do. */
object Money {
    /** 100 million units: far above a real loan, far below any overflow. */
    const val MAX_CENTS = 100_000_000_00L

    /** Accepts "1500", "1,500.50" and "1500.5". Returns null for anything that isn't a valid amount. */
    fun parseCents(text: String): Long? {
        val clean = text.trim().replace(",", "")
        if (!clean.matches(Regex("""\d{1,12}(\.\d{0,2})?|\.\d{1,2}"""))) return null
        val cents = BigDecimal(clean.removeSuffix(".")).movePointRight(2).longValueExact()
        return cents.takeIf { it <= MAX_CENTS }
    }

    fun format(cents: Long): String =
        DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US)).format(BigDecimal.valueOf(cents, 2))

    fun format(cents: Long, currency: String): String = "$currency ${format(cents)}".trim()

    /** Plain text for an input box, e.g. 150050 -> "1500.50" and 150000 -> "1500". */
    fun toInput(cents: Long): String =
        if (cents % 100 == 0L) (cents / 100).toString() else BigDecimal.valueOf(cents, 2).toPlainString()

    /** Percent as basis points: "12.5" -> 1250. */
    fun parseRateBps(text: String): Int? {
        val clean = text.trim()
        if (!clean.matches(Regex("""\d{1,4}(\.\d{0,2})?|\.\d{1,2}"""))) return null
        return BigDecimal(clean.removeSuffix(".")).movePointRight(2).intValueExact().takeIf { it <= 100_000 }
    }

    fun formatRate(bps: Int): String =
        BigDecimal.valueOf(bps.toLong(), 2).stripTrailingZeros().toPlainString() + "%"

    /** Flat interest on the whole loan, rounded half up to the nearest cent. */
    fun totalWithInterest(principalCents: Long, rateBps: Int): Long =
        BigDecimal.valueOf(principalCents)
            .multiply(BigDecimal.valueOf(10_000L + rateBps))
            .divide(BigDecimal.valueOf(10_000L), 0, RoundingMode.HALF_UP)
            .longValueExact()
}
