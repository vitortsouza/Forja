package com.pessoal.forja.data

import java.text.Normalizer
import kotlin.math.ceil

object PlanGenerator {

    private const val WORK_SET_SECONDS = 40.0
    private const val MIN_EXERCISES = 3

    data class Pick(
        val exercise: ExerciseEntity,
        val sets: Int,
        val reps: String,
        val restSeconds: Int = 60,
        val warmupSets: Int = 0
    )

    data class GeneratedDay(
        val dayIndex: Int,
        val letter: String,
        val title: String,
        val tip: String,
        val exercises: List<Pick>
    )

    private enum class Pattern {
        SQUAT, HINGE, LUNGE, LEG_ISO, GLUTE,
        PRESS_H, PRESS_V, LATERAL, PUSH_DIP,
        PULL_H, PULL_V, CORE,
        BICEPS, TRICEPS, PUNHO,
        CARDIO, CORPO, OTHER
    }

    private data class Slot(val pattern: Pattern, val count: Int)

    private data class DayTemplate(
        val title: String,
        val tip: String,
        val slots: List<Slot>
    )

    fun build(
        cycle: Int,
        exercises: List<ExerciseEntity>,
        profile: UserProfileEntity = UserProfileEntity()
    ): List<GeneratedDay> {
        val allowed = exercises
            .filter { matchesEquipment(it, profile.equipmentCsv) }
            .sortedBy { it.id }
        if (allowed.isEmpty()) return emptyList()

        val shift = (cycle.coerceAtLeast(1) - 1) * 5
        val dayCount = profile.daysPerWeek.coerceIn(3, 6)
        val injuries = parseCsv(profile.injuriesCsv)
        val focus = parseCsv(profile.focusCsv)
        val templates = fitTemplates(templatesFor(profile.goal, dayCount), dayCount)

        return templates.mapIndexed { dayIndex, template ->
            val used = mutableSetOf<Long>()
            val picks = mutableListOf<Pick>()

            val slots = template.slots + extraSlots(profile.goal, profile.durationMinutes)
            slots.forEachIndexed { slotIndex, slot ->
                val offset = shift + dayIndex * 7 + slotIndex * 3
                select(
                    pool(allowed, slot.pattern, profile.level, injuries, focus),
                    slot.count,
                    offset,
                    used
                )
                    .forEach { exercise ->
                        picks += makePick(exercise, profile.goal, profile.level, profile.durationMinutes)
                    }
            }

            if (picks.isEmpty()) {
                val fallback = rotate(allowed, 1, shift + dayIndex).first()
                picks += makePick(fallback, profile.goal, profile.level, profile.durationMinutes)
            }
            picks[0] = picks[0].copy(warmupSets = 1)
            val fitted = fitToDuration(picks, profile.durationMinutes)

            GeneratedDay(
                dayIndex = dayIndex,
                letter = ('A' + dayIndex).toString(),
                title = template.title,
                tip = template.tip,
                exercises = fitted
            )
        }
    }

    fun estimateMinutes(picks: List<Pick>): Int =
        ceil(picks.sumOf { estimatePickMinutes(it) }).toInt()

    private fun estimatePickMinutes(pick: Pick): Double {
        if (patternOf(pick.exercise) == Pattern.CARDIO) {
            return parseMinutes(pick.reps).toDouble()
        }
        val totalSets = pick.sets + pick.warmupSets
        val work = totalSets * WORK_SET_SECONDS / 60.0
        val rest = pick.sets * pick.restSeconds / 60.0
        return work + rest
    }

    private fun parseMinutes(value: String): Int =
        (Regex("\\d+").find(value)?.value?.toIntOrNull() ?: 10).coerceIn(1, 90)

