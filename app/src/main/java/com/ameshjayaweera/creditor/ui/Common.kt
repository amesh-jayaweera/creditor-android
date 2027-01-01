package com.ameshjayaweera.creditor.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ameshjayaweera.creditor.R
import com.ameshjayaweera.creditor.domain.InstallmentPeriod
import com.ameshjayaweera.creditor.domain.Loan
import com.ameshjayaweera.creditor.domain.LoanStatus
import com.ameshjayaweera.creditor.domain.MessageType
import com.ameshjayaweera.creditor.domain.Money
import com.ameshjayaweera.creditor.domain.RateBasis
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Content never stretches wider than this, so long lines stay readable on tablets. */
val ContentWidth = 640.dp

/** A screen with a title bar and a centred, width-limited body. */
@Composable
fun Screen(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floating: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, Modifier.semantics { heading() }) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) { AppIcon(R.drawable.ic_back, stringResource(R.string.back)) }
                    }
                },
                actions = actions,
            )
        },
        floatingActionButton = floating,
    ) { padding ->
        // Side insets (navigation buttons in landscape, camera cut-outs) are handled here for every screen;
        // top and bottom go to the screen, so its list can scroll behind the bars.
        val direction = LocalLayoutDirection.current
        Box(
            Modifier.fillMaxSize().padding(start = padding.calculateStartPadding(direction), end = padding.calculateEndPadding(direction)),
            contentAlignment = Alignment.TopCenter,
        ) {
            content(PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()))
        }
    }
}

@Composable
fun AppIcon(@DrawableRes id: Int, description: String?, modifier: Modifier = Modifier) =
    Icon(painterResource(id), description, modifier.size(24.dp))

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) = Text(
    text,
    modifier.padding(top = 8.dp, bottom = 4.dp).semantics { heading() },
    style = MaterialTheme.typography.titleMedium,
    fontWeight = FontWeight.SemiBold,
)

@Composable
fun StatusChip(status: LoanStatus, modifier: Modifier = Modifier) {
    val tone = LocalStatusColors.current.of(status)
    Text(
        stringResource(status.label),
        modifier.background(tone.container, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
        color = tone.content,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
    )
}

@Composable
fun Avatar(name: String, size: Dp = 44.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        val initial = name.trim().let { if (it.isEmpty()) "?" else String(Character.toChars(it.codePointAt(0))) }
        Text(initial.uppercase(), color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.titleMedium)
    }
}

/** Label on the left, value on the right; the value wraps rather than getting cut off with large text. */
@Composable
fun Fact(label: String, value: String, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Text(
            value, Modifier.weight(1.2f), textAlign = TextAlign.End,
            style = MaterialTheme.typography.bodyMedium, fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

@Composable
fun EmptyState(@DrawableRes icon: Int, title: String, body: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(painterResource(icon), null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            body, Modifier.widthIn(max = 360.dp), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        action()
    }
}

@Composable
fun Loading() = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }

@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    help: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    capitalize: KeyboardCapitalization = KeyboardCapitalization.None,
    ime: ImeAction = ImeAction.Next,
    singleLine: Boolean = true,
    prefix: String? = null,
    suffix: String? = null,
) = OutlinedTextField(
    value = value,
    onValueChange = onChange,
    modifier = modifier.fillMaxWidth(),
    label = { Text(label) },
    isError = error != null,
    supportingText = (error ?: help)?.let { { Text(it) } },
    prefix = prefix?.let { { Text("$it ") } },
    suffix = suffix?.let { { Text(it) } },
    singleLine = singleLine,
    keyboardOptions = KeyboardOptions(capitalization = capitalize, keyboardType = keyboard, imeAction = ime),
)

/** The whole row is the switch, which gives a big touch target and one clear label for screen readers. */
@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, body: String? = null) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Switch) { onChange(!checked) }
            .heightIn(min = 56.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (body != null) Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun LinkRow(@DrawableRes icon: Int, title: String, body: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(painterResource(icon), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (body != null) Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(painterResource(R.drawable.ic_next), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ConfirmDialog(title: String, body: String, confirm: String, onDismiss: () -> Unit, danger: Boolean = false, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(body) },
    confirmButton = {
        TextButton(onClick = { onDismiss(); onConfirm() }) {
            Text(confirm, color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
        }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
)

/** The Material picker works in UTC midnights, so convert with UTC on both sides or the date shifts by a day. */
@Composable
fun DateDialog(initial: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onDismiss()
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) { DatePicker(state) }
}

fun LocalDate.pretty(): String = format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

@get:StringRes
val LoanStatus.label: Int
    get() = when (this) {
        LoanStatus.ON_TRACK -> R.string.status_on_track
        LoanStatus.DUE_TODAY -> R.string.status_due_today
        LoanStatus.OVERDUE -> R.string.status_overdue
        LoanStatus.PERIOD_OVER -> R.string.status_period_over
        LoanStatus.COMPLETED -> R.string.status_completed
    }

@get:StringRes
val InstallmentPeriod.label: Int
    get() = when (this) {
        InstallmentPeriod.DAILY -> R.string.period_daily
        InstallmentPeriod.WEEKLY -> R.string.period_weekly
        InstallmentPeriod.MONTHLY -> R.string.period_monthly
    }

@get:StringRes
val RateBasis.label: Int
    get() = when (this) {
        RateBasis.WHOLE_LOAN -> R.string.basis_whole
        RateBasis.YEAR -> R.string.basis_year
        RateBasis.MONTH -> R.string.basis_month
        RateBasis.WEEK -> R.string.basis_week
        RateBasis.DAY -> R.string.basis_day
    }

/** "20% of the whole loan" or "5% per month". */
@Composable
fun rateText(loan: Loan): String = stringResource(
    when (loan.rateBasis) {
        RateBasis.WHOLE_LOAN -> R.string.rate_whole
        RateBasis.YEAR -> R.string.rate_year
        RateBasis.MONTH -> R.string.rate_month
        RateBasis.WEEK -> R.string.rate_week
        RateBasis.DAY -> R.string.rate_day
    },
    Money.formatRate(loan.rateBps),
)

@get:StringRes
val MessageType.label: Int
    get() = when (this) {
        MessageType.UPCOMING -> R.string.message_upcoming
        MessageType.DUE_TODAY -> R.string.message_due_today
        MessageType.OVERDUE -> R.string.message_overdue
        MessageType.PAYMENT_RECEIVED -> R.string.message_payment
        MessageType.NEW_LOAN -> R.string.message_new_loan
    }

/** Opens the phone's SMS app with everything filled in. The user presses send, so no SMS permission is needed. */
fun Context.openSms(sms: Sms): Boolean =
    open(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", sms.phone, null)).putExtra("sms_body", sms.text), R.string.no_sms_app)

fun Context.dial(phone: String): Boolean =
    open(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null)), R.string.no_phone_app)

private fun Context.open(intent: Intent, @StringRes missing: Int): Boolean = try {
    startActivity(intent)
    true
} catch (e: ActivityNotFoundException) {
    Toast.makeText(this, missing, Toast.LENGTH_LONG).show()
    false
}
