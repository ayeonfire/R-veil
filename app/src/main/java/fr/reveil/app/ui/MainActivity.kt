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
import fr.reveil.app.model.AppData
import fr.reveil.app.ui.theme.LocalReduceMotion
import fr.reveil.app.ui.theme.ReveilTheme
import fr.reveil.app.ui.theme.isDark
import fr.reveil.app.ui.theme.reduceMotion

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
            val dark = if (data.settings.bgHex.isNotBlank()) fr.reveil.app.ui.theme.parseAccent(data.settings.bgHex).luminance() < 0.5f else isDark(data.settings.theme)
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(style, style)
                onDispose { }
            }
            val reduce = remember { reduceMotion() }
            ReveilTheme(data.settings.theme, accentHex = data.settings.accentHex, bgHex = data.settings.bgHex) {
                CompositionLocalProvider(LocalReduceMotion provides reduce) { App(vm, data, openAlarm, openTab) { openAlarm = null; openTab = null } }
            }
        }
    }

    companion object { const val EXTRA_EDIT = "editAlarm"; const val EXTRA_TAB = "openTab" }
}

@Composable
private fun App(vm: MainViewModel, data: AppData, openAlarm: Int?, openTab: String?, onOpened: () -> Unit) {
    var route by rememberSaveable { mutableStateOf("list") }
    /** Onglet d'où les paramètres ont été ouverts : on y revient en les fermant. */
    var home by rememberSaveable { mutableStateOf("list") }
    val openSettings = { from: String -> home = from; route = "settings" }
    LaunchedEffect(openTab) {
        if (openTab != null) {
            if (!route.startsWith("edit:") && !route.startsWith("bulk:")) route = openTab
            onOpened()
        }
    }
    LaunchedEffect(openAlarm) {
        if (openAlarm != null) {
            // Une modification déjà en cours n'est jamais abandonnée sans confirmation.
            val editing = route.startsWith("edit:") || route.startsWith("bulk:")
            if (!editing && data.alarms.any { it.id == openAlarm }) route = "edit:$openAlarm"
            onOpened()
        }
    }
    BackHandler(enabled = route != "list") { route = if (route == "settings" || route == "diagnostic") home else "list" }
    val reduce = LocalReduceMotion.current
    val bottom: @Composable () -> Unit = { ClockBottomBar(route) { route = it } }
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
                    onSave = { vm.save(it); route = "list" },
                    onDelete = { vm.delete(it); route = "list" },
                    onBack = { route = "list" },
                    onPreview = vm::preview,
                    onDuplicate = { route = "edit:${vm.duplicate(it)}" },
                    onMakeTemplate = { vm.setAlarmTemplate(it) },
                    onTest = { vm.testAlarmIn1Min(it) },
                ) }
            }
            r.startsWith("bulk:") -> {
                val ids = remember(r) { r.removePrefix("bulk:").split(",").mapNotNull { it.toIntOrNull() }.filter { id -> data.alarms.any { it.id == id } }.toSet() }
                if (ids.isEmpty()) LaunchedEffect(Unit) { route = "list" }
                else BulkEditScreen(ids, data, onApply = { base, edited -> vm.bulkEdit(ids, base, edited); route = "list" }, onBack = { route = "list" })
            }
            r == "calendar" -> CalendarScreen(data, vm, onBack = { route = "list" })
            r == "settings" -> SettingsScreen(data, vm, onBack = { route = home }, onDiagnostic = { route = "diagnostic" })
            r == "diagnostic" -> DiagnosticScreen(data, vm, onBack = { route = home })
            r == "timers" -> TimerScreen(data, vm, onSettings = { openSettings("timers") }, bottom)
            r == "stopwatch" -> StopwatchScreen(data, vm, onSettings = { openSettings("stopwatch") }, bottom)
            else -> AlarmListScreen(
                data = data,
                onOpen = { route = "edit:$it" },
                onBulkEdit = { route = "bulk:" + it.joinToString(",") },
                onAdd = { route = "edit:new" },
                onCalendar = { route = "calendar" },
                onSettings = { openSettings("list") },
                onToggle = vm::setEnabled,
                onSkipNext = vm::skipNext,
                onBulk = vm::bulk,
                onDiagnostic = { home = "list"; route = "diagnostic" },
                vm = vm,
                bottomBar = bottom,
            )
        }
    }
}
