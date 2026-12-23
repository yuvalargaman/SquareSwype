package com.example.squareswype.data

import android.content.Context
import com.example.squareswype.ui.theme.KeyboardThemeId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OneHandedMode(val id: String, val label: String) {
    OFF("off", "Full Width"),
    RIGHT("right", "Right Hand"),
    LEFT("left", "Left Hand");

    companion object {
        fun fromId(id: String?): OneHandedMode {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: OFF
        }
    }
}

enum class CoreKeyHighlightStyle(val id: String, val label: String) {
    TINTED("tinted", "Tinted"),
    OUTLINE("outline", "Outline"),
    OFF("off", "Off");

    companion object {
        fun fromId(id: String?): CoreKeyHighlightStyle {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: TINTED
        }
    }
}

data class KeyboardSettings(
    val activeLanguage: KeyboardLanguage = KeyboardLanguage.ENGLISH,
    val enabledLanguages: Set<KeyboardLanguage> = KeyboardLanguage.entries.toSet(),
    val hapticsEnabled: Boolean = true,
    val showSwipeTrail: Boolean = true,
    val autoSofitEnabled: Boolean = true,
    val autoSpaceAfterSwipe: Boolean = true,
    val multiTapSpacePunctuation: Boolean = true,
    val clipboardHistoryEnabled: Boolean = true,
    val swipeBackspaceDeleteEnabled: Boolean = true,
    val holdBackspaceDeleteWords: Boolean = false,
    val detectInputFieldType: Boolean = true,
    val detectInlineUrlEmail: Boolean = true,
    val spacebarCursorControlEnabled: Boolean = true,
    val coreKeyHighlightStyle: CoreKeyHighlightStyle = CoreKeyHighlightStyle.TINTED,
    val frequencyHeatmapEnabled: Boolean = false,
    val oneHandedMode: OneHandedMode = OneHandedMode.OFF,
    val oneHandedWidthFraction: Float = 0.78f,
    val bottomLiftDp: Int = 0,
    val longPressDurationMs: Int = 380,
    val followSystemDarkLight: Boolean = true,
    val themeId: KeyboardThemeId = KeyboardThemeId.SYSTEM,
    val darkThemeId: KeyboardThemeId = KeyboardThemeId.AMOLED,
    val lightThemeId: KeyboardThemeId = KeyboardThemeId.DAYLIGHT,
    val localWhisperModelPath: String? = null
) {
    fun resolveTheme(isSystemDark: Boolean): KeyboardThemeId {
        return if (followSystemDarkLight) {
            if (isSystemDark) darkThemeId else lightThemeId
        } else {
            themeId
        }
    }
}

/**
 * Strictly local, offline-only settings repository stored in private SharedPreferences.
 */
class KeyboardPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<KeyboardSettings> = _settings.asStateFlow()

    fun reload() {
        _settings.value = readSettings()
    }

    fun setActiveLanguage(language: KeyboardLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
        _settings.value = _settings.value.copy(activeLanguage = language)
    }

    fun toggleEnabledLanguage(language: KeyboardLanguage) {
        val current = _settings.value.enabledLanguages.toMutableSet()
        if (language in current) {
            if (current.size <= 1) return // Keep at least one language active
            current.remove(language)
        } else {
            current.add(language)
        }
        val serialized = current.joinToString(",") { it.code }
        prefs.edit().putString(KEY_ENABLED_LANGUAGES, serialized).apply()
        var nextActive = _settings.value.activeLanguage
        if (nextActive !in current) {
            nextActive = KeyboardLanguage.entries.first { it in current }
            prefs.edit().putString(KEY_LANGUAGE, nextActive.code).apply()
        }
        _settings.value = _settings.value.copy(
            enabledLanguages = current,
            activeLanguage = nextActive
        )
    }

    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS, enabled).apply()
        _settings.value = _settings.value.copy(hapticsEnabled = enabled)
    }

    fun setShowSwipeTrail(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SWIPE_TRAIL, enabled).apply()
        _settings.value = _settings.value.copy(showSwipeTrail = enabled)
    }

    fun setAutoSofitEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SOFIT, enabled).apply()
        _settings.value = _settings.value.copy(autoSofitEnabled = enabled)
    }

    fun setAutoSpaceAfterSwipe(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SPACE, enabled).apply()
        _settings.value = _settings.value.copy(autoSpaceAfterSwipe = enabled)
    }

    fun setMultiTapSpacePunctuation(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MULTI_TAP_SPACE_PUNCT, enabled).apply()
        _settings.value = _settings.value.copy(multiTapSpacePunctuation = enabled)
    }

    fun setClipboardHistoryEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CLIPBOARD_HISTORY, enabled).apply()
        _settings.value = _settings.value.copy(clipboardHistoryEnabled = enabled)
    }

    fun setSwipeBackspaceDeleteEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SWIPE_BKSP_DELETE, enabled).apply()
        _settings.value = _settings.value.copy(swipeBackspaceDeleteEnabled = enabled)
    }

    fun setHoldBackspaceDeleteWords(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HOLD_BKSP_WORDS, enabled).apply()
        _settings.value = _settings.value.copy(holdBackspaceDeleteWords = enabled)
    }

    fun setDetectInputFieldType(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DETECT_FIELD_TYPE, enabled).apply()
        _settings.value = _settings.value.copy(detectInputFieldType = enabled)
    }

    fun setDetectInlineUrlEmail(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DETECT_INLINE_URL_EMAIL, enabled).apply()
        _settings.value = _settings.value.copy(detectInlineUrlEmail = enabled)
    }

    fun setSpacebarCursorControlEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SPACEBAR_CURSOR_CONTROL, enabled).apply()
        _settings.value = _settings.value.copy(spacebarCursorControlEnabled = enabled)
    }

    fun setCoreKeyHighlightStyle(style: CoreKeyHighlightStyle) {
        prefs.edit().putString(KEY_CORE_KEY_HIGHLIGHT, style.id).apply()
        _settings.value = _settings.value.copy(coreKeyHighlightStyle = style)
    }

    fun setFrequencyHeatmapEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FREQUENCY_HEATMAP, enabled).apply()
        _settings.value = _settings.value.copy(frequencyHeatmapEnabled = enabled)
    }

    fun setOneHandedMode(mode: OneHandedMode) {
        prefs.edit().putString(KEY_ONE_HANDED_MODE, mode.id).apply()
        if (mode != OneHandedMode.OFF) {
            prefs.edit().putString(KEY_LAST_ONE_HANDED_SIDE, mode.id).apply()
        }
        _settings.value = _settings.value.copy(oneHandedMode = mode)
    }

    fun lastOneHandedSide(): OneHandedMode {
        val saved = OneHandedMode.fromId(prefs.getString(KEY_LAST_ONE_HANDED_SIDE, OneHandedMode.RIGHT.id))
        return if (saved == OneHandedMode.OFF) OneHandedMode.RIGHT else saved
    }

    fun setOneHandedWidthFraction(fraction: Float) {
        val clamped = fraction.coerceIn(0.66f, 0.90f)
        prefs.edit().putFloat(KEY_ONE_HANDED_WIDTH, clamped).apply()
        _settings.value = _settings.value.copy(oneHandedWidthFraction = clamped)
    }

    fun setBottomLiftDp(liftDp: Int) {
        val clamped = liftDp.coerceIn(0, 36)
        prefs.edit().putInt(KEY_BOTTOM_LIFT_DP, clamped).apply()
        _settings.value = _settings.value.copy(bottomLiftDp = clamped)
    }

    fun setLongPressDurationMs(durationMs: Int) {
        val clamped = durationMs.coerceIn(MIN_LONG_PRESS_MS, MAX_LONG_PRESS_MS)
        prefs.edit().putInt(KEY_LONG_PRESS_MS, clamped).apply()
        _settings.value = _settings.value.copy(longPressDurationMs = clamped)
    }

    fun setFollowSystemDarkLight(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FOLLOW_SYSTEM_DARK_LIGHT, enabled).apply()
        _settings.value = _settings.value.copy(followSystemDarkLight = enabled)
    }

    fun setThemeId(themeId: KeyboardThemeId) {
        prefs.edit().putString(KEY_THEME_ID, themeId.id).apply()
        _settings.value = _settings.value.copy(themeId = themeId)
    }

    fun setDarkThemeId(themeId: KeyboardThemeId) {
        prefs.edit().putString(KEY_DARK_THEME_ID, themeId.id).apply()
        _settings.value = _settings.value.copy(darkThemeId = themeId)
    }

    fun setLightThemeId(themeId: KeyboardThemeId) {
        prefs.edit().putString(KEY_LIGHT_THEME_ID, themeId.id).apply()
        _settings.value = _settings.value.copy(lightThemeId = themeId)
    }

    fun setLocalWhisperModelPath(path: String?) {
        prefs.edit().putString(KEY_WHISPER_MODEL_PATH, path).apply()
        _settings.value = _settings.value.copy(localWhisperModelPath = path)
    }

    private fun readSettings(): KeyboardSettings {
        val rawEnabled = prefs.getString(KEY_ENABLED_LANGUAGES, null)
        val enabledSet = if (rawEnabled.isNullOrBlank()) {
            KeyboardLanguage.entries.toSet()
        } else {
            rawEnabled.split(",")
                .mapNotNull { code -> KeyboardLanguage.entries.firstOrNull { it.code == code } }
                .toSet()
                .ifEmpty { KeyboardLanguage.entries.toSet() }
        }
        val activeLang = KeyboardLanguage.fromCode(prefs.getString(KEY_LANGUAGE, KeyboardLanguage.ENGLISH.code))
            .let { if (it in enabledSet) it else KeyboardLanguage.entries.first { lang -> lang in enabledSet } }

        return KeyboardSettings(
            activeLanguage = activeLang,
            enabledLanguages = enabledSet,
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true),
            showSwipeTrail = prefs.getBoolean(KEY_SWIPE_TRAIL, true),
            autoSofitEnabled = prefs.getBoolean(KEY_AUTO_SOFIT, true),
            autoSpaceAfterSwipe = prefs.getBoolean(KEY_AUTO_SPACE, true),
            multiTapSpacePunctuation = prefs.getBoolean(KEY_MULTI_TAP_SPACE_PUNCT, true),
            clipboardHistoryEnabled = prefs.getBoolean(KEY_CLIPBOARD_HISTORY, true),
            swipeBackspaceDeleteEnabled = prefs.getBoolean(KEY_SWIPE_BKSP_DELETE, true),
            holdBackspaceDeleteWords = prefs.getBoolean(KEY_HOLD_BKSP_WORDS, false),
            detectInputFieldType = prefs.getBoolean(KEY_DETECT_FIELD_TYPE, true),
            detectInlineUrlEmail = prefs.getBoolean(KEY_DETECT_INLINE_URL_EMAIL, true),
            spacebarCursorControlEnabled = prefs.getBoolean(KEY_SPACEBAR_CURSOR_CONTROL, true),
            coreKeyHighlightStyle = CoreKeyHighlightStyle.fromId(
                prefs.getString(KEY_CORE_KEY_HIGHLIGHT, CoreKeyHighlightStyle.TINTED.id)
            ),
            frequencyHeatmapEnabled = prefs.getBoolean(KEY_FREQUENCY_HEATMAP, false),
            oneHandedMode = OneHandedMode.fromId(prefs.getString(KEY_ONE_HANDED_MODE, OneHandedMode.OFF.id)),
            oneHandedWidthFraction = prefs.getFloat(KEY_ONE_HANDED_WIDTH, 0.78f).coerceIn(0.66f, 0.90f),
            bottomLiftDp = prefs.getInt(KEY_BOTTOM_LIFT_DP, 0).coerceIn(0, 36),
            longPressDurationMs = prefs.getInt(KEY_LONG_PRESS_MS, DEFAULT_LONG_PRESS_MS)
                .coerceIn(MIN_LONG_PRESS_MS, MAX_LONG_PRESS_MS),
            followSystemDarkLight = prefs.getBoolean(KEY_FOLLOW_SYSTEM_DARK_LIGHT, true),
            themeId = KeyboardThemeId.fromId(prefs.getString(KEY_THEME_ID, KeyboardThemeId.SYSTEM.id)),
            darkThemeId = KeyboardThemeId.fromId(prefs.getString(KEY_DARK_THEME_ID, KeyboardThemeId.AMOLED.id)),
            lightThemeId = KeyboardThemeId.fromId(prefs.getString(KEY_LIGHT_THEME_ID, KeyboardThemeId.DAYLIGHT.id)),
            localWhisperModelPath = prefs.getString(KEY_WHISPER_MODEL_PATH, null)
        )
    }

    companion object {
        const val MIN_LONG_PRESS_MS = 180
        const val MAX_LONG_PRESS_MS = 800
        const val DEFAULT_LONG_PRESS_MS = 380

        private const val PREFS_NAME = "squareswype_offline_prefs"
        private const val KEY_LANGUAGE = "active_language"
        private const val KEY_ENABLED_LANGUAGES = "enabled_languages"
        private const val KEY_HAPTICS = "haptics_enabled"
        private const val KEY_SWIPE_TRAIL = "show_swipe_trail"
        private const val KEY_AUTO_SOFIT = "auto_sofit_enabled"
        private const val KEY_AUTO_SPACE = "auto_space_after_swipe"
        private const val KEY_MULTI_TAP_SPACE_PUNCT = "multi_tap_space_punctuation"
        private const val KEY_CLIPBOARD_HISTORY = "clipboard_history_enabled"
        private const val KEY_SWIPE_BKSP_DELETE = "swipe_backspace_delete_enabled"
        private const val KEY_HOLD_BKSP_WORDS = "hold_backspace_delete_words"
        private const val KEY_DETECT_FIELD_TYPE = "detect_input_field_type"
        private const val KEY_DETECT_INLINE_URL_EMAIL = "detect_inline_url_email"
        private const val KEY_SPACEBAR_CURSOR_CONTROL = "spacebar_cursor_control_enabled"
        private const val KEY_CORE_KEY_HIGHLIGHT = "core_key_highlight_style"
        private const val KEY_FREQUENCY_HEATMAP = "frequency_heatmap_enabled"
        private const val KEY_ONE_HANDED_MODE = "one_handed_mode"
        private const val KEY_LAST_ONE_HANDED_SIDE = "last_one_handed_side"
        private const val KEY_ONE_HANDED_WIDTH = "one_handed_width"
        private const val KEY_BOTTOM_LIFT_DP = "bottom_lift_dp"
        private const val KEY_LONG_PRESS_MS = "long_press_duration_ms"
        private const val KEY_FOLLOW_SYSTEM_DARK_LIGHT = "follow_system_dark_light"
        private const val KEY_THEME_ID = "keyboard_theme_id"
        private const val KEY_DARK_THEME_ID = "keyboard_dark_theme_id"
        private const val KEY_LIGHT_THEME_ID = "keyboard_light_theme_id"
        private const val KEY_WHISPER_MODEL_PATH = "local_whisper_model_path"
    }
}
