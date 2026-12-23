package com.singhsec.scanvault.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.foundation.BorderStroke
import androidx.core.content.FileProvider
import com.singhsec.scanvault.core.*
import com.singhsec.scanvault.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    doc: DocumentEntity, repo: VaultRepo, allDocs: List<DocumentEntity>, isPro: Boolean,
    onBack: () -> Unit, onPaywall: () -> Unit, onAddPages: () -> Unit, onImportPages: () -> Unit,
    toast: (String) -> Unit,
    hasExpiryReminder: Boolean = true, onEnableReminders: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pages by repo.pages(doc.id).collectAsState(initial = emptyList())
    var showEdit by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var showOcr by remember { mutableStateOf(false) }
    var showSign by remember { mutableStateOf(false) }
    var redactPage by remember { mutableStateOf<PageEntity?>(null) }
    var cropPage by remember { mutableStateOf<PageEntity?>(null) }
    var showMerge by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmDeletePage by remember { mutableStateOf<PageEntity?>(null) }
    var pageSize by remember { mutableStateOf(PageSize.A4) }
    var quality by remember { mutableStateOf(PdfQuality.BALANCED) }
    var exportAction by remember { mutableStateOf("share") }
    var showReminderPrompt by remember { mutableStateOf(false) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) { onEnableReminders(); toast("Expiry reminders on.") }
        else toast("Notifications off — reminders can't reach you.")
    }

    suspend fun buildToFile(): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, doc.title.replace(Regex("[^A-Za-z0-9 _-]"), "").ifBlank { "document" } + ".pdf")
        FileOutputStream(file).use { repo.buildPdf(doc, pageSize, quality, it) }
        return file
    }
    fun sharePdf() = scope.launch {
        runCatching {
            val file = buildToFile()
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"; putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, doc.title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share PDF"))
        }.onFailure { toast("Export failed: ${it.message}") }
    }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri: Uri? ->
        if (uri != null) scope.launch {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { repo.buildPdf(doc, pageSize, quality, it) }
                toast("PDF saved.")
            }.onFailure { toast("Save failed: ${it.message}") }
        }
    }
    fun printPdf() {
        val pm = context.getSystemService(PrintManager::class.java) ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(old: PrintAttributes?, new: PrintAttributes?, signal: CancellationSignal?, cb: LayoutResultCallback, extras: Bundle?) {
                cb.onLayoutFinished(PrintDocumentInfo.Builder(doc.title).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(), true)
            }
            override fun onWrite(pages: Array<out android.print.PageRange>, dest: ParcelFileDescriptor, signal: CancellationSignal?, cb: WriteResultCallback) {
                scope.launch {
                    runCatching {
                        FileOutputStream(dest.fileDescriptor).use { repo.buildPdf(doc, pageSize, quality, it) }
                        cb.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
                    }.onFailure { cb.onWriteFailed(it.message) }
                }
            }
        }
        pm.print(doc.title, adapter, null)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Eyebrow("${DocType.from(doc.type).label} · ${doc.folder}", color = Archive.spine(DocType.from(doc.type), MaterialTheme.colorScheme.background == Archive.Night)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = { scope.launch { repo.updateDocument(doc.copy(favorite = !doc.favorite)) } }) {
                        Icon(if (doc.favorite) Icons.Filled.Star else Icons.Filled.StarBorder, "Favorite",
                            tint = if (doc.favorite) Archive.BrassBright else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { showEdit = true }) { Icon(Icons.Filled.Edit, "Edit details") }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete document") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Column {
                    Text(doc.title, fontFamily = Serif, fontSize = 30.sp, lineHeight = 34.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${pages.size} page${if (pages.size == 1) "" else "s"}",
                            fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        doc.total?.let {
                            Text("  ·  ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(it, fontFamily = Serif, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                        doc.docDate?.let {
                            Text("  ·  " + LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("MMM d, yyyy")),
                                fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    doc.expiryDate?.let {
                        Spacer(Modifier.height(10.dp))
                        ExpiryStamp(Expiry.label(LocalDate.ofEpochDay(it)), Expiry.state(LocalDate.ofEpochDay(it)))
                    }
                    Spacer(Modifier.height(12.dp))
                    DiamondRule()
                }
            }
            item {
                FolioToolbar(listOf(
                    Triple(Icons.Filled.Share, "Share PDF") { if (pages.isEmpty()) toast("Add pages first — there is nothing to export yet.") else { exportAction = "share"; showExport = true } },
                    Triple(Icons.Filled.Save, "Save PDF") { if (pages.isEmpty()) toast("Add pages first — there is nothing to export yet.") else { exportAction = "save"; showExport = true } },
                    Triple(Icons.Filled.Print, "Print") { if (pages.isEmpty()) toast("Add pages first — there is nothing to print yet.") else printPdf() },
                    Triple(Icons.Filled.Draw, "Sign") { when { pages.isEmpty() -> toast("Add pages first, then sign."); isPro -> showSign = true; else -> onPaywall() } },
                    Triple(Icons.Filled.TextFields, "OCR text") { showOcr = true },
                    Triple(Icons.Filled.DocumentScanner, "Scan pages") { onAddPages() },
                    Triple(Icons.Filled.FileUpload, "Import") { onImportPages() },
                    Triple(Icons.Filled.MergeType, "Merge") { showMerge = true },
                ))
            }
            item {
                Column {
                    Eyebrow("In the ledger", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    LedgerRow("Type", DocType.from(doc.type).label)
                    LedgerRow("Folder", doc.folder)
                    doc.total?.let { LedgerRow("Total found by OCR", it) }
                    doc.docDate?.let { LedgerRow("Document date", LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("MMM d, yyyy"))) }
                    doc.expiryDate?.let { LedgerRow("Renewal", LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("MMM d, yyyy"))) }
                    if (doc.tags.isNotBlank()) LedgerRow("Tags", doc.tags)
                    if (doc.signaturePage >= 0) LedgerRow("Signature", "Stamps on page ${doc.signaturePage + 1} at export")
                    if (doc.notes.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.height(IntrinsicSize.Min)) {
                            Box(Modifier.width(2.5.dp).fillMaxHeight().background(Archive.BrassBright))
                            Spacer(Modifier.width(12.dp))
                            Text(doc.notes, fontFamily = Serif, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                fontSize = 15.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (pages.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    FolioIllustration(Modifier.size(170.dp, 135.dp), dark = MaterialTheme.colorScheme.background == Archive.Night)
                    Spacer(Modifier.height(16.dp))
                    Text("No pages yet — this folio is a note.", fontFamily = Serif, fontSize = 20.sp)
                    TrustLine("Scan or import pages to fill it.", MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            itemsIndexed(pages, key = { _, p -> p.id }) { index, page ->
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("Page ${index + 1} of ${pages.size}", color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f))
                        if (page.redactions.isNotBlank()) Eyebrow("Redacted", color = Archive.Oxblood)
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth().padding(end = 3.dp, bottom = 3.dp)) {
                        Box(Modifier.matchParentSize().offset(x = 3.dp, y = 3.dp)
                            .background(if (MaterialTheme.colorScheme.background == Archive.Night) Archive.NightEdge else Archive.SheetEdge,
                                RoundedCornerShape(3.dp)))
                        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(3.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        var bmp by remember(page.id, page.rotation, page.filter) { mutableStateOf<android.graphics.Bitmap?>(null) }
                        LaunchedEffect(page.id, page.rotation, page.filter) {
                            bmp = withContext(Dispatchers.IO) { repo.loadBitmap(page, 1200) }
                        }
                        Box(Modifier.fillMaxWidth().aspectRatio(bmp?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: 0.78f).background(androidx.compose.ui.graphics.Color.White, RoundedCornerShape(10.dp))) {
                            bmp?.let {
                                Image(it.asImageBitmap(), "Page ${index + 1}", Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                            } ?: Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                            val rects = RedactRect.parseAll(page.redactions)
                            if (rects.isNotEmpty()) Canvas(Modifier.fillMaxSize()) {
                                rects.forEach { r -> drawRect(androidx.compose.ui.graphics.Color.Black,
                                    androidx.compose.ui.geometry.Offset(r.x * size.width, r.y * size.height),
                                    androidx.compose.ui.geometry.Size(r.w * size.width, r.h * size.height)) }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Eyebrow("Arrange", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                if (index > 0) scope.launch { repo.reorderPages(doc.id, PageOps.move(pages, index, index - 1)) }
                            }, enabled = index > 0) { Icon(Icons.Filled.ArrowUpward, "Move page up") }
                            IconButton(onClick = {
                                if (index < pages.lastIndex) scope.launch { repo.reorderPages(doc.id, PageOps.move(pages, index, index + 1)) }
                            }, enabled = index < pages.lastIndex) { Icon(Icons.Filled.ArrowDownward, "Move page down") }
                            IconButton(onClick = { scope.launch {
                                // Boxes rotate with the page so they stay over the same content.
                                val moved = RedactRect.parseAll(page.redactions).map { it.rotated90() }
                                repo.updatePage(page.copy(
                                    rotation = (page.rotation + 90) % 360,
                                    redactions = RedactRect.serializeAll(moved),
                                ))
                            } }) {
                                Icon(Icons.Filled.RotateRight, "Rotate page")
                            }
                            IconButton(onClick = {
                                val next = when (page.filter) { "COLOR" -> "ENHANCE"; "ENHANCE" -> "BW"; else -> "COLOR" }
                                scope.launch { repo.updatePage(page.copy(filter = next)); toast("Filter: $next") }
                            }) { Icon(Icons.Filled.Tune, "Cycle filter (color, enhance, black & white)") }
                            IconButton(onClick = { cropPage = page }) { Icon(Icons.Filled.Crop, "Crop page") }
                            IconButton(onClick = { if (isPro) redactPage = page else onPaywall() }) {
                                Icon(Icons.Filled.VisibilityOff, "Redact page (Pro)")
                            }
                            IconButton(onClick = {
                                if (!isPro && allDocs.size >= Entitlement.FREE_DOC_LIMIT) {
                                    toast("Free plan holds ${Entitlement.FREE_DOC_LIMIT} documents. Pro removes the limit.")
                                    onPaywall()
                                } else scope.launch {
                                    val newId = repo.splitDocument(doc, index)
                                    toast(if (newId != null) "Split into a new document." else "Nothing to split after this page.")
                                }
                            }) { Icon(Icons.Filled.ContentCut, "Split after this page") }
                            IconButton(onClick = { confirmDeletePage = page }) {
                                Icon(Icons.Filled.DeleteOutline, "Delete page")
                            }
                        }
                        if (page.ocrText.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Row(Modifier.height(IntrinsicSize.Min)) {
                                Box(Modifier.width(2.5.dp).fillMaxHeight().background(Archive.BrassBright))
                                Spacer(Modifier.width(12.dp))
                                Text("“" + page.ocrText.replace("\n", " ").take(140) + "…”",
                                    fontFamily = Serif, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                    fontSize = 13.5.sp, lineHeight = 19.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                            }
                        }
                    }
                        }
                    }
                }
            }
        }
    }

    if (showEdit) EditDocDialog(doc, onDismiss = { showEdit = false }) { updated ->
        val firstExpiry = doc.expiryDate == null && updated.expiryDate != null && !hasExpiryReminder
        scope.launch { repo.updateDocument(updated) }; showEdit = false
        // Ask only now, after the first expiry date exists — never on launch.
        if (firstExpiry) showReminderPrompt = true
    }
    if (showReminderPrompt) AlertDialog(
        onDismissRequest = { showReminderPrompt = false },
        title = { Text("Remind you before it expires?") },
        text = { Text("One quiet reminder on this phone. Nothing leaves the device.") },
        confirmButton = {
            Button(onClick = {
                showReminderPrompt = false
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }) { Text("Turn on reminders") }
        },
        dismissButton = { TextButton(onClick = { showReminderPrompt = false }) { Text("Not now") } },
    )
    if (showExport) AlertDialog(
        onDismissRequest = { showExport = false },
        title = { Text("Export PDF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Page size", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PageSize.entries.forEach { s -> FilterChip(selected = pageSize == s, onClick = { pageSize = s }, label = { Text(s.label) }) }
                }
                Text("Quality", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PdfQuality.entries.forEach { q -> FilterChip(selected = quality == q, onClick = { quality = q }, label = { Text(q.label) }) }
                }
                Text("Redactions and signature are burned into the exported file. Export is always free.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            Button(onClick = {
                showExport = false
                if (exportAction == "share") sharePdf()
                else saveLauncher.launch(doc.title.ifBlank { "document" } + ".pdf")
            }) { Text(if (exportAction == "share") "Share" else "Save") }
        },
        dismissButton = { TextButton(onClick = { showExport = false }) { Text("Cancel") } },
    )
    if (showOcr) AlertDialog(
        onDismissRequest = { showOcr = false }, title = { Text("Recognized text") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val text = pages.joinToString("\n\n— page break —\n\n") { it.ocrText.ifBlank { "(no text recognized)" } }
                Text(text.ifBlank { "No text yet. OCR runs automatically after scanning (Latin script)." })
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = {
                    scope.launch {
                        toast("Re-reading text on-device…")
                        runCatching { repo.ocrDocument(doc) }
                        toast("OCR updated.")
                    }
                }) { Text("Re-run OCR") }
                Button(onClick = { showOcr = false }) { Text("Done") }
            }
        },
    )
    if (showSign) AlertDialog(
        onDismissRequest = { showSign = false }, title = { Text("Sign this document") },
        text = {
            SignaturePad(
                onSave = { strokes ->
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            val bmp = renderSignature(strokes)
                            FileOutputStream(repo.signatureFile(doc.id)).use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                        }
                        repo.updateDocument(doc.copy(signaturePage = pages.lastIndex.coerceAtLeast(0)))
                        toast("Signature saved — it stamps on the last page when you export.")
                    }
                    showSign = false
                },
                onCancel = { showSign = false },
            )
        },
        confirmButton = {},
    )
    redactPage?.let { page ->
        var bmp by remember(page.id) { mutableStateOf<android.graphics.Bitmap?>(null) }
        LaunchedEffect(page.id) { bmp = withContext(Dispatchers.IO) { repo.loadBitmap(page, 1200) } }
        AlertDialog(
            onDismissRequest = { redactPage = null }, title = { Text("Redact page") },
            text = {
                RedactEditor(bmp, RedactRect.parseAll(page.redactions),
                    onSave = { rects ->
                        scope.launch { repo.updatePage(page.copy(redactions = RedactRect.serializeAll(rects))) }
                        redactPage = null; toast("Redactions saved. They burn into exported PDFs.")
                    },
                    onCancel = { redactPage = null })
            },
            confirmButton = {},
        )
    }
    cropPage?.let { page ->
        var inset by remember(page.id) { mutableFloatStateOf(0.05f) }
        AlertDialog(
            onDismissRequest = { cropPage = null }, title = { Text("Crop page edges") },
            text = {
                Column {
                    Text("Trim ${(inset * 100).toInt()}% from every edge. This rewrites the page image.")
                    Slider(value = inset, onValueChange = { inset = it }, valueRange = 0f..0.4f)
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch { repo.cropPage(page, inset, inset, inset, inset); toast("Page cropped.") }
                    cropPage = null
                }) { Text("Crop") }
            },
            dismissButton = { TextButton(onClick = { cropPage = null }) { Text("Cancel") } },
        )
    }
    if (showMerge) AlertDialog(
        onDismissRequest = { showMerge = false }, title = { Text("Merge another document into this one") },
        text = {
            LazyColumn {
                itemsIndexed(allDocs.filter { it.id != doc.id }) { _, other ->
                    ListItem(headlineContent = { Text(other.title) },
                        supportingContent = { Text(DocType.from(other.type).label + " · " + other.folder) },
                        modifier = Modifier.clickable {
                            scope.launch { repo.mergeDocuments(doc.id, other.id); toast("Merged “${other.title}”.") }
                            showMerge = false
                        })
                }
            }
        },
        confirmButton = { TextButton(onClick = { showMerge = false }) { Text("Cancel") } },
    )
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false }, title = { Text("Delete this document?") },
        text = { Text("“${doc.title}” and its ${pages.size} page(s) will be permanently deleted from this phone. Exported PDFs and backups are not affected.") },
        confirmButton = {
            Button(onClick = { scope.launch { repo.deleteDocument(doc) }; onBack() },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("Delete") }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep") } },
    )
    confirmDeletePage?.let { page ->
        AlertDialog(
            onDismissRequest = { confirmDeletePage = null }, title = { Text("Delete this page?") },
            text = { Text("The page image will be permanently deleted from this phone. This cannot be undone.") },
            confirmButton = {
                Button(onClick = { scope.launch { repo.deletePage(page) }; confirmDeletePage = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("Delete page") }
            },
            dismissButton = { TextButton(onClick = { confirmDeletePage = null }) { Text("Keep") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditDocDialog(doc: DocumentEntity, onDismiss: () -> Unit, onSave: (DocumentEntity) -> Unit) {
    var title by remember { mutableStateOf(doc.title) }
    var type by remember { mutableStateOf(DocType.from(doc.type)) }
    var folder by remember { mutableStateOf(doc.folder) }
    var tags by remember { mutableStateOf(doc.tags) }
    var total by remember { mutableStateOf(doc.total ?: "") }
    var notes by remember { mutableStateOf(doc.notes) }
    var expiry by remember { mutableStateOf(doc.expiryDate?.let(LocalDate::ofEpochDay)) }
    var showDatePicker by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text("Document details") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth())
                Text("Type", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    DocType.entries.forEach { t -> FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) }) }
                }
                OutlinedTextField(folder, { folder = it }, label = { Text("Folder") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(tags, { tags = it }, label = { Text("Tags (comma-separated)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(total, { total = it }, label = { Text("Total / amount") }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Expiry / renewal date", fontWeight = FontWeight.SemiBold)
                        Text(expiry?.format(DateTimeFormatter.ofPattern("MMM d, yyyy")) ?: "Not set",
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { showDatePicker = true }) { Text("Set") }
                    if (expiry != null) TextButton(onClick = { expiry = null }) { Text("Clear") }
                }
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(doc.copy(title = title.ifBlank { doc.title }, type = type.name,
                    folder = folder.ifBlank { "Inbox" }, tags = tags, total = total.ifBlank { null },
                    notes = notes, expiryDate = expiry?.toEpochDay()))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = expiry?.toEpochDay()?.times(86_400_000L)
                ?: LocalDate.now().plusYears(1).toEpochDay() * 86_400_000L,
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                Button(onClick = {
                    state.selectedDateMillis?.let { expiry = LocalDate.ofEpochDay(it / 86_400_000L) }
                    showDatePicker = false
                }) { Text("Set date") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun LedgerRow(label: String, value: String) {
    Column {
        Row(Modifier.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(value, fontFamily = Serif, fontSize = 16.sp)
        }
        Hairline()
    }
}
