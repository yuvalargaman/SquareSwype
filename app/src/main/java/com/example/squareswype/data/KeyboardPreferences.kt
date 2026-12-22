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

data class KeyboardSettings(
    val activeLanguage: KeyboardLanguage = KeyboardLanguage.ENGLISH,
    val enabledLanguages: Set<KeyboardLanguage> = KeyboardLanguage.entries.toSet(),
    val hapticsEnabled: Boolean = true,
    val showSwipeTrail: Boolean = true,
    val autoSofitEnabled: Boolean = true,
    val autoSpaceAfterSwipe: Boolean = true,
    val clipboardHistoryEnabled: Boolean = true,
    val swipeBackspaceDeleteEnabled: Boolean = true,
    val holdBackspaceDeleteWords: Boolean = false,
    val oneHandedMode: OneHandedMode = OneHandedMode.OFF,
    val oneHandedWidthFraction: Float = 0.78f,
    val bottomLiftDp: Int = 0,
    val themeId: KeyboardThemeId = KeyboardThemeId.SYSTEM,
    val localWhisperModelPath: String? = null
)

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

    fun setThemeId(themeId: KeyboardThemeId) {
        prefs.edit().putString(KEY_THEME_ID, themeId.id).apply()
        _settings.value = _settings.value.copy(themeId = themeId)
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
            clipboardHistoryEnabled = prefs.getBoolean(KEY_CLIPBOARD_HISTORY, true),
            swipeBackspaceDeleteEnabled = prefs.getBoolean(KEY_SWIPE_BKSP_DELETE, true),
            holdBackspaceDeleteWords = prefs.getBoolean(KEY_HOLD_BKSP_WORDS, false),
            oneHandedMode = OneHandedMode.fromId(prefs.getString(KEY_ONE_HANDED_MODE, OneHandedMode.OFF.id)),
            oneHandedWidthFraction = prefs.getFloat(KEY_ONE_HANDED_WIDTH, 0.78f).coerceIn(0.66f, 0.90f),
            bottomLiftDp = prefs.getInt(KEY_BOTTOM_LIFT_DP, 0).coerceIn(0, 36),
            themeId = KeyboardThemeId.fromId(prefs.getString(KEY_THEME_ID, KeyboardThemeId.SYSTEM.id)),
            localWhisperModelPath = prefs.getString(KEY_WHISPER_MODEL_PATH, null)
        )
    }

    companion object {
        private const val PREFS_NAME = "squareswype_offline_prefs"
        private const val KEY_LANGUAGE = "active_language"
        private const val KEY_ENABLED_LANGUAGES = "enabled_languages"
        private const val KEY_HAPTICS = "haptics_enabled"
        private const val KEY_SWIPE_TRAIL = "show_swipe_trail"
        private const val KEY_AUTO_SOFIT = "auto_sofit_enabled"
        private const val KEY_AUTO_SPACE = "auto_space_after_swipe"
        private const val KEY_CLIPBOARD_HISTORY = "clipboard_history_enabled"
        private const val KEY_SWIPE_BKSP_DELETE = "swipe_backspace_delete_enabled"
        private const val KEY_HOLD_BKSP_WORDS = "hold_backspace_delete_words"
        private const val KEY_ONE_HANDED_MODE = "one_handed_mode"
        private const val KEY_LAST_ONE_HANDED_SIDE = "last_one_handed_side"
        private const val KEY_ONE_HANDED_WIDTH = "one_handed_width"
        private const val KEY_BOTTOM_LIFT_DP = "bottom_lift_dp"
        private const val KEY_THEME_ID = "keyboard_theme_id"
        private const val KEY_WHISPER_MODEL_PATH = "local_whisper_model_path"
    }
}
