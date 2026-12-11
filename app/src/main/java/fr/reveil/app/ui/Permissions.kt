package fr.reveil.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import fr.reveil.app.alarm.AlarmScheduler
import fr.reveil.app.alarm.Notifications

data class PermissionState(
    val notifications: Boolean,
    val exactAlarms: Boolean,
    val fullScreen: Boolean,
    val batteryUnrestricted: Boolean,
) {
    val allGood get() = notifications && exactAlarms && fullScreen && batteryUnrestricted
}

fun PermissionState.missingNames(): List<String> = buildList {
    if (!notifications) add("notifications")
    if (!exactAlarms) add("alarmes exactes")
    if (!fullScreen) add("affichage plein écran")
    if (!batteryUnrestricted) add("batterie sans restriction")
}

/** Écran système de la première autorisation manquante. */
fun PermissionState.fixIntent(ctx: Context): Intent? = when {
    !notifications -> SystemScreens.notifications(ctx)
    !exactAlarms -> SystemScreens.exactAlarms(ctx)
    !fullScreen -> SystemScreens.fullScreen(ctx)
    !batteryUnrestricted -> SystemScreens.battery(ctx)
    else -> null
}

fun Context.permissionState() = PermissionState(
    notifications = Notifications.canPost(this),
    exactAlarms = AlarmScheduler.canScheduleExact(this),
    fullScreen = Notifications.canFullScreen(this),
    batteryUnrestricted = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName),
)

object SystemScreens {
    private fun pkg(ctx: Context) = Uri.parse("package:${ctx.packageName}")

    fun appDetails(ctx: Context) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg(ctx))
    fun notifications(ctx: Context) =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)

    fun exactAlarms(ctx: Context): Intent =
        if (Build.VERSION.SDK_INT >= 31) Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg(ctx)) else appDetails(ctx)

    fun fullScreen(ctx: Context): Intent =
        if (Build.VERSION.SDK_INT >= 34) Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg(ctx)) else appDetails(ctx)

    @SuppressLint("BatteryLife")
    fun battery(ctx: Context) = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg(ctx))

    fun open(ctx: Context, intent: Intent) {
        try {
            ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            runCatching { ctx.startActivity(appDetails(ctx).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}
