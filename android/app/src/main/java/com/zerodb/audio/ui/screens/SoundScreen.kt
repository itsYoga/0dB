package com.zerodb.audio.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerodb.audio.domain.model.AppThemeMode
import com.zerodb.audio.domain.model.OutputDeviceKind
import com.zerodb.audio.domain.model.SplEstimate
import com.zerodb.audio.domain.model.SplSafetyTier
import com.zerodb.audio.domain.model.SystemEqStatus
import com.zerodb.audio.presentation.NowPlayingUi
import com.zerodb.audio.ui.components.AppleGroupedCard
import com.zerodb.audio.ui.components.AppleInsetDivider
import com.zerodb.audio.ui.components.AppleRow
import com.zerodb.audio.ui.components.AppleSectionFooter
import com.zerodb.audio.ui.components.AppleSectionHeader
import com.zerodb.audio.ui.components.AppleSegmentedControl
import com.zerodb.audio.ui.components.AppleSwitch
import com.zerodb.audio.ui.icons.ZeroDbIcons
import com.zerodb.audio.ui.theme.AppleColors
import com.zerodb.audio.ui.theme.TabularNumberStyle
import kotlinx.coroutines.delay

/**
 * Primary Dashboard — Refined Obsidian + Studio Amber palette with strict Apple HIG 16dp geometry.
 * Displays live Spotify / TIDAL / Apple Music Now Playing, system-wide PEQ, and USB-C DAC 0 dB unlock.
 */
