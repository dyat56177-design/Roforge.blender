package com.roboforge.mesh

import com.roboforge.math.Ray
import com.roboforge.math.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PrimitivesTest {
    private fun build(type: PrimitiveType) = Primitives.build(PrimitiveSpec.default(type))

    private fun volume(m: Mesh): Float {
        var v = 0f
        val t = m.triangles
        for (i in t.indices step 3) v += m.positions[t[i]] dot (m.positions[t[i + 1]] cross m.positions[t[i + 2]])
        return v / 6f
    }

    @Test fun closedPrimitivesAreWatertightAndFaceOutward() {
        for (type in PrimitiveType.values().filter { it != PrimitiveType.PLANE }) {
            val mesh = build(type)
            val report = MeshReport.of(mesh)
            assertTrue("$type watertight: $report", report.isWatertight)
            assertEquals("$type degenerate", 0, report.degenerateFaces)
            assertTrue("$type faces outward", volume(mesh) > 0f)
            val euler = report.vertices - report.edges + report.faces
            assertEquals("$type Euler characteristic", if (type == PrimitiveType.TORUS) 0 else 2, euler)
        }
    }

    @Test fun planeFacesUp() {
        val mesh = build(PrimitiveType.PLANE)
        assertTrue(mesh.faceNormals.all { it.y > 0.99f })
        assertEquals(4, MeshReport.of(mesh).boundaryEdges)
    }

    @Test fun cubeStatistics() {
        val r = MeshReport.of(build(PrimitiveType.CUBE))
        assertEquals(listOf(8, 12, 6, 12), listOf(r.vertices, r.edges, r.faces, r.triangles))
        assertEquals(8f, volume(build(PrimitiveType.CUBE)), 1e-4f)
    }

    @Test fun dimensionsMatchParameters() {
        val capsule = build(PrimitiveType.CAPSULE).bounds.size
        assertEquals(1.5f, capsule.x, 1e-3f)
        assertEquals(3f, capsule.y, 1e-3f)
        assertEquals(0.6f, build(PrimitiveType.TORUS).bounds.size.y, 0.01f)
    }

    @Test fun shortCapsuleHasNoDegenerateFaces() {
        val spec = PrimitiveSpec(PrimitiveType.CAPSULE, 2f, 2f, 2f, 12, 4)
        val r = MeshReport.of(Primitives.build(spec))
        assertTrue(r.isWatertight)
        assertEquals(0, r.degenerateFaces)
    }

    @Test fun extremeParametersAreClamped() {
        for (type in PrimitiveType.values()) {
            for (spec in listOf(
                PrimitiveSpec(type, -5f, Float.NaN, 0f, -1, -1),
                PrimitiveSpec(type, 1e9f, 1e9f, 1e9f, 100000, 100000),
            )) {
                assertEquals(0, MeshReport.of(Primitives.build(spec)).degenerateFaces)
            }
        }
    }

    @Test fun smoothingKeepsCylinderCapsSharp() {
        val mesh = build(PrimitiveType.CYLINDER)
        val normals = mesh.cornerNormals(50f)
        val cap = mesh.faces.indexOfFirst { it.size > 4 }
        assertTrue(normals[cap].all { abs(it.y) > 0.999f })
        assertTrue(normals[0].all { abs(it.y) < 1e-3f })
    }

    @Test fun renderDataMatchesTriangles() {
        val mesh = build(PrimitiveType.SPHERE)
        val data = mesh.renderData(50f)
        assertEquals(mesh.triangleCount * 3, data.vertexCount)
        assertEquals(data.positions.size, data.normals.size)
    }

    @Test fun raycast() {
        val cube = build(PrimitiveType.CUBE)
        val hit = cube.raycast(Ray(Vec3(0.2f, 0.3f, 10f), Vec3(0f, 0f, -1f)))
        assertNotNull(hit)
        assertEquals(9f, hit!!, 1e-4f)
        assertNull(cube.raycast(Ray(Vec3(5f, 0f, 10f), Vec3(0f, 0f, -1f))))
    }

    @Test fun reportFindsFlippedAndOpenFaces() {
        val cube = build(PrimitiveType.CUBE)
        val flipped = Mesh(cube.positions, listOf(cube.faces[0].reversedArray()) + cube.faces.drop(1))
        assertEquals(4, MeshReport.of(flipped).flippedEdges)
        assertEquals(4, MeshReport.of(Mesh(cube.positions, cube.faces.drop(1))).boundaryEdges)
    }
}
