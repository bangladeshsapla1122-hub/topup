package com.example.core.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.core.i18n.AppLanguage
import com.example.data.model.Order
import com.example.data.model.ReportPeriod
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object InvoiceAndReportExporter {

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun generateAndShareOrderInvoicePdf(
        context: Context,
        order: Order,
        language: AppLanguage
    ): Result<File> {
        return try {
            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = document.startPage(pageInfo)
            val canvas: Canvas = page.canvas

            val headerPaint = Paint().apply {
                color = Color.parseColor("#064E3B")
                style = Paint.Style.FILL
            }
            canvas.drawRect(0f, 0f, 595f, 110f, headerPaint)

            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 24f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subHeaderPaint = Paint().apply {
                color = Color.parseColor("#D1FAE5")
                textSize = 12f
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#111C18")
                textSize = 12f
            }
            val boldPaint = Paint().apply {
                color = Color.parseColor("#111C18")
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val mutedPaint = Paint().apply {
                color = Color.parseColor("#4B5E56")
                textSize = 11f
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#D5CFC3")
                strokeWidth = 1f
            }

            canvas.drawText("TopUp / টপআপ", 36f, 48f, titlePaint)
            canvas.drawText("Official Order Invoice • WhatsApp: +8801312348880", 36f, 72f, subHeaderPaint)
            canvas.drawText("Serial: ${order.serialNumber}", 420f, 48f, titlePaint.apply { textSize = 18f })

            val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
                .format(order.createdAt?.toDate() ?: Date())

            var y = 145f
            canvas.drawText("Invoice Date: $dateStr", 36f, y, mutedPaint)
            canvas.drawText("Status: ${order.status} | Payment: ${order.paymentMethod} (${order.paymentStatus})", 36f, y + 18f, boldPaint)
            if (!order.transactionId.isNullOrBlank()) {
                canvas.drawText("Transaction ID: ${order.transactionId}", 36f, y + 36f, mutedPaint)
                y += 18f
            }

            y += 45f
            canvas.drawText("Bill & Ship To:", 36f, y, boldPaint)
            canvas.drawText(order.customerName, 36f, y + 18f, bodyPaint)
            canvas.drawText("Phone: ${order.customerPhone}", 36f, y + 35f, bodyPaint)
            canvas.drawText("Address: ${order.deliveryAddress} (${order.deliveryZone})", 36f, y + 52f, bodyPaint)

            y += 80f
            canvas.drawLine(36f, y, 559f, y, linePaint)
            y += 20f
            canvas.drawText("Item", 36f, y, boldPaint)
            canvas.drawText("Qty", 350f, y, boldPaint)
            canvas.drawText("Unit", 415f, y, boldPaint)
            canvas.drawText("Total", 495f, y, boldPaint)
            y += 10f
            canvas.drawLine(36f, y, 559f, y, linePaint)

            y += 22f
            order.items.forEach { item ->
                val itemTitle = item.localizedTitle(language).take(40)
                canvas.drawText(itemTitle, 36f, y, bodyPaint)
                canvas.drawText("${item.quantity}", 355f, y, bodyPaint)
                canvas.drawText("BDT ${item.unitPriceBdt}", 415f, y, bodyPaint)
                canvas.drawText("BDT ${item.lineTotalBdt}", 495f, y, bodyPaint)
                y += 22f
            }

            y += 10f
            canvas.drawLine(36f, y, 559f, y, linePaint)
            y += 24f
            canvas.drawText("Subtotal:", 380f, y, bodyPaint)
            canvas.drawText("BDT ${order.subtotalBdt}", 495f, y, bodyPaint)
            y += 18f
            canvas.drawText("Delivery Charge:", 380f, y, bodyPaint)
            canvas.drawText("BDT ${order.deliveryChargeBdt}", 495f, y, bodyPaint)
            if (order.discountBdt > 0L) {
                y += 18f
                canvas.drawText("Promo (${order.promoCode ?: ""}):", 380f, y, bodyPaint)
                canvas.drawText("-BDT ${order.discountBdt}", 495f, y, bodyPaint)
            }
            y += 24f
            canvas.drawLine(375f, y - 14f, 559f, y - 14f, linePaint)
            canvas.drawText("Grand Total:", 380f, y, boldPaint.apply { textSize = 14f })
            canvas.drawText("BDT ${order.totalBdt}", 495f, y, boldPaint)

            y += 60f
            canvas.drawText("Thank you for shopping with TopUp (টপআপ)!", 36f, y, mutedPaint)

            document.finishPage(page)

            val file = File(exportsDir(context), "Invoice_${order.serialNumber.replace("#", "")}.pdf")
            FileOutputStream(file).use { document.writeTo(it) }
            document.close()

            shareOrOpenFile(context, file, "application/pdf", "Invoice ${order.serialNumber}")
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportAdminOrdersPdf(
        context: Context,
        orders: List<Order>,
        period: ReportPeriod
    ): Result<File> {
        return try {
            val document = PdfDocument()
            var pageNum = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
            var canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.parseColor("#064E3B")
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val boldPaint = Paint().apply {
                color = Color.BLACK
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint().apply {
                color = Color.DKGRAY
                textSize = 9.5f
            }

            fun drawHeader(c: Canvas) {
                c.drawText("TopUp / টপআপ — Orders Report (${period.name})", 32f, 42f, titlePaint)
                val totalRev = orders.filter { it.status != "CANCELLED" }.sumOf { it.totalBdt }
                c.drawText("Orders: ${orders.size}  |  Total Revenue: BDT $totalRev", 32f, 62f, boldPaint)
                c.drawText("Serial", 32f, 88f, boldPaint)
                c.drawText("Customer", 90f, 88f, boldPaint)
                c.drawText("Phone", 215f, 88f, boldPaint)
                c.drawText("Payment", 310f, 88f, boldPaint)
                c.drawText("Status", 390f, 88f, boldPaint)
                c.drawText("Total", 485f, 88f, boldPaint)
            }

            drawHeader(canvas)
            var y = 108f
            orders.forEach { order ->
                if (y > 800f) {
                    document.finishPage(page)
                    pageNum++
                    page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                    canvas = page.canvas
                    drawHeader(canvas)
                    y = 108f
                }
                canvas.drawText(order.serialNumber, 32f, y, bodyPaint)
                canvas.drawText(order.customerName.take(20), 90f, y, bodyPaint)
                canvas.drawText(order.customerPhone.take(15), 215f, y, bodyPaint)
                canvas.drawText(order.paymentMethod, 310f, y, bodyPaint)
                canvas.drawText(order.status, 390f, y, bodyPaint)
                canvas.drawText("BDT ${order.totalBdt}", 485f, y, bodyPaint)
                y += 18f
            }

            document.finishPage(page)
            val file = File(exportsDir(context), "Orders_Report_${period.name.lowercase()}.pdf")
            FileOutputStream(file).use { document.writeTo(it) }
            document.close()

            shareOrOpenFile(context, file, "application/pdf", "Orders Report (${period.name})")
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportAdminOrdersCsv(
        context: Context,
        orders: List<Order>,
        period: ReportPeriod
    ): Result<File> {
        return try {
            val file = File(exportsDir(context), "Orders_Report_${period.name.lowercase()}.csv")
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ENGLISH)
            val sb = StringBuilder()
            // UTF-8 BOM for proper Bangla rendering in Microsoft Excel
            sb.append('\uFEFF')
            sb.appendLine("Serial,Date,CustomerName,Phone,Address,Zone,ItemsCount,SubtotalBDT,DeliveryBDT,DiscountBDT,TotalBDT,PaymentMethod,PaymentStatus,TxID,OrderStatus")
            orders.forEach { o ->
                val dateStr = sdf.format(o.createdAt?.toDate() ?: Date())
                val escName = "\"${o.customerName.replace("\"", "\"\"")}\""
                val escAddr = "\"${o.deliveryAddress.replace("\"", "\"\"")}\""
                val escTx = "\"${(o.transactionId ?: "").replace("\"", "\"\"")}\""
                sb.appendLine("${o.serialNumber},$dateStr,$escName,${o.customerPhone},$escAddr,${o.deliveryZone},${o.items.sumOf { it.quantity }},${o.subtotalBdt},${o.deliveryChargeBdt},${o.discountBdt},${o.totalBdt},${o.paymentMethod},${o.paymentStatus},$escTx,${o.status}")
            }
            file.writeText(sb.toString(), Charsets.UTF_8)
            shareOrOpenFile(context, file, "text/csv", "Orders Excel CSV (${period.name})")
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun shareOrOpenFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
