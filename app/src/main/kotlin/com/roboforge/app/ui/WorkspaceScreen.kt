package com.roboforge.app.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.roboforge.app.AppViewModel
import com.roboforge.app.WorkspaceState
import com.roboforge.app.render.RenderFrame
import com.roboforge.app.render.ViewportView
import com.roboforge.editor.Space
import com.roboforge.editor.ToolMode
import com.roboforge.mesh.PrimitiveType
import com.roboforge.project.ObjExporter

private enum class Panel { NONE, ADD, HIERARCHY, PROPERTIES }

@Composable
fun WorkspaceScreen(vm: AppViewModel) {
    val state = vm.workspace ?: return
    var panel by rememberSaveable { mutableStateOf(Panel.NONE) }
    var confirmExit by remember { mutableStateOf(false) }
    var savingAs by remember { mutableStateOf(false) }
    var objWarnings by remember { mutableStateOf<List<String>?>(null) }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val objExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri -> if (uri != null) vm.exportObj(uri) }
    val projectExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri -> if (uri != null) vm.exportCurrentProject(uri) }

    fun leave() {
        if (state.dirty) confirmExit = true else vm.close()
    }
    BackHandler { if (panel != Panel.NONE) panel = Panel.NONE else leave() }

    val viewport: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier) {
            val controller = vm.controller
            if (controller != null) {
                // A new surface is needed when the project or the anti-aliasing level changes.
                key(state.projectId, vm.settings.quality) {
                    AndroidView(
                        factory = { ViewportView(it, controller, vm.settings.quality) },
                        modifier = Modifier.fillMaxSize(),
                        update = {
                            it.submit(
                                RenderFrame(
                                    state.scene, state.selectedId, state.camera, state.lighting,
                                    state.mode, state.space, vm.settings.showGrid,
                                ),
                            )
                        },
                    )
                }
            }
            ToolRail(vm, state, Modifier.align(Alignment.CenterStart).padding(8.dp))
            ViewRail(vm, state, panel, { panel = if (panel == it) Panel.NONE else it }, Modifier.align(Alignment.CenterEnd).padding(8.dp))
            Stats(state, Modifier.align(Alignment.BottomStart).padding(8.dp))
        }
    }

    val panelContent: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier.padding(6.dp).glass()) {
            when (panel) {
                Panel.ADD -> AddPanel { type ->
                    vm.add(type)
                    panel = Panel.NONE
                }
                Panel.HIERARCHY -> HierarchyPanel(vm, state)
                Panel.PROPERTIES -> PropertiesPanel(vm, state)
                Panel.NONE -> {}
            }
        }
    }

    val topBar: @Composable () -> Unit = {
        TopBar(
            vm, state,
            onBack = { leave() },
            onSaveAs = { savingAs = true },
            onExportObj = { objWarnings = ObjExporter.warnings(state.scene) },
            onExportProject = { projectExporter.launch("${fileName(state.name)}.rforge") },
        )
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        topBar()
        if (landscape) {
            Row(Modifier.weight(1f)) {
                viewport(Modifier.weight(1f).fillMaxHeight())
                if (panel != Panel.NONE) panelContent(Modifier.width(320.dp).fillMaxHeight())
            }
        } else {
            viewport(Modifier.weight(1f).fillMaxWidth())
            if (panel != Panel.NONE) panelContent(Modifier.fillMaxWidth().height(320.dp))
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Save changes?") },
            text = { Text("\"${state.name}\" has unsaved changes.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmExit = false
                    vm.save(thenClose = true)
                }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmExit = false }) { Text("Cancel") }
                    TextButton(onClick = {
                        confirmExit = false
                        vm.discardAndClose()
                    }) { Text("Discard", color = Palette.Danger) }
                }
            },
        )
    }
    if (savingAs) {
        NameDialog("Save as", "${state.name} copy", "Save", { savingAs = false }) {
            savingAs = false
            vm.saveAs(it)
        }
    }
    objWarnings?.let { warnings ->
        val exportable = state.scene.objects.any { it.visible }
        ConfirmDialog(
            title = "Export OBJ for Roblox",
            body = warnings.joinToString("\n\n"),
            confirm = if (exportable) "Choose location" else "OK",
            onDismiss = { objWarnings = null },
        ) {
            objWarnings = null
            if (exportable) objExporter.launch("${fileName(state.name)}.obj")
        }
    }
}

