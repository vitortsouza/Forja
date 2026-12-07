package com.pessoal.forja

import com.pessoal.forja.data.CardioSessionEntity
import com.pessoal.forja.data.CloudBackupUi
import com.pessoal.forja.data.DataHealth
import com.pessoal.forja.data.DaySummary
import com.pessoal.forja.data.ExerciseEntity
import com.pessoal.forja.data.ProgressData
import com.pessoal.forja.data.SessionDetail
import com.pessoal.forja.data.SetRecordEntity
import com.pessoal.forja.data.SettingsData
import com.pessoal.forja.data.StretchEntity
import com.pessoal.forja.data.StretchRoutineEntity
import com.pessoal.forja.data.StretchSessionEntity
import com.pessoal.forja.data.UserProfileEntity
import com.pessoal.forja.data.WorkoutSessionEntity
import com.pessoal.forja.media.MediaDownloadProgress

data class SetEntry(
    val number: Int,
    val weight: String = "",
    val reps: String = "",
    val completed: Boolean = false,
    val setType: String = "normal",
    val rpe: String = "",
    val notes: String = ""
)

data class ActiveExercise(
    val planExerciseId: Long,
    val exerciseId: Long,
    val name: String,
    val muscleGroup: String,
    val equipment: String,
    val sets: Int,
    val reps: String,
    val isCardio: Boolean,
    val measureMode: String,
    val restSeconds: Int,
    val setsData: List<SetEntry> = emptyList(),
    val progression: String? = null
) {
    val isComplete: Boolean get() = setsData.isNotEmpty() && setsData.all { it.completed }
    val completedSets: Set<Int> get() = setsData.filter { it.completed }.map { it.number }.toSet()
}

data class WorkoutUi(
    val sessionId: Long,
    val dayId: Long,
    val letter: String,
    val title: String,
    val tip: String,
    val week: Int,
    val cycle: Int,
    val startedAt: Long,
    val exercises: List<ActiveExercise>,
    val closesCycle: Boolean = false
) {
    val totalSets: Int get() = exercises.sumOf { it.setsData.size }
    val doneSets: Int get() = exercises.sumOf { it.setsData.count { set -> set.completed } }
    val isComplete: Boolean get() = totalSets > 0 && doneSets >= totalSets
}

data class RestUi(
    val visible: Boolean = false,
    val remainingSeconds: Int = 60,
    val totalSeconds: Int = 60,
    val finished: Boolean = false
)

data class StretchSessionUi(
    val sessionId: Long,
    val routineTitle: String,
    val stretches: List<StretchEntity>,
    val holdSeconds: Int,
    val durations: List<Int> = emptyList(),
    val index: Int = 0,
    val remainingSeconds: Int = 30,
    val running: Boolean = true,
    val completedCount: Int = 0,
    val startedAt: Long = System.currentTimeMillis(),
    val onBreak: Boolean = false,
    val breakTotal: Int = 5,
    val breakRemaining: Int = 0,
    val endsAtElapsed: Long = 0L,
    val breakEndsAtElapsed: Long = 0L
) {
    val current: StretchEntity? get() = stretches.getOrNull(index)
    val currentSeconds: Int get() = durations.getOrElse(index) { holdSeconds }
    val isLast: Boolean get() = index >= stretches.lastIndex
}

data class SessionSummaryUi(
    val title: String,
    val kind: String,
    val durationSeconds: Int,
    val setsDone: Int,
    val setsTotal: Int,
    val volumeKg: Double,
    val exercises: Int
)

data class AppUiState(
    val loading: Boolean = true,
    val loadError: String? = null,
    val week: Int = 1,
    val cycle: Int = 1,
    val days: List<DaySummary> = emptyList(),
    val completedDays: Set<Int> = emptySet(),
    val history: List<WorkoutSessionEntity> = emptyList(),
    val workout: WorkoutUi? = null,
    val rest: RestUi = RestUi(),
    val saving: Boolean = false,
    val message: String? = null,
    val library: List<ExerciseEntity> = emptyList(),
    val favorites: Set<Long> = emptySet(),
    val progress: ProgressData = ProgressData(0, 0, 0.0, emptyList(), emptyList()),
    val settings: SettingsData = SettingsData(60, "kg"),
    val sessionDetail: SessionDetail? = null,
    val mediaDownload: MediaDownloadProgress = MediaDownloadProgress(),
    val profile: UserProfileEntity = UserProfileEntity(),
    val onboardingDone: Boolean = true,
    val planEditor: DaySummary? = null,
    val exerciseHistory: List<SetRecordEntity> = emptyList(),
    val statsOpen: Boolean = false,
    val stretches: List<StretchEntity> = emptyList(),
    val stretchRoutines: List<StretchRoutineEntity> = emptyList(),
    val stretchSessions: List<StretchSessionEntity> = emptyList(),
    val stretchStreak: Int = 0,
    val stretchSession: StretchSessionUi? = null,
    val cardio: List<CardioSessionEntity> = emptyList(),
    val dataHealth: DataHealth? = null,
    val cloudBackup: CloudBackupUi = CloudBackupUi(),
    val autoFinishWorkout: Boolean = true,
    val summary: SessionSummaryUi? = null
) {
    val nextDay: DaySummary? get() = days.firstOrNull { it.dayIndex !in completedDays }
    val completedCount: Int get() = days.count { it.dayIndex in completedDays }
}
