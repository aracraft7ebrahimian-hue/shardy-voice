package com.shardy.voice.engine

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.offlineai.app.engine.asr.TinyAsrNative
import com.shardy.voice.core.VoiceConfig
import com.shardy.voice.core.VoiceLanguage
import com.shardy.voice.model.VoiceModelManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.util.concurrent.Executors
import kotlin.math.sqrt

data class WordPiece(val text: String, val join: Boolean = false)

sealed interface LiveEvent {
    data class Commit(val words: List<WordPiece>) : LiveEvent
    data class Replace(val words: List<WordPiece>) : LiveEvent
    data class Partial(val open: List<WordPiece>, val tail: List<WordPiece>) : LiveEvent
}

object LiveEventCodec {
    fun wordsToText(words: List<WordPiece>): String {
        if (words.isEmpty()) return ""
        val sb = StringBuilder()
        for (w in words) {
            if (w.text.isEmpty()) continue
            if (sb.isNotEmpty() && !w.join && !sb.endsWith("\n") && !w.text.startsWith("\n")) {
                sb.append(' ')
            }
            sb.append(w.text)
        }
        return sb.toString().trim()
    }

    fun parseEvents(bytes: ByteArray?): List<LiveEvent> {
        if (bytes == null || bytes.isEmpty()) return emptyList()
        val arr = runCatching { JSONArray(String(bytes, Charsets.UTF_8)) }.getOrNull() ?: return emptyList()
        val out = ArrayList<LiveEvent>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            when (obj.optString("type")) {
                "commit" -> parseWords(obj.optJSONArray("words")).takeIf { it.isNotEmpty() }?.let { out.add(LiveEvent.Commit(it)) }
                "replace" -> out.add(LiveEvent.Replace(parseWords(obj.optJSONArray("words"))))
                "partial" -> out.add(LiveEvent.Partial(parseWords(obj.optJSONArray("open")), parseWords(obj.optJSONArray("tail"))))
            }
        }
        return out
    }

    private fun parseWords(arr: JSONArray?): List<WordPiece> {
        if (arr == null) return emptyList()
        val out = ArrayList<WordPiece>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(WordPiece(o.optString("text", ""), o.optBoolean("join", false)))
        }
        return out
    }
}

class VoiceAudioRecorder {
    companion object {
        private const val CHUNK_SAMPLES = 1600 // 100ms at 16 kHz mono
    }

    @SuppressLint("MissingPermission")
    suspend fun recordLoop(
        onAmplitude: (visualAmp: Float, rawRms: Float) -> Unit,
        onChunk: suspend (samples: FloatArray, length: Int) -> Unit
    ) = withContext(Dispatchers.IO) {
        val minBuf = AudioRecord.getMinBufferSize(
            VoiceConfig.AUDIO_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf == AudioRecord.ERROR || minBuf == AudioRecord.ERROR_BAD_VALUE) {
            throw IllegalStateException("میکروفون دستگاه با ضبط ۱۶ کیلوهرتز سازگار نیست.")
        }
        val bufBytes = maxOf(minBuf * 2, CHUNK_SAMPLES * 4)
        val recorder = createRecorder(bufBytes)
            ?: throw IllegalStateException("دسترسی به میکروفون ناموفق بود. ممکن است برنامه دیگری از میکروفون استفاده کند.")

        val shortBuf = ShortArray(CHUNK_SAMPLES)
        val floatBuf = FloatArray(CHUNK_SAMPLES)
        try {
            recorder.startRecording()
            if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                throw IllegalStateException("شروع ضبط صدا ناموفق بود.")
            }
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = recorder.read(shortBuf, 0, shortBuf.size)
                if (read < 0) throw IllegalStateException("خطا در خواندن صدا از میکروفون.")
                if (read == 0) continue

                var sumSq = 0.0
                for (i in 0 until read) {
                    val v = shortBuf[i] / 32768f
                    floatBuf[i] = v
                    sumSq += v * v
                }
                val rms = sqrt(sumSq / read).toFloat()
                onAmplitude((rms * 4.5f).coerceIn(0.05f, 1f), rms)
                onChunk(floatBuf.copyOf(read), read)
            }
        } finally {
            runCatching {
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) recorder.stop()
            }
            runCatching { recorder.release() }
        }
    }

    @SuppressLint("MissingPermission")
    private fun createRecorder(bufBytes: Int): AudioRecord? {
        for (src in intArrayOf(MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC)) {
            val r = runCatching {
                AudioRecord(
                    src,
                    VoiceConfig.AUDIO_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufBytes
                )
            }.getOrNull()
            if (r != null && r.state == AudioRecord.STATE_INITIALIZED) return r
            r?.release()
        }
        return null
    }
}

