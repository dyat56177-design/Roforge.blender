package com.roboforge.app.ui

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.roboforge.app.AppViewModel
import com.roboforge.app.WorkspaceState
import com.roboforge.math.Vec3
import com.roboforge.mesh.MeshReport
import com.roboforge.mesh.PrimitiveSpec
import com.roboforge.mesh.PrimitiveType
import com.roboforge.scene.SceneObject
import com.roboforge.scene.Transform
import com.roboforge.scene.worldBounds
import java.util.Locale

private val Swatches = listOf(
    0xA9AFBC, 0xF2F3F5, 0x2B2F38, 0xE5484D, 0xF5A623, 0xF5D90A,
    0x46A758, 0x22D3EE, 0x3E63DD, 0x8B5CF6, 0xD6409F, 0x8D6E63,
)

private val AxisColors = listOf(Color(0xFFF56075), Color(0xFF6BD97A), Color(0xFF65A0FF))

@Composable
fun AddPanel(onAdd: (PrimitiveType) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        SectionTitle("Add primitive")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimitiveType.values().toList().chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { Chip(it.label, false, { onAdd(it) }, Modifier.weight(1f), iconFor(it)) }
                }
            }
        }
    }
}

@Composable
fun HierarchyPanel(vm: AppViewModel, state: WorkspaceState) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        item { SectionTitle("Objects (${state.scene.objects.size})", Modifier.padding(start = 6.dp)) }
        items(state.scene.objects, key = { it.id }) { o ->
            val selected = o.id == state.selectedId
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) Palette.Violet.copy(alpha = 0.35f) else Color.Transparent)
                    .clickable { vm.edit { select(o.id) } }
                    .padding(start = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(o.primitive?.let { iconFor(it.type) } ?: Icons.Cube, null, Modifier.size(18.dp), tint = Palette.Cyan)
                Text(o.name, Modifier.weight(1f).padding(horizontal = 10.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                ToolButton(
                    if (o.visible) Icons.Eye else Icons.EyeOff,
                    if (o.visible) "Hide ${o.name}" else "Show ${o.name}",
                    { vm.edit { toggleVisible(o.id) } },
                )
            }
        }
    }
}

@Composable
fun PropertiesPanel(vm: AppViewModel, state: WorkspaceState) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        val o = state.selected
        if (o == null) SceneProperties(vm, state) else key(o.id) { ObjectProperties(vm, state, o) }
    }
}

@Composable
private fun SceneProperties(vm: AppViewModel, state: WorkspaceState) {
    Text("Nothing selected. Tap an object to edit it.", color = Palette.Muted)
    SectionTitle("Snap increments")
    val snap = state.snap
    NumberRow("Move", snap.move, 0.25f, { vm.setSnap(snap.copy(move = it.coerceIn(0.01f, 100f))) })
    NumberRow("Rotate", snap.rotate, 5f, { vm.setSnap(snap.copy(rotate = it.coerceIn(1f, 180f))) })
    NumberRow("Scale", snap.scale, 0.05f, { vm.setSnap(snap.copy(scale = it.coerceIn(0.01f, 10f))) })
    SectionTitle("Lighting")
    val light = state.lighting
    LightSlider("Direction", light.azimuth, -180f..180f) { vm.setLighting(light.copy(azimuth = it)) }
    LightSlider("Height", light.elevation, 0f..90f) { vm.setLighting(light.copy(elevation = it)) }
    LightSlider("Strength", light.intensity, 0f..1.5f) { vm.setLighting(light.copy(intensity = it)) }
    LightSlider("Ambient", light.ambient, 0f..1f) { vm.setLighting(light.copy(ambient = it)) }
}

@Composable
private fun LightSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Text(label, style = MaterialTheme.typography.bodySmall)
    Slider(value, onChange, valueRange = range)
}

