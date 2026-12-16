package com.youssef.chouf

import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * The device's own resolution: fetch the public page, read the stream address out of it.
 *
 * This is the main path, and it needs no server. Every request stays on www.facebook.com,
 * m.facebook.com or an fbcdn host, because his plan zero-rates Facebook and resets anything else.
 * That is why a redirect onto any other facebook.com subdomain - web.facebook.com is the one
 * Facebook hands a browser view - is rewritten back onto www before it is followed, and why the
 * page is asked for as the phone's own browser rather than as an in-app view.
 *
 * The order of the addresses is deliberate: the standard quality is h264, while the high quality
 * has come back vp9 and av1 on samples from this app's own probing, and Android will not reliably
 * decode those.
 */
object Device {

    private const val WWW = "https://www.facebook.com"
    private const val MOBILE = "https://m.facebook.com"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        // Followed by hand, so every hop can be kept on the hosts his plan carries.
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    /** The addresses a page carries, best first, already unescaped. */
    fun parseStreams(html: String?): List<String> {
        if (html.isNullOrBlank()) return emptyList()
        val found = LinkedHashSet<String>()
        for (key in KEYS) {
            for (match in Regex("\"?" + key + "\"?\\s*:\\s*\"([^\"]+)\"").findAll(html)) {
                val url = unescape(match.groupValues[1])
                if (url.startsWith("http") && url.contains(".mp4")) found.add(url)
            }
        }
        return found.toList()
    }

    /** The same address with the data-saving host, when the host is one Facebook serves. */
    fun dataSaving(url: String): String? {
        val host = runCatching { android.net.Uri.parse(url).host.orEmpty() }.getOrDefault("")
        if (!host.startsWith("video-") || !host.contains("fbcdn")) return null
        return url.replace("://" + host + "/", "://z-m-" + host + "/")
    }

    /**
     * The address rewritten onto the two hosts his plan carries.
     *
     * Facebook sends a browser view on to web.facebook.com, which is not one of the zero-rated
     * hosts, so a request for it is a request for a connection reset. Nothing is invented here:
     * the path and the query are kept exactly and only the subdomain changes.
     */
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

    /** The same link on the lighter of the two free hosts, or null when there is no such address. */
    fun lighter(link: String): String? {
        val uri = runCatching { java.net.URI(normalize(link)) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (!host.endsWith("facebook.com") || host == "m.facebook.com") return null
        return MOBILE + uri.rawPath.orEmpty() + (uri.rawQuery?.let { "?" + it }.orEmpty())
    }

    /**
     * One page, following only the hops that stay on the hosts his plan carries.
     *
     * Null means the network did not answer, which the screen says in its own words instead of
     * showing a browser error page.
     */
    fun fetch(start: String): String? {
        val visited = HashSet<String>()
        var current = normalize(start)
        for (hop in 0 until 4) {
            if (!visited.add(current)) return null
            val request = Request.Builder()
                .url(current)
                .header("User-Agent", BrowserUa.VALUE)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "ar,en-US;q=0.8,en;q=0.7")
                .get()
                .build()
            try {
                client.newCall(request).execute().use { response ->
                    val location = response.header("Location")
                    if (response.code in 300..399 && !location.isNullOrBlank()) {
                        val next = runCatching {
                            java.net.URI(current).resolve(location).toString()
                        }.getOrNull() ?: return null
                        current = normalize(next)
                    } else if (response.isSuccessful) {
                        return response.body?.string()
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

    /** The page as the phone's browser would fetch it. */
    fun page(link: String): String? = fetch(link)

    /**
     * The link resolved on the device, or a refusal that says which step did not answer.
     *
     * The page is asked first, then the same path on m.facebook.com, then Facebook's own embed of
     * the same video - the route a reel has. All three are on the hosts his plan carries.
     */
    fun resolve(link: String): WorkerAnswer {
        val target = normalize(link)

        val page = fetch(target)
        val fromPage = parseStreams(page)
        if (fromPage.isNotEmpty()) return answer(fromPage)

        val lighter = lighter(target)
        val onMobile = if (lighter == null) null else fetch(lighter)
        val fromMobile = parseStreams(onMobile)
        if (fromMobile.isNotEmpty()) return answer(fromMobile)

        val embedded = fetch(embed(target))
        val fromEmbed = parseStreams(embedded)
        if (fromEmbed.isNotEmpty()) return answer(fromEmbed)

        val reached = page != null || onMobile != null || embedded != null
        val kind = Links.classify(target)
        return WorkerAnswer(
            ok = false,
            reason = when {
                !reached -> "network"
                kind == LinkKind.REEL -> "reel"
                else -> "unresolved"
            },
            detail = if (reached) "لا يوجد عنوان فيديو في الصفحة" else "تعذّر الوصول إلى فيسبوك من هذه الشبكة"
        )
    }

    private fun answer(urls: List<String>): WorkerAnswer =
        WorkerAnswer(ok = true, stream = urls.first(), kind = "page", title = "", expires = null)

    /** Facebook's own player for one link, on the host his plan carries. */
    fun embed(link: String): String {
        val encoded = runCatching {
            java.net.URLEncoder.encode(normalize(link), "UTF-8")
        }.getOrDefault(normalize(link))
        return "$WWW/plugins/video.php?href=$encoded&show_text=false&autoplay=1&mute=1"
    }

    private fun unescape(value: String): String = value
        .replace("\\/", "/")
        .replace("\\u0025", "%")
        .replace("\\u0026", "&")
        .replace("&amp;", "&")

    /** The keys Facebook has used for the same thing, in the order this app wants them. */
    private val KEYS = listOf(
        "browser_native_sd_url",
        "playable_url",
        "sd_src",
        "browser_native_hd_url",
        "playable_url_quality_hd",
        "hd_src"
    )
}
