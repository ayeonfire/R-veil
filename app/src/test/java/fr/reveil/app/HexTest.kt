package fr.reveil.app

import fr.reveil.app.ui.normalizeHex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HexTest {
    @Test
    fun acceptsSixHexDigitsWithOrWithoutHash() {
        assertEquals("#4A919E", normalizeHex("#4a919e"))
        assertEquals("#B58A45", normalizeHex(" b58a45 "))
    }

    @Test
    fun rejectsWrongLengthOrLetters() {
        assertNull(normalizeHex("#4A919"))
        assertNull(normalizeHex("#GGGGGG"))
        assertNull(normalizeHex(""))
    }
}
