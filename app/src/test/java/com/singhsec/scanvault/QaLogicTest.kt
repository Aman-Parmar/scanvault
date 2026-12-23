package com.singhsec.scanvault

import com.singhsec.scanvault.core.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate

class QaLogicTest {
    private val today = LocalDate.of(2026, 12, 23)

    @Test fun expiryEveryBoundary() {
        assertEquals(ExpiryState.NONE, Expiry.state(null, today))
        assertEquals(ExpiryState.EXPIRED, Expiry.state(today.minusDays(365), today))
        assertEquals(ExpiryState.EXPIRED, Expiry.state(today.minusDays(1), today))
        assertEquals(ExpiryState.URGENT, Expiry.state(today, today))
        assertEquals(ExpiryState.URGENT, Expiry.state(today.plusDays(7), today))
        assertEquals(ExpiryState.SOON, Expiry.state(today.plusDays(8), today))
        assertEquals(ExpiryState.SOON, Expiry.state(today.plusDays(30), today))
        assertEquals(ExpiryState.OK, Expiry.state(today.plusDays(31), today))
        assertEquals("No expiry date", Expiry.label(null, today))
        assertEquals("Expired 2 days ago", Expiry.label(today.minusDays(2), today))
        assertEquals("Expired yesterday", Expiry.label(today.minusDays(1), today))
        assertEquals("Expires today", Expiry.label(today, today))
        assertEquals("Expires tomorrow", Expiry.label(today.plusDays(1), today))
        assertEquals("Expires in 30 days", Expiry.label(today.plusDays(30), today))
        assertTrue(Expiry.label(today.plusDays(31), today).startsWith("Expires Jan"))
        assertNull(Expiry.daysUntil(null, today))
        assertEquals(-7L, Expiry.daysUntil(today.minusDays(7), today))
    }

    @Test fun expiryDueWindowAndReminderCutoffData() {
        val items = listOf(-8L, -7L, 0L, 7L, 30L, 31L).map { today.plusDays(it) } + listOf<LocalDate?>(null)
        assertEquals(
            listOf(today.minusDays(8), today.minusDays(7), today, today.plusDays(7), today.plusDays(30)),
            Expiry.due(items, { it }, today, 30),
        )
        assertEquals(listOf(today.minusDays(7), today), Expiry.due(items, { it }, today, 0)
            .filter { (Expiry.daysUntil(it, today) ?: 0) >= -7 })
        assertTrue(Expiry.due(emptyList<LocalDate>(), { it }, today).isEmpty())
    }

    @Test fun docTypeFallbackAndLabels() {
        assertEquals(DocType.OTHER, DocType.from("bogus"))
        assertEquals(DocType.OTHER, DocType.from(""))
        DocType.entries.forEach { assertEquals(it, DocType.from(it.name)); assertTrue(it.label.isNotBlank()) }
    }

    @Test fun ocrEmptyAndGarbage() {
        listOf("", "   \n\n", "!!! ###", "123456789").forEach { text ->
            val g = OcrExtract.guess(text)
            assertNull(g.total); assertNull(g.date); assertNull(g.expiry); assertEquals(DocType.OTHER, g.type)
        }
        assertNull(OcrExtract.guess("").title)
    }

    @Test fun ocrEveryType() {
        assertEquals(DocType.ID, OcrExtract.guess("Passport\nSample Person").type)
        assertEquals(DocType.WARRANTY, OcrExtract.guess("Guarantee\nModel Number X1").type)
        assertEquals(DocType.CONTRACT, OcrExtract.guess("Lease agreement\nTerms and conditions").type)
        assertEquals(DocType.MEDICAL, OcrExtract.guess("Clinic\nPatient summary\nPrescription").type)
        assertEquals(DocType.TAX, OcrExtract.guess("Form 1040\nTax return").type)
        assertEquals(DocType.RECEIPT, OcrExtract.guess("Receipt\nCashier\nSubtotal 1.00").type)
    }

