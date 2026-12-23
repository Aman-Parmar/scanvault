package com.singhsec.scanvault.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.singhsec.scanvault.core.PinHash
import com.singhsec.scanvault.core.formatBytes
import com.singhsec.scanvault.data.AppSettings
import com.singhsec.scanvault.data.SettingsStore
import com.singhsec.scanvault.data.VaultRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val PRIVACY_URL = "https://scanvault.singhsec.com/scanvault-privacy"
const val SUPPORT_URL = "https://scanvault.singhsec.com/scanvault-support"
const val SUPPORT_EMAIL = "support@singhsec.com"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings, store: SettingsStore, repo: VaultRepo, isPro: Boolean,
    onBack: () -> Unit, onPaywall: () -> Unit, toast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var storage by remember { mutableLongStateOf(0L) }
    var showPin by remember { mutableStateOf(false) }
    var showPinOff by remember { mutableStateOf(false) }
    var backupPassword by remember { mutableStateOf("") }
    var showBackup by remember { mutableStateOf<String?>(null) } // export | import
    LaunchedEffect(Unit) { storage = withContext(Dispatchers.IO) { repo.storageBytes() } }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        toast(if (granted) "Expiry reminders on." else "Notifications off — reminders can't reach you.")
    }
    val backupCreate = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        if (uri != null) scope.launch {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { repo.exportBackup(backupPassword.toCharArray(), it) }
                backupPassword = ""
                toast("Encrypted backup saved. Keep the password safe — it cannot be recovered.")
            }.onFailure { toast("Backup failed: ${it.message}") }
        }
    }
    val backupOpen = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            runCatching {
                val r = context.contentResolver.openInputStream(uri)?.use { repo.importBackup(backupPassword.toCharArray(), it) }
                backupPassword = ""
                toast(when {
                    r == null -> "Could not open that file."
                    r.duplicatesSkipped > 0 -> "Imported ${r.imported} document(s); skipped ${r.duplicatesSkipped} already in your vault."
                    else -> "Imported ${r.imported} document(s) from backup."
                })
            }.onFailure { toast("Import failed — wrong password or not a FolioVault backup.") }
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background,
        topBar = { TopAppBar(title = { Text("Settings", fontFamily = Sans, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") } },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                Column {
                    Text("Settings", fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 36.sp, lineHeight = 40.sp, letterSpacing = (-0.36).sp)
                    Spacer(Modifier.height(8.dp))
                    Spacer(Modifier.height(14.dp))
                    DiamondRule()
                }
            }
            item { SectionTitle("Plan") }
            item {
                ListItem(colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    headlineContent = { Text(if (isPro) "FolioVault Pro active" else "Free plan") },
                    supportingContent = { Text(if (isPro) "Unlimited documents, OCR search, expiry watch, sign & redact, watch."
                        else "10 documents, full scanning, export and encrypted backup. Pro unlocks the rest.") },
                    leadingContent = { Icon(Icons.Filled.WorkspacePremium, null) },
                    modifier = Modifier.clickable { onPaywall() },
                )
            }
            item { SectionTitle("Appearance") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("SYSTEM" to "System", "LIGHT" to "Light", "DARK" to "Dark").forEach { (v, label) ->
                        FilterChip(selected = settings.darkMode == v,
                            onClick = { scope.launch { store.setDarkMode(v) } }, label = { Text(label) })
                    }
                }
            }
            item { SectionTitle("Vault lock") }
            item {
                ListItem(colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    headlineContent = { Text(if (settings.lockEnabled) "PIN lock on" else "Set a PIN lock") },
                    supportingContent = { Text("Biometrics can unlock too. PIN is stored only as a salted hash on this phone.") },
                    leadingContent = { Icon(Icons.Filled.Lock, null) },
                    trailingContent = {
                        if (settings.lockEnabled) TextButton(onClick = { showPinOff = true }) { Text("Turn off") }
                    },
                    modifier = Modifier.clickable { showPin = true },
                )
            }
            item {
                Column {
                    Text("Auto-lock after", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "Immediately", 1 to "1 min", 5 to "5 min", 15 to "15 min").forEach { (v, label) ->
                            FilterChip(selected = settings.autoLockMinutes == v,
                                onClick = { scope.launch { store.setAutoLock(v) } }, label = { Text(label) })
                        }
                    }
                }
            }
            item {
                ListItem(colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    headlineContent = { Text("Block screenshots & recents preview") },
                    supportingContent = { Text("FLAG_SECURE: hides document content from screenshots and the app switcher.") },
                    leadingContent = { Icon(Icons.Filled.VisibilityOff, null) },
                    trailingContent = {
                        Switch(settings.flagSecure, { v -> scope.launch { store.setFlagSecure(v) } })
                    },
                )
            }
            item { SectionTitle("Expiry reminders") }
            item {
                ListItem(colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    headlineContent = { Text("Remind me before documents expire") },
                    supportingContent = { Text("Checked daily on-device. Best-effort — Android may delay background work.") },
                    leadingContent = { Icon(Icons.Filled.Notifications, null) },
                    trailingContent = {
                        Switch(settings.remindersEnabled, { v ->
                            scope.launch { store.setReminders(v, settings.reminderDays) }
                            if (v) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        })
                    },
                )
            }
            item {
                Column {
                    Text("Remind me starting", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(7 to "7 days", 14 to "14 days", 30 to "30 days", 60 to "60 days").forEach { (v, label) ->
                            FilterChip(selected = settings.reminderDays == v,
                                onClick = { scope.launch { store.setReminders(settings.remindersEnabled, v) } },
                                label = { Text(label) })
                        }
                    }
                }
            }
            item { SectionTitle("Backup") }
            item {
                ListItem(colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    headlineContent = { Text("Export encrypted backup") },
                    supportingContent = { Text("Password-encrypted file (AES-256-GCM) you save wherever you like. Always free — your data is yours.") },
                    leadingContent = { Icon(Icons.Filled.Backup, null) },
                    modifier = Modifier.clickable { showBackup = "export" },
                )
            }
            item {
                ListItem(colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    headlineContent = { Text("Import backup") },
                    supportingContent = { Text("Restores as new documents — never overwrites. Always free: your data is yours.") },
                    leadingContent = { Icon(Icons.Filled.Restore, null) },
                    modifier = Modifier.clickable { showBackup = "import" },
                )
            }
            item { SectionTitle("Storage") }
            item {
                ListItem(colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    headlineContent = { Text("Documents on this phone: ${formatBytes(storage)}") },
                    supportingContent = { Text("Stored in app-private storage. Not backed up to any cloud by FolioVault.") },
                    leadingContent = { Icon(Icons.Filled.Storage, null) },
                )
            }
            item { SectionTitle("About") }
            item {
                ListItem(headlineContent = { Text("Privacy policy") }, supportingContent = { Text(PRIVACY_URL) },
                    leadingContent = { Icon(Icons.Filled.PrivacyTip, null) },
                    modifier = Modifier.clickable { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))) }.onFailure { toast("No browser found.") } })
            }
            item {
                ListItem(headlineContent = { Text("Support") }, supportingContent = { Text("$SUPPORT_URL · $SUPPORT_EMAIL") },
                    leadingContent = { Icon(Icons.Filled.SupportAgent, null) },
                    modifier = Modifier.clickable { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SUPPORT_URL))) }.onFailure { toast("No browser found.") } })
            }
            item {
                ListItem(headlineContent = { Text("Email support") }, supportingContent = { Text(SUPPORT_EMAIL) },
                    leadingContent = { Icon(Icons.Filled.Email, null) },
                    modifier = Modifier.clickable {
                        runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$SUPPORT_EMAIL?subject=FolioVault%20support"))) }
                            .onFailure { toast("No email app found. Write to $SUPPORT_EMAIL") }
                    })
            }
            item {
                ListItem(headlineContent = { Text("Fonts") }, supportingContent = { Text("Spectral and Inter, SIL Open Font License 1.1") },
                    leadingContent = { Icon(Icons.Filled.TextFields, null) })
            }
            item {
                Text("FolioVault 1.0.0 · No account. No cloud. No ads. No internet permission.\nOCR reads Latin script on-device. Scanning uses Google Play services' document scanner where available; your documents are returned to this app and stored only here.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
            }
        }
    }

    if (showPin) {
        var current by remember { mutableStateOf("") }
        var pin by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        var currentOk by remember(settings.lockEnabled) { mutableStateOf(!settings.lockEnabled) }
        LaunchedEffect(current) {
            currentOk = !settings.lockEnabled || withContext(Dispatchers.Default) {
                PinHash.verify(current, settings.pinSalt, settings.pinHash)
            }
        }
        AlertDialog(
            onDismissRequest = { showPin = false }, title = { Text("Set vault PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (settings.lockEnabled) OutlinedTextField(current,
                        { if (it.length <= 4 && it.all(Char::isDigit)) current = it },
                        label = { Text("Current PIN") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
                    OutlinedTextField(pin, { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
                        label = { Text("4-digit PIN") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
                    OutlinedTextField(confirm, { if (it.length <= 4 && it.all(Char::isDigit)) confirm = it },
                        label = { Text("Confirm PIN") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
                    if (pin.length == 4 && confirm.length == 4 && pin != confirm)
                        Text("PINs don't match.", color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                Button(enabled = currentOk && pin.length == 4 && pin == confirm, onClick = {
                    val salt = PinHash.newSalt()
                    scope.launch { store.setLock(true, PinHash.hash(pin, salt), salt) }
                    showPin = false; toast("Vault lock on.")
                }) { Text("Turn on lock") }
            },
            dismissButton = { TextButton(onClick = { showPin = false }) { Text("Cancel") } },
        )
    }
    if (showPinOff) {
        var current by remember { mutableStateOf("") }
        var currentOk by remember { mutableStateOf(false) }
        LaunchedEffect(current) {
            currentOk = withContext(Dispatchers.Default) { PinHash.verify(current, settings.pinSalt, settings.pinHash) }
        }
        AlertDialog(
            onDismissRequest = { showPinOff = false }, title = { Text("Turn off vault lock?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Enter your current PIN to turn the lock off.")
                    OutlinedTextField(current, { if (it.length <= 4 && it.all(Char::isDigit)) current = it },
                        label = { Text("Current PIN") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
                }
            },
            confirmButton = {
                Button(
                    enabled = currentOk,
                    onClick = { scope.launch { store.setLock(false) }; showPinOff = false; toast("Vault lock off.") },
                ) { Text("Turn off lock") }
            },
            dismissButton = { TextButton(onClick = { showPinOff = false }) { Text("Keep lock") } },
        )
    }
    showBackup?.let { mode ->
        AlertDialog(
            onDismissRequest = { showBackup = null },
            title = { Text(if (mode == "export") "Encrypted backup" else "Import backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (mode == "export")
                        "Choose a strong password. The backup file is AES-256-GCM encrypted (PBKDF2, 210k iterations). Without the password, nobody — including us — can open it."
                    else "Enter the password used when this backup was created.")
                    OutlinedTextField(backupPassword, { backupPassword = it }, label = { Text("Backup password") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                }
            },
            confirmButton = {
                Button(enabled = if (mode == "export") backupPassword.length >= 8 else backupPassword.isNotEmpty(), onClick = {
                    if (mode == "export") backupCreate.launch("foliovault-backup.fvb")
                    else backupOpen.launch(arrayOf("*/*"))
                    showBackup = null
                }) { Text(if (mode == "export") "Choose file" else "Pick backup") }
            },
            dismissButton = { TextButton(onClick = { showBackup = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Column(Modifier.padding(top = 24.dp, bottom = 6.dp)) {
        Text(text, fontFamily = Sans, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(7.dp))
        Hairline()
    }
}

