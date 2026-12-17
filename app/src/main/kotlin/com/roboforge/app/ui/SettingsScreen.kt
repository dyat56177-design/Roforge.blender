package com.roboforge.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.roboforge.app.AppViewModel
import com.roboforge.app.RenderQuality

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val s = vm.settings
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ToolButton(Icons.Back, "Back", vm::showHome)
            Text("Settings", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.headlineMedium)
        }
        SectionTitle("Viewport quality")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RenderQuality.values().forEach {
                Chip(it.label, s.quality == it, { vm.updateSettings(s.copy(quality = it)) }, Modifier.weight(1f))
            }
        }
        Text(
            "Low renders at 70% resolution without anti-aliasing. High uses 4x anti-aliasing when the GPU supports it.",
            Modifier.padding(top = 6.dp),
            color = Palette.Muted,
            style = MaterialTheme.typography.bodySmall,
        )
        SectionTitle("Editing")
        Toggle("Autosave while editing", s.autosave) { vm.updateSettings(s.copy(autosave = it)) }
        Toggle("Show floor grid (1 square = 1 stud)", s.showGrid) { vm.updateSettings(s.copy(showGrid = it)) }
        SectionTitle("About")
        Text("RoboForge 3D 0.1.0 (Phase 1). Not affiliated with Roblox Corporation.", color = Palette.Muted)
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onChange)
    }
}
