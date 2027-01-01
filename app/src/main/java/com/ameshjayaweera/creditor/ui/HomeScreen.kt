package com.ameshjayaweera.creditor.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ameshjayaweera.creditor.R
import com.ameshjayaweera.creditor.data.Settings
import com.ameshjayaweera.creditor.domain.LoanOverview
import com.ameshjayaweera.creditor.domain.LoanStatus
import com.ameshjayaweera.creditor.domain.Money
import com.ameshjayaweera.creditor.domain.Portfolio

private const val BACKUP_WARNING_MS = 3 * 24 * 60 * 60 * 1000L

fun Settings.backupNeedsAttention(now: Long = System.currentTimeMillis()): Boolean =
    driveLinked && (lastBackupFailed || (lastBackupAt > 0 && now - lastBackupAt > BACKUP_WARNING_MS))

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(model: MainViewModel, openLoan: (Long) -> Unit, addLoan: () -> Unit, openReminders: () -> Unit, openBackup: () -> Unit) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val loans by model.loans.collectAsStateWithLifecycle()
    val reminders by model.reminders.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    val s = settings ?: return
    val list = loans

    Screen(
        title = s.businessName.ifBlank { stringResource(R.string.app_name) },
        floating = {
            if (!list.isNullOrEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = addLoan,
                    icon = { AppIcon(R.drawable.ic_add, null) },
                    text = { Text(stringResource(R.string.add_loan)) },
                )
            }
        },
    ) { padding ->
        if (list == null) return@Screen Loading()
        val portfolio = remember(list, today) { Portfolio.of(list, today) }
        val late = remember(list) {
            list.filter { it.state.status == LoanStatus.OVERDUE || it.state.status == LoanStatus.PERIOD_OVER }.sortedBy { it.state.next?.dueDate }
        }
        val due = remember(list) { list.filter { it.state.status == LoanStatus.DUE_TODAY } }
        val pending = reminders?.pending?.size ?: 0

        LazyColumn(
            Modifier.widthIn(max = ContentWidth).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp, padding.calculateTopPadding() + 8.dp, 16.dp, padding.calculateBottomPadding() + 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // No keys on the top items: with keys, the list stays anchored to the balance card and a warning
            // that turns up a moment later is added above it, out of sight.
            if (s.backupNeedsAttention()) {
                item {
                    Panel { LinkRow(R.drawable.ic_warning, stringResource(R.string.backup_warning_title), stringResource(R.string.backup_warning_body), openBackup) }
                }
            }
            if (list.isEmpty()) {
                item {
                    EmptyState(R.drawable.ic_loans, stringResource(R.string.home_empty_title), stringResource(R.string.home_empty_body)) {
                        Button(onClick = addLoan) { Text(stringResource(R.string.add_first_loan)) }
                    }
                }
                return@LazyColumn
            }
            item {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.outstanding), style = MaterialTheme.typography.labelLarge)
                        Text(Money.format(portfolio.outstandingCents, s.currency), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            pluralStringResource(R.plurals.active_loans, portfolio.activeLoans, portfolio.activeLoans),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            item("stats") {
                // Wraps onto more lines with large text or a narrow window.
                FlowRow(maxItemsInEachRow = 2, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val tile = Modifier.weight(1f).widthIn(min = 150.dp).fillMaxRowHeight()
                    Stat(stringResource(R.string.stat_overdue), Money.format(portfolio.overdueCents, s.currency), tile, alert = portfolio.overdueCents > 0)
                    Stat(stringResource(R.string.stat_collected_month), Money.format(portfolio.collectedThisMonthCents, s.currency), tile)
                    Stat(stringResource(R.string.stat_lent), Money.format(portfolio.lentCents, s.currency), tile)
                    Stat(stringResource(R.string.stat_interest), Money.format(portfolio.interestEarnedCents, s.currency), tile)
                }
            }
            if (pending > 0) {
                item("reminders") {
                    Panel {
                        LinkRow(R.drawable.ic_sms, pluralStringResource(R.plurals.reminders_to_send, pending, pending), stringResource(R.string.reminders_card_body), openReminders)
                    }
                }
            }
            if (due.isNotEmpty()) {
                item("due-title") { SectionTitle(stringResource(R.string.status_due_today)) }
                items(due, key = { "due-${it.loan.id}" }) { LoanCard(it, s.currency, onClick = { openLoan(it.loan.id) }) }
            }
            if (late.isNotEmpty()) {
                item("late-title") { SectionTitle(stringResource(R.string.status_overdue)) }
                items(late, key = { "late-${it.loan.id}" }) { LoanCard(it, s.currency, onClick = { openLoan(it.loan.id) }) }
            }
            if (due.isEmpty() && late.isEmpty()) {
                item("clear") { EmptyState(R.drawable.ic_check, stringResource(R.string.all_clear_title), stringResource(R.string.all_clear_body)) }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier, alert: Boolean = false) {
    Surface(modifier, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                color = if (alert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun LoanCard(overview: LoanOverview, currency: String, onClick: () -> Unit, selected: Boolean = false) {
    val state = overview.state
    Surface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            Modifier.heightIn(min = 72.dp).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Avatar(overview.customer.name)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(overview.customer.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val next = state.next
                Text(
                    if (next == null) stringResource(R.string.paid_in_full, Money.format(state.paidCents, currency))
                    else stringResource(
                        R.string.card_due,
                        Money.format(if (state.payableNowCents > 0) state.payableNowCents else next.remainingCents, currency),
                        next.dueDate.pretty(),
                    ),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StatusChip(state.status)
            }
        }
    }
}
