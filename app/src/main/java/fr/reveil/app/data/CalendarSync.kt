package fr.reveil.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.UserManager
import android.provider.CalendarContract
import android.util.Log
import androidx.core.content.ContextCompat
import fr.reveil.app.model.CalendarMode
import fr.reveil.app.model.CalendarSkip
import fr.reveil.app.reveil
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Lit l'agenda Android (Google Agenda synchronisé sur le téléphone, fonctionne hors ligne une fois synchronisé).
 * Le résultat est mis en cache : l'agenda est illisible avant le premier déverrouillage et le calcul des alarmes reste pur.
 */
object CalendarSync {
    private const val TAG = "CalendarSync"
    private const val WINDOW_DAYS = 120L

    data class CalendarInfo(val id: Long, val name: String, val account: String, val visible: Boolean = true, val color: Int = 0)

    fun hasPermission(ctx: Context) =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    private fun unlocked(ctx: Context) = ctx.getSystemService(UserManager::class.java).isUserUnlocked

    fun listCalendars(ctx: Context): List<CalendarInfo> {
        if (!hasPermission(ctx)) return emptyList()
        val out = mutableListOf<CalendarInfo>()
        runCatching {
            ctx.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, CalendarContract.Calendars.ACCOUNT_NAME, CalendarContract.Calendars.VISIBLE, CalendarContract.Calendars.CALENDAR_COLOR),
                null, null, CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            )?.use { c -> while (c.moveToNext()) out += CalendarInfo(c.getLong(0), c.getString(1) ?: "?", c.getString(2) ?: "", c.getInt(3) == 1, c.getInt(4) or (0xFF shl 24)) }
        }.onFailure { Log.w(TAG, "Liste des agendas impossible", it) }
        return out
    }

    /** Retourne true si le cache a changé. En cas d'échec, l'ancien cache est conservé. */
    fun refresh(ctx: Context): Boolean {
        val store = ctx.reveil.store
        val s = store.data.value.settings
        if (!s.calendarSyncEnabled || !hasPermission(ctx) || !unlocked(ctx)) return false
        val modes = s.calendarModes.filterValues { it != CalendarMode.IGNORE }
        val keywords = s.calendarKeywords.split(',', ';').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val limit = today.plusDays(WINDOW_DAYS)
        val found = sortedMapOf<String, String>()
        try {
            val projection = arrayOf(
                CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.CALENDAR_ID,
            )
            val cursor = CalendarContract.Instances.query(
                ctx.contentResolver, projection,
                today.atStartOfDay(zone).toInstant().toEpochMilli(), limit.atStartOfDay(zone).toInstant().toEpochMilli(),
            ) ?: return false
            cursor.use { c ->
                while (c.moveToNext()) {
                    val mode = modes[c.getLong(4)] ?: continue
                    val title = c.getString(0) ?: ""
                    if (mode == CalendarMode.KEYWORDS && keywords.none { title.lowercase().contains(it) }) continue
                    val b = c.getLong(1)
                    val e = c.getLong(2)
                    val first: LocalDate
                    val last: LocalDate
                    if (c.getInt(3) == 1) { // journée entière : bornes en UTC, fin exclusive
                        first = Instant.ofEpochMilli(b).atZone(ZoneOffset.UTC).toLocalDate()
                        last = Instant.ofEpochMilli(e).atZone(ZoneOffset.UTC).toLocalDate().minusDays(1)
                    } else {
                        first = Instant.ofEpochMilli(b).atZone(zone).toLocalDate()
                        last = Instant.ofEpochMilli(maxOf(b, e - 1)).atZone(zone).toLocalDate()
                    }
                    var d = if (first.isBefore(today)) today else first
                    while (!d.isAfter(last) && d.isBefore(limit)) {
                        found.putIfAbsent(d.toString(), title.ifBlank { "Événement" })
                        d = d.plusDays(1)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Lecture de l'agenda impossible, cache conservé", e)
            return false
        }
        val skips = found.map { CalendarSkip(it.key, it.value) }
        val changed = skips != store.data.value.calendarSkips
        store.update { it.copy(calendarSkips = skips, calendarSyncedAt = System.currentTimeMillis()) }
        return changed
    }
}
