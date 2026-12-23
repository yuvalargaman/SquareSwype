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
    val hintLabel: String? = null,
    val numberHint: String? = null
)

data class ClearFlowGridSpec(
    val language: KeyboardLanguage,
    val title: String,
    val subtitle: String,
    val rowPatternLabel: String,
    val travelReductionLabel: String,
    val rows: List<List<KeySpec>>,
    val coreLetters: Set<Char>,
    val letterFrequencies: Map<Char, Float>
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
        hint: String? = null,
        num: String? = null
    ): KeySpec {
        val mergedLongPress = buildList {
            if (num != null && num !in longPress) add(num)
            addAll(longPress)
        }
        val resolvedHint = hint ?: longPress.firstOrNull { it != num }
        return KeySpec(
            id = "char_$ch",
            label = ch,
            type = KeyType.CHARACTER,
            weight = 1f,
            longPressOptions = mergedLongPress,
            hintLabel = resolvedHint,
            numberHint = num
        )
    }

    private fun numpadKey(
        digit: String,
        longPress: List<String> = emptyList(),
        hint: String? = longPress.firstOrNull()
    ) = KeySpec(
        id = "num_$digit",
        label = digit,
        type = KeyType.CHARACTER,
        weight = 1.25f,
        longPressOptions = longPress,
        hintLabel = hint
    )

    private fun sideSymKey(
        id: String,
        label: String,
        longPress: List<String> = emptyList(),
        weight: Float = 0.92f
    ) = KeySpec(
        id = id,
        label = label,
        type = KeyType.PUNCTUATION,
        weight = weight,
        longPressOptions = longPress,
        hintLabel = longPress.firstOrNull()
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
        coreLetters = setOf('o', 'h', 'e', 'r', 't', 'a', 's', 'i', 'n'),
        letterFrequencies = mapOf(
            'e' to 1.00f, 't' to 0.72f, 'a' to 0.65f, 'o' to 0.60f, 'i' to 0.56f,
            'n' to 0.54f, 's' to 0.50f, 'h' to 0.48f, 'r' to 0.47f, 'd' to 0.34f,
            'l' to 0.32f, 'c' to 0.22f, 'u' to 0.22f, 'm' to 0.19f, 'w' to 0.19f,
            'f' to 0.18f, 'g' to 0.16f, 'y' to 0.16f, 'p' to 0.15f, 'b' to 0.12f,
            'v' to 0.08f, 'k' to 0.06f, 'j' to 0.02f, 'x' to 0.02f, 'q' to 0.01f, 'z' to 0.01f
        ),
        rows = listOf(
            listOf(
                funcKey("shift", "⇧", KeyType.SHIFT, weight = 1.15f),
                charKey("q", num = "1"),
                charKey("w", num = "2"),
                charKey("c", listOf("ç"), num = "3"),
                charKey("j", num = "4"),
                funcKey("bksp", "⌫", KeyType.BACKSPACE, weight = 1.15f)
            ),
            listOf(
                charKey("y", num = "5"),
                charKey("o", listOf("ó", "ö", "ô"), num = "6"),
                charKey("h", num = "7"),
                charKey("e", listOf("é", "è", "ê"), num = "8"),
                charKey("v", num = "9"),
                charKey("u", listOf("ú", "ü"), num = "0")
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
        coreLetters = setOf('י', 'ו', 'ה', 'א', 'מ', 'ל', 'ר', 'ת', 'נ'),
        letterFrequencies = mapOf(
            'י' to 1.00f, 'ו' to 0.93f, 'ה' to 0.79f, 'מ' to 0.74f, 'ל' to 0.67f,
            'א' to 0.63f, 'ת' to 0.60f, 'ר' to 0.57f, 'נ' to 0.52f, 'ב' to 0.48f,
            'ש' to 0.45f, 'כ' to 0.34f, 'ד' to 0.29f, 'ע' to 0.28f, 'ח' to 0.26f,
            'פ' to 0.24f, 'ק' to 0.22f, 'ס' to 0.17f, 'ג' to 0.15f, 'צ' to 0.14f,
            'ט' to 0.12f, 'ז' to 0.09f
        ),
        rows = listOf(
            listOf(
                funcKey("punct_top", "?", KeyType.PUNCTUATION, weight = 1.05f, longPress = listOf("!", "׳", "״", "-")),
                charKey("ש", listOf("שׁ", "שׂ"), num = "1"),
                charKey("ב", num = "2"),
                charKey("נ", listOf("ן"), hint = "ן", num = "3"),
                charKey("פ", listOf("ף"), hint = "ף", num = "4"),
                funcKey("bksp", "⌫", KeyType.BACKSPACE, weight = 1.05f)
            ),
            listOf(
                charKey("ת", num = "5"),
                charKey("ע", num = "6"),
                charKey("י", listOf("ײ"), num = "7"),
                charKey("ט", num = "8"),
                charKey("ג", listOf("ג׳"), num = "9")
            ),
            listOf(
                charKey("ק", num = "0"),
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
        coreLetters = setOf('ا', 'ل', 'ي', 'م', 'ن', 'ر', 'ت', 'ع', 'و'),
        letterFrequencies = mapOf(
            'ا' to 1.00f, 'ل' to 0.86f, 'ي' to 0.66f, 'م' to 0.58f, 'و' to 0.54f,
            'ن' to 0.51f, 'ر' to 0.45f, 'ت' to 0.42f, 'ع' to 0.36f, 'ب' to 0.34f,
            'د' to 0.29f, 'ف' to 0.27f, 'س' to 0.26f, 'ه' to 0.25f, 'ة' to 0.24f,
            'ق' to 0.23f, 'ك' to 0.22f, 'ح' to 0.21f, 'ى' to 0.19f, 'ج' to 0.16f,
            'ش' to 0.14f, 'ص' to 0.13f, 'خ' to 0.12f, 'ط' to 0.10f, 'ض' to 0.09f,
            'ث' to 0.08f, 'ذ' to 0.07f, 'غ' to 0.07f, 'ز' to 0.06f, 'ظ' to 0.04f
        ),
        rows = listOf(
            listOf(
                funcKey("punct_top", "؟", KeyType.PUNCTUATION, weight = 1.05f, longPress = listOf("!", "،", "؛", "-")),
                charKey("ش", listOf("١"), num = "1"),
                charKey("ة", listOf("ه", "٢"), hint = "ه", num = "2"),
                charKey("س", listOf("٣"), num = "3"),
                charKey("خ", listOf("٤"), num = "4"),
                charKey("ر", listOf("٥"), num = "5"),
                funcKey("bksp", "⌫", KeyType.BACKSPACE, weight = 1.05f)
            ),
            listOf(
                charKey("ظ", listOf("٦"), num = "6"),
                charKey("ك", listOf("٧"), num = "7"),
                charKey("م", listOf("٨"), num = "8"),
                charKey("ع", listOf("٩"), num = "9"),
                charKey("ف", listOf("٠"), num = "0"),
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
        coreLetters = setOf('e', 'n', 'r', 'a', 's', 'i', 'd', 't', 'u'),
        letterFrequencies = mapOf(
            'e' to 1.00f, 'n' to 0.58f, 'i' to 0.46f, 's' to 0.43f, 'r' to 0.42f,
            'a' to 0.40f, 't' to 0.37f, 'd' to 0.30f, 'h' to 0.28f, 'u' to 0.26f,
            'l' to 0.21f, 'c' to 0.18f, 'g' to 0.18f, 'm' to 0.15f, 'o' to 0.15f,
            'b' to 0.11f, 'w' to 0.11f, 'f' to 0.10f, 'k' to 0.08f, 'z' to 0.07f,
            'p' to 0.05f, 'v' to 0.04f, 'j' to 0.02f, 'y' to 0.01f, 'x' to 0.01f, 'q' to 0.01f
        ),
        rows = listOf(
            listOf(
                funcKey("shift", "⇧", KeyType.SHIFT, weight = 1.15f),
                charKey("k", num = "1"),
                charKey("o", listOf("ö", "ô"), hint = "ö", num = "2"),
                charKey("t", num = "3"),
                charKey("v", num = "4"),
                funcKey("bksp", "⌫", KeyType.BACKSPACE, weight = 1.15f)
            ),
            listOf(
                charKey("f", num = "5"),
                charKey("l", num = "6"),
                charKey("r", num = "7"),
                charKey("a", listOf("ä", "à"), hint = "ä", num = "8"),
                charKey("s", listOf("ß", "$"), hint = "ß", num = "9"),
                charKey("p", num = "0")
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
        coreLetters = setOf('о', 'е', 'а', 'и', 'н', 'т', 'р', 'в', 'с'),
        letterFrequencies = mapOf(
            'о' to 1.00f, 'е' to 0.77f, 'а' to 0.73f, 'и' to 0.67f, 'н' to 0.61f,
            'т' to 0.57f, 'с' to 0.50f, 'р' to 0.43f, 'в' to 0.41f, 'л' to 0.40f,
            'к' to 0.32f, 'м' to 0.29f, 'д' to 0.27f, 'п' to 0.26f, 'у' to 0.24f,
            'я' to 0.18f, 'ы' to 0.17f, 'ь' to 0.16f, 'г' to 0.15f, 'з' to 0.15f,
            'б' to 0.14f, 'ч' to 0.13f, 'й' to 0.11f, 'х' to 0.09f, 'ж' to 0.09f,
            'ш' to 0.07f, 'ю' to 0.06f, 'ц' to 0.04f, 'щ' to 0.03f, 'э' to 0.03f, 'ф' to 0.02f
        ),
        rows = listOf(
            listOf(
                funcKey("shift", "⇧", KeyType.SHIFT, weight = 1.05f),
                charKey("х", num = "1"),
                charKey("з", num = "2"),
                charKey("д", num = "3"),
                charKey("м", num = "4"),
                charKey("э", num = "5"),
                funcKey("bksp", "⌫", KeyType.BACKSPACE, weight = 1.05f)
            ),
            listOf(
                charKey("г", num = "6"),
                charKey("к", num = "7"),
                charKey("а", num = "8"),
                charKey("н", num = "9"),
                charKey("и", num = "0"),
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
        coreLetters = setOf('e', 'a', 'i', 's', 'n', 'r', 't', 'o', 'l'),
        letterFrequencies = mapOf(
            'e' to 1.00f, 'a' to 0.54f, 's' to 0.54f, 'i' to 0.51f, 't' to 0.49f,
            'n' to 0.48f, 'r' to 0.45f, 'u' to 0.43f, 'l' to 0.37f, 'o' to 0.36f,
            'd' to 0.25f, 'c' to 0.22f, 'm' to 0.20f, 'p' to 0.20f, 'v' to 0.12f,
            'q' to 0.09f, 'f' to 0.08f, 'b' to 0.07f, 'g' to 0.07f, 'h' to 0.06f,
            'j' to 0.04f, 'x' to 0.03f, 'y' to 0.02f, 'z' to 0.02f, 'w' to 0.01f, 'k' to 0.01f
        ),
        rows = listOf(
            listOf(
                funcKey("shift", "⇧", KeyType.SHIFT, weight = 1.15f),
                charKey("z", num = "1"),
                charKey("q", num = "2"),
                charKey("d", num = "3"),
                charKey("w", num = "4"),
                funcKey("bksp", "⌫", KeyType.BACKSPACE, weight = 1.15f)
            ),
            listOf(
                charKey("x", num = "5"),
                charKey("n", num = "6"),
                charKey("u", listOf("ù", "û", "ü"), hint = "ù", num = "7"),
                charKey("s", num = "8"),
                charKey("m", num = "9"),
                charKey("y", listOf("ÿ"), num = "0")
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
        coreLetters = setOf('e', 'a', 'o', 's', 'r', 'n', 'i', 'd', 'l'),
        letterFrequencies = mapOf(
            'e' to 1.00f, 'a' to 0.92f, 'o' to 0.64f, 's' to 0.58f, 'r' to 0.50f,
            'n' to 0.49f, 'i' to 0.46f, 'd' to 0.43f, 'l' to 0.37f, 'c' to 0.34f,
            't' to 0.34f, 'u' to 0.29f, 'm' to 0.23f, 'p' to 0.18f, 'b' to 0.11f,
            'g' to 0.09f, 'v' to 0.07f, 'y' to 0.07f, 'q' to 0.06f, 'h' to 0.05f,
            'f' to 0.05f, 'z' to 0.04f, 'j' to 0.03f, 'ñ' to 0.03f, 'x' to 0.02f,
            'k' to 0.01f, 'w' to 0.01f
        ),
        rows = listOf(
            listOf(
                funcKey("shift", "⇧", KeyType.SHIFT, weight = 1.05f),
                charKey("f", num = "1"),
                charKey("g", num = "2"),
                charKey("c", num = "3"),
                charKey("h", num = "4"),
                charKey("y", num = "5"),
                funcKey("bksp", "⌫", KeyType.BACKSPACE, weight = 1.05f)
            ),
            listOf(
                charKey("q", num = "6"),
                charKey("u", listOf("ú", "ü"), hint = "ú", num = "7"),
                charKey("s", num = "8"),
                charKey("o", listOf("ó"), hint = "ó", num = "9"),
                charKey("p", num = "0"),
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

    /**
     * Classic 3x4 Telephone/Calculator Numpad (1-2-3 / 4-5-6 / 7-8-9 / ,-0-.)
     * flanked by math & quick punctuation columns, with 1-tap `=\<` jump to full Symbols & Arrows.
     */
    fun symbolsPrimary(language: KeyboardLanguage): List<List<KeySpec>> {
        val comma = if (language == KeyboardLanguage.ARABIC) "،" else ","
        val qmark = if (language == KeyboardLanguage.ARABIC) "؟" else "?"
        val currency = when (language) {
            KeyboardLanguage.HEBREW -> "₪"
            KeyboardLanguage.ARABIC -> "$"
            KeyboardLanguage.GERMAN, KeyboardLanguage.FRENCH, KeyboardLanguage.SPANISH -> "€"
            KeyboardLanguage.RUSSIAN -> "₽"
            KeyboardLanguage.ENGLISH -> "$"
        }
        val otherCurrencies = listOf("$", "€", "£", "₪", "₽", "¥").filter { it != currency }
        return listOf(
            listOf(
                sideSymKey("np_plus", "+", listOf("±", "#")),
                numpadKey("1", listOf("١", "¹", "½"), hint = if (language == KeyboardLanguage.ARABIC) "١" else null),
                numpadKey("2", listOf("٢", "²", "⅔"), hint = if (language == KeyboardLanguage.ARABIC) "٢" else null),
                numpadKey("3", listOf("٣", "³", "¾"), hint = if (language == KeyboardLanguage.ARABIC) "٣" else null),
                funcKey("bksp", "⌫", KeyType.BACKSPACE, weight = 0.95f)
            ),
            listOf(
                sideSymKey("np_minus", "-", listOf("—", "–", "_")),
                numpadKey("4", listOf("٤", "⁴"), hint = if (language == KeyboardLanguage.ARABIC) "٤" else null),
                numpadKey("5", listOf("٥", "⁵"), hint = if (language == KeyboardLanguage.ARABIC) "٥" else null),
                numpadKey("6", listOf("٦"), hint = if (language == KeyboardLanguage.ARABIC) "٦" else null),
                sideSymKey("np_slash", "/", listOf("\\", "|", "÷"), weight = 0.95f)
            ),
            listOf(
                sideSymKey("np_star", "*", listOf("×", "@", "#")),
                numpadKey("7", listOf("٧"), hint = if (language == KeyboardLanguage.ARABIC) "٧" else null),
                numpadKey("8", listOf("٨"), hint = if (language == KeyboardLanguage.ARABIC) "٨" else null),
                numpadKey("9", listOf("٩"), hint = if (language == KeyboardLanguage.ARABIC) "٩" else null),
                sideSymKey("np_pct", "%", listOf(currency) + otherCurrencies, weight = 0.95f)
            ),
            listOf(
                funcKey("sym_more", "=\\<", KeyType.SYMBOLS, weight = 0.92f),
                sideSymKey("np_comma", comma, listOf(":", ";", "(", ")"), weight = 1.25f),
                numpadKey("0", listOf("+", "°", "٠"), hint = "+"),
                sideSymKey("np_dot", ".", listOf("…", "!", qmark), weight = 1.25f),
                sideSymKey("np_eq", "=", listOf("≠", "≈", "≤", "≥"), weight = 0.95f)
            ),
            listOf(
                funcKey("abc", "ABC", KeyType.SYMBOLS, weight = 1.05f),
                sideSymKey("np_at", "@", listOf("#", "&", currency), weight = 0.85f),
                funcKey("space_sym", language.nativeName, KeyType.SPACE, weight = 2.0f),
                sideSymKey("np_q", qmark, listOf("!", "¿", "¡", "\"", "'"), weight = 0.85f),
                funcKey("enter", "↵", KeyType.ENTER, weight = 1.15f)
            )
        )
    }

    /**
     * Full Punctuation, Language Special Characters, Math Symbols & Arrows view (`=\<`).
     */
    fun symbolsSecondary(language: KeyboardLanguage): List<List<KeySpec>> {
        val qmark = if (language == KeyboardLanguage.ARABIC) "؟" else "?"
        val semi = if (language == KeyboardLanguage.ARABIC) "؛" else ";"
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
                charKey("$", listOf("¢")), charKey("€"), charKey("£"), charKey("₪"), charKey("¥"), charKey("°", listOf("℃", "℉"))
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
                charKey("@", listOf("©", "®", "™")),
                charKey("#", listOf("№", "§")),
                charKey("&", listOf("%", "‰")),
                charKey("_", listOf("—", "–")),
                charKey("\"", listOf("„", "“", "«", "»")),
                charKey("'", listOf("`", "’", "׳", "״"))
            ),
            listOf(
                charKey("(", listOf("«")),
                charKey(")", listOf("»")),
                charKey("[", listOf("{", "⟨")),
                charKey("]", listOf("}", "⟩")),
                charKey("<", listOf("≤", "{")),
                charKey(">", listOf("≥", "}"))
            ),
            listOf(
                funcKey("sym_123", "123", KeyType.SYMBOLS, weight = 1.15f),
                charKey("!", listOf("¡", "‼")),
                charKey(qmark, listOf("¿", "؟", "?")),
                charKey(":", listOf("…")),
                charKey(semi, listOf(",", "،")),
                charKey("~", listOf("≈", "≠", "±", "√")),
                charKey("|", listOf("\\", "^", "•", "✓"))
            ),
            listOf(
                funcKey("abc", "ABC", KeyType.SYMBOLS, weight = 1.2f),
                funcKey("lang_sym2", "🌐", KeyType.LANGUAGE, weight = 0.9f),
                funcKey("space_sym2", language.nativeName, KeyType.SPACE, weight = 2.6f),
                charKey("\\", listOf("/", "|", "—")),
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
