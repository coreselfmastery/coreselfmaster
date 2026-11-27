package com.core.selfmastery.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.core.selfmastery.core.database.dao.DisciplineDao
import com.core.selfmastery.core.database.dao.JournalDao
import com.core.selfmastery.core.database.dao.MealDao
import com.core.selfmastery.core.database.dao.PracticeDao
import com.core.selfmastery.core.database.dao.TaskDao
import com.core.selfmastery.core.database.dao.TrackDao
import com.core.selfmastery.core.database.dao.WaterDao
import com.core.selfmastery.core.database.dao.WorkoutDao
import com.core.selfmastery.core.database.entity.DisciplineEntry
import com.core.selfmastery.core.database.entity.JournalEntry
import com.core.selfmastery.core.database.entity.MealEntry
import com.core.selfmastery.core.database.entity.PracticeSession
import com.core.selfmastery.core.database.entity.TaskEntity
import com.core.selfmastery.core.database.entity.TrackEntity
import com.core.selfmastery.core.database.entity.WaterEntry
import com.core.selfmastery.core.database.entity.WorkoutSession

@Database(
    entities = [
        DisciplineEntry::class,
        WaterEntry::class,
        TaskEntity::class,
        JournalEntry::class,
        WorkoutSession::class,
        PracticeSession::class,
        MealEntry::class,
        TrackEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class CoreDatabase : RoomDatabase() {
    abstract fun disciplineDao(): DisciplineDao
    abstract fun waterDao(): WaterDao
    abstract fun taskDao(): TaskDao
    abstract fun journalDao(): JournalDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun practiceDao(): PracticeDao
    abstract fun mealDao(): MealDao
    abstract fun trackDao(): TrackDao

    companion object {
        fun build(context: Context): CoreDatabase =
            Room.databaseBuilder(context, CoreDatabase::class.java, "core_self_mastery.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
