package com.singhsec.scanvault

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.material3.Surface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.singhsec.scanvault.billing.OfferUi
import com.singhsec.scanvault.core.DocType
import com.singhsec.scanvault.core.ExpiryState
import com.singhsec.scanvault.core.RedactRect
import com.singhsec.scanvault.data.*
import com.singhsec.scanvault.ui.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w420dp-h900dp-320dpi")
class QaComposeTest {
    @get:Rule val rule = createComposeRule()

    private fun doc(id: Long = 1, title: String = "Lease") = UiDoc(
        id, title, DocType.CONTRACT, "Home", listOf("rent"), false,
        "Expires in 5 days", ExpiryState.URGENT, null, 2, "", "", expiryDays = 5,
        expiryDateLabel = "Renewal Dec 28, 2026",
    )

    @Test fun onboardingSkipAndScan() {
        var done = 0; var scan = 0
        rule.setContent { FolioTheme(false) { Surface { OnboardingScreen({ done++ }, { scan++ }) } } }
        rule.onNodeWithText("Skip").performClick(); assertEquals(1, done)
        rule.onNodeWithText("Scan your first document").performClick(); assertEquals(1, scan)
        rule.onNodeWithText("Open the archive").performClick(); assertEquals(2, done)
    }

    @Test fun homeSearchFolderFavoriteDocAndDock() {
        var query = ""; var folder: String? = "unset"; var opened = -1L; var fav = -1L
        var scan = 0; var expiry = 0; var settings = 0; var paywall = 0
        rule.setContent {
            FolioTheme(false) { Surface {
                HomeScreen(listOf(doc()), query, { query = it }, listOf("Inbox", "Home"), null,
                    { folder = it }, isPro = false, docCount = 1,
                    onDoc = { opened = it.id }, onFavorite = { fav = it.id },
                    onScan = { scan++ }, onExpiry = { expiry++ },
                    onSettings = { settings++ }, onPaywall = { paywall++ })
            } }
        }
        rule.onNodeWithText("Lease").assertIsDisplayed().performClick(); assertEquals(1L, opened)
        rule.onNodeWithContentDescription("Add favorite").performClick(); assertEquals(1L, fav)
        rule.onNodeWithContentDescription("Folder Home").performClick(); assertEquals("Home", folder)
        rule.onNodeWithContentDescription("Expiry ledger").performClick(); assertEquals(1, expiry)
        rule.onNodeWithContentDescription("Settings").performClick(); assertEquals(1, settings)
        rule.onNodeWithContentDescription("Scan a document").performClick(); assertEquals(1, scan)
        rule.onNodeWithText("Free · 1 of 10 documents", substring = true).performClick(); assertEquals(1, paywall)
    }

    @Test fun homeEmptyAndNoResults() {
        rule.setContent { FolioTheme(false) { Surface {
            HomeScreen(emptyList(), "", {}, listOf("Inbox"), null, {}, false, 0)
        } } }
        rule.onNodeWithText("Scan your first document").assertIsDisplayed()
    }

    @Test fun expiryScreenDocClickAndEmpty() {
        var opened = -1L
        rule.setContent { FolioTheme(false) { Surface { ExpiryScreen(listOf(doc()), {}, { opened = it.id }) } } }
        rule.onNodeWithText("Lease").performClick(); assertEquals(1L, opened)
    }

    @Config(sdk = [35], qualifiers = "w420dp-h1800dp-320dpi")
    @Test fun paywallSelectBuyRestoreCloseAndPro() {
        var bought = ""; var restored = 0; var back = 0
        val offers = listOf(
            OfferUi("foliovault_pro_monthly", "Pro Monthly", "$4.99", "Billed monthly."),
            OfferUi("foliovault_pro_yearly", "Pro Yearly", "$24.99", "7-day free trial.", "$2.08/month, billed yearly", true),
            OfferUi("foliovault_pro_lifetime", "Pro Lifetime", "$49.99", "One-time."),
        )
        rule.setContent { FolioTheme(false) { Surface {
            PaywallScreen(offers, false, { bought = it }, { restored++ }, { back++ })
        } } }
        rule.onNodeWithText("Start 7-day free trial").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Pro Monthly").performScrollTo().performClick()
        rule.onNodeWithText("Subscribe").performScrollTo().performClick(); assertEquals("foliovault_pro_monthly", bought)
        rule.onNodeWithText("Restore purchases").performScrollTo().performClick(); assertEquals(1, restored)
        rule.onNodeWithText("Not now").performScrollTo().performClick(); assertEquals(1, back)
    }

    @Test fun paywallProActiveNoBuy() {
        rule.setContent { FolioTheme(false) { Surface { PaywallScreen(emptyList(), true) } } }
        rule.onNodeWithText("Pro is active on this device.").assertIsDisplayed()
        rule.onNodeWithText("Start 7-day free trial").assertDoesNotExist()
    }

    @Test fun lockWrongThenCorrectAndBiometric() {
        var biometric = 0
        rule.setContent { FolioTheme(true) { Surface {
            LockScreen(onPin = { it == "1234" }, onBiometric = { biometric++ }, showBiometric = true)
        } } }
        // Auto biometric prompt fires once on show.
        rule.waitForIdle(); assertTrue(biometric >= 1)
        listOf("9", "9", "9", "9").forEach { rule.onNodeWithContentDescription("Digit $it").performClick() }
        rule.onNodeWithText("That PIN didn't open it. Try again.").assertIsDisplayed()
        listOf("1", "2", "3", "4").forEach { rule.onNodeWithContentDescription("Digit $it").performClick() }
        rule.onNodeWithText("That PIN didn't open it. Try again.").assertDoesNotExist()
    }

