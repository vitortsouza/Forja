package com.pessoal.forja.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pessoal.forja.data.UserProfileEntity

val EquipmentOptions = listOf(
    "Halteres", "Banco", "Barra", "Elásticos", "Máquinas",
    "Kettlebell", "Esteira", "Bicicleta", "Corda", "Peso corporal"
)

val FocusOptions = listOf("Peito", "Costas", "Pernas", "Ombros", "Braços", "Abdômen")
val InjuryOptions = listOf("Joelho", "Ombro", "Lombar", "Punho")

@Composable
fun OnboardingScreen(
    initial: UserProfileEntity,
    editing: Boolean,
    onCancel: (() -> Unit)?,
    onSave: (UserProfileEntity, Boolean) -> Unit
) {
    var step by rememberSaveable { mutableStateOf(0) }
    var goal by rememberSaveable { mutableStateOf(initial.goal) }
    var level by rememberSaveable { mutableStateOf(initial.level) }
    var days by rememberSaveable { mutableStateOf(initial.daysPerWeek.coerceIn(3, 6)) }
    var duration by rememberSaveable { mutableStateOf(initial.durationMinutes) }
    var equipment by rememberSaveable {
        mutableStateOf(
            initial.equipmentCsv.split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { if (it == "Bicicleta Ergométrica") "Bicicleta" else it }
                .toSet()
        )
    }
    var focus by rememberSaveable {
        mutableStateOf(initial.focusCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet())
    }
    var injuries by rememberSaveable {
        mutableStateOf(initial.injuriesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet())
    }
    var height by rememberSaveable { mutableStateOf(if (initial.heightCm > 0) initial.heightCm.toString() else "") }
    var weight by rememberSaveable {
        mutableStateOf(if (initial.weightKg > 0.0) formatWeight(initial.weightKg) else "")
    }
    var showRegenerateConfirm by rememberSaveable { mutableStateOf(false) }

    val profile = initial.copy(
        goal = goal,
        level = level,
        daysPerWeek = days,
        durationMinutes = duration,
        equipmentCsv = equipment.joinToString(","),
        focusCsv = focus.joinToString(","),
        injuriesCsv = injuries.joinToString(","),
        heightCm = height.toIntOrNull()?.coerceIn(100, 250) ?: 0,
        weightKg = weight.replace(",", ".").toDoubleOrNull()?.coerceIn(30.0, 300.0) ?: 0.0
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onCancel != null) {
                IconButton(onClick = onCancel) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Voltar")
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (editing) "EDITAR PERFIL" else "BEM-VINDO",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (editing) "Seu perfil" else "Vamos montar seu plano",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        LinearProgressIndicator(
            progress = (step + 1) / 3f,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        Spacer(Modifier.height(20.dp))

        when (step) {
            0 -> {
                SectionLabel("OBJETIVO")
                ChipRow(
                    options = listOf(
                        "hipertrofia" to "Hipertrofia",
                        "forca" to "Força",
                        "emagrecimento" to "Emagrecer",
                        "saude" to "Saúde"
                    ),
                    selected = goal,
                    onSelect = { goal = it }
                )
                Spacer(Modifier.height(18.dp))
                SectionLabel("NÍVEL")
                ChipRow(
                    options = listOf(
                        "beginner" to "Iniciante",
                        "intermediate" to "Intermediário",
                        "advanced" to "Avançado"
                    ),
                    selected = level,
                    onSelect = { level = it }
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Iniciante usa exercícios mais simples; avançado libera todo o catálogo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            1 -> {
                SectionLabel("TREINOS POR SEMANA")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (3..6).forEach { value ->
                        FilterChip(
                            selected = days == value,
                            onClick = { days = value },
                            label = { Text("$value dias") }
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                SectionLabel("DURAÇÃO MÉDIA")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 45, 60, 90).forEach { value ->
                        FilterChip(
                            selected = duration == value,
                            onClick = { duration = value },
                            label = { Text("$value min") }
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                SectionLabel("EQUIPAMENTOS")
                Text(
                    text = "Marque o que você tem em casa.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                ChipGrid(
                    options = EquipmentOptions,
                    selected = equipment,
                    onToggle = { item ->
                        equipment = if (item in equipment) equipment - item else equipment + item
                    }
                )
            }

            else -> {
                SectionLabel("FOCO (OPCIONAL)")
                ChipGrid(
                    options = FocusOptions,
                    selected = focus,
                    onToggle = { item ->
                        focus = if (item in focus) focus - item else focus + item
                    }
                )
                Spacer(Modifier.height(18.dp))
                SectionLabel("LESÕES OU LIMITAÇÕES (OPCIONAL)")
                ChipGrid(
                    options = InjuryOptions,
                    selected = injuries,
                    onToggle = { item ->
                        injuries = if (item in injuries) injuries - item else injuries + item
                    }
                )
                Spacer(Modifier.height(18.dp))
                SectionLabel("CORPO (OPCIONAL)")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = height,
                        onValueChange = { height = it.filter(Char::isDigit).take(3) },
                        modifier = Modifier.weight(1f),
                        label = { Text("Altura (cm)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = weight,
                        onValueChange = { weight = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' }.take(6) },
                        modifier = Modifier.weight(1f),
                        label = { Text("Peso (kg)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "RESUMO",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${goalLabel(goal)} • ${levelLabel(level)} • $days dias • $duration min",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Equipamentos: ${equipment.joinToString(", ").ifBlank { "nenhum" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (step > 0) {
                OutlinedButton(
                    onClick = { step-- },
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Voltar")
                }
            }
            Button(
                onClick = {
                    when {
                        step < 2 -> step++
                        editing -> showRegenerateConfirm = true
                        else -> onSave(profile, true)
                    }
                },
                modifier = Modifier
                    .weight(if (step > 0) 1f else 1f)
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                if (step == 2) {
                    Icon(Icons.Filled.Check, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = when (step) {
                        0 -> "Continuar"
                        1 -> "Continuar"
                        else -> if (editing) "Salvar e regenerar plano" else "Criar meu plano"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showRegenerateConfirm) {
        AlertDialog(
            onDismissRequest = { showRegenerateConfirm = false },
            title = { Text("Regenerar treinos?") },
            text = {
                Text(
                    "Seu perfil será salvo e os treinos de A a F serão recriados " +
                        "com os equipamentos e o nível escolhidos. Alterações manuais " +
                        "feitas no plano serão substituídas."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showRegenerateConfirm = false
                    onSave(profile, true)
                }) { Text("Salvar e regenerar") }
            },
            dismissButton = {
                TextButton(onClick = { showRegenerateConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun ChipRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = selected == value,
                onClick = { onSelect(value) },
                label = { Text(label) }
            )
        }
    }
}

@Composable
private fun ChipGrid(options: List<String>, selected: Set<String>, onToggle: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        options.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { option ->
                    FilterChip(
                        selected = option in selected,
                        onClick = { onToggle(option) },
                        label = { Text(option) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

fun goalLabel(goal: String): String = when (goal) {
    "forca" -> "Força"
    "emagrecimento" -> "Emagrecimento"
    "saude" -> "Saúde"
    else -> "Hipertrofia"
}

private fun formatWeight(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