    private fun fitToDuration(picks: List<Pick>, durationMinutes: Int): List<Pick> {
        val target = durationMinutes.coerceIn(20, 120)
        val current = picks.toMutableList()

        fun overTarget() = estimateMinutes(current) > target

        // Accessories leave first; the main lifts stay.
        while (overTarget() && current.size > MIN_EXERCISES) {
            val index = current.indexOfLast { patternOf(it.exercise) != Pattern.CARDIO }
            if (index < 0) break
            current.removeAt(index)
        }

        var guard = 0
        while (overTarget() && guard++ < 40) {
            val index = current.indices.reversed().firstOrNull {
                patternOf(current[it].exercise) != Pattern.CARDIO && current[it].sets > 1
            } ?: break
            current[index] = current[index].copy(sets = current[index].sets - 1)
        }

        while (overTarget() && current.size > 1) {
            val index = current.indexOfLast { patternOf(it.exercise) != Pattern.CARDIO }
            if (index < 0) break
            current.removeAt(index)
        }
        return current
    }

    private fun extraSlots(goal: String, durationMinutes: Int): List<Slot> {
        val count = when {
            durationMinutes >= 100 -> 4
            durationMinutes >= 75 -> 2
            else -> 0
        }
        if (count == 0) return emptyList()
        val extras = when (goal) {
            "forca" -> listOf(
                Slot(Pattern.HINGE, 1), Slot(Pattern.PULL_V, 1),
                Slot(Pattern.CORE, 1), Slot(Pattern.PUSH_DIP, 1)
            )
            "emagrecimento" -> listOf(
                Slot(Pattern.CARDIO, 1), Slot(Pattern.CORE, 1),
                Slot(Pattern.CORE, 1), Slot(Pattern.GLUTE, 1)
            )
            "saude" -> listOf(
                Slot(Pattern.CORE, 1), Slot(Pattern.GLUTE, 1),
                Slot(Pattern.LATERAL, 1), Slot(Pattern.PUNHO, 1)
            )
            else -> listOf(
                Slot(Pattern.CORE, 1), Slot(Pattern.BICEPS, 1),
                Slot(Pattern.TRICEPS, 1), Slot(Pattern.LEG_ISO, 1)
            )
        }
        return extras.take(count)
    }

    private fun templatesFor(goal: String, days: Int): List<DayTemplate> {
        val base = when (goal) {
            "forca" -> strengthDays()
            "emagrecimento" -> weightLossDays()
            "saude" -> healthDays()
            else -> hypertrophyDays()
        }
        return fitTemplates(base, days)
    }

    private fun fitTemplates(base: List<DayTemplate>, days: Int): List<DayTemplate> {
        if (base.isEmpty()) {
            return List(days) { DayTemplate("Treino completo", "Mantenha a técnica e respire de forma constante.", emptyList()) }
        }
        return (0 until days).map { base[it % base.size] }
    }

    private fun hypertrophyDays(): List<DayTemplate> = listOf(
        DayTemplate(
            title = "Empurrar (Peito, Ombro e Tríceps)",
            tip = "Desça o peso em 2-3 segundos e pare a série 1 repetição antes da falha.",
            slots = listOf(
                Slot(Pattern.PRESS_H, 3), Slot(Pattern.PRESS_V, 2), Slot(Pattern.LATERAL, 1),
                Slot(Pattern.TRICEPS, 2), Slot(Pattern.CORE, 1)
            )
        ),
        DayTemplate(
            title = "Puxar (Costas e Bíceps)",
            tip = "Puxe com os cotovelos, não com as mãos. Segure 1 segundo na contração.",
            slots = listOf(
                Slot(Pattern.PULL_H, 3), Slot(Pattern.PULL_V, 2),
                Slot(Pattern.BICEPS, 2), Slot(Pattern.CORE, 1)
            )
        ),
        DayTemplate(
            title = "Pernas e Glúteos",
            tip = "Amplitude completa, joelhos alinhados. Aumente a carga só com técnica perfeita.",
            slots = listOf(
                Slot(Pattern.SQUAT, 2), Slot(Pattern.HINGE, 1), Slot(Pattern.LUNGE, 1),
                Slot(Pattern.LEG_ISO, 2), Slot(Pattern.GLUTE, 1), Slot(Pattern.CORE, 1),
                Slot(Pattern.CARDIO, 1)
            )
        ),
        DayTemplate(
            title = "Superiores (volume)",
            tip = "Cadência controlada e sem balançar o tronco. Descanse 60 segundos entre séries.",
            slots = listOf(
                Slot(Pattern.PRESS_H, 2), Slot(Pattern.PULL_H, 2), Slot(Pattern.LATERAL, 1),
                Slot(Pattern.BICEPS, 1), Slot(Pattern.TRICEPS, 1), Slot(Pattern.CORE, 1)
            )
        ),
        DayTemplate(
            title = "Inferiores (volume)",
            tip = "Priorize técnica, amplitude e respiração. Se estiver muito dolorido, faça caminhada leve.",
            slots = listOf(
                Slot(Pattern.SQUAT, 1), Slot(Pattern.HINGE, 1), Slot(Pattern.LUNGE, 1),
                Slot(Pattern.LEG_ISO, 2), Slot(Pattern.GLUTE, 1), Slot(Pattern.CORE, 1)
            )
        ),
        DayTemplate(
            title = "Corpo inteiro e condicionamento",
            tip = "Circuito leve: foco em movimento, postura e respiração. Sem pressa.",
            slots = listOf(
                Slot(Pattern.SQUAT, 1), Slot(Pattern.PRESS_H, 1), Slot(Pattern.PULL_H, 1),
                Slot(Pattern.CORPO, 2), Slot(Pattern.CORE, 2), Slot(Pattern.CARDIO, 1)
            )
        )
    )

