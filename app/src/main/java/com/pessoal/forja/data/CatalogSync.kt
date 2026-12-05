package com.pessoal.forja.data

import android.content.Context

/**
 * Ponto único de sincronização dos catálogos embarcados.
 *
 * Mantém o gating de versão de cada catálogo longe do repositório e permite
 * que workers sincronizem sem carregar o dashboard inteiro.
 */
class CatalogSync(context: Context) {

    private val context = context.applicationContext
    private val exerciseCatalog by lazy { ExerciseCatalog(this.context) }
    private val stretchCatalog by lazy { StretchCatalog(this.context) }

    suspend fun ensure(
        exerciseDao: ExerciseDao,
        sessionDao: SessionDao,
        stretchDao: StretchDao
    ) {
        exerciseCatalog.ensureLoaded(exerciseDao, sessionDao)
        stretchCatalog.ensureLoaded(stretchDao)
    }
}
