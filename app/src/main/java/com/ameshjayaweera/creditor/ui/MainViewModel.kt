package com.ameshjayaweera.creditor.ui

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ameshjayaweera.creditor.AppLock
import com.ameshjayaweera.creditor.CreditorApp
import com.ameshjayaweera.creditor.R
import com.ameshjayaweera.creditor.data.DriveClient
import com.ameshjayaweera.creditor.data.DriveSignInNeeded
import com.ameshjayaweera.creditor.data.Settings
import com.ameshjayaweera.creditor.domain.BackupCodec
import com.ameshjayaweera.creditor.domain.BackupData
import com.ameshjayaweera.creditor.domain.BackupException
import com.ameshjayaweera.creditor.domain.Customer
import com.ameshjayaweera.creditor.domain.Loan
import com.ameshjayaweera.creditor.domain.LoanCalculator
import com.ameshjayaweera.creditor.domain.LoanOverview
import com.ameshjayaweera.creditor.domain.MessageTemplates
import com.ameshjayaweera.creditor.domain.MessageType
import com.ameshjayaweera.creditor.domain.Payment
import com.ameshjayaweera.creditor.domain.PendingReminder
import com.ameshjayaweera.creditor.domain.PhoneNumbers
import com.ameshjayaweera.creditor.domain.ReminderPlanner
import com.ameshjayaweera.creditor.domain.ReminderRules
import com.ameshjayaweera.creditor.domain.RemoteBackup
import com.ameshjayaweera.creditor.domain.Settlement
import com.ameshjayaweera.creditor.domain.SettlementQuote
import com.ameshjayaweera.creditor.work.Schedule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

data class Sms(val phone: String, val text: String)

/** One-off things the screen has to do. */
sealed interface UiEvent {
    data class Message(@StringRes val text: Int, val receipt: Sms? = null) : UiEvent
    data class ApproveDrive(val intent: PendingIntent) : UiEvent
}

data class SentReminder(val logId: Long, val customerName: String, val type: MessageType)

data class ReminderState(val pending: List<PendingReminder>, val sentToday: List<SentReminder>)

data class BackupUi(
    val busy: Boolean = false,
    /** Null until the list has been loaded. */
    val remote: List<RemoteBackup>? = null,
    /** An encrypted file waiting for its password. */
    val locked: ByteArray? = null,
    val wrongPassword: Boolean = false,
    /** Decoded and checked, waiting for the user to confirm. */
    val ready: BackupData? = null,
    val canUndo: Boolean = false,
)

class MainViewModel(private val app: CreditorApp) : AndroidViewModel(app) {
    private val c = app.container
    private val sharing = SharingStarted.WhileSubscribed(5_000)

    private val _today = MutableStateFlow(LocalDate.now())
    val today: StateFlow<LocalDate> = _today.asStateFlow()

    val settings: StateFlow<Settings?> = c.settings.flow.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val loans: StateFlow<List<LoanOverview>?> = c.loans.overviews(_today).stateIn(viewModelScope, sharing, null)
    val customers: StateFlow<List<Customer>> = c.loans.customers.stateIn(viewModelScope, sharing, emptyList())

    val reminders: StateFlow<ReminderState?> =
        combine(c.loans.overviews(_today), c.loans.reminderLogs, c.settings.flow, _today) { loans, logs, settings, date ->
            val names = loans.associate { it.loan.id to it.customer.name }
            ReminderState(
                pending = ReminderPlanner.pending(loans, logs, settings.rules, date),
                sentToday = logs.filter { it.sentOn == date }.sortedByDescending { it.createdAt }
                    .mapNotNull { log -> names[log.loanId]?.let { SentReminder(log.id, it, log.type) } },
            )
        }.stateIn(viewModelScope, sharing, null)

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events: Flow<UiEvent> = _events.receiveAsFlow()

    private val _openReminders = MutableStateFlow(false)
    val openReminders: StateFlow<Boolean> = _openReminders.asStateFlow()

    // ---- App lock -------------------------------------------------------------------------------

    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()
    private var leftAt: Long? = null

    fun onForeground() {
        _today.value = LocalDate.now()
        val left = leftAt ?: return
        leftAt = null
        val s = settings.value ?: return
        if (s.lockEnabled && AppLock.now() - left >= s.lockAfterSeconds * 1000L) _unlocked.value = false
    }

    fun onBackground() { leftAt = AppLock.now() }
    fun unlock() { _unlocked.value = true }

    /** Call only after the user has passed the prompt, both to switch it on and to switch it off. */
    fun setLock(enabled: Boolean) {
        _unlocked.value = true
        run { c.settings.setLock(enabled) }
    }

    fun setLockAfter(seconds: Int) = run { c.settings.setLockAfter(seconds) }