    private fun strengthDays(): List<DayTemplate> = listOf(
        DayTemplate(
            title = "Força: Agachamento",
            tip = "Carga alta, repetições baixas e descanso longo. Nunca sacrifique a técnica.",
            slots = listOf(
                Slot(Pattern.SQUAT, 2), Slot(Pattern.HINGE, 1), Slot(Pattern.LUNGE, 1),
                Slot(Pattern.LEG_ISO, 1), Slot(Pattern.CORE, 1)
            )
        ),
        DayTemplate(
            title = "Força: Empurrar",
            tip = "Séries pesadas de empurrar. Pare se perder a postura.",
            slots = listOf(
                Slot(Pattern.PRESS_H, 2), Slot(Pattern.PRESS_V, 1), Slot(Pattern.PUSH_DIP, 1),
                Slot(Pattern.LATERAL, 1), Slot(Pattern.TRICEPS, 1)
            )
        ),
        DayTemplate(
            title = "Força: Puxar",
            tip = "Puxe com controle e segure a contração. Descanso de 2 minutos entre séries.",
            slots = listOf(
                Slot(Pattern.PULL_H, 2), Slot(Pattern.PULL_V, 1),
                Slot(Pattern.BICEPS, 1), Slot(Pattern.CORE, 1), Slot(Pattern.CARDIO, 1)
            )
        ),
        DayTemplate(
            title = "Força: Dobradiça de quadril",
            tip = "Coluna neutra e movimento pelo quadril. Carga progressiva e técnica firme.",
            slots = listOf(
                Slot(Pattern.HINGE, 2), Slot(Pattern.GLUTE, 1),
                Slot(Pattern.LEG_ISO, 1), Slot(Pattern.CORE, 1)
            )
        ),
        DayTemplate(
            title = "Força: Acessórios",
            tip = "Volume moderado nos pontos fracos. Sem pressa e com respiração controlada.",
            slots = listOf(
                Slot(Pattern.SQUAT, 1), Slot(Pattern.PRESS_H, 1), Slot(Pattern.PULL_H, 1),
                Slot(Pattern.CORE, 1)
            )
        ),
        DayTemplate(
            title = "Força: Condicionamento",
            tip = "Trabalho leve para recuperar. Mantenha o ritmo constante.",
            slots = listOf(
                Slot(Pattern.CORPO, 2), Slot(Pattern.CORE, 1), Slot(Pattern.CARDIO, 1)
            )
        )
    )

