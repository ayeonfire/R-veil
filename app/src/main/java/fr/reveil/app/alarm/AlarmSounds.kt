package fr.reveil.app.alarm

import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
import fr.reveil.app.R
import fr.reveil.app.model.SoundSource
import java.io.File

/** Chaîne de sons à essayer, du choix de l'utilisateur jusqu'au carillon intégré (toujours disponible, hors ligne). */
object AlarmSounds {
    fun bundled(ctx: Context): Uri = Uri.parse("android.resource://${ctx.packageName}/${R.raw.fallback_alarm}")

    fun candidates(ctx: Context, source: SoundSource, uri: String?): List<Uri> {
        val bundled = bundled(ctx)
        val sysDefault: Uri? = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val file: Uri? = if (source == SoundSource.FILE) uri?.let { File(it) }?.takeIf { it.exists() }?.let { Uri.fromFile(it) } else null
        val chosen: Uri? = if (source == SoundSource.SYSTEM) (uri?.let { Uri.parse(it) } ?: sysDefault) else null
        return when (source) {
            SoundSource.FILE -> listOfNotNull(file, sysDefault, bundled)
            SoundSource.SYSTEM -> listOfNotNull(chosen, sysDefault, bundled)
            SoundSource.BUNDLED -> listOfNotNull(bundled, sysDefault)
            SoundSource.PLAYLIST -> listOfNotNull(sysDefault, bundled) // son de secours si la musique ne démarre pas
        }.distinct()
    }
}
