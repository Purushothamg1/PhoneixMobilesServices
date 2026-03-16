package com.phoenix.invoice.pdf

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.phoenix.invoice.data.db.entities.CompanyProfile
import com.phoenix.invoice.data.db.entities.Invoice
import com.phoenix.invoice.data.db.entities.InvoiceItem
import com.phoenix.invoice.utils.toDisplayDateLong
import com.phoenix.invoice.utils.toRupee
import java.io.File
import java.io.FileOutputStream

object PdfGenerator {

    // A4 @ 72dpi
    private const val W = 595f
    private const val H = 842f
    private const val M = 36f   // margin

    fun generate(
        context: Context,
        company: CompanyProfile,
        invoice: Invoice,
        items: List<InvoiceItem>
    ): String? {
        return try {
            val doc  = PdfDocument()
            val info = PdfDocument.PageInfo.Builder(W.toInt(), H.toInt(), 1).create()
            val page = doc.startPage(info)
            val c    = page.canvas

            when (invoice.template) {
                1    -> renderGSTProfessional(c, company, invoice, items, context)
                2    -> renderElegantCorporate(c, company, invoice, items, context)
                3    -> renderCompactRetail(c, company, invoice, items, context)
                4    -> renderCreativeBold(c, company, invoice, items, context)
                else -> renderMinimalModern(c, company, invoice, items, context)
            }

            doc.finishPage(page)
            val dir  = File(context.getExternalFilesDir(null), "PhoenixInvoices")
            dir.mkdirs()
            val file = File(dir, "Invoice-${invoice.invoiceNumber}.pdf")
            doc.writeTo(FileOutputStream(file))
            doc.close()
            file.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // ─────────────────────────────────────────────────────────────────────
    // TEMPLATE 0 — MINIMAL MODERN  (dark navy header, crisp white body)
    // ─────────────────────────────────────────────────────────────────────

    private fun renderMinimalModern(
        c: Canvas, co: CompanyProfile, inv: Invoice, items: List<InvoiceItem>, ctx: Context
    ) {
        // Header band
        c.drawRect(0f, 0f, W, 130f, fill(0xFF16213E))
        // Accent bar
        c.drawRect(0f, 130f, W, 135f, fill(0xFFE94560))

        // Logo
        var headerTextX = M
        loadLogo(ctx, co.logoUri, 80, 80)?.let {
            c.drawBitmap(it, M, 24f, smooth())
            headerTextX = M + 90f
        }

        // Company info
        c.drawText(co.name.ifEmpty { "Your Company" }, headerTextX, 48f, t(Color.WHITE, 18f, bold = true))
        c.drawText(co.address, headerTextX, 63f, t(0xFFB0BEC5, 8f))
        if (co.phone.isNotEmpty()) c.drawText("📞 ${co.phone}   ✉ ${co.email}", headerTextX, 75f, t(0xFFB0BEC5, 8f))
        if (co.gstin.isNotEmpty()) c.drawText("GSTIN: ${co.gstin}", headerTextX, 87f, t(0xFFFFB74D, 8f, bold = true))

        // Invoice badge (right)
        c.drawText("INVOICE", W - M, 52f, t(0xFFE94560, 28f, bold = true, align = Paint.Align.RIGHT))
        c.drawText("#${inv.invoiceNumber}", W - M, 70f, t(Color.WHITE, 11f, align = Paint.Align.RIGHT))
        c.drawText(inv.invoiceDate.toLong().toDisplayDateLong(), W - M, 83f, t(0xFF90A4AE, 8f, align = Paint.Align.RIGHT))
        inv.dueDate?.let { c.drawText("Due: ${it.toDisplayDateLong()}", W - M, 96f, t(0xFF90A4AE, 8f, align = Paint.Align.RIGHT)) }

        // Bill To block
        var y = 152f
        c.drawText("BILL TO", M, y, t(0xFFE94560, 8f, bold = true))
        y += 14f
        c.drawText(inv.customerName, M, y, t(0xFF1A1A2E, 14f, bold = true))
        y += 14f
        if (inv.customerAddress.isNotEmpty()) { c.drawText(inv.customerAddress, M, y, t(0xFF546E7A, 8f)); y += 12f }
        if (inv.customerPhone.isNotEmpty())   { c.drawText("Ph: ${inv.customerPhone}", M, y, t(0xFF546E7A, 8f)); y += 12f }
        if (inv.customerGstin.isNotEmpty())   { c.drawText("GSTIN: ${inv.customerGstin}", M, y, t(0xFF546E7A, 8f)); y += 12f }
        y += 6f
        c.drawLine(M, y, W - M, y, stroke(0xFFE0E0E0, 0.8f))
        y += 14f

        y = drawTable(c, items, y)
        drawTotals(c, inv, y, accentColor = 0xFFE94560)
        drawFooter(c, co.name, 0xFF16213E)
    }

    // ─────────────────────────────────────────────────────────────────────
    // TEMPLATE 1 — GST PROFESSIONAL (orange accents, formal layout)
    // ─────────────────────────────────────────────────────────────────────

    private fun renderGSTProfessional(
        c: Canvas, co: CompanyProfile, inv: Invoice, items: List<InvoiceItem>, ctx: Context
    ) {
        c.drawRect(0f, 0f, W, 6f, fill(0xFFE65100))
        c.drawRect(0f, 6f, W, H, fill(0xFFFAFAFA))

        var y = 18f
        c.drawText("TAX INVOICE", W / 2f, y + 16f, t(0xFFE65100, 20f, bold = true, align = Paint.Align.CENTER))
        y += 36f

        // Company left
        loadLogo(ctx, co.logoUri, 56, 56)?.let { c.drawBitmap(it, M, y, smooth()) }
        val lx = if (co.logoUri.isNotEmpty()) M + 64f else M
        c.drawText(co.name.ifEmpty { "Your Company" }, lx, y + 14f, t(0xFF212121, 14f, bold = true))
        var ly = y + 28f
        if (co.address.isNotEmpty()) { c.drawText(co.address, lx, ly, t(0xFF616161, 8f)); ly += 12f }
        if (co.phone.isNotEmpty())   { c.drawText("Ph: ${co.phone}", lx, ly, t(0xFF616161, 8f)); ly += 12f }
        if (co.email.isNotEmpty())   { c.drawText(co.email, lx, ly, t(0xFF616161, 8f)); ly += 12f }
        if (co.gstin.isNotEmpty())   { c.drawText("GSTIN: ${co.gstin}", lx, ly, t(0xFF212121, 9f, bold = true)) }

        // Invoice meta (right)
        fun metaRow(label: String, value: String, ry: Float) {
            c.drawText(label, W - M - 85f, ry, t(0xFF757575, 9f))
            c.drawText(value, W - M, ry, t(0xFF212121, 10f, bold = true, align = Paint.Align.RIGHT))
        }
        metaRow("Invoice No:", inv.invoiceNumber, y + 14f)
        metaRow("Date:", inv.invoiceDate.toLong().toDisplayDateLong(), y + 28f)
        inv.dueDate?.let { metaRow("Due Date:", it.toDisplayDateLong(), y + 42f) }

        y = 126f
        c.drawLine(M, y, W - M, y, stroke(0xFFE65100, 1.5f)); y += 12f

        // Customer box
        val bx = RectF(M, y, W / 2f - 8f, y + 66f)
        c.drawRoundRect(bx, 6f, 6f, fill(0xFFFFF3E0))
        c.drawRoundRect(bx, 6f, 6f, stroke(0xFFFFCC80, 1f))
        c.drawText("BILL TO", M + 10f, y + 14f, t(0xFFE65100, 8f, bold = true))
        c.drawText(inv.customerName, M + 10f, y + 28f, t(0xFF212121, 12f, bold = true))
        if (inv.customerAddress.isNotEmpty()) c.drawText(inv.customerAddress, M + 10f, y + 42f, t(0xFF616161, 8f))
        if (inv.customerPhone.isNotEmpty())   c.drawText("Ph: ${inv.customerPhone}", M + 10f, y + 54f, t(0xFF616161, 8f))
        if (inv.customerGstin.isNotEmpty())
            c.drawText("GSTIN: ${inv.customerGstin}", W / 2f + 10f, y + 28f, t(0xFF616161, 8f))

        y += 76f
        c.drawLine(M, y, W - M, y, stroke(0xFFE65100, 1.5f)); y += 14f
        y = drawTable(c, items, y, headerColor = 0xFFBF360C)
        drawTotals(c, inv, y, accentColor = 0xFFE65100)
        drawFooter(c, co.name, 0xFFE65100)
    }

    // ─────────────────────────────────────────────────────────────────────
    // TEMPLATE 2 — ELEGANT CORPORATE (teal gradient header)
    // ─────────────────────────────────────────────────────────────────────

    private fun renderElegantCorporate(
        c: Canvas, co: CompanyProfile, inv: Invoice, items: List<InvoiceItem>, ctx: Context
    ) {
        // Gradient-ish header using two rects
        c.drawRect(0f, 0f, W, 110f, fill(0xFF004D40))
        c.drawRect(0f, 110f, W, 116f, fill(0xFF00BFA5))

        loadLogo(ctx, co.logoUri, 72, 72)?.let { c.drawBitmap(it, M, 18f, smooth()) }
        val tx = if (co.logoUri.isNotEmpty()) M + 82f else M
        c.drawText(co.name.ifEmpty { "Your Company" }, tx, 42f, t(Color.WHITE, 17f, bold = true))
        c.drawText(co.address, tx, 56f, t(0xFF80CBC4, 8f))
        if (co.phone.isNotEmpty()) c.drawText("${co.phone}  ${co.email}", tx, 68f, t(0xFF80CBC4, 8f))
        if (co.gstin.isNotEmpty()) c.drawText("GSTIN: ${co.gstin}", tx, 80f, t(0xFF80CBC4, 8f))

        c.drawText("INVOICE", W - M, 46f, t(0xFF80CBC4, 10f, bold = true, align = Paint.Align.RIGHT))
        c.drawText(inv.invoiceNumber, W - M, 64f, t(Color.WHITE, 16f, bold = true, align = Paint.Align.RIGHT))
        c.drawText(inv.invoiceDate.toLong().toDisplayDateLong(), W - M, 78f, t(0xFF80CBC4, 8f, align = Paint.Align.RIGHT))

        var y = 134f
        c.drawText("BILLED TO", M, y, t(0xFF00695C, 8f, bold = true))
        y += 14f
        c.drawText(inv.customerName, M, y, t(0xFF1A1A2E, 14f, bold = true))
        y += 14f
        if (inv.customerAddress.isNotEmpty()) { c.drawText(inv.customerAddress, M, y, t(0xFF546E7A, 8f)); y += 12f }
        if (inv.customerPhone.isNotEmpty())   { c.drawText("Ph: ${inv.customerPhone}", M, y, t(0xFF546E7A, 8f)); y += 12f }
        y += 6f
        c.drawLine(M, y, W - M, y, stroke(0xFF80CBC4, 1f)); y += 14f

        y = drawTable(c, items, y, headerColor = 0xFF004D40)
        drawTotals(c, inv, y, accentColor = 0xFF00695C)
        drawFooter(c, co.name, 0xFF004D40)
    }

    // ─────────────────────────────────────────────────────────────────────
    // TEMPLATE 3 — COMPACT RETAIL (green, centred shop header)
    // ─────────────────────────────────────────────────────────────────────

    private fun renderCompactRetail(
        c: Canvas, co: CompanyProfile, inv: Invoice, items: List<InvoiceItem>, ctx: Context
    ) {
        var y = M
        loadLogo(ctx, co.logoUri, 56, 56)?.let {
            c.drawBitmap(it, (W - 56f) / 2f, y, smooth()); y += 62f
        }

        c.drawText(co.name.ifEmpty { "Your Shop" }, W / 2f, y + 18f, t(0xFF2E7D32, 22f, bold = true, align = Paint.Align.CENTER))
        y += 30f
        c.drawText("${co.address}  |  ${co.phone}", W / 2f, y, t(0xFF555555, 8f, align = Paint.Align.CENTER))
        if (co.gstin.isNotEmpty()) { y += 12f; c.drawText("GSTIN: ${co.gstin}", W / 2f, y, t(0xFF555555, 8f, align = Paint.Align.CENTER)) }
        y += 8f
        c.drawLine(M, y, W - M, y, stroke(0xFF2E7D32, 2f))
        y += 4f
        c.drawLine(M, y, W - M, y, stroke(0xFFA5D6A7, 0.5f))
        y += 12f

        c.drawText("Invoice: ${inv.invoiceNumber}", M, y, t(0xFF333333, 9f, bold = true))
        c.drawText(inv.invoiceDate.toLong().toDisplayDateLong(), W - M, y, t(0xFF333333, 9f, align = Paint.Align.RIGHT))
        y += 13f
        c.drawText("Customer: ${inv.customerName}  ${inv.customerPhone}", M, y, t(0xFF111111, 9f))
        y += 16f
        c.drawLine(M, y, W - M, y, stroke(0xFFA5D6A7, 0.5f)); y += 12f

        y = drawTable(c, items, y, headerColor = 0xFF1B5E20, rowHeight = 18f)
        drawTotals(c, inv, y, accentColor = 0xFF2E7D32)
        drawFooter(c, co.name, 0xFF2E7D32)
    }

    // ─────────────────────────────────────────────────────────────────────
    // TEMPLATE 4 — CREATIVE BOLD (gradient purple/blue hero)
    // ─────────────────────────────────────────────────────────────────────

    private fun renderCreativeBold(
        c: Canvas, co: CompanyProfile, inv: Invoice, items: List<InvoiceItem>, ctx: Context
    ) {
        // Bold gradient header
        val paint = Paint().apply {
            shader = LinearGradient(0f, 0f, W, 140f,
                intArrayOf(0xFF4A148C.toInt(), 0xFF311B92.toInt(), 0xFF1A237E.toInt()),
                null, Shader.TileMode.CLAMP)
            style = Paint.Style.FILL
        }
        c.drawRect(0f, 0f, W, 140f, paint)
        c.drawRect(0f, 140f, W, 146f, fill(0xFFAA00FF))

        loadLogo(ctx, co.logoUri, 72, 72)?.let { c.drawBitmap(it, M, 20f, smooth()) }
        val tx = if (co.logoUri.isNotEmpty()) M + 82f else M
        c.drawText(co.name.ifEmpty { "Your Business" }, tx, 44f, t(Color.WHITE, 18f, bold = true))
        c.drawText(co.address, tx, 58f, t(0xFFCE93D8, 8f))
        if (co.phone.isNotEmpty()) c.drawText("${co.phone}  |  ${co.email}", tx, 70f, t(0xFFCE93D8, 8f))
        if (co.gstin.isNotEmpty()) c.drawText("GSTIN: ${co.gstin}", tx, 82f, t(0xFFE1BEE7, 8f, bold = true))

        c.drawText("INVOICE", W - M, 48f, t(0xFFCE93D8, 10f, bold = true, align = Paint.Align.RIGHT))
        c.drawText(inv.invoiceNumber, W - M, 68f, t(Color.WHITE, 16f, bold = true, align = Paint.Align.RIGHT))
        c.drawText(inv.invoiceDate.toLong().toDisplayDateLong(), W - M, 82f, t(0xFFCE93D8, 8f, align = Paint.Align.RIGHT))
        inv.dueDate?.let { c.drawText("Due: ${it.toDisplayDateLong()}", W - M, 94f, t(0xFFCE93D8, 8f, align = Paint.Align.RIGHT)) }

        var y = 164f
        c.drawText("BILL TO", M, y, t(0xFF7B1FA2, 8f, bold = true))
        y += 14f
        c.drawText(inv.customerName, M, y, t(0xFF1A1A2E, 14f, bold = true))
        y += 14f
        if (inv.customerAddress.isNotEmpty()) { c.drawText(inv.customerAddress, M, y, t(0xFF546E7A, 8f)); y += 12f }
        if (inv.customerPhone.isNotEmpty())   { c.drawText("Ph: ${inv.customerPhone}", M, y, t(0xFF546E7A, 8f)); y += 12f }
        y += 6f
        c.drawLine(M, y, W - M, y, stroke(0xFFE1BEE7, 1f)); y += 14f

        y = drawTable(c, items, y, headerColor = 0xFF4A148C)
        drawTotals(c, inv, y, accentColor = 0xFF7B1FA2)
        drawFooter(c, co.name, 0xFF4A148C)
    }

    // ─────────────────────────────────────────────────────────────────────
    // SHARED: ITEMS TABLE
    // ─────────────────────────────────────────────────────────────────────

    private fun drawTable(
        c: Canvas,
        items: List<InvoiceItem>,
        startY: Float,
        headerColor: Long = 0xFF263238,
        rowHeight: Float  = 20f
    ): Float {
        var y = startY
        // Header
        c.drawRect(M, y, W - M, y + 24f, fill(headerColor))
        val hT  = t(Color.WHITE, 8f, bold = true)
        val hTR = t(Color.WHITE, 8f, bold = true, align = Paint.Align.RIGHT)
        val cols = cols()
        c.drawText("#",     cols[0], y + 16f, hT)
        c.drawText("ITEM",  cols[1], y + 16f, hT)
        c.drawText("QTY",   cols[2], y + 16f, hTR)
        c.drawText("RATE",  cols[3], y + 16f, hTR)
        c.drawText("TAX%",  cols[4], y + 16f, hTR)
        c.drawText("AMOUNT",W - M,   y + 16f, hTR)
        y += 24f

        items.filter { it.isValid }.forEachIndexed { i, item ->
            val bg = if (i % 2 == 0) Color.WHITE else 0xFFF8F9FA.toInt()
            c.drawRect(M, y, W - M, y + rowHeight, fill(bg.toLong()))
            c.drawLine(M, y + rowHeight, W - M, y + rowHeight, stroke(0xFFEEEEEE, 0.5f))
            val rT  = t(0xFF212121, 9f)
            val rTR = t(0xFF212121, 9f, align = Paint.Align.RIGHT)
            val name = if (item.name.length > 30) item.name.take(27) + "…" else item.name
            c.drawText("${i + 1}",                         cols[0], y + rowHeight - 6f, rT)
            c.drawText(name,                               cols[1], y + rowHeight - 6f, rT)
            c.drawText(fmtN(item.quantity),                cols[2], y + rowHeight - 6f, rTR)
            c.drawText(item.unitPrice.toRupee(),           cols[3], y + rowHeight - 6f, rTR)
            c.drawText("${fmtN(item.taxPct)}%",            cols[4], y + rowHeight - 6f, rTR)
            c.drawText(item.lineTotal.toRupee(),           W - M,   y + rowHeight - 6f, rTR)
            y += rowHeight
        }
        c.drawLine(M, y, W - M, y, stroke(0xFF263238, 1f))
        return y + 12f
    }

    // ─────────────────────────────────────────────────────────────────────
    // SHARED: TOTALS BLOCK
    // ─────────────────────────────────────────────────────────────────────

    private fun drawTotals(c: Canvas, inv: Invoice, startY: Float, accentColor: Long) {
        var y     = startY
        val lx    = W - M - 175f
        val vx    = W - M

        fun row(label: String, value: String, col: Long = 0xFF546E7A, sz: Float = 9f, bold: Boolean = false) {
            c.drawText(label, lx, y, t(col, sz, bold))
            c.drawText(value, vx, y, t(col, sz, bold, align = Paint.Align.RIGHT))
            y += sz + 7f
        }

        row("Subtotal:", inv.subtotal.toRupee())
        if (inv.totalDiscount > 0) row("Discount:", "− ${inv.totalDiscount.toRupee()}", 0xFF2E7D32)
        if (inv.totalTax > 0)      row("GST / Tax:", inv.totalTax.toRupee())
        y += 2f
        c.drawLine(lx - 4f, y, vx + 4f, y, stroke(0xFFE0E0E0, 0.5f)); y += 6f

        // Grand Total box
        c.drawRect(lx - 8f, y - 4f, vx + 4f, y + 20f, fill(accentColor))
        c.drawText("GRAND TOTAL:", lx, y + 13f, t(Color.WHITE, 11f, bold = true))
        c.drawText(inv.grandTotal.toRupee(), vx, y + 13f, t(0xFFFFFFFF, 13f, bold = true, align = Paint.Align.RIGHT))
        y += 28f

        if (inv.amountPaid > 0) {
            row("Amount Paid:", inv.amountPaid.toRupee())
            val balCol = if (inv.balanceDue > 0) 0xFFC62828L else 0xFF2E7D32L
            val balLbl = if (inv.balanceDue > 0) "Balance Due:" else "✓ Paid in Full"
            row(balLbl, inv.balanceDue.toRupee(), balCol, sz = 11f, bold = true)
        }

        if (inv.notes.isNotBlank()) {
            y += 12f
            c.drawLine(M, y, W - M, y, stroke(0xFFE0E0E0, 0.5f)); y += 12f
            c.drawText("NOTES:", M, y, t(0xFF546E7A, 8f, bold = true)); y += 12f
            val notes = if (inv.notes.length > 130) inv.notes.take(127) + "…" else inv.notes
            c.drawText(notes, M, y, t(0xFF757575, 8f))
        }
    }

    private fun drawFooter(c: Canvas, companyName: String, color: Long) {
        val y = H - 30f
        c.drawLine(M, y - 10f, W - M, y - 10f, stroke(0xFFE0E0E0, 0.5f))
        c.drawText(
            "Thank you for your business! — $companyName  |  Generated by Phoenix Invoice",
            W / 2f, y,
            t(0xFF9E9E9E, 7f, align = Paint.Align.CENTER)
        )
    }

    // ─────────────────────────────────────────────────────────────────────
    // PAINT HELPERS
    // ─────────────────────────────────────────────────────────────────────

    private fun t(
        color: Long, size: Float, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT
    ) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color  = color.toInt()
        textSize    = size
        typeface    = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        textAlign   = align
    }

    private fun t(
        color: Int, size: Float, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT
    ) = t(color.toLong(), size, bold, align)

    private fun fill(color: Long) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toInt(); style = Paint.Style.FILL
    }

    private fun stroke(color: Long, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toInt(); strokeWidth = width; style = Paint.Style.STROKE
    }

    private fun smooth() = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private fun cols() = arrayOf(M, M + 20f, M + 240f, M + 294f, M + 352f)

    private fun fmtN(d: Double): String =
        if (d == d.toLong().toDouble()) d.toLong().toString() else "%.2f".format(d)

    private fun loadLogo(ctx: Context, uri: String, maxW: Int, maxH: Int): Bitmap? {
        if (uri.isEmpty()) return null
        return try {
            ctx.contentResolver.openInputStream(Uri.parse(uri))?.use { stream ->
                val raw   = BitmapFactory.decodeStream(stream) ?: return null
                val scale = minOf(maxW.toFloat() / raw.width, maxH.toFloat() / raw.height, 1f)
                if (scale < 1f) Bitmap.createScaledBitmap(raw, (raw.width*scale).toInt(), (raw.height*scale).toInt(), true)
                else raw
            }
        } catch (_: Exception) { null }
    }
}
