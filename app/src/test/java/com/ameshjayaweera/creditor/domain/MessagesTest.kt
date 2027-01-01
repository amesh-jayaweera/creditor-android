package com.ameshjayaweera.creditor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MessagesTest {
    private val start = LocalDate.of(2027, 1, 1)
    private val customer = Customer(1, "Nimal", "0771234567")
    private val loan = Loan(1, 1, 10_000_00, 2000, 12, InstallmentPeriod.WEEKLY, start)
    private val rules = ReminderRules()

    private fun pending(today: LocalDate, logs: List<ReminderLog> = emptyList(), l: Loan = loan, r: ReminderRules = rules, paid: Long = 0) =
        ReminderPlanner.pending(
            listOf(LoanCalculator.overview(customer, l, if (paid > 0) listOf(Payment(1, 1, paid, start, 0)) else emptyList(), today)),
            logs, r, today,
        ).map { it.type }

    private fun log(type: MessageType, due: LocalDate, sent: LocalDate) = ReminderLog(1, 1, type, due, sent, 0)

    @Test fun upcomingInsideTheWindowOnlyAndOnlyOnce() {
        val due = start.plusWeeks(1)
        assertEquals(emptyList<MessageType>(), pending(due.minusDays(3)))
        assertEquals(listOf(MessageType.UPCOMING), pending(due.minusDays(2)))
        // The old app missed the reminder unless it ran on exactly the right day.
        assertEquals(listOf(MessageType.UPCOMING), pending(due.minusDays(1)))
        assertEquals(emptyList<MessageType>(), pending(due.minusDays(1), listOf(log(MessageType.UPCOMING, due, due.minusDays(2)))))
    }

    // Old bug: customers who opted out were still messaged.
    @Test fun optedOutLoansAreNeverReminded() {
        for (d in 0L..100L) assertTrue(pending(start.plusDays(d), l = loan.copy(remindersEnabled = false)).isEmpty())
    }

    @Test fun overdueRepeatsOnSchedule() {
        val due = start.plusWeeks(1)
        val today = due.plusDays(4)
        assertEquals(listOf(MessageType.OVERDUE), pending(today))
        assertTrue(pending(today, listOf(log(MessageType.OVERDUE, due, today.minusDays(2)))).isEmpty())
        assertEquals(listOf(MessageType.OVERDUE), pending(today, listOf(log(MessageType.OVERDUE, due, today.minusDays(3)))))
        assertTrue(pending(today, r = rules.copy(overdueEveryDays = 0)).isEmpty())
    }

    @Test fun dailyLoansGetNoUpcomingAndCompletedLoansGetNothing() {
        assertTrue(pending(start, l = loan.copy(period = InstallmentPeriod.DAILY)).isEmpty())
        assertEquals(listOf(MessageType.DUE_TODAY), pending(start.plusDays(1), l = loan.copy(period = InstallmentPeriod.DAILY)))
        assertTrue(pending(start.plusWeeks(1), paid = 12_000_00).isEmpty())
    }

    @Test fun rendering() {
        val o = LoanCalculator.overview(customer, loan, emptyList(), start.plusDays(5))
        val v = MessageTemplates.valuesFor(MessageType.UPCOMING, o, "My Shop", "LKR")
        assertEquals("Hi Nimal, LKR 1,000.00 due 8 Jan 2027 - My Shop {oops}",
            MessageTemplates.render("Hi {name}, {amount} due {due_date} - {business} {oops}", v))
        assertEquals(listOf("oops"), MessageTemplates.unknownPlaceholders("{name} {oops} {oops}"))
        assertEquals("{amount}", MessageTemplates.render("{name}", v + ("name" to "{amount}")))
        MessageTemplates.defaults.forEach { (type, text) ->
            assertTrue(type.name, MessageTemplates.unknownPlaceholders(text).isEmpty())
            assertEquals(type.name, 1, SmsLength.of(MessageTemplates.render(text, v)).parts)
        }
    }

    @Test fun smsParts() {
        assertEquals(0, SmsLength.of("").parts)
        assertEquals(1, SmsLength.of("a".repeat(160)).parts)
        assertEquals(2, SmsLength.of("a".repeat(161)).parts)
        assertEquals(162, SmsLength.of("{".repeat(81)).characters)
        val sinhala = "ආයුබෝවන්"
        assertTrue(SmsLength.of(sinhala).unicode)
        assertEquals(2, SmsLength.of("ආ".repeat(71)).parts)
    }

    @Test fun phones() {
        listOf("0771234567", "+94 77 123 4567", "(077) 123-4567").forEach { assertTrue(it, PhoneNumbers.isValid(it)) }
        listOf("", "12345", "abc0771234567", "07+71234567").forEach { assertFalse(it, PhoneNumbers.isValid(it)) }
        assertEquals("+94771234567", PhoneNumbers.clean("+94 77 123 4567"))
    }
}
