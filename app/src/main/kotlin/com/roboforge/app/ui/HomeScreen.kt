package com.roboforge.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.roboforge.app.AppViewModel
import com.roboforge.project.ProjectSummary
import java.text.DateFormat
import java.util.Date

private val CardShape = RoundedCornerShape(14.dp)

private fun Modifier.card() = clip(CardShape).background(Palette.Charcoal).border(1.dp, Palette.Line, CardShape)

@Composable
fun HomeScreen(vm: AppViewModel) {
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<ProjectSummary?>(null) }
    var deleting by remember { mutableStateOf<ProjectSummary?>(null) }
    var exportId by rememberSaveable { mutableStateOf<String?>(null) }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importProject(uri)
    }
    val exporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val id = exportId
        if (uri != null && id != null) vm.exportProject(id, uri)
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 640.dp).fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth().padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Cube, null, Modifier.size(34.dp), tint = Palette.Violet)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text("RoboForge 3D", style = MaterialTheme.typography.headlineMedium)
                        Text("3D studio for Roblox creators", color = Palette.Muted)
                    }
                    ToolButton(Icons.Settings, "Settings", vm::showSettings)
                }
            }
            item {
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionCard(Icons.Plus, "New project", Palette.Violet, Modifier.weight(1f)) { creating = true }
                    ActionCard(Icons.Import, "Open project file", Palette.Cyan, Modifier.weight(1f)) {
                        importer.launch(arrayOf("*/*"))
                    }
                }
            }
            item { SectionTitle("Recent projects") }
            if (vm.projects.isEmpty()) {
                item { Text("No projects yet. Create one to start modeling.", color = Palette.Muted) }
            }
            items(vm.projects, key = { it.id }) { project ->
                ProjectCard(
                    project,
                    onOpen = { vm.open(project.id) },
                    onRename = { renaming = project },
                    onDuplicate = { vm.duplicate(project.id, project.name) },
                    onExport = {
                        exportId = project.id
                        exporter.launch("${fileName(project.name)}.rforge")
                    },
                    onDelete = { deleting = project },
                )
            }
            item { SectionTitle("Coming soon") }
            item {
                Column(Modifier.padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ComingSoon(Icons.Import, "Import model (OBJ, glTF)", "Phase 6")
                    ComingSoon(Icons.Library, "Asset library", "Phase 6")
                    ComingSoon(Icons.Plug, "MCP connections", "Phase 7")
                    ComingSoon(Icons.Spark, "AI Studio", "Phase 8")
                }
            }
        }
    }

    if (creating) {
        NameDialog("New project", "My asset", "Create", { creating = false }) {
            creating = false
            vm.newProject(it)
        }
    }
    renaming?.let { p ->
        NameDialog("Rename project", p.name, "Rename", { renaming = null }) {
            renaming = null
            vm.rename(p.id, it)
        }
    }
    deleting?.let { p ->
        ConfirmDialog("Delete project?", "\"${p.name}\" will be permanently removed.", "Delete", { deleting = null }) {
            deleting = null
            vm.delete(p.id)
        }
    }
}

internal fun fileName(name: String) = name.replace(Regex("[^\\p{L}\\p{N} ._-]"), "").trim().ifEmpty { "model" }

@Composable
private fun ActionCard(
    icon: ImageVector,
    text: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(modifier.card().clickable(onClick = onClick).padding(16.dp)) {
        Icon(icon, null, Modifier.size(28.dp), tint = accent)
        Text(text, Modifier.padding(top = 18.dp), style = MaterialTheme.typography.titleMedium, maxLines = 2)
    }
}

@Composable
private fun ProjectCard(
    p: ProjectSummary,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().card().clickable(onClick = onOpen).padding(start = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Cube, null, Modifier.size(26.dp), tint = Palette.Cyan)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(p.modifiedAt))
            Text("${p.objectCount} objects · $date", color = Palette.Muted, style = MaterialTheme.typography.bodySmall)
        }
        Box {
            ToolButton(Icons.More, "Project options", { menu = true })
            DropdownMenu(menu, { menu = false }) {
                fun pick(action: () -> Unit) {
                    menu = false
                    action()
                }
                DropdownMenuItem(text = { Text("Rename") }, onClick = { pick(onRename) })
                DropdownMenuItem(text = { Text("Duplicate") }, onClick = { pick(onDuplicate) })
                DropdownMenuItem(text = { Text("Export project file") }, onClick = { pick(onExport) })
                DropdownMenuItem(text = { Text("Delete", color = Palette.Danger) }, onClick = { pick(onDelete) })
            }
        }
    }
}

@Composable
private fun ComingSoon(icon: ImageVector, title: String, phase: String) {
    Row(Modifier.fillMaxWidth().card().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(22.dp), tint = Palette.Muted)
        Text(title, Modifier.weight(1f).padding(horizontal = 12.dp), color = Palette.Muted)
        Text(phase, color = Palette.Muted, style = MaterialTheme.typography.bodySmall)
    }
}
