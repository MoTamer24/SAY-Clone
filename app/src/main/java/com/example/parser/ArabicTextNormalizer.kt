package com.example.parser

object ArabicTextNormalizer {
    private val whitespaceRegex = Regex("[\\u00A0\\u200E\\u200F\\u202A-\\u202E\\s]+")

    /**
     * Normalizes Eastern Arabic digits (٠-٩), Extended Arabic-Indic digits (۰-۹),
     * Arabic decimal separators (٫), and thousands separators (٬) into standard Western equivalents.
     */
    fun normalize(input: String): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val mapped = when (ch) {
                in '\u0660'..'\u0669' -> ('0' + (ch - '\u0660'))
                in '\u06F0'..'\u06F9' -> ('0' + (ch - '\u06F0'))
                '\u066B' -> '.' // Arabic decimal separator ٫
                '\u066C' -> ',' // Arabic thousands separator ٬
                '\u060C' -> ',' // Arabic comma ،
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString().replace(whitespaceRegex, " ").trim()
    }
}
