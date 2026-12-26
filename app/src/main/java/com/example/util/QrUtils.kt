package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object QrUtils {
    private val secureRandom = SecureRandom()
    private val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val TOKEN_CHARS = "abcdefghijkmnopqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun generateJoinCode(): String {
        val suffix = (1..6).map { CODE_CHARS[secureRandom.nextInt(CODE_CHARS.length)] }.joinToString("")
        return "JOIN-$suffix"
    }

    fun generateGuildId(nameEn: String): String {
        val slug = nameEn.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(18)
            .ifBlank { "school" }
        val rand = (1..5).map { CODE_CHARS[secureRandom.nextInt(CODE_CHARS.length)].lowercaseChar() }.joinToString("")
        return "g-$slug-$rand"
    }

    /**
     * Generates a pure opaque random secure token containing ZERO personal information.
     * Format: UGT-<24 random chars>
     */
    fun generateMemberQrToken(): String {
        val body = (1..24).map { TOKEN_CHARS[secureRandom.nextInt(TOKEN_CHARS.length)] }.joinToString("")
        return "UGT-$body"
    }

    fun isValidTokenFormat(raw: String): Boolean =
        Regex("^UGT-[A-Za-z0-9]{16,40}$").matches(raw.trim())

    fun defaultExpiryMs(): Long = System.currentTimeMillis() + 365L * 24L * 60L * 60L * 1000L

    fun todayDateKey(timeMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timeMs))

    fun currentMonthKey(timeMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date(timeMs))

    fun formatTime(timeMs: Long): String =
        SimpleDateFormat("HH:mm", Locale.US).format(Date(timeMs))

    fun formatDateShort(timeMs: Long): String =
        SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(timeMs))

    fun generateQrBitmap(content: String, sizePx: Int = 512, foregroundColor: Int = Color.parseColor("#0B5D34")): Bitmap? {
        return try {
            val hints = mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8",
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) foregroundColor else Color.WHITE
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        } catch (_: Exception) {
            null
        }
    }
}

class ZxingQrAnalyzer(
    private val onQrDetected: (String) -> Unit,
) : ImageAnalysis.Analyzer {
    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true,
            )
        )
    }
    private var lastDecodedMs = 0L

    override fun analyze(image: ImageProxy) {
        val now = System.currentTimeMillis()
        if (now - lastDecodedMs < 1400L) {
            image.close()
            return
        }
        try {
            val yPlane = image.planes.firstOrNull() ?: run {
                image.close()
                return
            }
            val buffer = yPlane.buffer
            val data = ByteArray(buffer.remaining())
            buffer.get(data)
            val source = PlanarYUVLuminanceSource(
                data,
                image.width,
                image.height,
                0,
                0,
                image.width,
                image.height,
                false,
            )
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            val result = reader.decodeWithState(binaryBitmap)
            if (!result.text.isNullOrBlank()) {
                lastDecodedMs = now
                onQrDetected(result.text.trim())
            }
        } catch (_: Exception) {
            // Expected when no QR code is present in frame
        } finally {
            reader.reset()
            image.close()
        }
    }
}
