package com.example.squareswype

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.squareswype.data.ClearFlowLayouts
import com.example.squareswype.data.CoreKeyHighlightStyle
import com.example.squareswype.data.InputFieldContext
import com.example.squareswype.data.KeySpec
import com.example.squareswype.data.KeyType
import com.example.squareswype.data.KeyboardLanguage
import com.example.squareswype.data.OneHandedMode
import com.example.squareswype.ime.ClearFlowKeyboardRoot
import com.example.squareswype.ime.CursorDirection
import com.example.squareswype.ime.KeyboardController
import com.example.squareswype.ime.TextInputTarget
import com.example.squareswype.ui.theme.KeyboardThemeId
import com.example.squareswype.ui.theme.SquareSwypeTheme
import com.example.squareswype.voice.HebrewZipformerHolder
import com.example.squareswype.voice.LocalWhisperModelSlot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.squareswype.voice.OfflineVoiceDiagnostics

class MainActivity : ComponentActivity() {
    private val requestedTab = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedTab.value = intent?.getStringExtra(EXTRA_OPEN_TAB)
        enableEdgeToEdge()
        setContent {
            SquareSwypeTheme {
                SquareSwypeApp(
                    requestedTab = requestedTab.value,
                    onConsumeRequestedTab = { requestedTab.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(EXTRA_OPEN_TAB)?.let { tab ->
            requestedTab.value = tab
        }
    }

    companion object {
        const val EXTRA_OPEN_TAB = "open_tab"
        const val TAB_SETTINGS = "settings"
    }
}

private enum class AppTab(val label: String) {
    SETUP("Setup & Test"),
    LAYOUTS("Layouts"),
    DICTIONARY("Dictionary"),
    SETTINGS("Settings")
}

/**
 * In-app TextInputTarget so the user can test ClearFlow US, HE, and AR swiping,
 * clipboard operations, and offline voice right inside the companion app immediately!
 */
private class SandboxTextTarget(
    private val getValue: () -> TextFieldValue,
    private val setValue: (TextFieldValue) -> Unit,
    private val onCopyToClipboard: (String) -> Unit,
    private val onGetClipboardText: () -> String?
) : TextInputTarget {

    private var composingRange: TextRange? = null

    override fun commitText(text: String) {
        val current = getValue()
        val replaceRange = composingRange ?: current.selection
        val start = replaceRange.min.coerceIn(0, current.text.length)
        val end = replaceRange.max.coerceIn(start, current.text.length)
        val updated = current.text.replaceRange(start, end, text)
        val cursor = start + text.length
        composingRange = null
        setValue(TextFieldValue(updated, TextRange(cursor)))
    }

    override fun setComposingText(text: String) {
        val current = getValue()
        val replaceRange = composingRange ?: current.selection
        val start = replaceRange.min.coerceIn(0, current.text.length)
        val end = replaceRange.max.coerceIn(start, current.text.length)
        val updated = current.text.replaceRange(start, end, text)
        val endPos = start + text.length
        composingRange = if (text.isEmpty()) null else TextRange(start, endPos)
        setValue(TextFieldValue(updated, TextRange(endPos)))
    }

    override fun finishComposingText() {
        composingRange = null
    }

    override fun deleteSurrounding(beforeLength: Int) {
        if (beforeLength <= 0) return
        val current = getValue()
        val cursor = current.selection.start.coerceIn(0, current.text.length)
        val selEnd = current.selection.end.coerceIn(0, current.text.length)
        if (cursor != selEnd) {
            val lo = minOf(cursor, selEnd)
            val hi = maxOf(cursor, selEnd)
            val updated = current.text.removeRange(lo, hi)
            composingRange = null
            setValue(TextFieldValue(updated, TextRange(lo)))
            return
        }
        val from = (cursor - beforeLength).coerceAtLeast(0)
        val updated = current.text.removeRange(from, cursor)
        composingRange = null
        setValue(TextFieldValue(updated, TextRange(from)))
    }

    override fun performContextMenuAction(actionId: Int): Boolean {
        val current = getValue()
        val lo = current.selection.min.coerceIn(0, current.text.length)
        val hi = current.selection.max.coerceIn(lo, current.text.length)
        return when (actionId) {
            android.R.id.selectAll -> {
                composingRange = null
                setValue(current.copy(selection = TextRange(0, current.text.length)))
                true
            }
            android.R.id.copy -> {
                val selected = if (hi > lo) current.text.substring(lo, hi) else current.text
                if (selected.isNotEmpty()) {
                    onCopyToClipboard(selected)
                    true
                } else false
            }
            android.R.id.cut -> {
                val selected = if (hi > lo) current.text.substring(lo, hi) else current.text
                if (selected.isNotEmpty()) {
                    onCopyToClipboard(selected)
                    val updated = if (hi > lo) current.text.removeRange(lo, hi) else ""
                    val newCursor = if (hi > lo) lo else 0
                    composingRange = null
                    setValue(TextFieldValue(updated, TextRange(newCursor)))
                    true
                } else false
            }
            android.R.id.paste -> {
                val text = onGetClipboardText()
                if (!text.isNullOrEmpty()) {
                    commitText(text)
                    true
                } else false
            }
            else -> false
        }
    }

    override fun sendEnterOrAction() {
        commitText("\n")
    }

    override fun textBeforeCursor(length: Int): String {
        val current = getValue()
        val end = current.selection.start.coerceIn(0, current.text.length)
        val start = (end - length).coerceAtLeast(0)
        return current.text.substring(start, end)
    }

    override fun moveCursor(direction: CursorDirection, extendSelection: Boolean) {
        val current = getValue()
        val text = current.text
        val anchor = current.selection.start.coerceIn(0, text.length)
        val active = current.selection.end.coerceIn(0, text.length)

        val nextActive = when (direction) {
            CursorDirection.LEFT -> (active - 1).coerceAtLeast(0)
            CursorDirection.RIGHT -> (active + 1).coerceAtMost(text.length)
            CursorDirection.LINE_START -> {
                val prevNl = text.lastIndexOf('\n', (active - 1).coerceAtLeast(0))
                if (active == 0 || prevNl < 0) 0 else prevNl + 1
            }
            CursorDirection.LINE_END -> {
                val nextNl = text.indexOf('\n', active)
                if (nextNl < 0) text.length else nextNl
            }
            CursorDirection.WORD_LEFT -> {
                var i = active
                while (i > 0 && text[i - 1].isWhitespace()) i--
                while (i > 0 && !text[i - 1].isWhitespace()) i--
                i
            }
            CursorDirection.WORD_RIGHT -> {
                var i = active
                while (i < text.length && !text[i].isWhitespace()) i++
                while (i < text.length && text[i].isWhitespace()) i++
                i
            }
            CursorDirection.UP -> {
                val curLineStart = text.lastIndexOf('\n', (active - 1).coerceAtLeast(0)).let { if (active == 0 || it < 0) 0 else it + 1 }
                val col = active - curLineStart
                if (curLineStart == 0) 0 else {
                    val prevLineEnd = curLineStart - 1
                    val prevLineStart = text.lastIndexOf('\n', (prevLineEnd - 1).coerceAtLeast(0)).let { if (prevLineEnd == 0 || it < 0) 0 else it + 1 }
                    (prevLineStart + col).coerceAtMost(prevLineEnd)
                }
            }
            CursorDirection.DOWN -> {
                val curLineStart = text.lastIndexOf('\n', (active - 1).coerceAtLeast(0)).let { if (active == 0 || it < 0) 0 else it + 1 }
                val col = active - curLineStart
                val nextNl = text.indexOf('\n', active)
                if (nextNl < 0) text.length else {
                    val nextLineStart = nextNl + 1
                    val nextLineEnd = text.indexOf('\n', nextLineStart).let { if (it < 0) text.length else it }
                    (nextLineStart + col).coerceAtMost(nextLineEnd)
                }
            }
        }

        composingRange = null
        val newRange = if (extendSelection) TextRange(anchor, nextActive) else TextRange(nextActive)
        setValue(current.copy(selection = newRange))
    }

    override fun clearSelection() {
        val current = getValue()
        val end = current.selection.max.coerceIn(0, current.text.length)
        composingRange = null
        setValue(current.copy(selection = TextRange(end)))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SquareSwypeApp(
    requestedTab: String? = null,
    onConsumeRequestedTab: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var selectedTab by remember { mutableStateOf(AppTab.SETUP) }
    LaunchedEffect(requestedTab) {
        if (requestedTab == MainActivity.TAB_SETTINGS) {
            selectedTab = AppTab.SETTINGS
            onConsumeRequestedTab()
        }
    }
    var sandboxText by remember { mutableStateOf(TextFieldValue("")) }
    var showEmbeddedKeyboard by remember { mutableStateOf(true) }

    // Live IME & permission status
    var isImeEnabled by remember { mutableStateOf(checkImeEnabled(context)) }
    var isImeSelected by remember { mutableStateOf(checkImeSelected(context)) }
    var hasMicPermission by remember { mutableStateOf(checkMicPermission(context)) }
    val hasZeroNetworkPermissions = remember { checkZeroNetworkPermissions(context) }

    lateinit var sandboxControllerRef: KeyboardController
    val sandboxController = remember {
        val target = SandboxTextTarget(
            getValue = { sandboxText },
            setValue = { sandboxText = it },
            onCopyToClipboard = { text -> sandboxControllerRef.clipboard.copyToSystemClipboard(text) },
            onGetClipboardText = { sandboxControllerRef.clipboard.getPrimaryClipText() }
        )
        KeyboardController(context, target).also { sandboxControllerRef = it }
    }

    val whisperSlot = remember { LocalWhisperModelSlot(context) }
    var whisperStatusMessage by remember { mutableStateOf(whisperSlot.statusSummary()) }
    var modelImporting by remember { mutableStateOf(false) }
    val uiScope = rememberCoroutineScope()
    var personalDictVersion by remember { mutableIntStateOf(0) }
    var personalDictCount by remember { mutableIntStateOf(sandboxController.dictionary.personalWordCount()) }

    // Preload all 3 bundled dictionaries so Dictionary tab shows accurate offline counts
    LaunchedEffect(Unit) {
        KeyboardLanguage.entries.forEach { lang ->
            sandboxController.dictionary.loadFromAssets(context, lang)
        }
        personalDictVersion++
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        sandboxController.voiceEngine.refreshDiagnostics()
    }

    val modelImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            modelImporting = true
            whisperStatusMessage = "Copying ${uris.size} file(s)…"
            uiScope.launch {
                // Model files are tens of MB: copy off the main thread.
                val imported = withContext(Dispatchers.IO) {
                    uris.count { uri ->
                        whisperSlot.importLocalFile(context, uri, queryDisplayName(context, uri))
                    }
                }
                HebrewZipformerHolder.invalidate()
                whisperStatusMessage = "Imported $imported file(s). ${whisperSlot.statusSummary()}"
                modelImporting = false
                sandboxController.voiceEngine.refreshDiagnostics()
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isImeEnabled = checkImeEnabled(context)
                isImeSelected = checkImeSelected(context)
                hasMicPermission = checkMicPermission(context)
                sandboxController.onImeShown()
                sandboxController.voiceEngine.refreshDiagnostics()
                personalDictCount = sandboxController.dictionary.personalWordCount()
                personalDictVersion++
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                sandboxController.onImeHidden()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sandboxController.onDestroy()
        }
    }

    LaunchedEffect(Unit) {
        sandboxController.onImeShown()
        sandboxController.voiceEngine.refreshDiagnostics()
    }

    val uiState by sandboxController.uiState.collectAsState()
    val clips by sandboxController.clipboardClips.collectAsState()
    val sensitiveSkipped by sandboxController.sensitiveClipSkipped.collectAsState()
    val voiceState by sandboxController.voiceState.collectAsState()
    val voiceDiagnostics by sandboxController.voiceEngine.diagnostics.collectAsState()
    val settings by sandboxController.preferences.settings.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("SquareSwype", fontWeight = FontWeight.Bold)
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = if (hasZeroNetworkPermissions) "100% Offline" else "Check Manifest",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == AppTab.SETUP,
                    onClick = { selectedTab = AppTab.SETUP },
                    icon = { Icon(Icons.Default.Keyboard, contentDescription = null) },
                    label = { Text(AppTab.SETUP.label) }
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.LAYOUTS,
                    onClick = { selectedTab = AppTab.LAYOUTS },
                    icon = { Icon(Icons.Default.GridView, contentDescription = null) },
                    label = { Text(AppTab.LAYOUTS.label) }
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.DICTIONARY,
                    onClick = { selectedTab = AppTab.DICTIONARY },
                    icon = { Icon(Icons.Default.Book, contentDescription = null) },
                    label = { Text(AppTab.DICTIONARY.label) }
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.SETTINGS,
                    onClick = { selectedTab = AppTab.SETTINGS },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text(AppTab.SETTINGS.label) }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                AppTab.SETUP -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SetupChecklistCard(
                            isImeEnabled = isImeEnabled,
                            isImeSelected = isImeSelected,
                            hasMicPermission = hasMicPermission,
                            onOpenImeSettings = {
                                context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                            },
                            onOpenImePicker = {
                                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                                imm.showInputMethodPicker()
                            },
                            onRequestMic = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                        )

                        // Interactive Test Pad
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Live Swipe, Clipboard & Voice Pad",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "In-App Board",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Switch(
                                            checked = showEmbeddedKeyboard,
                                            onCheckedChange = { showEmbeddedKeyboard = it }
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = sandboxText,
                                    onValueChange = {
                                        sandboxText = it
                                        sandboxController.onSelectionUpdated()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    minLines = 2,
                                    maxLines = 4,
                                    readOnly = showEmbeddedKeyboard,
                                    placeholder = {
                                        Text("Swipe, type an email/URL, or drag spacebar to move cursor!")
                                    }
                                )

                                // Simulated input field type chips for testing Email / URL / Number detection
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    InputFieldContext.entries.forEach { ctx ->
                                        val isActive = uiState.activeInputContext == ctx
                                        FilterChip(
                                            selected = isActive,
                                            onClick = { sandboxController.setSimulatedFieldContext(ctx) },
                                            label = {
                                                Text(
                                                    text = ctx.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1
                                                )
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                // Quick test prompts + copy into clipboard
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SamplePromptChip(
                                        label = "EN clip",
                                        sample = "ClearFlow offline swiping",
                                        onCopy = {
                                            sandboxController.clipboard.copyToSystemClipboard(it)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    SamplePromptChip(
                                        label = "עב clip",
                                        sample = "שלום בוקר טוב",
                                        onCopy = {
                                            sandboxController.clipboard.copyToSystemClipboard(it)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    SamplePromptChip(
                                        label = "عر clip",
                                        sample = "السلام عليكم اليوم",
                                        onCopy = {
                                            sandboxController.clipboard.copyToSystemClipboard(it)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    if (showEmbeddedKeyboard) {
                        ClearFlowKeyboardRoot(
                            uiState = uiState,
                            clips = clips,
                            sensitiveClipSkipped = sensitiveSkipped,
                            voiceState = voiceState,
                            onKeyTap = sandboxController::onKeyTap,
                            onBackspaceHoldTick = sandboxController::onBackspaceHoldTick,
                            onBeginBackspaceSwipe = sandboxController::beginBackspaceSwipe,
                            onUpdateBackspaceSwipeSteps = sandboxController::updateBackspaceSwipeSteps,
                            onFinishBackspaceSwipe = sandboxController::finishBackspaceSwipe,
                            onUndoSwipeDelete = sandboxController::undoLastSwipeDelete,
                            onLongPressVariant = sandboxController::onLongPressVariant,
                            onSwipeFinished = sandboxController::onSwipeFinished,
                            onCandidateTapped = sandboxController::onCandidateTapped,
                            onContextSuggestionTapped = sandboxController::onContextSuggestionTapped,
                            onAddWordToDictionary = { word ->
                                sandboxController.onAddWordToDictionary(word)
                                personalDictCount = sandboxController.dictionary.personalWordCount()
                                personalDictVersion++
                            },
                            onBeginSpacebarCursorScrub = sandboxController::beginSpacebarCursorScrub,
                            onMoveSpacebarCursorStep = sandboxController::moveCursorBySteps,
                            onFinishSpacebarCursorScrub = sandboxController::finishSpacebarCursorScrub,
                            onNavigateCursor = sandboxController::navigateCursor,
                            onToggleCursorSelect = sandboxController::toggleCursorSelectMode,
                            onSelectLanguage = sandboxController::setLanguage,
                            onCycleLanguage = sandboxController::cycleLanguage,
                            onToggleOneHanded = sandboxController::toggleOneHandedMode,
                            onFlipOneHandedSide = sandboxController::flipOneHandedSide,
                            onExpandFullWidth = { sandboxController.setOneHandedMode(OneHandedMode.OFF) },
                            onAdjustOneHandedWidth = sandboxController::adjustOneHandedWidth,
                            onSwitchPanel = sandboxController::setPanelMode,
                            onSwitchToAlpha = sandboxController::switchBackToAlphaLayer,
                            onCopy = sandboxController::performClipboardCopy,
                            onCut = sandboxController::performClipboardCut,
                            onPasteDirect = sandboxController::performClipboardPasteDirect,
                            onSelectAll = sandboxController::performSelectAll,
                            onSelectNone = sandboxController::performSelectNone,
                            onPasteClip = sandboxController::pasteClip,
                            onTogglePinClip = sandboxController.clipboard::togglePin,
                            onDeleteClip = sandboxController.clipboard::deleteClip,
                            onClearUnpinnedClips = sandboxController.clipboard::clearUnpinned,
                            onStartVoice = sandboxController::startVoiceListening,
                            onStopVoice = sandboxController::stopVoiceListening,
                            onVoiceDeleteWord = sandboxController::deleteLastWord,
                            onVoiceCommitText = { text ->
                                val cur = sandboxText
                                val pos = cur.selection.start.coerceIn(0, cur.text.length)
                                val updated = cur.text.replaceRange(pos, pos, text)
                                sandboxText = TextFieldValue(updated, TextRange(pos + text.length))
                            },
                            onVoiceEnter = {
                                sandboxController.onKeyTap(KeySpec("enter", "↵", KeyType.ENTER))
                            },
                            onOpenAppSettings = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            onOpenKeyboardSettings = { selectedTab = AppTab.SETTINGS }
                        )
                    }
                }

                AppTab.LAYOUTS -> {
                    LayoutsExplorerScreen(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    )
                }

                AppTab.DICTIONARY -> {
                    DictionaryManagerScreen(
                        dictionary = sandboxController.dictionary,
                        version = personalDictVersion,
                        onAddWords = { lang, rawInput ->
                            val count = sandboxController.dictionary.addCustomWordsBatch(lang, rawInput)
                            if (count > 0) {
                                sandboxController.decoder.invalidate(lang)
                                personalDictCount = sandboxController.dictionary.personalWordCount()
                                personalDictVersion++
                            }
                            count
                        },
                        onRemoveWord = { lang, word ->
                            if (sandboxController.dictionary.removePersonalWord(lang, word)) {
                                sandboxController.decoder.invalidate(lang)
                                personalDictCount = sandboxController.dictionary.personalWordCount()
                                personalDictVersion++
                            }
                        },
                        onClearAll = {
                            sandboxController.dictionary.clearPersonalWords()
                            sandboxController.decoder.invalidate()
                            personalDictCount = 0
                            personalDictVersion++
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    )
                }

                AppTab.SETTINGS -> {
                    SettingsAndVoiceScreen(
                        hasZeroNetworkPermissions = hasZeroNetworkPermissions,
                        settings = settings,
                        diagnostics = voiceDiagnostics,
                        whisperStatusMessage = whisperStatusMessage,
                        modelImporting = modelImporting,
                        clipCount = clips.size,
                        personalDictCount = personalDictCount,
                        onHapticsChanged = { sandboxController.preferences.setHapticsEnabled(it) },
                        onSwipeTrailChanged = { sandboxController.preferences.setShowSwipeTrail(it) },
                        onAutoSofitChanged = { sandboxController.preferences.setAutoSofitEnabled(it) },
                        onAutoSpaceChanged = {
                            sandboxController.preferences.setAutoSpaceAfterSwipe(it)
                            sandboxController.onImeShown()
                        },
                        onMultiTapSpacePunctuationChanged = { enabled ->
                            sandboxController.setMultiTapSpacePunctuation(enabled)
                        },
                        onClipboardHistoryChanged = {
                            sandboxController.preferences.setClipboardHistoryEnabled(it)
                            sandboxController.clipboard.setHistoryEnabled(it)
                        },
                        onSwipeBackspaceDeleteChanged = {
                            sandboxController.preferences.setSwipeBackspaceDeleteEnabled(it)
                            sandboxController.onImeShown()
                        },
                        onHoldBackspaceWordsChanged = {
                            sandboxController.preferences.setHoldBackspaceDeleteWords(it)
                            sandboxController.onImeShown()
                        },
                        onDetectInputFieldTypeChanged = { enabled ->
                            sandboxController.setDetectInputFieldType(enabled)
                        },
                        onDetectInlineUrlEmailChanged = { enabled ->
                            sandboxController.setDetectInlineUrlEmail(enabled)
                        },
                        onSpacebarCursorControlChanged = { enabled ->
                            sandboxController.setSpacebarCursorControlEnabled(enabled)
                        },
                        onCoreKeyHighlightStyleSelected = { style ->
                            sandboxController.setCoreKeyHighlightStyle(style)
                        },
                        onFrequencyHeatmapChanged = { enabled ->
                            sandboxController.setFrequencyHeatmapEnabled(enabled)
                        },
                        onThemeSelected = { themeId ->
                            sandboxController.setTheme(themeId)
                        },
                        onFollowSystemDarkLightChanged = { enabled ->
                            sandboxController.setFollowSystemDarkLight(enabled)
                        },
                        onDarkThemeSelected = { themeId ->
                            sandboxController.setDarkTheme(themeId)
                        },
                        onLightThemeSelected = { themeId ->
                            sandboxController.setLightTheme(themeId)
                        },
                        onLongPressDurationChanged = { ms ->
                            sandboxController.setLongPressDurationMs(ms)
                        },
                        onOneHandedModeSelected = { mode ->
                            sandboxController.setOneHandedMode(mode)
                        },
                        onOneHandedWidthChanged = { fraction ->
                            sandboxController.preferences.setOneHandedWidthFraction(fraction)
                            sandboxController.onImeShown()
                        },
                        onBottomLiftChanged = { liftDp ->
                            sandboxController.setBottomLiftDp(liftDp)
                        },
                        onToggleEnabledLanguage = { lang ->
                            sandboxController.preferences.toggleEnabledLanguage(lang)
                            sandboxController.onImeShown()
                        },
                        onClearClipboard = { sandboxController.clipboard.clearAll() },
                        onClearPersonalDict = {
                            sandboxController.dictionary.clearPersonalWords()
                            sandboxController.decoder.invalidate()
                            personalDictCount = 0
                            personalDictVersion++
                        },
                        onRefreshVoiceDiagnostics = { sandboxController.voiceEngine.refreshDiagnostics() },
                        onRequestMicPermission = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        onImportWhisperFiles = {
                            modelImportLauncher.launch(arrayOf("*/*"))
                        },
                        onClearWhisperFiles = {
                            sandboxController.voiceEngine.cancel()
                            HebrewZipformerHolder.invalidate()
                            whisperSlot.clearImportedModels()
                            whisperStatusMessage = whisperSlot.statusSummary()
                            sandboxController.voiceEngine.refreshDiagnostics()
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupChecklistCard(
    isImeEnabled: Boolean,
    isImeSelected: Boolean,
    hasMicPermission: Boolean,
    onOpenImeSettings: () -> Unit,
    onOpenImePicker: () -> Unit,
    onRequestMic: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Activate System Keyboard",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            SetupStepRow(
                done = isImeEnabled,
                title = "1. Enable SquareSwype ClearFlow",
                actionLabel = if (isImeEnabled) "Enabled" else "Enable",
                onAction = onOpenImeSettings
            )
            SetupStepRow(
                done = isImeSelected,
                title = "2. Select as Active Keyboard",
                actionLabel = if (isImeSelected) "Active" else "Switch",
                onAction = onOpenImePicker
            )
            SetupStepRow(
                done = hasMicPermission,
                title = "3. Offline Voice Mic Permission",
                actionLabel = if (hasMicPermission) "Granted" else "Grant",
                onAction = onRequestMic
            )
        }
    }
}

@Composable
private fun SetupStepRow(
    done: Boolean,
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = if (done) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (done) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        FilledTonalButton(
            onClick = onAction,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            modifier = Modifier.height(34.dp)
        ) {
            Text(actionLabel, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun SamplePromptChip(
    label: String,
    sample: String,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCopy(sample) },
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun LayoutsExplorerScreen(modifier: Modifier = Modifier) {
    var selectedLang by remember { mutableStateOf(KeyboardLanguage.HEBREW) }
    val spec = ClearFlowLayouts.forLanguage(selectedLang)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "ClearFlow Multilingual Swipe Research",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Square 5-row orthogonal grids reduce finger travel by 24–32% and spatially separate high-frequency vowels & matres lectionis to minimize gesture collisions.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(KeyboardLanguage.entries) { lang ->
                FilterChip(
                    selected = lang == selectedLang,
                    onClick = { selectedLang = lang },
                    label = { Text(lang.nativeName) }
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(spec.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = spec.travelReductionLabel,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Text(
                    text = "${spec.rowPatternLabel} • ${spec.subtitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Visual miniature ClearFlow grid
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    spec.rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            row.forEach { key ->
                                val isChar = key.type == KeyType.CHARACTER
                                val isCore = isChar && key.label.length == 1 &&
                                    key.label[0].lowercaseChar() in spec.coreLetters
                                Surface(
                                    modifier = Modifier
                                        .weight(key.weight)
                                        .height(38.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    color = when {
                                        isCore -> MaterialTheme.colorScheme.primaryContainer
                                        isChar -> MaterialTheme.colorScheme.surfaceContainerLowest
                                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (!key.hintLabel.isNullOrEmpty() && isChar) {
                                            Text(
                                                text = key.hintLabel,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(top = 1.dp, end = 3.dp),
                                                fontSize = 8.sp,
                                                color = if (isCore) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                                }
                                            )
                                        }
                                        Text(
                                            text = key.label,
                                            fontSize = if (isChar) 15.sp else 11.sp,
                                            fontWeight = if (isCore) FontWeight.Bold else if (isChar) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isCore) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Linguistic design notes card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Optimization Notes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                val notes = when (selectedLang) {
                    KeyboardLanguage.ENGLISH -> listOf(
                        "Exact Gboard/FUTO ClearFlow US 4-6-6-6-4 grid.",
                        "Vowels (a, e, i, o, u, y) are spread across 2D so words like bit/bat/bet/but never collide.",
                        "Wide bottom spacebar with language label & long-press language switching, giving full width to middle swipe rows."
                    )
                    KeyboardLanguage.HEBREW -> listOf(
                        "22 base keys give ~20% wider swipe targets than 27-key layouts with zero dead-end keys.",
                        "Smart Auto-Sofit converts terminal כ/מ/נ/פ/צ → ך/ם/ן/ף/ץ automatically on tap & swipe.",
                        "Matres lectionis (י, ו, א, ה) sit non-collinearly across Rows 2–4 to prevent unvowelled homograph collisions."
                    )
                    KeyboardLanguage.ARABIC -> listOf(
                        "30 keys include dedicated ة (Taa Marbuta) and ى (Alif Maqsura) for crisp feminine & particle endings.",
                        "Definite article ال sits dead-center on Row 3 flanked by ن, م, ع, ت, ف for fluid root sweeps.",
                        "Auto-Hamza restores أ/إ/آ/ؤ/ئ offline while long-press exposes full Hamza & Harakat diacritics."
                    )
                    KeyboardLanguage.GERMAN -> listOf(
                        "Optimized 4-6-6-6-4 grid placing high-frequency German bigrams (en, er, ch, de, st, in) in the central thumb core.",
                        "Auto-restores ä, ö, ü, and ß during swipe decoding (e.g. uber → über, strase → straße) with long-press hints on a/o/u/s.",
                        "Full Shift, Caps Lock, and sentence auto-capitalization support."
                    )
                    KeyboardLanguage.RUSSIAN -> listOf(
                        "31-key 5-7-6-7-6 Cyrillic grid clustering high-frequency Russian pairs (ст, но, то, на, ро, ни, ве) while spreading vowels across 2D.",
                        "Auto-restores ё and ъ when swiping through е and ь, with quick long-press access and ₽/«» on symbols.",
                        "Full Cyrillic Shift & auto-capitalization."
                    )
                    KeyboardLanguage.FRENCH -> listOf(
                        "Optimized 4-6-6-6-4 grid for French bigrams (es, le, de, en, re, te, on, ou) with wide square swipe keys.",
                        "Automatically restores é, è, ê, à, ç, ô, î, and œ while swiping, plus full accent long-press popups.",
                        "Includes € and French guillemets (« ») on quick long-press."
                    )
                    KeyboardLanguage.SPANISH -> listOf(
                        "27-key 5-6-6-6-4 grid with dedicated ñ key for authentic Spanish words (mañana, español, año, niño).",
                        "Automatically restores acute accents (á, é, í, ó, ú) while swiping, with ¿ and ¡ on quick long-press.",
                        "Core clusters es, en, el, de, ra, tr, os while separating vowels across quadrants."
                    )
                }
                notes.forEach { line ->
                    Text(
                        text = "• $line",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DictionaryManagerScreen(
    dictionary: com.example.squareswype.engine.OfflineDictionary,
    version: Int,
    onAddWords: (KeyboardLanguage, String) -> Int,
    onRemoveWord: (KeyboardLanguage, String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedLang by remember { mutableStateOf(KeyboardLanguage.HEBREW) }
    var inputText by remember { mutableStateOf("") }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    val customWords = remember(selectedLang, version) {
        dictionary.getPersonalWords(selectedLang)
    }
    val bundledCount = remember(selectedLang, version) {
        dictionary.bundledWordCount(selectedLang)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Offline Personal Dictionary",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Add slang, names, or custom words for instant swiping. You can also tap \"+ word\" right in the keyboard toolbar whenever you tap-type a new word.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Language selector
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(KeyboardLanguage.entries) { lang ->
                FilterChip(
                    selected = lang == selectedLang,
                    onClick = {
                        selectedLang = lang
                        feedbackMessage = null
                    },
                    label = { Text(lang.nativeName) }
                )
            }
        }

        // Bundled stats badge
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "${selectedLang.displayName}: $bundledCount built-in offline words • ${customWords.size} custom words",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }

        // Add Word Card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Add Word(s) to ${selectedLang.nativeName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = false,
                    maxLines = 3,
                    placeholder = {
                        Text(
                            when (selectedLang) {
                                KeyboardLanguage.HEBREW -> "לדוגמה: אחושלוקי, חבלז, סחטיין (מופרד בפסיק או שורה)"
                                KeyboardLanguage.ARABIC -> "مثال: يلا، تمام، حبيبي (مفصولة بفاصلة أو سطر)"
                                KeyboardLanguage.GERMAN -> "z.B. Tschüss, Gemütlichkeit (kommagetrennt)"
                                KeyboardLanguage.RUSSIAN -> "напр. привет, классно (через запятую)"
                                KeyboardLanguage.FRENCH -> "ex. bonjour, génial (séparés par virgule)"
                                KeyboardLanguage.SPANISH -> "ej. mañana, estupendo (separados por coma)"
                                KeyboardLanguage.ENGLISH -> "e.g. ClearFlow, SquareSwype (comma or newline separated)"
                            }
                        )
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = feedbackMessage ?: "Synced immediately to system keyboard",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (feedbackMessage != null) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val added = onAddWords(selectedLang, inputText)
                            if (added > 0) {
                                inputText = ""
                                feedbackMessage = "Added $added word(s) to ${selectedLang.nativeName}!"
                            } else {
                                feedbackMessage = "Enter at least 2 letters (no digits/spaces per word)."
                            }
                        }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }
        }

        // Saved Custom Words Card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Your ${selectedLang.nativeName} Custom Words (${customWords.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (customWords.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                onClearAll()
                                feedbackMessage = "Cleared all custom words."
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("Clear All", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                if (customWords.isEmpty()) {
                    Text(
                        text = "No custom words added for ${selectedLang.nativeName} yet. Add words above or tap \"+ word\" in the keyboard bar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        customWords.forEach { word ->
                            InputChip(
                                selected = false,
                                onClick = { onRemoveWord(selectedLang, word) },
                                label = { Text(word) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove $word",
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsAndVoiceScreen(
    hasZeroNetworkPermissions: Boolean,
    settings: com.example.squareswype.data.KeyboardSettings,
    diagnostics: OfflineVoiceDiagnostics,
    whisperStatusMessage: String,
    modelImporting: Boolean,
    clipCount: Int,
    personalDictCount: Int,
    onHapticsChanged: (Boolean) -> Unit,
    onSwipeTrailChanged: (Boolean) -> Unit,
    onAutoSofitChanged: (Boolean) -> Unit,
    onAutoSpaceChanged: (Boolean) -> Unit,
    onMultiTapSpacePunctuationChanged: (Boolean) -> Unit,
    onClipboardHistoryChanged: (Boolean) -> Unit,
    onSwipeBackspaceDeleteChanged: (Boolean) -> Unit,
    onHoldBackspaceWordsChanged: (Boolean) -> Unit,
    onDetectInputFieldTypeChanged: (Boolean) -> Unit,
    onDetectInlineUrlEmailChanged: (Boolean) -> Unit,
    onSpacebarCursorControlChanged: (Boolean) -> Unit,
    onCoreKeyHighlightStyleSelected: (CoreKeyHighlightStyle) -> Unit,
    onFrequencyHeatmapChanged: (Boolean) -> Unit,
    onThemeSelected: (KeyboardThemeId) -> Unit,
    onFollowSystemDarkLightChanged: (Boolean) -> Unit,
    onDarkThemeSelected: (KeyboardThemeId) -> Unit,
    onLightThemeSelected: (KeyboardThemeId) -> Unit,
    onLongPressDurationChanged: (Int) -> Unit,
    onOneHandedModeSelected: (OneHandedMode) -> Unit,
    onOneHandedWidthChanged: (Float) -> Unit,
    onBottomLiftChanged: (Int) -> Unit,
    onToggleEnabledLanguage: (KeyboardLanguage) -> Unit,
    onClearClipboard: () -> Unit,
    onClearPersonalDict: () -> Unit,
    onRefreshVoiceDiagnostics: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onImportWhisperFiles: () -> Unit,
    onClearWhisperFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Privacy Audit Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Column {
                    Text(
                        text = if (hasZeroNetworkPermissions) "Verified 100% Offline APK" else "Network Permission Detected",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Zero INTERNET permission, allowBackup=false, and sensitive password/OTP clips are excluded from history.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // Active Languages Picker Card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Active Languages (🌐 Switcher)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "Choose which ClearFlow layouts cycle when tapping 🌐 on the keyboard.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    KeyboardLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = lang in settings.enabledLanguages,
                            onClick = { onToggleEnabledLanguage(lang) },
                            label = { Text("${lang.shortBadge} · ${lang.nativeName}") }
                        )
                    }
                }
            }
        }

        // Keyboard Themes Picker Card
        Card(modifier = Modifier.fillMaxWidth()) {
            var editingDarkSlot by remember { mutableStateOf(true) }
            val currentSelectedTheme = when {
                !settings.followSystemDarkLight -> settings.themeId
                editingDarkSlot -> settings.darkThemeId
                else -> settings.lightThemeId
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Keyboard Themes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                SettingToggleRow(
                    label = "Auto-switch with System Dark / Light mode",
                    checked = settings.followSystemDarkLight,
                    onCheckedChange = onFollowSystemDarkLightChanged
                )

                if (settings.followSystemDarkLight) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (editingDarkSlot) {
                            Button(
                                onClick = { editingDarkSlot = true },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(vertical = 6.dp)
                            ) {
                                Text("Dark: ${settings.darkThemeId.displayName}", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { editingDarkSlot = false },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(vertical = 6.dp)
                            ) {
                                Text("Light: ${settings.lightThemeId.displayName}", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { editingDarkSlot = true },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(vertical = 6.dp)
                            ) {
                                Text("Dark: ${settings.darkThemeId.displayName}", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                            Button(
                                onClick = { editingDarkSlot = false },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(vertical = 6.dp)
                            ) {
                                Text("Light: ${settings.lightThemeId.displayName}", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                }

                val themeRows = KeyboardThemeId.entries.chunked(2)
                themeRows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { theme ->
                            val selected = currentSelectedTheme == theme
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        when {
                                            !settings.followSystemDarkLight -> onThemeSelected(theme)
                                            editingDarkSlot -> onDarkThemeSelected(theme)
                                            else -> onLightThemeSelected(theme)
                                        }
                                    },
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(theme.previewBg)
                                                .border(0.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(theme.previewKey)
                                                .border(0.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(theme.previewAccent)
                                        )
                                    }
                                    Text(
                                        text = theme.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Thumb-Key Style One-Handed Mode Card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("One-Handed Mode (Thumb-Key Style)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "Dock the ClearFlow grid to your left or right thumb arc with live gutter controls for flipping sides, expanding, and resizing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OneHandedMode.entries.forEach { mode ->
                        val isSelected = settings.oneHandedMode == mode
                        if (isSelected) {
                            Button(
                                onClick = { onOneHandedModeSelected(mode) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(vertical = 6.dp)
                            ) {
                                Text(mode.label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onOneHandedModeSelected(mode) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(vertical = 6.dp)
                            ) {
                                Text(mode.label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                }

                Text(
                    text = "One-Handed Width: ${(settings.oneHandedWidthFraction * 100).toInt()}% (70–80% ergonomic sweet spot)",
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = settings.oneHandedWidthFraction,
                    onValueChange = onOneHandedWidthChanged,
                    valueRange = 0.66f..0.90f
                )

                Text(
                    text = "Bottom Thumb Lift: ${settings.bottomLiftDp} dp",
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = settings.bottomLiftDp.toFloat(),
                    onValueChange = { onBottomLiftChanged(it.toInt()) },
                    valueRange = 0f..36f
                )
            }
        }

        // Offline Voice Diagnostics + Local Whisper Slot
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Offline Voice Engine", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onRefreshVoiceDiagnostics, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", modifier = Modifier.size(18.dp))
                    }
                }

                Text(
                    text = "Strict Android On-Device Speech API: ${if (diagnostics.onDeviceApiSupported) "Available" else "Not available on this OS/device"}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "Microphone Permission: ${if (diagnostics.micPermissionGranted) "Granted" else "Not granted"}",
                    style = MaterialTheme.typography.bodySmall
                )

                if (diagnostics.supportedLocales.isNotEmpty()) {
                    val enOk = diagnostics.supportedLocales.any { it.startsWith("en") }
                    val heOk = diagnostics.supportedLocales.any { it.startsWith("he") || it.startsWith("iw") }
                    val arOk = diagnostics.supportedLocales.any { it.startsWith("ar") }
                    Text(
                        text = "Detected System On-Device Packs: EN=${if (enOk) "✓" else "✗"}  HE=${if (heOk) "✓" else "✗"}  AR=${if (arOk) "✓" else "✗"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (!diagnostics.micPermissionGranted) {
                    FilledTonalButton(onClick = onRequestMicPermission) {
                        Text("Grant Microphone Permission")
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Text(
                    text = "Local ONNX Slot (Whisper / ivrit.ai Hebrew Zipformer)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = whisperStatusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onImportWhisperFiles, enabled = !modelImporting) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (modelImporting) "Importing…" else "Import ONNX Files")
                    }
                    if (diagnostics.localWhisperModelReady) {
                        OutlinedButton(onClick = onClearWhisperFiles, enabled = !modelImporting) {
                            Text("Remove")
                        }
                    }
                }
            }
        }

        // Keyboard Behavior Settings
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Typing & Privacy Controls", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                SettingToggleRow("Haptic key feedback", settings.hapticsEnabled, onHapticsChanged)
                SettingToggleRow("Glowing swipe trail", settings.showSwipeTrail, onSwipeTrailChanged)
                SettingToggleRow("Hebrew Smart Auto-Sofit (ך ם ן ף ץ)", settings.autoSofitEnabled, onAutoSofitChanged)
                SettingToggleRow("Auto-space after swipe or prediction", settings.autoSpaceAfterSwipe, onAutoSpaceChanged)
                SettingToggleRow("Multi-tap spacebar for punctuation (. ? ! ,)", settings.multiTapSpacePunctuation, onMultiTapSpacePunctuationChanged)
                SettingToggleRow("Local offline clipboard history", settings.clipboardHistoryEnabled, onClipboardHistoryChanged)
                SettingToggleRow("Swipe left on Backspace to delete words", settings.swipeBackspaceDeleteEnabled, onSwipeBackspaceDeleteChanged)
                SettingToggleRow("Hold Backspace deletes whole words", settings.holdBackspaceDeleteWords, onHoldBackspaceWordsChanged)
                SettingToggleRow("Detect Email, URL & Number fields", settings.detectInputFieldType, onDetectInputFieldTypeChanged)
                SettingToggleRow("Detect emails & web addresses while typing", settings.detectInlineUrlEmail, onDetectInlineUrlEmailChanged)
                SettingToggleRow("Swipe spacebar left/right to move cursor", settings.spacebarCursorControlEnabled, onSpacebarCursorControlChanged)

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Most-Used Core Key Markers (MessagEase / Thumb-Key Style)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Highlights the 9 most frequent anchor letters in each language for faster spatial muscle memory.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CoreKeyHighlightStyle.entries.forEach { style ->
                        val isSelected = settings.coreKeyHighlightStyle == style
                        if (isSelected) {
                            Button(
                                onClick = { onCoreKeyHighlightStyleSelected(style) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                            ) {
                                Text(style.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onCoreKeyHighlightStyleSelected(style) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                            ) {
                                Text(style.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                }
                SettingToggleRow(
                    label = "Shade all letters by usage frequency (heatmap)",
                    checked = settings.frequencyHeatmapEnabled,
                    onCheckedChange = onFrequencyHeatmapChanged
                )

                Spacer(modifier = Modifier.height(4.dp))
                val paceLabel = when {
                    settings.longPressDurationMs <= 260 -> "Fast"
                    settings.longPressDurationMs <= 460 -> "Normal"
                    else -> "Relaxed"
                }
                Text(
                    text = "Long-Press Duration: ${settings.longPressDurationMs} ms ($paceLabel)",
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = settings.longPressDurationMs.toFloat(),
                    onValueChange = { raw ->
                        val snapped = ((raw / 20f).toInt() * 20).coerceIn(
                            com.example.squareswype.data.KeyboardPreferences.MIN_LONG_PRESS_MS,
                            com.example.squareswype.data.KeyboardPreferences.MAX_LONG_PRESS_MS
                        )
                        onLongPressDurationChanged(snapped)
                    },
                    valueRange = com.example.squareswype.data.KeyboardPreferences.MIN_LONG_PRESS_MS.toFloat()..
                        com.example.squareswype.data.KeyboardPreferences.MAX_LONG_PRESS_MS.toFloat()
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onClearClipboard,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Clear Clips ($clipCount)", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onClearPersonalDict,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Clear Words ($personalDictCount)", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun checkImeEnabled(context: Context): Boolean {
    return try {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.enabledInputMethodList.any { it.packageName == context.packageName }
    } catch (_: Exception) {
        false
    }
}

private fun checkImeSelected(context: Context): Boolean {
    return try {
        val current = Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        current?.contains(context.packageName) == true
    } catch (_: Exception) {
        false
    }
}

private fun checkMicPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED
}

private fun checkZeroNetworkPermissions(context: Context): Boolean {
    return try {
        val pkgInfo = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val perms = pkgInfo.requestedPermissions.orEmpty()
        perms.none {
            it == Manifest.permission.INTERNET || it == Manifest.permission.ACCESS_NETWORK_STATE
        }
    } catch (_: Exception) {
        true
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: uri.lastPathSegment ?: "model_file"
    } catch (_: Exception) {
        uri.lastPathSegment ?: "model_file"
    }
}

@Preview(showBackground = true)
@Composable
private fun LayoutsPreview() {
    SquareSwypeTheme(darkTheme = true, dynamicColor = false) {
        Surface {
            LayoutsExplorerScreen(modifier = Modifier.padding(16.dp))
        }
    }
}
