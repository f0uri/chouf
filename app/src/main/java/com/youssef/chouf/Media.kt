package com.youssef.chouf

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource

/**
 * The one player setup, used by the full-screen player and by the layer over other apps.
 *
 * The user agent is the contract's, because the same client that read the page out of Facebook is
 * the one that asks for the file; the Referer goes only to Facebook's own media hosts; a playlist
 * goes to the HLS source, which is what a live stream is, a manifest to DASH, and everything else
 * is read as a progressive file. The start-up buffer is a fraction of a second rather than the
 * default two and a half.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
object Media {

    fun loadControl(): DefaultLoadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(1_000, 15_000, 500, 1_000)
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    fun source(url: String): MediaSource {
        val host = runCatching { java.net.URI(url).host.orEmpty().lowercase() }.getOrDefault("")
        val facebookHost = host.endsWith("fbcdn.net") || host.endsWith("fbsbx.com")
        val http = OkHttpDataSource.Factory(Http.media)
            .setUserAgent(Ua.FB)
            .setDefaultRequestProperties(
                if (facebookHost) mapOf("Referer" to Ua.REFERER) else emptyMap()
            )
        val address = url.lowercase()
        val item = MediaItem.fromUri(url)
        return when {
            address.contains(".m3u8") -> HlsMediaSource.Factory(http).createMediaSource(item)
            address.contains(".mpd") -> DashMediaSource.Factory(http).createMediaSource(item)
            else -> ProgressiveMediaSource.Factory(http).createMediaSource(item)
        }
    }

    /**
     * The one retry: when the data-saving host fails, the address the page gave is tried again at
     * the position the video had reached. A second failure is a failure.
     */
    fun retryTarget(playing: String, original: String): String? =
        if (playing.isNotBlank() && playing != original && original.isNotBlank()) original else null
}
