package com.zerodb.audio.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.zerodb.audio.MainActivity

/**
 * Shared snapshot read by the Jetpack Glance Home Screen Widget.
 */
object ZeroDbWidgetStateStore {
    private const val PREFS = "zerodb_widget_snapshot"

    fun save(
        context: Context,
        appName: String,
        trackTitle: String,
        trackArtist: String,
        profileName: String,
        dacUnlocked: Boolean,
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("app", appName)
            .putString("title", trackTitle)
            .putString("artist", trackArtist)
            .putString("profile", profileName)
            .putBoolean("dac_unlocked", dacUnlocked)
            .apply()
    }

    data class Snapshot(
        val appName: String,
        val trackTitle: String,
        val trackArtist: String,
        val profileName: String,
        val dacUnlocked: Boolean,
    )

    fun read(context: Context): Snapshot {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Snapshot(
            appName = p.getString("app", "0dB") ?: "0dB",
            trackTitle = p.getString("title", "No Active Playback") ?: "No Active Playback",
            trackArtist = p.getString("artist", "Tap to open 0dB") ?: "Tap to open 0dB",
            profileName = p.getString("profile", "Flat (Neutral)") ?: "Flat (Neutral)",
            dacUnlocked = p.getBoolean("dac_unlocked", false),
        )
    }
}

/**
 * Jetpack Glance Home Screen Widget showing live Spotify/TIDAL track, active IEM/headphone PEQ profile,
 * and USB-C DAC 0 dB status.
 */
class ZeroDbGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = ZeroDbWidgetStateStore.read(context)
        provideContent {
            ZeroDbWidgetContent(snap)
        }
    }

    companion object {
        suspend fun refreshAll(context: Context) {
            try {
                ZeroDbGlanceWidget().updateAll(context)
            } catch (_: Exception) {
            }
        }
    }
}

@Composable
private fun ZeroDbWidgetContent(snap: ZeroDbWidgetStateStore.Snapshot) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(20.dp)
            .background(Color(0xFF16181D))
            .clickable(actionStartActivity<MainActivity>())
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = snap.appName.uppercase(),
                style = TextStyle(
                    color = ColorProvider(Color(0xFFF0B429)),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = if (snap.dacUnlocked) "DAC 0.0 dB" else "0dB",
                style = TextStyle(
                    color = ColorProvider(
                        if (snap.dacUnlocked) Color(0xFF22C55E) else Color(0xFF9CA3AF),
                    ),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }

        Spacer(GlanceModifier.height(6.dp))

        Text(
            text = snap.trackTitle,
            maxLines = 1,
            style = TextStyle(
                color = ColorProvider(Color(0xFFF5F6F8)),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            ),
        )

        if (snap.trackArtist.isNotBlank()) {
            Text(
                text = snap.trackArtist,
                maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(Color(0xFF9CA3AF)),
                    fontSize = 12.sp,
                ),
            )
        }

        Spacer(GlanceModifier.height(8.dp))

        Text(
            text = "PEQ · ${snap.profileName}",
            maxLines = 1,
            style = TextStyle(
                color = ColorProvider(Color(0xFF9CA3AF)),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
    }
}

class ZeroDbGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ZeroDbGlanceWidget()
}
