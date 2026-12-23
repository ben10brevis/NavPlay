package com.nuvio.app.features.party

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.display.DisplayManager
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import android.view.Surface
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import co.touchlab.kermit.Logger
import java.io.ByteArrayOutputStream

internal actual object PartyVideoPlatform {
    private val log = Logger.withTag("PartyVideoAndroid")
    private const val CAPTURE_WIDTH = 320
    private const val CAPTURE_HEIGHT = 240
    private const val OUTPUT_MAX_DIMENSION = 160
    private const val OUTPUT_JPEG_QUALITY = 52
    private const val MIN_CAPTURE_INTERVAL_MS = 180L

    private val lock = Any()
    private var appContext: Context? = null
    private var permissionRequester: (() -> Unit)? = null
    private var pendingCallback: ((Boolean) -> Unit)? = null

    @Volatile
    private var capturing = false
    private var cameraThread: HandlerThread? = null
    private var cameraHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var imageReader: ImageReader? = null
    private var lastFrameElapsedMs: Long = 0L

    actual val supported: Boolean
        get() {
            val ctx = appContext ?: return false
            return ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        }

    fun initialize(
        context: Context,
        requestPermission: () -> Unit,
    ) {
        appContext = context.applicationContext
        permissionRequester = requestPermission
    }

    fun clearPermissionRequester() {
        permissionRequester = null
        pendingCallback = null
    }

    fun onPermissionResult(granted: Boolean) {
        val cb = pendingCallback
        pendingCallback = null
        cb?.invoke(granted)
    }

    actual fun hasPermission(): Boolean {
        val ctx = appContext ?: return false
        return ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
    }

    actual fun requestPermission(onResult: (Boolean) -> Unit) {
        if (hasPermission()) {
            onResult(true)
            return
        }
        val requester = permissionRequester
        if (requester == null) {
            onResult(false)
            return
        }
        pendingCallback = onResult
        if (Looper.myLooper() == Looper.getMainLooper()) {
            requester()
        } else {
            Handler(Looper.getMainLooper()).post { requester() }
        }
    }

    @SuppressLint("MissingPermission")
    actual fun startCapture(onFrame: (jpegBytes: ByteArray, preview: ImageBitmap?) -> Unit): Boolean {
        val ctx = appContext ?: return false
        if (!hasPermission()) return false
        val manager = ctx.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false

        synchronized(lock) {
            if (capturing) return true

            val cameraSelection = selectCamera(manager) ?: return false
            val cameraId = cameraSelection.first
            val isFront = cameraSelection.second
            val sensorOrientation = cameraSelection.third

            val size = chooseCaptureSize(manager, cameraId)
            val thread = HandlerThread("navplay-party-cam").apply { start() }
            val handler = Handler(thread.looper)
            val reader = ImageReader.newInstance(size.first, size.second, ImageFormat.YUV_420_888, 2)

            capturing = true
            lastFrameElapsedMs = 0L
            cameraThread = thread
            cameraHandler = handler
            imageReader = reader

            reader.setOnImageAvailableListener({ r ->
                val image = runCatching { r.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
                try {
                    if (!capturing) return@setOnImageAvailableListener
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastFrameElapsedMs < MIN_CAPTURE_INTERVAL_MS) return@setOnImageAvailableListener
                    lastFrameElapsedMs = now

                    val encoded = encodeImageToCompactJpeg(
                        ctx = ctx,
                        image = image,
                        isFront = isFront,
                        sensorOrientation = sensorOrientation,
                    ) ?: return@setOnImageAvailableListener

                    onFrame(encoded.first, encoded.second)
                } catch (error: Throwable) {
                    log.w(error) { "Camera frame encode error" }
                } finally {
                    image.close()
                }
            }, handler)

            return try {
                manager.openCamera(
                    cameraId,
                    object : CameraDevice.StateCallback() {
                        override fun onOpened(device: CameraDevice) {
                            synchronized(lock) {
                                if (!capturing) {
                                    device.close()
                                    return
                                }
                                cameraDevice = device
                                createPreviewSession(device, reader, handler)
                            }
                        }

                        override fun onDisconnected(device: CameraDevice) {
                            device.close()
                            stopCapture()
                        }

                        override fun onError(device: CameraDevice, error: Int) {
                            log.w { "Camera2 device error=$error" }
                            device.close()
                            stopCapture()
                        }
                    },
                    handler,
                )
                true
            } catch (error: Throwable) {
                log.w(error) { "Failed to open Camera2 device" }
                stopCapture()
                false
            }
        }
    }

    actual fun stopCapture() {
        synchronized(lock) {
            capturing = false
            runCatching { captureSession?.close() }
            captureSession = null
            runCatching { cameraDevice?.close() }
            cameraDevice = null
            runCatching { imageReader?.close() }
            imageReader = null
            runCatching { cameraThread?.quitSafely() }
            cameraThread = null
            cameraHandler = null
        }
    }

    actual fun decodeImage(jpegBytes: ByteArray): ImageBitmap? {
        if (jpegBytes.isEmpty()) return null
        return runCatching {
            BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    private fun createPreviewSession(
        device: CameraDevice,
        reader: ImageReader,
        handler: Handler,
    ) {
        val surface = reader.surface
        runCatching {
            @Suppress("DEPRECATION")
            device.createCaptureSession(
                listOf(surface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        synchronized(lock) {
                            if (!capturing || cameraDevice !== device) {
                                session.close()
                                return
                            }
                            captureSession = session
                            val request = runCatching {
                                device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                    addTarget(surface)
                                    set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)
                                    set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                                }.build()
                            }.getOrNull() ?: return
                            runCatching {
                                session.setRepeatingRequest(request, null, handler)
                            }.onFailure {
                                log.w(it) { "Failed to start repeating Camera2 request" }
                            }
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        log.w { "Camera2 capture session configuration failed" }
                        stopCapture()
                    }
                },
                handler,
            )
        }.onFailure {
            log.w(it) { "Failed to create Camera2 session" }
            stopCapture()
        }
    }

    private fun selectCamera(manager: CameraManager): Triple<String, Boolean, Int>? {
        val ids = runCatching { manager.cameraIdList }.getOrNull().orEmpty()
        if (ids.isEmpty()) return null
        var fallback: Triple<String, Boolean, Int>? = null
        for (id in ids) {
            val chars = runCatching { manager.getCameraCharacteristics(id) }.getOrNull() ?: continue
            val facing = chars.get(CameraCharacteristics.LENS_FACING)
            val orientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 270
            if (facing == CameraCharacteristics.LENS_FACING_FRONT) {
                return Triple(id, true, orientation)
            }
            if (fallback == null) {
                fallback = Triple(id, false, orientation)
            }
        }
        return fallback
    }

    private fun chooseCaptureSize(manager: CameraManager, cameraId: String): Pair<Int, Int> {
        val chars = runCatching { manager.getCameraCharacteristics(cameraId) }.getOrNull()
        val map = chars?.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val sizes = map?.getOutputSizes(ImageFormat.YUV_420_888).orEmpty()
        val picked = sizes
            .filter { it.width >= 160 && it.height >= 120 }
            .minByOrNull { kotlin.math.abs(it.width - CAPTURE_WIDTH) + kotlin.math.abs(it.height - CAPTURE_HEIGHT) }
        return if (picked != null) picked.width to picked.height else CAPTURE_WIDTH to CAPTURE_HEIGHT
    }

    private fun encodeImageToCompactJpeg(
        ctx: Context,
        image: Image,
        isFront: Boolean,
        sensorOrientation: Int,
    ): Pair<ByteArray, ImageBitmap>? {
        val nv21 = yuv420ToNv21(image) ?: return null
        val rawStream = ByteArrayOutputStream()
        val yuv = YuvImage(nv21, ImageFormat.NV21, image.width, image.height, null)
        if (!yuv.compressToJpeg(Rect(0, 0, image.width, image.height), 75, rawStream)) return null
        val rawBytes = rawStream.toByteArray()

        val opts = BitmapFactory.Options().apply {
            inSampleSize = if (maxOf(image.width, image.height) >= 480) 2 else 1
        }
        val rawBmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts) ?: return null
        var orientedBmp: Bitmap? = null
        var scaledBmp: Bitmap? = null
        return try {
            val displayRotation = currentDisplayRotationDegrees(ctx)
            val rotateDeg = if (isFront) {
                (sensorOrientation + displayRotation) % 360
            } else {
                (sensorOrientation - displayRotation + 360) % 360
            }

            val matrix = Matrix().apply {
                if (rotateDeg != 0) postRotate(rotateDeg.toFloat())
                if (isFront) postScale(-1f, 1f)
            }
            orientedBmp = Bitmap.createBitmap(rawBmp, 0, 0, rawBmp.width, rawBmp.height, matrix, true)
            val maxDim = maxOf(orientedBmp.width, orientedBmp.height)
            val finalBmp = if (maxDim > OUTPUT_MAX_DIMENSION) {
                val scale = OUTPUT_MAX_DIMENSION.toFloat() / maxDim.toFloat()
                val targetW = (orientedBmp.width * scale).toInt().coerceAtLeast(32)
                val targetH = (orientedBmp.height * scale).toInt().coerceAtLeast(32)
                Bitmap.createScaledBitmap(orientedBmp, targetW, targetH, true).also { scaledBmp = it }
            } else {
                orientedBmp
            }

            val out = ByteArrayOutputStream()
            finalBmp.compress(Bitmap.CompressFormat.JPEG, OUTPUT_JPEG_QUALITY, out)
            val jpegBytes = out.toByteArray()
            val preview = finalBmp.asImageBitmap()
            jpegBytes to preview
        } finally {
            if (rawBmp !== orientedBmp && rawBmp !== scaledBmp) {
                rawBmp.recycle()
            }
            if (orientedBmp != null && orientedBmp !== rawBmp && orientedBmp !== scaledBmp) {
                if (scaledBmp != null) {
                    orientedBmp.recycle()
                }
            }
        }
    }

    private fun currentDisplayRotationDegrees(ctx: Context): Int {
        val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return 0
        val rotation = dm.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        return when (rotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
    }

    private fun yuv420ToNv21(image: Image): ByteArray? {
        if (image.planes.size < 3) return null
        val width = image.width
        val height = image.height
        val ySize = width * height
        val uvSize = width * height / 2
        val nv21 = ByteArray(ySize + uvSize)

        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuffer = yPlane.buffer
        val yRowStride = yPlane.rowStride
        val yPixelStride = yPlane.pixelStride
        var pos = 0
        if (yPixelStride == 1 && yRowStride == width) {
            yBuffer.get(nv21, 0, ySize)
            pos = ySize
        } else {
            val rowBytes = ByteArray(yRowStride)
            for (row in 0 until height) {
                yBuffer.position(row * yRowStride)
                val toRead = minOf(yRowStride, yBuffer.remaining())
                yBuffer.get(rowBytes, 0, toRead)
                for (col in 0 until width) {
                    nv21[pos++] = rowBytes[col * yPixelStride]
                }
            }
        }

        val chromaHeight = height / 2
        val chromaWidth = width / 2
        val vBuffer = vPlane.buffer
        val uBuffer = uPlane.buffer
        val vRowStride = vPlane.rowStride
        val uRowStride = uPlane.rowStride
        val vPixelStride = vPlane.pixelStride
        val uPixelStride = uPlane.pixelStride

        for (row in 0 until chromaHeight) {
            for (col in 0 until chromaWidth) {
                val vIdx = row * vRowStride + col * vPixelStride
                val uIdx = row * uRowStride + col * uPixelStride
                nv21[pos++] = vBuffer.get(vIdx)
                nv21[pos++] = uBuffer.get(uIdx)
            }
        }
        return nv21
    }
}
