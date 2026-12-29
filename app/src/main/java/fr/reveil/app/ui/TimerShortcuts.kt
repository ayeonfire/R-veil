package fr.reveil.app.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import fr.reveil.app.R
import fr.reveil.app.alarm.AlarmScheduler
import fr.reveil.app.domain.TimerActions
import fr.reveil.app.reveil

/** Appui long sur l'icône : lancer un minuteur sans ouvrir l'application. */
object TimerShortcuts {
    const val EXTRA_SECONDS = "seconds"

    fun publish(ctx: Context, quick: List<Int>) {
        runCatching {
            val sm = ctx.getSystemService(ShortcutManager::class.java)
            sm.dynamicShortcuts = TimerActions.shortcuts(quick).mapIndexed { i, sec ->
                ShortcutInfo.Builder(ctx, "timer-$sec")
                    .setShortLabel(fmtQuick(sec)).setLongLabel("Minuteur ${fmtQuick(sec)}")
                    .setIcon(Icon.createWithResource(ctx, R.mipmap.ic_launcher))
                    .setIntent(Intent(ctx, TimerShortcutActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra(EXTRA_SECONDS, sec))
                    .setRank(i)
                    .build()
            }
        }.onFailure { Log.w("TimerShortcuts", "Raccourcis non publiés", it) }
    }
}

/** Sans interface : lance le minuteur, le confirme, et se ferme. */
class TimerShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sec = intent.getIntExtra(TimerShortcuts.EXTRA_SECONDS, 0)
        if (sec > 0 && savedInstanceState == null) {
            reveil.store.update { TimerActions.quickStart(it, sec * 1000L, System.currentTimeMillis()) }
            AlarmScheduler.rescheduleAll(this)
            Toast.makeText(applicationContext, "Minuteur lancé : ${fmtQuick(sec)}", Toast.LENGTH_SHORT).show()
        }
        finish()
    }
}
