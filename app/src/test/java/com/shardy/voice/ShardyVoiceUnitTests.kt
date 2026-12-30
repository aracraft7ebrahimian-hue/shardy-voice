package com.shardy.voice

import com.shardy.voice.core.JalaliCalendar
import com.shardy.voice.core.PersianFormat
import com.shardy.voice.core.VoiceHistoryEntity
import com.shardy.voice.core.VoiceHistoryManagerHelper
import com.shardy.voice.core.VoiceLanguage
import com.shardy.voice.floating.ClipboardWriter
import com.shardy.voice.floating.SilenceAutoStopTracker
import com.shardy.voice.floating.VoiceClipboardHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShardyVoiceUnitTests {

    @Test
    fun silenceAutoStopTriggersAfterConfiguredPauseFollowingSpeech() {
        val tracker = SilenceAutoStopTracker(
            silenceThresholdMs = 3_000L,
            rmsSpeechThreshold = 0.035f,
            initialNoSpeechTimeoutMs = 15_000L
        )
        tracker.reset(nowMs = 0L)

        // Quiet before user speaks -> must not stop at 3.5s
        assertFalse(tracker.onSample(nowMs = 3_500L, audioRms = 0.01f, currentText = ""))
        assertFalse(tracker.hasDetectedSpeech())

        // User starts speaking
        assertFalse(tracker.onSample(nowMs = 4_000L, audioRms = 0.09f, currentText = "سلام"))
        assertTrue(tracker.hasDetectedSpeech())

        // Silence shorter than threshold
        assertFalse(tracker.onSample(nowMs = 6_900L, audioRms = 0.005f, currentText = "سلام"))

        // Silence reaches 3000ms -> auto-stop!
        assertTrue(tracker.onSample(nowMs = 7_000L, audioRms = 0.005f, currentText = "سلام"))
    }

    @Test
    fun silenceAutoStopTimesOutSafelyWhenUserNeverSpeaks() {
        val tracker = SilenceAutoStopTracker(
            silenceThresholdMs = 3_000L,
            rmsSpeechThreshold = 0.035f,
            initialNoSpeechTimeoutMs = 10_000L
        )
        tracker.reset(nowMs = 1_000L)
        assertFalse(tracker.onSample(nowMs = 9_500L, audioRms = 0.01f, currentText = ""))
        assertTrue(tracker.onSample(nowMs = 11_000L, audioRms = 0.01f, currentText = ""))
    }

    @Test
    fun clipboardHelperAutoCopiesAndReturnsExactPersianFeedback() {
        var copiedLabel: String? = null
        var copiedValue: String? = null
        val fakeWriter = object : ClipboardWriter {
            override fun copy(label: String, text: String): Boolean {
                copiedLabel = label
                copiedValue = text
                return true
            }
        }

        val outcome = VoiceClipboardHelper.finalizeRecording(
            rawText = "  سلام،   امروز جلسه داریم.  ",
            autoCopyEnabled = true,
            writer = fakeWriter
        )
        assertTrue(outcome.copied)
        assertEquals("Shardy Voice", copiedLabel)
        assertEquals("سلام، امروز جلسه داریم.", copiedValue)
        assertEquals("کپی شد، بچسبان و بفرست", outcome.feedbackFa)

        val disabled = VoiceClipboardHelper.finalizeRecording(
            rawText = "متن بدون کپی",
            autoCopyEnabled = false,
            writer = fakeWriter
        )
        assertFalse(disabled.copied)
        assertEquals("متن بدون کپی", disabled.sanitizedText)
        assertEquals("در تاریخچه ذخیره شد", disabled.feedbackFa)

        val empty = VoiceClipboardHelper.finalizeRecording(
            rawText = "   ",
            autoCopyEnabled = true,
            writer = fakeWriter
        )
        assertFalse(empty.copied)
        assertEquals("صدایی تشخیص داده نشد", empty.feedbackFa)
    }

    @Test
    fun historyManagerFiltersWithPersianNormalizationAndNewestFirstOrder() {
        val items = listOf(
            VoiceHistoryEntity(id = 1, text = "گزارش كتاب جديد", createdAtMillis = 1000L),
            VoiceHistoryEntity(id = 2, text = "یادآوری خرید نان", createdAtMillis = 3000L),
            VoiceHistoryEntity(id = 3, text = "متن کتاب دوم", createdAtMillis = 2000L)
        )

        val all = VoiceHistoryManagerHelper.filterItems(items, "")
        assertEquals(listOf(2L, 3L, 1L), all.map { it.id })

        // Arabic kaf/yeh normalized to Persian -> matches both item 3 and item 1
        val filtered = VoiceHistoryManagerHelper.filterItems(items, "کتاب")
        assertEquals(listOf(3L, 1L), filtered.map { it.id })

        val noMatch = VoiceHistoryManagerHelper.filterItems(items, "برنامه‌نویسی")
        assertTrue(noMatch.isEmpty())
    }

    @Test
    fun persianFormattingJalaliAndLanguageSelectionWorkCorrectly() {
        assertEquals("۳۴٫۲ مگابایت", PersianFormat.bytes(35_815_690L))
        assertEquals("۸۵٪", PersianFormat.percent(0.85f))
        assertEquals(JalaliCalendar.JalaliDate(1405, 1, 1), JalaliCalendar.fromGregorian(2026, 3, 21))
        assertEquals(VoiceLanguage.PERSIAN, VoiceLanguage.fromCode("fa"))
        assertEquals(VoiceLanguage.ENGLISH, VoiceLanguage.fromCode("en"))
        assertEquals(VoiceLanguage.PERSIAN, VoiceLanguage.fromCode(null))
    }
}
