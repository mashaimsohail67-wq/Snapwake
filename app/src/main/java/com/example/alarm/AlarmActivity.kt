package com.example.alarm

import android.app.KeyguardManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.SnapWakeApplication
import com.example.camera.CameraCaptureMode
import com.example.camera.ImageSignature
import com.example.camera.LiveCameraProofView
import com.example.data.AlarmEntity
import com.example.data.AlarmSound
import com.example.data.AppSettings
import com.example.data.MissionType
import com.example.missions.CaptchaMissionChallenge
import com.example.missions.MathMissionChallenge
import com.example.missions.MemoryGridMissionChallenge
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.AlertCrimsonSoft
import com.example.ui.theme.EmberPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.SignalTeal
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.VoidBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenFlags()
        enableEdgeToEdge()

        val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
        val isTest = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, false)
        val app = application as SnapWakeApplication

        setContent {
            MyApplicationTheme {
                var alarm by remember { mutableStateOf<AlarmEntity?>(null) }
                var settings by remember { mutableStateOf(AppSettings()) }
                var loaded by remember { mutableStateOf(false) }

                LaunchedEffect(alarmId) {
                    settings = app.settingsStore.settingsFlow.first()
                    alarm = if (alarmId > 0L) app.repository.getById(alarmId) else null
                    if (alarm == null) {
                        alarm = AlarmEntity(
                            id = 0L,
                            label = if (isTest) "Test Anti-Snooze Alarm" else "Morning Wake-Up",
                            soundId = AlarmSound.SIREN.id,
                            missionMathEnabled = true,
                            missionCaptchaEnabled = true,
                        )
                    }
                    loaded = true
                }

                if (loaded && alarm != null) {
                    ActiveAlarmScreen(
                        alarm = alarm!!,
                        settings = settings,
                        isTest = isTest,
                        onDuckAudio = { ducked ->
                            AlarmService.setDucked(this, ducked && settings.duckVolumeDuringCamera)
                        },
                        onFailAlert = {
                            AlarmService.notifyFail(this)
                        },
                        onAllMissionsCompleted = {
                            AlarmService.stop(this)
                        },
                        onExitAfterComplete = {
                            finish()
                        },
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(VoidBackground),
                    )
                }
            }
        }
    }

    private fun configureLockScreenFlags() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(KeyguardManager::class.java)
            km?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD,
            )
        }
    }
}

