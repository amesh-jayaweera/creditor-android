package com.ameshjayaweera.creditor.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ameshjayaweera.creditor.R
import com.ameshjayaweera.creditor.domain.Customer
import com.ameshjayaweera.creditor.domain.Installment
import com.ameshjayaweera.creditor.domain.Interest
import com.ameshjayaweera.creditor.domain.LoanCalculator
import com.ameshjayaweera.creditor.domain.LoanOverview
import com.ameshjayaweera.creditor.domain.LoanStatus
import com.ameshjayaweera.creditor.domain.Money
import com.ameshjayaweera.creditor.domain.PhoneNumbers
import com.ameshjayaweera.creditor.domain.SettlementOption
import com.ameshjayaweera.creditor.domain.SettlementQuote
import kotlinx.coroutines.delay
import java.time.LocalDate

private const val SCHEDULE_PREVIEW = 4

@Composable
fun LoanDetailScreen(model: MainViewModel, loanId: Long, onBack: () -> Unit, showBack: Boolean = true) {
    val loans by model.loans.collectAsStateWithLifecycle()
    val settings by model.settings.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val currency = settings?.currency.orEmpty()
    val overview = loans?.firstOrNull { it.loan.id == loanId }

    var paying by rememberSaveable(loanId) { mutableStateOf(false) }
    var settling by rememberSaveable(loanId) { mutableStateOf(false) }
    var reopening by rememberSaveable(loanId) { mutableStateOf(false) }
    var editing by rememberSaveable(loanId) { mutableStateOf(false) }
    var deleting by rememberSaveable(loanId) { mutableStateOf(false) }
    var undoing by rememberSaveable(loanId) { mutableStateOf(0L) }
    var fullSchedule by rememberSaveable(loanId) { mutableStateOf(false) }

    Screen(
        title = overview?.customer?.name ?: stringResource(R.string.loan),
        onBack = if (showBack) onBack else null,
        actions = {
            if (overview != null) {
                IconButton(onClick = { editing = true }) { AppIcon(R.drawable.ic_edit, stringResource(R.string.edit_customer)) }
                IconButton(onClick = { deleting = true }) { AppIcon(R.drawable.ic_delete, stringResource(R.string.delete_loan)) }
            }
        },
    ) { padding ->
        // A loan that was only just saved can take a moment to reach this list.
        val settled by produceState(false, loanId) { delay(800); value = true }
        if (loans == null || (overview == null && !settled)) return@Screen Loading()
        if (overview == null) {
            return@Screen EmptyState(
                R.drawable.ic_loans, stringResource(R.string.loan_missing), stringResource(R.string.loan_missing_body),
                Modifier.padding(padding),
            )
        }
        val state = overview.state
        val settlement = overview.loan.settlement
        LazyColumn(
            Modifier.widthIn(max = ContentWidth).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp, padding.calculateTopPadding() + 8.dp, 16.dp, padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item("balance") {
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.balance), Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        StatusChip(state.status)
                    }
                    Text(Money.format(state.balanceCents, currency), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.paid_of, Money.format(state.paidCents, currency), Money.format(state.totalCents, currency)),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    state.next?.let { next ->
                        Spacer(Modifier.height(12.dp))
                        if (state.missedCount > 0) {
                            Text(
                                stringResource(R.string.late_summary, Money.format(state.overdueCents, currency), next.dueDate.pretty()),
                                color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Medium,
                            )
                        } else {
                            Text(stringResource(R.string.next_summary, Money.format(next.remainingCents, currency), next.dueDate.pretty()))
                        }
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { paying = true }, Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.record_payment)) }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { settling = true }, Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.settle_now)) }
                    }
                    settlement?.let {
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.settled_on, it.on.pretty()), fontWeight = FontWeight.Medium)
                        val discount = Interest.full(overview.loan) - it.interestCents
                        if (discount > 0) {
                            Text(
                                stringResource(R.string.discount_given, Money.format(discount, currency)),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { reopening = true }) { Text(stringResource(R.string.undo_settlement)) }
                    }
                }
            }
            item("contact") {
                Panel {
                    Fact(stringResource(R.string.phone), overview.customer.phone)
                    if (overview.customer.address.isNotBlank()) Fact(stringResource(R.string.address), overview.customer.address)
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = { context.dial(overview.customer.phone) }, Modifier.weight(1f)) {
                            AppIcon(R.drawable.ic_call, null, Modifier.size(18.dp)); Text("  " + stringResource(R.string.call))
                        }
                        OutlinedButton(onClick = { context.openSms(Sms(overview.customer.phone, "")) }, Modifier.weight(1f)) {
                            AppIcon(R.drawable.ic_sms, null, Modifier.size(18.dp)); Text("  " + stringResource(R.string.message))
                        }
                    }
                    if (state.status != LoanStatus.COMPLETED) {
                        SwitchRow(
                            stringResource(R.string.sms_reminders), overview.loan.remindersEnabled,
                            { model.setReminders(loanId, it) }, stringResource(R.string.sms_reminders_body),
                        )
                    }
                }
            }
            item("terms") {
                Panel {
                    Fact(stringResource(R.string.amount_lent), Money.format(overview.loan.principalCents, currency))
                    Fact(stringResource(R.string.interest), rateText(overview.loan))
                    Fact(
                        stringResource(if (settlement == null) R.string.interest_amount else R.string.interest_agreed),
                        Money.format(state.totalCents - overview.loan.principalCents, currency),
                    )
                    Fact(stringResource(R.string.total_to_pay), Money.format(state.totalCents, currency), strong = true)
                    Fact(stringResource(R.string.given_on), overview.loan.givenDate.pretty())
                    Fact(
                        stringResource(R.string.installments),
                        // After an early settlement the original installments no longer apply.
                        if (settlement != null) stringResource(R.string.times_amount, overview.loan.installments, stringResource(overview.loan.period.label))
                        else stringResource(R.string.installments_value, state.paidInstallments, overview.loan.installments, stringResource(overview.loan.period.label)),
                    )
                }
            }
            item("payments-title") { SectionTitle(stringResource(R.string.payments)) }
            if (overview.payments.isEmpty()) {
                item("no-payments") { Text(stringResource(R.string.no_payments), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(overview.payments, key = { "payment-${it.id}" }) { payment ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppIcon(R.drawable.ic_check, null)
                    Column(Modifier.weight(1f)) {
                        Text(Money.format(payment.amountCents, currency), fontWeight = FontWeight.Medium)
                        Text(payment.paidOn.pretty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { undoing = payment.id }) { AppIcon(R.drawable.ic_undo, stringResource(R.string.undo_payment)) }
                }
            }
            if (settlement != null) return@LazyColumn
            item("schedule-title") { SectionTitle(stringResource(R.string.schedule)) }
            val unpaid = state.schedule.filter { !it.isPaid }
            val visible = if (fullSchedule) state.schedule else unpaid.take(SCHEDULE_PREVIEW)
            items(visible, key = { "installment-${it.number}" }) { InstallmentRow(it, currency, today) }
            if (state.schedule.size > visible.size || fullSchedule) {
                item("schedule-toggle") {
                    TextButton(onClick = { fullSchedule = !fullSchedule }) {
                        Text(stringResource(if (fullSchedule) R.string.show_less else R.string.show_all, state.schedule.size))
                    }
                }
            }
        }
    }

    if (overview == null) return
    if (paying) PaymentSheet(overview, currency, today, { paying = false }) { cents, date -> model.recordPayment(overview, cents, date) }
    if (settling) SettleSheet(overview, currency, today, { settling = false }) { quote, date -> model.settle(overview, quote, date) }
    if (reopening) {
        ConfirmDialog(
            stringResource(R.string.undo_settlement), stringResource(R.string.undo_settlement_body),
            stringResource(R.string.undo_settlement), { reopening = false }, danger = true,
        ) { model.reopen(loanId) }
    }
    if (editing) EditCustomerDialog(overview.customer, { editing = false }, model::updateCustomer)
    if (deleting) {
        ConfirmDialog(
            stringResource(R.string.delete_loan_title), stringResource(R.string.delete_loan_body, overview.customer.name),
            stringResource(R.string.delete), { deleting = false }, danger = true,
        ) { onBack(); model.deleteLoan(loanId) }
    }
    overview.payments.firstOrNull { it.id == undoing }?.let { payment ->
        ConfirmDialog(
            stringResource(R.string.undo_payment_title),
            stringResource(
                if (overview.loan.settlement == null) R.string.undo_payment_body else R.string.undo_payment_settled_body,
                Money.format(payment.amountCents, currency), payment.paidOn.pretty(),
            ),
            stringResource(R.string.undo_payment), { undoing = 0L }, danger = true,
        ) { model.deletePayment(payment.id) }
    }
}

