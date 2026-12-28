package com.zerodb.audio.data.preset

import android.content.Context
import com.zerodb.audio.domain.model.SavedPeqPreset
import com.zerodb.audio.domain.model.UserPreferencesSnapshot
import com.zerodb.audio.domain.port.PeqPresetStorePort
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local persistent store for PEQ presets, curated audiophile IEM profiles, and Anti-Blast settings.
 * Uses Android SharedPreferences + org.json (zero extra dependencies, instant startup).
 */
class AndroidPeqPresetStore(appContext: Context) : PeqPresetStorePort {

    companion object {
        private const val PREFS_NAME = "zerodb_studio_prefs"
        private const val KEY_ACTIVE_PRESET = "active_preset_id"
        private const val KEY_PEQ_BYPASSED = "peq_bypassed"
        private const val KEY_CEILING_DB = "digital_ceiling_db"
        private const val KEY_CUSTOM_PRESETS = "custom_presets_json"

        val BUILTIN_PRESETS: List<SavedPeqPreset> = listOf(
            SavedPeqPreset(
                id = "monarch_mk4_standard",
                name = "Thieaudio Monarch MKIV",
                subtitle = "STANDARD Switch · Studio Neutral",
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
                id = "monarch_mk4_rumble",
                name = "Thieaudio Monarch MKIV",
                subtitle = "RUMBLE Switch · Bass Boosted",
                parametricEqTxt = """
                    Filter 1: ON LSC Fc 65.0 Hz Gain 0.50 dB Q 0.71
                    Filter 2: ON PK Fc 250.0 Hz Gain -1.50 dB Q 1.20
                    Filter 3: ON PK Fc 3200.0 Hz Gain 0.80 dB Q 2.00
                    Filter 4: ON HSC Fc 12000.0 Hz Gain 0.50 dB Q 0.71
                """.trimIndent(),
                isBuiltIn = true,
            ),
            SavedPeqPreset(
                id = "moondrop_blessing3",
                name = "Moondrop Blessing 3",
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
                id = "sennheiser_ie600",
                name = "Sennheiser IE 600",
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
                id = "truthear_hexa",
                name = "Truthear HEXA",
                subtitle = "Warm Tilt · Dynamic Bass",
                parametricEqTxt = """
                    Filter 1: ON LSC Fc 105.0 Hz Gain 3.20 dB Q 0.71
                    Filter 2: ON PK Fc 2600.0 Hz Gain -1.00 dB Q 2.00
                    Filter 3: ON HSC Fc 10000.0 Hz Gain 1.00 dB Q 0.71
                """.trimIndent(),
                isBuiltIn = true,
            ),
            SavedPeqPreset(
                id = "flat_reference",
                name = "Flat Reference",
                subtitle = "0.0 dB · Neutral Starting Point",
                parametricEqTxt = """
                    Filter 1: ON LSC Fc 100.0 Hz Gain 0.00 dB Q 0.71
                    Filter 2: ON PK Fc 1000.0 Hz Gain 0.00 dB Q 1.41
                    Filter 3: ON HSC Fc 10000.0 Hz Gain 0.00 dB Q 0.71
                """.trimIndent(),
                isBuiltIn = true,
            ),
        )
    }

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun loadPreferences(): UserPreferencesSnapshot {
        val activeId = prefs.getString(KEY_ACTIVE_PRESET, BUILTIN_PRESETS.first().id)
            ?: BUILTIN_PRESETS.first().id
        val bypassed = prefs.getBoolean(KEY_PEQ_BYPASSED, false)
        val ceiling = prefs.getFloat(KEY_CEILING_DB, -6.0f).toDouble()
        val customs = parseCustomPresets(prefs.getString(KEY_CUSTOM_PRESETS, "[]") ?: "[]")

        return UserPreferencesSnapshot(
            activePresetId = activeId,
            peqBypassed = bypassed,
            digitalCeilingDb = ceiling,
            customPresets = customs,
        )
    }

    override fun saveState(activePresetId: String, peqBypassed: Boolean, digitalCeilingDb: Double) {
        prefs.edit()
            .putString(KEY_ACTIVE_PRESET, activePresetId)
            .putBoolean(KEY_PEQ_BYPASSED, peqBypassed)
            .putFloat(KEY_CEILING_DB, digitalCeilingDb.toFloat())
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
            val obj = JSONObject()
                .put("id", p.id)
                .put("name", p.name)
                .put("subtitle", p.subtitle)
                .put("eq", p.parametricEqTxt)
            arr.put(obj)
        }
        return arr.toString()
    }
}
