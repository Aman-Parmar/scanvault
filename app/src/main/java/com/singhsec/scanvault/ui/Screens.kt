package com.singhsec.scanvault.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.singhsec.scanvault.billing.OfferUi
import com.singhsec.scanvault.core.DocType
import com.singhsec.scanvault.core.ExpiryState
import kotlinx.coroutines.delay

@Composable
fun FolioTheme(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) darkColorScheme(
        primary = Archive.BrassBright, onPrimary = Archive.Night,
        secondary = Archive.NightSoft, onSecondary = Archive.Night,
        background = Archive.Night, onBackground = Archive.NightInk,
        surface = Archive.NightSheet, onSurface = Archive.NightInk,
        surfaceVariant = Color(0xFF2A2519), onSurfaceVariant = Archive.NightSoft,
        primaryContainer = Color(0xFF3A2F16), onPrimaryContainer = Archive.BrassPale,
        secondaryContainer = Color(0xFF2A2519), onSecondaryContainer = Archive.NightInk,
        tertiaryContainer = Color(0xFF2A2519), onTertiaryContainer = Archive.NightInk,
        outline = Archive.NightFaint, outlineVariant = Archive.NightHairline,
        error = Color(0xFFD98A7A),
    ) else lightColorScheme(
        primary = Archive.Ink, onPrimary = Archive.Ivory,
        secondary = Archive.Brass, onSecondary = Color.White,
        background = Archive.Ivory, onBackground = Archive.Ink,
        surface = Archive.Sheet, onSurface = Archive.Ink,
        surfaceVariant = Color(0xFFECE2CC), onSurfaceVariant = Archive.InkSoft,
        primaryContainer = Archive.BrassPale, onPrimaryContainer = Archive.Ink,
        secondaryContainer = Color(0xFFECE2CC), onSecondaryContainer = Archive.Ink,
        tertiaryContainer = Color(0xFFECE2CC), onTertiaryContainer = Archive.Ink,
        outline = Archive.InkFaint, outlineVariant = Archive.Hairline,
        error = Archive.Oxblood,
    )
    MaterialTheme(
        colorScheme = scheme,
        typography = archiveTypography(),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(2.dp), small = RoundedCornerShape(4.dp),
            medium = RoundedCornerShape(6.dp), large = RoundedCornerShape(8.dp),
            extraLarge = RoundedCornerShape(12.dp),
        ),
        content = content,
    )
}

