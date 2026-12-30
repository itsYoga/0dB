package com.zerodb.audio.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerodb.audio.presentation.AppTab
import com.zerodb.audio.presentation.ZeroDbUiState
import com.zerodb.audio.presentation.ZeroDbViewModel
import com.zerodb.audio.ui.icons.ZeroDbIcons
import com.zerodb.audio.ui.screens.EqualizerScreen
import com.zerodb.audio.ui.screens.ProfilesScreen
import com.zerodb.audio.ui.screens.SoundScreen
import com.zerodb.audio.ui.theme.AppleColors

/**
 * Clean 3-tab Apple HIG Shell with smooth Crossfade transitions and haptic tab feedback.
 */
@Composable
fun ZeroDbStudioShell(
    state: ZeroDbUiState,
    viewModel: ZeroDbViewModel,
    onRequestDacUnlock: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onToggleNotificationControls: (Boolean) -> Unit,
    onAddPeqQuickTile: () -> Unit,
    onAddDacQuickTile: () -> Unit,
    onShareExportTxt: (String) -> Unit,
) {
    Scaffold(
        containerColor = AppleColors.SystemBackground,
        bottomBar = {
            AppleTabBar(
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
            val boundIdForCurrent = state.deviceProfileMap[state.activeOutputDevice.key]
            val tabEasing = remember { CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f) }
            AnimatedContent(
                targetState = state.activeTab,
                transitionSpec = {
                    val forward = targetState.ordinal >= initialState.ordinal
                    val shift = if (forward) 28 else -28
                    (fadeIn(tween(200, easing = tabEasing)) +
                        slideInHorizontally(tween(220, easing = tabEasing)) { shift })
                        .togetherWith(
                            fadeOut(tween(150)) +
                                slideOutHorizontally(tween(180, easing = tabEasing)) { -shift / 2 },
                        )
                },
                label = "tabTransition",
            ) { tab ->
                when (tab) {
                    AppTab.SOUND -> SoundScreen(
                        themeMode = state.themeMode,
                        hasNotificationAccess = state.hasNotificationAccess,
                        nowPlaying = state.nowPlaying,
                        peqEnabled = state.peqEnabled,
                        peqBands = state.peqBands,
                        macroTiltDbPerOct = state.macroTiltDbPerOct,
                        macroBassShelfDb = state.macroBassShelfDb,
                        globalMixEnabled = state.globalMixEnabled,
                        notificationControlsEnabled = state.notificationControlsEnabled,
                        autoSwitchByDevice = state.autoSwitchByDevice,
                        autoUnlockUsbOnPlug = state.autoUnlockUsbOnPlug,
                        btAacHeadroomEnabled = state.btAacHeadroomEnabled,
                        btAacHeadroomActive = state.btAacHeadroomActive,
                        activeOutputDeviceName = state.activeOutputDevice.displayName,
                        activeOutputDeviceKind = state.activeOutputDevice.kind,
                        isCurrentProfileBoundToDevice = boundIdForCurrent == state.activePresetId,
                        splEstimate = state.splEstimate,
                        dacVrmsOverride = state.dacVrmsOverride,
                        iemSensitivityDbPerVrms = state.iemSensitivityDbPerVrms,
                        activeProfileName = state.activeProfileName,
                        autoPreampDb = state.autoPreampDb,
                        eqStatus = state.eqStatus,
                        usbConnected = state.usbConnected,
                        usbDeviceName = state.usbDeviceName,
                        usbDeviceVariantBadge = state.usbDeviceVariantBadge,
                        usbStatusDetail = state.usbStatusDetail,
                        dacUnlockedZeroDb = state.dacUnlockedZeroDb,
                        dacTargetGainDb = state.dacTargetGainDb,
                        digitalCeilingDb = state.digitalCeilingDb,
                        onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                        onOpenBluetoothSettings = onOpenBluetoothSettings,
                        onSelectThemeMode = viewModel::setThemeMode,
                        onMediaPlayPause = viewModel::sendMediaPlayPause,
                        onMediaNext = viewModel::sendMediaNext,
                        onMediaPrev = viewModel::sendMediaPrevious,
                        onTogglePeqEnabled = viewModel::setPeqEnabled,
                        onToggleGlobalMix = viewModel::setGlobalMixEnabled,
                        onToggleNotificationControls = onToggleNotificationControls,
                        onToggleAutoSwitchByDevice = viewModel::setAutoSwitchByDevice,
                        onToggleAutoUnlockUsbOnPlug = viewModel::setAutoUnlockUsbOnPlug,
                        onToggleBtAacHeadroom = viewModel::setBtAacHeadroomEnabled,
                        onSetDacVrmsOverride = viewModel::setDacVrmsOverride,
                        onSetIemSensitivityDbPerVrms = viewModel::setIemSensitivityDbPerVrms,
                        onBindProfileToDevice = viewModel::bindCurrentProfileToActiveDevice,
                        onClearProfileBinding = viewModel::clearBindingForActiveDevice,
                        onSetDacTargetGainDb = viewModel::setDacTargetGainDb,
                        onAddPeqQuickTile = onAddPeqQuickTile,
                        onAddDacQuickTile = onAddDacQuickTile,
                        onOpenProfiles = { viewModel.selectTab(AppTab.PROFILES) },
                        onOpenEqualizer = { viewModel.selectTab(AppTab.EQUALIZER) },
                        onUnlockZeroDb = onRequestDacUnlock,
                        onRescanUsb = viewModel::refreshConnectedUsbDac,
                        onSelectCeilingDb = viewModel::setDigitalCeilingDb,
                    )

                    AppTab.EQUALIZER -> EqualizerScreen(
                        bands = state.peqBands,
                        selectedBandId = state.selectedBandId,
                        activeProfileName = state.activeProfileName,
                        peqEnabled = state.peqEnabled,
                        temporaryAbBypass = state.temporaryAbBypass,
                        autoPreampDb = state.autoPreampDb,
                        btAacHeadroomActive = state.btAacHeadroomActive,
                        macroTiltDbPerOct = state.macroTiltDbPerOct,
                        macroBassShelfDb = state.macroBassShelfDb,
                        onSelectBand = viewModel::selectBand,
                        onUpdateBand = viewModel::updateBand,
                        onAddBand = viewModel::addBand,
                        onDeleteBand = viewModel::deleteBand,
                        onResetFlat = viewModel::resetToFlat,
                        onSetTemporaryAbBypass = viewModel::setTemporaryAbBypass,
                        onSetMacroTiltDbPerOct = viewModel::setMacroTiltDbPerOct,
                        onSetMacroBassShelfDb = viewModel::setMacroBassShelfDb,
                        onResetMacroTaste = viewModel::resetMacroTaste,
                        onInjectResonanceNotch = viewModel::injectResonanceNotchBand,
                        onExportAutoEqTxt = { onShareExportTxt(viewModel.buildExportParametricEqTxt()) },
                        onImportAutoEqTxt = viewModel::importAutoEqTxt,
                        onSaveCustomPreset = viewModel::saveCurrentAsCustomPreset,
                    )

                    AppTab.PROFILES -> ProfilesScreen(
                        allPresets = state.allPresets,
                        activePresetId = state.activePresetId,
                        activeProfileName = state.activeProfileName,
                        autoPreampDb = state.autoPreampDb,
                        boundPresetIdForActiveDevice = boundIdForCurrent,
                        activeOutputDeviceName = state.activeOutputDevice.displayName,
                        onSelectPreset = { preset ->
                            // Apply immediately in-place so users can audition profiles without teleporting away
                            viewModel.selectPreset(preset)
                        },
                        onOpenEqualizer = { viewModel.selectTab(AppTab.EQUALIZER) },
                        onDeleteCustomPreset = viewModel::deleteCustomPreset,
                        onImportAutoEqTxt = { txt ->
                            viewModel.importAutoEqTxt(txt)
                            viewModel.selectTab(AppTab.EQUALIZER)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AppleTabBar(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppleColors.SecondarySurface.copy(alpha = 0.96f))
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = AppleColors.Separator)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppleTabItem(
                icon = ZeroDbIcons.SoundDial,
                selectedIcon = ZeroDbIcons.SoundDialFilled,
                label = "Sound",
                selected = activeTab == AppTab.SOUND,
            ) { onSelectTab(AppTab.SOUND) }
            AppleTabItem(
                icon = ZeroDbIcons.PeqCurve,
                selectedIcon = ZeroDbIcons.PeqCurveFilled,
                label = "Equalizer",
                selected = activeTab == AppTab.EQUALIZER,
            ) { onSelectTab(AppTab.EQUALIZER) }
            AppleTabItem(
                icon = ZeroDbIcons.ProfilesHeadphone,
                selectedIcon = ZeroDbIcons.ProfilesHeadphoneFilled,
                label = "Profiles",
                selected = activeTab == AppTab.PROFILES,
            ) { onSelectTab(AppTab.PROFILES) }
        }
    }
}

@Composable
private fun AppleTabItem(
    icon: ImageVector,
    selectedIcon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val tint = if (selected) AppleColors.SystemBlue else AppleColors.LabelSecondary
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.65f),
        label = "tabScale",
    )

    Column(
        modifier = Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (!selected) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                },
            )
            .padding(horizontal = 28.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = if (selected) selectedIcon else icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier
                .size(23.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}
