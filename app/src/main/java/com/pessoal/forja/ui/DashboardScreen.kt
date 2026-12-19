package com.pessoal.forja.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pessoal.forja.AppUiState
import com.pessoal.forja.data.DaySummary
import com.pessoal.forja.ui.theme.Orange
import com.pessoal.forja.ui.theme.OrangeLight

@Composable
fun DashboardScreen(
    ui: AppUiState,
    onStartWorkout: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenCardio: () -> Unit,
    onOpenQuickWorkout: () -> Unit,
    onEditPlan: (Long) -> Unit,
    onRefresh: () -> Unit,
    onRestartWeek: () -> Unit = {},
    onFinishDayWithoutWorkout: () -> Unit = {}
) {
    val scroll = rememberScrollState()
    val day = ui.nextDay
    var showRestartDialog by remember { mutableStateOf(false) }
    var showSkipDayDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        Header(onOpenHistory)
        Spacer(Modifier.height(22.dp))
        WeekCard(ui, { showRestartDialog = true })
        Spacer(Modifier.height(26.dp))

        if (day != null) {
            Text(
                text = "TREINO DE HOJE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(10.dp))
            TodayWorkoutCard(
                day = day,
                library = ui.library,
                onStartWorkout = onStartWorkout,
                onEditPlan = { onEditPlan(day.id) },
                showSkipDay = ui.completedCount == ui.days.size - 1 && ui.days.size > 1,
                onRequestSkipDay = { showSkipDayDialog = true }
            )
        } else {
            EmptyPlanCard(onRefresh = onRefresh)
        }

        Spacer(Modifier.height(14.dp))
        QuickWorkoutShortcutCard(onOpenQuickWorkout)
        Spacer(Modifier.height(10.dp))
        CardioShortcutCard(onOpenCardio)
        Spacer(Modifier.height(14.dp))
        SetupCard(ui.profile.equipmentCsv)
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Ilustrações: Everkinetic / Bryl Lim · CC BY-SA 4.0 (adaptadas)",
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
    }

    if (showRestartDialog) {
        AlertDialog(
            onDismissRequest = { showRestartDialog = false },
            title = { Text("Reiniciar semana?") },
            text = {
                Text("Os treinos concluídos da semana atual voltarão a ficar pendentes. " +
                    "O histórico é mantido.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRestartDialog = false
                        onRestartWeek()
                    }
                ) {
                    Text("Reiniciar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestartDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showSkipDayDialog) {
        AlertDialog(
            onDismissRequest = { showSkipDayDialog = false },
            title = { Text("Concluir dia sem treinar?") },
            text = {
                Text("O dia atual será contado como concluído sem séries, " +
                    "avançando a semana quando aplicável.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSkipDayDialog = false
                        onFinishDayWithoutWorkout()
                    }
                ) {
                    Text("Concluir")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSkipDayDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun Header(onOpenHistory: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            DumbbellMark(modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "FORJA",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Treino em casa",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
        IconButton(onClick = onOpenHistory) {
            Icon(
                imageVector = Icons.Filled.DateRange,
                contentDescription = "Abrir histórico",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WeekCard(ui: AppUiState, onRequestRestartWeek: () -> Unit) {
    val totalDays = ui.days.size.coerceAtLeast(1)
    val completed = ui.completedCount
    val progress = (completed.toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)
    val dark = Color(0xFF1B0D05)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Orange, OrangeLight)))
            .padding(22.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "SEMANA ${ui.week} DE 6",
                    style = MaterialTheme.typography.labelSmall,
                    color = dark.copy(alpha = 0.8f)
                )
                Spacer(Modifier.weight(1f))
                if (ui.completedCount > 0) {
                    IconButton(onClick = onRequestRestartWeek, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Reiniciar semana",
                            tint = dark.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0x33FFFFFF)
                ) {
                    Text(
                        text = "CICLO ${ui.cycle}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = dark
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "$completed de $totalDays treinos",
                style = MaterialTheme.typography.headlineMedium,
                color = dark
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = when {
                    completed == 0 -> "Bora começar a semana!"
                    completed >= totalDays -> "Semana completa. Excelente trabalho!"
                    else -> "Continue firme, falta pouco."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = dark.copy(alpha = 0.78f)
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (index in 0 until totalDays) {
                    val done = index in ui.completedDays
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (done) dark.copy(alpha = 0.9f)
                                else Color(0x26FFFFFF)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (done) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = OrangeLight,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = dark.copy(alpha = 0.75f)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = progress,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = dark,
                trackColor = Color(0x33FFFFFF)
            )
        }
    }
}

@Composable
private fun TodayWorkoutCard(
    day: DaySummary,
    library: List<com.pessoal.forja.data.ExerciseEntity>,
    onStartWorkout: () -> Unit,
    onEditPlan: () -> Unit,
    showSkipDay: Boolean = false,
    onRequestSkipDay: () -> Unit = {}
) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "TREINO",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            fontSize = 8.sp
                        )
                        Text(
                            text = day.letter,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = day.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${day.exerciseCount} exercícios • ${day.totalSets} séries",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "~${day.estimatedMinutes} min",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            day.exercises.take(4).forEach { exercise ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val libExercise = library.firstOrNull { it.id == exercise.exerciseId }
                    if (libExercise != null) {
                        ExerciseThumbFor(libExercise, Modifier.size(36.dp))
                    } else {
                        ExerciseThumbPlaceholder(Modifier.size(36.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = exercise.exerciseName,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${exercise.sets}x${exercise.reps}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (day.exercises.size > 4) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "+ ${day.exercises.size - 4} exercícios",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onStartWorkout,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Iniciar Treino",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onEditPlan,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Ver e editar plano completo")
            }
            if (showSkipDay) {
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = onRequestSkipDay,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Concluir dia sem treinar (conta na semana)")
                }
            }
        }
    }
}

@Composable
private fun EmptyPlanCard(onRefresh: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Nenhum treino disponível",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Gere seu plano novamente para continuar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = onRefresh) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Atualizar plano")
            }
        }
    }
}

@Composable
private fun QuickWorkoutShortcutCard(onOpen: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "TREINO RÁPIDO",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Monte uma sessão sem mudar o plano",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            TextButton(onClick = onOpen) {
                Text("Montar")
            }
        }
    }
}

@Composable
private fun CardioShortcutCard(onOpen: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CARDIO",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Registrar corrida, bike ou esteira",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            TextButton(onClick = onOpen) {
                Text("Abrir")
            }
        }
    }
}

@Composable
private fun SetupCard(equipmentCsv: String) {
    val equipment = equipmentCsv
        .split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .joinToString(" • ")
        .ifBlank { "Peso corporal" }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "SEU SETUP",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = equipment,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