@Composable
private fun InstallmentRow(item: Installment, currency: String, today: LocalDate) {
    val late = !item.isPaid && item.dueDate.isBefore(today)
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("${item.number}.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(item.dueDate.pretty(), Modifier.weight(1f), color = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        Column(horizontalAlignment = Alignment.End) {
            Text(Money.format(item.amountCents, currency))
            val note = when {
                item.isPaid -> stringResource(R.string.paid)
                item.paidCents > 0 -> stringResource(R.string.remaining, Money.format(item.remainingCents, currency))
                late -> stringResource(R.string.status_overdue)
                else -> null
            }
            if (note != null) {
                Text(note, style = MaterialTheme.typography.bodySmall, color = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentSheet(overview: LoanOverview, currency: String, today: LocalDate, onDismiss: () -> Unit, onSave: (Long, LocalDate) -> Unit) {
    val state = overview.state
    var amount by rememberSaveable { mutableStateOf(Money.toInput(LoanCalculator.suggestedPayment(state))) }
    var epochDay by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val date = LocalDate.ofEpochDay(epochDay)
    val cents = Money.parseCents(amount)
    val error = when {
        amount.isBlank() -> null
        cents == null || cents == 0L -> stringResource(R.string.error_amount)
        cents > state.balanceCents -> stringResource(R.string.error_more_than_balance, Money.format(state.balanceCents, currency))
        else -> null
    }
    // The next result, worked out live, so a slip shows before it is saved.
    val valid = cents != null && cents > 0 && cents <= state.balanceCents
    // If the loan is paid off elsewhere (or removed), there is nothing left to record.
    LaunchedEffect(state.balanceCents) { if (state.balanceCents <= 0) onDismiss() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.record_payment), style = MaterialTheme.typography.titleLarge)
            Field(amount, { amount = it }, stringResource(R.string.amount), error = error, keyboard = KeyboardType.Decimal, ime = ImeAction.Done, prefix = currency)
            OutlinedButton(onClick = { picking = true }, Modifier.fillMaxWidth()) {
                AppIcon(R.drawable.ic_calendar, null, Modifier.size(18.dp)); Text("  " + stringResource(R.string.paid_on, date.pretty()))
            }
            HorizontalDivider()
            Fact(stringResource(R.string.balance_after), if (valid) Money.format(state.balanceCents - cents, currency) else "–", strong = true)
            Button(
                onClick = { if (cents != null) { onSave(cents, date); onDismiss() } },
                Modifier.fillMaxWidth().height(52.dp), enabled = valid,
            ) { Text(stringResource(R.string.save_payment)) }
        }
    }
    if (picking) DateDialog(date, { picking = false }) { epochDay = it.toEpochDay() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettleSheet(overview: LoanOverview, currency: String, today: LocalDate, onDismiss: () -> Unit, onSettle: (SettlementQuote, LocalDate) -> Unit) {
    val loan = overview.loan
    val paid = overview.state.paidCents
    var option by rememberSaveable { mutableStateOf(SettlementOption.FULL) }
    var percent by rememberSaveable { mutableStateOf("50") }
    var epochDay by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val date = LocalDate.ofEpochDay(epochDay)
    val percentBps = Money.parseRateBps(percent)?.takeIf { it <= 10_000 }
    val quote = if (option == SettlementOption.PERCENT && percentBps == null) null else Interest.quote(loan, paid, option, date, percentBps ?: 0)
    // Already closed elsewhere: nothing left to settle.
    LaunchedEffect(overview.state.balanceCents) { if (overview.state.balanceCents <= 0) onDismiss() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.settle_now), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.settle_question), color = MaterialTheme.colorScheme.onSurfaceVariant)
            SettlementOption.entries.forEach { item ->
                val interest = when (item) {
                    SettlementOption.FULL -> Interest.full(loan)
                    SettlementOption.TO_DATE -> Interest.toDate(loan, date)
                    SettlementOption.PERCENT -> null
                }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).selectable(selected = item == option, role = Role.RadioButton) { option = item },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RadioButton(selected = item == option, onClick = null)
                    Text(stringResource(item.label), Modifier.weight(1f))
                    if (interest != null) Text(Money.format(interest, currency), fontWeight = FontWeight.Medium)
                }
            }
            if (option == SettlementOption.PERCENT) {
                Field(
                    percent, { percent = it }, stringResource(R.string.percent_of_interest), keyboard = KeyboardType.Decimal, ime = ImeAction.Done, suffix = "%",
                    error = stringResource(R.string.error_percent).takeIf { percentBps == null },
                )
            }
            OutlinedButton(onClick = { picking = true }, Modifier.fillMaxWidth()) {
                AppIcon(R.drawable.ic_calendar, null, Modifier.size(18.dp)); Text("  " + stringResource(R.string.settle_date, date.pretty()))
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Fact(stringResource(R.string.amount_lent), Money.format(loan.principalCents, currency))
            Fact(stringResource(R.string.interest), quote?.let { Money.format(it.interestCents, currency) } ?: "–")
            Fact(stringResource(R.string.already_paid), "- " + Money.format(paid, currency))
            Fact(stringResource(R.string.collect_now), quote?.let { Money.format(it.dueNowCents, currency) } ?: "–", strong = true)
            if (quote != null && quote.discountCents > 0) Fact(stringResource(R.string.discount), Money.format(quote.discountCents, currency))
            if (quote != null && quote.overpaidCents > 0) {
                Text(
                    stringResource(R.string.overpaid_note, Money.format(quote.overpaidCents, currency)),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = { if (quote != null) { onSettle(quote, date); onDismiss() } },
                Modifier.fillMaxWidth().height(52.dp), enabled = quote != null,
            ) { Text(stringResource(R.string.close_loan)) }
        }
    }
    if (picking) DateDialog(date, { picking = false }) { epochDay = it.toEpochDay() }
}

