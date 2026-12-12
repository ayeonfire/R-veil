package fr.reveil.app.alarm

import android.content.ComponentName
import android.content.Context
import android.media.browse.MediaBrowser
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.media.MediaMetadata
import android.service.media.MediaBrowserService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.view.KeyEvent
import fr.reveil.app.reveil

/**
 * Moyens publics d'agir sur une application musicale tierce, du plus direct au plus général :
 *  1) MediaBrowser : connexion à son service de navigation (celui d'Android Auto), sans écran ni autorisation ;
 *  2) ouvrir un lien (ACTION_VIEW) ciblant son package ;
 *  3) envoyer une touche média Lecture/Pause à la dernière session média active.
 * Rien ne garantit que l'application accepte ou démarre la lecture : c'est elle qui décide.
 */
object MusicLauncher {
    private val KNOWN = listOf("app.revanced.android.apps.youtube.music", "com.google.android.apps.youtube.music")

    data class AppEntry(val label: String, val pkg: String)

    /** Applications ayant une icône de lancement : source fiable des noms de package installés. */
    fun installedApps(ctx: Context): List<AppEntry> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { AppEntry(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }

    fun labelOf(ctx: Context, pkg: String): String? =
        runCatching { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrNull()

    fun pickPackage(ctx: Context): String? {
        fun installed(p: String) = runCatching { ctx.packageManager.getPackageInfo(p, 0) }.isSuccess
        val custom = ctx.reveil.store.data.value.settings.musicPackage.trim()
        // Application choisie puis désinstallée : retour à la détection automatique.
        if (custom.isNotEmpty() && installed(custom)) return custom
        return KNOWN.firstOrNull { installed(it) }
    }

    /** page « playlist?list=ID » -> lien de lecture « watch?list=ID » (la page de playlist seule ne lance pas la lecture). */
    fun playbackUrl(url: String): String {
        val uri = Uri.parse(url)
        val list = uri.getQueryParameter("list")
        val isMusicPlaylistPage = uri.host?.contains("music.youtube.com") == true && uri.path?.startsWith("/playlist") == true
        return if (list != null && isMusicPlaylistPage) "https://music.youtube.com/watch?list=$list" else url
    }

    /** Lecture / pause via la touche média standard envoyée à la dernière session média active. */
    fun requestPlay(ctx: Context) = mediaKey(ctx, KeyEvent.KEYCODE_MEDIA_PLAY)

    fun requestPause(ctx: Context) = mediaKey(ctx, KeyEvent.KEYCODE_MEDIA_PAUSE)

    /** Service MediaBrowser exposé par l'application (null si elle n'en a pas ou n'est pas visible). */
    fun browserService(ctx: Context, pkg: String): ComponentName? =
        runCatching {
            ctx.packageManager.queryIntentServices(Intent(MediaBrowserService.SERVICE_INTERFACE).setPackage(pkg), 0)
                .firstOrNull()?.serviceInfo?.let { ComponentName(it.packageName, it.name) }
        }.getOrNull()

    /** Test complet par le même chemin que la sonnerie : connexion directe, puis lien, puis Lecture. */
    fun testSequence(ctx: Context, url: String, shuffle: Boolean, report: (String) -> Unit) {
        val m = MusicPlayback(ctx, url, shuffle, report)
        m.start()
        val h = Handler(Looper.getMainLooper())
        val am = ctx.getSystemService(AudioManager::class.java)
        h.postDelayed({ if (am.isMusicActive) m.shuffleNow() else m.nudge() }, 6_000)
        h.postDelayed({ if (am.isMusicActive) m.shuffleNow() else m.nudge() }, 11_000)
        h.postDelayed({
            report(
                if (am.isMusicActive) "Lecture détectée : la playlist peut servir de sonnerie."
                else "Aucune lecture détectée après 16 s : la sonnerie du téléphone prendra le relais au réveil." +
                    " Essayez un lien de lecture complet (watch?v=…&list=…).",
            )
            m.release()
        }, 16_000)
    }

    /** Retourne (succès, explication lisible). */
    fun launchReport(ctx: Context, rawUrl: String): Pair<Boolean, String> {
        val url = if (ctx.reveil.store.data.value.settings.musicConvertLink) playbackUrl(rawUrl) else rawUrl
        val base = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pkg = pickPackage(ctx)
        if (pkg != null) {
            val r = runCatching { ctx.startActivity(Intent(base).setPackage(pkg)) }
            if (r.isSuccess) return true to "Lien ouvert dans $pkg ($url)."
            val why = r.exceptionOrNull()?.javaClass?.simpleName ?: "erreur"
            val open = ctx.packageManager.getLaunchIntentForPackage(pkg)
            if (open != null && runCatching { ctx.startActivity(open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) {
                return false to "$pkg n'accepte pas ce lien ($why) : l'application a seulement été ouverte, sans lecture. " +
                    "Activez « Ouvrir par défaut » pour music.youtube.com dans ses réglages Android, ou vérifiez le lien."
            }
            return false to "Le package « $pkg » est introuvable ou ne peut pas s'ouvrir ($why). Choisissez-le dans la liste des applications."
        }
        return if (runCatching { ctx.startActivity(base) }.isSuccess)
            false to "Aucune application musicale détectée : le lien a été ouvert par une autre application (navigateur ?)."
        else false to "Aucune application n'a pu ouvrir ce lien."
    }

    fun mediaKey(ctx: Context, keyCode: Int) {
        val am = ctx.getSystemService(AudioManager::class.java)
        runCatching {
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
    }
}

/**
 * Une tentative de lecture de playlist. Ne coupe jamais la sonnerie elle-même : c'est AlarmService qui décide,
 * en constatant que de la musique sort réellement (AudioManager.isMusicActive).
 */
class MusicPlayback(
    private val ctx: Context,
    private val url: String,
    private val shuffle: Boolean,
    private val log: (String) -> Unit,
) {
    private var browser: MediaBrowser? = null
    private var controller: MediaController? = null
    private var linkOpened = false
    private var shuffled = false

    fun start() {
        val pkg = MusicLauncher.pickPackage(ctx)
        val service = pkg?.let { MusicLauncher.browserService(ctx, it) }
        if (service == null) {
            log("Pas de connexion directe possible : ouverture du lien.")
            openLink()
            return
        }
        val callback = object : MediaBrowser.ConnectionCallback() {
            override fun onConnected() {
                val c = runCatching { MediaController(ctx, browser!!.sessionToken) }.getOrNull()
                if (c == null) { onConnectionFailed(); return }
                controller = c
                log("Connexion directe acceptée par $pkg.")
                runCatching { c.transportControls.playFromUri(Uri.parse(MusicLauncher.playbackUrl(url)), null) }
                Handler(Looper.getMainLooper()).postDelayed({ log("Après la demande directe : ${describe()}") }, 4_000)
            }
            override fun onConnectionFailed() {
                log("Connexion directe refusée par $pkg : ouverture du lien.")
                openLink()
            }
            override fun onConnectionSuspended() { controller = null }
        }
        browser = runCatching { MediaBrowser(ctx, service, callback, null).also { it.connect() } }
            .getOrElse { openLink(); null }
    }

    /** true si l'application dit lire ou charger : il faut alors attendre, pas relancer (sinon la lecture se coupe). */
    val busy: Boolean
        get() = controller?.playbackState?.state in BUSY

    /** État rapporté par l'application, pour le journal : « lecture · titre ». */
    fun describe(): String {
        val c = controller ?: return "pas de connexion directe"
        val st = when (c.playbackState?.state) {
            PlaybackState.STATE_PLAYING -> "lecture"
            PlaybackState.STATE_BUFFERING, PlaybackState.STATE_CONNECTING -> "chargement"
            PlaybackState.STATE_PAUSED -> "en pause"
            PlaybackState.STATE_STOPPED, PlaybackState.STATE_NONE, null -> "arrêtée"
            PlaybackState.STATE_ERROR -> "erreur (${c.playbackState?.errorMessage ?: "?"})"
            else -> "état ${c.playbackState?.state}"
        }
        val title = c.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
        return if (title.isNullOrBlank()) st else "$st · $title"
    }

    /** Relance si rien ne joue : d'abord le lien (si la connexion directe a ignoré la playlist), puis « Lecture ». */
    fun nudge() {
        if (busy) return
        val c = controller
        when {
            !linkOpened -> openLink()
            c != null -> runCatching { c.transportControls.play() }
            else -> MusicLauncher.requestPlay(ctx)
        }
    }

    /**
     * Lecture aléatoire, appelée quand la musique joue (la file d'attente est alors connue) :
     * active le mode aléatoire puis saute à un titre tiré au hasard dans la file.
     */
    fun shuffleNow() {
        if (!shuffle || shuffled) return
        val c = controller ?: return
        shuffled = true
        // Commande envoyée par MediaControllerCompat.setShuffleMode (AndroidX), comprise par les lecteurs AndroidX/Media3.
        runCatching {
            c.transportControls.sendCustomAction(
                "android.support.v4.media.session.action.SET_SHUFFLE_MODE",
                Bundle().apply { putInt("android.support.v4.media.session.action.ARGUMENT_SHUFFLE_MODE", 1) },
            )
        }
        val queue = c.queue.orEmpty()
        if (queue.size > 1) {
            val pick = queue.random()
            runCatching { c.transportControls.skipToQueueItem(pick.queueId) }
            log("Aléatoire : titre ${queue.indexOf(pick) + 1} sur ${queue.size}")
        } else {
            runCatching { c.transportControls.skipToNext() }
            log("Aléatoire : file d'attente non fournie par l'application, passage au titre suivant")
        }
    }

    fun pause() {
        controller?.let { runCatching { it.transportControls.pause() } } ?: MusicLauncher.requestPause(ctx)
    }

    fun release() {
        runCatching { browser?.disconnect() }
        browser = null
        controller = null
    }

    private companion object {
        val BUSY = setOf(
            PlaybackState.STATE_PLAYING, PlaybackState.STATE_BUFFERING, PlaybackState.STATE_CONNECTING,
            PlaybackState.STATE_SKIPPING_TO_NEXT, PlaybackState.STATE_SKIPPING_TO_PREVIOUS, PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM,
        )
    }

    private fun openLink() {
        if (linkOpened) return
        linkOpened = true
        log(MusicLauncher.launchReport(ctx, url).second)
    }
}
