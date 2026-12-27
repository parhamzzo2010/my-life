package ir.mylife.app.data

import android.content.Context
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.mylife.app.domain.*
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private fun ActivityEntity.toDomain() = Activity(id, title, description, date, period, type, pattern, done, createdAt)
private fun Activity.toEntity() = ActivityEntity(id, title, description, date, period, type, pattern, done, createdAt)
private fun TransactionEntity.toDomain() = Transaction(id, title, amount, type, date, category, description, createdAt)
private fun Transaction.toEntity() = TransactionEntity(id, title, amount, type, date, category, description, createdAt)
private fun PurchaseEntity.toDomain() = Purchase(id, name, price, date, category, description, transactionId, ownsTransaction, createdAt)
private fun Purchase.toEntity() = PurchaseEntity(id, name, price, date, category, description, transactionId, ownsTransaction, createdAt)
private fun LearningEntity.toDomain() = Learning(id, title, category, description, related, createdAt)
private fun Learning.toEntity() = LearningEntity(id, title, category, description, related, createdAt)
private fun SleepEntity.toDomain() = Sleep(id, date, sleepMinute, wakeMinute)
private fun Sleep.toEntity() = SleepEntity(id, date, sleepMinute, wakeMinute)
private fun ReviewEntity.toDomain() = Review(weekStart, notes, goals)
private fun Review.toEntity() = ReviewEntity(weekStart, notes, goals)
private fun ChecklistEntity.toDomain() = ChecklistItem(id, weekStart, title, done, createdAt)
private fun ChecklistItem.toEntity() = ChecklistEntity(id, weekStart, title, done, createdAt)

@Singleton
class RoomPlannerRepository @Inject constructor(private val dao: LifeDao) : PlannerRepository {
    override val activities = dao.activities().map { list -> list.map { it.toDomain() } }
    override val patterns = dao.patterns().map { list -> list.associate { it.date to it.pattern } }
    override val reviews = dao.reviews().map { list -> list.map { it.toDomain() } }
    override val checklist = dao.checklist().map { list -> list.map { it.toDomain() } }
    override suspend fun saveActivity(item: Activity) = dao.upsert(item.toEntity())
    override suspend fun saveActivities(items: List<Activity>) = dao.upsertActivities(items.map { it.toEntity() })
    override suspend fun deleteActivity(id: Long) = dao.deleteActivity(id)
    override suspend fun setPattern(date: Long, pattern: DayPattern) = dao.upsert(DayPatternEntity(date, pattern))
    override suspend fun saveReview(review: Review) = dao.upsert(review.toEntity())
    override suspend fun saveChecklist(item: ChecklistItem) = dao.upsert(item.toEntity())
    override suspend fun deleteChecklist(id: Long) = dao.deleteChecklist(id)
}

@Singleton
class RoomFinanceRepository @Inject constructor(private val db: LifeDatabase, private val dao: LifeDao) : FinanceRepository {
    override val transactions = dao.transactions().map { list -> list.map { it.toDomain() } }
    override val purchases = dao.purchases().map { list -> list.map { it.toDomain() } }

    private suspend fun current() = dao.allTransactions().map { it.toDomain() }

    override suspend fun saveTransaction(item: Transaction): Unit = db.withTransaction {
        savingsError(current(), item.id, item)?.let { error(it) }
        if (item.id != 0L) {
            // A manual edit wins over the purchase that created this expense.
            dao.purchaseForTransaction(item.id)?.let { p ->
                dao.upsert(p.copy(ownsTransaction = false, transactionId = item.id.takeIf { item.type == TxType.EXPENSE }))
            }
        }
        dao.upsert(item.toEntity())
    }

    override suspend fun deleteTransaction(id: Long): Unit = db.withTransaction {
        savingsError(current(), id, null)?.let { error(it) }
        dao.deleteTransaction(id)
    }

