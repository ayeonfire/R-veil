package fr.reveil.app.model

import kotlinx.serialization.Serializable

@Serializable
enum class ScheduleMode { ONCE, WEEKLY, EVEN_ODD, DATES }

@Serializable
enum class SoundSource { SYSTEM, BUNDLED, FILE, PLAYLIST }

@Serializable
enum class RampCurve { LINEAR, SOFT, ACCELERATED, CUSTOM }

/** Comportement de la dernière sonnerie, quand la relance n'est plus disponible. */
@Serializable
enum class AfterLastSnooze { AUTO_STOP, KEEP_RINGING }

@Serializable
enum class VibrationMode { OFF, ON, SYNC }

@Serializable
enum class VibrationPattern(val timings: LongArray) {
    STANDARD(longArrayOf(0, 800, 800)),
    PULSE(longArrayOf(0, 200, 200, 200, 1000)),
    HEARTBEAT(longArrayOf(0, 100, 120, 180, 900)),
    LONG(longArrayOf(0, 1500, 600)),
}

@Serializable
enum class ExceptionKind { SKIP, FORCE }

@Serializable
enum class CalendarMode { IGNORE, KEYWORDS, ALL }

@Serializable
enum class RingTheme { NIGHT, DAWN, FOREST, BLACK, CUSTOM }

/** Style général : ne change que les couleurs, les fonds et les cadres, jamais la disposition. */
@Serializable
enum class Ambiance { EPUREE, AUBE, CLASSIQUE }

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Serializable
enum class HolidayRegion(val label: String) {
    METROPOLE("France métropolitaine"),
    ALSACE_MOSELLE("Alsace-Moselle"),
    GUADELOUPE("Guadeloupe"),
    MARTINIQUE("Martinique"),
    GUYANE("Guyane"),
    REUNION("La Réunion"),
    MAYOTTE("Mayotte"),
}

/** Jour ISO (1 = lundi … 7 = dimanche) et heure en minutes depuis minuit. */
@Serializable
data class DayTime(val day: Int, val minuteOfDay: Int)

@Serializable
data class Alarm(
    val id: Int,
    val label: String = "",
    val enabled: Boolean = true,
    val minuteOfDay: Int = 7 * 60,
    val mode: ScheduleMode = ScheduleMode.WEEKLY,
    val onceDate: String? = null,
    /** true = la date est calculée automatiquement : prochaine occurrence de l'heure choisie. */
    val onceAuto: Boolean = true,
    val weekDays: Set<Int> = setOf(1, 2, 3, 4, 5),
    /** Une semaine sur deux, alternance continue (indépendante de la numérotation ISO). */
    val everyOtherWeek: Boolean = false,
    /** Un lundi (ISO yyyy-MM-dd) d'une semaine où l'alarme sonne. */
    val weekRefDate: String? = null,
    val evenWeek: List<DayTime> = emptyList(),
    val oddWeek: List<DayTime> = emptyList(),
    val dates: List<String> = emptyList(),
    val skipHolidays: Boolean = false,
    val sound: SoundSource = SoundSource.SYSTEM,
    val soundUri: String? = null,
    val soundName: String? = null,
    val clipStartMs: Long = 0,
    val clipEndMs: Long = 0,
    val clipLoop: Boolean = true,
    val volumeStart: Int = 20,
    val volumeEnd: Int = 100,
    val rampSeconds: Int = 45,
    val curve: RampCurve = RampCurve.SOFT,
    val customExponent: Float = 2f,
    val snoozeEnabled: Boolean = true,
    val snoozeMinutes: Int = 10,
    val snoozeMax: Int = 3,
    val afterLastSnooze: AfterLastSnooze = AfterLastSnooze.AUTO_STOP,
    val vibration: VibrationMode = VibrationMode.ON,
    val vibrationPattern: VibrationPattern = VibrationPattern.STANDARD,
    val musicAppUrl: String? = null,
    /** Playlist en lecture aléatoire (premier titre compris). */
    val musicShuffle: Boolean = false,
    /** Respecter les jours sans réveil issus de l'agenda. */
    val followCalendar: Boolean = true,
    /** Compte pour le rappel du coucher. */
    val bedtimeReminder: Boolean = true,
)

