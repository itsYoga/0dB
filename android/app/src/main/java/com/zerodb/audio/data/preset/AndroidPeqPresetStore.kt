package com.zerodb.audio.data.preset

import android.content.Context
import com.zerodb.audio.domain.model.SavedPeqPreset
import com.zerodb.audio.domain.model.UserPreferencesSnapshot
import com.zerodb.audio.domain.port.PeqPresetStorePort
import org.json.JSONArray
import org.json.JSONObject

/**
 * Universal headphone, IEM, and TWS preset store.
 * Defaults strictly to Flat (Neutral · 0.0 dB) so every user and every headphone works cleanly out of the box.
 */
class AndroidPeqPresetStore(appContext: Context) : PeqPresetStorePort {

    companion object {
        private const val PREFS_NAME = "zerodb_prefs_v2"
        private const val KEY_ACTIVE_PRESET = "active_preset_id"
        private const val KEY_PEQ_ENABLED = "peq_enabled"
        private const val KEY_GLOBAL_MIX = "global_mix_enabled"
        private const val KEY_CEILING_DB = "digital_ceiling_db"
        private const val KEY_NOTIF_CONTROLS = "notification_controls_enabled"
        private const val KEY_CUSTOM_PRESETS = "custom_presets_json"

        val BUILTIN_PRESETS: List<SavedPeqPreset> = listOf(
            SavedPeqPreset(
                id = "flat_neutral",
                name = "Flat (Neutral)",
                category = "Reference",
                subtitle = "0.0 dB · Uncolored Studio Reference",
                parametricEqTxt = """
                    Filter 1: ON LSC Fc 100.0 Hz Gain 0.00 dB Q 0.71
                    Filter 2: ON PK Fc 1000.0 Hz Gain 0.00 dB Q 1.41
                    Filter 3: ON HSC Fc 10000.0 Hz Gain 0.00 dB Q 0.71
                """.trimIndent(),
                isBuiltIn = true,
            ),
            SavedPeqPreset(
                id = "harman_bass_tilt",
                name = "Sub-Bass Lift",
                category = "Reference",
                subtitle = "+2.5 dB Sub-Bass · Clean Mids",
                parametricEqTxt = """
                    Filter 1: ON LSC Fc 90.0 Hz Gain 2.50 dB Q 0.71
                    Filter 2: ON PK Fc 250.0 Hz Gain -0.80 dB Q 1.20
                    Filter 3: ON HSC Fc 11000.0 Hz Gain 0.50 dB Q 0.71
                """.trimIndent(),
                isBuiltIn = true,
            ),
            SavedPeqPreset(
                id = "apple_airpods_pro_2",
                name = "Apple AirPods Pro 2",
                category = "Wireless / TWS",
                subtitle = "Balanced Reference Target",
                parametricEqTxt = """
                    Filter 1: ON LSC Fc 85.0 Hz Gain -1.20 dB Q 0.71
                    Filter 2: ON PK Fc 1800.0 Hz Gain 1.10 dB Q 1.80
                    Filter 3: ON PK Fc 4800.0 Hz Gain -1.50 dB Q 3.00
                    Filter 4: ON HSC Fc 11500.0 Hz Gain 1.20 dB Q 0.71
                """.trimIndent(),
                isBuiltIn = true,
            ),
            SavedPeqPreset(
                id = "sony_wh1000xm5",
                name = "Sony WH-1000XM5",
                category = "Over-Ear",
                subtitle = "Tight Bass · Clear Vocals",
                parametricEqTxt = """
                    Filter 1: ON LSC Fc 110.0 Hz Gain -3.50 dB Q 0.71
                    Filter 2: ON PK Fc 240.0 Hz Gain -2.40 dB Q 1.10
                    Filter 3: ON PK Fc 2800.0 Hz Gain 2.20 dB Q 1.60
                    Filter 4: ON HSC Fc 10000.0 Hz Gain 1.50 dB Q 0.71
                """.trimIndent(),
                isBuiltIn = true,
            ),
            SavedPeqPreset(
                id = "sennheiser_hd600",
                name = "Sennheiser HD 600",
                category = "Over-Ear",
                subtitle = "Sub-Bass Extension",
                parametricEqTxt = """
                    Filter 1: ON LSC Fc 75.0 Hz Gain 4.20 dB Q 0.71
                    Filter 2: ON PK Fc 180.0 Hz Gain -1.10 dB Q 1.10
                    Filter 3: ON PK Fc 3500.0 Hz Gain -1.40 dB Q 2.60
                    Filter 4: ON HSC Fc 12000.0 Hz Gain 1.00 dB Q 0.71
                """.trimIndent(),
                isBuiltIn = true,
            ),
            SavedPeqPreset(
                id = "sennheiser_ie600",
                name = "Sennheiser IE 600",
                category = "IEM",
                subtitle = "Treble Tame · Vocal Balance",
                parametricEqTxt = """
                    Filter 1: ON LSC Fc 80.0 Hz Gain -1.20 dB Q 0.71
                    Filter 2: ON PK Fc 1800.0 Hz Gain 1.20 dB Q 1.50
                    Filter 3: ON PK Fc 7800.0 Hz Gain -3.20 dB Q 4.00
                    Filter 4: ON HSC Fc 11500.0 Hz Gain -1.50 dB Q 0.71
                """.trimIndent(),
                isBuiltIn = true,
            ),
            SavedPeqPreset(
                id = "moondrop_blessing3",
                name = "Moondrop Blessing 3",
                category = "IEM",
                subtitle = "Sub-Bass & Upper-Mid Smooth",
                parametricEqTxt = """
                    Filter 1: ON LSC Fc 95.0 Hz Gain 2.80 dB Q 0.71
                    Filter 2: ON PK Fc 3100.0 Hz Gain -1.80 dB Q 2.10
                    Filter 3: ON PK Fc 6200.0 Hz Gain -1.50 dB Q 3.50
                    Filter 4: ON HSC Fc 12500.0 Hz Gain 1.00 dB Q 0.71
                """.trimIndent(),
                isBuiltIn = true,
            ),
            SavedPeqPreset(
                id = "truthear_hexa",
                name = "Truthear HEXA",
                category = "IEM",
                subtitle = "Warm Tilt · Dynamic Bass",
                parametricEqTxt = """
                    Filter 1: ON LSC Fc 105.0 Hz Gain 3.20 dB Q 0.71
                    Filter 2: ON PK Fc 2600.0 Hz Gain -1.00 dB Q 2.00
                    Filter 3: ON HSC Fc 10000.0 Hz Gain 1.00 dB Q 0.71
                """.trimIndent(),
                isBuiltIn = true,
            ),
            SavedPeqPreset(
                id = "thieaudio_monarch_mk4_std",
                name = "Thieaudio Monarch MKIV",
                category = "IEM",
                subtitle = "Standard Switch · Studio Neutral",
                parametricEqTxt = """
                    Filter 1: ON LSC Fc 85.0 Hz Gain 1.00 dB Q 0.71
                    Filter 2: ON PK Fc 220.0 Hz Gain -0.60 dB Q 1.40
                    Filter 3: ON PK Fc 2800.0 Hz Gain -1.00 dB Q 2.20
                    Filter 4: ON PK Fc 5600.0 Hz Gain -0.80 dB Q 3.50
                    Filter 5: ON HSC Fc 11000.0 Hz Gain 0.60 dB Q 0.71
                """.trimIndent(),
                isBuiltIn = true,
            ),
            SavedPeqPreset(
                id = "thieaudio_monarch_mk4_rumble",
                name = "Thieaudio Monarch MKIV",
                category = "IEM",
                subtitle = "Rumble Switch · Bass Boosted",
                parametricEqTxt = """
                    Filter 1: ON LSC Fc 65.0 Hz Gain 0.50 dB Q 0.71
                    Filter 2: ON PK Fc 250.0 Hz Gain -1.50 dB Q 1.20
                    Filter 3: ON PK Fc 3200.0 Hz Gain 0.80 dB Q 2.00
                    Filter 4: ON HSC Fc 12000.0 Hz Gain 0.50 dB Q 0.71
                """.trimIndent(),
                isBuiltIn = true,
            ),
        )
    }

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun loadPreferences(): UserPreferencesSnapshot {
        val activeId = prefs.getString(KEY_ACTIVE_PRESET, "flat_neutral") ?: "flat_neutral"
        // Default OFF on fresh install so launching 0dB never interferes with active Spotify/TIDAL audio
        val enabled = prefs.getBoolean(KEY_PEQ_ENABLED, false)
        val globalMix = prefs.getBoolean(KEY_GLOBAL_MIX, false)
        val ceiling = prefs.getFloat(KEY_CEILING_DB, 0.0f).toDouble()
        val notifControls = prefs.getBoolean(KEY_NOTIF_CONTROLS, false)
        val customs = parseCustomPresets(prefs.getString(KEY_CUSTOM_PRESETS, "[]") ?: "[]")

        return UserPreferencesSnapshot(
            activePresetId = activeId,
            peqEnabled = enabled,
            globalMixEnabled = globalMix,
            digitalCeilingDb = ceiling,
            notificationControlsEnabled = notifControls,
            customPresets = customs,
        )
    }

