package com.klip.app.feature.pairing.ui.scanner

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.util.concurrent.atomic.AtomicBoolean

/** Reads QR codes from camera frames and reports the first one, as raw text. */
class BarcodeAnalyzer(private val onQr: (String) -> Unit) : ImageAnalysis.Analyzer {

    private val reader = QRCodeReader()
    private val hints = mapOf(DecodeHintType.TRY_HARDER to true)
    private val reported = AtomicBoolean(false)

    override fun analyze(imageProxy: ImageProxy) {
        imageProxy.use { frame ->
            if (reported.get()) return
            val raw = decode(frame) ?: return
            if (reported.compareAndSet(false, true)) onQr(raw)
        }
    }

    // QR codes are readable at any rotation, so the frame is used as it comes.
    private fun decode(frame: ImageProxy): String? {
        // The first plane of a YUV_420_888 frame is the grayscale image.
        val plane = frame.planes[0]
        val stride = plane.rowStride
        // The last row may lack its padding, so size the array by the stride.
        val luma = ByteArray(stride * frame.height)
        plane.buffer.run {
            rewind()
            get(luma, 0, minOf(remaining(), luma.size))
        }
        val source = PlanarYUVLuminanceSource(
            luma, stride, frame.height, 0, 0, frame.width, frame.height, false,
        )
        return try {
            reader.decode(BinaryBitmap(HybridBinarizer(source)), hints).text
        } catch (_: ReaderException) {
            null // no readable QR code in this frame
        } finally {
            reader.reset()
        }
    }
}
