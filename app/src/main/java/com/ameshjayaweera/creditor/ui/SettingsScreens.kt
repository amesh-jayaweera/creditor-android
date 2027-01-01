package com.ameshjayaweera.creditor.ui

import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ameshjayaweera.creditor.AppLock
import com.ameshjayaweera.creditor.R
import com.ameshjayaweera.creditor.data.Settings
import com.ameshjayaweera.creditor.domain.MessageTemplates
import com.ameshjayaweera.creditor.domain.MessageType
import com.ameshjayaweera.creditor.domain.RemoteBackup
import com.ameshjayaweera.creditor.domain.SmsLength

@Composable
private fun Page(title: String, onBack: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) = Screen(title, onBack) { padding ->
    Column(
        Modifier.widthIn(max = ContentWidth).fillMaxWidth().verticalScroll(rememberScrollState()).padding(padding).imePadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
fun SettingsScreen(model: MainViewModel, openTemplates: () -> Unit, openBackup: () -> Unit) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val s = settings ?: return
    var editing by rememberSaveable { mutableStateOf(false) }

    Page(stringResource(R.string.tab_settings), null) {
        Panel {
            LinkRow(R.drawable.ic_store, s.businessName.ifBlank { stringResource(R.string.business_name) }, stringResource(R.string.currency_value, s.currency)) { editing = true }
        }
        SectionTitle(stringResource(R.string.security))
        Panel { LockSettings(model, s) }
        SectionTitle(stringResource(R.string.tab_reminders))
        Panel {
            LinkRow(R.drawable.ic_sms, stringResource(R.string.message_templates), stringResource(R.string.message_templates_body), openTemplates)
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Choice(stringResource(R.string.days_ahead), listOf(0, 1, 2, 3, 5, 7), s.rules.daysAhead, { dayLabel(it) }) {
                model.setRules(s.rules.copy(daysAhead = it))
            }
            SwitchRow(stringResource(R.string.remind_due_today), s.rules.dueToday, { model.setRules(s.rules.copy(dueToday = it)) })
            Choice(stringResource(R.string.overdue_every), listOf(0, 1, 3, 7), s.rules.overdueEveryDays, { dayLabel(it) }) {
                model.setRules(s.rules.copy(overdueEveryDays = it))
            }
            Choice(stringResource(R.string.notify_at), listOf(7, 8, 9, 10, 12, 17), s.reminderHour, { "%02d:00".format(it) }, model::setReminderHour)
        }
        SectionTitle(stringResource(R.string.backup))
        Panel { LinkRow(R.drawable.ic_cloud, stringResource(R.string.google_drive), backupStatus(s), openBackup) }
    }
    if (editing) BusinessDialog(s, { editing = false }, model::setBusiness)
}

@Composable
private fun dayLabel(days: Int): String = if (days == 0) stringResource(R.string.off) else stringResource(R.string.days_short, days)

@Composable
fun backupStatus(s: Settings): String = when {
    !s.driveLinked -> stringResource(R.string.drive_not_linked)
    s.lastBackupFailed -> stringResource(R.string.last_backup_failed)
    s.lastBackupAt == 0L -> stringResource(R.string.no_backup_yet)
    else -> stringResource(R.string.last_backup, timeText(s.lastBackupAt))
}

@Composable
private fun timeText(millis: Long): String =
    DateUtils.formatDateTime(LocalContext.current, millis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH)

/** One row of chips that scrolls sideways when it doesn't fit. */
@Composable
private fun Choice(title: String, options: List<Int>, selected: Int, label: @Composable (Int) -> String, onPick: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { FilterChip(selected = it == selected, onClick = { onPick(it) }, label = { Text(label(it)) }) }
        }
    }
}

@Composable
fun LockSettings(model: MainViewModel, s: Settings) {
    val activity = LocalContext.current as FragmentActivity
    var needsPhoneLock by rememberSaveable { mutableStateOf(false) }
    SwitchRow(stringResource(R.string.app_lock), s.lockEnabled, { enable ->
        // Prove it's the owner both ways: switching on checks that it works, switching off must not be free.
        if (AppLock.available(activity)) AppLock.prompt(activity) { model.setLock(enable) } else needsPhoneLock = true
    }, stringResource(R.string.app_lock_body))
    if (s.lockEnabled) {
        Choice(stringResource(R.string.lock_after), listOf(0, 60, 300, 900), s.lockAfterSeconds, {
            if (it == 0) stringResource(R.string.immediately) else stringResource(R.string.minutes_short, it / 60)
        }, model::setLockAfter)
    }
    if (needsPhoneLock) {
        ConfirmDialog(
            stringResource(R.string.phone_lock_needed), stringResource(R.string.phone_lock_needed_body),
            stringResource(R.string.open_settings), { needsPhoneLock = false },
        ) { AppLock.openPhoneSetup(activity) }
    }
}

