package com.example.prefectqr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.Locale

object PrefectQrImageUtils {
    private val secureRandom = SecureRandom()
    private val TOKEN_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    /**
     * Generates a pure opaque random token (PQR-<24 chars>) containing ZERO personal info.
     */
    fun generateOpaqueToken(): String {
        val body = (1..24).map { TOKEN_CHARS[secureRandom.nextInt(TOKEN_CHARS.length)] }.joinToString("")
        return "PQR-$body"
    }

    fun isValidToken(raw: String): Boolean =
        Regex("^PQR-[A-Za-z0-9]{16,40}$").matches(raw.trim())

    fun generateSchoolId(nameEn: String): String {
        val slug = nameEn.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(16)
            .ifBlank { "school" }
        val suffix = (1..6).map { TOKEN_CHARS[secureRandom.nextInt(TOKEN_CHARS.length)].lowercaseChar() }.joinToString("")
        return "sch-$slug-$suffix"
    }

    /**
     * Compresses an image selected via the zero-permission Android Photo Picker
     * into a compact Base64 JPEG string safe for Firestore document storage (< 80KB).
     */
    fun uriToCompactBase64(context: Context, uri: Uri, maxDimPx: Int = 260, quality: Int = 72): String? {
        return try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null
            val scale = minOf(maxDimPx.toFloat() / decoded.width, maxDimPx.toFloat() / decoded.height, 1f)
            val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            if (b64.length > 160_000) {
                val out2 = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 48, out2)
                Base64.encodeToString(out2.toByteArray(), Base64.NO_WRAP)
            } else {
                b64
            }
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64Bitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val clean = base64.substringAfter("base64,", base64)
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun parseHexColor(hex: String, fallback: Int): Int {
        return try {
            Color.parseColor(hex.trim())
        } catch (_: Exception) {
            fallback
        }
    }
}
