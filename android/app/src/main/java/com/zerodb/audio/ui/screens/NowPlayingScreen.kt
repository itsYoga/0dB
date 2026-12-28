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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.zerodb.audio.domain.model.LibraryTrack
import com.zerodb.audio.ui.icons.ZeroDbIcons
import com.zerodb.audio.ui.theme.MonoReadoutStyle
import com.zerodb.audio.ui.theme.ZeroDbColors

data class NowPlayingUiState(
    val trackTitle: String,
    val artistAlbum: String,
    val albumArt: ImageBitmap?,
    val ambientColor: Color,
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
    val queue: List<LibraryTrack>,
    val queueIndex: Int,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    state: NowPlayingUiState,
    onDismiss: () -> Unit,
    onPickFile: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onSeekSeconds: (Double) -> Unit,
    onTogglePeqBypass: () -> Unit,
    onOpenSignalPath: () -> Unit,
    onOpenPeq: () -> Unit,
) {
    var showQueueSheet by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to state.ambientColor.copy(alpha = 0.55f),
                        0.45f to ZeroDbColors.ObsidianBg,
                        1.0f to ZeroDbColors.ObsidianBg,
                    ),
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 1. Top Sheet Bar: Collapse | DAC Output Pill | Queue
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = ZeroDbIcons.ChevronDown,
                        contentDescription = "Collapse Player",
                        tint = ZeroDbColors.TextPrimary,
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.10f))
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
                        text = if (state.dacUnlockedZeroDb) "DAC 0.0 dB" else state.dacLabel,
                        color = ZeroDbColors.PureWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(onClick = { showQueueSheet = true }) {
                    Icon(
                        imageVector = ZeroDbIcons.Queue,
                        contentDescription = "Playback Queue",
                        tint = ZeroDbColors.TextPrimary,
                    )
                }
            }

            // 2. Hero Album Art (16dp squircle)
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
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(ZeroDbColors.InteractiveSurface),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = ZeroDbIcons.Library,
                                contentDescription = null,
                                tint = ZeroDbColors.TextSecondary,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Tap to open FLAC, WAV, or ALAC",
                            color = ZeroDbColors.TextSecondary,
                            fontSize = 14.sp,
                        )
                    }
                }
            }

            // 3. Track Metadata + Scrubber + Full Transport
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

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.08f))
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
                        style = MonoReadoutStyle.copy(fontSize = 11.sp, color = ZeroDbColors.TextSecondary),
                    )
                }

                Spacer(Modifier.height(10.dp))

                val dur = state.durationSec.coerceAtLeast(1.0)
                val progress = (state.positionSec / dur).toFloat().coerceIn(0f, 1f)
                Slider(
                    value = progress,
                    onValueChange = { frac ->
                        if (state.durationSec > 0.0) onSeekSeconds(frac.toDouble() * state.durationSec)
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = ZeroDbColors.PureWhite,
                        activeTrackColor = ZeroDbColors.PureWhite,
                        inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                    ),
                    modifier = Modifier.height(24.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(formatTime(state.positionSec), style = MonoReadoutStyle.copy(fontSize = 11.sp, color = ZeroDbColors.TextSecondary))
                    Text(formatTime(state.durationSec), style = MonoReadoutStyle.copy(fontSize = 11.sp, color = ZeroDbColors.TextSecondary))
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onTogglePeqBypass) {
                        Icon(
                            imageVector = ZeroDbIcons.EqWave,
                            contentDescription = "Toggle PEQ",
                            tint = if (!state.peqBypassed) ZeroDbColors.SignalAmber else ZeroDbColors.TextMuted,
                        )
                    }

                    IconButton(onClick = onSkipPrevious, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = ZeroDbIcons.SkipPrevious,
                            contentDescription = "Previous",
                            tint = ZeroDbColors.PureWhite,
                            modifier = Modifier.size(30.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(ZeroDbColors.PureWhite)
                            .clickable(onClick = onTogglePlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) ZeroDbIcons.Pause else ZeroDbIcons.Play,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = ZeroDbColors.ObsidianBg,
                            modifier = Modifier.size(32.dp),
                        )
                    }

                    IconButton(onClick = onSkipNext, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = ZeroDbIcons.SkipNext,
                            contentDescription = "Next",
                            tint = ZeroDbColors.PureWhite,
                            modifier = Modifier.size(30.dp),
                        )
                    }

                    IconButton(onClick = onOpenPeq) {
                        Icon(
                            imageVector = ZeroDbIcons.Tune,
                            contentDescription = "Open PEQ",
                            tint = ZeroDbColors.TextPrimary,
                        )
                    }
                }
            }
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            containerColor = ZeroDbColors.ChassisSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                Text("Up Next (${state.queue.size})", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                if (state.queue.isEmpty()) {
                    Text(
                        "Single track playback. Select tracks from Library to build a queue.",
                        color = ZeroDbColors.TextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 24.dp),
                    )
                } else {
                    LazyColumn(modifier = Modifier.height(340.dp)) {
                        itemsIndexed(state.queue) { idx, item ->
                            val isCurrent = idx == state.queueIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isCurrent) ZeroDbColors.InteractiveSurface else Color.Transparent)
                                    .clickable {
                                        onSelectQueueIndex(idx)
                                        showQueueSheet = false
                                    }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MonoReadoutStyle.copy(
                                        fontSize = 11.sp,
                                        color = if (isCurrent) ZeroDbColors.SignalAmber else ZeroDbColors.TextMuted,
                                    ),
                                    modifier = Modifier.width(26.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        color = if (isCurrent) ZeroDbColors.SignalAmber else ZeroDbColors.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = item.artist,
                                        color = ZeroDbColors.TextSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = item.formatTag,
                                    style = MonoReadoutStyle.copy(fontSize = 10.sp, color = ZeroDbColors.TextMuted),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatTime(seconds: Double): String {
    val total = seconds.toInt().coerceAtLeast(0)
    return "%02d:%02d".format(total / 60, total % 60)
}
