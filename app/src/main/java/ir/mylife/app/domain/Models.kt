package ir.mylife.app.domain

enum class Period(val label: String) { MORNING("صبح"), NOON("ظهر"), AFTERNOON("عصر"), NIGHT("شب") }

enum class ActivityType(val label: String) { ESSENTIAL("ضروری"), OPTIONAL("اختیاری") }

enum class DayPattern(val label: String) { SCHOOL("مدرسه حضوری"), ONLINE("مدرسه آنلاین"), HOLIDAY("تعطیل") }

enum class TxType(val label: String) {
    INCOME("درآمد"), EXPENSE("هزینه"), SAVE("واریز به پس‌انداز"), WITHDRAW("برداشت از پس‌انداز")
}

val learningCategories = listOf("برنامه‌نویسی", "زبان انگلیسی", "هوش مصنوعی", "کامپیوتر", "رشد فردی", "سایر")
val purchaseCategories = listOf("پوشاک", "خوراکی", "محصولات دیجیتال", "وسایل شخصی", "سایر")
val incomeCategories = listOf("پول توجیبی", "حقوق", "هدیه", "فروش", "سایر")
val expenseCategories = listOf("خوراکی", "پوشاک", "اینترنت و موبایل", "حمل‌ونقل", "آموزش", "محصولات دیجیتال", "وسایل شخصی", "سایر")
val savingCategories = listOf("پس‌انداز عمومی", "هدف خرید", "سایر")

data class Activity(
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val date: Long,
    val period: Period = Period.MORNING,
    val type: ActivityType = ActivityType.ESSENTIAL,
    val pattern: DayPattern = DayPattern.SCHOOL,
    val done: Boolean = false,
    val createdAt: Long = 0,
)

data class Transaction(
    val id: Long = 0,
    val title: String,
    val amount: Long,
    val type: TxType,
    val date: Long,
    val category: String,
    val description: String = "",
    val createdAt: Long = 0,
)

data class Purchase(
    val id: Long = 0,
    val name: String,
    val price: Long,
    val date: Long,
    val category: String,
    val description: String = "",
    /** Purchases are never counted in reports; only the linked transaction is. */
    val transactionId: Long? = null,
    /** True when this purchase created the expense, so edits are kept in sync. */
    val ownsTransaction: Boolean = false,
    val createdAt: Long = 0,
)

data class Learning(
    val id: Long = 0,
    val title: String,
    val category: String,
    val description: String = "",
    val related: String = "",
    val createdAt: Long = 0,
)

/** `date` is the wake-up day. Times are minutes after midnight. */
data class Sleep(val id: Long = 0, val date: Long, val sleepMinute: Int, val wakeMinute: Int)

data class Review(val weekStart: Long, val notes: String = "", val goals: String = "")

data class ChecklistItem(
    val id: Long = 0,
    val weekStart: Long,
    val title: String,
    val done: Boolean = false,
    val createdAt: Long = 0,
)

/** Everything a backup contains. */
data class Snapshot(
    val activities: List<Activity> = emptyList(),
    val patterns: Map<Long, DayPattern> = emptyMap(),
    val transactions: List<Transaction> = emptyList(),
    val purchases: List<Purchase> = emptyList(),
    val learnings: List<Learning> = emptyList(),
    val sleeps: List<Sleep> = emptyList(),
    val reviews: List<Review> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList(),
) {
    val recordCount: Int
        get() = activities.size + patterns.size + transactions.size + purchases.size +
            learnings.size + sleeps.size + reviews.size + checklist.size
}
