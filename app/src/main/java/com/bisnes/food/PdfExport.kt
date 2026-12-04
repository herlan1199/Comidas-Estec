package com.bisnes.food

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfExport {
    private const val PAGE_W = 595 // A4 a 72 dpi
    private const val PAGE_H = 842
    private const val MARGIN = 40f

    private class PageWriter(private val doc: PdfDocument) {
        private var pageNum = 0
        private lateinit var page: PdfDocument.Page
        lateinit var canvas: Canvas
        var y = MARGIN

        init {
            newPage()
        }

        fun newPage() {
            if (pageNum > 0) doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
            canvas = page.canvas
            y = MARGIN
        }

        /** Si no cabe `space` en la página, salta a una nueva. */
        fun ensure(space: Float) {
            if (y + space > PAGE_H - MARGIN) newPage()
        }

        fun finish() = doc.finishPage(page)
    }

    private fun paint(size: Float, bold: Boolean = false, color: Int = Color.BLACK, align: Paint.Align = Paint.Align.LEFT) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            textAlign = align
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

    fun create(context: Context, results: List<ComedorResult>): File {
        val doc = PdfDocument()
        val w = PageWriter(doc)

        val titleP = paint(22f, bold = true)
        val subP = paint(12f, color = Color.GRAY)
        val headP = paint(15f, bold = true)
        val nameP = paint(12f)
        val detailP = paint(11f, color = Color.DKGRAY)
        val warnP = paint(11f, color = Color.rgb(230, 81, 0))
        val kgP = paint(12f, bold = true, align = Paint.Align.RIGHT)
        val linePaint = Paint().apply { color = Color.LTGRAY; strokeWidth = 1f }
        val rightX = PAGE_W - MARGIN
        val detailX = 290f

        val now = Date()
        w.canvas.drawText("Cálculo de raciones", MARGIN, w.y + 22f, titleP)
        w.y += 30f
        w.canvas.drawText(SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(now), MARGIN, w.y + 12f, subP)
        w.y += 34f

        results.forEach { r ->
            w.ensure(70f) // encabezado + al menos un renglón
            w.canvas.drawText("${r.name} — ${r.comensales} comensales", MARGIN, w.y + 15f, headP)
            w.y += 22f
            w.canvas.drawLine(MARGIN, w.y, rightX, w.y, linePaint)
            w.y += 8f

            r.lines.forEach { l ->
                w.ensure(22f)
                val baseline = w.y + 13f
                w.canvas.drawText(l.dishName, MARGIN, baseline, nameP)
                if (l.gramsPerPerson == 0.0) {
                    w.canvas.drawText("sin cantidad", detailX, baseline, warnP)
                } else {
                    val extra = if (l.extra) "  (norma extra)" else ""
                    w.canvas.drawText("${fmtQuantity(l.gramsPerPerson, l.measureType)} × ${r.comensales}$extra", detailX, baseline, detailP)
                }
                w.canvas.drawText(fmtQuantity(l.totalGrams, l.measureType), rightX, baseline, kgP)
                w.y += 20f
            }
            w.y += 16f
        }

        // Totales
        val totals = totalsOf(results)
        w.ensure(60f)
        w.canvas.drawText("Totales (todos los comedores)", MARGIN, w.y + 15f, headP)
        w.y += 22f
        w.canvas.drawLine(MARGIN, w.y, rightX, w.y, linePaint)
        w.y += 8f
        totals.forEach { total ->
            w.ensure(22f)
            val baseline = w.y + 13f
            w.canvas.drawText(total.dishName, MARGIN, baseline, nameP)
            w.canvas.drawText(fmtQuantity(total.total, total.measureType), rightX, baseline, kgP)
            w.y += 20f
        }

        w.finish()

        val dir = File(context.cacheDir, "pdf").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(now)
        val file = File(dir, "raciones_$stamp.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun share(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir PDF"))
    }
}
