package com.example.prefectqr

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.core.AppLanguage
import com.example.util.QrUtils
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PrefectQrExportUtils {

    private fun exportDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    private fun drawCircularBitmap(canvas: Canvas, bitmap: Bitmap, cx: Float, cy: Float, radius: Float, borderColor: Int, borderWidth: Float) {
        val size = minOf(bitmap.width, bitmap.height)
        val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val scale = (radius * 2f) / size
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(cx - (bitmap.width * scale) / 2f, cy - (bitmap.height * scale) / 2f)
        }
        shader.setLocalMatrix(matrix)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
        canvas.drawCircle(cx, cy, radius, paint)
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = borderColor
            strokeWidth = borderWidth
        }
        canvas.drawCircle(cx, cy, radius, ring)
    }

    /**
     * Renders a crisp portrait student leader ID card (640 x 960 px) using the school's brand colors,
     * logo, leader photo, position, grade-class, house, admission number, and opaque PQR QR code.
     */
    fun renderCardBitmap(school: PqrSchool, leader: StudentLeader, lang: AppLanguage): Bitmap {
        val w = 640
        val h = 960
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val primary = PrefectQrImageUtils.parseHexColor(school.primaryHex, Color.parseColor("#0B5D34"))
        val accent = PrefectQrImageUtils.parseHexColor(school.accentHex, Color.parseColor("#F5C518"))
        val ink = Color.parseColor("#101D16")
        val muted = Color.parseColor("#4F6458")

        // Background & outer border
        canvas.drawColor(Color.WHITE)
        val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primary }
        canvas.drawRect(0f, 0f, w.toFloat(), 190f, headPaint)
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawRect(0f, 190f, w.toFloat(), 206f, barPaint)

        // School logo in header
        val logoBmp = PrefectQrImageUtils.decodeBase64Bitmap(school.logoBase64)
        if (logoBmp != null) {
            drawCircularBitmap(canvas, logoBmp, 90f, 95f, 50f, accent, 5f)
        } else {
            val badge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
            canvas.drawCircle(90f, 95f, 44f, badge)
            val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primary
                textSize = 32f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("PQ", 90f, 106f, txt)
        }

        // School title
        val schoolTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(school.displayName(lang).take(26), 160f, 88f, schoolTitle)
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("STUDENT LEADER ID • PrefectQR", 160f, 126f, subPaint)

        // Student circular photo
        val photoBmp = PrefectQrImageUtils.decodeBase64Bitmap(leader.photoBase64)
        if (photoBmp != null) {
            drawCircularBitmap(canvas, photoBmp, w / 2f, 320f, 92f, accent, 8f)
        } else {
            val ph = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E7F3EC") }
            canvas.drawCircle(w / 2f, 320f, 92f, ph)
            val initials = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primary
                textSize = 62f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(leader.fullName.take(2).uppercase(), w / 2f, 342f, initials)
            val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = accent
                strokeWidth = 8f
            }
            canvas.drawCircle(w / 2f, 320f, 92f, ring)
        }

        // Leader details
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(leader.fullName.take(28), w / 2f, 466f, namePaint)

        // Position pill
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primary }
        canvas.drawRoundRect(RectF(120f, 488f, w - 120f, 540f), 26f, 26f, pillPaint)
        val posPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(leader.parsedPosition.label(lang), w / 2f, 523f, posPaint)

        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }
        val housePart = if (leader.house.isNotBlank()) " • ${leader.house}" else ""
        canvas.drawText("ADM ${leader.admissionNo} • ${leader.gradeAndClass}$housePart", w / 2f, 580f, metaPaint)

        // Pure opaque QR code (ZERO PII inside!)
        val qrContent = if (leader.qrStatus == "ACTIVE") leader.qrToken else "REVOKED"
        val qrBmp = QrUtils.generateQrBitmap(qrContent, 280, primary)
        val qrBox = RectF(180f, 610f, 460f, 890f)
        val boxStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#D7E2DC")
            strokeWidth = 3f
        }
        canvas.drawRoundRect(qrBox, 18f, 18f, boxStroke)
        if (qrBmp != null) {
            canvas.drawBitmap(qrBmp, null, RectF(196f, 626f, 444f, 874f), null)
        }

        val tokPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 15f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(if (leader.qrStatus == "ACTIVE") leader.qrToken else "CARD REVOKED", w / 2f, 922f, tokPaint)

        // Card frame
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = primary
            strokeWidth = 10f
        }
        canvas.drawRect(5f, 5f, w - 5f, h - 5f, borderPaint)
        return bmp
    }

    fun exportSingleCardPng(context: Context, school: PqrSchool, leader: StudentLeader, lang: AppLanguage): Result<File> {
        return runCatching {
            val bmp = renderCardBitmap(school, leader, lang)
            val safeAdm = leader.admissionNo.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(exportDir(context), "PrefectQR_$safeAdm.png")
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            shareFile(context, file, "image/png", "Share ID Card PNG")
            file
        }
    }

    fun exportSingleCardPdf(context: Context, school: PqrSchool, leader: StudentLeader, lang: AppLanguage): Result<File> {
        return runCatching {
            val pdf = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(320, 480, 1).create()
            val page = pdf.startPage(pageInfo)
            val bmp = renderCardBitmap(school, leader, lang)
            page.canvas.drawBitmap(bmp, null, RectF(0f, 0f, 320f, 480f), null)
            pdf.finishPage(page)
            val safeAdm = leader.admissionNo.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(exportDir(context), "PrefectQR_$safeAdm.pdf")
            FileOutputStream(file).use { pdf.writeTo(it) }
            pdf.close()
            shareFile(context, file, "application/pdf", "Share ID Card PDF")
            file
        }
    }

    fun exportAllCardsA4Pdf(
        context: Context,
        school: PqrSchool,
        leaders: List<StudentLeader>,
        lang: AppLanguage,
        openPrintDialog: Boolean,
    ): Result<File> {
        return runCatching {
            val active = leaders.filter { it.status == "ACTIVE" }
            require(active.isNotEmpty()) { "No active student leaders to export." }
            val pdf = PdfDocument()
            val pageW = 595 // A4 points
            val pageH = 842
            val cols = 3
            val rows = 3
            val perPage = cols * rows
            val marginX = 24f
            val marginY = 24f
            val gapX = 14f
            val gapY = 14f
            val cardW = (pageW - marginX * 2 - gapX * (cols - 1)) / cols
            val cardH = (pageH - marginY * 2 - gapY * (rows - 1)) / rows

            active.chunked(perPage).forEachIndexed { pageIdx, chunk ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageIdx + 1).create()
                val page = pdf.startPage(pageInfo)
                page.canvas.drawColor(Color.WHITE)
                chunk.forEachIndexed { idx, leader ->
                    val col = idx % cols
                    val row = idx / cols
                    val left = marginX + col * (cardW + gapX)
                    val top = marginY + row * (cardH + gapY)
                    val cardBmp = renderCardBitmap(school, leader, lang)
                    page.canvas.drawBitmap(cardBmp, null, RectF(left, top, left + cardW, top + cardH), null)
                }
                pdf.finishPage(page)
            }

            val file = File(exportDir(context), "PrefectQR_All_Cards_A4.pdf")
            FileOutputStream(file).use { pdf.writeTo(it) }
            pdf.close()

            if (openPrintDialog) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                printManager.print(
                    "PrefectQR A4 Cards",
                    object : PrintDocumentAdapter() {
                        override fun onLayout(
                            oldAttributes: PrintAttributes?,
                            newAttributes: PrintAttributes?,
                            cancellationSignal: CancellationSignal?,
                            callback: LayoutResultCallback,
                            extras: Bundle?,
                        ) {
                            val info = PrintDocumentInfo.Builder("PrefectQR_All_Cards_A4.pdf")
                                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                                .setPageCount((active.size + perPage - 1) / perPage)
                                .build()
                            callback.onLayoutFinished(info, true)
                        }

                        override fun onWrite(
                            pages: Array<out PageRange>?,
                            destination: ParcelFileDescriptor,
                            cancellationSignal: CancellationSignal?,
                            callback: WriteResultCallback,
                        ) {
                            try {
                                FileInputStream(file).use { input ->
                                    FileOutputStream(destination.fileDescriptor).use { output ->
                                        input.copyTo(output)
                                    }
                                }
                                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                            } catch (e: Exception) {
                                callback.onWriteFailed(e.message)
                            }
                        }
                    },
                    PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build(),
                )
            } else {
                shareFile(context, file, "application/pdf", "Download All Cards A4 PDF")
            }
            file
        }
    }
}
