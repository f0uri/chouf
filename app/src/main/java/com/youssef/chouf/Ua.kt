package com.youssef.chouf

/**
 * The two user agents the Facebook path uses.
 *
 * [FB] is the one the contract names: an Android browser view carrying Facebook's own app marker,
 * which is what makes Facebook answer a page with its player instead of a wall. It is used for the
 * page fetch, for playback and as the browser view's user agent, so all three look like the same
 * client to Facebook.
 *
 * [DESKTOP] is the last resort only: one request, after everything else has come back with no
 * address, for a page that answers a mobile client with nothing.
 */
object Ua {
    const val FB =
        "Mozilla/5.0 (Linux; Android 10; wv) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Version/4.0 Chrome/88.0.4324.93 Mobile Safari/537.36 " +
            "[FBAN/EMA;FBLC/ar_AR;FB_WAB/368.0.0.5.95]"

    const val DESKTOP =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/121.0.0.0 Safari/537.36"

    const val REFERER = "https://www.facebook.com/"
}
