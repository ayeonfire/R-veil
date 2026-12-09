package fr.reveil.app.alarm

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import fr.reveil.app.model.VibrationPattern

object Haptics {
    @Suppress("DEPRECATION")
    fun vibrator(ctx: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

    @Suppress("DEPRECATION")
    fun play(v: Vibrator, pattern: VibrationPattern, amplitude: Int, repeat: Boolean, attrs: AudioAttributes?) {
        val t = pattern.timings
        val amps = IntArray(t.size) { i -> if (i % 2 == 0) 0 else amplitude }
        val effect = VibrationEffect.createWaveform(t, amps, if (repeat) 0 else -1)
        if (attrs != null) v.vibrate(effect, attrs) else v.vibrate(effect)
    }

    /** Aperçu d'un motif (une seule fois). Retourne false si l'appareil ne vibre pas. */
    fun preview(ctx: Context, pattern: VibrationPattern): Boolean {
        val v = vibrator(ctx) ?: return false
        if (!v.hasVibrator()) return false
        play(v, pattern, VibrationEffect.DEFAULT_AMPLITUDE, repeat = false, attrs = null)
        return true
    }
}
