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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerodb.audio.ui.components.StereoPeakMeter
import com.zerodb.audio.ui.peq.PeqBandUi
import com.zerodb.audio.ui.peq.PeqFilterKind
import com.zerodb.audio.ui.peq.PeqGraphCanvas
import com.zerodb.audio.ui.peq.PeqMath
import com.zerodb.audio.ui.theme.MonoReadoutStyle
import com.zerodb.audio.ui.theme.ZeroDbColors
import kotlin.math.ln

@Composable
fun PeqStudioScreen(
    bands: List<PeqBandUi>,
    selectedBandId: Int?,
    activeIemMode: String,
    peqBypassed: Boolean,
    autoPreampDb: Double,
    peakLDb: Double,
    peakRDb: Double,
    clippedSamples: Long,
    onSelectBand: (Int) -> Unit,
    onUpdateBand: (PeqBandUi) -> Unit,
    onAddBand: () -> Unit,
    onDeleteBand: (Int) -> Unit,
    onSelectPresetMode: (String) -> Unit,
    onToggleBypass: () -> Unit,
    onImportAutoEqTxt: (String) -> Unit,
) {
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    val selectedBand = bands.firstOrNull { it.id == selectedBandId } ?: bands.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZeroDbColors.ObsidianBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Clean Modern Header (GitHub / Spotify style)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Parametric EQ", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Preamp ${"%.1f".format(autoPreampDb)} dB · 64-bit TPT SVF",
                    style = MonoReadoutStyle.copy(fontSize = 11.sp, color = ZeroDbColors.TextSecondary),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(
                    onClick = { showImportDialog = true },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(ZeroDbColors.InteractiveSurface),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileUpload,
                        contentDescription = "Import AutoEq",
                        tint = ZeroDbColors.TextPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Switch(
                    checked = !peqBypassed,
                    onCheckedChange = { onToggleBypass() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ZeroDbColors.ObsidianBg,
                        checkedTrackColor = ZeroDbColors.SignalAmber,
                        uncheckedThumbColor = ZeroDbColors.TextSecondary,
                        uncheckedTrackColor = ZeroDbColors.InteractiveSurface,
                    ),
                )
            }
        }

        // Segmented Pill Preset Switcher (Thieaudio Monarch MKIV)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ZeroDbColors.ChassisSurface)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SegmentedPill(
                label = "Monarch MKIV · Standard",
                selected = activeIemMode.contains("STANDARD"),
                onClick = { onSelectPresetMode("STANDARD") },
                modifier = Modifier.weight(1f),
            )
            SegmentedPill(
                label = "Monarch MKIV · Rumble",
                selected = activeIemMode.contains("RUMBLE"),
                onClick = { onSelectPresetMode("RUMBLE") },
                modifier = Modifier.weight(1f),
            )
        }

        // Live L/R Output dBFS Peak Meter
        StereoPeakMeter(peakLDb = peakLDb, peakRDb = peakRDb, clippedSamples = clippedSamples)

        // Interactive Logarithmic Frequency Response Canvas
        PeqGraphCanvas(
            bands = bands,
            selectedBandId = selectedBand?.id,
            bypassed = peqBypassed,
            onSelectBand = onSelectBand,
            onUpdateBand = { id, newFreq, newGain ->
                val b = bands.firstOrNull { it.id == id } ?: return@PeqGraphCanvas
                onUpdateBand(b.copy(freqHz = newFreq, gainDb = newGain))
            },
        )

        // Horizontal Band Pill Selector + Add Band
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            bands.forEachIndexed { idx, band ->
                val isSel = band.id == selectedBand?.id
                val freqStr = if (band.freqHz >= 1000.0) {
                    "${"%.1f".format(band.freqHz / 1000.0)}k"
                } else {
                    "${band.freqHz.toInt()}"
                }
                ModernPillChip(
                    label = "${idx + 1} · $freqStr Hz",
                    selected = isSel,
                    onClick = { onSelectBand(band.id) },
                )
            }
            if (bands.size < 16) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(ZeroDbColors.InteractiveSurface)
                        .clickable(onClick = onAddBand),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add Band",
                        tint = ZeroDbColors.TextPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Selected Band Precision Inspector Card (16dp smooth surface)
        if (selectedBand != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ZeroDbColors.ChassisSurface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PeqFilterKind.entries.forEach { kind ->
                            ModernPillChip(
                                label = kind.code,
                                selected = selectedBand.type == kind,
                                onClick = { onUpdateBand(selectedBand.copy(type = kind)) },
                            )
                        }
                    }
                    if (bands.size > 1) {
                        IconButton(
                            onClick = { onDeleteBand(selectedBand.id) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete Band",
                                tint = ZeroDbColors.TextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                // Frequency
                val normFreq = PeqMath.freqToNormX(selectedBand.freqHz)
                CleanSliderSection(
                    label = "Frequency",
                    readout = "${"%.0f".format(selectedBand.freqHz)} Hz",
                    value = normFreq,
                    valueRange = 0f..1f,
                    onValueChange = { nx -> onUpdateBand(selectedBand.copy(freqHz = PeqMath.normXToFreq(nx))) },
                )

                // Gain with +/- 0.1 dB surgical buttons
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Gain", color = ZeroDbColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MiniStepIcon(Icons.Rounded.Remove) {
                                onUpdateBand(selectedBand.copy(gainDb = (selectedBand.gainDb - 0.1).coerceIn(-12.0, 12.0)))
                            }
                            Text(
                                "${"%+.1f".format(selectedBand.gainDb)} dB",
                                style = MonoReadoutStyle.copy(fontSize = 13.sp),
                            )
                            MiniStepIcon(Icons.Rounded.Add) {
                                onUpdateBand(selectedBand.copy(gainDb = (selectedBand.gainDb + 0.1).coerceIn(-12.0, 12.0)))
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Slider(
                        value = selectedBand.gainDb.toFloat(),
                        onValueChange = { g -> onUpdateBand(selectedBand.copy(gainDb = g.toDouble())) },
                        valueRange = -12f..12f,
                        colors = SliderDefaults.colors(
                            thumbColor = ZeroDbColors.PureWhite,
                            activeTrackColor = ZeroDbColors.SignalAmber,
                            inactiveTrackColor = ZeroDbColors.InteractiveSurface,
                        ),
                        modifier = Modifier.height(26.dp),
                    )
                }

                // Q Factor
                val qNorm = ((ln(selectedBand.q.coerceIn(0.3, 12.0)) - ln(0.3)) / (ln(12.0) - ln(0.3))).toFloat()
                CleanSliderSection(
                    label = "Q Factor",
                    readout = "${"%.2f".format(selectedBand.q)}",
                    value = qNorm,
                    valueRange = 0f..1f,
                    onValueChange = { qn ->
                        val newQ = kotlin.math.exp(ln(0.3) + qn * (ln(12.0) - ln(0.3)))
                        onUpdateBand(selectedBand.copy(q = newQ))
                    },
                )
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = ZeroDbColors.ChassisSurface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Import AutoEq / Squiglink", style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    placeholder = { Text("Paste ParametricEQ.txt here...", color = ZeroDbColors.TextMuted) },
                    minLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (importText.isNotBlank()) onImportAutoEqTxt(importText)
                    showImportDialog = false
                }) {
                    Text("Apply", color = ZeroDbColors.SignalAmber, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("Cancel", color = ZeroDbColors.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun MiniStepIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(ZeroDbColors.InteractiveSurface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = ZeroDbColors.TextPrimary, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun CleanSliderSection(
    label: String,
    readout: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, color = ZeroDbColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(readout, style = MonoReadoutStyle.copy(fontSize = 13.sp))
        }
        Spacer(Modifier.height(4.dp))
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = ZeroDbColors.PureWhite,
                activeTrackColor = ZeroDbColors.SignalAmber,
                inactiveTrackColor = ZeroDbColors.InteractiveSurface,
            ),
            modifier = Modifier.height(26.dp),
        )
    }
}

@Composable
private fun SegmentedPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) ZeroDbColors.InteractiveSurface else ZeroDbColors.ChassisSurface)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) ZeroDbColors.PureWhite else ZeroDbColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
fun ModernPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) ZeroDbColors.PureWhite else ZeroDbColors.InteractiveSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            color = if (selected) ZeroDbColors.ObsidianBg else ZeroDbColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}
