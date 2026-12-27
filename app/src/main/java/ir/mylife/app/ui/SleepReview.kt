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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.mylife.app.domain.*
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

@HiltViewModel
class SleepViewModel @Inject constructor(private val repo: JournalRepository, messages: Messages) : BaseViewModel(messages) {
    val state = repo.sleeps.state()
    fun save(s: Sleep) = safely { repo.saveSleep(s) }
    fun delete(s: Sleep) = safely { repo.deleteSleep(s.id) }
}

@Composable
private fun TimeStepper(label: String, minute: Int, onChange: (Int) -> Unit) {
    fun add(delta: Int) = onChange(Math.floorMod(minute + delta, 1440))
    Column {
        Muted(label)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            IconAction(Icons.Rounded.KeyboardDoubleArrowRight, "یک ساعت کمتر", { add(-60) })
            IconAction(Icons.Rounded.Remove, "پنج دقیقه کمتر", { add(-5) })
            Text(formatClock(minute), Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.headlineMedium)
            IconAction(Icons.Rounded.Add, "پنج دقیقه بیشتر", { add(5) })
            IconAction(Icons.Rounded.KeyboardDoubleArrowLeft, "یک ساعت بیشتر", { add(60) })
        }
    }
}

@Composable
fun SleepScreen(vm: SleepViewModel = hiltViewModel()) {
    val all = vm.state.collectAsStateWithLifecycle().value ?: return Loading()
    val today = rememberToday()
    var anchor by rememberSaveable(today) { mutableLongStateOf(today) }
    var editing by remember { mutableStateOf<Sleep?>(null) }
    var deleting by remember { mutableStateOf<Sleep?>(null) }
    val daily = dailySleep(all)
    val range = PersianCalendar.weekRange(anchor)
    val average = weeklySleepAverage(all, anchor)

    Page("پیگیری خواب", "ثبت خواب", { editing = Sleep(date = today, sleepMinute = 23 * 60, wakeMinute = 7 * 60) }) {
        item { PeriodSwitcher(formatWeek(anchor), { anchor -= 7 }, { anchor += 7 }) }
        item {
            GlassCard(tint = 2) {
                Muted("میانگین خواب روزانه در این هفته")
                Text(average?.let(::formatDuration) ?: "ثبت نشده", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Stat("جمع خواب هفته", formatDuration(daily.filterKeys { it in range }.values.sum()))
                Stat("جمع کل خواب ثبت‌شده", formatDuration(daily.values.sum()))
            }
        }
        item {
            GlassCard {
                range.forEach { day ->
                    Stat(PersianCalendar.dayNames[PersianCalendar.dayOfWeek(day)], daily[day]?.let(::formatDuration) ?: "—")
                    LinearProgressIndicator(progress = { ((daily[day] ?: 0) / 600f).coerceAtMost(1f) }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        item { SectionTitle("تاریخچه") }
        if (all.isEmpty()) item { EmptyState(Icons.Rounded.Bedtime, "خوابی ثبت نشده", "فقط ساعت خواب و بیداری را وارد کنید.") }
        items(all, key = { it.id }) { s ->
            GlassCard {
                Text(formatDate(s.date), style = MaterialTheme.typography.titleSmall)
                Muted("خواب ${formatClock(s.sleepMinute)} · بیداری ${formatClock(s.wakeMinute)}")
                Text(formatDuration(sleepDuration(s.sleepMinute, s.wakeMinute)), fontWeight = FontWeight.Bold)
                Row(Modifier.align(Alignment.End)) {
                    IconAction(Icons.Rounded.Edit, "ویرایش", { editing = s })
                    IconAction(Icons.Rounded.DeleteOutline, "حذف", { deleting = s })
                }
            }
        }
    }

    editing?.let { initial ->
        var date by remember(initial) { mutableLongStateOf(initial.date) }
        var sleep by remember(initial) { mutableIntStateOf(initial.sleepMinute) }
        var wake by remember(initial) { mutableIntStateOf(initial.wakeMinute) }
        FormSheet(if (initial.id == 0L) "ثبت خواب" else "ویرایش خواب", { editing = null }, {
            if (sleep == wake) "ساعت خواب و بیداری نباید یکسان باشد."
            else {
                vm.save(initial.copy(date = date, sleepMinute = sleep, wakeMinute = wake))
                anchor = date
                null
            }
        }) {
            DateField("روز بیدار شدن", date) { date = it }
            TimeStepper("ساعت خوابیدن", sleep) { sleep = it }
            TimeStepper("ساعت بیدار شدن", wake) { wake = it }
            Muted("مدت: ${formatDuration(sleepDuration(sleep, wake))}")
        }
    }
    deleting?.let { s -> ConfirmDialog("حذف خواب", "این رکورد حذف شود؟", "حذف", { vm.delete(s) }, { deleting = null }) }
}

data class ReviewState(
    val activities: List<Activity>,
    val learnings: List<Learning>,
    val transactions: List<Transaction>,
    val reviews: List<Review>,
    val checklist: List<ChecklistItem>,
)

@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val planner: PlannerRepository,
    journal: JournalRepository,
    finance: FinanceRepository,
    messages: Messages,
) : BaseViewModel(messages) {
    val state = combine(planner.activities, journal.learnings, finance.transactions, planner.reviews, planner.checklist, ::ReviewState).state()
    fun saveReview(r: Review) = safely("یادداشت ذخیره شد.") { planner.saveReview(r) }
    fun save(c: ChecklistItem) = safely { planner.saveChecklist(c) }
    fun delete(c: ChecklistItem) = safely { planner.deleteChecklist(c.id) }
}

private fun epochDayOfMillis(millis: Long): Long =
    Math.floorDiv(millis + java.util.TimeZone.getDefault().getOffset(millis), 86_400_000L)

@Composable
fun ReviewScreen(vm: ReviewViewModel = hiltViewModel()) {
    val state = vm.state.collectAsStateWithLifecycle().value ?: return Loading()
    val today = rememberToday()
    var week by rememberSaveable(today) { mutableLongStateOf(PersianCalendar.weekStart(today)) }
    var editing by remember { mutableStateOf<ChecklistItem?>(null) }
    var deleting by remember { mutableStateOf<ChecklistItem?>(null) }
    val range = week..week + 6
    val activities = state.activities.filter { it.date in range }
    val done = activities.filter { it.done }
    val notDone = activities.filter { !it.done }
    val learned = state.learnings.filter { epochDayOfMillis(it.createdAt) in range }
    val money = summarize(state.transactions.filter { it.date in range })
    val review = state.reviews.firstOrNull { it.weekStart == week } ?: Review(week)

    Page("مرور هفتگی") {
        item { PeriodSwitcher(formatWeek(week), { week -= 7 }, { week += 7 }) }
        item {
            GlassCard(tint = 3) {
                SectionTitle("انجام‌شده (${done.size.fa()})")
                if (done.isEmpty()) Muted("موردی نیست.")
                done.forEach { Text("• ${it.title}") }
            }
        }
        item {
            GlassCard(tint = 1) {
                SectionTitle("انجام‌نشده (${notDone.size.fa()})")
                if (notDone.isEmpty()) Muted("موردی نیست.")
                notDone.forEach { Text("• ${it.title}") }
            }
        }
        item {
            GlassCard(tint = 2) {
                SectionTitle("یادگیری‌ها و دستاوردها")
                if (learned.isEmpty()) Muted("در این هفته چیزی ثبت نشده.")
                learned.forEach { Text("• ${it.title}") }
            }
        }
        item {
            GlassCard {
                SectionTitle("خلاصهٔ مالی")
                Stat("هزینه", formatToman(money.expense))
                Stat("واریز به پس‌انداز", formatToman(money.saved))
                Stat("برداشت از پس‌انداز", formatToman(money.withdrawn))
                Stat("تغییر خالص پس‌انداز", formatToman(money.netSaving))
            }
        }
        item(key = "notes$week") {
            var notes by rememberSaveable(week, review.notes) { mutableStateOf(review.notes) }
            var goals by rememberSaveable(week, review.goals) { mutableStateOf(review.goals) }
            GlassCard {
                Field(notes, { notes = it }, "یادداشت شخصی هفته", lines = 3)
                Field(goals, { goals = it }, "هدف‌های هفتهٔ بعد", lines = 3)
                if (notes != review.notes || goals != review.goals) {
                    Capsule("ذخیرهٔ یادداشت‌ها", { vm.saveReview(Review(week, notes, goals)) }, fill = azure)
                }
            }
        }
        // Checklists belong to the week they are planned for.
        listOf(week to "چک‌لیست این هفته", week + 7 to "چک‌لیست هفتهٔ بعد").forEach { (target, title) ->
            item(key = "title$title") {
                SectionTitle(title)
                Capsule("مورد جدید", { editing = ChecklistItem(weekStart = target, title = "") }, icon = Icons.Rounded.Add)
            }
            val items = state.checklist.filter { it.weekStart == target }
            if (items.isEmpty()) item(key = "empty$title") { Muted("چک‌لیست خالی است.") }
            items(items, key = { it.id }) { c ->
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CheckCircle(c.done) { vm.save(c.copy(done = !c.done)) }
                        Text(c.title, Modifier.weight(1f), textDecoration = if (c.done) TextDecoration.LineThrough else null)
                    }
                    Row(Modifier.align(Alignment.End)) {
                        if (!c.done) IconAction(Icons.Rounded.DriveFileMove, "انتقال به هفتهٔ بعد", { vm.save(c.copy(weekStart = c.weekStart + 7)) })
                        IconAction(Icons.Rounded.Edit, "ویرایش", { editing = c })
                        IconAction(Icons.Rounded.DeleteOutline, "حذف", { deleting = c })
                    }
                }
            }
        }
    }

    editing?.let { initial ->
        var title by remember(initial) { mutableStateOf(initial.title) }
        FormSheet(if (initial.id == 0L) "مورد جدید" else "ویرایش مورد", { editing = null }, {
            if (title.isBlank()) "عنوان را وارد کنید."
            else {
                vm.save(initial.copy(title = title.trim(), createdAt = if (initial.id == 0L) System.currentTimeMillis() else initial.createdAt))
                null
            }
        }) { Field(title, { title = it }, "عنوان") }
    }
    deleting?.let { c -> ConfirmDialog("حذف", "«${c.title}» حذف شود؟", "حذف", { vm.delete(c) }, { deleting = null }) }
}
