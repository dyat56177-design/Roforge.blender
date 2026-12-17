package com.roboforge.app.render

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import com.roboforge.editor.Axis
import com.roboforge.editor.Gizmo
import com.roboforge.editor.Space
import com.roboforge.editor.ToolMode
import com.roboforge.editor.Viewport
import com.roboforge.math.Mat4
import com.roboforge.math.Vec3
import com.roboforge.mesh.Mesh
import com.roboforge.mesh.PrimitiveSpec
import com.roboforge.mesh.PrimitiveType
import com.roboforge.mesh.Primitives
import com.roboforge.project.Lighting
import com.roboforge.scene.OrbitCamera
import com.roboforge.scene.Scene
import com.roboforge.scene.SceneObject
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

/** Everything needed to draw one frame. Immutable, so it can cross to the GL thread safely. */
data class RenderFrame(
    val scene: Scene,
    val selectedId: String?,
    val camera: OrbitCamera,
    val lighting: Lighting,
    val mode: ToolMode,
    val space: Space,
    val showGrid: Boolean,
)

private const val GRID_HALF = 20

class SceneRenderer : GLSurfaceView.Renderer {
    @Volatile var frame: RenderFrame? = null

    /** Size of the view in touch pixels; the surface itself may be smaller. */
    @Volatile var viewport = Viewport(1f, 1f, 1f)

    private data class MeshKey(val mesh: Mesh, val smoothAngle: Float)
    private class GpuMesh(val solid: GpuBuffers, val wire: GpuBuffers) {
        fun release() {
            solid.release()
            wire.release()
        }
    }

