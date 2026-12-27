package ir.mylife.app.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.mylife.app.BuildConfig
import ir.mylife.app.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class DashboardState(
    val activities: List<Activity>,
    val transactions: List<Transaction>,
    val learnings: List<Learning>,
    val sleeps: List<Sleep>,
    val patterns: Map<Long, DayPattern>,
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    planner: PlannerRepository, finance: FinanceRepository, journal: JournalRepository, messages: Messages,
) : BaseViewModel(messages) {
    val state = combine(planner.activities, finance.transactions, journal.learnings, journal.sleeps, planner.patterns, ::DashboardState).state()
}

@Composable
fun DashboardScreen(open: (Destination) -> Unit, vm: DashboardViewModel = hiltViewModel()) {
    val state = vm.state.collectAsStateWithLifecycle().value ?: return Loading()
    val today = rememberToday()
    val range = PersianCalendar.weekRange(today)
    fun active(a: Activity) = a.pattern == (state.patterns[a.date] ?: defaultPattern(a.date))
    // Completed work always counts; open work counts only under the day's selected pattern.
    val week = state.activities.filter { it.date in range && (it.done || active(it)) }
    val upcoming = week.filter { !it.done && it.date >= today }.sortedWith(compareBy({ it.date }, { it.period })).take(3)
    val money = summarize(state.transactions.filter { it.date in range })
    val overall = summarize(state.transactions)
    val average = weeklySleepAverage(state.sleeps, today)

    Page("داشبورد") {
        item {
            GlassCard(tint = 4) {
                Text(formatDate(today), style = MaterialTheme.typography.titleLarge)
                Muted("هفتهٔ ${formatWeek(today)}")
            }
        }
        item {
            GlassCard(onClick = { open(Destination.PLANNER) }) {
                SectionTitle("فعالیت‌های این هفته")
                if (week.isEmpty()) Muted("هنوز برنامه‌ای ننوشته‌اید. برای شروع لمس کنید.")
                else {
                    Stat("انجام‌شده", week.count { it.done }.fa())
                    Stat("باقی‌مانده", week.count { !it.done }.fa())
                    LinearProgressIndicator(progress = { week.count { it.done }.toFloat() / week.size }, modifier = Modifier.fillMaxWidth())
                }
                val late = unfinished(state.activities, today).size
                if (late > 0) Stat("عقب‌افتاده", late.fa(), LocalGlass.current.negative)
            }
        }
        if (upcoming.isNotEmpty()) {
            item {
                GlassCard(tint = 0, onClick = { open(Destination.PLANNER) }) {
                    SectionTitle("پیش رو")
                    upcoming.forEach { Stat(it.title, "${PersianCalendar.dayNames[PersianCalendar.dayOfWeek(it.date)]}، ${it.period.label}") }
                }
            }
        }
        item {
            GlassCard(tint = 3, onClick = { open(Destination.MONEY) }) {
                SectionTitle("پول در این هفته")
                if (state.transactions.isEmpty()) Muted("هنوز تراکنشی ثبت نشده.")
                else {
                    Stat("درآمد", formatToman(money.income), LocalGlass.current.positive)
                    Stat("هزینه", formatToman(money.expense), LocalGlass.current.negative)
                    Stat("پس‌انداز کل", formatToman(overall.netSaving))
                    Stat("موجودی قابل خرج", formatToman(overall.available))
                }
            }
        }
        item {
            GlassCard(tint = 2, onClick = { open(Destination.LEARNING) }) {
                SectionTitle("یادگیری و دستاوردها")
                if (state.learnings.isEmpty()) Muted("اولین دستاوردتان را ثبت کنید.")
                else {
                    Stat("تعداد کل", state.learnings.size.fa())
                    Stat("آخرین مورد", state.learnings.first().title.take(30))
                }
            }
        }
        item {
            GlassCard(tint = 1, onClick = { open(Destination.SLEEP) }) {
                SectionTitle("خواب")
                if (average == null) Muted("خوابی برای این هفته ثبت نشده.")
                else Stat("میانگین روزانهٔ این هفته", formatDuration(average))
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Capsule("ثبت خرید", { open(Destination.PURCHASES) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.ShoppingBag)
                Capsule("مرور هفته", { open(Destination.REVIEW) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Insights)
            }
        }
    }
}

/** A file the user picked, already validated and waiting for confirmation. */
data class PendingImport(val snapshot: Snapshot, val replace: Boolean)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repo: BackupRepository,
    private val themes: ThemeStore,
    private val appDateStore: AppDateStore,
    @ApplicationContext private val context: Context,
    messages: Messages,
) : BaseViewModel(messages) {
    val theme = themes.mode
    val dateOverride = appDateStore.override
    val info = MutableStateFlow<Pair<Snapshot, Long>?>(null)
    val pending = MutableStateFlow<PendingImport?>(null)

    fun setTheme(mode: ThemeMode) = themes.set(mode)
    fun setAppDate(epochDay: Long) = appDateStore.set(epochDay)
    fun useSystemDate() = appDateStore.useSystemDate()

    fun refresh() = safely { info.value = repo.snapshot() to repo.databaseSizeBytes() }

    private suspend fun write(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        val stream = checkNotNull(context.contentResolver.openOutputStream(uri, "wt")) { "فایل باز نشد." }
        stream.use { it.write(text.toByteArray()) }
    }

    fun backup(uri: Uri) = safely("پشتیبان ذخیره شد.") { write(uri, BackupCodec.encode(repo.snapshot())) }

    fun exportCsv(uri: Uri) = safely("خروجی تراکنش‌ها ذخیره شد.") { write(uri, transactionsCsv(repo.snapshot().transactions)) }

    fun read(uri: Uri, replace: Boolean) = safely {
        val snapshot = withContext(Dispatchers.IO) {
            val bytes = checkNotNull(context.contentResolver.openInputStream(uri)) { "فایل باز نشد." }.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    check(out.size() <= 10_000_000) { "فایل بیش از حد بزرگ است." }
                }
                out.toByteArray()
            }
            runCatching { BackupCodec.decode(String(bytes)) }.getOrElse { error("این فایل پشتیبان معتبر MyLife نیست.") }
        }
        pending.value = PendingImport(snapshot, replace)
    }

    /** Keeps one copy of the data as it was before any destructive step. */
    private suspend fun safetyCopy() {
        val text = BackupCodec.encode(repo.snapshot())
        withContext(Dispatchers.IO) { File(context.filesDir, SAFETY_FILE).writeText(text) }
    }

    fun apply(p: PendingImport) = safely("اطلاعات بازیابی شد.") {
        safetyCopy()
        repo.replaceAll(if (p.replace) p.snapshot else BackupCodec.merge(repo.snapshot(), p.snapshot))
        info.value = repo.snapshot() to repo.databaseSizeBytes()
    }

    fun erase() = safely("همهٔ اطلاعات پاک شد.") {
        safetyCopy()
        repo.replaceAll(Snapshot())
        info.value = repo.snapshot() to repo.databaseSizeBytes()
    }

    fun undo() = safely {
        val file = File(context.filesDir, SAFETY_FILE)
        check(file.exists()) { "نسخهٔ قبلی وجود ندارد." }
        val snapshot = withContext(Dispatchers.IO) { BackupCodec.decode(file.readText()) }
        pending.value = PendingImport(snapshot, replace = true)
    }

    private companion object { const val SAFETY_FILE = "safety-copy.json" }
}

