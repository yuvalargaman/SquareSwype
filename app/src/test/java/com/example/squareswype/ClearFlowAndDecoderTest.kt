package com.example.squareswype

import com.example.squareswype.data.ClearFlowLayouts
import com.example.squareswype.data.KeyType
import com.example.squareswype.data.KeyboardLanguage
import com.example.squareswype.data.ScriptNormalizer
import com.example.squareswype.engine.OfflineDictionary
import com.example.squareswype.engine.Shark2Decoder
import com.example.squareswype.engine.TracePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClearFlowAndDecoderTest {

    @Test
    fun clearFlowUsHasExact26LettersIn46664Grid() {
        val spec = ClearFlowLayouts.forLanguage(KeyboardLanguage.ENGLISH)
        val charRows = spec.rows.map { row ->
            row.filter { it.type == KeyType.CHARACTER }.map { it.label }
        }.filter { it.isNotEmpty() }
        assertEquals(listOf(4, 6, 6, 6, 4), charRows.map { it.size })
        assertTrue(spec.rows.last().any { it.type == KeyType.SPACE })
        assertEquals(listOf("q", "w", "c", "j"), charRows[0])
        assertEquals(listOf("y", "o", "h", "e", "v", "u"), charRows[1])
        assertEquals(listOf("x", "r", "t", "a", "l", "b"), charRows[2])
        assertEquals(listOf("f", "s", "i", "n", "d", "z"), charRows[3])
        assertEquals(listOf("p", "m", "g", "k"), charRows[4])
        val allChars = charRows.flatten().toSet()
        assertEquals(('a'..'z').map { it.toString() }.toSet(), allChars)
    }

    @Test
    fun clearFlowHeHasAll22BaseLettersAndLongPressSofit() {
        val spec = ClearFlowLayouts.forLanguage(KeyboardLanguage.HEBREW)
        val charRows = spec.rows.map { row ->
            row.filter { it.type == KeyType.CHARACTER }
        }.filter { it.isNotEmpty() }
        assertEquals(listOf(4, 5, 5, 4, 4), charRows.map { it.size })
        assertTrue(spec.rows.last().any { it.type == KeyType.SPACE })
        val allLetters = charRows.flatten().map { it.label[0] }.toSet()
        val expected22 = "אבגדהוזחטיכלמנסעפצקרשת".toSet()
        assertEquals(expected22, allLetters)

        val longPressChars = charRows.flatten().flatMap { it.longPressOptions }.toSet()
        assertTrue(longPressChars.containsAll(listOf("ך", "ם", "ן", "ף", "ץ")))
    }

    @Test
    fun clearFlowArHasAll30LettersIncludingTaaMarbutaAndAlifMaqsura() {
        val spec = ClearFlowLayouts.forLanguage(KeyboardLanguage.ARABIC)
        val charRows = spec.rows.map { row ->
            row.filter { it.type == KeyType.CHARACTER }
        }.filter { it.isNotEmpty() }
        assertEquals(listOf(5, 7, 6, 7, 5), charRows.map { it.size })
        assertTrue(spec.rows.last().any { it.type == KeyType.SPACE })
        val allLetters = charRows.flatten().map { it.label[0] }.toSet()
        val expected30 = "ابتثجحخدذرزسشصضطظعغفقكلمنهويىة".toSet()
        assertEquals(expected30, allLetters)

        val longPressChars = charRows.flatten().flatMap { it.longPressOptions }.toSet()
        assertTrue(longPressChars.containsAll(listOf("أ", "إ", "آ", "ء", "ؤ", "ئ", "لا")))
    }

    @Test
    fun scriptNormalizerHandlesHebrewSofitAndArabicHamza() {
        assertEquals("שלומ", ScriptNormalizer.toSwipeKeySequence("שלום", KeyboardLanguage.HEBREW))
        assertEquals("שלום", ScriptNormalizer.applyHebrewAutoSofit("שלומ"))
        assertEquals("בוקר", ScriptNormalizer.applyHebrewAutoSofit("בוקר"))

        assertEquals("اريد", ScriptNormalizer.toSwipeKeySequence("أريد", KeyboardLanguage.ARABIC))
        assertEquals("الى", ScriptNormalizer.toSwipeKeySequence("إلى", KeyboardLanguage.ARABIC))
        assertEquals("مساا", ScriptNormalizer.toSwipeKeySequence("مساء", KeyboardLanguage.ARABIC))
    }

    @Test
    fun shark2DecodesEnglishHebrewAndArabicClearFlowSwipes() {
        val dict = OfflineDictionary()
        dict.loadEntries(
            KeyboardLanguage.ENGLISH,
            listOf("hello" to 5000, "world" to 4500, "clearflow" to 4000, "swipe" to 3800, "offline" to 3500)
        )
        dict.loadEntries(
            KeyboardLanguage.HEBREW,
            listOf("שלום" to 5000, "תודה" to 4500, "בוקר" to 4200, "מקלדת" to 3500, "עברית" to 3400)
        )
        dict.loadEntries(
            KeyboardLanguage.ARABIC,
            listOf("السلام" to 5000, "أريد" to 4600, "إلى" to 4400, "مرحبا" to 4200, "العربية" to 3500)
        )

        val decoder = Shark2Decoder(dict)

        // English ClearFlow US swipe for "clearflow" with slight realistic finger jitter
        val enTrace = buildSimulatedSwipe(KeyboardLanguage.ENGLISH, "clearflow", jitter = 0.015f)
        val enRes = decoder.decode(KeyboardLanguage.ENGLISH, enTrace)
        assertEquals("clearflow", enRes.firstOrNull()?.word)

        // Hebrew ClearFlow-HE swipe over 22 base keys "שלומ" -> automatically restores Sofit "שלום"!
        val heTrace = buildSimulatedSwipe(KeyboardLanguage.HEBREW, "שלומ", jitter = 0.015f)
        val heRes = decoder.decode(KeyboardLanguage.HEBREW, heTrace)
        assertEquals("שלום", heRes.firstOrNull()?.word)

        // Arabic ClearFlow-AR swipe over "اريد" -> automatically restores Hamza "أريد"!
        val arTrace1 = buildSimulatedSwipe(KeyboardLanguage.ARABIC, "اريد", jitter = 0.012f)
        val arRes1 = decoder.decode(KeyboardLanguage.ARABIC, arTrace1)
        assertEquals("أريد", arRes1.firstOrNull()?.word)

        // Arabic ClearFlow-AR swipe over "السلام" (tests adjacent ال core!)
        val arTrace2 = buildSimulatedSwipe(KeyboardLanguage.ARABIC, "السلام", jitter = 0.012f)
        val arRes2 = decoder.decode(KeyboardLanguage.ARABIC, arTrace2)
        assertEquals("السلام", arRes2.firstOrNull()?.word)
    }

    @Test
    fun customWordsPersistReloadAndDecodeOnClearFlow() {
        val tempFile = java.io.File.createTempFile("personal_dict_test", ".tsv")
        try {
            val writerDict = OfflineDictionary(tempFile)
            val added = writerDict.addCustomWordsBatch(KeyboardLanguage.HEBREW, "אחושלוקי, סחטיין\nמגניבב")
            assertEquals(3, added)
            assertTrue(writerDict.containsWord(KeyboardLanguage.HEBREW, "אחושלוקי"))

            // Simulate separate IME process reloading from disk
            val imeDict = OfflineDictionary(tempFile)
            assertTrue(imeDict.reloadPersonalWordsIfChanged())
            assertTrue(imeDict.getPersonalWords(KeyboardLanguage.HEBREW).contains("אחושלוקי"))

            val decoder = Shark2Decoder(imeDict)
            val trace = buildSimulatedSwipe(KeyboardLanguage.HEBREW, "אחושלוקי", jitter = 0.01f)
            assertEquals("אחושלוקי", decoder.decode(KeyboardLanguage.HEBREW, trace).firstOrNull()?.word)

            assertTrue(imeDict.removePersonalWord(KeyboardLanguage.HEBREW, "אחושלוקי"))
            assertTrue(!imeDict.containsWord(KeyboardLanguage.HEBREW, "אחושלוקי"))
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun expandedHebrewAssetContainsSlangAndLargeVocabulary() {
        val assetFile = java.io.File("src/main/assets/dicts/he_dict.tsv")
        assertTrue("Expected he_dict.tsv to exist", assetFile.exists())
        val dict = OfflineDictionary()
        assetFile.inputStream().use { dict.loadFromStream(KeyboardLanguage.HEBREW, it) }
        assertTrue("Expected >4000 Hebrew words", dict.bundledWordCount(KeyboardLanguage.HEBREW) > 4000)

        val slangWords = listOf("סבבה", "אחלה", "יאללה", "וואלה", "תכלס", "דוגרי", "פדיחה", "חבלז", "זורם", "סופש")
        slangWords.forEach { w ->
            assertTrue("Missing Hebrew slang word: $w", dict.containsWord(KeyboardLanguage.HEBREW, w))
        }

        // Verify SHARK2 decodes Hebrew slang against the full 5,600+ word dictionary!
        val decoder = Shark2Decoder(dict)
        val trace = buildSimulatedSwipe(KeyboardLanguage.HEBREW, "סבבה", jitter = 0.01f)
        assertEquals("סבבה", decoder.decode(KeyboardLanguage.HEBREW, trace).firstOrNull()?.word)
    }

    @Test
    fun extractLastWordSegmentHandlesEnglishHebrewArabicAndTrailingSpaces() {
        assertEquals(
            "world ",
            com.example.squareswype.ime.KeyboardController.extractLastWordSegment("hello world ")
        )
        assertEquals(
            "hello",
            com.example.squareswype.ime.KeyboardController.extractLastWordSegment("hello")
        )
        assertEquals(
            "סבבה ",
            com.example.squareswype.ime.KeyboardController.extractLastWordSegment("שלום אחי סבבה ")
        )
        assertEquals(
            "اليوم",
            com.example.squareswype.ime.KeyboardController.extractLastWordSegment("السلام عليكم اليوم")
        )
        assertEquals(
            "\n",
            com.example.squareswype.ime.KeyboardController.extractLastWordSegment("line1\n")
        )
        assertEquals(
            "",
            com.example.squareswype.ime.KeyboardController.extractLastWordSegment("")
        )
    }

    @Test
    fun eachClearFlowLayoutHasExactlyOneLanguageSwitchButtonOnBottomRow() {
        KeyboardLanguage.entries.forEach { lang ->
            val spec = ClearFlowLayouts.forLanguage(lang)
            val allLangKeys = spec.rows.flatten().filter { it.type == KeyType.LANGUAGE }
            assertEquals("Expected single language button for $lang", 1, allLangKeys.size)
            assertTrue(
                "Expected language button on bottom row for $lang",
                spec.rows.last().any { it.type == KeyType.LANGUAGE }
            )
        }
    }

    @Test
    fun themesAndOneHandedModesRoundTripCleanly() {
        com.example.squareswype.ui.theme.KeyboardThemeId.entries.forEach { theme ->
            assertEquals(theme, com.example.squareswype.ui.theme.KeyboardThemeId.fromId(theme.id))
        }
        assertEquals(
            com.example.squareswype.ui.theme.KeyboardThemeId.SYSTEM,
            com.example.squareswype.ui.theme.KeyboardThemeId.fromId("unknown")
        )
        com.example.squareswype.data.OneHandedMode.entries.forEach { mode ->
            assertEquals(mode, com.example.squareswype.data.OneHandedMode.fromId(mode.id))
        }
    }

    @Test
    fun hebrewShortWordAzVsAchAndDynamicLinkingPrefixesDecodeAccurately() {
        val assetFile = java.io.File("src/main/assets/dicts/he_dict.tsv")
        assertTrue(assetFile.exists())
        val dict = OfflineDictionary()
        assetFile.inputStream().use { dict.loadFromStream(KeyboardLanguage.HEBREW, it) }

        // Add a brand-new custom word (not pre-prefixed) to prove dynamic אותיות קישור works on custom words too!
        dict.addCustomWord(KeyboardLanguage.HEBREW, "פיצריה")

        val decoder = Shark2Decoder(dict)

        // Regression test: swiping א -> ז MUST produce "אז" (not "אח"), and א -> ח MUST produce "אח"
        val azTrace = buildSimulatedSwipe(KeyboardLanguage.HEBREW, "אז", jitter = 0.008f)
        assertEquals("אז", decoder.decode(KeyboardLanguage.HEBREW, azTrace).firstOrNull()?.word)

        val achTrace = buildSimulatedSwipe(KeyboardLanguage.HEBREW, "אח", jitter = 0.008f)
        assertEquals("אח", decoder.decode(KeyboardLanguage.HEBREW, achTrace).firstOrNull()?.word)

        // Dynamic אותיות קישור (משה וכלב): single & compound prefixes on built-in & custom words
        val veShwarma = buildSimulatedSwipe(KeyboardLanguage.HEBREW, "ושווארמה", jitter = 0.008f)
        assertEquals("ושווארמה", decoder.decode(KeyboardLanguage.HEBREW, veShwarma).firstOrNull()?.word)

        val ksheSababa = buildSimulatedSwipe(KeyboardLanguage.HEBREW, "כשסבבה", jitter = 0.008f)
        assertEquals("כשסבבה", decoder.decode(KeyboardLanguage.HEBREW, ksheSababa).firstOrNull()?.word)

        val lePizzeria = buildSimulatedSwipe(KeyboardLanguage.HEBREW, "לפיצריה", jitter = 0.008f)
        assertEquals("לפיצריה", decoder.decode(KeyboardLanguage.HEBREW, lePizzeria).firstOrNull()?.word)

        // Tap-typing prefix suggestions with אותיות קישור
        val prefixSuggestions = dict.suggestPrefix(KeyboardLanguage.HEBREW, "כשסב", limit = 3)
        assertTrue("Expected כשסבבה in suggestions: $prefixSuggestions", prefixSuggestions.contains("כשסבבה"))
    }

    @Test
    fun germanRussianFrenchAndSpanishLayoutsAndSwipeDecodingWorkEndToEnd() {
        // 1. German (26 letters + umlauts/ß on long-press + auto-restoration)
        val deSpec = ClearFlowLayouts.forLanguage(KeyboardLanguage.GERMAN)
        val deChars = deSpec.rows.flatten().filter { it.type == KeyType.CHARACTER }.map { it.label }.toSet()
        assertEquals(('a'..'z').map { it.toString() }.toSet(), deChars)
        assertTrue(deSpec.rows.last().any { it.type == KeyType.SPACE })

        val deDict = OfflineDictionary()
        java.io.File("src/main/assets/dicts/de_dict.tsv").inputStream().use {
            deDict.loadFromStream(KeyboardLanguage.GERMAN, it)
        }
        val deDecoder = Shark2Decoder(deDict)
        val uberTrace = buildSimulatedSwipe(KeyboardLanguage.GERMAN, "uber", jitter = 0.008f)
        assertEquals("über", deDecoder.decode(KeyboardLanguage.GERMAN, uberTrace).firstOrNull()?.word)

        // 2. Russian (31 Cyrillic letters + ё/ъ on long-press + auto-restoration)
        val ruSpec = ClearFlowLayouts.forLanguage(KeyboardLanguage.RUSSIAN)
        val ruChars = ruSpec.rows.flatten().filter { it.type == KeyType.CHARACTER }.map { it.label[0] }.toSet()
        assertEquals("абвгдежзийклмнопрстуфхцчшщыьэюя".toSet(), ruChars)
        val ruLongPress = ruSpec.rows.flatten().flatMap { it.longPressOptions }.toSet()
        assertTrue(ruLongPress.containsAll(listOf("ё", "ъ")))

        val ruDict = OfflineDictionary()
        java.io.File("src/main/assets/dicts/ru_dict.tsv").inputStream().use {
            ruDict.loadFromStream(KeyboardLanguage.RUSSIAN, it)
        }
        val ruDecoder = Shark2Decoder(ruDict)
        val privetTrace = buildSimulatedSwipe(KeyboardLanguage.RUSSIAN, "привет", jitter = 0.008f)
        assertEquals("привет", ruDecoder.decode(KeyboardLanguage.RUSSIAN, privetTrace).firstOrNull()?.word)

        // 3. French (26 letters + accents/ç/œ auto-restoration)
        val frSpec = ClearFlowLayouts.forLanguage(KeyboardLanguage.FRENCH)
        val frChars = frSpec.rows.flatten().filter { it.type == KeyType.CHARACTER }.map { it.label }.toSet()
        assertEquals(('a'..'z').map { it.toString() }.toSet(), frChars)

        val frDict = OfflineDictionary()
        java.io.File("src/main/assets/dicts/fr_dict.tsv").inputStream().use {
            frDict.loadFromStream(KeyboardLanguage.FRENCH, it)
        }
        val frDecoder = Shark2Decoder(frDict)
        val bonjourTrace = buildSimulatedSwipe(KeyboardLanguage.FRENCH, "bonjour", jitter = 0.008f)
        assertEquals("bonjour", frDecoder.decode(KeyboardLanguage.FRENCH, bonjourTrace).firstOrNull()?.word)
        val francaisTrace = buildSimulatedSwipe(KeyboardLanguage.FRENCH, "francais", jitter = 0.008f)
        assertEquals("français", frDecoder.decode(KeyboardLanguage.FRENCH, francaisTrace).firstOrNull()?.word)

        // 4. Spanish (27 letters incl. dedicated ñ + acute accent auto-restoration)
        val esSpec = ClearFlowLayouts.forLanguage(KeyboardLanguage.SPANISH)
        val esChars = esSpec.rows.flatten().filter { it.type == KeyType.CHARACTER }.map { it.label[0] }.toSet()
        assertEquals("abcdefghijklmnñopqrstuvwxyz".toSet(), esChars)

        val esDict = OfflineDictionary()
        java.io.File("src/main/assets/dicts/es_dict.tsv").inputStream().use {
            esDict.loadFromStream(KeyboardLanguage.SPANISH, it)
        }
        val esDecoder = Shark2Decoder(esDict)
        val mananaTrace = buildSimulatedSwipe(KeyboardLanguage.SPANISH, "mañana", jitter = 0.008f)
        assertEquals("mañana", esDecoder.decode(KeyboardLanguage.SPANISH, mananaTrace).firstOrNull()?.word)
        val espanolTrace = buildSimulatedSwipe(KeyboardLanguage.SPANISH, "español", jitter = 0.008f)
        assertEquals("español", esDecoder.decode(KeyboardLanguage.SPANISH, espanolTrace).firstOrNull()?.word)
    }

    @Test
    fun resolveThemeFollowsSystemDarkLightAndLongPressDefaultsAreValid() {
        val autoSettings = com.example.squareswype.data.KeyboardSettings(
            followSystemDarkLight = true,
            darkThemeId = com.example.squareswype.ui.theme.KeyboardThemeId.MIDNIGHT,
            lightThemeId = com.example.squareswype.ui.theme.KeyboardThemeId.WARM_SAND,
            themeId = com.example.squareswype.ui.theme.KeyboardThemeId.FOREST
        )
        assertEquals(com.example.squareswype.ui.theme.KeyboardThemeId.MIDNIGHT, autoSettings.resolveTheme(isSystemDark = true))
        assertEquals(com.example.squareswype.ui.theme.KeyboardThemeId.WARM_SAND, autoSettings.resolveTheme(isSystemDark = false))

        val fixedSettings = autoSettings.copy(followSystemDarkLight = false)
        assertEquals(com.example.squareswype.ui.theme.KeyboardThemeId.FOREST, fixedSettings.resolveTheme(isSystemDark = true))
        assertEquals(com.example.squareswype.ui.theme.KeyboardThemeId.FOREST, fixedSettings.resolveTheme(isSystemDark = false))

        assertTrue(
            autoSettings.longPressDurationMs in
                com.example.squareswype.data.KeyboardPreferences.MIN_LONG_PRESS_MS..
                com.example.squareswype.data.KeyboardPreferences.MAX_LONG_PRESS_MS
        )
    }

    @Test
    fun symbolsPrimaryIsTrue3x4NumpadAndMainLayoutsShowAll10NumberHints() {
        KeyboardLanguage.entries.forEach { lang ->
            // Every main ClearFlow layout must clearly display all 10 digits 0..9 as unobstructed numberHints
            val mainNumHints = ClearFlowLayouts.forLanguage(lang).rows.flatten()
                .mapNotNull { it.numberHint }
                .toSet()
            assertEquals("Expected all 10 digits 0..9 on main keyboard for $lang", ('0'..'9').map { it.toString() }.toSet(), mainNumHints)

            // Primary symbols page must be a true 3x4 numpad (1-2-3 / 4-5-6 / 7-8-9 / ,-0-.)
            val numpadRows = ClearFlowLayouts.symbolsPrimary(lang)
            assertEquals(listOf("1", "2", "3"), numpadRows[0].filter { it.id.startsWith("num_") }.map { it.label })
            assertEquals(listOf("4", "5", "6"), numpadRows[1].filter { it.id.startsWith("num_") }.map { it.label })
            assertEquals(listOf("7", "8", "9"), numpadRows[2].filter { it.id.startsWith("num_") }.map { it.label })
            assertEquals(listOf("0"), numpadRows[3].filter { it.id.startsWith("num_") }.map { it.label })
            assertTrue("Expected =\\< switch on numpad for $lang", numpadRows.flatten().any { it.label == "=\\<" })

            // Secondary symbols page must contain punctuation, special chars, and all 6 arrows
            val secondaryLabels = ClearFlowLayouts.symbolsSecondary(lang).flatten().map { it.label }.toSet()
            assertTrue(
                "Expected arrows in secondary symbols for $lang",
                secondaryLabels.containsAll(listOf("←", "↑", "↓", "→", "↔", "↩"))
            )
            assertTrue("Expected punctuation in secondary symbols for $lang", secondaryLabels.containsAll(listOf("@", "#", "!", ":", "(", ")")))
            assertTrue("Expected 123 return key in secondary symbols for $lang", secondaryLabels.contains("123"))
        }
    }

    @Test
    fun inputFieldAndInlineUrlEmailDetectionWorksOffline() {
        // EditorInfo field classification
        assertEquals(
            com.example.squareswype.data.InputFieldContext.EMAIL,
            com.example.squareswype.data.InputContextDetector.detectFromEditorInfo(
                android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            )
        )
        assertEquals(
            com.example.squareswype.data.InputFieldContext.EMAIL,
            com.example.squareswype.data.InputContextDetector.detectFromEditorInfo(
                android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
            )
        )
        assertEquals(
            com.example.squareswype.data.InputFieldContext.URL,
            com.example.squareswype.data.InputContextDetector.detectFromEditorInfo(
                android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            )
        )
        assertEquals(
            com.example.squareswype.data.InputFieldContext.NUMBER,
            com.example.squareswype.data.InputContextDetector.detectFromEditorInfo(
                android.text.InputType.TYPE_CLASS_NUMBER
            )
        )
        assertEquals(
            com.example.squareswype.data.InputFieldContext.NORMAL,
            com.example.squareswype.data.InputContextDetector.detectFromEditorInfo(
                android.text.InputType.TYPE_CLASS_TEXT
            )
        )

        // Inline dynamic detection while typing inside normal text fields
        assertEquals(
            com.example.squareswype.data.InputFieldContext.EMAIL,
            com.example.squareswype.data.InputContextDetector.detectInlineContext("Contact me at yuval@gm")
        )
        assertEquals(
            com.example.squareswype.data.InputFieldContext.URL,
            com.example.squareswype.data.InputContextDetector.detectInlineContext("Visit https://github.com/yuval")
        )
        assertEquals(
            com.example.squareswype.data.InputFieldContext.URL,
            com.example.squareswype.data.InputContextDetector.detectInlineContext("Check www.example")
        )
        assertEquals(
            com.example.squareswype.data.InputFieldContext.URL,
            com.example.squareswype.data.InputContextDetector.detectInlineContext("squareswype.io")
        )
        // Trailing space resets inline context back to normal text
        assertEquals(
            com.example.squareswype.data.InputFieldContext.NORMAL,
            com.example.squareswype.data.InputContextDetector.detectInlineContext("yuval@gmail.com ")
        )
        assertEquals(
            com.example.squareswype.data.InputFieldContext.NORMAL,
            com.example.squareswype.data.InputContextDetector.detectInlineContext("hello world")
        )

        // Smart chip suggestions & prefix replacement (avoiding duplicates like yuval@gmgmail.com or site..com)
        val emailChips = com.example.squareswype.data.InputContextDetector.quickSuggestionsFor(
            com.example.squareswype.data.InputFieldContext.EMAIL,
            "yuval@gm"
        )
        assertEquals("gmail.com", emailChips.first())
        assertEquals(
            Pair(2, "gmail.com"),
            com.example.squareswype.data.InputContextDetector.computeReplacementForChip("yuval@gm", "gmail.com")
        )
        assertEquals(
            Pair(1, ".com"),
            com.example.squareswype.data.InputContextDetector.computeReplacementForChip("example.", ".com")
        )
    }

    @Test
    fun multiTapSpacebarCyclesPunctuationPerLanguage() {
        // English / Hebrew: Space x2 -> ". ", x3 -> "? ", x4 -> "! ", x5 -> ", ", x6 -> ". "
        val tap2 = com.example.squareswype.ime.KeyboardController.nextMultiTapSpaceTransition(
            language = KeyboardLanguage.ENGLISH,
            currentTapCount = 1,
            textBeforeCursor = "hello "
        )
        assertNotNull(tap2)
        assertEquals(1, tap2!!.deleteChars)
        assertEquals(". ", tap2.insertText)
        assertEquals(2, tap2.nextTapCount)

        val tap3 = com.example.squareswype.ime.KeyboardController.nextMultiTapSpaceTransition(
            language = KeyboardLanguage.ENGLISH,
            currentTapCount = 2,
            textBeforeCursor = "hello. "
        )
        assertNotNull(tap3)
        assertEquals(2, tap3!!.deleteChars)
        assertEquals("? ", tap3.insertText)

        val tap4 = com.example.squareswype.ime.KeyboardController.nextMultiTapSpaceTransition(
            language = KeyboardLanguage.ENGLISH,
            currentTapCount = 3,
            textBeforeCursor = "hello? "
        )
        assertEquals("! ", tap4!!.insertText)

        val tap5 = com.example.squareswype.ime.KeyboardController.nextMultiTapSpaceTransition(
            language = KeyboardLanguage.ENGLISH,
            currentTapCount = 4,
            textBeforeCursor = "hello! "
        )
        assertEquals(", ", tap5!!.insertText)

        val tap6 = com.example.squareswype.ime.KeyboardController.nextMultiTapSpaceTransition(
            language = KeyboardLanguage.ENGLISH,
            currentTapCount = 5,
            textBeforeCursor = "hello, "
        )
        assertEquals(". ", tap6!!.insertText)

        // Arabic uses native ؟ and ،
        val arTap3 = com.example.squareswype.ime.KeyboardController.nextMultiTapSpaceTransition(
            language = KeyboardLanguage.ARABIC,
            currentTapCount = 2,
            textBeforeCursor = "مرحبا. "
        )
        assertEquals("؟ ", arTap3!!.insertText)

        val arTap5 = com.example.squareswype.ime.KeyboardController.nextMultiTapSpaceTransition(
            language = KeyboardLanguage.ARABIC,
            currentTapCount = 4,
            textBeforeCursor = "مرحبا! "
        )
        assertEquals("، ", arTap5!!.insertText)

        // Does not insert period on empty or whitespace-only text
        assertNull(
            com.example.squareswype.ime.KeyboardController.nextMultiTapSpaceTransition(
                language = KeyboardLanguage.ENGLISH,
                currentTapCount = 1,
                textBeforeCursor = "  "
            )
        )
    }

    @Test
    fun everyLanguageHas9ValidCoreAnchorLettersInLayout() {
        KeyboardLanguage.entries.forEach { lang ->
            val spec = ClearFlowLayouts.forLanguage(lang)
            assertEquals("Expected 9 core letters for $lang", 9, spec.coreLetters.size)
            val layoutChars = spec.rows.flatten()
                .filter { it.type == KeyType.CHARACTER && it.label.length == 1 }
                .map { it.label[0].lowercaseChar() }
                .toSet()
            assertTrue(
                "All core letters for $lang must exist on its ClearFlow grid",
                layoutChars.containsAll(spec.coreLetters)
            )
            // Every character key on the grid has a normalized usage frequency in (0, 1], with #1 = 1.0f
            layoutChars.forEach { ch ->
                val freq = spec.letterFrequencies[ch]
                assertNotNull("Missing frequency weight for '$ch' in $lang", freq)
                assertTrue("Frequency out of range for '$ch' in $lang", freq!! in 0.005f..1.0f)
            }
            assertEquals(1.0f, spec.letterFrequencies.values.maxOrNull() ?: 0f, 0.001f)
        }
        // ClearFlow US core letters match exact 3x3 center block O H E / R T A / S I N
        assertEquals(
            setOf('o', 'h', 'e', 'r', 't', 'a', 's', 'i', 'n'),
            ClearFlowLayouts.forLanguage(KeyboardLanguage.ENGLISH).coreLetters
        )
        // Highlight style round-trip serialization
        com.example.squareswype.data.CoreKeyHighlightStyle.entries.forEach { style ->
            assertEquals(style, com.example.squareswype.data.CoreKeyHighlightStyle.fromId(style.id))
        }
    }

    private fun buildSimulatedSwipe(
        language: KeyboardLanguage,
        keySequence: String,
        jitter: Float
    ): List<TracePoint> {
        val centers = ClearFlowLayouts.normalizedKeyCenters(language)
        val raw = keySequence.mapNotNull { ch ->
            centers[ch]?.let { (x, y) -> TracePoint(x, y) }
        }
        val pts = mutableListOf<TracePoint>()
        for (i in 0 until raw.lastIndex) {
            val a = raw[i]
            val b = raw[i + 1]
            for (step in 0..4) {
                val t = step / 5f
                val j = if (step % 2 == 0) jitter else -jitter
                pts.add(TracePoint(a.x + t * (b.x - a.x) + j * 0.5f, a.y + t * (b.y - a.y) - j * 0.5f))
            }
        }
        pts.add(raw.last())
        return pts
    }
}
