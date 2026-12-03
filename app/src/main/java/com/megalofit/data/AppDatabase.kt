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
    version = 2,
    exportSchema = true,
    // v2 solo añade las tablas del historial: Room genera la migración a partir de schemas/.
    autoMigrations = [AutoMigration(from = 1, to = 2)],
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
