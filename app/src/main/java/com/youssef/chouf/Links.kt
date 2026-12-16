package com.youssef.chouf

/**
 * What kind of link he pasted.
 *
 * The distinction is not cosmetic: a page video resolves to an mp4 the player can play, and a
 * reel does not, so the app says which path it took instead of failing quietly. This is only a
 * guess from the address shape; the Worker's own answer decides.
 */
enum class LinkKind { PAGE, REEL, UNKNOWN }

object Links {

    private val REEL = Regex("""facebook\.com/(?:reel|reels)/\d+""", RegexOption.IGNORE_CASE)
    private val SHARE = Regex("""facebook\.com/share/(?:v|r)/""", RegexOption.IGNORE_CASE)
    private val PAGE = Regex("""facebook\.com/(?:[^/]+/videos/|watch/\?v=)""", RegexOption.IGNORE_CASE)

    fun classify(link: String): LinkKind {
        val text = link.trim()
        if (text.isEmpty()) return LinkKind.UNKNOWN
        if (REEL.containsMatchIn(text)) return LinkKind.REEL
        // A share link is what the phone hands out and it usually points at a reel, so it is not
        // called a page link on the strength of the address alone.
        if (SHARE.containsMatchIn(text)) return LinkKind.UNKNOWN
        if (PAGE.containsMatchIn(text)) return LinkKind.PAGE
        return LinkKind.UNKNOWN
    }

    /** A Facebook address at all, which is all the app can check before the Worker answers. */
    fun looksFacebook(link: String): Boolean {
        val text = link.trim()
        return text.startsWith("http") &&
            (text.contains("facebook.com", ignoreCase = true) ||
                text.contains("fb.watch", ignoreCase = true) ||
                text.contains("fb.me", ignoreCase = true))
    }
}
