package fr.reveil.app.ui

import androidx.compose.ui.graphics.luminance
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.reveil.app.alarm.AlarmScheduler
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.domain.TimerActions
import fr.reveil.app.model.Ambiance
import fr.reveil.app.model.AppData
import fr.reveil.app.ui.theme.skyColors
import fr.reveil.app.ui.theme.LocalReduceMotion
import fr.reveil.app.ui.theme.ReveilTheme
import fr.reveil.app.ui.theme.isDark
import fr.reveil.app.ui.theme.reduceMotion
import java.time.LocalDate
import java.time.ZonedDateTime

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    /** Alarme à ouvrir, demandée par « Modifier » dans la notification du prochain réveil. */
    private var openAlarm by mutableStateOf<Int?>(null)
    /** Onglet à ouvrir (« timers » ou « stopwatch »), demandé par la notification correspondante. */
    private var openTab by mutableStateOf<String?>(null)

    private fun readIntent(i: Intent?) {
        if (i == null || i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        if (i.hasExtra(EXTRA_EDIT)) openAlarm = i.getIntExtra(EXTRA_EDIT, 0)
        i.getStringExtra(EXTRA_TAB)?.takeIf { it == "timers" || it == "stopwatch" }?.let { openTab = it }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) readIntent(intent)
        AlarmScheduler.rescheduleAll(this) // auto-réparation à chaque ouverture
        vm.refreshCalendar()
        if (fr.reveil.app.data.AutoBackup.isStale(this)) fr.reveil.app.data.AutoBackup.request(this)
        setContent {
            val data by vm.data.collectAsStateWithLifecycle()
            val dark = if (data.settings.ambiance == Ambiance.AUBE) true else if (data.settings.bgHex.isNotBlank()) fr.reveil.app.ui.theme.parseAccent(data.settings.bgHex).luminance() < 0.5f else isDark(data.settings.theme)
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(style, style)
                onDispose { }
            }
            val iconTimers = TimerActions.shortcuts(data.settings.quickTimers, data.settings.iconTimers)
            LaunchedEffect(iconTimers) { TimerShortcuts.publish(this@MainActivity, iconTimers) }
            val reduce = remember { reduceMotion() }
            ReveilTheme(data.settings.theme, accentHex = data.settings.accentHex, bgHex = data.settings.bgHex, ambiance = data.settings.ambiance) {
                CompositionLocalProvider(LocalReduceMotion provides reduce) { App(vm, data, openAlarm, openTab) { openAlarm = null; openTab = null } }
            }
        }
    }

    companion object { const val EXTRA_EDIT = "editAlarm"; const val EXTRA_TAB = "openTab" }
}

private val TABS = setOf("list", "timers", "stopwatch", "calendar")

