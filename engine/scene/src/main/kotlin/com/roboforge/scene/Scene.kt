package com.roboforge.scene

import com.roboforge.math.Mat4
import com.roboforge.math.Ray
import com.roboforge.math.Vec3
import com.roboforge.mesh.Mesh
import com.roboforge.mesh.PrimitiveSpec
import com.roboforge.mesh.PrimitiveType
import com.roboforge.mesh.Primitives
import kotlin.math.abs

private const val MIN_SCALE = 0.001f

data class Transform(
    val position: Vec3 = Vec3.ZERO,
    /** Degrees, see [Mat4.euler]. */
    val rotation: Vec3 = Vec3.ZERO,
    val scale: Vec3 = Vec3.ONE,
) {
    fun matrix(): Mat4 = Mat4.translation(position) * Mat4.euler(rotation) * Mat4.scaling(scale)

    /** Replaces non-finite values and keeps scale away from zero so the matrix stays invertible. */
    fun sanitized(): Transform {
        fun f(v: Float, fallback: Float) = if (v.isFinite()) v.coerceIn(-100000f, 100000f) else fallback
        fun s(v: Float): Float {
            val x = f(v, 1f)
            return if (abs(x) >= MIN_SCALE) x else if (x < 0f) -MIN_SCALE else MIN_SCALE
        }
        return Transform(
            Vec3(f(position.x, 0f), f(position.y, 0f), f(position.z, 0f)),
            Vec3(f(rotation.x, 0f), f(rotation.y, 0f), f(rotation.z, 0f)),
            Vec3(s(scale.x), s(scale.y), s(scale.z)),
        )
    }
}

data class SceneObject(
    val id: String,
    val name: String,
    val mesh: Mesh,
    val transform: Transform = Transform(),
    /** 0xRRGGBB */
    val color: Int = 0xA9AFBC,
    val visible: Boolean = true,
    /** Present while the mesh is still an unedited primitive, so its parameters can be changed. */
    val primitive: PrimitiveSpec? = null,
    val smoothAngle: Float = 45f,
) {
    companion object {
        fun primitive(id: String, name: String, type: PrimitiveType): SceneObject {
            val spec = PrimitiveSpec.default(type)
            val angle = if (type == PrimitiveType.CUBE || type == PrimitiveType.ICOSPHERE) 0f else 50f
            return SceneObject(id, name, Primitives.build(spec), primitive = spec, smoothAngle = angle)
        }
    }
}

data class Scene(val objects: List<SceneObject> = emptyList()) {
    fun find(id: String?) = objects.firstOrNull { it.id == id }

    /** "Cube", then "Cube.001", "Cube.002", ... */
    fun uniqueName(wanted: String, exceptId: String? = null): String {
        val used = objects.filter { it.id != exceptId }.map { it.name }.toSet()
        if (wanted !in used) return wanted
        val stem = wanted.replace(Regex("\\.\\d{3}$"), "")
        var n = 1
        while (true) {
            val candidate = "$stem.${n.toString().padStart(3, '0')}"
            if (candidate !in used) return candidate
            n++
        }
    }

    /** The nearest visible object hit by a world-space ray. */
    fun pick(ray: Ray): SceneObject? {
        var best: SceneObject? = null
        var bestT = Float.MAX_VALUE
        for (o in objects) {
            if (!o.visible) continue
            val inverse = o.transform.matrix().inverted() ?: continue
            // The direction is deliberately not normalised: hit distances then stay in world-ray units.
            val local = Ray(inverse.point(ray.origin), inverse.direction(ray.direction))
            val t = o.mesh.raycast(local) ?: continue
            if (t < bestT) {
                best = o
                bestT = t
            }
        }
        return best
    }
}
