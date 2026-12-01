package com.pessoal.forja.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction

data class DaySummary(
    val id: Long,
    val dayIndex: Int,
    val letter: String,
    val title: String,
    val tip: String,
    val totalSets: Int,
    val exercises: List<PlanExerciseRow>
) {
    val exerciseCount: Int get() = exercises.size
    val estimatedMinutes: Int
        get() {
            val cardioMinutes = exercises.filter { it.isCardio }.sumOf { parseMinutes(it.reps) }
            val strengthSets = exercises.filterNot { it.isCardio }.sumOf { it.sets }
            val strengthMinutes = strengthSets * 2
            val restMinutes = exercises.sumOf { it.sets * it.restSeconds } / 60
            return (cardioMinutes + strengthMinutes + restMinutes).coerceIn(15, 150)
        }

    private fun parseMinutes(value: String): Int {
        val number = Regex("\\d+").find(value)?.value?.toIntOrNull() ?: 10
        return number.coerceIn(5, 60)
    }
}

data class DashboardData(
    val week: Int,
    val cycle: Int,
    val days: List<DaySummary>,
    val completedDays: Set<Int>,
    val history: List<WorkoutSessionEntity>
)

data class WorkoutResult(
    val message: String,
    val week: Int,
    val cycle: Int
)

data class SettingsData(
    val defaultRestSeconds: Int,
    val unit: String
)

data class ProgressData(
    val totalWorkouts: Int,
    val totalSets: Int,
    val totalVolume: Double,
    val records: List<PersonalRecordRow>,
    val volumeWeeks: List<VolumeWeekRow>
)

data class SessionDetail(
    val session: WorkoutSessionEntity,
    val sets: List<SetRecordEntity>
)

class GymRepository(context: Context) {

    private val appContext = context.applicationContext
    private val db = AppDatabase.get(appContext)
    private val exerciseDao = db.exerciseDao()
    private val favoriteDao = db.favoriteDao()
    private val planDao = db.planDao()
    private val stateDao = db.stateDao()
    private val sessionDao = db.sessionDao()
    private val profileDao = db.userProfileDao()
    private val catalog = ExerciseCatalog(appContext)
    private val backupManager = BackupManager(appContext, db)

    suspend fun loadDashboard(): DashboardData {
        catalog.ensureLoaded(exerciseDao, sessionDao)
        closeStaleSessions()

        var state = stateDao.get()
        if (state == null) {
            state = AppStateEntity()
            stateDao.upsert(state)
        }
        if (profileDao.get() == null) {
            profileDao.upsert(UserProfileEntity())
        }

        if (planDao.countDays(state.cycle) == 0) {
            generatePlan(state.cycle)
        }

        val days = planDao.getDays(state.cycle).map { day ->
            DaySummary(
                id = day.id,
                dayIndex = day.dayIndex,
                letter = day.letter,
                title = day.title,
                tip = day.tip,
                totalSets = planDao.totalSets(day.id),
                exercises = planDao.getPlanExercises(day.id)
            )
        }

        return DashboardData(
            week = state.currentWeek,
            cycle = state.cycle,
            days = days,
            completedDays = sessionDao.completedDayIndexes(state.cycle, state.currentWeek).toSet(),
            history = sessionDao.getAll()
        )
    }

    private suspend fun closeStaleSessions() {
        val now = System.currentTimeMillis()
        sessionDao.getInProgress().forEach { session ->
            val duration = if (session.startedAt > 0) {
                ((now - session.startedAt) / 1000L).toInt().coerceAtLeast(0)
            } else {
                0
            }
            sessionDao.updateSession(
                session.copy(
                    status = "partial",
                    completedAt = now,
                    durationSeconds = duration,
                    setsCompleted = sessionDao.countSets(session.id)
                )
            )
        }
    }

    suspend fun startSession(day: DaySummary, week: Int, cycle: Int): Long {
        val now = System.currentTimeMillis()
        return sessionDao.insertSession(
            WorkoutSessionEntity(
                planDayId = day.id,
                cycle = cycle,
                week = week,
                dayIndex = day.dayIndex,
                letter = day.letter,
                title = day.title,
                status = "in_progress",
                startedAt = now,
                completedAt = 0,
                durationSeconds = 0,
                setsCompleted = 0,
                setsTotal = day.totalSets
            )
        )
    }

    suspend fun saveSet(
        sessionId: Long,
        exerciseId: Long,
        exerciseName: String,
        setNumber: Int,
        weightKg: Double,
        reps: Int,
        setType: String,
        rpe: Double?,
        notes: String
    ) {
        sessionDao.deleteSet(sessionId, exerciseId, setNumber)
        sessionDao.insertSetRecords(
            listOf(
                SetRecordEntity(
                    sessionId = sessionId,
                    exerciseId = exerciseId,
                    exerciseName = exerciseName,
                    setNumber = setNumber,
                    weightKg = weightKg,
                    reps = reps,
                    rpe = rpe,
                    setType = setType,
                    notes = notes,
                    completedAt = System.currentTimeMillis()
                )
            )
        )
        updateSessionProgress(sessionId)
    }

