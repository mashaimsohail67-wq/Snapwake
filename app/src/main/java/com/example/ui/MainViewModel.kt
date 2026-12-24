package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SnapWakeApplication
import com.example.alarm.AlarmScheduler
import com.example.alarm.AlarmService
import com.example.data.AlarmEntity
import com.example.data.AlarmSound
import com.example.data.AppSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SnapWakeApplication
    private val repository = app.repository
    private val settingsStore = app.settingsStore
    private val soundPlayer = app.soundPlayer

    val alarms: StateFlow<List<AlarmEntity>> = repository.allAlarms
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings(),
        )

    fun saveAlarm(alarm: AlarmEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val savedId = repository.upsert(alarm)
            val scheduledAlarm = alarm.copy(id = savedId)
            if (scheduledAlarm.isEnabled) {
                AlarmScheduler.schedule(app, scheduledAlarm)
            } else {
                AlarmScheduler.cancel(app, savedId)
            }
            onSaved()
        }
    }

    fun toggleAlarm(alarm: AlarmEntity, enabled: Boolean) {
        viewModelScope.launch {
            repository.setEnabled(alarm.id, enabled)
            val updated = alarm.copy(isEnabled = enabled)
            if (enabled) {
                AlarmScheduler.schedule(app, updated)
            } else {
                AlarmScheduler.cancel(app, alarm.id)
            }
        }
    }

    fun deleteAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            AlarmScheduler.cancel(app, alarm.id)
            repository.delete(alarm)
        }
    }

    fun testAlarmNow(alarm: AlarmEntity) {
        soundPlayer.stop()
        AlarmService.triggerTest(app, alarm.id)
    }

    fun previewSound(sound: AlarmSound) {
        soundPlayer.previewBriefly(sound)
    }

    fun stopSoundPreview() {
        soundPlayer.stop()
    }

    fun setAllowManualFallback(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAllowManualFallback(enabled) }
    }

    fun setUse24HourFormat(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setUse24HourFormat(enabled) }
    }

    fun setAlarmVolumePercent(volume: Float) {
        viewModelScope.launch { settingsStore.setAlarmVolumePercent(volume) }
    }

    fun setDefaultPhotoThreshold(threshold: Float) {
        viewModelScope.launch { settingsStore.setDefaultPhotoThreshold(threshold) }
    }

    fun setDuckVolumeDuringCamera(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setDuckVolumeDuringCamera(enabled) }
    }

    override fun onCleared() {
        soundPlayer.stop()
        super.onCleared()
    }
}
