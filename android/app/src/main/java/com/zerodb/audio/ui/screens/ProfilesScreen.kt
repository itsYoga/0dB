package com.zerodb.audio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerodb.audio.domain.model.SavedPeqPreset
import com.zerodb.audio.ui.components.AppleGroupedCard
import com.zerodb.audio.ui.components.AppleInsetDivider
import com.zerodb.audio.ui.components.AppleRow
import com.zerodb.audio.ui.components.AppleSectionFooter
import com.zerodb.audio.ui.components.AppleSectionHeader
import com.zerodb.audio.ui.icons.ZeroDbIcons
import com.zerodb.audio.ui.theme.AppleColors
import com.zerodb.audio.ui.theme.TabularNumberStyle

/**
 * HCI-Optimized Offline AutoEq Headphone, IEM & Wireless Catalog:
 * - Instant in-place real-time auditioning (compare profiles back-to-back without losing scroll position)
 * - Persistent Active Profile status bar with 1-tap jump to Equalizer
 * - Ergonomic search clear icon and scannable band-count badges
 */
@Composable
fun ProfilesScreen(
    allPresets: List<SavedPeqPreset>,
    activePresetId: String,
    activeProfileName: String,
    autoPreampDb: Double,
    boundPresetIdForActiveDevice: String?,
    activeOutputDeviceName: String,
    onSelectPreset: (SavedPeqPreset) -> Unit,
    onOpenEqualizer: () -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onImportAutoEqTxt: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    val haptic = LocalHapticFeedback.current

    val categories = listOf("All", "Saved", "IEM", "Over-Ear", "Wireless / TWS", "Reference")

    val filtered = remember(allPresets, query, selectedCategory) {
        allPresets.filter { preset ->
            val catOk = selectedCategory == "All" || preset.category == selectedCategory
            val qOk = query.isBlank() ||
                preset.name.contains(query, true) ||
                preset.subtitle.contains(query, true) ||
                preset.category.contains(query, true)
            catOk && qOk
        }
    }

    val grouped = remember(filtered) {
        val order = listOf("Saved", "Reference", "IEM", "Over-Ear", "Wireless / TWS")
        filtered.groupBy { it.category }.entries.sortedBy { (cat, _) ->
            val i = order.indexOf(cat)
            if (i >= 0) i else 99
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppleColors.SystemBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, top = 4.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Column {
                Text("Profiles", style = MaterialTheme.typography.displaySmall)
                Text(
                    text = "${allPresets.size} offline AutoEq profiles · $activeOutputDeviceName",
                    color = AppleColors.LabelSecondary,
                    fontSize = 12.sp,
                )
            }
            Text(
                text = "Import",
                color = AppleColors.SystemBlue,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showImportDialog = true
                    }
                    .padding(vertical = 4.dp),
            )
        }

        // Live Auditioning Active Profile Bar (keeps visibility of current profile while browsing)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(AppleColors.SystemBlue.copy(alpha = 0.09f))
                .border(0.5.dp, AppleColors.SystemBlue.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenEqualizer()
                }
                .padding(horizontal = 14.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ACTIVE · TAP ANY PROFILE TO AUDITION LIVE",
                    color = AppleColors.SystemBlue,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = activeProfileName,
                    color = AppleColors.LabelPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Tune EQ",
                    color = AppleColors.SystemBlue,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = ZeroDbIcons.ChevronRight,
                    contentDescription = null,
                    tint = AppleColors.SystemBlue,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Ergonomic Apple Search Field with 32dp clear icon target
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(AppleColors.SecondarySurface)
                .border(0.5.dp, AppleColors.CardBorder, RoundedCornerShape(13.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(ZeroDbIcons.Search, contentDescription = null, tint = AppleColors.LabelSecondary, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text("Search 100+ IEMs, headphones, TWS...", color = AppleColors.LabelSecondary, fontSize = 15.sp)
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = AppleColors.LabelPrimary, fontSize = 15.sp),
                    cursorBrush = SolidColor(AppleColors.SystemBlue),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(AppleColors.TertiaryFill)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            query = ""
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(ZeroDbIcons.Close, contentDescription = "Clear search", tint = AppleColors.LabelSecondary, modifier = Modifier.size(13.dp))
                }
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
            categories.forEach { cat ->
                val isSel = cat == selectedCategory
                Box(
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (isSel) AppleColors.SystemBlue else AppleColors.SecondarySurface)
                        .then(if (!isSel) Modifier.border(0.5.dp, AppleColors.CardBorder, RoundedCornerShape(11.dp)) else Modifier)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedCategory = cat
                        }
                        .padding(horizontal = 13.dp, vertical = 7.5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = cat,
                        color = if (isSel) AppleColors.OnAccent else AppleColors.LabelSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        if (grouped.isEmpty()) {
            AppleGroupedCard {
                AppleRow(
                    title = "No matching profiles",
                    subtitle = "Try another keyword or tap Import to paste any ParametricEQ.txt",
                )
            }
            Spacer(Modifier.height(20.dp))
        } else {
            grouped.forEach { (category, presets) ->
                AppleSectionHeader("$category (${presets.size})")
                AppleGroupedCard {
                    presets.forEachIndexed { idx, preset ->
                        val isActive = preset.id == activePresetId
                        val isBoundToCurrent = preset.id == boundPresetIdForActiveDevice
                        val sub = if (isBoundToCurrent) "${preset.subtitle} · Auto-linked" else preset.subtitle
                        AppleRow(
                            title = preset.name,
                            subtitle = sub,
                            titleColor = if (isActive) AppleColors.SystemBlue else AppleColors.LabelPrimary,
                            onClick = { onSelectPreset(preset) },
                            trailing = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (!preset.isBuiltIn) {
                                        Text(
                                            text = "Delete",
                                            color = AppleColors.SystemRed,
                                            fontSize = 13.sp,
                                            modifier = Modifier
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onDeleteCustomPreset(preset.id)
                                                }
                                                .padding(vertical = 4.dp),
                                        )
                                    }
                                    if (isActive) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(AppleColors.SystemBlue.copy(alpha = 0.14f))
                                                .padding(horizontal = 9.dp, vertical = 3.dp),
                                        ) {
                                            Text(
                                                text = "Active",
                                                color = AppleColors.SystemBlue,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    } else {
                                        val bandCount = remember(preset.id, preset.parametricEqTxt) {
                                            preset.parametricEqTxt.lineSequence().count {
                                                it.trimStart().startsWith("Filter ", ignoreCase = true)
                                            }
                                        }
                                        Text(
                                            text = if (bandCount > 0) "${bandCount}B" else "Flat",
                                            style = TabularNumberStyle.copy(
                                                color = AppleColors.LabelTertiary,
                                                fontSize = 11.5.sp,
                                            ),
                                        )
                                    }
                                }
                            },
                        )
                        if (idx < presets.lastIndex) AppleInsetDivider()
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }

        AppleSectionFooter("100% offline catalog with zero internet permission. Current Preamp: ${"%.1f".format(autoPreampDb)} dB. Tap Import to paste any ParametricEQ.txt from AutoEq.app or Squiglink.")
        Spacer(Modifier.height(24.dp))
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = AppleColors.SecondarySurface,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Import AutoEq / Squiglink", style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    placeholder = { Text("Paste ParametricEQ.txt...", color = AppleColors.LabelTertiary) },
                    minLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (importText.isNotBlank()) onImportAutoEqTxt(importText)
                    showImportDialog = false
                }) { Text("Apply", color = AppleColors.SystemBlue, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel", color = AppleColors.LabelSecondary) }
            },
        )
    }
}
