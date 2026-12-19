package com.pessoal.forja.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface ExerciseDao {
    @Query("SELECT COUNT(*) FROM exercises")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<ExerciseEntity>)

    @Update
    suspend fun updateAll(items: List<ExerciseEntity>)

    @Query("SELECT * FROM exercises")
    suspend fun getAll(): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE isPlanEligible = 1")
    suspend fun getPlanEligible(): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ExerciseEntity?

    @Query("SELECT * FROM exercises WHERE slug = :slug LIMIT 1")
    suspend fun findBySlug(slug: String): ExerciseEntity?

    @Query("SELECT * FROM exercises WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): ExerciseEntity?

    @Query("DELETE FROM exercises")
    suspend fun deleteAll()
}

@Dao
interface FavoriteDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun add(item: FavoriteExerciseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addAll(items: List<FavoriteExerciseEntity>)

    @Query("DELETE FROM favorite_exercises WHERE exerciseId = :exerciseId")
    suspend fun remove(exerciseId: Long)

    @Query("SELECT exerciseId FROM favorite_exercises")
    suspend fun getAllIds(): List<Long>

    @Query("DELETE FROM favorite_exercises")
    suspend fun deleteAll()
}

@Dao
interface PlanDao {
    @Insert
    suspend fun insertDay(day: PlanDayEntity): Long

    @Insert
    suspend fun insertExercises(items: List<PlanExerciseEntity>)

    @Query("SELECT * FROM plan_days WHERE cycle = :cycle ORDER BY dayIndex ASC")
    suspend fun getDays(cycle: Int): List<PlanDayEntity>

    @Query("SELECT * FROM plan_days WHERE id = :id LIMIT 1")
    suspend fun getDay(id: Long): PlanDayEntity?

    @Query("SELECT * FROM plan_exercises WHERE id = :id LIMIT 1")
    suspend fun getPlanExercise(id: Long): PlanExerciseEntity?

    @Insert
    suspend fun insertExercise(item: PlanExerciseEntity): Long

    @Update
    suspend fun updateExercise(item: PlanExerciseEntity)

    @Query("DELETE FROM plan_exercises WHERE id = :id")
    suspend fun deleteExerciseById(id: Long)

    @Query("SELECT COALESCE(MAX(position), -1) FROM plan_exercises WHERE planDayId = :dayId")
    suspend fun maxPosition(dayId: Long): Int

    @Query("UPDATE plan_exercises SET position = :position WHERE id = :id")
    suspend fun setPosition(id: Long, position: Int)

    @Query("SELECT * FROM plan_days ORDER BY cycle, dayIndex")
    suspend fun getAllDays(): List<PlanDayEntity>

    @Query("SELECT * FROM plan_exercises")
    suspend fun getAllPlanExercises(): List<PlanExerciseEntity>

    @Query("SELECT COUNT(*) FROM plan_days WHERE cycle = :cycle")
    suspend fun countDays(cycle: Int): Int

    @Query(
        """
        SELECT pe.id AS planExerciseId,
               e.id AS exerciseId,
               e.name AS exerciseName,
               e.slug AS exerciseSlug,
               e.muscleGroup AS muscleGroup,
               e.equipment AS equipment,
               e.isCardio AS isCardio,
               e.measureMode AS measureMode,
               pe.position AS position,
               pe.sets AS sets,
               pe.reps AS reps,
               pe.restSeconds AS restSeconds,
               pe.warmupSets AS warmupSets
        FROM plan_exercises pe
        INNER JOIN exercises e ON e.id = pe.exerciseId
        WHERE pe.planDayId = :dayId
        ORDER BY pe.position ASC
        """
    )
    suspend fun getPlanExercises(dayId: Long): List<PlanExerciseRow>

    @Query("SELECT COALESCE(SUM(sets + warmupSets), 0) FROM plan_exercises WHERE planDayId = :dayId")
    suspend fun totalSets(dayId: Long): Int

    @Query("DELETE FROM plan_exercises WHERE planDayId IN (SELECT id FROM plan_days WHERE cycle = :cycle)")
    suspend fun deleteExercises(cycle: Int)

    @Query("DELETE FROM plan_days WHERE cycle = :cycle")
    suspend fun deleteDays(cycle: Int)

    @Query("DELETE FROM plan_exercises")
    suspend fun deleteAllExercises()

    @Query("DELETE FROM plan_days")
    suspend fun deleteAllDays()
}

