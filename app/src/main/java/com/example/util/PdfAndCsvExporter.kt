package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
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
import com.example.data.AdminConfig
import com.example.data.PaymentRecord
import com.example.data.RentObligation
import com.example.data.Tenant
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfAndCsvExporter {

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun generatePaymentReceiptPdf(
        context: Context,
        payment: PaymentRecord,
        propertyAddress: String,
        ownerName: String,
        ownerPhone: String,
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas

        val navy = Color.rgb(13, 34, 64)
        val gold = Color.rgb(201, 142, 0)
        val green = Color.rgb(21, 128, 61)
        val slate = Color.rgb(71, 85, 105)
        val dark = Color.rgb(15, 23, 42)
        val softBg = Color.rgb(244, 246, 250)
        val border = Color.rgb(213, 220, 232)

        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val text = Paint(Paint.ANTI_ALIAS_FLAG)

        // Header banner
        fill.color = navy
        c.drawRect(0f, 0f, 595f, 125f, fill)
        fill.color = gold
        c.drawRect(0f, 120f, 595f, 125f, fill)

        text.color = Color.WHITE
        text.textSize = 26f
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        c.drawText(AdminConfig.PROPERTY_NAME, 40f, 54f, text)

        text.textSize = 18f
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        c.drawText(AdminConfig.PROPERTY_BENGALI_NAME, 40f, 80f, text)

        text.textSize = 11f
        text.color = Color.rgb(220, 230, 245)
        c.drawText(if (propertyAddress.isNotBlank()) propertyAddress else "Rental Property Management", 40f, 102f, text)

        text.textAlign = Paint.Align.RIGHT
        text.color = Color.WHITE
        text.textSize = 16f
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        c.drawText("RENT RECEIPT", 555f, 54f, text)
        text.textSize = 11f
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        c.drawText("Receipt No: ${payment.receiptNumber}", 555f, 76f, text)
        c.drawText("Date: ${Formatters.displayDate(payment.paymentDate)}", 555f, 94f, text)
        text.textAlign = Paint.Align.LEFT

        // Amount Highlight Card
        fill.color = softBg
        c.drawRoundRect(RectF(40f, 160f, 555f, 250f), 12f, 12f, fill)
        fill.style = Paint.Style.STROKE
        fill.color = border
        fill.strokeWidth = 1.5f
        c.drawRoundRect(RectF(40f, 160f, 555f, 250f), 12f, 12f, fill)
        fill.style = Paint.Style.FILL

        text.color = slate
        text.textSize = 12f
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        c.drawText("AMOUNT RECEIVED", 64f, 190f, text)

        text.color = green
        text.textSize = 32f
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        c.drawText(Formatters.formatInr(payment.amountPaid), 64f, 230f, text)

        // Status pill
        fill.color = Color.rgb(220, 252, 231)
        c.drawRoundRect(RectF(420f, 185f, 535f, 218f), 16f, 16f, fill)
        text.color = green
        text.textSize = 12f
        text.textAlign = Paint.Align.CENTER
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        c.drawText(payment.statusEnum.label.uppercase(), 477.5f, 206f, text)
        text.textAlign = Paint.Align.LEFT

        // Details Table
        val rows = mutableListOf(
            "Tenant Name" to payment.tenantName,
            "Room Number" to payment.roomNumber,
            "Rent Month" to Formatters.fullMonthLabel(payment.billingMonth),
            "Payment Date" to Formatters.displayDate(payment.paymentDate),
            "Payment Method" to payment.methodEnum.label,
            "Transaction Reference" to (payment.transactionRef?.takeIf { it.isNotBlank() } ?: "—"),
            "Receipt Number" to payment.receiptNumber,
        )
        if (!payment.correctionNote.isNullOrBlank()) {
            rows.add("Correction Note" to payment.correctionNote)
        }
        if (!payment.notes.isNullOrBlank()) {
            rows.add("Notes" to payment.notes)
        }

        var y = 290f
        rows.forEachIndexed { idx, (label, value) ->
            if (idx % 2 == 0) {
                fill.color = Color.rgb(249, 250, 252)
                c.drawRect(40f, y - 22f, 555f, y + 14f, fill)
            }
            text.color = slate
            text.textSize = 12f
            text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            c.drawText(label, 54f, y, text)

            text.color = dark
            text.textSize = 12f
            text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            c.drawText(value.take(55), 240f, y, text)
            y += 38f
        }

        // Signature / Footer
        fill.color = border
        c.drawLine(40f, y + 40f, 555f, y + 40f, fill)

        text.color = dark
        text.textSize = 12f
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        c.drawText("Authorized Property Owner", 40f, y + 70f, text)
        text.color = slate
        text.textSize = 11f
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        val displayOwner = ownerName.trim().ifBlank { AdminConfig.PROPERTY_OWNER_NAME }
        val ownerLine = if (displayOwner.equals(AdminConfig.PROPERTY_OWNER_NAME, ignoreCase = true)) {
            "${AdminConfig.PROPERTY_OWNER_NAME} (${AdminConfig.PROPERTY_OWNER_BENGALI_NAME})"
        } else {
            displayOwner
        }
        c.drawText(ownerLine, 40f, y + 88f, text)
        if (ownerPhone.isNotBlank()) {
            c.drawText("Phone: $ownerPhone", 40f, y + 104f, text)
        }

        text.color = slate
        text.textSize = 10f
        c.drawText(
            "This is a digitally generated rent receipt from ${AdminConfig.PROPERTY_NAME} (${AdminConfig.PROPERTY_BENGALI_NAME}).",
            40f,
            805f,
            text,
        )

        doc.finishPage(page)
        val safeName = payment.receiptNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val outFile = File(exportsDir(context), "Receipt_$safeName.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateTabularReportPdf(
        context: Context,
        title: String,
        subtitle: String,
        summaryLines: List<Pair<String, String>>,
        headers: List<String>,
        rows: List<List<String>>,
        filePrefix: String,
    ): File {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val navy = Color.rgb(13, 34, 64)
        val gold = Color.rgb(201, 142, 0)
        val soft = Color.rgb(244, 246, 250)
        val dark = Color.rgb(15, 23, 42)
        val slate = Color.rgb(71, 85, 105)

        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val text = Paint(Paint.ANTI_ALIAS_FLAG)

        val rowsPerPage = 24
        val chunks = if (rows.isEmpty()) listOf(emptyList()) else rows.chunked(rowsPerPage)

        chunks.forEachIndexed { pageIndex, pageRows ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
            val page = doc.startPage(pageInfo)
            val c: Canvas = page.canvas

            fill.color = navy
            c.drawRect(0f, 0f, pageWidth.toFloat(), 84f, fill)
            fill.color = gold
            c.drawRect(0f, 80f, pageWidth.toFloat(), 84f, fill)

            text.color = Color.WHITE
            text.textSize = 18f
            text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            c.drawText("${AdminConfig.PROPERTY_NAME} — $title", 32f, 38f, text)
            text.textSize = 11f
            text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            c.drawText(subtitle, 32f, 60f, text)

            var y = 112f
            if (pageIndex == 0 && summaryLines.isNotEmpty()) {
                fill.color = soft
                val boxH = (summaryLines.size * 20f) + 20f
                c.drawRoundRect(RectF(32f, y - 16f, pageWidth - 32f, y - 16f + boxH), 8f, 8f, fill)
                summaryLines.forEach { (k, v) ->
                    text.color = slate
                    text.textSize = 11f
                    text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    c.drawText(k, 48f, y + 2f, text)
                    text.color = dark
                    text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    text.textAlign = Paint.Align.RIGHT
                    c.drawText(v, pageWidth - 48f, y + 2f, text)
                    text.textAlign = Paint.Align.LEFT
                    y += 20f
                }
                y += 20f
            }

            // Table header
            val colCount = headers.size.coerceAtLeast(1)
            val usableW = (pageWidth - 64).toFloat()
            val colW = usableW / colCount
            fill.color = navy
            c.drawRect(32f, y - 16f, pageWidth - 32f, y + 10f, fill)
            text.color = Color.WHITE
            text.textSize = 10f
            text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            headers.forEachIndexed { i, h ->
                c.drawText(h.take(18), 38f + (i * colW), y + 1f, text)
            }
            y += 28f

            if (pageRows.isEmpty()) {
                text.color = slate
                text.textSize = 11f
                text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                c.drawText("No records found for this period.", 40f, y, text)
            } else {
                pageRows.forEachIndexed { rIdx, r ->
                    if (rIdx % 2 == 0) {
                        fill.color = soft
                        c.drawRect(32f, y - 14f, pageWidth - 32f, y + 8f, fill)
                    }
                    text.color = dark
                    text.textSize = 9.5f
                    text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    r.forEachIndexed { i, cell ->
                        if (i < colCount) {
                            c.drawText(cell.take(20), 38f + (i * colW), y, text)
                        }
                    }
                    y += 24f
                }
            }

            text.color = slate
            text.textSize = 9.5f
            c.drawText(
                "Generated ${Formatters.displayDate(Formatters.todayIso())} • Page ${pageIndex + 1} of ${chunks.size}",
                32f,
                812f,
                text,
            )
            doc.finishPage(page)
        }

        val outFile = File(exportsDir(context), "${filePrefix}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    /**
     * Generates a lightweight, compact vector-only PDF of a tenant's complete record
     * (profile, room, Aadhaar/ID, pending/overdue months, and payment history).
     */
    fun generateTenantFullReportPdf(
        context: Context,
        tenant: Tenant,
        obligations: List<RentObligation>,
        payments: List<PaymentRecord>,
    ): File {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val navy = Color.rgb(13, 34, 64)
        val gold = Color.rgb(201, 142, 0)
        val green = Color.rgb(21, 128, 61)
        val red = Color.rgb(185, 28, 28)
        val soft = Color.rgb(244, 246, 250)
        val dark = Color.rgb(15, 23, 42)
        val slate = Color.rgb(71, 85, 105)
        val border = Color.rgb(213, 220, 232)

        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val text = Paint(Paint.ANTI_ALIAS_FLAG)

        val today = Formatters.todayIso()
        val totalPaid = payments.sumOf { it.amountPaid }
        val totalPending = obligations.sumOf { it.remainingAmount }
        val overdueObs = obligations.filter { it.remainingAmount > 0.01 && today > it.dueDate }
        val totalOverdue = overdueObs.sumOf { it.remainingAmount }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var c = page.canvas

        fun drawHeader(subtitle: String) {
            fill.color = navy
            c.drawRect(0f, 0f, pageWidth.toFloat(), 76f, fill)
            fill.color = gold
            c.drawRect(0f, 72f, pageWidth.toFloat(), 76f, fill)
            text.color = Color.WHITE
            text.textSize = 18f
            text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            c.drawText("${AdminConfig.PROPERTY_NAME} — TENANT RECORD", 32f, 34f, text)
            text.textSize = 10.5f
            text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            c.drawText(subtitle, 32f, 54f, text)
        }

        fun drawFooter() {
            text.color = slate
            text.textSize = 9f
            text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            c.drawText(
                "${AdminConfig.PROPERTY_NAME} (${AdminConfig.PROPERTY_BENGALI_NAME}) • Exported ${Formatters.displayDate(today)} • Page $pageNum",
                32f,
                816f,
                text,
            )
        }

        var y = 102f
        fun ensureSpace(needed: Float) {
            if (y + needed > 792f) {
                drawFooter()
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                c = page.canvas
                drawHeader("${tenant.fullName} • Room ${tenant.roomNumber} (continued)")
                y = 102f
            }
        }

        drawHeader("${tenant.fullName} • Room ${tenant.roomNumber} • Status: ${tenant.statusEnum.label}")

        // Summary Strip
        fill.color = soft
        c.drawRoundRect(RectF(32f, y - 12f, pageWidth - 32f, y + 48f), 8f, 8f, fill)
        fill.style = Paint.Style.STROKE
        fill.color = border
        fill.strokeWidth = 1f
        c.drawRoundRect(RectF(32f, y - 12f, pageWidth - 32f, y + 48f), 8f, 8f, fill)
        fill.style = Paint.Style.FILL

        val statCols = listOf(
            Triple("TOTAL PAID", Formatters.formatInr(totalPaid), green),
            Triple("OVERDUE DUE", Formatters.formatInr(totalOverdue), if (totalOverdue > 0.01) red else slate),
            Triple("TOTAL PENDING", Formatters.formatInr(totalPending), dark),
            Triple("PAYMENTS", "${payments.size}", navy),
        )
        val statW = (pageWidth - 64f) / 4f
        statCols.forEachIndexed { idx, (label, value, color) ->
            val x = 44f + idx * statW
            text.color = slate
            text.textSize = 9f
            text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            c.drawText(label, x, y + 8f, text)
            text.color = color
            text.textSize = 13.5f
            text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            c.drawText(value, x, y + 32f, text)
        }
        y += 74f

        // Profile Details
        text.color = navy
        text.textSize = 12f
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        c.drawText("PROFILE DETAILS", 32f, y, text)
        y += 14f

        val profilePairs = mutableListOf(
            "Full Name" to tenant.fullName,
            "Phone Number" to tenant.phoneNumber,
            "Room Number" to tenant.roomNumber,
            "ID Type" to tenant.idType,
            "ID / Aadhaar Number" to Formatters.formatIdNumber(tenant.idType, tenant.maskedAadhaar).ifBlank { "—" },
            "Monthly Rent" to Formatters.formatInr(tenant.monthlyRent),
            "Security Deposit" to Formatters.formatInr(tenant.securityDeposit),
            "Move-in Date" to Formatters.displayDate(tenant.moveInDate),
            "Billing Cycle" to "${tenant.billingCycleEnum.shortLabel} (Day ${tenant.dueDay})",
        )
        if (!tenant.moveOutDate.isNullOrBlank()) {
            profilePairs.add("Move-out Date" to Formatters.displayDate(tenant.moveOutDate))
        }
        if (!tenant.notes.isNullOrBlank()) {
            profilePairs.add("Notes" to tenant.notes.take(80))
        }

        profilePairs.forEachIndexed { idx, (k, v) ->
            ensureSpace(22f)
            if (idx % 2 == 0) {
                fill.color = soft
                c.drawRect(32f, y - 11f, pageWidth - 32f, y + 8f, fill)
            }
            text.color = slate
            text.textSize = 9.5f
            text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            c.drawText(k, 40f, y + 2f, text)
            text.color = dark
            text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            c.drawText(v.take(55), 210f, y + 2f, text)
            y += 19f
        }

        // Rent Obligations Table
        y += 18f
        ensureSpace(46f)
        text.color = navy
        text.textSize = 12f
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        c.drawText("RENT LEDGER & PENDING MONTHS (${obligations.size})", 32f, y, text)
        y += 16f

        fill.color = navy
        c.drawRect(32f, y - 12f, pageWidth - 32f, y + 8f, fill)
        text.color = Color.WHITE
        text.textSize = 9f
        c.drawText("Month", 38f, y + 2f, text)
        c.drawText("Due Date", 145f, y + 2f, text)
        c.drawText("Due", 255f, y + 2f, text)
        c.drawText("Paid", 345f, y + 2f, text)
        c.drawText("Balance", 425f, y + 2f, text)
        c.drawText("Status", 500f, y + 2f, text)
        y += 20f

        if (obligations.isEmpty()) {
            text.color = slate
            text.textSize = 9.5f
            text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            c.drawText("No rent ledger records.", 38f, y, text)
            y += 18f
        } else {
            obligations.sortedBy { it.billingMonth }.forEachIndexed { idx, ob ->
                ensureSpace(20f)
                if (idx % 2 == 0) {
                    fill.color = soft
                    c.drawRect(32f, y - 11f, pageWidth - 32f, y + 7f, fill)
                }
                val eff = Formatters.effectiveStatus(ob.amountDue, ob.amountPaid, ob.dueDate, today)
                text.color = dark
                text.textSize = 9f
                text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                c.drawText(Formatters.monthLabel(ob.billingMonth), 38f, y + 1f, text)
                c.drawText(Formatters.displayDate(ob.dueDate), 145f, y + 1f, text)
                c.drawText(Formatters.formatInr(ob.amountDue), 255f, y + 1f, text)
                c.drawText(Formatters.formatInr(ob.amountPaid), 345f, y + 1f, text)
                c.drawText(Formatters.formatInr(ob.remainingAmount), 425f, y + 1f, text)
                text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                text.color = when (eff) {
                    com.example.data.RentStatus.PAID -> green
                    com.example.data.RentStatus.OVERDUE -> red
                    else -> navy
                }
                c.drawText(eff.label.take(10), 500f, y + 1f, text)
                y += 18f
            }
        }

        // Payment History Table
        y += 18f
        ensureSpace(46f)
        text.color = navy
        text.textSize = 12f
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        c.drawText("PAYMENT HISTORY (${payments.size})", 32f, y, text)
        y += 16f

        fill.color = navy
        c.drawRect(32f, y - 12f, pageWidth - 32f, y + 8f, fill)
        text.color = Color.WHITE
        text.textSize = 9f
        c.drawText("Date", 38f, y + 2f, text)
        c.drawText("Month", 135f, y + 2f, text)
        c.drawText("Method", 225f, y + 2f, text)
        c.drawText("Receipt No", 305f, y + 2f, text)
        c.drawText("Amount", 495f, y + 2f, text)
        y += 20f

        if (payments.isEmpty()) {
            text.color = slate
            text.textSize = 9.5f
            text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            c.drawText("No payments recorded yet.", 38f, y, text)
        } else {
            payments.sortedByDescending { it.paymentDate }.forEachIndexed { idx, p ->
                ensureSpace(20f)
                if (idx % 2 == 0) {
                    fill.color = soft
                    c.drawRect(32f, y - 11f, pageWidth - 32f, y + 7f, fill)
                }
                text.color = dark
                text.textSize = 9f
                text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                c.drawText(Formatters.displayDate(p.paymentDate), 38f, y + 1f, text)
                c.drawText(Formatters.monthLabel(p.billingMonth), 135f, y + 1f, text)
                c.drawText(p.methodEnum.label, 225f, y + 1f, text)
                c.drawText(p.receiptNumber.take(24), 305f, y + 1f, text)
                text.color = green
                text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                c.drawText(Formatters.formatInr(p.amountPaid), 495f, y + 1f, text)
                y += 18f
            }
        }

        drawFooter()
        doc.finishPage(page)

        val safeName = tenant.fullName.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').take(28).ifEmpty { "Tenant" }
        val outFile = File(exportsDir(context), "Tenant_${safeName}_Room${tenant.roomNumber}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateCsvFile(
        context: Context,
        headers: List<String>,
        rows: List<List<String>>,
        filePrefix: String,
    ): File {
        fun esc(v: String): String {
            val cleaned = v.replace("\"", "\"\"")
            return if (cleaned.contains(',') || cleaned.contains('"') || cleaned.contains('\n')) "\"$cleaned\"" else cleaned
        }
        val sb = StringBuilder()
        sb.append(headers.joinToString(",") { esc(it) }).append('\n')
        rows.forEach { row ->
            sb.append(row.joinToString(",") { esc(it) }).append('\n')
        }
        val outFile = File(exportsDir(context), "${filePrefix}_${System.currentTimeMillis()}.csv")
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        return outFile
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun printPdfFile(context: Context, file: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?,
            ) {
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination?.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }
}
