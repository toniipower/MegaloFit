package com.megalofit.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises ORDER BY muscleGroup, name")
    fun observeAll(): Flow<List<Exercise>>

    /** Ignora duplicados por nombre: así el catálogo base puede crecer en futuras versiones. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<Exercise>)

    /** Devuelve -1 si ya existe un ejercicio con ese nombre. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(exercise: Exercise): Long

    /** Refresca los datos de un ejercicio del catálogo base. Nunca toca los creados por ti. */
    @Query(
        """
        UPDATE exercises SET muscleGroup = :muscleGroup, equipment = :equipment,
            description = :description, credit = :credit
        WHERE name = :name AND isCustom = 0
        """
    )
    suspend fun refreshSeed(name: String, muscleGroup: String, equipment: String, description: String, credit: String)

    @Query("SELECT id FROM exercises WHERE id IN (:ids)")
    suspend fun existingIds(ids: List<Long>): List<Long>

    @Delete
    suspend fun delete(exercise: Exercise)
}

@Dao
interface RoutineDao {
    @Query(
        """
        SELECT r.*, (SELECT COUNT(*) FROM routine_items i WHERE i.routineId = r.id) AS exerciseCount
        FROM routines r ORDER BY r.createdAt DESC
        """
    )
    fun observeSummaries(): Flow<List<RoutineSummary>>

    @Query("SELECT * FROM routines WHERE id = :id")
    fun observeRoutine(id: Long): Flow<Routine?>

    @Query("SELECT * FROM routines WHERE id = :id")
    suspend fun getRoutine(id: Long): Routine?

    @Transaction
    @Query("SELECT * FROM routine_items WHERE routineId = :routineId ORDER BY position")
    fun observeItems(routineId: Long): Flow<List<RoutineItemWithExercise>>

    @Transaction
    @Query("SELECT * FROM routine_items WHERE routineId = :routineId ORDER BY position")
    suspend fun getItems(routineId: Long): List<RoutineItemWithExercise>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM routine_items WHERE routineId = :routineId")
    suspend fun nextPosition(routineId: Long): Int

    @Insert
    suspend fun insertRoutine(routine: Routine): Long

    @Update
    suspend fun updateRoutine(routine: Routine)

    @Delete
    suspend fun deleteRoutine(routine: Routine)

    @Insert
    suspend fun insertItems(items: List<RoutineItem>)

    @Update
    suspend fun updateItem(item: RoutineItem)

    @Update
    suspend fun updateItems(items: List<RoutineItem>)

    @Delete
    suspend fun deleteItem(item: RoutineItem)
}

@Dao
interface HistoryDao {
    @Query(
        """
        SELECT s.*,
            (SELECT COUNT(*) FROM session_sets x WHERE x.sessionId = s.id) AS setCount,
            (SELECT COALESCE(SUM(x.reps * x.weightKg), 0) FROM session_sets x
                WHERE x.sessionId = s.id AND x.weightKg IS NOT NULL) AS volumeKg
        FROM workout_sessions s ORDER BY s.startedAt DESC
        """
    )
    fun observeSummaries(): Flow<List<SessionSummary>>

    @Query("SELECT * FROM workout_sessions WHERE id = :id")
    fun observeSession(id: Long): Flow<WorkoutSession?>

    @Query("SELECT * FROM session_sets WHERE sessionId = :sessionId ORDER BY position")
    fun observeSets(sessionId: Long): Flow<List<SessionSet>>

    /** Las series de ese ejercicio en el último entrenamiento en que anotaste peso. */
    @Query(
        """
        SELECT * FROM session_sets WHERE exerciseId = :exerciseId AND sessionId = (
            SELECT x.sessionId FROM session_sets x JOIN workout_sessions s ON s.id = x.sessionId
            WHERE x.exerciseId = :exerciseId AND x.weightKg IS NOT NULL
            ORDER BY s.startedAt DESC LIMIT 1
        ) ORDER BY position
        """
    )
    suspend fun lastWeightedSets(exerciseId: Long): List<SessionSet>

    @Insert
    suspend fun insertSession(session: WorkoutSession): Long

    @Insert
    suspend fun insertSets(sets: List<SessionSet>)

    @Update
    suspend fun updateSet(set: SessionSet)

    @Query("DELETE FROM workout_sessions WHERE id = :id")
    suspend fun deleteSession(id: Long)
}
