package com.youssef.chouf

import android.content.Context
import android.os.Build

/**
 * What the app actually did, in one block of text he can copy.
 *
 * There is no adb on his side, so the app has to be the instrument: every step of the path that
 * takes a link to a playing video records its measured time, and every failure records the code and
 * the message the player gave, verbatim. Nothing here is inferred.
 */
object Diag {

    private val steps = LinkedHashMap<String, Long>()
    private var startedAt = 0L

    var url: String = ""
    var status: Int = 0
    var contentType: String = ""
    var errorCode: String = ""
    var errorMessage: String = ""
    var decoder: String = ""

    fun start() {
        steps.clear()
        startedAt = System.currentTimeMillis()
        url = ""
        status = 0
        contentType = ""
        errorCode = ""
        errorMessage = ""
        decoder = ""
    }

    /** Records how long after the start this step finished, in milliseconds. */
    fun step(name: String) {
        if (startedAt == 0L) startedAt = System.currentTimeMillis()
        steps[name] = System.currentTimeMillis() - startedAt
    }

    fun error(code: String, message: String) {
        errorCode = code
        errorMessage = message
    }

    /** The block the copy action puts on the clipboard. */
    fun text(context: Context): String {
        val builder = StringBuilder()
        builder.appendLine("شوف " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")")
        builder.appendLine("الجهاز: " + Build.MANUFACTURER + " " + Build.MODEL)
        builder.appendLine("أندرويد: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")")
        builder.appendLine("الرابط: " + url.ifBlank { "لا شيء" })
        builder.appendLine("HTTP: " + (if (status == 0) "لا استجابة" else status.toString()) +
            (if (contentType.isBlank()) "" else " " + contentType))
        if (steps.isNotEmpty()) {
            builder.appendLine("الأوقات (مللي ثانية):")
            steps.forEach { (name, ms) -> builder.appendLine("  " + name + ": " + ms) }
        }
        if (decoder.isNotBlank()) builder.appendLine("الترميز: " + decoder)
        if (errorCode.isNotBlank() || errorMessage.isNotBlank()) {
            builder.appendLine("خطأ المشغّل: " + errorCode)
            builder.appendLine(errorMessage)
        }
        return builder.toString().trimEnd()
    }
}
