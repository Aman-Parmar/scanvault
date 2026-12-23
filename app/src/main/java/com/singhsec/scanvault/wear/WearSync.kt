package com.singhsec.scanvault.wear

import android.content.Context
import com.google.android.gms.wearable.*
import com.singhsec.scanvault.core.Expiry
import com.singhsec.scanvault.data.DocumentEntity
import com.singhsec.scanvault.core.Entitlement
import com.singhsec.scanvault.data.SettingsStore
import com.singhsec.scanvault.data.VaultDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Phone → watch: expiry list via Data Layer. Watch → phone: "scan later" notes via MessageClient. */
object WearSync {
    const val PATH_EXPIRY = "/foliovault/expiry"
    const val PATH_SCAN_LATER = "/foliovault/scanlater"

    fun pushExpiry(context: Context, docs: List<DocumentEntity>) {
        val due = Expiry.due(docs, { it.expiryDate?.let(LocalDate::ofEpochDay) }, windowDays = 365).take(10)
        val request = PutDataMapRequest.create(PATH_EXPIRY).apply {
            // Titles are newline-joined on the watch; keep them single-line.
            dataMap.putStringArrayList("titles", ArrayList(due.map { it.title.replace("\n", " ").ifBlank { "Document" } }))
            dataMap.putStringArrayList("labels", ArrayList(due.map { Expiry.label(it.expiryDate?.let(LocalDate::ofEpochDay)) }))
            dataMap.putLong("updatedAt", System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()
        Wearable.getDataClient(context).putDataItem(request)
    }
}

class WearSyncService : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path == WearSync.PATH_SCAN_LATER) {
            val note = String(event.data, Charsets.UTF_8).ifBlank { "Scan later" }
            CoroutineScope(Dispatchers.IO).launch {
                val dao = VaultDb.get(applicationContext).dao()
                val title = "Scan later: $note"
                // Data Layer can redeliver; don't stack identical notes.
                val recent = dao.documentsOnce().any {
                    it.title == title && System.currentTimeMillis() - it.createdAt < 5 * 60_000L
                }
                val isPro = runCatching { SettingsStore(applicationContext).flow.first().isProCached }.getOrDefault(false)
                if (!recent && Entitlement.canAddDocument(dao.documentCount(), isPro)) dao.insertDocument(
                    DocumentEntity(title = title, type = "OTHER", folder = "Inbox", notes = "Captured from watch")
                )
            }
        }
    }
}
