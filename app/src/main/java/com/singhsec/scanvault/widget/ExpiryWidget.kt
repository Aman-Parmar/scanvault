package com.singhsec.scanvault.widget
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.text.Text
class ExpiryWidget: GlanceAppWidget(){ override suspend fun provideGlance(c:Context,id:androidx.glance.GlanceId){ provideContent{ Text("FolioVault") } } }
class ExpiryWidgetReceiver: GlanceAppWidgetReceiver(){ override val glanceAppWidget=ExpiryWidget() }
