package com.singhsec.scanvault.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.singhsec.scanvault.MainActivity
import com.singhsec.scanvault.core.Expiry
import com.singhsec.scanvault.data.VaultDb
import kotlinx.coroutines.flow.first
import java.time.LocalDate

class ExpiryWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val docs = runCatching { VaultDb.get(context).dao().documents().first() }.getOrDefault(emptyList())
        val due = Expiry.due(docs, { it.expiryDate?.let(LocalDate::ofEpochDay) }, windowDays = 60).take(3)
        provideContent {
            Column(
                GlanceModifier.fillMaxSize().background(ColorProvider(Color(0xFF0E3B2E))).padding(14.dp)
                    .clickable(actionStartActivity<MainActivity>()),
            ) {
                Text("FolioVault · Expiring", style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ColorProvider(Color.White)))
                Spacer(GlanceModifier.height(6.dp))
                if (due.isEmpty()) {
                    Text("Nothing expires in the next 60 days.", style = TextStyle(fontSize = 13.sp, color = ColorProvider(Color(0xFFD9EDE4))))
                } else due.forEach { d ->
                    Text("• ${d.title} — ${Expiry.label(d.expiryDate?.let(LocalDate::ofEpochDay))}",
                        style = TextStyle(fontSize = 13.sp, color = ColorProvider(Color.White)), maxLines = 1)
                }
            }
        }
    }
}

class ExpiryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExpiryWidget()
}
