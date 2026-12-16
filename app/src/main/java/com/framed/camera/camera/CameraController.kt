package com.framed.camera.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.hardware.camera2.CaptureRequest
import android.util.Range
import android.view.MotionEvent
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.LifecycleOwner
import com.framed.camera.vision.SubjectAnalyzer
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Manages CameraX UseCases (Preview, ImageCapture, ImageAnalysis) and Camera2Interop manual controls.
 */
class CameraController(
    private val context: Context,
    private val subjectAnalyzer: SubjectAnalyzer
) {
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var previewView: PreviewView? = null

    @OptIn(ExperimentalCamera2Interop::class)
    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        lensFacing: Int,
        flashMode: Int,
        rawSensorTuning: Boolean,
        manualExposure: ManualExposureState,
        onExposureRangeReady: (IntRange) -> Unit,
        onZoomRangeReady: (minZoom: Float, maxZoom: Float, currentZoom: Float) -> Unit
    ) {
        this.previewView = previewView
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val provider = future.get()
            cameraProvider = provider

            val previewBuilder = Preview.Builder()
            val captureBuilder = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .setFlashMode(flashMode)

            if (rawSensorTuning) {
                applyRawSensorTuning(captureBuilder)
            }
            if (manualExposure.isManual) {
                applyManualCaptureOptions(captureBuilder, manualExposure)
            }

            val preview = previewBuilder.build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }
            val capture = captureBuilder.build()
            imageCapture = capture

            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also {
                    it.setAnalyzer(analysisExecutor) { imageProxy ->
                        subjectAnalyzer.analyze(
                            imageProxy = imageProxy,
                            isFrontCamera = lensFacing == CameraSelector.LENS_FACING_FRONT
                        )
                    }
                }

            val selector = CameraSelector.Builder()
                .requireLensFacing(lensFacing)
                .build()

            provider.unbindAll()
            camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, capture, analysis)

            camera?.cameraInfo?.exposureState?.exposureCompensationRange?.let { range: Range<Int> ->
                onExposureRangeReady(range.lower..range.upper)
            }
            camera?.cameraInfo?.zoomState?.value?.let { zs ->
                onZoomRangeReady(zs.minZoomRatio, zs.maxZoomRatio, zs.zoomRatio)
            }
            applyLiveExposure(manualExposure)
        }, ContextCompat.getMainExecutor(context))
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun applyRawSensorTuning(builder: ImageCapture.Builder) {
        val extender = Camera2Interop.Extender(builder)
        extender.setCaptureRequestOption(
            CaptureRequest.NOISE_REDUCTION_MODE,
            CaptureRequest.NOISE_REDUCTION_MODE_OFF
        )
        extender.setCaptureRequestOption(
            CaptureRequest.EDGE_MODE,
            CaptureRequest.EDGE_MODE_OFF
        )
        extender.setCaptureRequestOption(
            CaptureRequest.CONTROL_SCENE_MODE,
            CaptureRequest.CONTROL_SCENE_MODE_DISABLED
        )
        extender.setCaptureRequestOption(
            CaptureRequest.CONTROL_EFFECT_MODE,
            CaptureRequest.CONTROL_EFFECT_MODE_OFF
        )
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun applyManualCaptureOptions(
        builder: ImageCapture.Builder,
        manual: ManualExposureState
    ) {
        val extender = Camera2Interop.Extender(builder)
        extender.setCaptureRequestOption(
            CaptureRequest.CONTROL_AE_MODE,
            CaptureRequest.CONTROL_AE_MODE_OFF
        )
        extender.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, manual.iso)
        extender.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, manual.shutterSpeedNs)
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun applyLiveExposure(manual: ManualExposureState) {
        val cam = camera ?: return
        val cam2Control = Camera2CameraControl.from(cam.cameraControl)
        if (manual.isManual) {
            val options = CaptureRequestOptions.Builder()
                .setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CaptureRequest.CONTROL_AE_MODE_OFF
                )
                .setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, manual.iso)
                .setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, manual.shutterSpeedNs)
                .build()
            cam2Control.setCaptureRequestOptions(options)
        } else {
            val options = CaptureRequestOptions.Builder()
                .setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CaptureRequest.CONTROL_AE_MODE_ON
                )
                .build()
            cam2Control.setCaptureRequestOptions(options)
            cam.cameraControl.setExposureCompensationIndex(manual.exposureCompensationIndex)
        }
    }

    fun setZoomRatio(ratio: Float) {
        val cam = camera ?: return
        val zs = cam.cameraInfo.zoomState.value ?: return
        cam.cameraControl.setZoomRatio(ratio.coerceIn(zs.minZoomRatio, zs.maxZoomRatio))
    }

    fun setFlashMode(mode: Int) {
        imageCapture?.flashMode = mode
    }

    fun tapToFocus(x: Float, y: Float) {
        val pv = previewView ?: return
        val cam = camera ?: return
        val point = pv.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()
        cam.cameraControl.startFocusAndMetering(action)
    }

    fun capturePhoto(
        aspectRatio: AspectRatioMode,
        lensFacing: Int,
        onCaptured: (File) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        val capture = imageCapture ?: run {
            onError(IllegalStateException("Camera not bound"))
            return
        }
        val rawFile = File(context.cacheDir, "framed_raw_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(rawFile).build()

        capture.takePicture(
            outputOptions,
            analysisExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    try {
                        val croppedFile = cropAndPreserveExif(
                            source = rawFile,
                            aspectRatio = aspectRatio,
                            mirrorHorizontal = lensFacing == CameraSelector.LENS_FACING_FRONT
                        )
                        onCaptured(croppedFile)
                    } catch (t: Throwable) {
                        onError(t)
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    onError(exception)
                }
            }
        )
    }

    private fun cropAndPreserveExif(
        source: File,
        aspectRatio: AspectRatioMode,
        mirrorHorizontal: Boolean
    ): File {
        val srcExif = ExifInterface(source.absolutePath)
        val orientation = srcExif.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
        val bitmap = BitmapFactory.decodeFile(source.absolutePath)
            ?: throw IllegalStateException("Failed to decode captured JPEG")

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        }
        if (mirrorHorizontal) {
            matrix.postScale(-1f, 1f)
        }

        val oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (oriented != bitmap) bitmap.recycle()

        val targetRatio = aspectRatio.ratio
        val currentRatio = oriented.width.toFloat() / oriented.height.toFloat()
        val cropW: Int
        val cropH: Int
        if (currentRatio > targetRatio) {
            cropH = oriented.height
            cropW = (cropH * targetRatio).roundToInt().coerceAtMost(oriented.width)
        } else {
            cropW = oriented.width
            cropH = (cropW / targetRatio).roundToInt().coerceAtMost(oriented.height)
        }
        val left = ((oriented.width - cropW) / 2).coerceAtLeast(0)
        val top = ((oriented.height - cropH) / 2).coerceAtLeast(0)

        val cropped = Bitmap.createBitmap(oriented, left, top, cropW, cropH)
        if (cropped != oriented) oriented.recycle()

        val outFile = File(context.cacheDir, "framed_capture_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { fos ->
            cropped.compress(Bitmap.CompressFormat.JPEG, 98, fos)
        }
        cropped.recycle()

        // Copy key EXIF tags into the cropped output so Film Lab Specs border can read them.
        val outExif = ExifInterface(outFile.absolutePath)
        val tagsToCopy = listOf(
            ExifInterface.TAG_FOCAL_LENGTH,
            ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
            ExifInterface.TAG_EXPOSURE_TIME,
            ExifInterface.TAG_F_NUMBER,
            ExifInterface.TAG_DATETIME_ORIGINAL,
            ExifInterface.TAG_MODEL
        )
        for (tag in tagsToCopy) {
            srcExif.getAttribute(tag)?.let { outExif.setAttribute(tag, it) }
        }
        outExif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
        outExif.saveAttributes()
        source.delete()
        return outFile
    }

    fun release() {
        cameraProvider?.unbindAll()
        analysisExecutor.shutdown()
    }
}
