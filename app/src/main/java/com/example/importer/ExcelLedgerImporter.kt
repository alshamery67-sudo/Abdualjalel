package com.example.importer

import jxl.Workbook
import java.io.InputStream

data class ExcelLedgerRow(
    val sourceId: String,
    val description: String,
    val displayDate: String,
    val sourceType: String,
    val amount: Double
)

object ExcelLedgerImporter {
    fun readXls(input: InputStream): List<ExcelLedgerRow> {
        val workbook = Workbook.getWorkbook(input)
        try {
            require(workbook.numberOfSheets > 0) { "ملف Excel لا يحتوي على أوراق." }
            val sheet = workbook.getSheet(0)
            require(sheet.rows > 0) { "ورقة Excel فارغة." }

            var headerRow = -1
            var idCol = -1
            var descriptionCol = -1
            var dateCol = -1
            var typeCol = -1
            var amountCol = -1

            for (r in 0 until minOf(sheet.rows, 12)) {
                val values = (0 until sheet.columns).map { c ->
                    sheet.getCell(c, r).contents.trim()
                }
                fun findHeader(vararg names: String): Int =
                    values.indexOfFirst { value -> names.any { value.equals(it, true) } }
                val candidateId = findHeader("المعرف", "رقم الحركة", "id")
                val candidateDescription = findHeader("الوصف", "البيان", "ملاحظات")
                val candidateDate = findHeader("التاريخ", "date")
                val candidateType = findHeader("النوع", "type")
                val candidateAmount = findHeader("المبلغ", "القيمة", "amount")
                if (candidateId >= 0 && candidateDescription >= 0 &&
                    candidateDate >= 0 && candidateType >= 0 && candidateAmount >= 0) {
                    headerRow = r
                    idCol = candidateId
                    descriptionCol = candidateDescription
                    dateCol = candidateDate
                    typeCol = candidateType
                    amountCol = candidateAmount
                    break
                }
            }
            require(headerRow >= 0) {
                "لم أتعرف على عناوين الأعمدة. يلزم وجود: المعرف، الوصف، التاريخ، النوع، المبلغ."
            }

            val rows = mutableListOf<ExcelLedgerRow>()
            for (r in headerRow + 1 until sheet.rows) {
                val sourceId = sheet.getCell(idCol, r).contents.trim()
                val description = sheet.getCell(descriptionCol, r).contents.trim()
                val date = sheet.getCell(dateCol, r).contents.trim()
                val type = sheet.getCell(typeCol, r).contents.trim()
                val rawAmount = sheet.getCell(amountCol, r).contents.trim()
                    .replace(",", "").replace("٬", "").replace("−", "-")
                if (sourceId.isBlank() && description.isBlank() && date.isBlank() && type.isBlank()) continue
                val amount = rawAmount.toDoubleOrNull()
                    ?: throw IllegalArgumentException("المبلغ في الصف ${r + 1} غير مفهوم: $rawAmount")
                require(sourceId.isNotBlank()) { "المعرف مفقود في الصف ${r + 1}." }
                require(date.isNotBlank()) { "التاريخ مفقود في الصف ${r + 1}." }
                require(type.isNotBlank()) { "نوع الحركة مفقود في الصف ${r + 1}." }
                require(amount != 0.0 && kotlin.math.abs(amount) <= 100_000_000.0) {
                    "المبلغ في الصف ${r + 1} خارج النطاق المسموح."
                }
                rows.add(
                    ExcelLedgerRow(
                        sourceId = sourceId,
                        description = description,
                        displayDate = date,
                        sourceType = type,
                        amount = kotlin.math.abs(amount)
                    )
                )
            }
            require(rows.isNotEmpty()) { "لم يتم العثور على حركات صالحة في الملف." }
            return rows
        } finally {
            workbook.close()
        }
    }
}
