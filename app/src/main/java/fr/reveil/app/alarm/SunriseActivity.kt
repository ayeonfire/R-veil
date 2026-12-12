package fr.reveil.app.alarm

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import fr.reveil.app.R
import fr.reveil.app.reveil
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Lever de soleil : l'écran s'allume au plus faible et s'éclaircit en couleurs chaudes jusqu'à l'heure du réveil.
 * Sans son. Indépendant de l'alarme : s'il ne s'affiche pas, le réveil sonne quand même.
 */
class SunriseActivity : ComponentActivity() {
    companion object {
        private const val EXTRA_AT = "at"

        /** Appelé par le déclencheur X min avant le réveil : l'écran plein écran passe par une notification (seul moyen permis). */
        fun notify(ctx: Context, at: Long) {
            if (at <= System.currentTimeMillis() || AlarmService.state.value != null) return
            val open = PendingIntent.getActivity(
                ctx, 7, Intent(ctx, SunriseActivity::class.java).putExtra(EXTRA_AT, at)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val time = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
            val n = NotificationCompat.Builder(ctx, Notifications.CH_SUNRISE)
                .setSmallIcon(R.drawable.ic_stat_alarm)
                .setContentTitle("Lever de soleil")
                .setContentText("Réveil à $time")
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(open)
                .setFullScreenIntent(open, true)
                .setTimeoutAfter(at - System.currentTimeMillis() + 60_000)
                .setAutoCancel(true)
                .build()
            runCatching { NotificationManagerCompat.from(ctx).notify(Notifications.ID_SUNRISE, n) }
        }

        /** Progression 0..1 entre le début du lever et l'heure du réveil. Fonction pure. */
        fun progress(now: Long, at: Long, minutes: Int): Float {
            val span = (minutes.coerceAtLeast(1) * 60_000L).toFloat()
            return (1f - (at - now) / span).coerceIn(0f, 1f)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setBrightness(0.01f)
        val at = intent.getLongExtra(EXTRA_AT, 0L)
        val minutes = reveil.store.data.value.settings.sunriseMinutes
        val time = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
        val night = Color(0xFF05060A)
        val ember = Color(0xFFE2703A)
        val day = Color(0xFFFFE6BF)
        setContent {
            var p by remember { mutableFloatStateOf(progress(System.currentTimeMillis(), at, minutes)) }
            LaunchedEffect(Unit) {
                while (true) {
                    // Le réveil sonne (son écran prend la main) ou l'heure est passée : le lever s'efface.
                    if (AlarmService.state.value != null || System.currentTimeMillis() > at + 60_000) { finishSunrise(); break }
                    p = progress(System.currentTimeMillis(), at, minutes)
                    setBrightness(0.01f + 0.99f * p * p)
                    delay(1_000)
                }
            }
            val bg = if (p < 0.5f) lerp(night, ember, p * 2f) else lerp(ember, day, (p - 0.5f) * 2f)
            Box(Modifier.fillMaxSize().background(bg).clickable { finishSunrise() }, contentAlignment = Alignment.Center) {
                Text(time, color = Color.White.copy(alpha = 0.35f + 0.4f * (1f - p)), fontSize = 64.sp, fontWeight = FontWeight.ExtraLight)
            }
        }
    }

    private fun setBrightness(v: Float) {
        window.attributes = window.attributes.apply { screenBrightness = v.coerceIn(0.01f, 1f) }
    }

    private fun finishSunrise() {
        NotificationManagerCompat.from(this).cancel(Notifications.ID_SUNRISE)
        finish()
    }
}
