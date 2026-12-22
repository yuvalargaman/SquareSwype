package com.example.squareswype.data

import android.text.InputType

enum class InputFieldContext(val label: String) {
    NORMAL("Text"),
    EMAIL("Email"),
    URL("Web / URL"),
    NUMBER("Number")
}

/**
 * 100% offline input-field & inline text context detector.
 * - Detects Email, Web/URL, and Numeric fields from Android EditorInfo.inputType.
 * - Detects when the user is actively typing an email address or web URL even inside
 *   plain text fields (e.g., chat apps or notes), purely from the local token before the cursor.
 */
object InputContextDetector {

    private val COMMON_EMAIL_DOMAINS = listOf(
        "gmail.com",
        "outlook.com",
        "yahoo.com",
        "icloud.com",
        "proton.me"
    )

    private val COMMON_TLDS = setOf(
        "com", "org", "net", "io", "dev", "app", "co", "il", "gov", "edu",
        "de", "fr", "es", "ru", "uk", "me", "ai", "info", "xyz", "tv", "gg", "cc"
    )

    private val URL_PREFIXES = listOf("http://", "https://", "www.", "ftp://")

    private val DOMAIN_REGEX = Regex(
        pattern = "^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)*\\.([a-z]{2,12})(?:/.*|\\?.*|#.*)?$"
    )

    /**
     * Classifies an Android input field from EditorInfo.inputType (and optional imeOptions).
     */
    fun detectFromEditorInfo(inputType: Int): InputFieldContext {
        if (inputType == InputType.TYPE_NULL) return InputFieldContext.NORMAL
        return when (inputType and InputType.TYPE_MASK_CLASS) {
            InputType.TYPE_CLASS_NUMBER,
            InputType.TYPE_CLASS_PHONE,
            InputType.TYPE_CLASS_DATETIME -> InputFieldContext.NUMBER

            InputType.TYPE_CLASS_TEXT -> {
                when (inputType and InputType.TYPE_MASK_VARIATION) {
                    InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                    InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS -> InputFieldContext.EMAIL

                    InputType.TYPE_TEXT_VARIATION_URI -> InputFieldContext.URL

                    else -> InputFieldContext.NORMAL
                }
            }

            else -> InputFieldContext.NORMAL
        }
    }

    /**
     * Extracts the active whitespace-delimited token immediately before the cursor,
     * stripping leading opening brackets/quotes. Returns "" if cursor is after whitespace.
     */
    fun extractCurrentToken(textBeforeCursor: String): String {
        if (textBeforeCursor.isEmpty() || textBeforeCursor.last().isWhitespace()) return ""
        val raw = textBeforeCursor.substringAfterLast(' ')
            .substringAfterLast('\n')
            .substringAfterLast('\t')
        return raw.trimStart('(', '[', '{', '<', '"', '\'')
    }

    /**
     * Dynamically detects whether the user is currently typing an email address or web URL
     * inside any text field. Resets to NORMAL as soon as whitespace is entered.
     */
    fun detectInlineContext(textBeforeCursor: String): InputFieldContext {
        val token = extractCurrentToken(textBeforeCursor)
        if (token.isEmpty()) return InputFieldContext.NORMAL
        val lower = token.lowercase()

        // 1. Email address: any non-empty local part followed by '@' (e.g., "yuval@", "a@b.co")
        val atIdx = lower.indexOf('@')
        if (atIdx >= 1 && !lower.startsWith("http://") && !lower.startsWith("https://")) {
            return InputFieldContext.EMAIL
        }

        // 2. Web address / URL: explicit scheme, "www.", "://", or recognized domain.tld(/path)
        if (URL_PREFIXES.any { lower.startsWith(it) } || lower.contains("://")) {
            return InputFieldContext.URL
        }
        val match = DOMAIN_REGEX.matchEntire(lower)
        if (match != null) {
            val tld = match.groupValues[1]
            if (tld in COMMON_TLDS) {
                return InputFieldContext.URL
            }
        }
        // Partial domain followed by slash, e.g., "github.com/yuval" or "example.co.il/page"
        val slashIdx = lower.indexOf('/')
        if (slashIdx > 3) {
            val host = lower.substring(0, slashIdx)
            val hostMatch = DOMAIN_REGEX.matchEntire(host)
            if (hostMatch != null && hostMatch.groupValues[1] in COMMON_TLDS) {
                return InputFieldContext.URL
            }
        }

        return InputFieldContext.NORMAL
    }

