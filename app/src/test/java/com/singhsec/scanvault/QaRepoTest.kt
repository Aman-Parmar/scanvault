package com.singhsec.scanvault

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.singhsec.scanvault.core.RedactRect
import com.singhsec.scanvault.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class QaRepoTest {
    private lateinit var context: Context
    private lateinit var repo: VaultRepo
    private lateinit var dao: VaultDao

    @Before fun setUp(): Unit = runBlocking {
        context = org.robolectric.RuntimeEnvironment.getApplication()
        repo = VaultRepo(context)
        dao = VaultDb.get(context).dao()
        dao.documentsOnce().forEach { repo.deleteDocument(it) }
        File(context.filesDir, "docs").deleteRecursively()
    }

    private fun bmp(w: Int = 120, h: Int = 160, color: Int = Color.WHITE): Bitmap =
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }

    @Test fun documentCrudFoldersFavoritesCascade(): Unit = runBlocking {
        val a = repo.createDocument("Lease")
        val b = repo.createDocument("Receipt")
        assertEquals(2, repo.count())
        val docA = repo.document(a)!!.copy(folder = "Home", tags = "rent,2026", favorite = true, expiryDate = 21000)
        repo.updateDocument(docA)
        assertEquals(listOf("Home", "Inbox"), repo.folders().first())
        assertEquals(a, repo.documents().first().first().id) // favorite first
        repo.addBitmapPage(a, bmp()); repo.addBitmapPage(a, bmp())
        assertEquals(2, repo.pagesOnce(a).size)
        val dir = File(context.filesDir, "docs/$a"); assertTrue(dir.exists())
        repo.deleteDocument(repo.document(a)!!)
        assertNull(repo.document(a)); assertTrue(repo.pagesOnce(a).isEmpty()); assertFalse(dir.exists())
        assertNotNull(repo.document(b))
    }

    @Test fun pageTransformsCropRotateFilter(): Unit = runBlocking {
        val id = repo.createDocument("Page")
        val pageId = repo.addBitmapPage(id, bmp(200, 100, Color.RED))
        var page = repo.pagesOnce(id).single(); assertEquals(pageId, page.id)
        assertEquals(200, repo.loadBitmap(page)!!.width)
        val rotated = page.copy(rotation = 90)
        val rb = repo.loadBitmap(rotated)!!; assertEquals(100, rb.width); assertEquals(200, rb.height)
        val bw = repo.applyPageTransforms(bmp(20, 20, Color.GRAY), page.copy(filter = "BW"))
        val px = bw.getPixel(0, 0); assertTrue(px == Color.BLACK || px == Color.WHITE)
        val enhanced = repo.applyPageTransforms(bmp(20, 20, Color.GRAY), page.copy(filter = "ENHANCE"))
        assertEquals(20, enhanced.width)
        // Crop keeps redaction glued and shrinks image; zero crop is a no-op.
        page = page.copy(redactions = RedactRect.serializeAll(listOf(RedactRect(0.4f, 0.4f, 0.2f, 0.2f))))
        repo.updatePage(page)
        repo.cropPage(page, 0f, 0f, 0f, 0f)
        assertEquals(200, repo.loadBitmap(repo.pagesOnce(id).single().copy(rotation = 0))!!.width)
        repo.cropPage(page, 0.1f, 0.1f, 0.1f, 0.1f)
        val croppedPage = repo.pagesOnce(id).single()
        assertTrue(repo.loadBitmap(croppedPage, 2480)!!.width in 159..160)
        val rect = RedactRect.parseAll(croppedPage.redactions).single()
        assertEquals(0.375f, rect.x, 0.001f)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repo.cropPage(croppedPage, 0.5f, 0f, 0.5f, 0f) }
        }
        Unit
    }

    @Test fun reorderDeleteSplitMergeSignatureTracking(): Unit = runBlocking {
        val id = repo.createDocument("Doc")
        repeat(4) { repo.addBitmapPage(id, bmp()) }
        var pages = repo.pagesOnce(id)
        repo.updateDocument(repo.document(id)!!.copy(signaturePage = 2))
        File(context.filesDir, "docs/$id/signature.png").writeBytes(byteArrayOf(1, 2, 3))
        // Move signed page (index2) to front: signature index follows it.
        repo.reorderPages(id, listOf(pages[2], pages[0], pages[1], pages[3]))
        assertEquals(0, repo.document(id)!!.signaturePage)
        pages = repo.pagesOnce(id)
        // Delete page before signature shifts index; deleting signed page clears it.
        repo.updateDocument(repo.document(id)!!.copy(signaturePage = 2))
        repo.deletePage(pages[0]); assertEquals(1, repo.document(id)!!.signaturePage)
        pages = repo.pagesOnce(id); assertEquals(listOf(0, 1, 2), pages.map { it.position })
        // Split after first page: signature (index1) moves to part 2 index0.
        val newId = repo.splitDocument(repo.document(id)!!, 0)!!
        assertEquals(1, repo.pagesOnce(id).size); assertEquals(2, repo.pagesOnce(newId).size)
        assertEquals(-1, repo.document(id)!!.signaturePage)
        assertEquals(0, repo.document(newId)!!.signaturePage)
        assertTrue(repo.signatureFile(newId).exists())
        assertNull(repo.splitDocument(repo.document(id)!!, 0))
        // Merge back: signature preserved at first merged signed page.
        repo.mergeDocuments(id, newId)
        assertNull(repo.document(newId)); assertEquals(3, repo.pagesOnce(id).size)
        assertEquals(1, repo.document(id)!!.signaturePage)
        assertTrue(repo.signatureFile(id).exists())
        repo.mergeDocuments(id, id) // self-merge no-op
        assertEquals(3, repo.pagesOnce(id).size)
    }

    @Test fun pdfExportAllSizesAndEmpty(): Unit = runBlocking {
        val empty = repo.createDocument("Empty")
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repo.buildPdf(repo.document(empty)!!, PageSize.A4, PdfQuality.BALANCED, ByteArrayOutputStream()) }
        }
        val id = repo.createDocument("Export")
        repo.addBitmapPage(id, bmp(300, 400))
        var page = repo.pagesOnce(id).single()
        repo.updatePage(page.copy(redactions = RedactRect.serializeAll(listOf(RedactRect(0.1f, 0.1f, 0.5f, 0.1f)))))
        // Signature bitmap on page 0.
        val sig = bmp(90, 36, Color.BLACK)
        repo.signatureFile(id).outputStream().use { sig.compress(Bitmap.CompressFormat.PNG, 100, it) }
        repo.updateDocument(repo.document(id)!!.copy(signaturePage = 0))
        val out = ByteArrayOutputStream()
        repo.buildPdf(repo.document(id)!!, PageSize.A4, PdfQuality.BALANCED, out)
        val bytes = out.toByteArray()
        assertTrue(bytes.size > 500)
        assertEquals("%PDF", String(bytes.copyOfRange(0, 4), Charsets.US_ASCII))
        // Missing page file: honest error, not an empty PDF.
        page = repo.pagesOnce(id).single(); repo.pageFile(page).delete()
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repo.buildPdf(repo.document(id)!!, PageSize.A4, PdfQuality.BALANCED, ByteArrayOutputStream()) }
        }
        Unit
    }

    @Test fun pdfExportLetterSmall(): Unit = runBlocking { pdfOnce(PageSize.LETTER, PdfQuality.SMALL) }
    @Test fun pdfExportFitHigh(): Unit = runBlocking { pdfOnce(PageSize.FIT, PdfQuality.HIGH) }

    private suspend fun pdfOnce(size: PageSize, quality: PdfQuality) {
        val id = repo.createDocument("Export $size")
        repo.addBitmapPage(id, bmp(300, 400))
        val out = ByteArrayOutputStream()
        repo.buildPdf(repo.document(id)!!, size, quality, out)
        assertEquals("%PDF", String(out.toByteArray().copyOfRange(0, 4), Charsets.US_ASCII))
    }

    @Test fun backupRoundTripDuplicatesWrongAndCorrupt(): Unit = runBlocking {
        val id = repo.createDocument("Passport")
        repo.updateDocument(repo.document(id)!!.copy(folder = "IDs", tags = "travel", expiryDate = 22000, signaturePage = 0))
        repo.addBitmapPage(id, bmp()); repo.addBitmapPage(id, bmp())
        val p0 = repo.pagesOnce(id)[0]
        repo.updatePage(p0.copy(ocrText = "passport text", rotation = 90, filter = "BW",
            redactions = RedactRect.serializeAll(listOf(RedactRect(0.1f, 0.1f, 0.2f, 0.1f)))))
        repo.signatureFile(id).writeBytes(byteArrayOf(9, 9, 9))
        val out = ByteArrayOutputStream()
        repo.exportBackup("correct-password".toCharArray(), out)
        val bytes = out.toByteArray(); assertTrue(bytes.size > 100)
        // Wrong password and corrupt file: throw, nothing imported.
        assertThrows(Exception::class.java) {
            runBlocking { repo.importBackup("wrong-password".toCharArray(), ByteArrayInputStream(bytes)) }
        }
        assertThrows(Exception::class.java) {
            runBlocking { repo.importBackup("correct-password".toCharArray(), ByteArrayInputStream(byteArrayOf(1, 2, 3))) }
        }
        assertEquals(1, repo.count())
        // Duplicate restore skips existing title+createdAt.
        val dup = repo.importBackup("correct-password".toCharArray(), ByteArrayInputStream(bytes))
        assertEquals(0, dup.imported); assertEquals(1, dup.duplicatesSkipped)
        // Fresh vault restore brings doc, pages, OCR, redactions, signature.
        repo.deleteDocument(repo.document(id)!!)
        val restored = repo.importBackup("correct-password".toCharArray(), ByteArrayInputStream(bytes))
        assertEquals(1, restored.imported)
        val doc = repo.documents().first().single()
        assertEquals("Passport", doc.title); assertEquals("IDs", doc.folder); assertEquals(0, doc.signaturePage)
        val pages = repo.pagesOnce(doc.id); assertEquals(2, pages.size)
        assertEquals("passport text", pages[0].ocrText); assertEquals(90, pages[0].rotation)
        assertEquals(1, RedactRect.parseAll(pages[0].redactions).size)
        assertTrue(repo.signatureFile(doc.id).exists())
        assertTrue(repo.storageBytes() > 0)
    }

    @Test fun settingsStoreRoundTrip(): Unit = runBlocking {
        val store = SettingsStore(context)
        store.setOnboarded(); store.setDarkMode("DARK"); store.setAutoLock(15)
        store.setFlagSecure(true); store.setReminders(false, 14); store.setProCached(true)
        store.setLock(true, "hash", "salt")
        var s = store.flow.first()
        assertTrue(s.onboarded); assertEquals("DARK", s.darkMode); assertEquals(15, s.autoLockMinutes)
        assertTrue(s.flagSecure); assertFalse(s.remindersEnabled); assertEquals(14, s.reminderDays)
        assertTrue(s.isProCached); assertTrue(s.lockEnabled); assertEquals("hash", s.pinHash)
        store.setLock(false); s = store.flow.first()
        assertFalse(s.lockEnabled); assertEquals("", s.pinHash); assertEquals("", s.pinSalt)
    }
}
