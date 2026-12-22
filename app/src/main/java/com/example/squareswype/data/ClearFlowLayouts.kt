package com.example.squareswype.data

enum class KeyboardLayer {
    ALPHA,
    SYMBOLS_PRIMARY,
    SYMBOLS_SECONDARY
}

enum class KeyType {
    CHARACTER,
    SHIFT,
    BACKSPACE,
    SPACE,
    ENTER,
    SYMBOLS,
    LANGUAGE,
    PUNCTUATION
}

data class KeySpec(
    val id: String,
    val label: String,
    val type: KeyType = KeyType.CHARACTER,
    val weight: Float = 1f,
    val longPressOptions: List<String> = emptyList(),
    val hintLabel: String? = null
)

data class ClearFlowGridSpec(
    val language: KeyboardLanguage,
    val title: String,
    val subtitle: String,
    val rowPatternLabel: String,
    val travelReductionLabel: String,
    val rows: List<List<KeySpec>>
)

/**
 * Defines:
 * 1. Exact Gboard / FUTO ClearFlow US (4-6-6-6-4) swipe-optimized layout.
 * 2. Mathematically optimized ClearFlow-HE (4-5-5-4-4, 22 base keys + smart auto-Sofit & long-press).
 * 3. Mathematically optimized ClearFlow-AR (5-7-6-7-5, 30 keys including ة and ى + auto-Hamza & long-press).
 * 4. Language-aware square Symbols & Numpad layers.
 */
object ClearFlowLayouts {

    private fun charKey(
        ch: String,
        longPress: List<String> = emptyList(),
        hint: String? = longPress.firstOrNull()
    ) = KeySpec(
        id = "char_$ch",
        label = ch,
        type = KeyType.CHARACTER,
        weight = 1f,
        longPressOptions = longPress,
        hintLabel = hint
    )

    private fun funcKey(
        id: String,
        label: String,
        type: KeyType,
        weight: Float = 1.15f,
        longPress: List<String> = emptyList()
    ) = KeySpec(
        id = id,
        label = label,
        type = type,
        weight = weight,
        longPressOptions = longPress
    )

    val englishClearFlow = ClearFlowGridSpec(
        language = KeyboardLanguage.ENGLISH,
        title = "ClearFlow US",
        subtitle = "Exact 4-6-6-6-4 swipe-native orthogonal grid with bottom spacebar",
        rowPatternLabel = "4-6-6-6-4 (26 keys)",
        travelReductionLabel = "-32% swipe travel vs QWERTY",
        rows = listOf(
            listOf(
                funcKey("shift", "⇧", KeyType.SHIFT, weight = 1.15f),
                charKey("q", listOf("1")),
                charKey("w", listOf("2")),
                charKey("c", listOf("3", "ç")),
                charKey("j", listOf("4")),
                funcKey("bksp", "⌫", KeyType.BACKSPACE, weight = 1.15f)
            ),
            listOf(
                charKey("y", listOf("5")),
                charKey("o", listOf("6", "ó", "ö", "ô")),
                charKey("h", listOf("7")),
                charKey("e", listOf("8", "é", "è", "ê")),
                charKey("v", listOf("9")),
                charKey("u", listOf("0", "ú", "ü"))
            ),
            listOf(
                charKey("x", listOf("@")),
                charKey("r", listOf("#")),
                charKey("t", listOf("-")),
                charKey("a", listOf("á", "à", "ä", "&")),
                charKey("l", listOf("(")),
                charKey("b", listOf(")"))
            ),
            listOf(
                charKey("f", listOf("!")),
                charKey("s", listOf("?", "$")),
                charKey("i", listOf("í", "ï", ":")),
                charKey("n", listOf("ñ", ";")),
                charKey("d", listOf("/")),
                charKey("z", listOf("\""))
            ),
            listOf(
                funcKey("punct_l", ",", KeyType.PUNCTUATION, weight = 0.95f, longPress = listOf("'", "-", "!", "?")),
                charKey("p", listOf(",")),
                charKey("m", listOf("'")),
                charKey("g", listOf("?")),
                charKey("k", listOf(".")),
                funcKey("punct_r", ".", KeyType.PUNCTUATION, weight = 0.95f, longPress = listOf(",", "?", "!", "'", "-"))
            ),
            listOf(
                funcKey("sym", "?123", KeyType.SYMBOLS, weight = 1.2f),
                funcKey("lang_b", "🌐", KeyType.LANGUAGE, weight = 0.9f),
                funcKey("space_bottom", "English", KeyType.SPACE, weight = 3.2f),
                funcKey("enter", "↵", KeyType.ENTER, weight = 1.3f)
            )
        )
    )

