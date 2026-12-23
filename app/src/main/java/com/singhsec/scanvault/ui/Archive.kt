package com.singhsec.scanvault.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.singhsec.scanvault.R
import com.singhsec.scanvault.core.DocType
import com.singhsec.scanvault.core.ExpiryState
import kotlin.math.cos
import kotlin.math.sin

/**
 * FolioVault design language — "the private archive".
 * Warm paper ivory, ink charcoal, brass. Serif display type, hairline rules,
 * type-coded spine tabs, stamped expiry dates. No bubbly cards, no chips.
 */
object Archive {
    val Ivory = Color(0xFFF7F0DF)
    val Sheet = Color(0xFFFFFAF0)
    val SheetEdge = Color(0xFFE7DCC4)
    val Ink = Color(0xFF262019)
    val InkSoft = Color(0xFF6B5D49)
    val InkFaint = Color(0xFF6B5D49)
    val Brass = Color(0xFF8A6219)
    val BrassBright = Color(0xFFD9A94A)
    val BrassPale = Color(0xFFEBDFC6)
    val Oxblood = Color(0xFF8C3B2E)
    val Hairline = Color(0xFFDDD0B4)

    val Night = Color(0xFF171310)
    val NightSheet = Color(0xFF211A14)
    val NightEdge = Color(0xFF3B3125)
    val NightInk = Color(0xFFF3EAD6)
    val NightSoft = Color(0xFFCBBFA5)
    val NightFaint = Color(0xFFB3A488)
    val NightHairline = Color(0xFF403627)

    val Highlighter = Color(0xFFF2D98C)

    fun spine(type: DocType, dark: Boolean = false): Color = if (dark) when (type) {
        DocType.ID -> Color(0xFF93A7D4)
        DocType.RECEIPT -> Color(0xFFD9A94E)
        DocType.WARRANTY -> Color(0xFF84BBA6)
        DocType.CONTRACT -> Color(0xFFD1948A)
        DocType.MEDICAL -> Color(0xFFC79AB8)
        DocType.TAX -> Color(0xFFAEB87E)
        DocType.OTHER -> Color(0xFFB4AEA0)
    } else when (type) {
        DocType.ID -> Color(0xFF3E4A6B)
        DocType.RECEIPT -> Color(0xFF9A6A1F)
        DocType.WARRANTY -> Color(0xFF3F6659)
        DocType.CONTRACT -> Color(0xFF7A3B3B)
        DocType.MEDICAL -> Color(0xFF6B4460)
        DocType.TAX -> Color(0xFF5C6636)
        DocType.OTHER -> Color(0xFF57534A)
    }

    fun stampColor(state: ExpiryState, dark: Boolean): Color = when (state) {
        ExpiryState.EXPIRED, ExpiryState.URGENT -> if (dark) Color(0xFFD98A7A) else Oxblood
        ExpiryState.SOON -> if (dark) BrassBright else Brass
        else -> if (dark) NightSoft else InkSoft
    }
}

/** Spectral for display/documents, Inter for UI. Bundled subsets, OFL 1.1. */
val Serif = FontFamily(
    Font(R.font.spectral_regular, FontWeight.Normal),
    Font(R.font.spectral_medium, FontWeight.Medium),
    Font(R.font.spectral_semibold, FontWeight.SemiBold),
    Font(R.font.spectral_italic, FontWeight.Normal, FontStyle.Italic),
)

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun inter(weight: FontWeight) = Font(
    R.font.inter_var, weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val Sans = FontFamily(
    inter(FontWeight.Normal), inter(FontWeight.Medium),
    inter(FontWeight.SemiBold), inter(FontWeight.Bold),
)

/** Inter tabular numerals; Spectral digits are tabular by design. */
val Numeric = TextStyle(fontFamily = Sans, fontFeatureSettings = "tnum")
val DocumentText = TextStyle(
    fontFamily = Serif, fontSize = 16.sp, lineHeight = 25.sp,
    fontFeatureSettings = "onum",
)

fun archiveTypography(): Typography = Typography(
    displayLarge = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 36.sp, lineHeight = 40.sp, letterSpacing = (-0.36).sp),
    displayMedium = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = (-0.32).sp),
    displaySmall = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.28).sp),
    headlineLarge = TextStyle(fontFamily = Serif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 26.sp, letterSpacing = (-0.22).sp),
    headlineMedium = TextStyle(fontFamily = Serif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 24.sp),
    headlineSmall = TextStyle(fontFamily = Serif, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 22.sp),
    titleLarge = TextStyle(fontFamily = Serif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    titleSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 23.sp),
    bodySmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 1.1.sp),
    labelSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 1.1.sp),
)

