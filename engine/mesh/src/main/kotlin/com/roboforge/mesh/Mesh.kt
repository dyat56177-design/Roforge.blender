package com.roboforge.mesh

import com.roboforge.math.Ray
import com.roboforge.math.Vec3
import kotlin.math.abs
import kotlin.math.cos

data class Bounds(val min: Vec3, val max: Vec3) {
    val center get() = (min + max) * 0.5f
    val size get() = max - min
    val radius get() = size.length * 0.5f
}

/** Triangle soup ready for the GPU: three floats per corner in both arrays. */
class RenderData(val positions: FloatArray, val normals: FloatArray) {
    val vertexCount get() = positions.size / 3
}

/**
 * Immutable polygon mesh. Faces are lists of vertex indices, counter-clockwise seen from outside.
 * Editing operations create a new Mesh, which lets undo history share unchanged geometry.
 */
class Mesh(val positions: List<Vec3>, val faces: List<IntArray>) {

    init {
        require(faces.all { f -> f.size >= 3 && f.all { it in positions.indices } }) { "Invalid face" }
    }

    /** Unit normal of each face (Newell's method, works for any planar polygon). */
    val faceNormals: List<Vec3> by lazy {
        faces.map { f ->
            var x = 0f
            var y = 0f
            var z = 0f
            for (i in f.indices) {
                val a = positions[f[i]]
                val b = positions[f[(i + 1) % f.size]]
                x += (a.y - b.y) * (a.z + b.z)
                y += (a.z - b.z) * (a.x + b.x)
                z += (a.x - b.x) * (a.y + b.y)
            }
            Vec3(x, y, z).normalized()
        }
    }

    /** Fan triangulation; three indices per triangle. Assumes convex faces. */
    val triangles: IntArray by lazy {
        val out = IntArray(triangleCount * 3)
        var n = 0
        for (f in faces) for (i in 1 until f.size - 1) {
            out[n++] = f[0]
            out[n++] = f[i]
            out[n++] = f[i + 1]
        }
        out
    }

    val triangleCount: Int get() = faces.sumOf { it.size - 2 }

    /** Unique undirected edges as index pairs. */
    val edges: List<Pair<Int, Int>> by lazy {
        val set = LinkedHashSet<Long>()
        for (f in faces) for (i in f.indices) {
            val a = f[i]
            val b = f[(i + 1) % f.size]
            set.add((minOf(a, b).toLong() shl 32) or maxOf(a, b).toLong())
        }
        set.map { (it shr 32).toInt() to it.toInt() }
    }

    val bounds: Bounds by lazy {
        if (positions.isEmpty()) Bounds(Vec3.ZERO, Vec3.ZERO) else Bounds(
            Vec3(positions.minOf { it.x }, positions.minOf { it.y }, positions.minOf { it.z }),
            Vec3(positions.maxOf { it.x }, positions.maxOf { it.y }, positions.maxOf { it.z }),
        )
    }

    fun translated(offset: Vec3) = Mesh(positions.map { it + offset }, faces)

    /**
     * Normals per face corner. Neighbouring faces are blended only when the angle between them is at
     * most [smoothAngleDegrees], so a cylinder has smooth sides and sharp caps. 0 gives flat shading.
     */
    fun cornerNormals(smoothAngleDegrees: Float): List<List<Vec3>> {
        if (smoothAngleDegrees <= 0f) return faces.mapIndexed { i, f -> List(f.size) { faceNormals[i] } }
        val adjacent = Array(positions.size) { ArrayList<Int>() }
        faces.forEachIndexed { i, f -> for (v in f) adjacent[v].add(i) }
        val limit = cos(Math.toRadians(smoothAngleDegrees.toDouble())).toFloat() - 1e-4f
        return faces.mapIndexed { i, f ->
            val own = faceNormals[i]
            f.map { v ->
                var sum = Vec3.ZERO
                for (j in adjacent[v]) if (faceNormals[j] dot own >= limit) sum += faceNormals[j]
                sum.normalized()
            }
        }
    }

    fun renderData(smoothAngleDegrees: Float): RenderData {
        val normals = cornerNormals(smoothAngleDegrees)
        val p = FloatArray(triangleCount * 9)
        val n = FloatArray(triangleCount * 9)
        var o = 0
        fun put(v: Vec3, normal: Vec3) {
            p[o] = v.x; p[o + 1] = v.y; p[o + 2] = v.z
            n[o] = normal.x; n[o + 1] = normal.y; n[o + 2] = normal.z
            o += 3
        }
        faces.forEachIndexed { i, f ->
            for (k in 1 until f.size - 1) {
                put(positions[f[0]], normals[i][0])
                put(positions[f[k]], normals[i][k])
                put(positions[f[k + 1]], normals[i][k + 1])
            }
        }
        return RenderData(p, n)
    }

    /** Line segments (six floats each) for wireframe drawing. */
    fun wireframe(): FloatArray {
        val out = FloatArray(edges.size * 6)
        var o = 0
        for ((a, b) in edges) for (v in arrayOf(positions[a], positions[b])) {
            out[o++] = v.x; out[o++] = v.y; out[o++] = v.z
        }
        return out
    }

    /** Nearest hit distance along [ray] (both sides of a face count), or null. */
    fun raycast(ray: Ray): Float? {
        var best: Float? = null
        val t = triangles
        var i = 0
        while (i < t.size) {
            val hit = intersect(ray, positions[t[i]], positions[t[i + 1]], positions[t[i + 2]])
            if (hit != null && (best == null || hit < best)) best = hit
            i += 3
        }
        return best
    }

    /** Moller-Trumbore ray/triangle test. */
    private fun intersect(ray: Ray, a: Vec3, b: Vec3, c: Vec3): Float? {
        val e1 = b - a
        val e2 = c - a
        val p = ray.direction cross e2
        val det = e1 dot p
        if (abs(det) < 1e-10f) return null
        val inv = 1f / det
        val s = ray.origin - a
        val u = (s dot p) * inv
        if (u < -1e-5f || u > 1f + 1e-5f) return null
        val q = s cross e1
        val v = (ray.direction dot q) * inv
        if (v < -1e-5f || u + v > 1f + 1e-5f) return null
        val d = (e2 dot q) * inv
        return if (d > 1e-5f) d else null
    }
}
