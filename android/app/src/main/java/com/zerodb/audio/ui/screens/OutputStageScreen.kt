package com.zerodb.audio.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerodb.audio.ui.theme.MonoReadoutStyle
import com.zerodb.audio.ui.theme.ZeroDbColors

data class OutputStageUiState(
    val usbDeviceName: String,
    val usbStatusDetail: String,
    val isUnlockedZeroDb: Boolean,
    val isBitPerfectActive: Boolean,
    val trackSampleRate: Int,
    val outputSampleRate: Int,
    val digitalCeilingDb: Double,
    val peqBypassed: Boolean,
)

@Composable
fun OutputStageScreen(
    state: OutputStageUiState,
    onUnlockZeroDb: () -> Unit,
    onScanUsb: () -> Unit,
    onSelectCeilingDb: (Double) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZeroDbColors.ObsidianBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Output & DAC", style = MaterialTheme.typography.headlineSmall)
            IconButton(
                onClick = onScanUsb,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(ZeroDbColors.InteractiveSurface),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Rescan USB DAC",
                    tint = ZeroDbColors.TextPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // 1. USB-C DAC Hardware Card (Spotify/Discord smooth 16dp elevation)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ZeroDbColors.ChassisSurface)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ZeroDbColors.InteractiveSurface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Usb,
                            contentDescription = null,
                            tint = if (state.isUnlockedZeroDb) ZeroDbColors.SignalAmber else ZeroDbColors.TextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(state.usbDeviceName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (state.isUnlockedZeroDb) "Hardware gain unlocked (0.0 dB)" else "OS default hardware gain",
                            color = if (state.isUnlockedZeroDb) ZeroDbColors.SignalAmber else ZeroDbColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                }
            }

            Text(
                text = state.usbStatusDetail,
                style = MonoReadoutStyle.copy(fontSize = 11.sp, color = ZeroDbColors.TextSecondary),
            )

            // Full-width flagship Pill CTA button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(if (state.isUnlockedZeroDb) ZeroDbColors.InteractiveSurface else ZeroDbColors.PureWhite)
                    .clickable(onClick = onUnlockZeroDb)
                    .padding(vertical = 13.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = if (state.isUnlockedZeroDb) ZeroDbColors.SignalAmber else ZeroDbColors.ObsidianBg,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (state.isUnlockedZeroDb) "Re-verify 0 dB Lock" else "Unlock USB DAC to 0 dB",
                    color = if (state.isUnlockedZeroDb) ZeroDbColors.TextPrimary else ZeroDbColors.ObsidianBg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // 2. Anti-Blast Hearing Protection Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ZeroDbColors.ChassisSurface)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = ZeroDbColors.SignalEmerald,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Anti-Blast Protection", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Caps system volume <= 25% before unlock + 400ms soft fade-in",
                        color = ZeroDbColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(0.0, -3.0, -6.0, -12.0).forEach { db ->
                    val selected = state.digitalCeilingDb == db
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) ZeroDbColors.PureWhite else ZeroDbColors.InteractiveSurface)
                            .clickable { onSelectCeilingDb(db) }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${db.toInt()} dB",
                            style = MonoReadoutStyle.copy(
                                fontSize = 12.sp,
                                color = if (selected) ZeroDbColors.ObsidianBg else ZeroDbColors.TextSecondary,
                            ),
                        )
                    }
                }
            }
        }

        // 3. Clean Signal Path List (GitHub Primer / Roon inspired — single card with hairline dividers)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ZeroDbColors.ChassisSurface)
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Text("Signal Path", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))

            SignalRow(
                title = "Decoder",
                subtitle = "Symphonia Pure-Rust · ${if (state.trackSampleRate > 0) "${state.trackSampleRate} Hz" else "Standby"}",
                dotColor = ZeroDbColors.SignalEmerald,
            )
            HorizontalDivider(thickness = 0.5.dp, color = ZeroDbColors.HairlineBorder)
            SignalRow(
                title = "Resampler",
                subtitle = if (state.trackSampleRate == state.outputSampleRate && state.trackSampleRate > 0) {
                    "Pass-through (Native Sample Rate)"
                } else {
                    "Rubato 256-tap Sinc f64 -> ${state.outputSampleRate} Hz"
                },
                dotColor = if (state.trackSampleRate == state.outputSampleRate) ZeroDbColors.SignalEmerald else ZeroDbColors.SignalAmber,
            )
            HorizontalDivider(thickness = 0.5.dp, color = ZeroDbColors.HairlineBorder)
            SignalRow(
                title = "Parametric EQ",
                subtitle = if (state.peqBypassed) "Bypassed (Bit-Transparent)" else "Cytomic TPT SVF · 64-bit Float",
                dotColor = if (state.peqBypassed) ZeroDbColors.TextMuted else ZeroDbColors.SignalAmber,
            )
            HorizontalDivider(thickness = 0.5.dp, color = ZeroDbColors.HairlineBorder)
            SignalRow(
                title = "Android Output",
                subtitle = if (state.isBitPerfectActive) {
                    "Android 14+ Bit-Perfect Mixer"
                } else {
                    "AudioTrack Float32 (OEM Bit-Perfect Unavailable)"
                },
                dotColor = if (state.isBitPerfectActive) ZeroDbColors.SignalEmerald else ZeroDbColors.SignalAmber,
            )
        }
    }
}

@Composable
private fun SignalRow(title: String, subtitle: String, dotColor: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = ZeroDbColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = ZeroDbColors.TextSecondary, fontSize = 12.sp)
        }
    }
}
