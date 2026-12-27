package ir.mylife.app.domain

/** Dates are stored as epoch days (days since 1970-01-01). Weeks start on Saturday. */
data class Jalali(val year: Int, val month: Int, val day: Int)

object PersianCalendar {
    val monthNames = listOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند")
    val dayNames = listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")

    fun gregorianToEpochDay(year: Int, month: Int, day: Int): Long {
        val y = if (month <= 2) year - 1 else year
        val era = Math.floorDiv(y, 400)
        val yoe = y - era * 400
        val mp = (month + 9) % 12
        val doy = (153 * mp + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097L + doe - 719468L
    }

    private fun epochDayToGregorian(epochDay: Long): Triple<Int, Int, Int> {
        val z = epochDay + 719468
        val era = Math.floorDiv(z, 146097L)
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = (doy - (153 * mp + 2) / 5 + 1).toInt()
        val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
        val y = (yoe + era * 400).toInt() + if (m <= 2) 1 else 0
        return Triple(y, m, d)
    }

    fun fromEpochDay(epochDay: Long): Jalali {
        val (gy, gm, gd) = epochDayToGregorian(epochDay)
        val before = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + 365 * gy + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400 + gd + before[gm - 1]
        var jy = -1595 + 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        return if (days < 186) Jalali(jy, 1 + days / 31, 1 + days % 31)
        else Jalali(jy, 7 + (days - 186) / 30, 1 + (days - 186) % 30)
    }

    fun toEpochDay(year: Int, month: Int, day: Int): Long {
        val jy = year + 1595
        var days = -355668 + 365 * jy + (jy / 33) * 8 + ((jy % 33) + 3) / 4 + day +
            if (month < 7) (month - 1) * 31 else (month - 7) * 30 + 186
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            days -= 1
            gy += 100 * (days / 36524)
            days %= 36524
            if (days >= 365) days += 1
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        // `days` is now the zero-based day of the Gregorian year.
        return gregorianToEpochDay(gy, 1, 1) + days
    }

    fun nextMonth(year: Int, month: Int, step: Int): Pair<Int, Int> {
        val index = year * 12 + (month - 1) + step
        return Math.floorDiv(index, 12) to Math.floorMod(index, 12) + 1
    }

    fun monthRange(year: Int, month: Int): LongRange {
        val (ny, nm) = nextMonth(year, month, 1)
        return toEpochDay(year, month, 1) until toEpochDay(ny, nm, 1)
    }

    /** 0 = Saturday ... 6 = Friday */
    fun dayOfWeek(epochDay: Long): Int = Math.floorMod(epochDay + 5, 7L).toInt()
    fun weekStart(epochDay: Long): Long = epochDay - dayOfWeek(epochDay)
    fun weekRange(epochDay: Long): LongRange = weekStart(epochDay)..weekStart(epochDay) + 6
}

fun String.faDigits(): String = buildString {
    for (c in this@faDigits) append(if (c in '0'..'9') '۰' + (c - '0') else c)
}

fun Int.fa(): String = toString().faDigits()

/** Converts Persian and Arabic digits to ASCII and drops grouping separators. */
fun String.normalizeDigits(): String = buildString {
    for (c in this@normalizeDigits) {
        when (c) {
            in '۰'..'۹' -> append('0' + (c - '۰'))
            in '٠'..'٩' -> append('0' + (c - '٠'))
            ',', '٬', '،', ' ', '\u200c', '\u200f', '\u200e' -> Unit
            else -> append(c)
        }
    }
}

fun formatNumber(value: Long): String {
    val digits = value.toString().removePrefix("-")
    val grouped = digits.reversed().chunked(3).joinToString("٬").reversed()
    return ((if (value < 0) "−" else "") + grouped).faDigits()
}

fun formatToman(value: Long): String = "\u200f" + formatNumber(value) + " تومان"

fun formatDate(epochDay: Long): String {
    val j = PersianCalendar.fromEpochDay(epochDay)
    return "${PersianCalendar.dayNames[PersianCalendar.dayOfWeek(epochDay)]} ${j.day.fa()} ${PersianCalendar.monthNames[j.month - 1]} ${j.year.fa()}"
}

fun formatShortDate(epochDay: Long): String {
    val j = PersianCalendar.fromEpochDay(epochDay)
    return "${j.day.fa()} ${PersianCalendar.monthNames[j.month - 1]}"
}

fun formatWeek(epochDay: Long): String {
    val start = PersianCalendar.weekStart(epochDay)
    return "${formatShortDate(start)} تا ${formatShortDate(start + 6)}"
}

fun formatClock(minuteOfDay: Int): String =
    "%02d:%02d".format(java.util.Locale.US, minuteOfDay / 60, minuteOfDay % 60).faDigits()

fun formatDuration(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> "${m.fa()} دقیقه"
        m == 0 -> "${h.fa()} ساعت"
        else -> "${h.fa()} ساعت و ${m.fa()} دقیقه"
    }
}
