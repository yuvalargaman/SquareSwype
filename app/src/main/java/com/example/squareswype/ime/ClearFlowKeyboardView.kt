package com.example.squareswype.ime

import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.squareswype.clipboard.ClipboardClip
import com.example.squareswype.data.ClearFlowLayouts
import com.example.squareswype.data.CoreKeyHighlightStyle
import com.example.squareswype.data.InputFieldContext
import com.example.squareswype.data.KeySpec
import com.example.squareswype.data.KeyType
import com.example.squareswype.data.KeyboardLanguage
import com.example.squareswype.data.KeyboardLayer
import com.example.squareswype.data.KeyboardSettings
import com.example.squareswype.data.OneHandedMode
import com.example.squareswype.engine.TracePoint
import com.example.squareswype.ui.theme.KeyboardColorPalette
import com.example.squareswype.ui.theme.KeyboardThemeId
import com.example.squareswype.ui.theme.SquareSwypeTheme
import com.example.squareswype.ui.theme.keyboardPaletteFor
import com.example.squareswype.voice.VoiceUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

private val KEYBOARD_GRID_HEIGHT = 286.dp
private val TOOLBAR_HEIGHT = 40.dp

@Composable
fun ClearFlowKeyboardRoot(
    uiState: KeyboardUiState,
    clips: List<ClipboardClip>,
    sensitiveClipSkipped: Boolean,
    voiceState: VoiceUiState,
    onKeyTap: (KeySpec) -> Unit,
    onBackspaceHoldTick: () -> Unit = {},
    onBeginBackspaceSwipe: () -> Unit = {},
    onUpdateBackspaceSwipeSteps: (Int) -> Unit = {},
    onFinishBackspaceSwipe: () -> Unit = {},
    onUndoSwipeDelete: () -> Unit = {},
    onLongPressVariant: (String) -> Unit,
    onSwipeFinished: (List<TracePoint>, Map<Char, Pair<Float, Float>>) -> Unit,
    onCandidateTapped: (String) -> Unit,
    onContextSuggestionTapped: (String) -> Unit = {},
    onAddWordToDictionary: (String) -> Unit = {},
    onBeginSpacebarCursorScrub: () -> Unit = {},
    onMoveSpacebarCursorStep: (Int) -> Unit = {},
    onFinishSpacebarCursorScrub: () -> Unit = {},
    onNavigateCursor: (CursorDirection) -> Unit = {},
    onToggleCursorSelect: () -> Unit = {},
    onSelectLanguage: (KeyboardLanguage) -> Unit,
    onCycleLanguage: () -> Unit,
    onToggleOneHanded: () -> Unit = {},
    onFlipOneHandedSide: () -> Unit = {},
    onExpandFullWidth: () -> Unit = {},
    onAdjustOneHandedWidth: (Float) -> Unit = {},
    onSwitchPanel: (KeyboardPanelMode) -> Unit,
    onSwitchToAlpha: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onPasteDirect: () -> Unit,
    onSelectAll: () -> Unit,
    onSelectNone: () -> Unit = {},
    onPasteClip: (ClipboardClip) -> Unit,
    onTogglePinClip: (String) -> Unit,
    onDeleteClip: (String) -> Unit,
    onClearUnpinnedClips: () -> Unit,
    onStartVoice: (KeyboardLanguage) -> Unit,
    onStopVoice: () -> Unit,
    onVoiceDeleteWord: () -> Unit,
    onVoiceCommitText: (String) -> Unit,
    onVoiceEnter: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenKeyboardSettings: () -> Unit = onOpenAppSettings,
    modifier: Modifier = Modifier
) {
    val resolvedThemeId = uiState.settings.resolveTheme(isSystemInDarkTheme())
    val palette = keyboardPaletteFor(resolvedThemeId)
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val effectiveOneHanded = if (isLandscape) OneHandedMode.OFF else uiState.settings.oneHandedMode
    var toolsExpanded by remember { mutableStateOf(false) }
    val animatedWidthFraction by animateFloatAsState(
        targetValue = if (effectiveOneHanded == OneHandedMode.OFF) 1f else uiState.settings.oneHandedWidthFraction,
        label = "oneHandedWidth"
    )

    // Keep keyboard geometry strictly LTR so ClearFlow spatial coordinates never mirror unexpectedly
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            color = if (effectiveOneHanded == OneHandedMode.OFF) palette.background else palette.gutterBackground
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = uiState.settings.bottomLiftDp.dp)
                    .height(TOOLBAR_HEIGHT + KEYBOARD_GRID_HEIGHT + 12.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                if (effectiveOneHanded == OneHandedMode.RIGHT) {
                    OneHandedGutterControls(
                        dockedMode = OneHandedMode.RIGHT,
                        palette = palette,
                        onFlipSide = onFlipOneHandedSide,
                        onExpandFullWidth = onExpandFullWidth,
                        onAdjustWidth = onAdjustOneHandedWidth,
                        modifier = Modifier
                            .weight((1f - animatedWidthFraction).coerceAtLeast(0.08f))
                            .fillMaxHeight()
                    )
                }

                // Active Keyboard Container (full width or docked left/right)
                Column(
                    modifier = Modifier
                        .weight(animatedWidthFraction.coerceIn(0.60f, 1f))
                        .fillMaxHeight()
                        .clip(
                            if (effectiveOneHanded == OneHandedMode.OFF) RoundedCornerShape(0.dp)
                            else RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
                        )
                        .background(palette.background)
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    KeyboardTopToolbar(
                        uiState = uiState,
                        palette = palette,
                        clipCount = clips.size,
                        isVoiceListening = voiceState is VoiceUiState.Listening,
                        isOneHandedActive = effectiveOneHanded != OneHandedMode.OFF,
                        toolsExpanded = toolsExpanded,
                        onToggleToolsExpanded = { toolsExpanded = !toolsExpanded },
                        onCandidateTapped = { word ->
                            toolsExpanded = false
                            onCandidateTapped(word)
                        },
                        onContextSuggestionTapped = { chip ->
                            toolsExpanded = false
                            onContextSuggestionTapped(chip)
                        },
                        onAddWordToDictionary = { word ->
                            toolsExpanded = false
                            onAddWordToDictionary(word)
                        },
                        onUndoSwipeDelete = onUndoSwipeDelete,
                        onSelectAll = onSelectAll,
                        onSelectNone = onSelectNone,
                        onCopy = onCopy,
                        onCut = onCut,
                        onPasteDirect = onPasteDirect,
                        onOpenSettings = {
                            toolsExpanded = false
                            onOpenKeyboardSettings()
                        },
                        onToggleCursor = {
                            toolsExpanded = false
                            val next = if (uiState.panelMode == KeyboardPanelMode.CURSOR) {
                                KeyboardPanelMode.KEYBOARD
                            } else KeyboardPanelMode.CURSOR
                            onSwitchPanel(next)
                        },
                        onToggleOneHanded = {
                            toolsExpanded = false
                            onToggleOneHanded()
                        },
                        onToggleClipboard = {
                            toolsExpanded = false
                            val next = if (uiState.panelMode == KeyboardPanelMode.CLIPBOARD) {
                                KeyboardPanelMode.KEYBOARD
                            } else KeyboardPanelMode.CLIPBOARD
                            onSwitchPanel(next)
                        },
                        onToggleVoice = {
                            toolsExpanded = false
                            val next = if (uiState.panelMode == KeyboardPanelMode.VOICE) {
                                KeyboardPanelMode.KEYBOARD
                            } else KeyboardPanelMode.VOICE
                            onSwitchPanel(next)
                        }
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    when (uiState.panelMode) {
                        KeyboardPanelMode.KEYBOARD -> ClearFlowKeyGrid(
                            uiState = uiState,
                            palette = palette,
                            isCompactWidth = effectiveOneHanded != OneHandedMode.OFF,
                            onKeyTap = { key ->
                                toolsExpanded = false
                                if (key.id == "abc") onSwitchToAlpha() else onKeyTap(key)
                            },
                            onBackspaceHoldTick = onBackspaceHoldTick,
                            onBeginBackspaceSwipe = onBeginBackspaceSwipe,
                            onUpdateBackspaceSwipeSteps = onUpdateBackspaceSwipeSteps,
                            onFinishBackspaceSwipe = onFinishBackspaceSwipe,
                            onBeginSpacebarCursorScrub = {
                                toolsExpanded = false
                                onBeginSpacebarCursorScrub()
                            },
                            onMoveSpacebarCursorStep = onMoveSpacebarCursorStep,
                            onFinishSpacebarCursorScrub = onFinishSpacebarCursorScrub,
                            onLongPressVariant = { text ->
                                toolsExpanded = false
                                onLongPressVariant(text)
                            },
                            onSwipeFinished = { trace, centers ->
                                toolsExpanded = false
                                onSwipeFinished(trace, centers)
                            },
                            onCycleLanguage = onCycleLanguage
                        )

                        KeyboardPanelMode.CLIPBOARD -> ClipboardPanel(
                            clips = clips,
                            sensitiveClipSkipped = sensitiveClipSkipped,
                            palette = palette,
                            onPasteClip = onPasteClip,
                            onTogglePin = onTogglePinClip,
                            onDeleteClip = onDeleteClip,
                            onClearUnpinned = onClearUnpinnedClips,
                            onCopy = onCopy,
                            onCut = onCut,
                            onPasteDirect = onPasteDirect,
                            onSelectAll = onSelectAll,
                            onSelectNone = onSelectNone,
                            onBackToKeyboard = { onSwitchPanel(KeyboardPanelMode.KEYBOARD) }
                        )

                        KeyboardPanelMode.VOICE -> VoiceDictationPanel(
                            activeLanguage = uiState.language,
                            voiceState = voiceState,
                            palette = palette,
                            onSelectLanguage = onSelectLanguage,
                            onStartVoice = { onStartVoice(uiState.language) },
                            onStopVoice = onStopVoice,
                            onDeleteWord = onVoiceDeleteWord,
                            onCommitText = onVoiceCommitText,
                            onEnter = onVoiceEnter,
                            onOpenSettings = onOpenAppSettings,
                            onBackToKeyboard = { onSwitchPanel(KeyboardPanelMode.KEYBOARD) }
                        )

                        KeyboardPanelMode.CURSOR -> CursorNavigationPanel(
                            selectMode = uiState.cursorSelectMode,
                            palette = palette,
                            isCompactWidth = effectiveOneHanded != OneHandedMode.OFF,
                            onNavigate = onNavigateCursor,
                            onToggleSelect = onToggleCursorSelect,
                            onSelectAll = onSelectAll,
                            onSelectNone = onSelectNone,
                            onCopy = onCopy,
                            onCut = onCut,
                            onPasteDirect = onPasteDirect,
                            onBackspace = {
                                onKeyTap(KeySpec("bksp", "⌫", KeyType.BACKSPACE))
                            },
                            onBackToKeyboard = { onSwitchPanel(KeyboardPanelMode.KEYBOARD) }
                        )
                    }
                }

                if (effectiveOneHanded == OneHandedMode.LEFT) {
                    OneHandedGutterControls(
                        dockedMode = OneHandedMode.LEFT,
                        palette = palette,
                        onFlipSide = onFlipOneHandedSide,
                        onExpandFullWidth = onExpandFullWidth,
                        onAdjustWidth = onAdjustOneHandedWidth,
                        modifier = Modifier
                            .weight((1f - animatedWidthFraction).coerceAtLeast(0.08f))
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun OneHandedGutterControls(
    dockedMode: OneHandedMode,
    palette: KeyboardColorPalette,
    onFlipSide: () -> Unit,
    onExpandFullWidth: () -> Unit,
    onAdjustWidth: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        GutterActionButton(
            icon = Icons.Default.OpenInFull,
            contentDescription = "Expand to Full Width",
            palette = palette,
            onClick = onExpandFullWidth
        )
        GutterActionButton(
            icon = if (dockedMode == OneHandedMode.RIGHT) {
                Icons.AutoMirrored.Filled.KeyboardArrowLeft
            } else {
                Icons.AutoMirrored.Filled.KeyboardArrowRight
            },
            contentDescription = "Switch Hand Side",
            palette = palette,
            highlighted = true,
            onClick = onFlipSide
        )
        // Quick Thumb-Key-style live width nudge buttons
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GutterActionButton(
                icon = Icons.Default.Add,
                contentDescription = "Wider Keyboard",
                palette = palette,
                sizeDp = 32,
                onClick = { onAdjustWidth(+0.04f) }
            )
            GutterActionButton(
                icon = Icons.Default.Remove,
                contentDescription = "Narrower Keyboard",
                palette = palette,
                sizeDp = 32,
                onClick = { onAdjustWidth(-0.04f) }
            )
        }
    }
}

@Composable
private fun GutterActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    palette: KeyboardColorPalette,
    highlighted: Boolean = false,
    sizeDp: Int = 38,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(if (highlighted) palette.accentContainer else palette.funcKeySurface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size((sizeDp * 0.52f).dp),
            tint = if (highlighted) palette.onAccentContainer else palette.funcKeyText
        )
    }
}

