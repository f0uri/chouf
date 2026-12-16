package com.youssef.chouf

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * Our own player, drawn to the comp.
 *
 * The addresses arrive in the order they should be tried: the highest quality first, the standard
 * address under it. The high-quality stream on Facebook can be vp9 or av1, which this phone will
 * not always decode, so if nothing has been drawn a couple of seconds in, the player moves to the
 * next address without saying anything about it.
 *
 * The controls hide themselves three seconds into playback and come back on a tap.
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
        // The list is written off the main thread: the player must not wait for a file.
        if (link.isNotEmpty()) {
            val entry = RecentItem(link = link, title = title.ifBlank { link }, at = System.currentTimeMillis())
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { Recent.add(this@PlayerActivity, entry) }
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
    var saving by remember { mutableStateOf(false) }
    var controls by remember { mutableStateOf(true) }
    var dragging by remember { mutableStateOf(false) }
    var drawn by remember { mutableStateOf(false) }

    // A start-up buffer measured in a fraction of a second, not in the default two and a half.
    val loadControl = remember {
        DefaultLoadControl.Builder()
            .setBufferDurationsMs(1_000, 15_000, 500, 1_000)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
    }

    val player = remember {
        ExoPlayer.Builder(context).setLoadControl(loadControl).build().apply {
            setMediaSource(source(context, urls[0]))
            prepare()
            playWhenReady = true
        }
    }

    val live = urls[0].lowercase().contains(".m3u8")

    // The highest quality gets a couple of seconds to draw a frame. If it has not, the next
    // address is taken without a word: a codec the phone cannot decode is not his problem.
    LaunchedEffect(player) {
        delay(2_000)
        if (!drawn && index + 1 < urls.size) {
            index += 1
            saving = false
            player.setMediaSource(source(context, urls[index]))
            player.prepare()
            player.play()
        }
    }

    // The data-saving twin is only looked at, never waited for, and only for stored media: the
    // twin rewrite is about a stored file, not about a live playlist.
    LaunchedEffect(player) {
        if (live) return@LaunchedEffect
        val twin = Device.dataSaving(urls[0]) ?: return@LaunchedEffect
        twinSwap(scope = this, player = player, context = context, twin = twin) {
            saving = true
        }
    }

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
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

            override fun onRenderedFirstFrame() {
                drawn = true
                Timing.firstFrame()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // Three seconds into playback the controls go, and a tap anywhere brings them back. They stay
    // while it is paused and while the bar is being dragged.
    LaunchedEffect(controls, playing, dragging) {
        if (controls && playing && !dragging) {
            delay(3_000)
            controls = false
        }
    }
    LaunchedEffect(playing) {
        if (!playing) controls = true
    }

    // The progress line, twice a second: cheap, and it keeps the time honest.
    DisposableEffect(Unit) {
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val tick = object : Runnable {
            override fun run() {
                if (!dragging) {
                    position = player.currentPosition
                    duration = player.duration.coerceAtLeast(0L)
                }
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

        // A tap anywhere on the picture: the controls come back, or step out of the way.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { controls = !controls }
        )

        if (controls) {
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
                if (live) {
                    Text(
                        "بث مباشر: قد لا ينطبق مضيف توفير البيانات على البث.",
                        color = Color(0xCCFFFFFF),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                } else if (saving) {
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
                        .height(22.dp)
                        .pointerInput(duration) {
                            detectHorizontalDragGestures(
                                onDragStart = { dragging = true },
                                onDragEnd = { dragging = false },
                                onDragCancel = { dragging = false }
                            ) { change, _ ->
                                change.consume()
                                if (duration > 0) {
                                    val fraction = (change.position.x / size.width.toFloat())
                                        .coerceIn(0f, 1f)
                                    val target = (duration * fraction).toLong()
                                    position = target
                                    player.seekTo(target)
                                }
                            }
                        },
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0x33FFFFFF))
                    ) {
                        val fraction = if (duration > 0) {
                            (position.toFloat() / duration).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(4.dp)
                                .background(Tokens.Red)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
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
}

/**
 * The data-saving twin, looked at while the original is already playing.
 *
 * It is never waited for: the player starts on the address the page gave, and the twin is only
 * taken if it answers before the first frame is on the screen. A twin that is slow, blocked or
 * absent therefore costs nothing at all.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private fun twinSwap(
    scope: CoroutineScope,
    player: ExoPlayer,
    context: android.content.Context,
    twin: String,
    onSwap: () -> Unit
) {
    scope.launch {
        val started = System.currentTimeMillis()
        val answered = withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url(twin)
                    .header("User-Agent", Ua.FB)
                    .header("Referer", Ua.REFERER)
                    .header("Range", "bytes=0-0")
                    .build()
                Http.probe.newCall(request).execute().use { it.isSuccessful }
            }.getOrDefault(false)
        }
        val elapsed = System.currentTimeMillis() - started
        Timing.twin(answered, elapsed)
        if (answered && player.currentPosition <= 0) {
            player.setMediaSource(source(context, twin))
            player.prepare()
            player.play()
            onSwap()
        }
    }
}

/**
 * One address as a media source.
 *
 * The user agent is the contract's, because the same client that read the page out of Facebook is
 * the one that asks for the file. The Referer is added only for Facebook's own media hosts.
 *
 * A playlist address goes to the HLS source, which is what a Facebook live stream is; a manifest
 * goes to DASH; everything else is read as a progressive file.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private fun source(context: android.content.Context, url: String): MediaSource {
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
