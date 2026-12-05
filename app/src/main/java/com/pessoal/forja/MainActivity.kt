package com.pessoal.forja

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.pessoal.forja.ui.ForjaApp
import com.pessoal.forja.ui.theme.ForjaTheme

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_START_WORKOUT = "forja_start_workout"
        const val EXTRA_OPEN_WORKOUT = "forja_open_workout"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = android.graphics.Color.parseColor("#0B0F14")
        window.navigationBarColor = android.graphics.Color.parseColor("#0B0F14")

        val autoStartWorkout = intent?.getBooleanExtra(EXTRA_START_WORKOUT, false) == true

        setContent {
            ForjaTheme {
                ForjaApp(autoStartWorkout = autoStartWorkout)
            }
        }
    }
}