@Serializable
data class CalendarException(
    val id: Long,
    val label: String = "",
    val start: String,
    val end: String,
    val kind: ExceptionKind = ExceptionKind.SKIP,
    /** null = s'applique à toutes les alarmes. */
    val alarmId: Int? = null,
    /** Se répète chaque année aux mêmes jours et mois. */
    val yearly: Boolean = false,
)

@Serializable
data class Snooze(val alarmId: Int, val count: Int, val triggerAtMillis: Long)

/** Son choisi pour les minuteurs ou le chronomètre (la playlist n'est possible que pour les alarmes). */
@Serializable
data class SoundChoice(val source: SoundSource = SoundSource.SYSTEM, val uri: String? = null, val name: String? = null)

@Serializable
data class AppSettings(
    /** Réglages repris par toute nouvelle alarme (heure, jours, son, volume, relance, vibration…) ; null = réglages d'origine. */
    val alarmTemplate: Alarm? = null,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val region: HolidayRegion = HolidayRegion.METROPOLE,
    /** 0 = jamais. */
    val autoStopMinutes: Int = 10,
    /** Alarme de secours : sans arrêt après ce délai, volume Alarme au maximum et sonnerie du téléphone (0 = jamais). */
    val escalateMinutes: Int = 3,
    /** Lever de soleil : l'écran s'éclaircit pendant ces minutes avant le réveil (0 = désactivé). */
    val sunriseMinutes: Int = 0,
    /** Réglages utilisés par le prochain test « sonner dans 1 min » lancé depuis une alarme (null = réglages d'origine). */
    val testAlarm: Alarm? = null,
    val showNextAlarmNotification: Boolean = false,
    /** Chercher une nouvelle version sur GitHub à l'ouverture (au plus une fois par jour). */
    val updateCheck: Boolean = true,
    val calendarSyncEnabled: Boolean = false,
    /** Mode par identifiant d'agenda Android (absent = ignoré). */
    val calendarModes: Map<Long, CalendarMode> = emptyMap(),
    val calendarKeywords: String = "congé, conge, férié, absent, vacances",
    /** Package de l'application musicale ; vide = détection automatique (ReVanced puis officielle). */
    val musicPackage: String = "",
    /** Transforme un lien de page de playlist en lien de lecture (watch?list=…). */
    val musicConvertLink: Boolean = true,
    val bedtimeEnabled: Boolean = false,
    val sleepMinutes: Int = 480,
    val fallAsleepMinutes: Int = 15,
    /** Vérification du soir : prévenir d'un rendez-vous trop tôt ou d'un jour sans réveil. */
    val eveningCheck: Boolean = true,
    val eveningMinute: Int = 20 * 60,
    /** Temps voulu entre le réveil et le premier rendez-vous. */
    val prepMinutes: Int = 60,
    /** Couleur d'accent #RRGGBB ; vide = turquoise officiel. */
    val accentHex: String = "",
    val ringTheme: RingTheme = RingTheme.NIGHT,
    /** Notification du prochain réveil, affichée seulement s'il sonne dans moins de 24 h. */
    val showNextAlarm24h: Boolean = true,
    /** Durées (secondes) des boutons « démarrage rapide » des minuteurs. */
    val quickTimers: List<Int> = listOf(60, 180, 300, 600, 900, 1800, 3600),
    /** Durées (secondes) proposées en appui long sur l'icône ; null = choix automatique parmi [quickTimers]. */
    val iconTimers: List<Int>? = null,
    val timerSound: SoundChoice = SoundChoice(),
    val swSound: SoundChoice = SoundChoice(SoundSource.BUNDLED, null, "Carillon intégré"),
    /** Signal sonore du chronomètre : 0 = aucun. */
    val swSignalSeconds: Int = 0,
    val swSignalRepeat: Boolean = false,
    /** Couleurs d'accent personnalisées enregistrées (#RRGGBB). */
    val savedColors: List<String> = emptyList(),
    /** Couleur de fond de l'application (#RRGGBB) ; vide = automatique selon le thème. */
    val bgHex: String = "",
    /** Couleur du fond de l'écran de réveil quand le fond « Perso » est choisi. */
    val ringColorHex: String = "",
    val ambiance: Ambiance = Ambiance.EPUREE,
    /** « Ma journée » sur l'accueil (affichage seulement, sans effet sur les réveils). */
    val showDayOnHome: Boolean = true,
    /** Événements du jour sur l'écran de sonnerie, donc visibles téléphone verrouillé (affichage seulement). */
    val showDayOnRing: Boolean = true,
    /** Agendas affichés dans « Ma journée » ; null = ceux visibles dans l'agenda du téléphone. Distinct de [calendarModes]. */
    val dayCalendars: Set<Long>? = null,
)

