package com.example.util

import java.util.Calendar
import java.util.Locale

/**
 * Pure proleptic Gregorian calendar date value safe for minSdk 24 without core library desugaring.
 * Stores ISO representation internally as year/month(1..12)/day(1..31).
 */
data class AppDate(val year: Int, val month: Int, val day: Int) : Comparable<AppDate> {

    fun toIso(): String = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    /** Converts date to exact epoch day (1970-01-01 = 0) using Howard Hinnant's civil-to-days algorithm. */
    fun toEpochDay(): Long {
        val y = if (month <= 2) year - 1L else year.toLong()
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = (y - era * 400)
        val mp = if (month > 2) month - 3L else month + 9L
        val doy = (153 * mp + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    fun plusDays(days: Int): AppDate = fromEpochDay(toEpochDay() + days.toLong())

    fun minusDays(days: Int): AppDate = plusDays(-days)

    /** Day of week: 1 = Monday ... 7 = Sunday. */
    fun dayOfWeek(): Int {
        val ed = toEpochDay()
        // 1970-01-01 was Thursday (4)
        return (((ed + 3L) % 7L + 7L) % 7L).toInt() + 1
    }

    fun daysInMonth(): Int = daysInMonth(year, month)

    fun plusMonths(months: Int): AppDate {
        val totalMonths = year * 12 + (month - 1) + months
        val newYear = Math.floorDiv(totalMonths, 12)
        val newMonth = Math.floorMod(totalMonths, 12) + 1
        val maxDay = daysInMonth(newYear, newMonth)
        return AppDate(newYear, newMonth, minOf(day, maxDay))
    }

    fun shortLabel(): String {
        val m = SHORT_MONTHS.getOrElse(month - 1) { "" }
        return "$m $day"
    }

    fun fullLabel(): String {
        val m = FULL_MONTHS.getOrElse(month - 1) { "" }
        return "$m $day, $year"
    }

    fun monthYearLabel(): String {
        val m = FULL_MONTHS.getOrElse(month - 1) { "" }
        return "$m $year"
    }

    fun weekdayShort(): String = SHORT_WEEKDAYS.getOrElse(dayOfWeek() - 1) { "" }

    override fun compareTo(other: AppDate): Int = compareValuesBy(this, other, AppDate::year, AppDate::month, AppDate::day)

    companion object {
        private val SHORT_MONTHS = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        private val FULL_MONTHS = arrayOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )
        private val SHORT_WEEKDAYS = arrayOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

        fun today(): AppDate {
            val cal = Calendar.getInstance()
            return AppDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun currentTimeSlot(): String {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            return when {
                hour < 12 -> "MORNING"
                hour < 18 -> "AFTERNOON"
                else -> "NIGHT"
            }
        }

        fun formatTime(timestampMillis: Long): String {
            val cal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
            val hour24 = cal.get(Calendar.HOUR_OF_DAY)
            val minute = cal.get(Calendar.MINUTE)
            val amPm = if (hour24 < 12) "AM" else "PM"
            val hour12 = when {
                hour24 == 0 -> 12
                hour24 > 12 -> hour24 - 12
                else -> hour24
            }
            return String.format(Locale.US, "%d:%02d %s", hour12, minute, amPm)
        }

        fun daysBetween(start: AppDate, end: AppDate): Long = end.toEpochDay() - start.toEpochDay()

        fun daysBetweenIso(startIso: String, endIso: String): Int {
            val s = parseOrNull(startIso) ?: return 0
            val e = parseOrNull(endIso) ?: return 0
            return (e.toEpochDay() - s.toEpochDay()).toInt()
        }

        fun fromEpochDay(epochDay: Long): AppDate {
            val z = epochDay + 719468
            val era = (if (z >= 0) z else z - 146096) / 146097
            val doe = z - era * 146097
            val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
            val y = yoe + era * 400
            val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
            val mp = (5 * doy + 2) / 153
            val d = doy - (153 * mp + 2) / 5 + 1
            val m = if (mp < 10) mp + 3 else mp - 9
            val year = if (m <= 2) y + 1 else y
            return AppDate(year.toInt(), m.toInt(), d.toInt())
        }

        fun parseOrNull(iso: String?): AppDate? {
            if (iso == null || iso.length < 10) return null
            return try {
                val parts = iso.substring(0, 10).split("-")
                if (parts.size != 3) return null
                val y = parts[0].toInt()
                val m = parts[1].toInt()
                val d = parts[2].toInt()
                if (m !in 1..12 || d !in 1..daysInMonth(y, m)) return null
                AppDate(y, m, d)
            } catch (_: Exception) {
                null
            }
        }

        fun parseOrToday(iso: String?): AppDate = parseOrNull(iso) ?: today()

        fun isLeapYear(year: Int): Boolean = (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

        fun daysInMonth(year: Int, month: Int): Int = when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isLeapYear(year)) 29 else 28
            else -> 30
        }

        fun rangeInclusive(start: AppDate, end: AppDate): List<AppDate> {
            if (end < start) return emptyList()
            val out = mutableListOf<AppDate>()
            var cur = start.toEpochDay()
            val last = end.toEpochDay()
            while (cur <= last) {
                out.add(fromEpochDay(cur))
                cur++
            }
            return out
        }

        fun timestampForDateAndSlot(date: AppDate, timeSlot: String): Long {
            val today = today()
            if (date == today) return System.currentTimeMillis()
            val cal = Calendar.getInstance()
            cal.set(Calendar.YEAR, date.year)
            cal.set(Calendar.MONTH, date.month - 1)
            cal.set(Calendar.DAY_OF_MONTH, date.day)
            when (timeSlot) {
                "MORNING" -> cal.set(Calendar.HOUR_OF_DAY, 8)
                "AFTERNOON" -> cal.set(Calendar.HOUR_OF_DAY, 14)
                else -> cal.set(Calendar.HOUR_OF_DAY, 21)
            }
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }
    }
}
