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

    fun pickPackage(ctx: Context): String? {
        val custom = ctx.reveil.store.data.value.settings.musicPackage.trim()
        if (custom.isNotEmpty()) return custom
        return KNOWN.firstOrNull { runCatching { ctx.packageManager.getPackageInfo(it, 0) }.isSuccess }
    }

    fun launch(ctx: Context, url: String): Boolean {
        val base = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pkg = pickPackage(ctx)
        if (pkg != null) {
            if (runCatching { ctx.startActivity(Intent(base).setPackage(pkg)) }.isSuccess) return true
        }
        return runCatching { ctx.startActivity(base) }.isSuccess
    }

    fun mediaKey(ctx: Context, keyCode: Int) {
        val am = ctx.getSystemService(AudioManager::class.java)
        runCatching {
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
    }
}
