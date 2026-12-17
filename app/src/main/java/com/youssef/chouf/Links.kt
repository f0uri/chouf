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
            text.contains("/reels/") ||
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
