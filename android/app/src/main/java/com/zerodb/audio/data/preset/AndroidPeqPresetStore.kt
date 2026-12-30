package com.zerodb.audio.data.preset

import android.content.Context
import com.zerodb.audio.domain.model.AppThemeMode
import com.zerodb.audio.domain.model.SavedPeqPreset
import com.zerodb.audio.domain.model.UserPreferencesSnapshot
import com.zerodb.audio.domain.port.PeqPresetStorePort
import org.json.JSONArray
import org.json.JSONObject

/**
 * Universal offline headphone, IEM, and TWS preset store.
 * Loads 100+ built-in profiles from `assets/autoeq_catalog.json` (zero INTERNET permission)
 * and persists user custom presets, per-device auto-switch bindings, and DAC target gain.
 */
class AndroidPeqPresetStore(appContext: Context) : PeqPresetStorePort {

    private val context = appContext.applicationContext

    companion object {
        private const val PREFS_NAME = "zerodb_prefs_v2"
        private const val KEY_ACTIVE_PRESET = "active_preset_id"
        private const val KEY_PEQ_ENABLED = "peq_enabled"
        private const val KEY_GLOBAL_MIX = "global_mix_enabled"
        private const val KEY_CEILING_DB = "digital_ceiling_db"
        private const val KEY_NOTIF_CONTROLS = "notification_controls_enabled"
        private const val KEY_AUTO_SWITCH = "auto_switch_by_device"
        private const val KEY_AUTO_UNLOCK_USB = "auto_unlock_usb_on_plug"
        private const val KEY_BT_HEADROOM = "bt_aac_headroom_enabled"
        private const val KEY_DAC_TARGET_GAIN = "dac_target_gain_db"
        private const val KEY_MACRO_TILT = "macro_tilt_db_per_oct"
        private const val KEY_MACRO_BASS = "macro_bass_shelf_db"
        private const val KEY_DAC_VRMS_OVERRIDE = "dac_vrms_override"
        private const val KEY_IEM_SENSITIVITY = "iem_sensitivity_db_per_vrms"
        private const val KEY_THEME_MODE = "app_theme_mode"
        private const val KEY_DEVICE_BINDINGS = "device_profile_bindings_json"
        private const val KEY_CUSTOM_PRESETS = "custom_presets_json"

        fun defaultSensitivityDbPerVrms(presetId: String, category: String): Float {
            return when {
                presetId.contains("monarch_mk4") -> 126.0f
                presetId.contains("monarch_mk3") -> 120.0f
                presetId.contains("monarch_mk2") -> 118.0f
                presetId.contains("hype4") -> 121.0f
                presetId.contains("blessing3") || presetId.contains("dusk") -> 120.0f
                presetId.contains("hexa") || presetId.contains("zero_red") -> 117.0f
                presetId.contains("ie600") || presetId.contains("ie900") -> 118.0f
                presetId.contains("hd600") || presetId.contains("hd650") -> 105.0f
                presetId.contains("hd800s") -> 107.0f
                presetId.contains("sundara") || presetId.contains("edition_xs") -> 109.0f
                presetId.contains("airpods_max") -> 110.0f
                category.equals("Over-Ear", true) -> 108.0f
                category.equals("Wireless / TWS", true) -> 112.0f
                else -> 118.0f
            }
        }

        val FALLBACK_PRESETS: List<SavedPeqPreset> = listOf(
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
        )
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var cachedCatalog: List<SavedPeqPreset>? = null

    override fun loadBuiltInCatalog(): List<SavedPeqPreset> {
        cachedCatalog?.let { return it }
        val loaded = try {
            val raw = context.assets.open("autoeq_catalog.json").bufferedReader().use { it.readText() }
            val arr = JSONArray(raw)
            val list = ArrayList<SavedPeqPreset>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list += SavedPeqPreset(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    category = obj.optString("category", "IEM"),
                    subtitle = obj.optString("subtitle", "AutoEq Reference"),
                    parametricEqTxt = obj.getString("eq"),
                    isBuiltIn = true,
                )
            }
            if (list.isNotEmpty()) list else FALLBACK_PRESETS
        } catch (_: Exception) {
            FALLBACK_PRESETS
        }
        cachedCatalog = loaded
        return loaded
    }

