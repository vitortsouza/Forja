package com.pessoal.meuhomegym.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val muscleGroup: String,
    val equipment: String,
    val isCardio: Boolean = false,
    val defaultSets: Int = 3,
    val defaultReps: String = "10-12"
)

@Entity(tableName = "plan_days")
data class PlanDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cycle: Int,
    val dayIndex: Int,
    val letter: String,
    val title: String,
    val tip: String
)

@Entity(tableName = "plan_exercises")
data class PlanExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planDayId: Long,
    val exerciseId: Long,
    val position: Int,
    val sets: Int,
    val reps: String
)

@Entity(tableName = "app_state")
data class AppStateEntity(
    @PrimaryKey val id: Int = 1,
    val currentWeek: Int = 1,
    val cycle: Int = 1
)

@Entity(tableName = "workout_sessions")
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cycle: Int,
    val week: Int,
    val dayIndex: Int,
    val letter: String,
    val title: String,
    val completedAt: Long,
    val durationSeconds: Int,
    val setsCompleted: Int,
    val setsTotal: Int
)

@Entity(tableName = "set_records")
data class SetRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseName: String,
    val setNumber: Int
)

data class PlanExerciseRow(
    val planExerciseId: Long,
    val exerciseId: Long,
    val exerciseName: String,
    val muscleGroup: String,
    val equipment: String,
    val isCardio: Boolean,
    val position: Int,
    val sets: Int,
    val reps: String
)
