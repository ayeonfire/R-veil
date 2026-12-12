package fr.reveil.app.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import fr.reveil.app.model.AppData
import fr.reveil.app.reveil
import java.io.File
import java.io.IOException

/**
 * Les fichiers choisis (téléphone, OneDrive via le sélecteur système…) sont copiés
 * dans l'application : la sonnerie fonctionne hors ligne et ne dépend plus
 * de l'emplacement d'origine (fichier déplacé ou supprimé).
 */
object AudioFiles {
    private const val MAX_BYTES = 100L * 1024 * 1024

    data class Imported(val path: String, val name: String, val durationMs: Long)

    fun dir(ctx: Context): File = File(ctx.reveil.store.dir, "audio").apply { mkdirs() }

    fun import(ctx: Context, uri: Uri): Imported {
        val name = displayName(ctx, uri) ?: "audio"
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(60)
        val dest = File(dir(ctx), "${System.currentTimeMillis()}_$safe")
        val input = ctx.contentResolver.openInputStream(uri) ?: throw IOException("Fichier inaccessible")
        input.use { i -> dest.outputStream().use { o -> i.copyTo(o) } }
        if (dest.length() > MAX_BYTES) { dest.delete(); throw IOException("Fichier trop volumineux (100 Mo max)") }
        val d = duration(dest.path)
        if (d <= 0) { dest.delete(); throw IOException("Format audio non reconnu") }
        return Imported(dest.path, name, d)
    }

    fun duration(path: String): Long {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(path)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (e: Exception) {
            0L
        } finally {
            runCatching { r.release() }
        }
    }

    /** Supprime les copies qui ne sont plus utilisées par aucune alarme. */
    fun cleanup(ctx: Context, data: AppData) {
        val used = (data.alarms.mapNotNull { it.soundUri } +
            listOfNotNull(data.settings.timerSound.uri, data.settings.swSound.uri, data.settings.alarmTemplate?.soundUri)).toSet()
        dir(ctx).listFiles()?.forEach { if (it.path !in used) it.delete() }
    }

    private fun displayName(ctx: Context, uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()
}