@Composable
private fun KeyboardTopToolbar(
    uiState: KeyboardUiState,
    palette: KeyboardColorPalette,
    clipCount: Int,
    isVoiceListening: Boolean,
    isOneHandedActive: Boolean,
    toolsExpanded: Boolean,
    onToggleToolsExpanded: () -> Unit,
    onCandidateTapped: (String) -> Unit,
    onContextSuggestionTapped: (String) -> Unit,
    onAddWordToDictionary: (String) -> Unit,
    onUndoSwipeDelete: () -> Unit,
    onSelectAll: () -> Unit,
    onSelectNone: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onPasteDirect: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleCursor: () -> Unit,
    onToggleOneHanded: () -> Unit,
    onToggleClipboard: () -> Unit,
    onToggleVoice: () -> Unit
) {
    val actionBtnSize = if (isOneHandedActive) 31.dp else 34.dp
    val cursorActive = uiState.panelMode == KeyboardPanelMode.CURSOR
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(TOOLBAR_HEIGHT)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Left: Expandable Tools drawer toggle (keeps the top bar clean & spacious!)
        Box(
            modifier = Modifier
                .size(actionBtnSize)
                .clip(RoundedCornerShape(10.dp))
                .background(if (toolsExpanded || cursorActive) palette.accentContainer else palette.funcKeySurface)
                .clickable(onClick = onToggleToolsExpanded),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (toolsExpanded) Icons.Default.Close else Icons.Default.Apps,
                contentDescription = if (toolsExpanded) "Close Tools" else "Tools & Settings",
                modifier = Modifier.size(17.dp),
                tint = if (toolsExpanded || cursorActive) palette.onAccentContainer else palette.funcKeyText
            )
        }

        // Spacious Center Strip: Tools Menu, Candidates, Undo, Cursor Scrub, Email/URL Chips, or Quick Edit Bar
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
        ) {
            when {
                toolsExpanded -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QuickToolChip(
                            icon = Icons.Default.OpenWith,
                            label = "Arrows",
                            palette = palette,
                            highlighted = cursorActive,
                            onClick = onToggleCursor
                        )
                        QuickToolChip(
                            icon = Icons.Default.ViewSidebar,
                            label = "1-Hand",
                            palette = palette,
                            highlighted = isOneHandedActive,
                            onClick = onToggleOneHanded
                        )
                        QuickToolChip(
                            icon = Icons.Default.Settings,
                            label = "Settings",
                            palette = palette,
                            onClick = onOpenSettings
                        )
                        QuickToolChip(Icons.Default.SelectAll, "All", palette, onClick = onSelectAll)
                        QuickToolChip(Icons.Default.Deselect, "None", palette, onClick = onSelectNone)
                        QuickToolChip(Icons.Default.ContentCopy, "Copy", palette, onClick = onCopy)
                        QuickToolChip(Icons.Default.ContentCut, "Cut", palette, onClick = onCut)
                        QuickToolChip(Icons.Default.ContentPaste, "Paste", palette, onClick = onPasteDirect)
                    }
                }

                uiState.addableWord != null || uiState.candidates.isNotEmpty() -> {
                    uiState.addableWord?.let { newWord ->
                        Surface(
                            modifier = Modifier
                                .weight(1.25f, fill = false)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onAddWordToDictionary(newWord) },
                            color = palette.accentContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add to dictionary",
                                    modifier = Modifier.size(13.dp),
                                    tint = palette.onAccentContainer
                                )
                                Text(
                                    text = newWord,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.onAccentContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    val maxSuggestions = if (uiState.addableWord != null) 2 else 3
                    uiState.candidates.take(maxSuggestions).forEachIndexed { idx, candidate ->
                        val isPrimary = idx == 0 && uiState.addableWord == null
                        Surface(
                            modifier = Modifier
                                .weight(if (isPrimary) 1.35f else 1f, fill = false)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onCandidateTapped(candidate) },
                            color = if (isPrimary) palette.accentContainer else palette.funcKeySurface,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = candidate,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isPrimary) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isPrimary) palette.onAccentContainer else palette.keyText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                !uiState.undoDeletedText.isNullOrEmpty() -> {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onUndoSwipeDelete),
                        color = palette.dangerContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo delete",
                                modifier = Modifier.size(14.dp),
                                tint = palette.onDangerContainer
                            )
                            Text(
                                text = "Undo",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onDangerContainer
                            )
                        }
                    }
                }

                uiState.isSpacebarScrubbing -> {
                    Surface(
                        color = palette.accentContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "◀  Slide Spacebar: Move Cursor  ▶",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onAccentContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                uiState.contextSuggestions.isNotEmpty() -> {
                    val isEmail = uiState.activeInputContext == InputFieldContext.EMAIL
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isEmail) Icons.Default.AlternateEmail else Icons.Default.Public,
                            contentDescription = uiState.activeInputContext.label,
                            modifier = Modifier.size(15.dp),
                            tint = palette.accent
                        )
                        uiState.contextSuggestions.forEachIndexed { idx, chip ->
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { onContextSuggestionTapped(chip) },
                                color = if (idx == 0) palette.accentContainer else palette.funcKeySurface,
                                shape = RoundedCornerShape(9.dp)
                            ) {
                                Text(
                                    text = chip,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (idx == 0) palette.onAccentContainer else palette.keyText,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                !uiState.statusNotice.isNullOrEmpty() -> {
                    Text(
                        text = uiState.statusNotice,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                else -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                    ) {
                        QuickToolChip(Icons.Default.SelectAll, "All", palette, compact = true, onClick = onSelectAll)
                        QuickToolChip(Icons.Default.Deselect, "None", palette, compact = true, onClick = onSelectNone)
                        QuickToolChip(Icons.Default.ContentCopy, "Copy", palette, compact = true, onClick = onCopy)
                        QuickToolChip(Icons.Default.ContentPaste, "Paste", palette, compact = true, onClick = onPasteDirect)
                    }
                }
            }
        }

        // Right: Only the 2 primary panels (Clipboard & Offline Voice) so the top bar stays uncluttered
        val clipActive = uiState.panelMode == KeyboardPanelMode.CLIPBOARD
        Box(
            modifier = Modifier
                .size(actionBtnSize)
                .clip(RoundedCornerShape(10.dp))
                .background(if (clipActive) palette.accentContainer else palette.funcKeySurface)
                .clickable(onClick = onToggleClipboard),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.ContentPaste,
                contentDescription = "Clipboard",
                modifier = Modifier.size(17.dp),
                tint = if (clipActive) palette.onAccentContainer else palette.funcKeyText
            )
            if (clipCount > 0 && !clipActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(palette.accent)
                )
            }
        }

        val voiceActive = uiState.panelMode == KeyboardPanelMode.VOICE || isVoiceListening
        Box(
            modifier = Modifier
                .size(actionBtnSize)
                .clip(RoundedCornerShape(10.dp))
                .background(if (voiceActive) palette.dangerContainer else palette.funcKeySurface)
                .clickable(onClick = onToggleVoice),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Mic,
                contentDescription = "Offline Voice",
                modifier = Modifier.size(17.dp),
                tint = if (voiceActive) palette.onDangerContainer else palette.funcKeyText
            )
        }
    }
}