/** Jour marqué à la main dans le calendrier : congé (ne pas sonner) ou jour forcé (sonner quand même). */
@Serializable
data class DayMark(val date: String, val kind: ExceptionKind)

@Serializable
data class TimerItem(
    val id: Int,
    val label: String = "",
    val durationMs: Long,
    val running: Boolean = false,
    /** Fin prévue (epoch ms) si le minuteur tourne. */
    val endsAt: Long = 0,
    /** Temps restant si le minuteur est en pause (0 = jamais démarré). */
    val pausedMs: Long = 0,
)

@Serializable
data class Stopwatch(val accumMs: Long = 0, val startedAt: Long = 0, val laps: List<Long> = emptyList())

/** Groupe d'alarmes : l'appliquer active ces alarmes et désactive les autres. */
@Serializable
data class Profile(val id: Int, val name: String, val alarmIds: List<Int> = emptyList())

@Serializable
data class LogEntry(val at: Long, val text: String)

/** Un réveil arrêté : jour, heure réelle d'arrêt (epoch ms) et nombre de relances avant l'arrêt. */
@Serializable
data class RingStat(val day: String, val alarmId: Int, val stoppedAt: Long, val snoozes: Int)

@Serializable
data class CalendarSkip(val date: String, val title: String)

@Serializable
data class AppData(
    val version: Int = CURRENT_VERSION,
    val alarms: List<Alarm> = emptyList(),
    val exceptions: List<CalendarException> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val snoozes: List<Snooze> = emptyList(),
    /** Anti-doublon : dernière occurrence déclenchée (epoch ms) par alarme. */
    val lastFired: Map<Int, Long> = emptyMap(),
    /** Cache des jours sans réveil lus dans l'agenda (relu à l'ouverture et avant chaque sonnerie). */
    val calendarSkips: List<CalendarSkip> = emptyList(),
    val calendarSyncedAt: Long = 0,
    /** Journal des événements (60 derniers) pour comprendre pourquoi une alarme a sonné ou non. */
    val log: List<LogEntry> = emptyList(),
    val marks: List<DayMark> = emptyList(),
    val timers: List<TimerItem> = emptyList(),
    val stopwatch: Stopwatch = Stopwatch(),
    val profiles: List<Profile> = emptyList(),
    /** Statistiques de réveil (60 derniers arrêts). */
    val ringStats: List<RingStat> = emptyList(),
    /** Dernière raison d'un jour sans réveil annoncée le soir (non répétée tant qu'elle dure). */
    val silentTold: String = "",
    /** Heure (epoch ms) du test « sonner dans … » en attente, pour l'afficher en notification ; 0 ou passée = aucun. */
    val testAt: Long = 0,
) {
    companion object { const val CURRENT_VERSION = 1 }
}
