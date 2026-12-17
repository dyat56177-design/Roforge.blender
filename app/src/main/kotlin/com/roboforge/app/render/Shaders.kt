package com.roboforge.app.render

internal object Shaders {
    const val LIT_VERTEX = """#version 300 es
layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec3 aNormal;
uniform mat4 uMvp;
uniform mat3 uNormalMatrix;
out vec3 vNormal;
void main() {
    vNormal = uNormalMatrix * aNormal;
    gl_Position = uMvp * vec4(aPosition, 1.0);
}
"""

    const val LIT_FRAGMENT = """#version 300 es
precision mediump float;
in vec3 vNormal;
uniform vec3 uColor;
uniform vec3 uLightDirection;
uniform float uIntensity;
uniform float uAmbient;
uniform float uHighlight;
out vec4 fragColor;
void main() {
    vec3 n = normalize(vNormal);
    if (!gl_FrontFacing) n = -n;
    float ambient = uAmbient * mix(0.6, 1.3, n.y * 0.5 + 0.5);
    float diffuse = max(dot(n, uLightDirection), 0.0) * uIntensity;
    vec3 color = uColor * (ambient + diffuse) + vec3(0.13, 0.83, 0.93) * uHighlight;
    fragColor = vec4(color, 1.0);
}
"""

    const val FLAT_VERTEX = """#version 300 es
layout(location = 0) in vec3 aPosition;
uniform mat4 uMvp;
void main() {
    gl_Position = uMvp * vec4(aPosition, 1.0);
}
"""

    const val FLAT_FRAGMENT = """#version 300 es
precision mediump float;
uniform vec4 uColor;
out vec4 fragColor;
void main() {
    fragColor = uColor;
}
"""
}
