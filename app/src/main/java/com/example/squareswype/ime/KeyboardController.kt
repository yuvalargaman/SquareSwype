package com.example.squareswype.ime

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import com.example.squareswype.MainActivity
import com.example.squareswype.clipboard.ClipboardClip
import com.example.squareswype.clipboard.LocalClipboardManager
import com.example.squareswype.data.CoreKeyHighlightStyle
import com.example.squareswype.data.InputContextDetector
import com.example.squareswype.data.InputFieldContext
import com.example.squareswype.data.KeySpec
import com.example.squareswype.data.KeyType
import com.example.squareswype.data.KeyboardLanguage
import com.example.squareswype.data.KeyboardLayer
import com.example.squareswype.data.KeyboardPreferences
import com.example.squareswype.data.KeyboardSettings
import com.example.squareswype.data.OneHandedMode
import com.example.squareswype.data.ScriptNormalizer
import com.example.squareswype.ui.theme.KeyboardThemeId
import com.example.squareswype.engine.OfflineDictionary
import com.example.squareswype.engine.Shark2Decoder
import com.example.squareswype.engine.TracePoint
import com.example.squareswype.voice.OfflineVoiceEngine
import com.example.squareswype.voice.VoiceUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

enum class ShiftState {
    OFF,
    ONCE,
    CAPS_LOCK
}

enum class KeyboardPanelMode {
    KEYBOARD,
    CLIPBOARD,
    VOICE,
    CURSOR
}

enum class CursorDirection {
    LEFT,
    RIGHT,
    UP,
    DOWN,
    LINE_START,
    LINE_END,
    WORD_LEFT,
    WORD_RIGHT
}

data class KeyboardUiState(
    val language: KeyboardLanguage = KeyboardLanguage.ENGLISH,
    val layer: KeyboardLayer = KeyboardLayer.ALPHA,
    val shiftState: ShiftState = ShiftState.OFF,
    val panelMode: KeyboardPanelMode = KeyboardPanelMode.KEYBOARD,
    val candidates: List<String> = emptyList(),
    val addableWord: String? = null,
    val undoDeletedText: String? = null,
    val statusNotice: String? = null,
    val fieldContext: InputFieldContext = InputFieldContext.NORMAL,
    val inlineContext: InputFieldContext = InputFieldContext.NORMAL,
    val contextSuggestions: List<String> = emptyList(),
    val cursorSelectMode: Boolean = false,
    val isSpacebarScrubbing: Boolean = false,
    val settings: KeyboardSettings = KeyboardSettings()
) {
    val activeInputContext: InputFieldContext
        get() = if (fieldContext != InputFieldContext.NORMAL) fieldContext else inlineContext
}

interface TextInputTarget {
    fun commitText(text: String)
    fun setComposingText(text: String)
    fun finishComposingText()
    fun deleteSurrounding(beforeLength: Int)
    fun performContextMenuAction(actionId: Int): Boolean
    fun sendEnterOrAction()
    fun textBeforeCursor(length: Int): String
    fun moveCursor(direction: CursorDirection, extendSelection: Boolean = false)
    fun clearSelection()
}

class InputConnectionTextTarget(
    private val connectionProvider: () -> InputConnection?,
    private val editorInfoProvider: () -> EditorInfo?
) : TextInputTarget {
    override fun commitText(text: String) {
        connectionProvider()?.commitText(text, 1)
    }

    override fun setComposingText(text: String) {
        connectionProvider()?.setComposingText(text, 1)
    }

    override fun finishComposingText() {
        connectionProvider()?.finishComposingText()
    }

    override fun deleteSurrounding(beforeLength: Int) {
        if (beforeLength > 0) {
            connectionProvider()?.deleteSurroundingText(beforeLength, 0)
        }
    }

    override fun performContextMenuAction(actionId: Int): Boolean {
        return connectionProvider()?.performContextMenuAction(actionId) ?: false
    }

    override fun sendEnterOrAction() {
        val ic = connectionProvider() ?: return
        val info = editorInfoProvider()
        val actionId = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val isMultiLine = info != null && (info.inputType and android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        if (!isMultiLine && actionId != EditorInfo.IME_ACTION_NONE && actionId != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(actionId)
        } else {
            ic.commitText("\n", 1)
        }
    }

    override fun textBeforeCursor(length: Int): String {
        return connectionProvider()?.getTextBeforeCursor(length, 0)?.toString().orEmpty()
    }

    override fun moveCursor(direction: CursorDirection, extendSelection: Boolean) {
        val ic = connectionProvider() ?: return
        val now = SystemClock.uptimeMillis()
        val keyCode = when (direction) {
            CursorDirection.LEFT, CursorDirection.WORD_LEFT -> KeyEvent.KEYCODE_DPAD_LEFT
            CursorDirection.RIGHT, CursorDirection.WORD_RIGHT -> KeyEvent.KEYCODE_DPAD_RIGHT
            CursorDirection.UP -> KeyEvent.KEYCODE_DPAD_UP
            CursorDirection.DOWN -> KeyEvent.KEYCODE_DPAD_DOWN
            CursorDirection.LINE_START -> KeyEvent.KEYCODE_MOVE_HOME
            CursorDirection.LINE_END -> KeyEvent.KEYCODE_MOVE_END
        }
        var metaState = 0
        if (direction == CursorDirection.WORD_LEFT || direction == CursorDirection.WORD_RIGHT) {
            metaState = metaState or KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        }
        if (extendSelection) {
            metaState = metaState or KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
            ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SHIFT_LEFT, 0, metaState))
        }
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, metaState))
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, metaState))
        if (extendSelection) {
            ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_SHIFT_LEFT, 0, 0))
        }
    }

    override fun clearSelection() {
        val ic = connectionProvider() ?: return
        val extracted = ic.getExtractedText(ExtractedTextRequest(), 0)
        if (extracted != null && extracted.selectionStart != extracted.selectionEnd) {
            val end = maxOf(extracted.selectionStart, extracted.selectionEnd).coerceAtLeast(0)
            ic.setSelection(end, end)
        } else {
            moveCursor(CursorDirection.RIGHT, extendSelection = false)
        }
    }
}

