package com.pessoal.forja.data

import android.content.Context

/**
 * Preferências que não pertencem ao banco: não mudam o plano nem o histórico.
 * Hoje guarda apenas o encerramento automático do treino.
 */
object AppPreferences {

    private const val PREFS = "app_preferences"
    private const val KEY_AUTO_FINISH = "auto_finish_workout"

    fun autoFinishWorkout(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_FINISH, true)

    fun setAutoFinishWorkout(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_FINISH, enabled)
            .apply()
    }
}
