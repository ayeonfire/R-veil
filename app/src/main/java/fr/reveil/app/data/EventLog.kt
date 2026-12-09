package fr.reveil.app.data

import android.content.Context
import fr.reveil.app.model.LogEntry
import fr.reveil.app.reveil

object EventLog {
    private const val MAX = 60

    fun add(ctx: Context, text: String) {
        runCatching {
            ctx.reveil.store.update { d -> d.copy(log = (listOf(LogEntry(System.currentTimeMillis(), text)) + d.log).take(MAX)) }
        }
    }
}
