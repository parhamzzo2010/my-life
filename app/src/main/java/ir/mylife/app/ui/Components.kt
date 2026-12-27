package ir.mylife.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import ir.mylife.app.domain.PersianCalendar
import ir.mylife.app.domain.fa
import ir.mylife.app.domain.formatDate
import java.util.Calendar
import java.util.GregorianCalendar

val LocalDateOverride = staticCompositionLocalOf<Long?> { null }

fun todayEpochDay(): Long {
    val c = GregorianCalendar()
    return PersianCalendar.gregorianToEpochDay(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
}

/** Refreshes after the app returns, so "today" is right past midnight. */
@Composable
fun rememberToday(): Long {
    val override = LocalDateOverride.current
    var today by remember { mutableLongStateOf(todayEpochDay()) }
    LifecycleResumeEffect(Unit) {
        today = todayEpochDay()
        onPauseOrDispose { }
    }
    return override ?: today
}

/** Scale feedback instead of the default ripple. */
fun Modifier.press(enabled: Boolean = true, role: Role = Role.Button, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.96f else 1f,
        if (LocalReducedMotion.current) snap() else spring(stiffness = 700f),
        label = "press",
    )
    graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (pressed) 0.85f else 1f }
        .clickable(source, indication = null, enabled = enabled, role = role, onClick = onClick)
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, tint: Int? = null, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val glass = LocalGlass.current
    val shape = RoundedCornerShape(24.dp)
    val fill = if (tint == null) Brush.linearGradient(listOf(glass.surface, glass.surface))
    else Brush.linearGradient(listOf(glass.tints[tint % glass.tints.size].copy(alpha = 0.92f), glass.surface))
    Column(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.press(onClick = onClick) else Modifier)
            .clip(shape)
            .background(fill)
            .border(1.5.dp, Brush.linearGradient(glass.edge), shape)
            .padding(16.dp),
        content = content,
    )
}

@Composable
fun Capsule(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, fill: Brush? = null, icon: ImageVector? = null) {
    val glass = LocalGlass.current
    Row(
        modifier
            .press(onClick = onClick)
            .clip(CircleShape)
            .background(fill ?: Brush.linearGradient(listOf(glass.surface, glass.surface)))
            .border(1.dp, Brush.linearGradient(glass.edge), CircleShape)
            .defaultMinSize(minHeight = 44.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (fill != null) Color.White else MaterialTheme.colorScheme.onSurface
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp), tint = color)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = color, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun <T> Chips(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options) { option ->
            Capsule(label(option), { onSelect(option) }, fill = if (option == selected) azure else null)
        }
    }
}

@Composable
fun IconAction(icon: ImageVector, description: String, onClick: () -> Unit, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Box(Modifier.size(44.dp).press(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun CheckCircle(done: Boolean, onToggle: () -> Unit) {
    IconAction(
        if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
        if (done) "علامت‌گذاری به‌عنوان انجام‌نشده" else "علامت‌گذاری به‌عنوان انجام‌شده",
        onToggle,
        if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Page frame: title, scrolling content, and an optional add button. */
@Composable
fun Page(title: String, addLabel: String? = null, onAdd: () -> Unit = {}, content: LazyListScope.() -> Unit) {
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "title") { Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
            content()
        }
        if (addLabel != null) {
            Capsule(addLabel, onAdd, Modifier.align(Alignment.BottomEnd).padding(16.dp).shadow(6.dp, CircleShape), coral, Icons.Rounded.Add)
        }
    }
}

@Composable
fun SectionTitle(text: String) = Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, color = LocalGlass.current.muted, style = MaterialTheme.typography.bodySmall)

@Composable
fun EmptyState(icon: ImageVector, title: String, hint: String) {
    GlassCard {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(40.dp), tint = LocalGlass.current.muted)
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Muted(hint)
        }
    }
}

@Composable
fun Loading() = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }

@Composable
fun Stat(label: String, value: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Muted(label)
        Text(value, color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun PeriodSwitcher(title: String, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // In right-to-left layout "previous" sits on the right.
        IconAction(Icons.Rounded.ChevronRight, "قبلی", onPrevious)
        Text(title, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall)
        IconAction(Icons.Rounded.ChevronLeft, "بعدی", onNext)
    }
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, label: String, lines: Int = 1, number: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= 4000) onChange(it) },
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = lines == 1,
        minLines = lines,
        shape = RoundedCornerShape(18.dp),
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text),
    )
}

/** Bottom sheet form. `onSave` returns a validation message, or null after saving. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormSheet(title: String, onDismiss: () -> Unit, onSave: () -> String?, content: @Composable ColumnScope.() -> Unit) {
    var error by remember { mutableStateOf<String?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Capsule("ذخیره", { error = onSave(); if (error == null) onDismiss() }, Modifier.weight(1f), azure)
                Capsule("انصراف", onDismiss)
            }
        }
    }
}

@Composable
fun ConfirmDialog(title: String, message: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, extra: Pair<String, () -> Unit>? = null) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Capsule(confirm, { onConfirm(); onDismiss() }, fill = coral)
                if (extra != null) Capsule(extra.first, { extra.second(); onDismiss() }, fill = coral)
                Capsule("انصراف", onDismiss)
            }
        },
    )
}

/** Jalali date picker. */
@Composable
fun DatePickerDialog(initial: Long, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val start = remember { PersianCalendar.fromEpochDay(initial) }
    var year by rememberSaveable { mutableIntStateOf(start.year) }
    var month by rememberSaveable { mutableIntStateOf(start.month) }
    val range = PersianCalendar.monthRange(year, month)
    val cells: List<Long?> = List(PersianCalendar.dayOfWeek(range.first)) { null } + range.toList()
    fun move(step: Int) {
        val (y, m) = PersianCalendar.nextMonth(year, month, step)
        year = y
        month = m
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        text = {
            Column {
                PeriodSwitcher("${PersianCalendar.monthNames[month - 1]} ${year.fa()}", { move(-1) }, { move(1) })
                Row { listOf("ش", "ی", "د", "س", "چ", "پ", "ج").forEach { Muted(it, Modifier.weight(1f).wrapContentWidth()) } }
                cells.chunked(7).forEach { week ->
                    Row {
                        for (i in 0..6) {
                            val day = week.getOrNull(i)
                            Box(
                                Modifier.weight(1f).height(40.dp)
                                    .then(if (day != null) Modifier.press { onPick(day); onDismiss() } else Modifier)
                                    .clip(CircleShape)
                                    .background(if (day == initial) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent),
                                contentAlignment = Alignment.Center,
                            ) { if (day != null) Text(PersianCalendar.fromEpochDay(day).day.fa()) }
                        }
                    }
                }
            }
        },
        confirmButton = { Capsule("انصراف", onDismiss) },
    )
}

@Composable
fun DateField(label: String, date: Long, onChange: (Long) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Capsule("$label: ${formatDate(date)}", { open = true }, Modifier.fillMaxWidth(), icon = Icons.Rounded.CalendarMonth)
    if (open) DatePickerDialog(date, onChange) { open = false }
}
