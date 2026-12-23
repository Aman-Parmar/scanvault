package com.singhsec.scanvault.data

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.singhsec.scanvault.core.BackupCrypto
import com.singhsec.scanvault.core.OcrExtract
import com.singhsec.scanvault.core.RedactRect
import com.singhsec.scanvault.core.cropped
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class PageSize(val label: String, val wPt: Int, val hPt: Int) {
    A4("A4", 595, 842), LETTER("Letter", 612, 792), FIT("Fit page", 0, 0)
}
enum class PdfQuality(val label: String, val maxDim: Int, val jpeg: Int) {
    SMALL("Small", 1240, 70), BALANCED("Balanced", 1754, 85), HIGH("High", 2480, 92)
}

class VaultRepo(private val context: Context) {
    private val dao = VaultDb.get(context).dao()
    fun documents() = dao.documents()
    fun folders() = dao.folders()
    fun pages(docId: Long) = dao.pages(docId)
    fun allPages() = dao.allPages()
    suspend fun count() = dao.documentCount()
    suspend fun document(id: Long) = dao.document(id)
    suspend fun pagesOnce(docId: Long) = dao.pagesOnce(docId)
    suspend fun updateDocument(doc: DocumentEntity) = dao.updateDocument(doc)
    suspend fun updatePage(page: PageEntity) = dao.updatePage(page)

    private fun docDir(docId: Long) = File(context.filesDir, "docs/$docId").apply { mkdirs() }
    fun pageFile(page: PageEntity) = File(docDir(page.docId), page.fileName)
    fun signatureFile(docId: Long) = File(docDir(docId), "signature.png")

    suspend fun createDocument(title: String = "New document"): Long =
        dao.insertDocument(DocumentEntity(title = title))

    suspend fun deleteDocument(doc: DocumentEntity) {
        dao.deleteDocument(doc)
        docDir(doc.id).deleteRecursively()
    }

    /** Copy an image (scanner/camera/import URI) into the vault as a new page. Returns page id. */
    suspend fun addImagePage(docId: Long, uri: Uri): Long = withContext(Dispatchers.IO) {
        val bitmap = decodeSampled(uri) ?: throw IOException("Could not read image")
        addBitmapPage(docId, bitmap)
    }

    suspend fun addBitmapPage(docId: Long, bitmap: Bitmap): Long = withContext(Dispatchers.IO) {
        val name = "p${System.nanoTime()}.jpg"
        FileOutputStream(File(docDir(docId), name)).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val pos = dao.pagesOnce(docId).size
        dao.insertPage(PageEntity(docId = docId, position = pos, fileName = name))
    }

    /** Import a PDF: render each page to an image page (on-device PdfRenderer). */
    suspend fun importPdf(docId: Long, uri: Uri): Int = withContext(Dispatchers.IO) {
        val pfd: ParcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IOException("Could not open PDF")
        var added = 0
        pfd.use {
            val renderer = PdfRenderer(it)
            renderer.use { r ->
                for (i in 0 until minOf(r.pageCount, 200)) { // sanity cap against pathological PDFs
                    r.openPage(i).use { page ->
                        // Cap BOTH dimensions: a tall page must not allocate a giant bitmap.
                        val scale = minOf(1754f / maxOf(page.width, 1), 2480f / maxOf(page.height, 1))
                        val w = (page.width * scale).toInt().coerceAtLeast(1)
                        val h = (page.height * scale).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        addBitmapPage(docId, bmp)
                        added++
                    }
                }
            }
        }
        added
    }

