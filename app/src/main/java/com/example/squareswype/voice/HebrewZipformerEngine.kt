package com.example.squareswype.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.k2fsa.sherpa.onnx.EndpointConfig
import com.k2fsa.sherpa.onnx.EndpointRule
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import java.io.File
import java.util.IdentityHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

/**
 * The four files of a sherpa-onnx streaming transducer export, e.g. the ivrit.ai Hebrew Zipformer:
 * https://huggingface.co/ivrit-ai/zipformer2-66m-streaming-he (folder `sherpa-onnx/`).
 * They are imported through the existing local ONNX slot in Settings ([LocalWhisperModelSlot]).
 */
data class ZipformerFiles(
    val encoder: File,
    val decoder: File,
    val joiner: File,
    val tokens: File,
) {
    /** Changes whenever the imported files change, so a cached recognizer can be reloaded. */
    fun stamp(): Long = listOf(encoder, decoder, joiner, tokens)
        .fold(17L) { acc, f -> acc * 31 + f.absolutePath.hashCode() + f.length() * 7 + f.lastModified() }
}

/**
 * Process-wide cache of the native recognizer. The IME service and the in-app test pad share one
 * process, so the ~70 MB model is loaded once. Release is deferred while a session is still using it.
 */
object HebrewZipformerHolder {
    private var current: OnlineRecognizer? = null
    private var currentStamp: Long = Long.MIN_VALUE
    private val refs = IdentityHashMap<OnlineRecognizer, Int>()

    /** Loads (or reuses) the recognizer and marks it in use. Slow on first call: run off the main thread. */
    @Synchronized
    fun acquire(files: ZipformerFiles): OnlineRecognizer {
        val stamp = files.stamp()
        var r = current
        if (r == null || currentStamp != stamp) {
            r?.let { retire(it) }
            r = OnlineRecognizer(config = buildConfig(files))
            current = r
            currentStamp = stamp
        }
        refs[r] = (refs[r] ?: 0) + 1
        return r
    }

    @Synchronized
    fun releaseSession(used: OnlineRecognizer) {
        val left = (refs[used] ?: 1) - 1
        if (left > 0) {
            refs[used] = left
            return
        }
        refs.remove(used)
        // A recognizer replaced or invalidated while it was streaming is freed by its last session.
        if (used !== current) used.release()
    }

    /** Call after the model files were removed or replaced. */
    @Synchronized
    fun invalidate() {
        current?.let { retire(it) }
    }

    private fun retire(r: OnlineRecognizer) {
        if (current === r) {
            current = null
            currentStamp = Long.MIN_VALUE
        }
        if ((refs[r] ?: 0) == 0) {
            refs.remove(r)
            r.release()
        }
    }

    private fun buildConfig(files: ZipformerFiles) = OnlineRecognizerConfig(
        featConfig = FeatureConfig(sampleRate = SAMPLE_RATE, featureDim = 80),
        modelConfig = OnlineModelConfig(
            transducer = OnlineTransducerModelConfig(
                encoder = files.encoder.absolutePath,
                decoder = files.decoder.absolutePath,
                joiner = files.joiner.absolutePath,
            ),
            tokens = files.tokens.absolutePath,
            numThreads = 2,
            provider = "cpu",
            modelType = "zipformer2",
        ),
        endpointConfig = EndpointConfig(
            // Commit a phrase after a short pause so text appears while the user keeps talking.
            rule1 = EndpointRule(false, 2.4f, 0.0f),
            rule2 = EndpointRule(true, 0.8f, 0.0f),
            rule3 = EndpointRule(false, 0.0f, 20.0f),
        ),
        enableEndpoint = true,
        decodingMethod = "greedy_search",
    )

    const val SAMPLE_RATE = 16_000
}

/**
 * One dictation session: mic → sherpa-onnx OnlineRecognizer, on its own thread.
 * Callbacks run on that thread; the caller hops to the main thread.
 */
class HebrewZipformerSession(
    private val files: ZipformerFiles,
    private val onReady: () -> Unit,
    private val onPartial: (String) -> Unit,
    private val onSegment: (String) -> Unit,
    private val onRms: (Float) -> Unit,
    private val onError: (String) -> Unit,
    private val onFinished: () -> Unit,
) {
    private val running = AtomicBoolean(false)
    private val cancelled = AtomicBoolean(false)
    private var worker: Thread? = null

    fun start() {
        if (!running.compareAndSet(false, true)) return
        worker = Thread(::run, "squareswype-zipformer-he").also { it.start() }
    }

    /** Stop listening and commit whatever was said so far. */
    fun stop() {
        running.set(false)
    }

    /** Stop listening and drop the unfinished phrase. */
    fun cancel() {
        cancelled.set(true)
        running.set(false)
    }

    @SuppressLint("MissingPermission") // OfflineVoiceEngine checks RECORD_AUDIO before starting a session.
    private fun run() {
        val recognizer = try {
            HebrewZipformerHolder.acquire(files)
        } catch (t: Throwable) {
            running.set(false)
            onError("Could not load the Hebrew model: ${t.message ?: t.javaClass.simpleName}. Re-import the files in Settings.")
            onFinished()
            return
        }

        var record: AudioRecord? = null
        val stream = recognizer.createStream()
        try {
            val sampleRate = HebrewZipformerHolder.SAMPLE_RATE
            val chunk = sampleRate / 10 // 100 ms
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            record = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf, chunk * 2 * 4)
            )
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                onError("Microphone is busy or unavailable.")
                return
            }
            record.startRecording()
            if (!cancelled.get()) onReady()

            val pcm = ShortArray(chunk)
            var lastPartial = ""
            while (running.get()) {
                val n = record.read(pcm, 0, pcm.size)
                if (n < 0) {
                    onError("Microphone read failed (code $n).")
                    break
                }
                if (n == 0) continue
                val samples = FloatArray(n)
                var sumSq = 0.0
                for (i in 0 until n) {
                    val s = pcm[i] / 32768f
                    samples[i] = s
                    sumSq += s * s
                }
                onRms(sqrt(sumSq / n).toFloat())

                stream.acceptWaveform(samples, sampleRate)
                while (recognizer.isReady(stream)) recognizer.decode(stream)

                val text = recognizer.getResult(stream).text.trim()
                if (text != lastPartial) {
                    lastPartial = text
                    onPartial(text)
                }
                if (recognizer.isEndpoint(stream)) {
                    if (text.isNotEmpty() && !cancelled.get()) onSegment(text)
                    recognizer.reset(stream)
                    lastPartial = ""
                    onPartial("")
                }
            }

            try {
                record.stop()
            } catch (_: IllegalStateException) {
            }

            if (!cancelled.get()) {
                // Tail padding flushes the last frames out of the streaming encoder.
                stream.acceptWaveform(FloatArray(sampleRate * 3 / 10), sampleRate)
                stream.inputFinished()
                while (recognizer.isReady(stream)) recognizer.decode(stream)
                val tail = recognizer.getResult(stream).text.trim()
                if (tail.isNotEmpty()) onSegment(tail)
            }
        } catch (t: Throwable) {
            onError("Hebrew dictation stopped: ${t.message ?: t.javaClass.simpleName}")
        } finally {
            running.set(false)
            try {
                record?.release()
            } catch (_: Exception) {
            }
            stream.release()
            HebrewZipformerHolder.releaseSession(recognizer)
            onFinished()
        }
    }
}
