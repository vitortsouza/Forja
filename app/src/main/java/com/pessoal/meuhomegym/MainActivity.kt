package com.pessoal.meuhomegym

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.pessoal.meuhomegym.ui.MeuHomeGymApp
import com.pessoal.meuhomegym.ui.theme.MeuHomeGymTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = android.graphics.Color.parseColor("#0B0F14")
        window.navigationBarColor = android.graphics.Color.parseColor("#0B0F14")

        try {
            val display = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                window.windowManager.defaultDisplay
            }
            display?.supportedModes?.maxByOrNull { it.refreshRate }?.let { mode ->
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = mode.modeId
                }
            }
        } catch (_: Throwable) {
        }

        setContent {
            MeuHomeGymTheme {
                MeuHomeGymApp()
            }
        }
    }
}