@Composable
fun Eyebrow(text: String, color: Color = Archive.Brass, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(), modifier = modifier, color = color,
        fontFamily = Sans, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.1.sp,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun Hairline(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.outlineVariant) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

/** A rule with a small brass diamond at its centre — the archive's divider. */
@Composable
fun DiamondRule(modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Hairline(Modifier.weight(1f))
        Canvas(Modifier.size(9.dp).padding(horizontal = 2.dp)) {
            val p = Path().apply {
                moveTo(size.width / 2, 0f); lineTo(size.width, size.height / 2)
                lineTo(size.width / 2, size.height); lineTo(0f, size.height / 2); close()
            }
            drawPath(p, Archive.BrassBright)
        }
        Hairline(Modifier.weight(1f))
    }
}

/** Expiry as an inked stamp, slightly askew, that stamps itself in. */
@Composable
fun ExpiryStamp(label: String, state: ExpiryState, modifier: Modifier = Modifier) {
    val dark = MaterialTheme.colorScheme.background == Archive.Night
    val color = Archive.stampColor(state, dark)
    var stamped by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { stamped = true }
    val scale by animateFloatAsState(if (stamped) 1f else 1.35f, tween(320), label = "stamp")
    val alpha by animateFloatAsState(if (stamped) 1f else 0f, tween(220), label = "stampAlpha")
    Box(
        modifier
            .graphicsLayer { rotationZ = -2f; scaleX = scale; scaleY = scale; this.alpha = alpha }
            .border(1.5.dp, color.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
            .semantics { contentDescription = label },
    ) {
        Text(
            label.uppercase(), color = color, fontFamily = Sans, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.1.sp, maxLines = 1,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

/** OCR snippet with the search term marked like a highlighter on paper. */
@Composable
fun HighlightedText(text: String, query: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val annotated = remember(text, query) {
        buildAnnotatedString {
            if (query.isBlank()) { append(text); return@buildAnnotatedString }
            var i = 0
            while (i < text.length) {
                val hit = text.indexOf(query, i, ignoreCase = true)
                if (hit < 0) { append(text.substring(i)); break }
                append(text.substring(i, hit))
                withStyle(SpanStyle(background = Archive.Highlighter, color = Archive.Ink)) {
                    append(text.substring(hit, hit + query.length))
                }
                i = hit + query.length
            }
        }
    }
    Text(annotated, modifier = modifier, style = style, color = color, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

/** Custom Canvas illustration: a folio folder with paper sheets and a brass clasp. */
@Composable
fun FolioIllustration(modifier: Modifier = Modifier, dark: Boolean = false) {
    val ink = if (dark) Archive.NightInk else Archive.Ink
    val sheet = if (dark) Archive.NightSheet else Archive.Sheet
    Canvas(modifier.semantics { contentDescription = "An archive folio" }) {
        val w = size.width; val h = size.height
        // Back sheets, fanned
        for ((dx, dy, rot) in listOf(Triple(-0.06f, -0.05f, -4f), Triple(0.05f, -0.07f, 3f))) {
            drawContext.canvas.save()
            drawContext.canvas.translate(w / 2, h / 2)
            drawContext.canvas.rotate(rot)
            drawRoundRect(
                color = sheet, topLeft = Offset(-w * 0.26f + dx * w, -h * 0.40f + dy * h),
                size = Size(w * 0.52f, h * 0.72f), cornerRadius = CornerRadius(6f, 6f),
            )
            drawRoundRect(
                color = Archive.InkFaint.copy(alpha = 0.55f), topLeft = Offset(-w * 0.26f + dx * w, -h * 0.40f + dy * h),
                size = Size(w * 0.52f, h * 0.72f), cornerRadius = CornerRadius(6f, 6f), style = Stroke(2f),
            )
            drawContext.canvas.restore()
        }
        // Folder body
        val folder = Path().apply {
            moveTo(w * 0.14f, h * 0.42f)
            lineTo(w * 0.38f, h * 0.42f); lineTo(w * 0.46f, h * 0.50f)
            lineTo(w * 0.86f, h * 0.50f); lineTo(w * 0.86f, h * 0.88f)
            lineTo(w * 0.14f, h * 0.88f); close()
        }
        drawPath(folder, ink)
        // Brass spine stripe + clasp
        drawRect(Archive.BrassBright, Offset(w * 0.14f, h * 0.50f), Size(w * 0.035f, h * 0.38f))
        drawCircle(Archive.BrassBright, radius = w * 0.035f, center = Offset(w * 0.50f, h * 0.69f))
        drawCircle(ink, radius = w * 0.016f, center = Offset(w * 0.50f, h * 0.69f))
        // Ruled lines on the front sheet
        for (i in 0..2) {
            val y = h * (0.16f + i * 0.07f)
            drawLine(Archive.Brass.copy(alpha = 0.55f), Offset(w * 0.36f, y), Offset(w * (0.64f - i * 0.06f), y), strokeWidth = 3f)
        }
    }
}

/** Vault-door dial: concentric brass rings, tick marks, spokes. */
@Composable
fun VaultDial(modifier: Modifier = Modifier, accent: Color = Archive.BrassBright) {
    Canvas(modifier.semantics { contentDescription = "Vault dial" }) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension / 2
        drawCircle(accent.copy(alpha = 0.35f), radius = r, center = c, style = Stroke(2f))
        drawCircle(accent.copy(alpha = 0.7f), radius = r * 0.82f, center = c, style = Stroke(3f))
        for (i in 0 until 60) {
            val a = Math.toRadians(i * 6.0)
            val long = i % 5 == 0
            val r1 = r * if (long) 0.68f else 0.74f
            drawLine(
                accent.copy(alpha = if (long) 0.95f else 0.45f),
                Offset(c.x + (r1 * cos(a)).toFloat(), c.y + (r1 * sin(a)).toFloat()),
                Offset(c.x + (r * 0.80f * cos(a)).toFloat(), c.y + (r * 0.80f * sin(a)).toFloat()),
                strokeWidth = if (long) 4f else 2f,
            )
        }
        for (i in 0 until 3) {
            val a = Math.toRadians(90.0 + i * 120.0)
            drawLine(
                accent, c,
                Offset(c.x + (r * 0.62f * cos(a)).toFloat(), c.y + (r * 0.62f * sin(a)).toFloat()),
                strokeWidth = 7f,
            )
            drawCircle(accent, radius = r * 0.07f,
                center = Offset(c.x + (r * 0.62f * cos(a)).toFloat(), c.y + (r * 0.62f * sin(a)).toFloat()))
        }
        // Vault bolts around the outer ring
        for (i in 0 until 8) {
            val a = Math.toRadians(22.5 + i * 45.0)
            drawCircle(accent.copy(alpha = 0.85f), radius = r * 0.028f,
                center = Offset(c.x + (r * 0.91f * cos(a)).toFloat(), c.y + (r * 0.91f * sin(a)).toFloat()))
        }
        drawCircle(accent, radius = r * 0.16f, center = c)
        drawCircle(Archive.Night, radius = r * 0.07f, center = c)
    }
}

/** Quiet trust line. Plain Inter, no italic slogan voice. */
@Composable
fun TrustLine(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, color = color, fontFamily = Sans,
        fontSize = 14.sp, lineHeight = 20.sp)
}
