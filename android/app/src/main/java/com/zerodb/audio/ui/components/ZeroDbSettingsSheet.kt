package com.zerodb.audio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerodb.audio.domain.model.AppThemeMode
import com.zerodb.audio.ui.icons.ZeroDbIcons
import com.zerodb.audio.ui.theme.AppleColors
import com.zerodb.audio.ui.theme.TabularNumberStyle

/**
 * Dedicated Settings Sheet keeping the main Sound Dashboard serene and hero-focused.
 * Groups Appearance (4 themes), Quick Controls, Audio Routing, Bluetooth Headroom, and SPL Calibration.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZeroDbSettingsSheet(
    themeMode: AppThemeMode,
    globalMixEnabled: Boolean,
    notificationControlsEnabled: Boolean,
    autoSwitchByDevice: Boolean,
    autoUnlockUsbOnPlug: Boolean,
    btAacHeadroomEnabled: Boolean,
    btAacHeadroomActive: Boolean,
    dacVrmsOverride: Float,
    iemSensitivityDbPerVrms: Float,
    digitalCeilingDb: Double,
    onDismiss: () -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleGlobalMix: (Boolean) -> Unit,
    onToggleNotificationControls: (Boolean) -> Unit,
    onToggleAutoSwitchByDevice: (Boolean) -> Unit,
    onToggleAutoUnlockUsbOnPlug: (Boolean) -> Unit,
    onToggleBtAacHeadroom: (Boolean) -> Unit,
    onSetDacVrmsOverride: (Float) -> Unit,
    onSetIemSensitivityDbPerVrms: (Float) -> Unit,
    onSelectCeilingDb: (Double) -> Unit,
    onAddPeqQuickTile: () -> Unit,
    onAddDacQuickTile: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AppleColors.SystemBackground,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            // Subtle centered Apple sheet grabber handle
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 10.dp)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(AppleColors.Separator),
            )
            // Sheet Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Settings",
                    color = AppleColors.LabelPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(AppleColors.TertiaryFill)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = ZeroDbIcons.Close,
                        contentDescription = "Close",
                        tint = AppleColors.LabelSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // 1. Appearance (Standard System / Light / Dark — Apple HIG & MD3 pattern)
            AppleSectionHeader("Appearance")
            AppleGroupedCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Theme", color = AppleColors.LabelPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(themeMode.label, color = AppleColors.LabelSecondary, fontSize = 14.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    val modes = AppThemeMode.entries
                    AppleSegmentedControl(
                        options = modes.map { it.label },
                        selectedIndex = modes.indexOf(themeMode).coerceAtLeast(0),
                        onSelect = { onSelectThemeMode(modes[it]) },
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // 2. Quick Controls & System Integration
            AppleSectionHeader("System Controls")
            AppleGroupedCard {
                AppleRow(
                    title = "Notification Shade Controls",
                    subtitle = "Toggle PEQ, cycle profiles & keep EQ alive in background",
                    trailing = {
                        AppleSwitch(
                            checked = notificationControlsEnabled,
                            onCheckedChange = onToggleNotificationControls,
                        )
                    },
                )
                AppleInsetDivider()
                AppleRow(
                    title = "Add PEQ Tile to Quick Settings",
                    subtitle = "One-tap EQ toggle in Android control center",
                    titleColor = AppleColors.SystemBlue,
                    onClick = onAddPeqQuickTile,
                )
                AppleInsetDivider()
                AppleRow(
                    title = "Add DAC 0 dB Tile to Quick Settings",
                    subtitle = "One-tap USB-C hardware gain unlock from shade",
                    titleColor = AppleColors.SystemBlue,
                    onClick = onAddDacQuickTile,
                )
            }

            Spacer(Modifier.height(20.dp))

            // 3. Audio Engine, Routing & Bluetooth
            AppleSectionHeader("Audio Engine & Routing")
            AppleGroupedCard {
                AppleRow(
                    title = "Global Mode (Tidal / All Apps)",
                    subtitle = "Attach EQ to streaming apps that do not broadcast sessions",
                    trailing = { AppleSwitch(checked = globalMixEnabled, onCheckedChange = onToggleGlobalMix) },
                )
                AppleInsetDivider()
                AppleRow(
                    title = "Auto-Switch Profile by Device",
                    subtitle = "Remember separate profiles for USB DAC, Bluetooth & Speaker",
                    trailing = { AppleSwitch(checked = autoSwitchByDevice, onCheckedChange = onToggleAutoSwitchByDevice) },
                )
                AppleInsetDivider()
                AppleRow(
                    title = "Auto-Apply DAC on Plug-In",
                    subtitle = "Automatically apply target hardware gain when DAC connects",
                    trailing = { AppleSwitch(checked = autoUnlockUsbOnPlug, onCheckedChange = onToggleAutoUnlockUsbOnPlug) },
                )
                AppleInsetDivider()
                AppleRow(
                    title = "Bluetooth AAC Headroom (-2 dB)",
                    subtitle = if (btAacHeadroomActive) "Active · Prevents AirPods Max AAC clipping" else "Applies -2.0 dB safety margin on Bluetooth",
                    trailing = { AppleSwitch(checked = btAacHeadroomEnabled, onCheckedChange = onToggleBtAacHeadroom) },
                )
                AppleInsetDivider()
                AppleRow(
                    title = "Bluetooth Codec & Device Settings",
                    subtitle = "Disable AAC on AirPods Max if you hear crackling",
                    titleColor = AppleColors.SystemBlue,
                    onClick = onOpenBluetoothSettings,
                )
            }

            Spacer(Modifier.height(20.dp))

            // 4. SPL Calibration & Hearing Protection
            AppleSectionHeader("SPL Calibration & Protection")
            AppleGroupedCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("DAC Output Voltage", color = AppleColors.LabelPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = if (dacVrmsOverride < 0.05f) "Auto" else "${"%.1f".format(dacVrmsOverride)} Vrms",
                            style = TabularNumberStyle.copy(color = AppleColors.LabelSecondary, fontSize = 14.sp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    val vrmsOptions = listOf(0.0f, 0.5f, 1.0f, 2.0f, 4.0f)
                    val vrmsIdx = vrmsOptions.indexOfFirst { kotlin.math.abs(it - dacVrmsOverride) < 0.05f }.coerceAtLeast(0)
                    AppleSegmentedControl(
                        options = listOf("Auto", "0.5V", "1.0V", "2.0V", "4.0V"),
                        selectedIndex = vrmsIdx,
                        onSelect = { onSetDacVrmsOverride(vrmsOptions[it]) },
                    )
                }
                AppleInsetDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("IEM Sensitivity", color = AppleColors.LabelPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text("Used for real-time dB SPL estimate", color = AppleColors.LabelSecondary, fontSize = 12.sp)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(AppleColors.TertiaryFill)
                                .clickable { onSetIemSensitivityDbPerVrms(iemSensitivityDbPerVrms - 1f) }
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                        ) { Text("−", color = AppleColors.LabelPrimary, fontSize = 15.sp) }
                        Text(
                            text = "${"%.0f".format(iemSensitivityDbPerVrms)} dB/V",
                            style = TabularNumberStyle.copy(color = AppleColors.LabelPrimary, fontSize = 14.sp),
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(AppleColors.TertiaryFill)
                                .clickable { onSetIemSensitivityDbPerVrms(iemSensitivityDbPerVrms + 1f) }
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                        ) { Text("+", color = AppleColors.LabelPrimary, fontSize = 15.sp) }
                    }
                }
                AppleInsetDivider()
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Output Limiter Ceiling", color = AppleColors.LabelPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = if (digitalCeilingDb == 0.0) "Off" else "${digitalCeilingDb.toInt()} dB",
                            style = TabularNumberStyle.copy(color = AppleColors.LabelSecondary, fontSize = 14.sp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    val ceilingValues = listOf(0.0, -3.0, -6.0, -12.0)
                    val selectedIdx = ceilingValues.indexOfFirst { it == digitalCeilingDb }.coerceAtLeast(0)
                    AppleSegmentedControl(
                        options = listOf("Off", "-3 dB", "-6 dB", "-12 dB"),
                        selectedIndex = selectedIdx,
                        onSelect = { onSelectCeilingDb(ceilingValues[it]) },
                    )
                }
                AppleInsetDivider()
                AppleRow(
                    title = "Anti-Blast Volume Guard",
                    subtitle = "Caps media volume <= 25% before raising DAC gain",
                    valueText = "Active",
                    valueColor = AppleColors.SystemGreen,
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
