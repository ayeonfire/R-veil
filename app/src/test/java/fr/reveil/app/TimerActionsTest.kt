package fr.reveil.app

import fr.reveil.app.domain.TimerActions
import fr.reveil.app.model.AppData
import fr.reveil.app.model.TimerItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerActionsTest {
    private val now = 1_000_000L
    private val idle = AppData(timers = listOf(TimerItem(1, "Pâtes", 600_000), TimerItem(2, "", 60_000)))

    @Test fun pause_then_resume_keeps_remaining_time() {
        val run = TimerActions.start(idle, 1, now)
        assertEquals(now + 600_000, run.timers[0].endsAt)
        val paused = TimerActions.pause(run, 1, now + 200_000)
        assertEquals(400_000L, paused.timers[0].pausedMs)
        assertEquals(now + 900_000, TimerActions.start(paused, 1, now + 500_000).timers[0].endsAt)
        assertEquals(idle.timers[1], paused.timers[1])
    }

    @Test fun icon_shortcuts_offer_four_useful_durations() {
        assertEquals(listOf(300, 600, 900, 1800), TimerActions.shortcuts(listOf(60, 180, 300, 600, 900, 1800, 3600)))
        assertEquals(listOf(60, 180, 600), TimerActions.shortcuts(listOf(600, 180, 60)))
        assertTrue(TimerActions.shortcuts(emptyList()).isEmpty())
    }

    @Test fun chosen_icon_shortcuts_replace_the_automatic_ones() {
        assertEquals(listOf(120, 420), TimerActions.shortcuts(listOf(60, 300), listOf(420, 120)))
        assertTrue(TimerActions.shortcuts(listOf(60, 300), emptyList()).isEmpty()) // tout retirer est un choix
        assertEquals(4, TimerActions.shortcuts(emptyList(), listOf(1, 2, 3, 4, 5)).size)
    }

    @Test fun icon_shortcut_reuses_an_idle_timer_but_never_a_named_or_running_one() {
        val one = TimerActions.quickStart(idle, 60_000, now)
        assertEquals(2, one.timers.size); assertEquals(now + 60_000, one.timers[1].endsAt)
        val two = TimerActions.quickStart(one, 60_000, now + 1)
        assertEquals(3, two.timers.size); assertEquals(now + 60_000, two.timers[1].endsAt)
        assertEquals("Pâtes", TimerActions.quickStart(idle, 600_000, now).timers.single { !it.running && it.durationMs == 600_000L }.label)
    }

    @Test fun double_tap_or_deleted_timer_changes_nothing() {
        val run = TimerActions.start(idle, 1, now)
        assertEquals(run, TimerActions.start(run, 1, now + 5_000))
        val paused = TimerActions.pause(run, 1, now + 5_000)
        assertEquals(paused, TimerActions.pause(paused, 1, now + 9_000))
        assertEquals(idle, TimerActions.pause(idle, 99, now))
    }

    @Test fun only_running_or_paused_timers_are_visible() {
        assertTrue(TimerActions.visible(idle, now).isEmpty())
        val run = TimerActions.start(idle, 1, now)
        assertEquals(listOf(1), TimerActions.visible(run, now).map { it.id })
        assertTrue(TimerActions.visible(run, now + 600_000).isEmpty()) // terminé : la sonnerie prend le relais
        val paused = TimerActions.pause(run, 1, now + 1)
        assertEquals(listOf(1), TimerActions.visible(paused, now + 9_000_000).map { it.id })
        assertTrue(TimerActions.visible(TimerActions.reset(paused, 1), now).isEmpty())
    }

    @Test fun add_minute_moves_the_end() {
        assertEquals(now + 660_000, TimerActions.addMinute(TimerActions.start(idle, 1, now), 1).timers[0].endsAt)
    }
}
