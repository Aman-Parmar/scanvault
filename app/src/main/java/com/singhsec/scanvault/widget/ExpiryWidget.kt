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
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.singhsec.scanvault.MainActivity
import com.singhsec.scanvault.core.Expiry
import com.singhsec.scanvault.data.SettingsStore
import com.singhsec.scanvault.data.VaultDb
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/** Ink-and-brass archive widget: the expiry ledger, at a glance. */
class ExpiryWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val locked = runCatching { SettingsStore(context).flow.first().lockEnabled }.getOrDefault(false)
        val docs = if (locked) emptyList() else runCatching { VaultDb.get(context).dao().documents().first() }.getOrDefault(emptyList())
        val due = Expiry.due(docs, { it.expiryDate?.let(LocalDate::ofEpochDay) }, windowDays = 60).take(3)
        provideContent {
            Column(
                GlanceModifier.fillMaxSize().background(ColorProvider(Color(0xFF262019))).padding(16.dp)
                    .clickable(actionStartActivity<MainActivity>()),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(GlanceModifier.size(7.dp).background(ColorProvider(Color(0xFFD9A94A)))) {}
                    Spacer(GlanceModifier.width(8.dp))
                    Text(
                        "EXPIRING",
                        style = TextStyle(
                            fontWeight = FontWeight.Bold, fontSize = 11.sp,
                            color = ColorProvider(Color(0xFFD9A94A)),
                        ),
                        maxLines = 1,
                    )
                }
                Spacer(GlanceModifier.height(8.dp))
                Box(GlanceModifier.fillMaxWidth().height(1.dp).background(ColorProvider(Color(0xFF403627)))) {}
                Spacer(GlanceModifier.height(10.dp))
                if (due.isEmpty()) {
                    Text(
                        if (locked) "Vault locked." else "All is in order.",
                        style = TextStyle(
                            fontFamily = FontFamily.Serif, fontSize = 17.sp,
                            color = ColorProvider(Color(0xFFF3EAD6)),
                        ),
                    )
                    Text(
                        if (locked) "Open FolioVault to see expiries." else "Nothing expires in the next 60 days.",
                        style = TextStyle(fontSize = 12.sp, color = ColorProvider(Color(0xFFCBBFA5))),
                    )
                } else due.forEach { d ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(GlanceModifier.defaultWeight()) {
                            Text(
                                d.title,
                                style = TextStyle(
                                    fontFamily = FontFamily.Serif, fontSize = 15.sp,
                                    color = ColorProvider(Color(0xFFF3EAD6)),
                                ),
                                maxLines = 1,
                            )
                            Text(
                                (Expiry.label(d.expiryDate?.let(LocalDate::ofEpochDay)) ?: "").uppercase(),
                                style = TextStyle(
                                    fontWeight = FontWeight.Bold, fontSize = 11.sp,
                                    color = ColorProvider(Color(0xFFD9A94A)),
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                    Spacer(GlanceModifier.height(8.dp))
                }
            }
        }
    }
}

class ExpiryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExpiryWidget()
}
