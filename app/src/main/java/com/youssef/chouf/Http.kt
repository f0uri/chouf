package com.youssef.chouf

import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * The connections the app keeps.
 *
 * One pool, shared by the page fetch and by the media data source. The page and the video sit on
 * different hosts, so a connection cannot literally travel from one to the other; what the shared
 * pool buys is that every request to the *same* host - the retries, the twin probe, the media
 * request that follows it - reuses a socket and a TLS session instead of paying DNS and a handshake
 * again. That is where the seconds were.
 */
object Http {

    val pool = ConnectionPool(8, 5, TimeUnit.MINUTES)

    /** The client the player reads media with, through OkHttp's own data source. */
    val media: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(pool)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    /** A short look at an address: does it answer, and how fast. */
    val probe: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(pool)
        .connectTimeout(1, TimeUnit.SECONDS)
        .readTimeout(1, TimeUnit.SECONDS)
        .callTimeout(1500, TimeUnit.MILLISECONDS)
        .build()
}
