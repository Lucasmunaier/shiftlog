package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class YearMonthKey(val year: Int, val monthZeroBased: Int) {
    fun next(): YearMonthKey =
        if (monthZeroBased == 11) YearMonthKey(year + 1, 0) else YearMonthKey(year, monthZeroBased + 1)

    fun previous(): YearMonthKey =
        if (monthZeroBased == 0) YearMonthKey(year - 1, 11) else YearMonthKey(year, monthZeroBased - 1)

    fun toIsoPrefix(): String = String.format(Locale.US, "%04d-%02d", year, monthZeroBased + 1)

    fun displayTitle(lang: String = "pt"): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val locale = when (lang.lowercase()) {
            "en" -> Locale.US
            "es" -> Locale("es", "ES")
            else -> Locale("pt", "BR")
        }
        val pattern = when (lang.lowercase()) {
            "en" -> "MMMM yyyy"
            else -> "MMMM 'de' yyyy"
        }
        val fmt = SimpleDateFormat(pattern, locale)
        val result = fmt.format(cal.time)
        return if (lang.equals("en", ignoreCase = true)) result else result.lowercase(locale)
    }

    fun daysInMonth(): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun firstDayOfWeekMondayFirst(): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        // Calendar.SUNDAY=1 .. SATURDAY=7 -> Monday=0 .. Sunday=6
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        return (dow + 5) % 7
    }

    companion object {
        fun current(): YearMonthKey {
            val cal = Calendar.getInstance()
            return YearMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
        }
    }
}