@Composable
private fun QuickToolChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    palette: KeyboardColorPalette,
    highlighted: Boolean = false,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (highlighted) palette.accentContainer else palette.funcKeySurface)
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 6.dp else 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(if (compact) 12.dp else 13.dp),
            tint = if (highlighted) palette.onAccentContainer else palette.funcKeyText
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
            color = if (highlighted) palette.onAccentContainer else palette.funcKeyText,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ClearFlowKeyGrid(
    uiState: KeyboardUiState,
    palette: KeyboardColorPalette,
    isCompactWidth: Boolean,
    onKeyTap: (KeySpec) -> Unit,
    onBackspaceHoldTick: () -> Unit,
    onBeginBackspaceSwipe: () -> Unit,
    onUpdateBackspaceSwipeSteps: (Int) -> Unit,
    onFinishBackspaceSwipe: () -> Unit,
    onBeginSpacebarCursorScrub: () -> Unit,
    onMoveSpacebarCursorStep: (Int) -> Unit,
    onFinishSpacebarCursorScrub: () -> Unit,
    onLongPressVariant: (String) -> Unit,
    onSwipeFinished: (List<TracePoint>, Map<Char, Pair<Float, Float>>) -> Unit,
    onCycleLanguage: () -> Unit
) {
    val rows = remember(uiState.language, uiState.layer, uiState.activeInputContext) {
        val baseRows = when (uiState.layer) {
            KeyboardLayer.ALPHA -> ClearFlowLayouts.forLanguage(uiState.language).rows
            KeyboardLayer.SYMBOLS_PRIMARY -> ClearFlowLayouts.symbolsPrimary(uiState.language)
            KeyboardLayer.SYMBOLS_SECONDARY -> ClearFlowLayouts.symbolsSecondary(uiState.language)
        }
        if (uiState.layer == KeyboardLayer.ALPHA &&
            (uiState.activeInputContext == InputFieldContext.EMAIL ||
                uiState.activeInputContext == InputFieldContext.URL)
        ) {
            applyContextualPunctuation(baseRows, uiState.activeInputContext)
        } else {
            baseRows
        }
    }
    val coreLetters = remember(uiState.language, uiState.layer) {
        if (uiState.layer == KeyboardLayer.ALPHA) {
            ClearFlowLayouts.forLanguage(uiState.language).coreLetters
        } else {
            emptySet()
        }
    }
    val letterFrequencies = remember(uiState.language, uiState.layer) {
        if (uiState.layer == KeyboardLayer.ALPHA) {
            ClearFlowLayouts.forLanguage(uiState.language).letterFrequencies
        } else {
            emptyMap()
        }
    }

    val currentUiState by rememberUpdatedState(uiState)
    val currentRows by rememberUpdatedState(rows)
    val currentOnKeyTap by rememberUpdatedState(onKeyTap)
    val currentOnBkspHold by rememberUpdatedState(onBackspaceHoldTick)
    val currentOnBeginBkspSwipe by rememberUpdatedState(onBeginBackspaceSwipe)
    val currentOnUpdateBkspSteps by rememberUpdatedState(onUpdateBackspaceSwipeSteps)
    val currentOnFinishBkspSwipe by rememberUpdatedState(onFinishBackspaceSwipe)
    val currentOnBeginSpaceScrub by rememberUpdatedState(onBeginSpacebarCursorScrub)
    val currentOnMoveSpaceStep by rememberUpdatedState(onMoveSpacebarCursorStep)
    val currentOnFinishSpaceScrub by rememberUpdatedState(onFinishSpacebarCursorScrub)
    val currentOnLongPress by rememberUpdatedState(onLongPressVariant)
    val currentOnSwipeFinished by rememberUpdatedState(onSwipeFinished)
    val currentOnCycleLanguage by rememberUpdatedState(onCycleLanguage)

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeSlopPx = with(density) { 18.dp.toPx() }
    val bkspWordStepPx = with(density) { if (isCompactWidth) 24.dp.toPx() else 30.dp.toPx() }
    val spacebarSlopPx = with(density) { 14.dp.toPx() }
    val spacebarStepPx = with(density) { if (isCompactWidth) 12.dp.toPx() else 15.dp.toPx() }

    val layoutKey = Pair(
        Pair(uiState.language, uiState.layer),
        Pair(uiState.settings.oneHandedMode, (uiState.settings.oneHandedWidthFraction * 100).toInt())
    )
    var gridOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var gridSize by remember { mutableStateOf(IntSize.Zero) }
    val keyRects = remember(layoutKey) { mutableStateMapOf<String, Rect>() }
    val keyLookup = remember(rows) { rows.flatten().associateBy { it.id } }

    var pressedKeyId by remember { mutableStateOf<String?>(null) }
    var popupKey by remember { mutableStateOf<KeySpec?>(null) }
    var popupSelectedIndex by remember { mutableIntStateOf(0) }
    val swipePath = remember { mutableStateListOf<Offset>() }
    var isSwiping by remember { mutableStateOf(false) }
    var isBackspaceSwiping by remember { mutableStateOf(false) }
    var isSpacebarScrubbing by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(KEYBOARD_GRID_HEIGHT)
            .onGloballyPositioned { coords ->
                gridOriginInRoot = coords.positionInRoot()
                gridSize = coords.size
            }
            .pointerInput(layoutKey) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    val hitEntry = keyRects.entries.firstOrNull { (_, rect) -> rect.contains(downPos) }
                    val latestKeyLookup = currentRows.flatten().associateBy { it.id }
                    val hitKey = hitEntry?.key?.let { latestKeyLookup[it] }

                    pressedKeyId = hitKey?.id
                    popupKey = null
                    popupSelectedIndex = 0
                    swipePath.clear()
                    isSwiping = false
                    isBackspaceSwiping = false
                    isSpacebarScrubbing = false
                    var spacebarAccumulatedSteps = 0
                    var spacebarLongPressFired = false
                    var bkspHoldFired = false

                    val canSwipe = currentUiState.layer == KeyboardLayer.ALPHA &&
                        hitKey?.type == KeyType.CHARACTER
                    val canBkspSwipe = hitKey?.type == KeyType.BACKSPACE &&
                        currentUiState.settings.swipeBackspaceDeleteEnabled
                    val canSpaceScrub = hitKey?.type == KeyType.SPACE &&
                        currentUiState.settings.spacebarCursorControlEnabled

                    if (canSwipe) {
                        swipePath.add(downPos)
                    }

                    var longPressJob: Job? = null
                    var repeatBkspJob: Job? = null

                    val longPressMs = currentUiState.settings.longPressDurationMs.toLong()
                    if (hitKey != null && hitKey.longPressOptions.isNotEmpty()) {
                        longPressJob = scope.launch {
                            delay(longPressMs)
                            if (!isSwiping) {
                                popupKey = hitKey
                                popupSelectedIndex = 0
                            }
                        }
                    } else if (hitKey?.type == KeyType.BACKSPACE) {
                        repeatBkspJob = scope.launch {
                            delay(longPressMs)
                            val interval = if (currentUiState.settings.holdBackspaceDeleteWords) 220L else 75L
                            while (!isBackspaceSwiping) {
                                bkspHoldFired = true
                                currentOnBkspHold()
                                delay(interval)
                            }
                        }
                    } else if (hitKey?.type == KeyType.SPACE) {
                        longPressJob = scope.launch {
                            delay(longPressMs + 80L)
                            if (!isSwiping && !isSpacebarScrubbing) {
                                spacebarLongPressFired = true
                                currentOnCycleLanguage()
                            }
                        }
                    }

                    var lastPos = downPos
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        lastPos = change.position

                        if (!change.pressed) {
                            longPressJob?.cancel()
                            repeatBkspJob?.cancel()

                            val activePopup = popupKey
                            when {
                                isSpacebarScrubbing -> {
                                    currentOnFinishSpaceScrub()
                                }

                                spacebarLongPressFired -> {
                                    // Language already cycled via long-press on spacebar
                                }

                                isBackspaceSwiping -> {
                                    currentOnFinishBkspSwipe()
                                }

                                bkspHoldFired -> {
                                    // Already deleted via hold repeat
                                }

                                activePopup != null -> {
                                    val chosen = activePopup.longPressOptions.getOrNull(popupSelectedIndex)
                                        ?: activePopup.longPressOptions.first()
                                    currentOnLongPress(chosen)
                                }

                                isSwiping && swipePath.size >= 2 && gridSize.width > 0 && gridSize.height > 0 -> {
                                    val invW = 1f / gridSize.width.toFloat()
                                    val invH = 1f / gridSize.height.toFloat()
                                    val normTrace = swipePath.map { pt ->
                                        TracePoint(
                                            (pt.x * invW).coerceIn(0f, 1f),
                                            (pt.y * invH).coerceIn(0f, 1f)
                                        )
                                    }
                                    val measuredCenters = mutableMapOf<Char, Pair<Float, Float>>()
                                    currentRows.flatten().forEach { k ->
                                        if (k.type == KeyType.CHARACTER && k.label.length == 1) {
                                            keyRects[k.id]?.let { r ->
                                                measuredCenters[k.label[0]] = Pair(
                                                    (r.center.x * invW).coerceIn(0f, 1f),
                                                    (r.center.y * invH).coerceIn(0f, 1f)
                                                )
                                            }
                                        }
                                    }
                                    currentOnSwipeFinished(normTrace, measuredCenters)
                                }

                                hitKey != null -> {
                                    val releaseKey = keyRects.entries
                                        .firstOrNull { (_, rect) -> rect.contains(lastPos) }
                                        ?.key?.let { latestKeyLookup[it] } ?: hitKey
                                    currentOnKeyTap(releaseKey)
                                }
                            }

                            pressedKeyId = null
                            popupKey = null
                            isSwiping = false
                            isBackspaceSwiping = false
                            isSpacebarScrubbing = false
                            swipePath.clear()
                            break
                        }

                        val activePopup = popupKey
                        if (canSpaceScrub) {
                            val dragX = lastPos.x - downPos.x
                            if (!isSpacebarScrubbing && abs(dragX) > spacebarSlopPx) {
                                isSpacebarScrubbing = true
                                longPressJob?.cancel()
                                spacebarAccumulatedSteps = 0
                                currentOnBeginSpaceScrub()
                            }
                            if (isSpacebarScrubbing) {
                                val targetStep = (dragX / spacebarStepPx).toInt()
                                val delta = targetStep - spacebarAccumulatedSteps
                                if (delta != 0) {
                                    spacebarAccumulatedSteps = targetStep
                                    currentOnMoveSpaceStep(delta)
                                }
                            }
                        } else if (canBkspSwipe) {
                            val dragLeftPx = downPos.x - lastPos.x
                            if (!isBackspaceSwiping && dragLeftPx > swipeSlopPx) {
                                isBackspaceSwiping = true
                                repeatBkspJob?.cancel()
                                currentOnBeginBkspSwipe()
                            }
                            if (isBackspaceSwiping) {
                                val steps = if (dragLeftPx <= swipeSlopPx * 0.5f) {
                                    0
                                } else {
                                    1 + ((dragLeftPx - swipeSlopPx).coerceAtLeast(0f) / bkspWordStepPx).toInt()
                                }
                                currentOnUpdateBkspSteps(steps)
                            }
                        } else if (activePopup != null) {
                            val opts = activePopup.longPressOptions
                            if (opts.size > 1) {
                                val deltaX = lastPos.x - downPos.x
                                val stepPx = with(density) { 34.dp.toPx() }
                                val idx = ((deltaX / stepPx).toInt()).coerceIn(0, opts.lastIndex)
                                popupSelectedIndex = idx
                            }
                        } else if (canSwipe) {
                            val distFromDown = hypot(lastPos.x - downPos.x, lastPos.y - downPos.y)
                            if (!isSwiping && distFromDown > swipeSlopPx) {
                                isSwiping = true
                                longPressJob?.cancel()
                            }
                            if (isSwiping) {
                                val prev = swipePath.lastOrNull()
                                if (prev == null || hypot(lastPos.x - prev.x, lastPos.y - prev.y) > 5f) {
                                    swipePath.add(lastPos)
                                }
                                pressedKeyId = keyRects.entries
                                    .firstOrNull { (_, rect) -> rect.contains(lastPos) }
                                    ?.key
                            }
                        }
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 3.dp else 4.dp)
                ) {
                    row.forEach { key ->
                        val lowerChar = if (key.type == KeyType.CHARACTER && key.label.length == 1) {
                            key.label[0].lowercaseChar()
                        } else null
                        val isCoreAnchor = lowerChar != null && lowerChar in coreLetters
                        val freqWeight = if (lowerChar != null) letterFrequencies[lowerChar] ?: 0f else 0f
                        ClearFlowKeyCap(
                            key = key,
                            language = uiState.language,
                            shiftState = uiState.shiftState,
                            palette = palette,
                            isCompactWidth = isCompactWidth,
                            isPressed = pressedKeyId == key.id,
                            isErrorHighlight = isBackspaceSwiping && key.type == KeyType.BACKSPACE,
                            isCursorScrubbing = isSpacebarScrubbing && key.type == KeyType.SPACE,
                            spacebarCursorEnabled = uiState.settings.spacebarCursorControlEnabled,
                            isCoreKey = isCoreAnchor,
                            coreHighlightStyle = uiState.settings.coreKeyHighlightStyle,
                            frequencyHeatmapEnabled = uiState.settings.frequencyHeatmapEnabled,
                            letterFrequency = freqWeight,
                            modifier = Modifier
                                .weight(key.weight)
                                .fillMaxHeight()
                                .onGloballyPositioned { coords ->
                                    val pos = coords.positionInRoot() - gridOriginInRoot
                                    val sz = coords.size
                                    keyRects[key.id] = Rect(
                                        left = pos.x,
                                        top = pos.y,
                                        right = pos.x + sz.width,
                                        bottom = pos.y + sz.height
                                    )
                                }
                        )
                    }
                }
            }
        }

        // Smooth glowing themed swipe trail overlay
        if (uiState.settings.showSwipeTrail && isSwiping && swipePath.size >= 2) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val path = Path().apply {
                    moveTo(swipePath.first().x, swipePath.first().y)
                    for (i in 1 until swipePath.size) {
                        val prev = swipePath[i - 1]
                        val curr = swipePath[i]
                        quadraticTo(
                            prev.x,
                            prev.y,
                            (prev.x + curr.x) * 0.5f,
                            (prev.y + curr.y) * 0.5f
                        )
                    }
                    lineTo(swipePath.last().x, swipePath.last().y)
                }
                drawPath(
                    path = path,
                    color = palette.trailEnd.copy(alpha = 0.28f),
                    style = Stroke(width = 22f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = path,
                    brush = Brush.linearGradient(listOf(palette.trailStart, palette.trailEnd)),
                    style = Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }

        // Long-press variant popup bar
        popupKey?.let { activeKey ->
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp),
                shape = RoundedCornerShape(14.dp),
                color = palette.funcKeySurface,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    activeKey.longPressOptions.forEachIndexed { idx, opt ->
                        val highlighted = idx == popupSelectedIndex
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (highlighted) palette.accent else Color.Transparent)
                                .padding(horizontal = 13.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = opt,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (highlighted) palette.onAccent else palette.keyText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClearFlowKeyCap(
    key: KeySpec,
    language: KeyboardLanguage,
    shiftState: ShiftState,
    palette: KeyboardColorPalette,
    isCompactWidth: Boolean,
    isPressed: Boolean,
    isErrorHighlight: Boolean = false,
    isCursorScrubbing: Boolean = false,
    spacebarCursorEnabled: Boolean = true,
    isCoreKey: Boolean = false,
    coreHighlightStyle: CoreKeyHighlightStyle = CoreKeyHighlightStyle.OFF,
    frequencyHeatmapEnabled: Boolean = false,
    letterFrequency: Float = 0f,
    modifier: Modifier = Modifier
) {
    val isChar = key.type == KeyType.CHARACTER
    val isEnter = key.type == KeyType.ENTER
    val isShiftActive = key.type == KeyType.SHIFT && shiftState != ShiftState.OFF
    val showCoreMark = isChar && isCoreKey && !isPressed && !isErrorHighlight &&
        coreHighlightStyle != CoreKeyHighlightStyle.OFF
    val showHeatmap = isChar && frequencyHeatmapEnabled && !isPressed && !isErrorHighlight && letterFrequency > 0.03f
    val heatNorm = if (showHeatmap) {
        ((sqrt(letterFrequency.coerceIn(0f, 1f)) - 0.14f) / 0.86f).coerceIn(0f, 1f)
    } else 0f
    val heatmapSurface = if (showHeatmap) {
        val midTint = lerp(palette.keySurface, palette.accentContainer, heatNorm * 0.85f)
        lerp(midTint, palette.accent, heatNorm * 0.28f)
    } else palette.keySurface

    val containerColor = when {
        isErrorHighlight -> palette.danger
        isCursorScrubbing -> palette.accentContainer
        isPressed -> palette.accent
        isEnter -> palette.accentContainer
        isShiftActive -> palette.accentContainer
        showCoreMark && coreHighlightStyle == CoreKeyHighlightStyle.TINTED -> {
            if (showHeatmap) {
                lerp(heatmapSurface, palette.accentContainer, 0.35f)
            } else {
                lerp(palette.keySurface, palette.accentContainer, 0.44f)
            }
        }
        showHeatmap -> heatmapSurface
        isChar -> palette.keySurface
        key.type == KeyType.SPACE -> palette.spaceSurface
        else -> palette.funcKeySurface
    }

    val contentColor = when {
        isErrorHighlight -> palette.onDanger
        isCursorScrubbing -> palette.onAccentContainer
        isPressed -> palette.onAccent
        isEnter -> palette.onAccentContainer
        isShiftActive -> palette.onAccentContainer
        isChar -> palette.keyText
        else -> palette.funcKeyText
    }

    val coreBorder = when {
        showCoreMark && coreHighlightStyle == CoreKeyHighlightStyle.TINTED ->
            BorderStroke(1.dp, palette.accent.copy(alpha = 0.50f))
        showCoreMark && coreHighlightStyle == CoreKeyHighlightStyle.OUTLINE ->
            BorderStroke(1.35.dp, palette.accent.copy(alpha = 0.72f))
        else -> null
    }

    val displayLabel = if (isChar && language.hasCase && shiftState != ShiftState.OFF) {
        key.label.uppercase()
    } else if (key.type == KeyType.SHIFT && shiftState == ShiftState.CAPS_LOCK) {
        "⇪"
    } else {
        key.label
    }

    val hasNumberHint = !key.numberHint.isNullOrEmpty() && isChar
    val hasHint = !key.hintLabel.isNullOrEmpty() && (isChar || key.type == KeyType.PUNCTUATION)
    val isNumpadDigit = key.id.startsWith("num_")

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(if (isCompactWidth) 8.dp else 10.dp),
        color = containerColor,
        border = coreBorder,
        shadowElevation = if (isChar) 1.dp else 0.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Dedicated TOP-LEFT number hint on main keyboard so 1-0 are ALWAYS clear and unobstructed
            if (hasNumberHint) {
                Text(
                    text = key.numberHint.orEmpty(),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 2.dp, start = if (isCompactWidth) 4.dp else 6.dp),
                    fontSize = if (isCompactWidth) 11.sp else 12.5.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent.copy(alpha = 0.9f)
                )
            }

            // Dedicated TOP-RIGHT alternative character hint (Sofit, Hamza, umlaut, accent, symbol)
            if (hasHint) {
                Text(
                    text = key.hintLabel.orEmpty(),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = if (isCompactWidth) 4.dp else 6.dp),
                    fontSize = if (isCompactWidth) 11.sp else 12.5.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = contentColor.copy(alpha = 0.72f)
                )
            }

            when (key.type) {
                KeyType.BACKSPACE -> Icon(
                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = "Backspace",
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(if (isCompactWidth) 18.dp else 20.dp),
                    tint = contentColor
                )

                KeyType.ENTER -> Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardReturn,
                    contentDescription = "Enter",
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(if (isCompactWidth) 18.dp else 20.dp),
                    tint = contentColor
                )

                KeyType.LANGUAGE -> Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = "Switch Language",
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(if (isCompactWidth) 17.dp else 19.dp),
                    tint = contentColor
                )

                KeyType.SPACE -> Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isCursorScrubbing) {
                        Text(
                            text = "◀  Cursor  ▶",
                            fontSize = if (isCompactWidth) 11.5.sp else 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = contentColor,
                            maxLines = 1
                        )
                    } else {
                        if (spacebarCursorEnabled) {
                            Text(
                                text = "‹",
                                fontSize = 13.sp,
                                color = contentColor.copy(alpha = 0.48f)
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.SpaceBar,
                            contentDescription = "Space",
                            modifier = Modifier.size(15.dp),
                            tint = contentColor.copy(alpha = 0.7f)
                        )
                        if (key.label.length > 1) {
                            Text(
                                text = key.label,
                                fontSize = if (isCompactWidth) 11.sp else 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = contentColor.copy(alpha = 0.85f),
                                maxLines = 1
                            )
                        }
                        if (spacebarCursorEnabled) {
                            Text(
                                text = "›",
                                fontSize = 13.sp,
                                color = contentColor.copy(alpha = 0.48f)
                            )
                        }
                    }
                }

                else -> Text(
                    text = displayLabel,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = if (hasHint || hasNumberHint) 6.dp else 0.dp),
                    fontSize = when {
                        isNumpadDigit -> if (isCompactWidth) 23.sp else 27.sp
                        !isChar && displayLabel.length > 2 -> if (isCompactWidth) 12.sp else 14.sp
                        language == KeyboardLanguage.ARABIC && isChar -> if (isCompactWidth) 20.sp else 24.sp
                        isChar -> if (isCompactWidth) 20.sp else 23.sp
                        else -> if (isCompactWidth) 18.sp else 21.sp
                    },
                    fontWeight = when {
                        isNumpadDigit -> FontWeight.SemiBold
                        showCoreMark -> FontWeight.SemiBold
                        isChar -> FontWeight.Medium
                        else -> FontWeight.SemiBold
                    },
                    color = contentColor
                )
            }
        }
    }
}

