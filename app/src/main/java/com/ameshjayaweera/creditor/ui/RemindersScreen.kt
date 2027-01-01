package com.ameshjayaweera.creditor.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ameshjayaweera.creditor.R
import com.ameshjayaweera.creditor.work.Notifications

@Composable
fun RemindersScreen(model: MainViewModel) {
    val reminders by model.reminders.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var notifications by remember { mutableStateOf(Notifications.allowed(context)) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifications = it }
    val state = reminders

    Screen(stringResource(R.string.tab_reminders)) { padding ->
        if (state == null) return@Screen Loading()
        LazyColumn(
            Modifier.widthIn(max = ContentWidth).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp, padding.calculateTopPadding() + 8.dp, 16.dp, padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!notifications && Build.VERSION.SDK_INT >= 33) {
                item("permission") {
                    Panel {
                        Text(stringResource(R.string.notifications_off_title), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.notifications_off_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = { ask.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text(stringResource(R.string.turn_on)) }
                    }
                }
            }
            if (state.pending.isEmpty()) {
                item("empty") { EmptyState(R.drawable.ic_check, stringResource(R.string.reminders_empty_title), stringResource(R.string.reminders_empty_body)) }
            }
            items(state.pending, key = { "${it.overview.loan.id}-${it.type}" }) { reminder ->
                val sms = model.reminderSms(reminder) ?: return@items
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Avatar(reminder.overview.customer.name)
                        Column(Modifier.weight(1f)) {
                            Text(reminder.overview.customer.name, style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(reminder.type.label), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(sms.text, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        TextButton(onClick = { model.markSent(reminder) }) { Text(stringResource(R.string.skip)) }
                        Button(onClick = { if (context.openSms(sms)) model.markSent(reminder) }) {
                            AppIcon(R.drawable.ic_sms, null, Modifier.size(18.dp)); Text("  " + stringResource(R.string.open_sms))
                        }
                    }
                }
            }
            if (state.sentToday.isNotEmpty()) {
                item("done-title") { SectionTitle(stringResource(R.string.done_today)) }
                items(state.sentToday, key = { "sent-${it.logId}" }) { sent ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(sent.customerName)
                            Text(stringResource(sent.type.label), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        // The SMS app doesn't tell us if the message was really sent, so this has to be reversible.
                        TextButton(onClick = { model.markNotSent(sent.logId) }) { Text(stringResource(R.string.not_sent)) }
                    }
                }
            }
        }
    }
}
