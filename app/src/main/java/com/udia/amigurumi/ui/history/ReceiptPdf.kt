package com.udia.amigurumi.ui.history

import android.content.Context
import android.graphics.Canvas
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
import com.udia.amigurumi.data.Sale
import com.udia.amigurumi.data.SaleItem
import com.udia.amigurumi.data.SaleStatus
import com.udia.amigurumi.ui.formatDateTime
import com.udia.amigurumi.ui.formatMoney
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream

/** Recibo de venda em PDF (A4), usado para exportar e para imprimir. */
object ReceiptPdf {
    const val BUSINESS_NAME = "Amigurumi.udia"

    private const val LEFT = 40f
    private const val RIGHT = 555f
    private const val BOTTOM = 790f

    private class Pager(private val doc: PdfDocument) {
        private var number = 0
        private var page: PdfDocument.Page? = null
        lateinit var canvas: Canvas
        var y = 0f

        init { next() }

        fun next() {
            page?.let { doc.finishPage(it) }
            number++
            val p = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, number).create())
            page = p; canvas = p.canvas; y = 56f
        }

        fun ensure(height: Float) { if (y + height > BOTTOM) next() }
        fun finish() { page?.let { doc.finishPage(it) } }
    }

    fun bytes(sale: Sale, items: List<SaleItem>): ByteArray {
        val doc = PdfDocument()
        try {
            draw(doc, sale, items)
            return ByteArrayOutputStream().also { doc.writeTo(it) }.toByteArray()
        } finally {
            doc.close()
        }
    }

    private fun draw(doc: PdfDocument, sale: Sale, items: List<SaleItem>) {
        fun paint(size: Float, bold: Boolean = false, color: Int = 0xFF39343B.toInt()) =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size; this.color = color
                typeface = if (bold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT
            }
        val title = paint(22f, bold = true)
        val bold = paint(11f, bold = true)
        val normal = paint(11f)
        val muted = paint(10f, color = 0xFF77717A.toInt())
        val big = paint(15f, bold = true)
        val accent = Paint().apply { color = 0xFFC98F9D.toInt(); strokeWidth = 2f }
        val thin = Paint().apply { color = 0xFFEAE4F1.toInt(); strokeWidth = 1f }

        val pager = Pager(doc)
        fun text(s: String, x: Float, p: Paint) = pager.canvas.drawText(s, x, pager.y, p)
        fun right(s: String, x: Float, p: Paint) = pager.canvas.drawText(s, x - p.measureText(s), pager.y, p)
        fun rule(p: Paint) = pager.canvas.drawLine(LEFT, pager.y, RIGHT, pager.y, p)
        fun fit(s: String, p: Paint, maxW: Float): String {
            val n = p.breakText(s, true, maxW, null)
            return if (n >= s.length) s else s.take((n - 1).coerceAtLeast(0)) + "…"
        }

        text(BUSINESS_NAME, LEFT, title); pager.y += 14f
        rule(accent); pager.y += 26f
        text("Recibo de venda nº ${sale.id}", LEFT, big)
        if (sale.status == SaleStatus.CANCELLED) right("VENDA CANCELADA", RIGHT, big)
        pager.y += 24f

        fun info(label: String, value: String) {
            text(label, LEFT, muted); text(value, LEFT + 70f, normal); pager.y += 17f
        }
        info("Data", formatDateTime(sale.date))
        sale.customerName?.let { info("Cliente", it) }
        info("Pagamento", sale.paymentMethod.label)
        if (sale.status == SaleStatus.CANCELLED && sale.cancellationDate != null)
            info("Cancelada em", formatDateTime(sale.cancellationDate))
        pager.y += 14f

        fun header() {
            text("Qtd", LEFT, bold); text("Produto", LEFT + 40f, bold)
            right("Unitário", 460f, bold); right("Subtotal", RIGHT, bold)
            pager.y += 8f; rule(thin); pager.y += 16f
        }
        header()
        items.forEach { it ->
            if (pager.y + 20f > BOTTOM) { pager.next(); header() }
            text("${it.quantity}×", LEFT, normal)
            text(fit(it.productName, normal, 320f), LEFT + 40f, normal)
            right(formatMoney(it.unitPrice), 460f, normal)
            right(formatMoney(it.subtotal), RIGHT, normal)
            pager.y += 20f
        }

        pager.ensure(110f)
        rule(thin); pager.y += 20f
        text("Subtotal", 350f, normal); right(formatMoney(sale.totalAmount + sale.discount), RIGHT, normal); pager.y += 18f
        text("Desconto", 350f, normal); right("- " + formatMoney(sale.discount), RIGHT, normal); pager.y += 24f
        text("Total", 350f, big); right(formatMoney(sale.totalAmount), RIGHT, big); pager.y += 44f

        text("Agradecemos a preferência!", LEFT, normal); pager.y += 16f
        text("Documento sem valor fiscal.", LEFT, muted)
        pager.finish()
    }

    /** Abre a tela de impressão do Android (também permite "Salvar como PDF"). */
    fun print(context: Context, sale: Sale, items: List<SaleItem>) {
        val data = bytes(sale, items)
        val name = "Recibo-venda-${sale.id}"
        val manager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        manager.print(name, object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?, newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?, callback: LayoutResultCallback?, extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) { callback?.onLayoutCancelled(); return }
                val info = PrintDocumentInfo.Builder("$name.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?, destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?, callback: WriteResultCallback?
            ) {
                try {
                    FileOutputStream(destination?.fileDescriptor).use { it.write(data) }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }, null)
    }
}