    private fun weightLossDays(): List<DayTemplate> = listOf(
        DayTemplate(
            title = "Circuito A: Corpo inteiro",
            tip = "Circuito contínuo com descanso curto. Respire de forma constante.",
            slots = listOf(
                Slot(Pattern.SQUAT, 2), Slot(Pattern.PRESS_H, 2), Slot(Pattern.PULL_H, 2),
                Slot(Pattern.CORE, 2), Slot(Pattern.CARDIO, 1)
            )
        ),
        DayTemplate(
            title = "Circuito B: Pernas e costas",
            tip = "Alterne os exercícios com pouco descanso. Haltere e peso corporal bastam.",
            slots = listOf(
                Slot(Pattern.HINGE, 1), Slot(Pattern.LUNGE, 2), Slot(Pattern.PRESS_V, 1),
                Slot(Pattern.PULL_V, 1), Slot(Pattern.CORE, 1), Slot(Pattern.CARDIO, 1)
            )
        ),
        DayTemplate(
            title = "Circuito C: Empurrar e core",
            tip = "Movimentos dinâmicos, mas com técnica. Hidrate-se durante o treino.",
            slots = listOf(
                Slot(Pattern.SQUAT, 1), Slot(Pattern.PUSH_DIP, 1), Slot(Pattern.LATERAL, 1),
                Slot(Pattern.GLUTE, 1), Slot(Pattern.CORPO, 1), Slot(Pattern.CARDIO, 1)
            )
        ),
        DayTemplate(
            title = "Circuito D: Condicionamento geral",
            tip = "Ritmo moderado e respiração firme. Ajuste a intensidade ao seu dia.",
            slots = listOf(
                Slot(Pattern.LEG_ISO, 2), Slot(Pattern.PRESS_H, 1), Slot(Pattern.PULL_H, 1),
                Slot(Pattern.BICEPS, 1), Slot(Pattern.TRICEPS, 1), Slot(Pattern.CORE, 1),
                Slot(Pattern.CARDIO, 1)
            )
        ),
        DayTemplate(
            title = "Circuito E: Core e cardio",
            tip = "Foco em abdômen e condicionamento. Mantenha o abdômen contraído.",
            slots = listOf(
                Slot(Pattern.CORE, 3), Slot(Pattern.CORPO, 2), Slot(Pattern.GLUTE, 1),
                Slot(Pattern.CARDIO, 1)
            )
        ),
        DayTemplate(
            title = "Circuito F: Corpo inteiro leve",
            tip = "Treino de recuperação ativa. Mantenha o movimento e evite cargas altas.",
            slots = listOf(
                Slot(Pattern.SQUAT, 1), Slot(Pattern.PRESS_V, 1), Slot(Pattern.PULL_H, 1),
                Slot(Pattern.LUNGE, 1), Slot(Pattern.CORE, 1), Slot(Pattern.CARDIO, 1)
            )
        )
    )

    private fun healthDays(): List<DayTemplate> = listOf(
        DayTemplate(
            title = "Corpo inteiro A",
            tip = "Treino equilibrado: postura, mobilidade e força leve.",
            slots = listOf(
                Slot(Pattern.SQUAT, 1), Slot(Pattern.PRESS_H, 1), Slot(Pattern.PULL_H, 1),
                Slot(Pattern.CORE, 1), Slot(Pattern.CARDIO, 1)
            )
        ),
        DayTemplate(
            title = "Corpo inteiro B",
            tip = "Movimentos controlados e respiração calma. Sem pressa.",
            slots = listOf(
                Slot(Pattern.HINGE, 1), Slot(Pattern.PRESS_V, 1), Slot(Pattern.PULL_V, 1),
                Slot(Pattern.CORE, 1), Slot(Pattern.CARDIO, 1)
            )
        ),
        DayTemplate(
            title = "Corpo inteiro C",
            tip = "Fortaleça pernas, braços e core com cargas moderadas.",
            slots = listOf(
                Slot(Pattern.LUNGE, 1), Slot(Pattern.LATERAL, 1), Slot(Pattern.BICEPS, 1),
                Slot(Pattern.TRICEPS, 1), Slot(Pattern.CORPO, 1), Slot(Pattern.CARDIO, 1)
            )
        ),
        DayTemplate(
            title = "Corpo inteiro D",
            tip = "Dia leve: mobilize quadril e ombros antes de começar.",
            slots = listOf(
                Slot(Pattern.SQUAT, 1), Slot(Pattern.PRESS_H, 1), Slot(Pattern.PULL_H, 1),
                Slot(Pattern.GLUTE, 1), Slot(Pattern.CORE, 1), Slot(Pattern.CARDIO, 1)
            )
        ),
        DayTemplate(
            title = "Corpo inteiro E",
            tip = "Mantenha o ritmo constante e finalize com alongamento leve.",
            slots = listOf(
                Slot(Pattern.HINGE, 1), Slot(Pattern.PRESS_V, 1), Slot(Pattern.PULL_H, 1),
                Slot(Pattern.CORE, 2), Slot(Pattern.CARDIO, 1)
            )
        ),
        DayTemplate(
            title = "Corpo inteiro F",
            tip = "Treino curto e completo. Ajuste a carga ao seu conforto.",
            slots = listOf(
                Slot(Pattern.SQUAT, 1), Slot(Pattern.LUNGE, 1), Slot(Pattern.PRESS_H, 1),
                Slot(Pattern.PULL_H, 1), Slot(Pattern.CORPO, 1), Slot(Pattern.CARDIO, 1)
            )
        )
    )

