package com.youssef.chouf

import androidx.compose.runtime.mutableStateOf

/**
 * The one line the layer shows after a share attempt.
 *
 * It exists because he cannot read logcat on the phone: the line names the step that was reached,
 * so the next report says which of the four failure points is real. One line, kept until he
 * dismisses it, and nothing else.
 */
object Diagnostics {

    const val NO_SHEET = "ما لقيتش لائحة المشاركة"
    const val NO_COPY = "لقيت اللائحة، ما لقيتش النسخ"
    const val NO_CLIPBOARD = "ضغطت، ما قريتش الحافظة"
    const val STALE = "الرابط ماشي جديد"
    const val NOT_ALLOWED = "الرابط ماشي مدعوم"
    const val PLAYING = "كنشغل..."

    /** Read by the layer's bar, so a new line replaces the old one as it happens. */
    val line = mutableStateOf("")

    fun set(text: String) {
        line.value = text
    }

    fun clear() {
        line.value = ""
    }
}