@Composable
private fun BusinessDialog(s: Settings, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(s.businessName) }
    var currency by rememberSaveable { mutableStateOf(s.currency) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.your_business)) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { BusinessFields(name, { name = it }, currency, { currency = it }) } },
        confirmButton = {
            TextButton(onClick = { onSave(name, currency); onDismiss() }, enabled = name.isNotBlank() && currency.isNotBlank()) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun BusinessFields(name: String, onName: (String) -> Unit, currency: String, onCurrency: (String) -> Unit) {
    Field(name, { if (it.length <= 40) onName(it) }, stringResource(R.string.business_name), help = stringResource(R.string.business_name_help), capitalize = KeyboardCapitalization.Words)
    Field(currency, { if (it.length <= 5) onCurrency(it) }, stringResource(R.string.currency), help = stringResource(R.string.currency_help), ime = ImeAction.Done)
}

// ---- Message templates ----------------------------------------------------------------------------

@Composable
fun TemplatesScreen(model: MainViewModel, onBack: () -> Unit) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val s = settings ?: return
    var type by rememberSaveable { mutableStateOf(MessageType.UPCOMING) }
    Page(stringResource(R.string.message_templates), onBack) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MessageType.entries.forEach { FilterChip(selected = it == type, onClick = { type = it }, label = { Text(stringResource(it.label)) }) }
        }
        TemplateEditor(type, s) { model.setTemplate(type, it) }
    }
}

@Composable
fun TemplateEditor(
    type: MessageType,
    s: Settings,
    /** Reports the text as it is typed, or null while it can't be used. */
    onDraft: (String?) -> Unit = {},
    onSave: (String) -> Unit,
) {
    val saved = s.templates.getValue(type)
    var text by rememberSaveable(type, saved) { mutableStateOf(saved) }
    val unknown = MessageTemplates.unknownPlaceholders(text)
    val sample = MessageTemplates.render(text, sampleValues(s))
    val size = SmsLength.of(sample)
    LaunchedEffect(text) { onDraft(text.trim().takeIf { it.isNotEmpty() && unknown.isEmpty() }) }
    Field(
        text, { if (it.length <= MessageTemplates.MAX_LENGTH) text = it }, stringResource(R.string.message_text), singleLine = false,
        capitalize = KeyboardCapitalization.Sentences, ime = ImeAction.Default,
        error = if (unknown.isEmpty()) null else stringResource(R.string.unknown_placeholder, unknown.joinToString { "{$it}" }),
    )
    Text(stringResource(R.string.tap_to_insert), style = MaterialTheme.typography.labelLarge)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MessageTemplates.placeholders.forEach { p ->
            SuggestionChip(onClick = {
                val gap = if (text.isEmpty() || text.last().isWhitespace()) "" else " "
                val longer = "$text$gap{$p}"
                if (longer.length <= MessageTemplates.MAX_LENGTH) text = longer
            }, label = { Text("{$p}") })
        }
    }
    Panel {
        Text(stringResource(R.string.preview), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(sample)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(if (size.unicode) R.string.sms_size_unicode else R.string.sms_size, size.characters, size.parts),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = { onSave(text.trim()) }, enabled = text.isNotBlank() && unknown.isEmpty() && text != saved) { Text(stringResource(R.string.save)) }
        TextButton(onClick = { text = MessageTemplates.defaults.getValue(type) }) { Text(stringResource(R.string.use_default)) }
    }
}

private fun sampleValues(s: Settings) = mapOf(
    "name" to "Nimal", "amount" to "${s.currency} 1,000.00", "due_date" to "8 Jan 2027", "balance" to "${s.currency} 11,000.00",
    "paid" to "${s.currency} 1,000.00", "total" to "${s.currency} 12,000.00", "missed" to "1", "business" to s.businessName.ifBlank { "My Business" },
)

// ---- Backup ---------------------------------------------------------------------------------------