object ShiftTimeUtils {
    private val isoDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.US)
    private val shortWeekdayFormat = SimpleDateFormat("EEE", Locale.ENGLISH)

    fun formatIsoDate(year: Int, monthZeroBased: Int, dayOfMonth: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroBased + 1, dayOfMonth)

    fun todayIso(): String = isoDateFormat.format(Date())

    fun millisToIsoDate(millis: Long): String = isoDateFormat.format(Date(millis))

    fun millisToTime(millis: Long): String = timeFormat.format(Date(millis))

    fun shortWeekdayForIso(dateIso: String): String {
        val cal = parseIsoToCalendar(dateIso) ?: return ""
        return shortWeekdayFormat.format(cal.time)
    }

    fun dayOfWeekNameForIso(dateIso: String): String = when (dayOfWeekForIso(dateIso)) {
        Calendar.SUNDAY -> "SUNDAY"
        Calendar.MONDAY -> "MONDAY"
        Calendar.TUESDAY -> "TUESDAY"
        Calendar.WEDNESDAY -> "WEDNESDAY"
        Calendar.THURSDAY -> "THURSDAY"
        Calendar.FRIDAY -> "FRIDAY"
        Calendar.SATURDAY -> "SATURDAY"
        else -> "MONDAY"
    }

    fun localizedWeekdayShort(dow: Int, lang: String = "pt"): String = when (lang.lowercase()) {
        "en" -> when (dow) {
            Calendar.SUNDAY -> "Sun"
            Calendar.MONDAY -> "Mon"
            Calendar.TUESDAY -> "Tue"
            Calendar.WEDNESDAY -> "Wed"
            Calendar.THURSDAY -> "Thu"
            Calendar.FRIDAY -> "Fri"
            Calendar.SATURDAY -> "Sat"
            else -> ""
        }
        "es" -> when (dow) {
            Calendar.SUNDAY -> "Dom"
            Calendar.MONDAY -> "Lun"
            Calendar.TUESDAY -> "Mar"
            Calendar.WEDNESDAY -> "Mié"
            Calendar.THURSDAY -> "Jue"
            Calendar.FRIDAY -> "Vie"
            Calendar.SATURDAY -> "Sáb"
            else -> ""
        }
        else -> when (dow) {
            Calendar.SUNDAY -> "Dom"
            Calendar.MONDAY -> "Seg"
            Calendar.TUESDAY -> "Ter"
            Calendar.WEDNESDAY -> "Qua"
            Calendar.THURSDAY -> "Qui"
            Calendar.FRIDAY -> "Sex"
            Calendar.SATURDAY -> "Sáb"
            else -> ""
        }
    }

    fun formatDateWithWeekday(dateIso: String, lang: String = "pt"): String {
        val parts = dateIso.split("-")
        if (parts.size != 3) return dateIso
        val weekday = localizedWeekdayShort(dayOfWeekForIso(dateIso), lang)
        val formattedDate = "${parts[2]}/${parts[1]}/${parts[0]}"
        return if (weekday.isNotEmpty()) "$formattedDate ($weekday)" else formattedDate
    }

    fun dayOfWeekForIso(dateIso: String): Int {
        val cal = parseIsoToCalendar(dateIso) ?: return Calendar.MONDAY
        return cal.get(Calendar.DAY_OF_WEEK)
    }

    fun weekOfMonthForIso(dateIso: String): Int {
        val cal = parseIsoToCalendar(dateIso) ?: return 1
        cal.firstDayOfWeek = Calendar.MONDAY
        return cal.get(Calendar.WEEK_OF_MONTH).coerceAtLeast(1)
    }

    fun parseIsoToCalendar(dateIso: String): Calendar? = runCatching {
        val parts = dateIso.split("-")
        if (parts.size != 3) return null
        Calendar.getInstance().apply {
            set(Calendar.YEAR, parts[0].toInt())
            set(Calendar.MONTH, parts[1].toInt() - 1)
            set(Calendar.DAY_OF_MONTH, parts[2].toInt())
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }.getOrNull()

    /**
     * Converts dateIso ("YYYY-MM-DD") + startTime ("HH:mm") + endTime ("HH:mm") to epoch millis.
     * Supports overnight shifts (if endTime <= startTime, endMillis rolls over to next day).
     */
    fun computeShiftEpochRange(dateIso: String, startTime: String, endTime: String): Pair<Long, Long> {
        val baseCal = parseIsoToCalendar(dateIso) ?: Calendar.getInstance()
        val startParts = startTime.split(":").mapNotNull { it.toIntOrNull() }
        val endParts = endTime.split(":").mapNotNull { it.toIntOrNull() }
        val sh = startParts.getOrElse(0) { 9 }.coerceIn(0, 23)
        val sm = startParts.getOrElse(1) { 0 }.coerceIn(0, 59)
        val eh = endParts.getOrElse(0) { 17 }.coerceIn(0, 23)
        val em = endParts.getOrElse(1) { 0 }.coerceIn(0, 59)

        val startCal = (baseCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, sh)
            set(Calendar.MINUTE, sm)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = (baseCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, eh)
            set(Calendar.MINUTE, em)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (endCal.timeInMillis < startCal.timeInMillis) {
            endCal.add(Calendar.DAY_OF_MONTH, 1)
        }
        return startCal.timeInMillis to endCal.timeInMillis
    }

    fun formatDurationMinutes(totalMinutes: Long): String {
        val clamped = totalMinutes.coerceAtLeast(0L)
        val h = clamped / 60L
        val m = clamped % 60L
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h 00m"
            else -> "${m}m"
        }
    }

    fun formatStopwatch(elapsedMillis: Long): String {
        val totalSec = (elapsedMillis.coerceAtLeast(0L)) / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    fun formatCurrency(amount: Double, symbol: String): String {
        val nf = NumberFormat.getNumberInstance(Locale("pt", "BR")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return "$symbol${nf.format(amount)}"
    }

    fun deriveInitials(name: String): String {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return "JB"
        val words = cleaned.split(Regex("\\s+")).filter { it.isNotEmpty() }
        return if (words.size >= 2) {
            "${words[0].first()}${words[1].first()}".uppercase(Locale.US)
        } else {
            cleaned.take(2).uppercase(Locale.US)
        }
    }
}