    private fun pool(
        allowed: List<ExerciseEntity>,
        pattern: Pattern,
        level: String,
        injuries: Set<String>,
        focus: Set<String>
    ): List<ExerciseEntity> {
        val base = allowed.filter { patternOf(it) == pattern }
        if (base.isEmpty()) return emptyList()

        // Lesões removem movimentos de maior risco, mas nunca esvaziam o pool.
        val safe = base.filter { isInjurySafe(it, injuries) }
        val injuryFiltered = if (safe.isNotEmpty()) safe else base
        val levelFiltered = injuryFiltered.filter { matchesLevel(it, level) }
        val levelPool = if (levelFiltered.isNotEmpty()) levelFiltered else injuryFiltered

        if (focus.isEmpty()) return levelPool
        return levelPool.sortedByDescending { exercise ->
            focus.any { it.equals(exercise.muscleGroup, ignoreCase = true) }
        }
    }

    private fun isInjurySafe(exercise: ExerciseEntity, injuries: Set<String>): Boolean {
        if (injuries.isEmpty()) return true
        val name = normalize(exercise.name)
        return injuries.none { injury ->
            val rules = when (injury.lowercase()) {
                "joelho" -> listOf(
                    "agachamento bulgaro", "afundo", "avanco", "passada",
                    "leg press", "hack", "cadeira extensora", "agachamento sumo"
                )
                "ombro" -> listOf(
                    "desenvolvimento militar", "desenvolvimento", "arnold",
                    "elevacao lateral", "elevacao frontal", "crucifixo inverso"
                )
                "lombar" -> listOf(
                    "levantamento terra", "stiff", "romeno", "remada curvada",
                    "good morning", "bom dia", "agachamento livre"
                )
                "punho" -> listOf("flexao de braco", "flexao diamante", "barra fixa")
                else -> emptyList()
            }
            rules.any { name.contains(it) }
        }
    }

    private fun parseCsv(value: String): Set<String> =
        value.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    private fun select(
        pool: List<ExerciseEntity>,
        count: Int,
        offset: Int,
        used: MutableSet<Long>
    ): List<ExerciseEntity> {
        if (pool.isEmpty() || count <= 0) return emptyList()
        val start = ((offset % pool.size) + pool.size) % pool.size
        val result = mutableListOf<ExerciseEntity>()
        var index = 0
        while (result.size < count && index < pool.size) {
            val exercise = pool[(start + index) % pool.size]
            if (used.add(exercise.id)) result += exercise
            index++
        }
        return result
    }

    private fun makePick(
        exercise: ExerciseEntity,
        goal: String,
        level: String,
        durationMinutes: Int
    ): Pick {
        val sets = setsFor(exercise, goal, level, durationMinutes)
        val reps = repsFor(exercise, goal)
        val rest = restFor(exercise, goal)
        return Pick(exercise, sets, reps, rest)
    }

