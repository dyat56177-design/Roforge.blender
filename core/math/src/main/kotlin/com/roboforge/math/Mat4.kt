package com.roboforge.math

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

private const val DEG = (Math.PI / 180.0).toFloat()

/** 4x4 matrix stored column-major, the layout OpenGL expects. */
class Mat4(val values: FloatArray) {
    operator fun get(row: Int, column: Int) = values[column * 4 + row]

    operator fun times(o: Mat4): Mat4 {
        val r = FloatArray(16)
        for (column in 0..3) for (row in 0..3) {
            var sum = 0f
            for (k in 0..3) sum += this[row, k] * o[k, column]
            r[column * 4 + row] = sum
        }
        return Mat4(r)
    }

    /** Returns x, y, z, w of this matrix applied to the point. */
    fun apply4(p: Vec3): FloatArray = FloatArray(4) { row ->
        this[row, 0] * p.x + this[row, 1] * p.y + this[row, 2] * p.z + this[row, 3]
    }

    fun point(p: Vec3): Vec3 {
        val r = apply4(p)
        return if (abs(r[3] - 1f) < 1e-6f || abs(r[3]) < 1e-12f) Vec3(r[0], r[1], r[2])
        else Vec3(r[0] / r[3], r[1] / r[3], r[2] / r[3])
    }

    fun direction(d: Vec3) = Vec3(
        this[0, 0] * d.x + this[0, 1] * d.y + this[0, 2] * d.z,
        this[1, 0] * d.x + this[1, 1] * d.y + this[1, 2] * d.z,
        this[2, 0] * d.x + this[2, 1] * d.y + this[2, 2] * d.z,
    )

    fun transposed() = Mat4(FloatArray(16) { this[it / 4, it % 4] })

    /** General inverse by Gauss-Jordan elimination. Returns null for a singular matrix. */
    fun inverted(): Mat4? {
        val a = Array(4) { r -> DoubleArray(8) { c -> if (c < 4) this[r, c].toDouble() else if (c - 4 == r) 1.0 else 0.0 } }
        for (col in 0..3) {
            var pivot = col
            for (r in col + 1..3) if (abs(a[r][col]) > abs(a[pivot][col])) pivot = r
            if (abs(a[pivot][col]) < 1e-12) return null
            val t = a[col]; a[col] = a[pivot]; a[pivot] = t
            val d = a[col][col]
            for (c in 0..7) a[col][c] /= d
            for (r in 0..3) if (r != col) {
                val f = a[r][col]
                for (c in 0..7) a[r][c] -= f * a[col][c]
            }
        }
        return Mat4(FloatArray(16) { a[it % 4][it / 4 + 4].toFloat() })
    }

    companion object {
        /** Builds a matrix from values written row by row. */
        fun rows(vararg v: Float) = Mat4(FloatArray(16) { v[(it % 4) * 4 + it / 4] })

        fun identity() = scaling(Vec3.ONE)

        fun scaling(s: Vec3) = rows(s.x, 0f, 0f, 0f, 0f, s.y, 0f, 0f, 0f, 0f, s.z, 0f, 0f, 0f, 0f, 1f)

        fun translation(t: Vec3) = rows(1f, 0f, 0f, t.x, 0f, 1f, 0f, t.y, 0f, 0f, 1f, t.z, 0f, 0f, 0f, 1f)

        fun axisAngle(axis: Vec3, degrees: Float): Mat4 {
            val a = axis.normalized()
            val c = cos(degrees * DEG)
            val s = sin(degrees * DEG)
            val t = 1f - c
            return rows(
                t * a.x * a.x + c, t * a.x * a.y - s * a.z, t * a.x * a.z + s * a.y, 0f,
                t * a.x * a.y + s * a.z, t * a.y * a.y + c, t * a.y * a.z - s * a.x, 0f,
                t * a.x * a.z - s * a.y, t * a.y * a.z + s * a.x, t * a.z * a.z + c, 0f,
                0f, 0f, 0f, 1f,
            )
        }

        /** Euler angles in degrees, applied Z then X then Y (the order of Roblox "Orientation"). */
        fun euler(degrees: Vec3) =
            axisAngle(Vec3.Y, degrees.y) * axisAngle(Vec3.X, degrees.x) * axisAngle(Vec3.Z, degrees.z)

        /** Inverse of [euler] for a pure rotation matrix. */
        fun toEuler(m: Mat4): Vec3 {
            val sinX = (-m[1, 2]).coerceIn(-1f, 1f)
            val x = asin(sinX)
            val y: Float
            val z: Float
            if (abs(sinX) < 0.99999f) {
                y = atan2(m[0, 2], m[2, 2])
                z = atan2(m[1, 0], m[1, 1])
            } else {
                y = atan2(-m[2, 0], m[0, 0])
                z = 0f
            }
            return Vec3(x / DEG, y / DEG, z / DEG)
        }

        fun lookAt(eye: Vec3, target: Vec3, up: Vec3): Mat4 {
            val f = (target - eye).normalized()
            val s = (f cross up).normalized()
            val u = s cross f
            return rows(
                s.x, s.y, s.z, -(s dot eye),
                u.x, u.y, u.z, -(u dot eye),
                -f.x, -f.y, -f.z, f dot eye,
                0f, 0f, 0f, 1f,
            )
        }

        fun perspective(fovYDegrees: Float, aspect: Float, near: Float, far: Float): Mat4 {
            val f = 1f / tan(fovYDegrees * DEG / 2f)
            return rows(
                f / aspect, 0f, 0f, 0f,
                0f, f, 0f, 0f,
                0f, 0f, (far + near) / (near - far), 2f * far * near / (near - far),
                0f, 0f, -1f, 0f,
            )
        }

        fun orthographic(halfHeight: Float, aspect: Float, near: Float, far: Float): Mat4 = rows(
            1f / (halfHeight * aspect), 0f, 0f, 0f,
            0f, 1f / halfHeight, 0f, 0f,
            0f, 0f, -2f / (far - near), -(far + near) / (far - near),
            0f, 0f, 0f, 1f,
        )
    }
}
