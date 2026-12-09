package fr.reveil.app

import android.app.Application
import android.content.Context
import fr.reveil.app.alarm.Notifications
import fr.reveil.app.data.AlarmStore

class ReveilApp : Application() {
    lateinit var store: AlarmStore
        private set

    override fun onCreate() {
        super.onCreate()
        store = AlarmStore(this)
        Notifications.createChannels(this)
    }
}

val Context.reveil: ReveilApp get() = applicationContext as ReveilApp
