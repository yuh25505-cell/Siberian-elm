package com.baiyu.phone.data.tukey

import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 把记账明细写成一个 Excel（.xlsx）文件。列和网页版一致：日期、类型、分类、金额、账户、备注；支出金额是负数。 */
object TukeyXlsx {
    private val headers = listOf("日期", "类型", "分类", "金额", "账户", "备注")
    private val widths = listOf(20, 8, 15, 12, 20, 30)

    fun write(out: OutputStream, records: List<TukeyRecord>) {
        val fmt = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.CHINA)
        ZipOutputStream(out).use { zip ->
            entry(zip, "[Content_Types].xml", CONTENT_TYPES)
            entry(zip, "_rels/.rels", ROOT_RELS)
            entry(zip, "xl/workbook.xml", WORKBOOK)
            entry(zip, "xl/_rels/workbook.xml.rels", WORKBOOK_RELS)

            val sheet = StringBuilder()
            sheet.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sheet.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
            sheet.append("<cols>")
            widths.forEachIndexed { i, w -> sheet.append("""<col min="${i + 1}" max="${i + 1}" width="$w" customWidth="1"/>""") }
            sheet.append("</cols><sheetData>")
            sheet.append(row(1, headers.map { Cell.Text(it) }))
            records.forEachIndexed { i, r ->
                val amount = if (r.type == "expense") -r.amount else r.amount
                sheet.append(
                    row(
                        i + 2,
                        listOf(
                            Cell.Text(fmt.format(Date(r.timestamp))),
                            Cell.Text(if (r.type == "expense") "支出" else "收入"),
                            Cell.Text(r.category),
                            Cell.Num(amount),
                            Cell.Text(r.accountName),
                            Cell.Text(r.remarks)
                        )
                    )
                )
            }
            sheet.append("</sheetData></worksheet>")
            entry(zip, "xl/worksheets/sheet1.xml", sheet.toString())
        }
    }

    private sealed class Cell {
        class Text(val value: String) : Cell()
        class Num(val value: Double) : Cell()
    }

    private fun row(n: Int, cells: List<Cell>): String {
        val sb = StringBuilder("""<row r="$n">""")
        cells.forEachIndexed { i, c ->
            val ref = "${'A' + i}$n"
            when (c) {
                is Cell.Text -> sb.append("""<c r="$ref" t="inlineStr"><is><t>${escape(c.value)}</t></is></c>""")
                is Cell.Num -> sb.append("""<c r="$ref"><v>${c.value}</v></c>""")
            }
        }
        return sb.append("</row>").toString()
    }

    private fun escape(s: String): String {
        val sb = StringBuilder()
        for (ch in s) {
            when {
                ch == '&' -> sb.append("&amp;")
                ch == '<' -> sb.append("&lt;")
                ch == '>' -> sb.append("&gt;")
                ch == '"' -> sb.append("&quot;")
                ch.code < 0x20 && ch != '\n' && ch != '\r' && ch != '\t' -> Unit
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun entry(zip: ZipOutputStream, name: String, text: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(text.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private const val CONTENT_TYPES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>"""

    private const val ROOT_RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""

    private const val WORKBOOK = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="账单明细" sheetId="1" r:id="rId1"/></sheets></workbook>"""

    private const val WORKBOOK_RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>"""
}
