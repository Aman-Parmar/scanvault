package com.singhsec.scanvault.ui

import android.Manifest
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.glance.appwidget.updateAll
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.singhsec.scanvault.billing.BillingManager
import com.singhsec.scanvault.core.*
import com.singhsec.scanvault.data.*
import com.singhsec.scanvault.wear.WearSync
import com.singhsec.scanvault.work.ExpiryReminderWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private enum class Screen { HOME, DETAIL, EXPIRY, PAYWALL, SETTINGS }

fun DocumentEntity.toUi(pageCount: Int, snippet: String = ""): UiDoc = UiDoc(
    id = id, title = title, type = DocType.from(type), folder = folder,
    tags = tags.split(",").map { it.trim() }.filter { it.isNotEmpty() },
    favorite = favorite,
    expiryLabel = expiryDate?.let { Expiry.label(LocalDate.ofEpochDay(it)) },
    expiryState = Expiry.state(expiryDate?.let(LocalDate::ofEpochDay)),
    total = total, pageCount = pageCount, snippet = snippet,
    dateLabel = docDate?.let { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("MMM d, yyyy")) } ?: "",
    expiryDays = Expiry.daysUntil(expiryDate?.let(LocalDate::ofEpochDay)),
    expiryDateLabel = expiryDate?.let {
        "Renewal " + LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
    } ?: "",
)

