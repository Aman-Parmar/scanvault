package com.singhsec.scanvault.core

import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

enum class DocType(val label: String) {
    RECEIPT("Receipt"), ID("ID"), WARRANTY("Warranty"), CONTRACT("Contract"),
    MEDICAL("Medical"), TAX("Tax"), OTHER("Other");
    companion object { fun from(name: String) = entries.firstOrNull { it.name == name } ?: OTHER }
}

enum class ExpiryState { NONE, OK, SOON, URGENT, EXPIRED }

object Expiry {
    fun daysUntil(expiry: LocalDate?, today: LocalDate = LocalDate.now()): Long? =
        expiry?.let { ChronoUnit.DAYS.between(today, it) }

    fun state(expiry: LocalDate?, today: LocalDate = LocalDate.now()): ExpiryState {
        val d = daysUntil(expiry, today) ?: return ExpiryState.NONE
        return when {
            d < 0 -> ExpiryState.EXPIRED
            d <= 7 -> ExpiryState.URGENT
            d <= 30 -> ExpiryState.SOON
            else -> ExpiryState.OK
        }
    }

    fun label(expiry: LocalDate?, today: LocalDate = LocalDate.now()): String {
        val d = daysUntil(expiry, today) ?: return "No expiry date"
        return when {
            d < -1 -> "Expired ${-d} days ago"
            d == -1L -> "Expired yesterday"
            d == 0L -> "Expires today"
            d == 1L -> "Expires tomorrow"
            d <= 30 -> "Expires in $d days"
            else -> "Expires ${expiry!!.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))}"
        }
    }

    /** Documents needing a reminder: expired or within [windowDays], soonest first. */
    fun <T> due(items: List<T>, expiryOf: (T) -> LocalDate?, today: LocalDate = LocalDate.now(), windowDays: Long = 30): List<T> =
        items.filter { val d = daysUntil(expiryOf(it), today); d != null && d <= windowDays }
            .sortedBy { daysUntil(expiryOf(it), today) }
}

data class OcrGuess(
    val title: String?,
    val total: String?,
    val date: LocalDate?,
    val expiry: LocalDate?,
    val type: DocType,
)

/** Heuristics over OCR text. Suggestions only — always editable, never silently applied to money/dates without showing the user. */
object OcrExtract {
    private val money = Regex("""(?:[$€£]\s*)?(\d{1,3}(?:,\d{3})*(?:\.\d{2})?|\d+\.\d{2})""")
    private val totalLine = Regex("""(?i)\b(grand\s+total|total\s+due|amount\s+due|balance\s+due|total)\b""")
    private val isoDate = Regex("""\b(20\d{2})[-/](0?[1-9]|1[0-2])[-/](0?[1-9]|[12]\d|3[01])\b""")
    private val usDate = Regex("""\b(0?[1-9]|1[0-2])[/-](0?[1-9]|[12]\d|3[01])[/-](20\d{2}|\d{2})\b""")
    private val monthDate = Regex("""(?i)\b(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\.?\s+(\d{1,2}),?\s+(20\d{2})\b""")
    private val expiryLine = Regex("""(?i)\b(exp|expiry|expires|expiration|valid\s+(?:until|thru|through)|renewal|warranty\s+(?:until|ends))\b""")
    private val months = listOf("jan","feb","mar","apr","may","jun","jul","aug","sep","oct","nov","dec")