@Composable
private fun TopBar(
    vm: AppViewModel,
    state: WorkspaceState,
    onBack: () -> Unit,
    onSaveAs: () -> Unit,
    onExportObj: () -> Unit,
    onExportProject: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        ToolButton(Icons.Back, "Back", onBack)
        Text(
            if (state.dirty) "${state.name} •" else state.name,
            Modifier.weight(1f).padding(horizontal = 6.dp),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        ToolButton(Icons.Undo, "Undo", { vm.edit { undo() } }, enabled = state.canUndo)
        ToolButton(Icons.Redo, "Redo", { vm.edit { redo() } }, enabled = state.canRedo)
        ToolButton(Icons.Save, "Save", { vm.save() })
        Box {
            ToolButton(Icons.More, "More", { menu = true })
            DropdownMenu(menu, { menu = false }) {
                fun pick(action: () -> Unit) {
                    menu = false
                    action()
                }
                DropdownMenuItem(text = { Text("Save as…") }, onClick = { pick(onSaveAs) })
                DropdownMenuItem(text = { Text("Export OBJ (Roblox)") }, onClick = { pick(onExportObj) })
                DropdownMenuItem(text = { Text("Export project file") }, onClick = { pick(onExportProject) })
            }
        }
    }
}

@Composable
private fun ToolRail(vm: AppViewModel, state: WorkspaceState, modifier: Modifier) {
    Column(modifier.glass().verticalScroll(rememberScrollState()).padding(4.dp), Arrangement.spacedBy(2.dp)) {
        val c = vm.controller
        ToolButton(Icons.Select, "Select", { c?.update(mode = ToolMode.SELECT) }, active = state.mode == ToolMode.SELECT)
        ToolButton(Icons.Move, "Move", { c?.update(mode = ToolMode.MOVE) }, active = state.mode == ToolMode.MOVE)
        ToolButton(Icons.Rotate, "Rotate", { c?.update(mode = ToolMode.ROTATE) }, active = state.mode == ToolMode.ROTATE)
        ToolButton(Icons.Scale, "Scale", { c?.update(mode = ToolMode.SCALE) }, active = state.mode == ToolMode.SCALE)
        val local = state.space == Space.LOCAL
        ToolButton(
            if (local) Icons.Axes else Icons.Globe,
            if (local) "Local axes" else "Global axes",
            { c?.update(space = if (local) Space.GLOBAL else Space.LOCAL) },
        )
        ToolButton(Icons.Magnet, "Snap", { vm.setSnap(state.snap.copy(enabled = !state.snap.enabled)) }, active = state.snap.enabled)
    }
}

@Composable
private fun ViewRail(vm: AppViewModel, state: WorkspaceState, panel: Panel, toggle: (Panel) -> Unit, modifier: Modifier) {
    var menu by remember { mutableStateOf(false) }
    Column(modifier.glass().verticalScroll(rememberScrollState()).padding(4.dp), Arrangement.spacedBy(2.dp)) {
        ToolButton(Icons.Plus, "Add object", { toggle(Panel.ADD) }, active = panel == Panel.ADD)
        ToolButton(Icons.Layers, "Object list", { toggle(Panel.HIERARCHY) }, active = panel == Panel.HIERARCHY)
        ToolButton(Icons.Sliders, "Properties", { toggle(Panel.PROPERTIES) }, active = panel == Panel.PROPERTIES)
        Box {
            ToolButton(Icons.Camera, "Camera", { menu = true })
            DropdownMenu(menu, { menu = false }) {
                val c = vm.controller
                fun view(yaw: Float, pitch: Float) {
                    menu = false
                    c?.setCamera(c.camera.copy(yaw = yaw, pitch = pitch))
                }
                DropdownMenuItem(text = { Text("Focus selection") }, onClick = {
                    menu = false
                    c?.focus()
                })
                DropdownMenuItem(text = { Text("Front") }, onClick = { view(0f, 0f) })
                DropdownMenuItem(text = { Text("Right") }, onClick = { view(90f, 0f) })
                DropdownMenuItem(text = { Text("Top") }, onClick = { view(0f, 89.9f) })
                DropdownMenuItem(text = { Text("Three quarter") }, onClick = { view(35f, 25f) })
                DropdownMenuItem(
                    text = { Text(if (state.camera.orthographic) "Use perspective" else "Use orthographic") },
                    onClick = {
                        menu = false
                        c?.setCamera(c.camera.copy(orthographic = !c.camera.orthographic))
                    },
                )
            }
        }
    }
}

@Composable
private fun Stats(state: WorkspaceState, modifier: Modifier) {
    val triangles = state.scene.objects.filter { it.visible }.sumOf { it.mesh.triangleCount }
    Text(
        "${state.selected?.name ?: "No selection"} · $triangles tris",
        modifier.glass(8.dp).padding(horizontal = 10.dp, vertical = 6.dp),
        color = Palette.Muted,
        style = MaterialTheme.typography.bodySmall,
        maxLines = 1,
    )
}

internal fun iconFor(type: PrimitiveType) = when (type) {
    PrimitiveType.CUBE -> Icons.Cube
    PrimitiveType.SPHERE -> Icons.Sphere
    PrimitiveType.CYLINDER -> Icons.Cylinder
    PrimitiveType.CONE -> Icons.Cone
    PrimitiveType.PLANE -> Icons.Plane
    PrimitiveType.TORUS -> Icons.Torus
    PrimitiveType.ICOSPHERE -> Icons.Icosphere
    PrimitiveType.CAPSULE -> Icons.Capsule
}
