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
        nm.createNotificationChannels(listOf(ring, next))
    }

    fun canPost(ctx: Context): Boolean = NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    fun canFullScreen(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 34) ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
        else true
}
