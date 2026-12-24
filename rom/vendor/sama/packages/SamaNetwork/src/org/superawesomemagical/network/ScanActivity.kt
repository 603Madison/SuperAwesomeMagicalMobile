// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.SurfaceTexture
import android.os.Bundle
import android.util.Size
import android.view.Gravity
import android.view.Surface
import android.view.TextureView
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import com.google.zxing.PlanarYUVLuminanceSource
import java.util.concurrent.Executors

/**
 * Scans a WireGuard QR code (the kind `qrencode -t ansiutf8 < wg0.conf` or a VPN server's web
 * page shows) or a homelab profile (D93). Returns the text in [EXTRA_TEXT].
 */
class ScanActivity : ComponentActivity() {
    private lateinit var textureView: TextureView
    private lateinit var hint: TextView
    private val analyzer = Executors.newSingleThreadExecutor()
    private var pending: SurfaceRequest? = null
    private var bufferSize: Size? = null
    @Volatile private var finished = false

    private val askCamera =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera() else finish()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        textureView = TextureView(this)
        hint = TextView(this).apply {
            text = getString(R.string.scan_hint)
            setTextColor(Color.WHITE)
            textSize = 18f
            gravity = Gravity.CENTER
            val pad = (24 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad * 2)
            setBackgroundColor(0x99000000.toInt())
        }
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(textureView, FrameLayout.LayoutParams(-1, -1))
            addView(hint, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        })
        textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) = provide()
            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = fitPreview()
            override fun onSurfaceTextureDestroyed(st: SurfaceTexture) = true
            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
        }
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            askCamera.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = future.get()
            val preview = Preview.Builder().build()
            preview.setSurfaceProvider(ContextCompat.getMainExecutor(this)) { request ->
                pending = request
                provide()
            }
            // The default is 640 x 480. A homelab profile's code can be more than 130 squares wide,
            // and at that size it's only read when it nearly fills the picture.
            val sharp = ResolutionStrategy(
                Size(1920, 1080), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(
                    ResolutionSelector.Builder().setResolutionStrategy(sharp).build())
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(analyzer) { image -> analyze(image) }
            provider.unbindAll()
            provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
        }, ContextCompat.getMainExecutor(this))
    }

    /** Hands the camera our surface once both are ready. */
    private fun provide() {
        val request = pending ?: return
        val texture = textureView.surfaceTexture ?: return
        pending = null
        bufferSize = request.resolution
        texture.setDefaultBufferSize(request.resolution.width, request.resolution.height)
        val surface = Surface(texture)
        request.provideSurface(surface, ContextCompat.getMainExecutor(this)) { surface.release() }
        fitPreview()
    }

    /**
     * Fills the view without stretching. The camera's landscape buffer shows upright in a portrait
     * view (the camera sets that up for texture surfaces), so the picture is buffer height wide
     * and buffer width tall; scale it to cover the view, centred.
     */
    private fun fitPreview() {
        val size = bufferSize ?: return
        val vw = textureView.width.toFloat()
        val vh = textureView.height.toFloat()
        if (vw == 0f || vh == 0f) return
        val contentW = minOf(size.width, size.height).toFloat()
        val contentH = maxOf(size.width, size.height).toFloat()
        val scale = maxOf(vw / contentW, vh / contentH)
        val matrix = android.graphics.Matrix()
        matrix.setScale(contentW * scale / vw, contentH * scale / vh, vw / 2, vh / 2)
        textureView.setTransform(matrix)
    }

    private fun analyze(image: ImageProxy) {
        image.use {
            if (finished) return
            val plane = it.planes[0]
            val data = ByteArray(plane.buffer.remaining()).also { bytes -> plane.buffer.get(bytes) }
            val source = PlanarYUVLuminanceSource(
                data, plane.rowStride, it.height, 0, 0, it.width, it.height, false)
            val text = QrCodes.decode(source) ?: return
            if (!HomelabProfile.looksLikeOne(text) && Profiles.problem(text) != null) {
                runOnUiThread { hint.text = getString(R.string.scan_not_wireguard) }
                return
            }
            finished = true
            runOnUiThread {
                setResult(RESULT_OK, Intent().putExtra(EXTRA_TEXT, text))
                finish()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        analyzer.shutdown()
    }

    companion object {
        const val EXTRA_TEXT = "text"
    }
}
