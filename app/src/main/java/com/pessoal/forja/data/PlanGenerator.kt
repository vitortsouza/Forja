package com.pessoal.forja.data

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

    fun build(
        cycle: Int,
        exercises: List<ExerciseEntity>,
        profile: UserProfileEntity = UserProfileEntity()
    ): List<GeneratedDay> {
        val allowed = exercises.filter { matchesEquipment(it, profile.equipmentCsv) }
        val source = allowed.ifEmpty { exercises }
        val byGroup = source.sortedBy { it.id }.groupBy { it.muscleGroup }
        val fallbackByGroup = exercises.sortedBy { it.id }.groupBy { it.muscleGroup }
        fun group(name: String): List<ExerciseEntity> {
            val filtered = byGroup[name].orEmpty().filter { matchesLevel(it, profile.level) }
            if (filtered.isNotEmpty()) return filtered
            val relaxed = byGroup[name].orEmpty()
            if (relaxed.isNotEmpty()) return relaxed
            return fallbackByGroup[name].orEmpty()
        }

        val shift = (cycle - 1) * 3

        fun pick(name: String, count: Int, offset: Int): List<ExerciseEntity> =
            rotate(group(name), count, shift + offset)

        fun pickFrom(list: List<ExerciseEntity>, count: Int, offset: Int): List<ExerciseEntity> =
            rotate(list, count, shift + offset)

        fun p(exercise: ExerciseEntity): Pick {
            val sets = when (profile.goal) {
                "forca" -> maxOf(exercise.defaultSets, 4)
                "emagrecimento" -> minOf(exercise.defaultSets, 3)
                else -> exercise.defaultSets
            }
            val reps = when (profile.goal) {
                "forca" -> "4-6"
                "emagrecimento" -> "12-15"
                "hipertrofia" -> "8-12"
                else -> exercise.defaultReps
            }
            return Pick(exercise, sets, reps)
        }

        val cardio = group("Cardio")
        val machine = if (cycle % 2 == 0) {
            cardio.filter { it.equipment == "Bicicleta Ergométrica" }
        } else {
            cardio.filter { it.equipment == "Esteira" }
        }
        val rope = cardio.filter { it.equipment == "Corda" }

        val all = listOf(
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
            ),
            GeneratedDay(
                dayIndex = 5,
                letter = "F",
                title = "Pernas e Core",
                tip = "Dia de volume menor: priorize técnica, amplitude e respiração. Se estiver muito dolorido, troque por caminhada leve.",
                exercises = (
                    pick("Pernas", 2, 10) +
                        pick("Abdômen", 3, 6)
                    ).map(::p)
            )
        )

        val count = profile.daysPerWeek.coerceIn(3, 6)
        return all.take(count).mapIndexed { index, day ->
            day.copy(dayIndex = index, letter = ('A' + index).toString())
        }
    }

    private fun matchesLevel(exercise: ExerciseEntity, level: String): Boolean {
        val maxRank = when (level) {
            "advanced" -> 2
            "intermediate" -> 2
            else -> 1
        }
        return rank(exercise.level) <= maxRank
    }

    private fun rank(level: String): Int = when (level) {
        "advanced" -> 2
        "intermediate" -> 1
        else -> 0
    }

    private fun matchesEquipment(exercise: ExerciseEntity, equipmentCsv: String): Boolean {
        val selected = equipmentCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (selected.isEmpty()) return true
        val equipment = exercise.equipment
        fun has(option: String) = selected.any { it.equals(option, ignoreCase = true) }

        if (equipment.contains("Halter", ignoreCase = true) && !has("Halteres")) return false
        if (equipment.contains("Kettlebell", ignoreCase = true) && !has("Kettlebell")) return false
        if (equipment.contains("Banco", ignoreCase = true) && !has("Banco")) return false
        if (equipment.contains("Barra", ignoreCase = true) && !has("Barra")) return false
        if (equipment.contains("Faixa elástica", ignoreCase = true) && !has("Elásticos")) return false
        if (equipment.contains("Esteira", ignoreCase = true) && !has("Esteira")) return false
        if (equipment.contains("Bicicleta", ignoreCase = true) && !has("Bicicleta")) return false
        if (equipment.contains("Corda", ignoreCase = true) && !has("Corda")) return false
        if (equipment == "Nenhum" || equipment == "Peso corporal") return true
        val machine = listOf(
            "Máquina", "Cadeira", "Pulley", "Crossover", "Smith", "Leg Press",
            "Hack", "Peck", "Gráviton"
        ).any { equipment.contains(it, ignoreCase = true) }
        if (machine && !has("Máquinas")) return false
        return true
    }

    private fun rotate(list: List<ExerciseEntity>, count: Int, offset: Int): List<ExerciseEntity> {
        if (list.isEmpty()) return emptyList()
        val start = ((offset % list.size) + list.size) % list.size
        return (0 until minOf(count, list.size)).map { index ->
            list[(start + index) % list.size]
        }
    }
}
