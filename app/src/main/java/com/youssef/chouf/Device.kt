package com.youssef.chouf

import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * The device's own resolution: fetch the public page as Facebook's own client would, read the
 * media address out of it.
 *
 * This is the main path and it needs no server. Every request stays on www.facebook.com,
 * m.facebook.com or an fbcdn host, because his plan zero-rates Facebook and resets anything else;
 * that is why a redirect onto web.facebook.com (the host Facebook hands a browser view) is
 * rewritten onto www before it is followed, and why redirects are followed by hand.
 *
 * The three headers, the key order, the unescaping, the retries and the last desktop request are
 * the contract taken from سراج's own client, not this app's invention.
 */
object Device {

    private const val WWW = "https://www.facebook.com"
    private const val MAX_MS = 20_000L
    private const val SLEEP_MS = 600L

    /** Attempt 1: connect 6s, read 9s, call 11s. Attempts 2 and 3: 8s, 14s, 18s. */
    private val fast = client(6, 9, 11)
    private val slow = client(8, 14, 18)

    private fun client(connect: Long, read: Long, call: Long): OkHttpClient =
        OkHttpClient.Builder()
            // The same pool the media source uses: a retry or a second request to the same host
            // keeps the socket and the TLS session it already paid for.
            .connectionPool(Http.pool)
            .connectTimeout(connect, TimeUnit.SECONDS)
            .readTimeout(read, TimeUnit.SECONDS)
            .callTimeout(call, TimeUnit.SECONDS)
            // Followed by hand, so every hop stays on the hosts his plan carries.
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

