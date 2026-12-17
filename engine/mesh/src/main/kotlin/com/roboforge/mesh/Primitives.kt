package com.roboforge.mesh

import com.roboforge.math.Vec3
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class PrimitiveType(val label: String) {
    CUBE("Cube"), SPHERE("Sphere"), CYLINDER("Cylinder"), CONE("Cone"),
    PLANE("Plane"), TORUS("Torus"), ICOSPHERE("Icosphere"), CAPSULE("Capsule")
}

/**
 * Parameters of a primitive, in Roblox studs. Meaning per type:
 * width = X size or diameter; height = Y size (torus: tube diameter); depth = Z size (cube, plane).
 * segments = divisions around (plane: per side; icosphere: subdivision level); rings = divisions along.
 */
data class PrimitiveSpec(
    val type: PrimitiveType,
    val width: Float,
    val height: Float,
    val depth: Float,
    val segments: Int,
    val rings: Int,
) {
    /** Keeps every parameter in a range that yields a valid mesh of reasonable size. */
    fun clamped(): PrimitiveSpec {
        fun size(v: Float) = if (v.isFinite()) v.coerceIn(0.05f, 2048f) else 1f
        val seg = when (type) {
            PrimitiveType.PLANE -> segments.coerceIn(1, 64)
            PrimitiveType.ICOSPHERE -> segments.coerceIn(0, 4)
            else -> segments.coerceIn(3, 96)
        }
        val ring = when (type) {
            PrimitiveType.SPHERE -> rings.coerceIn(2, 64)
            PrimitiveType.TORUS -> rings.coerceIn(3, 48)
            PrimitiveType.CAPSULE -> rings.coerceIn(2, 32)
            else -> 1
        }
        var h = size(height)
        if (type == PrimitiveType.CAPSULE) h = maxOf(h, size(width))
        if (type == PrimitiveType.TORUS) h = minOf(h, size(width) * 0.95f)
        return copy(width = size(width), height = h, depth = size(depth), segments = seg, rings = ring)
    }

    companion object {
        fun default(type: PrimitiveType) = when (type) {
            PrimitiveType.CUBE -> PrimitiveSpec(type, 2f, 2f, 2f, 3, 1)
            PrimitiveType.SPHERE -> PrimitiveSpec(type, 2f, 2f, 2f, 24, 16)
            PrimitiveType.CYLINDER, PrimitiveType.CONE -> PrimitiveSpec(type, 2f, 2f, 2f, 24, 1)
            PrimitiveType.PLANE -> PrimitiveSpec(type, 4f, 1f, 4f, 1, 1)
            PrimitiveType.TORUS -> PrimitiveSpec(type, 2f, 0.6f, 2f, 32, 12)
            PrimitiveType.ICOSPHERE -> PrimitiveSpec(type, 2f, 2f, 2f, 2, 1)
            PrimitiveType.CAPSULE -> PrimitiveSpec(type, 1.5f, 3f, 1.5f, 24, 6)
        }
    }
}

object Primitives {
    private const val TAU = (2.0 * Math.PI).toFloat()
    private const val HALF_PI = (Math.PI / 2.0).toFloat()

    fun build(spec: PrimitiveSpec): Mesh {
        val s = spec.clamped()
        return when (s.type) {
            PrimitiveType.CUBE -> cube(s.width / 2, s.height / 2, s.depth / 2)
            PrimitiveType.SPHERE -> sphere(s.width / 2, s.segments, s.rings)
            PrimitiveType.CYLINDER -> cylinder(s.width / 2, s.height / 2, s.segments)
            PrimitiveType.CONE -> cone(s.width / 2, s.height / 2, s.segments)
            PrimitiveType.PLANE -> plane(s.width, s.depth, s.segments)
            PrimitiveType.TORUS -> torus(s.width / 2, s.height / 2, s.segments, s.rings)
            PrimitiveType.ICOSPHERE -> icosphere(s.width / 2, s.segments)
            PrimitiveType.CAPSULE -> capsule(s.width / 2, s.height, s.segments, s.rings)
        }
    }

    private fun face(vararg i: Int) = intArrayOf(*i)

    private fun circle(radius: Float, y: Float, segments: Int) = List(segments) { j ->
        val a = TAU * j / segments
        Vec3(radius * cos(a), y, radius * sin(a))
    }

    private fun cube(x: Float, y: Float, z: Float): Mesh {
        val p = listOf(
            Vec3(-x, -y, -z), Vec3(x, -y, -z), Vec3(x, y, -z), Vec3(-x, y, -z),
            Vec3(-x, -y, z), Vec3(x, -y, z), Vec3(x, y, z), Vec3(-x, y, z),
        )
        return Mesh(
            p,
            listOf(
                face(4, 5, 6, 7), face(1, 0, 3, 2), face(5, 1, 2, 6),
                face(0, 4, 7, 3), face(7, 6, 2, 3), face(0, 1, 5, 4),
            ),
        )
    }

    /** Surface between stacked rings of equal length, closed by a pole at each end. */
    private fun revolved(top: Vec3, rings: List<List<Vec3>>, bottom: Vec3): Mesh {
        val n = rings.first().size
        val p = ArrayList<Vec3>()
        p.add(top)
        rings.forEach { p.addAll(it) }
        p.add(bottom)
        fun v(ring: Int, j: Int) = 1 + ring * n + j % n
        val faces = ArrayList<IntArray>()
        for (j in 0 until n) faces.add(face(0, v(0, j + 1), v(0, j)))
        for (i in 0 until rings.size - 1) for (j in 0 until n) {
            faces.add(face(v(i, j), v(i, j + 1), v(i + 1, j + 1), v(i + 1, j)))
        }
        val last = rings.size - 1
        for (j in 0 until n) faces.add(face(v(last, j), v(last, j + 1), p.size - 1))
        return Mesh(p, faces)
    }

