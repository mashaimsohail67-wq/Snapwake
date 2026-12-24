package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

private val Context.dataStore by preferencesDataStore(name = "snapwake_prefs")

data class AppSettings(
    val allowManualFallback: Boolean = false,
    val use24HourFormat: Boolean = false,
    val alarmVolumePercent: Float = 1.0f,
    val defaultPhotoThreshold: Float = 0.58f,
    val duckVolumeDuringCamera: Boolean = true,
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val ALLOW_MANUAL_FALLBACK = booleanPreferencesKey("allow_manual_fallback")
        val USE_24H = booleanPreferencesKey("use_24h")
        val ALARM_VOLUME = floatPreferencesKey("alarm_volume")
        val PHOTO_THRESHOLD = floatPreferencesKey("photo_threshold")
        val DUCK_VOLUME_CAMERA = booleanPreferencesKey("duck_volume_camera")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            allowManualFallback = prefs[Keys.ALLOW_MANUAL_FALLBACK] ?: false,
            use24HourFormat = prefs[Keys.USE_24H] ?: false,
            alarmVolumePercent = prefs[Keys.ALARM_VOLUME] ?: 1.0f,
            defaultPhotoThreshold = prefs[Keys.PHOTO_THRESHOLD] ?: 0.58f,
            duckVolumeDuringCamera = prefs[Keys.DUCK_VOLUME_CAMERA] ?: true,
        )
    }

    suspend fun setAllowManualFallback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ALLOW_MANUAL_FALLBACK] = enabled }
    }

    suspend fun setUse24HourFormat(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_24H] = enabled }
    }

    suspend fun setAlarmVolumePercent(volume: Float) {
        context.dataStore.edit { it[Keys.ALARM_VOLUME] = volume.coerceIn(0.3f, 1.0f) }
    }

    suspend fun setDefaultPhotoThreshold(threshold: Float) {
        context.dataStore.edit { it[Keys.PHOTO_THRESHOLD] = threshold.coerceIn(0.35f, 0.85f) }
    }

    suspend fun setDuckVolumeDuringCamera(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DUCK_VOLUME_CAMERA] = enabled }
    }
}

class AlarmRepository(
    private val alarmDao: AlarmDao,
    private val appContext: Context,
) {
    val allAlarms: Flow<List<AlarmEntity>> = alarmDao.getAllAlarms()

    suspend fun getEnabledAlarms(): List<AlarmEntity> = alarmDao.getEnabledAlarms()

    suspend fun getById(id: Long): AlarmEntity? = alarmDao.getAlarmById(id)

    suspend fun upsert(alarm: AlarmEntity): Long {
        return if (alarm.id == 0L) {
            alarmDao.insertAlarm(alarm)
        } else {
            alarmDao.updateAlarm(alarm)
            alarm.id
        }
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) = alarmDao.setAlarmEnabled(id, enabled)

    suspend fun delete(alarm: AlarmEntity) {
        // Remove private reference photo file if present
        alarm.referencePhotoPath?.let { path ->
            runCatching {
                val file = File(path)
                if (file.exists() && file.canonicalPath.startsWith(appContext.filesDir.canonicalPath)) {
                    file.delete()
                }
            }
        }
        alarmDao.deleteAlarm(alarm)
    }

    suspend fun seedStarterAlarmsIfEmpty() {
        if (alarmDao.count() > 0) return
        alarmDao.insertAlarm(
            AlarmEntity(
                hour = 6,
                minute = 30,
                label = "Early Morning Grind",
                isEnabled = true,
                repeatDaysMask = RepeatDays.WEEKDAYS,
                soundId = AlarmSound.SIREN.id,
                vibrate = true,
                missionMathEnabled = true,
                missionCaptchaEnabled = true,
                missionMemoryEnabled = false,
                missionPhotoEnabled = false,
                photoTargetLabel = "Bathroom Sink",
            ),
        )
        alarmDao.insertAlarm(
            AlarmEntity(
                hour = 7,
                minute = 15,
                label = "Out of Bed Proof",
                isEnabled = false,
                repeatDaysMask = RepeatDays.EVERY_DAY,
                soundId = AlarmSound.RADAR.id,
                vibrate = true,
                missionMathEnabled = false,
                missionCaptchaEnabled = false,
                missionMemoryEnabled = true,
                missionPhotoEnabled = true,
                photoTargetLabel = "Kitchen Coffee Maker",
            ),
        )
    }
}
