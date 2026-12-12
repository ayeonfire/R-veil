package fr.reveil.app

import fr.reveil.app.domain.BulkEdit
import fr.reveil.app.model.Alarm
import fr.reveil.app.model.VibrationMode
import org.junit.Assert.assertEquals
import org.junit.Test

class BulkEditTest {
    @Test
    fun onlyChangedSectionsAreCopiedAndTimeNeverMoves() {
        val base = Alarm(id = 1, minuteOfDay = 420, snoozeMinutes = 10, volumeEnd = 100)
        val other = Alarm(id = 2, label = "Autre", minuteOfDay = 480, snoozeMinutes = 5, volumeEnd = 60, weekDays = setOf(6, 7))
        val edited = base.copy(vibration = VibrationMode.OFF, minuteOfDay = 300, label = "x")

        assertEquals(listOf(BulkEdit.Part.VIBRATION), BulkEdit.changed(base, edited))
        val r = BulkEdit.apply(other, base, edited)
        assertEquals(VibrationMode.OFF, r.vibration)
        assertEquals(5, r.snoozeMinutes)       // relance non touchée
        assertEquals(60, r.volumeEnd)          // volume non touché
        assertEquals(480, r.minuteOfDay)       // l'heure ne change jamais
        assertEquals("Autre", r.label)
        assertEquals(setOf(6, 7), r.weekDays)
    }
}
