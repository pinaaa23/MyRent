package com.myrent.app.ui.report

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Low-Level OpenXML XLSX Writer murni menggunakan java.util.zip (ZipOutputStream)
 * Mendukung Multi-Sheet, Freeze Panes, Autofilter, & Sanitasi Karakter Khusus XML
 */
class XlsxWriter {

    data class SheetData(
        val name: String,
        val rows: List<List<String>>,
        val enableFreezeHeader: Boolean = true,
        val autoFilterRef: String? = null // cth "A1:N1"
    )

    private val sheets = mutableListOf<SheetData>()

    fun addSheet(name: String, rows: List<List<String>>, enableFreezeHeader: Boolean = true, autoFilterRef: String? = null) {
        val safeName = name.replace(Regex("[\\\\/*?:|\"<>]"), "").take(31).ifEmpty { "Sheet${sheets.size + 1}" }
        sheets.add(SheetData(safeName, rows, enableFreezeHeader, autoFilterRef))
    }

    fun buildXlsxBytes(): ByteArray {
        require(sheets.isNotEmpty()) { "Minimal 1 sheet harus ditambahkan." }

        val baos = ByteArrayOutputStream()
        val zos = ZipOutputStream(baos)

        fun addZipEntry(path: String, content: String) {
            val entry = ZipEntry(path)
            zos.putNextEntry(entry)
            zos.write(content.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }

        // 1. [Content_Types].xml
        val sheetOverrides = sheets.mapIndexed { idx, _ ->
            """<Override PartName="/xl/worksheets/sheet${idx + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
        }.joinToString("\n")

        addZipEntry(
            "[Content_Types].xml",
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                <Default Extension="xml" ContentType="application/xml"/>
                <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                $sheetOverrides
                <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
            </Types>""".trimIndent()
        )

        // 2. _rels/.rels
        addZipEntry(
            "_rels/.rels",
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
            </Relationships>""".trimIndent()
        )

        // 3. xl/_rels/workbook.xml.rels
        val workbookRels = sheets.mapIndexed { idx, _ ->
            """<Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${idx + 1}.xml"/>"""
        }.toMutableList()
        val stylesRelId = "rId${sheets.size + 1}"
        workbookRels.add("""<Relationship Id="$stylesRelId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")

        addZipEntry(
            "xl/_rels/workbook.xml.rels",
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                ${workbookRels.joinToString("\n")}
            </Relationships>""".trimIndent()
        )

        // 4. xl/workbook.xml
        val sheetTags = sheets.mapIndexed { idx, sheet ->
            """<sheet name="${escapeXml(sheet.name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>"""
        }.joinToString("\n")

        addZipEntry(
            "xl/workbook.xml",
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                <sheets>
                    $sheetTags
                </sheets>
            </workbook>""".trimIndent()
        )

        // 5. xl/styles.xml (Style 0 = Normal, Style 1 = Header Bold)
        addZipEntry(
            "xl/styles.xml",
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                <fonts count="2">
                    <font><sz val="11"/><name val="Calibri"/></font>
                    <font><b/><sz val="11"/><name val="Calibri"/></font>
                </fonts>
                <fills count="2">
                    <fill><patternFill patternType="none"/></fill>
                    <fill><patternFill patternType="solid"><fgColor rgb="FFE0E0E0"/><bgColor indexed="64"/></patternFill></fill>
                </fills>
                <borders count="1"><border/></borders>
                <cellStyleXfs count="1"><xf borderId="0" fillId="0" fontId="0"/></cellStyleXfs>
                <cellXfs count="2">
                    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                    <xf numFmtId="0" fontId="1" fillId="1" borderId="0" xfId="0"/>
                </cellXfs>
            </styleSheet>""".trimIndent()
        )

        // 6. xl/worksheets/sheetN.xml
        sheets.forEachIndexed { sheetIdx, sheet ->
            val sheetXml = buildSheetXml(sheet)
            addZipEntry("xl/worksheets/sheet${sheetIdx + 1}.xml", sheetXml)
        }

        zos.flush()
        zos.close()

        return baos.toByteArray()
    }

    private fun buildSheetXml(sheet: SheetData): String {
        val rowsXml = StringBuilder()

        sheet.rows.forEachIndexed { rIdx, rowCells ->
            val rowNum = rIdx + 1
            rowsXml.append("""<row r="$rowNum">""")
            rowCells.forEachIndexed { cIdx, cellValue ->
                val colName = getColName(cIdx)
                val isHeader = (rIdx == 0 && sheet.enableFreezeHeader)
                val sAttr = if (isHeader) " s=\"1\"" else ""
                val sanitized = sanitizeText(cellValue)
                val escaped = escapeXml(sanitized)
                rowsXml.append("""<c r="$colName$rowNum" t="inlineStr"$sAttr><is><t xml:space="preserve">$escaped</t></is></c>""")
            }
            rowsXml.append("</row>\n")
        }

        val freezeXml = if (sheet.enableFreezeHeader && sheet.rows.isNotEmpty()) {
            """<sheetViews><sheetView tabSelected="1" workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>"""
        } else ""

        val autoFilterXml = if (sheet.autoFilterRef != null) {
            """<autoFilter ref="${sheet.autoFilterRef}"/>"""
        } else ""

        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
            $freezeXml
            <sheetData>
                $rowsXml
            </sheetData>
            $autoFilterXml
        </worksheet>""".trimIndent()
    }

    companion object {
        fun getColName(colIdx: Int): String {
            var n = colIdx
            val sb = StringBuilder()
            while (n >= 0) {
                sb.insert(0, ('A'.code + (n % 26)).toChar())
                n = (n / 26) - 1
            }
            return sb.toString()
        }

        fun sanitizeText(text: String): String {
            if (text.isEmpty()) return ""
            val sb = StringBuilder()
            for (ch in text) {
                val code = ch.code
                if (code == 0x09 || code == 0x0A || code == 0x0D || (code >= 0x20 && code <= 0xD7FF) || (code >= 0xE000 && code <= 0xFFFD)) {
                    sb.append(ch)
                }
            }
            return sb.toString()
        }

        fun escapeXml(str: String): String {
            return str.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;")
        }
    }
}
