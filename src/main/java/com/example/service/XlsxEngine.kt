package com.example.service

import com.example.data.model.AttendeeFieldPolicy
import com.example.data.model.FieldRequirement
import com.example.data.model.Gender
import com.example.data.model.PaymentMode
import com.example.data.model.Semester
import kotlinx.serialization.Serializable
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
enum class StudentImportField(val label: String, val required: Boolean) {
    FULL_NAME("Full Name", true),
    EMAIL("Email", false),
    WHATSAPP("Phone Number", false),
    ORGANIZATION("Organization", false),
    DEPARTMENT("Role / Department", false),
    SECTION("Category / Group", false),
    REGISTRATION_NUMBER("Registration #", false),
    SEMESTER("Track / Tier", false),
    GENDER("Gender", false),
    AMOUNT_PAID("Registration Fee Paid", false),
    CASH_AMOUNT("Cash Amount", false),
    ONLINE_AMOUNT("Online / Card Amount", false),
    PAYMENT_MODE("Payment Mode", false),
    PAYMENT_DATE("Payment Date", false),
    TRANSACTION_REF("Transaction Ref", false)
}

data class ParsedSpreadsheet(
    val fileName: String,
    val sheetName: String,
    val headers: List<String>,
    val rows: List<List<String>>
)

data class ValidStudentImportRow(
    val rowNumber: Int,
    val fullName: String,
    val rawWhatsapp: String,
    val normalizedWhatsapp: String,
    val department: String,
    val section: String,
    val semester: Semester,
    val gender: Gender,
    val amountPaidPaisa: Long,
    val cashAmountPaisa: Long,
    val onlineAmountPaisa: Long,
    val paymentMode: PaymentMode,
    val paymentDate: String,
    val transactionRef: String,
    val email: String = "",
    val organization: String = "",
    val registrationNumber: String = "",
    val roleOrGroup: String = ""
)

data class InvalidStudentImportRow(
    val rowNumber: Int,
    val rawName: String,
    val rawWhatsapp: String,
    val errors: List<String>,
    val isDuplicate: Boolean = false
)

data class ImportValidationReport(
    val totalRows: Int,
    val validRows: List<ValidStudentImportRow>,
    val invalidRows: List<InvalidStudentImportRow>,
    val duplicateCount: Int
)

object XlsxEngine {
    val TEMPLATE_HEADERS = listOf(
        "Full Name",
        "Email",
        "Phone Number",
        "Organization",
        "Role / Department",
        "Category / Group",
        "Registration #",
        "Amount Paid",
        "Cash Amount",
        "Online Amount",
        "Payment Mode",
        "Payment Date",
        "Transaction Ref"
    )

    fun parseSpreadsheet(fileName: String, inputStream: InputStream): ParsedSpreadsheet {
        val bytes = inputStream.readBytes()
        if (fileName.lowercase().endsWith(".csv") || !isZipMagic(bytes)) {
            return parseCsv(fileName, bytes)
        }
        return parseXlsx(fileName, bytes)
    }

