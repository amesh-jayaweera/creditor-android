package com.ameshjayaweera.creditor.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ameshjayaweera.creditor.R
import com.ameshjayaweera.creditor.data.Settings
import com.ameshjayaweera.creditor.domain.MessageType
import com.ameshjayaweera.creditor.work.Notifications

private const val WELCOME = 0
private const val BUSINESS = 1
private const val LOCK = 2
private const val MESSAGE = 3
private const val BACKUP = 4

@Composable
fun OnboardingScreen(model: MainViewModel, s: Settings, modifier: Modifier = Modifier) {
    val ui by model.backup.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(WELCOME) }
    var name by rememberSaveable { mutableStateOf(s.businessName) }
    var currency by rememberSaveable { mutableStateOf(s.currency) }
    var draft by rememberSaveable { mutableStateOf<String?>(null) }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { step = BACKUP }
    BackHandler(enabled = step > WELCOME) { step-- }

    // A restore replaces the business name, so the fields here must follow it or "Next" would write the old one back.
    LaunchedEffect(s.businessName, s.currency) {
        if (s.businessName.isNotBlank()) { name = s.businessName; currency = s.currency }
    }

    Box(modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxSize().padding(24.dp)) {
            LinearProgressIndicator(progress = { (step + 1) / 5f }, modifier = Modifier.fillMaxWidth())
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (step) {
                    WELCOME -> {
                        Heading(R.drawable.ic_payments, stringResource(R.string.welcome_title), stringResource(R.string.welcome_body))
                        Point(R.drawable.ic_calendar, stringResource(R.string.welcome_point_1))
                        Point(R.drawable.ic_sms, stringResource(R.string.welcome_point_2))
                        Point(R.drawable.ic_lock, stringResource(R.string.welcome_point_3))
                    }
                    BUSINESS -> {
                        Heading(R.drawable.ic_store, stringResource(R.string.your_business), stringResource(R.string.business_body))
                        BusinessFields(name, { name = it }, currency, { currency = it })
                    }
                    LOCK -> {
                        Heading(R.drawable.ic_fingerprint, stringResource(R.string.lock_title), stringResource(R.string.lock_body))
                        Panel { LockSettings(model, s) }
                    }
                    MESSAGE -> {
                        Heading(R.drawable.ic_sms, stringResource(R.string.onboarding_message_title), stringResource(R.string.onboarding_message_body))
                        TemplateEditor(MessageType.UPCOMING, s, onDraft = { draft = it }) { model.setTemplate(MessageType.UPCOMING, it) }
                    }
                    BACKUP -> {
                        Heading(R.drawable.ic_cloud, stringResource(R.string.onboarding_backup_title), stringResource(R.string.drive_offer))
                        if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (s.driveLinked) {
                            Text(stringResource(R.string.drive_linked), color = MaterialTheme.colorScheme.secondary)
                            ui.remote?.takeIf { it.isNotEmpty() }?.let {
                                SectionTitle(stringResource(R.string.found_backups))
                                RemoteList(it, !ui.busy, model::openRemote)
                            }
                        } else {
                            Button(onClick = model::linkDrive, enabled = !ui.busy) { Text(stringResource(R.string.link_drive)) }
                        }
                        RestoreFileButton(model, !ui.busy)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (step > WELCOME) TextButton(onClick = { step-- }) { Text(stringResource(R.string.back)) }
                Button(
                    onClick = {
                        when (step) {
                            BUSINESS -> { model.setBusiness(name, currency); step++ }
                            MESSAGE -> {
                                draft?.let { model.setTemplate(MessageType.UPCOMING, it) }
                                if (Build.VERSION.SDK_INT >= 33 && !Notifications.allowed(context)) {
                                    askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else step++
                            }
                            BACKUP -> model.finishOnboarding()
                            else -> step++
                        }
                    },
                    enabled = when (step) {
                        BUSINESS -> name.isNotBlank() && currency.isNotBlank()
                        MESSAGE -> draft != null
                        BACKUP -> !ui.busy
                        else -> true
                    },
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Text(stringResource(when (step) {
                        WELCOME -> R.string.get_started
                        BACKUP -> R.string.finish
                        else -> R.string.next
                    }))
                }
            }
        }
    }
    RestoreDialogs(model, ui)
}

@Composable
private fun Heading(icon: Int, title: String, body: String) {
    Icon(painterResource(icon), null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
    Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Point(icon: Int, text: String) = Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(painterResource(icon), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
    Text(text)
}
