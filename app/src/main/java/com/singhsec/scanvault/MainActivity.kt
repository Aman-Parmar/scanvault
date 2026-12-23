package com.singhsec.scanvault
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
class MainActivity: ComponentActivity(){ override fun onCreate(b:Bundle?){ super.onCreate(b); setContent{ MaterialTheme{ Surface(Modifier.fillMaxSize()){ Column(Modifier.padding(24.dp)){ Text("FolioVault", style=MaterialTheme.typography.headlineLarge); Text("Scan. Search. Keep it on your phone.") } } } } } }
