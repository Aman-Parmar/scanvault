package com.singhsec.scanvault.ui

import android.graphics.Bitmap
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.singhsec.scanvault.core.RedactRect

/** Draw-to-sign pad. Returns strokes as normalized point lists. */
@Composable
fun SignaturePad(onSave: (List<List<Offset>>) -> Unit, onCancel: () -> Unit) {
    var strokes by remember { mutableStateOf<List<List<Offset>>>(emptyList()) }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    Column {
        Text("Stamps at export. Original unchanged.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Canvas(
            Modifier.fillMaxWidth().height(220.dp).background(Color(0xFFFFFAF0), RoundedCornerShape(6.dp))
                .border(1.dp, Archive.Hairline, RoundedCornerShape(6.dp))
                .onSizeChanged { size = it }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { current = listOf(it) },
                        onDrag = { change, _ -> current = current + change.position },
                        onDragEnd = { if (current.isNotEmpty()) strokes = strokes + listOf(current); current = emptyList() },
                    )
                },
        ) {
            drawLine(Archive.BrassPale, Offset(24f, size.height - 44f), Offset(size.width - 24f, size.height - 44f), 2f)
            (strokes + listOf(current)).forEach { stroke ->
                for (i in 1 until stroke.size) drawLine(Archive.Ink, stroke[i - 1], stroke[i], 5f, StrokeCap.Round)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { strokes = emptyList() }) { Text("Clear") }
            OutlinedButton(onClick = onCancel) { Text("Cancel") }
            Button(
                onClick = {
                    val normalized = strokes.map { s -> s.map { Offset(it.x / size.width.coerceAtLeast(1), it.y / size.height.coerceAtLeast(1)) } }
                    onSave(normalized)
                },
                enabled = strokes.isNotEmpty(),
            ) { Text("Save signature") }
        }
    }
}

/** Render signature strokes to a transparent PNG bitmap. */
fun renderSignature(strokes: List<List<Offset>>, width: Int = 900, height: Int = 360): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val paint = android.graphics.Paint().apply {
        color = android.graphics.Color.rgb(29, 26, 20); strokeWidth = 7f
        style = android.graphics.Paint.Style.STROKE; strokeCap = android.graphics.Paint.Cap.ROUND
        isAntiAlias = true
    }
    for (stroke in strokes) {
        val path = android.graphics.Path()
        stroke.forEachIndexed { i, p ->
            if (i == 0) { path.moveTo(p.x * width, p.y * height); path.lineTo(p.x * width + 0.1f, p.y * height) }
            else path.lineTo(p.x * width, p.y * height)
        }
        canvas.drawPath(path, paint)
    }
    return bmp
}

/** Drag black boxes over the page. Boxes burn into exported PDFs; vault original stays intact. */
@Composable
fun RedactEditor(bitmap: Bitmap?, initial: List<RedactRect>, onSave: (List<RedactRect>) -> Unit, onCancel: () -> Unit) {
    var rects by remember { mutableStateOf(initial) }
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragNow by remember { mutableStateOf<Offset?>(null) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    Column {
        Text("Drag over anything private. Boxes burn into exports; the vault copy is unchanged.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.fillMaxWidth().aspectRatio(bitmap?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: 0.78f).background(Color(0xFFFFFAF0), RoundedCornerShape(6.dp))
                .onSizeChanged { boxSize = it }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { dragStart = it; dragNow = it },
                        onDrag = { change, _ -> dragNow = change.position },
                        onDragEnd = {
                            val s = dragStart; val e = dragNow
                            if (s != null && e != null && boxSize.width > 0) {
                                val x = (minOf(s.x, e.x) / boxSize.width).coerceIn(0f, 1f)
                                val y = (minOf(s.y, e.y) / boxSize.height).coerceIn(0f, 1f)
                                val w = (kotlin.math.abs(e.x - s.x) / boxSize.width).coerceAtMost(1f - x)
                                val h = (kotlin.math.abs(e.y - s.y) / boxSize.height).coerceAtMost(1f - y)
                                if (w > 0.02f && h > 0.01f) rects = rects + RedactRect(x, y, w, h)
                            }
                            dragStart = null; dragNow = null
                        },
                    )
                },
        ) {
            if (bitmap != null) Image(bitmap.asImageBitmap(), "Page to redact", Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            Canvas(Modifier.fillMaxSize()) {
                rects.forEach { r -> drawRect(Color.Black, Offset(r.x * size.width, r.y * size.height), Size(r.w * size.width, r.h * size.height)) }
                val s = dragStart; val e = dragNow
                if (s != null && e != null) {
                    drawRect(Color.Black.copy(alpha = 0.75f),
                        Offset(minOf(s.x, e.x), minOf(s.y, e.y)),
                        Size(kotlin.math.abs(e.x - s.x), kotlin.math.abs(e.y - s.y)))
                    drawRect(Archive.BrassBright, Offset(minOf(s.x, e.x), minOf(s.y, e.y)),
                        Size(kotlin.math.abs(e.x - s.x), kotlin.math.abs(e.y - s.y)), style = Stroke(3f))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { rects = rects.dropLast(1) }, enabled = rects.isNotEmpty()) { Text("Undo box") }
            OutlinedButton(onClick = onCancel) { Text("Cancel") }
            Button(onClick = { onSave(rects) }) { Text("Save ${rects.size} box${if (rects.size == 1) "" else "es"}") }
        }
    }
}
