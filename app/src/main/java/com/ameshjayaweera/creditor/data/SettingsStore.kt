package com.ameshjayaweera.creditor.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ameshjayaweera.creditor.domain.BackupKey
import com.ameshjayaweera.creditor.domain.MessageTemplates
import com.ameshjayaweera.creditor.domain.MessageType
import com.ameshjayaweera.creditor.domain.ReminderRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Base64
import java.util.Currency
import java.util.Locale

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("settings")

data class Settings(
    val onboarded: Boolean,
    val businessName: String,
    val currency: String,
    val lockEnabled: Boolean,
    /** Seconds in the background before the app locks again. */
    val lockAfterSeconds: Int,
    val rules: ReminderRules,
    val reminderHour: Int,
    val templates: Map<MessageType, String>,
    val driveLinked: Boolean,
    val lastBackupAt: Long,
    val lastBackupFailed: Boolean,
    val backupPasswordSet: Boolean,
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val onboarded = booleanPreferencesKey("onboarded")
        val business = stringPreferencesKey("business_name")
        val currency = stringPreferencesKey("currency")
        val lock = booleanPreferencesKey("lock_enabled")
        val lockAfter = intPreferencesKey("lock_after_seconds")
        val daysAhead = intPreferencesKey("days_ahead")
        val dueToday = booleanPreferencesKey("due_today")
        val overdueEvery = intPreferencesKey("overdue_every_days")
        val reminderHour = intPreferencesKey("reminder_hour")
        val driveLinked = booleanPreferencesKey("drive_linked")
        val lastBackupAt = longPreferencesKey("last_backup_at")
        val lastBackupFailed = booleanPreferencesKey("last_backup_failed")
        val backupSalt = stringPreferencesKey("backup_salt")
        val backupKey = stringPreferencesKey("backup_key")
        fun template(type: MessageType) = stringPreferencesKey("template_" + type.name)
    }

    val flow: Flow<Settings> = context.dataStore.data.map { p ->
        val defaults = ReminderRules()
        Settings(
            onboarded = p[Keys.onboarded] ?: false,
            businessName = p[Keys.business].orEmpty(),
            currency = p[Keys.currency] ?: defaultCurrency(),
            lockEnabled = p[Keys.lock] ?: false,
            lockAfterSeconds = p[Keys.lockAfter] ?: 60,
            rules = ReminderRules(
                p[Keys.daysAhead] ?: defaults.daysAhead,
                p[Keys.dueToday] ?: defaults.dueToday,
                p[Keys.overdueEvery] ?: defaults.overdueEveryDays,
            ),
            reminderHour = p[Keys.reminderHour] ?: 9,
            templates = MessageType.entries.associateWith { p[Keys.template(it)] ?: MessageTemplates.defaults.getValue(it) },
            driveLinked = p[Keys.driveLinked] ?: false,
            lastBackupAt = p[Keys.lastBackupAt] ?: 0,
            lastBackupFailed = p[Keys.lastBackupFailed] ?: false,
            backupPasswordSet = p[Keys.backupKey] != null,
        )
    }

    suspend fun current(): Settings = flow.first()

    suspend fun setOnboarded() = set(Keys.onboarded, true)
    suspend fun setBusiness(name: String, currency: String) {
        context.dataStore.edit { it[Keys.business] = name.trim(); it[Keys.currency] = currency.trim() }
    }
    suspend fun setLock(enabled: Boolean) = set(Keys.lock, enabled)
    suspend fun setLockAfter(seconds: Int) = set(Keys.lockAfter, seconds)
    suspend fun setReminderHour(hour: Int) = set(Keys.reminderHour, hour)
    suspend fun setTemplate(type: MessageType, text: String) = set(Keys.template(type), text)
    suspend fun setRules(rules: ReminderRules) {
        context.dataStore.edit {
            it[Keys.daysAhead] = rules.daysAhead
            it[Keys.dueToday] = rules.dueToday
            it[Keys.overdueEvery] = rules.overdueEveryDays
        }
    }

    suspend fun setDriveLinked(linked: Boolean) {
        context.dataStore.edit { it[Keys.driveLinked] = linked; it[Keys.lastBackupFailed] = false }
    }

    suspend fun setBackupResult(successAt: Long?) {
        context.dataStore.edit {
            if (successAt != null) it[Keys.lastBackupAt] = successAt
            it[Keys.lastBackupFailed] = successAt == null
        }
    }

    /** Stores the derived key, not the password, and only after encrypting it with a key that can't leave this phone. */
    suspend fun setBackupKey(key: BackupKey?) {
        val sealed = key?.let { KeystoreBox.seal(it.key) }
        context.dataStore.edit {
            if (key == null || sealed == null) {
                it.remove(Keys.backupSalt); it.remove(Keys.backupKey)
            } else {
                it[Keys.backupSalt] = Base64.getEncoder().encodeToString(key.salt)
                it[Keys.backupKey] = sealed
            }
        }
    }

    /** Null when no password is set. Throws if one is set but unreadable, so we never silently back up unencrypted. */
    suspend fun backupKey(): BackupKey? {
        val p = context.dataStore.data.first()
        val sealed = p[Keys.backupKey] ?: return null
        return BackupKey(Base64.getDecoder().decode(p[Keys.backupSalt]), KeystoreBox.open(sealed))
    }

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        context.dataStore.edit { it[key] = value }
    }

    private fun defaultCurrency(): String =
        runCatching { Currency.getInstance(Locale.getDefault()).currencyCode }.getOrNull() ?: "USD"
}
