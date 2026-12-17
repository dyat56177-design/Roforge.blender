package com.roboforge.editor

import com.roboforge.math.Mat4
import com.roboforge.math.Vec3
import com.roboforge.mesh.Mesh
import com.roboforge.mesh.PrimitiveSpec
import com.roboforge.mesh.PrimitiveType
import com.roboforge.mesh.Primitives
import com.roboforge.scene.Scene
import com.roboforge.scene.SceneObject
import com.roboforge.scene.Transform
import java.util.UUID

/**
 * All scene edits go through here so that every change can be undone. Scenes are immutable and share
 * unchanged meshes, so each history entry costs little memory. Not thread safe: use from one thread.
 */
class Editor(initial: Scene = Scene(), private val historyLimit: Int = 100) {

    private data class Entry(val label: String, val scene: Scene, val selectedId: String?)

    var scene: Scene = initial
        private set
    var selectedId: String? = null
        private set

    /** Increases every time the scene changes, including undo and redo. */
    var revision: Long = 0
        private set

    private val undoStack = ArrayDeque<Entry>()
    private val redoStack = ArrayDeque<Entry>()
    private var gesture: Entry? = null

    val selected: SceneObject? get() = scene.find(selectedId)
    val canUndo get() = undoStack.isNotEmpty()
    val canRedo get() = redoStack.isNotEmpty()

    private fun commit(label: String, next: Scene, select: String? = selectedId) {
        endGesture()
        if (next == scene) {
            selectedId = select
            return
        }
        push(Entry(label, scene, selectedId))
        scene = next
        selectedId = select
        revision++
    }

    private fun push(entry: Entry) {
        undoStack.addLast(entry)
        if (undoStack.size > historyLimit) undoStack.removeFirst()
        redoStack.clear()
    }

    private fun replace(o: SceneObject) = Scene(scene.objects.map { if (it.id == o.id) o else it })

    private fun edit(label: String, change: (SceneObject) -> SceneObject) {
        val o = selected ?: return
        commit(label, replace(change(o)))
    }

    private fun newId() = UUID.randomUUID().toString()

    fun select(id: String?) {
        endGesture()
        selectedId = scene.find(id)?.id
    }

    fun add(type: PrimitiveType, position: Vec3 = Vec3.ZERO): SceneObject {
        val o = SceneObject.primitive(newId(), scene.uniqueName(type.label), type)
            .copy(transform = Transform(position = position))
        commit("Add ${type.label}", Scene(scene.objects + o), o.id)
        return o
    }

    fun delete() {
        val o = selected ?: return
        commit("Delete ${o.name}", Scene(scene.objects.filterNot { it.id == o.id }), null)
    }

    fun duplicate() {
        val o = selected ?: return
        val copy = o.copy(
            id = newId(),
            name = scene.uniqueName(o.name),
            transform = o.transform.copy(position = o.transform.position + Vec3(1f, 0f, 1f)),
        )
        commit("Duplicate ${o.name}", Scene(scene.objects + copy), copy.id)
    }

    fun rename(name: String) {
        val clean = name.trim().take(64)
        if (clean.isEmpty()) return
        edit("Rename") { it.copy(name = scene.uniqueName(clean, it.id)) }
    }

    fun setTransform(transform: Transform) = edit("Transform") { it.copy(transform = transform.sanitized()) }

    fun setColor(color: Int) = edit("Color") { it.copy(color = color and 0xFFFFFF) }

    fun toggleVisible(id: String) {
        val o = scene.find(id) ?: return
        commit(if (o.visible) "Hide" else "Show", replace(o.copy(visible = !o.visible)))
    }

    fun setSmooth(smooth: Boolean) = edit("Shading") { it.copy(smoothAngle = if (smooth) 50f else 0f) }

    fun setPrimitive(spec: PrimitiveSpec) = edit("Edit ${spec.type.label}") {
        val current = it.primitive
        val next = spec.clamped()
        if (current == null || current.type != next.type || current == next) it
        else it.copy(mesh = Primitives.build(next), primitive = next)
    }

    /** Moves the pivot to the middle of the geometry without moving the geometry in the world. */
    fun pivotToCenter() = movePivot("Pivot to center") { it.bounds.center }

    /** Moves the pivot to the bottom centre, handy for placing objects on the ground. */
    fun pivotToBase() = movePivot("Pivot to base") { Vec3(it.bounds.center.x, it.bounds.min.y, it.bounds.center.z) }

    private fun movePivot(label: String, pivot: (Mesh) -> Vec3) = edit(label) {
        val offset = pivot(it.mesh)
        if (offset.length < 1e-6f) it else {
            val t = it.transform
            val world = (Mat4.euler(t.rotation) * Mat4.scaling(t.scale)).direction(offset)
            // The mesh no longer matches its primitive parameters (those assume a centred pivot).
            it.copy(
                mesh = it.mesh.translated(-offset),
                primitive = null,
                transform = t.copy(position = t.position + world),
            )
        }
    }

    /** Starts a drag: all following [updateGesture] calls collapse into a single undo step. */
    fun beginGesture(label: String) {
        endGesture()
        if (selected != null) gesture = Entry(label, scene, selectedId)
    }

    fun updateGesture(transform: Transform) {
        if (gesture == null) return
        val o = selected ?: return
        val next = o.copy(transform = transform.sanitized())
        if (next != o) {
            scene = replace(next)
            revision++
        }
    }

    fun endGesture() {
        val start = gesture ?: return
        gesture = null
        if (start.scene != scene) push(start)
    }

    fun cancelGesture() {
        val start = gesture ?: return
        gesture = null
        if (start.scene != scene) {
            scene = start.scene
            revision++
        }
    }

    fun undo() = step(undoStack, redoStack)

    fun redo() = step(redoStack, undoStack)

    private fun step(from: ArrayDeque<Entry>, to: ArrayDeque<Entry>) {
        endGesture()
        val entry = from.removeLastOrNull() ?: return
        to.addLast(Entry(entry.label, scene, selectedId))
        scene = entry.scene
        selectedId = scene.find(entry.selectedId)?.id
        revision++
    }
}
