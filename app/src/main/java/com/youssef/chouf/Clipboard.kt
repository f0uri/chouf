package com.youssef.chouf

import android.content.ClipboardManager
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.View
import android.view.WindowManager

/**
 * Reading the clipboard from an accessibility service.
 *
 * Since Android 10 a background app gets nothing back from the clipboard, so a tiny focusable
 * window of ours is put up for a moment, the clip is read while it holds focus, and the window is
 * taken down again. It is one pixel and transparent, and it is up for well under a second - but it
 * is a trick against a system restriction, not a supported path, so it can fail.
 *
 * The clip comes back with the time it was set, so the caller can refuse a value that was already
 * there before it clicked.
 */
object Clipboard {

    data class Clip(val text: String?, val at: Long)

    fun read(context: Context, onResult: (Clip) -> Unit) {
        val manager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (manager == null || clipboard == null) {
            onResult(Clip(null, 0L))
            return
        }
        val view = View(context)
        val params = WindowManager.LayoutParams(
            1,
            1,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            // Focusable on purpose: focus is what makes the read legal.
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        val added = runCatching { manager.addView(view, params) }.isSuccess
        if (!added) {
            onResult(Clip(null, 0L))
            return
        }
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        handler.postDelayed({
            val clip = runCatching {
                val text = clipboard.primaryClip?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)?.coerceToText(context)?.toString()
                val at = clipboard.primaryClipDescription?.timestamp ?: 0L
                Clip(text, at)
            }.getOrElse { Clip(null, 0L) }
            runCatching { manager.removeView(view) }
            onResult(clip)
        }, 180L)
    }
}
