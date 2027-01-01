package com.ameshjayaweera.creditor.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ameshjayaweera.creditor.R
import com.ameshjayaweera.creditor.domain.Customer
import com.ameshjayaweera.creditor.domain.InstallmentPeriod
import com.ameshjayaweera.creditor.domain.Interest
import com.ameshjayaweera.creditor.domain.Loan
import com.ameshjayaweera.creditor.domain.LoanCalculator
import com.ameshjayaweera.creditor.domain.Money
import com.ameshjayaweera.creditor.domain.PhoneNumbers
import com.ameshjayaweera.creditor.domain.RateBasis
import java.time.LocalDate

private const val STEPS = 3

@Composable
fun AddLoanScreen(model: MainViewModel, onBack: () -> Unit, onSaved: (Long) -> Unit) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val customers by model.customers.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    val currency = settings?.currency.orEmpty()

    var step by rememberSaveable { mutableIntStateOf(0) }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var saving by rememberSaveable { mutableStateOf(false) }
    var customerId by rememberSaveable { mutableStateOf(0L) }
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var rate by rememberSaveable { mutableStateOf("") }
    var count by rememberSaveable { mutableStateOf("") }
    var period by rememberSaveable { mutableStateOf(InstallmentPeriod.WEEKLY) }
    var perPeriod by rememberSaveable { mutableStateOf(false) }
    // Null follows the installments, so "weekly" means "% per week" until the lender picks something else.
    var chosenBasis by rememberSaveable { mutableStateOf<RateBasis?>(null) }
    var givenDay by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    var reminders by rememberSaveable { mutableStateOf(true) }
    var picking by rememberSaveable { mutableStateOf(false) }

    val principal = Money.parseCents(amount)?.takeIf { it > 0 }
    val rateBps = Money.parseRateBps(rate)
    val basis = when {
        !perPeriod -> RateBasis.WHOLE_LOAN
        else -> chosenBasis ?: when (period) {
            InstallmentPeriod.DAILY -> RateBasis.DAY
            InstallmentPeriod.WEEKLY -> RateBasis.WEEK
            InstallmentPeriod.MONTHLY -> RateBasis.MONTH
        }
    }
    val installments = count.toIntOrNull()?.takeIf { it in 1..LoanCalculator.MAX_INSTALLMENTS }
    val customer = Customer(customerId, name, phone, address)
    val loan = if (principal != null && rateBps != null && installments != null) {
        Loan(0, customerId, principal, rateBps, installments, period, LocalDate.ofEpochDay(givenDay), reminders, basis)
    } else null
    val stepValid = when (step) {
        0 -> name.isNotBlank() && PhoneNumbers.isValid(phone)
        1 -> loan != null
        else -> loan != null
    }
    val back = { if (step > 0) { step--; showErrors = false } else onBack() }
    BackHandler(enabled = step > 0) { back() }

    Screen(stringResource(R.string.add_loan), onBack = back) { padding ->
        Column(Modifier.widthIn(max = ContentWidth).padding(padding).imePadding()) {
            LinearProgressIndicator(progress = { (step + 1f) / STEPS }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (step) {
                    0 -> {
                        SectionTitle(stringResource(R.string.step_customer))
                        val matches = remember(customers, name) {
                            if (name.isBlank()) emptyList()
                            else customers.filter { it.name.contains(name.trim(), ignoreCase = true) && it.id != customerId }.take(3)
                        }
                        CustomerFields(name, {
                            name = it
                            // Typing over a picked customer means someone new, not renaming the old one.
                            customerId = 0L
                        }, phone, { phone = it }, address, { address = it }, showErrors) {
                            if (customerId == 0L) {
                                matches.forEach { match ->
                                    SuggestionChip(
                                        onClick = { customerId = match.id; name = match.name; phone = match.phone; address = match.address },
                                        label = { Text(stringResource(R.string.use_existing, match.name, match.phone)) },
                                        icon = { AppIcon(R.drawable.ic_person, null, Modifier.size(18.dp)) },
                                    )
                                }
                            }
                        }
                    }
                    1 -> {
                        SectionTitle(stringResource(R.string.step_loan))
                        Field(amount, { amount = it }, stringResource(R.string.amount_lent), keyboard = KeyboardType.Decimal, prefix = currency,
                            error = stringResource(R.string.error_amount).takeIf { showErrors && principal == null })
                        Text(stringResource(R.string.interest_method), style = MaterialTheme.typography.labelLarge)
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            listOf(false to R.string.method_whole, true to R.string.method_period).forEachIndexed { index, (value, label) ->
                                SegmentedButton(
                                    selected = perPeriod == value, onClick = { perPeriod = value },
                                    shape = SegmentedButtonDefaults.itemShape(index, 2),
                                ) { Text(stringResource(label), maxLines = 1) }
                            }
                        }
                        if (perPeriod) {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(RateBasis.YEAR, RateBasis.MONTH, RateBasis.WEEK, RateBasis.DAY).forEach {
                                    FilterChip(selected = it == basis, onClick = { chosenBasis = it }, label = { Text(stringResource(it.label)) })
                                }
                            }
                        }
                        Field(rate, { rate = it }, stringResource(if (perPeriod) basis.label else R.string.interest), keyboard = KeyboardType.Decimal, suffix = "%",
                            help = stringResource(if (perPeriod) R.string.interest_help_period else R.string.interest_help),
                            error = stringResource(R.string.error_rate).takeIf { showErrors && rateBps == null })
                        Text(stringResource(R.string.how_often), style = MaterialTheme.typography.labelLarge)
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            InstallmentPeriod.entries.forEachIndexed { index, p ->
                                SegmentedButton(
                                    selected = p == period, onClick = { period = p },
                                    shape = SegmentedButtonDefaults.itemShape(index, InstallmentPeriod.entries.size),
                                ) { Text(stringResource(p.label), maxLines = 1) }
                            }
                        }
                        Field(count, { count = it }, stringResource(R.string.number_of_installments), keyboard = KeyboardType.Number, ime = ImeAction.Done,
                            error = stringResource(R.string.error_installments, LoanCalculator.MAX_INSTALLMENTS).takeIf { showErrors && installments == null })
                        OutlinedButton(onClick = { picking = true }, Modifier.fillMaxWidth()) {
                            AppIcon(R.drawable.ic_calendar, null, Modifier.size(18.dp))
                            Text("  " + stringResource(R.string.given_on_date, LocalDate.ofEpochDay(givenDay).pretty()))
                        }
                        if (loan != null) Preview(loan, currency)
                    }
                    else -> if (loan != null) {
                        SectionTitle(stringResource(R.string.step_review))
                        Panel {
                            Fact(stringResource(R.string.name), name.trim())
                            Fact(stringResource(R.string.phone), phone)
                            Fact(stringResource(R.string.amount_lent), Money.format(loan.principalCents, currency))
                            Fact(stringResource(R.string.interest), rateText(loan))
                        }
                        Preview(loan, currency)
                        Panel {
                            SwitchRow(stringResource(R.string.sms_reminders), reminders, { reminders = it }, stringResource(R.string.sms_reminders_body))
                        }
                    }
                }
            }
            Button(
                onClick = {
                    when {
                        !stepValid -> showErrors = true
                        step < STEPS - 1 -> { step++; showErrors = false }
                        loan != null -> { saving = true; model.addLoan(customer, loan, onSaved) }
                    }
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp),
            ) { Text(stringResource(if (step < STEPS - 1) R.string.next else R.string.save_loan)) }
        }
    }
    if (picking) DateDialog(LocalDate.ofEpochDay(givenDay), { picking = false }) { givenDay = it.toEpochDay() }
}

@Composable
private fun Preview(loan: Loan, currency: String) {
    val schedule = remember(loan) { LoanCalculator.schedule(loan, 0) }
    Panel {
        Interest.periods(loan)?.let { periods ->
            // Spelled out, because a rate meant per month but entered per week is a very expensive slip.
            Text(
                stringResource(R.string.rate_working, rateText(loan), periods.toPlainString(), Money.formatRate(Interest.effectiveBps(loan))),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Fact(stringResource(R.string.interest), Money.format(Interest.full(loan), currency))
        Fact(stringResource(R.string.total_to_pay), Money.format(schedule.sumOf { it.amountCents }, currency), strong = true)
        Fact(
            stringResource(loan.period.label),
            stringResource(R.string.times_amount, loan.installments, Money.format(schedule.maxOf { it.amountCents }, currency)),
        )
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Row { Fact(stringResource(R.string.first_installment), schedule.first().dueDate.pretty()) }
        Row { Fact(stringResource(R.string.last_installment), schedule.last().dueDate.pretty()) }
    }
}