@Composable
fun SettingsScreen(vm: SettingsViewModel = hiltViewModel()) {
    val theme by vm.theme.collectAsStateWithLifecycle()
    val dateOverride by vm.dateOverride.collectAsStateWithLifecycle()
    val info by vm.info.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    var eraseStep by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { vm.refresh() }
    val today = rememberToday()

    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::backup) }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { it?.let(vm::exportCsv) }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { vm.read(it, true) } }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { vm.read(it, false) } }

    Page("تنظیمات") {
        item {
            GlassCard {
                SectionTitle("پوسته")
                Chips(ThemeMode.entries, theme, { it.label }, vm::setTheme)
            }
        }
        item {
            GlassCard {
                SectionTitle("تاریخ برنامه")
                Muted(if (dateOverride == null) "تاریخ برنامه از تقویم دستگاه گرفته می‌شود." else "تاریخ دستی فعال است و در تمام بخش‌های برنامه استفاده می‌شود.")
                DateField("تاریخ مبنای برنامه", dateOverride ?: today, vm::setAppDate)
                Capsule("استفاده از تاریخ خودکار سیستم", { vm.useSystemDate() }, Modifier.fillMaxWidth(), icon = Icons.Rounded.EventAvailable)
            }
        }
        item {
            GlassCard {
                SectionTitle("پشتیبان‌گیری و انتقال")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Capsule("ساخت فایل پشتیبان", { backup.launch("mylife-backup-$today.json") }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Backup)
                    Capsule("بازیابی (جایگزینی همه‌چیز)", { restore.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Restore)
                    Capsule("درون‌ریزی (افزودن به اطلاعات فعلی)", { import.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.FileDownload)
                    Capsule("خروجی تراکنش‌ها برای اکسل", { csv.launch("mylife-transactions-$today.csv") }, Modifier.fillMaxWidth(), icon = Icons.Rounded.TableView)
                    Capsule("برگشت به پیش از آخرین تغییر کلی", { vm.undo() }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Undo)
                }
            }
        }
        item {
            GlassCard {
                SectionTitle("پایگاه داده")
                info?.let { (data, size) ->
                    Stat("تعداد رکوردها", data.recordCount.fa())
                    Stat("فعالیت‌ها", data.activities.size.fa())
                    Stat("تراکنش‌ها", data.transactions.size.fa())
                    Stat("خریدها", data.purchases.size.fa())
                    Stat("حجم", "${((size + 1023) / 1024).toString().faDigits()} کیلوبایت")
                }
                Capsule("پاک کردن همهٔ اطلاعات", { eraseStep = 1 }, fill = coral, icon = Icons.Rounded.DeleteForever)
            }
        }
        item {
            GlassCard {
                SectionTitle("دربارهٔ برنامه")
                Stat("نام", "MyLife")
                Stat("نسخه", BuildConfig.VERSION_NAME.faDigits())
                Muted("اطلاعات فقط روی همین دستگاه نگه داشته می‌شود و برنامه به اینترنت دسترسی ندارد.")
            }
        }
    }

    pending?.let { p ->
        ConfirmDialog(
            if (p.replace) "جایگزینی اطلاعات" else "افزودن اطلاعات",
            "فایل ${p.snapshot.recordCount.fa()} رکورد دارد. " +
                if (p.replace) "همهٔ اطلاعات فعلی با آن جایگزین می‌شود." else "رکوردها به اطلاعات فعلی اضافه می‌شوند.",
            "تأیید", { vm.apply(p) }, { vm.pending.value = null },
        )
    }
    if (eraseStep == 1) {
        AlertDialog(
            onDismissRequest = { eraseStep = 0 },
            title = { Text("پاک کردن همه‌چیز") },
            text = { Text("همهٔ برنامه‌ها، تراکنش‌ها و یادداشت‌ها حذف می‌شوند. ادامه می‌دهید؟") },
            confirmButton = { Capsule("ادامه", { eraseStep = 2 }, fill = coral) },
            dismissButton = { Capsule("انصراف", { eraseStep = 0 }) },
        )
    }
    if (eraseStep == 2) {
        ConfirmDialog("تأیید نهایی", "بهتر است اول فایل پشتیبان بسازید. حذف شود؟", "حذف همه", { vm.erase() }, { eraseStep = 0 })
    }
}
