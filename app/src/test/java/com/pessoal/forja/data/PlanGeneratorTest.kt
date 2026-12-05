package com.pessoal.forja.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanGeneratorTest {

    @Test
    fun generatesRequestedNumberOfDays() {
        for (days in 3..6) {
            val plan = PlanGenerator.build(
                cycle = 1,
                exercises = fixture(),
                profile = profile(days = days)
            )
            assertEquals(days, plan.size)
            assertTrue(plan.all { it.exercises.isNotEmpty() })
        }
    }

    @Test
    fun removedEquipmentNeverComesBackThroughFallback() {
        val plan = PlanGenerator.build(
            cycle = 1,
            exercises = fixture(),
            profile = profile(equipment = "Halteres,Peso corporal")
        )
        val picked = plan.flatMap { it.exercises }.map { it.exercise }
        assertTrue(picked.isNotEmpty())
        assertTrue(
            picked.all {
                it.equipment == "Halteres" ||
                    it.equipment == "Peso corporal" ||
                    it.equipment == "Nenhum"
            }
        )
        assertFalse(picked.any { it.equipment.contains("Máquina") })
        assertFalse(picked.any { it.equipment.contains("Barra") })
        assertFalse(picked.any { it.equipment.contains("Banco") })
    }

    @Test
    fun emptyEquipmentSelectionUsesBodyweightOnly() {
        val plan = PlanGenerator.build(
            cycle = 1,
            exercises = fixture(),
            profile = profile(equipment = "")
        )
        val picked = plan.flatMap { it.exercises }.map { it.exercise }
        assertTrue(picked.isNotEmpty())
        assertTrue(
            picked.all {
                it.equipment == "Peso corporal" || it.equipment == "Nenhum"
            }
        )
    }

    @Test
    fun legacyBikeLabelStillSelectsBikeExercises() {
        val plan = PlanGenerator.build(
            cycle = 2,
            exercises = fixture(),
            profile = profile(equipment = "Bicicleta Ergométrica")
        )
        val picked = plan.flatMap { it.exercises }.map { it.exercise }
        assertTrue(picked.any { it.equipment == "Bicicleta Ergométrica" })
    }

    @Test
    fun goalChangesSetsAndReps() {
        val strength = PlanGenerator.build(
            cycle = 1,
            exercises = fixture(),
            profile = profile(goal = "forca")
        ).flatMap { it.exercises }
        assertTrue(strength.any { it.sets >= 4 })
        assertTrue(strength.all { it.reps == "4-6" })

        val weightLoss = PlanGenerator.build(
            cycle = 1,
            exercises = fixture(),
            profile = profile(goal = "emagrecimento")
        ).flatMap { it.exercises }
        assertTrue(weightLoss.all { it.reps == "12-15" })
    }

    @Test
    fun warmupOnlyOnFirstExerciseOfEachDay() {
        val plan = PlanGenerator.build(
            cycle = 1,
            exercises = fixture(),
            profile = profile(days = 4)
        )
        plan.forEach { day ->
            assertEquals(1, day.exercises.first().warmupSets)
            assertTrue(day.exercises.drop(1).all { it.warmupSets == 0 })
        }
    }

    @Test
    fun cycleRotationChangesSelectedExercises() {
        val first = PlanGenerator.build(1, fixture(), profile(days = 5))
            .flatMap { it.exercises }.map { it.exercise.id }
        val second = PlanGenerator.build(2, fixture(), profile(days = 5))
            .flatMap { it.exercises }.map { it.exercise.id }
        assertNotEquals(first, second)
    }

    @Test
    fun everyGoalProducesNonEmptyDaysForAllFrequencies() {
        for (goal in listOf("hipertrofia", "forca", "emagrecimento", "saude")) {
            for (days in 3..6) {
                val plan = PlanGenerator.build(
                    cycle = 1,
                    exercises = fixture(),
                    profile = profile(days = days, goal = goal)
                )
                assertEquals(days, plan.size)
                assertTrue(plan.all { it.exercises.isNotEmpty() })
                assertTrue(plan.all { it.exercises.first().warmupSets == 1 })
            }
        }
    }

    @Test
    fun durationChangesPlanVolumeAndStaysNearTarget() {
        val short = PlanGenerator.build(
            cycle = 1,
            exercises = fixture(),
            profile = profile(duration = 30)
        )
        val long = PlanGenerator.build(
            cycle = 1,
            exercises = fixture(),
            profile = profile(duration = 90)
        )
        assertTrue(short.all { it.exercises.isNotEmpty() })
        assertTrue(long.all { it.exercises.isNotEmpty() })
        assertTrue(short.all { PlanGenerator.estimateMinutes(it.exercises) <= 31 })
        assertTrue(long.all { PlanGenerator.estimateMinutes(it.exercises) <= 91 })
        val shortSets = short.sumOf { day -> day.exercises.sumOf { it.sets + it.warmupSets } }
        val longSets = long.sumOf { day -> day.exercises.sumOf { it.sets + it.warmupSets } }
        assertTrue(shortSets < longSets)
    }

    @Test
    fun injuriesRemoveHighRiskMovementsWhenAlternativesExist() {
        val exercises = fixture() + listOf(
            ExerciseEntity(
                id = 900,
                name = "Agachamento Búlgaro",
                muscleGroup = "Pernas",
                equipment = "Halteres",
                defaultSets = 3
            ),
            ExerciseEntity(
                id = 901,
                name = "Levantamento Terra Romeno",
                muscleGroup = "Pernas",
                equipment = "Halteres",
                defaultSets = 3
            ),
            ExerciseEntity(
                id = 902,
                name = "Desenvolvimento Militar",
                muscleGroup = "Ombros",
                equipment = "Halteres",
                defaultSets = 3
            ),
            ExerciseEntity(
                id = 903,
                name = "Agachamento com Halteres",
                muscleGroup = "Pernas",
                equipment = "Halteres",
                defaultSets = 3
            ),
            ExerciseEntity(
                id = 904,
                name = "Hip Thrust",
                muscleGroup = "Glúteos",
                equipment = "Halteres",
                defaultSets = 3
            )
        )
        val plan = PlanGenerator.build(
            cycle = 1,
            exercises = exercises,
            profile = profile(days = 4, injuries = "Joelho,Lombar,Ombro")
        )
        val names = plan.flatMap { it.exercises }.map { it.exercise.name }
        assertFalse(names.contains("Agachamento Búlgaro"))
        assertFalse(names.contains("Levantamento Terra Romeno"))
        assertFalse(names.contains("Desenvolvimento Militar"))
        assertTrue(plan.all { it.exercises.isNotEmpty() })
    }

    private fun profile(
        days: Int = 5,
        equipment: String = "Halteres,Banco,Barra,Máquinas,Esteira,Bicicleta,Corda,Peso corporal",
        goal: String = "hipertrofia",
        duration: Int = 60,
        injuries: String = ""
    ) = UserProfileEntity(
        goal = goal,
        daysPerWeek = days,
        durationMinutes = duration,
        equipmentCsv = equipment,
        injuriesCsv = injuries
    )

    private fun fixture(): List<ExerciseEntity> {
        var id = 1L
        fun add(
            name: String,
            group: String,
            equipment: String
        ) = ExerciseEntity(
            id = id++,
            name = name,
            muscleGroup = group,
            equipment = equipment,
            defaultSets = 3,
            defaultReps = "10-12"
        )

        val exercises = mutableListOf<ExerciseEntity>()
        listOf("Peito", "Tríceps", "Costas", "Bíceps", "Pernas", "Ombros", "Abdômen")
            .forEach { group ->
                exercises += add("$group halteres 1", group, "Halteres")
                exercises += add("$group halteres 2", group, "Halteres")
                exercises += add("$group banco", group, "Halteres + Banco")
                exercises += add("$group máquina", group, "Máquina de Supino")
                exercises += add("$group barra", group, "Barra olímpica")
                exercises += add("$group corpo", group, "Peso corporal")
                exercises += add("$group livre", group, "Nenhum")
            }
        exercises += add("Esteira leve", "Cardio", "Esteira")
        exercises += add("Esteira forte", "Cardio", "Esteira")
        exercises += add("Bicicleta leve", "Cardio", "Bicicleta Ergométrica")
        exercises += add("Bicicleta forte", "Cardio", "Bicicleta Ergométrica")
        exercises += add("Corda leve", "Cardio", "Corda")
        exercises += add("Corda forte", "Cardio", "Corda")
        return exercises
    }
}