    /** The page's own picture, in the two orders a page writes that tag. */
    private val OG_IMAGE = listOf(
        Regex("<meta[^>]+property=[\"']og:image[\"'][^>]+content=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE),
        Regex("<meta[^>]+content=[\"']([^\"']+)[\"'][^>]+property=[\"']og:image[\"']", RegexOption.IGNORE_CASE)
    )

    /**
     * The keys, in the order this app wants them: the highest quality first.
     *
     * The high-quality address can be vp9 or av1, which Android will not always decode, so it is
     * never trusted on its own: [alternative] keeps the standard address beside it and the player
     * falls to it silently when the first one does not start.
     */
    private val KEYS = listOf(
        "browser_native_hd_url",
        "playable_url_quality_hd",
        "browser_native_sd_url",
        "playable_url",
        "playable_url_sd",
        "playable_url_dash",
        "sd_src_no_ratelimit",
        "hd_src_no_ratelimit",
        "sd_src",
        "hd_src",
        "hls_playlist_url",
        "video_hls_playlist_url",
        "playlist_url",
        "manifest_url"
    )

    /** The standard-quality addresses, kept as the fallback under the chosen one. */
    private val SD_KEYS = listOf(
        "browser_native_sd_url",
        "playable_url",
        "playable_url_sd",
        "sd_src_no_ratelimit",
        "sd_src"
    )

    /** The media address inside a DASH manifest string, when the page carries one. */
    private val BASE_URL = Regex("<BaseURL>([^<]+)</BaseURL>", RegexOption.IGNORE_CASE)

    /** What the fallback scan keeps: an address that can carry media, not any URL on the page. */
    private val MEDIA = listOf(".mp4", ".m3u8", ".mpd", "fbcdn.net/o1/v/", "fbsbx.com/o1/v/")

    /**
     * The media address in a page, or null.
     *
     * The page is normalised before anything is searched - the escapes decoded once - then the
     * keys are tried in order, then the value is unescaped again, and only then does the plain
     * scan over the page run.
     */
    fun parse(html: String?): String? {
        if (html.isNullOrBlank()) return null
        val normal = normalizeHtml(html)
        for (key in KEYS) {
            val match = Regex("\"" + key + "\"\\s*:\\s*\"([^\"]+)\"").find(normal) ?: continue
            val value = unescape(match.groupValues[1])
            if (value.startsWith("http")) return value
        }
        // A manifest string carries its own address rather than being one.
        Regex("\"dash_manifest_xml_string\"\\s*:\\s*\"([^\"]+)\"").find(normal)?.let { match ->
            val manifest = unescape(match.groupValues[1]).replace("\\u003C", "<").replace("\\u003E", ">")
            BASE_URL.find(manifest)?.groupValues?.get(1)?.let { address ->
                val clean = address.replace("&amp;", "&")
                if (clean.startsWith("http")) return clean
            }
        }
        return scan(normal).firstOrNull()
    }

    /**
     * The standard address that goes under [chosen], or "".
     *
     * This is what makes the high-quality preference safe: if the hd address is a codec the phone
     * cannot decode, the player has somewhere to go that is not a failure screen.
     */
    fun alternative(html: String?, chosen: String): String {
        if (html.isNullOrBlank()) return ""
        val normal = normalizeHtml(html)
        for (key in SD_KEYS) {
            val match = Regex("\"" + key + "\"\\s*:\\s*\"([^\"]+)\"").find(normal) ?: continue
            val value = unescape(match.groupValues[1])
            if (value.startsWith("http") && value != chosen) return value
        }
        return ""
    }

    /** Every media-looking address on the page, in the order it appears. */
    fun scan(html: String?): List<String> {
        if (html.isNullOrBlank()) return emptyList()
        val found = LinkedHashSet<String>()
        for (match in Regex("https?://[^\"'\\\\\\s<>]+").findAll(html)) {
            val url = match.value
            if (MEDIA.any { url.contains(it) }) found.add(url)
        }
        return found.toList()
    }

    /**
     * The data-saving twin, when the address is one Facebook serves that way.
     *
     * Carriers that bundle Facebook zero-rate the z-m- host, so it is tried before the original
     * and the original is kept: this is an attempt, never a claim.
     */
    fun dataSaving(url: String): String? =
        if (url.startsWith("https://video")) {
            url.replaceFirst("https://video", "https://z-m-video")
        } else {
            null
        }

    /** The address rewritten onto the two hosts his plan carries. */
    fun normalize(link: String): String {
        val trimmed = link.trim()
        val uri = runCatching { java.net.URI(trimmed) }.getOrNull() ?: return trimmed
        val host = uri.host?.lowercase() ?: return trimmed
        val fixed = when (host) {
            "web.facebook.com" -> "www.facebook.com"
            "mbasic.facebook.com", "mobile.facebook.com" -> "m.facebook.com"
            else -> return trimmed
        }
        return "https://" + fixed + uri.rawPath.orEmpty() + (uri.rawQuery?.let { "?" + it }.orEmpty())
    }

    /**
     * The link resolved on the device, or a refusal that says which step did not answer.
     *
     * Three attempts, then one last request as a desktop browser when the link is not a reel. A
     * connection that fails, or a page that answers with an error, ends it: there is no silent
     * substitute for a page Facebook refused to serve.
     */
    fun resolve(link: String): WorkerAnswer {
        val target = normalize(link)
        val reel = Links.isReel(target)
        val started = System.currentTimeMillis()
        var previousLength: Int? = null
        var lastUrl = target

        var lastPage: String? = null
        for (attempt in 1..3) {
            val url = if (attempt == 3 && lastUrl != target) lastUrl else target
            val page = fetch(url, attempt) ?: run {
                Timing.refused("network", System.currentTimeMillis() - started)
                return failure(target, reached = false)
            }
            lastUrl = page.finalUrl
            lastPage = page.body
            Timing.page(page.responseMs, page.readMs)
            parse(page.body)?.let {
                Timing.chosen(System.currentTimeMillis() - started)
                return answer(it, alternative(page.body, it))
            }

            if (attempt == 3) break
            if (System.currentTimeMillis() - started >= MAX_MS) break
            // Nothing found and the same page again: asking a third time changes nothing.
            if (previousLength != null && previousLength == page.body.length) break
            previousLength = page.body.length
            runCatching { Thread.sleep(SLEEP_MS) }
        }

        // No video. The page may still carry the photo he meant, which is a different answer
        // from "nothing here" and is shown as a picture rather than refused.
        photo(lastPage)?.let { return picture(it) }

        if (!reel) {
            val desktop = fetchDesktop(target)
            if (desktop != null) {
                parse(desktop)?.let { return answer(it, alternative(desktop, it)) }
                photo(desktop)?.let { return picture(it) }
            }
        }
        Timing.refused(if (reel) "reel" else "no address", System.currentTimeMillis() - started)
        return failure(target, reached = true)
    }

    /** The picture the page says it is, when it is one. */
    fun photo(html: String?): String? {
        if (html.isNullOrBlank()) return null
        val normal = normalizeHtml(html)
        for (pattern in OG_IMAGE) {
            val match = pattern.find(normal) ?: continue
            // A picture address is written in HTML, not in JSON, so its ampersand is an entity.
            val value = unescape(match.groupValues[1]).replace("&amp;", "&")
            if (value.startsWith("http")) return value
        }
        return null
    }

    private fun picture(url: String): WorkerAnswer {
        Timing.chosen(0L)
        return WorkerAnswer(ok = true, kind = "photo", image = url)
    }

    private fun failure(target: String, reached: Boolean): WorkerAnswer = WorkerAnswer(
        ok = false,
        reason = when {
            !reached -> "network"
            Links.isReel(target) -> "reel"
            else -> "unresolved"
        },
        detail = if (reached) "لا يوجد عنوان فيديو في الصفحة" else "تعذّر الوصول إلى فيسبوك من هذه الشبكة"
    )

    private fun answer(url: String, alt: String = ""): WorkerAnswer =
        WorkerAnswer(ok = true, stream = url, kind = "page", title = "", expires = null, alt = alt)

    private class Page(val body: String, val finalUrl: String, val responseMs: Long, val readMs: Long)

    /**
     * One page, three headers, redirects followed by hand.
     *
     * No cookies and no Referer: the request is what a stranger's browser sends, and nothing of
     * his account travels with it.
     */
    private fun fetch(start: String, attempt: Int, ua: String = Ua.FB): Page? {
        val client = if (attempt == 1) fast else slow
        val visited = HashSet<String>()
        var current = normalize(start)
        for (hop in 0 until 4) {
            if (!visited.add(current)) return null
            val request = Request.Builder()
                .url(current)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "ar,fr;q=0.9,en;q=0.8")
                .header("User-Agent", ua)
                .get()
                .build()
            val calledAt = System.currentTimeMillis()
            try {
                client.newCall(request).execute().use { response ->
                    val responseMs = System.currentTimeMillis() - calledAt
                    val location = response.header("Location")
                    if (response.code in 300..399 && !location.isNullOrBlank()) {
                        val next = runCatching {
                            java.net.URI(current).resolve(location).toString()
                        }.getOrNull() ?: return null
                        current = normalize(next)
                    } else if (response.isSuccessful) {
                        val body = response.body?.string() ?: return null
                        return Page(body, current, responseMs, System.currentTimeMillis() - calledAt)
                    } else {
                        return null
                    }
                }
            } catch (error: Exception) {
                return null
            }
        }
        return null
    }

    private fun fetchDesktop(link: String): String? = fetch(link, 2, Ua.DESKTOP)?.body

    /** Facebook's own player for one link, on the host his plan carries. */
    fun embed(link: String): String {
        val encoded = runCatching {
            java.net.URLEncoder.encode(normalize(link), "UTF-8")
        }.getOrDefault(normalize(link))
        return "$WWW/plugins/video.php?href=$encoded&show_text=false&autoplay=1&mute=1"
    }

    /** The escapes decoded once, before anything is searched. */
    private fun normalizeHtml(html: String): String {
        val unicode = Regex("\\\\u([0-9a-fA-F]{4})").replace(html) {
            it.groupValues[1].toInt(16).toChar().toString()
        }
        return unicode
            .replace("\\/", "/")
            // A quoted address inside a JSON string is escaped once more; the quote itself carries
            // nothing the scan needs, so it is decoded with the rest.
            .replace("\\\"", "\"")
    }

    /** The value unescaped again, in the order the contract lists. */
    private fun unescape(value: String): String = value
        .replace("\\/", "/")
        .replace("\\u0025", "%")
        .replace("\\u003D", "=")
        .replace("\\u0026", "&")
        .replace("\\u003F", "?")
        .replace("&amp;amp;amp;", "&")
}
