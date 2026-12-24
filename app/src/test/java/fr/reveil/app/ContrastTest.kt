package fr.reveil.app

import fr.reveil.app.domain.Contrast
import fr.reveil.app.domain.Format
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ContrastTest {
    @Test fun known_ratios() {
        assertEquals(21.0, Contrast.ratio(0xFFFFFF, 0x000000), 0.01)
        assertEquals(3.6, Contrast.ratio(0xFFFFFF, 0x4A919E), 0.05)
    }

    @Test fun any_accent_is_readable_as_text_and_as_button() {
        val themes = listOf(listOf(0x1A2339, 0x0E1424, 0x161E33), listOf(0xFFFFFF, 0xF6F7F9))
        for (r in 0..255 step 51) for (g in 0..255 step 51) for (b in 0..255 step 51) {
            val c = (r shl 16) or (g shl 8) or b
            assertTrue(Contrast.ratio(Contrast.onColor(c), c) >= Contrast.TEXT - 0.3)
            for (t in themes) for (bg in t) assertTrue(Contrast.ratio(Contrast.readable(c, t), bg) >= Contrast.TEXT)
        }
    }

    @Test fun readable_color_is_left_untouched() = assertEquals(0xE8ECF3, Contrast.readable(0xE8ECF3, listOf(0x0E1424)))

    @Test fun countdown_drops_minutes_beyond_one_day() {
        val t = ZonedDateTime.of(2026, 12, 23, 22, 38, 0, 0, ZoneId.of("Europe/Paris"))
        assertEquals("Dans 12 j 8 h", Format.remaining(t, t.plusDays(12).plusHours(8).plusMinutes(37)))
        assertEquals("Dans 2 j", Format.remaining(t, t.plusDays(2)))
        assertEquals("Dans 10 h 22 min", Format.remaining(t, t.plusMinutes(622)))
        assertEquals("Dans 5 min", Format.remaining(t, t.plusMinutes(5)))
    }
}
