package com.pessoal.forja.ui

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.pessoal.forja.data.ExerciseEntity
import com.pessoal.forja.data.StretchEntity
import com.pessoal.forja.media.ExerciseMedia
import com.pessoal.forja.media.StretchMedia

@Composable
fun DumbbellMark(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val barHeight = h * 0.16f

        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.30f, (h - barHeight) / 2f),
            size = Size(w * 0.40f, barHeight),
            cornerRadius = CornerRadius(barHeight / 2f)
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.21f, h * 0.27f),
            size = Size(w * 0.09f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.03f)
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.70f, h * 0.27f),
            size = Size(w * 0.09f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.03f)
        )
        drawRoundRect(
            color = tint.copy(alpha = 0.75f),
            topLeft = Offset(w * 0.11f, h * 0.37f),
            size = Size(w * 0.06f, h * 0.26f),
            cornerRadius = CornerRadius(w * 0.02f)
        )
        drawRoundRect(
            color = tint.copy(alpha = 0.75f),
            topLeft = Offset(w * 0.83f, h * 0.37f),
            size = Size(w * 0.06f, h * 0.26f),
            cornerRadius = CornerRadius(w * 0.02f)
        )
    }
}

@Composable
fun ExerciseThumbPlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        DumbbellMark(modifier = Modifier.size(22.dp))
    }
}

@Composable
fun ExerciseMediaDialog(
    exercise: ExerciseEntity,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val videoUri = ExerciseMedia.videoUri(context, exercise)
    val imageModel = ExerciseMedia.imageModel(context, exercise)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(Modifier.height(64.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (videoUri != null) {
                        ExerciseVideoPlayer(uri = videoUri, modifier = Modifier.fillMaxSize())
                    } else if (imageModel != null) {
                        SubcomposeAsyncImage(
                            model = imageModel,
                            contentDescription = "Demonstração: ${exercise.name}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            SubcomposeAsyncImageContent()
                        }
                    } else {
                        DumbbellMark(modifier = Modifier.size(72.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (exercise.primaryMuscles.isNotBlank()) {
                        Text(
                            text = exercise.primaryMuscles.replace("\n", ", "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    if (exercise.instructions.isNotBlank()) {
                        exercise.instructions.split("\n").forEachIndexed { index, step ->
                            Text(
                                text = "${index + 1}. $step",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                    if (exercise.tips.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        exercise.tips.split("\n").forEach { tip ->
                            Text(
                                text = "Dica: $tip",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = exercise.name,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Fechar demonstração",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun LoadingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .background(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    RoundedCornerShape(26.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            DumbbellMark(modifier = Modifier.size(52.dp))
        }
        CircularProgressIndicator(
            modifier = Modifier
                .size(132.dp)
                .align(Alignment.Center),
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 2.dp
        )
        Text(
            text = "FORJA",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .background(Color.Transparent)
                .padding(bottom = 48.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ExerciseThumbFor(
    exercise: ExerciseEntity,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val model = ExerciseMedia.imageModel(context, exercise)
    var showDemo by remember(exercise.id) { mutableStateOf(false) }
    val thumbModifier = modifier
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClickLabel = "Ver demonstração de ${exercise.name}") { showDemo = true }

    if (model == null) {
        ExerciseThumbPlaceholder(thumbModifier)
    } else {
        SubcomposeAsyncImage(
            model = model,
            contentDescription = "Demonstração: ${exercise.name}",
            contentScale = ContentScale.Crop,
            modifier = thumbModifier
        ) {
            when (painter.state) {
                is AsyncImagePainter.State.Error,
                is AsyncImagePainter.State.Empty -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        DumbbellMark(modifier = Modifier.size(22.dp))
                    }
                }

                is AsyncImagePainter.State.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }

                else -> SubcomposeAsyncImageContent()
            }
        }
    }

    if (showDemo) {
        ExerciseMediaDialog(exercise = exercise, onDismiss = { showDemo = false })
    }
}

@Composable
fun StretchThumbFor(
    stretch: StretchEntity,
    modifier: Modifier = Modifier
) {
    val model = StretchMedia.imageModel(stretch)
    var showDemo by remember(stretch.id) { mutableStateOf(false) }
    val thumbModifier = modifier
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClickLabel = "Ver demonstração de ${stretch.name}") { showDemo = true }

    if (model == null) {
        ExerciseThumbPlaceholder(thumbModifier)
    } else {
        SubcomposeAsyncImage(
            model = model,
            contentDescription = "Demonstração: ${stretch.name}",
            contentScale = ContentScale.Crop,
            modifier = thumbModifier
        ) {
            when (painter.state) {
                is AsyncImagePainter.State.Error,
                is AsyncImagePainter.State.Empty -> ExerciseThumbPlaceholder(Modifier.fillMaxSize())
                is AsyncImagePainter.State.Loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                }
                else -> SubcomposeAsyncImageContent()
            }
        }
    }

    if (showDemo) {
        StretchMediaDialog(stretch = stretch, onDismiss = { showDemo = false })
    }
}

@OptIn(UnstableApi::class)
@Composable
fun StretchMediaPanel(
    stretch: StretchEntity,
    modifier: Modifier = Modifier
) {
    val videoUri = StretchMedia.videoUri(stretch)
    val imageModel = StretchMedia.imageModel(stretch)
    var videoFailed by remember(stretch.id) { mutableStateOf(false) }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (videoUri != null && !videoFailed) {
            ExerciseVideoPlayer(
                uri = videoUri,
                modifier = Modifier.fillMaxSize(),
                onError = { videoFailed = true }
            )
        } else if (imageModel != null) {
            SubcomposeAsyncImage(
                model = imageModel,
                contentDescription = "Demonstração: ${stretch.name}",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            ) {
                SubcomposeAsyncImageContent()
            }
        } else {
            ExerciseThumbPlaceholder(Modifier.fillMaxSize())
        }
    }
}

@Composable
fun StretchMediaDialog(
    stretch: StretchEntity,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(Modifier.height(64.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    StretchMediaPanel(stretch = stretch, modifier = Modifier.fillMaxSize())
                }
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "${stretch.area} • ${kindLabel(stretch.kind)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(8.dp))
                    stretch.instructions.split("\n")
                        .filter { it.isNotBlank() }
                        .forEachIndexed { index, step ->
                            Text(
                                text = "${index + 1}. $step",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                    if (stretch.tips.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Dicas: ${stretch.tips}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                    if (stretch.modifications.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stretch.modifications,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stretch.name,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Fechar demonstração",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun ExerciseVideoPlayer(
    uri: Uri,
    modifier: Modifier = Modifier,
    onError: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
            volume = 0f
            prepare()
        }
    }
    val currentOnError by rememberUpdatedState(onError)

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                currentOnError?.invoke()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    AndroidView(
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                useController = true
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            }
        },
        update = { view ->
            if (view.player !== player) {
                view.player = null
                view.player = player
            }
        },
        modifier = modifier
    )
}
