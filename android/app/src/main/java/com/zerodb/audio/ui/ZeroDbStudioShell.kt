package com.zerodb.audio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerodb.audio.presentation.StudioTab
import com.zerodb.audio.presentation.ZeroDbUiState
import com.zerodb.audio.presentation.ZeroDbViewModel
import com.zerodb.audio.ui.screens.NowPlayingScreen
import com.zerodb.audio.ui.screens.NowPlayingUiState
import com.zerodb.audio.ui.screens.OutputStageScreen
import com.zerodb.audio.ui.screens.OutputStageUiState
import com.zerodb.audio.ui.screens.PeqStudioScreen
import com.zerodb.audio.ui.theme.ZeroDbColors

@Composable
fun ZeroDbStudioShell(
    state: ZeroDbUiState,
    viewModel: ZeroDbViewModel,
    onPickFile: () -> Unit,
    onRequestDacUnlock: () -> Unit,
) {
    Scaffold(
        containerColor = ZeroDbColors.ObsidianBg,
        bottomBar = {
            ModernBottomNavBar(
                activeTab = state.activeTab,
                onSelectTab = viewModel::selectTab,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            when (state.activeTab) {
                StudioTab.PLAYER -> NowPlayingScreen(
                    state = NowPlayingUiState(
                        trackTitle = state.trackTitle,
                        artistAlbum = state.artistAlbum,
                        albumArt = state.albumArt,
                        formatReadout = if (state.pathState.trackSampleRate > 0) {
                            "${"%.1f".format(state.pathState.trackSampleRate / 1000.0)} kHz · 64-bit DSP"
                        } else {
                            "FLAC · WAV · ALAC"
                        },
                        isPlaying = state.isPlaying,
                        positionSec = state.telemetry.positionSec,
                        durationSec = state.telemetry.durationSec,
                        dacLabel = state.usbDeviceName,
                        dacUnlockedZeroDb = state.dacUnlockedZeroDb,
                        isBitPerfect = state.pathState.isBitPerfectActive,
                        peqBypassed = state.peqBypassed,
                        activeIemMode = state.activeIemMode,
                        autoPreampDb = state.autoPreampDb,
                    ),
                    onPickFile = onPickFile,
                    onPlayOrStop = { viewModel.togglePlayback(onNeedPickFile = onPickFile) },
                    onSeekSeconds = viewModel::seekSeconds,
                    onTogglePeqBypass = viewModel::togglePeqBypass,
                    onOpenSignalPath = { viewModel.selectTab(StudioTab.OUTPUT) },
                    onOpenPeq = { viewModel.selectTab(StudioTab.PEQ) },
                )

                StudioTab.PEQ -> PeqStudioScreen(
                    bands = state.peqBands,
                    selectedBandId = state.selectedBandId,
                    activeIemMode = state.activeIemMode,
                    peqBypassed = state.peqBypassed,
                    autoPreampDb = state.autoPreampDb,
                    peakLDb = state.telemetry.peakLDb,
                    peakRDb = state.telemetry.peakRDb,
                    clippedSamples = state.telemetry.clippedSamples,
                    onSelectBand = viewModel::selectBand,
                    onUpdateBand = viewModel::updateBand,
                    onAddBand = viewModel::addBand,
                    onDeleteBand = viewModel::deleteBand,
                    onSelectPresetMode = viewModel::selectMonarchPreset,
                    onToggleBypass = viewModel::togglePeqBypass,
                    onImportAutoEqTxt = viewModel::importAutoEqTxt,
                )

                StudioTab.OUTPUT -> OutputStageScreen(
                    state = OutputStageUiState(
                        usbDeviceName = state.usbDeviceName,
                        usbStatusDetail = state.usbStatusDetail,
                        isUnlockedZeroDb = state.dacUnlockedZeroDb,
                        isBitPerfectActive = state.pathState.isBitPerfectActive,
                        trackSampleRate = state.pathState.trackSampleRate,
                        outputSampleRate = state.pathState.outputSampleRate,
                        digitalCeilingDb = state.digitalCeilingDb,
                        peqBypassed = state.peqBypassed,
                    ),
                    onUnlockZeroDb = onRequestDacUnlock,
                    onScanUsb = viewModel::refreshConnectedUsbDac,
                    onSelectCeilingDb = viewModel::setDigitalCeilingDb,
                )
            }
        }
    }
}

@Composable
private fun ModernBottomNavBar(
    activeTab: StudioTab,
    onSelectTab: (StudioTab) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ZeroDbColors.ObsidianBg)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = ZeroDbColors.HairlineBorder)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomNavItem(
                icon = Icons.Rounded.GraphicEq,
                label = "Listen",
                selected = activeTab == StudioTab.PLAYER,
                onClick = { onSelectTab(StudioTab.PLAYER) },
            )
            BottomNavItem(
                icon = Icons.Rounded.Tune,
                label = "PEQ",
                selected = activeTab == StudioTab.PEQ,
                onClick = { onSelectTab(StudioTab.PEQ) },
            )
            BottomNavItem(
                icon = Icons.Rounded.Usb,
                label = "Output",
                selected = activeTab == StudioTab.OUTPUT,
                onClick = { onSelectTab(StudioTab.OUTPUT) },
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val tint = if (selected) ZeroDbColors.PureWhite else ZeroDbColors.TextMuted
    Column(
        modifier = Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 24.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}