    @Test fun ocrDatesAllFormatsAndInvalid() {
        assertEquals(listOf(LocalDate.of(2027, 1, 5)), OcrExtract.parseDatesIn("2027-01-05"))
        assertEquals(listOf(LocalDate.of(2027, 1, 5)), OcrExtract.parseDatesIn("01/05/2027"))
        assertEquals(listOf(LocalDate.of(2027, 1, 5)), OcrExtract.parseDatesIn("01/05/27"))
        assertEquals(listOf(LocalDate.of(2027, 1, 5)), OcrExtract.parseDatesIn("January 5, 2027"))
        assertEquals(listOf(LocalDate.of(2027, 1, 5)), OcrExtract.parseDatesIn("Jan. 5 2027"))
        assertTrue(OcrExtract.parseDatesIn("2027-02-31").isEmpty())
        assertTrue(OcrExtract.parseDatesIn("13/40/2027").isEmpty())
        assertTrue(OcrExtract.parseDatesIn("no dates").isEmpty())
    }

    @Test fun ocrTotalsAndExpiryPriority() {
        val g = OcrExtract.guess("Store\nItem $99.99\nGrand total $1,234.56\nValid through 2028-03-04\nDate 2026-01-02")
        assertEquals("$1,234.56", g.total)
        assertEquals(LocalDate.of(2028, 3, 4), g.expiry)
        assertEquals(LocalDate.of(2026, 1, 2), g.date)
        assertEquals("$12.00", OcrExtract.guess("Cafe\nCoffee 12.00").total)
        assertEquals("$5.00", OcrExtract.guess("Cafe\nTotal 5").total)
        assertNull(OcrExtract.guess("Serial 123456\nYear 2026").total)
    }

    @Test fun pageOpsEdges() {
        assertEquals(listOf(1, 2, 3), PageOps.move(listOf(1, 2, 3), -1, 1))
        assertEquals(listOf(1, 2, 3), PageOps.move(listOf(1, 2, 3), 0, 9))
        assertEquals(listOf(1, 2, 3), PageOps.move(listOf(1, 2, 3), 1, 1))
        assertEquals(listOf(3, 1, 2), PageOps.move(listOf(1, 2, 3), 2, 0))
        assertEquals(emptyList<Int>(), PageOps.merge(emptyList<Int>(), emptyList()))
        assertNull(PageOps.split(listOf(1), 0)); assertNull(PageOps.split(listOf(1, 2), -1))
        assertEquals(listOf(1) to listOf(2), PageOps.split(listOf(1, 2), 0))
        assertEquals(listOf(1, 2), PageOps.remove(listOf(1, 2), 5))
        assertEquals(emptyList<Int>(), PageOps.remove(listOf(1), 0))
    }

    @Test fun entitlementBoundariesAndLapse() {
        assertTrue(Entitlement.canAddDocument(0, false))
        assertTrue(Entitlement.canAddDocument(9, false))
        assertFalse(Entitlement.canAddDocument(10, false))
        assertFalse(Entitlement.canAddDocument(11, false)) // lapsed Pro over limit: no new docs
        assertTrue(Entitlement.canAddDocument(11, true))
        assertTrue(Entitlement.canExport(false)); assertTrue(Entitlement.canOpenExisting(false))
    }

    @Test fun searchFreeMetadataProOcr() {
        val ocr = listOf("washer serial abc")
        assertTrue(DocSearch.matches("", "x", "y", "", "Other", ocr, false))
        assertTrue(DocSearch.matches("WASH", "Washer warranty", "Home", "", "Warranty", ocr, false))
        assertTrue(DocSearch.matches("home", "x", "Home", "", "Other", ocr, false))
        assertTrue(DocSearch.matches("appliances", "x", "Home", "appliances,kitchen", "Other", ocr, false))
        assertTrue(DocSearch.matches("warranty", "x", "Home", "", "Warranty", ocr, false))
        assertFalse(DocSearch.matches("serial", "x", "Home", "", "Other", ocr, false))
        assertTrue(DocSearch.matches("serial", "x", "Home", "", "Other", ocr, true))
        assertEquals("", DocSearch.snippet("serial", ocr, false))
        assertTrue(DocSearch.snippet("serial", ocr, true).contains("serial"))
        assertEquals("", DocSearch.snippet("missing", ocr, true))
    }