    private fun sphere(r: Float, segments: Int, rings: Int): Mesh {
        val loops = (1 until rings).map { i ->
            val phi = (TAU / 2) * i / rings
            circle(r * sin(phi), r * cos(phi), segments)
        }
        return revolved(Vec3(0f, r, 0f), loops, Vec3(0f, -r, 0f))
    }

    private fun capsule(r: Float, height: Float, segments: Int, rings: Int): Mesh {
        val half = maxOf(height / 2 - r, 0f)
        val upper = (1..rings).map { i ->
            val phi = HALF_PI * i / rings
            circle(r * sin(phi), half + r * cos(phi), segments)
        }
        // With no straight section the two equator loops would coincide, so keep only one.
        val start = if (half > 1e-4f) 0 else 1
        val lower = (start until rings).map { i ->
            val phi = HALF_PI + HALF_PI * i / rings
            circle(r * sin(phi), -half + r * cos(phi), segments)
        }
        return revolved(Vec3(0f, half + r, 0f), upper + lower, Vec3(0f, -half - r, 0f))
    }

    private fun cylinder(r: Float, h: Float, n: Int): Mesh {
        val p = circle(r, h, n) + circle(r, -h, n)
        val faces = ArrayList<IntArray>()
        for (j in 0 until n) faces.add(face(j, (j + 1) % n, n + (j + 1) % n, n + j))
        faces.add(IntArray(n) { n - 1 - it })
        faces.add(IntArray(n) { n + it })
        return Mesh(p, faces)
    }

    private fun cone(r: Float, h: Float, n: Int): Mesh {
        val p = circle(r, -h, n) + Vec3(0f, h, 0f)
        val faces = ArrayList<IntArray>()
        for (j in 0 until n) faces.add(face(n, (j + 1) % n, j))
        faces.add(IntArray(n) { it })
        return Mesh(p, faces)
    }

    private fun plane(width: Float, depth: Float, n: Int): Mesh {
        val p = ArrayList<Vec3>()
        for (i in 0..n) for (j in 0..n) {
            p.add(Vec3(width * (j.toFloat() / n - 0.5f), 0f, depth * (i.toFloat() / n - 0.5f)))
        }
        fun v(i: Int, j: Int) = i * (n + 1) + j
        val faces = ArrayList<IntArray>()
        for (i in 0 until n) for (j in 0 until n) faces.add(face(v(i, j), v(i + 1, j), v(i + 1, j + 1), v(i, j + 1)))
        return Mesh(p, faces)
    }

    private fun torus(major: Float, minor: Float, segments: Int, sides: Int): Mesh {
        val p = ArrayList<Vec3>()
        for (i in 0 until sides) {
            val v = TAU * i / sides
            p.addAll(circle(major + minor * cos(v), minor * sin(v), segments))
        }
        fun at(i: Int, j: Int) = (i % sides) * segments + j % segments
        val faces = ArrayList<IntArray>()
        for (i in 0 until sides) for (j in 0 until segments) {
            faces.add(face(at(i, j), at(i + 1, j), at(i + 1, j + 1), at(i, j + 1)))
        }
        return Mesh(p, faces)
    }

    private fun icosphere(radius: Float, level: Int): Mesh {
        val t = (1f + sqrt(5f)) / 2f
        val p = mutableListOf(
            Vec3(-1f, t, 0f), Vec3(1f, t, 0f), Vec3(-1f, -t, 0f), Vec3(1f, -t, 0f),
            Vec3(0f, -1f, t), Vec3(0f, 1f, t), Vec3(0f, -1f, -t), Vec3(0f, 1f, -t),
            Vec3(t, 0f, -1f), Vec3(t, 0f, 1f), Vec3(-t, 0f, -1f), Vec3(-t, 0f, 1f),
        ).map { it.normalized() }.toMutableList()
        var faces = listOf(
            face(0, 11, 5), face(0, 5, 1), face(0, 1, 7), face(0, 7, 10), face(0, 10, 11),
            face(1, 5, 9), face(5, 11, 4), face(11, 10, 2), face(10, 7, 6), face(7, 1, 8),
            face(3, 9, 4), face(3, 4, 2), face(3, 2, 6), face(3, 6, 8), face(3, 8, 9),
            face(4, 9, 5), face(2, 4, 11), face(6, 2, 10), face(8, 6, 7), face(9, 8, 1),
        )
        repeat(level) {
            val midpoints = HashMap<Long, Int>()
            fun mid(a: Int, b: Int) = midpoints.getOrPut((minOf(a, b).toLong() shl 32) or maxOf(a, b).toLong()) {
                p.add(((p[a] + p[b]) * 0.5f).normalized())
                p.size - 1
            }
            faces = faces.flatMap { (a, b, c) ->
                val ab = mid(a, b)
                val bc = mid(b, c)
                val ca = mid(c, a)
                listOf(face(a, ab, ca), face(b, bc, ab), face(c, ca, bc), face(ab, bc, ca))
            }
        }
        return Mesh(p.map { it * radius }, faces)
    }
}
