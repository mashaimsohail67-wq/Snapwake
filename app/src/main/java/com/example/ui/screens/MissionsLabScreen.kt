package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.camera.CameraCaptureMode
import com.example.camera.LiveCameraProofView
import com.example.data.AppSettings
import com.example.data.MissionType
import com.example.missions.CaptchaMissionChallenge
import com.example.missions.MathMissionChallenge
import com.example.missions.MemoryGridMissionChallenge
import com.example.ui.theme.EmberPrimary
import com.example.ui.theme.IndigoMission
import com.example.ui.theme.SignalTeal
import com.example.ui.theme.SlateCard
import com.example.ui.theme.VoidBackground

@Composable
fun MissionsLabScreen(
    settings: AppSettings,
    onPracticeOverlayChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeMission by remember { mutableStateOf<MissionType?>(null) }
    var lastCompletedBanner by remember { mutableStateOf<String?>(null) }

    val openMission: (MissionType) -> Unit = { m ->
        lastCompletedBanner = null
        activeMission = m
        onPracticeOverlayChanged(true)
    }

    val closeMission: (String?) -> Unit = { completedMsg ->
        activeMission = null
        lastCompletedBanner = completedMsg
        onPracticeOverlayChanged(false)
    }

    if (activeMission != null) {
        BackHandler { closeMission(null) }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(VoidBackground)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
            ) {
                IconButton(
                    onClick = { closeMission(null) },
                    modifier = Modifier.testTag("practice_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text(
                        text = "Practice: ${activeMission!!.title}",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "No alarm ringing — safe test run",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalTeal,
                    )
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                when (activeMission) {
                    MissionType.MATH -> MathMissionChallenge(
                        onComplete = { closeMission("Math Challenge passed! All 3 solved.") },
                    )
                    MissionType.CAPTCHA -> CaptchaMissionChallenge(
                        onComplete = { closeMission("Distorted Captcha matched exactly!") },
                    )
                    MissionType.MEMORY -> MemoryGridMissionChallenge(
                        onComplete = { closeMission("3×3 Memory sequence cleared!") },
                    )
                    MissionType.PHOTO_PROOF -> LiveCameraProofView(
                        mode = CameraCaptureMode.LIVE_VERIFY,
                        targetLabel = "Live Test Capture",
                        allowManualFallback = settings.allowManualFallback,
                        onVerified = { res ->
                            closeMission(res.reason)
                        },
                        onCancel = { closeMission(null) },
                    )
                    null -> Unit
                }
            }
        }
        return
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_mission_photo)
    } else null

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Column {
                Text(
                    text = "Mission Lab",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Test every wake-up lock before trusting it at 6 AM.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Featured Live Photo Proof Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, SignalTeal.copy(alpha = 0.55f)),
                color = SlateCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { openMission(MissionType.PHOTO_PROOF) }
                    .testTag("lab_card_photo"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                ) {
                    AsyncImage(
                        model = R.drawable.img_mission_photo,
                        contentDescription = "Live Photo Proof Mode preview",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        VoidBackground.copy(alpha = 0.25f),
                                        VoidBackground.copy(alpha = 0.90f),
                                    ),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = SignalTeal,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "CORE ANTI-CHEAT • LIVE CAMERA ONLY",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalTeal,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Live Photo Proof",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                        )
                        Text(
                            text = "Opens CameraX directly with live timestamp & covered-lens detection. Zero gallery access.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        lastCompletedBanner?.let { msg ->
            item {
                Surface(
                    color = SignalTeal.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, SignalTeal),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SignalTeal)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        item {
            PracticeMissionRow(
                icon = Icons.Filled.Calculate,
                accentColor = EmberPrimary,
                title = "3 Math Problems",
                subtitle = "Two-digit addition, multiplication & subtraction with custom groggy-proof keypad.",
                tag = "lab_card_math",
                onClick = { openMission(MissionType.MATH) },
            )
        }
        item {
            PracticeMissionRow(
                icon = Icons.Filled.Spellcheck,
                accentColor = IndigoMission,
                title = "Distorted Captcha",
                subtitle = "Case-sensitive 6-char distorted alphanumeric code drawn on Canvas.",
                tag = "lab_card_captcha",
                onClick = { openMission(MissionType.CAPTCHA) },
            )
        }
        item {
            PracticeMissionRow(
                icon = Icons.Filled.GridView,
                accentColor = Color(0xFFF59E0B),
                title = "3×3 Memory Pattern",
                subtitle = "Memorize and reproduce a glowing 5-step sequence across a 3×3 grid.",
                tag = "lab_card_memory",
                onClick = { openMission(MissionType.MEMORY) },
            )
        }
    }
}

@Composable
private fun PracticeMissionRow(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag(tag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
            ) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = "Launch practice",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
