package app.repairbench.android.service

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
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
import app.repairbench.android.data.local.ShopProfileEntity
import app.repairbench.android.domain.model.ConditionState
import app.repairbench.android.domain.model.FinancialCalculator
import app.repairbench.android.domain.model.PaymentMethod
import app.repairbench.android.domain.model.PaymentStatus
import app.repairbench.android.domain.model.PaymentType
import app.repairbench.android.domain.model.PdfDocumentType
import app.repairbench.android.domain.model.PdfPageFormat
import app.repairbench.android.domain.model.PhotoStage
import app.repairbench.android.domain.model.TicketDetailBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PdfDocumentService(
    private val context: Context,
    private val mediaStorage: MediaStorageService
) {

    private val pdfCacheDir: File
        get() = File(context.cacheDir, "pdfs").apply { mkdirs() }

    suspend fun generatePdf(
        bundle: TicketDetailBundle,
        profile: ShopProfileEntity,
        documentType: PdfDocumentType,
        pageFormat: PdfPageFormat,
        includePhotoAppendix: Boolean = false
    ): File = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        try {
            when (documentType) {
                PdfDocumentType.BAG_LABEL -> renderBagLabel(doc, bundle, profile, pageFormat)
                PdfDocumentType.INTAKE_RECEIPT -> renderIntakeOrInvoice(
                    doc = doc,
                    bundle = bundle,
                    profile = profile,
                    isFinalInvoice = false,
                    pageFormat = pageFormat,
                    includePhotos = false
                )
                PdfDocumentType.FINAL_INVOICE -> renderIntakeOrInvoice(
                    doc = doc,
                    bundle = bundle,
                    profile = profile,
                    isFinalInvoice = true,
                    pageFormat = pageFormat,
                    includePhotos = includePhotoAppendix
                )
            }

            val safeTicket = bundle.ticket.ticketNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val suffix = when (documentType) {
                PdfDocumentType.INTAKE_RECEIPT -> "Intake"
                PdfDocumentType.FINAL_INVOICE -> "Invoice"
                PdfDocumentType.BAG_LABEL -> "Label"
            }
            val outFile = File(pdfCacheDir, "${safeTicket}_${suffix}_${pageFormat.name}.pdf")
            FileOutputStream(outFile).use { fos ->
                doc.writeTo(fos)
                fos.flush()
            }
            outFile
        } finally {
            doc.close()
        }
    }

    suspend fun renderPreviewBitmaps(pdfFile: File, maxWidthPx: Int = 900): List<Bitmap> = withContext(Dispatchers.IO) {
        val bitmaps = mutableListOf<Bitmap>()
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        try {
            pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            for (i in 0 until renderer.pageCount) {
                val page = renderer.openPage(i)
                try {
                    val scale = (maxWidthPx.toFloat() / page.width.toFloat()).coerceAtMost(2.5f)
                    val w = (page.width * scale).toInt().coerceAtLeast(100)
                    val h = (page.height * scale).toInt().coerceAtLeast(100)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmaps.add(bmp)
                } finally {
                    page.close()
                }
            }
        } catch (_: Exception) {
            // Return whatever rendered cleanly
        } finally {
            try { renderer?.close() } catch (_: Exception) {}
            try { pfd?.close() } catch (_: Exception) {}
        }
        bitmaps
    }

    fun printPdf(activityContext: Context, pdfFile: File, jobName: String) {
        val printManager = activityContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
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
        runCatching { printManager.print(jobName, adapter, null) }
    }

    fun sharePdf(pdfFile: File, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Share PDF").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    suspend fun copyPdfToUri(pdfFile: File, destUri: Uri): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            val outStream = context.contentResolver.openOutputStream(destUri) ?: return@withContext false
            outStream.use { out ->
                FileInputStream(pdfFile).use { it.copyTo(out) }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun renderBagLabel(
        doc: PdfDocument,
        bundle: TicketDetailBundle,
        profile: ShopProfileEntity,
        pageFormat: PdfPageFormat
    ) {
        val isThermal = pageFormat == PdfPageFormat.THERMAL_80MM || pageFormat == PdfPageFormat.THERMAL_58MM
        val pageW = if (isThermal) pageFormat.widthPts else 280
        val pageH = if (isThermal) 240 else 210
        val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = if (pageFormat == PdfPageFormat.THERMAL_58MM) 14f else 18f
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = if (pageFormat == PdfPageFormat.THERMAL_58MM) 8.5f else 10f
        }
        val devicePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = if (pageFormat == PdfPageFormat.THERMAL_58MM) 10f else 11.5f
        }

        val m = 10f
        canvas.drawRect(m, m, pageW - m, pageH - m, borderPaint)

        val qrPayload = QrCodeService.buildTicketPayload(bundle.ticket.ticketNumber, bundle.ticket.id)
        val qrSize = if (pageFormat == PdfPageFormat.THERMAL_58MM) 74 else 96
        val qrBmp = QrCodeService.generateQrBitmap(qrPayload, 256)

        var y = m + 20f
        canvas.drawText(bundle.ticket.ticketNumber, m + 8f, y, boldPaint)
        y += 14f
        canvas.drawText(profile.shopName.take(26), m + 8f, y, subPaint)

        if (qrBmp != null) {
            val qrLeft = pageW - m - qrSize - 8f
            val qrTop = m + 8f
            canvas.drawBitmap(qrBmp, null, RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize), null)
            qrBmp.recycle()
        }

        y = m + 56f
        val maxTextW = pageW - qrSize - 32f
        y = drawWrappedText(canvas, bundle.deviceDisplayName, m + 8f, y, maxTextW, devicePaint, 13f)
        y += 4f
        y = drawWrappedText(canvas, bundle.customer.fullName, m + 8f, y, maxTextW, subPaint, 12f)
        if (bundle.customer.phonePrimary.isNotBlank()) {
            y = drawWrappedText(canvas, bundle.customer.phonePrimary, m + 8f, y, maxTextW, subPaint, 12f)
        }
        bundle.ticket.promisedAt?.let { promised ->
            val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
            y = drawWrappedText(canvas, "Due: ${fmt.format(Date(promised))}", m + 8f, y + 6f, pageW - 28f, devicePaint, 12f)
        }
        val statusLabel = "STATUS: ${bundle.status.shortLabel.uppercase(Locale.US)}"
        canvas.drawText(statusLabel, m + 8f, pageH - m - 10f, subPaint)

        doc.finishPage(page)
    }

    private fun renderIntakeOrInvoice(
        doc: PdfDocument,
        bundle: TicketDetailBundle,
        profile: ShopProfileEntity,
        isFinalInvoice: Boolean,
        pageFormat: PdfPageFormat,
        includePhotos: Boolean
    ) {
        val isThermal = pageFormat == PdfPageFormat.THERMAL_80MM || pageFormat == PdfPageFormat.THERMAL_58MM
        val pageW = pageFormat.widthPts
        val pageH = pageFormat.heightPts
        val margin = if (isThermal) 10f else 34f
        val contentW = pageW - margin * 2

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = if (isThermal) 11f else 17f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F4C81")
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = if (isThermal) 8.5f else 10.5f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = if (isThermal) 7.5f else 9.5f
        }
        val boldBodyPaint = Paint(bodyPaint).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = if (isThermal) 8.5f else 11f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = if (isThermal) 6.5f else 8f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
        }
        val boxFillPaint = Paint().apply {
            color = Color.parseColor("#F1F5F9")
            style = Paint.Style.FILL
        }

        val lineH = if (isThermal) 10f else 13.5f
        val dateFmt = try {
            SimpleDateFormat(profile.dateFormatPattern.ifBlank { "MMM d, yyyy" }, Locale.getDefault())
        } catch (_: Exception) {
            SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        }
        val dateTimeFmt = SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault())
        val currency = profile.currencyCode

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
        var canvas = page.canvas
        var y = margin + 12f

        fun ensureSpace(needed: Float) {
            if (y + needed > pageH - margin) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                canvas = page.canvas
                y = margin + 14f
            }
        }

        // Header with optional shop logo + QR code
        val qrSize = if (isThermal) 48f else 68f
        val qrPayload = QrCodeService.buildTicketPayload(bundle.ticket.ticketNumber, bundle.ticket.id)
        val qrBmp = QrCodeService.generateQrBitmap(qrPayload, 256)
        if (qrBmp != null) {
            canvas.drawBitmap(
                qrBmp,
                null,
                RectF(pageW - margin - qrSize, margin, pageW - margin, margin + qrSize),
                null
            )
            qrBmp.recycle()
        }

        var headerTextX = margin
        val logoPath = profile.logoPath
        if (!isThermal && !logoPath.isNullOrBlank()) {
            val logoFile = mediaStorage.resolveRelativePath(logoPath)
            if (logoFile.exists()) {
                BitmapFactory.decodeFile(logoFile.absolutePath)?.let { logo ->
                    val logoBox = 42f
                    canvas.drawBitmap(logo, null, RectF(margin, margin, margin + logoBox, margin + logoBox), null)
                    logo.recycle()
                    headerTextX = margin + logoBox + 10f
                }
            }
        }

        val headerMaxW = pageW - margin - qrSize - headerTextX - 8f
        y = drawWrappedText(canvas, profile.shopName.ifBlank { "RepairBench" }, headerTextX, y + 4f, headerMaxW, titlePaint, lineH + 3f)
        if (profile.phone.isNotBlank()) {
            y = drawWrappedText(canvas, profile.phone, headerTextX, y, headerMaxW, mutedPaint, lineH - 1f)
        }
        if (profile.emailOrWebsite.isNotBlank()) {
            y = drawWrappedText(canvas, profile.emailOrWebsite, headerTextX, y, headerMaxW, mutedPaint, lineH - 1f)
        }
        if (profile.address.isNotBlank()) {
            y = drawWrappedText(canvas, profile.address, headerTextX, y, headerMaxW, mutedPaint, lineH - 1f)
        }

        y = maxOf(y, margin + qrSize + 8f)
        canvas.drawLine(margin, y, pageW - margin, y, linePaint)
        y += 14f

        // Document title & ticket metadata strip
        val docHeading = if (isFinalInvoice) "FINAL INVOICE & REPAIR REPORT" else "DEVICE INTAKE RECEIPT"
        canvas.drawText(docHeading, margin, y, sectionPaint)
        val ticketNoText = bundle.ticket.ticketNumber
        val tnWidth = monoPaint.measureText(ticketNoText)
        canvas.drawText(ticketNoText, pageW - margin - tnWidth, y, monoPaint)
        y += lineH + 2f

        val metaLine = buildString {
            append("Checked In: ${dateTimeFmt.format(Date(bundle.ticket.createdAt))}")
            if (isFinalInvoice && bundle.ticket.deliveredAt != null) {
                append("  •  Delivered: ${dateFmt.format(Date(bundle.ticket.deliveredAt))}")
            } else if (bundle.ticket.promisedAt != null) {
                append("  •  Promised: ${dateTimeFmt.format(Date(bundle.ticket.promisedAt))}")
            }
        }
        y = drawWrappedText(canvas, metaLine, margin, y, contentW, mutedPaint, lineH)
        y += 6f

        // Customer & Device summary card
        val cardStart = y
        val cardLines = buildList {
            add("Customer: ${bundle.customer.fullName}" +
                if (bundle.customer.phonePrimary.isNotBlank()) " (${bundle.customer.phonePrimary})" else "")
            add("Device: ${bundle.deviceDisplayName} [${bundle.category.label}]" +
                (bundle.ticket.deviceColor?.let { " • $it" } ?: ""))
            bundle.ticket.imeiOrSerial?.takeIf { it.isNotBlank() }?.let {
                add("IMEI / Serial: $it")
            }
            if (bundle.accessories.isNotEmpty()) {
                add("Accessories Left: ${bundle.accessories.joinToString(", ")}")
            }
        }
        val estCardHeight = cardLines.size * lineH + 14f
        ensureSpace(estCardHeight)
        canvas.drawRoundRect(RectF(margin, cardStart, pageW - margin, cardStart + estCardHeight), 6f, 6f, boxFillPaint)
        y = cardStart + 13f
        for (line in cardLines) {
            y = drawWrappedText(canvas, line, margin + 8f, y, contentW - 16f, bodyPaint, lineH)
        }
        y = maxOf(y + 6f, cardStart + estCardHeight + 10f)

        // Reported Problem
        ensureSpace(lineH * 3)
        canvas.drawText("REPORTED PROBLEM", margin, y, sectionPaint)
        y += lineH
        y = drawWrappedText(canvas, bundle.ticket.reportedProblem, margin, y, contentW, bodyPaint, lineH)
        y += 8f

        // Intake Condition Checklist (especially on Intake Receipt)
        if (!isFinalInvoice) {
            ensureSpace(lineH * 5)
            canvas.drawText("INTAKE CONDITION CHECKLIST", margin, y, sectionPaint)
            y += lineH
            val checklistSummary = bundle.conditionChecklist.entries.joinToString("  |  ") { (k, v) ->
                val mark = when (v) {
                    ConditionState.OK -> "OK"
                    ConditionState.ISSUE -> "ISSUE"
                    ConditionState.UNTESTED -> "N/T"
                }
                "$k: $mark"
            }
            y = drawWrappedText(canvas, checklistSummary, margin, y, contentW, bodyPaint, lineH)
            bundle.ticket.conditionNotes?.takeIf { it.isNotBlank() }?.let {
                y = drawWrappedText(canvas, "Condition Notes: $it", margin, y + 2f, contentW, mutedPaint, lineH)
            }
            y += 8f
        } else {
            // Customer-facing Repair Summary on Final Invoice
            bundle.ticket.repairSummary?.takeIf { it.isNotBlank() }?.let { summary ->
                ensureSpace(lineH * 3)
                canvas.drawText("WORK PERFORMED / REPAIR SUMMARY", margin, y, sectionPaint)
                y += lineH
                y = drawWrappedText(canvas, summary, margin, y, contentW, bodyPaint, lineH)
                y += 8f
            }
        }

        // Financials Table
        ensureSpace(lineH * 5)
        canvas.drawText(if (isFinalInvoice) "PARTS & LABOR BREAKDOWN" else "ESTIMATE & DEPOSIT", margin, y, sectionPaint)
        y += lineH

        if (bundle.lineItems.isNotEmpty()) {
            // Header
            canvas.drawLine(margin, y - 8f, pageW - margin, y - 8f, linePaint)
            canvas.drawText("Item", margin, y, boldBodyPaint)
            val qtyX = pageW - margin - (if (isThermal) 58f else 135f)
            val totalHeader = "Amount"
            canvas.drawText("Qty", qtyX, y, boldBodyPaint)
            canvas.drawText(totalHeader, pageW - margin - boldBodyPaint.measureText(totalHeader), y, boldBodyPaint)
            y += 4f
            canvas.drawLine(margin, y, pageW - margin, y, linePaint)
            y += lineH

            for (item in bundle.lineItems) {
                ensureSpace(lineH * 2)
                val lineTotal = FinancialCalculator.lineTotalMinor(item.quantityHundredths, item.unitPriceMinor)
                val amtStr = FinancialCalculator.formatMoney(lineTotal, currency)
                val qtyStr = FinancialCalculator.formatQuantity(item.quantityHundredths)
                val nameMaxW = qtyX - margin - 6f
                val nextY = drawWrappedText(canvas, item.name, margin, y, nameMaxW, bodyPaint, lineH)
                canvas.drawText(qtyStr, qtyX, y, bodyPaint)
                canvas.drawText(amtStr, pageW - margin - bodyPaint.measureText(amtStr), y, bodyPaint)
                y = nextY + 2f
            }
            canvas.drawLine(margin, y - 4f, pageW - margin, y - 4f, linePaint)
            y += 8f
        } else if (bundle.ticket.estimateMinor != null) {
            val estStr = FinancialCalculator.formatMoney(bundle.ticket.estimateMinor, currency)
            canvas.drawText("Initial Estimate", margin, y, bodyPaint)
            canvas.drawText(estStr, pageW - margin - bodyPaint.measureText(estStr), y, boldBodyPaint)
            y += lineH + 4f
        }

        // Totals Summary
        val fin = bundle.financials
        fun drawTotalRow(label: String, valueMinor: Long, bold: Boolean = false) {
            ensureSpace(lineH + 4f)
            val p = if (bold) boldBodyPaint else bodyPaint
            val valStr = FinancialCalculator.formatMoney(valueMinor, currency)
            canvas.drawText(label, margin, y, p)
            canvas.drawText(valStr, pageW - margin - p.measureText(valStr), y, p)
            y += lineH
        }

        if (bundle.lineItems.isNotEmpty()) {
            drawTotalRow("Subtotal", fin.subtotalMinor)
        }
        if (fin.discountMinor > 0L) {
            drawTotalRow("Discount", -fin.discountMinor)
        }
        if (bundle.ticket.taxEnabled && fin.taxMinor > 0L) {
            drawTotalRow("${profile.taxLabel} (${FinancialCalculator.formatTaxBps(bundle.ticket.taxRateBps)})", fin.taxMinor)
        }
        drawTotalRow("Grand Total", fin.grandTotalMinor, bold = true)
        drawTotalRow("Amount Paid / Deposits", fin.netPaidMinor)
        drawTotalRow("Balance Due", fin.balanceDueMinor, bold = true)

        // PAID stamp when paid on invoice
        if (isFinalInvoice && fin.paymentStatus == PaymentStatus.PAID) {
            val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#059669")
                style = Paint.Style.STROKE
                strokeWidth = 2f
                textSize = if (isThermal) 12f else 18f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val stampFill = Paint(stampPaint).apply { style = Paint.Style.FILL }
            val stampText = "PAID IN FULL"
            val tw = stampFill.measureText(stampText)
            val sx = margin
            val sy = y + 14f
            canvas.drawRect(sx - 4f, sy - (if (isThermal) 11f else 16f), sx + tw + 8f, sy + 5f, stampPaint)
            canvas.drawText(stampText, sx + 2f, sy, stampFill)
            y += 24f
        }

        // Payment history on Final Invoice
        if (isFinalInvoice && bundle.payments.isNotEmpty()) {
            y += 6f
            ensureSpace(lineH * (bundle.payments.size + 2))
            canvas.drawText("PAYMENT HISTORY", margin, y, sectionPaint)
            y += lineH
            for (pay in bundle.payments) {
                val pType = PaymentType.fromString(pay.paymentType)
                val pMethod = PaymentMethod.fromString(pay.method)
                val sign = if (pType == PaymentType.REFUND) "-" else ""
                val line = "${dateFmt.format(Date(pay.paidAt))} • ${pType.label} (${pMethod.label})" +
                    (pay.referenceNote?.let { " - $it" } ?: "")
                val amt = "$sign${FinancialCalculator.formatMoney(pay.amountMinor, currency)}"
                canvas.drawText(line.take(if (isThermal) 28 else 62), margin, y, mutedPaint)
                canvas.drawText(amt, pageW - margin - mutedPaint.measureText(amt), y, mutedPaint)
                y += lineH - 1f
            }
        }

        // Terms & Warranty
        val termsText = if (isFinalInvoice) profile.warrantyTerms else profile.intakeDisclaimer
        if (termsText.isNotBlank()) {
            y += 8f
            ensureSpace(lineH * 4)
            canvas.drawText(if (isFinalInvoice) "WARRANTY TERMS" else "INTAKE TERMS & DISCLAIMER", margin, y, sectionPaint)
            y += lineH
            y = drawWrappedText(canvas, termsText, margin, y, contentW, mutedPaint, lineH - 1f)
        }

        // Signature block
        val sigPath = if (isFinalInvoice) bundle.ticket.pickupSignaturePath ?: bundle.ticket.intakeSignaturePath else bundle.ticket.intakeSignaturePath
        if (!sigPath.isNullOrBlank()) {
            val sigFile = mediaStorage.resolveRelativePath(sigPath)
            if (sigFile.exists()) {
                ensureSpace(72f)
                y += 8f
                canvas.drawText(
                    if (isFinalInvoice) "CUSTOMER SIGNATURE" else "CUSTOMER INTAKE ACCEPTANCE",
                    margin,
                    y,
                    sectionPaint
                )
                y += 6f
                BitmapFactory.decodeFile(sigFile.absolutePath)?.let { sigBmp ->
                    val sigW = minOf(contentW, 180f)
                    val sigH = 54f
                    canvas.drawBitmap(sigBmp, null, RectF(margin, y, margin + sigW, y + sigH), null)
                    sigBmp.recycle()
                    y += sigH + 4f
                    canvas.drawLine(margin, y, margin + sigW, y, linePaint)
                }
            }
        }

        doc.finishPage(page)

        // Optional 2x2 Photo Evidence Appendix on Standard pages
        if (includePhotos && !isThermal && bundle.photos.isNotEmpty()) {
            val chunks = bundle.photos.chunked(4)
            for (chunk in chunks) {
                pageNum++
                val photoPage = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                val pCanvas = photoPage.canvas
                var py = margin + 14f
                pCanvas.drawText("PHOTO EVIDENCE APPENDIX — ${bundle.ticket.ticketNumber}", margin, py, sectionPaint)
                py += 16f

                val gap = 14f
                val cellW = (contentW - gap) / 2f
                val cellH = (pageH - py - margin - gap) / 2f

                chunk.forEachIndexed { idx, photo ->
                    val col = idx % 2
                    val row = idx / 2
                    val left = margin + col * (cellW + gap)
                    val top = py + row * (cellH + gap)
                    val imgH = cellH - 36f

                    val file = mediaStorage.resolveRelativePath(photo.filePath)
                    if (file.exists()) {
                        val bmp = decodeForPdf(file, 640)
                        if (bmp != null) {
                            val dst = fitCenterRect(bmp.width, bmp.height, RectF(left, top, left + cellW, top + imgH))
                            pCanvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), dst, null)
                            bmp.recycle()
                        }
                    }
                    val stage = PhotoStage.fromString(photo.stage).label
                    val capY = top + imgH + 12f
                    pCanvas.drawText("$stage • ${dateTimeFmt.format(Date(photo.takenAt))}", left, capY, boldBodyPaint)
                    photo.caption?.takeIf { it.isNotBlank() }?.let {
                        drawWrappedText(pCanvas, it, left, capY + 12f, cellW, mutedPaint, 10f)
                    }
                }
                doc.finishPage(photoPage)
            }
        }
    }

    private fun decodeForPdf(file: File, maxDim: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (_: Exception) {
            null
        }
    }

    private fun fitCenterRect(srcW: Int, srcH: Int, bounds: RectF): RectF {
        if (srcW <= 0 || srcH <= 0) return bounds
        val ratio = minOf(bounds.width() / srcW, bounds.height() / srcH)
        val w = srcW * ratio
        val h = srcH * ratio
        val left = bounds.left + (bounds.width() - w) / 2f
        val top = bounds.top + (bounds.height() - h) / 2f
        return RectF(left, top, left + w, top + h)
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        paint: Paint,
        lineHeight: Float
    ): Float {
        if (text.isBlank()) return startY
        var y = startY
        for (paragraph in text.split("\n")) {
            val words = paragraph.split(" ")
            var line = ""
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    line = candidate
                } else {
                    if (line.isNotEmpty()) {
                        canvas.drawText(line, x, y, paint)
                        y += lineHeight
                    }
                    line = word
                }
            }
            if (line.isNotEmpty()) {
                canvas.drawText(line, x, y, paint)
                y += lineHeight
            }
        }
        return y
    }
}