@Composable
fun SoundScreen(
    themeMode: AppThemeMode,
    hasNotificationAccess: Boolean,
    nowPlaying: NowPlayingUi?,
    peqEnabled: Boolean,
    globalMixEnabled: Boolean,
    notificationControlsEnabled: Boolean,
    autoSwitchByDevice: Boolean,
    autoUnlockUsbOnPlug: Boolean,
    btAacHeadroomEnabled: Boolean,
    btAacHeadroomActive: Boolean,
    activeOutputDeviceName: String,
    activeOutputDeviceKind: OutputDeviceKind,
    isCurrentProfileBoundToDevice: Boolean,
    splEstimate: SplEstimate?,
    dacVrmsOverride: Float,
    iemSensitivityDbPerVrms: Float,
    activeProfileName: String,
    autoPreampDb: Double,
    eqStatus: SystemEqStatus,
    usbConnected: Boolean,
    usbDeviceName: String,
    usbDeviceVariantBadge: String?,
    usbStatusDetail: String,
    dacUnlockedZeroDb: Boolean,
    dacTargetGainDb: Float,
    digitalCeilingDb: Double,
    onOpenNotificationAccessSettings: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaPrev: () -> Unit,
    onTogglePeqEnabled: (Boolean) -> Unit,
    onToggleGlobalMix: (Boolean) -> Unit,
    onToggleNotificationControls: (Boolean) -> Unit,
    onToggleAutoSwitchByDevice: (Boolean) -> Unit,
    onToggleAutoUnlockUsbOnPlug: (Boolean) -> Unit,
    onToggleBtAacHeadroom: (Boolean) -> Unit,
    onSetDacVrmsOverride: (Float) -> Unit,
    onSetIemSensitivityDbPerVrms: (Float) -> Unit,
    onBindProfileToDevice: () -> Unit,
    onClearProfileBinding: () -> Unit,
    onSetDacTargetGainDb: (Float) -> Unit,
    onAddPeqQuickTile: () -> Unit,
    onAddDacQuickTile: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onUnlockZeroDb: () -> Unit,
    onRescanUsb: () -> Unit,
    onSelectCeilingDb: (Double) -> Unit,
) {
    var showDisclosureDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppleColors.SystemBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, top = 4.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "0dB",
                style = MaterialTheme.typography.displaySmall,
            )
            // Subtle one-tap theme pill in top-right header
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(AppleColors.SecondarySurface)
                    .clickable {
                        val all = AppThemeMode.entries
                        val next = all[(all.indexOf(themeMode) + 1) % all.size]
                        onSelectThemeMode(next)
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = themeMode.label,
                    color = AppleColors.SystemBlue,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // 0. Live Streaming Now Playing Card (Spotify / TIDAL / Apple Music)
        AppleSectionHeader("Now Playing")
        AppleGroupedCard {
            if (!hasNotificationAccess) {
                AppleRow(
                    title = "Connect Spotify / TIDAL Display",
                    subtitle = "Show active song, album art, and playback controls here",
                    titleColor = AppleColors.SystemBlue,
                    onClick = { showDisclosureDialog = true },
                )
            } else if (nowPlaying == null) {
                AppleRow(
                    title = "No Active Playback",
                    subtitle = "Start playing on Spotify, TIDAL, or Apple Music",
                )
            } else {
                // Smooth local progress interpolation (zero IPC overhead)
                var livePosMs by remember(nowPlaying) { mutableLongStateOf(nowPlaying.positionMs) }
                LaunchedEffect(nowPlaying) {
                    while (true) {
                        val elapsed = (SystemClock.elapsedRealtime() - nowPlaying.positionUpdatedAtElapsedMs).coerceAtLeast(0L)
                        val est = if (nowPlaying.isPlaying) {
                            (nowPlaying.positionMs + (elapsed * nowPlaying.playbackSpeed).toLong())
                                .coerceIn(0L, nowPlaying.durationMs.coerceAtLeast(1L))
                        } else {
                            nowPlaying.positionMs
                        }
                        livePosMs = est
                        if (!nowPlaying.isPlaying) break
                        delay(250L)
                    }
                }

                val tintStart = nowPlaying.ambientTint?.copy(
                    alpha = if (AppleColors.IsLight) 0.11f else 0.24f,
                ) ?: AppleColors.SecondarySurface

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(tintStart, AppleColors.SecondarySurface),
                            ),
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AppleColors.TertiaryFill),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (nowPlaying.artwork != null) {
                                Image(
                                    bitmap = nowPlaying.artwork,
                                    contentDescription = "Album Art",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = ZeroDbIcons.Library,
                                    contentDescription = null,
                                    tint = AppleColors.LabelSecondary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = nowPlaying.appName.uppercase(),
                                color = AppleColors.SystemBlue,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp,
                            )
                            Text(
                                text = nowPlaying.title,
                                color = AppleColors.LabelPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (nowPlaying.artist.isNotBlank()) {
                                Text(
                                    text = nowPlaying.artist,
                                    color = AppleColors.LabelSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onMediaPrev, modifier = Modifier.size(34.dp)) {
                                Icon(ZeroDbIcons.SkipPrevious, contentDescription = "Prev", tint = AppleColors.LabelSecondary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = onMediaPlayPause, modifier = Modifier.size(38.dp)) {
                                Icon(
                                    imageVector = if (nowPlaying.isPlaying) ZeroDbIcons.Pause else ZeroDbIcons.Play,
                                    contentDescription = "Play/Pause",
                                    tint = AppleColors.LabelPrimary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            IconButton(onClick = onMediaNext, modifier = Modifier.size(34.dp)) {
                                Icon(ZeroDbIcons.SkipNext, contentDescription = "Next", tint = AppleColors.LabelSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    // Live thin progress bar & tabular timestamps
                    if (nowPlaying.durationMs > 0L) {
                        val frac = (livePosMs.toFloat() / nowPlaying.durationMs.toFloat()).coerceIn(0f, 1f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(AppleColors.TertiaryFill),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(frac)
                                        .height(2.5.dp)
                                        .background(AppleColors.SystemBlue),
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = formatDurationMs(livePosMs),
                                    style = TabularNumberStyle.copy(fontSize = 10.sp, color = AppleColors.LabelTertiary),
                                )
                                Text(
                                    text = formatDurationMs(nowPlaying.durationMs),
                                    style = TabularNumberStyle.copy(fontSize = 10.sp, color = AppleColors.LabelTertiary),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // 1. Streaming Audio & PEQ Section
        AppleSectionHeader("Audio Engine")
        AppleGroupedCard {
            AppleRow(
                title = "Parametric EQ",
                subtitle = eqStatus.detailText,
                trailing = { AppleSwitch(checked = peqEnabled, onCheckedChange = onTogglePeqEnabled) },
            )
            AppleInsetDivider()
            AppleRow(
                title = "Headphone Profile",
                valueText = "$activeProfileName  ›",
                onClick = onOpenProfiles,
            )
            AppleInsetDivider()
            AppleRow(
                title = "Auto Preamp",
                valueText = "${"%.1f".format(autoPreampDb)} dB  ›",
                onClick = onOpenEqualizer,
            )
            AppleInsetDivider()
            AppleRow(
                title = "Global Mode (Tidal / All Apps)",
                subtitle = "Process audio apps that do not broadcast sessions",
                trailing = { AppleSwitch(checked = globalMixEnabled, onCheckedChange = onToggleGlobalMix) },
            )
        }
        AppleSectionFooter("Works seamlessly with Spotify, TIDAL, Apple Music, and YouTube Music.")

        Spacer(Modifier.height(22.dp))

        // 2. USB-C DAC Hardware Gain Section
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppleSectionHeader("USB-C DAC")
            IconButton(onClick = onRescanUsb, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = ZeroDbIcons.Refresh,
                    contentDescription = "Rescan USB DAC",
                    tint = AppleColors.SystemBlue,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        AppleGroupedCard {
            AppleRow(
                title = usbDeviceName,
                subtitle = usbStatusDetail,
                trailing = {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (dacUnlockedZeroDb) AppleColors.SystemGreen else AppleColors.LabelTertiary),
                    )
                },
            )
            if (usbDeviceVariantBadge != null) {
                AppleInsetDivider()
                AppleRow(
                    title = "Hardware ID",
                    valueText = usbDeviceVariantBadge,
                )
            }
            if (usbConnected) {
                AppleInsetDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Hardware Gain Target", color = AppleColors.LabelPrimary, fontSize = 15.sp)
                        Text(
                            text = "${"%.1f".format(dacTargetGainDb)} dB",
                            style = TabularNumberStyle.copy(color = AppleColors.SystemBlue, fontSize = 15.sp),
                        )
                    }
                    Slider(
                        value = dacTargetGainDb,
                        onValueChange = { raw ->
                            val snapped = kotlin.math.round(raw).coerceIn(-30f, 0f)
                            onSetDacTargetGainDb(snapped)
                        },
                        valueRange = -30f..0f,
                        colors = SliderDefaults.colors(
                            thumbColor = AppleColors.SystemBlue,
                            activeTrackColor = AppleColors.SystemBlue,
                            inactiveTrackColor = AppleColors.TertiaryFill,
                        ),
                        modifier = Modifier.height(30.dp),
                    )
                }
            }
            AppleInsetDivider()
            AppleRow(
                title = if (dacTargetGainDb == 0.0f) {
                    if (dacUnlockedZeroDb) "Re-apply 0.0 dB Hardware Gain" else "Unlock Hardware Volume to 0 dB"
                } else {
                    "Apply ${"%.1f".format(dacTargetGainDb)} dB Hardware Gain"
                },
                titleColor = AppleColors.SystemBlue,
                onClick = onUnlockZeroDb,
            )
            AppleInsetDivider()
            AppleRow(
                title = "Auto-Apply on USB Plug-In",
                subtitle = "Automatically apply target gain when authorized DAC attaches",
                trailing = {
                    AppleSwitch(
                        checked = autoUnlockUsbOnPlug,
                        onCheckedChange = onToggleAutoUnlockUsbOnPlug,
                    )
                },
            )
        }
        AppleSectionFooter("Adjusts the DAC's internal UAC hardware volume register (-30 dB to 0.0 dB) and restores the Android USB audio driver cleanly.")

        Spacer(Modifier.height(22.dp))

        // 2b. Per-Device Routing & Auto-Switch
        AppleSectionHeader("Output Device Auto-Switch")
        AppleGroupedCard {
            AppleRow(
                title = "Active Output",
                valueText = activeOutputDeviceName,
            )
            AppleInsetDivider()
            AppleRow(
                title = "Auto-Switch Profile by Device",
                subtitle = "Remember separate PEQ profiles for USB DAC, Bluetooth & Speaker",
                trailing = {
                    AppleSwitch(
                        checked = autoSwitchByDevice,
                        onCheckedChange = onToggleAutoSwitchByDevice,
                    )
                },
            )
            AppleInsetDivider()
            AppleRow(
                title = if (isCurrentProfileBoundToDevice) {
                    "Linked to $activeOutputDeviceName"
                } else {
                    "Remember Profile for $activeOutputDeviceName"
                },
                subtitle = if (isCurrentProfileBoundToDevice) {
                    "$activeProfileName · Tap to unlink"
                } else {
                    "Auto-apply $activeProfileName on this output"
                },
                titleColor = if (isCurrentProfileBoundToDevice) AppleColors.SystemGreen else AppleColors.SystemBlue,
                onClick = if (isCurrentProfileBoundToDevice) onClearProfileBinding else onBindProfileToDevice,
            )
            AppleInsetDivider()
            AppleRow(
                title = "Bluetooth AAC Headroom (-2 dB)",
                subtitle = if (btAacHeadroomActive) {
                    "Active · Prevents AirPods Max / Android AAC clipping"
                } else {
                    "Auto-applies -2.0 dB margin on Bluetooth audio"
                },
                trailing = {
                    AppleSwitch(
                        checked = btAacHeadroomEnabled,
                        onCheckedChange = onToggleBtAacHeadroom,
                    )
                },
            )
            if (activeOutputDeviceKind == OutputDeviceKind.BLUETOOTH) {
                AppleInsetDivider()
                AppleRow(
                    title = "Bluetooth Codec & Settings",
                    subtitle = "AirPods Max AAC crackle? Disable AAC or A2DP offload",
                    titleColor = AppleColors.SystemBlue,
                    valueText = "Open  ›",
                    valueColor = AppleColors.SystemBlue,
                    onClick = onOpenBluetoothSettings,
                )
            }
        }
        AppleSectionFooter("Automatically restores your preferred PEQ curve whenever you plug in your USB-C DAC or connect Bluetooth headphones.")

        Spacer(Modifier.height(22.dp))

        // 3. Real-Time Calibrated dB SPL Meter & Hearing Protection
        AppleSectionHeader("Live dB SPL & Hearing Protection")
        AppleGroupedCard {
            if (splEstimate != null) {
                val tierColor = when (splEstimate.tier) {
                    SplSafetyTier.SAFE -> AppleColors.SystemGreen
                    SplSafetyTier.MODERATE -> AppleColors.SystemBlue
                    SplSafetyTier.HIGH_RISK -> AppleColors.SystemRed
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column {
                            Text("Estimated Listening Level", color = AppleColors.LabelSecondary, fontSize = 12.sp)
                            Text(
                                text = "${"%.0f".format(splEstimate.listeningSplDb)} dB SPL",
                                style = TabularNumberStyle.copy(
                                    color = tierColor,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = splEstimate.safeDurationLabel,
                                color = tierColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Peak ${"%.0f".format(splEstimate.peakSplDb)} dB · ${"%.1f".format(splEstimate.dacVrms)} Vrms",
                                style = TabularNumberStyle.copy(color = AppleColors.LabelTertiary, fontSize = 11.sp),
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // DAC Vrms Calibration Selector (Auto / 0.5V / 1.0V / 2.0V / 4.0V)
                    val vrmsOptions = listOf(0.0f, 0.5f, 1.0f, 2.0f, 4.0f)
                    val vrmsIdx = vrmsOptions.indexOfFirst { kotlin.math.abs(it - dacVrmsOverride) < 0.05f }.coerceAtLeast(0)
                    AppleSegmentedControl(
                        options = listOf("Auto", "0.5V", "1.0V", "2.0V", "4.0V"),
                        selectedIndex = vrmsIdx,
                        onSelect = { onSetDacVrmsOverride(vrmsOptions[it]) },
                    )

                    Spacer(Modifier.height(10.dp))

                    // IEM / Headphone Sensitivity Calibration Stepper (dB/Vrms)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("IEM Sensitivity", color = AppleColors.LabelSecondary, fontSize = 13.sp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(AppleColors.TertiaryFill)
                                    .clickable { onSetIemSensitivityDbPerVrms(iemSensitivityDbPerVrms - 1f) }
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                            ) { Text("−", color = AppleColors.LabelPrimary, fontSize = 14.sp) }
                            Text(
                                text = "${"%.0f".format(iemSensitivityDbPerVrms)} dB/V",
                                style = TabularNumberStyle.copy(color = AppleColors.LabelPrimary, fontSize = 13.sp),
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(AppleColors.TertiaryFill)
                                    .clickable { onSetIemSensitivityDbPerVrms(iemSensitivityDbPerVrms + 1f) }
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                            ) { Text("+", color = AppleColors.LabelPrimary, fontSize = 14.sp) }
                        }
                    }
                }
                AppleInsetDivider()
            }
            AppleRow(
                title = "Anti-Blast Volume Guard",
                subtitle = "Automatically lowers media volume <= 25% before unlocking DAC",
                valueText = "Active",
                valueColor = AppleColors.SystemGreen,
            )
            AppleInsetDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Output Limiter Ceiling", color = AppleColors.LabelPrimary, fontSize = 15.sp)
                    Text(
                        text = if (digitalCeilingDb == 0.0) "Off" else "${digitalCeilingDb.toInt()} dB",
                        color = AppleColors.LabelSecondary,
                        fontSize = 14.sp,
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
        }
        AppleSectionFooter("Recommended -6 dB for high-sensitivity in-ear monitors on 1.0 Vrms USB-C adapters.")

        Spacer(Modifier.height(22.dp))

        // 4. Quick Settings Panel & Notification Shade Controls
        AppleSectionHeader("Quick Controls")
        AppleGroupedCard {
            AppleRow(
                title = "Notification Shade Controls",
                subtitle = "Toggle PEQ, cycle profiles, & keep EQ alive in background",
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
                subtitle = "One-tap EQ switch in Samsung / Android control panel",
                titleColor = AppleColors.SystemBlue,
                onClick = onAddPeqQuickTile,
            )
            AppleInsetDivider()
            AppleRow(
                title = "Add DAC 0 dB Tile to Quick Settings",
                subtitle = "One-tap USB-C DAC hardware gain unlock from shade",
                titleColor = AppleColors.SystemBlue,
                onClick = onAddDacQuickTile,
            )
        }
        AppleSectionFooter("All controls stay synchronized across this app, Quick Settings tiles, notification shade, and your home screen widget.")

        Spacer(Modifier.height(22.dp))

        // 5. Appearance & Studio Themes
        AppleSectionHeader("Appearance")
        AppleGroupedCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Theme", color = AppleColors.LabelPrimary, fontSize = 15.sp)
                    Text(themeMode.label, color = AppleColors.LabelSecondary, fontSize = 14.sp)
                }
                Spacer(Modifier.height(10.dp))
                val modes = AppThemeMode.entries
                AppleSegmentedControl(
                    options = modes.map { it.label },
                    selectedIndex = modes.indexOf(themeMode).coerceAtLeast(0),
                    onSelect = { onSelectThemeMode(modes[it]) },
                )
            }
        }
        AppleSectionFooter("Switch between Daylight (Pure White), Paper (Warm Studio), Mono (High-Contrast), and Dark themes anytime.")

        Spacer(Modifier.height(24.dp))
    }

    // Play Store Compliant Prominent Disclosure before redirecting to Notification Access Settings
    if (showDisclosureDialog) {
        AlertDialog(
            onDismissRequest = { showDisclosureDialog = false },
            containerColor = AppleColors.SecondarySurface,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Now Playing Media Access", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    "0dB uses Android Notification Access strictly to read active MediaSession metadata (track title, artist, album art) from Spotify, TIDAL, and other music apps so you can view and control playback here. 0dB never reads messages or transmits any data.",
                    color = AppleColors.LabelSecondary,
                    fontSize = 14.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDisclosureDialog = false
                    onOpenNotificationAccessSettings()
                }) { Text("Open Settings", color = AppleColors.SystemBlue, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showDisclosureDialog = false }) {
                    Text("Cancel", color = AppleColors.LabelSecondary)
                }
            },
        )
    }
}

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).toInt().coerceAtLeast(0)
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}