@Composable
fun BackupScreen(model: MainViewModel, onBack: () -> Unit) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val ui by model.backup.collectAsStateWithLifecycle()
    val s = settings ?: return
    var password by rememberSaveable { mutableStateOf(false) }
    var unlinking by rememberSaveable { mutableStateOf(false) }
    var undoing by rememberSaveable { mutableStateOf(false) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let(model::export) }

    LaunchedEffect(s.driveLinked) { if (s.driveLinked && ui.remote == null) model.loadRemote() }

    Page(stringResource(R.string.backup), onBack) {
        if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Panel {
            Text(stringResource(R.string.google_drive), style = MaterialTheme.typography.titleMedium)
            Text(backupStatus(s), color = if (s.lastBackupFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            if (s.driveLinked) {
                Text(stringResource(R.string.drive_explain), style = MaterialTheme.typography.bodyMedium)
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = model::backUpNow, enabled = !ui.busy) { Text(stringResource(R.string.back_up_now)) }
                    TextButton(onClick = { unlinking = true }, enabled = !ui.busy) { Text(stringResource(R.string.unlink)) }
                }
                if (s.lastBackupFailed) {
                    TextButton(onClick = model::linkDrive, enabled = !ui.busy) { Text(stringResource(R.string.link_again)) }
                }
            } else {
                Text(stringResource(R.string.drive_offer), style = MaterialTheme.typography.bodyMedium)
                Button(onClick = model::linkDrive, Modifier.padding(top = 8.dp), enabled = !ui.busy) { Text(stringResource(R.string.link_drive)) }
            }
        }
        val remote = ui.remote
        if (s.driveLinked && remote != null) {
            SectionTitle(stringResource(R.string.drive_backups))
            RemoteList(remote, !ui.busy, model::openRemote)
        }
        SectionTitle(stringResource(R.string.backup_password))
        Panel {
            SwitchRow(stringResource(R.string.protect_backups), s.backupPasswordSet, { if (it) password = true else model.setBackupPassword(null) }, stringResource(R.string.protect_backups_body))
        }
        SectionTitle(stringResource(R.string.file))
        Panel {
            Text(stringResource(if (s.backupPasswordSet) R.string.file_body_locked else R.string.file_body_open), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { export.launch(model.exportFileName()) }, enabled = !ui.busy) { Text(stringResource(R.string.export_file)) }
                RestoreFileButton(model, !ui.busy)
            }
        }
        if (ui.canUndo) {
            Panel {
                Text(stringResource(R.string.undo_restore_body), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { undoing = true }, enabled = !ui.busy) { Text(stringResource(R.string.undo_restore)) }
            }
        }
    }
    RestoreDialogs(model, ui)
    if (password) NewPasswordDialog({ password = false }, model::setBackupPassword)
    if (unlinking) {
        ConfirmDialog(stringResource(R.string.unlink_title), stringResource(R.string.unlink_body), stringResource(R.string.unlink), { unlinking = false }) { model.unlinkDrive() }
    }
    if (undoing) {
        ConfirmDialog(stringResource(R.string.undo_restore), stringResource(R.string.undo_restore_confirm), stringResource(R.string.undo_restore), { undoing = false }, danger = true) { model.undoRestore() }
    }
}

@Composable
fun RemoteList(backups: List<RemoteBackup>, enabled: Boolean, onRestore: (RemoteBackup) -> Unit) {
    Panel {
        if (backups.isEmpty()) Text(stringResource(R.string.no_backup_yet), color = MaterialTheme.colorScheme.onSurfaceVariant)
        backups.forEach { backup ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(timeText(backup.createdAt), Modifier.weight(1f))
                TextButton(onClick = { onRestore(backup) }, enabled = enabled) { Text(stringResource(R.string.restore)) }
            }
        }
    }
}

@Composable
fun RestoreFileButton(model: MainViewModel, enabled: Boolean) {
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(model::openFile) }
    // Some file apps report .json as plain text or unknown, so filter by content after opening, not by type here.
    OutlinedButton(onClick = { open.launch(arrayOf("*/*")) }, enabled = enabled) { Text(stringResource(R.string.restore_file)) }
}

@Composable
fun RestoreDialogs(model: MainViewModel, ui: BackupUi) {
    if (ui.locked != null) {
        var password by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = model::cancelRestore,
            title = { Text(stringResource(R.string.enter_backup_password)) },
            text = {
                PasswordField(password, { password = it }, stringResource(R.string.backup_password), stringResource(R.string.wrong_password).takeIf { ui.wrongPassword })
            },
            confirmButton = { TextButton(onClick = { model.submitPassword(password) }, enabled = password.isNotEmpty() && !ui.busy) { Text(stringResource(R.string.next)) } },
            dismissButton = { TextButton(onClick = model::cancelRestore) { Text(stringResource(R.string.cancel)) } },
        )
    }
    val data = ui.ready ?: return
    AlertDialog(
        onDismissRequest = model::cancelRestore,
        title = { Text(stringResource(R.string.restore_title)) },
        text = {
            Column {
                Fact(stringResource(R.string.business_name), data.businessName)
                Fact(stringResource(R.string.backed_up_on), timeText(data.createdAt))
                Fact(stringResource(R.string.customers), data.customers.size.toString())
                Fact(stringResource(R.string.tab_loans), data.loans.size.toString())
                Fact(stringResource(R.string.payments), data.payments.size.toString())
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.restore_body))
            }
        },
        confirmButton = { TextButton(onClick = model::confirmRestore, enabled = !ui.busy) { Text(stringResource(R.string.restore)) } },
        dismissButton = { TextButton(onClick = model::cancelRestore) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun NewPasswordDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    // Not saveable on purpose: a password shouldn't be written into saved screen state.
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    val tooShort = first.isNotEmpty() && first.length < 8
    val different = second.isNotEmpty() && first != second
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.set_backup_password)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.password_warning))
                Spacer(Modifier.height(8.dp))
                PasswordField(first, { first = it }, stringResource(R.string.password), stringResource(R.string.password_short).takeIf { tooShort })
                PasswordField(second, { second = it }, stringResource(R.string.password_again), stringResource(R.string.password_different).takeIf { different })
            }
        },
        confirmButton = { TextButton(onClick = { onSave(first); onDismiss() }, enabled = first.length >= 8 && first == second) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, label: String, error: String?) = OutlinedTextField(
    value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true, isError = error != null,
    supportingText = error?.let { { Text(it) } }, visualTransformation = PasswordVisualTransformation(),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
    modifier = Modifier.fillMaxWidth(),
)
