package com.roboforge.editor

import com.roboforge.scene.OrbitCamera
import com.roboforge.scene.worldBounds
import com.roboforge.math.Vec3
import com.roboforge.mesh.Bounds

/** Connects touch gestures to the camera, picking and the gizmo. */
class ViewportController(
    val editor: Editor,
    camera: OrbitCamera,
    private val onChanged: () -> Unit = {},
) : GestureListener {
    var camera: OrbitCamera = camera
        private set
    var mode = ToolMode.MOVE
        private set
    var space = Space.GLOBAL
        private set
    var snap = Snap()
        private set
    var viewport = Viewport(1f, 1f, 1f)
    private var drag: GizmoDrag? = null

    fun update(mode: ToolMode = this.mode, space: Space = this.space, snap: Snap = this.snap) {
        this.mode = mode
        this.space = space
        this.snap = snap
        onChanged()
    }

    fun setCamera(next: OrbitCamera) {
        camera = next
        onChanged()
    }

    /** Frames the selected object, or everything visible when nothing is selected. */
    fun focus() {
        val targets = editor.selected?.let { listOf(it) } ?: editor.scene.objects.filter { it.visible }
        if (targets.isEmpty()) {
            setCamera(camera.copy(target = Vec3.ZERO, distance = 12f))
            return
        }
        val b = targets.map { it.worldBounds() }
        setCamera(
            camera.frame(
                Bounds(
                    Vec3(b.minOf { it.min.x }, b.minOf { it.min.y }, b.minOf { it.min.z }),
                    Vec3(b.maxOf { it.max.x }, b.maxOf { it.max.y }, b.maxOf { it.max.z }),
                ),
            ),
        )
    }

    override fun beginHandle(x: Float, y: Float): Boolean {
        val o = editor.selected?.takeIf { it.visible } ?: return false
        val axis = Gizmo.hitTest(x, y, mode, space, o.transform, camera, viewport) ?: return false
        editor.beginGesture(mode.name.lowercase().replaceFirstChar { it.uppercase() })
        drag = GizmoDrag(mode, axis, space, o.transform, camera, viewport, snap, x, y)
        return true
    }

    override fun dragHandle(x: Float, y: Float) {
        val d = drag ?: return
        editor.updateGesture(d.update(x, y))
        onChanged()
    }

    override fun endHandle(cancelled: Boolean) {
        if (cancelled) editor.cancelGesture() else editor.endGesture()
        drag = null
        onChanged()
    }

    override fun orbit(dx: Float, dy: Float) = setCamera(camera.orbit(dx / viewport.density, dy / viewport.density))

    override fun pan(dx: Float, dy: Float) = setCamera(camera.pan(dx, dy, viewport.height))

    override fun zoom(factor: Float) = setCamera(camera.zoom(factor))

    override fun tap(x: Float, y: Float) {
        editor.select(editor.scene.pick(camera.ray(x, y, viewport.width, viewport.height))?.id)
        onChanged()
    }
}
