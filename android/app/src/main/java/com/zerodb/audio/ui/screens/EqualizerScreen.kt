package com.zerodb.audio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerodb.audio.ui.components.AppleGroupedCard
import com.zerodb.audio.ui.components.AppleInsetDivider
import com.zerodb.audio.ui.components.AppleRow
import com.zerodb.audio.ui.components.AppleSectionHeader
import com.zerodb.audio.ui.components.AppleSegmentedControl
import com.zerodb.audio.ui.components.EarCanalSweepDialog
import com.zerodb.audio.ui.icons.ZeroDbIcons
import com.zerodb.audio.ui.peq.PeqBandUi
import com.zerodb.audio.ui.peq.PeqFilterKind
import com.zerodb.audio.ui.peq.PeqGraphCanvas
import com.zerodb.audio.ui.peq.PeqMath
import com.zerodb.audio.ui.theme.AppleColors
import com.zerodb.audio.ui.theme.TabularNumberStyle
import kotlin.math.ln

@Composable
fun EqualizerScreen(
    bands: List<PeqBandUi>,
    selectedBandId: Int?,
    activeProfileName: String,
    peqEnabled: Boolean,
    temporaryAbBypass: Boolean,
    autoPreampDb: Double,
    btAacHeadroomActive: Boolean,
    macroTiltDbPerOct: Float,
    macroBassShelfDb: Float,
    onSelectBand: (Int) -> Unit,
    onUpdateBand: (PeqBandUi) -> Unit,
    onAddBand: () -> Unit,
    onDeleteBand: (Int) -> Unit,
    onResetFlat: () -> Unit,
    onSetTemporaryAbBypass: (Boolean) -> Unit,
    onSetMacroTiltDbPerOct: (Float) -> Unit,
    onSetMacroBassShelfDb: (Float) -> Unit,
    onResetMacroTaste: () -> Unit,
    onInjectResonanceNotch: (Double, Double, Double) -> Unit,
    onExportAutoEqTxt: () -> Unit,
    onImportAutoEqTxt: (String) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
) {
    var showImportDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showEarSweepDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var saveName by remember { mutableStateOf("") }
    val selectedBand = bands.firstOrNull { it.id == selectedBandId } ?: bands.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppleColors.SystemBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        // Apple Navigation Header: Large Title + clean Blue Text Actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, top = 4.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text("Equalizer", style = MaterialTheme.typography.displaySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Export",
                    color = AppleColors.SystemBlue,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable(onClick = onExportAutoEqTxt),
                )
                Text(
                    text = "Import",
                    color = AppleColors.SystemBlue,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable { showImportDialog = true },
                )
                Text(
                    text = "Save",
                    color = AppleColors.SystemBlue,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable { showSaveDialog = true },
                )
            }
        }

        // 1. Unified Frequency Response Card
        AppleGroupedCard {
            PeqGraphCanvas(
                bands = bands,
                selectedBandId = selectedBand?.id,
                enabled = peqEnabled && !temporaryAbBypass,
                macroTiltDbPerOct = macroTiltDbPerOct.toDouble(),
                macroBassShelfDb = macroBassShelfDb.toDouble(),
                onSelectBand = onSelectBand,
                onUpdateBand = { id, newFreq, newGain ->
                    val b = bands.firstOrNull { it.id == id } ?: return@PeqGraphCanvas
                    onUpdateBand(b.copy(freqHz = newFreq, gainDb = newGain))
                },
            )
            AppleInsetDivider()
            AppleRow(
                title = activeProfileName,
                subtitle = when {
                    temporaryAbBypass -> "A/B Compare · Hearing Original (Bypassed)"
                    btAacHeadroomActive -> "Auto Preamp ${"%.1f".format(autoPreampDb)} dB (incl. -2 dB BT AAC)"
                    else -> "Auto Preamp ${"%.1f".format(autoPreampDb)} dB (1.0 dB headroom)"
                },
                trailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (temporaryAbBypass) AppleColors.SystemBlue else AppleColors.TertiaryFill)
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onPress = {
                                            onSetTemporaryAbBypass(true)
                                            try {
                                                tryAwaitRelease()
                                            } finally {
                                                onSetTemporaryAbBypass(false)
                                            }
                                        },
                                    )
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = if (temporaryAbBypass) "ORIGINAL" else "Hold A/B",
                                color = if (temporaryAbBypass) AppleColors.OnAccent else AppleColors.LabelPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            text = "Reset",
                            color = AppleColors.SystemBlue,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.clickable(onClick = onResetFlat),
                        )
                    }
                },
            )
        }

        Spacer(Modifier.height(16.dp))

        // 1b. B&K 5128 / JM-1 Macro Taste Overlay + Ear-Canal Resonance Calibrator
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppleSectionHeader("Macro Taste & Ear Scan")
            if (kotlin.math.abs(macroTiltDbPerOct) > 0.01f || kotlin.math.abs(macroBassShelfDb) > 0.01f) {
                Text(
                    text = "Reset Taste",
                    color = AppleColors.SystemBlue,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .padding(end = 4.dp, bottom = 6.dp)
                        .clickable(onClick = onResetMacroTaste),
                )
            }
        }
        AppleGroupedCard {
            AppleSliderRow(
                title = "Spectral Tilt (Warm ↔ Bright)",
                readout = "${"%+.1f".format(macroTiltDbPerOct)} dB/oct",
                value = macroTiltDbPerOct,
                valueRange = -2.0f..2.0f,
                onValueChange = onSetMacroTiltDbPerOct,
            )
            AppleInsetDivider()
            AppleSliderRow(
                title = "Sub-Bass Shelf (105 Hz)",
                readout = "${"%+.1f".format(macroBassShelfDb)} dB",
                value = macroBassShelfDb,
                valueRange = -6.0f..6.0f,
                onValueChange = onSetMacroBassShelfDb,
            )
            AppleInsetDivider()
            AppleRow(
                title = "Ear-Canal Resonance Scan",
                subtitle = "60s 2–12 kHz sweep to notch personal IEM treble peaks",
                titleColor = AppleColors.SystemBlue,
                valueText = "Start  ›",
                valueColor = AppleColors.SystemBlue,
                onClick = { showEarSweepDialog = true },
            )
        }

        Spacer(Modifier.height(16.dp))

        // 2. Band Selector Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            bands.forEachIndexed { idx, band ->
                val isSel = band.id == selectedBand?.id
                val freqStr = if (band.freqHz >= 1000.0) "${"%.1f".format(band.freqHz / 1000.0)}k" else "${band.freqHz.toInt()}"
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSel) AppleColors.SystemBlue else AppleColors.SecondarySurface)
                        .clickable { onSelectBand(band.id) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "${idx + 1} · $freqStr Hz",
                        color = if (isSel) AppleColors.OnAccent else AppleColors.LabelSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                    )
                }
            }
            if (bands.size < 16) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(AppleColors.SecondarySurface)
                        .clickable(onClick = onAddBand)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(ZeroDbIcons.Add, contentDescription = "Add Band", tint = AppleColors.SystemBlue, modifier = Modifier.size(16.dp))
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // 3. Selected Band Inspector (Strict Apple Grouped Card)
        if (selectedBand != null) {
            AppleSectionHeader("Band Parameters")
            AppleGroupedCard {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    val types = PeqFilterKind.entries
                    AppleSegmentedControl(
                        options = types.map { it.code },
                        selectedIndex = types.indexOf(selectedBand.type).coerceAtLeast(0),
                        onSelect = { onUpdateBand(selectedBand.copy(type = types[it])) },
                    )
                }

                AppleInsetDivider()

                // Frequency
                val normFreq = PeqMath.freqToNormX(selectedBand.freqHz)
                AppleSliderRow(
                    title = "Frequency",
                    readout = "${"%.0f".format(selectedBand.freqHz)} Hz",
                    value = normFreq,
                    valueRange = 0f..1f,
                    onValueChange = { nx -> onUpdateBand(selectedBand.copy(freqHz = PeqMath.normXToFreq(nx))) },
                )

                AppleInsetDivider()

                // Gain with crisp Apple -0.1 / +0.1 stepper
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Gain", color = AppleColors.LabelPrimary, fontSize = 15.sp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AppleColors.TertiaryFill)
                                    .clickable {
                                        onUpdateBand(selectedBand.copy(gainDb = (selectedBand.gainDb - 0.1).coerceIn(-12.0, 12.0)))
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) { Text("−", color = AppleColors.LabelPrimary, fontSize = 15.sp) }

                            Text(
                                text = "${"%+.1f".format(selectedBand.gainDb)} dB",
                                style = TabularNumberStyle.copy(color = AppleColors.LabelPrimary, fontSize = 15.sp),
                            )

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AppleColors.TertiaryFill)
                                    .clickable {
                                        onUpdateBand(selectedBand.copy(gainDb = (selectedBand.gainDb + 0.1).coerceIn(-12.0, 12.0)))
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) { Text("+", color = AppleColors.LabelPrimary, fontSize = 15.sp) }
                        }
                    }
                    Slider(
                        value = selectedBand.gainDb.toFloat(),
                        onValueChange = { g -> onUpdateBand(selectedBand.copy(gainDb = g.toDouble())) },
                        valueRange = -12f..12f,
                        colors = SliderDefaults.colors(
                            thumbColor = AppleColors.SystemBlue,
                            activeTrackColor = AppleColors.SystemBlue,
                            inactiveTrackColor = AppleColors.TertiaryFill,
                        ),
                        modifier = Modifier.height(30.dp),
                    )
                }

                AppleInsetDivider()

                // Q Factor
                val qNorm = ((ln(selectedBand.q.coerceIn(0.3, 12.0)) - ln(0.3)) / (ln(12.0) - ln(0.3))).toFloat()
                AppleSliderRow(
                    title = "Q Factor",
                    readout = "${"%.2f".format(selectedBand.q)}",
                    value = qNorm,
                    valueRange = 0f..1f,
                    onValueChange = { qn ->
                        val newQ = kotlin.math.exp(ln(0.3) + qn * (ln(12.0) - ln(0.3)))
                        onUpdateBand(selectedBand.copy(q = newQ))
                    },
                )

                if (bands.size > 1) {
                    AppleInsetDivider()
                    AppleRow(
                        title = "Delete Band",
                        titleColor = AppleColors.SystemRed,
                        onClick = { onDeleteBand(selectedBand.id) },
                    )
                }
            }
        }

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

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = AppleColors.SecondarySurface,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Save Headphone Profile", style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = saveName,
                    onValueChange = { saveName = it },
                    placeholder = { Text("e.g. AirPods Pro 2 · Night", color = AppleColors.LabelTertiary) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (saveName.isNotBlank()) {
                        onSaveCustomPreset(saveName.trim())
                        saveName = ""
                    }
                    showSaveDialog = false
                }) { Text("Save", color = AppleColors.SystemBlue, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel", color = AppleColors.LabelSecondary) }
            },
        )
    }

    if (showEarSweepDialog) {
        EarCanalSweepDialog(
            onDismiss = { showEarSweepDialog = false },
            onInjectNotch = onInjectResonanceNotch,
        )
    }
}

@Composable
private fun AppleSliderRow(
    title: String,
    readout: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = AppleColors.LabelPrimary, fontSize = 15.sp)
            Text(readout, style = TabularNumberStyle.copy(color = AppleColors.LabelSecondary, fontSize = 15.sp))
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = AppleColors.SystemBlue,
                activeTrackColor = AppleColors.SystemBlue,
                inactiveTrackColor = AppleColors.TertiaryFill,
            ),
            modifier = Modifier.height(30.dp),
        )
    }
}