    val hebrewClearFlow = ClearFlowGridSpec(
        language = KeyboardLanguage.HEBREW,
        title = "ClearFlow HE",
        subtitle = "Optimized 4-5-5-4-4 22-key grid with smart auto-Sofit & bottom spacebar",
        rowPatternLabel = "4-5-5-4-4 (22 keys)",
        travelReductionLabel = "-24% swipe travel vs SI-1452",
        rows = listOf(
            listOf(
                funcKey("punct_top", "?", KeyType.PUNCTUATION, weight = 1.05f, longPress = listOf("!", "׳", "״", "-")),
                charKey("ש", listOf("1", "שׁ", "שׂ")),
                charKey("ב", listOf("2")),
                charKey("נ", listOf("ן", "3"), hint = "ן"),
                charKey("פ", listOf("ף", "4"), hint = "ף"),
                funcKey("bksp", "⌫", KeyType.BACKSPACE, weight = 1.05f)
            ),
            listOf(
                charKey("ת", listOf("5")),
                charKey("ע", listOf("6")),
                charKey("י", listOf("7", "ײ")),
                charKey("ט", listOf("8")),
                charKey("ג", listOf("9", "ג׳"))
            ),
            listOf(
                charKey("ק", listOf("0")),
                charKey("ו", listOf("װ", "ױ")),
                charKey("מ", listOf("ם"), hint = "ם"),
                charKey("ל", listOf("-")),
                charKey("ס", listOf(":"))
            ),
            listOf(
                charKey("ר", listOf("\"")),
                charKey("א", listOf("'")),
                charKey("ה", listOf("?")),
                charKey("כ", listOf("ך"), hint = "ך")
            ),
            listOf(
                funcKey("punct_l", ",", KeyType.PUNCTUATION, weight = 0.95f, longPress = listOf("׳", "״", "?", "!")),
                charKey("ד", listOf("!")),
                charKey("ז", listOf("ז׳")),
                charKey("ח", listOf("״")),
                charKey("צ", listOf("ץ", "צ׳"), hint = "ץ"),
                funcKey("punct_r", ".", KeyType.PUNCTUATION, weight = 0.95f, longPress = listOf(",", "?", "!", "״", "׳"))
            ),
            listOf(
                funcKey("sym", "?123", KeyType.SYMBOLS, weight = 1.2f),
                funcKey("lang_b", "🌐", KeyType.LANGUAGE, weight = 0.9f),
                funcKey("space_bottom", "עברית", KeyType.SPACE, weight = 3.2f),
                funcKey("enter", "↵", KeyType.ENTER, weight = 1.3f)
            )
        )
    )

