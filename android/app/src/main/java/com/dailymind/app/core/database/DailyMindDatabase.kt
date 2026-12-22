package com.dailymind.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    version = 2,
    exportSchema = false
)
abstract class DailyMindDatabase : RoomDatabase() {
    abstract fun dailyMindDao(): DailyMindDao
}

/** v2: events can be marked done or cancelled (with an optional reason). Existing events stay scheduled. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE events ADD COLUMN status TEXT NOT NULL DEFAULT 'SCHEDULED'")
        db.execSQL("ALTER TABLE events ADD COLUMN cancelReason TEXT")
        db.execSQL("ALTER TABLE events ADD COLUMN statusAtEpochMs INTEGER")
    }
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
    ).addMigrations(MIGRATION_1_2).build()

    @Provides
    @Singleton
    fun provideDailyMindDao(database: DailyMindDatabase): DailyMindDao =
        database.dailyMindDao()
}
