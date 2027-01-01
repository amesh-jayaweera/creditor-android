package com.ameshjayaweera.creditor.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ameshjayaweera.creditor.AppLock
import com.ameshjayaweera.creditor.R

private enum class Tab(val route: String, @StringRes val label: Int, @DrawableRes val icon: Int, @DrawableRes val selected: Int) {
    HOME("home", R.string.tab_home, R.drawable.ic_home, R.drawable.ic_home_filled),
    LOANS("loans", R.string.tab_loans, R.drawable.ic_loans, R.drawable.ic_loans_filled),
    REMINDERS("reminders", R.string.tab_reminders, R.drawable.ic_notifications, R.drawable.ic_notifications_filled),
    SETTINGS("settings", R.string.tab_settings, R.drawable.ic_settings, R.drawable.ic_settings_filled),
}

@Composable
fun App(model: MainViewModel) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val unlocked by model.unlocked.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val s = settings ?: return Surface(Modifier.fillMaxSize()) {}

    // Keeps the open screen and half-filled forms while the lock screen is showing.
    val holder = rememberSaveableStateHolder()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when {
            s.lockEnabled && !unlocked -> LockScreen(model::unlock)
            !s.onboarded -> holder.SaveableStateProvider("onboarding") {
                Events(model, snackbar)
                Scaffold(snackbarHost = { SnackbarHost(snackbar) }, contentWindowInsets = WindowInsets(0)) { padding ->
                    OnboardingScreen(model, s, Modifier.padding(padding))
                }
            }
            else -> holder.SaveableStateProvider("main") {
                Events(model, snackbar)
                MainNavigation(model, snackbar)
            }
        }
    }
}

@Composable
private fun Events(model: MainViewModel, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val approve = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode == Activity.RESULT_OK) model.onDriveApproval(it.data)
    }
    LaunchedEffect(model) {
        model.events.collect { event ->
            when (event) {
                is UiEvent.ApproveDrive -> approve.launch(IntentSenderRequest.Builder(event.intent.intentSender).build())
                is UiEvent.Message -> {
                    val result = snackbar.showSnackbar(
                        context.getString(event.text),
                        actionLabel = event.receipt?.let { context.getString(R.string.send_sms) },
                        withDismissAction = event.receipt != null,
                        duration = if (event.receipt != null) SnackbarDuration.Long else SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) event.receipt?.let { context.openSms(it) }
                }
            }
        }
    }
}

@Composable
private fun MainNavigation(model: MainViewModel, snackbar: SnackbarHostState) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val reminders by model.reminders.collectAsStateWithLifecycle()
    val pending = reminders?.pending?.size ?: 0
    val openReminders by model.openReminders.collectAsStateWithLifecycle()

    LaunchedEffect(openReminders) {
        if (openReminders) {
            nav.openTab(Tab.REMINDERS)
            model.remindersOpened()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rail = maxWidth >= 600.dp
        val twoPane = maxWidth >= 840.dp
        val onTab = Tab.entries.any { it.route == route }
        Row(Modifier.fillMaxSize()) {
            if (rail) {
                NavigationRail {
                    Spacer(Modifier.weight(1f))
                    Tab.entries.forEach { tab ->
                        NavigationRailItem(
                            selected = route == tab.route,
                            onClick = { nav.openTab(tab) },
                            icon = { TabIcon(tab, route == tab.route, pending) },
                            label = { Text(stringResource(tab.label)) },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }
            }
            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets(0),
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    if (!rail && onTab) {
                        NavigationBar {
                            Tab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = route == tab.route,
                                    onClick = { nav.openTab(tab) },
                                    icon = { TabIcon(tab, route == tab.route, pending) },
                                    label = { Text(stringResource(tab.label)) },
                                )
                            }
                        }
                    }
                },
            ) { padding ->
                Routes(model, nav, twoPane, Modifier.padding(padding).consumeWindowInsets(padding))
            }
        }
    }
}

@Composable
private fun TabIcon(tab: Tab, selected: Boolean, pending: Int) {
    val icon = @Composable { Icon(painterResource(if (selected) tab.selected else tab.icon), null, Modifier.size(24.dp)) }
    if (tab == Tab.REMINDERS && pending > 0) {
        BadgedBox(badge = { Badge { Text(pending.toString()) } }) { icon() }
    } else {
        icon()
    }
}

private fun NavHostController.openTab(tab: Tab) = navigate(tab.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
private fun Routes(model: MainViewModel, nav: NavHostController, twoPane: Boolean, modifier: Modifier) {
    val openLoan: (Long) -> Unit = { nav.navigate("loan/$it") { launchSingleTop = true } }
    val add = { nav.navigate("add") { launchSingleTop = true } }
    NavHost(nav, startDestination = Tab.HOME.route, modifier = modifier) {
        composable(Tab.HOME.route) {
            HomeScreen(model, openLoan, add, { nav.openTab(Tab.REMINDERS) }, { nav.navigate("backup") })
        }
        composable(Tab.LOANS.route) { LoansScreen(model, twoPane, openLoan, add) }
        composable(Tab.REMINDERS.route) { RemindersScreen(model) }
        composable(Tab.SETTINGS.route) {
            SettingsScreen(model, { nav.navigate("templates") }, { nav.navigate("backup") })
        }
        composable("loan/{id}", listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            LoanDetailScreen(model, entry.arguments?.getLong("id") ?: 0L, onBack = { nav.popBackStack() })
        }
        composable("add") {
            AddLoanScreen(model, onBack = { nav.popBackStack() }, onSaved = { id ->
                nav.navigate("loan/$id") { popUpTo("add") { inclusive = true } }
            })
        }
        composable("templates") { TemplatesScreen(model, onBack = { nav.popBackStack() }) }
        composable("backup") { BackupScreen(model, onBack = { nav.popBackStack() }) }
    }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit) {
    val activity = LocalContext.current as FragmentActivity
    var available by remember { mutableStateOf(AppLock.available(activity)) }
    var asked by rememberSaveable { mutableStateOf(false) }
    // Ask once by itself. Asking on every resume would loop on Android 8-10, where the PIN screen pauses this one.
    LifecycleResumeEffect(Unit) {
        available = AppLock.available(activity)
        if (available && !asked) {
            asked = true
            AppLock.prompt(activity, onUnlock)
        }
        onPauseOrDispose { }
    }
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(R.drawable.ic_lock), null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.locked_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(if (available) R.string.locked_body else R.string.locked_no_phone_lock),
            Modifier.widthIn(max = 360.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        if (available) {
            Button(onClick = { AppLock.prompt(activity, onUnlock) }) { Text(stringResource(R.string.unlock)) }
        } else {
            Button(onClick = { AppLock.openPhoneSetup(activity) }) { Text(stringResource(R.string.set_up_phone_lock)) }
        }
    }
}