    override fun loadPreferences(): UserPreferencesSnapshot {
        val activeId = prefs.getString(KEY_ACTIVE_PRESET, "flat_neutral") ?: "flat_neutral"
        val enabled = prefs.getBoolean(KEY_PEQ_ENABLED, false)
        val globalMix = prefs.getBoolean(KEY_GLOBAL_MIX, false)
        val ceiling = prefs.getFloat(KEY_CEILING_DB, 0.0f).toDouble()
        val notifControls = prefs.getBoolean(KEY_NOTIF_CONTROLS, false)
        val autoSwitch = prefs.getBoolean(KEY_AUTO_SWITCH, true)
        val autoUnlockUsb = prefs.getBoolean(KEY_AUTO_UNLOCK_USB, false)
        val btHeadroom = prefs.getBoolean(KEY_BT_HEADROOM, true)
        val dacTargetGain = prefs.getFloat(KEY_DAC_TARGET_GAIN, 0.0f).coerceIn(-30f, 0f)
        val macroTilt = prefs.getFloat(KEY_MACRO_TILT, 0.0f).coerceIn(-2.0f, 2.0f)
        val macroBass = prefs.getFloat(KEY_MACRO_BASS, 0.0f).coerceIn(-6.0f, 6.0f)
        val dacVrmsOverride = prefs.getFloat(KEY_DAC_VRMS_OVERRIDE, 0.0f).coerceIn(0f, 8f)
        val iemSensitivity = prefs.getFloat(KEY_IEM_SENSITIVITY, 120.0f).coerceIn(85f, 135f)
        val themeMode = AppThemeMode.fromId(prefs.getString(KEY_THEME_MODE, AppThemeMode.DAYLIGHT.id))
        val bindings = parseDeviceBindings(prefs.getString(KEY_DEVICE_BINDINGS, "{}") ?: "{}")
        val customs = parseCustomPresets(prefs.getString(KEY_CUSTOM_PRESETS, "[]") ?: "[]")

        return UserPreferencesSnapshot(
            activePresetId = activeId,
            peqEnabled = enabled,
            globalMixEnabled = globalMix,
            digitalCeilingDb = ceiling,
            notificationControlsEnabled = notifControls,
            autoSwitchByDevice = autoSwitch,
            autoUnlockUsbOnPlug = autoUnlockUsb,
            btAacHeadroomEnabled = btHeadroom,
            dacTargetGainDb = dacTargetGain,
            macroTiltDbPerOct = macroTilt,
            macroBassShelfDb = macroBass,
            dacVrmsOverride = dacVrmsOverride,
            iemSensitivityDbPerVrms = iemSensitivity,
            themeMode = themeMode,
            deviceProfileMap = bindings,
            customPresets = customs,
        )
    }

    override fun saveState(
        activePresetId: String,
        peqEnabled: Boolean,
        globalMixEnabled: Boolean,
        digitalCeilingDb: Double,
        notificationControlsEnabled: Boolean,
        autoSwitchByDevice: Boolean,
        autoUnlockUsbOnPlug: Boolean,
        btAacHeadroomEnabled: Boolean,
        dacTargetGainDb: Float,
        macroTiltDbPerOct: Float,
        macroBassShelfDb: Float,
        dacVrmsOverride: Float,
        iemSensitivityDbPerVrms: Float,
        themeMode: AppThemeMode,
    ) {
        prefs.edit()
            .putString(KEY_ACTIVE_PRESET, activePresetId)
            .putBoolean(KEY_PEQ_ENABLED, peqEnabled)
            .putBoolean(KEY_GLOBAL_MIX, globalMixEnabled)
            .putFloat(KEY_CEILING_DB, digitalCeilingDb.toFloat())
            .putBoolean(KEY_NOTIF_CONTROLS, notificationControlsEnabled)
            .putBoolean(KEY_AUTO_SWITCH, autoSwitchByDevice)
            .putBoolean(KEY_AUTO_UNLOCK_USB, autoUnlockUsbOnPlug)
            .putBoolean(KEY_BT_HEADROOM, btAacHeadroomEnabled)
            .putFloat(KEY_DAC_TARGET_GAIN, dacTargetGainDb.coerceIn(-30f, 0f))
            .putFloat(KEY_MACRO_TILT, macroTiltDbPerOct.coerceIn(-2.0f, 2.0f))
            .putFloat(KEY_MACRO_BASS, macroBassShelfDb.coerceIn(-6.0f, 6.0f))
            .putFloat(KEY_DAC_VRMS_OVERRIDE, dacVrmsOverride.coerceIn(0f, 8f))
            .putFloat(KEY_IEM_SENSITIVITY, iemSensitivityDbPerVrms.coerceIn(85f, 135f))
            .putString(KEY_THEME_MODE, themeMode.id)
            .apply()
    }

    override fun saveDeviceProfileBinding(deviceKey: String, presetId: String) {
        val map = parseDeviceBindings(prefs.getString(KEY_DEVICE_BINDINGS, "{}") ?: "{}").toMutableMap()
        map[deviceKey] = presetId
        prefs.edit().putString(KEY_DEVICE_BINDINGS, serializeDeviceBindings(map)).apply()
    }

    override fun clearDeviceProfileBinding(deviceKey: String) {
        val map = parseDeviceBindings(prefs.getString(KEY_DEVICE_BINDINGS, "{}") ?: "{}").toMutableMap()
        map.remove(deviceKey)
        prefs.edit().putString(KEY_DEVICE_BINDINGS, serializeDeviceBindings(map)).apply()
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

    private fun parseDeviceBindings(json: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        try {
            val obj = JSONObject(json)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                out[k] = obj.getString(k)
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun serializeDeviceBindings(map: Map<String, String>): String {
        val obj = JSONObject()
        for ((k, v) in map) obj.put(k, v)
        return obj.toString()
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
