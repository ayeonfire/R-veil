package fr.reveil.app.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import fr.reveil.app.R
import fr.reveil.app.model.AppData
import fr.reveil.app.model.Stopwatch
import fr.reveil.app.reveil
import fr.reveil.app.ui.MainActivity
import fr.reveil.app.ui.fmtSw

/** Actions du chronomètre, partagées par l'écran et la notification. Basé sur l'heure réelle. */
object StopwatchOps {
    fun toggle(ctx: Context) {
        val now = System.currentTimeMillis()
        ctx.reveil.store.update { d ->
            val s = d.stopwatch
            d.copy(stopwatch = if (s.startedAt > 0) s.copy(accumMs = s.accumMs + (now - s.startedAt), startedAt = 0) else s.copy(startedAt = now))
        }
        AlarmScheduler.rescheduleAll(ctx) // reprogramme le signal et met la notification à jour
    }

    fun lap(ctx: Context) {
        val now = System.currentTimeMillis()
        ctx.reveil.store.update { d ->
            val s = d.stopwatch
            if (s.startedAt <= 0) d else d.copy(stopwatch = s.copy(laps = s.laps + (s.accumMs + now - s.startedAt)))
        }
        StopwatchNotifier.refresh(ctx)
    }

    fun reset(ctx: Context) {
        ctx.reveil.store.update { d -> d.copy(stopwatch = Stopwatch()) }
        AlarmScheduler.rescheduleAll(ctx)
    }
}

/** Notification du chronomètre : le compteur est géré par le système (aucune mise à jour périodique). */
object StopwatchNotifier {
    fun refresh(ctx: Context, data: AppData = ctx.reveil.store.data.value) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val sw = data.stopwatch
        if ((sw.startedAt <= 0 && sw.accumMs <= 0) || !Notifications.canPost(ctx)) { nm.cancel(Notifications.ID_STOPWATCH); return }
        val now = System.currentTimeMillis()
        val elapsed = sw.accumMs + if (sw.startedAt > 0) now - sw.startedAt else 0
        val open = PendingIntent.getActivity(
            ctx, 50, Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, "stopwatch"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val b = NotificationCompat.Builder(ctx, Notifications.CH_RUNNING)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setOngoing(true).setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)
        if (sw.startedAt > 0) {
            b.setContentTitle("Chronomètre en marche")
                .setWhen(now - elapsed).setShowWhen(true).setUsesChronometer(true)
                .setContentText(if (sw.laps.isNotEmpty()) "${sw.laps.size} tour(s)" else "Touchez pour ouvrir")
                .addAction(0, "Pause", pi(ctx, AlarmScheduler.ACTION_SW_TOGGLE, 51))
                .addAction(0, "Tour", pi(ctx, AlarmScheduler.ACTION_SW_LAP, 52))
        } else {
            b.setContentTitle("Chronomètre en pause").setContentText(fmtSw(elapsed)).setShowWhen(false)
                .addAction(0, "Reprendre", pi(ctx, AlarmScheduler.ACTION_SW_TOGGLE, 51))
                .addAction(0, "Réinitialiser", pi(ctx, AlarmScheduler.ACTION_SW_RESET, 53))
        }
        nm.notify(Notifications.ID_STOPWATCH, b.build())
    }

    private fun pi(ctx: Context, action: String, code: Int): PendingIntent = PendingIntent.getBroadcast(
        ctx, code, Intent(ctx, AlarmReceiver::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
