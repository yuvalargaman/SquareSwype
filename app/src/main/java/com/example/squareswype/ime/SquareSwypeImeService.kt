package com.example.squareswype.ime

import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodSubtype
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.squareswype.data.KeyboardLanguage
import com.example.squareswype.ui.theme.SquareSwypeTheme

/**
 * 100% Offline, Private Android InputMethodService hosting ClearFlow US, ClearFlow-HE,
 * and ClearFlow-AR swipe keyboards in Jetpack Compose.
 */
class SquareSwypeImeService : InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private lateinit var controller: KeyboardController

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        val target = InputConnectionTextTarget(
            connectionProvider = { currentInputConnection },
            editorInfoProvider = { currentInputEditorInfo }
        )
        controller = KeyboardController(
            context = this,
            target = target,
            onHapticTick = ::performKeyHaptic
        )
    }

    override fun onCreateInputView(): View {
        // Attach Compose tree owners to the IME window decorView so Recomposer & SavedState work cleanly
        window?.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }

        return ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@SquareSwypeImeService)
            setViewTreeViewModelStoreOwner(this@SquareSwypeImeService)
            setViewTreeSavedStateRegistryOwner(this@SquareSwypeImeService)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)

            setContent {
                SquareSwypeTheme {
                    val uiState by controller.uiState.collectAsState()
                    val clips by controller.clipboardClips.collectAsState()
                    val sensitiveSkipped by controller.sensitiveClipSkipped.collectAsState()
                    val voiceState by controller.voiceState.collectAsState()

                    ClearFlowKeyboardRoot(
                        uiState = uiState,
                        clips = clips,
                        sensitiveClipSkipped = sensitiveSkipped,
                        voiceState = voiceState,
                        onKeyTap = controller::onKeyTap,
                        onBackspaceHoldTick = controller::onBackspaceHoldTick,
                        onBeginBackspaceSwipe = controller::beginBackspaceSwipe,
                        onUpdateBackspaceSwipeSteps = controller::updateBackspaceSwipeSteps,
                        onFinishBackspaceSwipe = controller::finishBackspaceSwipe,
                        onUndoSwipeDelete = controller::undoLastSwipeDelete,
                        onLongPressVariant = controller::onLongPressVariant,
                        onSwipeFinished = controller::onSwipeFinished,
                        onCandidateTapped = controller::onCandidateTapped,
                        onContextSuggestionTapped = controller::onContextSuggestionTapped,
                        onAddWordToDictionary = controller::onAddWordToDictionary,
                        onBeginSpacebarCursorScrub = controller::beginSpacebarCursorScrub,
                        onMoveSpacebarCursorStep = controller::moveCursorBySteps,
                        onFinishSpacebarCursorScrub = controller::finishSpacebarCursorScrub,
                        onNavigateCursor = controller::navigateCursor,
                        onToggleCursorSelect = controller::toggleCursorSelectMode,
                        onSelectLanguage = controller::setLanguage,
                        onCycleLanguage = controller::cycleLanguage,
                        onToggleOneHanded = controller::toggleOneHandedMode,
                        onFlipOneHandedSide = controller::flipOneHandedSide,
                        onExpandFullWidth = { controller.setOneHandedMode(com.example.squareswype.data.OneHandedMode.OFF) },
                        onAdjustOneHandedWidth = controller::adjustOneHandedWidth,
                        onSwitchPanel = controller::setPanelMode,
                        onSwitchToAlpha = controller::switchBackToAlphaLayer,
                        onCopy = controller::performClipboardCopy,
                        onCut = controller::performClipboardCut,
                        onPasteDirect = controller::performClipboardPasteDirect,
                        onSelectAll = controller::performSelectAll,
                        onSelectNone = controller::performSelectNone,
                        onPasteClip = controller::pasteClip,
                        onTogglePinClip = controller.clipboard::togglePin,
                        onDeleteClip = controller.clipboard::deleteClip,
                        onClearUnpinnedClips = controller.clipboard::clearUnpinned,
                        onStartVoice = controller::startVoiceListening,
                        onStopVoice = controller::stopVoiceListening,
                        onVoiceDeleteWord = controller::deleteLastWord,
                        onVoiceCommitText = { text -> currentInputConnection?.commitText(text, 1) },
                        onVoiceEnter = { controller.onKeyTap(com.example.squareswype.data.KeySpec("enter", "↵", com.example.squareswype.data.KeyType.ENTER)) },
                        onOpenAppSettings = controller::openAppSettingsForPermission,
                        onOpenKeyboardSettings = controller::openKeyboardSettings
                    )
                }
            }
        }
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        controller.onImeShown(editorInfo)
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        if (::controller.isInitialized) {
            controller.onSelectionUpdated()
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        controller.onImeHidden()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
    }

    override fun onCurrentInputMethodSubtypeChanged(newSubtype: InputMethodSubtype?) {
        super.onCurrentInputMethodSubtypeChanged(newSubtype)
        val locale = newSubtype?.locale?.lowercase().orEmpty()
        val mapped = when {
            locale.startsWith("iw") || locale.startsWith("he") -> KeyboardLanguage.HEBREW
            locale.startsWith("ar") -> KeyboardLanguage.ARABIC
            locale.startsWith("de") -> KeyboardLanguage.GERMAN
            locale.startsWith("ru") -> KeyboardLanguage.RUSSIAN
            locale.startsWith("fr") -> KeyboardLanguage.FRENCH
            locale.startsWith("es") -> KeyboardLanguage.SPANISH
            locale.startsWith("en") -> KeyboardLanguage.ENGLISH
            else -> return
        }
        if (::controller.isInitialized) {
            controller.setLanguage(mapped)
        }
    }

    override fun onDestroy() {
        if (::controller.isInitialized) {
            controller.onDestroy()
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun performKeyHaptic() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                getSystemService(VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else {
                vibrator.vibrate(VibrationEffect.createOneShot(12L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        } catch (_: Exception) {
            // Ignore haptic failures on emulators/devices without vibrator
        }
    }
}