    // ---- Loans ----------------------------------------------------------------------------------

    fun addLoan(customer: Customer, loan: Loan, onSaved: (Long) -> Unit) = run {
        val cleaned = customer.clean()
        val id = c.loans.addLoan(cleaned, loan)
        val overview = LoanCalculator.overview(cleaned, loan.copy(id = id), emptyList(), _today.value)
        _events.send(UiEvent.Message(R.string.loan_saved, receipt(overview, MessageType.NEW_LOAN)))
        onSaved(id)
    }

    fun recordPayment(overview: LoanOverview, cents: Long, on: LocalDate) = run {
        val id = c.loans.addPayment(overview.loan.id, cents, on)
        val payment = Payment(id, overview.loan.id, cents, on, 0)
        val after = LoanCalculator.overview(overview.customer, overview.loan, overview.payments + payment, _today.value)
        _events.send(UiEvent.Message(R.string.payment_saved, receipt(after, MessageType.PAYMENT_RECEIVED, cents)))
    }

    fun settle(overview: LoanOverview, quote: SettlementQuote, on: LocalDate) = run {
        val settlement = Settlement(on, quote.interestCents)
        c.loans.settle(overview.loan.id, settlement, quote.dueNowCents)
        val payments = if (quote.dueNowCents > 0) overview.payments + Payment(0, overview.loan.id, quote.dueNowCents, on, 0) else overview.payments
        val after = LoanCalculator.overview(overview.customer, overview.loan.copy(settlement = settlement), payments, _today.value)
        val sms = if (quote.dueNowCents > 0) receipt(after, MessageType.PAYMENT_RECEIVED, quote.dueNowCents) else null
        _events.send(UiEvent.Message(R.string.loan_settled, sms))
    }

    fun reopen(loanId: Long) = run {
        c.loans.reopen(loanId)
        _events.send(UiEvent.Message(R.string.loan_reopened))
    }

    fun deletePayment(id: Long) = run {
        c.loans.deletePayment(id)
        _events.send(UiEvent.Message(R.string.payment_removed))
    }

    fun deleteLoan(id: Long) = run {
        c.loans.deleteLoan(id)
        _events.send(UiEvent.Message(R.string.loan_deleted))
    }

    fun updateCustomer(customer: Customer) = run { c.loans.updateCustomer(customer.clean()) }
    fun setReminders(loanId: Long, enabled: Boolean) = run { c.loans.setReminders(loanId, enabled) }

    private fun Customer.clean() = copy(name = name.trim(), phone = PhoneNumbers.clean(phone), address = address.trim())

    // ---- Messages -------------------------------------------------------------------------------

    /** Nothing is offered to customers who opted out of messages. */
    private suspend fun receipt(overview: LoanOverview, type: MessageType, paidCents: Long = 0): Sms? =
        if (overview.loan.remindersEnabled) sms(overview, type, c.settings.current(), paidCents) else null

    private fun sms(overview: LoanOverview, type: MessageType, s: Settings, paidCents: Long = 0) = Sms(
        overview.customer.phone,
        MessageTemplates.render(s.templates.getValue(type), MessageTemplates.valuesFor(type, overview, s.businessName, s.currency, paidCents)),
    )

    fun reminderSms(reminder: PendingReminder): Sms? = settings.value?.let { sms(reminder.overview, reminder.type, it) }
    fun markSent(reminder: PendingReminder) = run { c.loans.logReminder(reminder, _today.value) }
    fun markNotSent(logId: Long) = run { c.loans.deleteLog(logId) }
    fun openReminders() { _openReminders.value = true }
    fun remindersOpened() { _openReminders.value = false }

    // ---- Settings -------------------------------------------------------------------------------

    fun setBusiness(name: String, currency: String) = run { c.settings.setBusiness(name, currency) }
    fun setRules(rules: ReminderRules) = run { c.settings.setRules(rules) }
    fun setTemplate(type: MessageType, text: String) = run { c.settings.setTemplate(type, text) }
    fun finishOnboarding() = run { c.settings.setOnboarded() }
    fun setReminderHour(hour: Int) = run {
        c.settings.setReminderHour(hour)
        Schedule.changeReminderHour(app, hour)
    }

    // ---- Backup ---------------------------------------------------------------------------------

    private val _backup = MutableStateFlow(BackupUi(canUndo = c.backups.canUndoRestore()))
    val backup: StateFlow<BackupUi> = _backup.asStateFlow()

    fun linkDrive() = busy(R.string.drive_link_failed) {
        when (val result = c.drive.link()) {
            is DriveClient.LinkResult.NeedsApproval -> _events.send(UiEvent.ApproveDrive(result.intent))
            DriveClient.LinkResult.Linked -> linked()
        }
    }

