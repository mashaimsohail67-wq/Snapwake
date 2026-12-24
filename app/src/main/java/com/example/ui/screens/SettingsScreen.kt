package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.alarm.AlarmScheduler
import com.example.data.AppSettings
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.EmberPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalTeal
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import com.example.ui.theme.VoidBackground

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onSetUse24Hour: (Boolean) -> Unit,
    onSetAlarmVolume: (Float) -> Unit,
    onSetDefaultThreshold: (Float) -> Unit,
    onSetDuckDuringCamera: (Boolean) -> Unit,
    onSetManualFallback: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    var hasCamera by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var hasNotifications by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else true,
        )
    }
    val hasExactAlarm = remember { AlarmScheduler.canScheduleExact(context) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { hasCamera = it }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { hasNotifications = it }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineLarge,
                )
                Text(
                    text = "Anti-cheat camera locks, audio behavior, and permissions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Anti-Cheat Integrity Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, SignalTeal.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = SignalTeal, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "ANTI-CHEAT ENFORCEMENT",
                            style = MaterialTheme.typography.labelMedium,
                            color = SignalTeal,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    StatusRow(
                        icon = Icons.Filled.Lock,
                        label = "Gallery & Photo Picker",
                        status = "HARD DISABLED (0 storage perms)",
                        ok = true,
                    )
                    StatusRow(
                        icon = Icons.Filled.CameraAlt,
                        label = "Direct CameraX Capture",
                        status = if (hasCamera) "Permission granted" else "Tap to grant",
                        ok = hasCamera,
                        onAction = if (!hasCamera) ({ cameraLauncher.launch(Manifest.permission.CAMERA) }) else null,
                    )
                    StatusRow(
                        icon = Icons.Filled.Notifications,
                        label = "Alarm Notifications",
                        status = if (hasNotifications) "Allowed" else "Tap to grant",
                        ok = hasNotifications,
                        onAction = if (!hasNotifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                        } else null,
                    )
                    StatusRow(
                        icon = Icons.Filled.AlarmOn,
                        label = "Exact Alarm Scheduling",
                        status = if (hasExactAlarm) "Granted" else "Configure in OS",
                        ok = hasExactAlarm,
                        onAction = if (!hasExactAlarm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        },
                                    )
                                }
                            }
                        } else null,
                    )
                }
            }
        }

        // Audio & Display Preferences
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = null, tint = EmberPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "ALARM AUDIO & DISPLAY",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Column {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text("Alarm volume level", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(
                                text = "${(settings.alarmVolumePercent * 100).toInt()}%",
                                fontFamily = JetBrainsMonoFontFamily,
                                color = EmberPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Slider(
                            value = settings.alarmVolumePercent,
                            onValueChange = onSetAlarmVolume,
                            valueRange = 0.3f..1.0f,
                            colors = SliderDefaults.colors(thumbColor = EmberPrimary, activeTrackColor = EmberPrimary),
                        )
                    }

                    Column {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text("Default photo match threshold", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(
                                text = "${(settings.defaultPhotoThreshold * 100).toInt()}%",
                                fontFamily = JetBrainsMonoFontFamily,
                                color = SignalTeal,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Slider(
                            value = settings.defaultPhotoThreshold,
                            onValueChange = onSetDefaultThreshold,
                            valueRange = 0.40f..0.80f,
                            colors = SliderDefaults.colors(thumbColor = SignalTeal, activeTrackColor = SignalTeal),
                        )
                    }

                    ToggleSettingRow(
                        title = "Duck volume during live camera",
                        subtitle = "Lowers ring volume to 22% while aiming, snaps back to 100% if photo fails verification.",
                        checked = settings.duckVolumeDuringCamera,
                        onCheckedChange = onSetDuckDuringCamera,
                        tag = "setting_duck_volume",
                    )

                    ToggleSettingRow(
                        title = "Use 24-hour clock",
                        subtitle = "Display times as 06:30 instead of 6:30 AM.",
                        checked = settings.use24HourFormat,
                        onCheckedChange = onSetUse24Hour,
                        tag = "setting_24h_format",
                    )
                }
            }
        }

        // Testing / Hardware-Free Fallback Toggle
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, AmberWarn.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.BugReport, contentDescription = null, tint = AmberWarn, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "TESTING / EMULATOR FALLBACK",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberWarn,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    ToggleSettingRow(
                        title = "Allow manual camera bypass",
                        subtitle = "Off by default. Enable ONLY when testing on an emulator or device without a working camera.",
                        checked = settings.allowManualFallback,
                        onCheckedChange = onSetManualFallback,
                        tag = "setting_manual_fallback",
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusRow(
    icon: ImageVector,
    label: String,
    status: String,
    ok: Boolean,
    onAction: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (ok) SignalTeal else AmberWarn,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.titleMedium)
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall,
                color = if (ok) SignalTeal else AmberWarn,
            )
        }
        if (onAction != null) {
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.height(48.dp),
            ) {
                Text("Enable", style = MaterialTheme.typography.labelMedium)
            }
        } else {
            Icon(
                imageVector = if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = null,
                tint = if (ok) SignalTeal else AmberWarn,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidBackground,
                checkedTrackColor = EmberPrimary,
                uncheckedTrackColor = SlateCardElevated,
            ),
            modifier = Modifier.testTag(tag),
        )
    }
}
