package com.singhsec.scanvault.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.singhsec.scanvault.billing.OfferUi
import com.singhsec.scanvault.core.DocType
import com.singhsec.scanvault.core.ExpiryState

val DeepGreen = Color(0xFF0E3B2E)
val Mint = Color(0xFF2FBF8F)
val Paper = Color(0xFFF7F5EF)

@Composable
fun FolioTheme(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) darkColorScheme(
        primary = Mint, onPrimary = Color(0xFF06231A), background = Color(0xFF101613),
        surface = Color(0xFF1A211D), onSurface = Color(0xFFE8EDE9), surfaceVariant = Color(0xFF243029),
        onSurfaceVariant = Color(0xFFB9C6BE), primaryContainer = Color(0xFF14532D),
        onPrimaryContainer = Color(0xFFD9EDE4), secondaryContainer = Color(0xFF243029),
        onSecondaryContainer = Color(0xFFE8EDE9), tertiaryContainer = Color(0xFF243029),
        onTertiaryContainer = Color(0xFFE8EDE9),
    ) else lightColorScheme(
        primary = DeepGreen, onPrimary = Color.White, secondary = Mint,
        background = Paper, surface = Color.White, onSurface = Color(0xFF17211C),
        surfaceVariant = Color(0xFFE7EFE9), onSurfaceVariant = Color(0xFF44534A),
        primaryContainer = Color(0xFFDFF2E7), onPrimaryContainer = DeepGreen,
        secondaryContainer = Color(0xFFE7EFE9), onSecondaryContainer = Color(0xFF17211C),
        tertiaryContainer = Color(0xFFE7EFE9), onTertiaryContainer = Color(0xFF17211C),
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

data class UiDoc(
    val id: Long, val title: String, val type: DocType, val folder: String,
    val tags: List<String> = emptyList(), val favorite: Boolean = false,
    val expiryLabel: String? = null, val expiryState: ExpiryState = ExpiryState.NONE,
    val total: String? = null, val pageCount: Int = 1, val snippet: String = "",
    val dateLabel: String = "",
)

fun typeIcon(type: DocType): ImageVector = when (type) {
    DocType.RECEIPT -> Icons.Filled.Receipt
    DocType.ID -> Icons.Filled.Badge
    DocType.WARRANTY -> Icons.Filled.VerifiedUser
    DocType.CONTRACT -> Icons.Filled.Description
    DocType.MEDICAL -> Icons.Filled.MedicalServices
    DocType.TAX -> Icons.Filled.AccountBalance
    DocType.OTHER -> Icons.Filled.InsertDriveFile
}

@Composable
fun ExpiryChip(label: String, state: ExpiryState) {
    val (bg, fg) = when (state) {
        ExpiryState.EXPIRED, ExpiryState.URGENT -> Color(0xFFF9DEDC) to Color(0xFF8C1D18)
        ExpiryState.SOON -> Color(0xFFFFF0C2) to Color(0xFF6B5200)
        else -> Color(0xFFDFF2E7) to DeepGreen
    }
    Surface(color = bg, shape = RoundedCornerShape(50)) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Schedule, null, Modifier.size(13.dp), tint = fg)
            Spacer(Modifier.width(4.dp))
            Text(label, fontSize = 11.sp, color = fg, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun DocCard(doc: UiDoc, onClick: () -> Unit = {}, onFavorite: () -> Unit = {}) {
    Card(
        onClick = onClick, modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(1.dp),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) { Icon(typeIcon(doc.type), doc.type.label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(doc.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(doc.type.label, doc.folder, "${doc.pageCount} page${if (doc.pageCount == 1) "" else "s"}", doc.dateLabel)
                        .filter { it.isNotBlank() }.joinToString(" · "),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (doc.snippet.isNotBlank()) Text(doc.snippet, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    doc.expiryLabel?.let { ExpiryChip(it, doc.expiryState) }
                    doc.total?.let {
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(50)) {
                            Text(it, Modifier.padding(horizontal = 8.dp, vertical = 3.dp), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            IconButton(onClick = onFavorite) {
                Icon(if (doc.favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                    if (doc.favorite) "Remove favorite" else "Add favorite",
                    tint = if (doc.favorite) Color(0xFFF2A900) else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    docs: List<UiDoc>, query: String, onQuery: (String) -> Unit,
    folders: List<String>, selectedFolder: String?, onFolder: (String?) -> Unit,
    isPro: Boolean, docCount: Int,
    onDoc: (UiDoc) -> Unit = {}, onFavorite: (UiDoc) -> Unit = {},
    onScan: () -> Unit = {}, onImport: () -> Unit = {}, onCamera: () -> Unit = {},
    onExpiry: () -> Unit = {}, onSettings: () -> Unit = {}, onPaywall: () -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Column { Text("FolioVault", fontWeight = FontWeight.Bold); Text("On your phone. Nowhere else.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
                actions = {
                    IconButton(onClick = onExpiry) { Icon(Icons.Filled.Schedule, "Expiry dashboard") }
                    IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "Settings") }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onScan, containerColor = MaterialTheme.colorScheme.primary) {
                Icon(Icons.Filled.DocumentScanner, null); Spacer(Modifier.width(8.dp)); Text("Scan")
            }
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                OutlinedTextField(
                    value = query, onValueChange = onQuery, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(if (isPro) "Search titles and text inside scans" else "Search titles (Pro searches inside scans)") },
                    leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    FilterChip(selected = selectedFolder == null, onClick = { onFolder(null) }, label = { Text("All") })
                    folders.forEach { f -> FilterChip(selected = selectedFolder == f, onClick = { onFolder(f) }, label = { Text(f) }) }
                    FilterChip(selected = false, onClick = onImport, label = { Text("Import") },
                        leadingIcon = { Icon(Icons.Filled.FileUpload, null, Modifier.size(16.dp)) })
                    FilterChip(selected = false, onClick = onCamera, label = { Text("Camera") },
                        leadingIcon = { Icon(Icons.Filled.PhotoCamera, null, Modifier.size(16.dp)) })
                }
            }
            if (!isPro) item {
                Card(onClick = onPaywall, colors = CardDefaults.cardColors(containerColor = DeepGreen), shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.WorkspacePremium, null, tint = Mint)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Free plan · $docCount of 10 documents", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text("Pro unlocks unlimited documents, OCR search, expiry watch, sign & redact.", color = Color(0xFFD9EDE4), fontSize = 12.sp)
                        }
                        Icon(Icons.Filled.ChevronRight, null, tint = Color.White)
                    }
                }
            }
            if (docs.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.DocumentScanner, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(12.dp))
                    Text(when {
                        docCount == 0 -> "No documents yet"
                        query.isNotBlank() -> "Nothing matches “$query”"
                        else -> "Nothing in this folder yet"
                    }, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                    Text(if (docCount == 0)
                        "Scan a receipt, ID, warranty or contract.\nIt stays on this phone — no account, no cloud."
                    else "Try a different search or folder — your documents are still here.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                    if (docCount == 0) {
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = onScan) { Icon(Icons.Filled.DocumentScanner, null); Spacer(Modifier.width(8.dp)); Text("Scan your first document") }
                    }
                }
            }
            items(docs, key = { it.id }) { doc -> DocCard(doc, onClick = { onDoc(doc) }, onFavorite = { onFavorite(doc) }) }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
fun OnboardingScreen(onDone: () -> Unit = {}) {
    var page by remember { mutableIntStateOf(0) }
    val pages = listOf(
        Triple(Icons.Filled.DocumentScanner, "Paper in. PDF out.", "Scan receipts, IDs, warranties and contracts with automatic edge detection and cleanup."),
        Triple(Icons.Filled.Search, "Find it by what's inside", "On-device OCR reads every page, so searching “washer” finds the warranty (Pro) — no cloud, no account."),
        Triple(Icons.Filled.Schedule, "Never miss an expiry", "IDs, warranties and contracts get renewal reminders on your phone and watch."),
        Triple(Icons.Filled.Lock, "Private by design", "No ads, no analytics, no internet permission. Lock the vault with biometrics or a PIN. Export is always free."),
    )
    val (icon, title, body) = pages[page]
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(112.dp).clip(CircleShape).background(DeepGreen), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(54.dp), tint = Mint)
        }
        Spacer(Modifier.height(28.dp))
        Text(title, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text(body, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(32.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pages.indices.forEach { i ->
                Box(Modifier.size(if (i == page) 22.dp else 8.dp, 8.dp).clip(RoundedCornerShape(50))
                    .background(if (i == page) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant))
            }
        }
        Spacer(Modifier.height(28.dp))
        Button(onClick = { if (page < pages.lastIndex) page++ else onDone() }, Modifier.fillMaxWidth().height(54.dp)) {
            Text(if (page < pages.lastIndex) "Continue" else "Start scanning")
        }
        if (page < pages.lastIndex) TextButton(onClick = onDone) { Text("Skip") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpiryScreen(docs: List<UiDoc>, onBack: () -> Unit = {}, onDoc: (UiDoc) -> Unit = {}) {
    Scaffold(topBar = { TopAppBar(title = { Text("Expiry dashboard") },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") } }) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                val urgent = docs.count { it.expiryState == ExpiryState.URGENT || it.expiryState == ExpiryState.EXPIRED }
                Card(colors = CardDefaults.cardColors(containerColor = if (urgent > 0) Color(0xFFF9DEDC) else MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(when { urgent == 1 -> "1 needs attention now"; urgent > 1 -> "$urgent need attention now"; else -> "All clear" }, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("Reminders run on-device. Add expiry dates to IDs, warranties and contracts and FolioVault watches them for you.",
                            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (docs.isEmpty()) item { Text("No documents with expiry dates yet.", Modifier.padding(vertical = 32.dp)) }
            items(docs, key = { it.id }) { DocCard(it, onClick = { onDoc(it) }) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallScreen(
    offers: List<OfferUi>, isPro: Boolean,
    onBuy: (String) -> Unit = {}, onRestore: () -> Unit = {}, onBack: () -> Unit = {},
) {
    val shown = offers.ifEmpty {
        listOf(
            OfferUi("foliovault_pro_yearly", "Pro Yearly", "$24.99/year", "7-day free trial, then yearly. Cancel anytime in Google Play."),
            OfferUi("foliovault_pro_monthly", "Pro Monthly", "$4.99/month", "Billed monthly. Cancel anytime in Google Play."),
            OfferUi("foliovault_pro_lifetime", "Pro Lifetime", "$49.99", "One-time payment. Yours forever."),
        )
    }
    Scaffold(topBar = { TopAppBar(title = { Text("FolioVault Pro") },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") } }) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column {
                    Icon(Icons.Filled.WorkspacePremium, null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("Your paper, under control.", fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                    Text("Free keeps 10 documents with full scanning, export and encrypted backup — forever, no watermark. Pro removes the ceiling.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "Unlimited documents, folders and tags",
                        "OCR search inside every scan",
                        "Expiry dashboard + phone & watch reminders",
                        "Sign and redact before you share",
                        "Wear OS tile, watch-face complication and scan-later notes",
                    ).forEach { f ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, null, tint = Mint, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp)); Text(f)
                        }
                    }
                }
            }
            if (isPro) item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Verified, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp)); Text("Pro is active on this device. Thank you!", fontWeight = FontWeight.SemiBold)
                    }
                }
            } else items(shown) { offer ->
                Card(onClick = { onBuy(offer.productId) }, shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = if (offer.productId.contains("yearly")) DeepGreen else MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(offer.title, fontWeight = FontWeight.Bold,
                                color = if (offer.productId.contains("yearly")) Color.White else MaterialTheme.colorScheme.onSurface)
                            Text(offer.detail, fontSize = 12.sp,
                                color = if (offer.productId.contains("yearly")) Color(0xFFD9EDE4) else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(offer.price, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                            color = if (offer.productId.contains("yearly")) Mint else MaterialTheme.colorScheme.primary)
                    }
                }
            }
            item {
                TextButton(onClick = onRestore, Modifier.fillMaxWidth()) { Text("Restore purchases") }
                Text("Google Play shows the final price for your region before you confirm. Subscriptions renew automatically until cancelled in Google Play. Your documents, exports and backups are never locked, Pro or not.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun LockScreen(onPin: (String) -> Boolean = { false }, onBiometric: () -> Unit = {}, showBiometric: Boolean = true) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(88.dp).clip(CircleShape).background(DeepGreen), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Lock, null, Modifier.size(42.dp), tint = Mint)
        }
        Spacer(Modifier.height(20.dp))
        Text("Vault locked", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(if (error) "Wrong PIN. Try again." else "Enter your PIN to open FolioVault.",
            color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(4) { i ->
                Box(Modifier.size(16.dp).clip(CircleShape)
                    .background(if (i < pin.length) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                    .semantics { contentDescription = "PIN digit ${i + 1}" })
            }
        }
        Spacer(Modifier.height(24.dp))
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "⌫")).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                row.forEach { key ->
                    if (key.isEmpty()) Spacer(Modifier.size(72.dp))
                    else FilledTonalButton(
                        onClick = {
                            error = false
                            when (key) {
                                "⌫" -> pin = pin.dropLast(1)
                                else -> if (pin.length < 4) { pin += key; if (pin.length == 4) { if (!onPin(pin)) { error = true; pin = "" } } }
                            }
                        },
                        modifier = Modifier.size(72.dp), shape = CircleShape,
                        contentPadding = PaddingValues(0.dp),
                    ) { Text(key, fontSize = 22.sp) }
                }
            }
        }
        if (showBiometric) {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onBiometric) { Icon(Icons.Filled.Fingerprint, null); Spacer(Modifier.width(8.dp)); Text("Use biometrics") }
        }
    }
}

/** Fake-but-clearly-fictional document page used in previews/screenshots. */
@Composable
fun DemoPage(title: String, lines: List<String>, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(10.dp), colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(3.dp)) {
        Column(Modifier.padding(20.dp)) {
            Text(title, color = Color(0xFF17211C), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(3.dp).background(Mint))
            Spacer(Modifier.height(14.dp))
            lines.forEach { line ->
                Text(line, color = Color(0xFF3A453F), fontSize = 13.sp, modifier = Modifier.padding(vertical = 3.dp))
            }
            Spacer(Modifier.height(10.dp))
            Canvas(Modifier.fillMaxWidth().height(46.dp)) {
                val barW = size.width / 42f
                var x = 0f; var i = 0
                while (x < size.width) {
                    if (i % 3 != 0) drawRect(Color(0xFF17211C), Offset(x, 0f), androidx.compose.ui.geometry.Size(barW * 0.7f, size.height))
                    x += barW; i++
                }
            }
            Text("DEMO DOCUMENT — FICTIONAL", fontSize = 10.sp, color = Color(0xFF8A958E), modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailPreviewScreen(doc: UiDoc, onBack: () -> Unit = {}) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(doc.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") } },
            actions = { IconButton(onClick = {}) { Icon(Icons.Filled.Share, "Share PDF") } }) },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("Share PDF", "Print", "Sign", "Redact", "OCR text", "Add pages").forEach { label ->
                        AssistChip(onClick = {}, label = { Text(label) })
                    }
                }
            }
            item {
                DemoPage("Corner Grocery — Receipt", listOf(
                    "123 Demo Street", "Dec 20, 2026 · 6:42 PM", "", "Milk 1 gal        $4.50",
                    "Sourdough loaf    $6.25", "Eggs 12 ct        $5.99", "", "Subtotal         $16.74",
                    "Tax               $1.34", "TOTAL            $18.08",
                ), Modifier.fillMaxWidth().aspectRatio(0.78f))
            }
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Details", fontWeight = FontWeight.Bold)
                        Text("Type: ${doc.type.label} · Folder: ${doc.folder}")
                        doc.total?.let { Text("Total found by OCR: $it") }
                        doc.expiryLabel?.let { ExpiryChip(it, doc.expiryState) }
                        Text("OCR: “${doc.snippet}”", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun WatchPreviewScreen() {
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        Column(
            Modifier.size(300.dp).clip(CircleShape).background(Color(0xFF101613)).padding(36.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Filled.DocumentScanner, null, tint = Mint, modifier = Modifier.size(30.dp))
            Text("FolioVault", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(8.dp))
            Text("Driver license", color = Color.White, fontSize = 14.sp)
            Text("Expires in 12 days", color = Color(0xFFFFC24B), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text("Washer warranty\nExpires in 26 days", color = Color(0xFFB9C6BE), fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            Surface(color = DeepGreen, shape = RoundedCornerShape(50)) {
                Text("＋ Scan later", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
