package com.pessoal.forja

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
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

        val autoStartWorkout = intent?.getBooleanExtra(EXTRA_START_WORKOUT, false) == true

        setContent {
            ForjaTheme {
                ForjaApp(autoStartWorkout = autoStartWorkout)
            }
        }

        requestNotificationPermission()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 4101)
        }
    }
}
