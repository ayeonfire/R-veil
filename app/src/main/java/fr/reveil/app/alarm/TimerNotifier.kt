package fr.reveil.app.alarm

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import fr.reveil.app.R
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.TimerActions
import fr.reveil.app.model.AppData
import fr.reveil.app.model.TimerItem
import fr.reveil.app.reveil
import fr.reveil.app.ui.MainActivity
import fr.reveil.app.ui.fmtHms
import java.time.Instant
import java.time.ZoneId

/** Une notification par minuteur en marche ou en pause. Le compte à rebours est géré par le système (aucune mise à jour périodique). */
object TimerNotifier {
    private const val TAG = "timer"

    /** Boutons de la notification. Renvoie false si l'action ne concerne pas un minuteur. */
    fun handle(ctx: Context, action: String?, id: Int): Boolean {
        val now = System.currentTimeMillis()
        val store = ctx.reveil.store
        when (action) {
            AlarmScheduler.ACTION_TIMER_START -> store.update { TimerActions.start(it, id, now) }
            AlarmScheduler.ACTION_TIMER_PAUSE -> store.update { TimerActions.pause(it, id, now) }
            AlarmScheduler.ACTION_TIMER_RESET -> store.update { TimerActions.reset(it, id) }
            // Bouton touché à l'instant où le minuteur se termine : sa durée ne doit pas changer.
            AlarmScheduler.ACTION_TIMER_ADD -> store.update { d -> if (TimerActions.visible(d, now).any { it.id == id }) TimerActions.addMinute(d, id) else d }
            else -> return false
        }
        AlarmScheduler.rescheduleAll(ctx) // reprogramme la sonnerie et met la notification à jour
        return true
    }

    fun refresh(ctx: Context, data: AppData = ctx.reveil.store.data.value) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val now = System.currentTimeMillis()
        val shown = if (Notifications.canPost(ctx)) TimerActions.visible(data, now) else emptyList()
        nm.activeNotifications.filter { it.tag == TAG && shown.none { t -> t.id == it.id } }.forEach { nm.cancel(TAG, it.id) }
        shown.forEach { nm.notify(TAG, it.id, build(ctx, it, now)) }
    }

    private fun build(ctx: Context, t: TimerItem, now: Long): Notification {
        val name = t.label.ifBlank { "Minuteur de ${fmtHms(t.durationMs)}" }
        val open = PendingIntent.getActivity(
            ctx, 60, Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, "timers"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val b = NotificationCompat.Builder(ctx, Notifications.CH_RUNNING)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setOngoing(true).setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)
        if (t.running) {
            b.setContentTitle(name)
                .setContentText("Sonne à ${Format.time(Instant.ofEpochMilli(t.endsAt).atZone(ZoneId.systemDefault()))}")
                .setWhen(t.endsAt).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
                .setTimeoutAfter(t.endsAt - now + 1_000) // ne reste jamais affichée avec un temps négatif
                .addAction(0, "Pause", pi(ctx, AlarmScheduler.ACTION_TIMER_PAUSE, t.id))
        } else {
            b.setContentTitle("$name en pause").setContentText("Il reste ${fmtHms(t.pausedMs)}").setShowWhen(false)
                .addAction(0, "Reprendre", pi(ctx, AlarmScheduler.ACTION_TIMER_START, t.id))
        }
        b.addAction(0, "+ 1 min", pi(ctx, AlarmScheduler.ACTION_TIMER_ADD, t.id))
        if (!t.running) b.addAction(0, "Réinitialiser", pi(ctx, AlarmScheduler.ACTION_TIMER_RESET, t.id))
        return b.build()
    }

    /** Un PendingIntent par action et par minuteur : l'action distingue déjà les boutons entre eux. */
    private fun pi(ctx: Context, action: String, id: Int): PendingIntent = PendingIntent.getBroadcast(
        ctx, id, Intent(ctx, AlarmReceiver::class.java).setAction(action).putExtra(AlarmScheduler.EXTRA_ID, id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
