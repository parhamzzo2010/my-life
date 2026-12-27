package ir.mylife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    private fun g(y: Int, m: Int, d: Int) = PersianCalendar.gregorianToEpochDay(y, m, d)
    private fun tx(id: Long, amount: Long, type: TxType, date: Long = 0) = Transaction(id, "t$id", amount, type, date, "سایر")

    @Test fun knownJalaliDates() {
        assertEquals(Jalali(1403, 1, 1), PersianCalendar.fromEpochDay(g(2024, 3, 20)))
        assertEquals(Jalali(1403, 12, 30), PersianCalendar.fromEpochDay(g(2025, 3, 20)))
        assertEquals(Jalali(1404, 1, 1), PersianCalendar.fromEpochDay(g(2025, 3, 21)))
        assertEquals(Jalali(1405, 10, 5), PersianCalendar.fromEpochDay(g(2026, 12, 26)))
    }

    @Test fun jalaliRoundTripAndContinuity() {
        var previous = PersianCalendar.fromEpochDay(-1)
        for (day in 0L..60000L) {
            val j = PersianCalendar.fromEpochDay(day)
            assertEquals(day, PersianCalendar.toEpochDay(j.year, j.month, j.day))
            assertTrue(j.day == previous.day + 1 || j.day == 1)
            previous = j
        }
    }

    @Test fun weeksStartOnSaturday() {
        val saturday = g(2026, 12, 26)
        assertEquals(0, PersianCalendar.dayOfWeek(saturday))
        assertEquals(6, PersianCalendar.dayOfWeek(saturday - 1))
        assertEquals(saturday..saturday + 6, PersianCalendar.weekRange(saturday + 6))
        assertEquals(saturday - 7, PersianCalendar.weekStart(saturday - 1))
        assertEquals(DayPattern.HOLIDAY, defaultPattern(saturday - 1))
    }

    @Test fun monthRanges() {
        assertEquals(31, PersianCalendar.monthRange(1405, 1).count())
        assertEquals(30, PersianCalendar.monthRange(1405, 10).count())
        assertEquals(30, PersianCalendar.monthRange(1403, 12).count())
        assertEquals(29, PersianCalendar.monthRange(1404, 12).count())
        assertEquals(1404 to 12, PersianCalendar.nextMonth(1405, 1, -1))
    }

    @Test fun savingsAreNotExpenses() {
        val s = summarize(listOf(tx(1, 1000, TxType.INCOME), tx(2, 200, TxType.EXPENSE), tx(3, 300, TxType.SAVE), tx(4, 100, TxType.WITHDRAW)))
        assertEquals(200L, s.expense)
        assertEquals(200L, s.netSaving)
        assertEquals(600L, s.available)
    }

    @Test fun savingsNeverNegative() {
        val all = listOf(tx(1, 300, TxType.SAVE), tx(2, 200, TxType.WITHDRAW))
        assertNull(savingsError(all, 0, tx(0, 100, TxType.WITHDRAW)))
        assertNotNull(savingsError(all, 0, tx(0, 101, TxType.WITHDRAW)))
        assertNotNull(savingsError(all, 1, null))
        assertNull(savingsError(all, 2, tx(2, 300, TxType.WITHDRAW)))
    }

    @Test fun amountValidationAcceptsPersianDigits() {
        assertEquals(125000L, parseAmount("۱۲۵٬۰۰۰"))
        assertEquals(45L, parseAmount("٤٥"))
        assertNull(parseAmount("0"))
        assertNull(parseAmount("-5"))
        assertNull(parseAmount("abc"))
        assertNull(parseAmount("99999999999999999999"))
        assertEquals("۱٬۲۳۴٬۵۶۷", formatNumber(1234567))
    }

    @Test fun sleepAcrossMidnight() {
        assertEquals(480, sleepDuration(23 * 60, 7 * 60))
        assertEquals(360, sleepDuration(60, 7 * 60))
        val day = g(2026, 12, 26)
        val list = listOf(Sleep(1, day, 1380, 420), Sleep(2, day, 840, 900), Sleep(3, day + 1, 0, 360), Sleep(4, day + 7, 0, 60))
        assertEquals(540, dailySleep(list)[day])
        assertEquals(450, weeklySleepAverage(list, day))
        assertNull(weeklySleepAverage(list, day - 7))
    }

    @Test fun unfinishedKeepsOnlyPastOpenTasks() {
        val list = listOf(Activity(1, "a", date = 1), Activity(2, "b", date = 1, done = true), Activity(3, "c", date = 5))
        assertEquals(listOf(1L), unfinished(list, 5).map { it.id })
    }

    private val sample = Snapshot(
        activities = listOf(Activity(1, "ریاضی \"فصل ۲\"", "خط اول\nخط دوم \\ \t", 100, done = true)),
        patterns = mapOf(100L to DayPattern.ONLINE),
        transactions = listOf(tx(7, 500, TxType.EXPENSE, 100)),
        purchases = listOf(Purchase(1, "کفش", 500, 100, "پوشاک", transactionId = 7, ownsTransaction = true)),
        learnings = listOf(Learning(1, "Kotlin", "برنامه‌نویسی")),
        sleeps = listOf(Sleep(1, 100, 1380, 420)),
        reviews = listOf(Review(98, "یادداشت", "هدف")),
        checklist = listOf(ChecklistItem(1, 105, "کار")),
    )

    @Test fun backupRoundTrip() = assertEquals(sample, BackupCodec.decode(BackupCodec.encode(sample)))

    @Test fun damagedBackupsAreRejected() {
        val good = BackupCodec.encode(sample)
        val bad = listOf("", "{}", "[1]", good.dropLast(5), good.replace("MyLife", "Other"),
            good.replace("\"transactionId\":7", "\"transactionId\":99"), good.replace("\"amount\":500", "\"amount\":-1"))
        for (text in bad) assertTrue(text.take(30), runCatching { BackupCodec.decode(text) }.isFailure)
    }

    @Test fun mergeKeepsExistingAndRemapsLinks() {
        assertEquals(sample, BackupCodec.merge(sample, sample))
        val current = Snapshot(transactions = listOf(tx(7, 9, TxType.INCOME)))
        val merged = BackupCodec.merge(current, sample)
        assertEquals(2, merged.transactions.size)
        assertEquals(8L, merged.purchases.single().transactionId)
        assertEquals(merged, BackupCodec.decode(BackupCodec.encode(merged)))
    }

    @Test fun csvEscapesText() {
        val csv = transactionsCsv(listOf(tx(1, 5, TxType.EXPENSE).copy(title = "=1+1,\"x\"")))
        assertTrue(csv.contains("\"'=1+1,\"\"x\"\"\""))
    }
}
