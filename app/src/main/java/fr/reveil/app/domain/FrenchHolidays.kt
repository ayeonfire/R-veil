package fr.reveil.app.domain

import fr.reveil.app.model.HolidayRegion
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/** Jours fériés français calculés localement (aucune connexion nécessaire). */
object FrenchHolidays {
    private val cache = ConcurrentHashMap<Pair<Int, HolidayRegion>, Map<LocalDate, String>>()

    /** Dimanche de Pâques (algorithme de Meeus/Jones/Butcher, calendrier grégorien). */
    fun easterSunday(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = (h + l - 7 * m + 114) % 31 + 1
        return LocalDate.of(year, month, day)
    }

    fun forYear(year: Int, region: HolidayRegion): Map<LocalDate, String> =
        cache.getOrPut(year to region) { compute(year, region) }

    fun nameOf(date: LocalDate, region: HolidayRegion): String? = forYear(date.year, region)[date]

    private fun compute(year: Int, region: HolidayRegion): Map<LocalDate, String> {
        val e = easterSunday(year)
        val m = LinkedHashMap<LocalDate, String>()
        fun add(d: LocalDate, name: String) { m[d] = m[d]?.let { "$it / $name" } ?: name }
        add(LocalDate.of(year, 1, 1), "Jour de l'an")
        add(e.plusDays(1), "Lundi de Pâques")
        add(LocalDate.of(year, 5, 1), "Fête du Travail")
        add(LocalDate.of(year, 5, 8), "Victoire 1945")
        add(e.plusDays(39), "Ascension")
        add(e.plusDays(50), "Lundi de Pentecôte")
        add(LocalDate.of(year, 7, 14), "Fête nationale")
        add(LocalDate.of(year, 8, 15), "Assomption")
        add(LocalDate.of(year, 11, 1), "Toussaint")
        add(LocalDate.of(year, 11, 11), "Armistice 1918")
        add(LocalDate.of(year, 12, 25), "Noël")
        when (region) {
            HolidayRegion.METROPOLE -> Unit
            HolidayRegion.ALSACE_MOSELLE -> {
                add(e.minusDays(2), "Vendredi saint")
                add(LocalDate.of(year, 12, 26), "Saint-Étienne")
            }
            HolidayRegion.GUADELOUPE -> add(LocalDate.of(year, 5, 27), "Abolition de l'esclavage")
            HolidayRegion.MARTINIQUE -> add(LocalDate.of(year, 5, 22), "Abolition de l'esclavage")
            HolidayRegion.GUYANE -> add(LocalDate.of(year, 6, 10), "Abolition de l'esclavage")
            HolidayRegion.REUNION -> add(LocalDate.of(year, 12, 20), "Abolition de l'esclavage")
            HolidayRegion.MAYOTTE -> add(LocalDate.of(year, 4, 27), "Abolition de l'esclavage")
        }
        return m
    }
}
