package com.youssef.chouf

/**
 * What kind of link he pasted.
 *
 * The distinction is not cosmetic: a page video resolves to an address the player can play, and a
 * reel does not, so the app says which path it took instead of failing quietly. The reel shapes are
 * the ones the contract names: /reel/, /share/r/ and fb.watch/r.
 *
 * /share/v/ is the fourth. It is a real shape from the same button, and on the phone he uses it
 * only resolved once the segment was changed to `r`. What it answers is not something this file can
 * know, so the shape is recognised and the rewritten address is offered as a second attempt rather
 * than substituted: the link he pasted is always the one tried first.
 */
enum class LinkKind { PAGE, REEL, UNKNOWN }

object Links {

    private val PAGE = Regex("""facebook\.com/(?:[^/]+/videos/|watch/\?v=|video\.php)""", RegexOption.IGNORE_CASE)

    /** A reel, in any of the three shapes a phone hands out. */
    fun isReel(link: String): Boolean {
        val text = link.trim().lowercase()
        return text.contains("/reel/") ||
            text.contains("/reels/") ||
            text.contains("/share/r/") ||
            text.contains("fb.watch/r")
    }

    private val SHARE_VIDEO = Regex("""/share/v/""", RegexOption.IGNORE_CASE)

    /**
     * The same share link with the segment that resolves, or null when it is not that shape.
     *
     * Nothing else is ever rewritten: the id, the host, the query and the trailing slash stay
     * exactly as they arrived, and only the one segment changes.
     */
    fun shareToReel(link: String): String? {
        val text = link.trim()
        val match = SHARE_VIDEO.find(text) ?: return null
        return text.substring(0, match.range.first) + "/share/r/" + text.substring(match.range.last + 1)
    }

    /**
     * The addresses to try, in order.
     *
     * What he pasted always comes first: a share link may resolve as it stands, and the app does
     * not assume it knows better. The rewritten one is added only for /share/v/, and only as a
     * second attempt.
     */
    fun attempts(link: String): List<String> {
        val first = link.trim()
        val rewritten = shareToReel(first) ?: return listOf(first)
        return listOf(first, rewritten)
    }

    fun classify(link: String): LinkKind {
        val text = link.trim()
        if (text.isEmpty()) return LinkKind.UNKNOWN
        if (isReel(text) || shareToReel(text) != null) return LinkKind.REEL
        if (PAGE.containsMatchIn(text)) return LinkKind.PAGE
        return LinkKind.UNKNOWN
    }

    private val ADDRESS = Regex("""https?://[^\s<>"']+""")

    /**
     * The address inside what he pasted.
     *
     * A share from Facebook is often the address with words around it, so the field is not read
     * as if it held nothing but a URL: the first address in it is taken and the punctuation a
     * sentence puts after it is dropped.
     */
    fun extract(text: String): String? {
        val match = ADDRESS.find(text.trim()) ?: return null
        return match.value.trimEnd('.', ',', ')', ']', '»', '…', '"', '\'')
    }

    /** A Facebook address at all, which is all the app can check before the page answers. */
    fun looksFacebook(link: String): Boolean {
        val address = extract(link) ?: return false
        return address.contains("facebook.com", ignoreCase = true) ||
            address.contains("fb.watch", ignoreCase = true) ||
            address.contains("fb.me", ignoreCase = true)
    }
}
