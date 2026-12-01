package com.pessoal.meuhomegym.data

import android.content.Context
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
            val cardioMinutes = exercises.count { it.isCardio } * 15
            val strengthMinutes = exercises.count { !it.isCardio } * 7
            return (cardioMinutes + strengthMinutes).coerceIn(30, 70)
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

class GymRepository(context: Context) {

    private val db = AppDatabase.get(context)
    private val exerciseDao = db.exerciseDao()
    private val planDao = db.planDao()
    private val stateDao = db.stateDao()
    private val sessionDao = db.sessionDao()

    suspend fun loadDashboard(): DashboardData {
        if (exerciseDao.count() == 0) {
            exerciseDao.insertAll(SeedData.exercises())
        }

        var state = stateDao.get()
        if (state == null) {
            state = AppStateEntity()
            stateDao.upsert(state)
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

    suspend fun completeWorkout(
        day: DaySummary,
        week: Int,
        cycle: Int,
        startedAt: Long,
        completedSets: Map<Long, Set<Int>>
    ): WorkoutResult {
        val now = System.currentTimeMillis()
        val durationSeconds = ((now - startedAt) / 1000L).toInt().coerceAtLeast(0)
        val setsTotal = day.exercises.sumOf { it.sets }
        val setsDone = day.exercises.sumOf { row ->
            completedSets[row.planExerciseId]?.size ?: 0
        }

        val sessionId = sessionDao.insertSession(
            WorkoutSessionEntity(
                cycle = cycle,
                week = week,
                dayIndex = day.dayIndex,
                letter = day.letter,
                title = day.title,
                completedAt = now,
                durationSeconds = durationSeconds,
                setsCompleted = setsDone,
                setsTotal = setsTotal
            )
        )

        val records = mutableListOf<SetRecordEntity>()
        day.exercises.forEach { row ->
            completedSets[row.planExerciseId]?.forEach { setNumber ->
                records.add(
                    SetRecordEntity(
                        sessionId = sessionId,
                        exerciseName = row.exerciseName,
                        setNumber = setNumber
                    )
                )
            }
        }
        if (records.isNotEmpty()) {
            sessionDao.insertSetRecords(records)
        }

        val completedDays = sessionDao.completedDayIndexes(cycle, week).toMutableSet()
        completedDays.add(day.dayIndex)

        var newWeek = week
        var newCycle = cycle
        var message = "Treino concluído! Bom descanso."

        if (completedDays.size >= DAYS_PER_WEEK) {
            newWeek = week + 1
            if (newWeek > WEEKS_PER_CYCLE) {
                newWeek = 1
                newCycle = cycle + 1
                generatePlan(newCycle)
                message = "Ciclo concluído! Seu novo plano de 6 semanas foi gerado."
            } else {
                message = "Semana $week concluída! A semana $newWeek está liberada."
            }
            stateDao.upsert(AppStateEntity(currentWeek = newWeek, cycle = newCycle))
        }

        return WorkoutResult(message = message, week = newWeek, cycle = newCycle)
    }

    private suspend fun generatePlan(cycle: Int) {
        val generated = PlanGenerator.build(cycle, exerciseDao.getAll())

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
                            reps = pick.reps
                        )
                    }
                )
            }
        }
    }

    companion object {
        const val DAYS_PER_WEEK = 5
        const val WEEKS_PER_CYCLE = 6
    }
}
