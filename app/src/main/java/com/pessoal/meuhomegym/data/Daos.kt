package com.pessoal.meuhomegym.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface ExerciseDao {
    @Query("SELECT COUNT(*) FROM exercises")
    suspend fun count(): Int

    @Insert
    suspend fun insertAll(items: List<ExerciseEntity>)

    @Query("SELECT * FROM exercises")
    suspend fun getAll(): List<ExerciseEntity>
}

@Dao
interface PlanDao {
    @Insert
    suspend fun insertDay(day: PlanDayEntity): Long

    @Insert
    suspend fun insertExercises(items: List<PlanExerciseEntity>)

    @Query("SELECT * FROM plan_days WHERE cycle = :cycle ORDER BY dayIndex ASC")
    suspend fun getDays(cycle: Int): List<PlanDayEntity>

    @Query("SELECT COUNT(*) FROM plan_days WHERE cycle = :cycle")
    suspend fun countDays(cycle: Int): Int

    @Query(
        """
        SELECT pe.id AS planExerciseId,
               e.id AS exerciseId,
               e.name AS exerciseName,
               e.muscleGroup AS muscleGroup,
               e.equipment AS equipment,
               e.isCardio AS isCardio,
               pe.position AS position,
               pe.sets AS sets,
               pe.reps AS reps
        FROM plan_exercises pe
        INNER JOIN exercises e ON e.id = pe.exerciseId
        WHERE pe.planDayId = :dayId
        ORDER BY pe.position ASC
        """
    )
    suspend fun getPlanExercises(dayId: Long): List<PlanExerciseRow>

    @Query("SELECT COALESCE(SUM(sets), 0) FROM plan_exercises WHERE planDayId = :dayId")
    suspend fun totalSets(dayId: Long): Int

    @Query("DELETE FROM plan_exercises WHERE planDayId IN (SELECT id FROM plan_days WHERE cycle = :cycle)")
    suspend fun deleteExercises(cycle: Int)

    @Query("DELETE FROM plan_days WHERE cycle = :cycle")
    suspend fun deleteDays(cycle: Int)
}

@Dao
interface AppStateDao {
    @Query("SELECT * FROM app_state WHERE id = 1")
    suspend fun get(): AppStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: AppStateEntity)
}

@Dao
interface SessionDao {
    @Insert
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    @Insert
    suspend fun insertSetRecords(records: List<SetRecordEntity>)

    @Query("SELECT * FROM workout_sessions ORDER BY completedAt DESC")
    suspend fun getAll(): List<WorkoutSessionEntity>

    @Query("SELECT DISTINCT dayIndex FROM workout_sessions WHERE cycle = :cycle AND week = :week")
    suspend fun completedDayIndexes(cycle: Int, week: Int): List<Int>
}
