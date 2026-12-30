package com.zerodb.audio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import com.zerodb.audio.audio.EarCanalSweepEngine
import com.zerodb.audio.audio.SweepChannel
import com.zerodb.audio.ui.theme.AppleColors
import com.zerodb.audio.ui.theme.TabularNumberStyle
import kotlinx.coroutines.delay
import kotlin.math.exp
import kotlin.math.ln

private const val SWEEP_MIN_HZ = 2000.0
private const val SWEEP_MAX_HZ = 12000.0

/**
 * 60-Second Personal Ear-Canal Resonance Calibrator ("EQ by Ear").
 * Synthesizes a click-free 48 kHz sine sweep so users can pinpoint their unique
 * 4–9 kHz IEM ear-canal resonance peak and inject a precision high-Q Notch band.
 */
@Composable
fun EarCanalSweepDialog(
    onDismiss: () -> Unit,
    onInjectNotch: (freqHz: Double, cutDb: Double, q: Double) -> Unit,
) {
    val engine = remember { EarCanalSweepEngine() }
    var isPlaying by remember { mutableStateOf(false) }
    var autoSweeping by remember { mutableStateOf(false) }
    var freqHz by remember { mutableDoubleStateOf(5500.0) }
    var levelDbfs by remember { mutableDoubleStateOf(-26.0) }
    var selectedChannel by remember { mutableStateOf(SweepChannel.BOTH) }
    var markedCount by remember { mutableIntStateOf(0) }
    var lastMarkedHz by remember { mutableStateOf<Int?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            engine.stop()
        }
    }

    LaunchedEffect(freqHz) { engine.setFrequencyHz(freqHz) }
    LaunchedEffect(levelDbfs) { engine.setLevelDbfs(levelDbfs) }
    LaunchedEffect(selectedChannel) { engine.setChannel(selectedChannel) }

    // Smooth 15-second logarithmic auto-sweep across 2 kHz -> 12 kHz
    LaunchedEffect(autoSweeping, isPlaying) {
        if (!autoSweeping || !isPlaying) return@LaunchedEffect
        val totalSteps = 300
        var norm = hzToSweepNorm(freqHz)
        if (norm > 0.96f) norm = 0f
        while (autoSweeping && isPlaying && norm < 1f) {
            norm = (norm + 1f / totalSteps).coerceAtMost(1f)
            freqHz = sweepNormToHz(norm)
            delay(50L)
        }
        autoSweeping = false
    }

    AlertDialog(
        onDismissRequest = {
            engine.stop()
            onDismiss()
        },
        containerColor = AppleColors.SecondarySurface,
        shape = RoundedCornerShape(18.dp),
        title = {
            Column {
                Text("Ear-Canal Resonance Scan", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Pinpoint sharp 4–9 kHz IEM peaks & tame sibilance",
                    color = AppleColors.LabelSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Frequency Readout Box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppleColors.SystemBackground)
                        .padding(vertical = 14.dp, horizontal = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "${"%,d".format(freqHz.toInt())} Hz",
                        style = TabularNumberStyle.copy(
                            color = if (isPlaying) AppleColors.SystemBlue else AppleColors.LabelPrimary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (isPlaying) {
                            "Tone Active · ${levelDbfs.toInt()} dBFS (${selectedChannel.label})"
                        } else {
                            "Safe soft-start oscillator · Pause music first"
                        },
                        color = AppleColors.LabelSecondary,
                        fontSize = 12.sp,
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Channel Selector (Both / Left / Right for ear-canal mismatch)
                AppleSegmentedControl(
                    options = SweepChannel.entries.map { it.label },
                    selectedIndex = SweepChannel.entries.indexOf(selectedChannel),
                    onSelect = { selectedChannel = SweepChannel.entries[it] },
                )

                Spacer(Modifier.height(14.dp))

                // Frequency Logarithmic Slider
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Sweep Frequency", color = AppleColors.LabelSecondary, fontSize = 12.sp)
                    Text("2 kHz – 12 kHz", color = AppleColors.LabelTertiary, fontSize = 12.sp)
                }
                Slider(
                    value = hzToSweepNorm(freqHz),
                    onValueChange = {
                        autoSweeping = false
                        freqHz = sweepNormToHz(it)
                    },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = AppleColors.SystemBlue,
                        activeTrackColor = AppleColors.SystemBlue,
                        inactiveTrackColor = AppleColors.TertiaryFill,
                    ),
                    modifier = Modifier.height(30.dp),
                )

                Spacer(Modifier.height(6.dp))

                // Safe Tone Volume Slider (-36 to -14 dBFS)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Tone Level (Safe Cap)", color = AppleColors.LabelSecondary, fontSize = 12.sp)
                    Text("${levelDbfs.toInt()} dBFS", style = TabularNumberStyle.copy(color = AppleColors.LabelTertiary, fontSize = 12.sp))
                }
                Slider(
                    value = levelDbfs.toFloat(),
                    onValueChange = { levelDbfs = it.toDouble() },
                    valueRange = -36f..-14f,
                    colors = SliderDefaults.colors(
                        thumbColor = AppleColors.LabelSecondary,
                        activeTrackColor = AppleColors.LabelSecondary,
                        inactiveTrackColor = AppleColors.TertiaryFill,
                    ),
                    modifier = Modifier.height(30.dp),
                )

                Spacer(Modifier.height(12.dp))

                // Play / Auto-Sweep Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isPlaying) AppleColors.SystemRed.copy(alpha = 0.22f) else AppleColors.TertiaryFill)
                            .clickable {
                                if (isPlaying) {
                                    autoSweeping = false
                                    engine.stop()
                                    isPlaying = false
                                } else {
                                    engine.setFrequencyHz(freqHz)
                                    engine.setLevelDbfs(levelDbfs)
                                    engine.setChannel(selectedChannel)
                                    engine.start()
                                    isPlaying = true
                                }
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (isPlaying) "Stop Tone" else "Play Tone",
                            color = if (isPlaying) AppleColors.SystemRed else AppleColors.LabelPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (autoSweeping) AppleColors.SystemBlue.copy(alpha = 0.22f) else AppleColors.TertiaryFill)
                            .clickable {
                                if (!isPlaying) {
                                    freqHz = SWEEP_MIN_HZ
                                    engine.setFrequencyHz(freqHz)
                                    engine.setLevelDbfs(levelDbfs)
                                    engine.setChannel(selectedChannel)
                                    engine.start()
                                    isPlaying = true
                                    autoSweeping = true
                                } else {
                                    autoSweeping = !autoSweeping
                                }
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (autoSweeping) "Pause Sweep" else "Auto Sweep",
                            color = if (autoSweeping) AppleColors.SystemBlue else AppleColors.LabelPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Primary Action: Inject Precision High-Q Notch
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(AppleColors.SystemBlue)
                        .clickable {
                            val marked = freqHz
                            onInjectNotch(marked, -3.0, 5.0)
                            markedCount++
                            lastMarkedHz = marked.toInt()
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Mark Sharp Peak (-3.0 dB · Q 5.0)",
                        color = AppleColors.OnAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                if (lastMarkedHz != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "✓ Added notch at ${"%,d".format(lastMarkedHz)} Hz ($markedCount added)",
                        color = AppleColors.SystemGreen,
                        fontSize = 12.sp,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                engine.stop()
                onDismiss()
            }) {
                Text("Done", color = AppleColors.SystemBlue, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

private fun hzToSweepNorm(hz: Double): Float {
    val lo = ln(SWEEP_MIN_HZ)
    val hi = ln(SWEEP_MAX_HZ)
    return ((ln(hz.coerceIn(SWEEP_MIN_HZ, SWEEP_MAX_HZ)) - lo) / (hi - lo)).toFloat()
}

private fun sweepNormToHz(norm: Float): Double {
    val lo = ln(SWEEP_MIN_HZ)
    val hi = ln(SWEEP_MAX_HZ)
    return exp(lo + norm.coerceIn(0f, 1f) * (hi - lo))
}
