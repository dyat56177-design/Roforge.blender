package com.roboforge.scene

import com.roboforge.math.Mat4
import com.roboforge.math.Ray
import com.roboforge.math.Vec3
import com.roboforge.mesh.Bounds
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

data class ScreenPoint(val x: Float, val y: Float)

data class OrbitCamera(
    val target: Vec3 = Vec3.ZERO,
    val yaw: Float = 35f,
    val pitch: Float = 25f,
    val distance: Float = 12f,
    val orthographic: Boolean = false,
    val fov: Float = 45f,
) {
    /** Unit vector from the target towards the eye. */
    val backward: Vec3
        get() {
            val y = Math.toRadians(yaw.toDouble())
            val p = Math.toRadians(pitch.toDouble())
            return Vec3((cos(p) * sin(y)).toFloat(), sin(p).toFloat(), (cos(p) * cos(y)).toFloat())
        }

    val eye: Vec3 get() = target + backward * distance
    val right: Vec3 get() = (Vec3.Y cross backward).normalized()
    val up: Vec3 get() = (backward cross right).normalized()

    private val tanHalf get() = tan(Math.toRadians(fov / 2.0)).toFloat()

    fun view(): Mat4 = Mat4.lookAt(eye, target, Vec3.Y)

    fun projection(aspect: Float): Mat4 {
        val near = maxOf(distance * 0.01f, 0.01f)
        val far = distance * 10f + 1000f
        return if (orthographic) Mat4.orthographic(distance * tanHalf, aspect, -far, far)
        else Mat4.perspective(fov, aspect, near, far)
    }

    fun ray(x: Float, y: Float, width: Float, height: Float): Ray {
        val nx = (2f * x / width - 1f) * (width / height) * tanHalf
        val ny = (1f - 2f * y / height) * tanHalf
        val forward = -backward
        return if (orthographic) {
            Ray(eye + right * (nx * distance) + up * (ny * distance) - forward * 2000f, forward)
        } else {
            Ray(eye, (forward + right * nx + up * ny).normalized())
        }
    }

    /** Screen position of a world point, or null if it is behind the camera. */
    fun project(point: Vec3, width: Float, height: Float): ScreenPoint? {
        val clip = (projection(width / height) * view()).apply4(point)
        if (clip[3] <= 1e-6f) return null
        return ScreenPoint((clip[0] / clip[3] + 1f) * width / 2f, (1f - clip[1] / clip[3]) * height / 2f)
    }

    /** World units covered by one pixel at the depth of [point]. */
    fun unitsPerPixel(point: Vec3, height: Float): Float {
        val depth = if (orthographic) distance else maxOf((point - eye) dot -backward, distance * 0.05f)
        return 2f * depth * tanHalf / height
    }

    fun orbit(dx: Float, dy: Float) = copy(
        yaw = (yaw - dx * 0.35f) % 360f,
        pitch = (pitch + dy * 0.35f).coerceIn(-89.9f, 89.9f),
    )

    fun pan(dx: Float, dy: Float, height: Float): OrbitCamera {
        val k = unitsPerPixel(target, height)
        return copy(target = target - right * (dx * k) + up * (dy * k))
    }

    fun zoom(factor: Float) =
        if (factor > 0f && factor.isFinite()) copy(distance = (distance / factor).coerceIn(0.2f, 4000f)) else this

    /** Centres the view on [bounds] without changing the viewing direction. */
    fun frame(bounds: Bounds) = copy(
        target = bounds.center,
        distance = (maxOf(bounds.radius, 0.5f) / sin(Math.toRadians(fov / 2.0)).toFloat() * 1.3f).coerceIn(0.2f, 4000f),
    )
}
