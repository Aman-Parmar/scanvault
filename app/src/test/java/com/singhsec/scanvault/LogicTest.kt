package com.singhsec.scanvault

import com.singhsec.scanvault.core.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class LogicTest {
    @Test fun receiptExtraction() {
        val text = """
            CORNER GROCERY
            12/20/2026
            Milk 4.50
            Bread 3.25
            Subtotal 7.75
            Tax 0.62
            Total $8.37
            Thank you for shopping
        """.trimIndent()
        val g = OcrExtract.guess(text)
        assertEquals("CORNER GROCERY", g.title)
        assertEquals("$8.37", g.total)
        assertEquals(LocalDate.of(2026, 12, 20), g.date)
        assertEquals(DocType.RECEIPT, g.type)
        assertNull(g.expiry)
    }

    @Test fun idExpiryExtraction() {
        val text = "DRIVER LICENSE\nSample Person\nDOB 01/02/1990\nEXP 03/15/2028"
        val g = OcrExtract.guess(text)
        assertEquals(DocType.ID, g.type)
        assertEquals(LocalDate.of(2028, 3, 15), g.expiry)
    }

    @Test fun warrantyAndMonthDate() {
        val g = OcrExtract.guess("Washer Warranty\nSerial Number ABC123\nWarranty until June 5, 2027")
        assertEquals(DocType.WARRANTY, g.type)
        assertEquals(LocalDate.of(2027, 6, 5), g.expiry)
    }

    @Test fun expiryStates() {
        val today = LocalDate.of(2026, 12, 23)
        assertEquals(ExpiryState.EXPIRED, Expiry.state(today.minusDays(1), today))
        assertEquals(ExpiryState.URGENT, Expiry.state(today.plusDays(3), today))
        assertEquals(ExpiryState.SOON, Expiry.state(today.plusDays(20), today))
        assertEquals(ExpiryState.OK, Expiry.state(today.plusDays(90), today))
        assertEquals(ExpiryState.NONE, Expiry.state(null, today))
        assertEquals("Expires tomorrow", Expiry.label(today.plusDays(1), today))
    }

    @Test fun pageOps() {
        assertEquals(listOf("b", "a", "c"), PageOps.move(listOf("a", "b", "c"), 0, 1))
        assertEquals(listOf("a", "b", "c"), PageOps.merge(listOf("a"), listOf("b", "c")))
        val (head, tail) = PageOps.split(listOf(1, 2, 3, 4), 1)!!
        assertEquals(listOf(1, 2), head); assertEquals(listOf(3, 4), tail)
        assertNull(PageOps.split(listOf(1, 2), 1))
        assertEquals(listOf(1, 3), PageOps.remove(listOf(1, 2, 3), 1))
    }

    @Test fun backupCryptoRoundTripAndWrongPassword() {
        val plain = "hello vault".toByteArray()
        val enc = BackupCrypto.encrypt(plain, "correct horse".toCharArray())
        assertFalse(enc.contentEquals(plain))
        assertArrayEquals(plain, BackupCrypto.decrypt(enc, "correct horse".toCharArray()))
        assertThrows(Exception::class.java) { BackupCrypto.decrypt(enc, "wrong".toCharArray()) }
        assertThrows(IllegalArgumentException::class.java) { BackupCrypto.decrypt(plain, "x".toCharArray()) }
    }

    @Test fun entitlementNeverLocksData() {
        assertTrue(Entitlement.canAddDocument(9, false))
        assertFalse(Entitlement.canAddDocument(10, false))
        assertTrue(Entitlement.canAddDocument(10_000, true))
        assertTrue(Entitlement.canExport(false))
        assertTrue(Entitlement.canOpenExisting(false))
    }

    @Test fun redactRectRoundTrip() {
        val rects = listOf(RedactRect(0.1f, 0.2f, 0.3f, 0.05f), RedactRect(0f, 0f, 1f, 0.1f))
        assertEquals(rects, RedactRect.parseAll(RedactRect.serializeAll(rects)))
    }

    @Test fun redactRectRotatesWithPage() {
        // Box over top-left content must land top-right after a 90° CW rotation.
        val r = RedactRect(0.1f, 0.05f, 0.3f, 0.1f).rotated90()
        assertEquals(0.85f, r.x, 0.001f); assertEquals(0.1f, r.y, 0.001f)
        assertEquals(0.1f, r.w, 0.001f); assertEquals(0.3f, r.h, 0.001f)
        // Four rotations return to the original.
        val back = r.rotated90().rotated90().rotated90()
        assertEquals(0.1f, back.x, 0.001f); assertEquals(0.05f, back.y, 0.001f)
    }

    @Test fun redactRectCropsWithPage() {
        // Symmetric 10% crop: center box grows relative to the smaller page.
        val r = RedactRect(0.4f, 0.4f, 0.2f, 0.2f).cropped(0.1f, 0.1f, 0.1f, 0.1f)!!
        assertEquals(0.375f, r.x, 0.001f); assertEquals(0.25f, r.w, 0.001f)
        // Box entirely in the cropped-away edge disappears; partial box is clipped.
        assertNull(RedactRect(0f, 0.4f, 0.08f, 0.2f).cropped(0.1f, 0.1f, 0.1f, 0.1f))
        val clipped = RedactRect(0.05f, 0.4f, 0.2f, 0.2f).cropped(0.1f, 0.1f, 0.1f, 0.1f)!!
        assertEquals(0f, clipped.x, 0.001f)
        assertTrue(clipped.x + clipped.w <= 1f)
    }

    @Test fun backupCryptoStreamingRoundTripAndFailures() {
        val plain = ByteArray(300_000) { (it % 251).toByte() } // > one stream chunk
        val enc = ByteArrayOutputStream()
        BackupCrypto.encryptStream(ByteArrayInputStream(plain), enc, "hunter2-hunter2".toCharArray())
        val dec = ByteArrayOutputStream()
        BackupCrypto.decryptStream(ByteArrayInputStream(enc.toByteArray()), dec, "hunter2-hunter2".toCharArray())
        assertArrayEquals(plain, dec.toByteArray())
        // Stream format is the same v1 format as the byte-array API.
        assertArrayEquals(plain, BackupCrypto.decrypt(enc.toByteArray(), "hunter2-hunter2".toCharArray()))
        assertThrows(Exception::class.java) {
            BackupCrypto.decryptStream(ByteArrayInputStream(enc.toByteArray()), ByteArrayOutputStream(), "wrong".toCharArray())
        }
        val corrupt = enc.toByteArray().also { it[it.size - 1] = (it[it.size - 1] + 1).toByte() }
        assertThrows(Exception::class.java) {
            BackupCrypto.decryptStream(ByteArrayInputStream(corrupt), ByteArrayOutputStream(), "hunter2-hunter2".toCharArray())
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCrypto.decryptStream(ByteArrayInputStream("not a backup".toByteArray()), ByteArrayOutputStream(), "x".toCharArray())
        }
    }

    @Test fun pinHashVerifyNewAndLegacy() {
        val salt = PinHash.newSalt()
        val stored = PinHash.hash("1234", salt)
        assertTrue(stored.startsWith("pbkdf2$"))
        assertTrue(PinHash.verify("1234", salt, stored))
        assertFalse(PinHash.verify("9999", salt, stored))
        // Legacy single-SHA-256 hashes from v1 still verify.
        val legacy = java.security.MessageDigest.getInstance("SHA-256")
            .digest("$salt:1234".toByteArray()).joinToString("") { "%02x".format(it) }
        assertTrue(PinHash.verify("1234", salt, legacy))
        assertFalse(PinHash.verify("1234", salt, ""))
    }

    @Test fun ocrIgnoresBirthDateAndBareIntegers() {
        val g = OcrExtract.guess("DRIVER LICENSE\nDOB 01/02/1990\nEXP 03/15/2028\nLicense 987654321")
        assertEquals(LocalDate.of(2028, 3, 15), g.expiry)
        assertNull(g.date) // DOB must not become the document date
        assertNull(g.total) // bare license number is not money
    }

    @Test fun expiryDueSortsSoonestFirst() {
        val today = LocalDate.of(2026, 12, 23)
        val items = listOf(today.plusDays(26), today.plusDays(5), today.plusDays(90), null, today.minusDays(2))
        val due = Expiry.due(items, { it }, today, windowDays = 30)
        assertEquals(listOf(today.minusDays(2), today.plusDays(5), today.plusDays(26)), due)
    }
}