data class UiDoc(
    val id: Long, val title: String, val type: DocType, val folder: String,
    val tags: List<String> = emptyList(), val favorite: Boolean = false,
    val expiryLabel: String? = null, val expiryState: ExpiryState = ExpiryState.NONE,
    val total: String? = null, val pageCount: Int = 1, val snippet: String = "",
    val dateLabel: String = "",
    val expiryDays: Long? = null, val expiryDateLabel: String = "",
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

/** Kept name for callers; now rendered as an inked expiry stamp, not a chip. */
@Composable
fun ExpiryChip(label: String, state: ExpiryState) = ExpiryStamp(label, state)

/**
 * A document as a paper sheet in the archive: layered page edges, a type-coded
 * spine tab down the left, serif title, stamped expiry.
 */
@Composable
fun DocCard(
    doc: UiDoc, query: String = "",
    onClick: () -> Unit = {}, onFavorite: () -> Unit = {},
) {
    val dark = MaterialTheme.colorScheme.background == Archive.Night
    val edge = if (dark) Archive.NightEdge else Archive.SheetEdge
    Box(Modifier.fillMaxWidth().padding(end = 3.dp, bottom = 3.dp)) {
        // Page edges peeking out behind the sheet
        Box(Modifier.matchParentSize().offset(x = 3.dp, y = 3.dp)
            .background(edge, RoundedCornerShape(4.dp)))
        Box(Modifier.matchParentSize().offset(x = 1.5.dp, y = 1.5.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp)))
        Surface(
            onClick = onClick, modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(4.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(Modifier.height(IntrinsicSize.Min)) {
                // Spine tab, colour-coded by document type
                Box(Modifier.width(7.dp).fillMaxHeight().background(Archive.spine(doc.type)))
                Column(Modifier.weight(1f).padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("${doc.type.label} · ${doc.folder}", color = Archive.spine(doc.type, dark),
                            modifier = Modifier.weight(1f))
                        IconButton(onClick = onFavorite, modifier = Modifier.size(40.dp)) {
                            Icon(
                                if (doc.favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                                if (doc.favorite) "Remove favorite" else "Add favorite",
                                tint = if (doc.favorite) Archive.BrassBright else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                    Text(doc.title, fontFamily = Serif, fontSize = 20.sp, lineHeight = 24.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (doc.snippet.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        HighlightedText(
                            doc.snippet, query,
                            style = TextStyle(fontFamily = Serif, fontStyle = FontStyle.Italic, fontSize = 13.5.sp, lineHeight = 18.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            listOf("${doc.pageCount} page${if (doc.pageCount == 1) "" else "s"}", doc.dateLabel)
                                .filter { it.isNotBlank() }.joinToString("  ·  "),
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            modifier = Modifier.weight(1f),
                        )
                        doc.total?.let {
                            Text(it, fontFamily = Serif, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                                style = TextStyle(fontFeatureSettings = "tnum"))
                        }
                    }
                    doc.expiryLabel?.let {
                        Spacer(Modifier.height(9.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ExpiryStamp(it, doc.expiryState)
                            if (doc.expiryDateLabel.isNotBlank()) {
                                Spacer(Modifier.width(10.dp))
                                Text(doc.expiryDateLabel, fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = TextStyle(fontFeatureSettings = "tnum"))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The ceremonial scan dock: ink bar, brass scan medallion at its centre. */
@Composable
private fun ScanDock(onScan: () -> Unit, onImport: () -> Unit, onCamera: () -> Unit) {
    val dark = MaterialTheme.colorScheme.background == Archive.Night
    Surface(color = if (dark) Color(0xFF1E1A12) else Archive.Ink) {
        Column {
            Box(Modifier.fillMaxWidth().height(1.5.dp).background(Archive.BrassBright.copy(alpha = 0.8f)))
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DockAction(Icons.Filled.FileUpload, "Import", Modifier.weight(1f), onImport)
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1.2f)) {
                    var pressed by remember { mutableStateOf(false) }
                    LaunchedEffect(pressed) { if (pressed) { delay(180); pressed = false } }
                    val scale by animateFloatAsState(if (pressed) 0.93f else 1f, tween(140), label = "scanPress")
                    Box(
                        Modifier.size(62.dp).offset(y = (-14).dp)
                            .graphicsLayer { scaleX = scale; scaleY = scale }
                            .clip(CircleShape).background(Archive.BrassBright)
                            .border(2.dp, Archive.Brass, CircleShape)
                            .clickable { pressed = true; onScan() }
                            .semantics { contentDescription = "Scan a document" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.DocumentScanner, null, tint = Archive.Ink, modifier = Modifier.size(30.dp))
                    }
                    Text("SCAN", color = Archive.BrassBright, fontSize = 11.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 2.5.sp,
                        modifier = Modifier.offset(y = (-8).dp))
                }
                DockAction(Icons.Filled.PhotoCamera, "Camera", Modifier.weight(1f), onCamera)
            }
        }
    }
}

@Composable
private fun DockAction(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.heightIn(min = 52.dp).clickable(onClick = onClick)
            .semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = Archive.BrassPale, modifier = Modifier.size(23.dp))
        Spacer(Modifier.height(3.dp))
        Text(label.uppercase(), color = Archive.BrassPale, fontSize = 10.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
    }
}

/** Folder index tabs — text with a brass underline, like a filing-cabinet divider. */
@Composable
private fun FolderTabs(folders: List<String>, selected: String?, onFolder: (String?) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
        (listOf<String?>(null) + folders).forEach { folder ->
            val isSelected = selected == folder
            Column(
                Modifier.heightIn(min = 48.dp).clickable { onFolder(folder) }
                    .semantics { contentDescription = "Folder ${folder ?: "All"}" },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,
            ) {
                Text(
                    (folder ?: "All").uppercase(),
                    fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp,
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                )
                Spacer(Modifier.height(6.dp))
                Box(Modifier.width(if (isSelected) 30.dp else 0.dp).height(2.5.dp)
                    .background(Archive.BrassBright))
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
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { ScanDock(onScan, onImport, onCamera) },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(Modifier.statusBarsPadding().padding(top = 10.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Eyebrow("The private archive")
                            Spacer(Modifier.height(4.dp))
                            Text("FolioVault", fontFamily = Serif, fontSize = 40.sp, lineHeight = 42.sp)
                            TrustLine("Your documents, only on this phone.",
                                MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = onExpiry, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Schedule, "Expiry ledger", tint = Archive.Brass)
                        }
                        IconButton(onClick = onSettings, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Settings, "Settings", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    DiamondRule()
                }
            }
            item {
                OutlinedTextField(
                    value = query, onValueChange = onQuery, modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            if (isPro) "Search titles and text in scans"
                            else "Search titles · Pro searches scans",
                            fontFamily = Serif, fontStyle = FontStyle.Italic, fontSize = 15.sp,
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.Search, null, tint = Archive.Brass) },
                    trailingIcon = if (query.isNotEmpty()) {
                        { IconButton(onClick = { onQuery("") }) { Icon(Icons.Filled.Close, "Clear search") } }
                    } else null,
                    singleLine = true, shape = RoundedCornerShape(4.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = Archive.Brass,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                )
            }
            item { FolderTabs(folders, selectedFolder, onFolder) }
            if (!isPro) item {
                Column(Modifier.fillMaxWidth().clickable(onClick = onPaywall)
                    .semantics { contentDescription = "Free plan, $docCount of 10 documents. View Pro." }) {
                    Hairline()
                    Row(Modifier.padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Eyebrow("Free archive · $docCount of 10")
                            Spacer(Modifier.height(5.dp))
                            // Ledger progress: brass portion of a hairline
                            Box(Modifier.fillMaxWidth(0.72f).height(2.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant)) {
                                Box(Modifier.fillMaxWidth((docCount / 10f).coerceIn(0f, 1f)).height(2.dp)
                                    .background(Archive.BrassBright))
                            }
                            Spacer(Modifier.height(5.dp))
                            Text("Unlimited folios · OCR search · expiry watch",
                                fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("PRO", color = Archive.Brass, fontWeight = FontWeight.Bold,
                            fontSize = 13.sp, letterSpacing = 2.sp)
                        Icon(Icons.Filled.ChevronRight, null, tint = Archive.Brass, modifier = Modifier.size(20.dp))
                    }
                    Hairline()
                }
            }
            if (docs.isNotEmpty()) item {
                Row(verticalAlignment = Alignment.Bottom) {
                    Eyebrow(if (query.isNotBlank()) "Found in the archive" else "In the archive",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text("${docs.size}", fontFamily = Serif, fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = TextStyle(fontFeatureSettings = "tnum"))
                }
            }
            if (docs.isEmpty()) item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    FolioIllustration(Modifier.size(190.dp, 150.dp),
                        dark = MaterialTheme.colorScheme.background == Archive.Night)
                    Spacer(Modifier.height(20.dp))
                    Text(
                        when {
                            docCount == 0 -> "An empty archive,\nready for its first folio."
                            query.isNotBlank() -> "Nothing in the archive\nmatches “$query”."
                            else -> "This drawer is empty."
                        },
                        fontFamily = Serif, fontSize = 24.sp, lineHeight = 30.sp, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(10.dp))
                    TrustLine(
                        if (docCount == 0) "No account. No cloud."
                        else "Try another search or drawer.",
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (docCount == 0) {
                        Spacer(Modifier.height(20.dp))
                        Button(onClick = onScan, modifier = Modifier.height(52.dp),
                            shape = RoundedCornerShape(4.dp)) {
                            Icon(Icons.Filled.DocumentScanner, null, tint = Archive.BrassBright)
                            Spacer(Modifier.width(9.dp)); Text("Scan your first document")
                        }
                    }
                }
            }
            items(docs, key = { it.id }) { doc ->
                Box(Modifier.animateItem()) {
                    DocCard(doc, query = query, onClick = { onDoc(doc) }, onFavorite = { onFavorite(doc) })
                }
            }
            item { Spacer(Modifier.height(18.dp)) }
        }
    }
}

/** One screen. Skip always visible; first scan is one tap away. */
@Composable
fun OnboardingScreen(onDone: () -> Unit = {}, onScan: () -> Unit = onDone) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 28.dp).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Eyebrow("FolioVault", modifier = Modifier.weight(1f))
            TextButton(onClick = onDone) {
                Text("Skip", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            VaultDial(Modifier.size(190.dp))
        }
        Spacer(Modifier.height(34.dp))
        Text("Scan. Search.\nLocked.", fontFamily = Serif, fontSize = 38.sp, lineHeight = 42.sp)
        Spacer(Modifier.height(12.dp))
        TrustLine("No account. No cloud. Only on this phone.",
            MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1.2f))
        Button(
            onClick = onScan,
            Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(4.dp),
        ) {
            Icon(Icons.Filled.DocumentScanner, null, tint = Archive.BrassBright)
            Spacer(Modifier.width(10.dp)); Text("Scan your first document")
        }
        Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.Center) {
            TextButton(onClick = onDone) {
                Text("Open the archive", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

/** Expiry as a calm ledger: big tabular day counts, soonest first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpiryScreen(docs: List<UiDoc>, onBack: () -> Unit = {}, onDoc: (UiDoc) -> Unit = {}) {
    val urgent = docs.count { it.expiryState == ExpiryState.URGENT || it.expiryState == ExpiryState.EXPIRED }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Eyebrow("Expiry ledger") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        ) {
            item {
                Text(
                    when { urgent == 1 -> "One needs\nattention."; urgent > 1 -> "$urgent need\nattention."; else -> "All is in\norder." },
                    fontFamily = Serif, fontSize = 36.sp, lineHeight = 40.sp,
                )
                Spacer(Modifier.height(10.dp))
                TrustLine(
                    "Stamp a date. The archive watches it.",
                    MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                DiamondRule()
                Spacer(Modifier.height(6.dp))
            }
            if (docs.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    FolioIllustration(Modifier.size(170.dp, 135.dp),
                        dark = MaterialTheme.colorScheme.background == Archive.Night)
                    Spacer(Modifier.height(16.dp))
                    Text("No dated folios yet.", fontFamily = Serif, fontSize = 21.sp)
                    TrustLine("Add an expiry date to enter it here.",
                        MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(docs, key = { it.id }) { doc ->
                Column(Modifier.animateItem()) {
                    Row(
                        Modifier.fillMaxWidth().clickable { onDoc(doc) }.padding(vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.width(76.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            val days = doc.expiryDays
                            Text(
                                when { days == null -> "—"; days < 0 -> "${-days}"; else -> "$days" },
                                fontFamily = Serif, fontSize = 34.sp, lineHeight = 36.sp,
                                color = Archive.stampColor(doc.expiryState,
                                    MaterialTheme.colorScheme.background == Archive.Night),
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                            Text(
                                when { days == null -> ""; days < 0 -> "DAYS AGO"; days == 0L -> "TODAY"; days == 1L -> "DAY"; else -> "DAYS" },
                                fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box(Modifier.width(5.dp).height(52.dp).background(Archive.spine(doc.type)))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Eyebrow("${doc.type.label} · ${doc.folder}", color = Archive.spine(doc.type, MaterialTheme.colorScheme.background == Archive.Night))
                            Spacer(Modifier.height(2.dp))
                            Text(doc.title, fontFamily = Serif, fontSize = 19.sp, lineHeight = 23.sp,
                                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (doc.expiryDateLabel.isNotBlank()) Text(
                                doc.expiryDateLabel, fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                    Hairline()
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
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
            OfferUi("foliovault_pro_yearly", "Pro Yearly", "$24.99/year",
                "7-day free trial, then yearly. Cancel anytime in Google Play.",
                perMonth = "$2.08/month, billed yearly", hasTrial = true),
            OfferUi("foliovault_pro_monthly", "Pro Monthly", "$4.99/month",
                "Billed monthly. Cancel anytime in Google Play."),
            OfferUi("foliovault_pro_lifetime", "Pro Lifetime", "$49.99",
                "One-time payment. Yours forever."),
        )
    }
    // Annual preselected; tapping a plan selects it, the button buys.
    var selectedId by remember(shown) {
        mutableStateOf(shown.firstOrNull { it.productId.contains("yearly") }?.productId
            ?: shown.firstOrNull()?.productId ?: "")
    }
    val selected = shown.firstOrNull { it.productId == selectedId } ?: shown.firstOrNull()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Eyebrow("FolioVault Pro") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") } },
                actions = { IconButton(onClick = onBack) { Icon(Icons.Filled.Close, "Close") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column {
                    Text("The whole archive,\nwithout a ceiling.", fontFamily = Serif,
                        fontSize = 34.sp, lineHeight = 39.sp)
                    Spacer(Modifier.height(12.dp))
                    TrustLine(
                        "10 documents free, full scanning, no watermark. Pro removes the ceiling.",
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    DiamondRule()
                }
            }
            item {
                Column {
                    listOf(
                        "Unlimited documents, folders and tags",
                        "OCR search inside every scan",
                        "Expiry ledger, with phone & watch reminders",
                        "Sign and redact before you share",
                        "Wear OS tile, complication and scan-later notes",
                    ).forEach { feature ->
                        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Canvas(Modifier.size(8.dp)) {
                                val p = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(size.width / 2, 0f); lineTo(size.width, size.height / 2)
                                    lineTo(size.width / 2, size.height); lineTo(0f, size.height / 2); close()
                                }
                                drawPath(p, Archive.BrassBright)
                            }
                            Spacer(Modifier.width(14.dp))
                            Text(feature, fontFamily = Serif, fontSize = 16.5.sp, lineHeight = 21.sp)
                        }
                        Hairline()
                    }
                }
            }
            if (isPro) item {
                Surface(color = Archive.Ink, shape = RoundedCornerShape(4.dp)) {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Verified, null, tint = Archive.BrassBright)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Pro is active on this device.", fontFamily = Serif,
                                fontSize = 18.sp, color = Archive.Ivory)
                            Text("The archive is yours. Thank you.", fontSize = 13.sp, color = Archive.BrassPale)
                        }
                    }
                }
            } else {
                items(shown) { offer ->
                    val isSelected = offer.productId == selectedId
                    val featured = offer.productId.contains("yearly")
                    Surface(
                        onClick = { selectedId = offer.productId }, shape = RoundedCornerShape(4.dp),
                        color = if (featured) Archive.Ink else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            if (isSelected) 2.dp else 1.dp,
                            if (isSelected) Archive.BrassBright else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.semantics {
                            contentDescription = "${offer.title}, ${offer.price}" +
                                if (isSelected) ", selected" else ""
                        },
                    ) {
                        Row(Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = isSelected, onClick = { selectedId = offer.productId },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = Archive.BrassBright,
                                    unselectedColor = if (featured) Archive.BrassPale
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                            Column(Modifier.weight(1f)) {
                                if (featured) Eyebrow("Best value", color = Archive.BrassBright)
                                Text(offer.title, fontFamily = Serif, fontSize = 20.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (featured) Archive.Ivory else MaterialTheme.colorScheme.onSurface)
                                if (offer.perMonth.isNotBlank()) Text(
                                    offer.perMonth, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                    color = if (featured) Archive.BrassBright else Archive.Brass,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                                Text(offer.detail, fontSize = 12.5.sp, lineHeight = 17.sp,
                                    color = if (featured) Archive.BrassPale
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(offer.price, fontFamily = Serif, fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (featured) Archive.BrassBright else Archive.Brass,
                                style = TextStyle(fontFeatureSettings = "tnum"), textAlign = TextAlign.End)
                        }
                    }
                }
                if (selected?.hasTrial == true) item {
                    Column {
                        Eyebrow("How the trial runs", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(10.dp))
                        listOf(
                            "Today" to "Trial starts. Nothing charged.",
                            "Day 7" to "${selected.price} unless you cancel in Google Play first.",
                        ).forEach { (whenLabel, what) ->
                            Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                Canvas(Modifier.size(9.dp)) {
                                    val p = androidx.compose.ui.graphics.Path().apply {
                                        moveTo(size.width / 2, 0f); lineTo(size.width, size.height / 2)
                                        lineTo(size.width / 2, size.height); lineTo(0f, size.height / 2); close()
                                    }
                                    drawPath(p, Archive.BrassBright)
                                }
                                Spacer(Modifier.width(14.dp))
                                Text(whenLabel, fontFamily = Serif, fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp, modifier = Modifier.width(72.dp))
                                Text(what, fontSize = 14.sp, lineHeight = 19.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f))
                            }
                        }
                        Hairline()
                    }
                }
                item {
                    Column {
                        Button(
                            onClick = { selected?.let { onBuy(it.productId) } },
                            enabled = selected != null,
                            modifier = Modifier.fillMaxWidth().height(58.dp),
                            shape = RoundedCornerShape(4.dp),
                        ) {
                            Text(
                                when {
                                    selected?.hasTrial == true -> "Start 7-day free trial"
                                    selected?.productId?.contains("lifetime") == true -> "Buy lifetime"
                                    else -> "Subscribe"
                                },
                                fontSize = 16.sp, fontWeight = FontWeight.Bold,
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = onRestore) {
                                Text("Restore purchases", color = Archive.Brass, letterSpacing = 1.sp)
                            }
                            TextButton(onClick = onBack) {
                                Text("Not now", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "Google Play shows the final price for your region before you confirm. Subscriptions renew automatically until cancelled in Google Play. Your documents, exports and backups are never locked, Pro or not.",
                    fontSize = 11.5.sp, lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/** The vault door: deep ink, brass dial, serif keypad. Biometric-first. */
@Composable
fun LockScreen(onPin: (String) -> Boolean = { false }, onBiometric: () -> Unit = {}, showBiometric: Boolean = true) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var shake by remember { mutableStateOf(0) }
    val shakeX by animateFloatAsState(if (shake % 2 == 1) 10f else 0f, tween(70), label = "pinShake")
    LaunchedEffect(showBiometric) { if (showBiometric) onBiometric() }
    Column(
        Modifier.fillMaxSize().background(Archive.Night)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp).statusBarsPadding().navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(20.dp))
        Eyebrow("FolioVault", color = Archive.BrassBright)
        Spacer(Modifier.height(12.dp))
        VaultDial(Modifier.size(104.dp))
        Spacer(Modifier.height(14.dp))
        Text("The vault is locked.", fontFamily = Serif, fontSize = 27.sp, color = Archive.NightInk)
        Spacer(Modifier.height(6.dp))
        TrustLine(
            if (error) "That PIN didn't open it. Try again."
            else "Your documents are on this phone, and nowhere else.",
            if (error) Color(0xFFD98A7A) else Archive.NightSoft,
        )
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.graphicsLayer { translationX = shakeX },
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            repeat(4) { i ->
                Canvas(Modifier.size(13.dp).semantics { contentDescription = "PIN digit ${i + 1}" }) {
                    val p = androidx.compose.ui.graphics.Path().apply {
                        moveTo(size.width / 2, 0f); lineTo(size.width, size.height / 2)
                        lineTo(size.width / 2, size.height); lineTo(0f, size.height / 2); close()
                    }
                    if (i < pin.length) drawPath(p, Archive.BrassBright)
                    else drawPath(p, Archive.NightFaint, style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "⌫")).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(vertical = 5.dp)) {
                row.forEach { key ->
                    if (key.isEmpty()) Spacer(Modifier.size(56.dp))
                    else Box(
                        Modifier.size(56.dp).clip(CircleShape)
                            .border(1.dp, Archive.BrassBright.copy(alpha = 0.45f), CircleShape)
                            .clickable {
                                error = false
                                when (key) {
                                    "⌫" -> pin = pin.dropLast(1)
                                    else -> if (pin.length < 4) {
                                        pin += key
                                        if (pin.length == 4 && !onPin(pin)) { error = true; pin = ""; shake++ }
                                    }
                                }
                            }
                            .semantics { contentDescription = if (key == "⌫") "Delete digit" else "Digit $key" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(key, fontFamily = Serif, fontSize = 24.sp, color = Archive.NightInk)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (showBiometric) OutlinedButton(
            onClick = onBiometric,
            border = BorderStroke(1.dp, Archive.BrassBright.copy(alpha = 0.7f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Archive.BrassBright),
            shape = RoundedCornerShape(4.dp), modifier = Modifier.height(50.dp),
        ) {
            Icon(Icons.Filled.Fingerprint, null)
            Spacer(Modifier.width(9.dp)); Text("Unlock with biometrics")
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Fake-but-clearly-fictional document page used in previews/screenshots. */
@Composable
fun DemoPage(title: String, lines: List<String>, modifier: Modifier = Modifier, eyebrow: String = "Receipt · Receipts") {
    Box(modifier.padding(end = 3.dp, bottom = 3.dp)) {
        Box(Modifier.matchParentSize().offset(x = 3.dp, y = 3.dp)
            .background(Archive.SheetEdge, RoundedCornerShape(3.dp)))
        Surface(
            color = Color(0xFFFFFCF4), shape = RoundedCornerShape(3.dp),
            border = BorderStroke(1.dp, Archive.Hairline), modifier = Modifier.fillMaxSize(),
        ) {
            Column(Modifier.padding(22.dp)) {
                Eyebrow(eyebrow)
                Spacer(Modifier.height(6.dp))
                Text(title, color = Archive.Ink, fontFamily = Serif,
                    fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
                Spacer(Modifier.height(10.dp))
                DiamondRule()
                Spacer(Modifier.height(14.dp))
                lines.forEach { line ->
                    Text(line, color = Archive.InkSoft, fontFamily = Serif, fontSize = 14.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.padding(vertical = 3.5.dp))
                }
                Spacer(Modifier.height(12.dp))
                Canvas(Modifier.fillMaxWidth().height(42.dp)) {
                    val barW = size.width / 42f
                    var x = 0f; var i = 0
                    while (x < size.width) {
                        if (i % 3 != 0) drawRect(Archive.Ink, Offset(x, 0f),
                            androidx.compose.ui.geometry.Size(barW * 0.7f, size.height))
                        x += barW; i++
                    }
                }
                Text("DEMO DOCUMENT — FICTIONAL", fontSize = 9.5.sp, letterSpacing = 1.6.sp,
                    color = Archive.InkFaint, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailPreviewScreen(doc: UiDoc, onBack: () -> Unit = {}) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Eyebrow("${doc.type.label} · ${doc.folder}") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") } },
                actions = { IconButton(onClick = {}) { Icon(Icons.Filled.Share, "Share PDF") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column {
                    Text(doc.title, fontFamily = Serif, fontSize = 30.sp, lineHeight = 34.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${doc.pageCount} page${if (doc.pageCount == 1) "" else "s"}",
                            fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = TextStyle(fontFeatureSettings = "tnum"))
                        doc.total?.let {
                            Text("  ·  ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(it, fontFamily = Serif, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                style = TextStyle(fontFeatureSettings = "tnum"))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    DiamondRule()
                }
            }
            item { FolioToolbar() }
            item {
                Column {
                    Eyebrow("Page 1 of ${doc.pageCount}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    DemoPage("Corner Grocery — Receipt", listOf(
                        "123 Demo Street", "Dec 20, 2026 · 6:42 PM", "", "Milk 1 gal        $4.50",
                        "Sourdough loaf    $6.25", "Eggs 12 ct        $5.99", "", "Subtotal         $16.74",
                        "Tax               $1.34", "TOTAL            $18.08",
                    ), Modifier.fillMaxWidth().aspectRatio(0.80f))
                }
            }
            item {
                Column {
                    Eyebrow("From the page", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.height(IntrinsicSize.Min)) {
                        Box(Modifier.width(2.5.dp).fillMaxHeight().background(Archive.BrassBright))
                        Spacer(Modifier.width(12.dp))
                        Text("“${doc.snippet}”", fontFamily = Serif, fontStyle = FontStyle.Italic,
                            fontSize = 15.5.sp, lineHeight = 22.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    doc.expiryLabel?.let {
                        Spacer(Modifier.height(14.dp))
                        ExpiryStamp(it, doc.expiryState)
                    }
                }
            }
            item { Spacer(Modifier.height(10.dp)) }
        }
    }
}

/** Refined folio toolbar: icon over small-caps label, divided by hairlines. */
@Composable
fun FolioToolbar(actions: List<Triple<ImageVector, String, () -> Unit>> = previewActions()) {
    Surface(
        color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions.forEachIndexed { i, (icon, label, onClick) ->
                if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight(0.55f)
                    .background(MaterialTheme.colorScheme.outlineVariant))
                Column(
                    Modifier.widthIn(min = 74.dp).heightIn(min = 58.dp).clickable(onClick = onClick)
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                        .semantics { contentDescription = label },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(icon, null, tint = Archive.Brass, modifier = Modifier.size(21.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(label.uppercase(), fontSize = 9.5.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp, maxLines = 1)
                }
            }
        }
    }
}

private fun previewActions(): List<Triple<ImageVector, String, () -> Unit>> = listOf(
    Triple(Icons.Filled.Share, "Share PDF") {},
    Triple(Icons.Filled.Print, "Print") {},
    Triple(Icons.Filled.Draw, "Sign") {},
    Triple(Icons.Filled.VisibilityOff, "Redact") {},
    Triple(Icons.Filled.TextFields, "OCR text") {},
    Triple(Icons.Filled.DocumentScanner, "Add pages") {},
)

@Composable
fun WatchPreviewScreen() = WearExpiryPreviewScreen()

/** Preview of the redact workflow on the fictional demo folio (screenshots). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RedactPreviewScreen(onBack: () -> Unit = {}) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Eyebrow("Redact · Pro") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Cover what's private.", fontFamily = Serif, fontSize = 30.sp, lineHeight = 34.sp)
            Box(Modifier.fillMaxWidth().aspectRatio(0.86f)) {
                DemoPage("Driver license — Demo", listOf(
                    "Sample Person", "DEMO-0000", "", "Date of birth   01 Jan 1990",
                    "Address         123 Demo Street", "", "Class D · Expires Jan 4, 2027",
                ), Modifier.fillMaxSize(), eyebrow = "ID · IDs")
                // Redaction boxes burned into the export, original untouched
                Box(Modifier.fillMaxWidth(0.62f).height(26.dp).offset(x = 44.dp, y = 183.dp)
                    .background(Color.Black))
                Box(Modifier.fillMaxWidth(0.78f).height(26.dp).offset(x = 44.dp, y = 211.dp)
                    .background(Color.Black))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = {}, shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.height(50.dp)) { Text("Undo box") }
                Button(onClick = {}, shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.weight(1f).height(50.dp)) { Text("Save 2 boxes") }
            }
            TrustLine("Boxes burn into the export. The original stays in your vault.",
                MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Post-scan processing, shown while pages save and OCR runs on-device.
 * The receipt, edge outline and scan line mirror that real state.
 */
@Composable
fun ScanProcessingScreen(message: String = "Reading text on-device…") {
    Column(
        Modifier.fillMaxSize().background(Archive.Night)
            .padding(horizontal = 26.dp).statusBarsPadding().navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Eyebrow("FolioVault", color = Archive.BrassBright)
        Spacer(Modifier.height(8.dp))
        Text("Scanning", fontFamily = Serif, fontSize = 30.sp, color = Archive.NightInk)
        Spacer(Modifier.height(22.dp))
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth(0.78f).aspectRatio(0.72f)) {
                DemoPage("Corner Grocery — Receipt", listOf(
                    "123 Demo Street", "Dec 20, 2026 · 6:42 PM", "",
                    "Milk 1 gal        $4.50", "Sourdough loaf    $6.25",
                    "Eggs 12 ct        $5.99", "", "TOTAL            $18.08",
                ), Modifier.fillMaxSize())
                // Detected page edges + corner brackets + scan line
                Canvas(Modifier.fillMaxSize()) {
                    val inset = size.width * 0.045f
                    val l = inset; val t = size.height * 0.035f
                    val r = size.width - inset; val b = size.height * 0.965f
                    val edge = androidx.compose.ui.graphics.Path().apply {
                        moveTo(l + size.width * 0.02f, t); lineTo(r - size.width * 0.015f, t + size.height * 0.012f)
                        lineTo(r, b); lineTo(l, b - size.height * 0.01f); close()
                    }
                    drawPath(edge, Archive.BrassBright.copy(alpha = 0.25f))
                    drawPath(edge, Archive.BrassBright,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(3.5f))
                    val arm = size.width * 0.13f
                    listOf(
                        Offset(l, t) to listOf(Offset(l + arm, t), Offset(l, t + arm)),
                        Offset(r, t) to listOf(Offset(r - arm, t), Offset(r, t + arm)),
                        Offset(l, b) to listOf(Offset(l + arm, b), Offset(l, b - arm)),
                        Offset(r, b) to listOf(Offset(r - arm, b), Offset(r, b - arm)),
                    ).forEach { (corner, ends) ->
                        ends.forEach { end -> drawLine(Archive.BrassBright, corner, end, strokeWidth = 9f) }
                    }
                    val y = size.height * 0.58f
                    drawLine(Archive.BrassBright, Offset(l, y), Offset(r, y), strokeWidth = 4f)
                    drawRect(Archive.BrassBright.copy(alpha = 0.13f),
                        Offset(l, y), androidx.compose.ui.geometry.Size(r - l, size.height * 0.10f))
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        CircularProgressIndicator(color = Archive.BrassBright, modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(14.dp))
        Text(message, fontFamily = Serif, fontSize = 19.sp, color = Archive.NightInk,
            textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        TrustLine("Edges found. Text read here, not in a cloud.", Archive.NightSoft)
        Spacer(Modifier.height(26.dp))
    }
}

/** Encrypted backup + export trust screen (mirrors Settings → Backup). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupTrustPreviewScreen(onBack: () -> Unit = {}) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Eyebrow("Backup & export") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()) {
                    VaultDial(Modifier.size(132.dp), accent = Archive.Brass)
                    Spacer(Modifier.height(20.dp))
                    Text("Yours to take\nwith you.", fontFamily = Serif, fontSize = 34.sp,
                        lineHeight = 39.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    DiamondRule()
                }
            }
            item {
                Column {
                    listOf(
                        Icons.Filled.Backup to ("Encrypted backup" to "One password-protected file. Always free."),
                        Icons.Filled.PictureAsPdf to ("PDF export" to "Share, print or save. No watermark."),
                        Icons.Filled.CloudOff to ("No cloud" to "No account. No internet permission."),
                    ).forEach { (icon, copy) ->
                        Row(Modifier.padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(icon, null, tint = Archive.Brass, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(copy.first, fontFamily = Serif, fontSize = 19.sp,
                                    fontWeight = FontWeight.SemiBold)
                                Text(copy.second, fontSize = 13.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Hairline()
                    }
                }
            }
            item {
                Button(onClick = {}, Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(4.dp)) {
                    Icon(Icons.Filled.Backup, null, tint = Archive.BrassBright)
                    Spacer(Modifier.width(10.dp)); Text("Export encrypted backup")
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = {}, Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(4.dp)) { Text("Import backup") }
            }
        }
    }
}

/** Sign + share workflow on the fictional demo folio. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignSharePreviewScreen(onBack: () -> Unit = {}) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Eyebrow("Sign & share · Pro") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") } },
                actions = { IconButton(onClick = {}) { Icon(Icons.Filled.Share, "Share PDF") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Sign it. Send the PDF.", fontFamily = Serif, fontSize = 30.sp, lineHeight = 34.sp)
            Box(Modifier.fillMaxWidth().aspectRatio(0.98f)) {
                DemoPage("Apartment lease 2026", listOf(
                    "Renewal terms and notice period", "", "Term        Jan 2026 – Dec 2026",
                    "Rent        $1,850 / month", "Deposit     $1,850", "",
                    "Signed below on Dec 23, 2026.",
                ), Modifier.fillMaxSize(), eyebrow = "Contract · Home")
                Canvas(
                    Modifier.fillMaxWidth(0.52f).height(48.dp)
                        .align(Alignment.BottomStart).offset(x = 40.dp, y = (-66).dp),
                ) {
                    val ink = Color(0xFF27355C)
                    val sig = androidx.compose.ui.graphics.Path().apply {
                        moveTo(size.width * 0.02f, size.height * 0.72f)
                        cubicTo(size.width * 0.16f, size.height * 0.05f,
                            size.width * 0.24f, size.height * 0.95f,
                            size.width * 0.38f, size.height * 0.42f)
                        cubicTo(size.width * 0.50f, size.height * 0.02f,
                            size.width * 0.56f, size.height * 0.88f,
                            size.width * 0.70f, size.height * 0.50f)
                        cubicTo(size.width * 0.82f, size.height * 0.18f,
                            size.width * 0.90f, size.height * 0.62f,
                            size.width * 0.99f, size.height * 0.38f)
                    }
                    drawPath(sig, ink, style = androidx.compose.ui.graphics.drawscope.Stroke(5f))
                    drawLine(ink.copy(alpha = 0.55f),
                        Offset(0f, size.height * 0.92f), Offset(size.width, size.height * 0.92f),
                        strokeWidth = 2.5f)
                }
            }
            FolioToolbar(listOf(
                Triple(Icons.Filled.Draw, "Sign") {},
                Triple(Icons.Filled.VisibilityOff, "Redact") {},
                Triple(Icons.Filled.Share, "Share PDF") {},
                Triple(Icons.Filled.Print, "Print") {},
            ))
            Button(onClick = {}, Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(4.dp)) {
                Icon(Icons.Filled.Share, null, tint = Archive.BrassBright)
                Spacer(Modifier.width(10.dp)); Text("Share signed PDF")
            }
            TrustLine("Signature burns into the export.",
                MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Wear expiry list, full-bleed square render of the watch UI. */
@Composable
fun WearExpiryPreviewScreen() {
    Column(
        Modifier.fillMaxSize().background(Archive.Night).padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Eyebrow("FolioVault", color = Archive.BrassBright)
        Spacer(Modifier.height(6.dp))
        Text("Driver license", fontFamily = Serif, color = Archive.NightInk, fontSize = 17.sp, maxLines = 1,
            textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        ExpiryStamp("Expires in 12 days", ExpiryState.SOON)
        Spacer(Modifier.height(7.dp))
        Box(Modifier.width(48.dp).height(1.dp).background(Archive.NightHairline))
        Spacer(Modifier.height(7.dp))
        Text("Washer warranty", fontFamily = Serif, color = Archive.NightSoft, fontSize = 13.5.sp, maxLines = 1)
        Text("EXPIRES IN 26 DAYS", color = Archive.BrassBright, fontSize = 11.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp,
            style = TextStyle(fontFeatureSettings = "tnum"))
        Spacer(Modifier.height(9.dp))
        Surface(color = Archive.BrassBright, shape = RoundedCornerShape(50)) {
            Text("＋ SCAN LATER", Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                color = Archive.Ink, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, maxLines = 1)
        }
    }
}

/** Wear Tile render, mirroring ExpiryTileService layout and copy. */
@Composable
fun WearTilePreviewScreen() {
    Column(
        Modifier.fillMaxSize().background(Archive.Night).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("FOLIOVAULT · EXPIRY", color = Archive.BrassBright, fontSize = 11.sp, maxLines = 1,
            fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
        Spacer(Modifier.height(12.dp))
        listOf(
            "Apartment lease 2026" to "EXPIRES IN 5 DAYS",
            "Driver license" to "EXPIRES IN 12 DAYS",
            "Washer warranty" to "EXPIRES IN 26 DAYS",
        ).forEach { (title, label) ->
            Text(title, fontFamily = Serif, color = Archive.NightInk, fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, color = Archive.BrassBright, fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp,
                style = TextStyle(fontFeatureSettings = "tnum"))
            Spacer(Modifier.height(9.dp))
        }
    }
}