    fun onDriveApproval(data: Intent?) = busy(R.string.drive_link_failed) {
        if (c.drive.approved(data)) linked() else _events.send(UiEvent.Message(R.string.drive_link_failed))
    }

    private suspend fun linked() {
        // List first: that proves the connection works before the app claims to be linked.
        val remote = c.backups.remoteBackups()
        c.settings.setDriveLinked(true)
        _backup.update { it.copy(remote = remote) }
        if (c.backups.backUpToDrive()) _backup.update { it.copy(remote = c.backups.remoteBackups()) }
        _events.send(UiEvent.Message(R.string.drive_linked))
    }

    fun unlinkDrive() = run {
        c.settings.setDriveLinked(false)
        _backup.update { it.copy(remote = null) }
    }

    fun loadRemote() = busy(R.string.drive_list_failed) {
        val remote = c.backups.remoteBackups()
        _backup.update { it.copy(remote = remote) }
    }

    fun backUpNow() = busy(R.string.backup_failed) {
        val done = c.backups.backUpToDrive()
        val remote = c.backups.remoteBackups()
        _backup.update { it.copy(remote = remote) }
        _events.send(UiEvent.Message(if (done) R.string.backup_done else R.string.backup_nothing))
    }

    /** Null or empty removes the password. */
    fun setBackupPassword(password: String?) = busy(R.string.password_failed) {
        val key = withContext(Dispatchers.Default) { password?.takeIf { it.isNotEmpty() }?.let { BackupCodec.deriveKey(it) } }
        c.settings.setBackupKey(key)
        _events.send(UiEvent.Message(if (key == null) R.string.password_removed else R.string.password_saved))
    }

    fun exportFileName(): String = c.backups.fileName()

    fun export(uri: Uri) = busy(R.string.export_failed) {
        val bytes = c.backups.export()
        withContext(Dispatchers.IO) {
            val out = app.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Can't open the file")
            out.use { it.write(bytes) }
        }
        _events.send(UiEvent.Message(R.string.export_done))
    }

    fun openFile(uri: Uri) = busy(R.string.restore_failed) {
        val bytes = withContext(Dispatchers.IO) {
            val input = app.contentResolver.openInputStream(uri) ?: throw IOException("Can't open the file")
            input.use { it.readBytes() }
        }
        check(bytes, null)
    }

    fun openRemote(remote: RemoteBackup) = busy(R.string.restore_failed) { check(c.backups.download(remote), null) }

    fun submitPassword(password: String) {
        val bytes = _backup.value.locked ?: return
        busy(R.string.restore_failed) { check(bytes, password) }
    }

    private suspend fun check(bytes: ByteArray, password: String?) {
        try {
            val data = c.backups.decode(bytes, password)
            _backup.update { it.copy(locked = null, wrongPassword = false, ready = data) }
        } catch (e: BackupException) {
            when (e.reason) {
                BackupException.Reason.PASSWORD_NEEDED -> _backup.update { it.copy(locked = bytes, wrongPassword = false) }
                BackupException.Reason.WRONG_PASSWORD -> _backup.update { it.copy(locked = bytes, wrongPassword = true) }
                BackupException.Reason.NOT_A_BACKUP -> _events.send(UiEvent.Message(R.string.restore_not_backup))
                BackupException.Reason.NEWER_VERSION -> _events.send(UiEvent.Message(R.string.restore_newer))
                BackupException.Reason.DAMAGED -> _events.send(UiEvent.Message(R.string.restore_damaged))
            }
        }
    }

    fun cancelRestore() = _backup.update { it.copy(locked = null, wrongPassword = false, ready = null) }

    fun confirmRestore() {
        val data = _backup.value.ready ?: return
        busy(R.string.restore_failed) {
            c.backups.restore(data)
            _backup.update { it.copy(ready = null, canUndo = true) }
            _events.send(UiEvent.Message(R.string.restore_done))
        }
    }

    fun undoRestore() = busy(R.string.restore_failed) {
        c.backups.undoRestore()
        _backup.update { it.copy(canUndo = false) }
        _events.send(UiEvent.Message(R.string.restore_undone))
    }

    // ---- Helpers --------------------------------------------------------------------------------

    private fun run(block: suspend () -> Unit) { viewModelScope.launch { block() } }

    private fun busy(@StringRes failure: Int, block: suspend () -> Unit) {
        if (_backup.value.busy) return
        _backup.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: DriveSignInNeeded) {
                _events.send(UiEvent.Message(R.string.drive_sign_in_again))
            } catch (e: Exception) {
                Log.w("Creditor", "Backup action failed", e)
                _events.send(UiEvent.Message(failure))
            } finally {
                _backup.update { it.copy(busy = false) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { MainViewModel(this[APPLICATION_KEY] as CreditorApp) }
        }
    }
}
