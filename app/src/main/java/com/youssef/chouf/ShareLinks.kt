package com.youssef.chouf

/**
 * What Facebook's share sheet says, and what came back on the clipboard.
 *
 * Both are the same judgement in two places, so they live in one object that can be tested
 * without a device: the labels the sheet uses for "copy link" in Arabic and English, and whether a
 * clip is a link this app can play.
 */
object ShareLinks {

    /** The labels Facebook uses on that row, as they appear on the phone he has. */
    private val COPY_LABELS = listOf(
        "نسخ الرابط",
        "نسخ رابط",
        "نسخ",
        "copy link",
        "copy",
        "copier le lien"
    )

    fun isCopyLabel(text: String?): Boolean {
        val value = text?.trim()?.lowercase() ?: return false
        if (value.isEmpty()) return false
        return COPY_LABELS.any { value == it || value.contains(it) }
    }

    /** A link this app is willing to take: the three hosts he named. */
    fun linkFromClip(text: String?): String? {
        val address = Links.extract(text ?: return null) ?: return null
        val lower = address.lowercase()
        val ok = lower.contains("facebook.com") ||
            lower.contains("fb.watch") ||
            lower.contains("fb.me") ||
            lower.contains("instagram.com")
        return if (ok) address else null
    }
}
