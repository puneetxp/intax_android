package `in`.intax.app.pdf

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
import `in`.intax.app.core.Formatters
import `in`.intax.app.data.model.Book
import `in`.intax.app.data.model.InvoiceDetail
import `in`.intax.app.data.model.InvoiceItemInput
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Renders a print-ready A4 (595×842 pt) Indian GST Tax Invoice PDF using Android's
 * built-in PdfDocument API, supports sharing via FileProvider, and native PrintManager printing.
 */
object InvoicePdfGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    fun generate(context: Context, detail: InvoiceDetail, book: Book?): File {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val safeNumber = detail.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "invoice_${detail.id}" }
        val outFile = File(dir, "$safeNumber.pdf")

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = doc.startPage(pageInfo)
        drawInvoice(page.canvas, detail, book)
        doc.finishPage(page)

        FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
        doc.close()
        return outFile
    }

    fun sharePdf(context: Context, pdfFile: File, invoiceNumber: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Tax Invoice $invoiceNumber")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Invoice PDF"))
    }

    fun printPdf(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(jobName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    private fun drawInvoice(canvas: Canvas, detail: InvoiceDetail, book: Book?) {
        val rose = Color.parseColor("#E11D48")
        val slate900 = Color.parseColor("#0F172A")
        val slate600 = Color.parseColor("#475569")
        val slate200 = Color.parseColor("#E2E8F0")
        val slate50 = Color.parseColor("#F8FAFC")

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate200
            strokeWidth = 1f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate900
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate900
            textSize = 9.5f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate600
            textSize = 8.5f
        }
        val rightBodyPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBoldPaint = Paint(headingPaint).apply { textAlign = Paint.Align.RIGHT }

        // Top Brand Accent Banner
        fillPaint.color = rose
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 74f, fillPaint)
        val sellerName = detail.sellerTradename?.takeIf { it.isNotBlank() }
            ?: book?.publicName?.takeIf { it.isNotBlank() }
            ?: book?.name?.takeIf { it.isNotBlank() }
            ?: "INTAX"
        canvas.drawText(sellerName, MARGIN, 34f, titlePaint)
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFE4E6")
            textSize = 9.5f
        }
        val sellerGstin = detail.sellerGstin ?: book?.gstin
        if (!sellerGstin.isNullOrBlank()) {
            canvas.drawText("GSTIN: $sellerGstin", MARGIN, 52f, subPaint)
        } else if (!book?.phone.isNullOrBlank()) {
            canvas.drawText("Phone: ${book.phone}", MARGIN, 52f, subPaint)
        }
        val badgeTextPaint = Paint(titlePaint).apply {
            textAlign = Paint.Align.RIGHT
            textSize = 15f
        }
        canvas.drawText("TAX INVOICE", PAGE_WIDTH - MARGIN, 34f, badgeTextPaint)
        val statusTextPaint = Paint(subPaint).apply { textAlign = Paint.Align.RIGHT }
        val effStatus = Formatters.effectiveInvoiceStatus(detail.status, detail.dueDate).uppercase()
        canvas.drawText("${detail.invoiceNumber}  •  $effStatus", PAGE_WIDTH - MARGIN, 52f, statusTextPaint)

        var y = 104f

        // Seller & Invoice Meta Columns
        canvas.drawText("BILL TO", MARGIN, y, mutedPaint)
        canvas.drawText("INVOICE DETAILS", 340f, y, mutedPaint)
        y += 16f

        val clientName = detail.client?.name?.takeIf { it.isNotBlank() } ?: "Walk-in Customer"
        canvas.drawText(clientName, MARGIN, y, headingPaint)
        canvas.drawText("Invoice No:", 340f, y, mutedPaint)
        canvas.drawText(detail.invoiceNumber, PAGE_WIDTH - MARGIN, y, rightBodyPaint)
        y += 14f

        detail.client?.phone?.takeIf { it.isNotBlank() }?.let {
            canvas.drawText("Phone: $it", MARGIN, y, bodyPaint)
        }
        canvas.drawText("Issue Date:", 340f, y, mutedPaint)
        canvas.drawText(Formatters.shortDate(detail.createdAt), PAGE_WIDTH - MARGIN, y, rightBodyPaint)
        y += 14f

        detail.client?.gstin?.takeIf { it.isNotBlank() }?.let {
            canvas.drawText("GSTIN: $it", MARGIN, y, bodyPaint)
        }
        canvas.drawText("Due Date:", 340f, y, mutedPaint)
        canvas.drawText(Formatters.shortDate(detail.dueDate), PAGE_WIDTH - MARGIN, y, rightBodyPaint)
        y += 14f

        val addr = detail.shippingAddress?.takeIf { it.isNotBlank() }
            ?: detail.client?.address?.takeIf { it.isNotBlank() }
        if (addr != null) {
            canvas.drawText(addr.take(55), MARGIN, y, mutedPaint)
        }
        detail.paymentMethod?.takeIf { it.isNotBlank() }?.let {
            canvas.drawText("Payment:", 340f, y, mutedPaint)
            canvas.drawText(it, PAGE_WIDTH - MARGIN, y, rightBodyPaint)
        }

        y += 28f

        // Line Items Table Header
        fillPaint.color = slate50
        canvas.drawRect(MARGIN, y - 14f, PAGE_WIDTH - MARGIN, y + 10f, fillPaint)
        canvas.drawLine(MARGIN, y + 10f, PAGE_WIDTH - MARGIN, y + 10f, linePaint)

        val colHsn = 285f
        val colQty = 365f
        val colRate = 450f
        val colAmt = PAGE_WIDTH - MARGIN

        canvas.drawText("ITEM / DESCRIPTION", MARGIN + 6f, y + 1f, headingPaint)
        canvas.drawText("HSN", colHsn, y + 1f, headingPaint)
        canvas.drawText("QTY", colQty, y + 1f, headingPaint.apply { textAlign = Paint.Align.RIGHT })
        headingPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("RATE", colRate, y + 1f, rightBoldPaint)
        canvas.drawText("AMOUNT", colAmt - 6f, y + 1f, rightBoldPaint)
        y += 28f

        // Line Items
        val maxY = PAGE_HEIGHT - 190f
        for (item in detail.items) {
            if (y > maxY) break
            canvas.drawText(item.description.take(40), MARGIN + 6f, y, bodyPaint)
            if (!item.hsn.isNullOrBlank()) {
                canvas.drawText(item.hsn.take(10), colHsn, y, mutedPaint)
            }
            val rightQty = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(Formatters.trimZeros(item.qty), colQty, y, rightQty)
            canvas.drawText(Formatters.formatInr(item.rate), colRate, y, rightBodyPaint)
            canvas.drawText(Formatters.formatInr(item.amount), colAmt - 6f, y, rightBodyPaint)
            y += 10f
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
            y += 16f
        }

        // Totals Box
        y += 12f
        val totals = Formatters.calculateInvoiceTotals(
            detail.items.map { InvoiceItemInput(it.description, it.hsn, it.qty, it.rate) },
            detail.gstRate
        )
        val labelX = 355f
        val valX = PAGE_WIDTH - MARGIN - 6f

        canvas.drawText("Subtotal", labelX, y, mutedPaint)
        canvas.drawText(Formatters.formatInr(totals.subtotal), valX, y, rightBodyPaint)
        y += 16f

        val halfRate = Formatters.trimZeros(detail.gstRate / 2.0)
        canvas.drawText("CGST ($halfRate%)", labelX, y, mutedPaint)
        canvas.drawText(Formatters.formatInr(totals.cgst), valX, y, rightBodyPaint)
        y += 16f

        canvas.drawText("SGST ($halfRate%)", labelX, y, mutedPaint)
        canvas.drawText(Formatters.formatInr(totals.sgst), valX, y, rightBodyPaint)
        y += 10f

        fillPaint.color = slate50
        canvas.drawRect(labelX - 10f, y, PAGE_WIDTH - MARGIN, y + 28f, fillPaint)
        val grandLabel = Paint(headingPaint).apply { textSize = 12f; color = rose }
        val grandVal = Paint(rightBoldPaint).apply { textSize = 12f; color = rose }
        canvas.drawText("TOTAL", labelX, y + 18f, grandLabel)
        canvas.drawText(Formatters.formatInr(detail.amount.takeIf { it > 0 } ?: totals.total), valX, y + 18f, grandVal)
        y += 48f

        // Notes
        if (!detail.notes.isNullOrBlank()) {
            canvas.drawText("NOTES", MARGIN, y, mutedPaint)
            y += 14f
            canvas.drawText(detail.notes.take(90), MARGIN, y, bodyPaint)
        }

        // Footer
        val footerPaint = Paint(mutedPaint).apply { textAlign = Paint.Align.CENTER }
        canvas.drawLine(MARGIN, PAGE_HEIGHT - 44f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 44f, linePaint)
        canvas.drawText(
            "Generated with INTAX  •  Thank you for your business",
            PAGE_WIDTH / 2f,
            PAGE_HEIGHT - 26f,
            footerPaint
        )
    }
}
