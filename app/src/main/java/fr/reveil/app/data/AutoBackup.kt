package fr.reveil.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import fr.reveil.app.reveil
import java.text.DateFormat
import java.util.Date

/**
 * Sauvegarde automatique de la configuration, remplacée à chaque modification, au choix :
 *  - dans un FICHIER créé chez un fournisseur cloud (Google Drive, OneDrive… : c'est son application qui l'envoie en ligne) ;
 *  - dans un DOSSIER du téléphone.
 * Le réveil lui-même n'utilise jamais Internet.
 */
object AutoBackup {
    private const val FILE = "reveil-sauvegarde.json"
    const val CLOUD_FILE = "horloge-sauvegarde.json"
    private val handler = Handler(Looper.getMainLooper())
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("backup", Context.MODE_PRIVATE)

    fun folder(ctx: Context): Uri? = prefs(ctx).getString("tree", null)?.let { Uri.parse(it) }

    fun file(ctx: Context): Uri? = prefs(ctx).getString("file", null)?.let { Uri.parse(it) }

    fun isOn(ctx: Context) = folder(ctx) != null || file(ctx) != null

    fun setFolder(ctx: Context, uri: Uri) {
        ctx.contentResolver.takePersistableUriPermission(
            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        prefs(ctx).edit().clear().putString("tree", uri.toString()).apply()
    }

    /** Fichier créé par l'utilisateur (Google Drive, OneDrive…) ; l'accès est conservé entre les redémarrages. */
    fun setFile(ctx: Context, uri: Uri) {
        ctx.contentResolver.takePersistableUriPermission(
            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        prefs(ctx).edit().clear().putString("file", uri.toString()).apply()
    }

    fun clear(ctx: Context) = prefs(ctx).edit().clear().apply()

    fun status(ctx: Context): String {
        if (!isOn(ctx)) return "Désactivée."
        val at = prefs(ctx).getLong("at", 0)
        val err = prefs(ctx).getString("error", null)
        return when {
            err != null -> "Dernière tentative en échec : $err"
            at == 0L -> "Emplacement choisi, aucune sauvegarde faite pour l'instant."
            else -> "Dernière sauvegarde : " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(at))
        }
    }

    fun isStale(ctx: Context): Boolean =
        isOn(ctx) && System.currentTimeMillis() - prefs(ctx).getLong("at", 0) > 24 * 3600_000L

    /** Demande une sauvegarde différée (regroupe les modifications rapprochées). */
    fun request(ctx: Context) {
        if (!isOn(ctx)) return
        val app = ctx.applicationContext
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ Thread { backupNow(app) }.start() }, 5_000)
    }

    private fun findFile(ctx: Context, tree: Uri): Uri? {
        val id = DocumentsContract.getTreeDocumentId(tree)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id)
        ctx.contentResolver.query(
            children, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null,
        )?.use { c ->
            while (c.moveToNext()) if (c.getString(1) == FILE) return DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0))
        }
        return null
    }

    fun backupNow(ctx: Context): Result<Unit> {
        val result = runCatching {
            val target = file(ctx) ?: run {
                val tree = folder(ctx) ?: error("Aucun emplacement choisi")
                val dir = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
                findFile(ctx, tree)
                    ?: DocumentsContract.createDocument(ctx.contentResolver, dir, "application/json", FILE)
                    ?: error("Création du fichier impossible")
            }
            val out = ctx.contentResolver.openOutputStream(target, "wt") ?: error("Écriture impossible")
            out.use { it.write(ctx.reveil.store.exportJson().toByteArray(Charsets.UTF_8)) }
        }
        prefs(ctx).edit().apply {
            if (result.isSuccess) { putLong("at", System.currentTimeMillis()); remove("error") }
            else putString("error", result.exceptionOrNull()?.message ?: "erreur")
        }.apply()
        return result
    }

    fun read(ctx: Context): String? = runCatching {
        val f = file(ctx) ?: folder(ctx)?.let { findFile(ctx, it) } ?: return null
        ctx.contentResolver.openInputStream(f)?.use { it.readBytes().toString(Charsets.UTF_8) }
    }.getOrNull()
}