@Dao
interface AppStateDao {
    @Query("SELECT * FROM app_state WHERE id = 1")
    suspend fun get(): AppStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: AppStateEntity)

    @Query("DELETE FROM app_state")
    suspend fun deleteAll()
}

@Dao
interface SessionDao {
    @Insert
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    @Update
    suspend fun updateSession(session: WorkoutSessionEntity)

    @Query("SELECT * FROM workout_sessions ORDER BY completedAt DESC")
    suspend fun getAll(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM workout_sessions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): WorkoutSessionEntity?

    @Query("DELETE FROM workout_sessions WHERE id = :id")
    suspend fun deleteSession(id: Long)

    @Query(
        """
        SELECT DISTINCT ws.dayIndex
        FROM workout_sessions ws
        INNER JOIN plan_days pd ON pd.id = ws.planDayId
        WHERE ws.cycle = :cycle AND ws.week = :week AND ws.status = 'completed'
        """
    )
    suspend fun completedDayIndexes(cycle: Int, week: Int): List<Int>

    @Query("UPDATE workout_sessions SET status = 'partial' WHERE cycle = :cycle AND week = :week AND status = 'completed'")
    suspend fun markCompletedAsPartial(cycle: Int, week: Int): Int

    @Query("SELECT * FROM workout_sessions WHERE status = 'in_progress'")
    suspend fun getInProgress(): List<WorkoutSessionEntity>

    @Query("SELECT COUNT(*) FROM workout_sessions WHERE status = 'completed'")
    suspend fun completedCount(): Int

    @Insert
    suspend fun insertSetRecords(records: List<SetRecordEntity>)

    @Query("SELECT * FROM set_records WHERE sessionId = :sessionId ORDER BY exerciseName, setNumber")
    suspend fun getSetsForSession(sessionId: Long): List<SetRecordEntity>

    @Query("DELETE FROM set_records WHERE sessionId = :sessionId")
    suspend fun deleteSetsForSession(sessionId: Long)

    @Query("DELETE FROM set_records WHERE sessionId = :sessionId AND exerciseId = :exerciseId AND setNumber = :setNumber")
    suspend fun deleteSet(sessionId: Long, exerciseId: Long, setNumber: Int)

    @Query(
        "UPDATE set_records SET completedAt = 0 " +
            "WHERE sessionId = :sessionId AND exerciseId = :exerciseId AND setNumber = :setNumber"
    )
    suspend fun uncompleteSet(sessionId: Long, exerciseId: Long, setNumber: Int)

    @Query("SELECT * FROM set_records WHERE sessionId = :sessionId AND exerciseId = :exerciseId AND setNumber = :setNumber LIMIT 1")
    suspend fun getSet(sessionId: Long, exerciseId: Long, setNumber: Int): SetRecordEntity?

    @Query("SELECT * FROM set_records WHERE exerciseId = :exerciseId AND completedAt > 0 AND setType != 'aquecimento' ORDER BY completedAt ASC")
    suspend fun setsForExercise(exerciseId: Long): List<SetRecordEntity>

    @Query("SELECT * FROM set_records WHERE exerciseId = :exerciseId AND completedAt > 0 AND setType != 'aquecimento' ORDER BY completedAt DESC LIMIT 1")
    suspend fun lastSetForExercise(exerciseId: Long): SetRecordEntity?

    @Query("SELECT COUNT(*) FROM set_records WHERE sessionId = :sessionId AND completedAt > 0")
    suspend fun countSets(sessionId: Long): Int

    @Query(
        "SELECT COUNT(*) FROM set_records " +
            "WHERE sessionId = :sessionId AND completedAt > 0 AND setType != 'aquecimento'"
    )
    suspend fun countWorkSets(sessionId: Long): Int

    @Query("SELECT COUNT(*) FROM set_records WHERE sessionId = :sessionId")
    suspend fun countAllSets(sessionId: Long): Int

    @Query("SELECT COALESCE(SUM(weightKg * reps), 0.0) FROM set_records WHERE completedAt > 0 AND setType != 'aquecimento'")
    suspend fun totalVolume(): Double

    @Query("SELECT COUNT(*) FROM set_records WHERE completedAt > 0")
    suspend fun totalSets(): Int