/**
 * Offline TinyASR engine supporting Persian (fa.tzf) and optional English (en.tzf) with Silero VAD.
 * Loads on demand when recording begins and unloads immediately on finish so zero RAM/CPU is used while idle.
 */
class VoiceAsrEngine(
    private val context: Context,
    private val modelManager: VoiceModelManager
) {
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "ShardyVoiceAsr").apply { priority = Thread.NORM_PRIORITY + 1 }
    }
    private val dispatcher = executor.asCoroutineDispatcher()

    @Volatile
    private var modelsHandle: Long = 0L

    @Volatile
    private var loadedLanguage: VoiceLanguage? = null

    suspend fun openSession(language: VoiceLanguage): LiveSession = withContext(dispatcher) {
        TinyAsrNative.requireAvailable()
        if (modelsHandle != 0L && loadedLanguage != language) {
            TinyAsrNative.nativeFreeModels(modelsHandle)
            modelsHandle = 0L
            loadedLanguage = null
        }

        if (modelsHandle == 0L) {
            val asrPack = if (language == VoiceLanguage.ENGLISH) modelManager.enPack else modelManager.faPack
            if (!modelManager.isPackReady(asrPack) || !modelManager.isPackReady(modelManager.vadPack)) {
                throw IllegalStateException("مدل تبدیل صدای ${language.labelFa} هنوز دانلود نشده است.")
            }
            runCatching { TinyAsrNative.nativePinToBigCores() }
            val handle = TinyAsrNative.nativeLoadFile(
                asrPath = modelManager.finalFile(asrPack).absolutePath,
                vadPath = modelManager.finalFile(modelManager.vadPack).absolutePath
            )
            if (handle == 0L) {
                throw IllegalStateException("بارگذاری مدل تبدیل صدای ${language.labelFa} ناموفق بود.")
            }
            TinyAsrNative.nativeSetThreads(handle, chooseThreads())
            modelsHandle = handle
            loadedLanguage = language
        }

        val lowCpu = isLowRamDevice()
        val sessionHandle = TinyAsrNative.nativeSessionNew(
            modelsHandle = modelsHandle,
            lang = language.code,
            beam = if (lowCpu) 2 else VoiceConfig.DEFAULT_BEAM_SIZE,
            lowCpu = lowCpu
        )
        LiveSession(sessionHandle, dispatcher)
    }

    suspend fun unload() = withContext(dispatcher) {
        val h = modelsHandle
        modelsHandle = 0L
        loadedLanguage = null
        if (h != 0L) {
            runCatching { TinyAsrNative.nativeFreeModels(h) }
        }
    }

    private fun chooseThreads(): Int {
        val cores = Runtime.getRuntime().availableProcessors()
        return when {
            cores <= 4 -> 2
            cores <= 6 -> 3
            else -> 4
        }
    }

    private fun isLowRamDevice(): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return am.isLowRamDevice || (info.totalMem / (1024.0 * 1024.0 * 1024.0)) <= 4.3
    }

    class LiveSession internal constructor(
        private var handle: Long,
        private val dispatcher: kotlinx.coroutines.CoroutineDispatcher
    ) {
        suspend fun push(samples: FloatArray, length: Int): List<LiveEvent> = withContext(dispatcher) {
            if (handle == 0L || length <= 0) return@withContext emptyList()
            LiveEventCodec.parseEvents(TinyAsrNative.nativeSessionPush(handle, samples, length))
        }

        suspend fun finish(): List<LiveEvent> = withContext(dispatcher) {
            if (handle == 0L) return@withContext emptyList()
            LiveEventCodec.parseEvents(TinyAsrNative.nativeSessionFinish(handle))
        }

        suspend fun close() = withContext(dispatcher) {
            val h = handle
            handle = 0L
            if (h != 0L) {
                runCatching { TinyAsrNative.nativeSessionFree(h) }
            }
        }
    }
}
