package com.youssef.chouf

/**
 * One reel page, read as a desktop browser reads it.
 *
 * A mobile user agent gets a redirect with nothing in it; a desktop one gets the page with
 * browser_native_hd_url and browser_native_sd_url in it, both signed and both on fbcdn. That is
 * the whole reason this path exists, and it is why the app asks as Chrome on a desktop for this
 * one request while everything else keeps its own agent.
 *
 * The media URLs are signed and expire in one to four days, so a reel is resolved fresh every
 * time and the address is never cached.
 */
object Reels {

    const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/121.0.0.0 Safari/537.36"

    data class Reel(
        val id: String,
        val hd: String,
        val sd: String,
        /** Seconds since the epoch, from the address's own oe=, or 0 when it carries none. */
        val expiresAt: Long
    ) {
        /** The address to play first, and the one to fall back to. */
        fun addresses(): List<String> = listOf(hd, sd).filter { it.isNotBlank() }.distinct()
    }

    fun reelUrl(id: String): String = "https://www.facebook.com/reel/$id/"

    /** The id inside a link he pasted, in any of the shapes a phone hands out. */
    fun idFromLink(link: String?): String? {
        val text = link?.trim() ?: return null
        val patterns = listOf(
            Regex("""facebook\.com/reel/(\d{8,})""", RegexOption.IGNORE_CASE),
            Regex("""facebook\.com/reels/(\d{8,})""", RegexOption.IGNORE_CASE),
            Regex("""facebook\.com/[^/\s]+/videos/(\d{8,})""", RegexOption.IGNORE_CASE),
            Regex("""facebook\.com/videos/(\d{8,})""", RegexOption.IGNORE_CASE),
            Regex("""facebook\.com/watch/?\?v=(\d{8,})""", RegexOption.IGNORE_CASE),
            Regex("""[?&]v=(\d{8,})""")
        )
        for (pattern in patterns) {
            pattern.find(text)?.let { return it.groupValues[1] }
        }
        return null
    }

    /**
     * The reels a page carries, read with the client the page answers.
     *
     * This is the one request in the app that asks as a desktop browser: a mobile client is sent
     * away with nothing, and the same page read as Chrome carries every address in it. Blocking;
     * call it off the main thread.
     */
    fun fetch(id: String): List<Reel> {
        if (id.isBlank()) return emptyList()
        val request = okhttp3.Request.Builder()
            .url(reelUrl(id))
            .header("User-Agent", Ua.DESKTOP)
            .header(
                "Accept",
                "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8"
            )
            .header("Sec-Fetch-Site", "none")
            .header("Sec-Fetch-Mode", "navigate")
            .header("Accept-Language", "en-US,en;q=0.9")
            .build()
        return runCatching {
            Http.media.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                window(response.body?.string())
            }
        }.getOrDefault(emptyList())
    }

    /** The reel in a page, or null when the page carries no media address. */
    fun parse(html: String?, fallbackId: String = ""): Reel? {
        if (html.isNullOrBlank()) return null
        val normal = html.replace("\\/", "/")
        val hd = value(normal, "browser_native_hd_url").orEmpty()
        val sd = value(normal, "browser_native_sd_url").orEmpty()
        if (hd.isBlank() && sd.isBlank()) return null
        val id = Regex(""""video_id"\s*:\s*"(\d{8,})"""").find(normal)?.groupValues?.get(1)
            ?: fallbackId
        return Reel(id = id, hd = hd, sd = sd, expiresAt = expiry(hd.ifBlank { sd }))
    }

    /**
     * Every reel in a page, in the page's own order.
     *
     * A page carries one reel when it carries none of its neighbours, and up to six when it does.
     * Each one's id is in its own dash manifest address (dash_mpd_debug.mpd?v=<id>), which sits
     * directly before that reel's standard and high addresses, so pairing each address with the
     * manifest just before it gives the ids without guessing.
     */
    fun window(html: String?): List<Reel> {
        if (html.isNullOrBlank()) return emptyList()
        val page = html.replace("\\/", "/")
        val found = LinkedHashMap<String, Reel>()
        for (match in Regex(""""browser_native_sd_url"\s*:\s*"([^"]+)"""").findAll(page)) {
            val back = page.substring(maxOf(0, match.range.first - 4_000), match.range.first)
            val id = Regex("""dash_mpd_debug\.mpd\?v=(\d{8,})""").findAll(back).lastOrNull()
                ?.groupValues?.get(1) ?: continue
            if (found.containsKey(id)) continue
            val sd = unescape(match.groupValues[1])
            val hd = Regex(""""browser_native_hd_url"\s*:\s*"([^"]+)"""")
                .find(page.substring(match.range.first, minOf(page.length, match.range.last + 3_000)))
                ?.groupValues?.get(1)?.let { unescape(it) }.orEmpty()
            found[id] = Reel(id = id, hd = hd, sd = sd, expiresAt = expiry(hd.ifBlank { sd }))
        }
        return found.values.toList()
    }

    /** The oe= field in a signed address, in seconds since the epoch. */
    fun expiry(url: String): Long {
        val raw = Regex("""[?&]oe=([0-9A-Fa-f]+)""").find(url)?.groupValues?.get(1) ?: return 0L
        return raw.toLongOrNull(16) ?: 0L
    }

    /** True when the address is still good with a margin of an hour. */
    fun isFresh(reel: Reel, nowSeconds: Long): Boolean =
        reel.expiresAt == 0L || reel.expiresAt - nowSeconds > 3_600L

    private fun value(html: String, key: String): String? {
        val match = Regex("\"" + key + "\"\\s*:\\s*\"([^\"]+)\"").find(html) ?: return null
        return unescape(match.groupValues[1])
    }

    /** A JSON-escaped address as the browser would fetch it. */
    internal fun unescape(raw: String): String = raw
        .replace("\\u0025", "%")
        .replace("\\u003D", "=")
        .replace("\\u0026", "&")
        .replace("\\u003F", "?")
        .replace("&amp;", "&")
}
