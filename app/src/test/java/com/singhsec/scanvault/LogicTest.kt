package com.singhsec.scanvault

import com.singhsec.scanvault.core.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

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
}
