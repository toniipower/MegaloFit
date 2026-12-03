package com.megalofit.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.megalofit.data.FitRepository
import com.megalofit.data.SessionSummary
import com.megalofit.ui.components.GridTile
import com.megalofit.ui.components.ScreenHeader
import com.megalofit.ui.components.rememberRepository
import com.megalofit.util.formatElapsed
import com.megalofit.util.formatKg
import com.megalofit.util.formatSessionDate
import com.megalofit.util.plural
import com.megalofit.util.startOfWeekMillis
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

class HistoryViewModel(repo: FitRepository) : ViewModel() {
    val sessions = repo.sessionSummaries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun HistoryScreen(onOpenSession: (Long) -> Unit) {
    val repo = rememberRepository()
    val vm = viewModel { HistoryViewModel(repo) }
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val list = sessions ?: return

    val weekStart = startOfWeekMillis()
    val thisWeek = list.count { it.session.startedAt >= weekStart }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Historial",
            subtitle = "${plural(list.size, "entreno", "entrenos")} · $thisWeek esta semana",
        )
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Aún no hay entrenos.\nAl terminar una rutina aparecerá aquí.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            return@Column
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(list, key = { it.session.id }) { SessionTile(it) { onOpenSession(it.session.id) } }
        }
    }
}

@Composable
private fun SessionTile(summary: SessionSummary, onClick: () -> Unit) {
    val s = summary.session
    val scheme = MaterialTheme.colorScheme
    GridTile(onClick = onClick) {
        Text(formatSessionDate(s.startedAt), style = MaterialTheme.typography.labelLarge, color = scheme.primary)
        Column {
            Text(s.routineName, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                "${formatElapsed(s.durationMs)} · ${plural(summary.setCount, "serie", "series")}",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            val extra = buildList {
                if (summary.volumeKg > 0) add("${formatKg(summary.volumeKg)} kg")
                if (!s.completed) add("incompleto")
            }
            if (extra.isNotEmpty()) {
                Text(extra.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}
