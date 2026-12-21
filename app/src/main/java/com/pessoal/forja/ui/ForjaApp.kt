package com.pessoal.forja.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.app.Activity
import android.view.WindowManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pessoal.forja.MainViewModel
import com.pessoal.forja.data.ExerciseEntity
import com.pessoal.forja.media.ExerciseMedia

private enum class AppScreen {
    HOME,
    LIBRARY,
    PROGRESS,
    SETTINGS,
    WORKOUT,
    DETAIL,
    ONBOARDING,
    PLAN_EDITOR,
    STATS,
    STRETCH,
    STRETCH_SESSION,
    CARDIO,
    QUICK_WORKOUT,
    DATA_HEALTH
}

@Composable
fun ForjaApp(vm: MainViewModel = viewModel(), autoStartWorkout: Boolean = false) {
    val ui by vm.uiState.collectAsState()
    val context = LocalContext.current
    var screen by rememberSaveable { mutableStateOf(AppScreen.HOME) }

    // Mantem a tela ligada durante treinos e alongamentos em execucao.
    LaunchedEffect(screen) {
        val activity = context as? Activity ?: return@LaunchedEffect
        if (screen == AppScreen.WORKOUT || screen == AppScreen.STRETCH_SESSION) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    var editingProfile by rememberSaveable { mutableStateOf(false) }
    var selectedExerciseId by rememberSaveable { mutableStateOf<Long?>(null) }
    var planEditorDayId by rememberSaveable { mutableStateOf<Long?>(null) }
    var addToPlanExercise by remember { mutableStateOf<ExerciseEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    // Pede permissao quando a notificacao passa a ser util (treino/timer),
    // em vez de na primeira abertura do app.
    LaunchedEffect(ui.workout?.sessionId) {
        if (ui.workout != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(ui.message) {
        val message = ui.message ?: return@LaunchedEffect
        vm.consumeMessage()
        snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Long)
    }

    LaunchedEffect(screen, ui.workout, ui.saving) {
        if (screen == AppScreen.WORKOUT && ui.workout == null && !ui.saving) {
            screen = AppScreen.HOME
        }
    }

    var autoStartConsumed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(autoStartWorkout, ui.loading, ui.onboardingDone) {
        if (autoStartWorkout && !autoStartConsumed && !ui.loading && ui.onboardingDone) {
            autoStartConsumed = true
            vm.startWorkout()
            screen = AppScreen.WORKOUT
        }
    }

    var autoNavConsumed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(ui.workout?.sessionId, ui.loading, screen) {
        if (ui.workout == null) {
            autoNavConsumed = false
        } else if (!ui.loading && screen == AppScreen.HOME && !autoNavConsumed) {
            autoNavConsumed = true
            screen = AppScreen.WORKOUT
        }
    }

    // Restaura telas que dependem de dados carregados depois de o processo ser recriado.
    LaunchedEffect(screen, ui.planEditor, ui.loading, ui.days) {
        if (screen == AppScreen.PLAN_EDITOR && ui.planEditor == null && !ui.loading) {
            val dayId = planEditorDayId ?: ui.days.firstOrNull()?.id
            if (dayId != null) vm.openPlanEditor(dayId) else screen = AppScreen.HOME
        }
    }

    LaunchedEffect(screen, ui.loading, selectedExerciseId, ui.library) {
        val needsExercise = screen == AppScreen.DETAIL || screen == AppScreen.STATS
        if (needsExercise && !ui.loading && ui.library.isNotEmpty() &&
            ui.library.none { it.id == selectedExerciseId }
        ) {
            screen = AppScreen.LIBRARY
        }
    }

    BackHandler(enabled = screen == AppScreen.DETAIL) {
        screen = AppScreen.LIBRARY
    }

    BackHandler(enabled = screen == AppScreen.PLAN_EDITOR) {
        vm.closePlanEditor()
        screen = AppScreen.HOME
    }

    BackHandler(enabled = screen == AppScreen.STATS) {
        vm.closeExerciseStats()
        screen = AppScreen.DETAIL
    }

    BackHandler(enabled = screen == AppScreen.STRETCH_SESSION) {
        vm.finishStretchSession()
        screen = AppScreen.STRETCH
    }

    // A sessão de alongamento é criada de forma assíncrona: a tela só abre
    // quando ela existe. Quando termina, volta para a lista de rotinas.
    var stretchWasActive by remember { mutableStateOf(false) }
    LaunchedEffect(ui.stretchSession, screen) {
        val session = ui.stretchSession
        if (session == null) {
            if (stretchWasActive && screen == AppScreen.STRETCH_SESSION) {
                stretchWasActive = false
                screen = AppScreen.STRETCH
            }
        } else {
            stretchWasActive = true
            if (screen == AppScreen.STRETCH) screen = AppScreen.STRETCH_SESSION
        }
    }

    BackHandler(enabled = screen == AppScreen.CARDIO) {
        screen = AppScreen.HOME
    }

    BackHandler(enabled = screen == AppScreen.QUICK_WORKOUT) {
        screen = AppScreen.HOME
    }

    LaunchedEffect(ui.workout?.sessionId) {
        if (screen == AppScreen.QUICK_WORKOUT && ui.workout != null) {
            screen = AppScreen.WORKOUT
        }
    }

    val loadError = ui.loadError
    if (loadError != null && ui.days.isEmpty()) {
        LoadErrorScreen(message = loadError, onRetry = vm::refresh)
        return
    }

    if (ui.loading && ui.days.isEmpty()) {
        LoadingScreen()
        return
    }

    if (!ui.onboardingDone) {
        OnboardingScreen(
            initial = ui.profile,
            editing = false,
            onCancel = null,
            onSave = { profile, regenerate -> vm.saveProfile(profile, regenerate) }
        )
        return
    }

    if (screen == AppScreen.ONBOARDING) {
        OnboardingScreen(
            initial = ui.profile,
            editing = editingProfile,
            onCancel = {
                screen = AppScreen.SETTINGS
                editingProfile = false
            },
            onSave = { profile, regenerate ->
                vm.saveProfile(profile, regenerate)
                screen = AppScreen.SETTINGS
                editingProfile = false
            }
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (screen != AppScreen.WORKOUT && screen != AppScreen.DETAIL &&
                screen != AppScreen.PLAN_EDITOR && screen != AppScreen.STATS &&
                screen != AppScreen.STRETCH_SESSION && screen != AppScreen.CARDIO &&
                screen != AppScreen.QUICK_WORKOUT
            ) {
                AppBottomBar(
                    current = screen,
                    onSelect = { screen = it }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (screen) {
                AppScreen.ONBOARDING -> Unit

                AppScreen.QUICK_WORKOUT -> QuickWorkoutScreen(
                    library = ui.library,
                    onBack = { screen = AppScreen.HOME },
                    onStart = vm::startQuickWorkout
                )

                AppScreen.CARDIO -> CardioScreen(
                    sessions = ui.cardio,
                    onSave = vm::saveCardio,
                    onDelete = vm::deleteCardio,
                    onBack = { screen = AppScreen.HOME }
                )

                AppScreen.STRETCH -> StretchHomeScreen(
                    routines = ui.stretchRoutines,
                    stretches = ui.stretches,
                    sessions = ui.stretchSessions,
                    streak = ui.stretchStreak,
                    onStartRoutine = { routine -> vm.startStretchSession(routine) },
                    onCreateRoutine = vm::createCustomRoutine,
                    onDeleteRoutine = vm::deleteStretchRoutine
                )

                AppScreen.STRETCH_SESSION -> {
                    val session = ui.stretchSession
                    if (session != null) {
                        StretchSessionScreen(
                            session = session,
                            onSkip = vm::skipStretch,
                            onPrevious = vm::previousStretch,
                            onTogglePause = vm::toggleStretchPause,
                            onSkipBreak = vm::skipStretchBreak,
                            onFinish = {
                                vm.finishStretchSession()
                                screen = AppScreen.STRETCH
                            }
                        )
                    }
                }

                AppScreen.STATS -> {
                    val exercise = ui.library.firstOrNull { it.id == selectedExerciseId }
                    if (exercise != null) {
                        ExerciseStatsScreen(
                            exercise = exercise,
                            history = ui.exerciseHistory,
                            onBack = {
                                vm.closeExerciseStats()
                                screen = AppScreen.DETAIL
                            }
                        )
                    }
                }

                AppScreen.PLAN_EDITOR -> {
                    val day = ui.planEditor
                    if (day == null) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    } else {
                        PlanEditorScreen(
                            day = day,
                            days = ui.days,
                            library = ui.library,
                            onBack = {
                                vm.closePlanEditor()
                                screen = AppScreen.HOME
                            },
                            onSelectDay = { dayId ->
                                planEditorDayId = dayId
                                vm.openPlanEditor(dayId)
                            },
                            onUpdate = vm::updatePlanExercise,
                            onRemove = vm::removePlanExercise,
                            onReplace = vm::replacePlanExercise,
                            onMove = vm::movePlanExercise,
                            onAdd = { exerciseId -> vm.addExerciseToDay(day.id, exerciseId) }
                        )
                    }
                }

                AppScreen.HOME -> DashboardScreen(
                    ui = ui,
                    onStartWorkout = {
                        vm.startWorkout()
                        screen = AppScreen.WORKOUT
                    },
                    onOpenHistory = { screen = AppScreen.PROGRESS },
                    onOpenCardio = { screen = AppScreen.CARDIO },
                    onOpenQuickWorkout = { screen = AppScreen.QUICK_WORKOUT },
                    onEditPlan = { dayId ->
                        planEditorDayId = dayId
                        vm.openPlanEditor(dayId)
                        screen = AppScreen.PLAN_EDITOR
                    },
                    onRefresh = vm::refresh,
                    onRestartWeek = vm::restartWeek,
                    onFinishDayWithoutWorkout = vm::finishDayWithoutWorkout
                )

                AppScreen.LIBRARY -> ExerciseLibraryScreen(
                    exercises = ui.library,
                    favorites = ui.favorites,
                    onOpenExercise = { exercise ->
                        selectedExerciseId = exercise.id
                        screen = AppScreen.DETAIL
                    },
                    onToggleFavorite = vm::toggleFavorite
                )

                AppScreen.PROGRESS -> {
                    val detail = ui.sessionDetail
                    if (detail != null) {
                        HistoryScreen(
                            detail = detail,
                            onBack = vm::closeSession
                        )
                    } else {
                        ProgressScreen(
                            progress = ui.progress,
                            history = ui.history,
                            cardio = ui.cardio,
                            onOpenSession = vm::openSession,
                            onSaveManual = vm::saveManualWorkout
                        )
                    }
                }

                AppScreen.SETTINGS -> SettingsScreen(
                    settings = ui.settings,
                    mediaDownload = ui.mediaDownload,
                    exerciseCount = ui.library.size,
                    sessionCount = ui.progress.totalWorkouts,
                    profile = ui.profile,
                    autoFinishWorkout = ui.autoFinishWorkout,
                    onDefaultRest = vm::setDefaultRest,
                    onAutoFinish = vm::setAutoFinishWorkout,
                    onReminders = vm::setReminders,
                    onEditProfile = {
                        editingProfile = true
                        screen = AppScreen.ONBOARDING
                    },
                    onDownloadMedia = vm::downloadMedia,
                    onCancelDownload = vm::cancelMediaDownload,
                    onExportBackup = vm::exportBackup,
                    onImportBackup = vm::importBackup,
                    onExportCsv = vm::exportCsv,
                    onOpenDataHealth = {
                        vm.loadDataHealth()
                        screen = AppScreen.DATA_HEALTH
                    },
                )

                AppScreen.DATA_HEALTH -> DataHealthScreen(
                    health = ui.dataHealth,
                    onBack = { screen = AppScreen.SETTINGS },
                    onRefresh = vm::loadDataHealth,
                    onClearDiagnostics = vm::clearDiagnostics,
                    onExportDiagnostics = vm::exportDiagnostics
                )

                AppScreen.WORKOUT -> {
                    val workout = ui.workout
                    if (workout != null) {
                        WorkoutScreen(
                            ui = ui,
                            workout = workout,
                            autoFinish = ui.autoFinishWorkout,
                            onToggleSet = vm::toggleSet,
                            onUpdateSet = vm::updateSetInput,
                            onSetType = vm::setSetType,
                            onAddSet = vm::addSet,
                            onSkipRest = vm::skipRest,
                            onDismissRest = vm::dismissRest,
                            onFinish = vm::finishWorkout,
                            onFinishEmpty = { vm.finishWorkout(allowEmpty = true) },
                            onExit = {
                                vm.cancelWorkout()
                                screen = AppScreen.HOME
                            }
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                AppScreen.DETAIL -> {
                    val exercise = ui.library.firstOrNull { it.id == selectedExerciseId }
                    if (exercise == null) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    } else {
                        val similar = similarExercises(exercise, ui.library)
                        ExerciseDetailScreen(
                            exercise = exercise,
                            favorite = exercise.id in ui.favorites,
                            videoUri = ExerciseMedia.videoUri(context, exercise),
                            hasLocalVideo = ExerciseMedia.hasLocalVideo(context, exercise),
                            similar = similar,
                            onBack = { screen = AppScreen.LIBRARY },
                            onToggleFavorite = { vm.toggleFavorite(exercise.id) },
                            onAddToPlan = { addToPlanExercise = exercise },
                            onOpenStats = {
                                vm.openExerciseStats(exercise.id)
                                screen = AppScreen.STATS
                            },
                            onOpenSimilar = { item ->
                                selectedExerciseId = item.id
                            }
                        )
                    }
                }
            }
        }
    }

    val summary = ui.summary
    if (summary != null) {
        AlertDialog(
            onDismissRequest = vm::dismissSummary,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    if (summary.kind == "stretch") "Alongamento concluído"
                    else "Treino concluído"
                )
            },
            text = {
                Column {
                    Text(
                        text = summary.title,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Duração: ${formatDuration(summary.durationSeconds)}")
                    Text("Exercícios: ${summary.exercises}")
                    Text("Séries: ${summary.setsDone}/${summary.setsTotal}")
                    if (summary.kind == "workout" && summary.volumeKg > 0) {
                        Text("Volume: ${summary.volumeKg.toInt()} kg")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val wasWorkout = summary.kind == "workout"
                        vm.dismissSummary()
                        if (wasWorkout) screen = AppScreen.STRETCH
                    }
                ) {
                    Text(if (summary.kind == "workout") "Alongar agora" else "Fechar")
                }
            },
            dismissButton = if (summary.kind == "workout") {
                { TextButton(onClick = vm::dismissSummary) { Text("Fechar") } }
            } else {
                null
            }
        )
    }

    val target = addToPlanExercise
    if (target != null) {
        AlertDialog(
            onDismissRequest = { addToPlanExercise = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Adicionar a um treino") },
            text = {
                Column {
                    ui.days.forEach { day ->
                        TextButton(
                            onClick = {
                                vm.addExerciseToDay(day.id, target.id)
                                addToPlanExercise = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${day.letter} • ${day.title}",
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Start
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { addToPlanExercise = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun LoadErrorScreen(message: String, onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            DumbbellMark(modifier = Modifier.size(56.dp))
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Não foi possível carregar",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            TextButton(onClick = onRetry) {
                Text("Tentar novamente")
            }
        }
    }
}

private fun formatDuration(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return if (minutes > 0) "${minutes} min ${seconds}s" else "${seconds}s"
}

private fun similarExercises(
    exercise: ExerciseEntity,
    library: List<ExerciseEntity>
): List<ExerciseEntity> {
    val bySlug = library.associateBy { it.slug }
    val explicit = exercise.similarSlugs
        .split("\n", ",")
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .mapNotNull { bySlug[it] }
        .filter { it.id != exercise.id }
    if (explicit.isNotEmpty()) return explicit
    return library
        .filter { it.id != exercise.id && it.bodyPart == exercise.bodyPart }
        .take(6)
}

@Composable
private fun AppBottomBar(current: AppScreen, onSelect: (AppScreen) -> Unit) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        NavigationBarItem(
            selected = current == AppScreen.HOME,
            onClick = { onSelect(AppScreen.HOME) },
            icon = { Icon(Icons.Filled.Home, contentDescription = null) },
            label = { Text("Início") },
            colors = navColors()
        )
        NavigationBarItem(
            selected = current == AppScreen.LIBRARY,
            onClick = { onSelect(AppScreen.LIBRARY) },
            icon = { Icon(Icons.Filled.FitnessCenter, contentDescription = null) },
            label = { Text("Exercícios") },
            colors = navColors()
        )
        NavigationBarItem(
            selected = current == AppScreen.PROGRESS,
            onClick = { onSelect(AppScreen.PROGRESS) },
            icon = { Icon(Icons.Filled.BarChart, contentDescription = null) },
            label = { Text("Progresso", maxLines = 1, style = MaterialTheme.typography.labelSmall) },
            alwaysShowLabel = true,
            colors = navColors()
        )
        NavigationBarItem(
            selected = current == AppScreen.STRETCH,
            onClick = { onSelect(AppScreen.STRETCH) },
            icon = { Icon(Icons.Filled.SelfImprovement, contentDescription = null) },
            label = { Text("Alongar", maxLines = 1, style = MaterialTheme.typography.labelSmall) },
            alwaysShowLabel = true,
            colors = navColors()
        )
        NavigationBarItem(
            selected = current == AppScreen.SETTINGS,
            onClick = { onSelect(AppScreen.SETTINGS) },
            icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
            label = { Text("Ajustes") },
            colors = navColors()
        )
    }
}

@Composable
private fun navColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = MaterialTheme.colorScheme.primary,
    selectedTextColor = MaterialTheme.colorScheme.primary,
    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
)
