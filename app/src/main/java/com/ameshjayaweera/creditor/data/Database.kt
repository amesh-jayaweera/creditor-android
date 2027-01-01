package com.ameshjayaweera.creditor.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ameshjayaweera.creditor.domain.Customer
import com.ameshjayaweera.creditor.domain.InstallmentPeriod
import com.ameshjayaweera.creditor.domain.Loan
import com.ameshjayaweera.creditor.domain.MessageType
import com.ameshjayaweera.creditor.domain.Payment
import com.ameshjayaweera.creditor.domain.RateBasis
import com.ameshjayaweera.creditor.domain.ReminderLog
import com.ameshjayaweera.creditor.domain.Settlement
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Entity(tableName = "customers")
data class CustomerRow(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    val phone: String,
    val address: String,
) {
    fun toDomain() = Customer(id, name, phone, address)
}

@Entity(
    tableName = "loans",
    foreignKeys = [ForeignKey(CustomerRow::class, ["id"], ["customerId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("customerId")],
)
data class LoanRow(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val customerId: Long,
    val principalCents: Long,
    val rateBps: Int,
    val installments: Int,
    val period: String,
    val givenEpochDay: Long,
    val remindersEnabled: Boolean,
    val rateBasis: String,
    val settledEpochDay: Long?,
    val settledInterestCents: Long?,
) {
    fun toDomain() = Loan(
        id, customerId, principalCents, rateBps, installments,
        InstallmentPeriod.valueOf(period), LocalDate.ofEpochDay(givenEpochDay), remindersEnabled, RateBasis.valueOf(rateBasis),
        if (settledEpochDay != null && settledInterestCents != null) Settlement(LocalDate.ofEpochDay(settledEpochDay), settledInterestCents) else null,
    )
}

@Entity(
    tableName = "payments",
    foreignKeys = [ForeignKey(LoanRow::class, ["id"], ["loanId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("loanId")],
)
data class PaymentRow(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val loanId: Long,
    val amountCents: Long,
    val paidEpochDay: Long,
    val createdAt: Long,
) {
    fun toDomain() = Payment(id, loanId, amountCents, LocalDate.ofEpochDay(paidEpochDay), createdAt)
}

@Entity(
    tableName = "reminder_logs",
    foreignKeys = [ForeignKey(LoanRow::class, ["id"], ["loanId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("loanId")],
)
data class ReminderLogRow(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val loanId: Long,
    val type: String,
    val dueEpochDay: Long,
    val sentEpochDay: Long,
    val createdAt: Long,
) {
    fun toDomain() = ReminderLog(
        id, loanId, MessageType.valueOf(type), LocalDate.ofEpochDay(dueEpochDay), LocalDate.ofEpochDay(sentEpochDay), createdAt,
    )
}

fun Customer.toRow() = CustomerRow(id, name, phone, address)
fun Loan.toRow() = LoanRow(
    id, customerId, principalCents, rateBps, installments, period.name, givenDate.toEpochDay(), remindersEnabled,
    rateBasis.name, settlement?.on?.toEpochDay(), settlement?.interestCents,
)
fun Payment.toRow() = PaymentRow(id, loanId, amountCents, paidOn.toEpochDay(), createdAt)
fun ReminderLog.toRow() = ReminderLogRow(id, loanId, type.name, dueDate.toEpochDay(), sentOn.toEpochDay(), createdAt)

@Dao
interface LoanDao {
    @Query("SELECT * FROM customers ORDER BY name COLLATE NOCASE") fun customers(): Flow<List<CustomerRow>>
    @Query("SELECT * FROM loans ORDER BY id DESC") fun loans(): Flow<List<LoanRow>>
    @Query("SELECT * FROM payments") fun payments(): Flow<List<PaymentRow>>
    @Query("SELECT * FROM reminder_logs") fun reminderLogs(): Flow<List<ReminderLogRow>>

    @Insert suspend fun insertCustomer(row: CustomerRow): Long
    @Insert suspend fun insertLoan(row: LoanRow): Long
    @Insert suspend fun insertPayment(row: PaymentRow): Long
    @Insert suspend fun insertLog(row: ReminderLogRow): Long
    @Insert suspend fun insertCustomers(rows: List<CustomerRow>)
    @Insert suspend fun insertLoans(rows: List<LoanRow>)
    @Insert suspend fun insertPayments(rows: List<PaymentRow>)
    @Insert suspend fun insertLogs(rows: List<ReminderLogRow>)

    @Query("UPDATE customers SET name = :name, phone = :phone, address = :address WHERE id = :id")
    suspend fun updateCustomer(id: Long, name: String, phone: String, address: String)

    @Query("UPDATE loans SET remindersEnabled = :enabled WHERE id = :loanId")
    suspend fun setReminders(loanId: Long, enabled: Boolean)

    @Query("UPDATE loans SET settledEpochDay = :epochDay, settledInterestCents = :interestCents WHERE id = :loanId")
    suspend fun setSettlement(loanId: Long, epochDay: Long?, interestCents: Long?)

    @Query("UPDATE loans SET settledEpochDay = NULL, settledInterestCents = NULL WHERE id = (SELECT loanId FROM payments WHERE id = :paymentId)")
    suspend fun reopenLoanOfPayment(paymentId: Long)

    @Query("DELETE FROM payments WHERE id = :id") suspend fun deletePaymentRow(id: Long)
    @Query("DELETE FROM reminder_logs WHERE id = :id") suspend fun deleteLog(id: Long)
    @Query("DELETE FROM loans WHERE id = :id") suspend fun deleteLoanRow(id: Long)
    @Query("DELETE FROM customers WHERE id NOT IN (SELECT customerId FROM loans)") suspend fun deleteUnusedCustomers()
    @Query("DELETE FROM reminder_logs") suspend fun clearLogs()
    @Query("DELETE FROM payments") suspend fun clearPayments()
    @Query("DELETE FROM loans") suspend fun clearLoans()
    @Query("DELETE FROM customers") suspend fun clearCustomers()

    /** Saves the customer (new, or updated when the id is set) and the loan together, or neither. */
    @Transaction
    suspend fun addLoan(customer: CustomerRow, loan: LoanRow): Long {
        val customerId = if (customer.id == 0L) {
            insertCustomer(customer)
        } else {
            updateCustomer(customer.id, customer.name, customer.phone, customer.address)
            customer.id
        }
        return insertLoan(loan.copy(customerId = customerId))
    }

    /** The last payment and the agreed interest are saved together, or neither. */
    @Transaction
    suspend fun settle(loanId: Long, epochDay: Long, interestCents: Long, payment: PaymentRow?) {
        if (payment != null) insertPayment(payment)
        setSettlement(loanId, epochDay, interestCents)
    }

    /** A settlement only holds while it is fully paid, so removing any payment brings back the original terms. */
    @Transaction
    suspend fun deletePayment(id: Long) {
        reopenLoanOfPayment(id)
        deletePaymentRow(id)
    }

    @Transaction
    suspend fun deleteLoan(id: Long) {
        deleteLoanRow(id)
        deleteUnusedCustomers()
    }

    /** All or nothing: if any row fails, the existing data stays untouched. */
    @Transaction
    suspend fun replaceAll(customers: List<CustomerRow>, loans: List<LoanRow>, payments: List<PaymentRow>, logs: List<ReminderLogRow>) {
        clearLogs(); clearPayments(); clearLoans(); clearCustomers()
        insertCustomers(customers); insertLoans(loans); insertPayments(payments); insertLogs(logs)
    }
}

/**
 * When this changes, raise [version] and add a Migration. Never use fallbackToDestructiveMigration:
 * wiping a lender's book on update is exactly what the old app did.
 */
@Database(
    entities = [CustomerRow::class, LoanRow::class, PaymentRow::class, ReminderLogRow::class],
    version = 2,
    exportSchema = true,
)
abstract class CreditorDatabase : RoomDatabase() {
    abstract fun loanDao(): LoanDao

    companion object {
        fun open(context: Context): CreditorDatabase =
            Room.databaseBuilder(context, CreditorDatabase::class.java, "creditor.db").addMigrations(ADD_RATE_BASIS_AND_SETTLEMENT).build()

        /** Loans made before this version charged one rate on the whole loan, so their totals stay exactly the same. */
        private val ADD_RATE_BASIS_AND_SETTLEMENT = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE loans ADD COLUMN rateBasis TEXT NOT NULL DEFAULT 'WHOLE_LOAN'")
                db.execSQL("ALTER TABLE loans ADD COLUMN settledEpochDay INTEGER")
                db.execSQL("ALTER TABLE loans ADD COLUMN settledInterestCents INTEGER")
            }
        }
    }
}