    private fun isZipMagic(bytes: ByteArray): Boolean {
        return bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte())
    }

    private fun parseCsv(fileName: String, bytes: ByteArray): ParsedSpreadsheet {
        val text = String(bytes, StandardCharsets.UTF_8).removePrefix("\uFEFF")
        val allRows = parseRfc4180Csv(text).filter { row -> row.any { it.isNotBlank() } }
        if (allRows.isEmpty()) {
            return ParsedSpreadsheet(fileName, "CSV", emptyList(), emptyList())
        }
        val headers = allRows.first().map { it.trim() }
        val maxCols = headers.size
        val dataRows = allRows.drop(1).map { row ->
            List(maxCols) { idx -> row.getOrNull(idx)?.trim().orEmpty() }
        }
        return ParsedSpreadsheet(fileName, "CSV", headers, dataRows)
    }

    private fun parseRfc4180Csv(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < text.length && text[i + 1] == '"') {
                            cell.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        cell.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == ',' -> {
                    currentRow.add(cell.toString())
                    cell.clear()
                }
                ch == '\r' -> {
                    if (i + 1 < text.length && text[i + 1] == '\n') i++
                    currentRow.add(cell.toString())
                    cell.clear()
                    rows.add(currentRow.toList())
                    currentRow.clear()
                }
                ch == '\n' -> {
                    currentRow.add(cell.toString())
                    cell.clear()
                    rows.add(currentRow.toList())
                    currentRow.clear()
                }
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString())
            rows.add(currentRow.toList())
        }
        return rows
    }

    private fun parseXlsx(fileName: String, bytes: ByteArray): ParsedSpreadsheet {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name.trimStart('/')] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val (sheetName, sheetPath) = resolveFirstWorksheet(entries)
        val sheetBytes = entries[sheetPath]
            ?: entries.entries.firstOrNull { it.key.startsWith("xl/worksheets/sheet") && it.key.endsWith(".xml") }?.value
            ?: return ParsedSpreadsheet(fileName, sheetName, emptyList(), emptyList())

        val grid = parseWorksheetXml(sheetBytes, sharedStrings)
            .filter { row -> row.any { it.isNotBlank() } }
        if (grid.isEmpty()) {
            return ParsedSpreadsheet(fileName, sheetName, emptyList(), emptyList())
        }

        val headerRow = grid.first()
        val maxCols = maxOf(headerRow.size, grid.maxOfOrNull { it.size } ?: 0)
        val headers = (0 until maxCols).map { idx ->
            headerRow.getOrNull(idx)?.trim()?.takeIf { it.isNotBlank() } ?: "Column ${idx + 1}"
        }
        val rows = grid.drop(1).map { row ->
            List(maxCols) { idx -> row.getOrNull(idx)?.trim().orEmpty() }
        }
        return ParsedSpreadsheet(fileName, sheetName, headers, rows)
    }

    private fun resolveFirstWorksheet(entries: Map<String, ByteArray>): Pair<String, String> {
        val wbBytes = entries["xl/workbook.xml"] ?: return "Sheet1" to "xl/worksheets/sheet1.xml"
        val relsBytes = entries["xl/_rels/workbook.xml.rels"]
        val relMap = mutableMapOf<String, String>()
        if (relsBytes != null) {
            val parser = newXmlParser(relsBytes)
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name.localName() == "Relationship") {
                    val id = parser.getAttributeValue(null, "Id")
                    val target = parser.getAttributeValue(null, "Target")
                    if (!id.isNullOrBlank() && !target.isNullOrBlank()) {
                        val normalizedTarget = if (target.startsWith("/")) target.trimStart('/') else "xl/${target.trimStart('/')}"
                        relMap[id] = normalizedTarget.replace("xl/xl/", "xl/")
                    }
                }
                event = parser.next()
            }
        }

        val parser = newXmlParser(wbBytes)
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name.localName() == "sheet") {
                val name = parser.getAttributeValue(null, "name") ?: "Sheet1"
                val rId = (0 until parser.attributeCount)
                    .firstOrNull { parser.getAttributeName(it).endsWith("id") }
                    ?.let { parser.getAttributeValue(it) }
                val path = rId?.let { relMap[it] } ?: "xl/worksheets/sheet1.xml"
                return name to path
            }
            event = parser.next()
        }
        return "Sheet1" to "xl/worksheets/sheet1.xml"
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = newXmlParser(bytes)
        var event = parser.eventType
        var inSi = false
        var inT = false
        val sb = StringBuilder()
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.localName()
                    if (tag == "si") {
                        inSi = true
                        sb.clear()
                    } else if (inSi && tag == "t") {
                        inT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inSi && inT) sb.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.localName()
                    if (tag == "t") inT = false
                    else if (tag == "si") {
                        list.add(sb.toString())
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorksheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = newXmlParser(bytes)
        var event = parser.eventType
        var currentRowCells = mutableMapOf<Int, String>()
        var currentColIdx = -1
        var currentCellType: String? = null
        var inValue = false
        var inInlineText = false
        val textBuf = StringBuilder()

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.localName()) {
                        "row" -> currentRowCells = mutableMapOf()
                        "c" -> {
                            val ref = parser.getAttributeValue(null, "r")
                            currentColIdx = if (!ref.isNullOrBlank()) colRefToIndex(ref) else (currentRowCells.keys.maxOrNull() ?: -1) + 1
                            currentCellType = parser.getAttributeValue(null, "t")
                            textBuf.clear()
                        }
                        "v" -> {
                            inValue = true
                            textBuf.clear()
                        }
                        "t" -> {
                            if (currentCellType == "inlineStr") {
                                inInlineText = true
                            }
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inValue || inInlineText) {
                        textBuf.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name.localName()) {
                        "v" -> inValue = false
                        "t" -> inInlineText = false
                        "c" -> {
                            val raw = textBuf.toString()
                            val value = when (currentCellType) {
                                "s" -> raw.trim().toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                                "b" -> if (raw.trim() == "1") "TRUE" else "FALSE"
                                else -> cleanNumericString(raw)
                            }
                            if (currentColIdx >= 0) {
                                currentRowCells[currentColIdx] = value
                            }
                            currentColIdx = -1
                            currentCellType = null
                            textBuf.clear()
                        }
                        "row" -> {
                            val maxIdx = currentRowCells.keys.maxOrNull() ?: -1
                            if (maxIdx >= 0) {
                                val rowList = (0..maxIdx).map { idx -> currentRowCells[idx].orEmpty() }
                                rows.add(rowList)
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun cleanNumericString(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.endsWith(".0") && trimmed.dropLast(2).all { it.isDigit() || it == '-' }) {
            return trimmed.dropLast(2)
        }
        return trimmed
    }

    private fun colRefToIndex(cellRef: String): Int {
        val letters = cellRef.takeWhile { it.isLetter() }.uppercase(Locale.US)
        var col = 0
        for (ch in letters) {
            col = col * 26 + (ch - 'A' + 1)
        }
        return (col - 1).coerceAtLeast(0)
    }

    private fun String.localName(): String = substringAfter(':')

    private fun newXmlParser(bytes: ByteArray): XmlPullParser {
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        return factory.newPullParser().apply {
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }
    }

    fun autoMapHeaders(headers: List<String>): Map<StudentImportField, Int?> {
        val usedIndices = mutableSetOf<Int>()
        val result = mutableMapOf<StudentImportField, Int?>()

        val synonyms: Map<StudentImportField, List<String>> = mapOf(
            StudentImportField.FULL_NAME to listOf("full name", "attendee name", "student name", "name", "delegate", "participant", "guest"),
            StudentImportField.EMAIL to listOf("email", "e-mail", "mail"),
            StudentImportField.WHATSAPP to listOf("phone", "phone number", "whatsapp", "mobile", "contact", "cell", "tel"),
            StudentImportField.ORGANIZATION to listOf("organization", "company", "org", "institution", "affiliation"),
            StudentImportField.DEPARTMENT to listOf("role / department", "department", "role", "job title", "title", "dept", "program", "faculty"),
            StudentImportField.SECTION to listOf("category / group", "category", "group", "section", "tier", "pass type", "batch"),
            StudentImportField.REGISTRATION_NUMBER to listOf("registration #", "registration", "reg no", "reg #", "badge id", "ticket #"),
            StudentImportField.SEMESTER to listOf("track", "tier", "semester", "sem", "term"),
            StudentImportField.GENDER to listOf("gender", "sex"),
            StudentImportField.AMOUNT_PAID to listOf("amount paid", "registration fee", "total amount", "fee", "amount", "paid"),
            StudentImportField.CASH_AMOUNT to listOf("cash amount", "cash"),
            StudentImportField.ONLINE_AMOUNT to listOf("online amount", "online", "card amount", "bank amount", "transfer amount"),
            StudentImportField.PAYMENT_MODE to listOf("payment mode", "mode", "method", "payment method"),
            StudentImportField.PAYMENT_DATE to listOf("payment date", "date", "paid on"),
            StudentImportField.TRANSACTION_REF to listOf("transaction ref", "trx", "ref", "receipt", "tid", "reference")
        )

        StudentImportField.entries.forEach { field ->
            val keys = synonyms[field].orEmpty()
            val match = headers.indexOfFirst { header ->
                val norm = header.trim().lowercase(Locale.US)
                val idx = headers.indexOf(header)
                idx !in usedIndices && keys.any { key -> norm == key || norm.contains(key) }
            }.takeIf { it >= 0 }
            if (match != null) usedIndices.add(match)
            result[field] = match
        }
        return result
    }

    fun validateRows(
        rows: List<List<String>>,
        mapping: Map<StudentImportField, Int?>,
        existingNormalizedNumbers: Set<String>,
        currencyCode: String = CurrencyUtils.DEFAULT_CURRENCY_CODE,
        defaultCountryCode: String = "+1",
        fieldPolicy: AttendeeFieldPolicy = AttendeeFieldPolicy(),
        isFreeEvent: Boolean = true
    ): ImportValidationReport {
        val valid = mutableListOf<ValidStudentImportRow>()
        val invalid = mutableListOf<InvalidStudentImportRow>()
        val seenInSheet = mutableSetOf<String>()
        var duplicateCount = 0

        fun cell(row: List<String>, field: StudentImportField): String {
            val idx = mapping[field] ?: return ""
            return row.getOrNull(idx)?.trim().orEmpty()
        }

        rows.forEachIndexed { zeroIdx, row ->
            val excelRowNum = zeroIdx + 2
            val errors = mutableListOf<String>()

            val fullName = cell(row, StudentImportField.FULL_NAME)
            if (fullName.isBlank()) errors.add("Missing full name")

            val email = cell(row, StudentImportField.EMAIL)
            if (fieldPolicy.email == FieldRequirement.REQUIRED && email.isBlank()) {
                errors.add("Missing required email")
            } else if (email.isNotBlank() && (!email.contains("@") || !email.contains("."))) {
                errors.add("Invalid email '$email'")
            }

            val rawWa = cell(row, StudentImportField.WHATSAPP)
            val normalizedWa = if (rawWa.isBlank()) {
                if (fieldPolicy.phone == FieldRequirement.REQUIRED) {
                    errors.add("Missing required phone number")
                }
                ""
            } else {
                PhoneNormalizer.normalize(rawWa, defaultCountryCode)
                    ?: run {
                        errors.add("Invalid phone number '$rawWa'")
                        ""
                    }
            }

            val semRaw = cell(row, StudentImportField.SEMESTER)
            val semester = Semester.fromInput(semRaw) ?: Semester.GENERAL

            val genderRaw = cell(row, StudentImportField.GENDER)
            val gender = if (genderRaw.isBlank()) {
                if (fieldPolicy.gender == FieldRequirement.REQUIRED) {
                    errors.add("Missing required gender")
                }
                Gender.UNSPECIFIED
            } else {
                Gender.fromInput(genderRaw) ?: run {
                    errors.add("Invalid gender '$genderRaw'")
                    Gender.UNSPECIFIED
                }
            }

            val org = cell(row, StudentImportField.ORGANIZATION)
            if (fieldPolicy.organization == FieldRequirement.REQUIRED && org.isBlank()) {
                errors.add("Missing required organization")
            }

            val dept = cell(row, StudentImportField.DEPARTMENT)
            if (fieldPolicy.roleOrDepartment == FieldRequirement.REQUIRED && dept.isBlank()) {
                errors.add("Missing required role/department")
            }

            val sec = cell(row, StudentImportField.SECTION)
            val regNo = cell(row, StudentImportField.REGISTRATION_NUMBER)
            if (fieldPolicy.registrationNumber == FieldRequirement.REQUIRED && regNo.isBlank()) {
                errors.add("Missing required registration number")
            }

            val cashRaw = cell(row, StudentImportField.CASH_AMOUNT)
            val onlineRaw = cell(row, StudentImportField.ONLINE_AMOUNT)
            val totalRaw = cell(row, StudentImportField.AMOUNT_PAID)
            val modeRaw = cell(row, StudentImportField.PAYMENT_MODE)

            val mode = if (modeRaw.isBlank()) {
                PaymentMode.CASH
            } else {
                PaymentMode.fromInput(modeRaw) ?: run {
                    errors.add("Invalid payment mode '$modeRaw'")
                    PaymentMode.CASH
                }
            }

            val totalPaisa = if (totalRaw.isNotBlank()) CurrencyUtils.parseAmountToMinorUnits(totalRaw, currencyCode) else null
            val cashParsed = if (cashRaw.isNotBlank()) CurrencyUtils.parseAmountToMinorUnits(cashRaw, currencyCode) else null
            val onlineParsed = if (onlineRaw.isNotBlank()) CurrencyUtils.parseAmountToMinorUnits(onlineRaw, currencyCode) else null

            if (totalRaw.isNotBlank() && totalPaisa == null) {
                errors.add("Invalid amount '$totalRaw'")
            }
            if (cashRaw.isNotBlank() && cashParsed == null) {
                errors.add("Invalid cash amount '$cashRaw'")
            }
            if (onlineRaw.isNotBlank() && onlineParsed == null) {
                errors.add("Invalid online amount '$onlineRaw'")
            }

            val resolvedTotal = totalPaisa ?: ((cashParsed ?: 0L) + (onlineParsed ?: 0L))
            if (fieldPolicy.payment == FieldRequirement.REQUIRED && !isFreeEvent && resolvedTotal <= 0L) {
                errors.add("Total paid amount must be greater than ${CurrencyUtils.formatMinorUnits(0L, currencyCode)}")
            }

            var resolvedCash = cashParsed ?: 0L
            var resolvedOnline = onlineParsed ?: 0L
            if (resolvedTotal > 0L) {
                when (mode) {
                    PaymentMode.CASH -> {
                        if (cashParsed == null) resolvedCash = resolvedTotal
                        if (onlineParsed == null) resolvedOnline = 0L
                    }
                    PaymentMode.ONLINE -> {
                        if (onlineParsed == null) resolvedOnline = resolvedTotal
                        if (cashParsed == null) resolvedCash = 0L
                    }
                    PaymentMode.CASH_ONLINE -> {
                        if (cashParsed == null || onlineParsed == null || cashParsed + onlineParsed != resolvedTotal) {
                            errors.add("Cash + Online split must equal total amount")
                        }
                    }
                }
            }

            val isDuplicate = normalizedWa.isNotBlank() &&
                (normalizedWa in existingNormalizedNumbers || normalizedWa in seenInSheet)
            if (isDuplicate) {
                duplicateCount++
                errors.add("Duplicate phone number ($normalizedWa)")
            }

            if (errors.isEmpty()) {
                if (normalizedWa.isNotBlank()) seenInSheet.add(normalizedWa)
                val payDate = normalizeExcelDateOrText(cell(row, StudentImportField.PAYMENT_DATE))
                val trxRef = cell(row, StudentImportField.TRANSACTION_REF)
                valid.add(
                    ValidStudentImportRow(
                        rowNumber = excelRowNum,
                        fullName = fullName,
                        rawWhatsapp = rawWa,
                        normalizedWhatsapp = normalizedWa,
                        department = dept,
                        section = sec,
                        semester = semester,
                        gender = gender,
                        amountPaidPaisa = resolvedTotal,
                        cashAmountPaisa = resolvedCash,
                        onlineAmountPaisa = resolvedOnline,
                        paymentMode = mode,
                        paymentDate = payDate,
                        transactionRef = trxRef,
                        email = email,
                        organization = org,
                        registrationNumber = regNo,
                        roleOrGroup = sec
                    )
                )
            } else {
                invalid.add(
                    InvalidStudentImportRow(
                        rowNumber = excelRowNum,
                        rawName = fullName.ifBlank { "(Unnamed)" },
                        rawWhatsapp = rawWa,
                        errors = errors,
                        isDuplicate = isDuplicate
                    )
                )
            }
        }

        return ImportValidationReport(
            totalRows = rows.size,
            validRows = valid,
            invalidRows = invalid,
            duplicateCount = duplicateCount
        )
    }

    private fun normalizeExcelDateOrText(raw: String): String {
        val trimmed = raw.trim()
        val serial = trimmed.toDoubleOrNull()
        if (serial != null && serial in 20000.0..80000.0) {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                set(1899, Calendar.DECEMBER, 30, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, serial.toInt())
            }
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        }
        return trimmed
    }

    fun writeImportTemplateXlsx(outputStream: OutputStream) {
        writeWorkbookXlsx(
            outputStream = outputStream,
            sheets = listOf(
                XlsxSheetData(
                    name = "Attendee_Import",
                    headers = TEMPLATE_HEADERS,
                    rows = emptyList()
                )
            )
        )
    }

    data class XlsxSheetData(
        val name: String,
        val headers: List<String>,
        val rows: List<List<String>>
    )

    fun writeWorkbookXlsx(outputStream: OutputStream, sheets: List<XlsxSheetData>) {
        val cleanSheets = sheets.ifEmpty {
            listOf(XlsxSheetData("Sheet1", emptyList(), emptyList()))
        }
        val zip = ZipOutputStream(outputStream)

        fun writeEntry(path: String, xml: String) {
            zip.putNextEntry(ZipEntry(path))
            zip.write(xml.toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()
        }

        val sheetOverrides = cleanSheets.indices.joinToString("") { idx ->
            """<Override PartName="/xl/worksheets/sheet${idx + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
        }
        writeEntry(
            "[Content_Types].xml",
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  $sheetOverrides
</Types>"""
        )

        writeEntry(
            "_rels/.rels",
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
        )

        val wbSheets = cleanSheets.mapIndexed { idx, sheet ->
            val safeName = xmlEscape(sheet.name.take(31).replace(Regex("[\\\\/*?:\\[\\]]"), "_"))
            """<sheet name="$safeName" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>"""
        }.joinToString("")

        writeEntry(
            "xl/workbook.xml",
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>$wbSheets</sheets>
</workbook>"""
        )

        val wbRels = cleanSheets.indices.joinToString("") { idx ->
            """<Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${idx + 1}.xml"/>"""
        }
        writeEntry(
            "xl/_rels/workbook.xml.rels",
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  $wbRels
</Relationships>"""
        )

        cleanSheets.forEachIndexed { idx, sheet ->
            val allRows = buildList {
                if (sheet.headers.isNotEmpty()) add(sheet.headers)
                addAll(sheet.rows)
            }
            val sb = StringBuilder()
            sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            allRows.forEachIndexed { rIdx, row ->
                val rowNum = rIdx + 1
                sb.append("""<row r="$rowNum">""")
                row.forEachIndexed { cIdx, cellVal ->
                    val ref = indexToColRef(cIdx) + rowNum
                    val escaped = xmlEscape(cellVal)
                    sb.append("""<c r="$ref" t="inlineStr"><is><t>$escaped</t></is></c>""")
                }
                sb.append("</row>")
            }
            sb.append("</sheetData></worksheet>")
            writeEntry("xl/worksheets/sheet${idx + 1}.xml", sb.toString())
        }

        zip.finish()
        zip.flush()
    }

    private fun indexToColRef(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A' + rem))
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun xmlEscape(text: String): String {
        return buildString(text.length) {
            for (ch in text) {
                when (ch) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&apos;")
                    else -> if (ch.code >= 0x20 || ch == '\t' || ch == '\n') append(ch)
                }
            }
        }
    }

    fun toBytes(sheets: List<XlsxSheetData>): ByteArray {
        val baos = ByteArrayOutputStream()
        writeWorkbookXlsx(baos, sheets)
        return baos.toByteArray()
    }
}
