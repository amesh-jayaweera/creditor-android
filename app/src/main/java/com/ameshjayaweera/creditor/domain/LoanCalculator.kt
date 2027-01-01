package com.ameshjayaweera.creditor.domain

import java.math.BigInteger
import java.time.LocalDate

/**
 * Works out the whole state of a loan from its terms and its payments.
 *
 * Nothing here is stored. The old app saved "next installment", "missed installments" and "status" and
 * tried to keep them in step from several places, which is how they went wrong. Deriving them means
 * they are always right, and undoing a payment just means deleting it.
 */
object LoanCalculator {
    const val MAX_INSTALLMENTS = 2_000

    fun dueDate(givenDate: LocalDate, period: InstallmentPeriod, number: Int): LocalDate = when (period) {
        InstallmentPeriod.DAILY -> givenDate.plusDays(number.toLong())
        InstallmentPeriod.WEEKLY -> givenDate.plusWeeks(number.toLong())
        // Always counted from the start date, so 31 Jan -> 28 Feb -> 31 Mar.
        InstallmentPeriod.MONTHLY -> givenDate.plusMonths(number.toLong())
    }

    /** What the customer pays in all. After a settlement, the agreed interest replaces the original. */
    fun total(loan: Loan): Long = loan.principalCents + (loan.settlement?.interestCents ?: Interest.full(loan))

    /** Payments fill installments oldest first, so part payments and extra payments both just work. */
    fun schedule(loan: Loan, paidCents: Long): List<Installment> {
        require(loan.installments in 1..MAX_INSTALLMENTS)
        val total = total(loan)
        var previous = 0L
        return (1..loan.installments).map { number ->
            // Splitting the running total means the installments always add up to it exactly.
            val cumulative = BigInteger.valueOf(total).multiply(BigInteger.valueOf(number.toLong()))
                .divide(BigInteger.valueOf(loan.installments.toLong())).toLong()
            val amount = cumulative - previous
            val paid = (paidCents - previous).coerceIn(0, amount)
            previous = cumulative
            Installment(number, dueDate(loan.givenDate, loan.period, number), amount, paid)
        }
    }

    fun state(loan: Loan, payments: List<Payment>, today: LocalDate): LoanState {
        val total = total(loan)
        val paid = payments.sumOf { it.amountCents }
        val schedule = schedule(loan, paid)
        val next = schedule.firstOrNull { !it.isPaid }
        val late = schedule.filter { !it.isPaid && it.dueDate.isBefore(today) }
        val dueNow = schedule.filter { !it.isPaid && !it.dueDate.isAfter(today) }
        val status = when {
            next == null -> LoanStatus.COMPLETED
            schedule.last().dueDate.isBefore(today) -> LoanStatus.PERIOD_OVER
            late.isNotEmpty() -> LoanStatus.OVERDUE
            next.dueDate == today -> LoanStatus.DUE_TODAY
            else -> LoanStatus.ON_TRACK
        }
        return LoanState(
            totalCents = total,
            paidCents = paid,
            schedule = schedule,
            status = status,
            next = next,
            payableNowCents = dueNow.sumOf { it.remainingCents },
            overdueCents = late.sumOf { it.remainingCents },
            missedCount = late.size,
        )
    }

    /** What to pre-fill when recording a payment: everything due by now, or else the next installment. */
    fun suggestedPayment(state: LoanState): Long =
        if (state.payableNowCents > 0) state.payableNowCents else state.next?.remainingCents ?: 0

    fun overview(customer: Customer, loan: Loan, payments: List<Payment>, today: LocalDate) =
        LoanOverview(loan, customer, payments.sortedWith(compareByDescending<Payment> { it.paidOn }.thenByDescending { it.id }), state(loan, payments, today))
}

/** Totals for the home screen. */
data class Portfolio(
    val activeLoans: Int,
    val completedLoans: Int,
    val lentCents: Long,
    val outstandingCents: Long,
    val overdueCents: Long,
    val collectedCents: Long,
    val collectedThisMonthCents: Long,
    val interestEarnedCents: Long,
) {
    companion object {
        fun of(loans: List<LoanOverview>, today: LocalDate): Portfolio {
            val active = loans.count { it.state.status != LoanStatus.COMPLETED }
            return Portfolio(
                activeLoans = active,
                completedLoans = loans.size - active,
                lentCents = loans.sumOf { it.loan.principalCents },
                outstandingCents = loans.sumOf { it.state.balanceCents },
                overdueCents = loans.sumOf { it.state.overdueCents },
                collectedCents = loans.sumOf { it.state.paidCents },
                collectedThisMonthCents = loans.sumOf { o ->
                    o.payments.filter { it.paidOn.year == today.year && it.paidOn.month == today.month }.sumOf { it.amountCents }
                },
                // Counted only after the principal is back, so it never overstates what was really earned.
                interestEarnedCents = loans.sumOf { (it.state.paidCents - it.loan.principalCents).coerceAtLeast(0) },
            )
        }
    }
}
