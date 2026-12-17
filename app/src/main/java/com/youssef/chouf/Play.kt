package com.youssef.chouf

import android.content.Context
import android.content.Intent

/** The two ways a link can end: our own player, or the page itself in a browser view. */
object Play {

    /**
     * The data-saving host, tried first.
     *
     * Facebook serves the same file from a host whose leading "video-" is "z-m-video-". Carriers
     * that bundle Facebook zero-rate that host, so when it plays it costs him nothing. It is not
     * a claim: the player falls straight back to the address the Worker gave.
     */
    fun candidates(stream: String, alt: String = ""): List<String> {
        val out = ArrayList<String>(2)
        out.add(stream)
        if (alt.isNotBlank()) out.add(alt)
        return out.distinct()
    }

    /**
     * Opens the player on a link and lets the player do the work.
     *
     * This is the whole point: the tap costs a screen, not a network round trip. The player shows
     * its own loading state and starts playing the moment it has an address.
     */
    fun openLink(context: Context, link: String, title: String = "") {
        val intent = Intent(context, PlayerActivity::class.java)
            .putStringArrayListExtra(PlayerActivity.EXTRA_URLS, ArrayList())
            .putExtra(PlayerActivity.EXTRA_LINK, link)
            .putExtra(PlayerActivity.EXTRA_TITLE, title)
            .putExtra(PlayerActivity.EXTRA_ID, ReelRoute.idFor(link).orEmpty())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun player(
        context: Context,
        stream: String,
        title: String,
        link: String = "",
        alt: String = "",
        high: String = ""
    ) {
        Settings.setLastStream(context, stream, alt)
        val intent = Intent(context, PlayerActivity::class.java)
            .putStringArrayListExtra(PlayerActivity.EXTRA_URLS, ArrayList(candidates(stream, alt)))
            .putExtra(PlayerActivity.EXTRA_TITLE, title)
            .putExtra(PlayerActivity.EXTRA_LINK, link)
            .putExtra(PlayerActivity.EXTRA_HIGH, high)
            .putExtra(PlayerActivity.EXTRA_ID, ReelRoute.idFor(link).orEmpty())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /**
     * The fallback, and the path a reel has: the page plays itself inside a browser view, so
     * nothing has to be extracted. A reel is embedded through Facebook's own player and the
     * address it mounts is handed to our player when it appears.
     */
    /** A picture the page carried, shown in the same place the player would have opened. */
    fun photo(context: Context, image: String, link: String) {
        val intent = Intent(context, PhotoActivity::class.java)
            .putExtra(PhotoActivity.EXTRA_IMAGE, image)
            .putExtra(PhotoActivity.EXTRA_LINK, link)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun browser(context: Context, link: String, reel: Boolean = false) {
        val intent = Intent(context, BrowserActivity::class.java)
            .putExtra(BrowserActivity.EXTRA_URL, link)
            .putExtra(BrowserActivity.EXTRA_EMBED, reel)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
