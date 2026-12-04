package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.ClientLedgerSummary
import com.example.data.LedgerFormatters
import com.example.data.TransactionType
import com.example.data.local.ShopSettings
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder

object LedgerExporter {
    fun buildJsonBackup(summaries: List<ClientLedgerSummary>): String {
        val root = JSONObject()
        summaries.forEach { summary ->
            val arr = JSONArray()
            summary.transactions.forEach { tx ->
                arr.put(
                    JSONObject().apply {
                        put("date", tx.displayDate)
                        put("type", tx.type)
                        put("amount", tx.amount)
                        if (!tx.note.isNullOrBlank()) {
                            put("note", tx.note)
                        }
                    }
                )
            }
            root.put(summary.client.name, arr)
        }
        return root.toString(2)
    }

    fun generatePdfFile(
        context: Context,
        summaries: List<ClientLedgerSummary>,
        totalGeneralDebt: Double,
        shopName: String = ShopSettings.DEFAULT_SHOP_NAME,
        shopPhone: String = ShopSettings.DEFAULT_SHOP_PHONE
    ): File {
        val cleanShopName = shopName.trim().ifEmpty { ShopSettings.DEFAULT_SHOP_NAME }
        val cleanShopPhone = shopPhone.trim()

        val reportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val pdfFile = File(reportsDir, "ledger_report.pdf")

        val pageWidth = 595
        val pageHeight = 842
        val margin = 40
        val contentWidth = pageWidth - (margin * 2)

        val document = PdfDocument()
        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = document.startPage(pageInfo)
        var canvas = page.canvas

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#047857")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerCellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 12f
        }
        val debtPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#BE123C")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val clearPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#047857")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerBgPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
        }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        fun drawTextBlock(
            text: String,
            paint: TextPaint,
            x: Float,
            y: Float,
            width: Int,
            alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
        ): Float {
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, width)
                .setAlignment(alignment)
                .build()
            canvas.save()
            canvas.translate(x, y)
            layout.draw(canvas)
            canvas.restore()
            return layout.height.toFloat()
        }

        var y = margin.toFloat()
        y += drawTextBlock(
            "دفتر الآجل الذكي - $cleanShopName",
            titlePaint,
            margin.toFloat(),
            y,
            contentWidth,
            Layout.Alignment.ALIGN_CENTER
        ) + 6f

        val subtitleText = if (cleanShopPhone.isNotEmpty()) {
            "تقرير حسابات العملاء | للتواصل: $cleanShopPhone | ${LedgerFormatters.formatArabicDayAndDate()}"
        } else {
            "تقرير حسابات العملاء | ${LedgerFormatters.formatArabicDayAndDate()}"
        }
        y += drawTextBlock(
            subtitleText,
            subtitlePaint,
            margin.toFloat(),
            y,
            contentWidth,
            Layout.Alignment.ALIGN_CENTER
        ) + 18f

        fun drawTableHeader() {
            canvas.drawRect(
                margin.toFloat(),
                y,
                (pageWidth - margin).toFloat(),
                y + 28f,
                headerBgPaint
            )
            drawTextBlock(
                "اسم العميل",
                headerCellPaint,
                (pageWidth - margin - 260).toFloat(),
                y + 6f,
                250,
                Layout.Alignment.ALIGN_OPPOSITE
            )
            drawTextBlock(
                "عدد الحركات",
                headerCellPaint,
                (margin + 150).toFloat(),
                y + 6f,
                100,
                Layout.Alignment.ALIGN_CENTER
            )
            drawTextBlock(
                "الإجمالي المتبقي",
                headerCellPaint,
                margin.toFloat() + 10f,
                y + 6f,
                140,
                Layout.Alignment.ALIGN_NORMAL
            )
            y += 34f
        }

        drawTableHeader()

        for (summary in summaries) {
            if (y > pageHeight - 100) {
                document.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = document.startPage(pageInfo)
                canvas = page.canvas
                y = margin.toFloat()
                drawTableHeader()
            }

            val balancePaint = if (summary.balance > 0) debtPaint else clearPaint
            val h1 = drawTextBlock(
                summary.client.name,
                bodyPaint,
                (pageWidth - margin - 260).toFloat(),
                y,
                250,
                Layout.Alignment.ALIGN_OPPOSITE
            )
            drawTextBlock(
                "${summary.transactions.size}",
                bodyPaint,
                (margin + 150).toFloat(),
                y,
                100,
                Layout.Alignment.ALIGN_CENTER
            )
            val h2 = drawTextBlock(
                LedgerFormatters.formatAmount(summary.balance),
                balancePaint,
                margin.toFloat() + 10f,
                y,
                140,
                Layout.Alignment.ALIGN_NORMAL
            )
            y += maxOf(h1, h2) + 8f
            canvas.drawLine(margin.toFloat(), y, (pageWidth - margin).toFloat(), y, dividerPaint)
            y += 8f
        }

        y += 12f
        if (y > pageHeight - 80) {
            document.finishPage(page)
            pageNumber++
            pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            page = document.startPage(pageInfo)
            canvas = page.canvas
            y = margin.toFloat()
        }

        drawTextBlock(
            "إجمالي الديون العامة: ${LedgerFormatters.formatAmount(totalGeneralDebt)}   |   عدد العملاء: ${summaries.size}",
            debtPaint,
            margin.toFloat(),
            y,
            contentWidth,
            Layout.Alignment.ALIGN_CENTER
        )

        document.finishPage(page)
        FileOutputStream(pdfFile).use { out ->
            document.writeTo(out)
        }
        document.close()
        return pdfFile
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun buildWhatsAppStatement(
        summary: ClientLedgerSummary,
        shopName: String = ShopSettings.DEFAULT_SHOP_NAME,
        shopPhone: String = ShopSettings.DEFAULT_SHOP_PHONE
    ): String {
        val cleanShopName = shopName.trim().ifEmpty { ShopSettings.DEFAULT_SHOP_NAME }
        val cleanShopPhone = shopPhone.trim()
        val sb = StringBuilder()
        sb.append("*$cleanShopName - كشف حساب العميل*\n")
        sb.append("الاسم: ${summary.client.name}\n")
        if (cleanShopPhone.isNotEmpty()) {
            sb.append("رقم التواصل: $cleanShopPhone\n")
        }
        sb.append("------------------\n")
        if (summary.transactions.isEmpty()) {
            sb.append("لا توجد حركات مسجلة.\n")
        } else {
            summary.transactions.forEach { tx ->
                val label = if (tx.transactionType() == TransactionType.DEBT) "سحب" else "واصل"
                val notePart = if (!tx.note.isNullOrBlank()) " (${tx.note})" else ""
                sb.append("${tx.displayDate} | $label: ${LedgerFormatters.formatAmount(tx.amount)}$notePart\n")
            }
        }
        sb.append("------------------\n")
        sb.append("*صافي المبلغ المتبقي: ${LedgerFormatters.formatAmount(summary.balance)}*")
        return sb.toString()
    }

    fun openWhatsAppOrShare(context: Context, message: String) {
        val encoded = URLEncoder.encode(message, "UTF-8")
        val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?text=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(waIntent)
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            val chooser = Intent.createChooser(fallback, "إرسال كشف الحساب").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }
}
