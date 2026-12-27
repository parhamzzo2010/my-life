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
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

private const val ALL = "همه"

@HiltViewModel
class LearningViewModel @Inject constructor(private val repo: JournalRepository, messages: Messages) : BaseViewModel(messages) {
    val state = repo.learnings.state()
    fun save(l: Learning) = safely { repo.saveLearning(l) }
    fun delete(l: Learning) = safely { repo.deleteLearning(l.id) }
}

@Composable
fun LearningScreen(vm: LearningViewModel = hiltViewModel()) {
    val all = vm.state.collectAsStateWithLifecycle().value ?: return Loading()
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(ALL) }
    var editing by remember { mutableStateOf<Learning?>(null) }
    var deleting by remember { mutableStateOf<Learning?>(null) }
    val list = all.filter {
        (category == ALL || it.category == category) &&
            (query.isBlank() || listOf(it.title, it.description, it.related).any { s -> s.contains(query.trim(), ignoreCase = true) })
    }

    Page("یادگیری و دستاوردها", "مورد جدید", { editing = Learning(title = "", category = learningCategories.first()) }) {
        item { Field(query, { query = it }, "جستجو") }
        item { Chips(listOf(ALL) + learningCategories, category, { it }) { category = it } }
        if (list.isEmpty()) {
            item {
                if (all.isEmpty()) EmptyState(Icons.Rounded.School, "هنوز چیزی ثبت نکرده‌اید", "آنچه یاد گرفته‌اید یا به دست آورده‌اید را بنویسید.")
                else EmptyState(Icons.Rounded.SearchOff, "موردی پیدا نشد", "جستجو یا دسته را تغییر دهید.")
            }
        }
        items(list, key = { it.id }) { l ->
            GlassCard(tint = learningCategories.indexOf(l.category).coerceAtLeast(0)) {
                Text(l.title, style = MaterialTheme.typography.titleMedium)
                Muted(l.category)
                if (l.description.isNotBlank()) Text(l.description, style = MaterialTheme.typography.bodyMedium)
                if (l.related.isNotBlank()) Muted("مرتبط با: ${l.related}")
                Row(Modifier.align(Alignment.End)) {
                    IconAction(Icons.Rounded.Edit, "ویرایش", { editing = l })
                    IconAction(Icons.Rounded.DeleteOutline, "حذف", { deleting = l })
                }
            }
        }
    }

    editing?.let { initial ->
        var title by remember(initial) { mutableStateOf(initial.title) }
        var cat by remember(initial) { mutableStateOf(initial.category) }
        var description by remember(initial) { mutableStateOf(initial.description) }
        var related by remember(initial) { mutableStateOf(initial.related) }
        FormSheet(if (initial.id == 0L) "دستاورد جدید" else "ویرایش", { editing = null }, {
            if (title.isBlank()) "عنوان را وارد کنید."
            else {
                vm.save(initial.copy(title = title.trim(), category = cat, description = description.trim(), related = related.trim(),
                    createdAt = if (initial.id == 0L) System.currentTimeMillis() else initial.createdAt))
                null
            }
        }) {
            Field(title, { title = it }, "عنوان")
            Chips(learningCategories, cat, { it }) { cat = it }
            Field(description, { description = it }, "توضیحات", lines = 3)
            Field(related, { related = it }, "پروژه یا فعالیت مرتبط (اختیاری)")
        }
    }
    deleting?.let { l -> ConfirmDialog("حذف", "«${l.title}» حذف شود؟", "حذف", { vm.delete(l) }, { deleting = null }) }
}

data class PurchaseState(val purchases: List<Purchase>, val transactions: List<Transaction>)

@HiltViewModel
class PurchaseViewModel @Inject constructor(private val repo: FinanceRepository, messages: Messages) : BaseViewModel(messages) {
    val state = combine(repo.purchases, repo.transactions, ::PurchaseState).state()
    fun save(p: Purchase, link: ExpenseLink) = safely { repo.savePurchase(p, link) }
    fun delete(p: Purchase, alsoExpense: Boolean) = safely { repo.deletePurchase(p, alsoExpense) }
}

