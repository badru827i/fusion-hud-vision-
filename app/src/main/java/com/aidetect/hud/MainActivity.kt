package com.aidetect.hud

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private lateinit var previewView: PreviewView
    private lateinit var hud: HudOverlayView
    private lateinit var detectionOverlay: DetectionOverlayView
    private lateinit var radioMonitor: RadioSignalMonitor
    private lateinit var cameraExecutor: ExecutorService
    private var objectAnalyzer: LiveObjectAnalyzer? = null

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startCamera() else hud.setCameraState(false)
    }
    private val phonePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        radioMonitor.start()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)

        cameraExecutor = Executors.newSingleThreadExecutor()
        previewView = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        hud = HudOverlayView(this)
        detectionOverlay = DetectionOverlayView(this)
        radioMonitor = RadioSignalMonitor(this) { value ->
            runOnUiThread { hud.setRadioTelemetry(value) }
        }
        setContentView(FrameLayout(this).apply {
            addView(previewView, FrameLayout.LayoutParams(-1, -1))
            addView(hud, FrameLayout.LayoutParams(-1, -1))
            addView(detectionOverlay, FrameLayout.LayoutParams(-1, -1))
        })

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCamera()
        else permission.launch(Manifest.permission.CAMERA)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
            radioMonitor.start()
        } else {
            phonePermission.launch(Manifest.permission.READ_PHONE_STATE)
        }
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            runCatching {
                val provider = future.get()
                val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                objectAnalyzer?.close()
                objectAnalyzer = LiveObjectAnalyzer { boxes ->
                    runOnUiThread { detectionOverlay.setDetections(boxes); hud.setDetectedObjects(boxes) }
                }
                analysis.setAnalyzer(cameraExecutor, objectAnalyzer!!)
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                hud.setCameraState(true)
            }.onFailure {
                hud.setCameraState(false)
                detectionOverlay.setStatus("CAMERA / AI INITIALIZATION ERROR")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onDestroy() {
        radioMonitor.stop()
        objectAnalyzer?.close()
        cameraExecutor.shutdown()
        super.onDestroy()
    }
}