/**
 * Coordinates ClearFlow layouts, SHARK2 offline swipe decoding, auto-Sofit/auto-Hamza,
 * local clipboard history & edit actions, and strictly on-device voice dictation.
 */
class KeyboardController(
    private val context: Context,
    private val target: TextInputTarget,
    private val onHapticTick: () -> Unit = {}
) {
    val preferences = KeyboardPreferences(context)
    val dictionary = OfflineDictionary(File(context.filesDir, "personal_dict.tsv"))
    val decoder = Shark2Decoder(dictionary)
    val clipboard = LocalClipboardManager(context)
    val voiceEngine = OfflineVoiceEngine(context)

    private val _uiState = MutableStateFlow(
        KeyboardUiState(
            language = preferences.settings.value.activeLanguage,
            settings = preferences.settings.value
        )
    )
    val uiState: StateFlow<KeyboardUiState> = _uiState.asStateFlow()

    val clipboardClips: StateFlow<List<ClipboardClip>> = clipboard.clips
    val sensitiveClipSkipped: StateFlow<Boolean> = clipboard.sensitiveSkipped
    val voiceState: StateFlow<VoiceUiState> = voiceEngine.state

    private var composingWord = StringBuilder()
    private var lastCommittedSwipeWord: String? = null
    private var trailingAutoSpacePending = false
    private var lastShiftTapTime = 0L
    private var lastSpaceTapTime = 0L
    private var spaceTapCount = 0
    private var autoSwitchedToNumpad = false
    private val activeBackspaceDeletedSegments = ArrayDeque<String>()

    init {
        ensureDictionaryLoaded(_uiState.value.language)
        clipboard.setHistoryEnabled(_uiState.value.settings.clipboardHistoryEnabled)
    }

    fun onImeShown(editorInfo: EditorInfo? = null) {
        preferences.reload()
        val settings = preferences.settings.value
        clipboard.setHistoryEnabled(settings.clipboardHistoryEnabled)
        clipboard.startListening()
        if (dictionary.reloadPersonalWordsIfChanged()) {
            decoder.invalidate()
        }
        ensureDictionaryLoaded(settings.activeLanguage)
        val detectedField = if (settings.detectInputFieldType && editorInfo != null) {
            InputContextDetector.detectFromEditorInfo(editorInfo.inputType)
        } else {
            InputFieldContext.NORMAL
        }
        _uiState.value = _uiState.value.copy(
            language = settings.activeLanguage,
            settings = settings,
            statusNotice = null
        )
        applyFieldContext(detectedField, showNotice = detectedField != InputFieldContext.NORMAL)
    }

    fun setSimulatedFieldContext(fieldContext: InputFieldContext) {
        val effective = if (_uiState.value.settings.detectInputFieldType) {
            fieldContext
        } else {
            InputFieldContext.NORMAL
        }
        applyFieldContext(effective, showNotice = effective != InputFieldContext.NORMAL)
    }

    fun onSelectionUpdated() {
        if (composingWord.isEmpty() && !_uiState.value.isSpacebarScrubbing) {
            refreshInlineContext()
            updateAutoCapitalization()
        }
    }

    private fun applyFieldContext(fieldContext: InputFieldContext, showNotice: Boolean) {
        val current = _uiState.value
        val nextLayer = when {
            fieldContext == InputFieldContext.NUMBER -> {
                autoSwitchedToNumpad = true
                KeyboardLayer.SYMBOLS_PRIMARY
            }
            autoSwitchedToNumpad -> {
                autoSwitchedToNumpad = false
                KeyboardLayer.ALPHA
            }
            else -> current.layer
        }
        val notice = when {
            !showNotice -> current.statusNotice
            fieldContext == InputFieldContext.EMAIL -> "Email field detected"
            fieldContext == InputFieldContext.URL -> "Web / URL field detected"
            fieldContext == InputFieldContext.NUMBER -> "Number field detected"
            else -> null
        }
        _uiState.value = current.copy(
            fieldContext = fieldContext,
            layer = nextLayer,
            statusNotice = notice
        )
        refreshInlineContext()
        updateAutoCapitalization()
    }

    private fun refreshInlineContext() {
        val state = _uiState.value
        val before = target.textBeforeCursor(80)
        val inline = if (state.settings.detectInlineUrlEmail) {
            InputContextDetector.detectInlineContext(before)
        } else {
            InputFieldContext.NORMAL
        }
        val active = if (state.fieldContext != InputFieldContext.NORMAL) state.fieldContext else inline
        val suggestions = InputContextDetector.quickSuggestionsFor(active, before)
        if (inline != state.inlineContext || suggestions != state.contextSuggestions) {
            _uiState.value = state.copy(
                inlineContext = inline,
                contextSuggestions = suggestions
            )
        }
    }

    fun onImeHidden() {
        commitComposingBuffer(applySofit = false)
        voiceEngine.cancel()
        if (_uiState.value.panelMode == KeyboardPanelMode.VOICE) {
            _uiState.value = _uiState.value.copy(panelMode = KeyboardPanelMode.KEYBOARD)
        }
        clipboard.stopListening()
    }

    fun onDestroy() {
        clipboard.stopListening()
        voiceEngine.release()
    }

    fun setLanguage(language: KeyboardLanguage) {
        commitComposingBuffer(applySofit = true)
        ensureDictionaryLoaded(language)
        preferences.setActiveLanguage(language)
        lastCommittedSwipeWord = null
        _uiState.value = _uiState.value.copy(
            language = language,
            layer = KeyboardLayer.ALPHA,
            shiftState = ShiftState.OFF,
            candidates = emptyList(),
            addableWord = null,
            statusNotice = language.displayName
        )
        if (_uiState.value.panelMode == KeyboardPanelMode.VOICE && voiceState.value is VoiceUiState.Listening) {
            startVoiceListening(language)
        }
    }

    fun cycleLanguage() {
        triggerHaptic()
        val state = _uiState.value
        setLanguage(state.language.next(state.settings.enabledLanguages))
    }

    fun toggleOneHandedMode() {
        triggerHaptic()
        val current = _uiState.value.settings.oneHandedMode
        val next = if (current == OneHandedMode.OFF) preferences.lastOneHandedSide() else OneHandedMode.OFF
        preferences.setOneHandedMode(next)
        _uiState.value = _uiState.value.copy(
            settings = preferences.settings.value,
            statusNotice = next.label
        )
    }

    fun setOneHandedMode(mode: OneHandedMode) {
        triggerHaptic()
        preferences.setOneHandedMode(mode)
        _uiState.value = _uiState.value.copy(
            settings = preferences.settings.value,
            statusNotice = mode.label
        )
    }

    fun flipOneHandedSide() {
        triggerHaptic()
        val next = when (_uiState.value.settings.oneHandedMode) {
            OneHandedMode.LEFT -> OneHandedMode.RIGHT
            OneHandedMode.RIGHT -> OneHandedMode.LEFT
            OneHandedMode.OFF -> preferences.lastOneHandedSide()
        }
        preferences.setOneHandedMode(next)
        _uiState.value = _uiState.value.copy(
            settings = preferences.settings.value,
            statusNotice = next.label
        )
    }

    fun adjustOneHandedWidth(delta: Float) {
        triggerHaptic()
        val next = (_uiState.value.settings.oneHandedWidthFraction + delta).coerceIn(0.66f, 0.90f)
        preferences.setOneHandedWidthFraction(next)
        val pct = (next * 100).toInt()
        _uiState.value = _uiState.value.copy(
            settings = preferences.settings.value,
            statusNotice = "Width $pct%"
        )
    }

    fun setBottomLiftDp(liftDp: Int) {
        preferences.setBottomLiftDp(liftDp)
        _uiState.value = _uiState.value.copy(settings = preferences.settings.value)
    }

    fun setTheme(themeId: KeyboardThemeId) {
        triggerHaptic()
        preferences.setThemeId(themeId)
        _uiState.value = _uiState.value.copy(
            settings = preferences.settings.value,
            statusNotice = themeId.displayName
        )
    }

    fun setFollowSystemDarkLight(enabled: Boolean) {
        preferences.setFollowSystemDarkLight(enabled)
        _uiState.value = _uiState.value.copy(settings = preferences.settings.value)
    }

    fun setDarkTheme(themeId: KeyboardThemeId) {
        triggerHaptic()
        preferences.setDarkThemeId(themeId)
        _uiState.value = _uiState.value.copy(settings = preferences.settings.value)
    }

    fun setLightTheme(themeId: KeyboardThemeId) {
        triggerHaptic()
        preferences.setLightThemeId(themeId)
        _uiState.value = _uiState.value.copy(settings = preferences.settings.value)
    }

    fun setLongPressDurationMs(durationMs: Int) {
        preferences.setLongPressDurationMs(durationMs)
        _uiState.value = _uiState.value.copy(settings = preferences.settings.value)
    }

    fun setDetectInputFieldType(enabled: Boolean) {
        preferences.setDetectInputFieldType(enabled)
        _uiState.value = _uiState.value.copy(
            settings = preferences.settings.value,
            fieldContext = if (enabled) _uiState.value.fieldContext else InputFieldContext.NORMAL
        )
        refreshInlineContext()
    }

    fun setDetectInlineUrlEmail(enabled: Boolean) {
        preferences.setDetectInlineUrlEmail(enabled)
        _uiState.value = _uiState.value.copy(settings = preferences.settings.value)
        refreshInlineContext()
    }

    fun setSpacebarCursorControlEnabled(enabled: Boolean) {
        preferences.setSpacebarCursorControlEnabled(enabled)
        _uiState.value = _uiState.value.copy(settings = preferences.settings.value)
    }

    fun setMultiTapSpacePunctuation(enabled: Boolean) {
        preferences.setMultiTapSpacePunctuation(enabled)
        _uiState.value = _uiState.value.copy(settings = preferences.settings.value)
    }

    fun setCoreKeyHighlightStyle(style: CoreKeyHighlightStyle) {
        triggerHaptic()
        preferences.setCoreKeyHighlightStyle(style)
        _uiState.value = _uiState.value.copy(
            settings = preferences.settings.value,
            statusNotice = "Core keys: ${style.label}"
        )
    }

    fun setFrequencyHeatmapEnabled(enabled: Boolean) {
        preferences.setFrequencyHeatmapEnabled(enabled)
        _uiState.value = _uiState.value.copy(settings = preferences.settings.value)
    }

    fun onContextSuggestionTapped(chip: String) {
        triggerHaptic()
        commitComposingBuffer(applySofit = false)
        val before = target.textBeforeCursor(80)
        val (deleteCount, insertText) = InputContextDetector.computeReplacementForChip(before, chip)
        if (deleteCount > 0) {
            target.deleteSurrounding(deleteCount)
        }
        if (insertText.isNotEmpty()) {
            target.commitText(insertText)
        }
        lastCommittedSwipeWord = null
        trailingAutoSpacePending = false
        spaceTapCount = 0
        _uiState.value = _uiState.value.copy(
            candidates = emptyList(),
            addableWord = null,
            statusNotice = null
        )
        refreshInlineContext()
        updateAutoCapitalization()
    }

    // --- Cursor Navigation (Spacebar Scrubbing & Arrow Pad) ---

    fun beginSpacebarCursorScrub() {
        commitComposingBuffer(applySofit = false)
        lastCommittedSwipeWord = null
        trailingAutoSpacePending = false
        spaceTapCount = 0
        _uiState.value = _uiState.value.copy(
            isSpacebarScrubbing = true,
            candidates = emptyList(),
            addableWord = null,
            statusNotice = "◀ Slide to move cursor ▶"
        )
    }

    fun moveCursorBySteps(deltaSteps: Int) {
        if (deltaSteps == 0) return
        val direction = if (deltaSteps > 0) CursorDirection.RIGHT else CursorDirection.LEFT
        val count = kotlin.math.abs(deltaSteps)
        repeat(count) {
            target.moveCursor(direction, extendSelection = false)
        }
        triggerHaptic()
        refreshInlineContext()
    }

    fun finishSpacebarCursorScrub() {
        _uiState.value = _uiState.value.copy(
            isSpacebarScrubbing = false,
            statusNotice = null
        )
        refreshInlineContext()
        updateAutoCapitalization()
    }

    fun navigateCursor(direction: CursorDirection) {
        triggerHaptic()
        commitComposingBuffer(applySofit = false)
        lastCommittedSwipeWord = null
        trailingAutoSpacePending = false
        spaceTapCount = 0
        target.moveCursor(direction, extendSelection = _uiState.value.cursorSelectMode)
        refreshInlineContext()
        updateAutoCapitalization()
    }

    fun toggleCursorSelectMode() {
        triggerHaptic()
        val next = !_uiState.value.cursorSelectMode
        _uiState.value = _uiState.value.copy(
            cursorSelectMode = next,
            statusNotice = if (next) "Selection ON" else "Selection OFF"
        )
    }

    fun setPanelMode(mode: KeyboardPanelMode) {
        triggerHaptic()
        if (mode != KeyboardPanelMode.VOICE) {
            voiceEngine.cancel()
        }
        if (mode == KeyboardPanelMode.CLIPBOARD) {
            clipboard.capturePrimaryClip()
        }
        if (mode != KeyboardPanelMode.CURSOR && _uiState.value.cursorSelectMode) {
            _uiState.value = _uiState.value.copy(cursorSelectMode = false)
        }
        _uiState.value = _uiState.value.copy(panelMode = mode, statusNotice = null)
        if (mode == KeyboardPanelMode.VOICE) {
            startVoiceListening(_uiState.value.language)
        }
    }

    fun onKeyTap(key: KeySpec) {
        triggerHaptic()
        _uiState.value = _uiState.value.copy(statusNotice = null, undoDeletedText = null)

        when (key.type) {
            KeyType.CHARACTER -> handleCharacterInput(key.label)
            KeyType.PUNCTUATION -> handlePunctuationInput(key.label)
            KeyType.SHIFT -> handleShiftTap()
            KeyType.BACKSPACE -> handleBackspace()
            KeyType.SPACE -> handleSpace()
            KeyType.ENTER -> handleEnter()
            KeyType.SYMBOLS -> handleSymbolsKey(key.id)
            KeyType.LANGUAGE -> cycleLanguage()
        }
    }

    fun onLongPressVariant(text: String) {
        triggerHaptic()
        if (text.length == 1 && text[0].isLetter()) {
            handleCharacterInput(text)
        } else {
            commitComposingBuffer(applySofit = true)
            target.commitText(text)
            lastCommittedSwipeWord = null
            _uiState.value = _uiState.value.copy(candidates = emptyList(), addableWord = null)
            refreshInlineContext()
            updateAutoCapitalization()
        }
    }

    fun onSwipeFinished(
        normalizedTrace: List<TracePoint>,
        measuredKeyCenters: Map<Char, Pair<Float, Float>>?
    ) {
        val state = _uiState.value
        if (state.layer != KeyboardLayer.ALPHA) return

        commitComposingBuffer(applySofit = true)
        ensureDictionaryLoaded(state.language)

        val decoded = decoder.decode(
            language = state.language,
            normalizedTrace = normalizedTrace,
            customKeyCenters = measuredKeyCenters,
            maxCandidates = 3
        )
        if (decoded.isEmpty()) return

        triggerHaptic()
        val formattedCandidates = decoded.map { cand ->
            applyEnglishCaseIfNeeded(cand.word, state.language, state.shiftState)
        }
        val bestWord = formattedCandidates.first()

        // Insert smart leading & trailing spaces around swiped words
        // (suppressed in Email/URL mode so domains & handles stay contiguous)
        val isStructuredInput = state.activeInputContext == InputFieldContext.EMAIL ||
            state.activeInputContext == InputFieldContext.URL
        val shouldAutoSpace = state.settings.autoSpaceAfterSwipe && !isStructuredInput
        val prefixSpace = if (shouldAutoSpace) {
            val before = target.textBeforeCursor(1)
            if (before.isNotEmpty() && !before[0].isWhitespace() && before[0] !in "([{\"'@/.-_") " " else ""
        } else ""
        val suffixSpace = if (shouldAutoSpace) " " else ""

        target.commitText(prefixSpace + bestWord + suffixSpace)
        lastCommittedSwipeWord = bestWord
        trailingAutoSpacePending = shouldAutoSpace
        spaceTapCount = 0
        dictionary.learnLocalWord(state.language, bestWord.lowercase())

        val nextShift = if (state.shiftState == ShiftState.ONCE) ShiftState.OFF else state.shiftState
        _uiState.value = state.copy(
            candidates = formattedCandidates,
            addableWord = null,
            shiftState = nextShift,
            statusNotice = null
        )
        refreshInlineContext()
    }

    fun onAddWordToDictionary(word: String) {
        triggerHaptic()
        val state = _uiState.value
        val formatted = if (state.language == KeyboardLanguage.HEBREW && state.settings.autoSofitEnabled) {
            ScriptNormalizer.applyHebrewAutoSofit(word.trim())
        } else {
            word.trim()
        }
        if (dictionary.addCustomWord(state.language, formatted)) {
            decoder.invalidate(state.language)
            if (composingWord.isNotEmpty()) {
                target.setComposingText(formatted)
                target.finishComposingText()
                target.commitText(" ")
                composingWord.clear()
            }
            _uiState.value = state.copy(
                candidates = emptyList(),
                addableWord = null,
                statusNotice = "Saved \"$formatted\" to dictionary"
            )
        }
    }

    fun onCandidateTapped(word: String) {
        triggerHaptic()
        val state = _uiState.value
        val isStructuredInput = state.activeInputContext == InputFieldContext.EMAIL ||
            state.activeInputContext == InputFieldContext.URL
        val shouldAutoSpace = state.settings.autoSpaceAfterSwipe && !isStructuredInput
        spaceTapCount = 0

        if (composingWord.isNotEmpty()) {
            target.setComposingText(word)
            target.finishComposingText()
            if (shouldAutoSpace) {
                target.commitText(" ")
            }
            composingWord.clear()
            lastCommittedSwipeWord = word
            trailingAutoSpacePending = shouldAutoSpace
            dictionary.learnLocalWord(state.language, word)
            _uiState.value = state.copy(candidates = emptyList(), addableWord = null)
            refreshInlineContext()
            return
        }

        val previous = lastCommittedSwipeWord
        if (!previous.isNullOrEmpty()) {
            val before = target.textBeforeCursor(previous.length + 1)
            val hadTrailingSpace = before.endsWith(" ") && before.dropLast(1).endsWith(previous)
            val matchesWithoutSpace = before.endsWith(previous)
            if (hadTrailingSpace || matchesWithoutSpace) {
                val charsToDelete = previous.length + if (hadTrailingSpace) 1 else 0
                target.deleteSurrounding(charsToDelete)
            }
            val appendSpace = shouldAutoSpace || hadTrailingSpace
            val replacement = if (appendSpace) "$word " else word
            target.commitText(replacement)
            lastCommittedSwipeWord = word
            trailingAutoSpacePending = appendSpace
            dictionary.learnLocalWord(state.language, word)
        } else {
            val prefixSpace = if (shouldAutoSpace) {
                val before = target.textBeforeCursor(1)
                if (before.isNotEmpty() && !before[0].isWhitespace() && before[0] !in "([{\"'@/.-_") " " else ""
            } else ""
            val suffixSpace = if (shouldAutoSpace) " " else ""
            target.commitText(prefixSpace + word + suffixSpace)
            lastCommittedSwipeWord = word
            trailingAutoSpacePending = shouldAutoSpace
        }
        _uiState.value = state.copy(candidates = emptyList(), addableWord = null)
        refreshInlineContext()
    }

    // --- Clipboard Actions ---

    fun performClipboardCopy() {
        triggerHaptic()
        val ok = target.performContextMenuAction(android.R.id.copy)
        clipboard.capturePrimaryClip()
        _uiState.value = _uiState.value.copy(
            statusNotice = if (ok) "Copied selection" else "Select text first to copy"
        )
    }

    fun performClipboardCut() {
        triggerHaptic()
        val ok = target.performContextMenuAction(android.R.id.cut)
        clipboard.capturePrimaryClip()
        _uiState.value = _uiState.value.copy(
            statusNotice = if (ok) "Cut selection" else "Select text first to cut"
        )
    }

    fun performClipboardPasteDirect() {
        triggerHaptic()
        commitComposingBuffer(applySofit = true)
        val ok = target.performContextMenuAction(android.R.id.paste)
        if (!ok) {
            val clipText = clipboard.getPrimaryClipText()
            if (!clipText.isNullOrEmpty()) {
                target.commitText(clipText)
            }
        }
        _uiState.value = _uiState.value.copy(statusNotice = "Pasted")
    }

    fun performSelectAll() {
        triggerHaptic()
        commitComposingBuffer(applySofit = false)
        target.performContextMenuAction(android.R.id.selectAll)
        _uiState.value = _uiState.value.copy(statusNotice = "Selected all")
    }

    fun performSelectNone() {
        triggerHaptic()
        commitComposingBuffer(applySofit = false)
        target.clearSelection()
        _uiState.value = _uiState.value.copy(
            cursorSelectMode = false,
            statusNotice = "Selection cleared"
        )
    }

    fun pasteClip(clip: ClipboardClip) {
        triggerHaptic()
        commitComposingBuffer(applySofit = true)
        target.commitText(clip.text)
        lastCommittedSwipeWord = null
        _uiState.value = _uiState.value.copy(
            panelMode = KeyboardPanelMode.KEYBOARD,
            statusNotice = "Pasted clip"
        )
    }

    // --- Voice Actions ---

    fun startVoiceListening(language: KeyboardLanguage = _uiState.value.language) {
        commitComposingBuffer(applySofit = true)
        voiceEngine.startListening(
            language = language,
            onPartial = { /* Live partial preview shown in VoiceDictationPanel */ },
            onFinal = { finalText ->
                val before = target.textBeforeCursor(1)
                val lead = if (before.isNotEmpty() && !before[0].isWhitespace()) " " else ""
                target.commitText(lead + finalText)
                lastCommittedSwipeWord = finalText.substringAfterLast(' ')
            }
        )
    }

    fun stopVoiceListening() {
        voiceEngine.stopListening()
    }

    fun onBackspaceHoldTick() {
        triggerHaptic()
        if (_uiState.value.settings.holdBackspaceDeleteWords) {
            commitComposingBuffer(applySofit = false)
            val deleted = deleteOneWordReturningText()
            if (deleted.isNotEmpty()) {
                _uiState.value = _uiState.value.copy(
                    candidates = emptyList(),
                    addableWord = null,
                    undoDeletedText = deleted
                )
            }
        } else {
            handleBackspace()
        }
    }

    fun beginBackspaceSwipe() {
        commitComposingBuffer(applySofit = false)
        activeBackspaceDeletedSegments.clear()
        lastCommittedSwipeWord = null
        _uiState.value = _uiState.value.copy(
            candidates = emptyList(),
            addableWord = null,
            undoDeletedText = null
        )
    }

    /**
     * Scrubs word-by-word as the user slides left (increasing steps) or back right (decreasing steps)
     * from the Backspace key.
     */
    fun updateBackspaceSwipeSteps(desiredDeletedWords: Int) {
        val targetCount = desiredDeletedWords.coerceAtLeast(0)
        while (activeBackspaceDeletedSegments.size < targetCount) {
            val deleted = deleteOneWordReturningText()
            if (deleted.isEmpty()) break
            activeBackspaceDeletedSegments.addLast(deleted)
            triggerHaptic()
        }
        while (activeBackspaceDeletedSegments.size > targetCount) {
            val restored = activeBackspaceDeletedSegments.removeLast()
            target.commitText(restored)
            triggerHaptic()
        }
        val count = activeBackspaceDeletedSegments.size
        _uiState.value = _uiState.value.copy(
            statusNotice = if (count > 0) {
                if (count == 1) "Deleting 1 word…" else "Deleting $count words…"
            } else null
        )
    }

    fun finishBackspaceSwipe() {
        if (activeBackspaceDeletedSegments.isEmpty()) {
            _uiState.value = _uiState.value.copy(statusNotice = null)
            return
        }
        // Reconstruct original text in left-to-right reading order
        val combined = buildString {
            for (i in activeBackspaceDeletedSegments.size - 1 downTo 0) {
                append(activeBackspaceDeletedSegments[i])
            }
        }
        val count = activeBackspaceDeletedSegments.size
        activeBackspaceDeletedSegments.clear()
        _uiState.value = _uiState.value.copy(
            undoDeletedText = combined,
            statusNotice = if (count == 1) "Deleted 1 word" else "Deleted $count words"
        )
        updateAutoCapitalization()
    }

    fun undoLastSwipeDelete() {
        val toRestore = _uiState.value.undoDeletedText ?: return
        triggerHaptic()
        target.commitText(toRestore)
        _uiState.value = _uiState.value.copy(
            undoDeletedText = null,
            statusNotice = "Restored"
        )
    }

    fun deleteLastWord() {
        triggerHaptic()
        commitComposingBuffer(applySofit = false)
        val deleted = deleteOneWordReturningText()
        if (deleted.isNotEmpty()) {
            _uiState.value = _uiState.value.copy(
                candidates = emptyList(),
                addableWord = null,
                undoDeletedText = deleted
            )
        }
    }

    private fun deleteOneWordReturningText(): String {
        val before = target.textBeforeCursor(64)
        val segment = extractLastWordSegment(before)
        if (segment.isNotEmpty()) {
            target.deleteSurrounding(segment.length)
        }
        return segment
    }

    fun openAppSettingsForPermission() {
        openKeyboardSettings()
    }

    fun openKeyboardSettings() {
        triggerHaptic()
        try {
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_SETTINGS)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            // Ignore if blocked
        }
    }

    // --- Internal Key Mechanics ---

    private fun handleCharacterInput(raw: String) {
        spaceTapCount = 0
        trailingAutoSpacePending = false
        val state = _uiState.value
        if (state.layer != KeyboardLayer.ALPHA) {
            commitComposingBuffer(applySofit = true)
            target.commitText(raw)
            lastCommittedSwipeWord = null
            refreshInlineContext()
            return
        }

        val outChar = if (state.language.hasCase && state.shiftState != ShiftState.OFF) {
            raw.uppercase()
        } else {
            raw
        }

        lastCommittedSwipeWord = null
        composingWord.append(outChar)
        target.setComposingText(composingWord.toString())

        val nextShift = if (state.shiftState == ShiftState.ONCE) ShiftState.OFF else state.shiftState
        val rawTyped = composingWord.toString()
        val isStructuredInput = state.activeInputContext == InputFieldContext.EMAIL ||
            state.activeInputContext == InputFieldContext.URL
        val suggestions = if (isStructuredInput) emptyList() else dictionary.suggestPrefix(state.language, rawTyped, limit = 3)
        val addCandidate = if (isStructuredInput) null else computeAddableWord(rawTyped, state)
        _uiState.value = state.copy(
            shiftState = nextShift,
            candidates = suggestions,
            addableWord = addCandidate
        )
        refreshInlineContext()
    }

    private fun computeAddableWord(typed: String, state: KeyboardUiState): String? {
        if (typed.length < 2) return null
        val displayCandidate = if (state.language == KeyboardLanguage.HEBREW && state.settings.autoSofitEnabled) {
            ScriptNormalizer.applyHebrewAutoSofit(typed)
        } else {
            typed
        }
        return if (!dictionary.containsWord(state.language, displayCandidate)) displayCandidate else null
    }

    private fun handlePunctuationInput(punct: String) {
        spaceTapCount = 0
        val state = _uiState.value
        val isStructuredInput = state.activeInputContext == InputFieldContext.EMAIL ||
            state.activeInputContext == InputFieldContext.URL
        val isStructuredPunct = punct in listOf("@", "/", ".", "-", "_")
        commitComposingBuffer(applySofit = !isStructuredPunct)

        // Smart punctuation pull-back: if an auto-space was just inserted after a swipe or
        // prediction ("hello ") and the user taps closing punctuation ("."), pull it before
        // the space -> "hello. " instead of "hello ."
        val isPullBackPunct = punct in listOf(".", ",", "!", "?", "؟", "،", ";", ":")
        if (trailingAutoSpacePending && isPullBackPunct && !isStructuredInput && target.textBeforeCursor(1) == " ") {
            target.deleteSurrounding(1)
            target.commitText("$punct ")
            trailingAutoSpacePending = false
        } else {
            trailingAutoSpacePending = false
            target.commitText(punct)
        }
        lastCommittedSwipeWord = null
        _uiState.value = _uiState.value.copy(candidates = emptyList(), addableWord = null)
        refreshInlineContext()
        if (punct in listOf(".", "!", "?", "؟")) {
            updateAutoCapitalization()
        }
    }

    private fun handleShiftTap() {
        val now = System.currentTimeMillis()
        val current = _uiState.value.shiftState
        val next = when {
            current == ShiftState.CAPS_LOCK -> ShiftState.OFF
            current == ShiftState.ONCE && (now - lastShiftTapTime) < 380L -> ShiftState.CAPS_LOCK
            current == ShiftState.ONCE -> ShiftState.OFF
            else -> ShiftState.ONCE
        }
        lastShiftTapTime = now
        _uiState.value = _uiState.value.copy(shiftState = next)
    }

    private fun handleBackspace() {
        spaceTapCount = 0
        if (composingWord.isNotEmpty()) {
            trailingAutoSpacePending = false
            composingWord.deleteCharAt(composingWord.length - 1)
            if (composingWord.isEmpty()) {
                target.setComposingText("")
                target.finishComposingText()
                _uiState.value = _uiState.value.copy(candidates = emptyList(), addableWord = null)
            } else {
                val curState = _uiState.value
                val rawTyped = composingWord.toString()
                target.setComposingText(rawTyped)
                val suggestions = dictionary.suggestPrefix(curState.language, rawTyped, 3)
                _uiState.value = curState.copy(
                    candidates = suggestions,
                    addableWord = computeAddableWord(rawTyped, curState)
                )
            }
            refreshInlineContext()
            return
        }

        // One-tap undo of last swiped word (including any trailing auto-space)
        val swiped = lastCommittedSwipeWord
        if (!swiped.isNullOrEmpty()) {
            val beforeWithSpace = target.textBeforeCursor(swiped.length + 1)
            if (trailingAutoSpacePending && beforeWithSpace == "$swiped ") {
                target.deleteSurrounding(swiped.length + 1)
                lastCommittedSwipeWord = null
                trailingAutoSpacePending = false
                _uiState.value = _uiState.value.copy(candidates = emptyList())
                refreshInlineContext()
                updateAutoCapitalization()
                return
            }
            if (beforeWithSpace.endsWith(swiped)) {
                target.deleteSurrounding(swiped.length)
                lastCommittedSwipeWord = null
                trailingAutoSpacePending = false
                _uiState.value = _uiState.value.copy(candidates = emptyList())
                refreshInlineContext()
                updateAutoCapitalization()
                return
            }
        }
        lastCommittedSwipeWord = null
        trailingAutoSpacePending = false
        target.deleteSurrounding(1)
        refreshInlineContext()
        updateAutoCapitalization()
    }

    private fun handleSpace() {
        val state = _uiState.value
        val now = System.currentTimeMillis()
        val isStructuredInput = state.activeInputContext == InputFieldContext.EMAIL ||
            state.activeInputContext == InputFieldContext.URL
        val hadComposing = composingWord.isNotEmpty()
        commitComposingBuffer(applySofit = true)

        val multiTapEnabled = state.settings.multiTapSpacePunctuation && !isStructuredInput
        val withinMultiTapWindow = spaceTapCount > 0 && (now - lastSpaceTapTime) <= MULTI_TAP_SPACE_WINDOW_MS

        if (multiTapEnabled && !hadComposing && withinMultiTapWindow) {
            val before = target.textBeforeCursor(3)
            val transition = nextMultiTapSpaceTransition(
                language = state.language,
                currentTapCount = spaceTapCount,
                textBeforeCursor = before
            )
            if (transition != null) {
                target.deleteSurrounding(transition.deleteChars)
                target.commitText(transition.insertText)
                spaceTapCount = transition.nextTapCount
                lastSpaceTapTime = now
                trailingAutoSpacePending = false
                lastCommittedSwipeWord = null
                _uiState.value = _uiState.value.copy(
                    candidates = emptyList(),
                    addableWord = null,
                    statusNotice = transition.notice
                )
                refreshInlineContext()
                updateAutoCapitalization()
                return
            }
        }

        // If an auto-space was just inserted after a swipe/prediction and the user taps Space
        // once, absorb the duplicate space while priming multi-tap punctuation so a quick
        // second tap immediately turns "word " into "word. "!
        if (trailingAutoSpacePending && !hadComposing && !isStructuredInput && target.textBeforeCursor(1) == " ") {
            trailingAutoSpacePending = false
            spaceTapCount = 1
            lastSpaceTapTime = now
            lastCommittedSwipeWord = null
            _uiState.value = _uiState.value.copy(candidates = emptyList(), addableWord = null)
            refreshInlineContext()
            updateAutoCapitalization()
            return
        }

        trailingAutoSpacePending = false
        target.commitText(" ")
        spaceTapCount = 1
        lastSpaceTapTime = now
        lastCommittedSwipeWord = null
        _uiState.value = _uiState.value.copy(candidates = emptyList(), addableWord = null)
        refreshInlineContext()
        updateAutoCapitalization()
    }

    private fun handleEnter() {
        spaceTapCount = 0
        trailingAutoSpacePending = false
        commitComposingBuffer(applySofit = true)
        target.sendEnterOrAction()
        lastCommittedSwipeWord = null
        _uiState.value = _uiState.value.copy(candidates = emptyList(), addableWord = null)
        refreshInlineContext()
        updateAutoCapitalization()
    }

    private fun handleSymbolsKey(keyId: String) {
        commitComposingBuffer(applySofit = true)
        val nextLayer = when (keyId) {
            "abc" -> KeyboardLayer.ALPHA
            "sym_more" -> KeyboardLayer.SYMBOLS_SECONDARY
            "sym_123" -> KeyboardLayer.SYMBOLS_PRIMARY
            else -> when (_uiState.value.layer) {
                KeyboardLayer.ALPHA -> KeyboardLayer.SYMBOLS_PRIMARY
                KeyboardLayer.SYMBOLS_PRIMARY -> KeyboardLayer.SYMBOLS_SECONDARY
                KeyboardLayer.SYMBOLS_SECONDARY -> KeyboardLayer.ALPHA
            }
        }
        _uiState.value = _uiState.value.copy(layer = nextLayer, candidates = emptyList(), addableWord = null)
    }

    fun switchBackToAlphaLayer() {
        _uiState.value = _uiState.value.copy(layer = KeyboardLayer.ALPHA)
    }

    private fun commitComposingBuffer(applySofit: Boolean) {
        if (composingWord.isEmpty()) return
        val state = _uiState.value
        var finalWord = composingWord.toString()
        if (applySofit && state.language == KeyboardLanguage.HEBREW && state.settings.autoSofitEnabled) {
            finalWord = ScriptNormalizer.applyHebrewAutoSofit(finalWord)
        }
        target.setComposingText(finalWord)
        target.finishComposingText()
        if (finalWord.length >= 2) {
            dictionary.learnLocalWord(state.language, finalWord)
        }
        composingWord.clear()
    }

    private fun updateAutoCapitalization() {
        val state = _uiState.value
        if (!state.language.hasCase || state.shiftState == ShiftState.CAPS_LOCK) return
        if (state.activeInputContext == InputFieldContext.EMAIL ||
            state.activeInputContext == InputFieldContext.URL
        ) {
            if (state.shiftState == ShiftState.ONCE) {
                _uiState.value = state.copy(shiftState = ShiftState.OFF)
            }
            return
        }
        val before = target.textBeforeCursor(3)
        val shouldCap = before.isEmpty() ||
            before.endsWith("\n") ||
            before.trimEnd().let { it.endsWith(".") || it.endsWith("!") || it.endsWith("?") }
        _uiState.value = state.copy(shiftState = if (shouldCap) ShiftState.ONCE else ShiftState.OFF)
    }

    private fun applyEnglishCaseIfNeeded(
        word: String,
        language: KeyboardLanguage,
        shiftState: ShiftState
    ): String {
        if (!language.hasCase) return word
        return when (shiftState) {
            ShiftState.OFF -> word
            ShiftState.ONCE -> word.replaceFirstChar { it.uppercaseChar() }
            ShiftState.CAPS_LOCK -> word.uppercase()
        }
    }

    private fun ensureDictionaryLoaded(language: KeyboardLanguage) {
        dictionary.loadFromAssets(context, language)
    }

    private fun triggerHaptic() {
        if (_uiState.value.settings.hapticsEnabled) {
            onHapticTick()
        }
    }

    data class SpacePunctTransition(
        val deleteChars: Int,
        val insertText: String,
        val nextTapCount: Int,
        val notice: String
    )

    companion object {
        const val MULTI_TAP_SPACE_WINDOW_MS = 550L

        /**
         * Cycles multi-tap spacebar punctuation:
         * - Tap 2 (after "word "): replaces trailing space with ". "
         * - Tap 3: cycles ". " -> "? " (or "؟ " in Arabic)
         * - Tap 4: cycles "? " -> "! "
         * - Tap 5: cycles "! " -> ", " (or "، " in Arabic)
         * - Tap 6+: wraps back to ". "
         */
        fun nextMultiTapSpaceTransition(
            language: KeyboardLanguage,
            currentTapCount: Int,
            textBeforeCursor: String
        ): SpacePunctTransition? {
            if (!textBeforeCursor.endsWith(" ")) return null
            val cycle = if (language == KeyboardLanguage.ARABIC) {
                listOf(".", "؟", "!", "،")
            } else {
                listOf(".", "?", "!", ",")
            }

            if (currentTapCount == 1) {
                if (textBeforeCursor.length < 2) return null
                val charBeforeSpace = textBeforeCursor[textBeforeCursor.length - 2]
                // Only insert period after a real word/number/closing bracket character
                if (!charBeforeSpace.isLetterOrDigit() && charBeforeSpace !in ")]}\"'״׳") {
                    return null
                }
                val p = cycle[0]
                return SpacePunctTransition(
                    deleteChars = 1,
                    insertText = "$p ",
                    nextTapCount = 2,
                    notice = "Space ×2 → $p"
                )
            }

            // Tap 3+: cycle the previously inserted punctuation mark + space
            val prevIdx = (currentTapCount - 2).mod(cycle.size)
            val expectedSuffix = "${cycle[prevIdx]} "
            if (!textBeforeCursor.endsWith(expectedSuffix)) return null

            val nextIdx = (prevIdx + 1).mod(cycle.size)
            val nextPunct = cycle[nextIdx]
            return SpacePunctTransition(
                deleteChars = expectedSuffix.length,
                insertText = "$nextPunct ",
                nextTapCount = currentTapCount + 1,
                notice = "Space ×${currentTapCount + 1} → $nextPunct"
            )
        }

        /**
         * Returns the trailing word (plus any trailing spaces immediately after it) to delete
         * in one word-deletion step. Handles English, Hebrew, Arabic, and newlines cleanly.
         */
        fun extractLastWordSegment(textBeforeCursor: String): String {
            if (textBeforeCursor.isEmpty()) return ""
            // If immediately preceded by a newline, delete just that newline
            if (textBeforeCursor.last() == '\n') return "\n"

            var idx = textBeforeCursor.length - 1
            // Skip trailing horizontal spaces so deleting a word after a space removes the word too
            while (idx >= 0 && (textBeforeCursor[idx] == ' ' || textBeforeCursor[idx] == '\t')) {
                idx--
            }
            if (idx < 0) return textBeforeCursor // Only spaces before cursor
            if (textBeforeCursor[idx] == '\n') {
                // Only spaces after a newline; delete just the spaces
                return textBeforeCursor.substring(idx + 1)
            }
            // Walk back across the word characters until whitespace or newline
            while (idx >= 0 && !textBeforeCursor[idx].isWhitespace()) {
                idx--
            }
            return textBeforeCursor.substring(idx + 1)
        }
    }
}
