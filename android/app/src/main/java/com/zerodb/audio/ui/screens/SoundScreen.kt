package com.zerodb.audio.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerodb.audio.domain.model.SystemEqStatus
import com.zerodb.audio.ui.components.AppleGroupedCard
import com.zerodb.audio.ui.components.AppleInsetDivider
import com.zerodb.audio.ui.components.AppleRow
import com.zerodb.audio.ui.components.AppleSectionFooter
import com.zerodb.audio.ui.components.AppleSectionHeader
import com.zerodb.audio.ui.components.AppleSegmentedControl
import com.zerodb.audio.ui.components.AppleSwitch
import com.zerodb.audio.ui.icons.ZeroDbIcons
import com.zerodb.audio.ui.theme.AppleColors

/**
 * Primary Dashboard — Apple Settings / AirPods Pro minimal dark aesthetic.
 * Controls live Spotify / Tidal / Apple Music system-wide PEQ + USB-C DAC 0 dB unlock.
 */
@Composable
fun SoundScreen(
    peqEnabled: Boolean,
    globalMixEnabled: Boolean,
    activeProfileName: String,
    autoPreampDb: Double,
    eqStatus: SystemEqStatus,
    usbDeviceName: String,
    usbStatusDetail: String,
    dacUnlockedZeroDb: Boolean,
    digitalCeilingDb: Double,
    onTogglePeqEnabled: (Boolean) -> Unit,
    onToggleGlobalMix: (Boolean) -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onUnlockZeroDb: () -> Unit,
    onRescanUsb: () -> Unit,
    onSelectCeilingDb: (Double) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppleColors.SystemBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        // Apple Large Title
        Text(
            text = "0dB",
            style = MaterialTheme.typography.displaySmall,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 18.dp),
        )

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

        Spacer(Modifier.height(24.dp))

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
            AppleInsetDivider()
            AppleRow(
                title = if (dacUnlockedZeroDb) "Re-apply 0.0 dB Hardware Gain" else "Unlock Hardware Volume to 0 dB",
                titleColor = AppleColors.SystemBlue,
                onClick = onUnlockZeroDb,
            )
        }
        AppleSectionFooter("Unlocks UAC hardware attenuation to 0 dB and automatically restores the Android USB audio driver so streaming playback continues uninterrupted.")

        Spacer(Modifier.height(24.dp))

        // 3. Hearing Protection (Anti-Blast) Section
        AppleSectionHeader("Hearing Protection")
        AppleGroupedCard {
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
                    Text("Output Limiter Ceiling", color = AppleColors.LabelPrimary, fontSize = 15.sp, fontWeight = FontWeight.Normal)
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

        Spacer(Modifier.height(24.dp))
    }
}
