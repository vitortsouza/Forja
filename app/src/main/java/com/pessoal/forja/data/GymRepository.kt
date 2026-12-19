package com.pessoal.forja.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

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
    val workSets: Int get() = exercises.sumOf { it.sets }
    val estimatedMinutes: Int
        get() {
            val cardioMinutes = exercises
                .filter { it.isCardio || it.muscleGroup == "Cardio" }
                .sumOf { parseMinutes(it.reps) }
            val strengthMinutes = exercises
                .filterNot { it.isCardio || it.muscleGroup == "Cardio" }
                .sumOf { (it.sets + it.warmupSets) * 40.0 / 60.0 }
            val restMinutes = exercises
                .filterNot { it.isCardio || it.muscleGroup == "Cardio" }
                .sumOf { it.sets * it.restSeconds / 60.0 }
            return (cardioMinutes + strengthMinutes + restMinutes)
                .roundToInt()
                .coerceIn(5, 240)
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
    val unit: String,
    val remindersEnabled: Boolean = false,
    val reminderHour: Int = 18,
    val reminderMinute: Int = 0,
    val reminderDaysCsv: String = "1,2,3,4,5"
)

data class ActiveWorkoutData(
    val session: WorkoutSessionEntity,
    val day: DaySummary,
    val sets: List<SetRecordEntity>
)

data class DayTimeRow(
    val day: String,
    val minutes: Int
)

data class ProgressData(
    val totalWorkouts: Int,
    val totalSets: Int,
    val totalVolume: Double,
    val records: List<PersonalRecordRow>,
    val volumeWeeks: List<VolumeWeekRow>,
    val dailyStreak: Int = 0,
    val totalMinutes: Int = 0,
    val weekMinutes: Int = 0,
    val averageWorkoutMinutes: Int = 0,
    val dayTimes: List<DayTimeRow> = emptyList()
)

data class SessionDetail(
    val session: WorkoutSessionEntity,
    val sets: List<SetRecordEntity>
)

