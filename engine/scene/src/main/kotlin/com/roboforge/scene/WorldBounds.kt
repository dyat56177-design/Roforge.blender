package com.roboforge.scene

import com.roboforge.math.Vec3
import com.roboforge.mesh.Bounds

/** Axis-aligned bounds of an object after its transform, in studs. */
fun SceneObject.worldBounds(): Bounds {
    if (mesh.positions.isEmpty()) return Bounds(transform.position, transform.position)
    val m = transform.matrix()
    val points = mesh.positions.map { m.point(it) }
    return Bounds(
        Vec3(points.minOf { it.x }, points.minOf { it.y }, points.minOf { it.z }),
        Vec3(points.maxOf { it.x }, points.maxOf { it.y }, points.maxOf { it.z }),
    )
}
