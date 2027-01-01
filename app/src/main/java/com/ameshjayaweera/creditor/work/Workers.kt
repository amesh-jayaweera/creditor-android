package com.ameshjayaweera.creditor.work

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ameshjayaweera.creditor.CreditorApp
import com.ameshjayaweera.creditor.MainActivity
import com.ameshjayaweera.creditor.R
import com.ameshjayaweera.creditor.data.DriveSignInNeeded
import com.ameshjayaweera.creditor.domain.ReminderPlanner
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import java.io.IOException
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

/** Once a day: "5 reminders to send". It never sends anything itself. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as CreditorApp).container
        val today = LocalDate.now()
        val pending = ReminderPlanner.pending(
            container.loans.overviews(flowOf(today)).first(),
            container.loans.reminderLogs.first(),
            container.settings.current().rules,
            today,
        )
        if (pending.isNotEmpty()) Notifications.showReminders(applicationContext, pending.size)
        return Result.success()
    }
}

class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as CreditorApp).container
        if (!container.settings.current().driveLinked) return Result.success()
        return try {
            container.backups.backUpToDrive()
            Result.success()
        } catch (e: DriveSignInNeeded) {
            Result.failure() // Retrying can't help. The app shows a warning until the user links Drive again.
        } catch (e: IOException) {
            retry()
        } catch (e: ExecutionException) { // Google Play services problem.
            retry()
        }
    }

    private fun retry() = if (runAttemptCount < 5) Result.retry() else Result.failure()
}

object Schedule {
    private const val REMINDERS = "daily-reminders"
    private const val BACKUP = "daily-backup"

    /** Safe to call on every launch: existing jobs are kept, so nothing runs twice. */
    fun ensure(context: Context, reminderHour: Int) {
        reminders(context, reminderHour, ExistingPeriodicWorkPolicy.KEEP)
        val request = PeriodicWorkRequestBuilder<BackupWorker>(24, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .setInitialDelay(1, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(BACKUP, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun changeReminderHour(context: Context, hour: Int) =
        reminders(context, hour, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE)

    private fun reminders(context: Context, hour: Int, policy: ExistingPeriodicWorkPolicy) {
        val now = LocalDateTime.now()
        var first = now.toLocalDate().atTime(hour, 0)
        if (!first.isAfter(now)) first = first.plusDays(1)
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(Duration.between(now, first).toMillis(), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(REMINDERS, policy, request)
    }
}

object Notifications {
    private const val CHANNEL = "reminders"
    private const val ID = 1

    fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, context.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_DEFAULT)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission") // Checked by allowed().
    fun showReminders(context: Context, count: Int) {
        if (!allowed(context)) return
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_REMINDERS, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val open = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        // No customer names: this can show on a locked phone.
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notifications)
            .setContentTitle(context.resources.getQuantityString(R.plurals.reminders_to_send, count, count))
            .setContentText(context.getString(R.string.notification_tap))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(ID, notification)
    }
}