@Composable
private fun ClipboardPanel(
    clips: List<ClipboardClip>,
    sensitiveClipSkipped: Boolean,
    palette: KeyboardColorPalette,
    onPasteClip: (ClipboardClip) -> Unit,
    onTogglePin: (String) -> Unit,
    onDeleteClip: (String) -> Unit,
    onClearUnpinned: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onPasteDirect: () -> Unit,
    onSelectAll: () -> Unit,
    onSelectNone: () -> Unit,
    onBackToKeyboard: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(KEYBOARD_GRID_HEIGHT)
            .padding(horizontal = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ClipboardActionPill(Icons.Default.SelectAll, "All", palette, onSelectAll, Modifier.weight(1f))
            ClipboardActionPill(Icons.Default.Deselect, "None", palette, onSelectNone, Modifier.weight(1f))
            ClipboardActionPill(Icons.Default.ContentCopy, "Copy", palette, onCopy, Modifier.weight(1f))
            ClipboardActionPill(Icons.Default.ContentPaste, "Paste", palette, onPasteDirect, Modifier.weight(1f))
            IconButton(
                onClick = onClearUnpinned,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteSweep,
                    contentDescription = "Clear Unpinned",
                    modifier = Modifier.size(18.dp),
                    tint = palette.funcKeyText
                )
            }
            IconButton(
                onClick = onBackToKeyboard,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Keyboard,
                    contentDescription = "Back to Keyboard",
                    modifier = Modifier.size(18.dp),
                    tint = palette.accent
                )
            }
        }

        if (sensitiveClipSkipped) {
            Text(
                text = "Sensitive clip (password/OTP) protected and not saved to history.",
                style = MaterialTheme.typography.labelSmall,
                color = palette.accent,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        if (clips.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                        tint = palette.funcKeyText.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Local Offline Clipboard is Empty",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.keyText
                    )
                    Text(
                        text = "Copied text stays 100% on-device. Tap any clip to paste.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.funcKeyText
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                contentPadding = PaddingValues(bottom = 4.dp)
            ) {
                items(clips, key = { it.id }) { clip ->
                    val borderColor = if (clip.isPinned) palette.accent.copy(alpha = 0.65f) else Color.Transparent
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                            .clickable { onPasteClip(clip) },
                        color = palette.keySurface,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = clip.text,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.keyText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = { onTogglePin(clip.id) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = if (clip.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = if (clip.isPinned) "Unpin" else "Pin",
                                    modifier = Modifier.size(16.dp),
                                    tint = if (clip.isPinned) palette.accent else palette.funcKeyText
                                )
                            }
                            IconButton(
                                onClick = { onDeleteClip(clip.id) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete",
                                    modifier = Modifier.size(16.dp),
                                    tint = palette.funcKeyText
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipboardActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    palette: KeyboardColorPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        color = palette.funcKeySurface,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(13.dp),
                tint = palette.keyText
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.keyText,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun VoiceDictationPanel(
    activeLanguage: KeyboardLanguage,
    voiceState: VoiceUiState,
    palette: KeyboardColorPalette,
    onSelectLanguage: (KeyboardLanguage) -> Unit,
    onStartVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onDeleteWord: () -> Unit,
    onCommitText: (String) -> Unit,
    onEnter: () -> Unit,
    onOpenSettings: () -> Unit,
    onBackToKeyboard: () -> Unit
) {
    val rms = (voiceState as? VoiceUiState.Listening)?.rmsNormalized ?: 0.1f
    val animatedRms by animateFloatAsState(targetValue = rms, label = "voiceRms")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(KEYBOARD_GRID_HEIGHT)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelectLanguage(activeLanguage.next()) }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = palette.accent
                )
                Text(
                    text = "100% Offline Voice • ${activeLanguage.nativeName}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent
                )
            }

            IconButton(onClick = onBackToKeyboard, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close Voice",
                    modifier = Modifier.size(18.dp),
                    tint = palette.funcKeyText
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            when (voiceState) {
                is VoiceUiState.Listening -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.height(36.dp)
                    ) {
                        val weights = listOf(0.45f, 0.75f, 1.0f, 0.85f, 0.6f, 0.9f, 0.5f)
                        weights.forEach { w ->
                            val barH = (8f + 26f * animatedRms * w).dp
                            Box(
                                modifier = Modifier
                                    .width(5.dp)
                                    .height(barH)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(palette.accent)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(palette.dangerContainer)
                            .clickable(onClick = onStopVoice),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Stop Listening",
                            modifier = Modifier.size(28.dp),
                            tint = palette.onDangerContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = voiceState.partialText.ifEmpty { "Listening offline (${activeLanguage.bcp47})… Tap mic to finish" },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.keyText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                is VoiceUiState.Unavailable -> {
                    Icon(
                        imageVector = Icons.Default.MicOff,
                        contentDescription = null,
                        modifier = Modifier.size(30.dp),
                        tint = palette.danger
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = voiceState.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.keyText
                    )
                    Text(
                        text = voiceState.detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.funcKeyText,
                        maxLines = 3,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                    if (voiceState.needsMicPermission) {
                        Button(
                            onClick = onOpenSettings,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                        ) {
                            Text("Grant Mic Permission", style = MaterialTheme.typography.labelMedium)
                        }
                    } else {
                        TextButton(onClick = onStartVoice) {
                            Text("Retry On-Device", color = palette.accent)
                        }
                    }
                }

                is VoiceUiState.Error -> {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(palette.accentContainer)
                            .clickable(onClick = onStartVoice),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Retry Voice",
                            modifier = Modifier.size(26.dp),
                            tint = palette.onAccentContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = voiceState.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.funcKeyText,
                        maxLines = 3,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                }

                VoiceUiState.Idle -> {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(palette.accent)
                            .clickable(onClick = onStartVoice),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Start Offline Voice",
                            modifier = Modifier.size(30.dp),
                            tint = palette.onAccent
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tap microphone to dictate offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.funcKeyText
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VoiceQuickButton("Del Word", palette, onDeleteWord, Modifier.weight(1.2f))
            VoiceQuickButton("Space", palette, { onCommitText(" ") }, Modifier.weight(1f))
            VoiceQuickButton(
                label = if (activeLanguage == KeyboardLanguage.ARABIC) "،" else ",",
                palette = palette,
                onClick = { onCommitText(if (activeLanguage == KeyboardLanguage.ARABIC) "، " else ", ") },
                modifier = Modifier.weight(0.65f)
            )
            VoiceQuickButton(".", palette, { onCommitText(". ") }, Modifier.weight(0.65f))
            Button(
                onClick = onEnter,
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accentContainer,
                    contentColor = palette.onAccentContainer
                )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardReturn,
                    contentDescription = "Send",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun VoiceQuickButton(
    label: String,
    palette: KeyboardColorPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = palette.funcKeySurface,
        shape = RoundedCornerShape(10.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = palette.keyText
            )
        }
    }
}

/**
 * Contextually adapts the alpha-layer bottom punctuation keys when typing an Email or Web URL
 * (either detected from Android EditorInfo or dynamically detected inline while typing).
 */
private fun applyContextualPunctuation(
    rows: List<List<KeySpec>>,
    context: InputFieldContext
): List<List<KeySpec>> {
    return rows.map { row ->
        row.map { key ->
            when {
                key.type == KeyType.PUNCTUATION && (key.id == "comma" || key.label == "," || key.label == "،") -> {
                    when (context) {
                        InputFieldContext.EMAIL -> key.copy(
                            label = "@",
                            hintLabel = ",",
                            longPressOptions = listOf(",", "_", "-", "+")
                        )
                        InputFieldContext.URL -> key.copy(
                            label = "/",
                            hintLabel = ":",
                            longPressOptions = listOf(":", "https://", "www.", ",", "-")
                        )
                        else -> key
                    }
                }

                key.type == KeyType.PUNCTUATION && (key.id == "period" || key.label == ".") -> {
                    when (context) {
                        InputFieldContext.EMAIL -> key.copy(
                            hintLabel = ".com",
                            longPressOptions = listOf(".com", ".co.il", ".org", ".net", "@gmail.com")
                        )
                        InputFieldContext.URL -> key.copy(
                            hintLabel = ".com",
                            longPressOptions = listOf(".com", ".co.il", ".org", ".io", ".net")
                        )
                        else -> key
                    }
                }

                else -> key
            }
        }
    }
}

/**
 * Dedicated Text Cursor Navigation & Selection Panel with press-and-hold directional arrows,
 * line/word jumps, Select toggle, and quick Copy/Cut/Paste/Delete actions.
 */
@Composable
private fun CursorNavigationPanel(
    selectMode: Boolean,
    palette: KeyboardColorPalette,
    isCompactWidth: Boolean,
    onNavigate: (CursorDirection) -> Unit,
    onToggleSelect: () -> Unit,
    onSelectAll: () -> Unit,
    onSelectNone: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onPasteDirect: () -> Unit,
    onBackspace: () -> Unit,
    onBackToKeyboard: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(KEYBOARD_GRID_HEIGHT)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Upper 3-row Navigation D-Pad + Side Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Left Column: Start of line, Prev Word, Select All
            Column(
                modifier = Modifier
                    .weight(0.85f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RepeatableCursorButton(
                    palette = palette,
                    isAccent = false,
                    onStep = { onNavigate(CursorDirection.LINE_START) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Text(
                        text = if (isCompactWidth) "⇤" else "⇤ Start",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.funcKeyText
                    )
                }
                RepeatableCursorButton(
                    palette = palette,
                    isAccent = false,
                    onStep = { onNavigate(CursorDirection.WORD_LEFT) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Text(
                        text = if (isCompactWidth) "⇠ W" else "⇠ Word",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.funcKeyText
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onSelectAll),
                        color = palette.funcKeySurface,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "All",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.funcKeyText
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onSelectNone),
                        color = palette.funcKeySurface,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "None",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.funcKeyText
                            )
                        }
                    }
                }
            }

            // Center 3x3 D-Pad: Up / (Left, Select, Right) / Down
            Column(
                modifier = Modifier
                    .weight(1.9f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Top: UP arrow
                RepeatableCursorButton(
                    palette = palette,
                    isAccent = false,
                    isPrimarySurface = true,
                    onStep = { onNavigate(CursorDirection.UP) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "Cursor Up",
                        modifier = Modifier.size(28.dp),
                        tint = palette.keyText
                    )
                }

                // Middle: LEFT | SELECT | RIGHT
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.15f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RepeatableCursorButton(
                        palette = palette,
                        isAccent = false,
                        isPrimarySurface = true,
                        onStep = { onNavigate(CursorDirection.LEFT) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Cursor Left",
                            modifier = Modifier.size(28.dp),
                            tint = palette.keyText
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onToggleSelect),
                        color = if (selectMode) palette.accent else palette.funcKeySurface,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (selectMode) "Select\nON" else "Select",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selectMode) palette.onAccent else palette.keyText,
                                textAlign = TextAlign.Center,
                                lineHeight = 14.sp
                            )
                        }
                    }

                    RepeatableCursorButton(
                        palette = palette,
                        isAccent = false,
                        isPrimarySurface = true,
                        onStep = { onNavigate(CursorDirection.RIGHT) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Cursor Right",
                            modifier = Modifier.size(28.dp),
                            tint = palette.keyText
                        )
                    }
                }

                // Bottom: DOWN arrow
                RepeatableCursorButton(
                    palette = palette,
                    isAccent = false,
                    isPrimarySurface = true,
                    onStep = { onNavigate(CursorDirection.DOWN) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Cursor Down",
                        modifier = Modifier.size(28.dp),
                        tint = palette.keyText
                    )
                }
            }

            // Right Column: End of line, Next Word, Backspace
            Column(
                modifier = Modifier
                    .weight(0.85f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RepeatableCursorButton(
                    palette = palette,
                    isAccent = false,
                    onStep = { onNavigate(CursorDirection.LINE_END) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Text(
                        text = if (isCompactWidth) "⇥" else "End ⇥",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.funcKeyText
                    )
                }
                RepeatableCursorButton(
                    palette = palette,
                    isAccent = false,
                    onStep = { onNavigate(CursorDirection.WORD_RIGHT) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Text(
                        text = if (isCompactWidth) "W ⇢" else "Word ⇢",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.funcKeyText
                    )
                }
                RepeatableCursorButton(
                    palette = palette,
                    isAccent = false,
                    onStep = onBackspace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                        contentDescription = "Delete",
                        modifier = Modifier.size(20.dp),
                        tint = palette.funcKeyText
                    )
                }
            }
        }

        // Bottom strip: Copy / Cut / Paste / Back to Keyboard
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onCopy),
                color = palette.funcKeySurface,
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(15.dp), tint = palette.funcKeyText)
                    if (!isCompactWidth) Text("Copy", style = MaterialTheme.typography.labelMedium, color = palette.keyText)
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onCut),
                color = palette.funcKeySurface,
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                ) {
                    Icon(Icons.Default.ContentCut, contentDescription = "Cut", modifier = Modifier.size(15.dp), tint = palette.funcKeyText)
                    if (!isCompactWidth) Text("Cut", style = MaterialTheme.typography.labelMedium, color = palette.keyText)
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onPasteDirect),
                color = palette.funcKeySurface,
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                ) {
                    Icon(Icons.Default.ContentPaste, contentDescription = "Paste", modifier = Modifier.size(15.dp), tint = palette.funcKeyText)
                    if (!isCompactWidth) Text("Paste", style = MaterialTheme.typography.labelMedium, color = palette.keyText)
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onBackToKeyboard),
                color = palette.accentContainer,
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                ) {
                    Icon(Icons.Default.Keyboard, contentDescription = "Keyboard", modifier = Modifier.size(16.dp), tint = palette.onAccentContainer)
                    Text("ABC", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = palette.onAccentContainer)
                }
            }
        }
    }
}

