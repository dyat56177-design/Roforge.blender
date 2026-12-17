package com.roboforge.editor

import kotlin.math.hypot

data class Pointer(val x: Float, val y: Float)

interface GestureListener {
    fun beginHandle(x: Float, y: Float): Boolean
    fun dragHandle(x: Float, y: Float)
    fun endHandle(cancelled: Boolean)
    fun orbit(dx: Float, dy: Float)
    fun pan(dx: Float, dy: Float)
    fun zoom(factor: Float)
    fun tap(x: Float, y: Float)
}

/**
 * Platform-independent touch handling: one finger drags a gizmo handle or orbits, a short touch
 * selects, two fingers pan and pinch. [slop] is the movement in pixels that turns a tap into a drag.
 */
class GestureInterpreter(private val listener: GestureListener, var slop: Float) {
    private enum class State { IDLE, PENDING, HANDLE, ORBIT, MULTI, DONE }

    private var state = State.IDLE
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var lastSpan = 0f
    private var handleMoved = false

    fun down(x: Float, y: Float) {
        downX = x
        downY = y
        lastX = x
        lastY = y
        handleMoved = false
        state = if (listener.beginHandle(x, y)) State.HANDLE else State.PENDING
    }

    /** Call when a finger is added or lifted while others stay down, with the remaining pointers. */
    fun pointersChanged(pointers: List<Pointer>) {
        if (state == State.HANDLE) listener.endHandle(cancelled = true)
        // After pinching, the last remaining finger must not start orbiting or count as a tap.
        state = if (pointers.size >= 2) State.MULTI else State.DONE
        if (state == State.MULTI) remember(pointers)
    }

    fun move(pointers: List<Pointer>) {
        val first = pointers.firstOrNull() ?: return
        when (state) {
            State.HANDLE -> {
                // Finger jitter must not nudge the object.
                if (hypot(first.x - downX, first.y - downY) > slop) handleMoved = true
                if (handleMoved) listener.dragHandle(first.x, first.y)
            }
            State.PENDING -> if (hypot(first.x - downX, first.y - downY) > slop) {
                state = State.ORBIT
                lastX = first.x
                lastY = first.y
            }
            State.ORBIT -> {
                listener.orbit(first.x - lastX, first.y - lastY)
                lastX = first.x
                lastY = first.y
            }
            State.MULTI -> if (pointers.size >= 2) {
                val (cx, cy, span) = measure(pointers)
                listener.pan(cx - lastX, cy - lastY)
                if (lastSpan > 1f && span > 1f) listener.zoom(span / lastSpan)
                remember(pointers)
            }
            State.IDLE, State.DONE -> {}
        }
    }

    fun up() {
        when (state) {
            State.HANDLE -> {
                listener.endHandle(cancelled = !handleMoved)
                // A tap that happened to land on a handle still selects what is under it.
                if (!handleMoved) listener.tap(downX, downY)
            }
            State.PENDING -> listener.tap(downX, downY)
            else -> {}
        }
        state = State.IDLE
    }

    fun cancel() {
        if (state == State.HANDLE) listener.endHandle(cancelled = true)
        state = State.IDLE
    }

    private fun measure(p: List<Pointer>) =
        Triple((p[0].x + p[1].x) / 2f, (p[0].y + p[1].y) / 2f, hypot(p[0].x - p[1].x, p[0].y - p[1].y))

    private fun remember(p: List<Pointer>) {
        val (cx, cy, span) = measure(p)
        lastX = cx
        lastY = cy
        lastSpan = span
    }
}
