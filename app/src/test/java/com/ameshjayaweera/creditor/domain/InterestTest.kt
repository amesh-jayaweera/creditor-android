package com.ameshjayaweera.creditor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class InterestTest {
    private val start = LocalDate.of(2027, 1, 1)
    private fun loan(rateBps: Int, basis: RateBasis, count: Int, period: InstallmentPeriod) =
        Loan(1, 1, 10_000_00, rateBps, count, period, start, rateBasis = basis)

    @Test fun wholeLoanIgnoresTime() {
        for (p in InstallmentPeriod.entries) for (n in listOf(1, 12, 365))
            assertEquals(2_000_00L, Interest.full(loan(2000, RateBasis.WHOLE_LOAN, n, p)))
    }

    @Test fun matchingPeriodsAreNeverConverted() {
        assertEquals(1_500_00L, Interest.full(loan(500, RateBasis.MONTH, 3, InstallmentPeriod.MONTHLY)))
        assertEquals(2_400_00L, Interest.full(loan(200, RateBasis.WEEK, 12, InstallmentPeriod.WEEKLY)))
        assertEquals(1_000_00L, Interest.full(loan(50, RateBasis.DAY, 20, InstallmentPeriod.DAILY)))
        assertEquals(1_200_00L, Interest.full(loan(1200, RateBasis.YEAR, 12, InstallmentPeriod.MONTHLY)))
    }

    @Test fun otherPeriodsConvert() {
        val weekly = loan(500, RateBasis.MONTH, 12, InstallmentPeriod.WEEKLY) // 84 days = 2.8 months
        assertEquals("2.8", Interest.periods(weekly)!!.toPlainString())
        assertEquals(1_400_00L, Interest.full(weekly))
        assertEquals(1400, Interest.effectiveBps(weekly))
        assertEquals(1_000_00L, Interest.full(loan(500, RateBasis.MONTH, 60, InstallmentPeriod.DAILY)))
        assertEquals(3_650_00L, Interest.full(loan(3650, RateBasis.YEAR, 365, InstallmentPeriod.DAILY)))
        assertEquals(6_00_00L, Interest.full(loan(100, RateBasis.DAY, 6, InstallmentPeriod.DAILY)))
        assertEquals(9_000_00L, Interest.full(loan(100, RateBasis.DAY, 3, InstallmentPeriod.MONTHLY)))
        assertEquals("20", Interest.periods(loan(1, RateBasis.DAY, 20, InstallmentPeriod.DAILY))!!.toPlainString())
    }

    @Test fun biggestAllowedLoanDoesNotOverflow() {
        val l = Loan(1, 1, Money.MAX_CENTS, 100_000, 2000, InstallmentPeriod.MONTHLY, start, rateBasis = RateBasis.DAY)
        assertEquals(Money.MAX_CENTS * 10 * 60_000, Interest.full(l))
        assertEquals(LoanCalculator.total(l), LoanCalculator.schedule(l, 0).sumOf { it.amountCents })
        assertTrue(Interest.effectiveBps(l) > 0)
    }

    private val weekly = loan(2000, RateBasis.WHOLE_LOAN, 10, InstallmentPeriod.WEEKLY) // 2,000 over 70 days

    @Test fun interestToDateGrowsByTheDayAndStopsAtFull() {
        assertEquals(0L, Interest.toDate(weekly, start.minusDays(5)))
        assertEquals(0L, Interest.toDate(weekly, start))
        assertEquals(1_000_00L, Interest.toDate(weekly, start.plusDays(35)))
        assertEquals(2_000_00L, Interest.toDate(weekly, start.plusDays(70)))
        assertEquals(2_000_00L, Interest.toDate(weekly, start.plusDays(500)))
    }

    @Test fun theThreeWaysToSettle() {
        val on = start.plusDays(35)
        val paid = 3_600_00L
        assertEquals(SettlementQuote(2_000_00, 8_400_00, 0, 0), Interest.quote(weekly, paid, SettlementOption.FULL, on))
        assertEquals(SettlementQuote(1_000_00, 7_400_00, 1_000_00, 0), Interest.quote(weekly, paid, SettlementOption.TO_DATE, on))
        assertEquals(SettlementQuote(500_00, 6_900_00, 1_500_00, 0), Interest.quote(weekly, paid, SettlementOption.PERCENT, on, 2500))
        assertEquals(6_400_00L, Interest.quote(weekly, paid, SettlementOption.PERCENT, on, 0).dueNowCents)
    }

    @Test fun neverAsksForANegativeAmount() {
        // 11,500 paid, so 1,500 of interest is in already; asking for 500 would mean a refund of 1,000.
        val q = Interest.quote(weekly, 11_500_00, SettlementOption.PERCENT, start, 2500)
        assertEquals(SettlementQuote(1_500_00, 0, 500_00, 1_000_00), q)
    }

    @Test fun aSettledLoanIsCompletedAndReopensCleanly() {
        val on = start.plusDays(35)
        val first = Payment(1, 1, 3_600_00, start.plusDays(21), 0)
        val q = Interest.quote(weekly, first.amountCents, SettlementOption.TO_DATE, on)
        val settled = weekly.copy(settlement = Settlement(on, q.interestCents))
        val state = LoanCalculator.state(settled, listOf(first, Payment(2, 1, q.dueNowCents, on, 0)), on.plusDays(90))
        assertEquals(LoanStatus.COMPLETED, state.status)
        assertEquals(0L, state.balanceCents)
        assertEquals(11_000_00L, state.totalCents)
        val reopened = LoanCalculator.state(weekly, listOf(first), on)
        assertEquals(8_400_00L, reopened.balanceCents)
        assertEquals(LoanStatus.OVERDUE, reopened.status)
    }
}
