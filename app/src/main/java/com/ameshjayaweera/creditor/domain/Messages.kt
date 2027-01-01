package com.ameshjayaweera.creditor.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class MessageType { UPCOMING, DUE_TODAY, OVERDUE, PAYMENT_RECEIVED, NEW_LOAN }

object MessageTemplates {
    val placeholders = listOf("name", "amount", "due_date", "balance", "paid", "total", "missed", "business")
    private val token = Regex("""\{(\w+)\}""")
    const val MAX_LENGTH = 480

    val defaults: Map<MessageType, String> = mapOf(
        MessageType.UPCOMING to "Hi {name}, your next installment of {amount} is due on {due_date}. Thank you! - {business}",
        MessageType.DUE_TODAY to "Hi {name}, your installment of {amount} is due today. Thank you! - {business}",
        MessageType.OVERDUE to "Hi {name}, {amount} was due on {due_date} and has not been received yet. Please pay as soon as you can. - {business}",
        MessageType.PAYMENT_RECEIVED to "Hi {name}, we received {paid}. Remaining balance: {balance}. Thank you! - {business}",
        MessageType.NEW_LOAN to "Hi {name}, your loan is recorded. Total to pay: {total}. First installment: {amount} on {due_date}. - {business}",
    )

    fun unknownPlaceholders(template: String): List<String> =
        token.findAll(template).map { it.groupValues[1] }.filter { it !in placeholders }.distinct().toList()

    /** One pass over the template, so a customer called "{amount}" can't inject anything. */
    fun render(template: String, values: Map<String, String>): String =
        token.replace(template) { values[it.groupValues[1]] ?: it.value }

    fun valuesFor(
        type: MessageType,
        overview: LoanOverview,
        business: String,
        currency: String,
        paidCents: Long = 0,
    ): Map<String, String> {
        val state = overview.state
        val amount = when (type) {
            MessageType.OVERDUE -> state.overdueCents
            MessageType.DUE_TODAY -> state.payableNowCents
            else -> state.next?.remainingCents ?: 0
        }
        return mapOf(
            "name" to overview.customer.name,
            "amount" to Money.format(amount, currency),
            "due_date" to (state.next?.dueDate?.let(::formatDate) ?: "-"),
            "balance" to Money.format(state.balanceCents, currency),
            "paid" to Money.format(paidCents, currency),
            "total" to Money.format(state.totalCents, currency),
            "missed" to state.missedCount.toString(),
            "business" to business,
        )
    }

    fun formatDate(date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
}

/** How many SMS parts a message needs, which is what the network charges for. */
object SmsLength {
    private const val GSM = "@£\$¥èéùìòÇ\nØø\rÅåΔ_ΦΓΛΩΠΨΣΘΞÆæßÉ !\"#¤%&'()*+,-./0123456789:;<=>?¡ABCDEFGHIJKLMNOPQRSTUVWXYZÄÖÑÜ§¿abcdefghijklmnopqrstuvwxyzäöñüà"
    private const val GSM_EXTENDED = "^{}\\[~]|€"

    data class Result(val characters: Int, val parts: Int, val unicode: Boolean)

    fun of(text: String): Result {
        val unicode = text.any { it !in GSM && it !in GSM_EXTENDED }
        val length = if (unicode) text.length else text.length + text.count { it in GSM_EXTENDED }
        val single = if (unicode) 70 else 160
        val multi = if (unicode) 67 else 153
        val parts = when {
            length == 0 -> 0
            length <= single -> 1
            else -> (length + multi - 1) / multi
        }
        return Result(length, parts, unicode)
    }
}

data class ReminderRules(
    /** Remind this many days before the due date; 0 turns it off. */
    val daysAhead: Int = 2,
    val dueToday: Boolean = true,
    /** Remind again about late payments every this many days; 0 turns it off. */
    val overdueEveryDays: Int = 3,
)

data class PendingReminder(val overview: LoanOverview, val type: MessageType, val dueDate: LocalDate)

object ReminderPlanner {
    fun pending(
        loans: List<LoanOverview>,
        logs: List<ReminderLog>,
        rules: ReminderRules,
        today: LocalDate,
    ): List<PendingReminder> {
        val byLoan = logs.groupBy { it.loanId }
        return loans.mapNotNull { overview ->
            if (!overview.loan.remindersEnabled) return@mapNotNull null
            val next = overview.state.next ?: return@mapNotNull null
            val sent = byLoan[overview.loan.id].orEmpty()
            val days = ChronoUnit.DAYS.between(today, next.dueDate)
            // A daily loan is due again tomorrow anyway, so an "upcoming" text would go out every single day.
            val window = if (overview.loan.period == InstallmentPeriod.DAILY) 0 else rules.daysAhead
            val type = when {
                days < 0 -> {
                    val last = sent.filter { it.type == MessageType.OVERDUE }.maxOfOrNull { it.sentOn }
                    val ready = last == null || ChronoUnit.DAYS.between(last, today) >= rules.overdueEveryDays
                    MessageType.OVERDUE.takeIf { rules.overdueEveryDays > 0 && ready }
                }
                days == 0L -> MessageType.DUE_TODAY.takeIf {
                    rules.dueToday && sent.none { it.type == MessageType.DUE_TODAY && it.dueDate == next.dueDate }
                }
                days <= window -> MessageType.UPCOMING.takeIf {
                    sent.none { it.type == MessageType.UPCOMING && it.dueDate == next.dueDate }
                }
                else -> null
            }
            type?.let { PendingReminder(overview, it, next.dueDate) }
        }.sortedWith(compareBy({ it.dueDate }, { it.overview.customer.name.lowercase() }))
    }
}

object PhoneNumbers {
    fun clean(text: String): String = text.filter { it.isDigit() || it == '+' }
    fun isValid(text: String): Boolean =
        text.trim().matches(Regex("""\+?[\d\s\-()]+""")) && clean(text).matches(Regex("""\+?\d{7,15}"""))
}
