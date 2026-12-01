package com.pessoal.meuhomegym.ui

import com.pessoal.meuhomegym.R

object ExerciseImages {

    fun drawableFor(name: String): Int? = when (name) {
        "Supino Reto com Halteres" -> R.drawable.ex_supino_reto_halteres
        "Supino Inclinado com Halteres" -> R.drawable.ex_supino_inclinado_halteres
        "Supino Declinado com Halteres" -> R.drawable.ex_supino_declinado_halteres
        "Crucifixo Reto com Halteres" -> R.drawable.ex_crucifixo_reto_halteres
        "Crucifixo Inclinado com Halteres" -> R.drawable.ex_crucifixo_inclinado_halteres
        "Pullover com Halter" -> R.drawable.ex_pullover_halter
        "Flexão de Braço" -> R.drawable.ex_flexao_braco
        "Flexão com Pés Elevados" -> R.drawable.ex_flexao_pes_elevados

        "Remada Curvada com Halteres" -> R.drawable.ex_remada_curvada_halteres
        "Remada Unilateral (Serrote)" -> R.drawable.ex_remada_unilateral_serrote
        "Remada Apoiada no Banco" -> R.drawable.ex_remada_apoiada_banco
        "Levantamento Terra com Halteres" -> R.drawable.ex_levantamento_terra_halteres
        "Crucifixo Inverso com Halteres" -> R.drawable.ex_crucifixo_inverso_halteres
        "Remada Alta com Halteres" -> R.drawable.ex_remada_alta_halteres
        "Encolhimento de Ombros" -> R.drawable.ex_encolhimento_ombros
        "Superman no Chão" -> R.drawable.ex_superman_chao

        "Agachamento com Halteres" -> R.drawable.ex_agachamento_halteres
        "Agachamento Sumô com Halter" -> R.drawable.ex_agachamento_sumo_halter
        "Agachamento Búlgaro" -> R.drawable.ex_agachamento_bulgaro
        "Afundo com Halteres" -> R.drawable.ex_afundo_halteres
        "Passada com Halteres" -> R.drawable.ex_passada_halteres
        "Levantamento Terra Romeno" -> R.drawable.ex_levantamento_terra_romeno
        "Stiff com Halteres" -> R.drawable.ex_stiff_halteres
        "Extensão de Joelho no Banco" -> R.drawable.ex_extensao_joelho_banco
        "Flexão de Joelho Deitado" -> R.drawable.ex_flexao_joelho_deitado
        "Elevação de Panturrilha em Pé" -> R.drawable.ex_elevacao_panturrilha_pe
        "Panturrilha Sentado com Halteres" -> R.drawable.ex_panturrilha_sentado_halteres
        "Elevação Pélvica (Hip Thrust)" -> R.drawable.ex_elevacao_pelvica_hip_thrust

        "Desenvolvimento Sentado com Halteres" -> R.drawable.ex_desenvolvimento_sentado_halteres
        "Desenvolvimento Arnold" -> R.drawable.ex_desenvolvimento_arnold
        "Desenvolvimento Militar com Halteres" -> R.drawable.ex_desenvolvimento_militar_halteres
        "Elevação Lateral com Halteres" -> R.drawable.ex_elevacao_lateral_halteres
        "Elevação Frontal com Halteres" -> R.drawable.ex_elevacao_frontal_halteres
        "Elevação Lateral Inclinada" -> R.drawable.ex_elevacao_lateral_inclinada
        "Crucifixo Inverso Inclinado" -> R.drawable.ex_crucifixo_inverso_inclinado

        "Rosca Direta com Halteres" -> R.drawable.ex_rosca_direta_halteres
        "Rosca Alternada" -> R.drawable.ex_rosca_alternada
        "Rosca Martelo" -> R.drawable.ex_rosca_martelo
        "Rosca Concentrada" -> R.drawable.ex_rosca_concentrada
        "Rosca Scott no Banco" -> R.drawable.ex_rosca_scott_banco
        "Rosca Inclinada no Banco" -> R.drawable.ex_rosca_inclinada_banco
        "Rosca Inversa com Halteres" -> R.drawable.ex_rosca_inversa_halteres

        "Tríceps Testa com Halteres" -> R.drawable.ex_triceps_testa_halteres
        "Tríceps Francês Sentado" -> R.drawable.ex_triceps_frances_sentado
        "Tríceps Coice" -> R.drawable.ex_triceps_coice
        "Supino Fechado com Halteres" -> R.drawable.ex_supino_fechado_halteres
        "Mergulho no Banco" -> R.drawable.ex_mergulho_banco
        "Extensão de Tríceps Deitado" -> R.drawable.ex_extensao_triceps_deitado
        "Flexão Diamante" -> R.drawable.ex_flexao_diamante

        "Esteira: Caminhada Inclinada" -> R.drawable.ex_esteira_caminhada_inclinada
        "Esteira: Corrida Intervalada" -> R.drawable.ex_esteira_corrida_intervalada
        "Esteira: Trote Moderado" -> R.drawable.ex_esteira_trote_moderado
        "Bicicleta: HIIT 30/30" -> R.drawable.ex_bicicleta_hiit
        "Bicicleta: Ritmo Constante" -> R.drawable.ex_bicicleta_ritmo_constante
        "Spinning: Sprints" -> R.drawable.ex_spinning_sprints
        "Corda: Intervalado" -> R.drawable.ex_corda_intervalado
        "Corda: Contínuo" -> R.drawable.ex_corda_continuo

        else -> null
    }
}
