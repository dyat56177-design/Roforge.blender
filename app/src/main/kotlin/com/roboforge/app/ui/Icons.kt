package com.roboforge.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Original line icons drawn on a 24 unit grid. */
object Icons {
    private fun icon(name: String, path: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
            pathData = addPathNodes(path),
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()

    val Back = icon("back", "M15 5 L8 12 L15 19")
    val Close = icon("close", "M6 6 L18 18 M18 6 L6 18")
    val Undo = icon("undo", "M9 6 L4 11 L9 16 M4 11 H14 C18 11 20 14 20 18")
    val Redo = icon("redo", "M15 6 L20 11 L15 16 M20 11 H10 C6 11 4 14 4 18")
    val Save = icon("save", "M5 4 H16 L20 8 V20 H4 V5 Z M8 4 V9 H15 V4 M8 20 V14 H16 V20")
    val More = icon("more", "M12 5 V5.1 M12 12 V12.1 M12 19 V19.1")
    val Select = icon("select", "M6 3 L18 13 L12.5 13.5 L15.5 20 L13 21 L10 14.5 L6 18 Z")
    val Move = icon("move", "M12 3 V21 M3 12 H21 M9 6 L12 3 L15 6 M9 18 L12 21 L15 18 M6 9 L3 12 L6 15 M18 9 L21 12 L18 15")
    val Rotate = icon("rotate", "M20 12 A8 8 0 1 1 17 5.8 M17 2 V6 H21")
    val Scale = icon("scale", "M4 14 H10 V20 H4 Z M10 14 L20 4 M13 4 H20 V11 M4 10 V4 H10 M14 20 H20 V14")
    val Magnet = icon("snap", "M6 4 V12 A6 6 0 0 0 18 12 V4 H14 V12 A2 2 0 0 1 10 12 V4 Z M6 8 H10 M14 8 H18")
    val Globe = icon("global", "M12 3 A9 9 0 1 0 12 21 A9 9 0 1 0 12 3 M3 12 H21 M12 3 C7 8 7 16 12 21 C17 16 17 8 12 3")
    val Axes = icon("local", "M6 18 L6 4 M6 18 L20 18 M6 18 L14 10 M4 6 L6 4 L8 6 M18 16 L20 18 L18 20 M11 10 H14 V13")
    val Layers = icon("layers", "M12 4 L21 9 L12 14 L3 9 Z M3 14 L12 19 L21 14")
    val Sliders = icon("properties", "M4 7 H14 M18 7 H20 M16 5 V9 M4 17 H6 M10 17 H20 M8 15 V19")
    val Camera = icon("camera", "M3 8 H7 L9 5 H15 L17 8 H21 V19 H3 Z M12 10 A3.5 3.5 0 1 0 12 17 A3.5 3.5 0 1 0 12 10")
    val Eye = icon("eye", "M2 12 C6 5 18 5 22 12 C18 19 6 19 2 12 Z M12 9 A3 3 0 1 0 12 15 A3 3 0 1 0 12 9")
    val EyeOff = icon("eyeOff", "M2 12 C6 19 18 19 22 12 M4 4 L20 20")
    val Trash = icon("trash", "M4 7 H20 M9 7 V4 H15 V7 M6 7 L7 20 H17 L18 7 M10 11 V16 M14 11 V16")
    val Copy = icon("copy", "M9 9 H20 V20 H9 Z M5 15 H4 V4 H15 V5")
    val Plus = icon("add", "M12 5 V19 M5 12 H19")
    val Minus = icon("minus", "M5 12 H19")
    val Import = icon("import", "M12 4 V15 M7 10 L12 15 L17 10 M4 20 H20")
    val Settings = icon("settings", "M12 9 A3 3 0 1 0 12 15 A3 3 0 1 0 12 9 M12 2 V5 M12 19 V22 M2 12 H5 M19 12 H22 M5 5 L7 7 M17 17 L19 19 M19 5 L17 7 M7 17 L5 19")
    val Library = icon("library", "M4 4 H10 V20 H4 Z M10 4 H15 V20 H10 Z M16 5 L20 4.5 L22 19.5 L18 20 Z")
    val Spark = icon("ai", "M12 3 L14 10 L21 12 L14 14 L12 21 L10 14 L3 12 L10 10 Z")
    val Plug = icon("mcp", "M9 3 V8 M15 3 V8 M6 8 H18 V11 A6 6 0 0 1 6 11 Z M12 17 V21")

    val Cube = icon("cube", "M12 3 L20 7.5 V16.5 L12 21 L4 16.5 V7.5 Z M4 7.5 L12 12 L20 7.5 M12 12 V21")
    val Sphere = icon("sphere", "M12 3 A9 9 0 1 0 12 21 A9 9 0 1 0 12 3 M3 12 C6 16 18 16 21 12")
    val Cylinder = icon("cylinder", "M5 6 C5 2 19 2 19 6 C19 10 5 10 5 6 M5 6 V18 C5 22 19 22 19 18 V6")
    val Cone = icon("cone", "M12 3 L5 18 M12 3 L19 18 M5 18 C5 22 19 22 19 18 C19 14 5 14 5 18")
    val Plane = icon("plane", "M7 8 H21 L17 16 H3 Z")
    val Torus = icon("torus", "M12 6 C24 6 24 18 12 18 C0 18 0 6 12 6 M8 11 C10 14 14 14 16 11 M9.5 12.3 C11 10 13 10 14.5 12.3")
    val Icosphere = icon("icosphere", "M12 3 L20 8 V16 L12 21 L4 16 V8 Z M12 7 L17 15 H7 Z M12 3 V7 M20 8 L17 15 L20 16 M4 8 L7 15 L4 16 M12 21 L7 15 M12 21 L17 15 M4 8 L12 7 L20 8")
    val Capsule = icon("capsule", "M7 8 A5 5 0 0 1 17 8 V16 A5 5 0 0 1 7 16 Z M7 9 C9 11 15 11 17 9")
}
