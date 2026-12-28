package com.zerodb.audio.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerodb.audio.ui.theme.MonoReadoutStyle
import com.zerodb.audio.ui.theme.ZeroDbColors

data class NowPlayingUiState(
    val trackTitle: String,
    val artistAlbum: String,
    val albumArt: ImageBitmap?,
    val formatReadout: String,
    val isPlaying: Boolean,
    val positionSec: Double,
    val durationSec: Double,
    val dacLabel: String,
    val dacUnlockedZeroDb: Boolean,
    val isBitPerfect: Boolean,
    val peqBypassed: Boolean,
    val activeIemMode: String,
    val autoPreampDb: Double,
)

@Composable
fun NowPlayingScreen(
    state: NowPlayingUiState,
    onPickFile: () -> Unit,
    onPlayOrStop: () -> Unit,
    onSeekSeconds: (Double) -> Unit,
    onTogglePeqBypass: () -> Unit,
    onOpenSignalPath: () -> Unit,
    onOpenPeq: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF171A22),
                        ZeroDbColors.ObsidianBg,
                        ZeroDbColors.ObsidianBg,
                    ),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 1. Top App Bar (Spotify / Apple Music clean header)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "0dB",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp,
                    ),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // 1-Tap Output DAC Pill (Roon / Spotify Connect style)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(ZeroDbColors.InteractiveSurface)
                            .clickable(onClick = onOpenSignalPath)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        state.isBitPerfect -> ZeroDbColors.SignalEmerald
                                        state.dacUnlockedZeroDb -> ZeroDbColors.SignalAmber
                                        else -> ZeroDbColors.TextMuted
                                    },
                                ),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = if (state.dacUnlockedZeroDb) "DAC 0 dB" else "Output",
                            color = ZeroDbColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    IconButton(onClick = onPickFile) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = "Open Audio File",
                            tint = ZeroDbColors.TextSecondary,
                        )
                    }
                }
            }

            // 2. Hero Album Artwork (16dp squircle, full-bleed content-first)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ZeroDbColors.ChassisSurface)
                    .border(0.5.dp, ZeroDbColors.HairlineBorder, RoundedCornerShape(16.dp))
                    .clickable(onClick = onPickFile),
                contentAlignment = Alignment.Center,
            ) {
                if (state.albumArt != null) {
                    Image(
                        bitmap = state.albumArt,
                        contentDescription = "Album Art",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(ZeroDbColors.InteractiveSurface),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = ZeroDbColors.TextSecondary,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Tap to load FLAC, WAV, or ALAC",
                            color = ZeroDbColors.TextSecondary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = state.formatReadout,
                            style = MonoReadoutStyle.copy(fontSize = 11.sp, color = ZeroDbColors.TextMuted),
                        )
                    }
                }
            }

            // 3. Track Title, Lossless Pill, Scrubber & Flagship Transport Controls
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = state.trackTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = state.artistAlbum.ifBlank { state.dacLabel },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(Modifier.height(10.dp))

                // Compact Lossless / IEM Mode Pill Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(ZeroDbColors.ChassisSurface)
                            .border(0.5.dp, ZeroDbColors.HairlineBorder, RoundedCornerShape(50))
                            .clickable(onClick = onOpenPeq)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = state.activeIemMode,
                            color = if (state.peqBypassed) ZeroDbColors.TextMuted else ZeroDbColors.SignalAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = state.formatReadout,
                        style = MonoReadoutStyle.copy(fontSize = 11.sp, color = ZeroDbColors.TextMuted),
                    )
                }

                // Scrubber Timeline
                Spacer(Modifier.height(12.dp))
                val dur = state.durationSec.coerceAtLeast(1.0)
                val progress = (state.positionSec / dur).toFloat().coerceIn(0f, 1f)
                Slider(
                    value = progress,
                    onValueChange = { frac ->
                        if (state.durationSec > 0.0) {
                            onSeekSeconds(frac.toDouble() * state.durationSec)
                        }
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = ZeroDbColors.PureWhite,
                        activeTrackColor = ZeroDbColors.PureWhite,
                        inactiveTrackColor = ZeroDbColors.InteractiveSurface,
                    ),
                    modifier = Modifier.height(24.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatTime(state.positionSec),
                        style = MonoReadoutStyle.copy(fontSize = 11.sp, color = ZeroDbColors.TextMuted),
                    )
                    Text(
                        text = formatTime(state.durationSec),
                        style = MonoReadoutStyle.copy(fontSize = 11.sp, color = ZeroDbColors.TextMuted),
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Spotify / Apple Music Flagship Transport Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // PEQ Active / Bypass toggle icon
                    IconButton(
                        onClick = onTogglePeqBypass,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (!state.peqBypassed) ZeroDbColors.SignalAmberDim else ZeroDbColors.ChassisSurface,
                            ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Toggle PEQ",
                            tint = if (!state.peqBypassed) ZeroDbColors.SignalAmber else ZeroDbColors.TextMuted,
                        )
                    }

                    // Primary Crisp White Play / Stop Button
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(ZeroDbColors.PureWhite)
                            .clickable(onClick = onPlayOrStop),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Stop" else "Play",
                            tint = ZeroDbColors.ObsidianBg,
                            modifier = Modifier.size(34.dp),
                        )
                    }

                    // Open PEQ Studio icon
                    IconButton(
                        onClick = onOpenPeq,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(ZeroDbColors.ChassisSurface),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Open PEQ",
                            tint = ZeroDbColors.TextPrimary,
                        )
                    }
                }
            }
        }
    }
}

private fun formatTime(seconds: Double): String {
    val total = seconds.toInt().coerceAtLeast(0)
    val mins = total / 60
    val secs = total % 60
    return "%02d:%02d".format(mins, secs)
}
