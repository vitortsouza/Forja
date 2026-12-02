package com.pessoal.forja.media

import com.pessoal.forja.data.ExerciseEntity
import com.pessoal.forja.data.StretchEntity

/**
 * Associa alongamentos (nomes em inglês do Bend) a exercícios do catálogo
 * Forja que têm mídia (imagem/vídeo). Sem correspondência, a UI mostra
 * apenas as instruções em texto.
 */
object StretchMedia {

    private val RULES = listOf(
        Regex("cobra|sphinx") to "Alongamento Cobra",
        Regex("cat|cow") to "Posição do Gato",
        Regex("pigeon") to "Alongamento Posição do Pombo Bilateral",
        Regex("hip flexor|kneeling hip") to "Alongamento de Flexores de Quadril Ajoelhado",
        Regex("hamstring|forward fold|forward bend|toe touch") to "Alongamento de Posterior de Coxa Deitado",
        Regex("shoulder|arm cross") to "Alongamento de Posterior de Ombro",
        Regex("quad") to "Alongamento de Quadríceps deitado",
        Regex("90/90|90-90") to "90-90 de Quadril",
        Regex("superman") to "Superman com Ativação Escapular",
        Regex("side plank") to "Prancha Lateral",
        Regex("plank") to "Prancha Frontal",
        Regex("dead bug") to "Abdominal Deadbug",
        Regex("bird dog") to "Perdigueiro",
        Regex("squat") to "Bodyweight Squat",
        Regex("lunge") to "Avanço",
        Regex("calf") to "Panturrilha na parede",
        Regex("bridge") to "Elevação Pélvica no Banco",
        Regex("crunch") to "Abdominal Supra no Solo"
    )

    fun match(stretch: StretchEntity, library: List<ExerciseEntity>): ExerciseEntity? {
        val name = stretch.nameEn.lowercase()
        val target = RULES.firstOrNull { it.first.containsMatchIn(name) }?.second ?: return null
        return library.firstOrNull { it.name == target }
    }
}
