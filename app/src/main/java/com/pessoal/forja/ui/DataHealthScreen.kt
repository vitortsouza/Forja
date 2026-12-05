package com.pessoal.forja.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pessoal.forja.data.DataHealth
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DataHealthScreen(
    health: DataHealth?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onClearDiagnostics: () -> Unit,
    onExportDiagnostics: (Uri) -> Unit
) {
    BackHandler { onBack() }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri -> uri?.let(onExportDiagnostics) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Voltar")
            }
            Column(modifier = Modifier.padding(top = 8.dp)) {
                Text(
                    text = "SAÚDE DOS DADOS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Diagnóstico local",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        if (health == null) {
            Text("Carregando…", style = MaterialTheme.typography.bodyMedium)
            return@Column
        }

        HealthCard("CATÁLOGOS") {
            HealthRow("Exercícios", "${health.exercises}")
            HealthRow("Alongamentos", "${health.stretches}")
            HealthRow("Rotinas", "${health.routines}")
            HealthRow("Sem instruções", "${health.missingInstructions}")
            HealthRow("Sem mídia", "${health.missingMedia}")
        }
        Spacer(Modifier.height(10.dp))
        HealthCard("ATIVIDADE") {
            HealthRow("Treinos registrados", "${health.workouts}")
            HealthRow("Sessões de alongamento", "${health.stretchSessions}")
            HealthRow("Cardio", "${health.cardio}")
        }
        Spacer(Modifier.height(10.dp))
        HealthCard("PLANO") {
            HealthRow("Ciclo", "${health.cycle}")
            HealthRow("Semana", "${health.week}")
            HealthRow("Dias no plano", "${health.planDays}")
        }
        Spacer(Modifier.height(10.dp))
        HealthCard("BACKUP") {
            HealthRow(
                "Último automático",
                if (health.lastBackup <= 0) "Nunca" else formatDate(health.lastBackup)
            )
        }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onRefresh,
                modifier = Modifier.weight(1f)
            ) { Text("Atualizar") }
            OutlinedButton(
                onClick = { exportLauncher.launch("forja-diagnostico.txt") },
                modifier = Modifier.weight(1f)
            ) { Text("Exportar") }
        }
        TextButton(onClick = onClearDiagnostics) { Text("Limpar log local") }

        Spacer(Modifier.height(8.dp))
        Text(
            text = "LOG RECENTE",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface
        ) {
            Text(
                text = health.diagnostics.ifBlank { "Nenhum erro registrado." },
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace
            )
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun HealthCard(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun HealthRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
    }
    Spacer(Modifier.height(4.dp))
}

private fun formatDate(timestamp: Long): String =
    SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date(timestamp))