    private fun setsFor(
        exercise: ExerciseEntity,
        goal: String,
        level: String,
        durationMinutes: Int
    ): Int {
        val base = when (goal) {
            "forca" -> if (isCompound(exercise)) 5 else 3
            "emagrecimento" -> 3
            "saude" -> 2
            else -> exercise.defaultSets.coerceIn(2, 5)
        }
        val levelBonus = if (level == "advanced" && goal != "emagrecimento") 1 else 0
        val durationBonus = when {
            patternOf(exercise) == Pattern.CARDIO -> 0
            durationMinutes >= 100 -> 2
            durationMinutes >= 75 -> 1
            else -> 0
        }
        return (base + levelBonus + durationBonus).coerceIn(1, 8)
    }

    private fun repsFor(exercise: ExerciseEntity, goal: String): String {
        if (exercise.isCardio || exercise.measureMode == "time") return exercise.defaultReps
        return when (goal) {
            "forca" -> "4-6"
            "emagrecimento" -> "12-15"
            "saude" -> "10-12"
            else -> "8-12"
        }
    }

    private fun restFor(exercise: ExerciseEntity, goal: String): Int {
        val base = exercise.defaultRestSeconds.coerceIn(15, 600)
        return when (goal) {
            "forca" -> maxOf(base, 120)
            "emagrecimento" -> minOf(base, 45)
            else -> base
        }
    }

    private fun isCompound(exercise: ExerciseEntity): Boolean = when (patternOf(exercise)) {
        Pattern.SQUAT, Pattern.HINGE, Pattern.LUNGE,
        Pattern.PRESS_H, Pattern.PRESS_V, Pattern.PUSH_DIP,
        Pattern.PULL_H, Pattern.PULL_V, Pattern.GLUTE -> true
        else -> false
    }

    private fun matchesLevel(exercise: ExerciseEntity, level: String): Boolean =
        rank(exercise.level) <= rank(level)

    private fun rank(level: String): Int = when (level) {
        "advanced" -> 2
        "intermediate" -> 1
        else -> 0
    }

    private fun patternOf(exercise: ExerciseEntity): Pattern {
        if (exercise.isCardio) return Pattern.CARDIO
        val group = exercise.muscleGroup
        val name = normalize(exercise.name)
        return when {
            group == "Cardio" -> Pattern.CARDIO
            group == "Corpo inteiro" -> Pattern.CORPO
            group == "Bíceps" -> Pattern.BICEPS
            group == "Tríceps" -> Pattern.TRICEPS
            group == "Braços" -> Pattern.PUNHO
            group == "Abdômen" -> Pattern.CORE
            name.contains("agach") || name.contains("squat") ||
                name.contains("leg press") || name.contains("hack") -> Pattern.SQUAT
            name.contains("levantamento terra") || name.contains("stiff") ||
                name.contains("romeno") || name.contains("hip thrust") -> Pattern.HINGE
            name.contains("elevacao pelvica") -> Pattern.GLUTE
            name.contains("afundo") || name.contains("avanco") ||
                name.contains("passada") || name.contains("recuo") ||
                name.contains("bulgaro") -> Pattern.LUNGE
            group == "Pernas" -> Pattern.LEG_ISO
            name.contains("supino") || name.contains("crucifixo") ||
                name.contains("voador") || name.contains("bench") ||
                name.contains("pike") || name.contains("flexao de braco") -> Pattern.PRESS_H
            name.contains("paralelas") -> Pattern.PUSH_DIP
            name.contains("desenvolvimento") || name.contains("elevacao frontal") ||
                name.contains("frontal") || name.contains("militar") ||
                name.contains("arnold") -> Pattern.PRESS_V
            name.contains("elevacao lateral") || name.contains("lateral raise") ||
                name.contains("crucifixo inverso") -> Pattern.LATERAL
            group == "Peito" -> Pattern.PRESS_H
            name.contains("puxada") || name.contains("barra fixa") ||
                name.contains("graviton") || name.contains("pulldown") -> Pattern.PULL_V
            name.contains("remada") || name.contains("serrote") ||
                name.contains("hammer") || name.contains("cavalinho") ||
                name.contains("pullover") || name.contains("triangulo") -> Pattern.PULL_H
            group == "Costas" -> Pattern.PULL_H
            group == "Ombros" -> Pattern.PRESS_V
            else -> Pattern.OTHER
        }
    }

