package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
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
import com.example.core.AttendanceRecord
import com.example.core.AuditLog
import com.example.core.Duty
import com.example.core.Guild
import com.example.core.GuildDocument
import com.example.core.House
import com.example.core.LateEntry
import com.example.core.Member
import com.example.core.Notice
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object ExportUtils {

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun safeShareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun csvEscape(raw: String): String {
        val safe = raw.replace("\"", "\"\"")
        return if (safe.contains(',') || safe.contains('"') || safe.contains('\n')) "\"$safe\"" else safe
    }

    fun exportCsvReport(
        context: Context,
        guild: Guild,
        reportName: String,
        headers: List<String>,
        rows: List<List<String>>,
    ): Result<File> {
        return try {
            val sb = StringBuilder()
            sb.append('\uFEFF') // UTF-8 BOM for Sinhala Excel compatibility
            sb.append(headers.joinToString(",") { csvEscape(it) }).append('\n')
            rows.forEach { row ->
                sb.append(row.joinToString(",") { csvEscape(it) }).append('\n')
            }
            val safeName = reportName.lowercase().replace(Regex("[^a-z0-9]+"), "_")
            val file = File(exportsDir(context), "uniguild_${guild.joinCode}_${safeName}_${QrUtils.todayDateKey()}.csv")
            file.writeText(sb.toString(), Charsets.UTF_8)
            safeShareFile(context, file, "text/csv", "Export CSV Report")
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportAttendanceCsv(
        context: Context,
        guild: Guild,
        reportName: String,
        records: List<AttendanceRecord>,
    ): Result<File> = exportCsvReport(
        context = context,
        guild = guild,
        reportName = reportName,
        headers = listOf("Date", "Type", "Admission No", "Member Name", "Grade", "House", "Duty", "Status", "Source", "Check-In", "Check-Out", "Duration (min)"),
        rows = records.map { a ->
            listOf(
                a.dateKey,
                a.recordType,
                a.admissionNo,
                a.memberName,
                a.grade,
                a.houseName,
                a.dutyTitle,
                a.status,
                a.source,
                if (a.checkInAtMs > 0) QrUtils.formatTime(a.checkInAtMs) else "",
                if (a.checkOutAtMs > 0) QrUtils.formatTime(a.checkOutAtMs) else "",
                a.durationMinutes.toString(),
            )
        },
    )

    fun exportLateCsv(
        context: Context,
        guild: Guild,
        entries: List<LateEntry>,
    ): Result<File> = exportCsvReport(
        context = context,
        guild = guild,
        reportName = "late_arrival",
        headers = listOf("Date", "Arrival Time", "Minutes Late", "Admission No", "Member Name", "Grade", "Reason"),
        rows = entries.map { l ->
            listOf(l.dateKey, l.arrivalTimeText, l.minutesLate.toString(), l.admissionNo, l.memberName, l.grade, l.reasonCategory)
        },
    )

    fun exportHousesCsv(
        context: Context,
        guild: Guild,
        houses: List<House>,
    ): Result<File> = exportCsvReport(
        context = context,
        guild = guild,
        reportName = "house_points",
        headers = listOf("House (EN)", "House (SI)", "Captain", "Total Points"),
        rows = houses.map { h ->
            listOf(h.nameEn, h.nameSi, h.captainName, h.points.toString())
        },
    )

    private fun drawMemberCard(
        canvas: Canvas,
        rect: RectF,
        guild: Guild,
        member: Member,
        lang: AppLanguage,
        primaryHex: String = "#0B5D34",
        accentHex: String = "#F5C518",
    ) {
        val primary = try { Color.parseColor(primaryHex) } catch (_: Exception) { Color.parseColor("#0B5D34") }
        val accent = try { Color.parseColor(accentHex) } catch (_: Exception) { Color.parseColor("#F5C518") }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CCE3D5")
            style = Paint.Style.STROKE
            strokeWidth = rect.width() * 0.008f
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primary }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        val radius = rect.width() * 0.04f

        canvas.drawRoundRect(rect, radius, radius, bgPaint)
        canvas.save()
        val headerHeight = rect.height() * 0.25f
        canvas.clipRect(rect.left, rect.top, rect.right, rect.top + headerHeight)
        canvas.drawRoundRect(rect, radius, radius, headerPaint)
        canvas.restore()
        canvas.drawRect(rect.left, rect.top + headerHeight, rect.right, rect.top + headerHeight + rect.height() * 0.025f, accentPaint)
        canvas.drawRoundRect(rect, radius, radius, borderPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = rect.height() * 0.075f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E7F3EC")
            textSize = rect.height() * 0.048f
        }
        val pad = rect.width() * 0.055f
        canvas.drawText(guild.displayName(lang).take(26), rect.left + pad, rect.top + headerHeight * 0.50f, titlePaint)
        canvas.drawText("UniGuild • ${guild.registrationNumber}", rect.left + pad, rect.top + headerHeight * 0.80f, subPaint)

        val textTop = rect.top + headerHeight + rect.height() * 0.14f
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#101D16")
            textSize = rect.height() * 0.078f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#485E52")
            textSize = rect.height() * 0.052f
        }
        val rolePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primary
            textSize = rect.height() * 0.052f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        canvas.drawText(member.displayName(lang).take(20), rect.left + pad, textTop, namePaint)
        canvas.drawText(member.parsedRole.label(lang), rect.left + pad, textTop + rect.height() * 0.085f, rolePaint)
        canvas.drawText("ADM: ${member.admissionNo}  •  Gr ${member.gradeAndClass}", rect.left + pad, textTop + rect.height() * 0.165f, metaPaint)
        canvas.drawText("House: ${member.houseName.ifBlank { "—" }}", rect.left + pad, textTop + rect.height() * 0.24f, metaPaint)
        canvas.drawText(
            "Valid: ${if (member.qrTokenExpiryMs > 0) QrUtils.formatDateShort(member.qrTokenExpiryMs) else "Active"}",
            rect.left + pad,
            rect.bottom - rect.height() * 0.08f,
            metaPaint,
        )

        // Pure opaque random secure token ONLY (zero personal info inside QR)
        val qrSize = (rect.height() * 0.56f).toInt().coerceAtLeast(64)
        val qrBmp = QrUtils.generateQrBitmap(member.qrToken, qrSize, primary)
        if (qrBmp != null) {
            val qrLeft = rect.right - pad - qrSize
            val qrTop = rect.top + headerHeight + (rect.height() - headerHeight - qrSize) / 2f
            canvas.drawBitmap(qrBmp, qrLeft, qrTop, null)
            qrBmp.recycle()
        }
    }

    fun exportIndividualCardPng(
        context: Context,
        guild: Guild,
        member: Member,
        lang: AppLanguage,
    ): Result<File> {
        return try {
            val width = 1020
            val height = 620
            val bmp = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.WHITE)
            drawMemberCard(
                canvas,
                RectF(16f, 16f, width - 16f, height - 16f),
                guild,
                member,
                lang,
                guild.primaryHex,
                guild.accentHex,
            )
            val file = File(exportsDir(context), "uniguild_${member.admissionNo.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.png")
            FileOutputStream(file).use { out ->
                bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
            }
            bmp.recycle()
            safeShareFile(context, file, "image/png", "Share QR ID Card")
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportAndPrintA4Sheet(
        context: Context,
        guild: Guild,
        members: List<Member>,
        lang: AppLanguage,
    ): Result<File> {
        if (members.isEmpty()) return Result.failure(IllegalStateException("No members to export."))
        return try {
            val pageWidth = 595
            val pageHeight = 842
            val cols = 2
            val rows = 4
            val perPage = cols * rows
            val marginX = 28f
            val marginY = 34f
            val gapX = 16f
            val gapY = 18f
            val cardW = (pageWidth - marginX * 2 - gapX) / cols
            val cardH = (pageHeight - marginY * 2 - gapY * (rows - 1)) / rows

            val doc = PdfDocument()
            members.chunked(perPage).forEachIndexed { pageIndex, chunk ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                chunk.forEachIndexed { idx, member ->
                    val col = idx % cols
                    val row = idx / cols
                    val left = marginX + col * (cardW + gapX)
                    val top = marginY + row * (cardH + gapY)
                    drawMemberCard(
                        canvas,
                        RectF(left, top, left + cardW, top + cardH),
                        guild,
                        member,
                        lang,
                        guild.primaryHex,
                        guild.accentHex,
                    )
                }
                doc.finishPage(page)
            }
            val file = File(exportsDir(context), "uniguild_cards_${guild.joinCode}.pdf")
            FileOutputStream(file).use { out -> doc.writeTo(out) }
            doc.close()

            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            if (printManager != null) {
                val adapter = object : PrintDocumentAdapter() {
                    override fun onLayout(
                        oldAttributes: PrintAttributes?,
                        newAttributes: PrintAttributes?,
                        cancellationSignal: CancellationSignal?,
                        callback: LayoutResultCallback,
                        extras: Bundle?,
                    ) {
                        if (cancellationSignal?.isCanceled == true) {
                            callback.onLayoutCancelled()
                            return
                        }
                        val info = PrintDocumentInfo.Builder(file.name)
                            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                            .setPageCount((members.size + perPage - 1) / perPage)
                            .build()
                        callback.onLayoutFinished(info, true)
                    }

                    override fun onWrite(
                        pages: Array<out PageRange>?,
                        destination: ParcelFileDescriptor?,
                        cancellationSignal: CancellationSignal?,
                        callback: WriteResultCallback,
                    ) {
                        try {
                            FileInputStream(file).use { input ->
                                FileOutputStream(destination?.fileDescriptor).use { output ->
                                    input.copyTo(output)
                                }
                            }
                            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                        } catch (e: Exception) {
                            callback.onWriteFailed(e.message)
                        }
                    }
                }
                printManager.print(
                    "UniGuild QR Cards - ${guild.nameEn}",
                    adapter,
                    PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build(),
                )
            } else {
                safeShareFile(context, file, "application/pdf", "Share A4 QR Sheet PDF")
            }
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportGuildBackupJson(
        context: Context,
        guild: Guild,
        members: List<Member>,
        houses: List<House>,
        duties: List<Duty>,
        attendance: List<AttendanceRecord>,
        notices: List<Notice>,
        documents: List<GuildDocument>,
        auditLogs: List<AuditLog>,
    ): Result<File> {
        return try {
            val root = JSONObject().apply {
                put("exportedAt", QrUtils.todayDateKey() + "T" + QrUtils.formatTime(System.currentTimeMillis()))
                put("guild", JSONObject().apply {
                    put("id", guild.id)
                    put("nameEn", guild.nameEn)
                    put("nameSi", guild.nameSi)
                    put("registrationNumber", guild.registrationNumber)
                    put("joinCode", guild.joinCode)
                    put("cutoff", guild.cutoffFormatted)
                })
                put("members", JSONArray(members.map { m ->
                    JSONObject().apply {
                        put("id", m.id)
                        put("admissionNo", m.admissionNo)
                        put("fullNameEn", m.fullNameEn)
                        put("grade", m.grade)
                        put("className", m.className)
                        put("role", m.role)
                        put("houseName", m.houseName)
                        put("points", m.points)
                        put("qrRevoked", m.qrRevoked)
                    }
                }))
                put("houses", JSONArray(houses.map { h ->
                    JSONObject().apply {
                        put("nameEn", h.nameEn)
                        put("nameSi", h.nameSi)
                        put("points", h.points)
                    }
                }))
                put("duties", JSONArray(duties.map { d ->
                    JSONObject().apply {
                        put("titleEn", d.titleEn)
                        put("location", d.location)
                        put("dutyDate", d.dutyDate)
                        put("startTime", d.startTime)
                        put("endTime", d.endTime)
                    }
                }))
                put("attendance", JSONArray(attendance.map { a ->
                    JSONObject().apply {
                        put("recordType", a.recordType)
                        put("dateKey", a.dateKey)
                        put("memberName", a.memberName)
                        put("status", a.status)
                        put("source", a.source)
                        put("durationMinutes", a.durationMinutes)
                    }
                }))
                put("noticesCount", notices.size)
                put("documentsCount", documents.size)
                put("auditLogsCount", auditLogs.size)
            }
            val file = File(exportsDir(context), "uniguild_backup_${guild.joinCode}_${QrUtils.todayDateKey()}.json")
            file.writeText(root.toString(2))
            safeShareFile(context, file, "application/json", "Export Guild Backup JSON")
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
