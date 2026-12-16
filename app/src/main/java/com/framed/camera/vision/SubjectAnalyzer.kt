package com.framed.camera.vision

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.objects.DetectedObject
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Runs on-device ML Kit Object Detection on the CameraX ImageAnalysis stream
 * and emits the primary subject's normalized bounding box.
 */
class SubjectAnalyzer {
    private val options = ObjectDetectorOptions.Builder()
        .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
        .enableMultipleObjects()
        .build()

    private val detector = ObjectDetection.getClient(options)
    private val labeler = ImageLabeling.getClient(
        ImageLabelerOptions.Builder().setConfidenceThreshold(0.55f).build()
    )

    private val _primarySubject = MutableStateFlow<NormalizedRect?>(null)
    val primarySubject: StateFlow<NormalizedRect?> = _primarySubject.asStateFlow()

    private val _sceneInsight = MutableStateFlow<SceneInsight?>(null)
    val sceneInsight: StateFlow<SceneInsight?> = _sceneInsight.asStateFlow()

    @Volatile
    private var isProcessing = false
    private var frameCounter = 0

    @OptIn(ExperimentalGetImage::class)
    fun analyze(imageProxy: ImageProxy, isFrontCamera: Boolean) {
        val mediaImage = imageProxy.image
        if (mediaImage == null || isProcessing) {
            imageProxy.close()
            return
        }

        isProcessing = true
        val rotation = imageProxy.imageInfo.rotationDegrees
        val inputImage = InputImage.fromMediaImage(mediaImage, rotation)

        // Effective dimensions after rotation
        val rotatedWidth = if (rotation == 90 || rotation == 270) imageProxy.height else imageProxy.width
        val rotatedHeight = if (rotation == 90 || rotation == 270) imageProxy.width else imageProxy.height

        detector.process(inputImage)
            .addOnSuccessListener { objects ->
                _primarySubject.value = pickPrimarySubject(
                    objects = objects,
                    frameWidth = rotatedWidth.toFloat(),
                    frameHeight = rotatedHeight.toFloat(),
                    mirrorX = isFrontCamera
                )
            }
            .addOnFailureListener {
                _primarySubject.value = null
            }
            .addOnCompleteListener {
                frameCounter++
                if (frameCounter % 4 == 0) {
                    labeler.process(inputImage)
                        .addOnSuccessListener { labels ->
                            _sceneInsight.value = SceneAdvisor.analyzeLabels(labels)
                        }
                        .addOnCompleteListener {
                            isProcessing = false
                            imageProxy.close()
                        }
                } else {
                    isProcessing = false
                    imageProxy.close()
                }
            }
    }

    private fun pickPrimarySubject(
        objects: List<DetectedObject>,
        frameWidth: Float,
        frameHeight: Float,
        mirrorX: Boolean
    ): NormalizedRect? {
        if (objects.isEmpty() || frameWidth <= 0f || frameHeight <= 0f) return null

        val primary = objects.maxByOrNull { obj ->
            val box = obj.boundingBox
            val area = box.width() * box.height()
            val cx = box.centerX() / frameWidth
            val cy = box.centerY() / frameHeight
            val centerBias = 1f - ((cx - 0.5f) * (cx - 0.5f) + (cy - 0.5f) * (cy - 0.5f))
            area * centerBias.coerceAtLeast(0.2f)
        } ?: return null

        val b = primary.boundingBox
        val left = (b.left / frameWidth).coerceIn(0f, 1f)
        val right = (b.right / frameWidth).coerceIn(0f, 1f)
        val top = (b.top / frameHeight).coerceIn(0f, 1f)
        val bottom = (b.bottom / frameHeight).coerceIn(0f, 1f)

        return if (mirrorX) {
            NormalizedRect(1f - right, top, 1f - left, bottom).clamped()
        } else {
            NormalizedRect(left, top, right, bottom).clamped()
        }
    }

    fun close() {
        detector.close()
        labeler.close()
    }
}
