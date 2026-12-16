package com.youssef.chouf

/**
 * What kind of link he pasted.
 *
 * The distinction is not cosmetic: a page video resolves to an address the player can play, and a
 * reel does not, so the app says which path it took instead of failing quietly. The reel shapes are
 * the ones the contract names: /reel/, /share/r/ and fb.watch/r.
 */
enum class LinkKind { PAGE, REEL, UNKNOWN }

object Links {

    private val PAGE = Regex("""facebook\.com/(?:[^/]+/videos/|watch/\?v=|video\.php)""", RegexOption.IGNORE_CASE)

    /** A reel, in any of the three shapes a phone hands out. */
    fun isReel(link: String): Boolean {
        val text = link.trim().lowercase()
        return text.contains("/reel/") ||
            text.contains("/share/r/") ||
            text.contains("fb.watch/r")
    }

    fun classify(link: String): LinkKind {
        val text = link.trim()
        if (text.isEmpty()) return LinkKind.UNKNOWN
        if (isReel(text)) return LinkKind.REEL
        if (PAGE.containsMatchIn(text)) return LinkKind.PAGE
        return LinkKind.UNKNOWN
    }

    /** A Facebook address at all, which is all the app can check before the page answers. */
    fun looksFacebook(link: String): Boolean {
        val text = link.trim()
        return text.startsWith("http") &&
            (text.contains("facebook.com", ignoreCase = true) ||
                text.contains("fb.watch", ignoreCase = true) ||
                text.contains("fb.me", ignoreCase = true))
    }
}
