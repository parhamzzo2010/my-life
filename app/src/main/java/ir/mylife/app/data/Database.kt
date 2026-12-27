package ir.mylife.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import ir.mylife.app.domain.ActivityType
import ir.mylife.app.domain.DayPattern
import ir.mylife.app.domain.Period
import ir.mylife.app.domain.TxType
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "activities", indices = [Index("date")])
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val title: String,
    val description: String,
    val date: Long,
    val period: Period,
    val type: ActivityType,
    val pattern: DayPattern,
    val done: Boolean,
    val createdAt: Long,
)

@Entity(tableName = "day_patterns")
data class DayPatternEntity(@PrimaryKey val date: Long, val pattern: DayPattern)

@Entity(tableName = "transactions", indices = [Index("date")])
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val title: String,
    val amount: Long,
    val type: TxType,
    val date: Long,
    val category: String,
    val description: String,
    val createdAt: Long,
)

@Entity(
    tableName = "purchases",
    foreignKeys = [ForeignKey(
        entity = TransactionEntity::class,
        parentColumns = ["id"],
        childColumns = ["transactionId"],
        onDelete = ForeignKey.SET_NULL,
    )],
    indices = [Index("date"), Index("transactionId", unique = true)],
)
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    val price: Long,
    val date: Long,
    val category: String,
    val description: String,
    val transactionId: Long?,
    val ownsTransaction: Boolean,
    val createdAt: Long,
)

@Entity(tableName = "learnings")
data class LearningEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val title: String,
    val category: String,
    val description: String,
    val related: String,
    val createdAt: Long,
)

@Entity(tableName = "sleeps", indices = [Index("date")])
data class SleepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val date: Long,
    val sleepMinute: Int,
    val wakeMinute: Int,
)

@Entity(tableName = "reviews")
data class ReviewEntity(@PrimaryKey val weekStart: Long, val notes: String, val goals: String)

@Entity(tableName = "checklist", indices = [Index("weekStart")])
data class ChecklistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val weekStart: Long,
    val title: String,
    val done: Boolean,
    val createdAt: Long,
)

@Dao
interface LifeDao {
    @Query("SELECT * FROM activities ORDER BY date, period, createdAt") fun activities(): Flow<List<ActivityEntity>>
    @Query("SELECT * FROM activities") suspend fun allActivities(): List<ActivityEntity>
    @Upsert suspend fun upsert(item: ActivityEntity)
    @Upsert suspend fun upsertActivities(items: List<ActivityEntity>)
    @Query("DELETE FROM activities WHERE id = :id") suspend fun deleteActivity(id: Long)

    @Query("SELECT * FROM day_patterns") fun patterns(): Flow<List<DayPatternEntity>>
    @Query("SELECT * FROM day_patterns") suspend fun allPatterns(): List<DayPatternEntity>
    @Upsert suspend fun upsert(item: DayPatternEntity)
    @Insert suspend fun insertPatterns(items: List<DayPatternEntity>)

    @Query("SELECT * FROM transactions ORDER BY date DESC, createdAt DESC") fun transactions(): Flow<List<TransactionEntity>>
    @Query("SELECT * FROM transactions") suspend fun allTransactions(): List<TransactionEntity>
    @Insert suspend fun insert(item: TransactionEntity): Long
    @Upsert suspend fun upsert(item: TransactionEntity)
    @Insert suspend fun insertTransactions(items: List<TransactionEntity>)
    @Query("DELETE FROM transactions WHERE id = :id") suspend fun deleteTransaction(id: Long)

    @Query("SELECT * FROM purchases ORDER BY date DESC, createdAt DESC") fun purchases(): Flow<List<PurchaseEntity>>
    @Query("SELECT * FROM purchases") suspend fun allPurchases(): List<PurchaseEntity>
    @Query("SELECT * FROM purchases WHERE id = :id") suspend fun purchase(id: Long): PurchaseEntity?
    @Query("SELECT * FROM purchases WHERE transactionId = :txId") suspend fun purchaseForTransaction(txId: Long): PurchaseEntity?
    @Upsert suspend fun upsert(item: PurchaseEntity)
    @Insert suspend fun insertPurchases(items: List<PurchaseEntity>)
    @Query("DELETE FROM purchases WHERE id = :id") suspend fun deletePurchase(id: Long)

    @Query("SELECT * FROM learnings ORDER BY createdAt DESC") fun learnings(): Flow<List<LearningEntity>>
    @Query("SELECT * FROM learnings") suspend fun allLearnings(): List<LearningEntity>
    @Upsert suspend fun upsert(item: LearningEntity)
    @Insert suspend fun insertLearnings(items: List<LearningEntity>)
    @Query("DELETE FROM learnings WHERE id = :id") suspend fun deleteLearning(id: Long)

    @Query("SELECT * FROM sleeps ORDER BY date DESC, sleepMinute") fun sleeps(): Flow<List<SleepEntity>>
    @Query("SELECT * FROM sleeps") suspend fun allSleeps(): List<SleepEntity>
    @Upsert suspend fun upsert(item: SleepEntity)
    @Insert suspend fun insertSleeps(items: List<SleepEntity>)
    @Query("DELETE FROM sleeps WHERE id = :id") suspend fun deleteSleep(id: Long)

    @Query("SELECT * FROM reviews") fun reviews(): Flow<List<ReviewEntity>>
    @Query("SELECT * FROM reviews") suspend fun allReviews(): List<ReviewEntity>
    @Upsert suspend fun upsert(item: ReviewEntity)
    @Insert suspend fun insertReviews(items: List<ReviewEntity>)

    @Query("SELECT * FROM checklist ORDER BY createdAt, id") fun checklist(): Flow<List<ChecklistEntity>>
    @Query("SELECT * FROM checklist") suspend fun allChecklist(): List<ChecklistEntity>
    @Upsert suspend fun upsert(item: ChecklistEntity)
    @Insert suspend fun insertChecklist(items: List<ChecklistEntity>)
    @Query("DELETE FROM checklist WHERE id = :id") suspend fun deleteChecklist(id: Long)

    @Query("DELETE FROM activities") suspend fun clearActivities()
    @Query("DELETE FROM day_patterns") suspend fun clearPatterns()
    @Query("DELETE FROM purchases") suspend fun clearPurchases()
    @Query("DELETE FROM transactions") suspend fun clearTransactions()
    @Query("DELETE FROM learnings") suspend fun clearLearnings()
    @Query("DELETE FROM sleeps") suspend fun clearSleeps()
    @Query("DELETE FROM reviews") suspend fun clearReviews()
    @Query("DELETE FROM checklist") suspend fun clearChecklist()
}

/**
 * Schema version 1. When a table changes: raise the version and add a Migration in DataModule.
 * Destructive migration is intentionally never enabled, so user data cannot be wiped by an update.
 */
@Database(
    entities = [
        ActivityEntity::class, DayPatternEntity::class, TransactionEntity::class, PurchaseEntity::class,
        LearningEntity::class, SleepEntity::class, ReviewEntity::class, ChecklistEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class LifeDatabase : RoomDatabase() {
    abstract fun dao(): LifeDao
}
