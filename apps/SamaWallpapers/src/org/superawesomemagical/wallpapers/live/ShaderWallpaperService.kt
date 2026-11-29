/*
 * Copyright (C) 2026 SuperAwesomeMagicalMobile
 * SPDX-License-Identifier: Apache-2.0
 */

package org.superawesomemagical.wallpapers.live

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.util.Log
import android.view.Choreographer
import android.view.MotionEvent
import android.view.SurfaceHolder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * SAM live wallpapers (D66): a full-screen fragment shader, drawn on its own thread.
 *
 * Kind to the battery: drawn at a reduced resolution (the soft scenes don't need more) and frame
 * rate, and nothing at all while the wallpaper is hidden or the screen is off.
 *
 * Every shader gets these uniforms:
 *   uRes     the surface size in pixels
 *   uTime    seconds, slowly increasing (wraps after a few hours)
 *   uReveal  0 -> 1 as the screen wakes up (a gentle fade in)
 *   uBloom   1 -> 0 after unlocking: the scene brightens and settles (SAM Linux's gentle overshoot)
 *   uScale   about 1.0: the slight zoom of the unlock animation
 *   uOffset  0..1, the home screen page (a little parallax)
 *   uTouch   x, y (0..1) and seconds since the last touch, for scenes that react to touch
 */
abstract class ShaderWallpaperService : WallpaperService() {

    /** The GLSL ES 1.00 fragment shader. */
    abstract val fragmentShader: String

    /** Fraction of the screen's resolution to draw at. */
    open val renderScale = 0.5f

    open val framesPerSecond = 30

    /** Whether touches on the home screen reach the shader (uTouch). */
    open val reactsToTouch = false

    override fun onCreateEngine(): Engine = ShaderEngine()

    inner class ShaderEngine : Engine() {
        private val thread = HandlerThread("sama-live-wallpaper").apply { start() }
        private val handler = Handler(thread.looper)
        private val epoch = SystemClock.uptimeMillis()

        // Touched only on the render thread.
        private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var context: EGLContext = EGL14.EGL_NO_CONTEXT
        private var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        private var config: EGLConfig? = null
        private var program = 0
        private var width = 0
        private var height = 0
        private var lastFrameNanos = 0L
        private var drawing = false

        // Set from the main thread, read on the render thread.
        @Volatile private var visible = false
        @Volatile private var revealStart = epoch
        @Volatile private var bloomStart = -1L
        @Volatile private var offset = 0.5f
        @Volatile private var touchX = -1f
        @Volatile private var touchY = -1f
        @Volatile private var touchTime = -100_000L

        private val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!visible || surface == EGL14.EGL_NO_SURFACE) {
                    drawing = false
                    return
                }
                val interval = 1_000_000_000L / framesPerSecond
                if (frameTimeNanos - lastFrameNanos >= interval - 2_000_000L) {
                    lastFrameNanos = frameTimeNanos
                    draw()
                }
                Choreographer.getInstance().postFrameCallback(this)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(reactsToTouch)
            val metrics = resources.displayMetrics
            val w = minOf(metrics.widthPixels, metrics.heightPixels)
            val h = maxOf(metrics.widthPixels, metrics.heightPixels)
            surfaceHolder.setFixedSize((w * renderScale).toInt(), (h * renderScale).toInt())
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            runOnRenderThread { setUp(holder) }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, w: Int, h: Int) {
            super.onSurfaceChanged(holder, format, w, h)
            runOnRenderThread {
                width = w
                height = h
                GLES20.glViewport(0, 0, w, h)
                draw()
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            // The surface must not be used once this returns.
            runOnRenderThread { tearDown() }
            super.onSurfaceDestroyed(holder)
        }

        override fun onVisibilityChanged(isVisible: Boolean) {
            visible = isVisible
            if (isVisible) handler.post { startDrawing() }
        }

        override fun onOffsetsChanged(xOffset: Float, yOffset: Float, xStep: Float, yStep: Float,
                xPixels: Int, yPixels: Int) {
            offset = xOffset
        }

        override fun onTouchEvent(event: MotionEvent) {
            if (event.actionMasked == MotionEvent.ACTION_DOWN ||
                event.actionMasked == MotionEvent.ACTION_MOVE) {
                val metrics = resources.displayMetrics
                touchX = event.x / metrics.widthPixels
                touchY = 1f - event.y / metrics.heightPixels
                touchTime = SystemClock.uptimeMillis()
            }
        }

        override fun onCommand(action: String?, x: Int, y: Int, z: Int, extras: Bundle?,
                resultRequested: Boolean): Bundle? {
            val now = SystemClock.uptimeMillis()
            when (action) {
                COMMAND_WAKING_UP -> revealStart = now
                COMMAND_KEYGUARD_GOING_AWAY -> bloomStart = now
                COMMAND_KEYGUARD_APPEARING -> bloomStart = -1L
            }
            return super.onCommand(action, x, y, z, extras, resultRequested)
        }

        override fun onDestroy() {
            visible = false
            runOnRenderThread { release() }
            thread.quitSafely()
            super.onDestroy()
        }

        private fun runOnRenderThread(block: () -> Unit) {
            val done = CountDownLatch(1)
            handler.post {
                try {
                    block()
                } catch (e: RuntimeException) {
                    Log.w(TAG, "Live wallpaper: ${e.message}", e)
                } finally {
                    done.countDown()
                }
            }
            done.await(2, TimeUnit.SECONDS)
        }

        private fun startDrawing() {
            if (drawing || surface == EGL14.EGL_NO_SURFACE) return
            drawing = true
            lastFrameNanos = 0L
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }

        private fun setUp(holder: SurfaceHolder) {
            if (display == EGL14.EGL_NO_DISPLAY) {
                display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
                val version = IntArray(2)
                check(EGL14.eglInitialize(display, version, 0, version, 1)) { "eglInitialize" }
                val attributes = intArrayOf(
                    EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_NONE,
                )
                val configs = arrayOfNulls<EGLConfig>(1)
                val count = IntArray(1)
                check(EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0) &&
                    count[0] > 0) { "eglChooseConfig" }
                config = configs[0]
                context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT,
                    intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
            }
            surface = EGL14.eglCreateWindowSurface(display, config, holder.surface,
                intArrayOf(EGL14.EGL_NONE), 0)
            check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "eglMakeCurrent" }
            if (program == 0) program = buildProgram()
            if (visible) startDrawing()
        }

        private fun tearDown() {
            drawing = false
            if (display == EGL14.EGL_NO_DISPLAY) return
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE,
                EGL14.EGL_NO_CONTEXT)
            if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
            surface = EGL14.EGL_NO_SURFACE
        }

        /** Everything, when the engine goes away (the context is kept between surfaces). */
        private fun release() {
            tearDown()
            if (display == EGL14.EGL_NO_DISPLAY) return
            if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
            EGL14.eglTerminate(display)
            context = EGL14.EGL_NO_CONTEXT
            display = EGL14.EGL_NO_DISPLAY
            program = 0
            uniforms.clear()
        }

        private fun buildProgram(): Int {
            fun compile(type: Int, source: String): Int {
                val shader = GLES20.glCreateShader(type)
                GLES20.glShaderSource(shader, source)
                GLES20.glCompileShader(shader)
                val ok = IntArray(1)
                GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, ok, 0)
                check(ok[0] != 0) { "shader: " + GLES20.glGetShaderInfoLog(shader) }
                return shader
            }
            val p = GLES20.glCreateProgram()
            GLES20.glAttachShader(p, compile(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER))
            GLES20.glAttachShader(p, compile(GLES20.GL_FRAGMENT_SHADER, fragmentShader))
            GLES20.glBindAttribLocation(p, 0, "aPos")
            GLES20.glLinkProgram(p)
            val ok = IntArray(1)
            GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0)
            check(ok[0] != 0) { "link: " + GLES20.glGetProgramInfoLog(p) }
            return p
        }

        private fun draw() {
            if (surface == EGL14.EGL_NO_SURFACE || program == 0 || width == 0) return
            val now = SystemClock.uptimeMillis()
            GLES20.glUseProgram(program)
            GLES20.glUniform2f(uniform("uRes"), width.toFloat(), height.toFloat())
            GLES20.glUniform1f(uniform("uTime"), ((now - epoch) % 10_800_000L) / 1000f)
            val reveal = ((now - revealStart) / REVEAL_MS.toFloat()).coerceIn(0f, 1f)
            GLES20.glUniform1f(uniform("uReveal"), Easing.standard(reveal))
            val bloomT = if (bloomStart < 0) 1f else ((now - bloomStart) / BLOOM_MS.toFloat()).coerceIn(0f, 1f)
            val settle = Easing.samaSpatial(bloomT) // overshoots a little past 1, then settles
            GLES20.glUniform1f(uniform("uBloom"), (1f - bloomT) * (1f - bloomT))
            GLES20.glUniform1f(uniform("uScale"), 1f + 0.06f * (1f - settle))
            GLES20.glUniform1f(uniform("uOffset"), offset)
            GLES20.glUniform3f(uniform("uTouch"), touchX, touchY, (now - touchTime) / 1000f)
            GLES20.glEnableVertexAttribArray(0)
            GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, QUAD)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            EGL14.eglSwapBuffers(display, surface)
        }

        private val uniforms = HashMap<String, Int>()
        private fun uniform(name: String): Int =
            uniforms.getOrPut(name) { GLES20.glGetUniformLocation(program, name) }
    }

    companion object {
        private const val TAG = "SamaLiveWallpaper"
        private const val REVEAL_MS = 800L
        private const val BLOOM_MS = 650L

        // WallpaperManager's commands (spelled out: some are hidden from the SDK).
        private const val COMMAND_WAKING_UP = "android.wallpaper.wakingup"
        private const val COMMAND_KEYGUARD_GOING_AWAY = "android.wallpaper.keyguardgoingaway"
        private const val COMMAND_KEYGUARD_APPEARING = "android.wallpaper.keyguardappearing"

        private const val VERTEX_SHADER = """
            attribute vec2 aPos;
            void main() { gl_Position = vec4(aPos, 0.0, 1.0); }
        """

        private val QUAD = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder())
            .asFloatBuffer().apply { put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)); position(0) }
    }
}