@Composable
private fun ObjectProperties(vm: AppViewModel, state: WorkspaceState, o: SceneObject) {
    var renaming by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(o.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1)
        Chip("Rename", false, { renaming = true })
    }
    if (renaming) {
        NameDialog("Rename object", o.name, "Rename", { renaming = false }) {
            renaming = false
            vm.edit { rename(it) }
        }
    }
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip("Duplicate", false, { vm.edit { duplicate() } }, Modifier.weight(1f), Icons.Copy)
        Chip("Delete", false, { vm.edit { delete() } }, Modifier.weight(1f), Icons.Trash)
    }

    val t = o.transform
    fun apply(next: Transform) = vm.edit { setTransform(next) }
    VectorRows("Position (studs)", t.position, if (state.snap.enabled) state.snap.move else 0.5f) { apply(t.copy(position = it)) }
    VectorRows("Rotation (degrees)", t.rotation, if (state.snap.enabled) state.snap.rotate else 15f) { apply(t.copy(rotation = it)) }
    VectorRows("Scale", t.scale, if (state.snap.enabled) state.snap.scale else 0.1f) { apply(t.copy(scale = it)) }

    o.primitive?.let { PrimitiveRows(vm, it) }

    SectionTitle("Color")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Swatches.chunked(6).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { color ->
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF000000 or color.toLong()))
                            .border(if (o.color == color) 3.dp else 1.dp, if (o.color == color) Palette.Cyan else Palette.Line, CircleShape)
                            .clickable(onClickLabel = "Set color") { vm.edit { setColor(color) } },
                    )
                }
            }
        }
    }

    SectionTitle("Shading")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip("Flat", o.smoothAngle <= 0f, { vm.edit { setSmooth(false) } }, Modifier.weight(1f))
        Chip("Smooth", o.smoothAngle > 0f, { vm.edit { setSmooth(true) } }, Modifier.weight(1f))
    }

    SectionTitle("Pivot")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip("To center", false, { vm.edit { pivotToCenter() } }, Modifier.weight(1f))
        Chip("To base", false, { vm.edit { pivotToBase() } }, Modifier.weight(1f))
    }

    SectionTitle("Geometry")
    val report = remember(o.mesh) { MeshReport.of(o.mesh) }
    val size = remember(o.mesh, o.transform) { o.worldBounds().size }
    Text(
        String.format(
            Locale.ROOT, "Size %.2f × %.2f × %.2f studs\n%d vertices · %d edges\n%d faces · %d triangles\n%s",
            size.x, size.y, size.z, report.vertices, report.edges, report.faces, report.triangles,
            if (report.isWatertight) "Closed surface" else "Open surface",
        ),
        color = Palette.Muted,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun VectorRows(title: String, v: Vec3, step: Float, onChange: (Vec3) -> Unit) {
    SectionTitle(title)
    NumberRow("X", v.x, step, { onChange(v.copy(x = it)) }, AxisColors[0])
    NumberRow("Y", v.y, step, { onChange(v.copy(y = it)) }, AxisColors[1])
    NumberRow("Z", v.z, step, { onChange(v.copy(z = it)) }, AxisColors[2])
}

@Composable
private fun PrimitiveRows(vm: AppViewModel, spec: PrimitiveSpec) {
    SectionTitle("${spec.type.label} parameters")
    fun apply(next: PrimitiveSpec) = vm.edit { setPrimitive(next) }

    @Composable
    fun sizeRow(label: String, value: Float, set: (Float) -> PrimitiveSpec) =
        NumberRow(label, value, 0.25f, { apply(set(it)) })

    @Composable
    fun countRow(label: String, value: Int, set: (Int) -> PrimitiveSpec) =
        NumberRow(label, value.toFloat(), 1f, { apply(set(it.toInt())) })

    val round = spec.type != PrimitiveType.CUBE && spec.type != PrimitiveType.PLANE
    sizeRow(if (round) "Diameter" else "Width", spec.width) { spec.copy(width = it) }
    when (spec.type) {
        PrimitiveType.CUBE -> {
            sizeRow("Height", spec.height) { spec.copy(height = it) }
            sizeRow("Depth", spec.depth) { spec.copy(depth = it) }
        }
        PrimitiveType.PLANE -> {
            sizeRow("Depth", spec.depth) { spec.copy(depth = it) }
            countRow("Divisions", spec.segments) { spec.copy(segments = it) }
        }
        PrimitiveType.SPHERE -> {
            countRow("Segments", spec.segments) { spec.copy(segments = it) }
            countRow("Rings", spec.rings) { spec.copy(rings = it) }
        }
        PrimitiveType.CYLINDER, PrimitiveType.CONE -> {
            sizeRow("Height", spec.height) { spec.copy(height = it) }
            countRow("Segments", spec.segments) { spec.copy(segments = it) }
        }
        PrimitiveType.TORUS -> {
            sizeRow("Tube", spec.height) { spec.copy(height = it) }
            countRow("Segments", spec.segments) { spec.copy(segments = it) }
            countRow("Sides", spec.rings) { spec.copy(rings = it) }
        }
        PrimitiveType.ICOSPHERE -> countRow("Detail", spec.segments) { spec.copy(segments = it) }
        PrimitiveType.CAPSULE -> {
            sizeRow("Height", spec.height) { spec.copy(height = it) }
            countRow("Segments", spec.segments) { spec.copy(segments = it) }
            countRow("Cap rings", spec.rings) { spec.copy(rings = it) }
        }
    }
}
