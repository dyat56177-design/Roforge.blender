package com.roboforge.math

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MathTest {
    private fun near(a: Vec3, b: Vec3) {
        assertEquals(a.x, b.x, 1e-4f); assertEquals(a.y, b.y, 1e-4f); assertEquals(a.z, b.z, 1e-4f)
    }

    @Test fun inverseUndoesTransform() {
        val m = Mat4.translation(Vec3(3f, -2f, 5f)) * Mat4.euler(Vec3(20f, 50f, -70f)) * Mat4.scaling(Vec3(2f, 3f, 0.5f))
        val inverse = m.inverted()
        assertNotNull(inverse)
        near(Vec3(1f, 2f, 3f), inverse!!.point(m.point(Vec3(1f, 2f, 3f))))
    }

    @Test fun singularMatrixHasNoInverse() = assertNull(Mat4.scaling(Vec3(1f, 0f, 1f)).inverted())

    @Test fun eulerRoundTrip() {
        for (angles in listOf(Vec3(10f, 20f, 30f), Vec3(-80f, 170f, -45f), Vec3(90f, 30f, 0f), Vec3(-90f, -60f, 0f))) {
            val m = Mat4.euler(angles)
            val again = Mat4.euler(Mat4.toEuler(m))
            for (p in listOf(Vec3.X, Vec3.Y, Vec3.Z)) near(m.direction(p), again.direction(p))
        }
    }

    @Test fun rotationIsRightHanded() {
        near(Vec3(0f, 0f, -1f), Mat4.axisAngle(Vec3.Y, 90f).direction(Vec3.X))
    }
}