@Composable
fun FolioApp(activity: FragmentActivity) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { VaultRepo(context) }
    val settingsStore = remember { SettingsStore(context) }
    val settings by settingsStore.flow.collectAsState(initial = AppSettings())
    val billing = remember { BillingManager(context) { pro -> scope.launch { settingsStore.setProCached(pro) } } }
    val billingPro by billing.isPro.collectAsState()
    val offers by billing.offers.collectAsState()
    val billingMessage by billing.message.collectAsState()
    val isPro = billingPro || settings.isProCached
    val docs by repo.documents().collectAsState(initial = emptyList())
    val allPages by repo.allPages().collectAsState(initial = emptyList())
    val folders by repo.folders().collectAsState(initial = emptyList())

    var screen by remember { mutableStateOf(Screen.HOME) }
    var selectedDocId by remember { mutableLongStateOf(-1L) }
    var query by remember { mutableStateOf("") }
    var folderFilter by remember { mutableStateOf<String?>(null) }
    var unlocked by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf<String?>(null) }
    var pendingAddTo by remember { mutableLongStateOf(-1L) } // -1 = new document
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_LONG).show()

    LaunchedEffect(Unit) { billing.start(); ExpiryReminderWorker.schedule(context) }
    LaunchedEffect(docs, isPro) {
        // Push even when empty / not Pro so the watch never shows stale expiries.
        WearSync.pushExpiry(context, if (isPro) docs else emptyList())
        runCatching { com.singhsec.scanvault.widget.ExpiryWidget().updateAll(context) }
    }
    LaunchedEffect(billingMessage) { billingMessage?.let { toast(it); billing.clearMessage() } }
    LaunchedEffect(settings.flagSecure, settings.lockEnabled) {
        if (settings.flagSecure || settings.lockEnabled) activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
    // Auto-lock after background timeout
    val lifecycleOwner = LocalLifecycleOwner.current
    var backgroundAt by remember { mutableLongStateOf(0L) }
    DisposableEffect(lifecycleOwner, settings.autoLockMinutes) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> backgroundAt = System.currentTimeMillis()
                Lifecycle.Event.ON_START -> {
                    if (backgroundAt > 0 && settings.lockEnabled &&
                        System.currentTimeMillis() - backgroundAt > settings.autoLockMinutes * 60_000L) unlocked = false
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    suspend fun finishNewPages(uris: List<Uri>, pdfUris: List<Uri> = emptyList()) {
        if (uris.isEmpty() && pdfUris.isEmpty()) return
        busy = "Saving pages…"
        try {
            val isNew = pendingAddTo <= 0
            val docId = if (!isNew) pendingAddTo else repo.createDocument("Scan " +
                LocalDate.now().format(DateTimeFormatter.ofPattern("MMM d, yyyy")))
            var added = 0
            for (uri in uris) runCatching { repo.addImagePage(docId, uri); added++ }
            for (uri in pdfUris) runCatching { added += repo.importPdf(docId, uri) }
            if (added == 0) {
                // Don't leave an empty document eating a free-plan slot.
                if (isNew) repo.document(docId)?.let { repo.deleteDocument(it) }
                toast("Could not read those files. Try a different image or PDF.")
                return
            }
            busy = "Reading text on-device…"
            repo.document(docId)?.let { runCatching { repo.ocrDocument(it) } }
            selectedDocId = docId; screen = Screen.DETAIL
        } catch (e: Exception) {
            toast("Could not add pages: ${e.message}")
        } finally { busy = null; pendingAddTo = -1 }
    }

    fun guardNewDocument(): Boolean {
        if (pendingAddTo > 0) return true
        if (!Entitlement.canAddDocument(docs.size, isPro)) {
            toast("Free plan holds ${Entitlement.FREE_DOC_LIMIT} documents. Pro removes the limit — your documents stay yours either way.")
            screen = Screen.PAYWALL; return false
        }
        return true
    }

    val scannerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val scan = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val uris = scan?.pages?.mapNotNull { it.imageUri } ?: emptyList()
            scope.launch { finishNewPages(uris) }
        }
    }
    fun launchScanner() {
        if (!guardNewDocument()) return
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(50)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        GmsDocumentScanning.getClient(options).getStartScanIntent(activity)
            .addOnSuccessListener { sender ->
                scannerLauncher.launch(IntentSenderRequest.Builder(sender).build())
            }
            .addOnFailureListener { toast("Scanner unavailable on this device — use Camera or Import instead.") }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = cameraUri
        if (ok && uri != null) scope.launch { finishNewPages(listOf(uri)) }
    }
    fun launchCamera() {
        if (!guardNewDocument()) return
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "capture-${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        cameraUri = uri; cameraLauncher.launch(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            val images = uris.filter { (context.contentResolver.getType(it) ?: "").startsWith("image/") }
            val pdfs = uris.filter { (context.contentResolver.getType(it) ?: "") == "application/pdf" }
            if (images.isEmpty() && pdfs.isEmpty()) toast("Pick images or PDFs to import.") else finishNewPages(images, pdfs)
        }
    }
    fun launchImport() { if (guardNewDocument()) importLauncher.launch(arrayOf("image/*", "application/pdf")) }

    val dark = when (settings.darkMode) { "DARK" -> true; "LIGHT" -> false; else -> isSystemInDarkTheme() }
    FolioTheme(dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when {
                !settings.onboarded -> OnboardingScreen { scope.launch { settingsStore.setOnboarded() } }
                settings.lockEnabled && !unlocked -> LockScreen(
                    onPin = { pin ->
                        val ok = PinHash.verify(pin, settings.pinSalt, settings.pinHash)
                        if (ok) unlocked = true
                        ok
                    },
                    onBiometric = {
                        val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(context),
                            object : BiometricPrompt.AuthenticationCallback() {
                                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { unlocked = true }
                            })
                        prompt.authenticate(BiometricPrompt.PromptInfo.Builder()
                            .setTitle("Unlock FolioVault").setSubtitle("Your documents stay on this phone")
                            .setNegativeButtonText("Use PIN").build())
                    },
                    showBiometric = BiometricManager.from(context)
                        .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS,
                )
                else -> {
                    val pagesByDoc = allPages.groupBy { it.docId }
                    fun uiDocs(list: List<DocumentEntity>) = list.map { d ->
                        val pages = pagesByDoc[d.id] ?: emptyList()
                        val snippet = if (query.isNotBlank() && isPro)
                            pages.firstOrNull { it.ocrText.contains(query, ignoreCase = true) }
                                ?.ocrText?.replace("\n", " ")?.take(90) ?: ""
                        else ""
                        d.toUi(pages.size, snippet)
                    }
                    when (screen) {
                        Screen.HOME -> {
                            val filtered = docs.filter { d ->
                                (folderFilter == null || d.folder == folderFilter) &&
                                (query.isBlank() || d.title.contains(query, true) || d.folder.contains(query, true) ||
                                    d.tags.contains(query, true) || DocType.from(d.type).label.contains(query, true) ||
                                    (isPro && (pagesByDoc[d.id]?.any { it.ocrText.contains(query, true) } == true)))
                            }
                            HomeScreen(
                                docs = uiDocs(filtered), query = query, onQuery = { query = it },
                                folders = folders, selectedFolder = folderFilter, onFolder = { folderFilter = it },
                                isPro = isPro, docCount = docs.size,
                                onDoc = { selectedDocId = it.id; screen = Screen.DETAIL },
                                onFavorite = { ui -> docs.firstOrNull { it.id == ui.id }?.let { d -> scope.launch { repo.updateDocument(d.copy(favorite = !d.favorite)) } } },
                                onScan = { pendingAddTo = -1; launchScanner() },
                                onImport = { pendingAddTo = -1; launchImport() },
                                onCamera = { pendingAddTo = -1; launchCamera() },
                                onExpiry = { if (isPro) screen = Screen.EXPIRY else screen = Screen.PAYWALL },
                                onSettings = { screen = Screen.SETTINGS },
                                onPaywall = { screen = Screen.PAYWALL },
                            )
                        }
                        Screen.EXPIRY -> ExpiryScreen(
                            docs = uiDocs(Expiry.due(docs, { it.expiryDate?.let(LocalDate::ofEpochDay) }, windowDays = 3650)),
                            onBack = { screen = Screen.HOME },
                            onDoc = { selectedDocId = it.id; screen = Screen.DETAIL },
                        )
                        Screen.PAYWALL -> PaywallScreen(
                            offers = offers, isPro = isPro,
                            onBuy = { billing.launch(activity, it) },
                            onRestore = { billing.refresh(); toast("Checking Google Play for previous purchases…") },
                            onBack = { screen = Screen.HOME },
                        )
                        Screen.SETTINGS -> SettingsScreen(
                            settings = settings, store = settingsStore, repo = repo, isPro = isPro,
                            onBack = { screen = Screen.HOME }, onPaywall = { screen = Screen.PAYWALL },
                            toast = ::toast,
                        )
                        Screen.DETAIL -> {
                            val doc = docs.firstOrNull { it.id == selectedDocId }
                            if (doc == null) {
                                LaunchedEffect(Unit) { screen = Screen.HOME }
                            } else DetailScreen(
                                doc = doc, repo = repo, allDocs = docs, isPro = isPro,
                                onBack = { screen = Screen.HOME },
                                onPaywall = { screen = Screen.PAYWALL },
                                onAddPages = { pendingAddTo = doc.id; launchScanner() },
                                onImportPages = { pendingAddTo = doc.id; launchImport() },
                                toast = ::toast,
                            )
                        }
                    }
                }
            }
            busy?.let { msg ->
                Box(Modifier.fillMaxSize().background(Archive.Night.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        VaultDial(Modifier.size(96.dp))
                        Spacer(Modifier.height(20.dp))
                        CircularProgressIndicator(color = Archive.BrassBright)
                        Spacer(Modifier.height(16.dp))
                        Text(msg, fontFamily = Serif, fontSize = 19.sp, color = Archive.NightInk)
                    }
                }
            }
        }
    }
}