    private lateinit var lit: ShaderProgram
    private lateinit var flat: ShaderProgram
    private lateinit var grid: GpuBuffers
    private lateinit var arrow: List<GpuBuffers>
    private lateinit var ring: List<GpuBuffers>
    private lateinit var scaleHandle: List<GpuBuffers>
    private lateinit var centre: List<GpuBuffers>
    private val meshes = HashMap<MeshKey, GpuMesh>()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // A new GL context invalidates every old handle.
        meshes.clear()
        lit = ShaderProgram(Shaders.LIT_VERTEX, Shaders.LIT_FRAGMENT)
        flat = ShaderProgram(Shaders.FLAT_VERTEX, Shaders.FLAT_FRAGMENT)
        grid = GpuBuffers(gridLines())
        arrow = listOf(
            part(PrimitiveType.CYLINDER, 0.05f, 0.75f, 10, Vec3(0f, 0.4f, 0f)),
            part(PrimitiveType.CONE, 0.15f, 0.25f, 16, Vec3(0f, 0.9f, 0f)),
        )
        ring = listOf(part(PrimitiveType.TORUS, 2f, 0.05f, 64, Vec3.ZERO))
        scaleHandle = listOf(
            part(PrimitiveType.CYLINDER, 0.05f, 0.8f, 10, Vec3(0f, 0.45f, 0f)),
            part(PrimitiveType.CUBE, 0.14f, 0.14f, 3, Vec3(0f, 0.92f, 0f)),
        )
        centre = listOf(part(PrimitiveType.CUBE, 0.16f, 0.16f, 3, Vec3.ZERO))
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glPolygonOffset(1f, 1f)
    }

    private fun part(type: PrimitiveType, width: Float, height: Float, segments: Int, offset: Vec3): GpuBuffers {
        val mesh = Primitives.build(PrimitiveSpec(type, width, height, width, segments, 6)).translated(offset)
        val data = mesh.renderData(0f)
        return GpuBuffers(data.positions)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glClearColor(0.063f, 0.071f, 0.094f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        val f = frame ?: return
        val view = viewport
        val viewProjection = f.camera.projection(view.width / view.height) * f.camera.view()
        if (f.showGrid) drawGrid(viewProjection)

        val alive = HashSet<MeshKey>()
        for (o in f.scene.objects) {
            val key = MeshKey(o.mesh, o.smoothAngle)
            alive.add(key)
            if (o.visible) drawObject(o, gpu(key), viewProjection, f, o.id == f.selectedId)
        }
        // Free GPU memory of meshes that are no longer in the scene.
        val iterator = meshes.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key !in alive) {
                entry.value.release()
                iterator.remove()
            }
        }

        val selected = f.scene.find(f.selectedId)
        if (selected != null && selected.visible && f.mode != ToolMode.SELECT) drawGizmo(selected, viewProjection, f, view)
    }

    private fun gpu(key: MeshKey) = meshes.getOrPut(key) {
        val data = key.mesh.renderData(key.smoothAngle)
        GpuMesh(GpuBuffers(data.positions, data.normals), GpuBuffers(key.mesh.wireframe()))
    }

    private fun drawObject(o: SceneObject, mesh: GpuMesh, viewProjection: Mat4, f: RenderFrame, selected: Boolean) {
        val model = o.transform.matrix()
        val mvp = viewProjection * model
        val normal = (model.inverted() ?: return).transposed().values
        val azimuth = Math.toRadians(f.lighting.azimuth.toDouble())
        val elevation = Math.toRadians(f.lighting.elevation.toDouble())

        lit.use()
        GLES30.glUniformMatrix4fv(lit.uniform("uMvp"), 1, false, mvp.values, 0)
        val normal3 = floatArrayOf(
            normal[0], normal[1], normal[2], normal[4], normal[5], normal[6], normal[8], normal[9], normal[10],
        )
        GLES30.glUniformMatrix3fv(lit.uniform("uNormalMatrix"), 1, false, normal3, 0)
        GLES30.glUniform3f(
            lit.uniform("uColor"),
            (o.color shr 16 and 0xFF) / 255f, (o.color shr 8 and 0xFF) / 255f, (o.color and 0xFF) / 255f,
        )
        GLES30.glUniform3f(
            lit.uniform("uLightDirection"),
            (cos(elevation) * sin(azimuth)).toFloat(), sin(elevation).toFloat(), (cos(elevation) * cos(azimuth)).toFloat(),
        )
        GLES30.glUniform1f(lit.uniform("uIntensity"), f.lighting.intensity)
        GLES30.glUniform1f(lit.uniform("uAmbient"), f.lighting.ambient)
        GLES30.glUniform1f(lit.uniform("uHighlight"), if (selected) 0.07f else 0f)

        // A mirrored object has reversed winding; tell GL so lighting stays on the outside.
        val s = o.transform.scale
        GLES30.glFrontFace(if (s.x * s.y * s.z < 0f) GLES30.GL_CW else GLES30.GL_CCW)
        GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL)
        mesh.solid.draw(GLES30.GL_TRIANGLES)
        GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL)
        GLES30.glFrontFace(GLES30.GL_CCW)

        if (selected) {
            flatColor(mvp, 0.13f, 0.83f, 0.93f)
            mesh.wire.draw(GLES30.GL_LINES)
        }
    }

    private fun flatColor(mvp: Mat4, r: Float, g: Float, b: Float) {
        flat.use()
        GLES30.glUniformMatrix4fv(flat.uniform("uMvp"), 1, false, mvp.values, 0)
        GLES30.glUniform4f(flat.uniform("uColor"), r, g, b, 1f)
    }

    private fun gridLines(): FloatArray {
        val v = ArrayList<Float>()
        fun line(x0: Float, z0: Float, x1: Float, z1: Float) {
            v.add(x0); v.add(0f); v.add(z0); v.add(x1); v.add(0f); v.add(z1)
        }
        val h = GRID_HALF.toFloat()
        for (i in -GRID_HALF..GRID_HALF) if (i != 0) {
            line(i.toFloat(), -h, i.toFloat(), h)
            line(-h, i.toFloat(), h, i.toFloat())
        }
        // The last two lines are the X and Z axes, drawn in their own colors.
        line(-h, 0f, h, 0f)
        line(0f, -h, 0f, h)
        return v.toFloatArray()
    }

    private fun drawGrid(viewProjection: Mat4) {
        val axisStart = grid.count - 4
        flatColor(viewProjection, 0.17f, 0.19f, 0.24f)
        grid.draw(GLES30.GL_LINES, 0, axisStart)
        flatColor(viewProjection, 0.55f, 0.23f, 0.29f)
        grid.draw(GLES30.GL_LINES, axisStart, 2)
        flatColor(viewProjection, 0.22f, 0.38f, 0.62f)
        grid.draw(GLES30.GL_LINES, axisStart + 2, 2)
    }

    private fun drawGizmo(o: SceneObject, viewProjection: Mat4, f: RenderFrame, view: Viewport) {
        val length = Gizmo.length(f.camera, o.transform.position, view)
        val oriented = f.space == Space.LOCAL || f.mode == ToolMode.SCALE
        val base = Mat4.translation(o.transform.position) *
            (if (oriented) Mat4.euler(o.transform.rotation) else Mat4.identity()) *
            Mat4.scaling(Vec3(length, length, length))
        val parts = when (f.mode) {
            ToolMode.MOVE -> arrow
            ToolMode.ROTATE -> ring
            else -> scaleHandle
        }
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        for (axis in listOf(Axis.X, Axis.Y, Axis.Z)) {
            // The handle meshes point along Y; turn them onto the wanted axis.
            val turn = when (axis) {
                Axis.X -> Mat4.axisAngle(Vec3.Z, -90f)
                Axis.Z -> Mat4.axisAngle(Vec3.X, 90f)
                else -> Mat4.identity()
            }
            val mvp = viewProjection * base * turn
            when (axis) {
                Axis.X -> flatColor(mvp, 0.96f, 0.30f, 0.38f)
                Axis.Y -> flatColor(mvp, 0.36f, 0.85f, 0.42f)
                else -> flatColor(mvp, 0.27f, 0.55f, 0.98f)
            }
            parts.forEach { it.draw(GLES30.GL_TRIANGLES) }
        }
        if (f.mode != ToolMode.ROTATE) {
            flatColor(viewProjection * base, 0.92f, 0.93f, 0.96f)
            centre.forEach { it.draw(GLES30.GL_TRIANGLES) }
        }
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }
}
