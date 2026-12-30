package com.zerodb.audio.ui.screens

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.zerodb.audio.ui.components.AppleSectionHeader
import com.zerodb.audio.ui.components.AppleSwitch
import com.zerodb.audio.ui.components.LiveSplBar
import com.zerodb.audio.ui.components.MiniPeqSparkline
import com.zerodb.audio.ui.components.StudioBentoCard
import com.zerodb.audio.ui.components.StudioIconBadge
import com.zerodb.audio.ui.components.StudioPrimaryButton
import com.zerodb.audio.ui.components.StudioSlider
import com.zerodb.audio.ui.components.ZeroDbSettingsSheet
import com.zerodb.audio.ui.icons.ZeroDbIcons
import com.zerodb.audio.ui.peq.PeqBandUi
import com.zerodb.audio.ui.theme.AppleColors
import com.zerodb.audio.ui.theme.TabularNumberStyle
import kotlinx.coroutines.delay

/**
 * HCI-Engineered Flagship Home Dashboard:
 * - Ergonomic 44dp+ header actions with live theme-swatch affordance
 * - Hero Now Playing card with offline artwork & ambient tint
 * - Pre-attentive Bento tiles (Live PEQ Sparkline + Calibrated dB SPL Gauge Bar + clear tap cues)
 * - Context-aware USB-C DAC hardware card (calm Standby scan vs. active 0 dB Unlock CTA)
 * - One-tap Headphone Profile & Auto-Routing card
 */
