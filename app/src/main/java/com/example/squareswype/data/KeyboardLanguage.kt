package com.example.squareswype.data

enum class KeyboardLanguage(
    val code: String,
    val bcp47: String,
    val displayName: String,
    val nativeName: String,
    val shortBadge: String,
    val isRtl: Boolean,
    val hasCase: Boolean,
    val dictAssetPath: String
) {
    ENGLISH(
        code = "en",
        bcp47 = "en-US",
        displayName = "English (ClearFlow US)",
        nativeName = "English",
        shortBadge = "EN",
        isRtl = false,
        hasCase = true,
        dictAssetPath = "dicts/en_dict.tsv"
    ),
    HEBREW(
        code = "he",
        bcp47 = "he-IL",
        displayName = "Hebrew (ClearFlow HE)",
        nativeName = "עברית",
        shortBadge = "עב",
        isRtl = true,
        hasCase = false,
        dictAssetPath = "dicts/he_dict.tsv"
    ),
    ARABIC(
        code = "ar",
        bcp47 = "ar-SA",
        displayName = "Arabic (ClearFlow AR)",
        nativeName = "العربية",
        shortBadge = "عر",
        isRtl = true,
        hasCase = false,
        dictAssetPath = "dicts/ar_dict.tsv"
    ),
    GERMAN(
        code = "de",
        bcp47 = "de-DE",
        displayName = "German (ClearFlow DE)",
        nativeName = "Deutsch",
        shortBadge = "DE",
        isRtl = false,
        hasCase = true,
        dictAssetPath = "dicts/de_dict.tsv"
    ),
    RUSSIAN(
        code = "ru",
        bcp47 = "ru-RU",
        displayName = "Russian (ClearFlow RU)",
        nativeName = "Русский",
        shortBadge = "RU",
        isRtl = false,
        hasCase = true,
        dictAssetPath = "dicts/ru_dict.tsv"
    ),
    FRENCH(
        code = "fr",
        bcp47 = "fr-FR",
        displayName = "French (ClearFlow FR)",
        nativeName = "Français",
        shortBadge = "FR",
        isRtl = false,
        hasCase = true,
        dictAssetPath = "dicts/fr_dict.tsv"
    ),
    SPANISH(
        code = "es",
        bcp47 = "es-ES",
        displayName = "Spanish (ClearFlow ES)",
        nativeName = "Español",
        shortBadge = "ES",
        isRtl = false,
        hasCase = true,
        dictAssetPath = "dicts/es_dict.tsv"
    );

    fun next(enabled: Set<KeyboardLanguage> = entries.toSet()): KeyboardLanguage {
        val active = entries.filter { it in enabled }.ifEmpty { entries }
        val idx = active.indexOf(this)
        return if (idx < 0) active.first() else active[(idx + 1) % active.size]
    }

    companion object {
        fun fromCode(code: String?): KeyboardLanguage {
            return entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
        }
    }
}

object ScriptNormalizer {
    private val hebrewSofitToBase = mapOf(
        'ך' to 'כ',
        'ם' to 'מ',
        'ן' to 'נ',
        'ף' to 'פ',
        'ץ' to 'צ'
    )

    private val hebrewBaseToSofit = mapOf(
        'כ' to 'ך',
        'מ' to 'ם',
        'נ' to 'ן',
        'פ' to 'ף',
        'צ' to 'ץ'
    )

    private val arabicHamzaToBase = mapOf(
        'أ' to 'ا',
        'إ' to 'ا',
        'آ' to 'ا',
        'ٱ' to 'ا',
        'ء' to 'ا',
        'ؤ' to 'و',
        'ئ' to 'ي'
    )

    private val germanDiacriticMap = mapOf(
        'ä' to 'a',
        'ö' to 'o',
        'ü' to 'u',
        'ß' to 's'
    )

    private val frenchDiacriticMap = mapOf(
        'é' to 'e', 'è' to 'e', 'ê' to 'e', 'ë' to 'e',
        'à' to 'a', 'â' to 'a', 'ä' to 'a',
        'ç' to 'c',
        'ù' to 'u', 'û' to 'u', 'ü' to 'u',
        'ô' to 'o', 'ö' to 'o',
        'î' to 'i', 'ï' to 'i',
        'ÿ' to 'y'
    )

    private val spanishDiacriticMap = mapOf(
        'á' to 'a',
        'é' to 'e',
        'í' to 'i',
        'ó' to 'o',
        'ú' to 'u',
        'ü' to 'u'
        // Note: 'ñ' is intentionally preserved as its own dedicated key on ClearFlow ES!
    )

    private val russianFoldMap = mapOf(
        'ё' to 'е',
        'ъ' to 'ь'
    )

    /**
     * Normalizes a dictionary word to the canonical primary key symbols on our ClearFlow grid.
     */
    fun toSwipeKeySequence(word: String, language: KeyboardLanguage): String {
        val sb = StringBuilder(word.length)
        for (raw in word) {
            val ch = raw.lowercaseChar()
            when (language) {
                KeyboardLanguage.ENGLISH -> sb.append(ch)
                KeyboardLanguage.HEBREW -> sb.append(hebrewSofitToBase[ch] ?: ch)
                KeyboardLanguage.ARABIC -> {
                    if (ch in '\u064B'..'\u065F' || ch == '\u0670') continue
                    sb.append(arabicHamzaToBase[ch] ?: ch)
                }
                KeyboardLanguage.GERMAN -> sb.append(germanDiacriticMap[ch] ?: ch)
                KeyboardLanguage.FRENCH -> {
                    if (ch == 'œ') sb.append("oe")
                    else if (ch == 'æ') sb.append("ae")
                    else sb.append(frenchDiacriticMap[ch] ?: ch)
                }
                KeyboardLanguage.SPANISH -> sb.append(spanishDiacriticMap[ch] ?: ch)
                KeyboardLanguage.RUSSIAN -> sb.append(russianFoldMap[ch] ?: ch)
            }
        }
        return sb.toString()
    }

    fun toHebrewSofitChar(baseChar: Char): Char? = hebrewBaseToSofit[baseChar]

    fun applyHebrewAutoSofit(word: String): String {
        if (word.length < 2) return word
        val last = word.last()
        val sofit = hebrewBaseToSofit[last] ?: return word
        return word.dropLast(1) + sofit
    }
}
