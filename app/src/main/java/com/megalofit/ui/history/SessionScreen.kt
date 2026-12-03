package com.megalofit.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.megalofit.data.FitRepository
import com.megalofit.data.SessionSet
import com.megalofit.ui.components.ScreenHeader
import com.megalofit.ui.components.Stepper
import com.megalofit.ui.components.rememberRepository
import com.megalofit.util.formatElapsed
import com.megalofit.util.formatKg
import com.megalofit.util.formatSessionDate
import com.megalofit.util.parseKg
import com.megalofit.util.plural
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SessionViewModel(private val repo: FitRepository, sessionId: Long) : ViewModel() {
    val session = repo.observeSession(sessionId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val sets = repo.observeSessionSets(sessionId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun update(set: SessionSet) {
        viewModelScope.launch { repo.updateSessionSet(set) }
    }

    fun delete(id: Long, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.deleteSession(id)
            onDone()
        }
    }
}

/** Series seguidas del mismo ejercicio, para pintarlas juntas. */
private data class ExerciseBlock(val name: String, val sets: List<SessionSet>)

private fun List<SessionSet>.toBlocks(): List<ExerciseBlock> {
    val blocks = mutableListOf<ExerciseBlock>()
    for (set in this) {
        val last = blocks.lastOrNull()
        if (last != null && last.sets.last().exerciseName == set.exerciseName && last.sets.last().exerciseId == set.exerciseId) {
            blocks[blocks.lastIndex] = last.copy(sets = last.sets + set)
        } else {
            blocks += ExerciseBlock(set.exerciseName, listOf(set))
        }
    }
    return blocks
}

@Composable
fun SessionScreen(sessionId: Long, onBack: () -> Unit) {
    val repo = rememberRepository()
    val vm = viewModel(key = "session-$sessionId") { SessionViewModel(repo, sessionId) }
    val session by vm.session.collectAsStateWithLifecycle()
    val sets by vm.sets.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<SessionSet?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme

    val s = session
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = s?.routineName ?: "",
            subtitle = s?.let { formatSessionDate(it.startedAt) },
            onBack = onBack,
            actions = {
                IconButton(onClick = { confirmDelete = true }, enabled = s != null) {
                    Icon(Icons.Default.Delete, contentDescription = "Borrar entreno")
                }
            },
        )
        if (s == null) return@Column

        val volume = sets.sumOf { set -> set.weightKg?.let { it * set.reps } ?: 0.0 }
        Text(
            buildList {
                add(formatElapsed(s.durationMs))
                add(plural(sets.size, "serie", "series"))
                if (volume > 0) add("${formatKg(volume)} kg en total")
                if (!s.completed) add("incompleto")
            }.joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Text(
            "Toca una serie para anotar repeticiones y peso.",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(sets.toBlocks(), key = { it.sets.first().id }) { block ->
                Surface(color = scheme.surfaceContainer, shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                        Text(
                            block.name,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                        block.sets.forEach { set -> SetRow(set) { editing = set } }
                    }
                }
            }
        }
    }

    editing?.let { set ->
        EditSetDialog(
            set = set,
            onDismiss = { editing = null },
            onSave = {
                vm.update(it)
                editing = null
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = scheme.surfaceContainerHigh,
            title = { Text("¿Borrar este entreno?") },
            text = { Text("Se borrará del historial con todas sus series. No se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        vm.delete(sessionId, onBack)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = scheme.error),
                ) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun SetRow(set: SessionSet, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Serie ${set.setNumber}", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
        Text(
            if (set.isTimed) "${set.workSeconds} s" else "${set.reps} reps",
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.End,
        )
        Text(
            set.weightKg?.let { "${formatKg(it)} kg" } ?: "—",
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            color = if (set.weightKg != null) scheme.primary else scheme.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun EditSetDialog(set: SessionSet, onDismiss: () -> Unit, onSave: (SessionSet) -> Unit) {
    var reps by rememberSaveable { mutableIntStateOf(set.reps) }
    var weight by rememberSaveable { mutableStateOf(set.weightKg?.let(::formatKg).orEmpty()) }
    val parsed = parseKg(weight)
    val weightValid = weight.isBlank() || parsed != null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("${set.exerciseName} · serie ${set.setNumber}") },
        text = {
            Column {
                if (!set.isTimed) {
                    Stepper(
                        label = "Repeticiones",
                        value = "$reps",
                        onMinus = { reps = (reps - 1).coerceAtLeast(0) },
                        onPlus = { reps += 1 },
                    )
                    Spacer(Modifier.height(16.dp))
                }
                OutlinedTextField(
                    value = weight,
                    onValueChange = { weight = it },
                    label = { Text("Peso (kg)") },
                    placeholder = { Text("Vacío = sin peso") },
                    singleLine = true,
                    isError = !weightValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(set.copy(reps = reps, weightKg = if (weight.isBlank()) null else parsed)) },
                enabled = weightValid,
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
