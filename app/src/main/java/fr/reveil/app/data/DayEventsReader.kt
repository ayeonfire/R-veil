package fr.reveil.app.data

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.provider.CalendarContract.Instances
import android.util.Log
import fr.reveil.app.domain.DayAgenda
import fr.reveil.app.domain.DayEvent
import java.time.LocalDate
import java.time.ZoneId

/** Lecture seule de l'agenda du téléphone pour « Ma journée ». Rien n'est enregistré ni envoyé, et aucun réveil n'en dépend. */
object DayEventsReader {
    /** [calendars] = agendas choisis ; null = ceux visibles dans l'agenda du téléphone. À appeler hors du fil principal. */
    fun read(ctx: Context, day: LocalDate, calendars: Set<Long>?): List<DayEvent> {
        if (!CalendarSync.hasPermission(ctx)) return emptyList()
        val zone = ZoneId.systemDefault()
        // Un jour de marge de chaque côté : les journées entières sont enregistrées en UTC. DayAgenda filtre ensuite.
        val from = day.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val to = day.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()
        val uri = Instances.CONTENT_URI.buildUpon().also { ContentUris.appendId(it, from); ContentUris.appendId(it, to) }.build()
        val out = mutableListOf<DayEvent>()
        runCatching {
            ctx.contentResolver.query(
                uri,
                arrayOf(
                    Instances.EVENT_ID, Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY, Instances.CALENDAR_ID,
                    Instances.CALENDAR_DISPLAY_NAME, Instances.VISIBLE, Instances.STATUS, Instances.SELF_ATTENDEE_STATUS,
                    Instances.CALENDAR_COLOR,
                ),
                null, null, null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val cal = c.getLong(5)
                    if (if (calendars == null) c.getInt(7) != 1 else cal !in calendars) continue
                    if (!c.isNull(8) && c.getInt(8) == Instances.STATUS_CANCELED) continue
                    if (c.getInt(9) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED) continue
                    out += DayEvent(
                        c.getLong(0), c.getString(1).orEmpty().ifBlank { "Sans titre" }, c.getLong(2), c.getLong(3),
                        c.getInt(4) == 1, cal, c.getString(6).orEmpty(), c.getInt(10) or (0xFF shl 24),
                    )
                }
            }
        }.onFailure { Log.w("DayEvents", "Lecture de la journée impossible", it) }
        return DayAgenda.on(out, day, zone)
    }

    /** Ouvre l'application d'agenda à ce jour ; false si aucune n'est installée. */
    fun openDay(ctx: Context, day: LocalDate): Boolean {
        val ms = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").also { ContentUris.appendId(it, ms) }.build()
        return start(ctx, Intent(Intent.ACTION_VIEW, uri))
    }

    fun openEvent(ctx: Context, e: DayEvent): Boolean = start(
        ctx,
        Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, e.id))
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.beginMs).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.endMs),
    )

    private fun start(ctx: Context, i: Intent) = runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
}
