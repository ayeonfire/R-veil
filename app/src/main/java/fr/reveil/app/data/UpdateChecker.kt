package fr.reveil.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import fr.reveil.app.BuildConfig
import fr.reveil.app.domain.AppVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs

/**
 * Seul accès Internet de l'application : lire le numéro de la dernière version publiée sur GitHub.
 * Rien n'est envoyé. Totalement séparé des alarmes : stockage à part, appelé uniquement écran de l'appli ouvert, toute erreur est ignorée.
 */
object UpdateChecker {
    private const val API = "https://api.github.com/repos/ayeonfire/R-veil/releases/latest"
    private const val APK = "https://github.com/ayeonfire/R-veil/releases/latest/download/Horloge.apk"
    private const val DAY_MS = 24 * 3600_000L
    private const val MAX_CHARS = 200_000

    private val _available = MutableStateFlow<String?>(null)
    /** Version plus récente à proposer, ou null. */
    val available: StateFlow<String?> = _available.asStateFlow()

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("update", Context.MODE_PRIVATE)

    /** À l'ouverture : réaffiche ce qui est connu, puis interroge GitHub au plus une fois par jour. */
    suspend fun onOpen(ctx: Context) {
        val now = System.currentTimeMillis()
        show(prefs(ctx).getString("latest", null))
        if (abs(now - prefs(ctx).getLong("at", 0)) >= DAY_MS) check(ctx)
    }

    /** Retourne false si GitHub n'a pas pu être consulté. */
    suspend fun check(ctx: Context): Boolean {
        val latest = withContext(Dispatchers.IO) {
            runCatching { AppVersion.fromReleaseJson(fetch()) }.onFailure { Log.i("UpdateChecker", "Vérification impossible : $it") }.getOrNull()
        } ?: return false
        prefs(ctx).edit().putString("latest", latest).putLong("at", System.currentTimeMillis()).apply()
        show(latest)
        return true
    }

    /** « Plus tard » : masqué jusqu'à la vérification suivante (le lendemain). */
    fun later(ctx: Context) {
        prefs(ctx).edit().remove("latest").apply()
        _available.value = null
    }

    /** Le navigateur télécharge l'APK ; l'adresse est fixe, jamais lue dans la réponse. */
    fun download(ctx: Context): Boolean = runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(APK))) }.isSuccess

    private fun show(latest: String?) {
        _available.value = AppVersion.clean(latest)?.takeIf { AppVersion.isNewer(it, BuildConfig.VERSION_NAME) }
    }

    private fun fetch(): String {
        val c = URL(API).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 8_000
            c.readTimeout = 8_000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "Horloge-Android")
            if (c.responseCode != 200) error("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { r ->
                val buf = CharArray(8_192)
                val sb = StringBuilder()
                while (sb.length < MAX_CHARS) { val n = r.read(buf); if (n < 0) break; sb.append(buf, 0, n) }
                sb.toString()
            }
        } finally { c.disconnect() }
    }
}