    @Test fun backupEmptyCorruptTruncatedTampered() {
        val empty = BackupCrypto.encrypt(ByteArray(0), "password123".toCharArray())
        assertArrayEquals(ByteArray(0), BackupCrypto.decrypt(empty, "password123".toCharArray()))
        val enc = BackupCrypto.encrypt("vault".toByteArray(), "password123".toCharArray())
        assertThrows(Exception::class.java) { BackupCrypto.decrypt(enc.copyOf(enc.size - 1), "password123".toCharArray()) }
        assertThrows(Exception::class.java) {
            BackupCrypto.decrypt(enc.also { it[10] = (it[10] + 1).toByte() }, "password123".toCharArray())
        }
        assertThrows(IllegalArgumentException::class.java) { BackupCrypto.decrypt(ByteArray(10), "x".toCharArray()) }
        assertThrows(Exception::class.java) {
            BackupCrypto.decryptStream(ByteArrayInputStream(enc.copyOf(20)), ByteArrayOutputStream(), "password123".toCharArray())
        }
        // Different encryptions of same plaintext differ (random salt/IV).
        assertFalse(enc.contentEquals(BackupCrypto.encrypt("vault".toByteArray(), "password123".toCharArray())))
    }

    @Test fun pinWrongSaltAndMalformed() {
        val salt = PinHash.newSalt(); val other = PinHash.newSalt()
        assertNotEquals(salt, other); assertEquals(32, salt.length)
        val stored = PinHash.hash("0420", salt)
        assertTrue(PinHash.verify("0420", salt, stored))
        assertFalse(PinHash.verify("0421", salt, stored))
        assertFalse(PinHash.verify("0420", other, stored))
        assertFalse(PinHash.verify("0420", salt, "pbkdf2\$00"))
        assertFalse(PinHash.verify("", salt, stored))
    }

    @Test fun redactParseValidationAndTransforms() {
        assertTrue(RedactRect.parseAll("").isEmpty())
        assertTrue(RedactRect.parseAll("garbage;1,2,3;NaN,0,0.5,0.5").isEmpty())
        assertEquals(listOf(RedactRect(0.9f, 0f, 0.1f, 0.5f)), RedactRect.parseAll("0.9,0,0.5,0.5"))
        assertTrue(RedactRect.parseAll("-1,-1,0,0").isEmpty())
        val r = RedactRect(0.1f, 0.1f, 0.2f, 0.1f)
        // Rotate then crop symmetric: still inside page, positive size.
        val moved = r.rotated90().cropped(0.05f, 0.05f, 0.05f, 0.05f)!!
        assertTrue(moved.x >= 0f && moved.y >= 0f && moved.x + moved.w <= 1.001f && moved.y + moved.h <= 1.001f)
        assertNull(r.cropped(0.5f, 0f, 0.5f, 0f))
        assertNull(r.cropped(-0.1f, 0f, 0f, 0f))
        assertNull(r.cropped(Float.NaN, 0f, 0f, 0f))
        assertEquals(r, r.cropped(0f, 0f, 0f, 0f))
    }

    @Test fun formatBytesAllUnits() {
        assertEquals("0 B", formatBytes(0)); assertEquals("1023 B", formatBytes(1023))
        assertEquals("1 KB", formatBytes(1024)); assertEquals("1.0 MB", formatBytes(1024 * 1024))
        assertEquals("1.00 GB", formatBytes(1024L * 1024 * 1024))
    }
}
