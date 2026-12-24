package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AlarmEntity
import com.example.ui.MainViewModel
import com.example.ui.screens.AlarmEditorScreen
import com.example.ui.screens.AlarmsScreen
import com.example.ui.screens.MissionsLabScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.EmberPrimary
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.VoidBackground

private enum class AppTab(
    val routeTag: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    ALARMS("tab_alarms", R.string.tab_alarms, Icons.Filled.Alarm, Icons.Outlined.Alarm),
    MISSIONS("tab_missions", R.string.tab_missions, Icons.Filled.Extension, Icons.Outlined.Extension),
    SETTINGS("tab_settings", R.string.tab_settings, Icons.Filled.Settings, Icons.Outlined.Settings),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                SnapWakeApp()
            }
        }
    }
}

@Composable
private fun SnapWakeApp(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.ALARMS) }
    var isEditing by remember { mutableStateOf(false) }
    var editingAlarm by remember { mutableStateOf<AlarmEntity?>(null) }
    var practiceOverlayOpen by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    if (isEditing) {
        AlarmEditorScreen(
            initialAlarm = editingAlarm,
            defaultThreshold = settings.defaultPhotoThreshold,
            onSave = { saved ->
                viewModel.saveAlarm(saved) {
                    isEditing = false
                    editingAlarm = null
                }
            },
            onPreviewSound = { viewModel.previewSound(it) },
            onStopPreview = { viewModel.stopSoundPreview() },
            onCancel = {
                isEditing = false
                editingAlarm = null
            },
        )
        return
    }

    Scaffold(
        containerColor = VoidBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        floatingActionButton = {
            if (currentTab == AppTab.ALARMS && !practiceOverlayOpen) {
                FloatingActionButton(
                    onClick = {
                        editingAlarm = null
                        isEditing = true
                    },
                    containerColor = EmberPrimary,
                    contentColor = VoidBackground,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.testTag("fab_add_alarm"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.action_add_alarm),
                    )
                }
            }
        },
        bottomBar = {
            if (!practiceOverlayOpen) {
                NavigationBar(
                    containerColor = ObsidianSurface,
                    tonalElevation = 0.dp,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                ) {
                    AppTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes),
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = EmberPrimary,
                                selectedTextColor = EmberPrimary,
                                indicatorColor = EmberPrimary.copy(alpha = 0.16f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier.testTag(tab.routeTag),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .background(VoidBackground)
                .padding(innerPadding),
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxSize(),
            ) {
                when (currentTab) {
                    AppTab.ALARMS -> AlarmsScreen(
                        alarms = alarms,
                        settings = settings,
                        onToggleAlarm = viewModel::toggleAlarm,
                        onEditAlarm = { alarm ->
                            editingAlarm = alarm
                            isEditing = true
                        },
                        onDeleteAlarm = viewModel::deleteAlarm,
                        onTestAlarm = viewModel::testAlarmNow,
                    )
                    AppTab.MISSIONS -> MissionsLabScreen(
                        settings = settings,
                        onPracticeOverlayChanged = { practiceOverlayOpen = it },
                    )
                    AppTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        onSetUse24Hour = viewModel::setUse24HourFormat,
                        onSetAlarmVolume = viewModel::setAlarmVolumePercent,
                        onSetDefaultThreshold = viewModel::setDefaultPhotoThreshold,
                        onSetDuckDuringCamera = viewModel::setDuckVolumeDuringCamera,
                        onSetManualFallback = viewModel::setAllowManualFallback,
                    )
                }
            }
        }
    }
}
