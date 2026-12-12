package com.example.enrolsheet

/** Pulls fields out of OCR lines from the Aadhaar "Enrolment Review" screen. */
object Parser {
    val KEYS = listOf(
        "Enrolment ID", "Enrolment Date/Time", "Name", "Gender",
        "Date of Birth", "Mobile", "Document Type"
    )

    private val idRe = Regex("S\\d{3}/\\d{5}/\\d{5}")
    private val dtRe = Regex("\\d{2}/\\d{2}/\\d{4}\\s+\\d{2}:\\d{2}:\\d{2}")
    private val dobRe = Regex("\\d{2}[-/]\\d{2}[-/]\\d{4}")
    private val mobileRe = Regex("\\d{10}")

    private val labels = setOf(
        "name", "gender", "date of birth", "acknowledgement mobile",
        "mother aadhaar", "father aadhaar", "legal guardian aadhaar", "document type"
    )

    private fun isLabel(s: String) = s.trim().lowercase() in labels

    /** Lines following [label], up to [max], stopping at the next label. */
    private fun after(lines: List<String>, label: String, max: Int = 1): List<String> {
        val i = lines.indexOfFirst { it.trim().equals(label, ignoreCase = true) }
        if (i < 0) return emptyList()
        val out = mutableListOf<String>()
        var j = i + 1
        while (j < lines.size && out.size < max && !isLabel(lines[j])) {
            out.add(lines[j].trim()); j++
        }
        return out
    }

    fun parse(lines: List<String>): Map<String, String> {
        val full = lines.joinToString(" ")
        val m = LinkedHashMap<String, String>()
        m["Enrolment ID"] = idRe.find(full)?.value ?: ""
        m["Enrolment Date/Time"] = dtRe.find(full)?.value ?: ""
        m["Name"] = after(lines, "Name").firstOrNull() ?: ""
        m["Gender"] = after(lines, "Gender").firstOrNull() ?: ""
        m["Date of Birth"] = after(lines, "Date of Birth").joinToString(" ")
            .let { dobRe.find(it)?.value ?: it }
        m["Mobile"] = after(lines, "Acknowledgement Mobile").joinToString(" ")
            .let { mobileRe.find(it)?.value ?: it }
        m["Document Type"] = after(lines, "Document Type", 2).joinToString(" ")
        return m
    }
}
