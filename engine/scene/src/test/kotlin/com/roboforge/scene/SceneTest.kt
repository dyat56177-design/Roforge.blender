package com.roboforge.scene

import com.roboforge.math.Vec3
import com.roboforge.mesh.PrimitiveType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SceneTest {
    private fun cube(id: String, z: Float) =
        SceneObject.primitive(id, id, PrimitiveType.CUBE).copy(transform = Transform(position = Vec3(0f, 0f, z)))

    @Test fun cameraRayAndProjectionAgree() {
        for (ortho in listOf(false, true)) {
            val camera = OrbitCamera(orthographic = ortho)
            val ray = camera.ray(200f, 700f, 1080f, 1600f)
            val p = camera.project(ray.at(if (ortho) 2010f else 12f), 1080f, 1600f)!!
            assertEquals(200f, p.x, 0.5f)
            assertEquals(700f, p.y, 0.5f)
        }
    }

    @Test fun picksNearestVisibleObject() {
        val camera = OrbitCamera(yaw = 0f, pitch = 0f)
        val scene = Scene(listOf(cube("far", -4f), cube("near", 2f)))
        val ray = camera.ray(540f, 800f, 1080f, 1600f)
        assertEquals("near", scene.pick(ray)?.id)
        val hidden = Scene(listOf(scene.objects[0], scene.objects[1].copy(visible = false)))
        assertEquals("far", hidden.pick(ray)?.id)
        assertNull(scene.pick(camera.ray(5f, 5f, 1080f, 1600f)))
    }

    @Test fun uniqueNames() {
        val scene = Scene(listOf(cube("Cube", 0f), cube("Cube.001", 0f)))
        assertEquals("Cube.002", scene.uniqueName("Cube"))
        assertEquals("Cube.002", scene.uniqueName("Cube.001"))
        assertEquals("Ball", scene.uniqueName("Ball"))
    }

    @Test fun worldBoundsIncludeTransform() {
        val o = cube("a", 3f).let { it.copy(transform = it.transform.copy(scale = Vec3(2f, 1f, 1f))) }
        assertEquals(4f, o.worldBounds().size.x, 1e-4f)
        assertEquals(3f, o.worldBounds().center.z, 1e-4f)
    }
}
