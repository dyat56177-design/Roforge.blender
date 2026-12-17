package com.roboforge.project

import com.roboforge.editor.Editor
import com.roboforge.math.Vec3
import com.roboforge.mesh.Mesh
import com.roboforge.mesh.PrimitiveType
import com.roboforge.scene.Scene
import com.roboforge.scene.SceneObject
import com.roboforge.scene.Transform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ProjectTest {
    @get:Rule val folder = TemporaryFolder()

    private fun repository() = ProjectRepository(folder.root)

    private fun sampleScene(): Scene {
        val e = Editor()
        e.add(PrimitiveType.CUBE)
        e.setTransform(Transform(Vec3(1.5f, 2f, -3f), Vec3(10f, 20f, 30f), Vec3(1f, 2f, 3f)))
        e.setColor(0x7C4DFF)
        e.add(PrimitiveType.TORUS)
        return e.scene
    }

    private fun assertSameScene(a: Scene, b: Scene) {
        assertEquals(a.objects.size, b.objects.size)
        a.objects.zip(b.objects).forEach { (x, y) ->
            assertEquals(x.copy(mesh = y.mesh), y)
            assertEquals(x.mesh.positions, y.mesh.positions)
            assertEquals(x.mesh.faces.map { it.toList() }, y.mesh.faces.map { it.toList() })
        }
    }

    @Test fun saveAndLoadKeepsEverything() {
        val repo = repository()
        val p = repo.create("House")
        val saved = repo.save(p.copy(scene = sampleScene()))
        val loaded = repo.load(p.id)
        assertNull(loaded.unsaved)
        assertSameScene(saved.scene, loaded.saved.scene)
        assertEquals(saved.camera, loaded.saved.camera)
        assertEquals(saved.lighting, loaded.saved.lighting)
        assertEquals(saved.snap, loaded.saved.snap)
        assertEquals(listOf("House" to 2), repo.list().map { it.name to it.objectCount })
    }

    @Test fun autosaveIsOfferedUntilSavedOrDiscarded() {
        val repo = repository()
        val p = repo.create("A")
        repo.autosave(p.copy(scene = sampleScene()))
        assertEquals(0, repo.load(p.id).saved.scene.objects.size)
        assertEquals(2, repo.load(p.id).unsaved!!.scene.objects.size)
        repo.discardAutosave(p.id)
        assertNull(repo.load(p.id).unsaved)
        repo.autosave(p.copy(scene = sampleScene()))
        repo.save(repo.load(p.id).unsaved!!)
        assertNull(repo.load(p.id).unsaved)
        assertEquals(2, repo.load(p.id).saved.scene.objects.size)
    }

    @Test fun damagedSaveFallsBackToBackup() {
        val repo = repository()
        val p = repo.create("A")
        repo.save(p.copy(scene = sampleScene()))
        repo.save(p.copy(scene = sampleScene()))
        File(folder.root, "${p.id}/project.json").writeText("{\"format\":")
        val loaded = repo.load(p.id)
        assertTrue(loaded.restoredFromBackup)
        assertEquals(2, loaded.saved.scene.objects.size)
        // Saving again must not copy the damaged file over the good backup.
        repo.save(loaded.saved)
        assertEquals(2, repo.load(p.id).saved.scene.objects.size)
    }

    @Test fun renameDuplicateDelete() {
        val repo = repository()
        val p = repo.create("A")
        repo.autosave(p.copy(scene = sampleScene()))
        repo.rename(p.id, "B")
        assertEquals("B", repo.load(p.id).saved.name)
        assertEquals(2, repo.load(p.id).unsaved!!.scene.objects.size)
        val copy = repo.duplicate(p.id, "C")
        assertNotEquals(p.id, copy.id)
        assertEquals(2, copy.scene.objects.size)
        repo.delete(p.id)
        assertEquals(listOf("C"), repo.list().map { it.name })
    }

    @Test fun exportThenImportMakesNewProject() {
        val repo = repository()
        val p = repo.save(repo.create("A").copy(scene = sampleScene()))
        val imported = repo.import(ProjectCodec.encode(p))
        assertNotEquals(p.id, imported.id)
        assertSameScene(p.scene, imported.scene)
    }

    @Test fun maliciousIdInsideFileIsNotUsedAsPath() {
        val repo = repository()
        val text = ProjectCodec.encode(Project(id = "../../evil", name = "x"))
        assertTrue(repo.import(text).id.matches(Regex("[A-Za-z0-9-]+")))
    }

    @Test(expected = IllegalArgumentException::class) fun pathTraversalIdIsRejected() { repository().delete("..") }

    @Test(expected = ProjectFormatException::class) fun newerVersionIsRefused() {
        val text = ProjectCodec.encode(Project("a", "a")).replace("\"version\":1", "\"version\":99")
        ProjectCodec.decode(text)
    }

    @Test(expected = ProjectFormatException::class) fun badFaceIndexIsRefused() {
        val text = ProjectCodec.encode(Project("a", "a", sampleScene())).replace("\"faces\":[[", "\"faces\":[[9999,")
        ProjectCodec.decode(text)
    }

    @Test(expected = ProjectFormatException::class) fun garbageIsRefused() { ProjectCodec.decode("hello") }

    @Test fun objExportHasConsistentIndices() {
        val scene = sampleScene()
        val lines = ObjExporter.export(scene).lines()
        val v = lines.count { it.startsWith("v ") }
        val vn = lines.count { it.startsWith("vn ") }
        assertEquals(scene.objects.sumOf { it.mesh.positions.size }, v)
        assertEquals(scene.objects.sumOf { it.mesh.faces.size }, lines.count { it.startsWith("f ") })
        for (f in lines.filter { it.startsWith("f ") }) for (corner in f.drop(2).split(' ')) {
            val (a, b) = corner.split("//").map { it.toInt() }
            assertTrue(a in 1..v && b in 1..vn)
        }
    }

    @Test fun objExportAppliesTransformAndKeepsOutwardFacesWhenMirrored() {
        val e = Editor()
        e.add(PrimitiveType.CUBE)
        e.setTransform(Transform(Vec3(10f, 0f, 0f), scale = Vec3(-1f, 1f, 1f)))
        val lines = ObjExporter.export(e.scene).lines()
        val points = lines.filter { it.startsWith("v ") }.map { l ->
            l.drop(2).split(' ').map { it.toFloat() }.let { Vec3(it[0], it[1], it[2]) }
        }
        var volume = 0f
        for (f in lines.filter { it.startsWith("f ") }) {
            val i = f.drop(2).split(' ').map { points[it.substringBefore("//").toInt() - 1] - Vec3(10f) }
            for (k in 1 until i.size - 1) volume += i[0] dot (i[k] cross i[k + 1])
        }
        assertEquals(8f, volume / 6f, 1e-3f)
    }

    @Test fun warnsAboutTriangleLimit() {
        assertTrue(ObjExporter.warnings(Scene()).single().contains("no visible"))
        val corners = listOf(Vec3.ZERO, Vec3.X, Vec3.Z)
        val heavy = Mesh(corners, List(ObjExporter.ROBLOX_TRIANGLE_LIMIT + 1) { intArrayOf(0, 2, 1) })
        val scene = Scene(listOf(SceneObject("a", "Heavy", heavy)))
        assertTrue(ObjExporter.warnings(scene).any { "20000" in it })
    }
}
