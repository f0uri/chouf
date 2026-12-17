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

    /** The one time he is asked to teach the point, and the line that says it was cleared. */
    const val TEACH = "اضغط «نسخ الرابط» مرة واحدة"
    const val POINT_CLEARED = "تم محو النقطة المحفوظة"

    /** Read by the layer's bar, so a new line replaces the old one as it happens. */
    val line = mutableStateOf("")

    /** What the service actually received, when the row it wants is not in the tree. */
    val dump = mutableStateOf("")

    data class Sample(val text: String, val id: String?)

    fun set(text: String) {
        line.value = text
        dump.value = ""
    }

    fun setDump(text: String) {
        dump.value = text
        line.value = ""
    }

    fun clear() {
        line.value = ""
        dump.value = ""
    }

    /**
     * The short dump: how many nodes were walked, the first three labels with their ids, and
     * whether anything at all can be clicked. Three samples is enough to tell a custom-drawn sheet
     * from one whose text we simply failed to match.
     */
    fun format(
        packageName: String,
        windows: List<String>,
        count: Int,
        samples: List<Sample>,
        clickable: Boolean
    ): String {
        val out = StringBuilder()
        out.append(packageName)
        for (window in windows) {
            out.append('\n').append("نافذة: ").append(window)
        }
        out.append('\n').append("عُقد: ").append(count)
        for (sample in samples.take(3)) {
            out.append('\n').append(sample.text.take(20))
            val id = sample.id?.substringAfterLast('/')?.take(20)
            if (!id.isNullOrBlank()) out.append(" | ").append(id)
        }
        out.append('\n').append(if (clickable) "قابل للنقر: نعم" else "قابل للنقر: لا")
        return out.toString()
    }
}
