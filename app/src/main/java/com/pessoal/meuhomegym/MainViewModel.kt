package com.pessoal.meuhomegym

import android.app.Application
import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pessoal.meuhomegym.data.DaySummary
import com.pessoal.meuhomegym.data.GymRepository
import com.pessoal.meuhomegym.data.WorkoutSessionEntity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ActiveExercise(
    val planExerciseId: Long,
    val exerciseId: Long,
    val name: String,
    val muscleGroup: String,
    val equipment: String,
    val sets: Int,
    val reps: String,
    val isCardio: Boolean,
    val completedSets: Set<Int> = emptySet()
) {
    val isComplete: Boolean get() = completedSets.size >= sets
}

data class WorkoutUi(
    val dayId: Long,
    val letter: String,
    val title: String,
    val tip: String,
    val week: Int,
    val cycle: Int,
    val startedAt: Long,
    val exercises: List<ActiveExercise>
) {
    val totalSets: Int get() = exercises.sumOf { it.sets }
    val doneSets: Int get() = exercises.sumOf { it.completedSets.size }
    val isComplete: Boolean get() = doneSets >= totalSets
}

data class RestUi(
    val visible: Boolean = false,
    val remainingSeconds: Int = 60,
    val totalSeconds: Int = 60,
    val finished: Boolean = false
)

data class AppUiState(
    val loading: Boolean = true,
    val week: Int = 1,
    val cycle: Int = 1,
    val days: List<DaySummary> = emptyList(),
    val completedDays: Set<Int> = emptySet(),
    val history: List<WorkoutSessionEntity> = emptyList(),
    val workout: WorkoutUi? = null,
    val rest: RestUi = RestUi(),
    val saving: Boolean = false,
    val message: String? = null
) {
    val nextDay: DaySummary? get() = days.firstOrNull { it.dayIndex !in completedDays }
    val completedCount: Int get() = days.count { it.dayIndex in completedDays }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = GymRepository(application.applicationContext)
    private val _uiState = MutableStateFlow(AppUiState())
    val uiState = _uiState.asStateFlow()

    private var restJob: Job? = null
    private var restTone: ToneGenerator? = null

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true) }
            val data = repository.loadDashboard()
            _uiState.update {
                it.copy(
                    loading = false,
                    week = data.week,
                    cycle = data.cycle,
                    days = data.days,
                    completedDays = data.completedDays,
                    history = data.history
                )
            }
        }
    }

    fun startWorkout() {
        val state = _uiState.value
        val day = state.nextDay ?: return

        restJob?.cancel()
        restJob = null

        val workout = WorkoutUi(
            dayId = day.id,
            letter = day.letter,
            title = day.title,
            tip = day.tip,
            week = state.week,
            cycle = state.cycle,
            startedAt = System.currentTimeMillis(),
            exercises = day.exercises.map { row ->
                ActiveExercise(
                    planExerciseId = row.planExerciseId,
                    exerciseId = row.exerciseId,
                    name = row.exerciseName,
                    muscleGroup = row.muscleGroup,
                    equipment = row.equipment,
                    sets = row.sets,
                    reps = row.reps,
                    isCardio = row.isCardio
                )
            }
        )

        _uiState.update { it.copy(workout = workout, rest = RestUi(), message = null) }
    }

    fun toggleSet(planExerciseId: Long, setNumber: Int) {
        val workout = _uiState.value.workout ?: return
        var checkedNow = false

        val exercises = workout.exercises.map { exercise ->
            if (exercise.planExerciseId != planExerciseId) {
                exercise
            } else {
                if (setNumber in exercise.completedSets) {
                    exercise.copy(completedSets = exercise.completedSets - setNumber)
                } else {
                    checkedNow = true
                    exercise.copy(completedSets = exercise.completedSets + setNumber)
                }
            }
        }

        _uiState.update { it.copy(workout = workout.copy(exercises = exercises)) }

        if (checkedNow) {
            startRest()
        }
    }

    fun skipRest() {
        restJob?.cancel()
        restJob = null
        _uiState.update { it.copy(rest = RestUi()) }
    }

    private fun startRest() {
        restJob?.cancel()
        val totalSeconds = 60

        _uiState.update {
            it.copy(
                rest = RestUi(
                    visible = true,
                    remainingSeconds = totalSeconds,
                    totalSeconds = totalSeconds,
                    finished = false
                )
            )
        }

        restJob = viewModelScope.launch {
            val endTime = SystemClock.elapsedRealtime() + totalSeconds * 1000L
            while (true) {
                val remaining = (((endTime - SystemClock.elapsedRealtime()) + 999L) / 1000L)
                    .toInt()
                    .coerceAtLeast(0)

                _uiState.update { state ->
                    if (!state.rest.visible) {
                        state
                    } else {
                        state.copy(rest = state.rest.copy(remainingSeconds = remaining))
                    }
                }

                if (remaining <= 0) break
                delay(200)
            }

            if (_uiState.value.rest.visible) {
                notifyRestFinished()
                _uiState.update {
                    it.copy(rest = it.rest.copy(remainingSeconds = 0, finished = true))
                }
            }
        }
    }

    fun cancelWorkout() {
        restJob?.cancel()
        restJob = null
        _uiState.update { it.copy(workout = null, rest = RestUi(), saving = false) }
    }

    fun finishWorkout() {
        val state = _uiState.value
        val workout = state.workout ?: return
        if (state.saving) return

        val day = state.days.firstOrNull { it.id == workout.dayId } ?: return
        restJob?.cancel()
        restJob = null
        _uiState.update { it.copy(saving = true, rest = RestUi()) }

        viewModelScope.launch {
            val completedMap = workout.exercises.associate {
                it.planExerciseId to it.completedSets
            }
            val result = repository.completeWorkout(
                day = day,
                week = workout.week,
                cycle = workout.cycle,
                startedAt = workout.startedAt,
                completedSets = completedMap
            )
            val data = repository.loadDashboard()

            _uiState.update {
                it.copy(
                    saving = false,
                    workout = null,
                    week = data.week,
                    cycle = data.cycle,
                    days = data.days,
                    completedDays = data.completedDays,
                    history = data.history,
                    message = result.message
                )
            }
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(message = null) }
    }

    private fun notifyRestFinished() {
        try {
            val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 90)
            restTone = tone
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 700)
            viewModelScope.launch {
                delay(900)
                tone.release()
                if (restTone === tone) restTone = null
            }
        } catch (_: Throwable) {
        }

        try {
            val vibrator = getApplication<Application>()
                .getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (vibrator != null && vibrator.hasVibrator()) {
                val pattern = longArrayOf(0, 220, 120, 220)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(pattern, -1)
                }
            }
        } catch (_: Throwable) {
        }
    }

    override fun onCleared() {
        restJob?.cancel()
        restTone?.release()
        super.onCleared()
    }
}
