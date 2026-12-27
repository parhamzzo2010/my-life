package ir.mylife.app.domain

data class MoneySummary(val income: Long = 0, val expense: Long = 0, val saved: Long = 0, val withdrawn: Long = 0) {
    /** Net change of savings. */
    val netSaving: Long get() = saved - withdrawn
    /** Net change of spendable money: moving into savings is not spending. */
    val available: Long get() = income - expense - saved + withdrawn
}

fun summarize(list: List<Transaction>): MoneySummary {
    var i = 0L
    var e = 0L
    var s = 0L
    var w = 0L
    for (t in list) when (t.type) {
        TxType.INCOME -> i += t.amount
        TxType.EXPENSE -> e += t.amount
        TxType.SAVE -> s += t.amount
        TxType.WITHDRAW -> w += t.amount
    }
    return MoneySummary(i, e, s, w)
}

const val MAX_AMOUNT = 1_000_000_000_000L

fun parseAmount(text: String): Long? = text.normalizeDigits().toLongOrNull()?.takeIf { it in 1..MAX_AMOUNT }

/** Returns an error message, or null when applying the change keeps savings non-negative. */
fun savingsError(all: List<Transaction>, removeId: Long, add: Transaction?): String? {
    val after = all.filter { it.id == 0L || it.id != removeId } + listOfNotNull(add)
    return if (summarize(after).netSaving < 0) "مبلغ برداشت از موجودی پس‌انداز بیشتر می‌شود." else null
}

fun sleepDuration(sleepMinute: Int, wakeMinute: Int): Int = Math.floorMod(wakeMinute - sleepMinute, 1440)

/** Total minutes per wake-up day. */
fun dailySleep(list: List<Sleep>): Map<Long, Int> =
    list.groupBy { it.date }.mapValues { day -> day.value.sumOf { sleepDuration(it.sleepMinute, it.wakeMinute) } }

/** Average over the days of the week that have a record. */
fun weeklySleepAverage(list: List<Sleep>, anyDay: Long): Int? {
    val range = PersianCalendar.weekRange(anyDay)
    val days = dailySleep(list.filter { it.date in range }).values
    return if (days.isEmpty()) null else days.sum() / days.size
}

fun unfinished(list: List<Activity>, today: Long): List<Activity> =
    list.filter { !it.done && it.date < today }.sortedBy { it.date }

fun defaultPattern(date: Long): DayPattern =
    if (PersianCalendar.dayOfWeek(date) == 6) DayPattern.HOLIDAY else DayPattern.SCHOOL

private fun csvCell(value: String): String {
    // Prevent spreadsheet apps from running user text as a formula.
    val safe = if (value.firstOrNull() in listOf('=', '+', '-', '@')) "'$value" else value
    return "\"" + safe.replace("\"", "\"\"") + "\""
}

fun transactionsCsv(list: List<Transaction>): String = buildString {
    append('\uFEFF')
    append("تاریخ,عنوان,نوع,دسته,مبلغ (تومان),توضیحات\r\n")
    for (t in list.sortedBy { it.date }) {
        val j = PersianCalendar.fromEpochDay(t.date)
        val date = "${j.year}/${j.month}/${j.day}"
        append(listOf(date, csvCell(t.title), t.type.label, csvCell(t.category), t.amount.toString(), csvCell(t.description)).joinToString(","))
        append("\r\n")
    }
}
