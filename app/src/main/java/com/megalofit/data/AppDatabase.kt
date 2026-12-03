package com.megalofit.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        Exercise::class,
        Routine::class,
        RoutineItem::class,
        WorkoutSession::class,
        SessionSet::class,
    ],
    version = 3,
    exportSchema = true,
    // Room genera las migraciones a partir de schemas/:
    // v2 añade las tablas del historial; v3 añade Exercise.credit.
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun routineDao(): RoutineDao
    abstract fun historyDao(): HistoryDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "megalofit.db").build()
    }
}
