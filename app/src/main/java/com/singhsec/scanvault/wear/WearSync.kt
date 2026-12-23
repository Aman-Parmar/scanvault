package com.singhsec.scanvault.wear

import android.content.Context
import com.google.android.gms.wearable.*
import com.singhsec.scanvault.core.Expiry
import com.singhsec.scanvault.data.DocumentEntity
import com.singhsec.scanvault.data.VaultDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Phone → watch: expiry list via Data Layer. Watch → phone: "scan later" notes via MessageClient. */
object WearSync {
    const val PATH_EXPIRY = "/foliovault/expiry"
    const val PATH_SCAN_LATER = "/foliovault/scanlater"

    fun pushExpiry(context: Context, docs: List<DocumentEntity>) {
        val due = Expiry.due(docs, { it.expiryDate?.let(LocalDate::ofEpochDay) }, windowDays = 365).take(10)
        val request = PutDataMapRequest.create(PATH_EXPIRY).apply {
            dataMap.putStringArrayList("titles", ArrayList(due.map { it.title }))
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
                VaultDb.get(applicationContext).dao().insertDocument(
                    DocumentEntity(title = "Scan later: $note", type = "OTHER", folder = "Inbox", notes = "Captured from watch")
                )
            }
        }
    }
}
