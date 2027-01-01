package com.ameshjayaweera.creditor.domain

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What the interest rate is charged on: once for the whole loan, or for every year, month, week or day it runs. */
enum class RateBasis { WHOLE_LOAN, YEAR, MONTH, WEEK, DAY }

/** Agreed when a loan is paid off early. From then on this replaces the original interest. */
data class Settlement(val on: LocalDate, val interestCents: Long)

enum class SettlementOption { FULL, TO_DATE, PERCENT }

data class SettlementQuote(
    /** Interest the lender ends up with. */
    val interestCents: Long,
    val dueNowCents: Long,
    val discountCents: Long,
    /** Paid already beyond what this option asks for. The app keeps it as interest, since it doesn't track refunds. */
    val overpaidCents: Long,
)

object Interest {
    /**
     * Length of one installment in rate periods, as an exact fraction. Matching units are never converted, so 3 monthly
     * installments are exactly 3 months. Otherwise a month is 30 days and a year is 365 days or 12 months.
     */
    private fun perInstallment(period: InstallmentPeriod, basis: RateBasis): Pair<Long, Long> = when (basis) {
        RateBasis.WHOLE_LOAN -> error("A whole-loan rate has no periods")
        RateBasis.YEAR -> if (period == InstallmentPeriod.MONTHLY) 1L to 12L else days(period) to 365L
        RateBasis.MONTH -> if (period == InstallmentPeriod.MONTHLY) 1L to 1L else days(period) to 30L
        RateBasis.WEEK -> days(period) to 7L
        RateBasis.DAY -> days(period) to 1L
    }

    private fun days(period: InstallmentPeriod) = when (period) {
        InstallmentPeriod.DAILY -> 1L
        InstallmentPeriod.WEEKLY -> 7L
        InstallmentPeriod.MONTHLY -> 30L
    }

    /** How many rate periods the loan runs for, to two decimals, for showing on screen. Null for a whole-loan rate. */
    fun periods(loan: Loan): BigDecimal? {
        if (loan.rateBasis == RateBasis.WHOLE_LOAN) return null
        val (top, bottom) = perInstallment(loan.period, loan.rateBasis)
        return BigDecimal(top * loan.installments).divide(BigDecimal(bottom), 2, RoundingMode.HALF_UP).stripTrailingZeros()
    }

    /** Interest over the full agreed term, rounded once, at the very end. */
    fun full(loan: Loan): Long {
        val (top, bottom) =
            if (loan.rateBasis == RateBasis.WHOLE_LOAN) 1L to 1L
            else perInstallment(loan.period, loan.rateBasis).let { (t, b) -> t * loan.installments to b }
        return BigDecimal(loan.principalCents).multiply(BigDecimal(loan.rateBps)).multiply(BigDecimal(top))
            .divide(BigDecimal(BigInteger.valueOf(10_000L).multiply(BigInteger.valueOf(bottom))), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /** The full interest as basis points of the amount lent: what the customer really pays on top. */
    fun effectiveBps(loan: Loan): Int =
        BigDecimal(full(loan)).multiply(BigDecimal(10_000)).divide(BigDecimal(loan.principalCents), 0, RoundingMode.HALF_UP)
            .min(BigDecimal(Int.MAX_VALUE)).toInt()

    /** Interest earned by [date], growing evenly by the day from the day the loan was given to the last due date. */
    fun toDate(loan: Loan, date: LocalDate): Long {
        val term = ChronoUnit.DAYS.between(loan.givenDate, LoanCalculator.dueDate(loan.givenDate, loan.period, loan.installments))
        val elapsed = ChronoUnit.DAYS.between(loan.givenDate, date).coerceIn(0, term)
        return share(full(loan), elapsed, term)
    }

    fun quote(loan: Loan, paidCents: Long, option: SettlementOption, on: LocalDate, percentBps: Int = 10_000): SettlementQuote {
        val full = full(loan)
        val asked = when (option) {
            SettlementOption.FULL -> full
            SettlementOption.TO_DATE -> toDate(loan, on)
            SettlementOption.PERCENT -> share(full, percentBps.coerceIn(0, 10_000).toLong(), 10_000)
        }
        val alreadyInterest = (paidCents - loan.principalCents).coerceAtLeast(0)
        val interest = maxOf(asked, alreadyInterest)
        return SettlementQuote(
            interestCents = interest,
            dueNowCents = loan.principalCents + interest - paidCents,
            discountCents = full - interest,
            overpaidCents = interest - asked,
        )
    }

    private fun share(amount: Long, part: Long, whole: Long): Long =
        BigDecimal(amount).multiply(BigDecimal(part)).divide(BigDecimal(whole), 0, RoundingMode.HALF_UP).longValueExact()
}
