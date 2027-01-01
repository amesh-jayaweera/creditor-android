package com.ameshjayaweera.creditor

import android.app.Application
import android.content.Context
import com.ameshjayaweera.creditor.data.BackupManager
import com.ameshjayaweera.creditor.data.CreditorDatabase
import com.ameshjayaweera.creditor.data.DriveClient
import com.ameshjayaweera.creditor.data.LoanRepository
import com.ameshjayaweera.creditor.data.SettingsStore
import com.ameshjayaweera.creditor.work.Notifications
import com.ameshjayaweera.creditor.work.Schedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    private val dao = CreditorDatabase.open(context).loanDao()
    val settings = SettingsStore(context)
    val drive = DriveClient(context)
    val loans = LoanRepository(dao)
    val backups = BackupManager(context, dao, settings, drive)
}

class CreditorApp : Application() {
    lateinit var container: AppContainer
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.createChannel(this)
        scope.launch { Schedule.ensure(this@CreditorApp, container.settings.current().reminderHour) }
    }
}
