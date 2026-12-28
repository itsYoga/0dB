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
 * Universal Headphone, IEM & Wireless Profile Catalog (Apple HIG Inset Grouped Lists).
 * Defaults to Flat (Neutral) and supports importing any AutoEq / Squiglink profile.
 */
@Composable
fun ProfilesScreen(
    allPresets: List<SavedPeqPreset>,
    activePresetId: String,
    onSelectPreset: (SavedPeqPreset) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onImportAutoEqTxt: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

    val filtered = remember(allPresets, query) {
        allPresets.filter {
            query.isBlank() ||
                it.name.contains(query, true) ||
                it.subtitle.contains(query, true) ||
                it.category.contains(query, true)
        }
    }

    val grouped = remember(filtered) {
        val order = listOf("Saved", "Reference", "Over-Ear", "IEM", "Wireless / TWS")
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
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, top = 4.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text("Profiles", style = MaterialTheme.typography.displaySmall)
            Text(
                text = "Import",
                color = AppleColors.SystemBlue,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable { showImportDialog = true },
            )
        }

        // Apple iOS Search Field
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(AppleColors.SecondarySurface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(ZeroDbIcons.Search, contentDescription = null, tint = AppleColors.LabelSecondary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text("Search headphones, IEMs, AirPods...", color = AppleColors.LabelSecondary, fontSize = 15.sp)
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
        }

        Spacer(Modifier.height(20.dp))

        grouped.forEach { (category, presets) ->
            AppleSectionHeader(category)
            AppleGroupedCard {
                presets.forEachIndexed { idx, preset ->
                    val isActive = preset.id == activePresetId
                    AppleRow(
                        title = preset.name,
                        subtitle = preset.subtitle,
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

        AppleSectionFooter("Don't see your headphones? Tap Import to paste any ParametricEQ.txt from AutoEq.app or Squiglink.")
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
