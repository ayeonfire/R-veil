package fr.reveil.app.alarm

import fr.reveil.app.model.RingStat
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import fr.reveil.app.R
import fr.reveil.app.data.EventLog
import kotlin.math.roundToInt
import fr.reveil.app.domain.SnoozePolicy
import fr.reveil.app.domain.VolumeRamp
import fr.reveil.app.model.Alarm
import fr.reveil.app.model.SoundSource
import fr.reveil.app.model.VibrationMode
import fr.reveil.app.reveil
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Service de premier plan qui fait sonner l'alarme.
 * Chaîne de secours audio : choix de l'utilisateur → sonnerie système → carillon intégré → vibration seule.
 */
class AlarmService : Service() {

    data class RingState(
        val alarmId: Int,
        val label: String,
        val canSnooze: Boolean,
        val snoozeMinutes: Int,
        val isSignal: Boolean = false,
        val snoozesLeft: Int = 0,
        val isTimer: Boolean = false,
        val preview: Boolean,
    )

    companion object {
        private const val TAG = "AlarmService"
        const val ACTION_START = "fr.reveil.app.RING_START"
        const val ACTION_DISMISS = "fr.reveil.app.RING_DISMISS"
        const val ACTION_SNOOZE = "fr.reveil.app.RING_SNOOZE"
        private const val EXTRA_ID = "id"
        private const val EXTRA_COUNT = "count"
        private const val EXTRA_PREVIEW = "preview"
        private const val TICK_MS = 200L
        /** Délai laissé à la playlist avant que la sonnerie du téléphone démarre (la vibration, elle, démarre tout de suite). */
        private const val MUSIC_GRACE_MS = 8_000L

        val state = MutableStateFlow<RingState?>(null)

        fun start(ctx: Context, alarmId: Int, snoozeCount: Int, preview: Boolean = false) {
            val i = Intent(ctx, AlarmService::class.java).setAction(ACTION_START)
                .putExtra(EXTRA_ID, alarmId).putExtra(EXTRA_COUNT, snoozeCount).putExtra(EXTRA_PREVIEW, preview)
            ContextCompat.startForegroundService(ctx, i)
        }

        fun send(ctx: Context, action: String) {
            runCatching { ctx.startService(Intent(ctx, AlarmService::class.java).setAction(action)) }
                .onFailure { Log.e(TAG, "Commande $action impossible", it) }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var alarm: Alarm = Alarm(id = AlarmScheduler.TEST_ID)
    private var snoozeCount = 0
    private var preview = false
    private var startedAt = 0L
    private val otherIds = mutableListOf<Int>()
    private var player: MediaPlayer? = null
    private var candidates: List<Uri> = emptyList()
    private var candidateIndex = 0
    private var clipActive = false
    private var vibrator: Vibrator? = null
    private var vibrationStep = -1
    private var vibrationOnlyFallback = false
    private var focusRequest: AudioFocusRequest? = null
    private var restoreAlarmVolume: Int? = null
    private var musicTakeover = false
    private var escalated = false
    private var music: MusicPlayback? = null
    private var musicSilentSince = 0L
    private var restoreMusicVolume: Int? = null
    private var playTries = 0
    private var lastPlayTry = 0L

    /** La playlist n'est utilisée que si la source choisie est « Playlist ». */
    private val musicOn: Boolean get() = alarm.sound == SoundSource.PLAYLIST && !alarm.musicAppUrl.isNullOrBlank()

    private val alarmAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_DISMISS -> dismiss()
            ACTION_SNOOZE -> snooze()
            else -> if (state.value == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (state.value != null) stopRinging()
        super.onDestroy()
    }

    // ---------- Démarrage ----------

    private fun handleStart(intent: Intent) {
        val id = intent.getIntExtra(EXTRA_ID, AlarmScheduler.TEST_ID)
        val count = intent.getIntExtra(EXTRA_COUNT, 0)
        val stored = reveil.store.data.value.alarms.firstOrNull { it.id == id }
        val current = state.value
        if (current != null) {
            // Alarmes simultanées : une seule sonnerie, libellés regroupés.
            if (id != alarm.id && id !in otherIds) otherIds += id
            val extra = labelOf(stored, id)
            state.value = current.copy(label = if (extra in current.label) current.label else "${current.label} · $extra")
            startForegroundCompat()
            return
        }
        val cfg = reveil.store.data.value.settings
        alarm = stored ?: when {
            AlarmScheduler.isTimerRing(id) -> Alarm(
                id = id, label = labelOf(null, id), snoozeEnabled = false, volumeStart = 60, rampSeconds = 8,
                sound = cfg.timerSound.source, soundUri = cfg.timerSound.uri,
            )
            id == AlarmScheduler.SW_RING_ID -> Alarm(
                id = id, label = labelOf(null, id), snoozeEnabled = false, volumeStart = 90, volumeEnd = 100, rampSeconds = 0,
                sound = cfg.swSound.source, soundUri = cfg.swSound.uri,
            )
            id == AlarmScheduler.TEST_ID && cfg.testAlarm != null -> cfg.testAlarm.copy(id = id)
            else -> Alarm(id = id, label = labelOf(null, id))
        }
        snoozeCount = count
        preview = intent.getBooleanExtra(EXTRA_PREVIEW, false)
        state.value = RingState(
            alarmId = id,
            label = labelOf(stored, id),
            canSnooze = SnoozePolicy.canSnooze(alarm, count),
            snoozeMinutes = alarm.snoozeMinutes,
            isSignal = id == AlarmScheduler.SW_RING_ID,
            snoozesLeft = (alarm.snoozeMax - count).coerceAtLeast(0),
            isTimer = AlarmScheduler.isTimerRing(id),
            preview = preview,
        )
        startForegroundCompat()
        startedAt = SystemClock.elapsedRealtime()
        try {
            startAudio()
        } catch (e: Exception) {
            Log.e(TAG, "Échec audio, vibration seule", e)
            vibrationOnlyFallback = true
        }
        updateVibration(VolumeRamp.level(alarm, 0))
        if (musicOn) startMusic()
        handler.post(tick)
        scheduleAutoStop()
        scheduleEscalation()
        if (id == AlarmScheduler.SW_RING_ID) handler.postDelayed({ dismiss() }, 8_000)
        if (preview) runCatching {
            startActivity(Intent(this, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun labelOf(a: Alarm?, id: Int): String {
        if (id == AlarmScheduler.SW_RING_ID) return "Chronomètre : signal"
        if (AlarmScheduler.isTimerRing(id)) {
            val tid = AlarmScheduler.TIMER_RING_BASE - id
            val l = reveil.store.data.value.timers.firstOrNull { it.id == tid }?.label.orEmpty()
            return if (l.isBlank()) "Minuteur terminé" else "Minuteur : $l"
        }
        if (id == AlarmScheduler.TEST_ID) {
            val t = reveil.store.data.value.settings.testAlarm?.label?.ifBlank { null }
            return if (t != null) "Test : $t" else "Test du réveil"
        }
        return a?.label?.takeIf { it.isNotBlank() } ?: "Réveil"
    }

    private fun startForegroundCompat() {
        try {
            val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
            ServiceCompat.startForeground(this, Notifications.ID_RING, buildNotification(), type)
        } catch (e: Exception) {
            Log.e(TAG, "Passage au premier plan refusé", e)
            runCatching { getSystemService(NotificationManager::class.java).notify(Notifications.ID_RING, buildNotification()) }
        }
    }

    private fun buildNotification(): Notification {
        val st = state.value
        val full = PendingIntent.getActivity(
            this, 1,
            Intent(this, AlarmActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val b = NotificationCompat.Builder(this, Notifications.CH_RING)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(st?.label ?: "Réveil")
            .setContentText(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(full)
            .addAction(0, "Arrêter", servicePi(ACTION_DISMISS, 2))
        if (st?.isSignal != true) b.setFullScreenIntent(full, true) // un simple signal ne prend pas tout l'écran
        if (st?.canSnooze == true) b.addAction(0, "Relancer dans ${st.snoozeMinutes} min", servicePi(ACTION_SNOOZE, 3))
        return b.build()
    }

    private fun servicePi(action: String, code: Int): PendingIntent = PendingIntent.getService(
        this, code, Intent(this, AlarmService::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    // ---------- Audio ----------

    private fun startAudio() {
        ensureAudibleAlarmStream()
        requestFocus()
        candidates = buildCandidates()
        candidateIndex = 0
        if (musicOn && dndOff()) handler.postDelayed(ringIfNoMusic, MUSIC_GRACE_MS)
        else playCurrentCandidate()
    }

    /** Filet de sécurité du mode playlist : sans musique après le délai, la sonnerie démarre. */
    private val ringIfNoMusic = Runnable {
        if (state.value != null && !musicTakeover && player == null) {
            EventLog.add(this, "Playlist : pas de musique après ${MUSIC_GRACE_MS / 1000} s, sonnerie du téléphone")
            playCurrentCandidate()
        }
    }

    /** En « Ne pas déranger », le son des médias peut être coupé : la sonnerie du téléphone ne doit pas attendre. */
    private fun dndOff() = getSystemService(NotificationManager::class.java).currentInterruptionFilter ==
        NotificationManager.INTERRUPTION_FILTER_ALL

    private fun buildCandidates(): List<Uri> = AlarmSounds.candidates(this, alarm.sound, alarm.soundUri)

    private fun playCurrentCandidate() {
        releasePlayer()
        if (musicTakeover) return
        while (candidateIndex < candidates.size) {
            val uri = candidates[candidateIndex]
            val useClip = candidateIndex == 0 && alarm.sound == SoundSource.FILE &&
                (alarm.clipStartMs > 0 || alarm.clipEndMs > 0)
            var created: MediaPlayer? = null
            try {
                val mp = MediaPlayer()
                created = mp
                mp.setAudioAttributes(alarmAttributes)
                mp.setDataSource(this, uri)
                mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK)
                mp.prepare()
                val startPos = if (useClip) alarm.clipStartMs.toInt().coerceIn(0, (mp.duration - 1000).coerceAtLeast(0)) else 0
                if (useClip) mp.setOnCompletionListener { p -> p.seekTo(startPos); p.start() }
                else mp.isLooping = true
                mp.setOnErrorListener { _, what, extra ->
                    Log.w(TAG, "Erreur de lecture ($what/$extra) : $uri")
                    candidateIndex++
                    handler.post { if (state.value != null) playCurrentCandidate() }
                    true
                }
                if (startPos > 0) mp.seekTo(startPos)
                val g = VolumeRamp.playerGain(VolumeRamp.level(alarm, SystemClock.elapsedRealtime() - startedAt))
                mp.setVolume(g, g)
                mp.start()
                player = mp
                clipActive = useClip
                if (candidateIndex > 0) EventLog.add(this, "Son de secours n°$candidateIndex utilisé")
                return
            } catch (e: Exception) {
                Log.w(TAG, "Source audio illisible : $uri", e)
                runCatching { created?.release() }
                candidateIndex++
            }
        }
        Log.e(TAG, "Aucune source audio lisible : vibration seule")
        EventLog.add(this, "Aucun son lisible : vibration seule")
        vibrationOnlyFallback = true
        updateVibration(1f)
    }

    private fun releasePlayer() {
        player?.let { runCatching { it.stop() }; runCatching { it.release() } }
        player = null
    }

    /** Seule modification du volume système : si le volume « Alarme » est à zéro, il est porté à 50 % puis restauré. */
    private fun ensureAudibleAlarmStream() {
        val am = getSystemService(AudioManager::class.java)
        runCatching {
            if (am.getStreamVolume(AudioManager.STREAM_ALARM) == 0) {
                restoreAlarmVolume = 0
                val target = (am.getStreamMaxVolume(AudioManager.STREAM_ALARM) / 2).coerceAtLeast(1)
                am.setStreamVolume(AudioManager.STREAM_ALARM, target, 0)
            }
        }
    }

    private fun requestFocus() {
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(alarmAttributes)
            .setOnAudioFocusChangeListener { }
            .build()
        focusRequest = req
        runCatching { getSystemService(AudioManager::class.java).requestAudioFocus(req) }
    }

    private val tick = object : Runnable {
        override fun run() {
            if (state.value == null) return
            val level = if (escalated) 1f else VolumeRamp.level(alarm, SystemClock.elapsedRealtime() - startedAt)
            player?.let { p ->
                val g = VolumeRamp.playerGain(level)
                runCatching {
                    p.setVolume(g, g)
                    if (clipActive && alarm.clipLoop && alarm.clipEndMs > 0 && p.currentPosition >= alarm.clipEndMs) {
                        p.seekTo(alarm.clipStartMs.toInt())
                    }
                }
            }
            if (music != null) checkMusic(SystemClock.elapsedRealtime() - startedAt, level)
            if (alarm.vibration == VibrationMode.SYNC && !musicTakeover) updateVibration(level)
            handler.postDelayed(this, TICK_MS)
        }
    }

    /** Mode « playlist dès la sonnerie » : la sonnerie du téléphone continue jusqu'à ce que la musique sorte vraiment. */
    private fun startMusic() {
        val url = alarm.musicAppUrl?.trim() ?: return
        // Libère le focus audio : sinon l'application musicale peut se voir refuser la lecture.
        focusRequest?.let { runCatching { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) } }
        focusRequest = null
        music = MusicPlayback(this, url, alarm.musicShuffle) { EventLog.add(this, "Playlist : $it") }.also { it.start() }
    }

    private fun checkMusic(elapsed: Long, level: Float) {
        if (escalated) return
        val m = music ?: return
        val am = getSystemService(AudioManager::class.java)
        val playing = am.isMusicActive
        if (!musicTakeover) {
            if (elapsed > 1_000 && playing && dndOff()) {
                musicTakeover = true
                musicSilentSince = 0L
                releasePlayer()
                runCatching { vibrator?.cancel() }
                EventLog.add(this, "Playlist : la musique a pris le relais de la sonnerie (${m.describe()})")
                m.shuffleNow()
            } else if (elapsed > 8_000 && elapsed - lastPlayTry > 5_000 && playTries < 4 && !m.busy) {
                lastPlayTry = elapsed
                playTries++
                m.nudge()
            }
            return
        }
        if (playing) {
            musicSilentSince = 0L
            setMusicVolume(level)
        } else if (musicSilentSince == 0L) {
            musicSilentSince = elapsed
        } else if (elapsed - musicSilentSince > if (m.busy) 20_000 else 6_000) {
            // Musique coupée (réseau, publicité, erreur) : la sonnerie reprend, le réveil ne reste jamais muet.
            // Un chargement (changement de titre) a droit à 20 s avant de reprendre la sonnerie.
            musicTakeover = false
            musicSilentSince = 0L
            EventLog.add(this, "Playlist : musique arrêtée (${m.describe()}), retour à la sonnerie")
            candidateIndex = 0
            playCurrentCandidate()
            vibrationStep = -1
            updateVibration(level)
        }
    }

    /** Le volume « Médias » suit la montée du volume de l'alarme (jamais 0) ; restauré à l'arrêt. */
    private fun setMusicVolume(level: Float) {
        val am = getSystemService(AudioManager::class.java)
        runCatching {
            if (restoreMusicVolume == null) restoreMusicVolume = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val target = (level * max).roundToInt().coerceIn(1, max)
            if (am.getStreamVolume(AudioManager.STREAM_MUSIC) != target) am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
    }

    // ---------- Vibration ----------

    private fun updateVibration(level: Float) {
        val mode = if (vibrationOnlyFallback) VibrationMode.ON else alarm.vibration
        if (mode == VibrationMode.OFF) return
        val v = vibrator ?: Haptics.vibrator(this).also { vibrator = it } ?: return
        if (!v.hasVibrator()) return
        val step = if (mode == VibrationMode.SYNC) (level * 4f).toInt().coerceIn(1, 4) else 4
        if (step == vibrationStep) return
        vibrationStep = step
        val amp = if (v.hasAmplitudeControl()) step * 255 / 4 else VibrationEffect.DEFAULT_AMPLITUDE
        runCatching { Haptics.play(v, alarm.vibrationPattern, amp, repeat = true, attrs = alarmAttributes) }
    }

    // ---------- Arrêt / relance ----------

    private val autoStop = Runnable {
        if (!preview && SnoozePolicy.canSnooze(alarm, snoozeCount)) snooze() else dismiss()
    }

    /**
     * Alarme de secours : personne n'a arrêté ni relancé après le délai réglé →
     * volume Alarme au maximum, sonnerie du téléphone (la playlist est coupée), vibration forte.
     */
    private val escalate = Runnable {
        if (state.value == null || escalated) return@Runnable
        escalated = true
        EventLog.add(this, "Alarme de secours : pas d'arrêt après ${reveil.store.data.value.settings.escalateMinutes} min, volume au maximum")
        val am = getSystemService(AudioManager::class.java)
        runCatching {
            if (restoreAlarmVolume == null) restoreAlarmVolume = am.getStreamVolume(AudioManager.STREAM_ALARM)
            am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
        }
        if (musicTakeover) {
            music?.pause()
            musicTakeover = false
        }
        if (player == null) {
            candidateIndex = 0
            playCurrentCandidate()
        }
        vibrationStep = -1
        vibrationOnlyFallback = vibrationOnlyFallback || alarm.vibration == VibrationMode.OFF
        updateVibration(1f)
    }

    private fun scheduleEscalation() {
        val minutes = reveil.store.data.value.settings.escalateMinutes
        if (minutes > 0 && !preview && state.value?.isSignal != true && !AlarmScheduler.isTimerRing(alarm.id)) {
            handler.postDelayed(escalate, minutes * 60_000L)
        }
    }

    private fun scheduleAutoStop() {
        val minutes = reveil.store.data.value.settings.autoStopMinutes
        if (minutes > 0 && SnoozePolicy.autoStopAllowed(alarm, snoozeCount)) {
            handler.postDelayed(autoStop, minutes * 60_000L)
        }
    }

    private fun dismiss() {
        if (state.value == null) { stopSelf(); return }
        EventLog.add(this, "Arrêtée : ${labelOf(null, alarm.id).takeIf { alarm.label.isBlank() } ?: alarm.label}")
        if (!preview && alarm.id > 0) runCatching {
            // Statistiques : heure réelle d'arrêt et relances (vraies alarmes seulement).
            val stat = RingStat(java.time.LocalDate.now().toString(), alarm.id, System.currentTimeMillis(), snoozeCount)
            reveil.store.update { d -> d.copy(ringStats = (listOf(stat) + d.ringStats).take(60)) }
        }
        if (!preview) {
            (listOf(alarm.id) + otherIds).forEach { AlarmScheduler.clearSnooze(this, it) }
            AlarmScheduler.rescheduleAll(this)
        }
        stopRinging()
    }

    private fun snooze() {
        if (state.value == null) { stopSelf(); return }
        if (preview || !SnoozePolicy.canSnooze(alarm, snoozeCount)) { dismiss(); return }
        otherIds.forEach { AlarmScheduler.clearSnooze(this, it) }
        EventLog.add(this, "Relancée de ${alarm.snoozeMinutes} min (relance n°${snoozeCount + 1})")
        AlarmScheduler.snooze(this, alarm.id, snoozeCount + 1, alarm.snoozeMinutes)
        stopRinging()
    }

    private fun stopRinging() {
        handler.removeCallbacksAndMessages(null)
        if (musicTakeover) music?.pause()
        music?.release()
        music = null
        musicTakeover = false
        musicSilentSince = 0L
        restoreMusicVolume?.let { v -> runCatching { getSystemService(AudioManager::class.java).setStreamVolume(AudioManager.STREAM_MUSIC, v, 0) } }
        restoreMusicVolume = null
        playTries = 0
        lastPlayTry = 0L
        releasePlayer()
        runCatching { vibrator?.cancel() }
        val am = getSystemService(AudioManager::class.java)
        focusRequest?.let { runCatching { am.abandonAudioFocusRequest(it) } }
        focusRequest = null
        restoreAlarmVolume?.let { v -> runCatching { am.setStreamVolume(AudioManager.STREAM_ALARM, v, 0) } }
        restoreAlarmVolume = null
        otherIds.clear()
        vibrationStep = -1
        vibrationOnlyFallback = false
        escalated = false
        clipActive = false
        state.value = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
}
