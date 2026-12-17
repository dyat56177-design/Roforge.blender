package com.roboforge.editor

import com.roboforge.math.Mat4
import com.roboforge.math.Ray
import com.roboforge.math.Vec3
import com.roboforge.scene.OrbitCamera
import com.roboforge.scene.ScreenPoint
import com.roboforge.scene.Transform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.round
import kotlin.math.sin

enum class ToolMode { SELECT, MOVE, ROTATE, SCALE }
enum class Space { GLOBAL, LOCAL }

/** ALL is the centre handle: free move on the view plane, or uniform scale. */
enum class Axis { X, Y, Z, ALL }

data class Snap(val enabled: Boolean = false, val move: Float = 0.5f, val rotate: Float = 15f, val scale: Float = 0.1f)

data class Viewport(val width: Float, val height: Float, val density: Float)

object Gizmo {
    private const val LENGTH_DP = 90f
    private const val TOUCH_DP = 24f

    /** World direction of a handle. Scale always works along the object's own axes. */
    fun axisDirection(axis: Axis, mode: ToolMode, space: Space, transform: Transform): Vec3 {
        val unit = when (axis) {
            Axis.X -> Vec3.X
            Axis.Y -> Vec3.Y
            Axis.Z -> Vec3.Z
            Axis.ALL -> Vec3.ZERO
        }
        return if (space == Space.LOCAL || mode == ToolMode.SCALE) Mat4.euler(transform.rotation).direction(unit)
        else unit
    }

    /** Handle length in world units, so the gizmo has a constant size on screen. */
    fun length(camera: OrbitCamera, position: Vec3, view: Viewport) =
        LENGTH_DP * view.density * camera.unitsPerPixel(position, view.height)

    fun hitTest(
        x: Float, y: Float, mode: ToolMode, space: Space, transform: Transform,
        camera: OrbitCamera, view: Viewport,
    ): Axis? {
        if (mode == ToolMode.SELECT) return null
        val origin = transform.position
        val center = camera.project(origin, view.width, view.height) ?: return null
        val limit = TOUCH_DP * view.density
        if (mode != ToolMode.ROTATE && hypot(x - center.x, y - center.y) < limit * 0.75f) return Axis.ALL
        val len = length(camera, origin, view)
        var best: Axis? = null
        var bestDistance = limit
        for (axis in listOf(Axis.X, Axis.Y, Axis.Z)) {
            val dir = axisDirection(axis, mode, space, transform)
            val points = if (mode == ToolMode.ROTATE) ring(origin, dir, len)
            else listOf(origin + dir * (len * 0.2f), origin + dir * (len * 1.1f))
            val screen = points.map { camera.project(it, view.width, view.height) }
            for (i in 0 until screen.size - 1) {
                val d = distance(x, y, screen[i] ?: continue, screen[i + 1] ?: continue)
                if (d < bestDistance) {
                    bestDistance = d
                    best = axis
                }
            }
        }
        return best
    }

    private fun ring(center: Vec3, normal: Vec3, radius: Float): List<Vec3> {
        val helper = if (abs(normal.y) < 0.9f) Vec3.Y else Vec3.X
        val u = (normal cross helper).normalized()
        val v = (normal cross u).normalized()
        return (0..48).map {
            val a = (2.0 * PI * it / 48).toFloat()
            center + (u * cos(a) + v * sin(a)) * radius
        }
    }

    private fun distance(x: Float, y: Float, a: ScreenPoint, b: ScreenPoint): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val l = dx * dx + dy * dy
        val t = if (l < 1e-6f) 0f else (((x - a.x) * dx + (y - a.y) * dy) / l).coerceIn(0f, 1f)
        return hypot(x - a.x - dx * t, y - a.y - dy * t)
    }
}