    fun parseDatesIn(line: String): List<LocalDate> {
        val out = mutableListOf<LocalDate>()
        isoDate.findAll(line).forEach { m ->
            runCatching { out += LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()) }
        }
        usDate.findAll(line).forEach { m ->
            var y = m.groupValues[3].toInt(); if (y < 100) y += 2000
            runCatching { out += LocalDate.of(y, m.groupValues[1].toInt(), m.groupValues[2].toInt()) }
        }
        monthDate.findAll(line).forEach { m ->
            val mo = months.indexOf(m.groupValues[1].lowercase().take(3)) + 1
            if (mo > 0) runCatching { out += LocalDate.of(m.groupValues[3].toInt(), mo, m.groupValues[2].toInt()) }
        }
        return out
    }

    fun guess(text: String): OcrGuess {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val lower = text.lowercase()
        val type = when {
            listOf("driver license", "driver's license", "passport", "identity card", "identification").any { it in lower } -> DocType.ID
            listOf("warranty", "guarantee", "serial number", "model number").any { it in lower } -> DocType.WARRANTY
            listOf("agreement", "contract", "terms and conditions", "lease").any { it in lower } -> DocType.CONTRACT
            listOf("patient", "diagnosis", "prescription", "clinic", "hospital").any { it in lower } -> DocType.MEDICAL
            listOf("form 1040", "w-2", "1099", "tax return", "internal revenue").any { it in lower } -> DocType.TAX
            listOf("receipt", "subtotal", "cashier", "change due", "thank you for shopping").any { it in lower } -> DocType.RECEIPT
            else -> DocType.OTHER
        }
        // Total: prefer a money value on a "total" line (largest such), else largest money value.
        val totalCandidates = lines.filter { totalLine.containsMatchIn(it) }
            .flatMap { money.findAll(it).map { m -> m.groupValues[1].replace(",", "") } }
            .mapNotNull { it.toDoubleOrNull() }
        // Fallback only trusts values that look like money (currency symbol or cents),
        // never bare integers (serials, years, account fragments).
        val strictMoney = Regex("""(?:[$€£]\s*\d[\d,]*(?:\.\d{2})?|\d[\d,]*\.\d{2})""")
        val allMoney = strictMoney.findAll(text).map { it.value.replace(Regex("[^0-9.]"), "") }
            .mapNotNull { it.toDoubleOrNull() }.toList()
        val totalValue = totalCandidates.maxOrNull() ?: allMoney.maxOrNull()
        val total = totalValue?.let { "$" + "%,.2f".format(it) }
        // Expiry: date on an expiry-labelled line. Document date: first plausible date not on an expiry line.
        var expiry: LocalDate? = null
        var date: LocalDate? = null
        for (line in lines) {
            val dates = parseDatesIn(line)
            if (dates.isEmpty()) continue
            if (expiryLine.containsMatchIn(line)) { if (expiry == null) expiry = dates.first() }
            // Never take a birth date as the document date (IDs print DOB prominently).
            else if (date == null && !Regex("(?i)\\b(dob|date of birth|born)\\b").containsMatchIn(line)) date = dates.first()
        }
        // Title: first line that looks like a name (letters, 3..48 chars, not mostly digits).
        val title = lines.firstOrNull { l ->
            l.length in 3..48 && l.count { it.isLetter() } >= 3 && l.count { it.isDigit() } <= l.length / 3 &&
                !totalLine.containsMatchIn(l) && parseDatesIn(l).isEmpty()
        }?.replace(Regex("\\s+"), " ")
        return OcrGuess(title, total, date, expiry, type)
    }
}

/** Pure page-list operations (merge/split/reorder) so they are unit-testable without Android. */
object PageOps {
    fun <T> move(pages: List<T>, from: Int, to: Int): List<T> {
        if (from !in pages.indices || to !in pages.indices || from == to) return pages
        val m = pages.toMutableList(); val item = m.removeAt(from); m.add(to, item); return m
    }
    fun <T> merge(a: List<T>, b: List<T>): List<T> = a + b
    /** Split after index [at] (inclusive) into (head, tail). Null if it would create an empty part. */
    fun <T> split(pages: List<T>, at: Int): Pair<List<T>, List<T>>? {
        if (at < 0 || at >= pages.size - 1) return null
        return pages.subList(0, at + 1).toList() to pages.subList(at + 1, pages.size).toList()
    }
    fun <T> remove(pages: List<T>, index: Int): List<T> =
        if (index in pages.indices) pages.filterIndexed { i, _ -> i != index } else pages
}

object Entitlement {
    const val FREE_DOC_LIMIT = 10
    fun canAddDocument(currentCount: Int, isPro: Boolean) = isPro || currentCount < FREE_DOC_LIMIT
    // Export and opening existing documents are ALWAYS allowed, Pro or not.
    fun canExport(isPro: Boolean) = true
    fun canOpenExisting(isPro: Boolean) = true
}

/**
 * Encrypted backup format v1: magic "FVBK1" | salt(16) | iv(12) | AES-256-GCM ciphertext.
 * Key: PBKDF2WithHmacSHA256, 210,000 iterations. Plaintext is a ZIP of documents + metadata JSON.
 */
object BackupCrypto {
    private val MAGIC = "FVBK1".toByteArray(Charsets.US_ASCII)
    private const val ITERATIONS = 210_000
    private fun key(password: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, ITERATIONS, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }
    fun encrypt(plain: ByteArray, password: CharArray, random: SecureRandom = SecureRandom()): ByteArray {
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        return MAGIC + salt + iv + cipher.doFinal(plain)
    }
    /** Streaming variants: same v1 format, constant memory for large vaults. */
    fun encryptStream(input: InputStream, out: OutputStream, password: CharArray, random: SecureRandom = SecureRandom()) {
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        out.write(MAGIC); out.write(salt); out.write(iv)
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buf); if (n < 0) break
            cipher.update(buf, 0, n)?.let { out.write(it) }
        }
        out.write(cipher.doFinal()); out.flush()
    }

    /** Throws on wrong password / corruption (GCM tag) before returning anything usable. */
    fun decryptStream(input: InputStream, out: OutputStream, password: CharArray) {
        val header = ByteArray(MAGIC.size + 16 + 12)
        var read = 0
        while (read < header.size) {
            val n = input.read(header, read, header.size - read)
            require(n >= 0) { "Not a FolioVault backup" }
            read += n
        }
        require(header.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) { "Not a FolioVault backup" }
        val salt = header.copyOfRange(MAGIC.size, MAGIC.size + 16)
        val iv = header.copyOfRange(MAGIC.size + 16, MAGIC.size + 28)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buf); if (n < 0) break
            cipher.update(buf, 0, n)?.let { out.write(it) }
        }
        out.write(cipher.doFinal()); out.flush() // tag check happens here
    }

    fun decrypt(data: ByteArray, password: CharArray): ByteArray {
        require(data.size > MAGIC.size + 16 + 12) { "Not a FolioVault backup" }
        require(data.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) { "Not a FolioVault backup" }
        val salt = data.copyOfRange(MAGIC.size, MAGIC.size + 16)
        val iv = data.copyOfRange(MAGIC.size + 16, MAGIC.size + 28)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        return cipher.doFinal(data.copyOfRange(MAGIC.size + 28, data.size)) // throws on wrong password (GCM tag)
    }
}

