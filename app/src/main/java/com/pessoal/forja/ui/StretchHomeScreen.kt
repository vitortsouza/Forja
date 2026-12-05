package com.pessoal.forja.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pessoal.forja.data.StretchEntity
import com.pessoal.forja.data.StretchRoutineEntity
import com.pessoal.forja.data.StretchSessionEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StretchHomeScreen(
    routines: List<StretchRoutineEntity>,
    stretches: List<StretchEntity>,
    sessions: List<StretchSessionEntity>,
    streak: Int,
    onStartRoutine: (StretchRoutineEntity) -> Unit,
    onCreateRoutine: (String, List<Int>, Int) -> Unit,
    onDeleteRoutine: (String) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Todos") }
    var selectedStretch by remember { mutableStateOf<StretchEntity?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<StretchRoutineEntity?>(null) }
    var newTitle by remember { mutableStateOf("") }
    var newQuery by remember { mutableStateOf("") }
    var newHold by remember { mutableStateOf(30) }
    var selectedIds by remember { mutableStateOf<Set<Int>>(emptySet()) }
    val areas = listOf("Todos") + routines.map { it.area }.distinct().sorted()
    val filteredRoutines = routines.filter { filter == "Todos" || it.area == filter }
    val filteredStretches = stretches.filter {
        query.isBlank() || it.name.contains(query, ignoreCase = true) ||
            it.area.contains(query, ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "ALONGAMENTO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Alongar",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "$streak dias seguidos",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Complete uma rotina de alongamento por dia para manter a sequência.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "ROTINAS",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = {
                    newTitle = ""
                    newQuery = ""
                    newHold = 30
                    selectedIds = emptySet()
                    showCreate = true
                }) {
                    Text("Criar rotina")
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                areas.forEach { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = { filter = option },
                        label = { Text(option) }
                    )
                }
            }
        }

        items(filteredRoutines.take(30), key = { it.id }) { routine ->
            RoutineCard(
                routine = routine,
                onStart = { onStartRoutine(routine) },
                onDelete = if (routine.isCustom) ({ pendingDelete = routine }) else null
            )
        }

        item {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "BIBLIOTECA DE ALONGAMENTOS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Buscar alongamento ou área") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Limpar")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${filteredStretches.size} alongamentos",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(filteredStretches.take(60), key = { it.id }) { stretch ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedStretch = stretch },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StretchThumbFor(stretch, Modifier.size(56.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stretch.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${stretch.area} • ${kindLabel(stretch.kind)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (sessions.isNotEmpty()) {
            item {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "SESSÕES RECENTES",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(sessions.take(10), key = { it.id }) { session ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = session.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
                                    .format(Date(session.completedAt)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${session.completedStretches}/${session.totalStretches}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    if (showCreate) {
        val options = stretches.filter {
            newQuery.isBlank() || it.name.contains(newQuery, ignoreCase = true)
        }.take(80)
        AlertDialog(
            onDismissRequest = { showCreate = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Nova rotina") },
            text = {
                Column(
                    modifier = Modifier.height(430.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Nome da rotina") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newQuery,
                        onValueChange = { newQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Buscar alongamento") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(15, 30, 45, 60).forEach { seconds ->
                            FilterChip(
                                selected = newHold == seconds,
                                onClick = { newHold = seconds },
                                label = { Text("${seconds}s") }
                            )
                        }
                    }
                    Text(
                        text = "${selectedIds.size} selecionados",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(options, key = { it.id }) { item ->
                            val selected = item.id in selectedIds
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                                    .clickable {
                                        selectedIds = if (selected) {
                                            selectedIds - item.id
                                        } else {
                                            selectedIds + item.id
                                        }
                                    },
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            ) {
                                Text(
                                    text = item.name,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = newTitle.isNotBlank() && selectedIds.isNotEmpty(),
                    onClick = {
                        onCreateRoutine(newTitle, selectedIds.sorted(), newHold)
                        showCreate = false
                    }
                ) { Text("Criar") }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text("Cancelar") }
            }
        )
    }

    val deleteTarget = pendingDelete
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Excluir rotina?") },
            text = { Text("A rotina \"${deleteTarget.title}\" será removida.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteRoutine(deleteTarget.id)
                        pendingDelete = null
                    }
                ) {
                    Text("Excluir", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancelar") }
            }
        )
    }

    val stretch = selectedStretch
    if (stretch != null) {
        AlertDialog(
            onDismissRequest = { selectedStretch = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stretch.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StretchMediaPanel(
                        stretch = stretch,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                    )
                    Text(
                        text = "${stretch.area} • ${kindLabel(stretch.kind)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (stretch.tips.isNotBlank()) {
                        Text(
                            text = "Dicas: ${stretch.tips}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (stretch.modifications.isNotBlank()) {
                        Text(
                            text = stretch.modifications,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedStretch = null }) { Text("Fechar") }
            }
        )
    }
}

@Composable
private fun RoutineCard(
    routine: StretchRoutineEntity,
    onStart: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val count = routine.stretchIds.split(",").filter { it.isNotBlank() }.size
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = routine.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${routine.area} • $count exercícios • ${routine.holdSeconds}s cada",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = "Excluir rotina")
                    }
                }
                Button(onClick = onStart) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Iniciar")
                }
            }
            if (routine.description.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = routine.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

fun kindLabel(kind: String): String = when (kind) {
    "dynamic" -> "Dinâmico"
    "isometric" -> "Isométrico"
    else -> "Estático"
}
