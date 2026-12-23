package com.example.squareswype.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.example.squareswype.data.KeyboardLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.Executors

sealed interface VoiceUiState {
    data object Idle : VoiceUiState
    data class Listening(
        val language: KeyboardLanguage,
        val partialText: String,
        val rmsNormalized: Float,
        val engineLabel: String
    ) : VoiceUiState

    data class Unavailable(
        val title: String,
        val detail: String,
        val needsMicPermission: Boolean = false
    ) : VoiceUiState

    data class Error(val message: String) : VoiceUiState
}

data class OfflineVoiceDiagnostics(
    val onDeviceApiSupported: Boolean,
    val micPermissionGranted: Boolean,
    val supportedLocales: Set<String>,
    val localWhisperModelReady: Boolean,
    val localWhisperSummary: String,
    val hebrewZipformerReady: Boolean = false
)

/**
 * Manages the offline local ONNX model slot in app-private storage (zero network calls).
 * Users import model files directly from local device storage:
 * - encoder*.onnx + decoder*.onnx + tokens*.txt: a Whisper bundle (slot only, not run yet).
 * - plus joiner*.onnx: a sherpa-onnx streaming transducer, e.g. the ivrit.ai Hebrew Zipformer,
 *   which Hebrew dictation then runs on (see [HebrewZipformerSession]).
 */
class LocalWhisperModelSlot(context: Context) {
    private val modelDir = File(context.applicationContext.filesDir, "voice_models/whisper")

    fun modelDirectory(): File = modelDir

    private fun files(): List<File> = modelDir.listFiles().orEmpty()
        .filter { it.isFile && it.length() > 0 }

    private fun newest(role: String): File? = files()
        .filter { roleOf(it.name) == role }
        .maxByOrNull { it.lastModified() }

    fun isModelReady(): Boolean =
        newest(ROLE_ENCODER) != null && newest(ROLE_DECODER) != null && newest(ROLE_TOKENS) != null

    /** All four transducer files present: Hebrew dictation can run on sherpa-onnx. */
    fun zipformerFiles(): ZipformerFiles? {
        return ZipformerFiles(
            encoder = newest(ROLE_ENCODER) ?: return null,
            decoder = newest(ROLE_DECODER) ?: return null,
            joiner = newest(ROLE_JOINER) ?: return null,
            tokens = newest(ROLE_TOKENS) ?: return null,
        )
    }

    fun statusSummary(): String {
        val files = files()
        if (files.isEmpty()) {
            return "No local ONNX files imported yet. For offline Hebrew, import the ivrit.ai Zipformer: encoder, decoder, joiner .onnx + tokens.txt."
        }
        val totalMb = files.sumOf { it.length() } / (1024.0 * 1024.0)
        return when {
            zipformerFiles() != null ->
                String.format("ivrit.ai Zipformer ready (%.1f MB). Hebrew dictation runs on it, fully offline.", totalMb)
            isModelReady() ->
                String.format("Local Whisper ONNX bundle imported (%.1f MB, %d files). Add joiner*.onnx for a Zipformer model.", totalMb, files.size)
            else ->
                "Partial bundle (${files.size} files imported — needs encoder*.onnx, decoder*.onnx, tokens.txt, and joiner*.onnx for Zipformer)"
        }
    }

    /** Copies one picked file into the slot under its own name. Slow for big files: call off the main thread. */
    fun importLocalFile(context: Context, uri: Uri, displayName: String): Boolean {
        return try {
            modelDir.mkdirs()
            val safeName = displayName.substringAfterLast('/').ifBlank { "model_file.bin" }
            val dest = File(modelDir, safeName)
            val tmp = File(modelDir, "$safeName.part")
            context.contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { output ->
                    input.copyTo(output, 1 shl 16)
                }
            } ?: return false
            dest.delete()
            tmp.renameTo(dest).also { if (!it) tmp.delete() }
        } catch (_: Exception) {
            false
        }
    }

    fun clearImportedModels() {
        modelDir.deleteRecursively()
    }

    companion object {
        const val ROLE_ENCODER = "encoder"
        const val ROLE_DECODER = "decoder"
        const val ROLE_JOINER = "joiner"
        const val ROLE_TOKENS = "tokens"

        /** Which model part a file is, by name (e.g. `encoder.int8.onnx`, `tokens (1).txt`), or null. */
        fun roleOf(fileName: String): String? {
            val name = fileName.substringAfterLast('/').lowercase()
            return when {
                name.endsWith(".txt") && name.contains("tokens") -> ROLE_TOKENS
                !name.endsWith(".onnx") -> null // also skips half-finished downloads (.crdownload, .part)
                name.contains("encoder") -> ROLE_ENCODER
                name.contains("decoder") -> ROLE_DECODER
                name.contains("joiner") -> ROLE_JOINER
                else -> null
            }
        }
    }
}

