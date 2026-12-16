package com.youssef.chouf

import android.content.Context
import android.content.Intent

/** The two ways a link can end: our own player, or the page itself in a browser view. */
object Play {

    fun player(context: Context, stream: String, title: String, link: String = "") {
        val intent = Intent(context, PlayerActivity::class.java)
            .putExtra(PlayerActivity.EXTRA_URL, stream)
            .putExtra(PlayerActivity.EXTRA_TITLE, title)
            .putExtra(PlayerActivity.EXTRA_LINK, link)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /**
     * The fallback, and the only path a reel has: the page plays itself inside a browser view, so
     * nothing has to be extracted. It is offered, never opened on its own.
     */
    fun browser(context: Context, link: String) {
        val intent = Intent(context, BrowserActivity::class.java)
            .putExtra(BrowserActivity.EXTRA_URL, link)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
