package com.example.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.SnapWakeApplication
import com.example.data.AlarmEntity
import com.example.data.AlarmSound
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AlarmService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var soundPlayer: AlarmSoundPlayer

    override fun onCreate() {
        super.onCreate()
        soundPlayer = (application as SnapWakeApplication).soundPlayer
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopAlarmAndSelf()
                return START_NOT_STICKY
            }
            ACTION_DUCK -> {
                val ducked = intent.getBooleanExtra(EXTRA_DUCKED, false)
                soundPlayer.setDucked(ducked)
                return START_STICKY
            }
            ACTION_ALERT_FAIL -> {
                soundPlayer.setDucked(false)
                soundPlayer.playAlertBurst()
                return START_STICKY
            }
        }

        val alarmId = intent?.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L) ?: -1L
        val isTest = intent?.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, false) ?: false

        acquireWakeLock()
        val notification = buildNotification(alarmId, "SnapWake Alarm", "Complete wake-up mission to stop", isTest)
        startForeground(NOTIFICATION_ID, notification)

        serviceScope.launch {
            val app = application as SnapWakeApplication
            val alarm = if (alarmId > 0L) app.repository.getById(alarmId) else null
            val settings = app.settingsStore.settingsFlow.first()

            val effectiveAlarm = alarm ?: AlarmEntity(
                id = 0L,
                label = if (isTest) "Test Anti-Snooze Alarm" else "Morning Alarm",
                soundId = AlarmSound.SIREN.id,
                vibrate = true,
                missionMathEnabled = true,
                missionCaptchaEnabled = true,
            )

            // Reschedule repeating alarms, or disable one-time alarms after firing
            if (alarm != null && !isTest) {
                if (alarm.repeatDaysMask == 0) {
                    app.repository.setEnabled(alarm.id, false)
                } else {
                    AlarmScheduler.schedule(this@AlarmService, alarm)
                }
            }

            val updatedNotif = buildNotification(
                effectiveAlarm.id,
                effectiveAlarm.label,
                "Mission locked • ${effectiveAlarm.activeMissions.joinToString(" → ") { it.shortLabel }}",
                isTest,
            )
            getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, updatedNotif)

            soundPlayer.start(
                sound = AlarmSound.fromId(effectiveAlarm.soundId),
                vibrate = effectiveAlarm.vibrate,
                volumePercent = settings.alarmVolumePercent,
            )

            // Launch full-screen AlarmActivity
            val fullIntent = Intent(this@AlarmService, AlarmActivity::class.java).apply {
                this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, effectiveAlarm.id)
                putExtra(AlarmScheduler.EXTRA_IS_TEST, isTest)
            }
            runCatching { startActivity(fullIntent) }
        }

        return START_STICKY
    }

    private fun stopAlarmAndSelf() {
        soundPlayer.stop()
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "snapwake:alarm_ringing_wakelock",
        )?.apply {
            acquire(15 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) runCatching { it.release() }
        }
        wakeLock = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.alarm_channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = getString(R.string.alarm_channel_desc)
                setBypassDnd(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(null, null) // Sound managed directly by AlarmSoundPlayer
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(
        alarmId: Long,
        title: String,
        body: String,
        isTest: Boolean,
    ): Notification {
        val fullScreenIntent = Intent(this, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmScheduler.EXTRA_IS_TEST, isTest)
        }
        val pendingFull = PendingIntent.getActivity(
            this,
            9001,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(pendingFull, true)
            .setContentIntent(pendingFull)
            .build()
    }

    override fun onDestroy() {
        soundPlayer.stop()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "snapwake_alarm_channel"
        const val NOTIFICATION_ID = 4201
        const val ACTION_START = "com.example.alarm.START"
        const val ACTION_STOP = "com.example.alarm.STOP"
        const val ACTION_DUCK = "com.example.alarm.DUCK"
        const val ACTION_ALERT_FAIL = "com.example.alarm.ALERT_FAIL"
        const val EXTRA_DUCKED = "extra_ducked"

        fun triggerTest(context: Context, alarmId: Long) {
            val intent = Intent(context, AlarmService::class.java).apply {
                action = ACTION_START
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                putExtra(AlarmScheduler.EXTRA_IS_TEST, true)
            }
            androidx.core.content.ContextCompat.startForegroundService(context, intent)
        }

        fun setDucked(context: Context, ducked: Boolean) {
            val intent = Intent(context, AlarmService::class.java).apply {
                action = ACTION_DUCK
                putExtra(EXTRA_DUCKED, ducked)
            }
            runCatching { context.startService(intent) }
        }

        fun notifyFail(context: Context) {
            val intent = Intent(context, AlarmService::class.java).apply {
                action = ACTION_ALERT_FAIL
            }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, AlarmService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}
