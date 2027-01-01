package com.ameshjayaweera.creditor.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ameshjayaweera.creditor.R
import com.ameshjayaweera.creditor.domain.LoanOverview
import com.ameshjayaweera.creditor.domain.LoanStatus
import com.ameshjayaweera.creditor.domain.PhoneNumbers

private enum class Filter(@StringRes val label: Int) {
    ACTIVE(R.string.filter_active), DUE(R.string.status_due_today), LATE(R.string.status_overdue), DONE(R.string.status_completed);

    fun matches(status: LoanStatus): Boolean = when (this) {
        ACTIVE -> status != LoanStatus.COMPLETED
        DUE -> status == LoanStatus.DUE_TODAY
        LATE -> status == LoanStatus.OVERDUE || status == LoanStatus.PERIOD_OVER
        DONE -> status == LoanStatus.COMPLETED
    }
}

/** On a tablet the list and the open loan sit side by side; on a phone a tap opens the loan. */
@Composable
fun LoansScreen(model: MainViewModel, twoPane: Boolean, openLoan: (Long) -> Unit, addLoan: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf(0L) }
    if (!twoPane) return LoanList(model, 0L, openLoan, addLoan)
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.width(380.dp)) { LoanList(model, selected, { selected = it }, addLoan) }
        VerticalDivider()
        Box(Modifier.weight(1f)) {
            if (selected == 0L) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(R.drawable.ic_loans, stringResource(R.string.pick_loan_title), stringResource(R.string.pick_loan_body))
                }
            } else {
                LoanDetailScreen(model, selected, onBack = { selected = 0L }, showBack = false)
            }
        }
    }
}

@Composable
private fun LoanList(model: MainViewModel, selected: Long, onOpen: (Long) -> Unit, addLoan: () -> Unit) {
    val loans by model.loans.collectAsStateWithLifecycle()
    val settings by model.settings.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(Filter.ACTIVE) }
    val currency = settings?.currency.orEmpty()
    val list = loans

    Screen(
        title = stringResource(R.string.tab_loans),
        floating = { FloatingActionButton(onClick = addLoan) { AppIcon(R.drawable.ic_add, stringResource(R.string.add_loan)) } },
    ) { padding ->
        if (list == null) return@Screen Loading()
        val shown = remember(list, query, filter) {
            list.filter { filter.matches(it.state.status) && it.matches(query) }
                .sortedWith(compareBy(nullsLast()) { it.state.next?.dueDate })
        }
        Column(Modifier.widthIn(max = ContentWidth).padding(top = padding.calculateTopPadding())) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = { AppIcon(R.drawable.ic_search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { AppIcon(R.drawable.ic_close, stringResource(R.string.clear)) }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Filter.entries.forEach { f ->
                    val count = list.count { f.matches(it.state.status) }
                    FilterChip(selected = f == filter, onClick = { filter = f }, label = { Text("${stringResource(f.label)} ($count)") })
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, padding.calculateBottomPadding() + 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(shown, key = { it.loan.id }) {
                    LoanCard(it, currency, onClick = { onOpen(it.loan.id) }, selected = it.loan.id == selected)
                }
                if (shown.isEmpty()) {
                    item {
                        if (list.isEmpty()) {
                            EmptyState(R.drawable.ic_loans, stringResource(R.string.home_empty_title), stringResource(R.string.home_empty_body)) {
                                Button(onClick = addLoan) { Text(stringResource(R.string.add_first_loan)) }
                            }
                        } else {
                            EmptyState(R.drawable.ic_search, stringResource(R.string.no_matches_title), stringResource(R.string.no_matches_body))
                        }
                    }
                }
            }
        }
    }
}

private fun LoanOverview.matches(query: String): Boolean {
    val text = query.trim()
    if (text.isEmpty()) return true
    val digits = PhoneNumbers.clean(text)
    return customer.name.contains(text, ignoreCase = true) || (digits.isNotEmpty() && customer.phone.contains(digits))
}
