package com.singhsec.scanvault.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.singhsec.scanvault.MainActivity
import com.singhsec.scanvault.core.Expiry
import com.singhsec.scanvault.data.SettingsStore
import com.singhsec.scanvault.data.VaultDb
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class ExpiryReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val settings = SettingsStore(applicationContext).flow.first()
        if (!settings.remindersEnabled) return Result.success()
        val dao = VaultDb.get(applicationContext).dao()
        val docs = dao.documents().first()
        val today = LocalDate.now()
        // Within the user's window, but stop nagging about documents that expired
        // more than a week ago (they stay on the dashboard).
        val due = Expiry.due(docs, { it.expiryDate?.let(LocalDate::ofEpochDay) }, today,
            windowDays = settings.reminderDays.toLong())
            .filter { (Expiry.daysUntil(it.expiryDate?.let(LocalDate::ofEpochDay), today) ?: 0) >= -7 }
        if (due.isEmpty()) return Result.success()
        // At most one reminder per day for the same set of documents.
        val prefs = applicationContext.getSharedPreferences("reminders", Context.MODE_PRIVATE)
        val key = today.toString() + ":" + due.map { it.id }.sorted().joinToString(",")
        if (prefs.getString("lastNotified", "") == key) return Result.success()
        val posted = notify(applicationContext, due.map { it.title to Expiry.label(it.expiryDate?.let(LocalDate::ofEpochDay), today) })
        if (posted) prefs.edit().putString("lastNotified", key).apply()
        return Result.success()
    }
    companion object {
        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<ExpiryReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(6, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("expiry-reminders", ExistingPeriodicWorkPolicy.KEEP, req)
        }
        fun notify(context: Context, items: List<Pair<String, String>>): Boolean {
            if (items.isEmpty() || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
            val nm = context.getSystemService(NotificationManager::class.java) ?: return false
            nm.createNotificationChannel(NotificationChannel("expiry", "Document expiry", NotificationManager.IMPORTANCE_DEFAULT))
            val text = items.take(3).joinToString("\n") { "${it.first} — ${it.second}" } +
                if (items.size > 3) "\nand ${items.size - 3} more" else ""
            val open = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, "expiry")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("${items.size} document${if (items.size == 1) "" else "s"} expiring soon")
                .setContentText(items.first().let { "${it.first} — ${it.second}" })
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .setAutoCancel(true).build()
            nm.notify(1001, notification)
            return true
        }
    }
}
