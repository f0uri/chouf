package com.youssef.chouf

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

/**
 * Our own player, drawn to the comp.
 *
 * The addresses come from the Worker already resolved. The data-saving host is tried first and
 * the original is kept as the fallback, so a host that does not answer costs one failed load and
 * never a black screen. The bubble is hidden while this is open.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    companion object {
        const val EXTRA_URLS = "urls"
        const val EXTRA_TITLE = "title"
        const val EXTRA_LINK = "link"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val urls = intent.getStringArrayListExtra(EXTRA_URLS).orEmpty().filter { it.isNotBlank() }
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val link = intent.getStringExtra(EXTRA_LINK).orEmpty()
        if (link.isNotEmpty()) {
            Recent.add(
                this,
                RecentItem(link = link, title = title.ifBlank { link }, at = System.currentTimeMillis())
            )
        }
        setContent {
            ChoufTheme {
                PlayerScreen(urls, title)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        BubbleService.setPlayerVisible(true)
    }

    override fun onStop() {
        super.onStop()
        BubbleService.setPlayerVisible(false)
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun PlayerScreen(urls: List<String>, title: String) {
    if (urls.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Text("لا يوجد عنوان للتشغيل", color = Color.White, fontSize = 15.sp)
        }
        return
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    var index by remember { mutableStateOf(0) }
    var speed by remember { mutableStateOf(1f) }
    var playing by remember { mutableStateOf(true) }
    var position by remember { mutableStateOf(0L) }
    var duration by remember { mutableStateOf(0L) }
    var saving by remember { mutableStateOf(index == 0 && urls.size > 1) }

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaSource(source(context, urls[0]))
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                // The data-saving host did not answer: the address the Worker gave is next.
                if (index + 1 < urls.size) {
                    index += 1
                    saving = false
                    player.setMediaSource(source(context, urls[index]))
                    player.prepare()
                    player.play()
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // The progress line, twice a second: cheap, and it keeps the time honest.
    DisposableEffect(Unit) {
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val tick = object : Runnable {
            override fun run() {
                position = player.currentPosition
                duration = player.duration.coerceAtLeast(0L)
                handler.postDelayed(this, 500L)
            }
        }
        handler.post(tick)
        onDispose { handler.removeCallbacksAndMessages(null) }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF1C1C1E))) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { view ->
                PlayerView(view).apply {
                    this.player = player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.Black)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { (context as? ComponentActivity)?.finish() },
                contentAlignment = Alignment.Center
            ) { Text("✕", color = Color.White, fontSize = 18.sp) }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.Black)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        val activity = context as? ComponentActivity
                        val view = activity?.window?.decorView
                        if (view != null) {
                            val full = (view.systemUiVisibility and
                                android.view.View.SYSTEM_UI_FLAG_FULLSCREEN) == 0
                            @Suppress("DEPRECATION")
                            view.systemUiVisibility = if (full) {
                                android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or
                                    android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                                    android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            } else {
                                android.view.View.SYSTEM_UI_FLAG_VISIBLE
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) { Text("⤢", color = Color.White, fontSize = 18.sp) }

            Text(
                title.ifBlank { "فيديو" },
                color = Color.White,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.Black)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }

        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            RoundControl("«10") { player.seekBack() }
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(38.dp))
                    .background(Tokens.Red)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (player.isPlaying) player.pause() else player.play()
                    },
                contentAlignment = Alignment.Center
            ) { Text(if (playing) "❚❚" else "▶", color = Color.White, fontSize = 22.sp) }
            RoundControl("10»") { player.seekForward() }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            if (saving) {
                Text(
                    "مضيف موفّر للبيانات: يعمل على الشبكات التي تحسب فيسبوك مجانًا",
                    color = Color(0xCCFFFFFF),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0x33FFFFFF))
            ) {
                val fraction = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(4.dp)
                        .background(Tokens.Red)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(formatTime(duration), color = Color.White, fontSize = 13.sp)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            speed = nextSpeed(speed)
                            player.setPlaybackSpeed(speed)
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) { Text(formatSpeed(speed), color = Color.White, fontSize = 13.sp) }
                Text(formatTime(position), color = Color.White, fontSize = 13.sp)
            }
        }
    }
}

/**
 * One address as a media source.
 *
 * The user agent is the contract's, because the same client that read the page out of Facebook is
 * the one that asks for the file. The Referer is added only for Facebook's own media hosts; it is
 * not sent anywhere else, and nothing of his account travels with it.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private fun source(context: android.content.Context, url: String): MediaSource {
    val host = runCatching { java.net.URI(url).host.orEmpty().lowercase() }.getOrDefault("")
    val facebookHost = host.endsWith("fbcdn.net") || host.endsWith("fbsbx.com")
    val http = DefaultHttpDataSource.Factory()
        .setUserAgent(Ua.FB)
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(20_000)
        .setReadTimeoutMs(20_000)
        .apply {
            if (facebookHost) setDefaultRequestProperties(mapOf("Referer" to Ua.REFERER))
        }
    val address = url.lowercase()
    val item = MediaItem.fromUri(url)
    return when {
        address.contains(".m3u8") -> HlsMediaSource.Factory(http).createMediaSource(item)
        address.contains(".mpd") -> DashMediaSource.Factory(http).createMediaSource(item)
        else -> ProgressiveMediaSource.Factory(http).createMediaSource(item)
    }
}

@Composable
private fun RoundControl(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(58.dp)
            .clip(RoundedCornerShape(29.dp))
            .background(Color.Black)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontSize = 13.sp) }
}

private fun nextSpeed(current: Float): Float {
    val steps = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
    val index = steps.indexOfFirst { it == current }
    return steps[(index + 1) % steps.size]
}

private fun formatSpeed(speed: Float): String =
    if (speed == speed.toInt().toFloat()) speed.toInt().toString() + "×" else speed.toString() + "×"

private fun formatTime(millis: Long): String {
    val total = (millis / 1000).coerceAtLeast(0)
    val minutes = total / 60
    val seconds = total % 60
    return String.format("%02d:%02d", minutes, seconds)
}
