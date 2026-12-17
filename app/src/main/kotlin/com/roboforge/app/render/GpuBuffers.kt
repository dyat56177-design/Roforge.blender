package com.roboforge.app.render

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** One vertex array with float3 attributes in locations 0, 1, ... */
internal class GpuBuffers(vararg attributes: FloatArray) {
    private val vao = IntArray(1)
    private val vbos = IntArray(attributes.size)
    val count = attributes[0].size / 3

    init {
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glBindVertexArray(vao[0])
        GLES30.glGenBuffers(vbos.size, vbos, 0)
        attributes.forEachIndexed { index, data ->
            val buffer = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            buffer.put(data)
            buffer.position(0)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbos[index])
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, buffer, GLES30.GL_STATIC_DRAW)
            GLES30.glEnableVertexAttribArray(index)
            GLES30.glVertexAttribPointer(index, 3, GLES30.GL_FLOAT, false, 0, 0)
        }
        GLES30.glBindVertexArray(0)
    }

    fun draw(primitive: Int, first: Int = 0, vertices: Int = count) {
        GLES30.glBindVertexArray(vao[0])
        GLES30.glDrawArrays(primitive, first, vertices)
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        GLES30.glDeleteBuffers(vbos.size, vbos, 0)
        GLES30.glDeleteVertexArrays(1, vao, 0)
    }
}

internal class ShaderProgram(vertex: String, fragment: String) {
    private val id = GLES30.glCreateProgram()
    private val locations = HashMap<String, Int>()

    init {
        val v = compile(GLES30.GL_VERTEX_SHADER, vertex)
        val f = compile(GLES30.GL_FRAGMENT_SHADER, fragment)
        GLES30.glAttachShader(id, v)
        GLES30.glAttachShader(id, f)
        GLES30.glLinkProgram(id)
        val status = IntArray(1)
        GLES30.glGetProgramiv(id, GLES30.GL_LINK_STATUS, status, 0)
        check(status[0] != 0) { "Shader link failed: " + GLES30.glGetProgramInfoLog(id) }
        GLES30.glDeleteShader(v)
        GLES30.glDeleteShader(f)
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        check(status[0] != 0) { "Shader compile failed: " + GLES30.glGetShaderInfoLog(shader) }
        return shader
    }

    fun use() = GLES30.glUseProgram(id)

    fun uniform(name: String) = locations.getOrPut(name) { GLES30.glGetUniformLocation(id, name) }
}
