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
 * Kind to the battery: the scene is drawn into a smaller offscreen image (the soft scenes don't
 * need full resolution) and stretched to the screen, at a reduced frame rate, and nothing at all
 * is drawn while the wallpaper is hidden or the screen is off. (A wallpaper's surface can't be
 * given a smaller fixed size: Android refuses, so the scaling happens here.)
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
        private var blitProgram = 0
        private var frameBuffer = 0
        private var frameTexture = 0
        private var width = 0
        private var height = 0
        private var sceneWidth = 0
        private var sceneHeight = 0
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
                resizeFrame()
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
            if (program == 0) program = buildProgram(VERTEX_SHADER, fragmentShader)
            if (blitProgram == 0) blitProgram = buildProgram(BLIT_VERTEX_SHADER, BLIT_FRAGMENT_SHADER)
            if (width > 0) resizeFrame()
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
            blitProgram = 0
            frameBuffer = 0
            frameTexture = 0
            sceneWidth = 0
            uniforms.clear()
        }

        /** The offscreen image the scene is drawn into: renderScale of the screen's size. */
        private fun resizeFrame() {
            if (width == 0 || height == 0) return
            val w = maxOf(1, (width * renderScale).toInt())
            val h = maxOf(1, (height * renderScale).toInt())
            if (frameBuffer != 0 && w == sceneWidth && h == sceneHeight) return
            if (frameTexture == 0) {
                val ids = IntArray(1)
                GLES20.glGenTextures(1, ids, 0)
                frameTexture = ids[0]
                GLES20.glGenFramebuffers(1, ids, 0)
                frameBuffer = ids[0]
            }
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, frameTexture)
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA,
                GLES20.GL_UNSIGNED_BYTE, null)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, frameBuffer)
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
                GLES20.GL_TEXTURE_2D, frameTexture, 0)
            val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            check(status == GLES20.GL_FRAMEBUFFER_COMPLETE) { "framebuffer status $status" }
            sceneWidth = w
            sceneHeight = h
        }

        private fun buildProgram(vertexSource: String, fragmentSource: String): Int {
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
            GLES20.glAttachShader(p, compile(GLES20.GL_VERTEX_SHADER, vertexSource))
            GLES20.glAttachShader(p, compile(GLES20.GL_FRAGMENT_SHADER, fragmentSource))
            GLES20.glBindAttribLocation(p, 0, "aPos")
            GLES20.glLinkProgram(p)
            val ok = IntArray(1)
            GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0)
            check(ok[0] != 0) { "link: " + GLES20.glGetProgramInfoLog(p) }
            return p
        }

        private fun draw() {
            if (surface == EGL14.EGL_NO_SURFACE || program == 0 || frameBuffer == 0) return
            val now = SystemClock.uptimeMillis()
            // 1. The scene, into the small offscreen image.
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, frameBuffer)
            GLES20.glViewport(0, 0, sceneWidth, sceneHeight)
            GLES20.glUseProgram(program)
            GLES20.glUniform2f(uniform("uRes"), sceneWidth.toFloat(), sceneHeight.toFloat())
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
            // 2. Stretched to the screen, smoothly.
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, width, height)
            GLES20.glUseProgram(blitProgram)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, frameTexture)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(blitProgram, "uTex"), 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            if (!EGL14.eglSwapBuffers(display, surface)) {
                Log.w(TAG, "eglSwapBuffers failed: 0x" + Integer.toHexString(EGL14.eglGetError()))
            }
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

        private const val BLIT_VERTEX_SHADER = """
            attribute vec2 aPos;
            varying vec2 vUv;
            void main() {
                vUv = aPos * 0.5 + 0.5;
                gl_Position = vec4(aPos, 0.0, 1.0);
            }
        """

        private const val BLIT_FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vUv;
            uniform sampler2D uTex;
            void main() { gl_FragColor = texture2D(uTex, vUv); }
        """

        private val QUAD = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder())
            .asFloatBuffer().apply { put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)); position(0) }
    }
}