    override fun saveState(
        activePresetId: String,
        peqEnabled: Boolean,
        globalMixEnabled: Boolean,
        digitalCeilingDb: Double,
        notificationControlsEnabled: Boolean,
    ) {
        prefs.edit()
            .putString(KEY_ACTIVE_PRESET, activePresetId)
            .putBoolean(KEY_PEQ_ENABLED, peqEnabled)
            .putBoolean(KEY_GLOBAL_MIX, globalMixEnabled)
            .putFloat(KEY_CEILING_DB, digitalCeilingDb.toFloat())
            .putBoolean(KEY_NOTIF_CONTROLS, notificationControlsEnabled)
            .apply()
    }

    override fun saveCustomPreset(preset: SavedPeqPreset) {
        val existing = loadPreferences().customPresets.filterNot { it.id == preset.id }
        val updated = listOf(preset.copy(isBuiltIn = false)) + existing
        prefs.edit().putString(KEY_CUSTOM_PRESETS, serializeCustomPresets(updated)).apply()
    }

    override fun deleteCustomPreset(id: String) {
        val updated = loadPreferences().customPresets.filterNot { it.id == id }
        prefs.edit().putString(KEY_CUSTOM_PRESETS, serializeCustomPresets(updated)).apply()
    }

    private fun parseCustomPresets(json: String): List<SavedPeqPreset> {
        val list = mutableListOf<SavedPeqPreset>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list += SavedPeqPreset(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    category = obj.optString("category", "Saved"),
                    subtitle = obj.optString("subtitle", "Custom PEQ"),
                    parametricEqTxt = obj.getString("eq"),
                    isBuiltIn = false,
                )
            }
        } catch (_: Exception) {
        }
        return list
    }

    private fun serializeCustomPresets(presets: List<SavedPeqPreset>): String {
        val arr = JSONArray()
        for (p in presets) {
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("category", p.category)
                    .put("subtitle", p.subtitle)
                    .put("eq", p.parametricEqTxt),
            )
        }
        return arr.toString()
    }
}
