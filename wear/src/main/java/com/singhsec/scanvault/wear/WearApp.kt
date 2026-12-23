package com.singhsec.scanvault.wear

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.border
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.*
import com.google.android.gms.wearable.*
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.launch

object WearStore {
    private const val PREFS = "foliovault_wear"
    fun save(context: Context, titles: List<String>, labels: List<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("titles", titles.joinToString("\n"))
            .putString("labels", labels.joinToString("\n"))
            .putLong("updatedAt", System.currentTimeMillis()).apply()
    }
    fun load(context: Context): List<Pair<String, String>> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val titles = prefs.getString("titles", "")?.split("\n")?.filter { it.isNotBlank() } ?: emptyList()
        val labels = prefs.getString("labels", "")?.split("\n") ?: emptyList()
        return titles.mapIndexed { i, t -> t.ifBlank { "Document" } to (labels.getOrNull(i) ?: "") }
    }
}

class WearDataService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        for (event in events) {
            if (event.dataItem.uri.path == "/foliovault/expiry") {
                val map = DataMapItem.fromDataItem(event.dataItem).dataMap
                WearStore.save(
                    applicationContext,
                    map.getStringArrayList("titles") ?: emptyList(),
                    map.getStringArrayList("labels") ?: emptyList(),
                )
                // Refresh tile + watch-face complication with the new data.
                runCatching {
                    androidx.wear.tiles.TileService.getUpdater(applicationContext)
                        .requestUpdate(ExpiryTileService::class.java)
                }
                runCatching {
                    androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
                        .create(
                            applicationContext,
                            android.content.ComponentName(applicationContext, ExpiryComplicationService::class.java),
                        )
                        .requestUpdateAll()
                }
            }
        }
    }
}

class WearMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val scope = rememberCoroutineScope()
                var items by remember { mutableStateOf(WearStore.load(this)) }
                LaunchedEffect(Unit) { items = WearStore.load(this@WearMainActivity) }
                Box(Modifier.fillMaxSize().background(Color(0xFF14120E))) {
                    TimeText(Modifier.align(Alignment.TopCenter))
                    ScalingLazyColumn(
                        Modifier.fillMaxSize().background(Color(0xFF14120E)),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        item {
                            Text("FOLIOVAULT", fontWeight = FontWeight.Bold, fontSize = 12.sp,
                                letterSpacing = 2.sp, color = Color(0xFFC49A44))
                        }
                        item {
                            Text("Expiry ledger", fontFamily = FontFamily.Serif, fontSize = 21.sp,
                                color = Color(0xFFEFE7D3))
                        }
                        item {
                            Text(
                                if (items.isEmpty()) "No expiries synced yet.\nOpen FolioVault Pro on your phone."
                                else "Expiring documents",
                                textAlign = TextAlign.Center, fontSize = 13.sp, color = Color(0xFFC4B998),
                            )
                        }
                        items(items) { (title, label) ->
                            Card(
                                onClick = {},
                                modifier = Modifier.fillMaxWidth()
                                    .border(1.dp, Color(0xFF3D3727), RoundedCornerShape(6.dp)),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF211D15)),
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                    Text(title, fontFamily = FontFamily.Serif, fontSize = 16.sp,
                                        color = Color(0xFFEFE7D3), maxLines = 1)
                                    Text(label.uppercase(), fontSize = 10.5.sp, fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp, color = Color(0xFFC49A44))
                                }
                            }
                        }
                        item {
                            Button(
                                onClick = {
                                    scope.launch {
                                        runCatching {
                                            val nodes = Wearable.getNodeClient(this@WearMainActivity).connectedNodes.await()
                                            for (node in nodes) {
                                                Wearable.getMessageClient(this@WearMainActivity)
                                                    .sendMessage(node.id, "/foliovault/scanlater", "Document".toByteArray()).await()
                                            }
                                            Toast.makeText(this@WearMainActivity,
                                                if (nodes.isEmpty()) "Phone not connected" else "Scan-later note sent to phone",
                                                Toast.LENGTH_SHORT).show()
                                        }.onFailure {
                                            Toast.makeText(this@WearMainActivity, "Could not reach phone", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFC49A44), contentColor = Color(0xFF1D1A14)),
                            ) { Text("＋ SCAN LATER", fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, fontSize = 12.sp) }
                        }
                    }
                }
            }
        }
    }
}
