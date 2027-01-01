package com.ameshjayaweera.creditor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LoanCalculatorTest {
    private val start = LocalDate.of(2027, 1, 1)
    // 10,000 at 20% over 12 weeks: 12,000 total, 1,000 a week.
    private val weekly = Loan(1, 1, 10_000_00, 2000, 12, InstallmentPeriod.WEEKLY, start)
    private fun pay(cents: Long, on: LocalDate = start, id: Long = 1) = Payment(id, 1, cents, on, 0)

    @Test fun moneyParsing() {
        assertEquals(150050L, Money.parseCents("1500.50"))
        assertEquals(150050L, Money.parseCents("1,500.5"))
        assertEquals(150000L, Money.parseCents("1500."))
        assertEquals(50L, Money.parseCents(".5"))
        listOf("", ".", "-5", "1.234", "abc", "1e5", "99999999999").forEach { assertNull(it, Money.parseCents(it)) }
        assertEquals("LKR 1,234,567.05", Money.format(123456705, "LKR"))
        assertEquals("1500.50", Money.toInput(150050))
        assertEquals(1250, Money.parseRateBps("12.5"))
        assertEquals("12.5%", Money.formatRate(1250))
        assertEquals("20%", Money.formatRate(2000))
    }

    @Test fun installmentsAlwaysAddUpToTheTotal() {
        for (count in listOf(1, 3, 7, 12, 365, 2000)) {
            val loan = weekly.copy(principalCents = 9_999_99, rateBps = 1733, installments = count)
            val schedule = LoanCalculator.schedule(loan, 0)
            assertEquals(Money.totalWithInterest(loan.principalCents, loan.rateBps), schedule.sumOf { it.amountCents })
            assertTrue(schedule.maxOf { it.amountCents } - schedule.minOf { it.amountCents } <= 1)
        }
    }

    @Test fun largestLoanDoesNotOverflow() {
        val loan = weekly.copy(principalCents = Money.MAX_CENTS, rateBps = 100_000, installments = 2000)
        assertEquals(Money.MAX_CENTS * 11, LoanCalculator.schedule(loan, 0).sumOf { it.amountCents })
    }

    // Old bug: a normal payment was added, but the installment still showed as due.
    @Test fun normalPaymentMovesTheDueDateOn() {
        val state = LoanCalculator.state(weekly, listOf(pay(1_000_00)), start.plusDays(3))
        assertEquals(LocalDate.of(2027, 1, 15), state.next!!.dueDate)
        assertEquals(11_000_00L, state.balanceCents)
        assertEquals(LoanStatus.ON_TRACK, state.status)
    }

    // Old bug: the last payment was never saved.
    @Test fun finalPaymentCompletesTheLoanWithTheFullAmount() {
        val state = LoanCalculator.state(weekly, listOf(pay(11_000_00), pay(1_000_00, id = 2)), start)
        assertEquals(LoanStatus.COMPLETED, state.status)
        assertEquals(12_000_00L, state.paidCents)
        assertEquals(0L, state.balanceCents)
        assertNull(state.next)
        assertEquals(0L, LoanCalculator.suggestedPayment(state))
    }

    // Old bug: a missed daily installment jumped 30 days ahead.
    @Test fun missedDailyInstallmentsCountOnePerDay() {
        val daily = weekly.copy(period = InstallmentPeriod.DAILY)
        val state = LoanCalculator.state(daily, emptyList(), start.plusDays(4))
        assertEquals(3, state.missedCount)
        assertEquals(3_000_00L, state.overdueCents)
        assertEquals(4_000_00L, state.payableNowCents)
        assertEquals(start.plusDays(1), state.next!!.dueDate)
        assertEquals(LoanStatus.OVERDUE, state.status)
    }

    @Test fun partPaymentLeavesTheRestDue() {
        val state = LoanCalculator.state(weekly, listOf(pay(400_00)), start.plusDays(7))
        assertEquals(LoanStatus.DUE_TODAY, state.status)
        assertEquals(600_00L, state.payableNowCents)
        assertEquals(600_00L, LoanCalculator.suggestedPayment(state))
    }

    @Test fun extraPaymentCoversLaterInstallments() {
        val state = LoanCalculator.state(weekly, listOf(pay(2_500_00)), start)
        assertEquals(2, state.paidInstallments)
        assertEquals(500_00L, state.next!!.remainingCents)
        assertEquals(start.plusWeeks(3), state.next!!.dueDate)
    }

    @Test fun periodOverOnlyAfterTheLastDueDate() {
        val last = start.plusWeeks(12)
        assertEquals(LoanStatus.OVERDUE, LoanCalculator.state(weekly, emptyList(), last).status)
        assertEquals(LoanStatus.DUE_TODAY, LoanCalculator.state(weekly, listOf(pay(11_000_00)), last).status)
        assertEquals(LoanStatus.PERIOD_OVER, LoanCalculator.state(weekly, listOf(pay(11_000_00)), last.plusDays(1)).status)
    }

    @Test fun monthlyDatesKeepTheOriginalDay() {
        val jan31 = LocalDate.of(2027, 1, 31)
        assertEquals(LocalDate.of(2027, 2, 28), LoanCalculator.dueDate(jan31, InstallmentPeriod.MONTHLY, 1))
        assertEquals(LocalDate.of(2027, 3, 31), LoanCalculator.dueDate(jan31, InstallmentPeriod.MONTHLY, 2))
    }

    @Test fun portfolioTotals() {
        val c = Customer(1, "Nimal", "0771234567")
        val today = LocalDate.of(2027, 2, 10)
        val done = LoanCalculator.overview(c, weekly, listOf(pay(5_000_00, LocalDate.of(2027, 1, 20)), pay(7_000_00, today, 2)), today)
        val open = LoanCalculator.overview(c, weekly.copy(id = 2), emptyList(), today)
        val p = Portfolio.of(listOf(done, open), today)
        assertEquals(1, p.activeLoans); assertEquals(1, p.completedLoans)
        assertEquals(20_000_00L, p.lentCents); assertEquals(12_000_00L, p.outstandingCents)
        assertEquals(7_000_00L, p.collectedThisMonthCents); assertEquals(2_000_00L, p.interestEarnedCents)
        assertEquals(5_000_00L, p.overdueCents)
    }
}
