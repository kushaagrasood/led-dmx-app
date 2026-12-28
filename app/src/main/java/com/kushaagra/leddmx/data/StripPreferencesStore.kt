package com.kushaagra.leddmx.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kushaagra.leddmx.ble.LedDmxProtocol
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.ledDmxDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "leddmx_prefs"
)

class StripPreferencesStore(context: Context) {

    private val dataStore: DataStore<Preferences> = context.applicationContext.ledDmxDataStore

    val preferences: Flow<StripPreferences> = dataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { prefs -> prefs.toStripPreferences() }

    suspend fun setDevice(mac: String, name: String) {
        dataStore.edit { prefs ->
            prefs[Keys.DEVICE_MAC] = mac
            prefs[Keys.DEVICE_NAME] = name
        }
    }

    suspend fun setPixelCount(count: Int) {
        val clamped = count.coerceIn(LedDmxProtocol.MIN_PIXELS, LedDmxProtocol.MAX_PIXELS)
        dataStore.edit { prefs ->
            prefs[Keys.PIXEL_COUNT] = clamped
        }
    }

    suspend fun setRgbOrder(order: RgbOrder) {
        dataStore.edit { prefs ->
            prefs[Keys.RGB_ORDER] = order.code
        }
    }

    suspend fun setChipConfig(pixelCount: Int, rgbOrder: RgbOrder) {
        val clamped = pixelCount.coerceIn(LedDmxProtocol.MIN_PIXELS, LedDmxProtocol.MAX_PIXELS)
        dataStore.edit { prefs ->
            prefs[Keys.PIXEL_COUNT] = clamped
            prefs[Keys.RGB_ORDER] = rgbOrder.code
        }
    }

