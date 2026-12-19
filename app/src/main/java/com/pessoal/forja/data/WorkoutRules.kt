package com.pessoal.forja.data

internal object WorkoutRules {

    /**
     * Série de aquecimento não conta: o chamador passa apenas séries de trabalho.
     * O treino fecha com pelo menos 80% das séries de trabalho do dia.
     */
    fun isComplete(workSetsDone: Int, workSetsTotal: Int): Boolean {
        val total = workSetsTotal.coerceAtLeast(1)
        val threshold = (total * 0.8).toInt().coerceAtLeast(1)
        return workSetsDone >= threshold
    }

    fun shouldAdvanceWeek(completedDays: Int, daysInPlan: Int): Boolean =
        daysInPlan > 0 && completedDays >= daysInPlan

    /**
     * A semana pode ser reiniciada quando há ao menos um treino concluído
     * na semana atual (há progresso a desfazer). Não apaga histórico.
     */
    fun canRestartWeek(completedDays: Int, daysInPlan: Int): Boolean =
        daysInPlan > 0 && completedDays > 0
}
