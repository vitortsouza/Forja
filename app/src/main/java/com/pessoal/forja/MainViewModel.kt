package com.pessoal.forja

import android.app.Application
import android.database.sqlite.SQLiteException
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pessoal.forja.data.AppPreferences
import com.pessoal.forja.data.AutoBackup
import com.pessoal.forja.data.CardioSessionEntity
import com.pessoal.forja.data.CloudBackup
import com.pessoal.forja.data.CloudBackupException
import com.pessoal.forja.data.CloudBackupRules
import com.pessoal.forja.data.CloudBackupSync
import com.pessoal.forja.data.CloudBackupUi
import com.pessoal.forja.data.DataHealth
import com.pessoal.forja.data.DaySummary
import com.pessoal.forja.data.Diagnostics
import com.pessoal.forja.data.ExerciseEntity
import com.pessoal.forja.data.GymRepository
import com.pessoal.forja.data.ProgressionRules
import com.pessoal.forja.data.ProgressData
import com.pessoal.forja.data.SessionDetail
import com.pessoal.forja.data.SetRecordEntity
import com.pessoal.forja.data.SettingsData
import com.pessoal.forja.data.StretchEntity
import com.pessoal.forja.data.StretchRoutineEntity
import com.pessoal.forja.data.StretchSessionEntity
import com.pessoal.forja.data.StretchSessionStore
import com.pessoal.forja.data.UserProfileEntity
import com.pessoal.forja.data.WorkoutSessionEntity
import com.pessoal.forja.media.MediaDownloadProgress
import com.pessoal.forja.media.MediaDownloadState
import com.pessoal.forja.reminder.ReminderScheduler
import com.pessoal.forja.service.StretchTimerService
import com.pessoal.forja.media.MediaDownloadWorker
import com.pessoal.forja.service.RestTimerService
import com.pessoal.forja.widget.ForjaWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.File
import java.io.IOException
import java.util.Locale

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = GymRepository(application.applicationContext)
    private val _uiState = MutableStateFlow(
        AppUiState(
            cloudBackup = CloudBackup.load(application.applicationContext),
            autoFinishWorkout = AppPreferences.autoFinishWorkout(application.applicationContext)
        )
    )
    val uiState = _uiState.asStateFlow()
    private var appliedReminderKey: String? = null

    /**
     * Ações da UI (salvar série, mover exercício, favoritar…) não podem
     * derrubar o processo se o banco falhar. Toda corrotina de ação usa este
     * handler: registra no diagnóstico e avisa o usuário.
     */
    private val actionErrorHandler = CoroutineExceptionHandler { _, error ->
        Diagnostics.log(getApplication(), "ui_action", "falha ao executar ação", error)
        _uiState.update {
            it.copy(message = "Não foi possível concluir a ação. Tente novamente.")
        }
    }

    private fun launchSafe(block: suspend CoroutineScope.() -> Unit): Job =
        viewModelScope.launch(actionErrorHandler, block = block)

    private val stretchController = StretchSessionController(
        app = getApplication(),
        repository = repository,
        state = _uiState,
        scope = viewModelScope,
        errorHandler = actionErrorHandler
    )

    init {
        refresh()
        stretchController.restore()
        observeRestTimer()
        observeMediaDownload()
        runCatching { AutoBackup.schedule(getApplication()) }
        runCatching { CloudBackup.schedule(getApplication()) }
    }

    fun setAutoFinishWorkout(enabled: Boolean) {
        AppPreferences.setAutoFinishWorkout(getApplication(), enabled)
        _uiState.update { it.copy(autoFinishWorkout = enabled) }
    }

    fun dismissSummary() {
        _uiState.update { it.copy(summary = null) }
    }

    private fun buildWorkoutSummary(workout: WorkoutUi): SessionSummaryUi {
        val completedSets = workout.exercises
            .flatMap { it.setsData }
            .filter { it.completed }
        val volume = completedSets.sumOf { parseWeight(it.weight) * parseReps(it.reps) }
        return SessionSummaryUi(
            title = workout.title,
            kind = "workout",
            durationSeconds = ((System.currentTimeMillis() - workout.startedAt) / 1000L)
                .toInt().coerceAtLeast(0),
            setsDone = workout.doneSets,
            setsTotal = workout.totalSets,
            volumeKg = volume,
            exercises = workout.exercises.count { it.isComplete }
        )
    }

    fun refresh() {
        launchSafe {
            _uiState.update { it.copy(loading = true, loadError = null) }
            try {
                val data = repository.loadDashboard()
                val library = repository.loadLibrary()
                val favorites = repository.favoriteIds()
                val progress = repository.loadProgress()
                val settings = repository.loadSettings()
                val profile = repository.loadProfile()
                val onboardingDone = repository.isOnboardingDone()
                val stretches = repository.loadStretches()
                val routines = repository.loadStretchRoutines()
                val stretchSessions = repository.stretchSessions()
                val streak = repository.stretchStreak()
                val cardio = repository.loadCardio()
                val reminderKey = "${settings.remindersEnabled}:${settings.reminderHour}:" +
                    "${settings.reminderMinute}:${settings.reminderDaysCsv}"
                if (reminderKey != appliedReminderKey) {
                    runCatching { ReminderScheduler.apply(getApplication(), settings) }
                    appliedReminderKey = reminderKey
                }
                val active = if (_uiState.value.workout == null) repository.activeWorkout() else null
                val restored = active?.let { buildRestoredWorkout(it, data.days, data.completedDays) }
                _uiState.update {
                    it.copy(
                        loading = false,
                        loadError = null,
                        workout = it.workout ?: restored,
                        week = data.week,
                        cycle = data.cycle,
                        days = data.days,
                        completedDays = data.completedDays,
                        history = data.history,
                        library = library,
                        favorites = favorites,
                        progress = progress,
                        settings = settings,
                        profile = profile,
                        onboardingDone = onboardingDone,
                        stretches = stretches,
                        stretchRoutines = routines,
                        stretchSessions = stretchSessions,
                        stretchStreak = streak,
                        cardio = cardio
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                Diagnostics.log(getApplication(), "refresh", "falha ao carregar dados", error)
                val message = loadErrorMessage(error)
                _uiState.update {
                    it.copy(
                        loading = false,
                        loadError = message,
                        message = if (it.days.isEmpty()) it.message else message
                    )
                }
            }
        }
    }

    private fun loadErrorMessage(error: Throwable): String = when (error) {
        is JSONException ->
            "Os catálogos internos do app não puderam ser lidos. Reinstale o APK para restaurar os arquivos."
        is SQLiteException ->
            "O banco de dados local apresentou um erro. Exporte um backup se possível e tente novamente."
        is IllegalStateException ->
            "Não foi possível abrir o banco de dados local. Se o erro continuar, limpe os dados do app " +
                "(Ajustes do Android > Forja > Armazenamento) depois de exportar um backup."
        is IOException -> "Falha ao ler os arquivos internos do app."
        else -> "Não foi possível carregar seus dados. Tente novamente."
    }

    fun loadDataHealth() {
        launchSafe {
            runCatching { repository.dataHealth() }
                .onSuccess { health -> _uiState.update { it.copy(dataHealth = health) } }
                .onFailure { error ->
                    Diagnostics.log(getApplication(), "health", "falha ao ler saúde", error)
                    _uiState.update { it.copy(message = "Não foi possível ler a saúde dos dados.") }
                }
        }
    }

    fun clearDiagnostics() {
        Diagnostics.clear(getApplication())
        loadDataHealth()
    }

    fun exportDiagnostics(uri: Uri) {
        launchSafe {
            val health = runCatching { repository.dataHealth() }.getOrNull()
            val summary = buildString {
                appendLine("Forja ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                if (health != null) {
                    appendLine("Exercícios: ${health.exercises}")
                    appendLine("Alongamentos: ${health.stretches}")
                    appendLine("Rotinas: ${health.routines}")
                    appendLine("Treinos: ${health.workouts}")
                    appendLine("Sessões de alongamento: ${health.stretchSessions}")
                    appendLine("Cardio: ${health.cardio}")
                    appendLine("Ciclo/semana: ${health.cycle}/${health.week}")
                    appendLine("Dias no plano: ${health.planDays}")
                    appendLine("Sem mídia: ${health.missingMedia}")
                    appendLine("Sem instruções: ${health.missingInstructions}")
                }
                appendLine()
                append(health?.diagnostics ?: Diagnostics.read(getApplication()))
            }
            runCatching {
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use {
                        it.write(summary.toByteArray(Charsets.UTF_8))
                    } ?: error("Arquivo de destino indisponível.")
                }
            }.onSuccess {
                _uiState.update { it.copy(message = "Diagnóstico exportado.") }
            }.onFailure { error ->
                Diagnostics.log(getApplication(), "diagnostics", "falha ao exportar", error)
                _uiState.update { it.copy(message = "Não foi possível exportar o diagnóstico.") }
            }
        }
    }

    fun saveManualWorkout(title: String, completedAt: Long, durationMinutes: Int) {
        launchSafe {
            repository.saveManualWorkout(title, completedAt, durationMinutes)
            val data = repository.loadDashboard()
            val progress = repository.loadProgress()
            _uiState.update {
                it.copy(
                    history = data.history,
                    progress = progress,
                    message = "Treino manual registrado."
                )
            }
            ForjaWidgetProvider.refresh(getApplication())
        }
    }

    fun saveCardio(item: CardioSessionEntity) {
        launchSafe {
            repository.saveCardio(item)
            val cardio = repository.loadCardio()
            val progress = repository.loadProgress()
            _uiState.update {
                it.copy(cardio = cardio, progress = progress, message = "Cardio registrado.")
            }
        }
    }

    fun deleteCardio(id: Long) {
        launchSafe {
            repository.deleteCardio(id)
            val cardio = repository.loadCardio()
            val progress = repository.loadProgress()
            _uiState.update { it.copy(cardio = cardio, progress = progress) }
        }
    }

    private fun buildRestoredWorkout(
        data: com.pessoal.forja.data.ActiveWorkoutData,
        days: List<DaySummary>,
        completedDays: Set<Int>
    ): WorkoutUi {
        val session = data.session
        val exercises = data.day.exercises.map { row ->
            val saved = data.sets.filter { it.exerciseId == row.exerciseId }
            val warmup = row.warmupSets.coerceAtLeast(0)
            val expected = (1..warmup).toList() +
                (1..row.sets).map { it + warmup }
            val numbers = (expected + saved.map { it.setNumber })
                .filter { it > 0 }
                .distinct()
                .sorted()
            ActiveExercise(
                planExerciseId = row.planExerciseId,
                exerciseId = row.exerciseId,
                name = row.exerciseName,
                muscleGroup = row.muscleGroup,
                equipment = row.equipment,
                sets = numbers.size,
                reps = row.reps,
                isCardio = row.isCardio,
                measureMode = row.measureMode,
                restSeconds = row.restSeconds,
                setsData = numbers.map { number ->
                    val savedSet = saved.firstOrNull { it.setNumber == number }
                    val isWarmup = number <= warmup
                    SetEntry(
                        number = number,
                        weight = savedSet?.weightKg?.takeIf { it > 0.0 }?.let(::formatWeight) ?: "",
                        reps = savedSet?.reps?.toString()
                            ?: if (isWarmup && row.measureMode != "time") "12" else defaultRepsFor(row),
                        setType = savedSet?.setType ?: if (isWarmup) "aquecimento" else "normal",
                        completed = savedSet != null && savedSet.completedAt > 0
                    )
                }
            )
        }
        return WorkoutUi(
            sessionId = session.id,
            dayId = data.day.id,
            letter = data.day.letter,
            title = data.day.title,
            tip = data.day.tip,
            week = session.week,
            cycle = session.cycle,
            startedAt = session.startedAt,
            exercises = exercises,
            closesCycle = session.week >= GymRepository.WEEKS_PER_CYCLE &&
                days.count { it.id != session.planDayId && it.dayIndex !in completedDays } == 0
        )
    }

    fun startWorkout() {
        val state = _uiState.value
        val day = state.nextDay ?: return
        launchSafe {
            val sessionId = repository.startSession(day, state.week, state.cycle)
            val exercises = day.exercises.map { row ->
                val last = repository.lastSetForExercise(row.exerciseId)
                val defaultWeight = last?.weightKg?.takeIf { it > 0.0 }?.let(::formatWeight) ?: ""
                val defaultReps = last?.reps?.takeIf { it > 0 }?.toString() ?: defaultRepsFor(row)
                ActiveExercise(
                    planExerciseId = row.planExerciseId,
                    exerciseId = row.exerciseId,
                    name = row.exerciseName,
                    muscleGroup = row.muscleGroup,
                    equipment = row.equipment,
                    sets = row.sets,
                    reps = row.reps,
                    isCardio = row.isCardio,
                    measureMode = row.measureMode,
                    restSeconds = row.restSeconds,
                    setsData = buildSetEntries(
                        workSets = row.sets,
                        warmupSets = row.warmupSets,
                        weight = defaultWeight,
                        workReps = defaultReps,
                        measureMode = row.measureMode,
                        baseWeight = last?.weightKg ?: 0.0
                    ),
                    progression = ProgressionRules.suggestion(
                        lastWeightKg = last?.weightKg ?: 0.0,
                        lastReps = last?.reps ?: 0,
                        targetReps = row.reps,
                        measureMode = row.measureMode
                    )
                )
            }
            _uiState.update {
                it.copy(
                    workout = WorkoutUi(
                        sessionId = sessionId,
                        dayId = day.id,
                        letter = day.letter,
                        title = day.title,
                        tip = day.tip,
                        week = state.week,
                        cycle = state.cycle,
                        startedAt = System.currentTimeMillis(),
                        exercises = exercises,
                        closesCycle = state.week >= GymRepository.WEEKS_PER_CYCLE &&
                            state.days.count { it.dayIndex !in state.completedDays && it.id != day.id } == 0
                    ),
                    rest = RestUi(),
                    message = null
                )
            }
        }
    }

    fun startQuickWorkout(exerciseIds: List<Long>) {
        val state = _uiState.value
        val selected = exerciseIds.distinct().mapNotNull { id ->
            state.library.firstOrNull { it.id == id }
        }
        if (selected.isEmpty()) {
            _uiState.update { it.copy(message = "Escolha ao menos um exercício.") }
            return
        }
        launchSafe {
            val defaultRest = state.settings.defaultRestSeconds
            val exercises = selected.mapIndexed { index, exercise ->
                val last = repository.lastSetForExercise(exercise.id)
                val defaultWeight = last?.weightKg?.takeIf { it > 0.0 }?.let(::formatWeight) ?: ""
                val defaultReps = last?.reps?.takeIf { it > 0 }?.toString() ?: exercise.defaultReps
                val sets = exercise.defaultSets.coerceIn(1, 10)
                val warmup = if (index == 0) 1 else 0
                ActiveExercise(
                    planExerciseId = -(index + 1L),
                    exerciseId = exercise.id,
                    name = exercise.name,
                    muscleGroup = exercise.muscleGroup,
                    equipment = exercise.equipment,
                    sets = sets,
                    reps = defaultReps,
                    isCardio = exercise.isCardio,
                    measureMode = exercise.measureMode,
                    restSeconds = exercise.defaultRestSeconds.coerceIn(5, 600)
                        .takeIf { it != 60 } ?: defaultRest,
                    setsData = buildSetEntries(
                        workSets = sets,
                        warmupSets = warmup,
                        weight = defaultWeight,
                        workReps = defaultReps,
                        measureMode = exercise.measureMode,
                        baseWeight = last?.weightKg ?: 0.0
                    ),
                    progression = ProgressionRules.suggestion(
                        lastWeightKg = last?.weightKg ?: 0.0,
                        lastReps = last?.reps ?: 0,
                        targetReps = defaultReps,
                        measureMode = exercise.measureMode
                    )
                )
            }
            val totalSets = exercises.sumOf { it.setsData.size }
            val sessionId = repository.startQuickSession(totalSets)
            repository.seedSessionSets(
                sessionId = sessionId,
                records = exercises.flatMap { exercise ->
                    exercise.setsData.map { set ->
                        SetRecordEntity(
                            sessionId = sessionId,
                            exerciseId = exercise.exerciseId,
                            exerciseName = exercise.name,
                            setNumber = set.number,
                            weightKg = parseWeight(set.weight),
                            reps = parseReps(set.reps),
                            setType = set.setType,
                            completedAt = 0
                        )
                    }
                }
            )
            _uiState.update {
                it.copy(
                    workout = WorkoutUi(
                        sessionId = sessionId,
                        dayId = -1,
                        letter = "R",
                        title = "Treino rápido",
                        tip = "",
                        week = state.week,
                        cycle = state.cycle,
                        startedAt = System.currentTimeMillis(),
                        exercises = exercises
                    ),
                    rest = RestUi(),
                    message = null
                )
            }
        }
    }

    fun updateSetInput(planExerciseId: Long, setNumber: Int, weight: String, reps: String) {
        updateWorkout { workout ->
            workout.copy(
                exercises = workout.exercises.map { exercise ->
                    if (exercise.planExerciseId != planExerciseId) exercise
                    else exercise.copy(
                        setsData = exercise.setsData.map { set ->
                            if (set.number == setNumber) set.copy(weight = weight, reps = reps) else set
                        }
                    )
                }
            )
        }
    }

    fun setSetType(planExerciseId: Long, setNumber: Int, type: String) {
        updateWorkout { workout ->
            workout.copy(
                exercises = workout.exercises.map { exercise ->
                    if (exercise.planExerciseId != planExerciseId) exercise
                    else exercise.copy(
                        setsData = exercise.setsData.map { set ->
                            if (set.number == setNumber) set.copy(setType = type) else set
                        }
                    )
                }
            )
        }
    }

    fun addSet(planExerciseId: Long) {
        val workout = _uiState.value.workout ?: return
        val exercise = workout.exercises.firstOrNull {
            it.planExerciseId == planExerciseId
        } ?: return
        val last = exercise.setsData.lastOrNull()
        val number = (exercise.setsData.maxOfOrNull { it.number } ?: 0) + 1
        val weight = last?.weight.orEmpty()
        val reps = last?.reps.orEmpty()

        updateWorkout { current ->
            current.copy(
                exercises = current.exercises.map { item ->
                    if (item.planExerciseId != planExerciseId) item
                    else item.copy(
                        sets = item.sets + 1,
                        setsData = item.setsData + SetEntry(
                            number = number,
                            weight = weight,
                            reps = reps
                        )
                    )
                }
            )
        }
        launchSafe {
            repository.addSetPlaceholder(
                sessionId = workout.sessionId,
                exerciseId = exercise.exerciseId,
                exerciseName = exercise.name,
                setNumber = number,
                weightKg = parseWeight(weight),
                reps = parseReps(reps)
            )
        }
    }

    fun toggleSet(planExerciseId: Long, setNumber: Int) {
        val workout = _uiState.value.workout ?: return
        val exercise = workout.exercises.firstOrNull { it.planExerciseId == planExerciseId } ?: return
        val set = exercise.setsData.firstOrNull { it.number == setNumber } ?: return

        if (set.completed) {
            updateWorkout { current ->
                current.copy(
                    exercises = current.exercises.map { item ->
                        if (item.planExerciseId != planExerciseId) item
                        else item.copy(
                            setsData = item.setsData.map { entry ->
                                if (entry.number == setNumber) entry.copy(completed = false) else entry
                            }
                        )
                    }
                )
            }
            launchSafe {
                repository.removeSet(workout.sessionId, exercise.exerciseId, setNumber)
            }
            return
        }

        val weight = if (exercise.measureMode == "time") 0.0 else parseWeight(set.weight)
        val reps = parseReps(set.reps)
        if (exercise.measureMode != "time" && reps <= 0) {
            _uiState.update { it.copy(message = "Informe as repetições antes de concluir a série.") }
            return
        }
        updateWorkout { current ->
            current.copy(
                exercises = current.exercises.map { item ->
                    if (item.planExerciseId != planExerciseId) item
                    else item.copy(
                        setsData = item.setsData.map { entry ->
                            if (entry.number == setNumber) entry.copy(completed = true) else entry
                        }
                    )
                }
            )
        }
        launchSafe {
            repository.saveSet(
                sessionId = workout.sessionId,
                exerciseId = exercise.exerciseId,
                exerciseName = exercise.name,
                setNumber = setNumber,
                weightKg = weight,
                reps = reps,
                setType = set.setType,
                rpe = set.rpe.toDoubleOrNull(),
                notes = set.notes
            )
        }
        // Descanso só faz sentido se ainda houver série ou exercício pendente.
        val stillPending = _uiState.value.workout
            ?.exercises
            ?.any { !it.isComplete } == true
        if (stillPending) {
            startRest(
                if (exercise.restSeconds == 60) {
                    _uiState.value.settings.defaultRestSeconds
                } else {
                    exercise.restSeconds
                }
            )
        } else {
            RestTimerService.dismiss(getApplication())
        }
    }

    fun skipRest() {
        RestTimerService.skip(getApplication())
    }

    fun dismissRest() {
        RestTimerService.dismiss(getApplication())
    }

    private fun startRest(seconds: Int) {
        RestTimerService.start(getApplication(), seconds.coerceIn(5, 600))
    }

    fun cancelWorkout() {
        val workout = _uiState.value.workout
        RestTimerService.dismiss(getApplication())
        _uiState.update { it.copy(workout = null, rest = RestUi(), saving = false) }
        if (workout != null) {
            launchSafe { repository.cancelSession(workout.sessionId) }
        }
    }

    fun finishWorkout() {
        val state = _uiState.value
        val workout = state.workout ?: return
        if (state.saving) return
        val summary = buildWorkoutSummary(workout)

        val plannedDay = if (workout.dayId > 0) {
            state.days.firstOrNull { it.id == workout.dayId }
        } else {
            null
        }
        if (workout.dayId > 0 && plannedDay == null) {
            RestTimerService.dismiss(getApplication())
            _uiState.update { it.copy(saving = true, rest = RestUi()) }
            launchSafe {
                val result = repository.finishOrphanSession(
                    sessionId = workout.sessionId,
                    week = workout.week,
                    cycle = workout.cycle
                )
                val data = repository.loadDashboard()
                val progress = repository.loadProgress()
                _uiState.update {
                    it.copy(
                        saving = false,
                        workout = null,
                        summary = summary,
                        week = data.week,
                        cycle = data.cycle,
                        days = data.days,
                        completedDays = data.completedDays,
                        history = data.history,
                        progress = progress,
                        message = result.message
                    )
                }
                ForjaWidgetProvider.refresh(getApplication())
            }
            return
        }

        RestTimerService.dismiss(getApplication())
        _uiState.update { it.copy(saving = true, rest = RestUi()) }

        if (workout.dayId <= 0) {
            launchSafe {
                val result = repository.finishQuickSession(workout.sessionId)
                val data = repository.loadDashboard()
                val progress = repository.loadProgress()
                _uiState.update {
                    it.copy(
                        saving = false,
                        workout = null,
                        summary = summary,
                        week = data.week,
                        cycle = data.cycle,
                        days = data.days,
                        completedDays = data.completedDays,
                        history = data.history,
                        progress = progress,
                        message = result.message
                    )
                }
                ForjaWidgetProvider.refresh(getApplication())
            }
            return
        }

        val day = plannedDay ?: return
        launchSafe {
            val result = repository.finishSession(
                sessionId = workout.sessionId,
                day = day,
                week = workout.week,
                cycle = workout.cycle
            )
            val data = repository.loadDashboard()
            val progress = repository.loadProgress()
            _uiState.update {
                it.copy(
                    saving = false,
                    workout = null,
                    week = data.week,
                    cycle = data.cycle,
                    days = data.days,
                    completedDays = data.completedDays,
                    history = data.history,
                    progress = progress,
                    message = result.message
                )
            }
            ForjaWidgetProvider.refresh(getApplication())
        }
    }

    fun openPlanEditor(dayId: Long) {
        launchSafe {
            val day = repository.planDay(dayId)
            _uiState.update { it.copy(planEditor = day) }
        }
    }

    fun closePlanEditor() {
        _uiState.update { it.copy(planEditor = null) }
    }

    fun updatePlanExercise(planExerciseId: Long, sets: Int, reps: String, restSeconds: Int) {
        val dayId = _uiState.value.planEditor?.id ?: return
        launchSafe {
            repository.updatePlanExercise(planExerciseId, sets, reps, restSeconds)
            refreshPlanEditor(dayId)
        }
    }

    fun removePlanExercise(planExerciseId: Long) {
        val dayId = _uiState.value.planEditor?.id ?: return
        launchSafe {
            repository.removePlanExercise(planExerciseId)
            refreshPlanEditor(dayId)
        }
    }

    fun movePlanExercise(planExerciseId: Long, targetIndex: Int) {
        val dayId = _uiState.value.planEditor?.id ?: return
        launchSafe {
            repository.movePlanExercise(dayId, planExerciseId, targetIndex)
            refreshPlanEditor(dayId)
        }
    }

    fun addExerciseToDay(dayId: Long, exerciseId: Long) {
        launchSafe {
            repository.addPlanExercise(dayId, exerciseId)
            refreshPlanEditor(dayId)
            _uiState.update { it.copy(message = "Exercício adicionado ao treino.") }
        }
    }

    fun replacePlanExercise(planExerciseId: Long, exerciseId: Long) {
        val dayId = _uiState.value.planEditor?.id ?: return
        launchSafe {
            repository.replacePlanExercise(planExerciseId, exerciseId)
            refreshPlanEditor(dayId)
        }
    }

    private suspend fun refreshPlanEditor(dayId: Long) {
        val editor = repository.planDay(dayId)
        val data = repository.loadDashboard()
        _uiState.update {
            it.copy(
                planEditor = editor,
                days = data.days,
                completedDays = data.completedDays,
                week = data.week,
                cycle = data.cycle
            )
        }
    }

    fun openExerciseStats(exerciseId: Long) {
        launchSafe {
            val history = repository.exerciseHistory(exerciseId)
            _uiState.update { it.copy(exerciseHistory = history, statsOpen = true) }
        }
    }

    fun closeExerciseStats() {
        _uiState.update { it.copy(statsOpen = false) }
    }

    fun openSession(sessionId: Long) {
        launchSafe {
            val detail = repository.sessionDetail(sessionId)
            _uiState.update { it.copy(sessionDetail = detail) }
        }
    }

    fun closeSession() {
        _uiState.update { it.copy(sessionDetail = null) }
    }

    fun toggleFavorite(exerciseId: Long) {
        launchSafe {
            repository.toggleFavorite(exerciseId)
            val favorites = repository.favoriteIds()
            _uiState.update { it.copy(favorites = favorites) }
        }
    }

    fun setReminders(enabled: Boolean, hour: Int, minute: Int, daysCsv: String) {
        launchSafe {
            repository.setReminders(enabled, hour, minute, daysCsv)
            val settings = repository.loadSettings()
            ReminderScheduler.apply(getApplication(), settings)
            _uiState.update { it.copy(settings = settings, message = "Lembretes atualizados.") }
        }
    }

    fun setDefaultRest(seconds: Int) {
        launchSafe {
            repository.setDefaultRest(seconds)
            val settings = repository.loadSettings()
            _uiState.update { it.copy(settings = settings) }
        }
    }

    fun saveProfile(profile: UserProfileEntity, regeneratePlan: Boolean) {
        launchSafe {
            _uiState.update { it.copy(saving = true) }
            repository.saveProfile(profile, regeneratePlan)
            val data = repository.loadDashboard()
            _uiState.update {
                it.copy(
                    saving = false,
                    profile = profile,
                    onboardingDone = true,
                    week = data.week,
                    cycle = data.cycle,
                    days = data.days,
                    completedDays = data.completedDays,
                    history = data.history,
                    message = if (regeneratePlan) {
                        "Perfil salvo. Plano atualizado com ${data.days.size} treinos."
                    } else {
                        "Perfil salvo."
                    }
                )
            }
        }
    }

    fun regeneratePlan() {
        launchSafe {
            _uiState.update { it.copy(saving = true) }
            val count = repository.regeneratePlan()
            val data = repository.loadDashboard()
            _uiState.update {
                it.copy(
                    saving = false,
                    week = data.week,
                    cycle = data.cycle,
                    days = data.days,
                    completedDays = data.completedDays,
                    history = data.history,
                    message = "Plano regenerado com $count treinos."
                )
            }
        }
    }

    fun downloadMedia() {
        MediaDownloadWorker.enqueue(getApplication())
    }

    fun cancelMediaDownload() {
        MediaDownloadWorker.cancel(getApplication())
        MediaDownloadState.set(MediaDownloadProgress(message = "Download cancelado."))
    }

    fun exportBackup(uri: Uri) {
        launchSafe {
            try {
                val count = repository.exportBackup(uri)
                _uiState.update { it.copy(message = "Backup exportado ($count séries).") }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                _uiState.update { it.copy(message = "Falha ao exportar: ${backupErrorMessage(error)}") }
            }
        }
    }

    fun importBackup(uri: Uri) {
        launchSafe {
            try {
                val count = repository.importBackup(uri)
                applyImportedBackup()
                _uiState.update { it.copy(message = "Backup importado ($count séries).") }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                _uiState.update {
                    it.copy(message = "Falha ao importar: ${backupErrorMessage(error)}")
                }
            }
        }
    }

    private suspend fun applyImportedBackup() {
        RestTimerService.dismiss(getApplication())
        stretchController.discard()
        val data = repository.loadDashboard()
        val library = repository.loadLibrary()
        val favorites = repository.favoriteIds()
        val progress = repository.loadProgress()
        val settings = repository.loadSettings()
        val profile = repository.loadProfile()
        val onboardingDone = repository.isOnboardingDone()
        val stretches = repository.loadStretches()
        val routines = repository.loadStretchRoutines()
        val stretchSessions = repository.stretchSessions()
        val streak = repository.stretchStreak()
        val cardio = repository.loadCardio()
        _uiState.update {
            it.copy(
                loading = false,
                loadError = null,
                workout = null,
                rest = RestUi(),
                planEditor = null,
                sessionDetail = null,
                stretchSession = null,
                week = data.week,
                cycle = data.cycle,
                days = data.days,
                completedDays = data.completedDays,
                history = data.history,
                library = library,
                favorites = favorites,
                progress = progress,
                settings = settings,
                profile = profile,
                onboardingDone = onboardingDone,
                stretches = stretches,
                stretchRoutines = routines,
                stretchSessions = stretchSessions,
                stretchStreak = streak,
                cardio = cardio
            )
        }
        ReminderScheduler.apply(getApplication(), settings)
        ForjaWidgetProvider.refresh(getApplication())
    }

    fun saveCloudBackup(
        endpoint: String,
        token: String,
        backupId: String,
        enabled: Boolean,
        wifiOnly: Boolean
    ) {
        val app = getApplication<Application>()
        val error = runCatching {
            CloudBackup.save(app, endpoint, token, backupId, enabled, wifiOnly)
        }.getOrElse { "Falha ao salvar a configuração: ${it.message ?: "erro inesperado"}" }
        _uiState.update {
            it.copy(
                cloudBackup = CloudBackup.load(app),
                message = error ?: "Backup na nuvem atualizado."
            )
        }
    }

    fun testCloudBackup() {
        launchSafe {
            _uiState.update {
                it.copy(cloudBackup = it.cloudBackup.copy(status = "Testando conexão…"))
            }
            val app = getApplication<Application>()
            val result = CloudBackupSync.test(app)
            CloudBackup.markStatus(app, result)
            _uiState.update { it.copy(cloudBackup = CloudBackup.load(app), message = result) }
        }
    }

    /** [force] só deve ser true depois de o usuário confirmar o aviso de conflito. */
    fun uploadCloudBackup(force: Boolean = false) {
        launchSafe {
            _uiState.update {
                it.copy(cloudBackup = it.cloudBackup.copy(status = "Enviando backup…"))
            }
            val app = getApplication<Application>()
            val result = try {
                CloudBackupSync.upload(app, force)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                Diagnostics.log(app, "cloud_backup", "falha no envio", error)
                "Falha ao enviar: ${cloudErrorMessage(error)}"
            }
            CloudBackup.markStatus(app, result)
            _uiState.update { it.copy(cloudBackup = CloudBackup.load(app), message = result) }
        }
    }

    fun downloadCloudBackup() {
        launchSafe {
            _uiState.update {
                it.copy(cloudBackup = it.cloudBackup.copy(status = "Baixando backup da nuvem…"))
            }
            val app = getApplication<Application>()
            try {
                val text = CloudBackupSync.download(app)
                val safety = withContext(Dispatchers.IO) {
                    File(app.filesDir, "backup-antes-de-restaurar.json").apply {
                        writeText(text)
                    }
                }
                val count = repository.importBackupJson(text)
                applyImportedBackup()
                CloudBackup.markSynced(
                    app,
                    CloudBackupRules.sha256(text),
                    "Restaurado da nuvem em ${CloudBackup.formatDate(System.currentTimeMillis())}."
                )
                _uiState.update {
                    it.copy(
                        cloudBackup = CloudBackup.load(app),
                        message = "Backup restaurado da nuvem ($count séries). " +
                            "Cópia de segurança: ${safety.name}"
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                Diagnostics.log(app, "cloud_backup", "falha na restauração", error)
                val message = "Falha ao restaurar: ${cloudErrorMessage(error)}"
                CloudBackup.markStatus(app, message)
                _uiState.update { it.copy(cloudBackup = CloudBackup.load(app), message = message) }
            }
        }
    }

    fun loadCloudVersions() {
        launchSafe {
            _uiState.update {
                it.copy(cloudBackup = it.cloudBackup.copy(status = "Carregando versões…"))
            }
            val app = getApplication<Application>()
            try {
                val versions = CloudBackupSync.listVersions(app)
                _uiState.update {
                    it.copy(
                        cloudBackup = it.cloudBackup.copy(
                            versions = versions,
                            status = if (versions.isEmpty()) {
                                "Nenhuma versão anterior na nuvem."
                            } else {
                                "${versions.size} versões disponíveis."
                            }
                        )
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                Diagnostics.log(app, "cloud_backup", "falha ao listar versões", error)
                val message = "Falha ao listar versões: ${cloudErrorMessage(error)}"
                CloudBackup.markStatus(app, message)
                _uiState.update {
                    it.copy(cloudBackup = CloudBackup.load(app), message = message)
                }
            }
        }
    }

    fun restoreCloudVersion(name: String) {
        launchSafe {
            _uiState.update {
                it.copy(
                    cloudBackup = it.cloudBackup.copy(status = "Baixando versão anterior…")
                )
            }
            val app = getApplication<Application>()
            try {
                val text = CloudBackupSync.restoreVersion(app, name)
                val safety = withContext(Dispatchers.IO) {
                    File(app.filesDir, "backup-antes-de-restaurar.json").apply {
                        writeText(text)
                    }
                }
                val count = repository.importBackupJson(text)
                applyImportedBackup()
                CloudBackup.markSynced(
                    app,
                    CloudBackupRules.sha256(text),
                    "Versão restaurada em ${CloudBackup.formatDate(System.currentTimeMillis())}."
                )
                _uiState.update {
                    it.copy(
                        cloudBackup = CloudBackup.load(app),
                        message = "Versão restaurada ($count séries). " +
                            "Cópia de segurança: ${safety.name}"
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                Diagnostics.log(app, "cloud_backup", "falha ao restaurar versão", error)
                val message = "Falha ao restaurar versão: ${cloudErrorMessage(error)}"
                CloudBackup.markStatus(app, message)
                _uiState.update {
                    it.copy(cloudBackup = CloudBackup.load(app), message = message)
                }
            }
        }
    }

    private fun cloudErrorMessage(error: Throwable): String = when (error) {
        is CloudBackupException -> error.message ?: "Falha na nuvem."
        is JSONException -> "A nuvem devolveu um backup inválido."
        is IOException -> "Não foi possível acessar a nuvem. Verifique a internet."
        is IllegalArgumentException -> error.message ?: "O backup da nuvem é inválido."
        else -> "Erro inesperado ao falar com a nuvem."
    }

    private fun backupErrorMessage(error: Throwable): String = when (error) {
        is IllegalArgumentException -> error.message ?: "O arquivo de backup é inválido."
        is JSONException -> "O arquivo selecionado não é um backup válido do Forja."
        is IOException -> "Não foi possível ler ou gravar o arquivo."
        is SecurityException -> "Sem permissão para acessar o arquivo selecionado."
        else -> "Erro inesperado ao processar o arquivo."
    }

    fun startStretchSession(routine: StretchRoutineEntity) = stretchController.start(routine)

    fun skipStretch() = stretchController.skip()

    fun skipStretchBreak() = stretchController.skipBreak()

    fun previousStretch() = stretchController.previous()

    fun toggleStretchPause() = stretchController.togglePause()

    fun finishStretchSession(completed: Int? = null) = stretchController.finish(completed)

    fun createCustomRoutine(title: String, stretchIds: List<Int>, holdSeconds: Int) {
        launchSafe {
            repository.saveCustomRoutine(title, stretchIds, holdSeconds)
            val routines = repository.loadStretchRoutines()
            _uiState.update {
                it.copy(stretchRoutines = routines, message = "Rotina personalizada criada.")
            }
        }
    }

    fun deleteStretchRoutine(id: String) {
        launchSafe {
            repository.deleteStretchRoutine(id)
            val routines = repository.loadStretchRoutines()
            _uiState.update { it.copy(stretchRoutines = routines) }
        }
    }

    fun exportCsv(uri: Uri) {
        launchSafe {
            try {
                val count = repository.exportCsv(uri)
                _uiState.update { it.copy(message = "CSV exportado ($count treinos).") }
            } catch (error: Throwable) {
                _uiState.update { it.copy(message = "Falha ao exportar CSV: ${error.message}") }
            }
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(message = null) }
    }

    private fun observeRestTimer() {
        launchSafe {
            RestTimerService.state.collect { timer ->
                _uiState.update {
                    it.copy(
                        rest = RestUi(
                            visible = timer.visible,
                            remainingSeconds = timer.remainingSeconds,
                            totalSeconds = timer.totalSeconds,
                            finished = timer.finished
                        )
                    )
                }
            }
        }
    }

    private fun observeMediaDownload() {
        launchSafe {
            MediaDownloadState.progress.collect { progress ->
                _uiState.update { it.copy(mediaDownload = progress) }
            }
        }
    }

    private fun updateWorkout(transform: (WorkoutUi) -> WorkoutUi) {
        _uiState.update { state ->
            val workout = state.workout ?: return@update state
            state.copy(workout = transform(workout))
        }
    }

    private fun defaultRepsFor(row: com.pessoal.forja.data.PlanExerciseRow): String {
        if (row.measureMode == "time") return "30"
        return Regex("\\d+").find(row.reps)?.value ?: "10"
    }

    private fun buildSetEntries(
        workSets: Int,
        warmupSets: Int,
        weight: String,
        workReps: String,
        measureMode: String,
        baseWeight: Double
    ): List<SetEntry> {
        val warmups = warmupSets.coerceAtLeast(0)
        val total = workSets.coerceAtLeast(0) + warmups
        return (1..total).map { number ->
            val warmup = number <= warmups
            SetEntry(
                number = number,
                weight = if (warmup) warmupWeight(baseWeight) else weight,
                reps = if (warmup) {
                    if (measureMode == "time") workReps else "12"
                } else {
                    workReps
                },
                setType = if (warmup) "aquecimento" else "normal"
            )
        }
    }

    private fun warmupWeight(baseWeight: Double): String =
        if (baseWeight > 0.0) formatWeight(baseWeight * 0.4) else ""

    private fun parseWeight(value: String): Double {
        val normalized = value.replace(",", ".").trim()
        return normalized.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    }

    private fun parseReps(value: String): Int {
        return value.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
    }

    private fun formatWeight(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", value)
        }
    }

    override fun onCleared() {
        stretchController.release()
        super.onCleared()
    }
}