    suspend fun setActiveModeCode(code: Int) {
        val clamped = code.coerceIn(0, 255)
        dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_MODE_CODE] = clamped
        }
    }

    suspend fun setModeSpeed(speed: Int) {
        val clamped = speed.coerceIn(0, 100)
        dataStore.edit { prefs ->
            prefs[Keys.MODE_SPEED] = clamped
        }
    }

    suspend fun setModeDirection(reverse: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.IS_MODE_REVERSE] = reverse
        }
    }

    suspend fun setModePlaying(playing: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.IS_MODE_PLAYING] = playing
        }
    }

    suspend fun setActiveModeAndPlaying(code: Int, playing: Boolean) {
        val clamped = code.coerceIn(0, 255)
        dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_MODE_CODE] = clamped
            prefs[Keys.IS_MODE_PLAYING] = playing
        }
    }

    suspend fun setPowerOn(on: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.POWER_ON] = on
        }
    }

    suspend fun setColor(color: RgbColor) {
        val clamped = color.clamped()
        dataStore.edit { prefs ->
            prefs[Keys.COLOR_R] = clamped.r
            prefs[Keys.COLOR_G] = clamped.g
            prefs[Keys.COLOR_B] = clamped.b
        }
    }

    suspend fun setBrightness(brightness: Int) {
        val clamped = brightness.coerceIn(
            LedDmxProtocol.MIN_BRIGHTNESS,
            LedDmxProtocol.MAX_BRIGHTNESS
        )
        dataStore.edit { prefs ->
            prefs[Keys.BRIGHTNESS] = clamped
            prefs[Keys.RESTORE_FULL_BRIGHTNESS_ON_POWER_ON] = false
        }
    }

    suspend fun setKelvin(kelvin: Int) {
        val clamped = kelvin.coerceIn(LedDmxProtocol.MIN_KELVIN, LedDmxProtocol.MAX_KELVIN)
        dataStore.edit { prefs ->
            prefs[Keys.KELVIN] = clamped
        }
    }

    suspend fun setKelvinAndColor(kelvin: Int, color: RgbColor) {
        val clampedKelvin = kelvin.coerceIn(LedDmxProtocol.MIN_KELVIN, LedDmxProtocol.MAX_KELVIN)
        val clampedColor = color.clamped()
        dataStore.edit { prefs ->
            prefs[Keys.KELVIN] = clampedKelvin
            prefs[Keys.COLOR_R] = clampedColor.r
            prefs[Keys.COLOR_G] = clampedColor.g
            prefs[Keys.COLOR_B] = clampedColor.b
        }
    }

    suspend fun addCustomSwatch(color: RgbColor) {
        val clamped = color.clamped()
        val hex = clamped.toHex()
        dataStore.edit { prefs ->
            val current = decodeSwatches(prefs[Keys.CUSTOM_SWATCHES])
            if (current.any { it.toHex().equals(hex, ignoreCase = true) }) {
                return@edit
            }
            val updated = (current + clamped).takeLast(MAX_CUSTOM_SWATCHES)
            prefs[Keys.CUSTOM_SWATCHES] = encodeSwatches(updated)
        }
    }

    suspend fun removeCustomSwatch(color: RgbColor) {
        val hex = color.clamped().toHex()
        dataStore.edit { prefs ->
            val current = decodeSwatches(prefs[Keys.CUSTOM_SWATCHES])
            val updated = current.filterNot { it.toHex().equals(hex, ignoreCase = true) }
            prefs[Keys.CUSTOM_SWATCHES] = encodeSwatches(updated)
        }
    }

    suspend fun resetCustomSwatchesToDefaults() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.CUSTOM_SWATCHES)
        }
    }

    suspend fun setColorScheme(scheme: AppColorScheme) {
        dataStore.edit { prefs ->
            prefs[Keys.COLOR_SCHEME] = scheme.id
        }
    }

    suspend fun setStripMicEqMode(mode: StripMicEqMode) {
        dataStore.edit { prefs ->
            prefs[Keys.STRIP_MIC_EQ_MODE] = mode.code
        }
    }

    suspend fun setStripMicMusicChannel(isMusicChannel: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.STRIP_MIC_MUSIC_CHANNEL] = isMusicChannel
        }
    }

    suspend fun setStripMicSensitivity(sensitivity: Int) {
        val clamped = sensitivity.coerceIn(0, 100)
        dataStore.edit { prefs ->
            prefs[Keys.STRIP_MIC_SENSITIVITY] = clamped
        }
    }

    suspend fun setBeatPalette(palette: BeatPalette) {
        dataStore.edit { prefs ->
            prefs[Keys.BEAT_PALETTE] = palette.id
        }
    }

    suspend fun setBeatReactivity(reactivity: Int) {
        val clamped = reactivity.coerceIn(0, 100)
        dataStore.edit { prefs ->
            prefs[Keys.BEAT_REACTIVITY] = clamped
        }
    }

    suspend fun setScheduleAlertsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SCHEDULE_ALERTS_ENABLED] = enabled
        }
    }

    suspend fun setActiveLightSource(source: ActiveLightSource) {
        dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_LIGHT_SOURCE] = source.id
        }
    }

    suspend fun setRestoreFullBrightnessOnPowerOn(restore: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.RESTORE_FULL_BRIGHTNESS_ON_POWER_ON] = restore
        }
    }

    suspend fun setQuickScenesSeeded(seeded: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.QUICK_SCENES_SEEDED] = seeded
        }
    }

    suspend fun wakePowerOnWithFullBrightness() {
        dataStore.edit { prefs ->
            prefs[Keys.POWER_ON] = true
            prefs[Keys.BRIGHTNESS] = LedDmxProtocol.MAX_BRIGHTNESS
            prefs[Keys.RESTORE_FULL_BRIGHTNESS_ON_POWER_ON] = false
        }
    }

    suspend fun completeSleepPowerOff() {
        dataStore.edit { prefs ->
            prefs[Keys.POWER_ON] = false
            prefs[Keys.RESTORE_FULL_BRIGHTNESS_ON_POWER_ON] = true
        }
    }

    suspend fun setPowerOffAndClearRestore() {
        dataStore.edit { prefs ->
            prefs[Keys.POWER_ON] = false
            prefs[Keys.RESTORE_FULL_BRIGHTNESS_ON_POWER_ON] = false
        }
    }

    suspend fun applyQuickScene(scene: QuickScene) {
        val clampedBrightness = scene.brightness.coerceIn(
            LedDmxProtocol.MIN_BRIGHTNESS,
            LedDmxProtocol.MAX_BRIGHTNESS
        )
        val resolvedKelvin = scene.kelvin?.coerceIn(
            LedDmxProtocol.MIN_KELVIN,
            LedDmxProtocol.MAX_KELVIN
        )
        val resolvedColor = if (scene.targetType == SceneTargetType.KELVIN && resolvedKelvin != null) {
            LedDmxProtocol.kelvinToRgb(resolvedKelvin)
        } else {
            scene.color.clamped()
        }
        val targetSource = if (scene.targetType == SceneTargetType.DMX_MODE) {
            ActiveLightSource.DMX_MODE
        } else {
            ActiveLightSource.SOLID_COLOR
        }
        dataStore.edit { prefs ->
            prefs[Keys.POWER_ON] = true
            prefs[Keys.RESTORE_FULL_BRIGHTNESS_ON_POWER_ON] = false
            prefs[Keys.COLOR_R] = resolvedColor.r
            prefs[Keys.COLOR_G] = resolvedColor.g
            prefs[Keys.COLOR_B] = resolvedColor.b
            prefs[Keys.BRIGHTNESS] = clampedBrightness
            prefs[Keys.ACTIVE_LIGHT_SOURCE] = targetSource.id
            if (resolvedKelvin != null) {
                prefs[Keys.KELVIN] = resolvedKelvin
            }
            if (scene.targetType == SceneTargetType.DMX_MODE && scene.modeCode != null) {
                prefs[Keys.ACTIVE_MODE_CODE] = scene.modeCode.coerceIn(0, 255)
                prefs[Keys.MODE_SPEED] = scene.modeSpeed.coerceIn(0, 100)
                prefs[Keys.IS_MODE_PLAYING] = true
            }
        }
    }

    private fun Preferences.toStripPreferences(): StripPreferences {
        val defaults = StripPreferences()
        val r = (this[Keys.COLOR_R] ?: defaults.color.r).coerceIn(0, 255)
        val g = (this[Keys.COLOR_G] ?: defaults.color.g).coerceIn(0, 255)
        val b = (this[Keys.COLOR_B] ?: defaults.color.b).coerceIn(0, 255)
        return StripPreferences(
            deviceMac = this[Keys.DEVICE_MAC] ?: defaults.deviceMac,
            deviceName = this[Keys.DEVICE_NAME] ?: defaults.deviceName,
            pixelCount = (this[Keys.PIXEL_COUNT] ?: defaults.pixelCount)
                .coerceIn(LedDmxProtocol.MIN_PIXELS, LedDmxProtocol.MAX_PIXELS),
            rgbOrder = RgbOrder.fromCode(this[Keys.RGB_ORDER] ?: defaults.rgbOrder.code),
            isPowerOn = this[Keys.POWER_ON] ?: defaults.isPowerOn,
            color = RgbColor(r, g, b),
            brightness = (this[Keys.BRIGHTNESS] ?: defaults.brightness)
                .coerceIn(LedDmxProtocol.MIN_BRIGHTNESS, LedDmxProtocol.MAX_BRIGHTNESS),
            kelvin = (this[Keys.KELVIN] ?: defaults.kelvin)
                .coerceIn(LedDmxProtocol.MIN_KELVIN, LedDmxProtocol.MAX_KELVIN),
            customSwatches = decodeSwatches(this[Keys.CUSTOM_SWATCHES]),
            colorScheme = AppColorScheme.fromId(this[Keys.COLOR_SCHEME]),
            activeModeCode = (this[Keys.ACTIVE_MODE_CODE] ?: defaults.activeModeCode).coerceIn(0, 255),
            modeSpeed = (this[Keys.MODE_SPEED] ?: defaults.modeSpeed).coerceIn(0, 100),
            isModeReverse = this[Keys.IS_MODE_REVERSE] ?: defaults.isModeReverse,
            isModePlaying = this[Keys.IS_MODE_PLAYING] ?: defaults.isModePlaying,
            stripMicEqMode = StripMicEqMode.fromCode(
                this[Keys.STRIP_MIC_EQ_MODE] ?: defaults.stripMicEqMode.code
            ),
            stripMicMusicChannel = this[Keys.STRIP_MIC_MUSIC_CHANNEL] ?: defaults.stripMicMusicChannel,
            stripMicSensitivity = (this[Keys.STRIP_MIC_SENSITIVITY] ?: defaults.stripMicSensitivity)
                .coerceIn(0, 100),
            beatPalette = BeatPalette.fromId(this[Keys.BEAT_PALETTE]),
            beatReactivity = (this[Keys.BEAT_REACTIVITY] ?: defaults.beatReactivity)
                .coerceIn(0, 100),
            scheduleAlertsEnabled = this[Keys.SCHEDULE_ALERTS_ENABLED] ?: defaults.scheduleAlertsEnabled,
            activeLightSource = ActiveLightSource.fromId(this[Keys.ACTIVE_LIGHT_SOURCE]),
            restoreFullBrightnessOnPowerOn = this[Keys.RESTORE_FULL_BRIGHTNESS_ON_POWER_ON]
                ?: defaults.restoreFullBrightnessOnPowerOn,
            quickScenesSeeded = this[Keys.QUICK_SCENES_SEEDED] ?: defaults.quickScenesSeeded,
        )
    }

    private fun encodeSwatches(swatches: List<RgbColor>): String =
        swatches.joinToString(separator = ",") { it.toHex() }

    private fun decodeSwatches(encoded: String?): List<RgbColor> {
        if (encoded == null) return DEFAULT_SWATCHES
        if (encoded.isBlank()) return emptyList()
        return encoded.split(",")
            .mapNotNull { RgbColor.fromHex(it) }
            .distinctBy { it.toHex() }
            .take(MAX_CUSTOM_SWATCHES)
    }

    private object Keys {
        val DEVICE_MAC = stringPreferencesKey("device_mac")
        val DEVICE_NAME = stringPreferencesKey("device_name")
        val PIXEL_COUNT = intPreferencesKey("pixel_count")
        val RGB_ORDER = intPreferencesKey("rgb_order")
        val POWER_ON = booleanPreferencesKey("power_on")
        val COLOR_R = intPreferencesKey("color_r")
        val COLOR_G = intPreferencesKey("color_g")
        val COLOR_B = intPreferencesKey("color_b")
        val BRIGHTNESS = intPreferencesKey("brightness")
        val KELVIN = intPreferencesKey("kelvin")
        val CUSTOM_SWATCHES = stringPreferencesKey("custom_swatches")
        val COLOR_SCHEME = stringPreferencesKey("color_scheme")
        val ACTIVE_MODE_CODE = intPreferencesKey("active_mode_code")
        val MODE_SPEED = intPreferencesKey("mode_speed")
        val IS_MODE_REVERSE = booleanPreferencesKey("is_mode_reverse")
        val IS_MODE_PLAYING = booleanPreferencesKey("is_mode_playing")
        val STRIP_MIC_EQ_MODE = intPreferencesKey("strip_mic_eq_mode")
        val STRIP_MIC_MUSIC_CHANNEL = booleanPreferencesKey("strip_mic_music_channel")
        val STRIP_MIC_SENSITIVITY = intPreferencesKey("strip_mic_sensitivity")
        val BEAT_PALETTE = stringPreferencesKey("beat_palette")
        val BEAT_REACTIVITY = intPreferencesKey("beat_reactivity")
        val SCHEDULE_ALERTS_ENABLED = booleanPreferencesKey("schedule_alerts_enabled")
        val ACTIVE_LIGHT_SOURCE = stringPreferencesKey("active_light_source")
        val RESTORE_FULL_BRIGHTNESS_ON_POWER_ON =
            booleanPreferencesKey("restore_full_brightness_on_power_on")
        val QUICK_SCENES_SEEDED = booleanPreferencesKey("quick_scenes_seeded")
    }

    companion object {
        const val MAX_CUSTOM_SWATCHES = 12
    }
}