    suspend fun removeSet(sessionId: Long, exerciseId: Long, setNumber: Int) {
        sessionDao.deleteSet(sessionId, exerciseId, setNumber)
        updateSessionProgress(sessionId)
    }

    private suspend fun updateSessionProgress(sessionId: Long) {
        val session = sessionDao.getById(sessionId) ?: return
        val count = sessionDao.countSets(sessionId)
        sessionDao.updateSession(session.copy(setsCompleted = count))
    }

    suspend fun lastSetForExercise(exerciseId: Long): SetRecordEntity? =
        sessionDao.lastSetForExercise(exerciseId)

    suspend fun exerciseHistory(exerciseId: Long): List<SetRecordEntity> =
        sessionDao.setsForExercise(exerciseId)

    suspend fun finishSession(
        sessionId: Long,
        day: DaySummary,
        week: Int,
        cycle: Int
    ): WorkoutResult {
        val session = sessionDao.getById(sessionId) ?: return WorkoutResult("Sessão não encontrada.", week, cycle)
        val now = System.currentTimeMillis()
        val setsDone = sessionDao.countSets(sessionId)
        val setsTotal = day.totalSets
        val duration = ((now - session.startedAt) / 1000L).toInt().coerceAtLeast(0)
        val threshold = (setsTotal * 0.8).toInt().coerceAtLeast(1)
        val completed = setsDone >= threshold
        val status = if (completed) "completed" else "partial"

        sessionDao.updateSession(
            session.copy(
                status = status,
                completedAt = now,
                durationSeconds = duration,
                setsCompleted = setsDone,
                setsTotal = setsTotal
            )
        )

        if (!completed) {
            val message = if (setsDone == 0) {
                "Nenhuma série concluída. Treino não contabilizado."
            } else {
                "Treino salvo como parcial: $setsDone/$setsTotal séries. Conclua 80% para contar na semana."
            }
            return WorkoutResult(message, week, cycle)
        }

        val completedDays = sessionDao.completedDayIndexes(cycle, week).toMutableSet()
        completedDays.add(day.dayIndex)
        var newWeek = week
        var newCycle = cycle
        var message = "Treino concluído! Bom descanso."

        val daysInPlan = planDao.countDays(cycle).coerceAtLeast(1)
        if (completedDays.size >= daysInPlan) {
            newWeek = week + 1
            if (newWeek > WEEKS_PER_CYCLE) {
                newWeek = 1
                newCycle = cycle + 1
                generatePlan(newCycle)
                message = "Ciclo concluído! Seu novo plano de 6 semanas foi gerado."
            } else {
                message = "Semana $week concluída! A semana $newWeek está liberada."
            }
            stateDao.upsert(
                (stateDao.get() ?: AppStateEntity()).copy(
                    currentWeek = newWeek,
                    cycle = newCycle
                )
            )
        }

        return WorkoutResult(message = message, week = newWeek, cycle = newCycle)
    }

    suspend fun cancelSession(sessionId: Long) {
        sessionDao.deleteSetsForSession(sessionId)
        sessionDao.deleteSession(sessionId)
    }

    suspend fun loadLibrary(): List<ExerciseEntity> =
        exerciseDao.getAll().sortedBy { it.name.lowercase() }

    suspend fun favoriteIds(): Set<Long> = favoriteDao.getAllIds().toSet()

    suspend fun toggleFavorite(exerciseId: Long): Boolean {
        val favorites = favoriteDao.getAllIds().toSet()
        return if (exerciseId in favorites) {
            favoriteDao.remove(exerciseId)
            false
        } else {
            favoriteDao.add(FavoriteExerciseEntity(exerciseId))
            true
        }
    }

    suspend fun loadProgress(): ProgressData = ProgressData(
        totalWorkouts = sessionDao.completedCount(),
        totalSets = sessionDao.totalSets(),
        totalVolume = sessionDao.totalVolume(),
        records = sessionDao.personalRecords(),
        volumeWeeks = sessionDao.volumeByWeek()
    )

    suspend fun loadSettings(): SettingsData {
        val state = stateDao.get() ?: AppStateEntity().also { stateDao.upsert(it) }
        return SettingsData(
            defaultRestSeconds = state.defaultRestSeconds,
            unit = state.unit
        )
    }

