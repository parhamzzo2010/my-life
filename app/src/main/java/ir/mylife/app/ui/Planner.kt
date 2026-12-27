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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.mylife.app.domain.*
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

data class PlannerState(val activities: List<Activity>, val patterns: Map<Long, DayPattern>)

@HiltViewModel
class PlannerViewModel @Inject constructor(private val repo: PlannerRepository, messages: Messages) : BaseViewModel(messages) {
    val state = combine(repo.activities, repo.patterns, ::PlannerState).state()
    fun save(a: Activity) = safely { repo.saveActivity(a) }
    fun delete(a: Activity) = safely { repo.deleteActivity(a.id) }
    fun setPattern(date: Long, p: DayPattern) = safely { repo.setPattern(date, p) }
    fun copy(items: List<Activity>) = safely("برنامهٔ هفتهٔ قبل کپی شد.") { repo.saveActivities(items) }
}

private enum class PlannerTab(val label: String) { DAY("برنامهٔ روز"), UNFINISHED("انجام‌نشده‌ها") }

@Composable
fun PlannerScreen(vm: PlannerViewModel = hiltViewModel()) {
    val state = vm.state.collectAsStateWithLifecycle().value ?: return Loading()
    val today = rememberToday()
    var selected by rememberSaveable(today) { mutableLongStateOf(today) }
    var tab by rememberSaveable { mutableStateOf(PlannerTab.DAY) }
    var period by rememberSaveable { mutableStateOf<Period?>(null) }
    var editing by remember { mutableStateOf<Activity?>(null) }
    var deleting by remember { mutableStateOf<Activity?>(null) }
    var moving by remember { mutableStateOf<Activity?>(null) }

    fun patternOf(date: Long) = state.patterns[date] ?: defaultPattern(date)
    val pattern = patternOf(selected)
    val week = PersianCalendar.weekStart(selected)
    val dayAll = state.activities.filter { it.date == selected }
    val shown = dayAll.filter { it.pattern == pattern && (period == null || it.period == period) }
    val hidden = dayAll.count { it.pattern != pattern }
    val open = unfinished(state.activities, today)

    fun newActivity(date: Long) = Activity(title = "", date = date, pattern = patternOf(date), period = period ?: Period.MORNING)

    val row: @Composable (Activity, Boolean) -> Unit = { a, showDate ->
        ActivityRow(
            a, showDate,
            onToggle = { vm.save(a.copy(done = !a.done)) },
            onEdit = { editing = a },
            onMove = if (a.done) null else ({ moving = a }),
            onDelete = { deleting = a },
        )
    }

    Page("برنامهٔ هفتگی", "فعالیت جدید", { editing = newActivity(selected) }) {
        item { Chips(PlannerTab.entries, tab, { if (it == PlannerTab.UNFINISHED) "${it.label} (${open.size.fa()})" else it.label }) { tab = it } }
        if (tab == PlannerTab.DAY) {
            item { PeriodSwitcher(formatWeek(week), { selected -= 7 }, { selected += 7 }) }
            item { Chips((0..6).map { week + it }, selected, { PersianCalendar.dayNames[PersianCalendar.dayOfWeek(it)] }) { selected = it } }
            item { Muted(formatDate(selected) + if (selected == today) " (امروز)" else "") }
            item { SectionTitle("الگوی این روز") }
            item { Chips(DayPattern.entries, pattern, { it.label }) { vm.setPattern(selected, it) } }
            item { Chips(listOf<Period?>(null) + Period.entries, period, { it?.label ?: "همه" }) { period = it } }
            if (selected != today) {
                item { Capsule("کار پیش‌بینی‌نشده برای امروز", { selected = today; editing = newActivity(today) }, icon = Icons.Rounded.Bolt) }
            }
            if (hidden > 0) item { Muted("${hidden.fa()} فعالیت در الگوهای دیگر این روز نگه داشته شده است.") }
            if (shown.isEmpty()) {
                item { EmptyState(Icons.Rounded.EventAvailable, "فعالیتی ثبت نشده", "با دکمهٔ «فعالیت جدید» برنامه‌تان را بسازید.") }
                val previous = state.activities.filter { it.date in (week - 7)..(week - 1) }
                if (previous.isNotEmpty() && state.activities.none { it.date in week..week + 6 }) {
                    item {
                        Capsule("کپی برنامهٔ هفتهٔ قبل", {
                            vm.copy(previous.map { it.copy(id = 0, date = it.date + 7, done = false, createdAt = System.currentTimeMillis()) })
                        }, icon = Icons.Rounded.ContentCopy)
                    }
                }
            }
            Period.entries.forEach { p ->
                val list = shown.filter { it.period == p }
                if (list.isNotEmpty()) {
                    item(key = "h${p.name}") { SectionTitle(p.label) }
                    items(list, key = { it.id }) { row(it, false) }
                }
            }
        } else {
            if (open.isEmpty()) item { EmptyState(Icons.Rounded.TaskAlt, "کار عقب‌افتاده‌ای ندارید", "کارهای انجام‌نشدهٔ روزهای قبل اینجا می‌مانند.") }
            items(open, key = { it.id }) { row(it, true) }
        }
    }

    editing?.let { a -> ActivityForm(a, { editing = null }) { vm.save(it); selected = it.date; vm.setPattern(it.date, it.pattern) } }
    deleting?.let { a ->
        ConfirmDialog("حذف فعالیت", "«${a.title}» حذف شود؟", "حذف", { vm.delete(a) }, { deleting = null })
    }
    moving?.let { a ->
        DatePickerDialog(a.date, { day -> vm.save(a.copy(date = day, pattern = patternOf(day))) }) { moving = null }
    }
}