@Composable
private fun RepeatableCursorButton(
    palette: KeyboardColorPalette,
    isAccent: Boolean,
    isPrimarySurface: Boolean = false,
    onStep: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val currentOnStep by rememberUpdatedState(onStep)
    val scope = rememberCoroutineScope()
    var isPressed by remember { mutableStateOf(false) }

    val bgColor = when {
        isPressed -> palette.accent
        isAccent -> palette.accentContainer
        isPrimarySurface -> palette.keySurface
        else -> palette.funcKeySurface
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    currentOnStep()
                    val repeatJob = scope.launch {
                        delay(300L)
                        while (true) {
                            currentOnStep()
                            delay(65L)
                        }
                    }
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                    }
                    repeatJob.cancel()
                    isPressed = false
                }
            },
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        shadowElevation = if (isPrimarySurface) 1.dp else 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

// --- Compose Previews for Visual Verification ---

@Preview(name = "Cursor Navigation Panel", showBackground = true, widthDp = 390)
@Composable
private fun PreviewCursorNavigationPanel() {
    SquareSwypeTheme(darkTheme = true, dynamicColor = false) {
        ClearFlowKeyboardRoot(
            uiState = KeyboardUiState(
                language = KeyboardLanguage.ENGLISH,
                panelMode = KeyboardPanelMode.CURSOR,
                cursorSelectMode = true,
                settings = KeyboardSettings(
                    followSystemDarkLight = false,
                    themeId = KeyboardThemeId.MIDNIGHT
                )
            ),
            clips = emptyList(),
            sensitiveClipSkipped = false,
            voiceState = VoiceUiState.Idle,
            onKeyTap = {}, onLongPressVariant = {}, onSwipeFinished = { _, _ -> },
            onCandidateTapped = {}, onSelectLanguage = {}, onCycleLanguage = {},
            onSwitchPanel = {}, onSwitchToAlpha = {}, onCopy = {}, onCut = {},
            onPasteDirect = {}, onSelectAll = {}, onPasteClip = {}, onTogglePinClip = {},
            onDeleteClip = {}, onClearUnpinnedClips = {}, onStartVoice = {}, onStopVoice = {},
            onVoiceDeleteWord = {}, onVoiceCommitText = {}, onVoiceEnter = {}, onOpenAppSettings = {}
        )
    }
}

