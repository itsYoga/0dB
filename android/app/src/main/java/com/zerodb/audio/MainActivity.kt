package com.zerodb.audio

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerodb.audio.presentation.ZeroDbViewModel
import com.zerodb.audio.ui.ZeroDbStudioShell
import com.zerodb.audio.ui.theme.ZeroDbTheme
import com.zerodb.audio.usb.UsbDacVolumeController

/**
 * Thin Android OS Entrypoint (SRP):
 * Wires system BroadcastReceiver + runtime permission/document launchers to `ZeroDbViewModel`.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: ZeroDbViewModel by viewModels {
        (application as ZeroDbApplication).container.viewModelFactory()
    }

    private val audioLibraryPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                UsbDacVolumeController.ACTION_USB_PERMISSION -> {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    viewModel.onUsbPermissionResult(granted)
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> viewModel.onUsbDetached()
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> viewModel.refreshConnectedUsbDac()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        val filter = IntentFilter().apply {
            addAction(UsbDacVolumeController.ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        ContextCompat.registerReceiver(this, usbReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        setContent {
            ZeroDbTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                // Auto-scan local music library on launch if permission is already granted
                LaunchedEffect(Unit) {
                    val hasLib = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        audioLibraryPermission,
                    ) == PackageManager.PERMISSION_GRANTED
                    viewModel.onLibraryPermissionUpdated(hasLib)
                }

                val libraryPermLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { granted ->
                    viewModel.onLibraryPermissionUpdated(granted)
                }

                val recordAudioLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { granted ->
                    if (granted) viewModel.proceedWithDacUnlock() else viewModel.onRecordAudioDenied()
                }

                val filePickerLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument(),
                ) { uri ->
                    if (uri != null) viewModel.loadTrackFromUri(uri.toString())
                }

                ZeroDbStudioShell(
                    state = uiState,
                    viewModel = viewModel,
                    onPickFile = { filePickerLauncher.launch(arrayOf("audio/*")) },
                    onRequestLibraryPermission = {
                        val hasLib = ContextCompat.checkSelfPermission(
                            this,
                            audioLibraryPermission,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasLib) {
                            viewModel.scanLocalLibrary()
                        } else {
                            libraryPermLauncher.launch(audioLibraryPermission)
                        }
                    },
                    onRequestDacUnlock = {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            this,
                            Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!hasPerm) {
                            recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            viewModel.proceedWithDacUnlock()
                        }
                    },
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(usbReceiver)
    }
}
