package com.youssef.chouf

/**
 * Whether the window in front of us really is a share sheet.
 *
 * A text match alone is not enough: "copy" appears in plenty of places inside Facebook that have
 * nothing to do with sharing a link, and a click there would be an unasked-for tap on his account.
 * So a click needs three things at once - the copy row, a share label beside it, and a container
 * that is a dialog, a bottom sheet or a popup.
 */
object ShareSheet {

    private val SHARE_LABELS = listOf(
        "مشاركة",
        "المشاركة عبر",
        "إرسال إلى",
        "share",
        "share to",
        "share via",
        "send to",
        "partager"
    )

    private val CONTAINERS = listOf("dialog", "bottomsheet", "bottom_sheet", "popup", "sheet")

    fun isShareLabel(text: String?): Boolean {
        val value = text?.trim()?.lowercase() ?: return false
        if (value.isEmpty()) return false
        return SHARE_LABELS.any { value == it || value.contains(it) }
    }

    /**
     * [copyLabel] is the row we would tap, [windowLabels] every label in the window, and
     * [classNames] the class names of the copy row and the containers above it.
     */
    fun shouldClick(copyLabel: String?, windowLabels: List<String?>, classNames: List<String?>): Boolean {
        if (!ShareLinks.isCopyLabel(copyLabel)) return false
        val shareNearby = windowLabels.any { ShareLinks.isCopyLabel(it) == false && isShareLabel(it) }
        if (!shareNearby) return false
        return classNames.any { name ->
            val value = name?.lowercase() ?: return@any false
            CONTAINERS.any { value.contains(it) }
        }
    }
}
