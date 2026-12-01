package com.pessoal.meuhomegym.data

object SeedData {

    private fun e(
        name: String,
        group: String,
        equipment: String,
        sets: Int = 3,
        reps: String = "10-12",
        cardio: Boolean = false
    ) = ExerciseEntity(
        name = name,
        muscleGroup = group,
        equipment = equipment,
        isCardio = cardio,
        defaultSets = sets,
        defaultReps = reps
    )

    fun exercises(): List<ExerciseEntity> = listOf(
        // ---------------- PEITO ----------------
        e("Supino Reto com Halteres", "Peito", "Halteres + Banco", 4, "8-10"),
        e("Supino Inclinado com Halteres", "Peito", "Halteres + Banco", 4, "8-10"),
        e("Supino Declinado com Halteres", "Peito", "Halteres + Banco", 4, "10-12"),
        e("Crucifixo Reto com Halteres", "Peito", "Halteres + Banco", 3, "12-15"),
        e("Crucifixo Inclinado com Halteres", "Peito", "Halteres + Banco", 3, "12-15"),
        e("Pullover com Halter", "Peito", "Halter + Banco", 3, "12-15"),
        e("Flexão de Braço", "Peito", "Peso corporal", 3, "15-20"),
        e("Flexão com Pés Elevados", "Peito", "Peso corporal", 3, "12-15"),

        // ---------------- COSTAS ----------------
        e("Remada Curvada com Halteres", "Costas", "Halteres", 4, "8-10"),
        e("Remada Unilateral (Serrote)", "Costas", "Halter + Banco", 4, "10-12"),
        e("Remada Apoiada no Banco", "Costas", "Halteres + Banco", 4, "10-12"),
        e("Levantamento Terra com Halteres", "Costas", "Halteres", 4, "8-10"),
        e("Crucifixo Inverso com Halteres", "Costas", "Halteres", 3, "12-15"),
        e("Remada Alta com Halteres", "Costas", "Halteres", 3, "12-15"),
        e("Encolhimento de Ombros", "Costas", "Halteres", 3, "12-15"),
        e("Superman no Chão", "Costas", "Peso corporal", 3, "15-20"),

        // ---------------- PERNAS ----------------
        e("Agachamento com Halteres", "Pernas", "Halteres", 4, "10-12"),
        e("Agachamento Sumô com Halter", "Pernas", "Halter", 4, "12-15"),
        e("Agachamento Búlgaro", "Pernas", "Halteres + Banco", 3, "10-12"),
        e("Afundo com Halteres", "Pernas", "Halteres", 3, "10-12"),
        e("Passada com Halteres", "Pernas", "Halteres", 3, "12 passos"),
        e("Levantamento Terra Romeno", "Pernas", "Halteres", 4, "8-10"),
        e("Stiff com Halteres", "Pernas", "Halteres", 3, "10-12"),
        e("Extensão de Joelho no Banco", "Pernas", "Halter + Banco", 3, "12-15"),
        e("Flexão de Joelho Deitado", "Pernas", "Halter + Banco", 3, "12-15"),
        e("Elevação de Panturrilha em Pé", "Pernas", "Halteres", 4, "15-20"),
        e("Panturrilha Sentado com Halteres", "Pernas", "Halter + Banco", 3, "15-20"),
        e("Elevação Pélvica (Hip Thrust)", "Pernas", "Halter + Banco", 3, "12-15"),

        // ---------------- OMBROS ----------------
        e("Desenvolvimento Sentado com Halteres", "Ombros", "Halteres + Banco", 4, "8-12"),
        e("Desenvolvimento Arnold", "Ombros", "Halteres + Banco", 3, "10-12"),
        e("Desenvolvimento Militar com Halteres", "Ombros", "Halteres", 4, "8-10"),
        e("Elevação Lateral com Halteres", "Ombros", "Halteres", 3, "12-15"),
        e("Elevação Frontal com Halteres", "Ombros", "Halteres", 3, "12-15"),
        e("Elevação Lateral Inclinada", "Ombros", "Halter + Banco", 3, "12-15"),
        e("Crucifixo Inverso Inclinado", "Ombros", "Halteres + Banco", 3, "12-15"),
        e("Remada Alta com Halteres", "Ombros", "Halteres", 3, "12-15"),

        // ---------------- BÍCEPS ----------------
        e("Rosca Direta com Halteres", "Bíceps", "Halteres", 3, "10-12"),
        e("Rosca Alternada", "Bíceps", "Halteres", 3, "10-12"),
        e("Rosca Martelo", "Bíceps", "Halteres", 3, "10-12"),
        e("Rosca Concentrada", "Bíceps", "Halter + Banco", 3, "12-15"),
        e("Rosca Scott no Banco", "Bíceps", "Halter + Banco", 3, "10-12"),
        e("Rosca Inclinada no Banco", "Bíceps", "Halteres + Banco", 3, "10-12"),
        e("Rosca Inversa com Halteres", "Bíceps", "Halteres", 3, "12-15"),

        // ---------------- TRÍCEPS ----------------
        e("Tríceps Testa com Halteres", "Tríceps", "Halteres + Banco", 3, "10-12"),
        e("Tríceps Francês Sentado", "Tríceps", "Halter + Banco", 3, "12-15"),
        e("Tríceps Coice", "Tríceps", "Halter + Banco", 3, "12-15"),
        e("Supino Fechado com Halteres", "Tríceps", "Halteres + Banco", 4, "8-10"),
        e("Mergulho no Banco", "Tríceps", "Banco", 3, "12-15"),
        e("Extensão de Tríceps Deitado", "Tríceps", "Halteres + Banco", 3, "10-12"),
        e("Flexão Diamante", "Tríceps", "Peso corporal", 3, "10-15"),

        // ---------------- CARDIO ----------------
        e("Esteira: Caminhada Inclinada", "Cardio", "Esteira", 1, "20 min", cardio = true),
        e("Esteira: Corrida Intervalada", "Cardio", "Esteira", 1, "15 min", cardio = true),
        e("Esteira: Trote Moderado", "Cardio", "Esteira", 1, "25 min", cardio = true),
        e("Bicicleta: HIIT 30/30", "Cardio", "Bicicleta Ergométrica", 1, "15 min", cardio = true),
        e("Bicicleta: Ritmo Constante", "Cardio", "Bicicleta Ergométrica", 1, "30 min", cardio = true),
        e("Spinning: Sprints", "Cardio", "Bicicleta Ergométrica", 1, "20 min", cardio = true),
        e("Corda: Intervalado", "Cardio", "Corda", 1, "12 min", cardio = true),
        e("Corda: Contínuo", "Cardio", "Corda", 1, "10 min", cardio = true)
    )
}
