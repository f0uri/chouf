package com.youssef.chouf

import android.app.Application
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * The app itself, and the last thing it does before it dies.
 *
 * There is no adb on his side, so a crash that is not written down is a crash we never see. The
 * handler writes the full trace, the device and the version to a file in the app's own storage,
 * then hands the process to Android exactly as it would have done. The next launch finds the file
 * and offers it on the clipboard.
 */
class Chouf : Application() {

    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { CrashReport.write(this, thread, error) }
            previous?.uncaughtException(thread, error)
        }
    }
}

/** The trace on disk, and the one copy of it he can hand back. */
object CrashReport {

    private const val NAME = "last-crash.txt"

    private fun file(context: android.content.Context): File = File(context.filesDir, NAME)

    fun write(context: android.content.Context, thread: Thread, error: Throwable) {
        val stack = StringWriter().also { writer ->
            PrintWriter(writer).use { error.printStackTrace(it) }
        }.toString()
        val text = buildString {
            appendLine("شوف " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")")
            appendLine("الجهاز: " + Build.MANUFACTURER + " " + Build.MODEL)
            appendLine("أندرويد: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")")
            appendLine("الخيط: " + thread.name)
            appendLine(stack)
        }
        file(context).writeText(text)
    }

    fun pending(context: android.content.Context): String? {
        val f = file(context)
        if (!f.exists()) return null
        return runCatching { f.readText() }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    fun clear(context: android.content.Context) {
        runCatching { file(context).delete() }
    }
}
