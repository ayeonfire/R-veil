package fr.reveil.app.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat

object Notifications {
    const val CH_RING = "ring"
    const val CH_NEXT = "next"
    const val ID_RING = 1001
    const val ID_NEXT = 1002
    const val CH_BEDTIME = "bedtime"
    const val CH_NEXT2 = "next2"
    const val ID_BEDTIME = 1003
    /** Ancien canal du chronomètre (discret, masqué sur l'écran verrouillé) : supprimé, son importance ne peut pas être relevée. */
    private const val CH_STOPWATCH_OLD = "stopwatch"
    const val CH_RUNNING = "running"
    const val ID_STOPWATCH = 1004
    const val CH_SUNRISE = "sunrise"
    const val ID_SUNRISE = 1005
    const val ID_SKIPPED = 1006
    const val CH_EVENING = "evening"
    const val ID_EVENING = 1007

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val ring = NotificationChannel(CH_RING, "Réveil en cours", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Écran de réveil et boutons Arrêter / Relancer"
            setSound(null, null) // le son est joué par le service, avec le volume progressif
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val next = NotificationChannel(CH_NEXT, "Prochain réveil", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Rappel discret de l'heure du prochain réveil"
            setShowBadge(false)
        }
        val bed = NotificationChannel(CH_BEDTIME, "Rappel du coucher", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Vous prévient quand il est temps de se coucher pour dormir assez"
        }
        // Importance normale (donc visible sur l'écran verrouillé) mais sans son ni vibration.
        val next2 = NotificationChannel(CH_NEXT2, "Prochain réveil (24 h)", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Heure du prochain réveil quand il sonne dans moins de 24 h"
            setSound(null, null); enableVibration(false); setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        // Comme « Prochain réveil » : importance normale pour l'écran verrouillé, sans son ni vibration.
        val running = NotificationChannel(CH_RUNNING, "Minuteur et chronomètre", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Minuteurs et chronomètre en cours, avec boutons, aussi sur l'écran verrouillé"
            setSound(null, null); enableVibration(false); setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val sunrise = NotificationChannel(CH_SUNRISE, "Lever de soleil", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Écran qui s'éclaircit avant le réveil (sans son)"
            setSound(null, null); enableVibration(false); setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val evening = NotificationChannel(CH_EVENING, "Vérification du soir", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Rendez-vous trop tôt ou jour sans réveil, la veille au soir"
        }
        nm.createNotificationChannels(listOf(ring, next, bed, next2, running, sunrise, evening))
        nm.deleteNotificationChannel(CH_STOPWATCH_OLD)
    }

    fun canPost(ctx: Context): Boolean = NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    fun canFullScreen(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 34) ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
        else true
}
