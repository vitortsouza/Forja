package com.pessoal.forja.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pessoal.forja.StretchSessionUi
import java.util.Locale

@Composable
fun StretchSessionScreen(
    session: StretchSessionUi,
    onSkip: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePause: () -> Unit,
    onSkipBreak: () -> Unit,
    onFinish: () -> Unit
) {
    BackHandler { onFinish() }
    val current = session.current
    var showDetails by remember(current?.id) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onFinish) {
                Icon(Icons.Filled.Close, contentDescription = "Finalizar")
            }
            Text(
                text = session.routineTitle,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(48.dp))
        }

        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = (session.index + 1).toFloat() / session.stretches.size.coerceAtLeast(1),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${session.index + 1} de ${session.stretches.size}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (current != null) {
                StretchMediaPanel(
                    stretch = current,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(128.dp)
                )
                Spacer(Modifier.height(8.dp))
                if (session.onBreak) {
                    Text(
                        text = "A SEGUIR",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = current.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${current.area} • ${kindLabel(current.kind)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                val modifications = readableText(current.modifications)
                val tips = readableText(current.tips)
                if (modifications.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "ADAPTAÇÕES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = modifications,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (tips.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "DICAS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = tips,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (modifications.isNotBlank() || tips.isNotBlank()) {
                    TextButton(onClick = { showDetails = true }) {
                        Text("Ver instruções completas")
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = if (session.onBreak) {
                        session.breakRemaining.toFloat() / session.breakTotal.coerceAtLeast(1)
                    } else {
                        session.remainingSeconds.toFloat() / session.currentSeconds.coerceAtLeast(1)
                    },
                    modifier = Modifier.size(144.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeWidth = 8.dp
                )
                Text(
                    text = formatSeconds(
                        if (session.onBreak) session.breakRemaining else session.remainingSeconds
                    ),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = when {
                    !session.running -> "Pausado"
                    session.onBreak -> "Prepare-se para a próxima posição"
                    else -> "Segure a posição"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onPrevious,
                enabled = session.index > 0,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Anterior")
            }
            OutlinedButton(
                onClick = onTogglePause,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(
                    imageVector = if (session.running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = null
                )
                Spacer(Modifier.width(6.dp))
                Text(if (session.running) "Pausar" else "Continuar")
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = when {
                session.onBreak -> onSkipBreak
                session.isLast -> onFinish
                else -> onSkip
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(
                when {
                    session.onBreak -> "Começar agora"
                    session.isLast -> "Concluir rotina"
                    else -> "Pular exercício"
                }
            )
        }
    }

    if (current != null && showDetails) {
        StretchMediaDialog(stretch = current, onDismiss = { showDetails = false })
    }
}

private fun readableText(raw: String): String =
    raw.replace("\r\n", "\n")
        .replace(Regex("\\n[ \\t]*\\n+"), "\n\n")
        .replace(Regex("[ \\t]+"), " ")
        .trim()

private fun formatSeconds(total: Int): String {
    val minutes = total / 60
    val seconds = total % 60
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
