package com.pessoal.forja.data

internal object ProgressionRules {

    private const val INCREMENT_KG = 2.5

    /**
     * Sugere subir a carga quando a última sessão bateu o topo da faixa de
     * repetições. Sem carga registrada ou em exercícios por tempo, não sugere.
     */
    fun suggestion(
        lastWeightKg: Double,
        lastReps: Int,
        targetReps: String,
        measureMode: String
    ): String? {
        if (measureMode == "time" || lastWeightKg <= 0.0 || lastReps <= 0) return null
        val top = Regex("\\d+")
            .findAll(targetReps)
            .mapNotNull { it.value.toIntOrNull() }
            .lastOrNull() ?: return null
        if (lastReps < top) return null
        val next = lastWeightKg + INCREMENT_KG
        return "Sugestão: ${format(next)} kg (última: ${format(lastWeightKg)} kg × $lastReps)"
    }

    private fun format(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString() else String.format(java.util.Locale.US, "%.1f", value)
}
