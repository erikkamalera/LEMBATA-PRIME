package com.example.media

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.OutputStream
import java.util.Locale

/**
 * Generates real CSV and native Android PDF reports for batch BPM analysis results.
 * Zero external library dependencies; writes directly to SAF OutputStreams.
 */
object TempoBatchExportHelper {

    fun buildCsv(items: List<TempoAnalysisResult>): String {
        val sb = StringBuilder()
        sb.appendLine("Judul,BPM,Half_BPM,Double_BPM,Tanda_Birama,Confidence_Score,Stabilitas,Tempo_Berubah,Kualitas,Durasi_Detik,Genre_Hint")
        for (item in items) {
            val safeTitle = "\"" + item.title.replace("\"", "\"\"") + "\""
            val conf = String.format(Locale.US, "%.2f", item.confidence)
            val stab = String.format(Locale.US, "%.2f", item.tempoStability)
            val durSec = String.format(Locale.US, "%.1f", item.durationMs / 1000f)
            sb.appendLine(
                "$safeTitle,${String.format(Locale.US, "%.2f", item.bpm)},${String.format(Locale.US, "%.2f", item.halfBpm)}," +
                    "${String.format(Locale.US, "%.2f", item.doubleBpm)},${item.timeSignature},$conf,$stab," +
                    "${if (item.isVariableTempo) "Ya" else "Tidak"},\"${item.detectionQuality}\",$durSec,\"${item.genreHint}\""
            )
        }
        return sb.toString()
    }

    fun writePdf(out: OutputStream, items: List<TempoAnalysisResult>) {
        val doc = PdfDocument()
        val pageWidth = 595 // A4 pt @ 72dpi
        val pageHeight = 842
        val margin = 36f
        val lineHeight = 22f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#091347")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 9.5f
        }
        val headerBg = Paint().apply { color = Color.parseColor("#0F1C5E") }
        val headerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9f
        }
        val rowAlt = Paint().apply { color = Color.parseColor("#F1F5F9") }
        val divider = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 0.8f }

        var pageNum = 1
        var y = margin
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas: Canvas = page.canvas

        fun drawPageHeader() {
            y = margin + 16f
            canvas.drawText("Laporan Batch Analisis BPM — LEMBATA PRIME", margin, y, titlePaint)
            y += 16f
            canvas.drawText(
                "Total trek: ${items.size} • Confidence adalah skor konsistensi sinyal (bukan jaminan akurasi mutlak).",
                margin, y, subPaint
            )
            y += 16f
            canvas.drawRect(margin, y, pageWidth - margin, y + 22f, headerBg)
            canvas.drawText("Judul Lagu", margin + 6f, y + 14.5f, headerText)
            canvas.drawText("BPM", 285f, y + 14.5f, headerText)
            canvas.drawText("Birama", 345f, y + 14.5f, headerText)
            canvas.drawText("Conf.", 395f, y + 14.5f, headerText)
            canvas.drawText("Durasi", 442f, y + 14.5f, headerText)
            canvas.drawText("Kualitas", 492f, y + 14.5f, headerText)
            y += 22f
        }

        try {
            drawPageHeader()

            items.forEachIndexed { idx, item ->
                if (y + lineHeight > pageHeight - margin) {
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    drawPageHeader()
                }
                if (idx % 2 == 1) {
                    canvas.drawRect(margin, y, pageWidth - margin, y + lineHeight, rowAlt)
                }
                val titleClip = if (item.title.length > 34) item.title.take(31) + "..." else item.title
                canvas.drawText(titleClip, margin + 6f, y + 14.5f, cellPaint)
                canvas.drawText(String.format(Locale.US, "%.2f", item.bpm), 285f, y + 14.5f, cellPaint)
                canvas.drawText(item.timeSignature, 345f, y + 14.5f, cellPaint)
                canvas.drawText(String.format(Locale.US, "%.2f", item.confidence), 395f, y + 14.5f, cellPaint)
                canvas.drawText(formatStudioTimecode(item.durationMs), 442f, y + 14.5f, cellPaint)
                canvas.drawText(item.detectionQuality.take(8), 492f, y + 14.5f, cellPaint)
                canvas.drawLine(margin, y + lineHeight, pageWidth - margin, y + lineHeight, divider)
                y += lineHeight
            }

            doc.finishPage(page)
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }
}