@Preview(name = "Email Context Keyboard", showBackground = true, widthDp = 390)
@Composable
private fun PreviewEmailContextKeyboard() {
    SquareSwypeTheme(darkTheme = true, dynamicColor = false) {
        ClearFlowKeyboardRoot(
            uiState = KeyboardUiState(
                language = KeyboardLanguage.ENGLISH,
                fieldContext = InputFieldContext.EMAIL,
                contextSuggestions = listOf("gmail.com", "outlook.com", ".com", ".co.il"),
                settings = KeyboardSettings(
                    followSystemDarkLight = false,
                    themeId = KeyboardThemeId.AMOLED
                )
            ),
            clips = emptyList(),
            sensitiveClipSkipped = false,
            voiceState = VoiceUiState.Idle,
            onKeyTap = {}, onLongPressVariant = {}, onSwipeFinished = { _, _ -> },
            onCandidateTapped = {}, onSelectLanguage = {}, onCycleLanguage = {},
            onSwitchPanel = {}, onSwitchToAlpha = {}, onCopy = {}, onCut = {},
            onPasteDirect = {}, onSelectAll = {}, onPasteClip = {}, onTogglePinClip = {},
            onDeleteClip = {}, onClearUnpinnedClips = {}, onStartVoice = {}, onStopVoice = {},
            onVoiceDeleteWord = {}, onVoiceCommitText = {}, onVoiceEnter = {}, onOpenAppSettings = {}
        )
    }
}

