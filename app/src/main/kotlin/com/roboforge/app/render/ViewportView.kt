package com.roboforge.app.render

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.opengl.GLSurfaceView.EGLConfigChooser
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.roboforge.app.RenderQuality
import com.roboforge.editor.GestureInterpreter
import com.roboforge.editor.Pointer
import com.roboforge.editor.Viewport
import com.roboforge.editor.ViewportController
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay

/** The 3D viewport: an OpenGL ES 3 surface that forwards touches to the editor. */
@SuppressLint("ViewConstructor")
class ViewportView(
    context: Context,
    private val controller: ViewportController,
    private val quality: RenderQuality,
) : GLSurfaceView(context) {
    private val renderer = SceneRenderer()
    private val gestures = GestureInterpreter(controller, ViewConfiguration.get(context).scaledTouchSlop.toFloat())

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(MultisampleChooser(quality.samples))
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    fun submit(frame: RenderFrame) {
        renderer.frame = frame
        requestRender()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        val viewport = Viewport(w.toFloat(), h.toFloat(), resources.displayMetrics.density)
        controller.viewport = viewport
        renderer.viewport = viewport
        if (quality.scale < 1f) holder.setFixedSize((w * quality.scale).toInt(), (h * quality.scale).toInt())
        requestRender()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == View.VISIBLE) onResume() else onPause()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> gestures.down(event.x, event.y)
            MotionEvent.ACTION_POINTER_DOWN -> gestures.pointersChanged(pointers(event, -1))
            MotionEvent.ACTION_POINTER_UP -> gestures.pointersChanged(pointers(event, event.actionIndex))
            MotionEvent.ACTION_MOVE -> gestures.move(pointers(event, -1))
            MotionEvent.ACTION_UP -> {
                gestures.up()
                performClick()
            }
            MotionEvent.ACTION_CANCEL -> gestures.cancel()
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun pointers(event: MotionEvent, skip: Int) =
        (0 until event.pointerCount).filter { it != skip }.map { Pointer(event.getX(it), event.getY(it)) }

    private class MultisampleChooser(private val samples: Int) : EGLConfigChooser {
        override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
            for (s in listOf(samples, 0)) for (depth in listOf(24, 16)) {
                val attributes = intArrayOf(
                    EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                    EGL10.EGL_DEPTH_SIZE, depth,
                    0x3040, 0x40, // EGL_RENDERABLE_TYPE = EGL_OPENGL_ES3_BIT
                    EGL10.EGL_SAMPLE_BUFFERS, if (s > 0) 1 else 0,
                    EGL10.EGL_SAMPLES, s,
                    EGL10.EGL_NONE,
                )
                val configs = arrayOfNulls<EGLConfig>(1)
                val count = IntArray(1)
                if (egl.eglChooseConfig(display, attributes, configs, 1, count) && count[0] > 0) {
                    return configs[0]!!
                }
            }
            error("No suitable OpenGL ES 3 configuration")
        }
    }
}
