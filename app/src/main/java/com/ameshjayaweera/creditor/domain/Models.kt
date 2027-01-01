package com.ameshjayaweera.creditor.domain

import java.time.LocalDate

enum class InstallmentPeriod { DAILY, WEEKLY, MONTHLY }

data class Customer(
    val id: Long = 0,
    val name: String,
    val phone: String,
    val address: String = "",
)

data class Loan(
    val id: Long = 0,
    val customerId: Long,
    val principalCents: Long,
    val rateBps: Int,
    val installments: Int,
    val period: InstallmentPeriod,
    val givenDate: LocalDate,
    val remindersEnabled: Boolean = true,
    val rateBasis: RateBasis = RateBasis.WHOLE_LOAN,
    val settlement: Settlement? = null,
)

data class Payment(
    val id: Long = 0,
    val loanId: Long,
    val amountCents: Long,
    val paidOn: LocalDate,
    val createdAt: Long,
)

/** A record that a message was handed to the phone's SMS app. */
data class ReminderLog(
    val id: Long = 0,
    val loanId: Long,
    val type: MessageType,
    val dueDate: LocalDate,
    val sentOn: LocalDate,
    val createdAt: Long,
)

enum class LoanStatus { ON_TRACK, DUE_TODAY, OVERDUE, PERIOD_OVER, COMPLETED }

data class Installment(
    val number: Int,
    val dueDate: LocalDate,
    val amountCents: Long,
    val paidCents: Long,
) {
    val remainingCents: Long get() = amountCents - paidCents
    val isPaid: Boolean get() = remainingCents <= 0
}

data class LoanState(
    val totalCents: Long,
    val paidCents: Long,
    val schedule: List<Installment>,
    val status: LoanStatus,
    /** First installment that isn't fully paid; null once the loan is completed. */
    val next: Installment?,
    /** What is needed today to be up to date, including anything already late. */
    val payableNowCents: Long,
    val overdueCents: Long,
    val missedCount: Int,
) {
    val balanceCents: Long get() = totalCents - paidCents
    val paidInstallments: Int get() = schedule.count { it.isPaid }
    val progress: Float get() = if (totalCents == 0L) 0f else (paidCents.toDouble() / totalCents).toFloat().coerceIn(0f, 1f)
}

/** Everything a screen needs to know about one loan. */
data class LoanOverview(
    val loan: Loan,
    val customer: Customer,
    val payments: List<Payment>,
    val state: LoanState,
)