    /**
     * Returns contextual quick-insert chips for the keyboard toolbar based on active Email/URL context.
     */
    fun quickSuggestionsFor(
        activeContext: InputFieldContext,
        textBeforeCursor: String
    ): List<String> {
        val token = extractCurrentToken(textBeforeCursor)
        val lower = token.lowercase()
        return when (activeContext) {
            InputFieldContext.EMAIL -> {
                val atIdx = lower.indexOf('@')
                if (atIdx >= 0) {
                    val afterAt = lower.substring(atIdx + 1)
                    when {
                        afterAt.isEmpty() -> listOf("gmail.com", "outlook.com", ".com", ".co.il")
                        '.' in afterAt -> {
                            val afterDot = afterAt.substringAfterLast('.')
                            val tlds = listOf(".com", ".co.il", ".org", ".net")
                                .filter { afterDot.isEmpty() || it.removePrefix(".").startsWith(afterDot) }
                            tlds.ifEmpty { listOf(".com", ".co.il", ".org") }
                        }
                        else -> {
                            val matchingDomains = COMMON_EMAIL_DOMAINS.filter { it.startsWith(afterAt) }
                            (matchingDomains + listOf(".com", ".co.il", ".org")).distinct().take(4)
                        }
                    }
                } else {
                    listOf("@", "@gmail.com", ".com", ".co.il")
                }
            }

            InputFieldContext.URL -> {
                when {
                    lower.isEmpty() -> listOf("https://", "www.", ".com", ".co.il")
                    lower.contains('.') -> listOf("/", ".com", ".co.il", ".org")
                    else -> listOf(".com", "/", ".org", ".co.il")
                }
            }

            else -> emptyList()
        }
    }

    /**
     * Computes how many characters before the cursor to replace when inserting a smart Email/URL chip
     * so tapping "gmail.com" after "yuval@gm" yields "yuval@gmail.com" (and ".com" after "site."
     * yields "site.com" without double dots).
     */
    fun computeReplacementForChip(textBeforeCursor: String, chip: String): Pair<Int, String> {
        val token = extractCurrentToken(textBeforeCursor)
        val lower = token.lowercase()

        // Smart domain completion after '@' (e.g., "yuval@gm" + "gmail.com" -> replace "gm")
        val atIdx = lower.indexOf('@')
        if (atIdx >= 0 && !chip.startsWith(".") && !chip.startsWith("@") && !chip.startsWith("/")) {
            val afterAt = lower.substring(atIdx + 1)
            if (afterAt.isNotEmpty() && chip.lowercase().startsWith(afterAt)) {
                return Pair(afterAt.length, chip)
            }
        }

        // Smart TLD completion after '.' (e.g., "site." + ".com" -> replace "."; "site.co" + ".com" -> replace ".co")
        if (chip.startsWith(".") && token.contains('.')) {
            val dotSuffix = lower.substring(lower.lastIndexOf('.'))
            if (chip.lowercase().startsWith(dotSuffix)) {
                return Pair(dotSuffix.length, chip)
            }
        }

        // Avoid duplicate '@' or '/'
        if (chip.startsWith("@") && token.endsWith("@")) {
            return Pair(1, chip)
        }
        if (chip == "/" && token.endsWith("/")) {
            return Pair(0, "")
        }

        return Pair(0, chip)
    }
}