    suspend fun setDefaultRest(seconds: Int) {
        val state = stateDao.get() ?: AppStateEntity()
        stateDao.upsert(state.copy(defaultRestSeconds = seconds))
    }

    suspend fun sessionDetail(sessionId: Long): SessionDetail? {
        val session = sessionDao.getById(sessionId) ?: return null
        return SessionDetail(session, sessionDao.getSetsForSession(sessionId))
    }

    suspend fun exportBackup(uri: Uri): Int = backupManager.export(uri)

    suspend fun importBackup(uri: Uri): Int {
        val count = backupManager.import(uri)
        catalog.ensureLoaded(exerciseDao, sessionDao)
        return count
    }

    suspend fun loadProfile(): UserProfileEntity {
        profileDao.get()?.let { return it }
        val created = UserProfileEntity()
        profileDao.upsert(created)
        return created
    }

    suspend fun isOnboardingDone(): Boolean = stateDao.get()?.onboardingDone ?: false

    suspend fun saveProfile(profile: UserProfileEntity, regenerate: Boolean) {
        profileDao.upsert(profile)
        val state = stateDao.get() ?: AppStateEntity()
        stateDao.upsert(
            state.copy(
                onboardingDone = true,
                daysPerWeek = profile.daysPerWeek
            )
        )
        if (regenerate) {
            generatePlan(state.cycle)
        }
    }

    suspend fun regeneratePlan(): Int {
        val state = stateDao.get() ?: AppStateEntity()
        generatePlan(state.cycle)
        return planDao.countDays(state.cycle)
    }

    suspend fun planDay(dayId: Long): DaySummary? {
        val day = planDao.getDay(dayId) ?: return null
        return DaySummary(
            id = day.id,
            dayIndex = day.dayIndex,
            letter = day.letter,
            title = day.title,
            tip = day.tip,
            totalSets = planDao.totalSets(day.id),
            exercises = planDao.getPlanExercises(day.id)
        )
    }

    suspend fun updatePlanExercise(planExerciseId: Long, sets: Int, reps: String, restSeconds: Int) {
        val item = planDao.getPlanExercise(planExerciseId) ?: return
        planDao.updateExercise(
            item.copy(
                sets = sets.coerceIn(1, 12),
                reps = reps.ifBlank { item.reps },
                restSeconds = restSeconds.coerceIn(5, 600)
            )
        )
    }

    suspend fun removePlanExercise(planExerciseId: Long) {
        planDao.deleteExerciseById(planExerciseId)
    }

    suspend fun addPlanExercise(
        dayId: Long,
        exerciseId: Long,
        sets: Int = 3,
        reps: String = "10-12",
        restSeconds: Int = 60
    ) {
        val exercise = exerciseDao.getById(exerciseId) ?: return
        planDao.insertExercise(
            PlanExerciseEntity(
                planDayId = dayId,
                exerciseId = exerciseId,
                position = planDao.maxPosition(dayId) + 1,
                sets = sets.coerceIn(1, 12),
                reps = reps.ifBlank { exercise.defaultReps },
                restSeconds = restSeconds.coerceIn(5, 600)
            )
        )
    }

    suspend fun replacePlanExercise(planExerciseId: Long, exerciseId: Long) {
        val item = planDao.getPlanExercise(planExerciseId) ?: return
        val exercise = exerciseDao.getById(exerciseId) ?: return
        planDao.updateExercise(
            item.copy(
                exerciseId = exercise.id,
                reps = if (item.reps.isBlank()) exercise.defaultReps else item.reps,
                sets = item.sets.coerceAtLeast(1)
            )
        )
    }

    private suspend fun generatePlan(cycle: Int) {
        val profile = loadProfile()
        val generated = PlanGenerator.build(cycle, exerciseDao.getPlanEligible(), profile)
        val defaultRest = stateDao.get()?.defaultRestSeconds ?: 60

        db.withTransaction {
            planDao.deleteExercises(cycle)
            planDao.deleteDays(cycle)

            generated.forEach { day ->
                val dayId = planDao.insertDay(
                    PlanDayEntity(
                        cycle = cycle,
                        dayIndex = day.dayIndex,
                        letter = day.letter,
                        title = day.title,
                        tip = day.tip
                    )
                )
                planDao.insertExercises(
                    day.exercises.mapIndexed { index, pick ->
                        PlanExerciseEntity(
                            planDayId = dayId,
                            exerciseId = pick.exercise.id,
                            position = index,
                            sets = pick.sets,
                            reps = pick.reps,
                            restSeconds = if (pick.exercise.defaultRestSeconds == 60) {
                                defaultRest
                            } else {
                                pick.exercise.defaultRestSeconds
                            }
                        )
                    }
                )
            }
        }
    }

    companion object {
        const val WEEKS_PER_CYCLE = 6
    }
}