    @Query(
        """
        SELECT exerciseId,
               exerciseName,
               MAX(weightKg) AS maxWeight,
               MAX(reps) AS maxReps,
               MAX(weightKg * reps) AS maxSetVolume,
               MAX(completedAt) AS lastAt
        FROM set_records
        WHERE completedAt > 0 AND setType != 'aquecimento'
        GROUP BY exerciseId, exerciseName
        ORDER BY maxWeight DESC, maxSetVolume DESC
        """
    )
    suspend fun personalRecords(): List<PersonalRecordRow>

    @Query(
        """
        SELECT w.cycle AS cycle,
               w.week AS week,
               SUM(s.weightKg * s.reps) AS volume
        FROM set_records s
        INNER JOIN workout_sessions w ON w.id = s.sessionId
        WHERE s.completedAt > 0 AND w.status = 'completed' AND s.setType != 'aquecimento'
        GROUP BY w.cycle, w.week
        ORDER BY w.cycle, w.week
        """
    )
    suspend fun volumeByWeek(): List<VolumeWeekRow>

    @Query(
        """
        UPDATE set_records
        SET exerciseId = (
            SELECT id FROM exercises
            WHERE exercises.name = set_records.exerciseName
            LIMIT 1
        )
        WHERE exerciseId = 0
          AND EXISTS (
            SELECT 1 FROM exercises
            WHERE exercises.name = set_records.exerciseName
          )
        """
    )
    suspend fun backfillExerciseIds()

    @Query("DELETE FROM set_records")
    suspend fun deleteAllSets()

    @Query("DELETE FROM workout_sessions")
    suspend fun deleteAllSessions()
}

@Dao
interface StretchDao {
    @Query("SELECT COUNT(*) FROM stretches")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStretches(items: List<StretchEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutines(items: List<StretchRoutineEntity>)

    @Query("DELETE FROM stretches WHERE id NOT IN (:ids)")
    suspend fun deleteStretchesNotIn(ids: List<Int>)

    @Query("DELETE FROM stretch_routines WHERE isCustom = 0 AND id NOT IN (:ids)")
    suspend fun deleteBuiltInRoutinesNotIn(ids: List<String>)

    @Query("SELECT * FROM stretches ORDER BY name")
    suspend fun getStretches(): List<StretchEntity>

    @Query("SELECT * FROM stretches WHERE id IN (:ids)")
    suspend fun getStretchesByIds(ids: List<Int>): List<StretchEntity>

    @Query("SELECT * FROM stretch_routines ORDER BY isCustom DESC, title")
    suspend fun getRoutines(): List<StretchRoutineEntity>

    @Query("SELECT * FROM stretch_routines WHERE id = :id LIMIT 1")
    suspend fun getRoutine(id: String): StretchRoutineEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoutine(routine: StretchRoutineEntity)

    @Query("DELETE FROM stretch_routines WHERE id = :id")
    suspend fun deleteRoutine(id: String)

    @Insert
    suspend fun insertSession(session: StretchSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(items: List<StretchSessionEntity>)

    @Query("SELECT * FROM stretch_sessions WHERE status = 'in_progress'")
    suspend fun getInProgressSessions(): List<StretchSessionEntity>

    @Query("DELETE FROM stretch_sessions")
    suspend fun deleteAllSessions()

    @Query("DELETE FROM stretch_routines WHERE isCustom = 1")
    suspend fun deleteCustomRoutines()

    @Query("UPDATE stretch_sessions SET status = :status, completedAt = :completedAt, completedStretches = :completedStretches WHERE id = :id")
    suspend fun finishSession(id: Long, status: String, completedAt: Long, completedStretches: Int)

    @Query("SELECT * FROM stretch_sessions ORDER BY completedAt DESC")
    suspend fun getSessions(): List<StretchSessionEntity>

    @Query("SELECT DISTINCT completedAt FROM stretch_sessions WHERE status = 'completed' AND completedAt > 0")
    suspend fun completedTimestamps(): List<Long>
}

@Dao
interface CardioDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: CardioSessionEntity): Long

    @Update
    suspend fun update(item: CardioSessionEntity)

    @Query("DELETE FROM cardio_sessions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM cardio_sessions ORDER BY performedAt DESC")
    suspend fun getAll(): List<CardioSessionEntity>

    @Query("DELETE FROM cardio_sessions")
    suspend fun deleteAll()
}

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun get(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: UserProfileEntity)

    @Query("DELETE FROM user_profile")
    suspend fun deleteAll()
}