@Composable
fun PurchaseScreen(vm: PurchaseViewModel = hiltViewModel()) {
    val state = vm.state.collectAsStateWithLifecycle().value ?: return Loading()
    val today = rememberToday()
    var monthly by rememberSaveable { mutableStateOf(false) }
    var anchor by rememberSaveable(today) { mutableLongStateOf(today) }
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(ALL) }
    var editing by remember { mutableStateOf<Purchase?>(null) }
    var deleting by remember { mutableStateOf<Purchase?>(null) }
    val range = periodRange(monthly, anchor)
    val list = state.purchases.filter {
        it.date in range && (category == ALL || it.category == category) &&
            (query.isBlank() || it.name.contains(query.trim(), true) || it.description.contains(query.trim(), true))
    }

    Page("دفتر خرید", "خرید جدید", {
        editing = Purchase(name = "", price = 0, date = if (today in range) today else range.first, category = purchaseCategories.last())
    }) {
        item { Chips(listOf(false, true), monthly, { if (it) "ماهانه" else "هفتگی" }) { monthly = it } }
        item { PeriodSwitcher(periodTitle(monthly, anchor), { anchor = shiftPeriod(monthly, anchor, -1) }, { anchor = shiftPeriod(monthly, anchor, 1) }) }
        item { Field(query, { query = it }, "جستجو") }
        item { Chips(listOf(ALL) + purchaseCategories, category, { it }) { category = it } }
        item { GlassCard(tint = 0) { Stat("جمع خریدهای نمایش‌داده‌شده", formatToman(list.sumOf { it.price })) } }
        if (list.isEmpty()) item { EmptyState(Icons.Rounded.ShoppingBag, "خریدی پیدا نشد", "خریدهای این دوره اینجا نمایش داده می‌شوند.") }
        items(list, key = { it.id }) { p ->
            GlassCard {
                Text(p.name, style = MaterialTheme.typography.titleMedium)
                Muted("${p.category} · ${formatDate(p.date)}")
                if (p.description.isNotBlank()) Muted(p.description)
                Text(formatToman(p.price), fontWeight = FontWeight.Bold)
                Muted(if (p.transactionId != null) "در هزینه‌ها ثبت شده" else "فقط در دفتر خرید")
                Row(Modifier.align(Alignment.End)) {
                    IconAction(Icons.Rounded.Edit, "ویرایش", { editing = p })
                    IconAction(Icons.Rounded.DeleteOutline, "حذف", { deleting = p })
                }
            }
        }
    }

    editing?.let { p -> PurchaseForm(p, state, { editing = null }) { item, link -> vm.save(item, link); anchor = item.date } }
    deleting?.let { p ->
        if (p.transactionId == null) {
            ConfirmDialog("حذف خرید", "«${p.name}» حذف شود؟", "حذف", { vm.delete(p, false) }, { deleting = null })
        } else {
            ConfirmDialog(
                "حذف خرید", "این خرید به یک هزینه وصل است. هزینه هم حذف شود؟", "فقط حذف خرید",
                { vm.delete(p, false) }, { deleting = null }, extra = "حذف خرید و هزینه" to { vm.delete(p, true) },
            )
        }
    }
}

private enum class LinkChoice(val label: String) { NONE("بدون ثبت مالی"), CREATE("ثبت به‌عنوان هزینه"), EXISTING("اتصال به هزینهٔ موجود") }

@Composable
private fun PurchaseForm(initial: Purchase, state: PurchaseState, onDismiss: () -> Unit, onSave: (Purchase, ExpenseLink) -> Unit) {
    var name by remember { mutableStateOf(initial.name) }
    var price by remember { mutableStateOf(if (initial.price > 0) initial.price.toString() else "") }
    var date by remember { mutableLongStateOf(initial.date) }
    var category by remember { mutableStateOf(initial.category) }
    var description by remember { mutableStateOf(initial.description) }
    var choice by remember {
        mutableStateOf(
            when {
                initial.id == 0L -> LinkChoice.NONE
                initial.transactionId == null -> LinkChoice.NONE
                initial.ownsTransaction -> LinkChoice.CREATE
                else -> LinkChoice.EXISTING
            },
        )
    }
    var existing by remember { mutableStateOf(initial.transactionId) }
    val taken = state.purchases.filter { it.id != initial.id }.mapNotNull { it.transactionId }.toSet()
    val free = state.transactions.filter { it.type == TxType.EXPENSE && it.id !in taken }
    // A purchase already linked to a manual expense must not create a second one.
    val choices = if (initial.transactionId != null && !initial.ownsTransaction) listOf(LinkChoice.NONE, LinkChoice.EXISTING) else LinkChoice.entries

    FormSheet(if (initial.id == 0L) "خرید جدید" else "ویرایش خرید", onDismiss, {
        val value = parseAmount(price)
        val link = when (choice) {
            LinkChoice.NONE -> ExpenseLink.None
            LinkChoice.CREATE -> ExpenseLink.Create
            LinkChoice.EXISTING -> existing?.takeIf { id -> free.any { it.id == id } }?.let { ExpenseLink.Existing(it) }
        }
        when {
            name.isBlank() -> "نام کالا را وارد کنید."
            value == null -> "قیمت باید عددی بزرگ‌تر از صفر باشد."
            link == null -> "یک هزینه را از فهرست انتخاب کنید."
            else -> {
                onSave(initial.copy(name = name.trim(), price = value, date = date, category = category, description = description.trim(),
                    createdAt = if (initial.id == 0L) System.currentTimeMillis() else initial.createdAt), link)
                null
            }
        }
    }) {
        Field(name, { name = it }, "نام کالا")
        Field(price, { price = it }, "قیمت (تومان)", number = true)
        parseAmount(price)?.let { Muted(formatToman(it)) }
        DateField("تاریخ خرید", date) { date = it }
        Chips(purchaseCategories, category, { it }) { category = it }
        Field(description, { description = it }, "توضیحات (اختیاری)", lines = 2)
        Muted("ارتباط با مدیریت مالی")
        Chips(choices, choice, { it.label }) { choice = it }
        if (initial.ownsTransaction && initial.transactionId != null && choice != LinkChoice.CREATE) {
            Muted("هزینه‌ای که این خرید ساخته بود حذف می‌شود.")
        }
        if (choice == LinkChoice.EXISTING) {
            if (free.isEmpty()) Muted("هزینهٔ آزادی برای اتصال وجود ندارد.")
            // Nearest dates first, to keep the list short.
            free.sortedBy { kotlin.math.abs(it.date - date) }.take(15).forEach { t ->
                Capsule("${t.title} · ${formatToman(t.amount)} · ${formatShortDate(t.date)}", { existing = t.id },
                    Modifier.fillMaxWidth(), if (existing == t.id) azure else null)
            }
        }
    }
}
