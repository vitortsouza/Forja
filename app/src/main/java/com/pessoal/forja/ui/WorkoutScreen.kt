package com.pessoal.forja.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pessoal.forja.ActiveExercise
import com.pessoal.forja.AppUiState
import com.pessoal.forja.RestUi
import com.pessoal.forja.SetEntry
import com.pessoal.forja.WorkoutUi
import com.pessoal.forja.data.ExerciseEntity
import com.pessoal.forja.ui.theme.Mint
import kotlinx.coroutines.delay

@Composable
fun WorkoutScreen(
    ui: AppUiState,
    workout: WorkoutUi,
    autoFinish: Boolean,
    onToggleSet: (Long, Int) -> Unit,
    onUpdateSet: (Long, Int, String, String) -> Unit,
    onSetType: (Long, Int, String) -> Unit,
    onAddSet: (Long) -> Unit,
    onSkipRest: () -> Unit,
    onDismissRest: () -> Unit,
    onFinish: () -> Unit,
    onFinishEmpty: () -> Unit = {},
    onExit: () -> Unit
) {
    var showExitDialog by remember { mutableStateOf(false) }
    var showFinishDialog by remember { mutableStateOf(false) }
    var showCycleDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    var knownCompleted by remember(workout.sessionId) { mutableStateOf<Set<Long>?>(null) }

    // Ao concluir todas as séries de um exercício, rola para o próximo incompleto.
    LaunchedEffect(workout.exercises) {
        val current = workout.exercises
            .filter { it.isComplete }
            .map { it.planExerciseId }
            .toSet()
        val previous = knownCompleted
        knownCompleted = current
        if (previous == null) return@LaunchedEffect
        val newlyCompleted = current - previous
        if (newlyCompleted.isEmpty()) return@LaunchedEffect
        val completedIndex = workout.exercises.indexOfFirst {
            it.planExerciseId in newlyCompleted
        }
        if (completedIndex < 0) return@LaunchedEffect
        val nextIndex = (completedIndex + 1..workout.exercises.lastIndex).firstOrNull {
            !workout.exercises[it].isComplete
        }
        if (nextIndex != null) {
            delay(450)
            listState.animateScrollToItem(nextIndex)
        }
    }

    // Conclusão automática: considera apenas séries de trabalho e espera um
    // instante para o usuário ver o último check.
    val workSets = workout.exercises
        .flatMap { it.setsData }
        .filter { it.setType != "aquecimento" }
    val workComplete = workSets.isNotEmpty() && workSets.all { it.completed }
    LaunchedEffect(workout.sessionId, workComplete, autoFinish) {
        if (!autoFinish || !workComplete) return@LaunchedEffect
        delay(1200)
        if (workout.closesCycle) showCycleDialog = true else onFinish()
    }

    BackHandler { showExitDialog = true }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 20.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showExitDialog = true }) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Fechar treino",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Treino ${workout.letter}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = workout.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = "SEMANA ${workout.week}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "PROGRESSO",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${workout.doneSets}/${workout.totalSets} séries",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = if (workout.totalSets == 0) 0f
                    else workout.doneSets.toFloat() / workout.totalSets,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = workout.tip,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 6.dp,
                    bottom = 250.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(
                    items = workout.exercises,
                    key = { _, exercise -> exercise.planExerciseId }
                ) { index, exercise ->
                    ExerciseCard(
                        index = index,
                        exercise = exercise,
                        libraryExercise = ui.library.firstOrNull { it.id == exercise.exerciseId },
                        onToggleSet = onToggleSet,
                        onUpdateSet = onUpdateSet,
                        onSetType = onSetType,
                        onAddSet = onAddSet
                    )
                }

                item {
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = {
                            when {
                                workout.isComplete && workout.closesCycle -> showCycleDialog = true
                                workout.isComplete -> onFinish()
                                else -> showFinishDialog = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (workout.isComplete) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = if (workout.isComplete) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    ) {
                        Text(
                            text = if (workout.isComplete) "Concluir Treino" else "Finalizar Treino",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Você pode finalizar mesmo sem concluir todas as séries.",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        if (ui.rest.visible) {
            RestTimerCard(
                rest = ui.rest,
                onSkip = onSkipRest,
                onDismiss = onDismissRest,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            )
        }

        if (ui.saving) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xCC0B0F14)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Salvando treino...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Sair do treino?") },
            text = { Text("O progresso não salvo desta sessão será perdido.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExitDialog = false
                        onExit()
                    }
                ) {
                    Text("Sair", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text("Continuar treinando")
                }
            }
        )
    }

    if (showCycleDialog) {
        AlertDialog(
            onDismissRequest = { showCycleDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Concluir o ciclo?") },
            text = {
                Text(
                    "Este é o último treino da semana 6. Um novo plano de 6 semanas será " +
                        "gerado automaticamente, mantendo os ajustes manuais feitos neste plano."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCycleDialog = false
                        onFinish()
                    }
                ) {
                    Text("Concluir ciclo")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCycleDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showFinishDialog) {
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Finalizar treino?") },
            text = {
                Text(
                    "Você concluiu ${workout.doneSets} de ${workout.totalSets} séries. " +
                        "Deseja salvar o treino mesmo assim?"
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (workout.doneSets == 0) {
                        TextButton(
                            onClick = {
                                showFinishDialog = false
                                onFinishEmpty()
                            }
                        ) {
                            Text("Concluir sem séries")
                        }
                    }
                    TextButton(
                        onClick = {
                            showFinishDialog = false
                            onFinish()
                        }
                    ) {
                        Text("Finalizar")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showFinishDialog = false }) {
                    Text("Voltar")
                }
            }
        )
    }
}

@Composable
private fun ExerciseCard(
    index: Int,
    exercise: ActiveExercise,
    libraryExercise: ExerciseEntity?,
    onToggleSet: (Long, Int) -> Unit,
    onUpdateSet: (Long, Int, String, String) -> Unit,
    onSetType: (Long, Int, String) -> Unit,
    onAddSet: (Long) -> Unit
) {
    val complete = exercise.isComplete
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (complete) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = if (complete) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        } else {
            null
        }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                if (libraryExercise != null) {
                    ExerciseThumbFor(
                        exercise = libraryExercise,
                        modifier = Modifier.size(52.dp)
                    )
                } else {
                    ExerciseThumbPlaceholder(modifier = Modifier.size(52.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    if (exercise.progression != null) {
                        Text(
                            text = exercise.progression,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(2.dp))
                    }
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${exercise.muscleGroup} • ${exercise.equipment}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = "${exercise.sets} x ${exercise.reps}",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            exercise.setsData.forEach { set ->
                SetRow(
                    exercise = exercise,
                    set = set,
                    onToggleSet = onToggleSet,
                    onUpdateSet = onUpdateSet,
                    onSetType = onSetType
                )
            }
            OutlinedButton(
                onClick = { onAddSet(exercise.planExerciseId) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("+ Série")
            }
            if (exercise.isCardio) {
                Text(
                    text = "Marque a série ao concluir o tempo do cardio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SetRow(
    exercise: ActiveExercise,
    set: SetEntry,
    onToggleSet: (Long, Int) -> Unit,
    onUpdateSet: (Long, Int, String, String) -> Unit,
    onSetType: (Long, Int, String) -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val isTime = exercise.measureMode == "time"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(
                    if (set.completed) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${set.number}",
                style = MaterialTheme.typography.labelMedium,
                color = if (set.completed) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!isTime) {
            OutlinedTextField(
                value = set.weight,
                onValueChange = { onUpdateSet(exercise.planExerciseId, set.number, it, set.reps) },
                modifier = Modifier.width(78.dp),
                label = { Text("kg", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
        }
        OutlinedTextField(
            value = set.reps,
            onValueChange = { onUpdateSet(exercise.planExerciseId, set.number, set.weight, it) },
            modifier = Modifier.width(78.dp),
            label = {
                Text(if (isTime) "seg" else "reps", style = MaterialTheme.typography.labelSmall)
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )

        if (set.setType != "normal") {
            SmallPill(setTypeLabel(set.setType))
        }

        Spacer(Modifier.weight(1f))
        IconButton(
            onClick = { onToggleSet(exercise.planExerciseId, set.number) },
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = if (set.completed) "Desmarcar série" else "Concluir série",
                tint = if (set.completed) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box {
            IconButton(
                onClick = { menuOpen = true },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "Opções da série",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false }
            ) {
                listOf("normal", "aquecimento", "drop", "falha").forEach { type ->
                    DropdownMenuItem(
                        text = { Text(setTypeLabel(type)) },
                        onClick = {
                            onSetType(exercise.planExerciseId, set.number, type)
                            menuOpen = false
                        }
                    )
                }
                if (set.completed) {
                    DropdownMenuItem(
                        text = { Text("Desmarcar") },
                        onClick = {
                            onToggleSet(exercise.planExerciseId, set.number)
                            menuOpen = false
                        }
                    )
                }
            }
        }
    }
}

fun setTypeLabel(type: String): String = when (type) {
    "aquecimento" -> "Aquec."
    "drop" -> "Drop"
    "falha" -> "Falha"
    else -> "Normal"
}

@Composable
private fun RestTimerCard(
    rest: RestUi,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (rest.finished) Mint else MaterialTheme.colorScheme.primary
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFF182230),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        shadowElevation = 16.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = if (rest.finished) 1f else {
                            (rest.remainingSeconds.toFloat() / rest.totalSeconds.toFloat())
                                .coerceIn(0f, 1f)
                        },
                        modifier = Modifier.fillMaxSize(),
                        color = accent,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeWidth = 7.dp
                    )
                    Text(
                        text = if (rest.finished) "OK" else formatSeconds(rest.remainingSeconds),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (rest.finished) "DESCANSO CONCLUÍDO" else "DESCANSO",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = if (rest.finished) "Hora da próxima série!" else "Respire e prepare-se",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedButton(
                onClick = if (rest.finished) onDismiss else onSkip,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
            ) {
                Text(
                    text = if (rest.finished) "Fechar" else "Pular Descanso",
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
        }
    }
}

private fun formatSeconds(total: Int): String {
    val minutes = total / 60
    val seconds = total % 60
    return String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
}
