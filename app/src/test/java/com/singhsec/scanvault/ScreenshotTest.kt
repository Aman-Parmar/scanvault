package com.singhsec.scanvault

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.singhsec.scanvault.core.DocType
import com.singhsec.scanvault.core.ExpiryState
import com.singhsec.scanvault.ui.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Fictional demo documents only — no real personal data in screenshots. */
val demoDocs = listOf(
    UiDoc(1, "Corner Grocery receipt", DocType.RECEIPT, "Receipts", listOf("groceries"), true,
        null, ExpiryState.NONE, "$18.08", 1, "Milk, sourdough, eggs — TOTAL $18.08", "Dec 20, 2026"),
    UiDoc(2, "Driver license (demo)", DocType.ID, "IDs", emptyList(), true,
        "Expires in 12 days", ExpiryState.SOON, null, 2, "Sample Person · DEMO-0000", "", expiryDays = 12L, expiryDateLabel = "Renewal Jan 4, 2027"),
    UiDoc(3, "Washer warranty", DocType.WARRANTY, "Home", listOf("appliances"), false,
        "Expires in 26 days", ExpiryState.SOON, null, 3, "Washer serial DEMO123 · parts and labor", "", expiryDays = 26L, expiryDateLabel = "Renewal Jan 18, 2027"),
    UiDoc(4, "Apartment lease 2026", DocType.CONTRACT, "Home", emptyList(), false,
        "Expires in 5 days", ExpiryState.URGENT, null, 8, "Renewal terms and notice period", "", expiryDays = 5L, expiryDateLabel = "Renewal Dec 28, 2026"),
    UiDoc(5, "Dental visit summary", DocType.MEDICAL, "Health", emptyList(), false,
        null, ExpiryState.NONE, "$120.00", 2, "Cleaning and checkup — demo clinic", "Nov 4, 2026"),
    UiDoc(6, "2025 tax return (demo)", DocType.TAX, "Tax", listOf("2025"), false,
        null, ExpiryState.NONE, null, 12, "Form 1040 — fictional figures", ""),
)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-480dpi")
class ScreenshotTest {
    @get:Rule val composeRule = createComposeRule()

    private fun shot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        composeRule.setContent {
            FolioTheme(dark) {
                Surface(Modifier.size(360.dp, 640.dp)) { Box(Modifier.fillMaxSize()) { content() } }
            }
        }
        composeRule.onRoot().captureRoboImage("../docs/screenshots/$name.png")
    }

    /** Curated Play Store story set: one workflow, same demo archive throughout. */
    private fun playShot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        composeRule.setContent {
            FolioTheme(dark) {
                Surface(Modifier.size(360.dp, 640.dp)) { Box(Modifier.fillMaxSize()) { content() } }
            }
        }
        composeRule.onRoot().captureRoboImage("../docs/play/screenshots/raw/$name.png")
    }

    @Test fun home() = shot("01-home") {
        HomeScreen(demoDocs, "", {}, listOf("Inbox", "Receipts", "IDs", "Home", "Health", "Tax"), null, {},
            isPro = false, docCount = 6)
    }

    @Test fun search() = shot("02-search-ocr") {
        HomeScreen(demoDocs.filter { it.id == 3L }, "washer", {}, listOf("Home"), null, {},
            isPro = true, docCount = 6)
    }

    @Test fun detail() = shot("03-document-detail") { DetailPreviewScreen(demoDocs[0]) }

    @Test fun expiry() = shot("04-expiry-dashboard") {
        ExpiryScreen(listOf(demoDocs[3], demoDocs[1], demoDocs[2])) // soonest first, as the app sorts
    }

    @Test fun paywall() = shot("05-paywall") { PaywallScreen(emptyList(), isPro = false) }

    @Test fun onboarding() = shot("06-onboarding") { OnboardingScreen() }

    @Test fun lock() = shot("07-vault-lock") { LockScreen() }

    @Test fun homeDark() = shot("08-home-dark", dark = true) {
        HomeScreen(demoDocs, "", {}, listOf("Inbox", "Receipts", "IDs", "Home"), null, {},
            isPro = true, docCount = 6)
    }

    @Test fun emptyArchive() = shot("10-empty-archive") {
        HomeScreen(emptyList(), "", {}, listOf("Inbox"), null, {}, isPro = false, docCount = 0)
    }

    // Play story (raw renders; scripts/play_assets.py finalizes):
    // 01 scan -> 02 archive -> 03 search -> 04 redact -> 05 expiry ->
    // 06 lock -> 07 encrypted backup -> 08 sign + PDF share.
    // No paywall, prices or watch square in the phone set.
    @Test fun play01Scan() = playShot("01-scan") { ScanProcessingScreen() }

    @Test fun play02Archive() = playShot("02-archive") {
        HomeScreen(demoDocs, "", {}, listOf("Inbox", "Receipts", "IDs", "Home", "Health", "Tax"), null, {},
            isPro = false, docCount = 6)
    }

    @Test fun play03Search() = playShot("03-search") {
        HomeScreen(demoDocs.filter { it.id == 3L }, "washer", {}, listOf("Home"), null, {},
            isPro = true, docCount = 6)
    }

    @Test fun play04Redact() = playShot("04-redact") { RedactPreviewScreen() }

    @Test fun play05Expiry() = playShot("05-expiry") {
        ExpiryScreen(listOf(demoDocs[3], demoDocs[1], demoDocs[2]))
    }

    @Test fun play06Lock() = playShot("06-lock") { LockScreen() }

    @Test fun play07Backup() = playShot("07-backup") { BackupTrustPreviewScreen() }

    @Test fun play08SignShare() = playShot("08-sign-share") { SignSharePreviewScreen() }

    @Test fun homeLargeText() {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                FolioTheme(false) {
                    Surface(Modifier.size(360.dp, 640.dp)) {
                        HomeScreen(demoDocs, "", {}, listOf("Inbox", "Receipts", "IDs"), null, {},
                            isPro = false, docCount = 6)
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage("../docs/screenshots/11-home-large-text.png")
    }

    @Test fun paywallDark() = shot("12-paywall-dark", dark = true) {
        PaywallScreen(emptyList(), isPro = false)
    }

    @Test fun onboardingDark() = shot("13-onboarding-dark", dark = true) { OnboardingScreen() }

    @Config(sdk = [35], qualifiers = "w192dp-h192dp-320dpi")
    @Test fun watch() {
        composeRule.setContent {
            FolioTheme(true) { Surface(Modifier.size(192.dp, 192.dp)) { WearExpiryPreviewScreen() } }
        }
        composeRule.onRoot().captureRoboImage("../docs/screenshots/09-watch-expiry.png")
        composeRule.onRoot().captureRoboImage("../docs/play/screenshots/raw-wear/01-watch-expiry.png")
    }

    @Config(sdk = [35], qualifiers = "w192dp-h192dp-320dpi")
    @Test fun watchTile() {
        composeRule.setContent {
            FolioTheme(true) { Surface(Modifier.size(192.dp, 192.dp)) { WearTilePreviewScreen() } }
        }
        composeRule.onRoot().captureRoboImage("../docs/play/screenshots/raw-wear/02-watch-tile.png")
    }
}