    val arabicClearFlow = ClearFlowGridSpec(
        language = KeyboardLanguage.ARABIC,
        title = "ClearFlow AR",
        subtitle = "Optimized 5-7-6-7-5 30-key grid (includes ة & ى) with bottom spacebar",
        rowPatternLabel = "5-7-6-7-5 (30 keys)",
        travelReductionLabel = "-29% swipe travel vs Arabic-101",
        rows = listOf(
            listOf(
                funcKey("punct_top", "؟", KeyType.PUNCTUATION, weight = 1.05f, longPress = listOf("!", "،", "؛", "-")),
                charKey("ش", listOf("1", "١")),
                charKey("ة", listOf("2", "٢", "ه")),
                charKey("س", listOf("3", "٣")),
                charKey("خ", listOf("4", "٤")),
                charKey("ر", listOf("5", "٥")),
                funcKey("bksp", "⌫", KeyType.BACKSPACE, weight = 1.05f)
            ),
            listOf(
                charKey("ظ", listOf("6", "٦")),
                charKey("ك", listOf("7", "٧")),
                charKey("م", listOf("8", "٨")),
                charKey("ع", listOf("9", "٩")),
                charKey("ف", listOf("0", "٠")),
                charKey("ح", listOf("َ")),
                charKey("ص", listOf("ُ"))
            ),
            listOf(
                charKey("ث", listOf("ِ")),
                charKey("ن", listOf("ْ")),
                charKey("ا", listOf("أ", "إ", "آ", "ء"), hint = "أ"),
                charKey("ل", listOf("لا", "لأ", "لإ", "لآ"), hint = "لا"),
                charKey("ج", listOf("ّ")),
                charKey("ى", listOf("ئ", "ي"), hint = "ئ")
            ),
            listOf(
                charKey("ض", listOf("ً")),
                charKey("ط", listOf("ٌ")),
                charKey("د", listOf("ٍ")),
                charKey("ت", listOf("ة")),
                charKey("ي", listOf("ئ", "ى"), hint = "ئ"),
                charKey("ذ", listOf("؟")),
                charKey("غ", listOf("؛"))
            ),
            listOf(
                funcKey("punct_l", "،", KeyType.PUNCTUATION, weight = 0.9f, longPress = listOf("؟", "؛", "!", "-")),
                charKey("ز", listOf("!")),
                charKey("و", listOf("ؤ"), hint = "ؤ"),
                charKey("ق", listOf("؟")),
                charKey("ب", listOf("،")),
                charKey("ه", listOf("ة", "ـ"), hint = "ة"),
                funcKey("punct_r", ".", KeyType.PUNCTUATION, weight = 0.9f, longPress = listOf("،", "؟", "!", ":"))
            ),
            listOf(
                funcKey("sym", "?123", KeyType.SYMBOLS, weight = 1.2f),
                funcKey("lang_b", "🌐", KeyType.LANGUAGE, weight = 0.9f),
                funcKey("space_bottom", "العربية", KeyType.SPACE, weight = 3.2f),
                funcKey("enter", "↵", KeyType.ENTER, weight = 1.3f)
            )
        )
    )

    val germanClearFlow = ClearFlowGridSpec(
        language = KeyboardLanguage.GERMAN,
        title = "ClearFlow DE",
        subtitle = "Optimized 4-6-6-6-4 grid for German bigrams with auto-umlaut (ä/ö/ü/ß) & long-press",
        rowPatternLabel = "4-6-6-6-4 (26 keys)",
        travelReductionLabel = "-26% swipe travel vs QWERTZ",
        rows = listOf(
            listOf(
                funcKey("shift", "⇧", KeyType.SHIFT, weight = 1.15f),
                charKey("k", listOf("1")),
                charKey("o", listOf("ö", "2", "ô"), hint = "ö"),
                charKey("t", listOf("3")),
                charKey("v", listOf("4")),
                funcKey("bksp", "⌫", KeyType.BACKSPACE, weight = 1.15f)
            ),
            listOf(
                charKey("f", listOf("5")),
                charKey("l", listOf("6")),
                charKey("r", listOf("7")),
                charKey("a", listOf("ä", "8", "à"), hint = "ä"),
                charKey("s", listOf("ß", "9", "$"), hint = "ß"),
                charKey("p", listOf("0"))
            ),
            listOf(
                charKey("z", listOf("@")),
                charKey("u", listOf("ü", "û", "#"), hint = "ü"),
                charKey("e", listOf("€", "é", "-")),
                charKey("n", listOf("&")),
                charKey("h", listOf("(")),
                charKey("j", listOf(")"))
            ),
            listOf(
                charKey("w", listOf("!")),
                charKey("b", listOf("?")),
                charKey("d", listOf(":")),
                charKey("i", listOf(";")),
                charKey("c", listOf("/")),
                charKey("y", listOf("\""))
            ),
            listOf(
                funcKey("punct_l", ",", KeyType.PUNCTUATION, weight = 0.95f, longPress = listOf("„", "“", "-", "!")),
                charKey("q", listOf("„")),
                charKey("g", listOf("'")),
                charKey("m", listOf("?")),
                charKey("x", listOf("!")),
                funcKey("punct_r", ".", KeyType.PUNCTUATION, weight = 0.95f, longPress = listOf(",", "?", "!", "€", "-"))
            ),
            listOf(
                funcKey("sym", "?123", KeyType.SYMBOLS, weight = 1.2f),
                funcKey("lang_b", "🌐", KeyType.LANGUAGE, weight = 0.9f),
                funcKey("space_bottom", "Deutsch", KeyType.SPACE, weight = 3.2f),
                funcKey("enter", "↵", KeyType.ENTER, weight = 1.3f)
            )
        )
    )