    private fun normalize(value: String): String {
        val decomposed = Normalizer.normalize(value, Normalizer.Form.NFD)
        return decomposed
            .filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
            .lowercase()
    }

    private fun matchesEquipment(exercise: ExerciseEntity, equipmentCsv: String): Boolean {
        val required = requiredEquipment(exercise)
        if (required.isEmpty()) return false
        if (required == setOf(EquipNeed.BODYWEIGHT)) return true
        val selected = selectedEquipment(equipmentCsv)
        return selected.containsAll(required)
    }

    private fun selectedEquipment(equipmentCsv: String): Set<EquipNeed> =
        equipmentCsv.split(",").mapNotNull { raw ->
            when (raw.trim().lowercase()) {
                "halteres", "halter" -> EquipNeed.DUMBBELL
                "banco" -> EquipNeed.BENCH
                "barra" -> EquipNeed.BARBELL
                "elásticos", "elasticos" -> EquipNeed.BAND
                "máquinas", "maquinas" -> EquipNeed.MACHINE
                "kettlebell" -> EquipNeed.KETTLEBELL
                "esteira" -> EquipNeed.TREADMILL
                "bicicleta", "bicicleta ergométrica", "bicicleta ergometrica" ->
                    EquipNeed.BIKE
                "corda" -> EquipNeed.ROPE
                "peso corporal" -> EquipNeed.BODYWEIGHT
                else -> null
            }
        }.toSet()

    private fun requiredEquipment(exercise: ExerciseEntity): Set<EquipNeed> {
        val name = exercise.equipment.lowercase()
        when {
            name.contains("tríceps scott") || name.contains("triceps scott") ->
                return setOf(EquipNeed.BENCH)
            name.contains("caixa") -> return setOf(EquipNeed.BODYWEIGHT)
            name.contains("rodinha abdominal") -> return setOf(EquipNeed.BODYWEIGHT)
        }
        if (
            name == "nenhum" ||
            name.contains("peso corporal") ||
            name.contains("elevação pélvica") ||
            name.contains("elevacao pelvica")
        ) {
            return setOf(EquipNeed.BODYWEIGHT)
        }

        val required = mutableSetOf<EquipNeed>()
        if (name.contains("halter")) required += EquipNeed.DUMBBELL
        if (name.contains("banco")) required += EquipNeed.BENCH
        if (name.contains("barra") || name.contains("anilha")) required += EquipNeed.BARBELL
        if (name.contains("faixa elástica") || name.contains("faixa elastica")) {
            required += EquipNeed.BAND
        }
        if (name.contains("kettlebell")) required += EquipNeed.KETTLEBELL
        if (name.contains("esteira")) required += EquipNeed.TREADMILL
        if (name.contains("bicicleta")) required += EquipNeed.BIKE
        if (name == "corda" || name.contains("corda naval")) required += EquipNeed.ROPE
        val machine = listOf(
            "máquina", "maquina", "cadeira", "pulley", "crossover", "smith",
            "leg press", "hack", "peck", "gráviton", "graviton", "remada baixa",
            "gaiola"
        ).any { name.contains(it) }
        if (machine) required += EquipNeed.MACHINE
        return required
    }

    private enum class EquipNeed {
        DUMBBELL,
        BENCH,
        BARBELL,
        BAND,
        MACHINE,
        KETTLEBELL,
        TREADMILL,
        BIKE,
        ROPE,
        BODYWEIGHT
    }

    private fun rotate(list: List<ExerciseEntity>, count: Int, offset: Int): List<ExerciseEntity> {
        if (list.isEmpty()) return emptyList()
        val start = ((offset % list.size) + list.size) % list.size
        return (0 until minOf(count, list.size)).map { index ->
            list[(start + index) % list.size]
        }
    }
}
