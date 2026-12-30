package com.shardy.voice.core

import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

object PersianFormat {
    private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun digitsOnly(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') sb.append(PERSIAN_DIGITS[ch - '0']) else sb.append(ch)
        }
        return sb.toString()
    }

    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '0'..'9' -> sb.append(PERSIAN_DIGITS[ch - '0'])
                '.' -> sb.append('٫')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun number(v: Int): String = digitsOnly(v.toString())

    fun percent(fraction: Float): String = "${digitsOnly((fraction.coerceIn(0f, 1f) * 100f).roundToInt().toString())}٪"

    fun bytes(bytes: Long): String {
        val safe = max(0L, bytes)
        return when {
            safe < 1024L -> "${digitsOnly(safe.toString())} بایت"
            safe < 1024L * 1024L -> "${toPersianDigits(String.format(Locale.US, "%.1f", safe / 1024.0))} کیلوبایت"
            safe < 1024L * 1024L * 1024L -> "${toPersianDigits(String.format(Locale.US, "%.1f", safe / (1024.0 * 1024.0)))} مگابایت"
            else -> "${toPersianDigits(String.format(Locale.US, "%.2f", safe / (1024.0 * 1024.0 * 1024.0)))} گیگابایت"
        }
    }

    fun speed(bps: Long): String {
        val safe = max(0L, bps)
        return when {
            safe < 1024L -> "${digitsOnly(safe.toString())} بایت/ثانیه"
            safe < 1024L * 1024L -> "${toPersianDigits(String.format(Locale.US, "%.0f", safe / 1024.0))} کیلوبایت/ثانیه"
            else -> "${toPersianDigits(String.format(Locale.US, "%.1f", safe / (1024.0 * 1024.0)))} مگابایت/ثانیه"
        }
    }

    fun durationSeconds(totalSeconds: Float): String {
        val sec = max(0, totalSeconds.roundToInt())
        val m = sec / 60
        val s = sec % 60
        return digitsOnly(String.format(Locale.US, "%02d:%02d", m, s))
    }
}

object JalaliCalendar {
    private val MONTH_NAMES = arrayOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    data class JalaliDate(val year: Int, val month: Int, val day: Int)

    fun fromGregorian(gy: Int, gm: Int, gd: Int): JalaliDate {
        val gDaysInMonth = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) + gd + gDaysInMonth[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val (jm, jd) = if (days < 186) {
            (1 + (days / 31)) to (1 + (days % 31))
        } else {
            (7 + ((days - 186) / 30)) to (1 + ((days - 186) % 30))
        }
        return JalaliDate(jy, jm, jd)
    }

    fun formatDateTime(epochMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val j = fromGregorian(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        val month = MONTH_NAMES[(j.month - 1).coerceIn(0, 11)]
        val time = String.format(Locale.US, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
        return PersianFormat.digitsOnly("${j.day} $month ${j.year} • $time")
    }
}
