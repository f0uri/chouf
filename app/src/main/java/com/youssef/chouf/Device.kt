package com.youssef.chouf

import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * The device's own resolution: fetch the public page, read the stream address out of it.
 *
 * This is the main path, and it needs no server: the page and the video both stay on Facebook's
 * own hosts, which is the point on a carrier that zero-rates them. The order of the addresses is
 * deliberate - the standard-quality one is h264, while the high-quality one has come back vp9 and
 * av1 on samples from this app's own probing, and Android will not reliably decode those.
 */
object Device {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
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
     * The page as a browser would fetch it.
     *
     * A mobile browser user agent, because the desktop page answers a wall where the mobile one
     * answers the player, and the mobile page is also the one whose addresses are already plain.
     */
    fun page(link: String): String? = try {
        val request = Request.Builder()
            .url(link)
            .header("User-Agent", BrowserUa.VALUE)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "ar,en-US;q=0.8,en;q=0.7")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) null else response.body?.string()
        }
    } catch (error: Exception) {
        null
    }

    /**
     * The link resolved on the device, or a refusal that says which step did not answer.
     *
     * The page is tried first; when it carries nothing, Facebook's own embed of the same video is
     * tried, which is the route a reel has and the route that answers without the page's wall.
     */
    fun resolve(link: String): WorkerAnswer {
        val page = page(link)
        val fromPage = parseStreams(page)
        if (fromPage.isNotEmpty()) return answer(fromPage, "page")
        val embedded = page(embed(link))
        val fromEmbed = parseStreams(embedded)
        if (fromEmbed.isNotEmpty()) return answer(fromEmbed, "page")
        return WorkerAnswer(
            ok = false,
            reason = if (Links.classify(link) == LinkKind.REEL) "reel" else "unresolved",
            detail = if (page == null) "لم تصل الصفحة" else "لا يوجد عنوان فيديو في الصفحة"
        )
    }

    private fun answer(urls: List<String>, kind: String): WorkerAnswer {
        val chosen = urls.first()
        return WorkerAnswer(ok = true, stream = chosen, kind = kind, title = "", expires = null)
    }

    fun embed(link: String): String {
        val encoded = runCatching { java.net.URLEncoder.encode(link, "UTF-8") }.getOrDefault(link)
        return "https://www.facebook.com/plugins/video.php?href=$encoded&show_text=false&autoplay=1&mute=1"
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
