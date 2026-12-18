package com.aidetect.hud

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions

/**
 * On-device, streaming object detection. Results are classifications only;
 * this deliberately does not invent physical distance or 3D depth.
 */
class ObjectDetectionAnalyzer(
    private val onResults: (List<VisionDetection>) -> Unit,
    private val onError: () -> Unit
) : ImageAnalysis.Analyzer, AutoCloseable {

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

        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        detector.process(image)
            .addOnSuccessListener { objects ->
                val items = objects.mapNotNull { detected ->
                    val label = detected.labels.maxByOrNull { it.confidence }
                    val name = label?.text?.takeIf { it.isNotBlank() } ?: "OBJECT"
                    val confidence = label?.confidence ?: 0f
                    VisionDetection(
                        label = name.uppercase(),
                        confidence = confidence,
                        centerX = (detected.boundingBox.centerX().toFloat() / imageProxy.width)
                            .coerceIn(0f, 1f)
                    )
                }.sortedByDescending { it.confidence }.take(4)
                onResults(items)
            }
            .addOnFailureListener { onError() }
            .addOnCompleteListener { imageProxy.close() }
    }

    override fun close() {
        detector.close()
    }
}
