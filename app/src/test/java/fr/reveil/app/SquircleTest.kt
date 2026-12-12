package fr.reveil.app

import fr.reveil.app.ui.theme.squircleQuarter
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.abs
import kotlin.math.pow

class SquircleTest {
    @Test
    fun quarterLiesOnSuperellipseAndJoinsTheEdges() {
        val q = squircleQuarter(4.0, 16)
        assertEquals(1f, q.first().first, 1e-6f)
        assertEquals(0f, q.first().second, 1e-6f)
        assertEquals(0f, q.last().first, 1e-6f)
        assertEquals(1f, q.last().second, 1e-6f)
        q.forEach { (x, y) -> assertEquals(1.0, abs(x.toDouble()).pow(4) + abs(y.toDouble()).pow(4), 1e-4) }
    }
}
