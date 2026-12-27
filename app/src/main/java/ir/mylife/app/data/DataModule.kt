package ir.mylife.app.data

import android.content.Context
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import ir.mylife.app.domain.BackupRepository
import ir.mylife.app.domain.FinanceRepository
import ir.mylife.app.domain.JournalRepository
import ir.mylife.app.domain.PlannerRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): LifeDatabase =
        Room.databaseBuilder(context, LifeDatabase::class.java, DATABASE_NAME).build()

    @Provides
    fun dao(db: LifeDatabase): LifeDao = db.dao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun planner(impl: RoomPlannerRepository): PlannerRepository
    @Binds abstract fun finance(impl: RoomFinanceRepository): FinanceRepository
    @Binds abstract fun journal(impl: RoomJournalRepository): JournalRepository
    @Binds abstract fun backup(impl: RoomBackupRepository): BackupRepository
}
