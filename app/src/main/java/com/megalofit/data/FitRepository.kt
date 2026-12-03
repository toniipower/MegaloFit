package com.megalofit.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.room.withTransaction
import com.megalofit.timer.TimerState
import org.json.JSONArray
import java.util.Collections

/** Catálogo base, en orden de prioridad. exercises_wger.json lo genera tools/import_wger.py. */
private val SEED_FILES = listOf("exercises.json", "exercises_wger.json")

class FitRepository(private val db: AppDatabase, private val context: Context) {
    private val exercises = db.exerciseDao()
    private val routines = db.routineDao()
    private val history = db.historyDao()

    val allExercises = exercises.observeAll()
    val routineSummaries = routines.observeSummaries()

    // --- Catálogo ---------------------------------------------------------------------------

    /**
     * Carga el catálogo base de assets: añade los ejercicios nuevos y actualiza los que ya
     * estaban (por nombre), salvo los creados por ti. Va primero exercises.json (escrito a mano)
     * para que gane ante un duplicado.
     */
    suspend fun syncSeedExercises() {
        val seed = withContext(Dispatchers.IO) { SEED_FILES.flatMap(::readSeed) }.distinctBy { it.name }
        db.withTransaction {
            exercises.insertAll(seed)
            seed.forEach { exercises.refreshSeed(it.name, it.muscleGroup, it.equipment, it.description, it.credit) }
        }
    }

    private fun readSeed(file: String): List<Exercise> {
        val json = context.assets.open(file).bufferedReader().use { it.readText() }
        val array = JSONArray(json)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            Exercise(
                name = o.getString("name"),
                muscleGroup = o.getString("muscle"),
                equipment = o.optString("equipment", "Peso corporal"),
                description = o.optString("description", ""),
                credit = o.optString("credit", ""),
            )
        }
    }

    /** @return false si ya existe un ejercicio con ese nombre. */
    suspend fun addCustomExercise(name: String, muscle: String, equipment: String, description: String): Boolean =
        exercises.insert(
            Exercise(
                name = name.trim(),
                muscleGroup = muscle.trim(),
                equipment = equipment.trim().ifEmpty { "Peso corporal" },
                description = description.trim(),
                isCustom = true,
            )
        ) > 0

    suspend fun deleteExercise(exercise: Exercise) {
        if (exercise.isCustom) exercises.delete(exercise)
    }

    // --- Rutinas ----------------------------------------------------------------------------

    fun observeRoutine(id: Long) = routines.observeRoutine(id)
    fun observeItems(routineId: Long) = routines.observeItems(routineId)
    suspend fun getRoutine(id: Long) = routines.getRoutine(id)
    suspend fun getItems(routineId: Long) = routines.getItems(routineId)

    suspend fun createRoutine(name: String): Long = routines.insertRoutine(Routine(name = name.trim()))
    suspend fun updateRoutine(routine: Routine) = routines.updateRoutine(routine)
    suspend fun deleteRoutine(routine: Routine) = routines.deleteRoutine(routine)

    suspend fun addExercisesToRoutine(routineId: Long, exerciseIds: List<Long>) {
        var position = routines.nextPosition(routineId)
        routines.insertItems(exerciseIds.map { RoutineItem(routineId = routineId, exerciseId = it, position = position++) })
    }

    suspend fun updateItem(item: RoutineItem) = routines.updateItem(item)
    suspend fun deleteItem(item: RoutineItem) = routines.deleteItem(item)

    /** Mueve un ejercicio [delta] posiciones (-1 = antes, +1 = después). */
    suspend fun moveItem(routineId: Long, itemId: Long, delta: Int) {
        val list = routines.getItems(routineId).map { it.item }.toMutableList()
        val from = list.indexOfFirst { it.id == itemId }
        val to = from + delta
        if (from < 0 || to !in list.indices) return
        Collections.swap(list, from, to)
        routines.updateItems(list.mapIndexed { index, item -> item.copy(position = index) })
    }

    // --- Historial --------------------------------------------------------------------------

    val sessionSummaries = history.observeSummaries()
    fun observeSession(id: Long) = history.observeSession(id)
    fun observeSessionSets(sessionId: Long) = history.observeSets(sessionId)
    suspend fun updateSessionSet(set: SessionSet) = history.updateSet(set)
    suspend fun deleteSession(id: Long) = history.deleteSession(id)

    /**
     * Guarda en el historial las series hechas de [s]. Repeticiones según la rutina y peso el
     * de la última vez que hiciste ese ejercicio (se pueden corregir después).
     * @return el id del entrenamiento, o null si no había ninguna serie hecha.
     */
    suspend fun saveSession(s: TimerState, endedAt: Long = System.currentTimeMillis()): Long? {
        val done = s.completedWorkSteps()
        if (done.isEmpty()) return null
        return db.withTransaction {
            // La rutina o un ejercicio propio pueden haberse borrado durante el entrenamiento.
            val routineId = s.routineId.takeIf { routines.getRoutine(it) != null }
            val liveExercises = exercises.existingIds(done.map { it.exerciseId }.distinct()).toSet()
            val previous = liveExercises.associateWith { history.lastWeightedSets(it) }

            val sessionId = history.insertSession(
                WorkoutSession(
                    routineId = routineId,
                    routineName = s.routineName,
                    startedAt = s.startedAt,
                    endedAt = endedAt,
                    durationMs = s.elapsedMs,
                    completed = s.finished,
                )
            )
            history.insertSets(
                done.mapIndexed { i, step ->
                    val last = previous[step.exerciseId].orEmpty()
                    val weight = (last.firstOrNull { it.setNumber == step.setNumber } ?: last.lastOrNull())?.weightKg
                    SessionSet(
                        sessionId = sessionId,
                        exerciseId = step.exerciseId.takeIf { it in liveExercises },
                        exerciseName = step.exerciseName,
                        position = i,
                        setNumber = step.setNumber,
                        reps = if (step.isTimed) 0 else step.reps,
                        workSeconds = step.durationSec,
                        weightKg = weight,
                    )
                }
            )
            sessionId
        }
    }
}
