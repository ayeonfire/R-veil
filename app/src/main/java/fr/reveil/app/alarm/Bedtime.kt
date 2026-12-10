package fr.reveil.app.alarm

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import fr.reveil.app.R
import fr.reveil.app.domain.BedtimePlanner
import fr.reveil.app.domain.Format
import fr.reveil.app.model.AppData
import fr.reveil.app.reveil
import fr.reveil.app.ui.MainActivity
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

object BedtimeScheduler {
    private const val CODE = 2_000_000
    const val EXTRA_WAKE = "wake"
    const val EXTRA_LABEL = "label"

    private fun pi(ctx: Context, flags: Int, extras: Intent.() -> Unit = {}): PendingIntent? =
        PendingIntent.getBroadcast(
            ctx, CODE, Intent(ctx, BedtimeReceiver::class.java).apply(extras), flags or PendingIntent.FLAG_IMMUTABLE,
        )

    fun schedule(ctx: Context, data: AppData, now: ZonedDateTime) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val next = BedtimePlanner.next(data, now)
        if (next == null) {
            pi(ctx, PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it); it.cancel() }
            return
        }
        val at = next.bedAt.toInstant().toEpochMilli()
        val op = pi(ctx, PendingIntent.FLAG_UPDATE_CURRENT) {
            putExtra(EXTRA_WAKE, next.wakeAt.toInstant().toEpochMilli()); putExtra(EXTRA_LABEL, next.label)
        } ?: return
        try {
            if (AlarmScheduler.canScheduleExact(ctx)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, op)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, op)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, op)
        }
    }
}

class BedtimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val wake = ZonedDateTime.ofInstant(
            Instant.ofEpochMilli(intent.getLongExtra(BedtimeScheduler.EXTRA_WAKE, System.currentTimeMillis())), ZoneId.systemDefault(),
        )
        val label = intent.getStringExtra(BedtimeScheduler.EXTRA_LABEL).orEmpty()
        val s = context.reveil.store.data.value.settings
        if (s.bedtimeEnabled && Notifications.canPost(context)) {
            val open = PendingIntent.getActivity(
                context, 30, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val n = NotificationCompat.Builder(context, Notifications.CH_BEDTIME)
                .setSmallIcon(R.drawable.ic_stat_alarm)
                .setContentTitle("Il est l'heure de se coucher")
                .setContentText(
                    "Réveil ${Format.dayLabel(wake.toLocalDate())} à ${Format.time(wake)}" + (if (label.isNotBlank()) " ($label)" else "") +
                        " : ${s.sleepMinutes / 60} h${if (s.sleepMinutes % 60 > 0) "30" else ""} de sommeil si vous dormez d'ici ${s.fallAsleepMinutes} min.",
                )
                .setStyle(NotificationCompat.BigTextStyle())
                .setAutoCancel(true)
                .setContentIntent(open)
                .build()
            runCatching { context.getSystemService(NotificationManager::class.java).notify(Notifications.ID_BEDTIME, n) }
        }
        AlarmScheduler.rescheduleAll(context) // programme le coucher suivant
    }
}