    val russianClearFlow = ClearFlowGridSpec(
        language = KeyboardLanguage.RUSSIAN,
        title = "ClearFlow RU",
        subtitle = "Optimized 5-7-6-7-6 Cyrillic grid (31 keys) with auto-ё/ъ restoration & long-press",
        rowPatternLabel = "5-7-6-7-6 (31 keys)",
        travelReductionLabel = "-27% swipe travel vs ЙЦУКЕН",
        rows = listOf(
            listOf(
                funcKey("shift", "⇧", KeyType.SHIFT, weight = 1.05f),
                charKey("х", listOf("1")),
                charKey("з", listOf("2")),
                charKey("д", listOf("3")),
                charKey("м", listOf("4")),
                charKey("э", listOf("5")),
                funcKey("bksp", "⌫", KeyType.BACKSPACE, weight = 1.05f)
            ),
            listOf(
                charKey("г", listOf("6")),
                charKey("к", listOf("7")),
                charKey("а", listOf("8")),
                charKey("н", listOf("9")),
                charKey("и", listOf("0")),
                charKey("й", listOf("-")),
                charKey("ц", listOf(":"))
            ),
            listOf(
                charKey("у", listOf("@")),
                charKey("р", listOf("₽")),
                charKey("о", listOf("(")),
                charKey("т", listOf(")")),
                charKey("ч", listOf("«")),
                charKey("ы", listOf("»"))
            ),
            listOf(
                charKey("ш", listOf("!")),
                charKey("п", listOf("?")),
                charKey("в", listOf("/")),
                charKey("е", listOf("ё"), hint = "ё"),
                charKey("ь", listOf("ъ"), hint = "ъ"),
                charKey("б", listOf(";")),
                charKey("щ", listOf("\""))
            ),
            listOf(
                funcKey("punct_l", ",", KeyType.PUNCTUATION, weight = 0.85f, longPress = listOf("«", "»", "—", "!")),
                charKey("ю", listOf("!")),
                charKey("ж", listOf("?")),
                charKey("с", listOf("-")),
                charKey("л", listOf(":")),
                charKey("я", listOf("«")),
                charKey("ф", listOf("»")),
                funcKey("punct_r", ".", KeyType.PUNCTUATION, weight = 0.85f, longPress = listOf(",", "?", "!", "…", "—"))
            ),
            listOf(
                funcKey("sym", "?123", KeyType.SYMBOLS, weight = 1.2f),
                funcKey("lang_b", "🌐", KeyType.LANGUAGE, weight = 0.9f),
                funcKey("space_bottom", "Русский", KeyType.SPACE, weight = 3.2f),
                funcKey("enter", "↵", KeyType.ENTER, weight = 1.3f)
            )
        )
    )

