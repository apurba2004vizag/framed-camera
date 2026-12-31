package com.framed.camera.camera

import android.content.Context
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.util.Log
import android.util.Range
import android.os.Build
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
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
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.LifecycleOwner
import com.framed.camera.editor.ExifSpecsFormatter
import com.framed.camera.editor.MediaStoreExporter
import com.framed.camera.vision.SubjectAnalyzer
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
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
    private var extensionsManager: ExtensionsManager? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var previewView: PreviewView? = null
    private var sensorPhysicalSizeMm: Pair<Double, Double>? = null
    private val bindGeneration = AtomicInteger()

    @OptIn(ExperimentalCamera2Interop::class)
    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        lensFacing: Int,
        flashMode: Int,
        rawSensorTuning: Boolean,
        extensionMode: Int,
        captureFormat: CaptureFormat,
        manualExposure: ManualExposureState,
        onExposureRangeReady: (IntRange) -> Unit,
        onZoomRangeReady: (minZoom: Float, maxZoom: Float, currentZoom: Float) -> Unit,
        onRawCaptureSupportReady: (Boolean) -> Unit,
        onCameraError: (Throwable) -> Unit
    ) {
        val generation = bindGeneration.incrementAndGet()
        this.previewView = previewView
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener(providerListener@{
            if (generation != bindGeneration.get()) return@providerListener
            val provider = try {
                future.get()
            } catch (exception: Exception) {
                onCameraError(exception)
                return@providerListener
            }
            cameraProvider = provider

            val baseSelector = CameraSelector.Builder()
                .requireLensFacing(lensFacing)
                .build()

            if (extensionMode != ExtensionMode.NONE &&
                captureFormat != CaptureFormat.RAW_DNG_AND_JPEG
            ) {
                val extFuture = try {
                    ExtensionsManager.getInstanceAsync(context, provider)
                } catch (exception: Exception) {
                    onCameraError(exception)
                    return@providerListener
                }
                extFuture.addListener(extensionsListener@{
                    if (generation != bindGeneration.get()) return@extensionsListener
                    val extMgr = try {
                        extFuture.get()
                    } catch (exception: Exception) {
                        onCameraError(exception)
                        return@extensionsListener
                    }
                    if (extensionsManager !== extMgr) {
                        extensionsManager?.shutdown()
                        extensionsManager = extMgr
                    }
                    try {
                        val finalSelector = if (extMgr.isExtensionAvailable(baseSelector, extensionMode)) {
                            extMgr.getExtensionEnabledCameraSelector(baseSelector, extensionMode)
                        } else {
                            baseSelector
                        }
                        bindUseCases(
                            provider, lifecycleOwner, previewView, finalSelector,
                            baseSelector, lensFacing, flashMode, rawSensorTuning,
                            captureFormat, manualExposure, onExposureRangeReady,
                            onZoomRangeReady, onRawCaptureSupportReady, onCameraError, generation
                        )
                    } catch (exception: Exception) {
                        onCameraError(exception)
                    }
                }, ContextCompat.getMainExecutor(context))
            } else {
                bindUseCases(
                    provider, lifecycleOwner, previewView, baseSelector,
                    baseSelector, lensFacing, flashMode, rawSensorTuning,
                    captureFormat, manualExposure, onExposureRangeReady,
                    onZoomRangeReady, onRawCaptureSupportReady, onCameraError, generation
                )
            }
        }, ContextCompat.getMainExecutor(context))
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun bindUseCases(
        provider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        selector: CameraSelector,
        baseSelector: CameraSelector,
        lensFacing: Int,
        flashMode: Int,
        rawSensorTuning: Boolean,
        captureFormat: CaptureFormat,
        manualExposure: ManualExposureState,
        onExposureRangeReady: (IntRange) -> Unit,
        onZoomRangeReady: (minZoom: Float, maxZoom: Float, currentZoom: Float) -> Unit,
        onRawCaptureSupportReady: (Boolean) -> Unit,
        onCameraError: (Throwable) -> Unit,
        generation: Int
    ) {
        if (generation != bindGeneration.get()) return
        try {
            val previewBuilder = Preview.Builder()
            val captureBuilder = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .setFlashMode(flashMode)
                .setOutputFormat(
                    if (captureFormat == CaptureFormat.RAW_DNG_AND_JPEG) {
                        ImageCapture.OUTPUT_FORMAT_RAW_JPEG
                    } else {
                        ImageCapture.OUTPUT_FORMAT_JPEG
                    }
                )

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

            if (generation != bindGeneration.get()) return
            provider.unbindAll()
            camera = try {
                provider.bindToLifecycle(lifecycleOwner, selector, preview, capture, analysis)
            } catch (exception: Exception) {
                if (selector == baseSelector) {
                    imageCapture = null
                    throw exception
                }
                Log.w(TAG, "Camera extension cannot be combined with the active use cases; using standard capture.", exception)
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, baseSelector, preview, capture, analysis)
            }
            imageCapture = capture

            camera?.cameraInfo?.let { info ->
                val cam2Info = Camera2CameraInfo.from(info)
                val sensorSize = cam2Info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                sensorPhysicalSizeMm = sensorSize?.let { it.width.toDouble() to it.height.toDouble() }
                val capabilities = cam2Info.getCameraCharacteristic(
                    CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES
                )
                onRawCaptureSupportReady(
                    capabilities?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW) == true &&
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.WRITE_EXTERNAL_STORAGE
                            ) == PackageManager.PERMISSION_GRANTED)
                )
            }

            camera?.cameraInfo?.exposureState?.exposureCompensationRange?.let { range: Range<Int> ->
                onExposureRangeReady(range.lower..range.upper)
            }
            camera?.cameraInfo?.zoomState?.value?.let { zs ->
                onZoomRangeReady(zs.minZoomRatio, zs.maxZoomRatio, zs.zoomRatio)
            }
            applyLiveExposure(manualExposure)
        } catch (exception: Exception) {
            if (captureFormat == CaptureFormat.RAW_DNG_AND_JPEG) onRawCaptureSupportReady(false)
            onCameraError(exception)
        }
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun applyRawSensorTuning(builder: ImageCapture.Builder) {
        val extender = Camera2Interop.Extender(builder)
        extender.setCaptureRequestOption(
            CaptureRequest.NOISE_REDUCTION_MODE,
            CaptureRequest.NOISE_REDUCTION_MODE_MINIMAL
        )
        extender.setCaptureRequestOption(
            CaptureRequest.EDGE_MODE,
            CaptureRequest.EDGE_MODE_FAST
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

    fun unbindCamera() {
        bindGeneration.incrementAndGet()
        cameraProvider?.unbindAll()
        camera = null
        imageCapture = null
        previewView = null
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
        captureFormat: CaptureFormat,
        onCaptured: (File) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        val capture = imageCapture ?: run {
            ContextCompat.getMainExecutor(context).execute {
                onError(IllegalStateException("Camera not bound"))
            }
            return
        }
        val timestamp = System.currentTimeMillis()
        val jpegFile = File(context.cacheDir, "framed_capture_$timestamp.jpg")
        val callback = object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                try {
                    if (captureFormat == CaptureFormat.RAW_DNG_AND_JPEG) {
                        val dngFile = File(context.cacheDir, "framed_capture_$timestamp.dng")
                        MediaStoreExporter.saveFileToGallery(
                            context = context,
                            source = dngFile,
                            displayName = "FRAMED_$timestamp.dng",
                            mimeType = "image/x-adobe-dng"
                        )
                        dngFile.delete()
                    }
                    val croppedFile = cropAndPreserveExif(
                        source = jpegFile,
                        aspectRatio = aspectRatio,
                        mirrorHorizontal = lensFacing == CameraSelector.LENS_FACING_FRONT,
                        sensorPhysicalSizeMm = sensorPhysicalSizeMm
                    )
                    ContextCompat.getMainExecutor(context).execute { onCaptured(croppedFile) }
                } catch (exception: Throwable) {
                    jpegFile.delete()
                    File(context.cacheDir, "framed_capture_$timestamp.dng").delete()
                    ContextCompat.getMainExecutor(context).execute { onError(exception) }
                }
            }

            override fun onError(exception: ImageCaptureException) {
                jpegFile.delete()
                File(context.cacheDir, "framed_capture_$timestamp.dng").delete()
                ContextCompat.getMainExecutor(context).execute { onError(exception) }
            }
        }

        try {
            if (captureFormat == CaptureFormat.RAW_DNG_AND_JPEG) {
                val dngFile = File(context.cacheDir, "framed_capture_$timestamp.dng")
                capture.takePicture(
                    ImageCapture.OutputFileOptions.Builder(dngFile).build(),
                    ImageCapture.OutputFileOptions.Builder(jpegFile).build(),
                    analysisExecutor,
                    callback
                )
            } else {
                capture.takePicture(
                    ImageCapture.OutputFileOptions.Builder(jpegFile).build(),
                    analysisExecutor,
                    callback
                )
            }
        } catch (exception: Throwable) {
            jpegFile.delete()
            File(context.cacheDir, "framed_capture_$timestamp.dng").delete()
            ContextCompat.getMainExecutor(context).execute { onError(exception) }
        }
    }

    private fun cropAndPreserveExif(
        source: File,
        aspectRatio: AspectRatioMode,
        mirrorHorizontal: Boolean,
        sensorPhysicalSizeMm: Pair<Double, Double>?
    ): File {
        val srcExif = ExifInterface(source.absolutePath)
        val orientation = srcExif.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
        var bitmap: Bitmap? = null
        var oriented: Bitmap? = null
        var cropped: Bitmap? = null
        var outFile: File? = null
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(source.absolutePath, bounds)
            var sampleSize = 1
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxDim / sampleSize > 4096) { sampleSize *= 2 }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(source.absolutePath, decodeOpts)
                ?: throw IllegalStateException("Failed to decode captured JPEG")
            bitmap = decoded

            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            }
            if (mirrorHorizontal) matrix.postScale(-1f, 1f)
            val transformed = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            oriented = transformed
            if (transformed !== decoded) { decoded.recycle(); bitmap = null }

            val targetRatio = aspectRatio.ratio
            val currentRatio = transformed.width.toFloat() / transformed.height.toFloat()
            val cropW: Int
            val cropH: Int
            if (currentRatio > targetRatio) {
                cropH = transformed.height
                cropW = (cropH * targetRatio).roundToInt().coerceAtMost(transformed.width)
            } else {
                cropW = transformed.width
                cropH = (cropW / targetRatio).roundToInt().coerceAtMost(transformed.height)
            }
            val left = ((transformed.width - cropW) / 2).coerceAtLeast(0)
            val top = ((transformed.height - cropH) / 2).coerceAtLeast(0)
            val croppedBitmap = Bitmap.createBitmap(transformed, left, top, cropW, cropH)
            cropped = croppedBitmap
            if (croppedBitmap !== transformed) { transformed.recycle(); oriented = null }

            val outputFile = File(context.cacheDir, "framed_capture_${System.currentTimeMillis()}.jpg")
            outFile = outputFile
            FileOutputStream(outputFile).use { fos ->
                if (!croppedBitmap.compress(Bitmap.CompressFormat.JPEG, 98, fos)) {
                    throw IllegalStateException("Failed to encode cropped JPEG")
                }
            }
            val outExif = ExifInterface(outputFile.absolutePath)
            listOf(
                ExifInterface.TAG_FOCAL_LENGTH,
                ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM,
                ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
                ExifInterface.TAG_EXPOSURE_TIME,
                ExifInterface.TAG_F_NUMBER,
                ExifInterface.TAG_DATETIME_ORIGINAL,
                ExifInterface.TAG_MODEL
            ).forEach { tag ->
                srcExif.getAttribute(tag)?.let { outExif.setAttribute(tag, it) }
            }
            val source35mm = srcExif.getAttributeInt(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, -1)
            val focalLength = srcExif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, -1.0)
            if (source35mm <= 0 && focalLength > 0.0 && sensorPhysicalSizeMm != null) {
                val equivalent = ExifSpecsFormatter.compute35mmEquivalent(
                    focalLength,
                    sensorPhysicalSizeMm.first,
                    sensorPhysicalSizeMm.second
                ).roundToInt()
                if (equivalent > 0) {
                    outExif.setAttribute(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, equivalent.toString())
                }
            }
            outExif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
            outExif.saveAttributes()
            return outputFile
        } catch (exception: Throwable) {
            outFile?.delete()
            throw exception
        } finally {
            if (cropped != null && cropped !== oriented) cropped.recycle()
            if (oriented != null && oriented !== bitmap) oriented.recycle()
            bitmap?.recycle()
            source.delete()
        }
    }

    fun release() {
        unbindCamera()
        extensionsManager?.shutdown()
        extensionsManager = null
        analysisExecutor.shutdown()
    }

    companion object {
        private const val TAG = "CameraController"
    }
}
