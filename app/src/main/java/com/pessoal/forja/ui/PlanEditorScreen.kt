package com.pessoal.forja.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pessoal.forja.data.DaySummary
import com.pessoal.forja.data.ExerciseEntity
import com.pessoal.forja.data.PlanExerciseRow
import kotlinx.coroutines.delay

@Composable
fun PlanEditorScreen(
    day: DaySummary,
    days: List<DaySummary>,
    library: List<ExerciseEntity>,
    onBack: () -> Unit,
    onSelectDay: (Long) -> Unit,
    onUpdate: (Long, Int, String, Int) -> Unit,
    onRemove: (Long) -> Unit,
    onReplace: (Long, Long) -> Unit,
    onMove: (Long, Int) -> Unit,
    onAdd: (Long) -> Unit
) {
    var replaceRow by remember { mutableStateOf<PlanExerciseRow?>(null) }
    var moveRow by remember { mutableStateOf<PlanExerciseRow?>(null) }
    var movePosition by remember { mutableStateOf("1") }
    var pendingRemove by remember { mutableStateOf<PlanExerciseRow?>(null) }
    var addMode by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 20.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Voltar")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "EDITAR TREINO ${day.letter}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = day.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "${day.exerciseCount} exercícios • ~${day.estimatedMinutes} min",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (days.size > 1) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(days, key = { it.id }) { item ->
                    FilterChip(
                        selected = item.id == day.id,
                        onClick = { if (item.id != day.id) onSelectDay(item.id) },
                        label = {
                            Text(
                                text = "${item.letter} · ${item.title.take(18)}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(day.exercises, key = { _, row -> row.planExerciseId }) { index, row ->
                PlanExerciseEditorCard(
                    row = row,
                    index = index,
                    total = day.exercises.size,
                    libraryExercise = library.firstOrNull { it.id == row.exerciseId },
                    onUpdate = onUpdate,
                    onRemove = { pendingRemove = row },
                    onSwap = { replaceRow = row },
                    onMove = { target -> onMove(row.planExerciseId, target) },
                    onAskPosition = {
                        moveRow = row
                        movePosition = (index + 1).toString()
                    }
                )
            }

            item {
                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = { addMode = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Adicionar exercício")
                }
            }

            item {
                Text(
                    text = "As alterações são salvas automaticamente e valem para as próximas sessões.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    val removing = pendingRemove
    if (removing != null) {
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Remover exercício?") },
            text = {
                Text(
                    "\"${removing.exerciseName}\" sairá deste treino. As sessões já " +
                        "registradas no histórico não serão alteradas."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRemove = null
                        onRemove(removing.planExerciseId)
                    }
                ) {
                    Text("Remover", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemove = null }) { Text("Cancelar") }
            }
        )
    }

    val moving = moveRow
    if (moving != null) {
        AlertDialog(
            onDismissRequest = { moveRow = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Mover exercício") },
            text = {
                Column {
                    Text(
                        text = moving.exerciseName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = movePosition,
                        onValueChange = { value ->
                            movePosition = value.filter { it.isDigit() }.take(2)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Posição (1 a ${day.exercises.size})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = (movePosition.toIntOrNull() ?: 1)
                            .coerceIn(1, day.exercises.size)
                        moveRow = null
                        onMove(moving.planExerciseId, target - 1)
                    }
                ) {
                    Text("Mover")
                }
            },
            dismissButton = {
                TextButton(onClick = { moveRow = null }) { Text("Cancelar") }
            }
        )
    }

    val replacing = replaceRow
    if (replacing != null) {
        ExercisePickerDialog(
            title = "Trocar exercício",
            exercises = library,
            priorityMuscleGroup = replacing.muscleGroup,
            priorityBodyPart = library.firstOrNull { it.id == replacing.exerciseId }?.bodyPart,
            onDismiss = { replaceRow = null },
            onPick = { exercise ->
                val planExerciseId = replacing.planExerciseId
                replaceRow = null
                onReplace(planExerciseId, exercise.id)
            }
        )
    }

    if (addMode) {
        ExercisePickerDialog(
            title = "Adicionar ao treino ${day.letter}",
            exercises = library,
            onDismiss = { addMode = false },
            onPick = { exercise ->
                addMode = false
                onAdd(exercise.id)
            }
        )
    }
}

@Composable
private fun PlanExerciseEditorCard(
    row: PlanExerciseRow,
    index: Int,
    total: Int,
    libraryExercise: ExerciseEntity?,
    onUpdate: (Long, Int, String, Int) -> Unit,
    onRemove: () -> Unit,
    onSwap: () -> Unit,
    onMove: (Int) -> Unit,
    onAskPosition: () -> Unit
) {
    var reps by remember(row.planExerciseId) { mutableStateOf(row.reps) }
    var moveMenuOpen by remember { mutableStateOf(false) }
    var saving by remember(row.planExerciseId) { mutableStateOf(false) }

    // Salva depois de uma pausa na digitacao, em vez de a cada caractere.
    LaunchedEffect(reps) {
        if (reps != row.reps) {
            saving = true
            delay(600)
            onUpdate(row.planExerciseId, row.sets, reps, row.restSeconds)
            saving = false
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (libraryExercise != null) {
                    ExerciseThumbFor(libraryExercise, Modifier.size(44.dp))
                } else {
                    ExerciseThumbPlaceholder(Modifier.size(44.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.exerciseName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${row.muscleGroup} • ${row.equipment}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (row.warmupSets > 0) {
                        Text(
                            text = "Aquecimento: ${row.warmupSets} série",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Box {
                    IconButton(onClick = { moveMenuOpen = true }) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = "Mover exercício",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = moveMenuOpen,
                        onDismissRequest = { moveMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("▲ Subir") },
                            enabled = index > 0,
                            onClick = {
                                moveMenuOpen = false
                                onMove(index - 1)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("▼ Descer") },
                            enabled = index < total - 1,
                            onClick = {
                                moveMenuOpen = false
                                onMove(index + 1)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("⤒ Topo") },
                            enabled = index > 0,
                            onClick = {
                                moveMenuOpen = false
                                onMove(0)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("⤓ Final") },
                            enabled = index < total - 1,
                            onClick = {
                                moveMenuOpen = false
                                onMove(total - 1)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Mover para posição…") },
                            onClick = {
                                moveMenuOpen = false
                                onAskPosition()
                            }
                        )
                    }
                }
                IconButton(onClick = onSwap) {
                    Icon(
                        Icons.Filled.SwapHoriz,
                        contentDescription = "Trocar exercício",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Remover exercício",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Séries", style = MaterialTheme.typography.bodySmall)
                IconButton(
                    onClick = { onUpdate(row.planExerciseId, (row.sets - 1).coerceAtLeast(1), reps, row.restSeconds) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Filled.Remove,
                        contentDescription = "Diminuir séries",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "${row.sets}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = { onUpdate(row.planExerciseId, (row.sets + 1).coerceAtMost(12), reps, row.restSeconds) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = "Aumentar séries",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.width(6.dp))
                OutlinedTextField(
                    value = reps,
                    onValueChange = { value -> reps = value.take(10) },
                    modifier = Modifier.width(96.dp),
                    label = { Text("reps", style = MaterialTheme.typography.labelSmall) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )
            }

            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Descanso", style = MaterialTheme.typography.bodySmall)
                listOf(30, 60, 90, 120).forEach { seconds ->
                    FilterChip(
                        selected = row.restSeconds == seconds,
                        onClick = { onUpdate(row.planExerciseId, row.sets, reps, seconds) },
                        label = { Text("${seconds}s", style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (saving) "Salvando…" else "Alterações salvas automaticamente",
                style = MaterialTheme.typography.labelSmall,
                color = if (saving) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
        }
    }
}

@Composable
fun ExercisePickerDialog(
    title: String,
    exercises: List<ExerciseEntity>,
    priorityMuscleGroup: String? = null,
    priorityBodyPart: String? = null,
    onDismiss: () -> Unit,
    onPick: (ExerciseEntity) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = exercises
        .filter {
            query.isBlank() ||
                it.name.contains(query, ignoreCase = true) ||
                it.muscleGroup.contains(query, ignoreCase = true) ||
                it.equipment.contains(query, ignoreCase = true)
        }
        .sortedWith(
            compareBy<ExerciseEntity> {
                val sameMuscle = priorityMuscleGroup != null &&
                    it.muscleGroup.equals(priorityMuscleGroup, ignoreCase = true)
                val sameBodyPart = priorityBodyPart != null &&
                    it.bodyPart.equals(priorityBodyPart, ignoreCase = true)
                if (sameMuscle || sameBodyPart) 0 else 1
            }.thenBy { it.name.lowercase() }
        )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Buscar exercício") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filtered.take(80), key = { it.id }) { exercise ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPick(exercise) }
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExerciseThumbFor(exercise, Modifier.size(38.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = exercise.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${exercise.muscleGroup} • ${exercise.equipment}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}