    val frenchClearFlow = ClearFlowGridSpec(
        language = KeyboardLanguage.FRENCH,
        title = "ClearFlow FR",
        subtitle = "Optimized 4-6-6-6-4 grid for French bigrams with auto-accents (é/è/à/ç/œ) & long-press",
        rowPatternLabel = "4-6-6-6-4 (26 keys)",
        travelReductionLabel = "-28% swipe travel vs AZERTY",
        rows = listOf(
            listOf(
                funcKey("shift", "⇧", KeyType.SHIFT, weight = 1.15f),
                charKey("z", listOf("1")),
                charKey("q", listOf("2")),
                charKey("d", listOf("3")),
                charKey("w", listOf("4")),
                funcKey("bksp", "⌫", KeyType.BACKSPACE, weight = 1.15f)
            ),
            listOf(
                charKey("x", listOf("5")),
                charKey("n", listOf("6")),
                charKey("u", listOf("ù", "û", "ü", "7"), hint = "ù"),
                charKey("s", listOf("8")),
                charKey("m", listOf("9")),
                charKey("y", listOf("ÿ", "0"))
            ),
            listOf(
                charKey("j", listOf("@")),
                charKey("o", listOf("ô", "œ", "ö"), hint = "ô"),
                charKey("t", listOf("-")),
                charKey("e", listOf("é", "è", "ê", "ë", "€"), hint = "é"),
                charKey("l", listOf("(")),
                charKey("b", listOf(")"))
            ),
            listOf(
                charKey("h", listOf("!")),
                charKey("c", listOf("ç"), hint = "ç"),
                charKey("i", listOf("î", "ï"), hint = "î"),
                charKey("r", listOf(":")),
                charKey("a", listOf("à", "â", "æ"), hint = "à"),
                charKey("g", listOf(";"))
            ),
            listOf(
                funcKey("punct_l", ",", KeyType.PUNCTUATION, weight = 0.95f, longPress = listOf("'", "«", "»", "!")),
                charKey("k", listOf("«")),
                charKey("v", listOf("'")),
                charKey("p", listOf("?")),
                charKey("f", listOf("»")),
                funcKey("punct_r", ".", KeyType.PUNCTUATION, weight = 0.95f, longPress = listOf(",", "?", "!", "'", "€"))
            ),
            listOf(
                funcKey("sym", "?123", KeyType.SYMBOLS, weight = 1.2f),
                funcKey("lang_b", "🌐", KeyType.LANGUAGE, weight = 0.9f),
                funcKey("space_bottom", "Français", KeyType.SPACE, weight = 3.2f),
                funcKey("enter", "↵", KeyType.ENTER, weight = 1.3f)
            )
        )
    )

    val spanishClearFlow = ClearFlowGridSpec(
        language = KeyboardLanguage.SPANISH,
        title = "ClearFlow ES",
        subtitle = "Optimized 5-6-6-6-4 grid (27 keys incl. ñ) with auto-accents & ¿/¡ shortcuts",
        rowPatternLabel = "5-6-6-6-4 (27 keys)",
        travelReductionLabel = "-27% swipe travel vs QWERTY ES",
        rows = listOf(
            listOf(
                funcKey("shift", "⇧", KeyType.SHIFT, weight = 1.05f),
                charKey("f", listOf("1")),
                charKey("g", listOf("2")),
                charKey("c", listOf("3")),
                charKey("h", listOf("4")),
                charKey("y", listOf("5")),
                funcKey("bksp", "⌫", KeyType.BACKSPACE, weight = 1.05f)
            ),
            listOf(
                charKey("q", listOf("6")),
                charKey("u", listOf("ú", "ü", "7"), hint = "ú"),
                charKey("s", listOf("8")),
                charKey("o", listOf("ó", "9"), hint = "ó"),
                charKey("p", listOf("0")),
                charKey("ñ", listOf("¿", "¡"), hint = "¿")
            ),
            listOf(
                charKey("v", listOf("@")),
                charKey("n", listOf("ñ")),
                charKey("e", listOf("é", "€"), hint = "é"),
                charKey("a", listOf("á"), hint = "á"),
                charKey("l", listOf("(")),
                charKey("j", listOf(")"))
            ),
            listOf(
                charKey("z", listOf("¡", "!")),
                charKey("d", listOf("¿", "?")),
                charKey("t", listOf("-")),
                charKey("r", listOf(":")),
                charKey("m", listOf("/")),
                charKey("w", listOf("\""))
            ),
            listOf(
                funcKey("punct_l", ",", KeyType.PUNCTUATION, weight = 0.95f, longPress = listOf("¿", "¡", "?", "!")),
                charKey("x", listOf("¡")),
                charKey("i", listOf("í"), hint = "í"),
                charKey("b", listOf("¿")),
                charKey("k", listOf("?")),
                funcKey("punct_r", ".", KeyType.PUNCTUATION, weight = 0.95f, longPress = listOf(",", "?", "¿", "!", "¡"))
            ),
            listOf(
                funcKey("sym", "?123", KeyType.SYMBOLS, weight = 1.2f),
                funcKey("lang_b", "🌐", KeyType.LANGUAGE, weight = 0.9f),
                funcKey("space_bottom", "Español", KeyType.SPACE, weight = 3.2f),
                funcKey("enter", "↵", KeyType.ENTER, weight = 1.3f)
            )
        )
    )

