package com.ameshjayaweera.creditor.data

import com.ameshjayaweera.creditor.domain.Customer
import com.ameshjayaweera.creditor.domain.Loan
import com.ameshjayaweera.creditor.domain.LoanCalculator
import com.ameshjayaweera.creditor.domain.LoanOverview
import com.ameshjayaweera.creditor.domain.Payment
import com.ameshjayaweera.creditor.domain.PendingReminder
import com.ameshjayaweera.creditor.domain.ReminderLog
import com.ameshjayaweera.creditor.domain.Settlement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class LoanRepository(private val dao: LoanDao) {
    val customers: Flow<List<Customer>> = dao.customers().map { rows -> rows.map { it.toDomain() } }
    val reminderLogs: Flow<List<ReminderLog>> = dao.reminderLogs().map { rows -> rows.map { it.toDomain() } }

    fun overviews(today: Flow<LocalDate>): Flow<List<LoanOverview>> =
        combine(dao.customers(), dao.loans(), dao.payments(), today) { customers, loans, payments, date ->
            val customerById = customers.associate { it.id to it.toDomain() }
            val paymentsByLoan = payments.map { it.toDomain() }.groupBy { it.loanId }
            // The three queries refresh separately, so a loan can arrive a moment before its customer.
            loans.mapNotNull { row ->
                val customer = customerById[row.customerId] ?: return@mapNotNull null
                LoanCalculator.overview(customer, row.toDomain(), paymentsByLoan[row.id].orEmpty(), date)
            }
        }.flowOn(Dispatchers.Default)

    suspend fun addLoan(customer: Customer, loan: Loan): Long = dao.addLoan(customer.toRow(), loan.toRow())
    suspend fun updateCustomer(c: Customer) = dao.updateCustomer(c.id, c.name, c.phone, c.address)
    suspend fun setReminders(loanId: Long, enabled: Boolean) = dao.setReminders(loanId, enabled)
    suspend fun deleteLoan(id: Long) = dao.deleteLoan(id)

    suspend fun addPayment(loanId: Long, cents: Long, on: LocalDate): Long =
        dao.insertPayment(Payment(0, loanId, cents, on, System.currentTimeMillis()).toRow())

    /** [cents] can be zero, when earlier payments already cover the agreed amount. */
    suspend fun settle(loanId: Long, settlement: Settlement, cents: Long) = dao.settle(
        loanId, settlement.on.toEpochDay(), settlement.interestCents,
        if (cents > 0) Payment(0, loanId, cents, settlement.on, System.currentTimeMillis()).toRow() else null,
    )

    suspend fun reopen(loanId: Long) = dao.setSettlement(loanId, null, null)

    suspend fun deletePayment(id: Long) = dao.deletePayment(id)

    suspend fun logReminder(reminder: PendingReminder, today: LocalDate): Long =
        dao.insertLog(ReminderLog(0, reminder.overview.loan.id, reminder.type, reminder.dueDate, today, System.currentTimeMillis()).toRow())

    suspend fun deleteLog(id: Long) = dao.deleteLog(id)
}
