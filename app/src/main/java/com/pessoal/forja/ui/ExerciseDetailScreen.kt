package com.pessoal.forja.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pessoal.forja.data.ExerciseEntity

@Composable
fun ExerciseDetailScreen(
    exercise: ExerciseEntity,
    favorite: Boolean,
    videoUri: Uri?,
    hasLocalVideo: Boolean,
    similar: List<ExerciseEntity>,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlan: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSimilar: (ExerciseEntity) -> Unit
) {
    val instructions = exercise.instructions.split("\n").filter { it.isNotBlank() }
    val tips = exercise.tips.split("\n").filter { it.isNotBlank() }
    val primary = exercise.primaryMuscles.split("\n", ",").map { it.trim() }.filter { it.isNotBlank() }
    val secondary = exercise.secondaryMuscles.split("\n", ",").map { it.trim() }.filter { it.isNotBlank() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Voltar")
            }
            Text(
                text = exercise.name,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = if (favorite) "Remover favorito" else "Favoritar",
                    tint = if (favorite) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (hasLocalVideo && videoUri != null) {
                ExerciseVideoPlayer(
                    uri = videoUri,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                ExerciseThumbFor(
                    exercise = exercise,
                    modifier = Modifier.fillMaxSize()
                )
                if (exercise.videoUrl != null) {
                    Text(
                        text = "Baixe a biblioteca offline para ver o vídeo.",
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallPill(exercise.bodyPart)
            SmallPill(exercise.equipment)
            SmallPill(levelLabel(exercise.level))
        }

        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onAddToPlan,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Adicionar a um treino")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onOpenStats,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Ver evolução e recordes")
        }

        if (instructions.isNotEmpty()) {
            SectionTitle("COMO FAZER")
            instructions.forEachIndexed { index, step ->
                Row(modifier = Modifier.padding(vertical = 4.dp)) {
                    Text(
                        text = "${index + 1}.",
                        modifier = Modifier.width(26.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (tips.isNotEmpty()) {
            SectionTitle("DICAS")
            tips.forEach { tip ->
                Row(modifier = Modifier.padding(vertical = 3.dp)) {
                    Text(
                        text = "•",
                        modifier = Modifier.width(20.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = tip,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (primary.isNotEmpty() || secondary.isNotEmpty()) {
            SectionTitle("MÚSCULOS")
            if (primary.isNotEmpty()) {
                Text(
                    text = "Principais: ${primary.joinToString(", ")}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (secondary.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Secundários: ${secondary.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (similar.isNotEmpty()) {
            SectionTitle("SIMILARES")
            similar.take(6).forEach { item ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable { onOpenSimilar(item) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExerciseThumbFor(item, Modifier.size(46.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Spacer(Modifier.height(18.dp))
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary
    )
    Spacer(Modifier.height(6.dp))
}