@Composable
private fun ActiveAlarmScreen(
    alarm: AlarmEntity,
    settings: AppSettings,
    isTest: Boolean,
    onDuckAudio: (Boolean) -> Unit,
    onFailAlert: () -> Unit,
    onAllMissionsCompleted: () -> Unit,
    onExitAfterComplete: () -> Unit,
) {
    val missions = remember(alarm) { alarm.activeMissions }
    var currentStep by remember { mutableIntStateOf(0) }
    var allCompleted by remember { mutableStateOf(false) }
    var backBlockedBanner by remember { mutableStateOf(false) }
    var nowText by remember { mutableStateOf("") }
    val currentMission = missions.getOrNull(currentStep)
    val isCameraActive = !allCompleted && currentMission == MissionType.PHOTO_PROOF

    // Block back button until ALL missions are completed!
    BackHandler(enabled = !allCompleted) {
        backBlockedBanner = true
        onFailAlert()
    }

    LaunchedEffect(backBlockedBanner) {
        if (backBlockedBanner) {
            delay(2400L)
            backBlockedBanner = false
        }
    }

    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)
        while (true) {
            nowText = fmt.format(Date())
            delay(500L)
        }
    }

    // Automatically duck audio slightly while user frames the live photo proof
    LaunchedEffect(isCameraActive) {
        onDuckAudio(isCameraActive)
    }

    val pulseTransition = rememberInfiniteTransition(label = "alarmPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseAlpha",
    )

    val advanceStep: () -> Unit = {
        if (currentStep + 1 >= missions.size) {
            allCompleted = true
            onAllMissionsCompleted()
        } else {
            currentStep++
        }
    }

    if (allCompleted) {
        AlarmDismissedSuccessScreen(
            alarmLabel = alarm.label,
            missionCount = missions.size,
            onDone = onExitAfterComplete,
        )
        return
    }

    val referenceSignature = remember(alarm.referenceSignatureJson) {
        alarm.referenceSignatureJson?.let { ImageSignature.decode(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Urgent Pulsing Alarm Top Banner
        Surface(
            color = AlertCrimsonSoft,
            border = BorderStroke(1.dp, AlertCrimson.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .alpha(pulseAlpha)
                            .background(AlertCrimson, CircleShape),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isTest) "TEST ALARM RINGING" else "ANTI-SNOOZE LOCKED",
                        style = MaterialTheme.typography.labelMedium,
                        color = AlertCrimson,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.weight(1f))
                    Icon(
                        imageVector = if (isCameraActive && settings.duckVolumeDuringCamera) {
                            Icons.Filled.VolumeDown
                        } else {
                            Icons.Filled.VolumeUp
                        },
                        contentDescription = null,
                        tint = if (isCameraActive && settings.duckVolumeDuringCamera) SignalTeal else AlertCrimson,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = nowText,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    text = alarm.label,
                    fontFamily = SpaceGroteskFontFamily,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )

                Spacer(Modifier.height(8.dp))

                val stepTitle = when (currentMission) {
                    MissionType.MATH -> "Solve 3 Math Problems"
                    MissionType.CAPTCHA -> "Solve Distorted Captcha"
                    MissionType.MEMORY -> "Complete 3×3 Memory Grid"
                    MissionType.PHOTO_PROOF -> "Take Live Photo of ${alarm.photoTargetLabel}"
                    null -> ""
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Step ${currentStep + 1} of ${missions.size}: $stepTitle",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmberPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (currentStep.toFloat()) / missions.size.toFloat() },
                    color = EmberPrimary,
                    trackColor = VoidBackground,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                )
            }
        }

        AnimatedVisibility(visible = backBlockedBanner) {
            Surface(
                color = AlertCrimson,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = VoidBackground,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Back button disabled! Finish the mission to silence alarm.",
                        style = MaterialTheme.typography.labelMedium,
                        color = VoidBackground,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Active Mission Body
        Box(modifier = Modifier.weight(1f)) {
            when (currentMission) {
                MissionType.MATH -> MathMissionChallenge(
                    onComplete = advanceStep,
                    onMistake = onFailAlert,
                )
                MissionType.CAPTCHA -> CaptchaMissionChallenge(
                    onComplete = advanceStep,
                    onMistake = onFailAlert,
                )
                MissionType.MEMORY -> MemoryGridMissionChallenge(
                    onComplete = advanceStep,
                    onMistake = onFailAlert,
                )
                MissionType.PHOTO_PROOF -> LiveCameraProofView(
                    mode = CameraCaptureMode.LIVE_VERIFY,
                    targetLabel = alarm.photoTargetLabel,
                    referencePhotoPath = alarm.referencePhotoPath,
                    referenceSignature = referenceSignature,
                    similarityThreshold = alarm.similarityThreshold,
                    allowManualFallback = settings.allowManualFallback,
                    onVerified = { advanceStep() },
                    onVerificationFailed = {
                        // Resume full alarm volume immediately on failed verification!
                        onFailAlert()
                    },
                )
                null -> Unit
            }
        }
    }
}

@Composable
private fun AlarmDismissedSuccessScreen(
    alarmLabel: String,
    missionCount: Int,
    onDone: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(28.dp),
    ) {
        Surface(
            color = SignalTeal.copy(alpha = 0.16f),
            shape = CircleShape,
            border = BorderStroke(2.dp, SignalTeal),
            modifier = Modifier.size(96.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Alarm dismissed",
                    tint = SignalTeal,
                    modifier = Modifier.size(54.dp),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = "YOU'RE AWAKE!",
            fontFamily = SpaceGroteskFontFamily,
            style = MaterialTheme.typography.headlineLarge,
            color = SignalTeal,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "\"$alarmLabel\" silenced after completing $missionCount wake-up ${if (missionCount == 1) "mission" else "missions"}. Have a sharp morning.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        Button(
            onClick = onDone,
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SignalTeal,
                contentColor = VoidBackground,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .testTag("alarm_done_button"),
        ) {
            Icon(imageVector = Icons.Filled.AlarmOn, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "START MY DAY",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
