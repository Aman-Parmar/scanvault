package com.singhsec.scanvault.wear

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QaWearTest {
    @Test fun complicationShortLabels() {
        assertEquals("Today", ExpiryComplicationService.shortLabel("Expires today"))
        assertEquals("1d", ExpiryComplicationService.shortLabel("Expires tomorrow"))
        assertEquals("12d", ExpiryComplicationService.shortLabel("Expires in 12 days"))
        assertEquals("Exp.", ExpiryComplicationService.shortLabel("Expired yesterday"))
        assertEquals("-3d", ExpiryComplicationService.shortLabel("Expired 3 days ago"))
        assertEquals("Expires", ExpiryComplicationService.shortLabel("Expires Jan 4, 2027"))
    }

    @Test fun wearStorePairingBlankAndNewlines() {
        val context = RuntimeEnvironment.getApplication()
        WearStore.save(context, listOf("License", "", "Line\nbreak"), listOf("Expires today", "Expires tomorrow", "Expires in 3 days"))
        val loaded = WearStore.load(context)
        assertEquals(3, loaded.size)
        assertEquals("License" to "Expires today", loaded[0])
        assertEquals("Document" to "Expires tomorrow", loaded[1])
        assertEquals("Line break" to "Expires in 3 days", loaded[2])
        WearStore.save(context, emptyList(), emptyList())
        assertTrue(WearStore.load(context).isEmpty())
    }
}
