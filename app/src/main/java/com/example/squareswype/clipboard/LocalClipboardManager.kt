package com.example.squareswype.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class ClipboardClip(
    val id: String,
    val text: String,
    val timestampMs: Long,
    val isPinned: Boolean = false
)

/**
 * 100% local, private clipboard history manager.
 * - Persists only in private app storage (allowBackup="false").
 * - Automatically skips sensitive clips (passwords/OTPs marked with EXTRA_IS_SENSITIVE).
 * - Supports pinning, deleting, clearing unpinned items, and one-tap system clipboard copy/paste.
 */
class LocalClipboardManager(context: Context) {
    private val appContext = context.applicationContext
    private val systemClipboard = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    private val historyFile = File(appContext.filesDir, HISTORY_FILENAME)

    private val _clips = MutableStateFlow<List<ClipboardClip>>(emptyList())
    val clips: StateFlow<List<ClipboardClip>> = _clips.asStateFlow()

    private val _sensitiveSkipped = MutableStateFlow(false)
    val sensitiveSkipped: StateFlow<Boolean> = _sensitiveSkipped.asStateFlow()

    private var historyEnabled = true
    private var listenerRegistered = false

    private val clipChangedListener = ClipboardManager.OnPrimaryClipChangedListener {
        if (historyEnabled) {
            capturePrimaryClip()
        }
    }

    init {
        loadFromDisk()
    }

    fun setHistoryEnabled(enabled: Boolean) {
        historyEnabled = enabled
    }

    fun startListening() {
        if (!listenerRegistered) {
            systemClipboard.addPrimaryClipChangedListener(clipChangedListener)
            listenerRegistered = true
        }
        if (historyEnabled) {
            capturePrimaryClip()
        }
    }

    fun stopListening() {
        if (listenerRegistered) {
            systemClipboard.removePrimaryClipChangedListener(clipChangedListener)
            listenerRegistered = false
        }
    }

    fun getPrimaryClipText(): String? {
        return try {
            val clip = systemClipboard.primaryClip ?: return null
            if (clip.itemCount <= 0) return null
            clip.getItemAt(0)?.coerceToText(appContext)?.toString()?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    fun copyToSystemClipboard(text: String, recordInHistory: Boolean = true) {
        if (text.isEmpty()) return
        try {
            systemClipboard.setPrimaryClip(ClipData.newPlainText("SquareSwype", text))
            if (recordInHistory && historyEnabled) {
                addClipInternal(text)
            }
        } catch (_: Exception) {
            // Clipboard access may fail if backgrounded on strict OEMs
        }
    }

    fun capturePrimaryClip() {
        try {
            val clip = systemClipboard.primaryClip ?: return
            if (clip.itemCount <= 0) return

            // Privacy guard: never persist sensitive clips (passwords, OTPs)
            if (isSensitiveClip(clip.description)) {
                _sensitiveSkipped.value = true
                return
            }

            val text = clip.getItemAt(0)?.coerceToText(appContext)?.toString()?.trim()
            if (text.isNullOrEmpty()) return
            _sensitiveSkipped.value = false
            addClipInternal(text.take(MAX_CLIP_LENGTH))
        } catch (_: Exception) {
            // Ignore OS clipboard access restrictions
        }
    }

    fun togglePin(id: String) {
        val updated = _clips.value.map { clip ->
            if (clip.id == id) clip.copy(isPinned = !clip.isPinned) else clip
        }
        _clips.value = sortClips(updated)
        saveToDisk()
    }

    fun deleteClip(id: String) {
        _clips.value = _clips.value.filterNot { it.id == id }
        saveToDisk()
    }

    fun clearUnpinned() {
        _clips.value = _clips.value.filter { it.isPinned }
        saveToDisk()
    }

    fun clearAll() {
        _clips.value = emptyList()
        historyFile.delete()
    }

    private fun addClipInternal(text: String) {
        val current = _clips.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.text == text }
        if (existingIdx >= 0) {
            val existing = current.removeAt(existingIdx)
            current.add(0, existing.copy(timestampMs = System.currentTimeMillis()))
        } else {
            current.add(
                0,
                ClipboardClip(
                    id = UUID.randomUUID().toString(),
                    text = text,
                    timestampMs = System.currentTimeMillis(),
                    isPinned = false
                )
            )
        }
        val sorted = sortClips(current)
        val trimmed = trimToLimit(sorted)
        _clips.value = trimmed
        saveToDisk()
    }

    private fun sortClips(list: List<ClipboardClip>): List<ClipboardClip> {
        return list.sortedWith(
            compareByDescending<ClipboardClip> { it.isPinned }
                .thenByDescending { it.timestampMs }
        )
    }

    private fun trimToLimit(list: List<ClipboardClip>): List<ClipboardClip> {
        val pinned = list.filter { it.isPinned }
        val unpinned = list.filterNot { it.isPinned }.take(MAX_UNPINNED_ITEMS)
        return pinned + unpinned
    }

    private fun isSensitiveClip(description: ClipDescription?): Boolean {
        if (description == null) return false
        val extras = description.extras ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false)
        } else {
            extras.getBoolean("android.content.extra.IS_SENSITIVE", false)
        }
    }

    private fun loadFromDisk() {
        if (!historyFile.exists()) return
        try {
            val arr = JSONArray(historyFile.readText(Charsets.UTF_8))
            val loaded = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ClipboardClip(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            text = obj.optString("text", ""),
                            timestampMs = obj.optLong("ts", System.currentTimeMillis()),
                            isPinned = obj.optBoolean("pinned", false)
                        )
                    )
                }
            }.filter { it.text.isNotEmpty() }
            _clips.value = sortClips(loaded)
        } catch (_: Exception) {
            // Reset if corrupt
            _clips.value = emptyList()
        }
    }

    private fun saveToDisk() {
        try {
            val arr = JSONArray()
            _clips.value.forEach { clip ->
                val obj = JSONObject().apply {
                    put("id", clip.id)
                    put("text", clip.text)
                    put("ts", clip.timestampMs)
                    put("pinned", clip.isPinned)
                }
                arr.put(obj)
            }
            historyFile.writeText(arr.toString(), Charsets.UTF_8)
        } catch (_: Exception) {
            // Ignore local storage errors
        }
    }

    companion object {
        private const val HISTORY_FILENAME = "clipboard_history.json"
        private const val MAX_UNPINNED_ITEMS = 30
        private const val MAX_CLIP_LENGTH = 2000
    }
}
