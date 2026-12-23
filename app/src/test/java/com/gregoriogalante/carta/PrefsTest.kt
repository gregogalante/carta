package com.gregoriogalante.carta

import android.app.NotificationManager
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class PrefsTest {

    private val prefs = RuntimeEnvironment.getApplication().einkPrefs()

    @Test
    fun `effects added after 2_0 start unselected, so an update changes nothing`() {
        assertEquals(
            listOf(Toggle.GRAYSCALE, Toggle.DIM_WALLPAPER, Toggle.EXTRA_DIM, Toggle.PAPER),
            Toggle.entries.filter(prefs::isSelected),
        )
        assertEquals(PaperType.ROUGH, prefs.paperType())
    }

    @Test
    fun `picking a tone selects at most one of grayscale and warm light`() {
        val mode = EinkMode(RuntimeEnvironment.getApplication())
        assertEquals(Tone.GRAY, mode.tone())
        Tone.entries.forEach { tone ->
            mode.setTone(tone)
            assertEquals(tone, mode.tone())
            assertEquals(listOfNotNull(tone.toggle), Tone.entries.mapNotNull { it.toggle }.filter(mode::isSelected))
        }
    }

    @Test
    fun `a tone button turns Carta on in that tone, changes it, then turns it off`() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationPolicyAccessGranted(true)
        val mode = EinkMode(app)

        assertEquals(true, mode.toggle(Tone.COLOR)) // The dimmed wallpaper is left to apply.
        assertEquals(Tone.COLOR to true, mode.tone() to mode.isActive())
        assertEquals(true, mode.toggle(Tone.GRAY))
        assertEquals(Tone.GRAY to true, mode.tone() to mode.isActive())

        // Warm light needs the accessibility service: nothing changes without it.
        assertEquals(false, mode.toggle(Tone.WARM))
        assertEquals(Tone.GRAY to true, mode.tone() to mode.isActive())

        assertEquals(true, mode.toggle(Tone.GRAY))
        assertEquals(false, mode.isActive())
    }

    @Test
    fun `a pause switches Carta off and brings it back after five minutes`() {
        val mode = EinkMode(RuntimeEnvironment.getApplication())
        prefs.edit().putBoolean(ACTIVE_KEY, true).commit()
        val now = System.currentTimeMillis()

        mode.pause(now)
        assertEquals(false, mode.isActive())
        mode.resumeIfDue(now + 60_000)
        assertEquals(false, mode.isActive())

        mode.resumeIfDue(now + 5 * 60_000)
        assertEquals(true, mode.isActive())
        assertEquals(false, mode.isPaused())
    }

    @Test
    fun `every paper type draws its own grain`() {
        val tiles = PaperType.entries.map { PaperOverlayView.paperTile(it) }
        tiles.drop(1).forEach { assertEquals(false, it.sameAs(tiles.first())) }
    }
}