object PinHash {
    // PBKDF2 (210k) — a bare SHA-256 of a 4-digit PIN falls instantly if the hash leaks.
    fun hash(pin: String, salt: String): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt.toByteArray(Charsets.UTF_8), 210_000, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return "pbkdf2$" + bytes.joinToString("") { "%02x".format(it) }
    }
    fun verify(pin: String, salt: String, stored: String): Boolean {
        if (stored.isEmpty()) return false
        val candidate = if (stored.startsWith("pbkdf2$")) hash(pin, salt) else {
            // Legacy v1 hashes (single SHA-256) still unlock; next PIN change upgrades.
            MessageDigest.getInstance("SHA-256")
                .digest("$salt:$pin".toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        }
        return MessageDigest.isEqual(candidate.toByteArray(), stored.toByteArray())
    }
    fun newSalt(random: SecureRandom = SecureRandom()): String =
        ByteArray(16).also { random.nextBytes(it) }.joinToString("") { "%02x".format(it) }
}

/** Normalized (0..1) redaction rectangle on a page. Serialized as "x,y,w,h;x,y,w,h". */
data class RedactRect(val x: Float, val y: Float, val w: Float, val h: Float) {
    fun serialize() = "$x,$y,$w,$h"
    companion object {
        fun parseAll(s: String): List<RedactRect> = s.split(";").mapNotNull { part ->
            val v = part.split(",").mapNotNull { it.toFloatOrNull() }
            if (v.size != 4 || v.any { !it.isFinite() }) return@mapNotNull null
            val x = v[0].coerceIn(0f, 1f); val y = v[1].coerceIn(0f, 1f)
            val w = v[2].coerceIn(0f, 1f - x); val h = v[3].coerceIn(0f, 1f - y)
            if (w > 0f && h > 0f) RedactRect(x, y, w, h) else null
        }
        fun serializeAll(list: List<RedactRect>) = list.joinToString(";") { it.serialize() }
    }
}

/** Redaction rect transforms so boxes stay glued to content after rotate/crop. */
fun RedactRect.rotated90(): RedactRect = RedactRect(1f - (y + h), x, h, w)

fun RedactRect.cropped(left: Float, top: Float, right: Float, bottom: Float): RedactRect? {
    if (listOf(left, top, right, bottom).any { !it.isFinite() || it < 0f } || left + right >= 1f || top + bottom >= 1f) return null
    val nx = (x - left) / (1f - left - right)
    val ny = (y - top) / (1f - top - bottom)
    val nw = w / (1f - left - right)
    val nh = h / (1f - top - bottom)
    val cx = nx.coerceIn(0f, 1f); val cy = ny.coerceIn(0f, 1f)
    val cw = (nx + nw).coerceIn(0f, 1f) - cx
    val ch = (ny + nh).coerceIn(0f, 1f) - cy
    return if (cw > 0.005f && ch > 0.005f) RedactRect(cx, cy, cw, ch) else null
}

/** Home search matching. OCR text is a Pro feature; metadata search is always free. */
object DocSearch {
    fun matches(query: String, title: String, folder: String, tags: String, typeLabel: String,
                ocrTexts: List<String>, isPro: Boolean): Boolean {
        if (query.isBlank()) return true
        return title.contains(query, true) || folder.contains(query, true) ||
            tags.contains(query, true) || typeLabel.contains(query, true) ||
            (isPro && ocrTexts.any { it.contains(query, true) })
    }
    fun snippet(query: String, ocrTexts: List<String>, isPro: Boolean): String =
        if (query.isBlank() || !isPro) "" else ocrTexts.firstOrNull { it.contains(query, true) }
            ?.replace("\n", " ")?.take(90) ?: ""
}

fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    bytes < 1024L * 1024 * 1024 -> "%.1f MB".format(bytes / 1024.0 / 1024.0)
    else -> "%.2f GB".format(bytes / 1024.0 / 1024.0 / 1024.0)
}
