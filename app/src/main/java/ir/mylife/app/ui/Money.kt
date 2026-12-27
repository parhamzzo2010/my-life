package ir.mylife.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.mylife.app.domain.*
import javax.inject.Inject

@HiltViewModel
class MoneyViewModel @Inject constructor(private val repo: FinanceRepository, messages: Messages) : BaseViewModel(messages) {
    val state = repo.transactions.state()
    fun save(t: Transaction) = safely { repo.saveTransaction(t) }
    fun delete(t: Transaction) = safely { repo.deleteTransaction(t.id) }
}

/** A week or a Persian month around `anchor`. */
fun periodRange(monthly: Boolean, anchor: Long): LongRange {
    if (!monthly) return PersianCalendar.weekRange(anchor)
    val j = PersianCalendar.fromEpochDay(anchor)
    return PersianCalendar.monthRange(j.year, j.month)
}

fun periodTitle(monthly: Boolean, anchor: Long): String {
    if (!monthly) return formatWeek(anchor)
    val j = PersianCalendar.fromEpochDay(anchor)
    return "${PersianCalendar.monthNames[j.month - 1]} ${j.year.fa()}"
}

fun shiftPeriod(monthly: Boolean, anchor: Long, step: Int): Long {
    if (!monthly) return anchor + 7L * step
    val j = PersianCalendar.fromEpochDay(anchor)
    val (y, m) = PersianCalendar.nextMonth(j.year, j.month, step)
    return PersianCalendar.toEpochDay(y, m, 1)
}

@Composable
fun MoneyScreen(vm: MoneyViewModel = hiltViewModel()) {
    val all = vm.state.collectAsStateWithLifecycle().value ?: return Loading()
    val today = rememberToday()
    var monthly by rememberSaveable { mutableStateOf(false) }
    var anchor by rememberSaveable(today) { mutableLongStateOf(today) }
    var editing by remember { mutableStateOf<Transaction?>(null) }
    var deleting by remember { mutableStateOf<Transaction?>(null) }

    val range = periodRange(monthly, anchor)
    val list = all.filter { it.date in range }
    val period = summarize(list)
    val overall = summarize(all)

    Page("مدیریت مالی", "تراکنش جدید", {
        editing = Transaction(title = "", amount = 0, type = TxType.EXPENSE, date = if (today in range) today else range.first, category = "سایر")
    }) {
        item {
            GlassCard(tint = 3) {
                Muted("موجودی قابل خرج (کل)")
                Text(formatToman(overall.available), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Stat("موجودی پس‌انداز", formatToman(overall.netSaving))
            }
        }
        item { Chips(listOf(false, true), monthly, { if (it) "گزارش ماهانه" else "گزارش هفتگی" }) { monthly = it } }
        item { PeriodSwitcher(periodTitle(monthly, anchor), { anchor = shiftPeriod(monthly, anchor, -1) }, { anchor = shiftPeriod(monthly, anchor, 1) }) }
        item { DateField("رفتن به تاریخ", anchor) { anchor = it } }
        item {
            GlassCard {
                Stat("درآمد", formatToman(period.income), LocalGlass.current.positive)
                Stat("هزینه", formatToman(period.expense), LocalGlass.current.negative)
                Stat("واریز به پس‌انداز", formatToman(period.saved))
                Stat("برداشت از پس‌انداز", formatToman(period.withdrawn))
                Stat("تغییر موجودی در این دوره", formatToman(period.available))
            }
        }
        if (list.isEmpty()) item { EmptyState(Icons.Rounded.ReceiptLong, "تراکنشی در این دوره نیست", "درآمد و هزینه‌هایتان را ثبت کنید.") }
        items(list, key = { it.id }) { t ->
            val glass = LocalGlass.current
            GlassCard {
                Text(t.title, style = MaterialTheme.typography.titleMedium)
                Muted("${t.type.label} · ${t.category} · ${formatDate(t.date)}")
                if (t.description.isNotBlank()) Muted(t.description)
                Text(
                    formatToman(t.amount), fontWeight = FontWeight.Bold,
                    color = when (t.type) {
                        TxType.INCOME -> glass.positive
                        TxType.EXPENSE -> glass.negative
                        else -> MaterialTheme.colorScheme.primary
                    },
                )
                Row(Modifier.align(Alignment.End)) {
                    IconAction(Icons.Rounded.Edit, "ویرایش", { editing = t })
                    IconAction(Icons.Rounded.DeleteOutline, "حذف", { deleting = t })
                }
            }
        }
    }

    editing?.let { t -> TransactionForm(t, all, { editing = null }) { vm.save(it); anchor = it.date } }
    deleting?.let { t ->
        ConfirmDialog("حذف تراکنش", "«${t.title}» برای همیشه حذف شود؟", "حذف", { vm.delete(t) }, { deleting = null })
    }
}

@Composable
private fun TransactionForm(initial: Transaction, all: List<Transaction>, onDismiss: () -> Unit, onSave: (Transaction) -> Unit) {
    var title by remember { mutableStateOf(initial.title) }
    var amount by remember { mutableStateOf(if (initial.amount > 0) initial.amount.toString() else "") }
    var type by remember { mutableStateOf(initial.type) }
    var date by remember { mutableLongStateOf(initial.date) }
    var category by remember { mutableStateOf(initial.category) }
    var description by remember { mutableStateOf(initial.description) }
    val categories = when (type) {
        TxType.INCOME -> incomeCategories
        TxType.EXPENSE -> expenseCategories
        else -> savingCategories
    }
    val chosen = if (category in categories) category else "سایر"
    FormSheet(if (initial.id == 0L) "تراکنش جدید" else "ویرایش تراکنش", onDismiss, {
        val value = parseAmount(amount)
        when {
            title.isBlank() -> "عنوان را وارد کنید."
            value == null -> "مبلغ باید عددی بزرگ‌تر از صفر باشد."
            else -> {
                val item = initial.copy(title = title.trim(), amount = value, type = type, date = date, category = chosen,
                    description = description.trim(), createdAt = if (initial.id == 0L) System.currentTimeMillis() else initial.createdAt)
                savingsError(all, item.id, item) ?: run { onSave(item); null }
            }
        }
    }) {
        Chips(TxType.entries, type, { it.label }) { type = it }
        Field(title, { title = it }, "عنوان")
        Field(amount, { amount = it }, "مبلغ (تومان)", number = true)
        parseAmount(amount)?.let { Muted(formatToman(it)) }
        DateField("تاریخ", date) { date = it }
        Muted("دسته")
        Chips(categories, chosen, { it }) { category = it }
        Field(description, { description = it }, "توضیحات (اختیاری)", lines = 2)
    }
}
