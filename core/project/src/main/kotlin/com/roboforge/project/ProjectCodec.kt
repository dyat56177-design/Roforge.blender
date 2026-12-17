package com.roboforge.project

import com.roboforge.editor.Snap
import com.roboforge.json.Json
import com.roboforge.math.Vec3
import com.roboforge.mesh.Mesh
import com.roboforge.mesh.PrimitiveSpec
import com.roboforge.mesh.PrimitiveType
import com.roboforge.scene.OrbitCamera
import com.roboforge.scene.Scene
import com.roboforge.scene.SceneObject
import com.roboforge.scene.Transform

class ProjectFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Converts projects to and from the versioned JSON project format. Input is treated as untrusted. */
object ProjectCodec {
    const val FORMAT = "roboforge.project"
    const val VERSION = 1
    private const val MAX_OBJECTS = 1000
    private const val MAX_VERTICES = 500_000
    private const val MAX_CORNERS = 3_000_000

    fun encode(p: Project): String = Json.write(
        mapOf(
            "format" to FORMAT,
            "version" to VERSION,
            "id" to p.id,
            "name" to p.name,
            "revision" to p.revision,
            "createdAt" to p.createdAt,
            "modifiedAt" to p.modifiedAt,
            "camera" to with(p.camera) {
                mapOf(
                    "target" to vec(target), "yaw" to yaw, "pitch" to pitch,
                    "distance" to distance, "orthographic" to orthographic,
                )
            },
            "lighting" to with(p.lighting) {
                mapOf("azimuth" to azimuth, "elevation" to elevation, "intensity" to intensity, "ambient" to ambient)
            },
            "settings" to with(p.snap) {
                mapOf("snap" to enabled, "snapMove" to move, "snapRotate" to rotate, "snapScale" to scale)
            },
            "objects" to p.scene.objects.map { encodeObject(it) },
        ),
    )

    private fun vec(v: Vec3) = listOf(v.x, v.y, v.z)

    private fun encodeObject(o: SceneObject) = mapOf(
        "id" to o.id,
        "name" to o.name,
        "position" to vec(o.transform.position),
        "rotation" to vec(o.transform.rotation),
        "scale" to vec(o.transform.scale),
        "color" to o.color,
        "visible" to o.visible,
        "smoothAngle" to o.smoothAngle,
        "primitive" to o.primitive?.let {
            mapOf(
                "type" to it.type.name, "width" to it.width, "height" to it.height, "depth" to it.depth,
                "segments" to it.segments, "rings" to it.rings,
            )
        },
        "vertices" to o.mesh.positions.flatMap { vec(it) },
        "faces" to o.mesh.faces.map { it.toList() },
    )

    fun decode(text: String): Project = try {
        val root = obj(Json.parse(text))
        if (root["format"] != FORMAT) throw ProjectFormatException("Not a RoboForge project file")
        val version = int(root["version"])
        if (version > VERSION) throw ProjectFormatException("Project was made by a newer version of RoboForge 3D")
        if (version < 1) throw ProjectFormatException("Unsupported project version $version")
        val camera = obj(root["camera"])
        val light = obj(root["lighting"])
        val settings = obj(root["settings"])
        val objects = list(root["objects"])
        if (objects.size > MAX_OBJECTS) throw ProjectFormatException("Too many objects")
        var vertices = 0
        var corners = 0
        val decoded = objects.map { raw ->
            val o = decodeObject(obj(raw))
            vertices += o.mesh.positions.size
            corners += o.mesh.faces.sumOf { it.size }
            if (vertices > MAX_VERTICES || corners > MAX_CORNERS) throw ProjectFormatException("Project mesh data is too large")
            o
        }
        if (decoded.map { it.id }.toSet().size != decoded.size) throw ProjectFormatException("Duplicate object ids")
        Project(
            id = string(root["id"]),
            name = string(root["name"]),
            revision = long(root["revision"]),
            createdAt = long(root["createdAt"]),
            modifiedAt = long(root["modifiedAt"]),
            camera = OrbitCamera(
                target = vec3(camera["target"]),
                yaw = float(camera["yaw"]),
                pitch = float(camera["pitch"]).coerceIn(-89.9f, 89.9f),
                distance = float(camera["distance"]).coerceIn(0.2f, 4000f),
                orthographic = bool(camera["orthographic"]),
            ),
            lighting = Lighting(
                float(light["azimuth"]), float(light["elevation"]), float(light["intensity"]), float(light["ambient"]),
            ),
            snap = Snap(
                bool(settings["snap"]), float(settings["snapMove"]), float(settings["snapRotate"]), float(settings["snapScale"]),
            ),
            scene = Scene(decoded),
        )
    } catch (e: ProjectFormatException) {
        throw e
    } catch (e: IllegalArgumentException) {
        throw ProjectFormatException("Project file is damaged: ${e.message}", e)
    }

    private fun decodeObject(o: Map<*, *>): SceneObject {
        val flat = list(o["vertices"])
        require(flat.size % 3 == 0) { "vertex data" }
        val positions = List(flat.size / 3) { Vec3(float(flat[it * 3]), float(flat[it * 3 + 1]), float(flat[it * 3 + 2])) }
        val faces = list(o["faces"]).map { f -> list(f).map { int(it) }.toIntArray() }
        val primitive = o["primitive"]?.let {
            val p = obj(it)
            PrimitiveSpec(
                PrimitiveType.valueOf(string(p["type"])),
                float(p["width"]), float(p["height"]), float(p["depth"]), int(p["segments"]), int(p["rings"]),
            ).clamped()
        }
        return SceneObject(
            id = string(o["id"]),
            name = string(o["name"]),
            mesh = Mesh(positions, faces),
            transform = Transform(vec3(o["position"]), vec3(o["rotation"]), vec3(o["scale"])).sanitized(),
            color = int(o["color"]) and 0xFFFFFF,
            visible = bool(o["visible"]),
            primitive = primitive,
            smoothAngle = float(o["smoothAngle"]),
        )
    }

    private fun obj(v: Any?) = v as? Map<*, *> ?: throw IllegalArgumentException("expected an object")
    private fun list(v: Any?) = v as? List<*> ?: throw IllegalArgumentException("expected a list")
    private fun string(v: Any?) = v as? String ?: throw IllegalArgumentException("expected text")
    private fun bool(v: Any?) = v as? Boolean ?: throw IllegalArgumentException("expected true or false")
    private fun double(v: Any?) = v as? Double ?: throw IllegalArgumentException("expected a number")
    private fun float(v: Any?): Float {
        val f = double(v).toFloat()
        require(f.isFinite()) { "number out of range" }
        return f
    }
    private fun int(v: Any?) = double(v).toInt()
    private fun long(v: Any?) = double(v).toLong()
    private fun vec3(v: Any?): Vec3 {
        val l = list(v)
        require(l.size == 3) { "expected three numbers" }
        return Vec3(float(l[0]), float(l[1]), float(l[2]))
    }
}
