package com.roboforge.project

import com.roboforge.math.Vec3
import com.roboforge.scene.Scene
import com.roboforge.scene.worldBounds
import java.util.Locale

/** Wavefront OBJ, geometry and normals only, in world space. One unit is one stud. */
object ObjExporter {
    /** Roblox's published per-mesh triangle limit for imported meshes. */
    const val ROBLOX_TRIANGLE_LIMIT = 20_000

    fun export(scene: Scene): String {
        val out = StringBuilder("# RoboForge 3D OBJ export (units: studs, Y up)\n")
        var vertexOffset = 1
        var normalOffset = 1
        for (o in scene.objects.filter { it.visible }) {
            val matrix = o.transform.matrix()
            // Normals use the inverse transpose so they stay perpendicular under non-uniform scale.
            val normalMatrix = requireNotNull(matrix.inverted()) { "${o.name} has a zero scale" }.transposed()
            // A negative scale mirrors the object, which reverses the winding.
            val mirrored = o.transform.scale.let { it.x * it.y * it.z < 0f }
            out.append("o ").append(o.name.replace(Regex("\\s+"), "_")).append('\n')
            for (p in o.mesh.positions) line(out, "v", matrix.point(p))
            var normalCount = 0
            val faces = StringBuilder()
            o.mesh.cornerNormals(o.smoothAngle).forEachIndexed { i, corners ->
                val face = o.mesh.faces[i]
                val order = if (mirrored) face.indices.reversed() else face.indices.toList()
                faces.append('f')
                for (k in order) {
                    line(out, "vn", normalMatrix.direction(corners[k]).normalized())
                    faces.append(' ').append(face[k] + vertexOffset).append("//").append(normalOffset + normalCount)
                    normalCount++
                }
                faces.append('\n')
            }
            out.append(faces)
            vertexOffset += o.mesh.positions.size
            normalOffset += normalCount
        }
        return out.toString()
    }

    private fun line(out: StringBuilder, tag: String, v: Vec3) {
        out.append(String.format(Locale.ROOT, "%s %.6f %.6f %.6f\n", tag, v.x, v.y, v.z))
    }

    /** Human readable problems to show before exporting. */
    fun warnings(scene: Scene): List<String> {
        val visible = scene.objects.filter { it.visible }
        if (visible.isEmpty()) return listOf("There is no visible object to export.")
        val result = ArrayList<String>()
        for (o in visible) {
            if (o.mesh.triangleCount > ROBLOX_TRIANGLE_LIMIT) {
                result.add("${o.name}: ${o.mesh.triangleCount} triangles, above Roblox's $ROBLOX_TRIANGLE_LIMIT per mesh.")
            }
            val size = o.worldBounds().size
            if (maxOf(size.x, size.y, size.z) > 2048f) result.add("${o.name} is larger than 2048 studs.")
        }
        result.add("OBJ carries shapes only: object colors, rigs and animation are not included.")
        return result
    }
}
