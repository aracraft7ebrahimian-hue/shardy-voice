package com.shardy.voice.floating

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

/**
 * Pure deterministic silence auto-stop detector (100% unit-testable).
 */
class SilenceAutoStopTracker(
    private val silenceThresholdMs: Long = 3_000L,
    private val rmsSpeechThreshold: Float = 0.035f,
    private val initialNoSpeechTimeoutMs: Long = 15_000L
) {
    private var startedAtMs: Long = -1L
    private var speechDetected: Boolean = false
    private var lastSpeechAtMs: Long = -1L
    private var lastTextLen: Int = 0

    fun reset(nowMs: Long) {
        startedAtMs = nowMs
        speechDetected = false
        lastSpeechAtMs = -1L
        lastTextLen = 0
    }

    fun onSample(nowMs: Long, audioRms: Float, currentText: String): Boolean {
        if (startedAtMs < 0L) startedAtMs = nowMs
        val cleanLen = currentText.trim().length
        val textGrew = cleanLen > lastTextLen
        if (textGrew) lastTextLen = cleanLen

        if (audioRms >= rmsSpeechThreshold || textGrew) {
            speechDetected = true
            lastSpeechAtMs = nowMs
            return false
        }
        if (speechDetected) {
            return (nowMs - lastSpeechAtMs) >= silenceThresholdMs.coerceAtLeast(1_000L)
        }
        return (nowMs - startedAtMs) >= initialNoSpeechTimeoutMs
    }

    fun hasDetectedSpeech(): Boolean = speechDetected
}

interface ClipboardWriter {
    fun copy(label: String, text: String): Boolean
}

class AndroidClipboardWriter(private val context: Context) : ClipboardWriter {
    override fun copy(label: String, text: String): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
            cm.setPrimaryClip(ClipData.newPlainText(label, text))
            true
        }.getOrDefault(false)
    }
}

data class CopyOutcome(
    val copied: Boolean,
    val sanitizedText: String,
    val feedbackFa: String
)

object VoiceClipboardHelper {
    const val COPIED_MESSAGE_FA = "کپی شد، بچسبان و بفرست"
    const val SAVED_ONLY_MESSAGE_FA = "در تاریخچه ذخیره شد"
    const val NO_SPEECH_MESSAGE_FA = "صدایی تشخیص داده نشد"

    fun finalizeRecording(
        rawText: String,
        autoCopyEnabled: Boolean,
        writer: ClipboardWriter,
        label: String = "Shardy Voice"
    ): CopyOutcome {
        val clean = rawText.replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) {
            return CopyOutcome(false, "", NO_SPEECH_MESSAGE_FA)
        }
        if (!autoCopyEnabled) {
            return CopyOutcome(false, clean, SAVED_ONLY_MESSAGE_FA)
        }
        val ok = writer.copy(label, clean)
        return CopyOutcome(
            copied = ok,
            sanitizedText = clean,
            feedbackFa = if (ok) COPIED_MESSAGE_FA else "خطا در کپی کلیپ‌بورد"
        )
    }
}
