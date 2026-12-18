package com.example.util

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
import android.print.pdf.PrintedPdfDocument
import com.example.model.PosTransaction
import java.io.FileOutputStream

object ReceiptPrinter {

  fun buildReceiptPlainText(tx: PosTransaction): String = buildString {
    appendLine("SEBLAK ROK PÉNDÉK")
    appendLine("Hj. Tita Agustina Ilham")
    appendLine("${tx.date} ${tx.time}")
    appendLine("No: ${tx.id}")
    appendLine("--------------------------------")
    appendLine("Pelanggan : ${tx.customer}")
    appendLine("Jenis     : ${tx.tableOrType}")
    appendLine("Pedas     : ${tx.spice}")
    appendLine("--------------------------------")
    tx.items.forEach { item ->
      appendLine("${item.name} x${item.qty}  ${CurrencyFormatter.formatRp(item.price * item.qty)}")
      if (item.note.isNotBlank()) {
        appendLine("  * ${item.note}")
      }
    }
    appendLine("--------------------------------")
    appendLine("TOTAL     : ${CurrencyFormatter.formatRp(tx.total)}")
    appendLine("Bayar (${tx.paymentMethod}) : ${CurrencyFormatter.formatRp(tx.cashReceived)}")
    appendLine("Kembalian : ${CurrencyFormatter.formatRp(tx.change)}")
    appendLine("--------------------------------")
    appendLine("Terima kasih sudah jajan!")
  }

  fun shareReceiptText(context: Context, tx: PosTransaction) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, "Struk Seblak Rok Péndék - ${tx.id}")
      putExtra(Intent.EXTRA_TEXT, buildReceiptPlainText(tx))
    }
    context.startActivity(Intent.createChooser(sendIntent, "Bagikan Struk"))
  }

  fun printReceipt(context: Context, tx: PosTransaction) {
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    val jobName = "Struk-${tx.id}"
    val adapter = ReceiptPrintAdapter(context, tx)
    val attrs = PrintAttributes.Builder()
      .setMediaSize(PrintAttributes.MediaSize.ISO_A6)
      .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
      .build()
    printManager.print(jobName, adapter, attrs)
  }

  private class ReceiptPrintAdapter(
    private val context: Context,
    private val tx: PosTransaction,
  ) : PrintDocumentAdapter() {
    private var pdfDocument: PrintedPdfDocument? = null

    override fun onLayout(
      oldAttributes: PrintAttributes?,
      newAttributes: PrintAttributes,
      cancellationSignal: CancellationSignal?,
      callback: LayoutResultCallback,
      extras: Bundle?,
    ) {
      pdfDocument = PrintedPdfDocument(context, newAttributes)
      if (cancellationSignal?.isCanceled == true) {
        callback.onLayoutCancelled()
        return
      }
      val info = PrintDocumentInfo.Builder("struk_${tx.id}.pdf")
        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
        .setPageCount(1)
        .build()
      callback.onLayoutFinished(info, true)
    }

    override fun onWrite(
      pages: Array<out PageRange>,
      destination: ParcelFileDescriptor,
      cancellationSignal: CancellationSignal?,
      callback: WriteResultCallback,
    ) {
      val doc = pdfDocument ?: return
      val page = doc.startPage(0)
      if (cancellationSignal?.isCanceled == true) {
        doc.close()
        pdfDocument = null
        callback.onWriteCancelled()
        return
      }
      drawReceiptOnCanvas(page.canvas, page.info)
      doc.finishPage(page)

      try {
        FileOutputStream(destination.fileDescriptor).use { out ->
          doc.writeTo(out)
        }
        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
      } catch (e: Exception) {
        callback.onWriteFailed(e.message)
      } finally {
        doc.close()
        pdfDocument = null
      }
    }

    private fun drawReceiptOnCanvas(canvas: Canvas, info: PdfDocument.PageInfo) {
      val pageWidth = info.pageWidth.toFloat()
      val margin = 20f
      val contentWidth = pageWidth - margin * 2
      var y = 28f

      val titlePaint = Paint().apply {
        color = Color.BLACK
        textSize = 13f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
      }
      val centerPaint = Paint().apply {
        color = Color.BLACK
        textSize = 9.5f
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.CENTER
      }
      val leftPaint = Paint().apply {
        color = Color.BLACK
        textSize = 9.5f
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.LEFT
      }
      val boldLeftPaint = Paint(leftPaint).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
      }
      val rightPaint = Paint(leftPaint).apply {
        textAlign = Paint.Align.RIGHT
      }
      val boldRightPaint = Paint(rightPaint).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
      }
      val linePaint = Paint().apply {
        color = Color.DKGRAY
        strokeWidth = 0.8f
      }

      val centerX = pageWidth / 2f
      canvas.drawText("SEBLAK ROK PÉNDÉK", centerX, y, titlePaint)
      y += 14f
      canvas.drawText("Hj. Tita Agustina Ilham", centerX, y, centerPaint)
      y += 12f
      canvas.drawText("${tx.date} ${tx.time}", centerX, y, centerPaint)
      y += 12f
      canvas.drawText("No: ${tx.id}", centerX, y, centerPaint)
      y += 10f
      canvas.drawLine(margin, y, margin + contentWidth, y, linePaint)
      y += 14f

      canvas.drawText("Pelanggan : ${tx.customer} (${tx.tableOrType})", margin, y, leftPaint)
      y += 12f
      canvas.drawText("Level     : ${tx.spice}", margin, y, leftPaint)
      y += 10f
      canvas.drawLine(margin, y, margin + contentWidth, y, linePaint)
      y += 14f

      tx.items.forEach { item ->
        val label = "${item.name} x${item.qty}"
        val priceStr = CurrencyFormatter.formatRp(item.price * item.qty)
        canvas.drawText(label.take(26), margin, y, leftPaint)
        canvas.drawText(priceStr, margin + contentWidth, y, rightPaint)
        y += 12f
        if (item.note.isNotBlank()) {
          canvas.drawText("  * ${item.note}", margin, y, leftPaint)
          y += 11f
        }
      }

      y += 4f
      canvas.drawLine(margin, y, margin + contentWidth, y, linePaint)
      y += 14f

      canvas.drawText("TOTAL", margin, y, boldLeftPaint)
      canvas.drawText(CurrencyFormatter.formatRp(tx.total), margin + contentWidth, y, boldRightPaint)
      y += 13f
      canvas.drawText("Bayar (${tx.paymentMethod})", margin, y, leftPaint)
      canvas.drawText(CurrencyFormatter.formatRp(tx.cashReceived), margin + contentWidth, y, rightPaint)
      y += 13f
      canvas.drawText("Kembalian", margin, y, leftPaint)
      canvas.drawText(CurrencyFormatter.formatRp(tx.change), margin + contentWidth, y, rightPaint)
      y += 12f
      canvas.drawLine(margin, y, margin + contentWidth, y, linePaint)
      y += 16f
      canvas.drawText("Terima kasih sudah jajan!", centerX, y, centerPaint)
    }
  }
}
