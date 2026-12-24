package fr.reveil.app.alarm

import android.app.AlertDialog
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.domain.RingTarget
import fr.reveil.app.reveil
import java.time.ZonedDateTime

/**
 * Tuile des réglages rapides « Prochain réveil » : affiche l'heure ; un toucher propose d'ignorer cette sonnerie
 * (avec confirmation, pour éviter un toucher accidentel).
 */
class NextAlarmTile : TileService() {
    private fun next() = NextOccurrence.nextOverall(reveil.store.data.value, ZonedDateTime.now())

    override fun onStartListening() = refresh()

    private fun refresh() {
        val tile = qsTile ?: return
        val n = next()
        tile.label = "Prochain réveil"
        val text = n?.let { "${Format.dayLabel(it.at.toLocalDate())} ${Format.time(it.at)}" } ?: "Aucun"
        if (Build.VERSION.SDK_INT >= 29) tile.subtitle = text else tile.label = "Réveil $text"
        tile.state = if (n != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    override fun onClick() {
        val n = next() ?: return
        val what = if (n.snoozed) "la relance de ${Format.time(n.at)}" else "le réveil de ${Format.dayLabel(n.at.toLocalDate())} ${Format.time(n.at)}"
        val show = {
            showDialog(
                AlertDialog.Builder(this)
                    .setTitle("Ignorer $what ?")
                    .setMessage("Seule cette sonnerie est sautée ; l'alarme reprend ensuite normalement.")
                    .setPositiveButton("Ignorer") { _, _ -> AlarmSkip.skipUpcoming(this, RingTarget(n.alarmId, n.snoozed, n.at.toInstant().toEpochMilli())); refresh() }
                    .setNegativeButton("Annuler", null)
                    .create(),
            )
        }
        if (isLocked) unlockAndRun { show() } else show()
    }
}
