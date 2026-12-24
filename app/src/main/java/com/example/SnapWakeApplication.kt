package com.example

import android.app.Application
import com.example.alarm.AlarmSoundPlayer
import com.example.data.AlarmDatabase
import com.example.data.AlarmRepository
import com.example.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SnapWakeApplication : Application() {

    lateinit var database: AlarmDatabase
        private set

    lateinit var repository: AlarmRepository
        private set

    lateinit var settingsStore: SettingsStore
        private set

    lateinit var soundPlayer: AlarmSoundPlayer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        database = AlarmDatabase.getInstance(this)
        repository = AlarmRepository(database.alarmDao(), this)
        settingsStore = SettingsStore(this)
        soundPlayer = AlarmSoundPlayer(this)

        appScope.launch {
            repository.seedStarterAlarmsIfEmpty()
        }
    }
}