    override suspend fun savePurchase(item: Purchase, link: ExpenseLink): Unit = db.withTransaction {
        val old = if (item.id == 0L) null else dao.purchase(item.id)
        val ownedId = old?.takeIf { it.ownsTransaction }?.transactionId
        var newId: Long? = null
        var owns = false
        when (link) {
            ExpenseLink.None -> Unit
            ExpenseLink.Create -> {
                val expense = Transaction(
                    id = ownedId ?: 0, title = item.name, amount = item.price, type = TxType.EXPENSE, date = item.date,
                    category = if (item.category in expenseCategories) item.category else "سایر",
                    description = item.description, createdAt = item.createdAt,
                )
                newId = if (ownedId != null) {
                    dao.upsert(expense.toEntity())
                    ownedId
                } else dao.insert(expense.toEntity())
                owns = true
            }
            is ExpenseLink.Existing -> {
                val other = dao.purchaseForTransaction(link.transactionId)
                check(other == null || other.id == item.id) { "این هزینه قبلاً به خرید دیگری وصل شده است." }
                newId = link.transactionId
                owns = ownedId == link.transactionId
            }
        }
        dao.upsert(item.copy(transactionId = newId, ownsTransaction = owns).toEntity())
        if (ownedId != null && ownedId != newId) dao.deleteTransaction(ownedId)
    }

    override suspend fun deletePurchase(item: Purchase, alsoExpense: Boolean): Unit = db.withTransaction {
        dao.deletePurchase(item.id)
        val txId = item.transactionId
        if (alsoExpense && txId != null) dao.deleteTransaction(txId)
    }
}

@Singleton
class RoomJournalRepository @Inject constructor(private val dao: LifeDao) : JournalRepository {
    override val learnings = dao.learnings().map { list -> list.map { it.toDomain() } }
    override val sleeps = dao.sleeps().map { list -> list.map { it.toDomain() } }
    override suspend fun saveLearning(item: Learning) = dao.upsert(item.toEntity())
    override suspend fun deleteLearning(id: Long) = dao.deleteLearning(id)
    override suspend fun saveSleep(item: Sleep) = dao.upsert(item.toEntity())
    override suspend fun deleteSleep(id: Long) = dao.deleteSleep(id)
}

@Singleton
class RoomBackupRepository @Inject constructor(
    private val db: LifeDatabase,
    private val dao: LifeDao,
    @ApplicationContext private val context: Context,
) : BackupRepository {
    override suspend fun snapshot(): Snapshot = db.withTransaction {
        Snapshot(
            activities = dao.allActivities().map { it.toDomain() },
            patterns = dao.allPatterns().associate { it.date to it.pattern },
            transactions = dao.allTransactions().map { it.toDomain() },
            purchases = dao.allPurchases().map { it.toDomain() },
            learnings = dao.allLearnings().map { it.toDomain() },
            sleeps = dao.allSleeps().map { it.toDomain() },
            reviews = dao.allReviews().map { it.toDomain() },
            checklist = dao.allChecklist().map { it.toDomain() },
        )
    }

    override suspend fun replaceAll(snapshot: Snapshot): Unit = db.withTransaction {
        dao.clearPurchases()
        dao.clearTransactions()
        dao.clearActivities()
        dao.clearPatterns()
        dao.clearLearnings()
        dao.clearSleeps()
        dao.clearReviews()
        dao.clearChecklist()
        dao.insertTransactions(snapshot.transactions.map { it.toEntity() })
        dao.insertPurchases(snapshot.purchases.map { it.toEntity() })
        dao.upsertActivities(snapshot.activities.map { it.toEntity() })
        dao.insertPatterns(snapshot.patterns.map { DayPatternEntity(it.key, it.value) })
        dao.insertLearnings(snapshot.learnings.map { it.toEntity() })
        dao.insertSleeps(snapshot.sleeps.map { it.toEntity() })
        dao.insertReviews(snapshot.reviews.map { it.toEntity() })
        dao.insertChecklist(snapshot.checklist.map { it.toEntity() })
    }

    override fun databaseSizeBytes(): Long {
        val main = context.getDatabasePath(DATABASE_NAME)
        return listOf(main, java.io.File(main.path + "-wal")).sumOf { it.length() }
    }
}

const val DATABASE_NAME = "mylife.db"
