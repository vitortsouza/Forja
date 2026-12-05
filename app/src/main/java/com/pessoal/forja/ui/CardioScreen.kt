package com.pessoal.forja.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pessoal.forja.data.CardioSessionEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun CardioScreen(
    sessions: List<CardioSessionEntity>,
    onSave: (CardioSessionEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onBack: () -> Unit
) {
    var showForm by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CardioSessionEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<CardioSessionEntity?>(null) }
    val totalMinutes = sessions.sumOf { it.durationSeconds } / 60
    val totalKm = sessions.sumOf { it.distanceMeters } / 1000.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Voltar")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CARDIO",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Registro de cardio",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                IconButton(onClick = {
                    editing = null
                    showForm = true
                }) {
                    Icon(Icons.Filled.Add, contentDescription = "Adicionar cardio")
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    CardioStat("${sessions.size}", "sessões")
                    CardioStat("$totalMinutes", "minutos")
                    CardioStat(String.format(Locale.US, "%.1f", totalKm), "km")
                }
            }
        }

        if (sessions.isEmpty()) {
            item {
                Text(
                    text = "Nenhum cardio registrado. Use o botão + para começar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(sessions, key = { it.id }) { item ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.activity,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                                .format(Date(item.performedAt)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = buildString {
                                append("${item.durationSeconds / 60} min")
                                if (item.distanceMeters > 0) {
                                    append(" • ")
                                    append(String.format(Locale.US, "%.2f km", item.distanceMeters / 1000.0))
                                }
                                if (item.inclinePercent > 0) {
                                    append(" • ${item.inclinePercent}%")
                                }
                                if (item.calories > 0) {
                                    append(" • ${item.calories} kcal")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { editing = item }) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = "Editar cardio",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { pendingDelete = item }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Excluir cardio",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    val deleteTarget = pendingDelete
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Excluir cardio?") },
            text = {
                Text("A sessão \"${deleteTarget.activity}\" será removida do histórico.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(deleteTarget.id)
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

    val editingSession = editing
    if (showForm || editingSession != null) {
        CardioFormDialog(
            initial = editingSession,
            onDismiss = {
                showForm = false
                editing = null
            },
            onSave = {
                onSave(it)
                showForm = false
                editing = null
            }
        )
    }
}

@Composable
private fun CardioStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CardioFormDialog(
    initial: CardioSessionEntity? = null,
    onDismiss: () -> Unit,
    onSave: (CardioSessionEntity) -> Unit
) {
    val context = LocalContext.current
    var activity by rememberSaveable(initial?.id) { mutableStateOf(initial?.activity ?: "Corrida") }
    var durationText by rememberSaveable(initial?.id) {
        mutableStateOf(initial?.let { (it.durationSeconds / 60).toString() } ?: "30")
    }
    var distanceText by rememberSaveable(initial?.id) {
        mutableStateOf(
            initial?.distanceMeters?.takeIf { it > 0 }?.let {
                String.format(Locale.US, "%.3f", it / 1000.0).trimEnd('0').trimEnd('.')
            }.orEmpty()
        )
    }
    var inclineText by rememberSaveable(initial?.id) {
        mutableStateOf(
            initial?.inclinePercent?.takeIf { it > 0.0 }?.let {
                String.format(Locale.US, "%.1f", it).trimEnd('0').trimEnd('.')
            }.orEmpty()
        )
    }
    var caloriesText by rememberSaveable(initial?.id) {
        mutableStateOf(initial?.calories?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var notes by rememberSaveable(initial?.id) { mutableStateOf(initial?.notes.orEmpty()) }
    var performedAt by rememberSaveable(initial?.id) {
        mutableStateOf(initial?.performedAt ?: System.currentTimeMillis())
    }
    val calendar = remember { Calendar.getInstance() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Novo cardio" else "Editar cardio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = activity,
                    onValueChange = { activity = it },
                    label = { Text("Atividade") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = {
                        calendar.timeInMillis = performedAt
                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                calendar.set(year, month, day, 12, 0, 0)
                                performedAt = calendar.timeInMillis
                            },
                            calendar.get(Calendar.YEAR),
                            calendar.get(Calendar.MONTH),
                            calendar.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    }
                ) {
                    Text(
                        "Data: " + SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                            .format(Date(performedAt))
                    )
                }
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it },
                    label = { Text("Duração (min)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = distanceText,
                    onValueChange = { distanceText = it },
                    label = { Text("Distância (km, opcional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = inclineText,
                    onValueChange = { inclineText = it },
                    label = { Text("Inclinação (%, opcional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = caloriesText,
                    onValueChange = { caloriesText = it },
                    label = { Text("Calorias (opcional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val minutes = durationText.replace(",", ".").toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    onSave(
                        CardioSessionEntity(
                            id = initial?.id ?: 0,
                            activity = activity.ifBlank { "Cardio" },
                            performedAt = performedAt,
                            durationSeconds = (minutes * 60).toInt().coerceAtLeast(60),
                            distanceMeters = ((distanceText.replace(",", ".").toDoubleOrNull() ?: 0.0) * 1000).toInt(),
                            inclinePercent = inclineText.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            calories = caloriesText.trim().toIntOrNull() ?: 0,
                            notes = notes.trim()
                        )
                    )
                },
                enabled = minutes > 0
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