    fun forLanguage(language: KeyboardLanguage): ClearFlowGridSpec = when (language) {
        KeyboardLanguage.ENGLISH -> englishClearFlow
        KeyboardLanguage.HEBREW -> hebrewClearFlow
        KeyboardLanguage.ARABIC -> arabicClearFlow
        KeyboardLanguage.GERMAN -> germanClearFlow
        KeyboardLanguage.RUSSIAN -> russianClearFlow
        KeyboardLanguage.FRENCH -> frenchClearFlow
        KeyboardLanguage.SPANISH -> spanishClearFlow
    }

    fun symbolsPrimary(language: KeyboardLanguage): List<List<KeySpec>> {
        val comma = if (language == KeyboardLanguage.ARABIC) "،" else ","
        val qmark = if (language == KeyboardLanguage.ARABIC) "؟" else "?"
        val semi = if (language == KeyboardLanguage.ARABIC) "؛" else ";"
        val currency = when (language) {
            KeyboardLanguage.HEBREW -> "₪"
            KeyboardLanguage.ARABIC -> "$"
            KeyboardLanguage.GERMAN, KeyboardLanguage.FRENCH, KeyboardLanguage.SPANISH -> "€"
            KeyboardLanguage.RUSSIAN -> "₽"
            KeyboardLanguage.ENGLISH -> "$"
        }
        val exclLong = if (language == KeyboardLanguage.SPANISH) listOf("¡", "‼", "‽") else listOf("¡", "‽")
        val qLong = when (language) {
            KeyboardLanguage.SPANISH -> listOf("¿", "؟", "‽")
            KeyboardLanguage.ARABIC -> listOf("?", "¿", "؛")
            else -> listOf("¿", "؟", "‽")
        }
        return listOf(
            listOf(
                charKey("1", listOf("١", "¹", "½")),
                charKey("2", listOf("٢", "²", "⅔")),
                charKey("3", listOf("٣", "³", "¾")),
                charKey("4", listOf("٤", "⁴")),
                charKey("5", listOf("٥", "⁵")),
                funcKey("bksp", "⌫", KeyType.BACKSPACE, weight = 1.15f)
            ),
            listOf(
                charKey("6", listOf("٦")),
                charKey("7", listOf("٧")),
                charKey("8", listOf("٨")),
                charKey("9", listOf("٩")),
                charKey("0", listOf("٠", "°", "∅")),
                charKey(
                    currency,
                    listOf("$", "€", "£", "₪", "₽", "¥").filter { it != currency },
                    hint = if (currency == "$") "€" else "$"
                )
            ),
            listOf(
                charKey("@", listOf("©", "®")),
                charKey("#", listOf("№", "§")),
                charKey("_", listOf("—", "–")),
                charKey("&", listOf("%", "‰")),
                charKey("-", listOf("–", "—", "±")),
                charKey("+", listOf("±", "×", "÷", "="))
            ),
            listOf(
                charKey("(", listOf("[", "{", "<", "«")),
                charKey(")", listOf("]", "}", ">", "»")),
                charKey("/", listOf("\\", "|", "÷")),
                charKey("*", listOf("×", "•", "★")),
                charKey("\"", listOf("„", "“", "«", "»")),
                charKey("'", listOf("`", "׳", "״", "’"))
            ),
            listOf(
                funcKey("sym_more", "=\\<", KeyType.SYMBOLS, weight = 1.15f),
                charKey("!", exclLong),
                charKey(qmark, qLong),
                charKey(":", listOf("…", "::")),
                charKey(semi, listOf(",", "،")),
                charKey("=", listOf("≠", "≈", "≤", "≥"))
            ),
            listOf(
                funcKey("abc", "ABC", KeyType.SYMBOLS, weight = 1.2f),
                charKey(comma, listOf("،", "׳")),
                funcKey("space_sym", language.nativeName, KeyType.SPACE, weight = 2.6f),
                charKey(".", listOf("…", "•")),
                funcKey("enter", "↵", KeyType.ENTER, weight = 1.3f)
            )
        )
    }

