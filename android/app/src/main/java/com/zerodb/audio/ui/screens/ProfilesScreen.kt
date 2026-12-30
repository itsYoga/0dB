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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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

/**
 * Offline Searchable AutoEq Headphone, IEM & Wireless Catalog (100+ profiles, zero network).
 */
@Composable
fun ProfilesScreen(
    allPresets: List<SavedPeqPreset>,
    activePresetId: String,
    boundPresetIdForActiveDevice: String?,
    activeOutputDeviceName: String,
    onSelectPreset: (SavedPeqPreset) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onImportAutoEqTxt: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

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
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable { showImportDialog = true },
            )
        }

        // Apple Search Field
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(AppleColors.SecondarySurface)
                .border(0.5.dp, AppleColors.CardBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(ZeroDbIcons.Search, contentDescription = null, tint = AppleColors.LabelSecondary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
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
                Text(
                    text = "Clear",
                    color = AppleColors.SystemBlue,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable { query = "" },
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
            categories.forEach { cat ->
                val isSel = cat == selectedCategory
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (isSel) AppleColors.SystemBlue else AppleColors.SecondarySurface)
                        .then(if (!isSel) Modifier.border(0.5.dp, AppleColors.CardBorder, RoundedCornerShape(11.dp)) else Modifier)
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 13.dp, vertical = 7.5.dp),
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
                            onClick = { onSelectPreset(preset) },
                            trailing = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    if (!preset.isBuiltIn) {
                                        Text(
                                            text = "Delete",
                                            color = AppleColors.SystemRed,
                                            fontSize = 13.sp,
                                            modifier = Modifier.clickable { onDeleteCustomPreset(preset.id) },
                                        )
                                    }
                                    if (isActive) {
                                        Text(
                                            text = "✓",
                                            color = AppleColors.SystemBlue,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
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

        AppleSectionFooter("100% offline catalog with zero internet permission. Tap Import to paste any ParametricEQ.txt from AutoEq.app or Squiglink.")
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
