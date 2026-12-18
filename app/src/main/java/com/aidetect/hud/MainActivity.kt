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
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private lateinit var previewView: PreviewView
    private lateinit var hud: HudOverlayView
    private lateinit var analysisExecutor: ExecutorService
    private val detectorDelegate = lazy {
        val options = ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()
        ObjectDetection.getClient(options)
    }
    private val detector by detectorDelegate

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCamera() else hud.setCameraState(false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        analysisExecutor = Executors.newSingleThreadExecutor()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)

        previewView = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        hud = HudOverlayView(this)
        setContentView(FrameLayout(this).apply {
            addView(previewView, FrameLayout.LayoutParams(-1, -1))
            addView(hud, FrameLayout.LayoutParams(-1, -1))
        })

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            permission.launch(Manifest.permission.CAMERA)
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
                    .also { useCase ->
                        useCase.setAnalyzer(analysisExecutor) { proxy ->
                            val mediaImage = proxy.image
                            if (mediaImage == null) {
                                proxy.close()
                            } else {
                                val rotation = proxy.imageInfo.rotationDegrees
                                val input = InputImage.fromMediaImage(mediaImage, rotation)
                                val frameWidth = if (rotation == 90 || rotation == 270) proxy.height else proxy.width
                                val frameHeight = if (rotation == 90 || rotation == 270) proxy.width else proxy.height
                                detector.process(input)
                                    .addOnSuccessListener { objects ->
                                        val items = objects.map { obj ->
                                            val bestLabel = obj.labels.maxByOrNull { it.confidence }
                                            DetectionItem(
                                                left = obj.boundingBox.left.toFloat(),
                                                top = obj.boundingBox.top.toFloat(),
                                                right = obj.boundingBox.right.toFloat(),
                                                bottom = obj.boundingBox.bottom.toFloat(),
                                                label = bestLabel?.text ?: "OBJECT",
                                                confidence = bestLabel?.confidence,
                                                trackingId = obj.trackingId
                                            )
                                        }
                                        runOnUiThread { hud.setDetections(items, frameWidth, frameHeight) }
                                    }
                                    .addOnFailureListener {
                                        runOnUiThread { hud.setInferenceError(true) }
                                    }
                                    .addOnCompleteListener { proxy.close() }
                            }
                        }
                    }
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                hud.setCameraState(true)
            }.onFailure { hud.setCameraState(false) }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onDestroy() {
        if (::analysisExecutor.isInitialized) analysisExecutor.shutdown()
        if (::hud.isInitialized) hud.setCameraState(false)
        if (detectorDelegate.isInitialized()) detector.close()
        super.onDestroy()
    }
}