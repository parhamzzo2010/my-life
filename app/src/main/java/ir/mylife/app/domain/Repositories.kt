package ir.mylife.app.domain

import kotlinx.coroutines.flow.Flow

interface PlannerRepository {
    val activities: Flow<List<Activity>>
    val patterns: Flow<Map<Long, DayPattern>>
    val reviews: Flow<List<Review>>
    val checklist: Flow<List<ChecklistItem>>
    suspend fun saveActivity(item: Activity)
    suspend fun saveActivities(items: List<Activity>)
    suspend fun deleteActivity(id: Long)
    suspend fun setPattern(date: Long, pattern: DayPattern)
    suspend fun saveReview(review: Review)
    suspend fun saveChecklist(item: ChecklistItem)
    suspend fun deleteChecklist(id: Long)
}

/** How a purchase relates to money records. */
sealed interface ExpenseLink {
    data object None : ExpenseLink
    data object Create : ExpenseLink
    data class Existing(val transactionId: Long) : ExpenseLink
}

interface FinanceRepository {
    val transactions: Flow<List<Transaction>>
    val purchases: Flow<List<Purchase>>
    suspend fun saveTransaction(item: Transaction)
    suspend fun deleteTransaction(id: Long)
    suspend fun savePurchase(item: Purchase, link: ExpenseLink)
    suspend fun deletePurchase(item: Purchase, alsoExpense: Boolean)
}

interface JournalRepository {
    val learnings: Flow<List<Learning>>
    val sleeps: Flow<List<Sleep>>
    suspend fun saveLearning(item: Learning)
    suspend fun deleteLearning(id: Long)
    suspend fun saveSleep(item: Sleep)
    suspend fun deleteSleep(id: Long)
}

interface BackupRepository {
    suspend fun snapshot(): Snapshot
    /** Replaces all data atomically. */
    suspend fun replaceAll(snapshot: Snapshot)
    fun databaseSizeBytes(): Long
}