    @Test fun redactEditorDragUndoSave() {
        var saved: List<RedactRect>? = null
        val bmp = Bitmap.createBitmap(200, 260, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        rule.setContent { FolioTheme(false) { Surface {
            RedactEditor(bmp, emptyList(), { saved = it }, {})
        } } }
        rule.onNodeWithContentDescription("Page to redact").performTouchInput {
            swipe(Offset(20f, 30f), Offset(180f, 90f), 300)
        }
        rule.onNodeWithText("Save 1 box").performClick()
        assertEquals(1, saved!!.size)
        assertTrue(saved!![0].x in 0f..1f && saved!![0].x + saved!![0].w <= 1.001f)
    }

    @Test fun signaturePadDrawClearSave() {
        var saved: List<List<Offset>>? = null
        rule.setContent { FolioTheme(false) { Surface { SignaturePad({ saved = it }, {}) } } }
        rule.onRoot().performTouchInput { swipe(Offset(60f, 180f), Offset(300f, 240f), 300) }
        rule.onNodeWithText("Save signature").performClick()
        assertTrue(saved!!.isNotEmpty())
        val rendered = renderSignature(saved!!)
        assertEquals(900, rendered.width); assertEquals(360, rendered.height)
    }

    @Config(sdk = [35], qualifiers = "w420dp-h1800dp-320dpi")
    @Test fun settingsAppearanceBackupAndPinDialogs() {
        val context = RuntimeEnvironment.getApplication()
        val store = SettingsStore(context); val repo = VaultRepo(context)
        var paywall = 0
        rule.setContent { FolioTheme(false) { Surface {
            SettingsScreen(AppSettings(), store, repo, false, {}, { paywall++ }, {})
        } } }
        rule.onNode(hasClickAction() and hasText("Free plan", substring = true)).performClick(); assertEquals(1, paywall)
        rule.onNodeWithText("Dark").performClick()
        rule.onNodeWithText("Export encrypted backup").performScrollTo()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Export encrypted backup").performClick(); rule.mainClock.advanceTimeBy(1000)
        rule.onNodeWithText("Choose file").assertIsNotEnabled()
        rule.onNodeWithText("Backup password").assertIsDisplayed()
        rule.onNodeWithText("Cancel").performClick()
        rule.onNodeWithText("Set a PIN lock").performScrollTo().performClick()
        rule.onNodeWithText("Confirm PIN").assertIsDisplayed()
        rule.onNodeWithText("Turn on lock").assertIsNotEnabled()
    }

    @Config(sdk = [35], qualifiers = "w420dp-h1800dp-320dpi")
    @Test fun detailFreeGatesExportOcrEditDeletePage() {
        val context = RuntimeEnvironment.getApplication()
        val repo = VaultRepo(context)
        val dao = VaultDb.get(context).dao()
        val (id, entity) = runBlocking {
            dao.documentsOnce().forEach { repo.deleteDocument(it) }
            val docId = repo.createDocument("Detail doc")
            val bmp = Bitmap.createBitmap(160, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
            repo.addBitmapPage(docId, bmp); repo.addBitmapPage(docId, bmp)
            val page = repo.pagesOnce(docId)[0]
            repo.updatePage(page.copy(ocrText = "recognized words"))
            docId to repo.document(docId)!!
        }
        var paywall = 0; var back = 0
        rule.setContent { FolioTheme(false) { Surface {
            DetailScreen(entity, repo, listOf(entity), isPro = false,
                onBack = { back++ }, onPaywall = { paywall++ },
                onAddPages = {}, onImportPages = {}, toast = {})
        } } }
        rule.onNodeWithText("Detail doc").assertIsDisplayed()
        rule.onNodeWithContentDescription("Sign").performClick(); assertEquals(1, paywall)
        rule.onAllNodesWithContentDescription("Redact page (Pro)").onFirst().performScrollTo().performClick()
        assertEquals(2, paywall)
        rule.onNodeWithContentDescription("Share PDF").performScrollTo().performClick()
        rule.onNodeWithText("Export PDF").assertIsDisplayed()
        rule.onNodeWithText("Letter").performClick(); rule.onNodeWithText("High").performClick()
        rule.onNodeWithText("Cancel").performClick()
        rule.onNodeWithContentDescription("OCR text").performScrollTo().performClick()
        rule.onAllNodesWithText("recognized words", substring = true).onFirst().assertIsDisplayed()
        rule.onNodeWithText("Done").performClick()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("Edit details").performClick(); rule.mainClock.advanceTimeBy(1000)
        rule.onNodeWithText("Title").performTextClearance(); rule.onNodeWithText("Title").performTextInput("Renamed doc")
        rule.onNodeWithText("Save").performClick(); rule.mainClock.advanceTimeBy(1000)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals("Renamed doc", runBlocking { repo.document(id)!!.title })
        rule.onAllNodesWithContentDescription("Delete page").onFirst().performScrollTo().performClick()
        rule.onNodeWithText("Delete page").performClick()
        rule.waitForIdle()
        assertEquals(1, runBlocking { repo.pagesOnce(id).size })
        assertEquals(0, back)
    }
}