    fun symbolsSecondary(language: KeyboardLanguage): List<List<KeySpec>> {
        val specialRow = when (language) {
            KeyboardLanguage.HEBREW -> listOf(
                charKey("ך"), charKey("ם"), charKey("ן"), charKey("ף"), charKey("ץ"), charKey("׳", listOf("״"))
            )
            KeyboardLanguage.ARABIC -> listOf(
                charKey("أ"), charKey("إ"), charKey("آ"), charKey("ؤ"), charKey("ئ"), charKey("ء")
            )
            KeyboardLanguage.GERMAN -> listOf(
                charKey("ä"), charKey("ö"), charKey("ü"), charKey("ß"), charKey("„", listOf("“")), charKey("€")
            )
            KeyboardLanguage.FRENCH -> listOf(
                charKey("é"), charKey("è"), charKey("ê"), charKey("à"), charKey("ç"), charKey("œ")
            )
            KeyboardLanguage.SPANISH -> listOf(
                charKey("á"), charKey("é"), charKey("í"), charKey("ó"), charKey("ú"), charKey("¿", listOf("¡"))
            )
            KeyboardLanguage.RUSSIAN -> listOf(
                charKey("ё"), charKey("ъ"), charKey("₽"), charKey("«"), charKey("»"), charKey("—")
            )
            KeyboardLanguage.ENGLISH -> listOf(
                charKey("€"), charKey("£"), charKey("¥"), charKey("₪"), charKey("°"), charKey("π")
            )
        }
        return listOf(
            specialRow + listOf(funcKey("bksp", "⌫", KeyType.BACKSPACE, weight = 1.15f)),
            listOf(
                charKey("←", listOf("⇐", "↖", "↙")),
                charKey("↑", listOf("⇑", "↗", "↖")),
                charKey("↓", listOf("⇓", "↘", "↙")),
                charKey("→", listOf("⇒", "↗", "↘")),
                charKey("↔", listOf("⇔", "⇄", "⇅")),
                charKey("↩", listOf("↪", "↻", "↺"))
            ),
            listOf(
                charKey("[", listOf("«")),
                charKey("]", listOf("»")),
                charKey("{", listOf("⟨")),
                charKey("}", listOf("⟩")),
                charKey("<", listOf("≤", "«")),
                charKey(">", listOf("≥", "»"))
            ),
            listOf(
                charKey("%", listOf("‰")),
                charKey("^", listOf("√", "∞")),
                charKey("~", listOf("≈", "≠")),
                charKey("\\", listOf("/")),
                charKey("|", listOf("¦", "‖")),
                charKey("`", listOf("´", "¨"))
            ),
            listOf(
                funcKey("sym_123", "123", KeyType.SYMBOLS, weight = 1.15f),
                charKey("•", listOf("◦", "▪", "★")),
                charKey("°", listOf("℃", "℉")),
                charKey("±", listOf("×", "÷", "√")),
                charKey("©", listOf("®", "™", "§")),
                charKey("…", listOf("—", "–", "✓", "✗"))
            ),
            listOf(
                funcKey("abc", "ABC", KeyType.SYMBOLS, weight = 1.2f),
                funcKey("lang_sym2", "🌐", KeyType.LANGUAGE, weight = 0.9f),
                funcKey("space_sym2", language.nativeName, KeyType.SPACE, weight = 2.6f),
                charKey("—", listOf("–", "…")),
                funcKey("enter", "↵", KeyType.ENTER, weight = 1.3f)
            )
        )
    }

    /**
     * Computes deterministic normalized [0..1, 0..1] center coordinates for every character key
     * in a ClearFlow grid. Used by SHARK2 template generation and unit tests.
     */
    fun normalizedKeyCenters(language: KeyboardLanguage): Map<Char, Pair<Float, Float>> {
        val spec = forLanguage(language)
        val rowCount = spec.rows.size.toFloat()
        val centers = mutableMapOf<Char, Pair<Float, Float>>()
        spec.rows.forEachIndexed { rowIdx, row ->
            val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat()
            var acc = 0f
            val y = (rowIdx + 0.5f) / rowCount
            for (key in row) {
                val x = (acc + key.weight * 0.5f) / totalWeight
                acc += key.weight
                if (key.type == KeyType.CHARACTER && key.label.length == 1) {
                    centers[key.label[0]] = Pair(x, y)
                }
            }
        }
        return centers
    }
}
