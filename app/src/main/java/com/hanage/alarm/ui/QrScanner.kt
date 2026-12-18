package com.hanage.alarm.ui

import android.util.Size
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * CameraX のプレビュー + ZXing で QR コードを読み取る。
 * Google Play 開発者サービスに依存しないため、LineageOS 等の GMS なし端末でも動作する。
 * 中身（文字列）は問わず、QR コードを1つ読み取れたら onResult を1回だけ呼ぶ。
 */
class QrScanner(
    private val activity: ComponentActivity,
    private val previewView: PreviewView,
    private val onResult: (String) -> Unit,
    private val onError: (Throwable) -> Unit
) {
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val reader = QRCodeReader()
    private val hints = mapOf<DecodeHintType, Any>(DecodeHintType.TRY_HARDER to true)

    private var cameraProvider: ProcessCameraProvider? = null
    @Volatile private var delivered = false
    @Volatile private var running = false

    fun start() {
        if (running) return
        running = true
        delivered = false
        val future = ProcessCameraProvider.getInstance(activity)
        future.addListener({
            if (!running) return@addListener
            try {
                val provider = future.get()
                cameraProvider = provider

                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    Size(1280, 720),
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                )
                            )
                            .build()
                    )
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { it.setAnalyzer(executor) { image -> analyze(image) } }

                provider.unbindAll()
                provider.bindToLifecycle(
                    activity, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis
                )
            } catch (t: Throwable) {
                running = false
                onError(t)
            }
        }, ContextCompat.getMainExecutor(activity))
    }

    fun stop() {
        running = false
        try { cameraProvider?.unbindAll() } catch (_: Exception) { }
        cameraProvider = null
    }

    fun shutdown() {
        stop()
        executor.shutdown()
    }

    private fun analyze(image: ImageProxy) {
        try {
            if (delivered || !running) return

            // YUV_420_888 の Y プレーン（輝度）だけで QR は読める。QR の検出は回転に依存しない。
            val plane = image.planes[0]
            val buffer = plane.buffer
            val data = ByteArray(buffer.remaining())
            buffer.get(data)

            val source = PlanarYUVLuminanceSource(
                data, plane.rowStride, image.height, 0, 0, image.width, image.height, false
            )
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            val text = try {
                reader.decode(bitmap, hints).text
            } catch (_: Exception) {
                null // NotFound / Checksum / Format は「まだ映っていない」だけなので無視
            } finally {
                reader.reset()
            }

            if (text != null && !delivered) {
                delivered = true
                ContextCompat.getMainExecutor(activity).execute { onResult(text) }
            }
        } finally {
            image.close()
        }
    }
}
