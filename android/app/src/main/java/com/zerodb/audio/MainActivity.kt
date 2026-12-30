package com.zerodb.audio

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.hardware.usb.UsbManager
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerodb.audio.presentation.ZeroDbViewModel
import com.zerodb.audio.system.QuickSettingsHelper
import com.zerodb.audio.system.ZeroDbCompanionService
import com.zerodb.audio.ui.ZeroDbStudioShell
import com.zerodb.audio.ui.theme.ZeroDbTheme
import com.zerodb.audio.ui.theme.paletteFor
import com.zerodb.audio.usb.UsbDacVolumeController

/**
 * Thin Android OS Entrypoint (SRP):
 * Hooks system AudioEffect session broadcasts, USB DAC intents, Quick Settings tile triggers,
 * and runtime permission requests cleanly into `ZeroDbViewModel`.
 */
class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_AUTO_UNLOCK_DAC = "com.zerodb.audio.EXTRA_AUTO_UNLOCK_DAC"
    }

    private val viewModel: ZeroDbViewModel by viewModels {
        (application as ZeroDbApplication).container.viewModelFactory()
    }

    private val pendingAutoUnlockFromTile = mutableStateOf(false)

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                UsbDacVolumeController.ACTION_USB_PERMISSION -> {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    viewModel.onUsbPermissionResult(granted)
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> viewModel.onUsbDetached()
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> viewModel.refreshConnectedUsbDac()
                AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> {
                    val sessionId = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
                    val pkg = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME)
                    viewModel.onAudioSessionOpened(sessionId, pkg)
                }
                AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> {
                    val sessionId = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
                    viewModel.onAudioSessionClosed(sessionId)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        if (intent?.getBooleanExtra(EXTRA_AUTO_UNLOCK_DAC, false) == true) {
            pendingAutoUnlockFromTile.value = true
        }

        val usbFilter = IntentFilter().apply {
            addAction(UsbDacVolumeController.ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        ContextCompat.registerReceiver(this, systemReceiver, usbFilter, ContextCompat.RECEIVER_NOT_EXPORTED)

        val audioSessionFilter = IntentFilter().apply {
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        ContextCompat.registerReceiver(this, systemReceiver, audioSessionFilter, ContextCompat.RECEIVER_EXPORTED)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            val systemDark = isSystemInDarkTheme()
            LaunchedEffect(uiState.themeMode, systemDark) {
                val isLight = paletteFor(uiState.themeMode, systemDark).isLight
                val style = if (isLight) {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            ZeroDbTheme(themeMode = uiState.themeMode) {

                val recordAudioLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { granted ->
                    if (granted) viewModel.proceedWithDacUnlock() else viewModel.onRecordAudioDenied()
                }

                val postNotificationsLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { granted ->
                    viewModel.setNotificationControlsEnabled(granted)
                }

                val triggerDacUnlock = {
                    val hasPerm = ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasPerm) {
                        recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        viewModel.proceedWithDacUnlock()
                    }
                }

                // If launched from the 0dB DAC Quick Settings Tile / Notification action to complete permission
                LaunchedEffect(pendingAutoUnlockFromTile.value) {
                    if (pendingAutoUnlockFromTile.value) {
                        pendingAutoUnlockFromTile.value = false
                        triggerDacUnlock()
                    }
                }

                ZeroDbStudioShell(
                    state = uiState,
                    viewModel = viewModel,
                    onOpenNotificationAccessSettings = {
                        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    },
                    onOpenBluetoothSettings = {
                        startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                    },
                    onRequestDacUnlock = triggerDacUnlock,
                    onToggleNotificationControls = { enabled ->
                        if (!enabled) {
                            viewModel.setNotificationControlsEnabled(false)
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val hasNotifPerm = ContextCompat.checkSelfPermission(
                                this,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasNotifPerm) {
                                viewModel.setNotificationControlsEnabled(true)
                            } else {
                                postNotificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        } else {
                            viewModel.setNotificationControlsEnabled(true)
                        }
                    },
                    onAddPeqQuickTile = { QuickSettingsHelper.requestAddPeqTile(this) },
                    onAddDacQuickTile = { QuickSettingsHelper.requestAddDacTile(this) },
                    onShareExportTxt = { eqTxt ->
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "0dB ParametricEQ.txt")
                            putExtra(Intent.EXTRA_TEXT, eqTxt)
                        }
                        startActivity(Intent.createChooser(send, "Export ParametricEQ.txt"))
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_AUTO_UNLOCK_DAC, false)) {
            pendingAutoUnlockFromTile.value = true
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
        val eng = (application as ZeroDbApplication).container.audioController.state.value
        if (eng.notificationControlsEnabled && !ZeroDbCompanionService.isRunning) {
            val canPost = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (canPost) {
                ZeroDbCompanionService.start(this)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(systemReceiver)
        } catch (_: Exception) {
        }
    }
}
