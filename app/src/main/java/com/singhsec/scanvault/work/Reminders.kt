package com.singhsec.scanvault.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.singhsec.scanvault.core.Expiry
import com.singhsec.scanvault.data.VaultDb
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class ExpiryReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val dao = VaultDb.get(applicationContext).dao()
        val docs = dao.documents().first()
        val due = Expiry.due(docs, { it.expiryDate?.let(LocalDate::ofEpochDay) }, windowDays = 30)
        if (due.isNotEmpty()) notify(applicationContext, due.map { it.title to Expiry.label(it.expiryDate?.let(LocalDate::ofEpochDay)) })
        return Result.success()
    }
    companion object {
        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<ExpiryReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(6, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("expiry-reminders", ExistingPeriodicWorkPolicy.KEEP, req)
        }
        fun notify(context: Context, items: List<Pair<String, String>>) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(NotificationChannel("expiry", "Document expiry", NotificationManager.IMPORTANCE_DEFAULT))
            val text = items.take(3).joinToString("\n") { "${it.first} — ${it.second}" } +
                if (items.size > 3) "\nand ${items.size - 3} more" else ""
            val notification = NotificationCompat.Builder(context, "expiry")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("${items.size} document${if (items.size == 1) "" else "s"} expiring soon")
                .setContentText(items.first().let { "${it.first} — ${it.second}" })
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true).build()
            nm.notify(1001, notification)
        }
    }
}
