package com.pessoal.forja.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "exercises",
    indices = [Index(value = ["slug"], unique = true)]
)
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val slug: String = "",
    val name: String,
    val muscleGroup: String,
    val bodyPart: String = "",
    val category: String = "",
    val equipment: String = "",
    val level: String = "beginner",
    val measureMode: String = "reps_weight",
    val instructions: String = "",
    val tips: String = "",
    val primaryMuscles: String = "",
    val secondaryMuscles: String = "",
    val imageUrl: String? = null,
    val videoUrl: String? = null,
    val imageFile: String? = null,
    val videoFile: String? = null,
    val localImageName: String? = null,
    val isCardio: Boolean = false,
    val isPlanEligible: Boolean = false,
    val defaultSets: Int = 3,
    val defaultReps: String = "10-12",
    val defaultRestSeconds: Int = 60,
    val similarSlugs: String = "",
    val sourceDocumentId: String? = null
)

@Entity(tableName = "plan_days")
data class PlanDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cycle: Int,
    val dayIndex: Int,
    val letter: String,
    val title: String,
    val tip: String,
    val scheduledWeekday: Int = 0,
    val isRest: Boolean = false
)

@Entity(tableName = "plan_exercises")
data class PlanExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planDayId: Long,
    val exerciseId: Long,
    val position: Int,
    val sets: Int,
    val reps: String,
    val restSeconds: Int = 60,
    val warmupSets: Int = 0
)

@Entity(tableName = "app_state")
data class AppStateEntity(
    @PrimaryKey val id: Int = 1,
    val currentWeek: Int = 1,
    val cycle: Int = 1,
    val defaultRestSeconds: Int = 60,
    val unit: String = "kg",
    val onboardingDone: Boolean = false,
    val daysPerWeek: Int = 5,
    val remindersEnabled: Boolean = false,
    val reminderHour: Int = 18,
    val reminderMinute: Int = 0,
    val reminderDaysCsv: String = "1,2,3,4,5"
)

@Entity(tableName = "workout_sessions")
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planDayId: Long = 0,
    val cycle: Int,
    val week: Int,
    val dayIndex: Int,
    val letter: String,
    val title: String,
    val status: String = "completed",
    val startedAt: Long = 0,
    val completedAt: Long,
    val durationSeconds: Int,
    val setsCompleted: Int,
    val setsTotal: Int,
    val notes: String = "",
    val perceivedEffort: Int? = null
)

@Entity(
    tableName = "set_records",
    indices = [Index("sessionId"), Index("exerciseId")]
)
data class SetRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: Long = 0,
    val exerciseName: String,
    val setNumber: Int,
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val rpe: Double? = null,
    val setType: String = "normal",
    val notes: String = "",
    val completedAt: Long = 0
)

@Entity(tableName = "favorite_exercises")
data class FavoriteExerciseEntity(
    @PrimaryKey val exerciseId: Long
)

@Entity(tableName = "user_profile")
data class UserProfileEntity(    @PrimaryKey val id: Int = 1,
    val goal: String = "hipertrofia",
    val level: String = "beginner",
    val daysPerWeek: Int = 5,
    val durationMinutes: Int = 60,
    val equipmentCsv: String = "Halteres,Banco,Esteira,Bicicleta,Corda",
    val injuriesCsv: String = "",
    val focusCsv: String = "",
    val heightCm: Int = 0,
    val weightKg: Double = 0.0,
    val unit: String = "kg"
)

data class PlanExerciseRow(
    val planExerciseId: Long,
    val exerciseId: Long,
    val exerciseName: String,
    val exerciseSlug: String,
    val muscleGroup: String,
    val equipment: String,
    val isCardio: Boolean,
    val measureMode: String,
    val position: Int,
    val sets: Int,
    val reps: String,
    val restSeconds: Int,
    val warmupSets: Int
)

data class PersonalRecordRow(
    val exerciseId: Long,
    val exerciseName: String,
    val maxWeight: Double,
    val maxReps: Int,
    val maxSetVolume: Double,
    val lastAt: Long
)

data class VolumeWeekRow(
    val cycle: Int,
    val week: Int,
    val volume: Double
)

@Entity(tableName = "stretches")
data class StretchEntity(
    @PrimaryKey val id: Int,
    val slug: String,
    val name: String,
    val nameEn: String,
    val area: String,
    val areaKey: String,
    val kind: String = "static",
    val tips: String = "",
    val modifications: String = "",
    val instructions: String = "",
    val bendId: String = "",
    val imageAsset: String? = null,
    val videoAsset: String? = null
)

@Entity(tableName = "stretch_routines")
data class StretchRoutineEntity(
    @PrimaryKey val id: String,
    val title: String,
    val titleEn: String = "",
    val description: String = "",
    val area: String,
    val areaKey: String,
    val holdSeconds: Int = 30,
    val stretchIds: String = "",
    val isCustom: Boolean = false,
    val stepsJson: String = ""
)

data class StretchStep(
    val stretch: StretchEntity,
    val seconds: Int
)

@Entity(tableName = "cardio_sessions")
data class CardioSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val activity: String,
    val performedAt: Long,
    val durationSeconds: Int,
    val distanceMeters: Int = 0,
    val inclinePercent: Double = 0.0,
    val calories: Int = 0,
    val notes: String = ""
)

@Entity(tableName = "stretch_sessions")
data class StretchSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: String,
    val title: String,
    val status: String = "completed",
    val startedAt: Long,
    val completedAt: Long = 0,
    val totalStretches: Int = 0,
    val completedStretches: Int = 0
)
