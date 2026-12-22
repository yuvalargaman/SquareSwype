package com.example.squareswype.engine

import android.content.Context
import com.example.squareswype.data.KeyboardLanguage
import com.example.squareswype.data.ScriptNormalizer
import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import kotlin.math.ln

data class DictionaryEntry(
    val displayWord: String,
    val swipeKeys: String,
    val frequency: Int,
    val logFreq: Float
)

/**
 * 100% offline frequency dictionary with local-only private personal word learning
 * and cross-component (Companion App <-> System IME) disk sync.
 */
class OfflineDictionary(
    private val personalDictFile: File? = null
) {
    private val entriesByLang = mutableMapOf<KeyboardLanguage, List<DictionaryEntry>>()
    private val lookupKeysByLang = mutableMapOf<KeyboardLanguage, Set<String>>()
    private val personalWords = mutableMapOf<KeyboardLanguage, MutableMap<String, Int>>()
    private var lastLoadedFileModified = -1L

    @Synchronized
    fun loadFromAssets(context: Context, language: KeyboardLanguage) {
        if (entriesByLang[language]?.isNotEmpty() == true) {
            reloadPersonalWordsIfChanged()
            return
        }
        val list = mutableListOf<DictionaryEntry>()
        try {
            context.assets.open(language.dictAssetPath).use { stream ->
                list.addAll(parseStream(stream, language))
            }
        } catch (_: Exception) {
            // Resilient if asset unavailable in stripped test environment
        }
        entriesByLang[language] = list
        lookupKeysByLang[language] = list.mapTo(HashSet(list.size * 2)) { it.displayWord.lowercase() }
        reloadPersonalWordsIfChanged()
    }

    @Synchronized
    fun loadFromStream(language: KeyboardLanguage, stream: InputStream) {
        val list = parseStream(stream, language)
        entriesByLang[language] = list
        lookupKeysByLang[language] = list.mapTo(HashSet(list.size * 2)) { it.displayWord.lowercase() }
    }

    @Synchronized
    fun loadEntries(language: KeyboardLanguage, entries: List<Pair<String, Int>>) {
        val list = entries.mapNotNull { (word, freq) -> buildEntry(word, freq, language) }
        entriesByLang[language] = list
        lookupKeysByLang[language] = list.mapTo(HashSet(list.size * 2)) { it.displayWord.lowercase() }
    }

    @Synchronized
    fun bundledWordCount(language: KeyboardLanguage): Int = entriesByLang[language]?.size ?: 0

    @Synchronized
    fun getEntries(language: KeyboardLanguage): List<DictionaryEntry> {
        val base = entriesByLang[language].orEmpty()
        val personal = personalWords[language].orEmpty()
        if (personal.isEmpty()) return base
        val merged = LinkedHashMap<String, DictionaryEntry>(base.size + personal.size)
        for (entry in base) {
            merged[entry.displayWord] = entry
        }
        for ((word, count) in personal) {
            val boostedFreq = (merged[word]?.frequency ?: 2800) + count * 900
            buildEntry(word, boostedFreq, language)?.let { merged[word] = it }
        }
        return merged.values.toList()
    }

    @Synchronized
    fun containsWord(language: KeyboardLanguage, word: String): Boolean {
        val clean = word.trim()
        if (clean.length < 2) return true
        val lower = clean.lowercase()
        if (lookupKeysByLang[language]?.contains(lower) == true) return true
        val personal = personalWords[language] ?: return false
        return personal.keys.any { it.equals(clean, ignoreCase = true) }
    }

    /**
     * Explicitly adds a custom word with high swipe priority so it is immediately swipeable.
     */
    @Synchronized
    fun addCustomWord(language: KeyboardLanguage, word: String): Boolean {
        val clean = sanitizeWord(word) ?: return false
        reloadPersonalWordsIfChanged()
        val langMap = personalWords.getOrPut(language) { mutableMapOf() }
        val current = langMap[clean] ?: 0
        langMap[clean] = (current + 4).coerceAtLeast(4)
        persistPersonalWords()
        return true
    }

    /**
     * Adds one or more words separated by newlines, commas, or Arabic commas.
     */
    @Synchronized
    fun addCustomWordsBatch(language: KeyboardLanguage, rawInput: String): Int {
        val tokens = rawInput.split('\n', '\r', ',', '،', ';')
        var added = 0
        reloadPersonalWordsIfChanged()
        val langMap = personalWords.getOrPut(language) { mutableMapOf() }
        for (token in tokens) {
            val clean = sanitizeWord(token) ?: continue
            val current = langMap[clean] ?: 0
            langMap[clean] = (current + 4).coerceAtLeast(4)
            added++
        }
        if (added > 0) {
            persistPersonalWords()
        }
        return added
    }

    @Synchronized
    fun learnLocalWord(language: KeyboardLanguage, word: String) {
        val clean = sanitizeWord(word) ?: return
        val langMap = personalWords.getOrPut(language) { mutableMapOf() }
        langMap[clean] = (langMap[clean] ?: 0) + 1
        persistPersonalWords()
    }

    @Synchronized
    fun removePersonalWord(language: KeyboardLanguage, word: String): Boolean {
        reloadPersonalWordsIfChanged()
        val removed = personalWords[language]?.remove(word) != null
        if (removed) {
            persistPersonalWords()
        }
        return removed
    }

    @Synchronized
    fun getPersonalWords(language: KeyboardLanguage): List<String> {
        reloadPersonalWordsIfChanged()
        return personalWords[language]
            ?.entries
            ?.sortedByDescending { it.value }
            ?.map { it.key }
            .orEmpty()
    }

    @Synchronized
    fun personalWordCount(): Int {
        reloadPersonalWordsIfChanged()
        return personalWords.values.sumOf { it.size }
    }

    @Synchronized
    fun clearPersonalWords() {
        personalWords.clear()
        personalDictFile?.delete()
        lastLoadedFileModified = -1L
    }

    /**
     * Reloads personal_dict.tsv if modified externally (e.g. Companion App -> live System IME).
     * Returns true if changes were loaded.
     */
    @Synchronized
    fun reloadPersonalWordsIfChanged(): Boolean {
        val file = personalDictFile ?: return false
        if (!file.exists()) {
            val hadAny = personalWords.values.any { it.isNotEmpty() }
            if (hadAny) personalWords.clear()
            lastLoadedFileModified = -1L
            return hadAny
        }
        val modified = file.lastModified()
        if (modified == lastLoadedFileModified) return false
        lastLoadedFileModified = modified
        personalWords.clear()
        try {
            file.readLines(Charsets.UTF_8).forEach { line ->
                val parts = line.split('\t')
                if (parts.size >= 3) {
                    val lang = KeyboardLanguage.fromCode(parts[0])
                    val word = parts[1].trim()
                    val count = parts[2].toIntOrNull() ?: 1
                    if (word.length >= 2) {
                        personalWords.getOrPut(lang) { mutableMapOf() }[word] = count
                    }
                }
            }
        } catch (_: Exception) {
            // Ignore malformed file
        }
        return true
    }

    @Synchronized
    fun suggestPrefix(language: KeyboardLanguage, typedPrefix: String, limit: Int = 3): List<String> {
        if (typedPrefix.isEmpty()) return emptyList()
        val normPrefix = ScriptNormalizer.toSwipeKeySequence(typedPrefix, language)
        if (normPrefix.isEmpty()) return emptyList()
        val entries = getEntries(language)
        val direct = entries
            .asSequence()
            .filter { it.swipeKeys.startsWith(normPrefix) }
            .sortedByDescending {
                val exactBoost = if (it.swipeKeys == normPrefix) 1_000_000 else 0
                it.frequency + exactBoost
            }
            .map { it.displayWord }
            .distinct()
            .take(limit)
            .toMutableList()

        // Hebrew אותיות קישור (משה וכלב) tap-completion fallback
        if (language == KeyboardLanguage.HEBREW && direct.size < limit && normPrefix.length >= 2) {
            val clitics = Shark2Decoder.HEBREW_COMPOUND_CLITICS + Shark2Decoder.HEBREW_SINGLE_CLITICS
            for (clitic in clitics) {
                if (normPrefix.startsWith(clitic) && normPrefix.length > clitic.length) {
                    val rootPrefix = normPrefix.substring(clitic.length)
                    if (rootPrefix.length < 2) continue
                    val rootMatches = entries
                        .asSequence()
                        .filter { it.swipeKeys.startsWith(rootPrefix) }
                        .sortedByDescending {
                            val exactBoost = if (it.swipeKeys == rootPrefix) 500_000 else 0
                            it.frequency + exactBoost
                        }
                        .map { clitic + it.displayWord }
                        .filter { it !in direct }
                        .take(limit - direct.size)
                        .toList()
                    direct.addAll(rootMatches)
                    if (direct.size >= limit) break
                }
            }
        }
        return direct
    }

    private fun sanitizeWord(raw: String): String? {
        val clean = raw.trim()
        if (clean.length < 2 || clean.length > 32) return null
        if (clean.any { it.isDigit() || it.isWhitespace() }) return null
        return clean
    }

    private fun parseStream(stream: InputStream, language: KeyboardLanguage): List<DictionaryEntry> {
        val result = mutableListOf<DictionaryEntry>()
        BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).useLines { lines ->
            lines.forEach { line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEach
                val parts = trimmed.split('\t')
                val word = parts[0].trim()
                val freq = parts.getOrNull(1)?.toIntOrNull() ?: 100
                buildEntry(word, freq, language)?.let { result.add(it) }
            }
        }
        return result
    }

    private fun buildEntry(word: String, freq: Int, language: KeyboardLanguage): DictionaryEntry? {
        val swipeKeys = ScriptNormalizer.toSwipeKeySequence(word, language)
        if (swipeKeys.length < 2) return null
        val safeFreq = freq.coerceAtLeast(1)
        return DictionaryEntry(
            displayWord = word,
            swipeKeys = swipeKeys,
            frequency = safeFreq,
            logFreq = ln(safeFreq.toDouble() + 1.0).toFloat()
        )
    }

    private fun persistPersonalWords() {
        val file = personalDictFile ?: return
        try {
            file.parentFile?.mkdirs()
            val lines = buildList {
                personalWords.forEach { (lang, words) ->
                    words.forEach { (w, c) -> add("${lang.code}\t$w\t$c") }
                }
            }
            file.writeText(lines.joinToString("\n"), Charsets.UTF_8)
            lastLoadedFileModified = file.lastModified()
        } catch (_: Exception) {
            // Ignore IO errors silently
        }
    }
}
