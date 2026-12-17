package com.roboforge.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.roboforge.app.AppViewModel
import com.roboforge.app.Screen
import kotlinx.coroutines.delay

@Composable
fun RoboForgeApp(vm: AppViewModel) {
    Box(Modifier.fillMaxSize().background(Palette.Graphite)) {
        when (vm.screen) {
            Screen.HOME -> HomeScreen(vm)
            Screen.SETTINGS -> {
                BackHandler { vm.showHome() }
                SettingsScreen(vm)
            }
            Screen.WORKSPACE -> WorkspaceScreen(vm)
        }

        vm.recovery?.let {
            AlertDialog(
                onDismissRequest = vm::dismissRecovery,
                title = { Text("Recover unsaved work?") },
                text = { Text("\"${it.saved.name}\" has changes from an interrupted session that were not saved.") },
                confirmButton = { TextButton(onClick = { vm.resolveRecovery(true) }) { Text("Recover") } },
                dismissButton = { TextButton(onClick = { vm.resolveRecovery(false) }) { Text("Discard") } },
            )
        }

        vm.message?.let { message ->
            LaunchedEffect(message) {
                delay(3500)
                vm.message = null
            }
            Text(
                message,
                Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .padding(16.dp)
                    .glass()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
