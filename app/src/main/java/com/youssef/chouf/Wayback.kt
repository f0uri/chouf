package com.youssef.chouf

import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Where new reel ids come from when the pool runs low.
 *
 * The archive's own index of facebook.com/reel/ addresses answers one request with thousands of
 * numeric ids. It is slow, it is sometimes offline, and it is never in the way: one attempt, one
 * retry, a timeout, and a failure that costs nothing because the pager plays from what is already
 * stored.
 */
object Wayback {

    /**
     * The prefixes the index is asked for, in the order that pays best: the mobile host first,
     * then the desktop one, and the old video.php shape last because a third of its ids still
     * resolve and they play through a different address.
     */
    private val PREFIXES = listOf(
        "m.facebook.com/reel/",
        "www.facebook.com/reel/"
    )

    private fun url(prefix: String): String =
        "https://web.archive.org/cdx/search/cdx?url=" + prefix +
            "&matchType=prefix&collapse=urlkey&output=json&limit=20000"

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    /**
     * Every prefix, one after the other, each with one retry.
     *
     * The archive answered six of about fourteen requests tonight, so a prefix that says nothing
     * is the normal case rather than a failure: what came back from the others is kept and the
     * rest is left for the next refill. Blocking; call it off the main thread.
     */
    fun harvest(): List<String> {
        val out = LinkedHashSet<String>()
        for (prefix in PREFIXES) {
            out.addAll(harvestOne(url(prefix)))
        }
        return out.toList()
    }

    private fun harvestOne(address: String): List<String> {
        val request = Request.Builder()
            .url(address)
            .header("User-Agent", Ua.DESKTOP)
            .header("Accept", "application/json")
            .build()
        repeat(2) { attempt ->
            val body = runCatching {
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) response.body?.string().orEmpty() else ""
                }
            }.getOrDefault("")
            if (body.isNotEmpty()) return ids(body)
            if (attempt == 0) Thread.sleep(1_500)
        }
        return emptyList()
    }

    /** Every numeric reel id in the index's answer, in the order it appears. */
    fun ids(body: String): List<String> {
        if (body.isBlank()) return emptyList()
        val found = Regex("""/reel/(\d{8,})""").findAll(body).map { it.groupValues[1] }
        return found.distinct().toList()
    }
}
