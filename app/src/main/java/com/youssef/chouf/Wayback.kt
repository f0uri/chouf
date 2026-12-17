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

    private const val URL =
        "https://web.archive.org/cdx/search/cdx?url=www.facebook.com/reel/" +
            "&matchType=prefix&collapse=urlkey&output=json&limit=20000"

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    /** Blocking: call it off the main thread. An empty list means the archive said nothing. */
    fun harvest(): List<String> {
        val request = Request.Builder()
            .url(URL)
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
