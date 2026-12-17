package com.roboforge.editor

import com.roboforge.math.Vec3
import com.roboforge.mesh.PrimitiveType
import com.roboforge.scene.OrbitCamera
import com.roboforge.scene.Transform
import com.roboforge.scene.worldBounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorTest {
    @Test fun undoRedoRestoresScene() {
        val e = Editor()
        e.add(PrimitiveType.CUBE)
        e.duplicate()
        assertEquals(listOf("Cube", "Cube.001"), e.scene.objects.map { it.name })
        e.delete()
        assertEquals(1, e.scene.objects.size)
        e.undo()
        assertEquals("Cube.001", e.selected?.name)
        e.undo(); e.undo()
        assertTrue(e.scene.objects.isEmpty())
        assertFalse(e.canUndo)
        e.redo()
        assertEquals(1, e.scene.objects.size)
        e.add(PrimitiveType.CONE)
        assertFalse(e.canRedo)
    }

    @Test fun gestureIsOneUndoStep() {
        val e = Editor()
        e.add(PrimitiveType.CUBE)
        e.beginGesture("Move")
        repeat(20) { e.updateGesture(Transform(position = Vec3(it.toFloat()))) }
        e.endGesture()
        assertEquals(19f, e.selected!!.transform.position.x)
        e.undo()
        assertEquals(0f, e.selected!!.transform.position.x)
    }

    @Test fun cancelledGestureLeavesNoTrace() {
        val e = Editor()
        e.add(PrimitiveType.CUBE)
        val before = e.scene
        e.beginGesture("Move")
        e.updateGesture(Transform(position = Vec3(5f)))
        e.cancelGesture()
        assertEquals(before, e.scene)
        e.undo()
        assertTrue(e.scene.objects.isEmpty())
    }

    @Test fun primitiveParametersRebuildMesh() {
        val e = Editor()
        e.add(PrimitiveType.SPHERE)
        val before = e.selected!!.mesh.triangleCount
        e.setPrimitive(e.selected!!.primitive!!.copy(segments = 8, rings = 4))
        assertNotEquals(before, e.selected!!.mesh.triangleCount)
        e.undo()
        assertEquals(before, e.selected!!.mesh.triangleCount)
    }

    @Test fun movingPivotKeepsGeometryInPlace() {
        val e = Editor()
        e.add(PrimitiveType.CUBE)
        e.setTransform(Transform(Vec3(1f, 2f, 3f), Vec3(20f, 30f, 40f), Vec3(2f, 1f, 0.5f)))
        val before = e.selected!!.worldBounds()
        e.pivotToBase()
        val after = e.selected!!.worldBounds()
        assertEquals(before.center.x, after.center.x, 1e-4f)
        assertEquals(before.center.y, after.center.y, 1e-4f)
        assertEquals(before.center.z, after.center.z, 1e-4f)
        assertNotEquals(Vec3(1f, 2f, 3f), e.selected!!.transform.position)
        assertNull(e.selected!!.primitive)
    }

    @Test fun zeroAndInvalidScaleAreSanitized() {
        val e = Editor()
        e.add(PrimitiveType.CUBE)
        e.setTransform(Transform(scale = Vec3(0f, Float.NaN, -0f)))
        assertTrue(e.selected!!.transform.matrix().inverted() != null)
    }

    @Test fun historyIsLimited() {
        val e = Editor(historyLimit = 3)
        repeat(10) { e.add(PrimitiveType.CUBE) }
        repeat(10) { e.undo() }
        assertEquals(7, e.scene.objects.size)
    }

    // --- gizmo and gestures ---

    private val view = Viewport(1000f, 1000f, 2f)

    private fun controller(mode: ToolMode): ViewportController {
        val e = Editor()
        e.add(PrimitiveType.CUBE)
        return ViewportController(e, OrbitCamera(yaw = 0f, pitch = 0f)).also {
            it.viewport = view
            it.update(mode = mode)
        }
    }

    private fun drag(c: ViewportController, x0: Float, y0: Float, x1: Float, y1: Float) {
        val g = GestureInterpreter(c, 10f)
        g.down(x0, y0)
        g.move(listOf(Pointer(x1, y1)))
        g.move(listOf(Pointer(x1, y1)))
        g.up()
    }

    @Test fun dragXArrowMovesOnlyAlongX() {
        val c = controller(ToolMode.MOVE)
        drag(c, 620f, 500f, 720f, 530f)
        val p = c.editor.selected!!.transform.position
        assertTrue("moved right, was $p", p.x > 0.5f)
        assertEquals(0f, p.y, 1e-5f)
        assertEquals(0f, p.z, 1e-5f)
        c.editor.undo()
        assertEquals(0f, c.editor.selected!!.transform.position.x)
    }

    @Test fun snappedMoveUsesIncrement() {
        val c = controller(ToolMode.MOVE)
        c.update(snap = Snap(enabled = true, move = 1f))
        drag(c, 620f, 500f, 733f, 500f)
        val x = c.editor.selected!!.transform.position.x
        assertTrue(x >= 1f)
        assertEquals(0f, x % 1f, 1e-5f)
    }

    @Test fun centreHandleScalesUniformly() {
        val c = controller(ToolMode.SCALE)
        drag(c, 500f, 500f, 650f, 500f)
        val s = c.editor.selected!!.transform.scale
        assertEquals(1.5f, s.x, 1e-4f)
        assertEquals(s.x, s.y, 0f)
        assertEquals(s.x, s.z, 0f)
    }

    @Test fun rotateRingFacingCameraTurnsCounterClockwise() {
        val c = controller(ToolMode.ROTATE)
        // Looking down -Z: the Z ring is a circle of radius 180 px. Drag its right side to the top.
        val r = 180f * 0.7071f
        drag(c, 500f + r, 500f - r, 500f - r, 500f - r)
        val t = c.editor.selected!!.transform
        assertEquals(90f, t.rotation.z, 0.5f)
        assertEquals(0f, t.rotation.x, 1e-3f)
    }

    @Test fun tapSelectsAndDeselects() {
        val c = controller(ToolMode.SELECT)
        drag(c, 20f, 20f, 21f, 20f)
        assertNull(c.editor.selectedId)
        drag(c, 500f, 500f, 500f, 500f)
        assertEquals("Cube", c.editor.selected?.name)
    }

    @Test fun jitterOnAHandleIsATapNotAMove() {
        val c = controller(ToolMode.MOVE)
        drag(c, 620f, 500f, 624f, 502f)
        assertEquals(0f, c.editor.scene.objects.single().transform.position.x)
        c.editor.undo()
        assertTrue("only the add step is in history", c.editor.scene.objects.isEmpty())
    }

    @Test fun dragOnEmptySpaceOrbits() {
        val c = controller(ToolMode.SELECT)
        drag(c, 20f, 20f, 200f, 20f)
        val g = GestureInterpreter(c, 10f)
        g.down(20f, 20f)
        g.move(listOf(Pointer(100f, 20f)))
        g.move(listOf(Pointer(200f, 20f)))
        g.up()
        assertNotEquals(0f, c.camera.yaw)
        assertEquals("Cube", c.editor.selected?.name)
    }

    @Test fun secondFingerCancelsGizmoDragAndPinchZooms() {
        val c = controller(ToolMode.MOVE)
        val start = c.camera.distance
        val g = GestureInterpreter(c, 10f)
        g.down(620f, 500f)
        g.move(listOf(Pointer(700f, 500f)))
        g.pointersChanged(listOf(Pointer(400f, 500f), Pointer(600f, 500f)))
        g.move(listOf(Pointer(300f, 500f), Pointer(700f, 500f)))
        g.pointersChanged(listOf(Pointer(300f, 500f)))
        g.up()
        assertEquals(0f, c.editor.selected!!.transform.position.x)
        assertEquals(start / 2f, c.camera.distance, 1e-3f)
        assertEquals("Cube", c.editor.selected?.name)
    }
}
