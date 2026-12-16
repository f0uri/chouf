package com.youssef.chouf

import android.content.ClipboardManager
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.View
import android.view.WindowManager

/**
 * Reading the clipboard from an accessibility service, and refusing a stale value.
 *
 * Since Android 10 a background app gets nothing back from the clipboard, so a one-pixel focusable
 * window of ours is put up, the clip is read while it holds focus, and the window comes down. The
 * clip is only accepted when the system says it was set at or after the moment we tapped: whatever
 * was already on the clipboard is not the link he shared, and playing it would be a wrong video
 * rather than a failed one. There is a five second bound, and then the answer is "stale".
 */
object Clipboard {

    const val TIMEOUT_MS = 5_000L
    private const val POLL_MS = 150L

    sealed class Result {
        data class Fresh(val text: String) : Result()
        object Stale : Result()
        object Unavailable : Result()
    }

    fun isFresh(clipAt: Long, stamp: Long): Boolean = clipAt > 0L && clipAt >= stamp

    /** Polls until a clip newer than [stamp] appears, or gives up. */
    fun readUntilFresh(context: Context, stamp: Long, onResult: (Result) -> Unit) {
        val manager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (manager == null || clipboard == null) {
            onResult(Result.Unavailable)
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
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        if (!runCatching { manager.addView(view, params) }.isSuccess) {
            onResult(Result.Unavailable)
            return
        }
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val deadline = System.currentTimeMillis() + TIMEOUT_MS
        val poll = object : Runnable {
            override fun run() {
                val text = runCatching {
                    clipboard.primaryClip?.takeIf { it.itemCount > 0 }
                        ?.getItemAt(0)?.coerceToText(context)?.toString()
                }.getOrNull()
                val at = runCatching { clipboard.primaryClipDescription?.timestamp ?: 0L }.getOrDefault(0L)
                if (text != null && isFresh(at, stamp)) {
                    runCatching { manager.removeView(view) }
                    onResult(Result.Fresh(text))
                } else if (System.currentTimeMillis() >= deadline) {
                    runCatching { manager.removeView(view) }
                    onResult(Result.Stale)
                } else {
                    handler.postDelayed(this, POLL_MS)
                }
            }
        }
        handler.postDelayed(poll, POLL_MS)
    }
}
