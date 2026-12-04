package com.bisnes.food

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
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
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfExport {
    private const val PAGE_W = 842 // A4 horizontal: tabla ancha y legible
    private const val PAGE_H = 595
    private const val MARGIN = 34f

    private fun paint(size: Float, bold: Boolean = false, color: Int = Color.BLACK, align: Paint.Align = Paint.Align.LEFT) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size; this.color = color; textAlign = align
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

    fun create(context: Context, results: List<ComedorResult>): File {
        val doc = PdfDocument()
        val now = Date()
        val products = results.flatMap { it.lines }.map { it.dishName }.distinct()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
        val canvas = page.canvas
        val title = paint(22f, true)
        val subtitle = paint(10f, false, Color.GRAY)
        val header = paint(10f, true, Color.WHITE)
        val body = paint(10f)
        val bold = paint(10f, true)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(220, 225, 230); strokeWidth = 1f }
        canvas.drawText("COMIDAS ESTEC · PEDIDO DE ALIMENTOS", MARGIN, 42f, title)
        canvas.drawText(SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(now), MARGIN, 61f, subtitle)
        val columns = products.size + 2
        val tableWidth = PAGE_W - MARGIN * 2
        val firstWidth = 112f
        val peopleWidth = 78f
        val productWidth = (((tableWidth - firstWidth - peopleWidth) / (products.size.coerceAtLeast(1))).coerceAtLeast(36f))
        val widths = listOf(firstWidth, peopleWidth) + products.map { productWidth }
        val totalWidth = widths.sum().coerceAtMost(tableWidth)
        val xPositions = mutableListOf<Float>()
        var x = MARGIN
        widths.forEach { xPositions.add(x); x += it }
        var y = 88f
        val rowH = 30f
        // Encabezado
        canvas.drawRoundRect(MARGIN, y, MARGIN + totalWidth, y + rowH, 7f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(28, 51, 65) })
        val headers = listOf("Comedor", "Comensales") + products
        headers.forEachIndexed { index, text ->
            val clipped = if (text.length > 15) text.take(13) + "…" else text
            canvas.drawText(clipped, xPositions[index] + 8f, y + 19f, header)
        }
        y += rowH
        results.forEachIndexed { index, result ->
            if (y + rowH > PAGE_H - 70f) return@forEachIndexed
            if (index % 2 == 0) canvas.drawRect(MARGIN, y, MARGIN + totalWidth, y + rowH, Paint().apply { color = Color.rgb(242, 246, 248) })
            canvas.drawText(result.name.take(18), xPositions[0] + 8f, y + 19f, bold)
            canvas.drawText(result.comensales.toString(), xPositions[1] + 8f, y + 19f, body)
            products.forEachIndexed { pIndex, product ->
                val item = result.lines.firstOrNull { it.dishName == product }
                val value = item?.let { fmtQuantity(it.totalGrams, it.measureType) } ?: "—"
                canvas.drawText(value.take(12), xPositions[pIndex + 2] + 8f, y + 19f, body)
            }
            canvas.drawLine(MARGIN, y + rowH, MARGIN + totalWidth, y + rowH, line)
            y += rowH
        }
        y += 18f
        canvas.drawText("TOTALES GENERALES", MARGIN, y, paint(12f, true))
        y += 12f
        totalsOf(results).forEach { total ->
            if (y < PAGE_H - 20f) {
                canvas.drawText("${total.dishName}: ${fmtQuantity(total.total, total.measureType)}", MARGIN, y + 12f, body)
                y += 18f
            }
        }
        canvas.drawText("Generado por Comidas Estec · Herlan Avila Peña", MARGIN, PAGE_H - 18f, subtitle)
        doc.finishPage(page)
        val dir = File(context.cacheDir, "pdf").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(now)
        val file = File(dir, "pedido_$stamp.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun share(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir pedido PDF"))
    }

    /** Abre el selector nativo de Android: permite elegir impresoras Wi‑Fi instaladas/configuradas. */
    fun print(context: Context, results: List<ComedorResult>) {
        val activity = context as? Activity ?: return
        val manager = activity.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val source = create(context, results)
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(oldAttributes: PrintAttributes?, newAttributes: PrintAttributes?, cancellationSignal: CancellationSignal?, callback: LayoutResultCallback, extras: Bundle?) {
                if (cancellationSignal?.isCanceled == true) { callback.onLayoutCancelled(); return }
                val info = PrintDocumentInfo.Builder(source.name).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build()
                callback.onLayoutFinished(info, true)
            }
            override fun onWrite(pages: Array<out PageRange>?, destination: ParcelFileDescriptor, cancellationSignal: CancellationSignal?, callback: WriteResultCallback) {
                try {
                    FileInputStream(source).use { input -> FileOutputStream(destination.fileDescriptor).use { output -> input.copyTo(output) } }
                    if (cancellationSignal?.isCanceled == true) callback.onWriteCancelled() else callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) { callback.onWriteFailed(e.message) }
            }
        }
        manager.print("Comidas Estec · Pedido", adapter, PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize("A4_LANDSCAPE", "A4 horizontal", 11693, 8268))
            .setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS).build())
    }
}