/** One drag on a gizmo handle. Every update is computed from the starting transform, so it never drifts. */
class GizmoDrag(
    private val mode: ToolMode,
    private val axis: Axis,
    space: Space,
    private val start: Transform,
    private val camera: OrbitCamera,
    private val view: Viewport,
    private val snap: Snap,
    private val startX: Float,
    private val startY: Float,
) {
    private val direction = Gizmo.axisDirection(axis, mode, space, start)
    private val origin = start.position

    private fun ray(x: Float, y: Float) = camera.ray(x, y, view.width, view.height)

    fun update(x: Float, y: Float): Transform = when (mode) {
        ToolMode.MOVE -> if (axis == Axis.ALL) movePlane(x, y) else moveAxis(x, y)
        ToolMode.ROTATE -> rotate(x, y)
        ToolMode.SCALE -> scale(x, y)
        ToolMode.SELECT -> start
    }

    private fun snapped(v: Float, step: Float) = if (snap.enabled && step > 0f) round(v / step) * step else v

    /** Parameter along the handle axis of the point closest to the pointer ray. */
    private fun axisParameter(r: Ray): Float? {
        val w = origin - r.origin
        val b = direction dot r.direction
        val c = r.direction dot r.direction
        val e = direction dot w
        val f = r.direction dot w
        val denominator = c - b * b
        return if (denominator < 1e-4f) null else (b * f - c * e) / denominator
    }

    private fun planeHit(r: Ray, normal: Vec3): Vec3? {
        val d = r.direction dot normal
        if (abs(d) < 1e-4f) return null
        val t = ((origin - r.origin) dot normal) / d
        return if (t > 0f) r.at(t) else null
    }

    private fun moveAxis(x: Float, y: Float): Transform {
        val a = axisParameter(ray(startX, startY)) ?: return start
        val b = axisParameter(ray(x, y)) ?: return start
        return start.copy(position = origin + direction * snapped(b - a, snap.move))
    }

    private fun movePlane(x: Float, y: Float): Transform {
        val normal = camera.backward
        val a = planeHit(ray(startX, startY), normal) ?: return start
        val b = planeHit(ray(x, y), normal) ?: return start
        val d = b - a
        return start.copy(position = origin + Vec3(snapped(d.x, snap.move), snapped(d.y, snap.move), snapped(d.z, snap.move)))
    }

    private fun rotate(x: Float, y: Float): Transform {
        val facing = direction dot camera.backward
        var degrees = 0f
        if (abs(facing) > 0.25f) {
            val c = camera.project(origin, view.width, view.height) ?: return start
            val a = atan2(-(startY - c.y), startX - c.x)
            val b = atan2(-(y - c.y), x - c.x)
            var delta = Math.toDegrees((b - a).toDouble()).toFloat()
            while (delta > 180f) delta -= 360f
            while (delta < -180f) delta += 360f
            degrees = if (facing > 0f) delta else -delta
        } else {
            // Ring seen edge-on: drag across the axis instead of circling the centre.
            val p = camera.project(origin, view.width, view.height) ?: return start
            val q = camera.project(origin + direction, view.width, view.height) ?: return start
            val ax = q.x - p.x
            val ay = q.y - p.y
            val l = hypot(ax, ay)
            if (l > 1e-4f) degrees = ((x - startX) * -ay + (y - startY) * ax) / l / view.density * 0.8f
        }
        degrees = snapped(degrees, snap.rotate)
        if (degrees == 0f) return start
        return start.copy(rotation = Mat4.toEuler(Mat4.axisAngle(direction, degrees) * Mat4.euler(start.rotation)))
    }

    private fun scale(x: Float, y: Float): Transform {
        val factor = if (axis == Axis.ALL) {
            1f + ((x - startX) - (y - startY)) / (150f * view.density)
        } else {
            val a = axisParameter(ray(startX, startY)) ?: return start
            val b = axisParameter(ray(x, y)) ?: return start
            if (abs(a) < 1e-4f) return start
            b / a
        }.coerceAtLeast(0.01f)
        fun apply(v: Float): Float {
            val s = snapped(v * factor, snap.scale)
            return if (snap.enabled && s == 0f) snap.scale else s
        }
        val s = start.scale
        return start.copy(
            scale = when (axis) {
                Axis.X -> s.copy(x = apply(s.x))
                Axis.Y -> s.copy(y = apply(s.y))
                Axis.Z -> s.copy(z = apply(s.z))
                Axis.ALL -> Vec3(apply(s.x), apply(s.y), apply(s.z))
            },
        )
    }
}
