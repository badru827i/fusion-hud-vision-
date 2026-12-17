package com.aidetect.hud

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions

data class DetectionBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val label: String,
    val confidence: Float
)

class LiveObjectAnalyzer(
    private val onDetections: (List<DetectionBox>) -> Unit
) : ImageAnalysis.Analyzer {
    private val detector = ObjectDetection.getClient(
        ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()
    )

    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }
        val rotation = imageProxy.imageInfo.rotationDegrees
        val input = InputImage.fromMediaImage(mediaImage, rotation)
        val frameWidth = if (rotation == 90 || rotation == 270) imageProxy.height.toFloat() else imageProxy.width.toFloat()
        val frameHeight = if (rotation == 90 || rotation == 270) imageProxy.width.toFloat() else imageProxy.height.toFloat()

        detector.process(input)
            .addOnSuccessListener { objects ->
                val boxes = objects.map { obj ->
                    val rect = obj.boundingBox
                    val label = obj.labels.firstOrNull()?.text ?: "Object"
                    val confidence = obj.labels.firstOrNull()?.confidence ?: 0f
                    DetectionBox(
                        (rect.left / frameWidth).coerceIn(0f, 1f),
                        (rect.top / frameHeight).coerceIn(0f, 1f),
                        (rect.right / frameWidth).coerceIn(0f, 1f),
                        (rect.bottom / frameHeight).coerceIn(0f, 1f),
                        label,
                        confidence
                    )
                }
                onDetections(boxes)
            }
            .addOnFailureListener { onDetections(emptyList()) }
            .addOnCompleteListener { imageProxy.close() }
    }

    fun close() = detector.close()
}