package com.zerodb.audio.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerodb.audio.ui.theme.MonoReadoutStyle
import com.zerodb.audio.ui.theme.ZeroDbColors

/**
 * Studio-grade 2-channel L/R dBFS Peak Level Meter (-60 dB .. 0 dBFS)
 * inspired by RME ADI-2 DAC & FabFilter Pro-Q output meters.
 */
@Composable
fun StereoPeakMeter(
    peakLDb: Double,
    peakRDb: Double,
    clippedSamples: Long,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ZeroDbColors.ChassisSurface, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "OUTPUT dBFS",
                style = MonoReadoutStyle.copy(fontSize = 9.sp, color = ZeroDbColors.TextMuted),
            )
            Text(
                text = if (clippedSamples > 0) {
                    "CLIP ($clippedSamples)"
                } else {
                    "L ${formatDb(peakLDb)} · R ${formatDb(peakRDb)}"
                },
                style = MonoReadoutStyle.copy(
                    fontSize = 10.sp,
                    color = if (clippedSamples > 0) ZeroDbColors.PeakCrimson else ZeroDbColors.TextSecondary,
                ),
            )
        }

        MeterBar(channel = "L", db = peakLDb)
        MeterBar(channel = "R", db = peakRDb)
    }
}

@Composable
private fun MeterBar(channel: String, db: Double) {
    val norm = ((db.coerceIn(-60.0, 0.0) + 60.0) / 60.0).toFloat()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(channel, style = MonoReadoutStyle.copy(fontSize = 9.sp, color = ZeroDbColors.TextMuted))
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(5.dp),
        ) {
            val w = size.width
            val h = size.height
            drawRect(color = ZeroDbColors.SubtleGrid, size = Size(w, h))

            val fillW = w * norm
            if (fillW > 0f) {
                val color = when {
                    db >= -1.0 -> ZeroDbColors.PeakCrimson
                    db >= -6.0 -> ZeroDbColors.SignalAmber
                    else -> ZeroDbColors.SignalEmerald
                }
                drawRect(color = color, topLeft = Offset.Zero, size = Size(fillW, h))
            }

            // -6 dB reference tick
            val tick6 = w * (54f / 60f)
            drawLine(
                color = ZeroDbColors.ObsidianBg,
                start = Offset(tick6, 0f),
                end = Offset(tick6, h),
                strokeWidth = 1.5f,
            )
        }
    }
}

private fun formatDb(db: Double): String {
    return if (db <= -60.0) "-∞" else "${"%.1f".format(db)}"
}