@Composable
private fun App(vm: MainViewModel, data: AppData, openAlarm: Int?, openTab: String?, onOpened: () -> Unit) {
    // Pile d'écrans : « Retour » revient toujours à l'écran d'où l'on vient ; un onglet revient au réveil.
    var stack by rememberSaveable { mutableStateOf(listOf("list")) }
    val route = stack.last()
    fun open(r: String) { stack = stack + r }
    fun back() { if (stack.size > 1) stack = stack.dropLast(1) }
    fun tab(r: String) { stack = if (r == "list") listOf("list") else listOf("list", r) }
    // Une modification déjà en cours n'est jamais abandonnée sans confirmation.
    val editing = route.startsWith("edit:") || route.startsWith("bulk:")
    LaunchedEffect(openTab) {
        if (openTab != null) {
            if (!editing) tab(openTab)
            onOpened()
        }
    }
    LaunchedEffect(openAlarm) {
        if (openAlarm != null) {
            if (!editing && data.alarms.any { it.id == openAlarm }) open("edit:$openAlarm")
            onOpened()
        }
    }
    BackHandler(enabled = stack.size > 1) { back() }
    val reduce = LocalReduceMotion.current
    val sky = if (data.settings.ambiance != Ambiance.AUBE) null else {
        val next = remember(data, route) { NextOccurrence.nextOverall(data, ZonedDateTime.now()) }
        remember(next) { skyColors(next?.at?.let { it.hour * 60 + it.minute }) }
    }
    val bottom: @Composable () -> Unit = { ClockBottomBar(stack.last { it in TABS }) { tab(it) } }
    CompositionLocalProvider(LocalSky provides sky) {
        AnimatedContent(
            targetState = route,
            transitionSpec = {
                if (reduce) EnterTransition.None togetherWith ExitTransition.None
                else fadeIn(tween(180)) togetherWith fadeOut(tween(120))
            },
            label = "navigation",
        ) { r ->
            when {
                r.startsWith("edit:") -> {
                    val idStr = r.removePrefix("edit:")
                    val initial = remember(r) {
                        idStr.toIntOrNull()?.let { id -> vm.data.value.alarms.firstOrNull { it.id == id } } ?: vm.newAlarm()
                    }
                    androidx.compose.runtime.key(r) { EditAlarmScreen(
                        initial = initial, data = data, isNew = idStr == "new",
                        onSave = { vm.save(it); back() },
                        onDelete = { vm.delete(it); back() },
                        onBack = { back() },
                        onPreview = vm::preview,
                        onDuplicate = { stack = stack.dropLast(1) + "edit:${vm.duplicate(it)}" },
                        onMakeTemplate = { vm.setAlarmTemplate(it) },
                        onTest = { vm.testAlarmIn1Min(it) },
                    ) }
                }
                r.startsWith("bulk:") -> {
                    val ids = remember(r) { r.removePrefix("bulk:").split(",").mapNotNull { it.toIntOrNull() }.filter { id -> data.alarms.any { it.id == id } }.toSet() }
                    if (ids.isEmpty()) LaunchedEffect(Unit) { back() }
                    else BulkEditScreen(ids, data, onApply = { base, edited -> vm.bulkEdit(ids, base, edited); back() }, onBack = { back() })
                }
                r == "calendar" -> CalendarScreen(
                    data, vm, onSettings = { open(SettingsPage.HUB) }, onDay = { open("day:$it") }, onNoRing = { open("noring") }, bottomBar = bottom,
                )
                r == "day" || r.startsWith("day:") -> DayScreen(
                    data, vm, initial = remember(r) { runCatching { LocalDate.parse(r.removePrefix("day:")) }.getOrElse { LocalDate.now() } },
                    onBack = { back() }, onNoRing = { open("noring") },
                )
                r == "noring" -> NoRingScreen(data, vm, onBack = { back() })
                r == SettingsPage.HUB -> SettingsScreen(data, onBack = { back() }, onOpen = { open(it) })
                r.startsWith("settings/") -> SettingsSubScreen(r, data, vm, onBack = { back() }, onDiagnostic = { open("diagnostic") })
                r == "diagnostic" -> DiagnosticScreen(data, vm, onBack = { back() })
                r == "timers" -> TimerScreen(data, vm, onSettings = { open(SettingsPage.HUB) }, bottom)
                r == "stopwatch" -> StopwatchScreen(data, vm, onSettings = { open(SettingsPage.HUB) }, bottom)
                else -> AlarmListScreen(
                    data = data,
                    onOpen = { open("edit:$it") },
                    onAdd = { open("edit:new") },
                    onSettings = { open(SettingsPage.HUB) },
                    onDay = { open("day") },
                    onToggle = vm::setEnabled,
                    onSkipNext = vm::skipNext,
                    onBulk = vm::bulk,
                    onBulkEdit = { open("bulk:" + it.joinToString(",")) },
                    onReliability = { open(SettingsPage.RELIABILITY) },
                    vm = vm,
                    bottomBar = bottom,
                )
            }
        }
    }
}