@Composable
private fun ActivityRow(a: Activity, showDate: Boolean, onToggle: () -> Unit, onEdit: () -> Unit, onMove: (() -> Unit)?, onDelete: () -> Unit) {
    GlassCard(tint = a.period.ordinal) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CheckCircle(a.done, onToggle)
            Column(Modifier.weight(1f)) {
                Text(a.title, style = MaterialTheme.typography.titleMedium, textDecoration = if (a.done) TextDecoration.LineThrough else null)
                if (a.description.isNotBlank()) Muted(a.description)
                Muted(listOfNotNull(a.type.label, a.period.label, a.pattern.label.takeIf { showDate }, formatDate(a.date).takeIf { showDate }).joinToString(" · "))
            }
        }
        Row(Modifier.align(Alignment.End)) {
            if (onMove != null) IconAction(Icons.Rounded.DriveFileMove, "انتقال به روز دیگر", onMove)
            IconAction(Icons.Rounded.Edit, "ویرایش", onEdit)
            IconAction(Icons.Rounded.DeleteOutline, "حذف", onDelete)
        }
    }
}

@Composable
private fun ActivityForm(initial: Activity, onDismiss: () -> Unit, onSave: (Activity) -> Unit) {
    var title by remember { mutableStateOf(initial.title) }
    var description by remember { mutableStateOf(initial.description) }
    var date by remember { mutableLongStateOf(initial.date) }
    var period by remember { mutableStateOf(initial.period) }
    var type by remember { mutableStateOf(initial.type) }
    var pattern by remember { mutableStateOf(initial.pattern) }
    FormSheet(if (initial.id == 0L) "فعالیت جدید" else "ویرایش فعالیت", onDismiss, {
        if (title.isBlank()) "عنوان را وارد کنید."
        else {
            onSave(initial.copy(title = title.trim(), description = description.trim(), date = date, period = period, type = type,
                pattern = pattern, createdAt = if (initial.id == 0L) System.currentTimeMillis() else initial.createdAt))
            null
        }
    }) {
        Field(title, { title = it }, "عنوان")
        Field(description, { description = it }, "توضیحات (اختیاری)", lines = 2)
        DateField("روز", date) { date = it }
        Muted("زمان روز")
        Chips(Period.entries, period, { it.label }) { period = it }
        Muted("نوع فعالیت")
        Chips(ActivityType.entries, type, { it.label }) { type = it }
        Muted("الگوی روز")
        Chips(DayPattern.entries, pattern, { it.label }) { pattern = it }
    }
}
