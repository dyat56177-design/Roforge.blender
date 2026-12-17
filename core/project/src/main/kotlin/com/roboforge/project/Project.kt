package com.roboforge.project

import com.roboforge.editor.Snap
import com.roboforge.scene.OrbitCamera
import com.roboforge.scene.Scene

/** Directional light angle (degrees) and strengths. */
data class Lighting(val azimuth: Float = 40f, val elevation: Float = 50f, val intensity: Float = 0.85f, val ambient: Float = 0.35f)

data class Project(
    val id: String,
    val name: String,
    val scene: Scene = Scene(),
    val camera: OrbitCamera = OrbitCamera(),
    val lighting: Lighting = Lighting(),
    val snap: Snap = Snap(),
    /** Incremented on every write; used to order the saved file and the autosave. */
    val revision: Long = 0,
    val createdAt: Long = 0,
    val modifiedAt: Long = 0,
)
