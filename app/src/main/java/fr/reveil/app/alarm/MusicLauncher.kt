package fr.reveil.app.alarm

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.view.KeyEvent
import fr.reveil.app.reveil

/**
 * Seuls moyens publics d'agir sur une application musicale tierce :
 *  1) ouvrir un lien (ACTION_VIEW) ciblant son package ;
 *  2) envoyer une touche média Lecture/Pause à la dernière session média active.
 * Rien ne garantit que l'application démarre la lecture : c'est elle qui décide.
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
        val custom = ctx.reveil.store.data.value.settings.musicPackage.trim()
        if (custom.isNotEmpty()) return custom
        return KNOWN.firstOrNull { runCatching { ctx.packageManager.getPackageInfo(it, 0) }.isSuccess }
    }

    /** Retourne (succès, explication lisible). */
    fun launchReport(ctx: Context, url: String): Pair<Boolean, String> {
        val base = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pkg = pickPackage(ctx)
        if (pkg != null) {
            val r = runCatching { ctx.startActivity(Intent(base).setPackage(pkg)) }
            if (r.isSuccess) return true to "Lien ouvert dans $pkg."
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

    fun launch(ctx: Context, url: String): Boolean = launchReport(ctx, url).first

    fun mediaKey(ctx: Context, keyCode: Int) {
        val am = ctx.getSystemService(AudioManager::class.java)
        runCatching {
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
    }
}