    private fun decodeSampled(uri: Uri, maxDim: Int = 2480): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return null
        // Camera/gallery JPEGs often store rotation only in EXIF; without this they
        // import sideways and OCR finds nothing.
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use {
                android.media.ExifInterface(it)
                    .getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL)
            }
        }.getOrNull() ?: android.media.ExifInterface.ORIENTATION_NORMAL
        val matrix = Matrix()
        when (orientation) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return decoded
        }
        return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    }

    fun loadBitmap(page: PageEntity, maxDim: Int = 1600): Bitmap? {
        val f = pageFile(page); if (!f.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) sample *= 2
        val raw = BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        return applyPageTransforms(raw, page)
    }

    /** Rotation + filter, as shown in the app and burned into exports. */
    fun applyPageTransforms(src: Bitmap, page: PageEntity): Bitmap {
        var bmp = src
        if (page.rotation % 360 != 0) {
            val m = Matrix().apply { postRotate(page.rotation.toFloat()) }
            bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        }
        return when (page.filter) {
            "BW" -> filterBitmap(bmp, ColorMatrix().apply { setSaturation(0f) }, threshold = true)
            "ENHANCE" -> filterBitmap(bmp, ColorMatrix(floatArrayOf(
                1.25f, 0f, 0f, 0f, -28f, 0f, 1.25f, 0f, 0f, -28f, 0f, 0f, 1.25f, 0f, -28f, 0f, 0f, 0f, 1f, 0f)))
            else -> bmp
        }
    }

    private fun filterBitmap(src: Bitmap, matrix: ColorMatrix, threshold: Boolean = false): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
        canvas.drawBitmap(src, 0f, 0f, paint)
        if (threshold) { // crisp B/W document look
            val px = IntArray(out.width * out.height)
            out.getPixels(px, 0, out.width, 0, 0, out.width, out.height)
            for (i in px.indices) {
                val p = px[i]
                val lum = (Color.red(p) * 0.299 + Color.green(p) * 0.587 + Color.blue(p) * 0.114)
                px[i] = if (lum > 165) Color.WHITE else Color.BLACK
            }
            out.setPixels(px, 0, out.width, 0, 0, out.width, out.height)
        }
        return out
    }

    /** Crop by insets (0..0.45 each side) — rewrites the page file. */
    suspend fun cropPage(page: PageEntity, left: Float, top: Float, right: Float, bottom: Float) = withContext(Dispatchers.IO) {
        if (left == 0f && top == 0f && right == 0f && bottom == 0f) return@withContext
        require(listOf(left, top, right, bottom).all { it.isFinite() && it in 0f..0.45f } && left + right < 1f && top + bottom < 1f) { "Invalid crop" }
        val raw = loadBitmap(page.copy(rotation = 0, filter = "COLOR"), 2480) ?: return@withContext
        val x = (raw.width * left).toInt(); val y = (raw.height * top).toInt()
        val w = (raw.width * (1 - left - right)).toInt().coerceAtLeast(10)
        val h = (raw.height * (1 - top - bottom)).toInt().coerceAtLeast(10)
        val cropped = Bitmap.createBitmap(raw, x, y, w, h)
        FileOutputStream(pageFile(page)).use { cropped.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        // Keep redaction boxes glued to the same content after the crop.
        val moved = RedactRect.parseAll(page.redactions).mapNotNull { it.cropped(left, top, right, bottom) }
        dao.updatePage(page.copy(redactions = RedactRect.serializeAll(moved)))
    }

    suspend fun reorderPages(docId: Long, ordered: List<PageEntity>) {
        val doc = dao.document(docId)
        // Signature is stored by page index; remember WHICH page it was on first.
        val sigPageId = doc?.takeIf { it.signaturePage >= 0 }
            ?.let { dao.pagesOnce(docId).getOrNull(it.signaturePage)?.id }
        ordered.forEachIndexed { i, p -> if (p.position != i) dao.updatePage(p.copy(position = i)) }
        if (doc != null && sigPageId != null) {
            val newIndex = ordered.indexOfFirst { it.id == sigPageId }
            if (newIndex >= 0 && newIndex != doc.signaturePage) dao.updateDocument(doc.copy(signaturePage = newIndex))
        }
    }

    suspend fun deletePage(page: PageEntity) {
        val doc = dao.document(page.docId)
        val index = dao.pagesOnce(page.docId).indexOfFirst { it.id == page.id }
        dao.deletePage(page); pageFile(page).delete()
        if (doc != null && doc.signaturePage >= 0 && index >= 0) {
            when {
                index == doc.signaturePage -> dao.updateDocument(doc.copy(signaturePage = -1))
                index < doc.signaturePage -> dao.updateDocument(doc.copy(signaturePage = doc.signaturePage - 1))
            }
        }
        reorderPages(page.docId, dao.pagesOnce(page.docId))
    }

    /** Merge [otherId]'s pages into [docId] (files moved), then delete the other document. */
    suspend fun mergeDocuments(docId: Long, otherId: Long) = withContext(Dispatchers.IO) {
        if (docId == otherId) return@withContext
        val target = dao.document(docId) ?: return@withContext
        val other = dao.document(otherId) ?: return@withContext
        val otherPages = dao.pagesOnce(otherId)
        var pos = dao.pagesOnce(docId).size
        val firstMergedIndex = pos
        for (p in otherPages) {
            val name = "p${System.nanoTime()}.jpg"
            pageFile(p).copyTo(File(docDir(docId), name), overwrite = true)
            dao.insertPage(p.copy(id = 0, docId = docId, position = pos++, fileName = name))
        }
        // Keep a signature: target's wins; otherwise the merged doc's signature
        // moves to its first merged page instead of being silently deleted.
        if (target.signaturePage < 0 && other.signaturePage >= 0 && otherPages.isNotEmpty()) {
            signatureFile(otherId).takeIf { it.exists() }?.copyTo(signatureFile(docId), overwrite = true)
            dao.updateDocument(target.copy(signaturePage = firstMergedIndex + other.signaturePage.coerceAtMost(otherPages.lastIndex)))
        }
        deleteDocument(other)
    }

    /** Split pages after [atIndex] into a new document. Returns new doc id or null. */
    suspend fun splitDocument(doc: DocumentEntity, atIndex: Int): Long? = withContext(Dispatchers.IO) {
        val pages = dao.pagesOnce(doc.id)
        if (atIndex < 0 || atIndex >= pages.size - 1) return@withContext null
        val sigMoves = doc.signaturePage > atIndex
        val newId = dao.insertDocument(doc.copy(
            id = 0, title = doc.title + " (part 2)", createdAt = System.currentTimeMillis(),
            signaturePage = if (sigMoves) doc.signaturePage - atIndex - 1 else -1,
        ))
        if (sigMoves) {
            signatureFile(doc.id).takeIf { it.exists() }?.copyTo(signatureFile(newId), overwrite = true)
            dao.updateDocument(doc.copy(signaturePage = -1))
        }
        pages.drop(atIndex + 1).forEachIndexed { i, p ->
            val name = "p${System.nanoTime()}.jpg"
            pageFile(p).copyTo(File(docDir(newId), name), overwrite = true)
            dao.insertPage(p.copy(id = 0, docId = newId, position = i, fileName = name))
            dao.deletePage(p); pageFile(p).delete()
        }
        newId
    }

    /** On-device OCR (bundled ML Kit model) for one page; stores text on the page. */
    suspend fun ocrPage(page: PageEntity): String {
        val bmp = withContext(Dispatchers.IO) { loadBitmap(page, 2480) } ?: return ""
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val text = try {
            suspendCancellableCoroutine<String> { cont ->
                recognizer.process(InputImage.fromBitmap(bmp, 0))
                    .addOnSuccessListener { cont.resume(it.text) }
                    .addOnFailureListener { cont.resumeWithException(it) }
            }
        } finally { recognizer.close() }
        dao.updatePage(page.copy(ocrText = text))
        return text
    }

    /** OCR all pages, then fill empty metadata from heuristics. Returns the guess for UI confirmation. */
    suspend fun ocrDocument(doc: DocumentEntity, force: Boolean = false): com.singhsec.scanvault.core.OcrGuess {
        val pages = dao.pagesOnce(doc.id)
        val all = StringBuilder()
        for (p in pages) all.appendLine(if (force || p.ocrText.isBlank()) runCatching { ocrPage(p) }.getOrDefault(p.ocrText) else p.ocrText)
        val guess = OcrExtract.guess(all.toString())
        dao.updateDocument(doc.copy(
            title = if (doc.title.startsWith("New document") || doc.title.startsWith("Scan ")) guess.title ?: doc.title else doc.title,
            type = if (doc.type == "OTHER") guess.type.name else doc.type,
            total = doc.total ?: guess.total,
            docDate = doc.docDate ?: guess.date?.toEpochDay(),
            expiryDate = doc.expiryDate ?: guess.expiry?.toEpochDay(),
        ))
        return guess
    }

    /**
     * Build a PDF. Pages are rendered images (filters/rotation applied), redactions are
     * burned in as black boxes, signature stamped if set. No hidden text layer carries
     * redacted content.
     */
    suspend fun buildPdf(doc: DocumentEntity, size: PageSize, quality: PdfQuality, out: OutputStream) = withContext(Dispatchers.IO) {
        val pages = dao.pagesOnce(doc.id)
        require(pages.isNotEmpty()) { "This document has no pages to export yet." }
        val pdf = PdfDocument()
        val sig = signatureFile(doc.id).takeIf { it.exists() }?.let { runCatching { BitmapFactory.decodeFile(it.absolutePath) }.getOrNull() }
        var rendered = 0
        pages.forEachIndexed { index, page ->
            val bmp = loadBitmap(page, quality.maxDim) ?: return@forEachIndexed
            rendered++
            val (pw, ph) = if (size == PageSize.FIT) {
                val scale = 612f / bmp.width; 612 to (bmp.height * scale).toInt().coerceAtLeast(1)
            } else size.wPt to size.hPt
            val info = PdfDocument.PageInfo.Builder(pw, ph, index + 1).create()
            val pdfPage = pdf.startPage(info)
            val canvas = pdfPage.canvas
            canvas.drawColor(Color.WHITE)
            val margin = if (size == PageSize.FIT) 0f else 24f
            val availW = pw - margin * 2; val availH = ph - margin * 2
            val scale = minOf(availW / bmp.width, availH / bmp.height)
            val dw = bmp.width * scale; val dh = bmp.height * scale
            val dx = (pw - dw) / 2; val dy = (ph - dh) / 2
            // Downscale to what the page can actually show (~216dpi) so a 50-page
            // document does not hold 50 full-resolution bitmaps in the PDF.
            val needW = (dw * 3).toInt().coerceAtLeast(1)
            val toDraw = if (bmp.width > needW) Bitmap.createScaledBitmap(bmp, needW, (bmp.height * needW / bmp.width).coerceAtLeast(1), true) else bmp
            canvas.drawBitmap(toDraw, null, RectF(dx, dy, dx + dw, dy + dh), Paint(Paint.FILTER_BITMAP_FLAG))
            if (toDraw !== bmp) toDraw.recycle()
            // Burn redactions
            val black = Paint().apply { color = Color.BLACK; style = Paint.Style.FILL }
            for (r in RedactRect.parseAll(page.redactions)) {
                canvas.drawRect(dx + r.x * dw, dy + r.y * dh, dx + (r.x + r.w) * dw, dy + (r.y + r.h) * dh, black)
            }
            if (sig != null && doc.signaturePage == index) {
                val sw = dw * 0.38f; val sh = sw * sig.height / sig.width
                canvas.drawBitmap(sig, null, RectF(dx + dw - sw - 12f, dy + dh - sh - 12f, dx + dw - 12f, dy + dh - 12f), Paint(Paint.FILTER_BITMAP_FLAG))
            }
            pdf.finishPage(pdfPage)
        }
        require(rendered > 0) { "Page files are missing — nothing to export." }
        pdf.writeTo(out); pdf.close()
    }

    fun storageBytes(): Long =
        File(context.filesDir, "docs").walkTopDown().filter { it.isFile }.sumOf { it.length() }

    data class ImportResult(val imported: Int, val duplicatesSkipped: Int)

    /**
     * Encrypted backup: ZIP(documents.json + page files + signatures) → AES-256-GCM.
     * Streamed through a temp file so a large vault never sits in memory whole.
     * Always free (export and import) — the user's data is never held hostage.
     */
    suspend fun exportBackup(password: CharArray, out: OutputStream) = withContext(Dispatchers.IO) {
        val docs = dao.documentsOnce(); val pages = dao.allPagesOnce()
        val json = JSONObject()
        json.put("version", 1)
        json.put("documents", JSONArray(docs.map { d -> JSONObject().apply {
            put("id", d.id); put("title", d.title); put("type", d.type); put("folder", d.folder)
            put("tags", d.tags); put("favorite", d.favorite); put("createdAt", d.createdAt)
            d.docDate?.let { put("docDate", it) }; d.expiryDate?.let { put("expiryDate", it) }
            d.total?.let { put("total", it) }; put("notes", d.notes); put("signaturePage", d.signaturePage)
        } }))
        json.put("pages", JSONArray(pages.map { p -> JSONObject().apply {
            put("docId", p.docId); put("position", p.position); put("fileName", p.fileName)
            put("ocrText", p.ocrText); put("rotation", p.rotation); put("filter", p.filter); put("redactions", p.redactions)
        } }))
        val tmp = File.createTempFile("foliovault-backup", ".zip", context.cacheDir)
        try {
            ZipOutputStream(FileOutputStream(tmp)).use { zip ->
                zip.putNextEntry(ZipEntry("documents.json")); zip.write(json.toString().toByteArray()); zip.closeEntry()
                for (p in pages) {
                    val f = pageFile(p); if (!f.exists()) continue
                    zip.putNextEntry(ZipEntry("docs/${p.docId}/${p.fileName}")); f.inputStream().use { it.copyTo(zip) }; zip.closeEntry()
                }
                for (d in docs) {
                    val sig = signatureFile(d.id); if (!sig.exists()) continue
                    zip.putNextEntry(ZipEntry("docs/${d.id}/signature.png")); sig.inputStream().use { it.copyTo(zip) }; zip.closeEntry()
                }
            }
            tmp.inputStream().use { BackupCrypto.encryptStream(it, out, password) }
        } finally { tmp.delete() }
    }

    /**
     * Import a backup as NEW documents (never overwrites). Documents already in the
     * vault (same title + creation time) are skipped, so restoring twice — or onto a
     * phone that already has them — does not duplicate everything. Wrong password or
     * a corrupt file throws before anything is written.
     */
    suspend fun importBackup(password: CharArray, input: InputStream): ImportResult = withContext(Dispatchers.IO) {
        val tmp = File.createTempFile("foliovault-restore", ".zip", context.cacheDir)
        try {
            // Decrypt fully first: GCM tag failure here = wrong password/corrupt, zero writes.
            FileOutputStream(tmp).use { BackupCrypto.decryptStream(input, it, password) }
            java.util.zip.ZipFile(tmp).use { zip ->
                val metaEntry = zip.getEntry("documents.json") ?: throw IOException("Backup missing metadata")
                require(metaEntry.size in 1..20_000_000) { "Backup metadata is not valid" }
                val json = JSONObject(zip.getInputStream(metaEntry).use { it.readBytes().decodeToString() })
                val docsJson = json.getJSONArray("documents"); val pagesJson = json.getJSONArray("pages")
                require(docsJson.length() <= 10_000 && pagesJson.length() <= 100_000) { "Backup is too large" }
                // Validate metadata fully before writing anything.
                for (i in 0 until docsJson.length()) docsJson.getJSONObject(i)
                for (i in 0 until pagesJson.length()) pagesJson.getJSONObject(i)
                var totalPageBytes = 0L
                val existing = dao.documentsOnce().map { it.title to it.createdAt }.toHashSet()
                val idMap = mutableMapOf<Long, Long>()
                var skipped = 0
                for (i in 0 until docsJson.length()) {
                    val d = docsJson.getJSONObject(i)
                    val title = d.optString("title", "Imported document")
                    val createdAt = d.optLong("createdAt", System.currentTimeMillis())
                    if ((title to createdAt) in existing) { skipped++; continue }
                    val newId = dao.insertDocument(DocumentEntity(
                        title = title.take(500), type = com.singhsec.scanvault.core.DocType.from(d.optString("type", "OTHER")).name,
                        folder = d.optString("folder", "Inbox").ifBlank { "Inbox" }.take(100), tags = d.optString("tags").take(1000),
                        favorite = d.optBoolean("favorite"), createdAt = createdAt,
                        docDate = if (d.has("docDate")) d.optLong("docDate") else null,
                        expiryDate = if (d.has("expiryDate")) d.optLong("expiryDate") else null,
                        total = if (d.has("total")) d.optString("total") else null,
                        notes = d.optString("notes").take(100_000), signaturePage = d.optInt("signaturePage", -1),
                    ))
                    idMap[d.optLong("id")] = newId
                    zip.getEntry("docs/${d.optLong("id")}/signature.png")?.let { entry ->
                        if (entry.size in 1..20_000_000) {
                            zip.getInputStream(entry).use { ins -> FileOutputStream(signatureFile(newId)).use { ins.copyTo(it) } }
                        }
                    }
                }
                for (i in 0 until pagesJson.length()) {
                    val pg = pagesJson.getJSONObject(i)
                    val newDoc = idMap[pg.optLong("docId")] ?: continue
                    val entry = zip.getEntry("docs/${pg.optLong("docId")}/${pg.optString("fileName")}") ?: continue
                    if (entry.size !in 1..60_000_000) continue // sanity cap per page image
                    totalPageBytes += entry.size
                    require(totalPageBytes <= 2_000_000_000L) { "Backup is too large" }
                    val name = "p${System.nanoTime()}.jpg"
                    zip.getInputStream(entry).use { ins -> FileOutputStream(File(docDir(newDoc), name)).use { ins.copyTo(it) } }
                    dao.insertPage(PageEntity(docId = newDoc, position = pg.optInt("position").coerceAtLeast(0), fileName = name,
                        ocrText = pg.optString("ocrText").take(1_000_000),
                        rotation = ((pg.optInt("rotation") % 360) + 360) % 360,
                        filter = pg.optString("filter", "COLOR").takeIf { it in setOf("COLOR", "BW", "ENHANCE") } ?: "COLOR",
                        redactions = com.singhsec.scanvault.core.RedactRect.serializeAll(
                            com.singhsec.scanvault.core.RedactRect.parseAll(pg.optString("redactions")))))
                }
                for ((_, newId) in idMap) {
                    val imported = dao.document(newId) ?: continue
                    val count = dao.pagesOnce(newId).size
                    if (imported.signaturePage >= count) dao.updateDocument(imported.copy(signaturePage = -1))
                }
                ImportResult(idMap.size, skipped)
            }
        } finally { tmp.delete() }
    }
}
