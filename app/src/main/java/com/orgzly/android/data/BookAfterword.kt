package com.orgzly.android.data

import android.util.Base64

/**
 * Stores the afterword in an Org comment before the first heading. The comment
 * keeps arbitrary text out of the heading parser and travels with the preface.
 */
internal object BookAfterword {
    private const val PREFIX = "# orgzly-afterword-v1: "

    data class Sections(val preface: String?, val afterword: String? = null)

    private val comment = Regex("^" + Regex.escape(PREFIX) + "([A-Za-z0-9+/]+=*)\r?(?:\n|$)", RegexOption.MULTILINE)

    fun split(preamble: String?): Sections {
        if (preamble == null) return Sections(null)

        for (match in comment.findAll(preamble)) {
            val record = match.groupValues[1]
            val text = try {
                Base64.decode(record, Base64.NO_WRAP).toString(Charsets.UTF_8)
            } catch (_: IllegalArgumentException) {
                continue
            }
            // Treat malformed (or noncanonical) records as ordinary preface text.
            if (text.isNotBlank() && encode(text) == record) {
                return Sections(preamble.removeRange(match.range), text)
            }
        }
        return Sections(preamble)
    }

    fun join(preface: String?, afterword: String?): String? {
        if (afterword.isNullOrBlank()) return preface

        val comment = PREFIX + encode(afterword)
        return if (preface.isNullOrEmpty()) comment else "$comment\n$preface"
    }

    private fun encode(text: String): String =
        Base64.encodeToString(text.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
}