data class DataHealth(
    val exercises: Int,
    val stretches: Int,
    val routines: Int,
    val workouts: Int,
    val stretchSessions: Int,
    val cardio: Int,
    val cycle: Int,
    val week: Int,
    val planDays: Int,
    val missingMedia: Int,
    val missingInstructions: Int,
    val lastBackup: Long,
    val diagnostics: String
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
    private val catalogSync = CatalogSync(appContext)
    private val stretchDao = db.stretchDao()
    private val cardioDao = db.cardioDao()
    private val backupManager = BackupManager(appContext, db)

    suspend fun loadDashboard(): DashboardData {
        ensureCatalogs()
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

        val days = planDao.getDays(state.cycle).map { day -> daySummary(day) }

        return DashboardData(
            week = state.currentWeek,
            cycle = state.cycle,
            days = days,
            completedDays = sessionDao.completedDayIndexes(state.cycle, state.currentWeek).toSet(),
            history = sessionDao.getAll()
        )
    }

    suspend fun ensureCatalogs() {
        catalogSync.ensure(exerciseDao, sessionDao, stretchDao)
    }

    /** Consulta leve para notificações, sem reconciliar catálogos nem gerar plano. */
    suspend fun hasPendingWorkout(): Boolean {
        val state = stateDao.get() ?: return true
        val total = planDao.countDays(state.cycle)
        if (total == 0) return true
        return sessionDao.completedDayIndexes(state.cycle, state.currentWeek).size < total
    }

    private suspend fun daySummary(day: PlanDayEntity): DaySummary = DaySummary(
        id = day.id,
        dayIndex = day.dayIndex,
        letter = day.letter,
        title = day.title,
        tip = day.tip,
        totalSets = planDao.totalSets(day.id),
        exercises = planDao.getPlanExercises(day.id)
    )

    private suspend fun closeStaleSessions() {
        val now = System.currentTimeMillis()
        sessionDao.getInProgress().forEach { session ->
            if (now - session.startedAt < 24L * 60L * 60L * 1000L) return@forEach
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

        stretchDao.getInProgressSessions().forEach { session ->
            if (now - session.startedAt < 24L * 60L * 60L * 1000L) return@forEach
            stretchDao.finishSession(
                id = session.id,
                status = "partial",
                completedAt = now,
                completedStretches = session.completedStretches
            )
        }
    }

    suspend fun activeWorkout(): ActiveWorkoutData? {
        val session = sessionDao.getInProgress().maxByOrNull { it.startedAt } ?: return null
        val sets = sessionDao.getSetsForSession(session.id)
        if (session.planDayId <= 0) {
            val summary = quickWorkoutSummary(session, sets) ?: return null
            return ActiveWorkoutData(session, summary, sets)
        }
        val day = planDao.getDay(session.planDayId) ?: return null
        return ActiveWorkoutData(session, daySummary(day), sets)
    }

    private suspend fun quickWorkoutSummary(
        session: WorkoutSessionEntity,
        sets: List<SetRecordEntity>
    ): DaySummary? {
        val groups = sets
            .filter { it.exerciseId > 0 }
            .groupBy { it.exerciseId }
        if (groups.isEmpty()) return null
        val rows = groups.entries.mapIndexed { index, (exerciseId, records) ->
            val exercise = exerciseDao.getById(exerciseId)
            val first = records.minByOrNull { it.id } ?: records.first()
            PlanExerciseRow(
                planExerciseId = -(index + 1L),
                exerciseId = exerciseId,
                exerciseName = exercise?.name ?: first.exerciseName,
                exerciseSlug = exercise?.slug.orEmpty(),
                muscleGroup = exercise?.muscleGroup.orEmpty(),
                equipment = exercise?.equipment.orEmpty(),
                isCardio = exercise?.isCardio ?: false,
                measureMode = exercise?.measureMode ?: "reps_weight",
                position = index,
                sets = records.maxOf { it.setNumber }.coerceAtLeast(1),
                reps = exercise?.defaultReps.orEmpty(),
                restSeconds = exercise?.defaultRestSeconds?.coerceIn(5, 600) ?: 60,
                warmupSets = 0
            )
        }
        return DaySummary(
            id = -1,
            dayIndex = -1,
            letter = "R",
            title = session.title.ifBlank { "Treino rápido" },
            tip = "",
            totalSets = rows.sumOf { it.sets },
            exercises = rows
        )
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

    suspend fun startQuickSession(totalSets: Int): Long {
        val now = System.currentTimeMillis()
        return sessionDao.insertSession(
            WorkoutSessionEntity(
                planDayId = 0,
                cycle = 0,
                week = 0,
                dayIndex = -1,
                letter = "R",
                title = "Treino rápido",
                status = "in_progress",
                startedAt = now,
                completedAt = 0,
                durationSeconds = 0,
                setsCompleted = 0,
                setsTotal = totalSets
            )
        )
    }

    suspend fun seedSessionSets(sessionId: Long, records: List<SetRecordEntity>) {
        if (records.isEmpty()) return
        db.withTransaction {
            sessionDao.insertSetRecords(records.map { it.copy(sessionId = sessionId) })
            val session = sessionDao.getById(sessionId) ?: return@withTransaction
            sessionDao.updateSession(
                session.copy(setsTotal = sessionDao.countAllSets(sessionId))
            )
        }
    }

    suspend fun addSetPlaceholder(
        sessionId: Long,
        exerciseId: Long,
        exerciseName: String,
        setNumber: Int,
        weightKg: Double,
        reps: Int
    ) {
        db.withTransaction {
            val existing = sessionDao.getSet(sessionId, exerciseId, setNumber)
            if (existing == null) {
                sessionDao.insertSetRecords(
                    listOf(
                        SetRecordEntity(
                            sessionId = sessionId,
                            exerciseId = exerciseId,
                            exerciseName = exerciseName,
                            setNumber = setNumber,
                            weightKg = weightKg,
                            reps = reps,
                            completedAt = 0
                        )
                    )
                )
            }
            val session = sessionDao.getById(sessionId) ?: return@withTransaction
            sessionDao.updateSession(
                session.copy(setsTotal = sessionDao.countAllSets(sessionId))
            )
        }
    }

    suspend fun finishQuickSession(sessionId: Long): WorkoutResult {
        val session = sessionDao.getById(sessionId)
            ?: return WorkoutResult("Sessão não encontrada.", 0, 0)
        val setsDone = sessionDao.countSets(sessionId)
        val setsTotal = maxOf(session.setsTotal, sessionDao.countAllSets(sessionId))
        val now = System.currentTimeMillis()
        val duration = ((now - session.startedAt) / 1000L).toInt().coerceAtLeast(0)
        val status = if (setsDone > 0) "completed" else "partial"
        sessionDao.updateSession(
            session.copy(
                status = status,
                completedAt = now,
                durationSeconds = duration,
                setsCompleted = setsDone,
                setsTotal = setsTotal
            )
        )
        val message = if (setsDone > 0) {
            "Treino rápido concluído com $setsDone séries."
        } else {
            "Nenhuma série concluída. Treino rápido descartado."
        }
        return WorkoutResult(message, 0, 0)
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
        db.withTransaction {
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
    }

    suspend fun removeSet(sessionId: Long, exerciseId: Long, setNumber: Int) {
        // Desmarcar não apaga carga/reps: o registro fica no histórico da sessão.
        sessionDao.uncompleteSet(sessionId, exerciseId, setNumber)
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
        cycle: Int,
        allowEmpty: Boolean = false
    ): WorkoutResult {
        val session = sessionDao.getById(sessionId) ?: return WorkoutResult("Sessão não encontrada.", week, cycle)
        val now = System.currentTimeMillis()
        val setsDone = sessionDao.countSets(sessionId)
        val setsTotal = maxOf(day.totalSets, session.setsTotal, setsDone)
        val duration = ((now - session.startedAt) / 1000L).toInt().coerceAtLeast(0)
        // Aquecimento aparece no histórico, mas não ajuda a fechar o treino.
        val workSetsDone = sessionDao.countWorkSets(sessionId)
        val completed = WorkoutRules.isComplete(workSetsDone, day.workSets) ||
            (allowEmpty && setsDone == 0)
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
        if (WorkoutRules.shouldAdvanceWeek(completedDays.size, daysInPlan)) {
            newWeek = week + 1
            if (newWeek > WEEKS_PER_CYCLE) {
                newWeek = 1
                newCycle = cycle + 1
                generatePlan(newCycle, preserveEdits = true)
                message = "Ciclo concluído! Novo plano gerado mantendo seus ajustes."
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

    suspend fun finishOrphanSession(
        sessionId: Long,
        week: Int,
        cycle: Int
    ): WorkoutResult {
        val session = sessionDao.getById(sessionId)
            ?: return WorkoutResult("Sessão não encontrada.", week, cycle)
        val now = System.currentTimeMillis()
        val setsDone = sessionDao.countSets(sessionId)
        sessionDao.updateSession(
            session.copy(
                status = "partial",
                completedAt = now,
                durationSeconds = ((now - session.startedAt) / 1000L).toInt().coerceAtLeast(0),
                setsCompleted = setsDone,
                setsTotal = maxOf(session.setsTotal, setsDone)
            )
        )
        return WorkoutResult(
            "O plano foi alterado. Treino salvo no histórico como parcial, sem contar para a semana.",
            week,
            cycle
        )
    }

    suspend fun restartCurrentWeek(): WorkoutResult {
        val state = stateDao.get() ?: AppStateEntity().also { stateDao.upsert(it) }
        sessionDao.markCompletedAsPartial(state.cycle, state.currentWeek)
        return WorkoutResult(
            message = "Semana reiniciada. Treinos podem ser refeitos.",
            week = state.currentWeek,
            cycle = state.cycle
        )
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

    suspend fun loadProgress(): ProgressData {
        val workouts = sessionDao.getAll().filter {
            it.status == "completed" && it.completedAt > 0
        }
        val cardio = cardioDao.getAll().filter { it.performedAt > 0 }
        val stretches = stretchDao.getSessions().filter {
            it.status == "completed" && it.completedAt > 0
        }
        val timedActivities = workouts.map { it.completedAt to it.durationSeconds } +
            cardio.map { it.performedAt to it.durationSeconds } +
            stretches.map {
                it.completedAt to ((it.completedAt - it.startedAt) / 1000L)
                    .toInt()
                    .coerceAtLeast(0)
            }
        val weekStart = DayKeys.startOfWeek()
        val dayTimes = timedActivities
            .groupBy { DayKeys.key(it.first) }
            .map { (day, activities) ->
                DayTimeRow(day = day, minutes = activities.sumOf { it.second } / 60)
            }
            .sortedByDescending { it.day }
            .take(7)
            .sortedBy { it.day }
        return ProgressData(
            totalWorkouts = sessionDao.completedCount(),
            totalSets = sessionDao.totalSets(),
            totalVolume = sessionDao.totalVolume(),
            records = sessionDao.personalRecords(),
            volumeWeeks = sessionDao.volumeByWeek(),
            dailyStreak = DayKeys.streakFrom(timedActivities.map { it.first }),
            totalMinutes = timedActivities.sumOf { it.second } / 60,
            weekMinutes = timedActivities
                .filter { it.first >= weekStart }
                .sumOf { it.second } / 60,
            averageWorkoutMinutes = if (workouts.isEmpty()) {
                0
            } else {
                workouts.sumOf { it.durationSeconds } / workouts.size / 60
            },
            dayTimes = dayTimes
        )
    }

    suspend fun loadSettings(): SettingsData {
        val state = stateDao.get() ?: AppStateEntity().also { stateDao.upsert(it) }
        return SettingsData(
            defaultRestSeconds = state.defaultRestSeconds,
            unit = state.unit,
            remindersEnabled = state.remindersEnabled,
            reminderHour = state.reminderHour,
            reminderMinute = state.reminderMinute,
            reminderDaysCsv = state.reminderDaysCsv
        )
    }

    suspend fun setDefaultRest(seconds: Int) {
        val state = stateDao.get() ?: AppStateEntity()
        stateDao.upsert(state.copy(defaultRestSeconds = seconds))
    }

    suspend fun setReminders(
        enabled: Boolean,
        hour: Int,
        minute: Int,
        daysCsv: String
    ) {
        val state = stateDao.get() ?: AppStateEntity()
        stateDao.upsert(
            state.copy(
                remindersEnabled = enabled,
                reminderHour = hour.coerceIn(0, 23),
                reminderMinute = minute.coerceIn(0, 59),
                reminderDaysCsv = daysCsv
            )
        )
    }

    suspend fun sessionDetail(sessionId: Long): SessionDetail? {
        val session = sessionDao.getById(sessionId) ?: return null
        return SessionDetail(session, sessionDao.getSetsForSession(sessionId))
    }

    suspend fun exportBackup(uri: Uri): Int = backupManager.export(uri)

    suspend fun importBackup(uri: Uri): Int {
        val count = backupManager.import(uri)
        ensureCatalogs()
        return count
    }

    suspend fun importBackupJson(text: String): Int {
        val count = backupManager.importJson(text)
        ensureCatalogs()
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
        return daySummary(day)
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

    /**
     * Move um exercício para [targetIndex] (base 0) e renumera o dia inteiro
     * dentro de uma transação, mantendo as posições contíguas.
     */
    suspend fun movePlanExercise(dayId: Long, planExerciseId: Long, targetIndex: Int) {
        val rows = planDao.getPlanExercises(dayId)
        if (rows.size < 2) return
        val from = rows.indexOfFirst { it.planExerciseId == planExerciseId }
        if (from < 0) return
        val target = targetIndex.coerceIn(0, rows.lastIndex)
        if (from == target) return
        val ordered = rows.toMutableList().apply { add(target, removeAt(from)) }
        db.withTransaction {
            ordered.forEachIndexed { index, row ->
                planDao.setPosition(row.planExerciseId, index)
            }
        }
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

    private data class PreservedPlanRow(
        val exerciseId: Long,
        val sets: Int,
        val reps: String,
        val restSeconds: Int,
        val warmupSets: Int
    )

    private suspend fun generatePlan(cycle: Int, preserveEdits: Boolean = false) {
        val profile = loadProfile()
        val preserved = if (preserveEdits) {
            planDao.getDays(cycle).associate { day ->
                day.dayIndex to planDao.getPlanExercises(day.id).map { row ->
                    PreservedPlanRow(
                        exerciseId = row.exerciseId,
                        sets = row.sets,
                        reps = row.reps,
                        restSeconds = row.restSeconds,
                        warmupSets = row.warmupSets
                    )
                }
            }
        } else {
            emptyMap()
        }
        val generated = PlanGenerator.build(cycle, exerciseDao.getAll(), profile)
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
                val saved = preserved[day.dayIndex].orEmpty()
                if (saved.isNotEmpty()) {
                    planDao.insertExercises(
                        saved.mapIndexed { index, row ->
                            PlanExerciseEntity(
                                planDayId = dayId,
                                exerciseId = row.exerciseId,
                                position = index,
                                sets = row.sets,
                                reps = row.reps,
                                restSeconds = row.restSeconds,
                                warmupSets = row.warmupSets
                            )
                        }
                    )
                } else {
                    planDao.insertExercises(
                        day.exercises.mapIndexed { index, pick ->
                            PlanExerciseEntity(
                                planDayId = dayId,
                                exerciseId = pick.exercise.id,
                                position = index,
                                sets = pick.sets,
                                reps = pick.reps,
                                restSeconds = if (pick.restSeconds == 60) {
                                    defaultRest
                                } else {
                                    pick.restSeconds
                                },
                                warmupSets = pick.warmupSets
                            )
                        }
                    )
                }
            }
        }
    }

    suspend fun dataHealth(): DataHealth {
        val exercises = exerciseDao.getAll()
        val state = stateDao.get() ?: AppStateEntity()
        val mediaDir = com.pessoal.forja.media.ExerciseMedia.mediaDir(appContext)
        val missingMedia = exercises.count { exercise ->
            val local = exercise.imageFile?.let { java.io.File(mediaDir, it) }
            val hasLocal = local != null && local.exists() && local.length() > 0
            !hasLocal && exercise.imageUrl.isNullOrBlank()
        }
        return DataHealth(
            exercises = exercises.size,
            stretches = stretchDao.getStretches().size,
            routines = stretchDao.getRoutines().size,
            workouts = sessionDao.getAll().size,
            stretchSessions = stretchDao.getSessions().size,
            cardio = cardioDao.getAll().size,
            cycle = state.cycle,
            week = state.currentWeek,
            planDays = planDao.countDays(state.cycle),
            missingMedia = missingMedia,
            missingInstructions = exercises.count { it.instructions.isBlank() },
            lastBackup = AutoBackup.lastBackup(appContext),
            diagnostics = Diagnostics.read(appContext)
        )
    }

    suspend fun loadCardio(): List<CardioSessionEntity> = cardioDao.getAll()

    suspend fun saveCardio(item: CardioSessionEntity): Long = cardioDao.insert(item)

    suspend fun deleteCardio(id: Long) = cardioDao.delete(id)

    suspend fun saveManualWorkout(title: String, completedAt: Long, durationMinutes: Int) {
        sessionDao.insertSession(
            WorkoutSessionEntity(
                planDayId = 0,
                cycle = 0,
                week = 0,
                dayIndex = -1,
                letter = "M",
                title = title.ifBlank { "Treino manual" },
                status = "completed",
                startedAt = completedAt,
                completedAt = completedAt,
                durationSeconds = (durationMinutes.coerceIn(1, 600)) * 60,
                setsCompleted = 0,
                setsTotal = 0,
                notes = "Registro manual"
            )
        )
    }

    suspend fun loadStretches(): List<StretchEntity> = stretchDao.getStretches()

    suspend fun loadStretchRoutines(): List<StretchRoutineEntity> = stretchDao.getRoutines()

    suspend fun routineSteps(routine: StretchRoutineEntity): List<StretchStep> {
        val entries = ArrayList<Pair<Int, Int>>()
        if (routine.stepsJson.isNotBlank()) {
            try {
                val array = org.json.JSONArray(routine.stepsJson)
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    val id = item.optInt("stretchId", -1)
                    if (id >= 0) {
                        entries.add(id to item.optInt("seconds", routine.holdSeconds))
                    }
                }
            } catch (_: Throwable) {
                entries.clear()
            }
        }
        if (entries.isEmpty()) {
            routine.stretchIds.split(",").forEach { raw ->
                raw.trim().toIntOrNull()?.let { entries.add(it to routine.holdSeconds) }
            }
        }
        if (entries.isEmpty()) return emptyList()
        val byId = stretchDao.getStretchesByIds(entries.map { it.first }.distinct())
            .associateBy { it.id }
        return entries.mapNotNull { (id, seconds) ->
            byId[id]?.let { StretchStep(it, seconds.coerceIn(5, 300)) }
        }
    }

    suspend fun startStretchSession(routine: StretchRoutineEntity, total: Int): Long {
        return stretchDao.insertSession(
            StretchSessionEntity(
                routineId = routine.id,
                title = routine.title,
                status = "in_progress",
                startedAt = System.currentTimeMillis(),
                totalStretches = total
            )
        )
    }

    suspend fun finishStretchSession(sessionId: Long, completed: Int, total: Int) {
        // Só é concluída quando todos os passos foram feitos; pular não conta.
        val status = if (total > 0 && completed >= total) "completed" else "partial"
        stretchDao.finishSession(
            id = sessionId,
            status = status,
            completedAt = System.currentTimeMillis(),
            completedStretches = completed.coerceAtMost(total.coerceAtLeast(0))
        )
    }

    suspend fun stretchSessions(): List<StretchSessionEntity> = stretchDao.getSessions()

    suspend fun stretchStreak(): Int = DayKeys.streakFrom(stretchDao.completedTimestamps())

    suspend fun saveCustomRoutine(title: String, stretchIds: List<Int>, holdSeconds: Int) {
        val id = "custom-${System.currentTimeMillis()}"
        stretchDao.upsertRoutine(
            StretchRoutineEntity(
                id = id,
                title = title.ifBlank { "Minha rotina" },
                description = "Rotina personalizada",
                area = "Personalizada",
                areaKey = "custom",
                holdSeconds = holdSeconds.coerceIn(5, 300),
                stretchIds = stretchIds.joinToString(","),
                isCustom = true,
                stepsJson = org.json.JSONArray().apply {
                    stretchIds.forEach { stretchId ->
                        put(
                            org.json.JSONObject()
                                .put("stretchId", stretchId)
                                .put("seconds", holdSeconds.coerceIn(5, 300))
                        )
                    }
                }.toString()
            )
        )
    }

    suspend fun deleteStretchRoutine(id: String) {
        stretchDao.deleteRoutine(id)
    }

    suspend fun exportCsv(uri: Uri): Int = withContext(Dispatchers.IO) {
        val sessions = sessionDao.getAll()
        val lines = ArrayList<String>()
        lines.add(
            "tipo;data;treino;status;exercicio;serie;carga_kg;reps;volume_kg;duracao_s;" +
                "distancia_m;inclinacao_pct;calorias"
        )
        sessions.forEach { session ->
            val sets = sessionDao.getSetsForSession(session.id)
            if (sets.isEmpty()) {
                lines.add(
                    "treino;${csvDate(session.completedAt)};${csv(session.title)};${session.status}" +
                        ";;;;;;${session.durationSeconds};;;"
                )
            } else {
                sets.forEach { set ->
                    lines.add(
                        "treino;${csvDate(set.completedAt)};${csv(session.title)};${session.status};" +
                            "${csv(set.exerciseName)};${set.setNumber};${set.weightKg};${set.reps};" +
                            "${set.weightKg * set.reps};${session.durationSeconds};;;"
                    )
                }
            }
        }
        stretchDao.getSessions().forEach { session ->
            lines.add(
                "alongamento;${csvDate(session.completedAt)};${csv(session.title)};${session.status};" +
                    ";;${session.completedStretches};;;${session.totalStretches};;;"
            )
        }
        cardioDao.getAll().forEach { item ->
            lines.add(
                "cardio;${csvDate(item.performedAt)};${csv(item.activity)};completed;;" +
                    ";;;${item.durationSeconds};${item.distanceMeters};${item.inclinePercent};${item.calories}"
            )
        }
        appContext.contentResolver.openOutputStream(uri)?.use { output ->
            output.write(lines.joinToString("\n").toByteArray(Charsets.UTF_8))
        } ?: error("Não foi possível abrir o arquivo de destino.")
        sessions.size + cardioDao.getAll().size
    }

    private fun csv(value: String): String = value.replace(";", ",").replace("\n", " ")

    private fun csvDate(timestamp: Long): String {
        if (timestamp <= 0) return ""
        return java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
            .format(java.util.Date(timestamp))
    }



    companion object {
        const val WEEKS_PER_CYCLE = 6
    }
}
