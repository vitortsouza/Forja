package com.pessoal.meuhomegym.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pessoal.meuhomegym.MainViewModel

private enum class AppScreen {
    HOME,
    HISTORY,
    WORKOUT
}

@Composable
fun MeuHomeGymApp(vm: MainViewModel = viewModel()) {
    val ui by vm.uiState.collectAsState()
    var screen by rememberSaveable { mutableStateOf(AppScreen.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(ui.message) {
        val message = ui.message ?: return@LaunchedEffect
        screen = AppScreen.HOME
        vm.consumeMessage()
        snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Long)
    }

    LaunchedEffect(screen, ui.workout, ui.saving) {
        if (screen == AppScreen.WORKOUT && ui.workout == null && !ui.saving) {
            screen = AppScreen.HOME
        }
    }

    if (ui.loading && ui.days.isEmpty()) {
        LoadingScreen()
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (screen != AppScreen.WORKOUT) {
                AppBottomBar(
                    current = screen,
                    onSelect = { screen = it }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (screen) {
                AppScreen.HOME -> DashboardScreen(
                    ui = ui,
                    onStartWorkout = {
                        vm.startWorkout()
                        screen = AppScreen.WORKOUT
                    },
                    onOpenHistory = { screen = AppScreen.HISTORY },
                    onRefresh = vm::refresh
                )

                AppScreen.HISTORY -> HistoryScreen(history = ui.history)

                AppScreen.WORKOUT -> {
                    val workout = ui.workout
                    if (workout != null) {
                        WorkoutScreen(
                            ui = ui,
                            workout = workout,
                            onToggleSet = vm::toggleSet,
                            onSkipRest = vm::skipRest,
                            onDismissRest = vm::skipRest,
                            onFinish = vm::finishWorkout,
                            onExit = {
                                vm.cancelWorkout()
                                screen = AppScreen.HOME
                            }
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppBottomBar(current: AppScreen, onSelect: (AppScreen) -> Unit) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        NavigationBarItem(
            selected = current == AppScreen.HOME,
            onClick = { onSelect(AppScreen.HOME) },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Home,
                    contentDescription = null
                )
            },
            label = { Text("Início") },
            colors = navColors()
        )
        NavigationBarItem(
            selected = current == AppScreen.HISTORY,
            onClick = { onSelect(AppScreen.HISTORY) },
            icon = {
                Icon(
                    imageVector = Icons.Filled.DateRange,
                    contentDescription = null
                )
            },
            label = { Text("Histórico") },
            colors = navColors()
        )
    }
}

@Composable
private fun navColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = MaterialTheme.colorScheme.primary,
    selectedTextColor = MaterialTheme.colorScheme.primary,
    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
)