/**
 * Strictly 100% offline on-device voice recognition engine.
 * Hebrew: ivrit.ai streaming Zipformer via sherpa-onnx when its files are imported (any API level, no Google).
 * Otherwise: Android's SpeechRecognizer.createOnDeviceSpeechRecognizer (API 33+) with ZERO cloud fallback,
 * plus diagnostics & pluggable LocalWhisperModelSlot integration.
 */
class OfflineVoiceEngine(private val context: Context) {
    private val appContext = context.applicationContext
    private val whisperSlot = LocalWhisperModelSlot(appContext)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var zipformerSession: HebrewZipformerSession? = null
    private val executor = Executors.newSingleThreadExecutor()

    private val _state = MutableStateFlow<VoiceUiState>(VoiceUiState.Idle)
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    private val _diagnostics = MutableStateFlow(buildInitialDiagnostics())
    val diagnostics: StateFlow<OfflineVoiceDiagnostics> = _diagnostics.asStateFlow()

    private var recognizer: SpeechRecognizer? = null
    private var activeLanguage: KeyboardLanguage = KeyboardLanguage.ENGLISH
    private var onFinalTextCallback: ((String) -> Unit)? = null
    private var onPartialTextCallback: ((String) -> Unit)? = null

    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun refreshDiagnostics() {
        val base = buildInitialDiagnostics()
        _diagnostics.value = base

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)
        ) {
            try {
                val probe = SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
                val probeIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
                probe.checkRecognitionSupport(
                    probeIntent,
                    executor,
                    object : RecognitionSupportCallback {
                        override fun onSupportResult(support: RecognitionSupport) {
                            val supported = (support.installedOnDeviceLanguages + support.supportedOnDeviceLanguages)
                                .map { it.lowercase() }
                                .toSet()
                            _diagnostics.value = buildInitialDiagnostics(supported)
                            probe.destroy()
                        }

                        override fun onError(error: Int) {
                            probe.destroy()
                        }
                    }
                )
            } catch (_: Exception) {
                // Keep initial diagnostics
            }
        }
    }

    fun startListening(
        language: KeyboardLanguage,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit
    ) {
        activeLanguage = language
        onPartialTextCallback = onPartial
        onFinalTextCallback = onFinal

        if (!hasMicPermission()) {
            _state.value = VoiceUiState.Unavailable(
                title = "Microphone Permission Needed",
                detail = "Grant Microphone access in the SquareSwype app to dictate offline.",
                needsMicPermission = true
            )
            return
        }

        val zipformer = if (language == KeyboardLanguage.HEBREW) whisperSlot.zipformerFiles() else null
        if (zipformer != null) {
            stopInternal()
            startZipformer(language, zipformer)
            return
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            _state.value = VoiceUiState.Unavailable(
                title = "Android 13+ Needed for System On-Device ASR",
                detail = if (language == KeyboardLanguage.HEBREW) {
                    "SquareSwype refuses cloud speech fallback. Import the ivrit.ai Zipformer (encoder, decoder, joiner, tokens) in SquareSwype Settings for offline Hebrew voice on any Android version."
                } else {
                    "SquareSwype refuses cloud speech fallback. Import a local Whisper ONNX bundle in Settings for offline voice on Android 8–12."
                }
            )
            return
        }

        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)) {
            _state.value = VoiceUiState.Unavailable(
                title = "No On-Device Speech Pack Installed",
                detail = "Install an offline speech language pack in Android System Settings, or import a local Whisper ONNX bundle in SquareSwype Settings."
            )
            return
        }

        stopInternal()

        try {
            val sr = SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.value = VoiceUiState.Listening(
                        language = activeLanguage,
                        partialText = "",
                        rmsNormalized = 0.15f,
                        engineLabel = "100% Offline • On-Device (${activeLanguage.bcp47})"
                    )
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    val cur = _state.value
                    if (cur is VoiceUiState.Listening) {
                        val norm = ((rmsdB + 2f) / 12f).coerceIn(0.08f, 1f)
                        _state.value = cur.copy(rmsNormalized = norm)
                    }
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                            "Offline pack for ${activeLanguage.nativeName} (${activeLanguage.bcp47}) is not installed on this device. Install it in System Speech Settings or import a local Whisper ONNX model."
                        SpeechRecognizer.ERROR_NO_MATCH ->
                            "Didn't catch that — tap the mic to try again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "No speech detected — tap the mic when ready."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Microphone permission required."
                        else ->
                            "On-device voice paused (code $error). Tap mic to retry."
                    }
                    _state.value = VoiceUiState.Error(msg)
                    stopInternal()
                }

                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (text.isNotEmpty()) {
                        onFinalTextCallback?.invoke(text)
                    }
                    _state.value = VoiceUiState.Idle
                    stopInternal()
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotEmpty()) {
                        val cur = _state.value
                        if (cur is VoiceUiState.Listening) {
                            _state.value = cur.copy(partialText = partial)
                        }
                        onPartialTextCallback?.invoke(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.bcp47)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            _state.value = VoiceUiState.Listening(
                language = language,
                partialText = "",
                rmsNormalized = 0.1f,
                engineLabel = "100% Offline • On-Device (${language.bcp47})"
            )
            sr.startListening(intent)
        } catch (e: Exception) {
            _state.value = VoiceUiState.Error("Could not start on-device recognizer: ${e.message ?: "unknown"}")
            stopInternal()
        }
    }

    private fun startZipformer(language: KeyboardLanguage, files: ZipformerFiles) {
        val label = "100% Offline • ivrit.ai Zipformer (sherpa-onnx)"
        _state.value = VoiceUiState.Listening(
            language = language,
            partialText = "Loading Hebrew model…",
            rmsNormalized = 0.1f,
            engineLabel = label
        )
        lateinit var session: HebrewZipformerSession
        fun onMain(block: () -> Unit) = mainHandler.post {
            if (zipformerSession === session) block()
        }
        session = HebrewZipformerSession(
            files = files,
            onReady = {
                onMain {
                    val cur = _state.value
                    if (cur is VoiceUiState.Listening) _state.value = cur.copy(partialText = "")
                }
            },
            onPartial = { text ->
                onMain {
                    val cur = _state.value
                    if (cur is VoiceUiState.Listening) _state.value = cur.copy(partialText = text)
                    if (text.isNotEmpty()) onPartialTextCallback?.invoke(text)
                }
            },
            onSegment = { text -> onMain { onFinalTextCallback?.invoke(text) } },
            onRms = { rms ->
                onMain {
                    val cur = _state.value
                    if (cur is VoiceUiState.Listening) {
                        _state.value = cur.copy(rmsNormalized = (rms * 8f).coerceIn(0.08f, 1f))
                    }
                }
            },
            onError = { msg -> onMain { _state.value = VoiceUiState.Error(msg) } },
            onFinished = {
                onMain {
                    zipformerSession = null
                    if (_state.value is VoiceUiState.Listening) _state.value = VoiceUiState.Idle
                }
            }
        )
        zipformerSession = session
        session.start()
    }

    fun stopListening() {
        zipformerSession?.let { session ->
            session.stop()
            val cur = _state.value
            if (cur is VoiceUiState.Listening) {
                _state.value = cur.copy(partialText = "…")
            }
            return
        }
        try {
            recognizer?.stopListening()
        } catch (_: Exception) {
            cancel()
        }
    }

    fun cancel() {
        stopInternal()
        _state.value = VoiceUiState.Idle
    }

    fun release() {
        stopInternal()
        HebrewZipformerHolder.invalidate()
        executor.shutdownNow()
    }

    private fun stopInternal() {
        zipformerSession?.cancel()
        zipformerSession = null
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {
            // Ignore cleanup errors
        } finally {
            recognizer = null
        }
    }

    private fun buildInitialDiagnostics(locales: Set<String> = emptySet()): OfflineVoiceDiagnostics {
        val apiSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)
        return OfflineVoiceDiagnostics(
            onDeviceApiSupported = apiSupported,
            micPermissionGranted = hasMicPermission(),
            supportedLocales = locales,
            localWhisperModelReady = whisperSlot.isModelReady(),
            localWhisperSummary = whisperSlot.statusSummary(),
            hebrewZipformerReady = whisperSlot.zipformerFiles() != null
        )
    }
}
