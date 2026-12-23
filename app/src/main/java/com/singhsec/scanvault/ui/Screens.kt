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
                            if (isPro) "Search titles and text inside scans"
                            else "Search titles — Pro searches inside scans",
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
                            Eyebrow("Free archive · $docCount of 10 folios")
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

@Composable
fun OnboardingScreen(onDone: () -> Unit = {}) {
    var page by remember { mutableIntStateOf(0) }
    val pages = listOf(
        Triple("Paper in. PDF out.", "Receipts, IDs, warranties, contracts.", 0),
        Triple("Find it by what's inside", "Search the text in every scan. On-device.", 1),
        Triple("Never miss an expiry", "Dated folios, watched on phone and watch.", 2),
        Triple("Your documents,\nonly on this phone.", "No ads. No analytics. No internet permission.", 3),
    )
    val (title, body, motif) = pages[page]
    val roman = listOf("I", "II", "III", "IV")
    Column(
        Modifier.fillMaxSize().padding(horizontal = 28.dp).statusBarsPadding().navigationBarsPadding(),
    ) {
        Spacer(Modifier.height(26.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Eyebrow("FolioVault", modifier = Modifier.weight(1f))
            Text("${roman[page]} / IV", fontFamily = Serif, fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = TextStyle(fontFeatureSettings = "tnum"))
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(2.dp).background(MaterialTheme.colorScheme.outlineVariant)) {
            val frac by animateFloatAsState((page + 1) / pages.size.toFloat(), tween(400), label = "onboardProgress")
            Box(Modifier.fillMaxWidth(frac).height(2.dp).background(Archive.BrassBright))
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            when (motif) {
                3 -> VaultDial(Modifier.size(196.dp))
                2 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FolioIllustration(Modifier.size(210.dp, 165.dp),
                        dark = MaterialTheme.colorScheme.background == Archive.Night)
                    ExpiryStamp("Expires in 12 days", ExpiryState.SOON,
                        Modifier.offset(y = (-26).dp))
                }
                else -> FolioIllustration(Modifier.size(230.dp, 185.dp),
                    dark = MaterialTheme.colorScheme.background == Archive.Night)
            }
        }
        Spacer(Modifier.height(30.dp))
        Text(title, fontFamily = Serif, fontSize = 33.sp, lineHeight = 38.sp)
        Spacer(Modifier.height(12.dp))
        Text(body, fontSize = 16.sp, lineHeight = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1.2f))
        Button(
            onClick = { if (page < pages.lastIndex) page++ else onDone() },
            Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(4.dp),
        ) { Text(if (page < pages.lastIndex) "Continue" else "Open the archive") }
        Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.Center) {
            if (page < pages.lastIndex) TextButton(onClick = onDone) {
                Text("Skip", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            OfferUi("foliovault_pro_yearly", "Pro Yearly", "$24.99/year", "7-day free trial, then yearly. Cancel anytime in Google Play."),
            OfferUi("foliovault_pro_monthly", "Pro Monthly", "$4.99/month", "Billed monthly. Cancel anytime in Google Play."),
            OfferUi("foliovault_pro_lifetime", "Pro Lifetime", "$49.99", "One-time payment. Yours forever."),
        )
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Eyebrow("FolioVault Pro") },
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
                Column {
                    Text("The whole archive,\nwithout a ceiling.", fontFamily = Serif,
                        fontSize = 34.sp, lineHeight = 39.sp)
                    Spacer(Modifier.height(12.dp))
                    TrustLine(
                        "Free keeps 10 documents, forever. Nothing leaves this phone.",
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
            } else items(shown) { offer ->
                val featured = offer.productId.contains("yearly")
                Surface(
                    onClick = { onBuy(offer.productId) }, shape = RoundedCornerShape(4.dp),
                    color = if (featured) Archive.Ink else MaterialTheme.colorScheme.surface,
                    border = if (featured) BorderStroke(1.5.dp, Archive.BrassBright)
                    else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            if (featured) Eyebrow("The considered choice", color = Archive.BrassBright)
                            Text(offer.title, fontFamily = Serif, fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (featured) Archive.Ivory else MaterialTheme.colorScheme.onSurface)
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
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TextButton(onClick = onRestore) {
                        Text("Restore purchases", color = Archive.Brass, letterSpacing = 1.sp)
                    }
                    Text(
                        "Google Play shows the final price for your region before you confirm. Subscriptions renew automatically until cancelled in Google Play. Your documents, exports and backups are never locked, Pro or not.",
                        fontSize = 11.5.sp, lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                }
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
            .padding(horizontal = 28.dp).statusBarsPadding().navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(30.dp))
        Eyebrow("FolioVault", color = Archive.BrassBright)
        Spacer(Modifier.height(18.dp))
        VaultDial(Modifier.size(150.dp))
        Spacer(Modifier.height(20.dp))
        Text("The vault is locked.", fontFamily = Serif, fontSize = 27.sp, color = Archive.NightInk)
        Spacer(Modifier.height(6.dp))
        TrustLine(
            if (error) "That PIN didn't open it. Try again."
            else "Your documents are on this phone, and nowhere else.",
            if (error) Color(0xFFD98A7A) else Archive.NightSoft,
        )
        Spacer(Modifier.height(20.dp))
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
        Spacer(Modifier.height(22.dp))
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "⌫")).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(vertical = 5.dp)) {
                row.forEach { key ->
                    if (key.isEmpty()) Spacer(Modifier.size(68.dp))
                    else Box(
                        Modifier.size(68.dp).clip(CircleShape)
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
fun WatchPreviewScreen() {
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        Column(
            Modifier.size(300.dp).clip(CircleShape).background(Archive.Night).padding(38.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Eyebrow("FolioVault", color = Archive.BrassBright)
            Spacer(Modifier.height(12.dp))
            Text("Driver license", fontFamily = Serif, color = Archive.NightInk, fontSize = 19.sp,
                textAlign = TextAlign.Center)
            Spacer(Modifier.height(5.dp))
            ExpiryStamp("Expires in 12 days", ExpiryState.SOON)
            Spacer(Modifier.height(14.dp))
            Box(Modifier.width(44.dp).height(1.dp).background(Archive.NightHairline))
            Spacer(Modifier.height(12.dp))
            Text("Washer warranty", fontFamily = Serif, color = Archive.NightSoft, fontSize = 14.sp)
            Text("EXPIRES IN 26 DAYS", color = Archive.BrassBright, fontSize = 10.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp,
                style = TextStyle(fontFeatureSettings = "tnum"))
            Spacer(Modifier.height(16.dp))
            Surface(color = Archive.BrassBright, shape = RoundedCornerShape(50)) {
                Text("＋ SCAN LATER", Modifier.padding(horizontal = 17.dp, vertical = 9.dp),
                    color = Archive.Ink, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            }
        }
    }
}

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
                Box(Modifier.fillMaxWidth(0.62f).height(26.dp).offset(x = 44.dp, y = 190.dp)
                    .background(Color.Black))
                Box(Modifier.fillMaxWidth(0.78f).height(26.dp).offset(x = 44.dp, y = 216.dp)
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