@Composable
fun SoundScreen(
    themeMode: AppThemeMode,
    hasNotificationAccess: Boolean,
    nowPlaying: NowPlayingUi?,
    peqEnabled: Boolean,
    peqBands: List<PeqBandUi>,
    macroTiltDbPerOct: Float,
    macroBassShelfDb: Float,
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
    var showSettingsSheet by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppleColors.SystemBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        // 0. Flagship Minimal Header: 0dB + Live Output Indicator + Ergonomic Theme & Settings Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 2.dp, top = 4.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "0dB",
                    style = MaterialTheme.typography.displaySmall,
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                if (activeOutputDeviceKind == OutputDeviceKind.USB_DAC || activeOutputDeviceKind == OutputDeviceKind.BLUETOOTH) {
                                    AppleColors.SystemGreen
                                } else {
                                    AppleColors.LabelTertiary
                                },
                            ),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = activeOutputDeviceName,
                        color = AppleColors.LabelSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Interactive Theme Switcher Pill with live accent swatch affordance (min 40dp height)
                Row(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(CircleShape)
                        .background(AppleColors.SecondarySurface)
                        .border(0.5.dp, AppleColors.CardBorder, CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val all = AppThemeMode.entries
                            onSelectThemeMode(all[(all.indexOf(themeMode) + 1) % all.size])
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(AppleColors.SystemBlue),
                    )
                    Text(
                        text = themeMode.label,
                        color = AppleColors.LabelPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                // 40dp Ergonomic Settings Gear Button
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(AppleColors.SecondarySurface)
                        .border(0.5.dp, AppleColors.CardBorder, CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showSettingsSheet = true
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = ZeroDbIcons.StudioGear,
                        contentDescription = "Settings",
                        tint = AppleColors.LabelPrimary,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }

        // 1. Hero Now Playing Card (Spotify / TIDAL / Apple Music)
        AppleGroupedCard {
            if (!hasNotificationAccess) {
                AppleRow(
                    title = "Now Playing",
                    subtitle = "Connect Spotify, TIDAL or Apple Music artwork & controls",
                    leadingIcon = ZeroDbIcons.NowPlayingDisc,
                    leadingTint = AppleColors.SystemBlue,
                    onClick = { showDisclosureDialog = true },
                    trailing = {
                        Icon(
                            imageVector = ZeroDbIcons.ChevronRight,
                            contentDescription = null,
                            tint = AppleColors.LabelTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            } else if (nowPlaying == null) {
                AppleRow(
                    title = "Ready to Listen",
                    subtitle = "Play any track on Spotify, TIDAL, or Apple Music",
                    leadingIcon = ZeroDbIcons.NowPlayingDisc,
                    leadingTint = AppleColors.LabelSecondary,
                )
            } else {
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
                        )
                        .padding(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(12.dp))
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
                                    imageVector = ZeroDbIcons.NowPlayingDisc,
                                    contentDescription = null,
                                    tint = AppleColors.LabelSecondary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }

                        Spacer(Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = nowPlaying.appName.uppercase(),
                                color = AppleColors.SystemBlue,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                            )
                            Text(
                                text = nowPlaying.title,
                                color = AppleColors.LabelPrimary,
                                fontSize = 15.5.sp,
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
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onMediaPrev()
                                },
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(ZeroDbIcons.SkipPrevious, contentDescription = "Prev", tint = AppleColors.LabelSecondary, modifier = Modifier.size(18.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(AppleColors.SystemBlue)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onMediaPlayPause()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (nowPlaying.isPlaying) ZeroDbIcons.Pause else ZeroDbIcons.Play,
                                    contentDescription = "Play/Pause",
                                    tint = AppleColors.OnAccent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onMediaNext()
                                },
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(ZeroDbIcons.SkipNext, contentDescription = "Next", tint = AppleColors.LabelSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    if (nowPlaying.durationMs > 0L) {
                        Spacer(Modifier.height(12.dp))
                        val frac = (livePosMs.toFloat() / nowPlaying.durationMs.toFloat()).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(AppleColors.TertiaryFill),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(AppleColors.SystemBlue),
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = formatDurationMs(livePosMs),
                                style = TabularNumberStyle.copy(fontSize = 10.5.sp, color = AppleColors.LabelTertiary),
                            )
                            Text(
                                text = formatDurationMs(nowPlaying.durationMs),
                                style = TabularNumberStyle.copy(fontSize = 10.5.sp, color = AppleColors.LabelTertiary),
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 2. Two-Column Flagship Bento Dashboard (Live PEQ Sparkline + Calibrated dB SPL Gauge)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Left Bento Tile: Parametric EQ with Live Mini Curve + explicit "Edit ›" affordance
            StudioBentoCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                onClick = onOpenEqualizer,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "PEQ",
                        color = AppleColors.LabelTertiary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                    AppleSwitch(checked = peqEnabled, onCheckedChange = onTogglePeqEnabled)
                }

                Spacer(Modifier.height(10.dp))

                MiniPeqSparkline(
                    bands = peqBands,
                    enabled = peqEnabled,
                    macroTiltDbPerOct = macroTiltDbPerOct.toDouble(),
                    macroBassShelfDb = macroBassShelfDb.toDouble(),
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = activeProfileName,
                    color = AppleColors.LabelPrimary,
                    fontSize = 13.5.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (peqEnabled) "${"%.1f".format(autoPreampDb)} dB" else "Bypassed",
                        style = TabularNumberStyle.copy(color = AppleColors.LabelSecondary, fontSize = 12.sp),
                        maxLines = 1,
                    )
                    Text(
                        text = "Edit ›",
                        color = AppleColors.SystemBlue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Right Bento Tile: Live Calibrated dB SPL Meter + Pre-Attentive Gauge Bar
            val spl = splEstimate
            val tierColor = when (spl?.tier) {
                SplSafetyTier.SAFE -> AppleColors.SystemGreen
                SplSafetyTier.MODERATE -> AppleColors.SystemOrange
                SplSafetyTier.HIGH_RISK -> AppleColors.SystemRed
                null -> AppleColors.LabelSecondary
            }

            StudioBentoCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                onClick = { showSettingsSheet = true },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "LIVE SPL",
                        color = AppleColors.LabelTertiary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(tierColor),
                    )
                }

                Spacer(Modifier.height(6.dp))

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = spl?.let { "${"%.0f".format(it.listeningSplDb)}" } ?: "--",
                        style = TabularNumberStyle.copy(
                            color = AppleColors.LabelPrimary,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-1).sp,
                        ),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "dB",
                        color = AppleColors.LabelSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }

                Spacer(Modifier.height(8.dp))

                LiveSplBar(
                    splDb = spl?.listeningSplDb,
                    tierColor = tierColor,
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = spl?.safeDurationLabel ?: "Calibrating…",
                    color = tierColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = spl?.let { "${"%.1f".format(it.dacVrms)}V · ${"%.0f".format(it.sensitivityDbPerVrms)}" } ?: "",
                        style = TabularNumberStyle.copy(color = AppleColors.LabelTertiary, fontSize = 11.sp),
                        maxLines = 1,
                    )
                    Text(
                        text = "Calibrate ›",
                        color = AppleColors.SystemBlue,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // 3. Context-Aware USB-C DAC Hardware Stage Card
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppleSectionHeader("USB-C DAC Hardware")
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRescanUsb()
                },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = ZeroDbIcons.Refresh,
                    contentDescription = "Rescan USB DAC",
                    tint = AppleColors.SystemBlue,
                    modifier = Modifier.size(17.dp),
                )
            }
        }

        AppleGroupedCard {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StudioIconBadge(
                        icon = ZeroDbIcons.UsbDac,
                        tint = when {
                            dacUnlockedZeroDb -> AppleColors.SystemGreen
                            usbConnected -> AppleColors.SystemBlue
                            else -> AppleColors.LabelSecondary
                        },
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = usbDeviceName,
                            color = AppleColors.LabelPrimary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = usbDeviceVariantBadge ?: usbStatusDetail,
                            color = AppleColors.LabelSecondary,
                            fontSize = 12.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                when {
                                    dacUnlockedZeroDb -> AppleColors.SystemGreen.copy(alpha = 0.14f)
                                    usbConnected -> AppleColors.SystemBlue.copy(alpha = 0.12f)
                                    else -> AppleColors.TertiaryFill
                                },
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = when {
                                dacUnlockedZeroDb -> "0 dB"
                                usbConnected -> "Ready"
                                else -> "Standby"
                            },
                            color = when {
                                dacUnlockedZeroDb -> AppleColors.SystemGreen
                                usbConnected -> AppleColors.SystemBlue
                                else -> AppleColors.LabelSecondary
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                if (usbDeviceVariantBadge != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = usbStatusDetail,
                        color = AppleColors.LabelSecondary,
                        fontSize = 12.5.sp,
                    )
                }

                // Smoothly reveal hardware gain slider only when a USB DAC is physically attached
                AnimatedVisibility(
                    visible = usbConnected,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column {
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Hardware Gain Target", color = AppleColors.LabelSecondary, fontSize = 13.sp)
                            Text(
                                text = "${"%.1f".format(dacTargetGainDb)} dB",
                                style = TabularNumberStyle.copy(
                                    color = AppleColors.SystemBlue,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        StudioSlider(
                            value = dacTargetGainDb,
                            onValueChange = { raw ->
                                onSetDacTargetGainDb(kotlin.math.round(raw).coerceIn(-30f, 0f))
                            },
                            valueRange = -30f..0f,
                            centerZero = false,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Nielsen Error Prevention: calm tonal Scan CTA when unplugged; vibrant Primary Unlock CTA when DAC is connected
                StudioPrimaryButton(
                    text = when {
                        !usbConnected -> "Scan for USB-C DAC"
                        dacTargetGainDb != 0.0f -> "Apply ${"%.1f".format(dacTargetGainDb)} dB Hardware Gain"
                        dacUnlockedZeroDb -> "Re-apply 0.0 dB Hardware Gain"
                        else -> "Unlock Hardware Volume to 0 dB"
                    },
                    icon = if (usbConnected) ZeroDbIcons.GainUnlock else ZeroDbIcons.Refresh,
                    containerColor = when {
                        !usbConnected -> AppleColors.TertiaryFill
                        dacUnlockedZeroDb -> AppleColors.TertiaryFill
                        else -> AppleColors.SystemBlue
                    },
                    contentColor = when {
                        !usbConnected -> AppleColors.LabelPrimary
                        dacUnlockedZeroDb -> AppleColors.LabelPrimary
                        else -> AppleColors.OnAccent
                    },
                    onClick = if (usbConnected) onUnlockZeroDb else onRescanUsb,
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // 4. Compact Headphone Profile & Active Device Routing Card
        AppleSectionHeader("Headphone & Output")
        AppleGroupedCard {
            AppleRow(
                title = activeProfileName,
                subtitle = eqStatus.detailText,
                leadingIcon = if (activeOutputDeviceKind == OutputDeviceKind.BLUETOOTH) ZeroDbIcons.WirelessAudio else ZeroDbIcons.IemMonitor,
                leadingTint = AppleColors.SystemBlue,
                onClick = onOpenProfiles,
                trailing = {
                    Icon(
                        imageVector = ZeroDbIcons.ChevronRight,
                        contentDescription = null,
                        tint = AppleColors.LabelTertiary,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
            AppleInsetDivider()
            AppleRow(
                title = if (isCurrentProfileBoundToDevice) {
                    "Auto-Linked to $activeOutputDeviceName"
                } else {
                    "Remember for $activeOutputDeviceName"
                },
                subtitle = if (isCurrentProfileBoundToDevice) {
                    "Tap to unlink automatic profile switching"
                } else {
                    "Automatically apply this profile when connected"
                },
                titleColor = if (isCurrentProfileBoundToDevice) AppleColors.SystemGreen else AppleColors.SystemBlue,
                onClick = if (isCurrentProfileBoundToDevice) onClearProfileBinding else onBindProfileToDevice,
            )
            if (activeOutputDeviceKind == OutputDeviceKind.BLUETOOTH) {
                AppleInsetDivider()
                AppleRow(
                    title = "Bluetooth Codec & Settings",
                    subtitle = if (btAacHeadroomActive) "AAC -2.0 dB headroom active · Tap for codec settings" else "Tap to disable AAC if AirPods Max crackles",
                    titleColor = AppleColors.SystemBlue,
                    onClick = onOpenBluetoothSettings,
                    trailing = {
                        Icon(
                            imageVector = ZeroDbIcons.ChevronRight,
                            contentDescription = null,
                            tint = AppleColors.LabelTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showSettingsSheet) {
        ZeroDbSettingsSheet(
            themeMode = themeMode,
            globalMixEnabled = globalMixEnabled,
            notificationControlsEnabled = notificationControlsEnabled,
            autoSwitchByDevice = autoSwitchByDevice,
            autoUnlockUsbOnPlug = autoUnlockUsbOnPlug,
            btAacHeadroomEnabled = btAacHeadroomEnabled,
            btAacHeadroomActive = btAacHeadroomActive,
            dacVrmsOverride = dacVrmsOverride,
            iemSensitivityDbPerVrms = iemSensitivityDbPerVrms,
            digitalCeilingDb = digitalCeilingDb,
            onDismiss = { showSettingsSheet = false },
            onSelectThemeMode = onSelectThemeMode,
            onToggleGlobalMix = onToggleGlobalMix,
            onToggleNotificationControls = onToggleNotificationControls,
            onToggleAutoSwitchByDevice = onToggleAutoSwitchByDevice,
            onToggleAutoUnlockUsbOnPlug = onToggleAutoUnlockUsbOnPlug,
            onToggleBtAacHeadroom = onToggleBtAacHeadroom,
            onSetDacVrmsOverride = onSetDacVrmsOverride,
            onSetIemSensitivityDbPerVrms = onSetIemSensitivityDbPerVrms,
            onSelectCeilingDb = onSelectCeilingDb,
            onAddPeqQuickTile = onAddPeqQuickTile,
            onAddDacQuickTile = onAddDacQuickTile,
            onOpenBluetoothSettings = onOpenBluetoothSettings,
        )
    }

    if (showDisclosureDialog) {
        AlertDialog(
            onDismissRequest = { showDisclosureDialog = false },
            containerColor = AppleColors.SecondarySurface,
            shape = RoundedCornerShape(18.dp),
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
