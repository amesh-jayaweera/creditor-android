package com.ameshjayaweera.creditor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class BackupTest {
    private val day = LocalDate.of(2027, 1, 1)
    private val data = BackupData(
        1234567890123, "මගේ Shop \"&\"", "LKR", ReminderRules(1, false, 5),
        MessageTemplates.defaults + (MessageType.UPCOMING to "Hi {name}\nBye"),
        listOf(Customer(3, "Nimal", "0771234567", "Kandy")),
        listOf(Loan(7, 3, 10_000_00, 1250, 12, InstallmentPeriod.MONTHLY, day, false, RateBasis.WEEK, Settlement(day.plusDays(3), 77_00))),
        listOf(Payment(9, 7, 500_50, day, 42)),
        listOf(ReminderLog(2, 7, MessageType.OVERDUE, day, day.plusDays(1), 43)),
    )

    private fun reason(block: () -> Unit): BackupException.Reason {
        try { block() } catch (e: BackupException) { return e.reason }
        fail("Expected a BackupException"); throw IllegalStateException()
    }

    @Test fun plainRoundTrip() = assertEquals(data, BackupCodec.decode(BackupCodec.encode(data, null), null))

    @Test fun encryptedRoundTrip() {
        val bytes = BackupCodec.encode(data, BackupCodec.deriveKey("s3cret"))
        assertFalse(String(bytes).contains("Nimal"))
        assertEquals(data, BackupCodec.decode(bytes, "s3cret"))
        assertEquals(BackupException.Reason.WRONG_PASSWORD, reason { BackupCodec.decode(bytes, "nope") })
        assertEquals(BackupException.Reason.PASSWORD_NEEDED, reason { BackupCodec.decode(bytes, null) })
    }

    @Test fun filesFromTheFirstVersionStillRestore() {
        val loan = """{"id":7,"customerId":3,"principalCents":1000000,"rateBps":2000,"installments":12,"period":"WEEKLY","givenDate":"2027-01-01","remindersEnabled":true}"""
        val old = """{"app":"creditor-backup","version":1,"createdAt":5,"data":{"businessName":"A","currency":"LKR","daysAhead":2,"dueToday":true,
            "overdueEveryDays":3,"templates":{},"customers":[{"id":3,"name":"N","phone":"0771234567","address":""}],"loans":[$loan],"payments":[],"reminderLogs":[]}}"""
        val restored = BackupCodec.decode(old.toByteArray(), null).loans.single()
        assertEquals(RateBasis.WHOLE_LOAN, restored.rateBasis)
        assertEquals(null, restored.settlement)
        assertEquals(12_000_00L, LoanCalculator.total(restored))
    }

    @Test fun badFilesAreRefused() {
        val good = String(BackupCodec.encode(data, null))
        assertEquals(BackupException.Reason.NOT_A_BACKUP, reason { BackupCodec.decode("hello".toByteArray(), null) })
        assertEquals(BackupException.Reason.NOT_A_BACKUP, reason { BackupCodec.decode("{}".toByteArray(), null) })
        assertEquals(BackupException.Reason.NEWER_VERSION, reason { BackupCodec.decode(good.replace("\"version\":2", "\"version\":3").toByteArray(), null) })
        assertEquals(BackupException.Reason.DAMAGED, reason { BackupCodec.decode(good.replace("MONTHLY", "YEARLY").toByteArray(), null) })
        val orphan = BackupCodec.encode(data.copy(customers = emptyList()), null)
        assertEquals(BackupException.Reason.DAMAGED, reason { BackupCodec.decode(orphan, null) })
    }

    private val zone = ZoneId.of("Asia/Colombo")
    private fun at(date: LocalDate, hour: Int = 3) = LocalDateTime.of(date, java.time.LocalTime.of(hour, 0)).atZone(zone).toInstant().toEpochMilli()
    private fun file(id: String, date: LocalDate, hour: Int = 3) = RemoteBackup(id, id, at(date, hour), 1)

    @Test fun keepsThreeDays() {
        val files = (0L..20L).map { file("d$it", day.minusDays(it)) }
        assertEquals((3L..20L).map { "d$it" }, BackupRetention.toDelete(files, at(day, 9), zone).map { it.id })
    }

    @Test fun neverDeletesTheNewestAndKeepsOnePerDay() {
        assertTrue(BackupRetention.toDelete(emptyList(), at(day), zone).isEmpty())
        val old = listOf(file("a", day.minusDays(60)), file("b", day.minusDays(40)))
        assertEquals(listOf("a"), BackupRetention.toDelete(old, at(day), zone).map { it.id })
        val same = listOf(file("early", day, 1), file("late", day, 8))
        assertEquals(listOf("early"), BackupRetention.toDelete(same, at(day, 9), zone).map { it.id })
    }
}
