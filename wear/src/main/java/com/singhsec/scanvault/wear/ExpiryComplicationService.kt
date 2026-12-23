package com.singhsec.scanvault.wear

import android.app.PendingIntent
import android.content.Intent
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService

/**
 * Watch-face complication: next document to expire, e.g. title "Driver license",
 * text "12d". Data comes from WearStore (synced from the phone, no server).
 */
class ExpiryComplicationService : SuspendingComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        if (request.complicationType != ComplicationType.SHORT_TEXT) return null
        val next = WearStore.load(applicationContext).firstOrNull()
        return if (next == null) {
            data(title = "FolioVault", text = "—", description = "FolioVault: no expiries synced")
        } else {
            data(
                title = next.first.take(20),
                text = shortLabel(next.second),
                description = "FolioVault: ${next.first} — ${next.second}",
            )
        }
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        if (type == ComplicationType.SHORT_TEXT) {
            data(title = "Driver license", text = "12d", description = "FolioVault: Driver license — Expires in 12 days")
        } else null

    private fun data(title: String, text: String, description: String): ShortTextComplicationData {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, WearMainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder(text.take(7)).build(),
            contentDescription = PlainComplicationText.Builder(description).build(),
        )
            .setTitle(PlainComplicationText.Builder(title).build())
            .setTapAction(open)
            .build()
    }

    companion object {
        /** "Expires in 12 days" → "12d"; "Expires today" → "Today"; expired stays short. */
        fun shortLabel(label: String): String {
            val days = Regex("""(\d+)\s*days?""").find(label)?.groupValues?.get(1)
            return when {
                label.contains("today", ignoreCase = true) -> "Today"
                label.contains("tomorrow", ignoreCase = true) -> "1d"
                label.contains("yesterday", ignoreCase = true) -> "Exp."
                label.startsWith("Expired") && days != null -> "-${days}d"
                days != null -> "${days}d"
                else -> label.take(7)
            }
        }
    }
}
