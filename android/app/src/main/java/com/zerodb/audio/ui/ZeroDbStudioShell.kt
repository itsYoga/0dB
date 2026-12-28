package com.zerodb.audio.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import com.zerodb.audio.ui.components.MiniPlayerBar
import com.zerodb.audio.ui.icons.ZeroDbIcons
import com.zerodb.audio.ui.screens.LibraryScreen
import com.zerodb.audio.ui.screens.NowPlayingScreen
import com.zerodb.audio.ui.screens.NowPlayingUiState
import com.zerodb.audio.ui.screens.OutputStageScreen
import com.zerodb.audio.ui.screens.OutputStageUiState
import com.zerodb.audio.ui.screens.PeqStudioScreen
import com.zerodb.audio.ui.theme.ZeroDbColors

/**
 * Flagship Spotify / OuterTune style root layout:
 * - 3 primary tabs (Library, PEQ, Output)
 * - Persistent floating Mini-Player anchored right above Bottom Nav Bar
 * - Smooth slide-up Full-Screen Now Playing Sheet with Palette ambient glow
 */
@Composable
fun ZeroDbStudioShell(
    state: ZeroDbUiState,
    viewModel: ZeroDbViewModel,
    onPickFile: () -> Unit,
    onRequestLibraryPermission: () -> Unit,
    onRequestDacUnlock: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize().background(ZeroDbColors.ObsidianBg)) {
        Scaffold(
            containerColor = ZeroDbColors.ObsidianBg,
            bottomBar = {
                Column(modifier = Modifier.fillMaxWidth().background(ZeroDbColors.ObsidianBg)) {
                    if (state.hasActiveTrack) {
                        val dur = state.telemetry.durationSec.coerceAtLeast(1.0)
                        val progress = (state.telemetry.positionSec / dur).toFloat().coerceIn(0f, 1f)
                        MiniPlayerBar(
                            title = state.trackTitle,
                            subtitle = state.artistAlbum.ifBlank { state.usbDeviceName },
                            albumArt = state.albumArt,
                            ambientTint = state.miniPlayerTint,
                            isPlaying = state.isPlaying,
                            progressFraction = progress,
                            onExpand = { viewModel.setPlayerExpanded(true) },
                            onTogglePlayPause = { viewModel.togglePlayPause(onNeedPickFile = onPickFile) },
                            onNext = viewModel::skipNext,
                        )
                    }
                    ModernBottomNavBar(
                        activeTab = state.activeTab,
                        onSelectTab = viewModel::selectTab,
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(bottom = innerPadding.calculateBottomPadding()),
            ) {
                when (state.activeTab) {
                    StudioTab.LIBRARY -> LibraryScreen(
                        tracks = state.libraryTracks,
                        activeTrackId = state.activeTrackId,
                        hasLibraryPermission = state.hasLibraryPermission,
                        dacUnlockedZeroDb = state.dacUnlockedZeroDb,
                        onRequestLibraryScan = onRequestLibraryPermission,
                        onPickSingleFile = onPickFile,
                        onPlayTrackFromQueue = viewModel::playFromQueue,
                        onOpenDacOutput = { viewModel.selectTab(StudioTab.OUTPUT) },
                    )

                    StudioTab.PEQ -> PeqStudioScreen(
                        bands = state.peqBands,
                        selectedBandId = state.selectedBandId,
                        activeIemMode = state.activeIemMode,
                        allPresets = state.allPresets,
                        activePresetId = state.activePresetId,
                        peqBypassed = state.peqBypassed,
                        autoPreampDb = state.autoPreampDb,
                        peakLDb = state.telemetry.peakLDb,
                        peakRDb = state.telemetry.peakRDb,
                        clippedSamples = state.telemetry.clippedSamples,
                        onSelectBand = viewModel::selectBand,
                        onUpdateBand = viewModel::updateBand,
                        onAddBand = viewModel::addBand,
                        onDeleteBand = viewModel::deleteBand,
                        onSelectPreset = viewModel::selectPreset,
                        onSaveCustomPreset = viewModel::saveCurrentAsCustomPreset,
                        onDeleteCustomPreset = viewModel::deleteCustomPreset,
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

        // Animated Full-Screen Now Playing Sheet (OuterTune / Spotify style)
        AnimatedVisibility(
            visible = state.isPlayerExpanded,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
        ) {
            NowPlayingScreen(
                state = NowPlayingUiState(
                    trackTitle = state.trackTitle,
                    artistAlbum = state.artistAlbum,
                    albumArt = state.albumArt,
                    ambientColor = state.ambientColor,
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
                    queue = state.queue,
                    queueIndex = state.queueIndex,
                ),
                onDismiss = { viewModel.setPlayerExpanded(false) },
                onPickFile = onPickFile,
                onTogglePlayPause = { viewModel.togglePlayPause(onNeedPickFile = onPickFile) },
                onSkipPrevious = viewModel::skipPrevious,
                onSkipNext = viewModel::skipNext,
                onSelectQueueIndex = viewModel::jumpToQueueIndex,
                onSeekSeconds = viewModel::seekSeconds,
                onTogglePeqBypass = viewModel::togglePeqBypass,
                onOpenSignalPath = {
                    viewModel.setPlayerExpanded(false)
                    viewModel.selectTab(StudioTab.OUTPUT)
                },
                onOpenPeq = {
                    viewModel.setPlayerExpanded(false)
                    viewModel.selectTab(StudioTab.PEQ)
                },
            )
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
                icon = ZeroDbIcons.Library,
                label = "Library",
                selected = activeTab == StudioTab.LIBRARY,
                onClick = { onSelectTab(StudioTab.LIBRARY) },
            )
            BottomNavItem(
                icon = ZeroDbIcons.Tune,
                label = "PEQ",
                selected = activeTab == StudioTab.PEQ,
                onClick = { onSelectTab(StudioTab.PEQ) },
            )
            BottomNavItem(
                icon = ZeroDbIcons.UsbDac,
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
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(23.dp))
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}