@Preview(name = "ClearFlow HE One-Handed Right (AMOLED)", showBackground = true, widthDp = 390)
@Composable
private fun PreviewOneHandedAmoledHe() {
    SquareSwypeTheme(darkTheme = true, dynamicColor = false) {
        ClearFlowKeyboardRoot(
            uiState = KeyboardUiState(
                language = KeyboardLanguage.HEBREW,
                candidates = listOf("סבבה", "אחלה", "יאללה"),
                settings = KeyboardSettings(
                    oneHandedMode = OneHandedMode.RIGHT,
                    oneHandedWidthFraction = 0.78f,
                    followSystemDarkLight = false,
                    themeId = KeyboardThemeId.AMOLED
                )
            ),
            clips = emptyList(),
            sensitiveClipSkipped = false,
            voiceState = VoiceUiState.Idle,
            onKeyTap = {}, onLongPressVariant = {}, onSwipeFinished = { _, _ -> },
            onCandidateTapped = {}, onSelectLanguage = {}, onCycleLanguage = {},
            onSwitchPanel = {}, onSwitchToAlpha = {}, onCopy = {}, onCut = {},
            onPasteDirect = {}, onSelectAll = {}, onPasteClip = {}, onTogglePinClip = {},
            onDeleteClip = {}, onClearUnpinnedClips = {}, onStartVoice = {}, onStopVoice = {},
            onVoiceDeleteWord = {}, onVoiceCommitText = {}, onVoiceEnter = {}, onOpenAppSettings = {}
        )
    }
}

