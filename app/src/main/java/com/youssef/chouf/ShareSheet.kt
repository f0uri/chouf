package com.youssef.chouf

/**
 * Whether the window in front of us is the share sheet, and how sure we are about the row.
 *
 * Two gates, both taken from the stricter automation in nada. The first is a phase gate: nothing
 * is clicked until a share sheet is actually on the screen - either the system's own resolver
 * window, or a dialog inside the app that carries a share label. The second is exactness: a row
 * scores 100 for its exact label or 90 for its resource id, and anything weaker scores nothing at
 * all, so a row that merely contains "copy" is never tapped.
 */
object ShareSheet {

    const val SCORE_EXACT_LABEL = 100
    const val SCORE_RESOURCE_ID = 90
    const val THRESHOLD = 90

    private val COPY_LABELS = listOf(
        "نسخ الرابط",
        "نسخ رابط",
        "copy link",
        "copier le lien"
    )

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

    /**
     * The heading Facebook Lite's own sheet carries, «مشاركة في» on his phone.
     *
     * That sheet is not the Android resolver - it is a bottom sheet inside com.facebook.lite - so
     * the resolver package is not the signal. This heading is: it only appears on that sheet.
     */
    private val SHEET_HEADINGS = listOf(
        "مشاركة في",
        "مشاركة عبر",
        "share to",
        "share via",
        "share in",
        "partager sur"
    )

    fun isSheetHeading(text: String?): Boolean {
        val value = text?.trim()?.lowercase() ?: return false
        if (value.isEmpty()) return false
        return SHEET_HEADINGS.any { value == it || value.contains(it) }
    }

    /** The system share sheet's own packages, which only count once Share has been tapped. */
    val SHEET_PACKAGES = setOf(
        "com.android.intentresolver",
        "com.google.android.intentresolver"
    )

    fun isShareLabel(text: String?): Boolean {
        val value = text?.trim()?.lowercase() ?: return false
        if (value.isEmpty()) return false
        return SHARE_LABELS.any { value == it || value.contains(it) }
    }

    /** 100 for the exact label, 90 for the copy row's resource id, 0 for anything weaker. */
    fun score(label: String?, viewId: String?): Int {
        val text = label?.trim()?.lowercase()
        if (text != null && COPY_LABELS.any { text == it }) return SCORE_EXACT_LABEL
        val id = viewId?.lowercase().orEmpty()
        if (id.isNotEmpty() && (id.contains("copy_link") || id.endsWith("/copy") || id.endsWith(":id/copy"))) {
            return SCORE_RESOURCE_ID
        }
        return 0
    }

    /**
     * [sheetOnScreen] is true for the system resolver window, [shareLabelSeen] for a share label
     * already seen in this app, [dialogContainer] when the row sits inside a dialog or sheet.
     */
    fun shouldClick(
        score: Int,
        sheetOnScreen: Boolean,
        sheetHeadingSeen: Boolean,
        shareLabelSeen: Boolean,
        dialogContainer: Boolean
    ): Boolean {
        if (score < THRESHOLD) return false
        // The system resolver, Facebook Lite's own sheet heading, or a share label with the row
        // inside a dialog. The copy row alone is never enough.
        return sheetOnScreen || sheetHeadingSeen || (shareLabelSeen && dialogContainer)
    }

    fun isContainer(className: String?): Boolean {
        val value = className?.lowercase() ?: return false
        return CONTAINERS.any { value.contains(it) }
    }
}
