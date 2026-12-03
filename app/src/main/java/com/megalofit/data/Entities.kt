package com.megalofit.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "exercises", indices = [Index(value = ["name"], unique = true)])
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val muscleGroup: String,
    val equipment: String,
    val description: String = "",
    /** true = creado por el usuario (se puede borrar); false = viene del catálogo base. */
    val isCustom: Boolean = false,
    /** Autoría y licencia si el ejercicio viene de una fuente externa (p. ej. wger). Vacío = propio. */
    @ColumnInfo(defaultValue = "")
    val credit: String = "",
)

@Entity(tableName = "routines")
data class Routine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "routine_items",
    foreignKeys = [
        ForeignKey(
            entity = Routine::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Exercise::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("routineId"), Index("exerciseId")],
)
data class RoutineItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long,
    val exerciseId: Long,
    val position: Int,
    val sets: Int = 3,
    val reps: Int = 10,
    /** Segundos de trabajo por serie. 0 = ejercicio por repeticiones (avanzas tú con "Hecho"). */
    val workSeconds: Int = 0,
    val restSeconds: Int = 60,
) {
    val isTimed: Boolean get() = workSeconds > 0

    fun prescription(): String =
        if (isTimed) "$sets × ${workSeconds}s" else "$sets × $reps reps"
}

data class RoutineItemWithExercise(
    @Embedded val item: RoutineItem,
    @Relation(parentColumn = "exerciseId", entityColumn = "id")
    val exercise: Exercise,
)

data class RoutineSummary(
    @Embedded val routine: Routine,
    val exerciseCount: Int,
)

// --- Historial -----------------------------------------------------------------------------

/**
 * Un entrenamiento hecho. Guarda una copia del nombre de la rutina para que el historial
 * siga teniendo sentido aunque luego la renombres o la borres (routineId pasa a null).
 */
@Entity(
    tableName = "workout_sessions",
    foreignKeys = [
        ForeignKey(
            entity = Routine::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("routineId"), Index("startedAt")],
)
data class WorkoutSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long?,
    val routineName: String,
    /** Hora de reloj (epoch ms) a la que empezó. */
    val startedAt: Long,
    val endedAt: Long,
    /** Tiempo activo, sin contar las pausas. */
    val durationMs: Long,
    /** false = lo terminaste antes de acabar la rutina. */
    val completed: Boolean,
)

/** Una serie hecha dentro de un entrenamiento. Repeticiones y peso son editables después. */
@Entity(
    tableName = "session_sets",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSession::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Exercise::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("sessionId"), Index("exerciseId")],
)
data class SessionSet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: Long?,
    val exerciseName: String,
    /** Orden dentro del entrenamiento. */
    val position: Int,
    val setNumber: Int,
    /** Repeticiones hechas. 0 en series por tiempo. */
    val reps: Int,
    /** Segundos de trabajo. 0 en series por repeticiones. */
    val workSeconds: Int,
    /** null = sin peso (peso corporal o no anotado). */
    val weightKg: Double?,
) {
    val isTimed: Boolean get() = workSeconds > 0
}

data class SessionSummary(
    @Embedded val session: WorkoutSession,
    val setCount: Int,
    val volumeKg: Double,
)