@Preview(name = "ClearFlow AR Daylight Theme", showBackground = true, widthDp = 390)
@Composable
private fun PreviewDaylightAr() {
    SquareSwypeTheme(darkTheme = false, dynamicColor = false) {
        ClearFlowKeyboardRoot(
            uiState = KeyboardUiState(
                language = KeyboardLanguage.ARABIC,
                candidates = listOf("السلام", "اليوم", "العالم"),
                settings = KeyboardSettings(
                    followSystemDarkLight = false,
                    themeId = KeyboardThemeId.DAYLIGHT
                )
            ),
            clips = emptyList(),
            sensitiveClipSkipped = false,
            voiceState = VoiceUiState.Idle,
            onKeyTap = {}, onLongPressVariant = {}, onSwipeFinished = { _, _ -> },
            onCandidateTapped = {}, onSelectLanguage = {}, onCycleLanguage = {},
            onSwitchPanel = {}, onSwitchToAlpha = {}, onCopy = {}, onCut = {},
            onPasteDirect = {}, onSelectAll = {}, onPasteClip = {}, onTogglePinClip = {},
            onDeleteClip = {}, onClearUnpinnedClips = {}, onStartVoice = {}, onStopVoice = {},
            onVoiceDeleteWord = {}, onVoiceCommitText = {}, onVoiceEnter = {}, onOpenAppSettings = {}
        )
    }
}

@Preview(name = "Symbols & Arrows View", showBackground = true, widthDp = 390)
@Composable
private fun PreviewSymbolsAndArrows() {
    SquareSwypeTheme(darkTheme = true, dynamicColor = false) {
        ClearFlowKeyboardRoot(
            uiState = KeyboardUiState(
                language = KeyboardLanguage.HEBREW,
                layer = KeyboardLayer.SYMBOLS_SECONDARY,
                settings = KeyboardSettings(
                    followSystemDarkLight = false,
                    themeId = KeyboardThemeId.MIDNIGHT
                )
            ),
            clips = emptyList(),
            sensitiveClipSkipped = false,
            voiceState = VoiceUiState.Idle,
            onKeyTap = {}, onLongPressVariant = {}, onSwipeFinished = { _, _ -> },
            onCandidateTapped = {}, onSelectLanguage = {}, onCycleLanguage = {},
            onSwitchPanel = {}, onSwitchToAlpha = {}, onCopy = {}, onCut = {},
            onPasteDirect = {}, onSelectAll = {}, onPasteClip = {}, onTogglePinClip = {},
            onDeleteClip = {}, onClearUnpinnedClips = {}, onStartVoice = {}, onStopVoice = {},
            onVoiceDeleteWord = {}, onVoiceCommitText = {}, onVoiceEnter = {}, onOpenAppSettings = {}
        )
    }
}

@Preview(name = "Numbers & Punctuation View", showBackground = true, widthDp = 390)
@Composable
private fun PreviewNumbersAndPunctuation() {
    SquareSwypeTheme(darkTheme = true, dynamicColor = false) {
        ClearFlowKeyboardRoot(
            uiState = KeyboardUiState(
                language = KeyboardLanguage.ENGLISH,
                layer = KeyboardLayer.SYMBOLS_PRIMARY,
                settings = KeyboardSettings(
                    followSystemDarkLight = false,
                    themeId = KeyboardThemeId.AMOLED
                )
            ),
            clips = emptyList(),
            sensitiveClipSkipped = false,
            voiceState = VoiceUiState.Idle,
            onKeyTap = {}, onLongPressVariant = {}, onSwipeFinished = { _, _ -> },
            onCandidateTapped = {}, onSelectLanguage = {}, onCycleLanguage = {},
            onSwitchPanel = {}, onSwitchToAlpha = {}, onCopy = {}, onCut = {},
            onPasteDirect = {}, onSelectAll = {}, onPasteClip = {}, onTogglePinClip = {},
            onDeleteClip = {}, onClearUnpinnedClips = {}, onStartVoice = {}, onStopVoice = {},
            onVoiceDeleteWord = {}, onVoiceCommitText = {}, onVoiceEnter = {}, onOpenAppSettings = {}
        )
    }
}

@Preview(name = "Heatmap + Outline (Dark US)", showBackground = true, widthDp = 390)
@Composable
private fun PreviewHeatmapUs() {
    SquareSwypeTheme(darkTheme = true, dynamicColor = false) {
        ClearFlowKeyboardRoot(
            uiState = KeyboardUiState(
                language = KeyboardLanguage.ENGLISH,
                settings = KeyboardSettings(
                    followSystemDarkLight = false,
                    themeId = KeyboardThemeId.MIDNIGHT,
                    coreKeyHighlightStyle = CoreKeyHighlightStyle.OUTLINE,
                    frequencyHeatmapEnabled = true
                )
            ),
            clips = emptyList(),
            sensitiveClipSkipped = false,
            voiceState = VoiceUiState.Idle,
            onKeyTap = {}, onLongPressVariant = {}, onSwipeFinished = { _, _ -> },
            onCandidateTapped = {}, onSelectLanguage = {}, onCycleLanguage = {},
            onSwitchPanel = {}, onSwitchToAlpha = {}, onCopy = {}, onCut = {},
            onPasteDirect = {}, onSelectAll = {}, onPasteClip = {}, onTogglePinClip = {},
            onDeleteClip = {}, onClearUnpinnedClips = {}, onStartVoice = {}, onStopVoice = {},
            onVoiceDeleteWord = {}, onVoiceCommitText = {}, onVoiceEnter = {}, onOpenAppSettings = {}
        )
    }
}

@Preview(name = "Heatmap Only (Light HE)", showBackground = true, widthDp = 390)
@Composable
private fun PreviewHeatmapHeLight() {
    SquareSwypeTheme(darkTheme = false, dynamicColor = false) {
        ClearFlowKeyboardRoot(
            uiState = KeyboardUiState(
                language = KeyboardLanguage.HEBREW,
                settings = KeyboardSettings(
                    followSystemDarkLight = false,
                    themeId = KeyboardThemeId.DAYLIGHT,
                    coreKeyHighlightStyle = CoreKeyHighlightStyle.OFF,
                    frequencyHeatmapEnabled = true
                )
            ),
            clips = emptyList(),
            sensitiveClipSkipped = false,
            voiceState = VoiceUiState.Idle,
            onKeyTap = {}, onLongPressVariant = {}, onSwipeFinished = { _, _ -> },
            onCandidateTapped = {}, onSelectLanguage = {}, onCycleLanguage = {},
            onSwitchPanel = {}, onSwitchToAlpha = {}, onCopy = {}, onCut = {},
            onPasteDirect = {}, onSelectAll = {}, onPasteClip = {}, onTogglePinClip = {},
            onDeleteClip = {}, onClearUnpinnedClips = {}, onStartVoice = {}, onStopVoice = {},
            onVoiceDeleteWord = {}, onVoiceCommitText = {}, onVoiceEnter = {}, onOpenAppSettings = {}
        )
    }
}

@Preview(name = "ClearFlow US Forest Theme", showBackground = true, widthDp = 390)
@Composable
private fun PreviewForestUs() {
    SquareSwypeTheme(darkTheme = true, dynamicColor = false) {
        ClearFlowKeyboardRoot(
            uiState = KeyboardUiState(
                language = KeyboardLanguage.ENGLISH,
                candidates = listOf("clearflow", "clear", "clean"),
                settings = KeyboardSettings(
                    followSystemDarkLight = false,
                    themeId = KeyboardThemeId.FOREST
                )
            ),
            clips = listOf(ClipboardClip("1", "Sample clip", 0L, isPinned = true)),
            sensitiveClipSkipped = false,
            voiceState = VoiceUiState.Idle,
            onKeyTap = {}, onLongPressVariant = {}, onSwipeFinished = { _, _ -> },
            onCandidateTapped = {}, onSelectLanguage = {}, onCycleLanguage = {},
            onSwitchPanel = {}, onSwitchToAlpha = {}, onCopy = {}, onCut = {},
            onPasteDirect = {}, onSelectAll = {}, onPasteClip = {}, onTogglePinClip = {},
            onDeleteClip = {}, onClearUnpinnedClips = {}, onStartVoice = {}, onStopVoice = {},
            onVoiceDeleteWord = {}, onVoiceCommitText = {}, onVoiceEnter = {}, onOpenAppSettings = {}
        )
    }
}
