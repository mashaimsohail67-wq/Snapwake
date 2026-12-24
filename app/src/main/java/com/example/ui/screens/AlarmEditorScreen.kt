package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.camera.CameraCaptureMode
import com.example.camera.LiveCameraProofView
import com.example.data.AlarmEntity
import com.example.data.AlarmSound
import com.example.data.PresetPhotoTargets
import com.example.data.RepeatDays
import com.example.ui.theme.EmberPrimary
import com.example.ui.theme.IndigoMission
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalTeal
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.VoidBackground
import java.io.File

@Composable
fun AlarmEditorScreen(
    initialAlarm: AlarmEntity?,
    defaultThreshold: Float,
    onSave: (AlarmEntity) -> Unit,
    onPreviewSound: (AlarmSound) -> Unit,
    onStopPreview: () -> Unit,
    onCancel: () -> Unit,
) {
    var hour by remember { mutableIntStateOf(initialAlarm?.hour ?: 7) }
    var minute by remember { mutableIntStateOf(initialAlarm?.minute ?: 0) }
    var label by remember { mutableStateOf(initialAlarm?.label ?: "Morning Wake-Up") }
    var repeatMask by remember { mutableIntStateOf(initialAlarm?.repeatDaysMask ?: RepeatDays.WEEKDAYS) }
    var soundId by remember { mutableStateOf(initialAlarm?.soundId ?: AlarmSound.SIREN.id) }
    var vibrate by remember { mutableStateOf(initialAlarm?.vibrate ?: true) }
    var mathEnabled by remember { mutableStateOf(initialAlarm?.missionMathEnabled ?: true) }
    var captchaEnabled by remember { mutableStateOf(initialAlarm?.missionCaptchaEnabled ?: false) }
    var memoryEnabled by remember { mutableStateOf(initialAlarm?.missionMemoryEnabled ?: false) }
    var photoEnabled by remember { mutableStateOf(initialAlarm?.missionPhotoEnabled ?: false) }
    var photoTarget by remember { mutableStateOf(initialAlarm?.photoTargetLabel ?: "Bathroom Sink") }
    var refPhotoPath by remember { mutableStateOf(initialAlarm?.referencePhotoPath) }
    var refSignatureJson by remember { mutableStateOf(initialAlarm?.referenceSignatureJson) }
    var similarityThreshold by remember { mutableFloatStateOf(initialAlarm?.similarityThreshold ?: defaultThreshold) }

    var showReferenceCamera by remember { mutableStateOf(false) }
    var previewingSoundId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { onStopPreview() }
    }

    BackHandler {
        if (showReferenceCamera) {
            showReferenceCamera = false
        } else {
            onStopPreview()
            onCancel()
        }
    }

    if (showReferenceCamera) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(VoidBackground)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            LiveCameraProofView(
                mode = CameraCaptureMode.REFERENCE_CAPTURE,
                targetLabel = photoTarget.ifBlank { "Target Object" },
                onReferenceCaptured = { result ->
                    refPhotoPath = result.filePath
                    refSignatureJson = result.signatureEncoded
                    photoEnabled = true
                    showReferenceCamera = false
                },
                onCancel = { showReferenceCamera = false },
            )
        }
        return
    }

    val ensureOneMission = mathEnabled || captchaEnabled || memoryEnabled || photoEnabled

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Editor Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
        ) {
            IconButton(
                onClick = {
                    onStopPreview()
                    onCancel()
                },
                modifier = Modifier.testTag("editor_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                )
            }
            Text(
                text = if (initialAlarm == null) "New Anti-Snooze Alarm" else "Edit Alarm",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    onStopPreview()
                    val finalAlarm = (initialAlarm ?: AlarmEntity()).copy(
                        hour = hour,
                        minute = minute,
                        label = label.trim().ifBlank { "Morning Alarm" },
                        isEnabled = true,
                        repeatDaysMask = repeatMask,
                        soundId = soundId,
                        vibrate = vibrate,
                        missionMathEnabled = if (ensureOneMission) mathEnabled else true,
                        missionCaptchaEnabled = captchaEnabled,
                        missionMemoryEnabled = memoryEnabled,
                        missionPhotoEnabled = photoEnabled,
                        photoTargetLabel = photoTarget.trim().ifBlank { "Bathroom Sink" },
                        referencePhotoPath = refPhotoPath,
                        referenceSignatureJson = refSignatureJson,
                        similarityThreshold = similarityThreshold,
                    )
                    onSave(finalAlarm)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmberPrimary,
                    contentColor = VoidBackground,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .padding(end = 8.dp)
                    .height(48.dp)
                    .testTag("editor_save_button"),
            ) {
                Icon(imageVector = Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save", fontWeight = FontWeight.Bold)
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            // Tactile Time Stepper Card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(18.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TimeUnitStepper(
                            value = "%02d".format(hour),
                            label = "HOUR",
                            onIncrement = { hour = (hour + 1) % 24 },
                            onDecrement = { hour = (hour + 23) % 24 },
                            tagPrefix = "hour",
                        )
                        Text(
                            text = ":",
                            fontFamily = SpaceGroteskFontFamily,
                            fontSize = 48.sp,
                            fontWeight = FontWeight.Bold,
                            color = EmberPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                        TimeUnitStepper(
                            value = "%02d".format(minute),
                            label = "MINUTE",
                            onIncrement = { minute = (minute + 1) % 60 },
                            onDecrement = { minute = (minute + 59) % 60 },
                            tagPrefix = "minute",
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        listOf(6 to 0, 6 to 30, 7 to 0, 7 to 30, 8 to 0).forEach { (h, m) ->
                            val selected = hour == h && minute == m
                            FilterChip(
                                selected = selected,
                                onClick = { hour = h; minute = m },
                                label = {
                                    Text(
                                        text = "%02d:%02d".format(h, m),
                                        fontFamily = JetBrainsMonoFontFamily,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmberPrimary.copy(alpha = 0.2f),
                                    selectedLabelColor = EmberPrimary,
                                ),
                            )
                        }
                    }
                }
            }

            // Label Input
            OutlinedTextField(
                value = label,
                onValueChange = { label = it.take(40) },
                label = { Text("Alarm label") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = EmberPrimary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = SlateCard,
                    unfocusedContainerColor = SlateCard,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_label_input"),
            )

            // Repeating Days
            SectionHeader(title = "REPEAT SCHEDULE", subtitle = RepeatDays.summary(repeatMask))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        RepeatDays.labels.forEachIndexed { idx, dayChar ->
                            val selected = RepeatDays.isDaySelected(repeatMask, idx)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) EmberPrimary else SlateCardElevated)
                                    .clickable {
                                        repeatMask = RepeatDays.toggleDay(repeatMask, idx)
                                    }
                                    .testTag("day_chip_$idx"),
                            ) {
                                Text(
                                    text = dayChar,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) VoidBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickPresetChip("Weekdays", repeatMask == RepeatDays.WEEKDAYS) {
                            repeatMask = RepeatDays.WEEKDAYS
                        }
                        QuickPresetChip("Weekends", repeatMask == RepeatDays.WEEKENDS) {
                            repeatMask = RepeatDays.WEEKENDS
                        }
                        QuickPresetChip("Every day", repeatMask == RepeatDays.EVERY_DAY) {
                            repeatMask = RepeatDays.EVERY_DAY
                        }
                        QuickPresetChip("Once", repeatMask == 0) {
                            repeatMask = 0
                        }
                    }
                }
            }

            // Wake-Up Mission Selection
            SectionHeader(
                title = "WAKE-UP MISSIONS",
                subtitle = if (!ensureOneMission) "At least 1 required (defaults to Math)" else "Stack multiple for max anti-snooze",
            )

            MissionToggleCard(
                icon = Icons.Filled.Calculate,
                accentColor = EmberPrimary,
                title = "3 Math Problems",
                description = "Sequential two-digit addition, multiplication & subtraction.",
                checked = mathEnabled,
                onCheckedChange = { mathEnabled = it },
                tag = "mission_toggle_math",
            )
            MissionToggleCard(
                icon = Icons.Filled.Spellcheck,
                accentColor = IndigoMission,
                title = "Distorted Captcha",
                description = "Case-sensitive 6-char distorted alphanumeric code challenge.",
                checked = captchaEnabled,
                onCheckedChange = { captchaEnabled = it },
                tag = "mission_toggle_captcha",
            )
            MissionToggleCard(
                icon = Icons.Filled.GridView,
                accentColor = Color(0xFFF59E0B),
                title = "3×3 Memory Pattern",
                description = "Memorize and tap a glowing 5-step grid sequence in order.",
                checked = memoryEnabled,
                onCheckedChange = { memoryEnabled = it },
                tag = "mission_toggle_memory",
            )
            MissionToggleCard(
                icon = Icons.Filled.PhotoCamera,
                accentColor = SignalTeal,
                title = "Live Photo Proof Mode",
                description = "Must leave bed & snap a live camera photo of a target object. No gallery uploads.",
                checked = photoEnabled,
                onCheckedChange = { photoEnabled = it },
                tag = "mission_toggle_photo",
            )

            // Live Photo Proof Setup Sub-Panel
            AnimatedVisibility(visible = photoEnabled) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = SlateCard,
                    border = BorderStroke(1.5.dp, SignalTeal.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = SignalTeal,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "LIVE CAMERA ONLY • GALLERY DISABLED",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalTeal,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            PresetPhotoTargets.forEach { preset ->
                                FilterChip(
                                    selected = photoTarget == preset,
                                    onClick = { photoTarget = preset },
                                    label = { Text(preset) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SignalTeal.copy(alpha = 0.2f),
                                        selectedLabelColor = SignalTeal,
                                    ),
                                )
                            }
                        }

                        OutlinedTextField(
                            value = photoTarget,
                            onValueChange = { photoTarget = it.take(36) },
                            label = { Text("Target object / location") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("photo_target_label_input"),
                        )

                        // Reference photo thumbnail or prompt
                        if (refPhotoPath != null && File(refPhotoPath!!).exists()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                AsyncImage(
                                    model = File(refPhotoPath!!),
                                    contentDescription = "Captured reference photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = SignalTeal,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = "Reference photo locked",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = SignalTeal,
                                        )
                                    }
                                    Text(
                                        text = "On-device HSV color + structure fingerprint saved.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { showReferenceCamera = true },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.5.dp, SignalTeal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("capture_reference_photo_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhotoCamera,
                                contentDescription = null,
                                tint = SignalTeal,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (refPhotoPath == null) "Take Live Reference Photo" else "Retake Reference Photo",
                                color = SignalTeal,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        // Similarity Threshold Slider
                        Column {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Match strictness",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${(similarityThreshold * 100).toInt()}%",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = SignalTeal,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Slider(
                                value = similarityThreshold,
                                onValueChange = { similarityThreshold = it },
                                valueRange = 0.40f..0.80f,
                                colors = SliderDefaults.colors(
                                    thumbColor = SignalTeal,
                                    activeTrackColor = SignalTeal,
                                ),
                            )
                        }
                    }
                }
            }

            // Alarm Sound & Vibration
            SectionHeader(title = "ALARM SOUND & HAPTICS", subtitle = "Synthesized high-volume audio")
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    AlarmSound.entries.forEach { sound ->
                        val selected = soundId == sound.id
                        val isPlaying = previewingSoundId == sound.id
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) EmberPrimary.copy(alpha = 0.14f) else Color.Transparent)
                                .clickable { soundId = sound.id }
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                .testTag("sound_option_${sound.id}"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) EmberPrimary else SlateCardElevated),
                            ) {
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(VoidBackground),
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sound.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (selected) EmberPrimary else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = sound.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (isPlaying) {
                                        onStopPreview()
                                        previewingSoundId = null
                                    } else {
                                        previewingSoundId = sound.id
                                        onPreviewSound(sound)
                                    }
                                },
                                modifier = Modifier.testTag("sound_preview_${sound.id}"),
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    contentDescription = "Preview ${sound.title}",
                                    tint = EmberPrimary,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Vibration,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Continuous Vibration",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = vibrate,
                            onCheckedChange = { vibrate = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VoidBackground,
                                checkedTrackColor = EmberPrimary,
                            ),
                            modifier = Modifier.testTag("editor_vibrate_switch"),
                        )
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun TimeUnitStepper(
    value: String,
    label: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    tagPrefix: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onIncrement,
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(SlateCardElevated)
                .testTag("${tagPrefix}_plus"),
        ) {
            Icon(imageVector = Icons.Filled.Add, contentDescription = "Increase $label", tint = EmberPrimary)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = value,
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 54.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        IconButton(
            onClick = onDecrement,
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(SlateCardElevated)
                .testTag("${tagPrefix}_minus"),
        ) {
            Icon(imageVector = Icons.Filled.Remove, contentDescription = "Decrease $label", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = EmberPrimary,
        )
    }
}

@Composable
private fun QuickPresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) EmberPrimary.copy(alpha = 0.2f) else SlateCardElevated,
        border = BorderStroke(1.dp, if (selected) EmberPrimary else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) EmberPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun MissionToggleCard(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, if (checked) accentColor.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .testTag(tag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = 0.16f)),
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = CheckboxDefaults.colors(
                    checkedColor = accentColor,
                    checkmarkColor = VoidBackground,
                ),
            )
        }
    }
}
