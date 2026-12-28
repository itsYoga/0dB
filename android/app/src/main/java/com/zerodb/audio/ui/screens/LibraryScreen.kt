package com.zerodb.audio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerodb.audio.domain.model.LibraryTrack
import com.zerodb.audio.ui.icons.ZeroDbIcons
import com.zerodb.audio.ui.theme.MonoReadoutStyle
import com.zerodb.audio.ui.theme.ZeroDbColors

private enum class LibraryFilter(val label: String) {
    ALL("All Songs"),
    LOSSLESS("Lossless"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    FOLDERS("Folders"),
}

@Composable
fun LibraryScreen(
    tracks: List<LibraryTrack>,
    activeTrackId: Long?,
    hasLibraryPermission: Boolean,
    dacUnlockedZeroDb: Boolean,
    onRequestLibraryScan: () -> Unit,
    onPickSingleFile: () -> Unit,
    onPlayTrackFromQueue: (List<LibraryTrack>, Int) -> Unit,
    onOpenDacOutput: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(LibraryFilter.ALL) }
    var selectedGroup by remember { mutableStateOf<String?>(null) }

    val filteredTracks = remember(tracks, searchQuery, selectedFilter, selectedGroup) {
        tracks.filter { t ->
            val matchesQuery = searchQuery.isBlank() ||
                t.title.contains(searchQuery, true) ||
                t.artist.contains(searchQuery, true) ||
                t.album.contains(searchQuery, true)
            val matchesLossless = selectedFilter != LibraryFilter.LOSSLESS || t.isLossless
            val matchesGroup = when {
                selectedGroup == null -> true
                selectedFilter == LibraryFilter.ALBUMS -> t.album == selectedGroup
                selectedFilter == LibraryFilter.ARTISTS -> t.artist == selectedGroup
                selectedFilter == LibraryFilter.FOLDERS -> t.folderName == selectedGroup
                else -> true
            }
            matchesQuery && matchesLossless && matchesGroup
        }
    }

    val groups = remember(tracks, selectedFilter) {
        when (selectedFilter) {
            LibraryFilter.ALBUMS -> tracks.groupBy { it.album }.entries.sortedBy { it.key }
            LibraryFilter.ARTISTS -> tracks.groupBy { it.artist }.entries.sortedBy { it.key }
            LibraryFilter.FOLDERS -> tracks.groupBy { it.folderName }.entries.sortedBy { it.key }
            else -> emptyList()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZeroDbColors.ObsidianBg)
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(12.dp))

        // Top Header (Spotify / Symphony style)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("0dB", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold))
                if (dacUnlockedZeroDb) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(ZeroDbColors.SignalAmberDim)
                            .clickable(onClick = onOpenDacOutput)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "DAC 0 dB",
                            style = MonoReadoutStyle.copy(fontSize = 10.sp, color = ZeroDbColors.SignalAmber),
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = onPickSingleFile,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(ZeroDbColors.InteractiveSurface),
                ) {
                    Icon(ZeroDbIcons.Folder, contentDescription = "Open File", tint = ZeroDbColors.TextPrimary, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = onRequestLibraryScan,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(ZeroDbColors.InteractiveSurface),
                ) {
                    Icon(ZeroDbIcons.Refresh, contentDescription = "Rescan Library", tint = ZeroDbColors.TextPrimary, modifier = Modifier.size(18.dp))
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Compact Search Bar (Discord / Spotify style)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ZeroDbColors.ChassisSurface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(ZeroDbIcons.Search, contentDescription = null, tint = ZeroDbColors.TextMuted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text("Search songs, artists, albums...", color = ZeroDbColors.TextMuted, fontSize = 14.sp)
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(color = ZeroDbColors.TextPrimary, fontSize = 14.sp),
                    cursorBrush = SolidColor(ZeroDbColors.SignalAmber),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Category Filter Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LibraryFilter.entries.forEach { filter ->
                ModernPillChip(
                    label = filter.label,
                    selected = selectedFilter == filter,
                    onClick = {
                        selectedFilter = filter
                        selectedGroup = null
                    },
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Permission or Empty State
        if (!hasLibraryPermission && tracks.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ZeroDbColors.ChassisSurface)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Scan Local Lossless Music", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Grant local audio access to automatically organize FLAC, WAV, ALAC, and MP3 tracks by album, artist, and folder.",
                    color = ZeroDbColors.TextSecondary,
                    fontSize = 13.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(ZeroDbColors.PureWhite)
                            .clickable(onClick = onRequestLibraryScan)
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                    ) {
                        Text("Scan Library", color = ZeroDbColors.ObsidianBg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(ZeroDbColors.InteractiveSurface)
                            .clickable(onClick = onPickSingleFile)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text("Pick File", color = ZeroDbColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        } else if (tracks.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No local audio files found", color = ZeroDbColors.TextSecondary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    ModernPillChip(label = "Pick Audio File", selected = true, onClick = onPickSingleFile)
                }
            }
        } else if (selectedGroup == null && groups.isNotEmpty()) {
            // Group Browser (Albums / Artists / Folders)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(groups.size) { index ->
                    val (groupName, groupTracks) = groups[index]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedGroup = groupName }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ZeroDbColors.ChassisSurface),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (selectedFilter == LibraryFilter.FOLDERS) ZeroDbIcons.Folder else ZeroDbIcons.Library,
                                contentDescription = null,
                                tint = ZeroDbColors.TextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = groupName,
                                color = ZeroDbColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${groupTracks.size} tracks",
                                color = ZeroDbColors.TextSecondary,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        } else {
            // Track List (with optional group breadcrumb)
            if (selectedGroup != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selectedGroup ?: "",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    ModernPillChip(label = "Back", selected = false, onClick = { selectedGroup = null })
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                itemsIndexed(filteredTracks, key = { _, t -> t.id }) { idx, track ->
                    val isActive = track.id == activeTrackId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isActive) ZeroDbColors.ChassisSurface else ZeroDbColors.ObsidianBg)
                            .clickable { onPlayTrackFromQueue(filteredTracks, idx) }
                            .padding(horizontal = 8.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isActive) ZeroDbColors.SignalAmberDim else ZeroDbColors.ChassisSurface),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isActive) ZeroDbIcons.EqWave else ZeroDbIcons.Library,
                                contentDescription = null,
                                tint = if (isActive) ZeroDbColors.SignalAmber else ZeroDbColors.TextMuted,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                color = if (isActive) ZeroDbColors.SignalAmber else ZeroDbColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${track.artist} · ${track.album}",
                                color = ZeroDbColors.TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = track.formatTag,
                                style = MonoReadoutStyle.copy(
                                    fontSize = 10.sp,
                                    color = if (track.isLossless) ZeroDbColors.SignalAmber else ZeroDbColors.TextMuted,
                                ),
                            )
                            Text(
                                text = formatMs(track.durationMs),
                                style = MonoReadoutStyle.copy(fontSize = 11.sp, color = ZeroDbColors.TextMuted),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000).toInt().coerceAtLeast(0)
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}