@get:StringRes
private val SettlementOption.label: Int
    get() = when (this) {
        SettlementOption.FULL -> R.string.settle_full
        SettlementOption.TO_DATE -> R.string.settle_to_date
        SettlementOption.PERCENT -> R.string.settle_percent
    }

@Composable
private fun EditCustomerDialog(customer: Customer, onDismiss: () -> Unit, onSave: (Customer) -> Unit) {
    var name by rememberSaveable { mutableStateOf(customer.name) }
    var phone by rememberSaveable { mutableStateOf(customer.phone) }
    var address by rememberSaveable { mutableStateOf(customer.address) }
    val valid = name.isNotBlank() && PhoneNumbers.isValid(phone)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_customer)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                CustomerFields(name, { name = it }, phone, { phone = it }, address, { address = it }, showErrors = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(customer.copy(name = name, phone = phone, address = address)); onDismiss() }, enabled = valid) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun CustomerFields(
    name: String, onName: (String) -> Unit,
    phone: String, onPhone: (String) -> Unit,
    address: String, onAddress: (String) -> Unit,
    showErrors: Boolean,
    belowName: @Composable () -> Unit = {},
) {
    Field(
        name, { if (it.length <= 60) onName(it) }, stringResource(R.string.name), capitalize = KeyboardCapitalization.Words,
        error = stringResource(R.string.error_name).takeIf { showErrors && name.isBlank() },
    )
    belowName()
    Field(
        phone, { if (it.length <= 20) onPhone(it) }, stringResource(R.string.phone), keyboard = KeyboardType.Phone,
        error = stringResource(R.string.error_phone).takeIf { showErrors && !PhoneNumbers.isValid(phone) },
    )
    Field(
        address, { if (it.length <= 120) onAddress(it) }, stringResource(R.string.address_optional),
        capitalize = KeyboardCapitalization.Words, ime = ImeAction.Done,
    )
}
