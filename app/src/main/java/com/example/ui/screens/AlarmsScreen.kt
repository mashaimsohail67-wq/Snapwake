package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.alarm.AlarmScheduler
import com.example.data.AlarmEntity
import com.example.data.AlarmSound
import com.example.data.AppSettings
import com.example.data.MissionType
import com.example.data.RepeatDays
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.EmberPrimary
import com.example.ui.theme.EmberPrimarySoft
import com.example.ui.theme.IndigoMission
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalTeal
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.VoidBackground
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AlarmsScreen(
    alarms: List<AlarmEntity>,
    settings: AppSettings,
    onToggleAlarm: (AlarmEntity, Boolean) -> Unit,
    onEditAlarm: (AlarmEntity) -> Unit,
    onDeleteAlarm: (AlarmEntity) -> Unit,
    onTestAlarm: (AlarmEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var alarmToDelete by remember { mutableStateOf<AlarmEntity?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val nextAlarmPair = remember(alarms, nowMillis / 15_000L) {
        alarms
            .filter { it.isEnabled }
            .map { it to AlarmScheduler.computeNextTriggerMillis(it, nowMillis) }
            .minByOrNull { it.second }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            LiveClockHeroBanner(
                nowMillis = nowMillis,
                use24Hour = settings.use24HourFormat,
                nextAlarm = nextAlarmPair,
                activeCount = alarms.count { it.isEnabled },
            )
        }

        if (alarms.isEmpty()) {
            item {
                EmptyAlarmsCard()
            }
        } else {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, start = 4.dp, end = 4.dp),
                ) {
                    Text(
                        text = "ARMED ALARMS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = SignalTeal,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "ANTI-SNOOZE ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalTeal,
                    )
                }
            }

            items(items = alarms, key = { it.id }) { alarm ->
                AlarmCard(
                    alarm = alarm,
                    use24Hour = settings.use24HourFormat,
                    nowMillis = nowMillis,
                    onToggle = { enabled -> onToggleAlarm(alarm, enabled) },
                    onEdit = { onEditAlarm(alarm) },
                    onRequestDelete = { alarmToDelete = alarm },
                    onTest = { onTestAlarm(alarm) },
                )
            }
        }
    }

    alarmToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { alarmToDelete = null },
            containerColor = SlateCardElevated,
            title = {
                Text("Delete alarm?", style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Text(
                    "Remove \"${target.label}\" (${target.formattedTime24()}) and its saved reference photo?",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAlarm(target)
                        alarmToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson),
                    modifier = Modifier.testTag("confirm_delete_alarm_button"),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { alarmToDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun LiveClockHeroBanner(
    nowMillis: Long,
    use24Hour: Boolean,
    nextAlarm: Pair<AlarmEntity, Long>?,
    activeCount: Int,
) {
    val timePattern = if (use24Hour) "HH:mm" else "h:mm"
    val timeStr = SimpleDateFormat(timePattern, Locale.getDefault()).format(Date(nowMillis))
    val secStr = SimpleDateFormat(":ss", Locale.getDefault()).format(Date(nowMillis))
    val amPmStr = if (use24Hour) "" else SimpleDateFormat(" a", Locale.getDefault()).format(Date(nowMillis))
    val dateStr = SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date(nowMillis))

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_dawn_horizon)
    } else null

    Surface(
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        color = SlateCard,
        modifier = Modifier
            .fillMaxWidth()
            .height(198.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = R.drawable.img_dawn_horizon,
                contentDescription = "Pre-dawn horizon backdrop",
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
                                VoidBackground.copy(alpha = 0.55f),
                                VoidBackground.copy(alpha = 0.30f),
                                VoidBackground.copy(alpha = 0.85f),
                            ),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        color = VoidBackground.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, EmberPrimary.copy(alpha = 0.5f)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(EmberPrimary, CircleShape),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "SNAPWAKE",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmberPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "$activeCount armed",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.weight(1f))

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = timeStr,
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 58.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        letterSpacing = (-2).sp,
                        lineHeight = 58.sp,
                    )
                    Column(modifier = Modifier.padding(bottom = 8.dp, start = 4.dp)) {
                        Text(
                            text = secStr,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 18.sp,
                            color = EmberPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        if (amPmStr.isNotEmpty()) {
                            Text(
                                text = amPmStr.trim(),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    if (nextAlarm != null) {
                        val (alarm, triggerMillis) = nextAlarm
                        val countdown = AlarmScheduler.formatCountdown(triggerMillis, nowMillis)
                        Text(
                            text = "Next: ${alarm.formattedTime12().first} ($countdown)",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalTeal,
                            fontWeight = FontWeight.Bold,
                        )
                    } else {
                        Text(
                            text = "All alarms paused",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlarmCard(
    alarm: AlarmEntity,
    use24Hour: Boolean,
    nowMillis: Long,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit,
    onTest: () -> Unit,
) {
    val (time12, amPm) = alarm.formattedTime12()
    val displayTime = if (use24Hour) alarm.formattedTime24() else time12
    val borderColor by animateColorAsState(
        targetValue = if (alarm.isEnabled) EmberPrimary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
        label = "cardBorder",
    )
    val contentAlpha = if (alarm.isEnabled) 1f else 0.58f

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEdit() }
            .testTag("alarm_card_${alarm.id}"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = displayTime,
                            fontFamily = SpaceGroteskFontFamily,
                            fontSize = 38.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                            letterSpacing = (-1).sp,
                        )
                        if (!use24Hour) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = amPm,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 14.sp,
                                color = EmberPrimary.copy(alpha = contentAlpha),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 7.dp),
                            )
                        }
                        if (alarm.isEnabled) {
                            Spacer(Modifier.width(10.dp))
                            val countdown = AlarmScheduler.formatCountdown(
                                AlarmScheduler.computeNextTriggerMillis(alarm, nowMillis),
                                nowMillis,
                            )
                            Text(
                                text = countdown,
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalTeal,
                                modifier = Modifier.padding(bottom = 9.dp),
                            )
                        }
                    }
                    Text(
                        text = alarm.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Reference photo micro thumbnail if configured
                if (alarm.missionPhotoEnabled && !alarm.referencePhotoPath.isNullOrBlank()) {
                    val file = File(alarm.referencePhotoPath)
                    if (file.exists()) {
                        AsyncImage(
                            model = file,
                            contentDescription = "Saved target: ${alarm.photoTargetLabel}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .alpha(contentAlpha),
                        )
                    }
                }

                Switch(
                    checked = alarm.isEnabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidBackground,
                        checkedTrackColor = EmberPrimary,
                        uncheckedTrackColor = SlateCardElevated,
                    ),
                    modifier = Modifier.testTag("alarm_toggle_${alarm.id}"),
                )
            }

            Spacer(Modifier.height(10.dp))

            // Repeat days & sound summary
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = RepeatDays.summary(alarm.repeatDaysMask),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "•",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
                Text(
                    text = AlarmSound.fromId(alarm.soundId).title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(10.dp))

            // Mission Badges Row + Action Buttons
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    alarm.activeMissions.forEach { mission ->
                        MissionBadgeChip(
                            mission = mission,
                            photoTarget = if (mission == MissionType.PHOTO_PROOF) alarm.photoTargetLabel else null,
                        )
                    }
                }

                IconButton(
                    onClick = onTest,
                    modifier = Modifier.testTag("alarm_test_${alarm.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.cd_test_alarm),
                        tint = EmberPrimary,
                    )
                }
                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier.testTag("alarm_delete_${alarm.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_alarm),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun MissionBadgeChip(
    mission: MissionType,
    photoTarget: String? = null,
) {
    val (icon: ImageVector, color: Color) = when (mission) {
        MissionType.MATH -> Icons.Filled.Calculate to EmberPrimary
        MissionType.CAPTCHA -> Icons.Filled.Spellcheck to IndigoMission
        MissionType.MEMORY -> Icons.Filled.GridView to Color(0xFFF59E0B)
        MissionType.PHOTO_PROOF -> Icons.Filled.PhotoCamera to SignalTeal
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = photoTarget?.take(10) ?: mission.shortLabel,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EmptyAlarmsCard() {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(28.dp),
        ) {
            Surface(
                color = EmberPrimarySoft,
                shape = CircleShape,
                modifier = Modifier.size(64.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Alarm,
                        contentDescription = null,
                        tint = EmberPrimary,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.no_alarms_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.no_alarms_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
