package com.dailymind.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Database(
    entities = [
        TaskEntity::class,
        SubtaskEntity::class,
        EventCategoryEntity::class,
        EventEntity::class,
        ReminderEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class DailyMindDatabase : RoomDatabase() {
    abstract fun dailyMindDao(): DailyMindDao
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context
    ): DailyMindDatabase = Room.databaseBuilder(
        context,
        DailyMindDatabase::class.java,
        "dailymind.db"
    ).build()

    @Provides
    @Singleton
    fun provideDailyMindDao(database: DailyMindDatabase): DailyMindDao =
        database.dailyMindDao()
}
