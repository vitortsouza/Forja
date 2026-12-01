package com.pessoal.meuhomegym.data

object PlanGenerator {

    data class Pick(
        val exercise: ExerciseEntity,
        val sets: Int,
        val reps: String
    )

    data class GeneratedDay(
        val dayIndex: Int,
        val letter: String,
        val title: String,
        val tip: String,
        val exercises: List<Pick>
    )

    fun build(cycle: Int, exercises: List<ExerciseEntity>): List<GeneratedDay> {
        val byGroup = exercises.sortedBy { it.id }.groupBy { it.muscleGroup }
        fun group(name: String) = byGroup[name].orEmpty()

        val shift = (cycle - 1) * 3

        fun pick(name: String, count: Int, offset: Int): List<ExerciseEntity> =
            rotate(group(name), count, shift + offset)

        fun pickFrom(list: List<ExerciseEntity>, count: Int, offset: Int): List<ExerciseEntity> =
            rotate(list, count, shift + offset)

        fun p(exercise: ExerciseEntity) = Pick(exercise, exercise.defaultSets, exercise.defaultReps)

        val cardio = group("Cardio")
        val machine = if (cycle % 2 == 0) {
            cardio.filter { it.equipment == "Bicicleta Ergométrica" }
        } else {
            cardio.filter { it.equipment == "Esteira" }
        }
        val rope = cardio.filter { it.equipment == "Corda" }

        return listOf(
            GeneratedDay(
                dayIndex = 0,
                letter = "A",
                title = "Peito e Tríceps",
                tip = "Desça o peso em 2-3 segundos e pare a série 1 repetição antes da falha.",
                exercises = (
                    pick("Peito", 4, 0) +
                        pick("Tríceps", 3, 1)
                    ).map(::p)
            ),
            GeneratedDay(
                dayIndex = 1,
                letter = "B",
                title = "Costas e Bíceps",
                tip = "Puxe com os cotovelos, não com as mãos. Segure 1 segundo na contração.",
                exercises = (
                    pick("Costas", 4, 2) +
                        pick("Bíceps", 3, 1)
                    ).map(::p)
            ),
            GeneratedDay(
                dayIndex = 2,
                letter = "C",
                title = "Pernas e Glúteos",
                tip = "Amplitude completa, joelhos alinhados. Aumente a carga só com técnica perfeita.",
                exercises = (
                    pick("Pernas", 5, 3) +
                        pickFrom(machine, 1, 0)
                    ).map(::p)
            ),
            GeneratedDay(
                dayIndex = 3,
                letter = "D",
                title = "Ombros e Braços",
                tip = "Cadência controlada e sem balançar o tronco. Descanse 60 segundos entre séries.",
                exercises = (
                    pick("Ombros", 3, 4) +
                        pick("Bíceps", 2, 5) +
                        pick("Tríceps", 2, 5)
                    ).map(::p)
            ),
            GeneratedDay(
                dayIndex = 4,
                letter = "E",
                title = "Cardio e Condicionamento",
                tip = "Mantenha o ritmo constante e hidrate-se. O objetivo é condicionamento, não velocidade.",
                exercises = (
                    pickFrom(machine, 1, 2) +
                        pickFrom(rope, 1, 3) +
                        pick("Pernas", 1, 6) +
                        pick("Peito", 1, 7) +
                        pick("Costas", 1, 8) +
                        pick("Ombros", 1, 9)
                    ).map(::p)
            )
        )
    }

    private fun rotate(list: List<ExerciseEntity>, count: Int, offset: Int): List<ExerciseEntity> {
        if (list.isEmpty()) return emptyList()
        val start = ((offset % list.size) + list.size) % list.size
        return (0 until minOf(count, list.size)).map { index ->
            list[(start + index) % list.size]
        }
    }
}
