package com.youssef.chouf

import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ريلز: one reel per screen, full bleed, fed by the page each reel is read from.
 *
 * The order comes from [ReelQueue], which is what keeps a reel from playing twice. A page carries
 * between one and six reels, so opening one reel is also how the next few are found: whatever the
 * page carries that has not been seen is appended behind it.
 */
@OptIn(ExperimentalFoundationApi::class)
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun ReelsScreen(seeded: List<String>? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    remember { ReelPool.seed(context); true }
    // Null is the live feed: thirty ids from the pool, refilled as he swipes. A list is that
    // exact set, which is how the screenshot test renders this screen without a network.
    val queue = remember { ReelQueue(seeded ?: ReelPool.take(context, 30)) }
    var ids by remember { mutableStateOf(queue.ids()) }
    val loaded = remember { mutableStateMapOf<String, Reels.Reel>() }
    var note by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val pager = rememberPagerState(pageCount = { ids.size })

    suspend fun load(id: String) {
        if (loaded.containsKey(id)) return
        val window = withContext(Dispatchers.IO) {
            runCatching { Reels.fetch(id) }.getOrDefault(emptyList())
        }
        if (window.isEmpty()) {
            // A dead id costs one request and leaves the pool; the pager moves on to the next.
            note = "تخطّي ريلز لا يعمل"
            ReelPool.drop(context, id)
            queue.drop(id)
            ids = queue.ids()
            return
        }
        val mine = window.firstOrNull { it.id == id } ?: window.first()
        loaded[id] = mine
        ReelPool.markShown(context, id)
        ReelPool.add(context, window.map { it.id })
        if (queue.append(window.map { it.id }) > 0) ids = queue.ids()
        if (note.isNotEmpty()) note = ""
    }

    // The archive is asked once, behind the pager, and only when there is little left to play.
    // It is slow and sometimes offline, so nothing on screen waits for it.
    LaunchedEffect(Unit) {
        if (seeded != null) return@LaunchedEffect
        if (!ReelPool.low(context)) return@LaunchedEffect
        // On his data the archive waits for Wi-Fi, unless the pool is empty - then the tab would
        // be dead on data, which is worse than the megabytes.
        if (!Net.onWifi(context) && ReelPool.take(context, 1).isNotEmpty()) return@LaunchedEffect
        val harvested = withContext(Dispatchers.IO) { Wayback.harvest() }
        if (harvested.isNotEmpty()) {
            ReelPool.add(context, harvested)
            if (queue.append(ReelPool.take(context, 30)) > 0) ids = queue.ids()
        }
    }

    // The reel on screen, and the one after it, so a swipe does not wait for a request.
    LaunchedEffect(pager.currentPage, ids.size) {
        ids.getOrNull(pager.currentPage)?.let { load(it) }
        if (queue.needsMore(pager.currentPage)) {
            // A seeded screen keeps exactly what it was given; only the live feed refills itself.
            // Without this guard an empty seed list silently refilled from the pool, which is how
            // the screenshot of this screen came out as a spinner instead of its empty state.
            if (seeded == null && queue.append(ReelPool.take(context, 30)) > 0) ids = queue.ids()
            ids.getOrNull(pager.currentPage + 1)?.let { load(it) }
        }
    }

    val backdrop = rememberLayerBackdrop {
        drawRect(Color.Black)
        drawContent()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .layerBackdrop(backdrop)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "ريلز",
                fontSize = 24.sp,
                color = Color.White,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Start
            )
            Box(
                modifier = Modifier
                    .weight(1.4f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x22FFFFFF))
            ) {
                ChoufField(
                    value = link,
                    onValueChange = { link = it; note = "" },
                    placeholder = "الصق رابط ريلز",
                    dark = true
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Tokens.Red)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = !busy
                    ) {
                        val id = Reels.idFromLink(Links.extract(link))
                        if (id == null) {
                            note = "ليس رابط ريلز"
                        } else {
                            busy = true
                            scope.launch {
                                val added = queue.append(listOf(id))
                                if (added > 0) ids = queue.ids()
                                val at = queue.ids().indexOf(id)
                                if (at >= 0) pager.animateScrollToPage(at)
                                load(id)
                                link = ""
                                busy = false
                            }
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text("أضف", color = Color.White, fontSize = 15.sp)
            }
        }
        if (note.isNotEmpty()) {
            Text(
                note,
                fontSize = 13.sp,
                color = Color(0x99FFFFFF),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (ids.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("لا يوجد ريلز", color = Color(0x99FFFFFF), fontSize = 15.sp)
            }
        } else {
            VerticalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1
            ) { page ->
                val id = ids.getOrNull(page)
                val reel = id?.let { loaded[it] }
                if (reel == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("جارٍ التحميل", color = Color(0x99FFFFFF), fontSize = 14.sp)
                    }
                } else {
                    ReelPage(reel = reel, active = page == pager.currentPage, backdrop = backdrop)
                }
            }
        }
    }
}

/** One reel: the player, the tap that pauses it, and a line that says where it is. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun ReelPage(reel: Reels.Reel, active: Boolean, backdrop: com.kyant.backdrop.Backdrop) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var urls by remember(reel.id) { mutableStateOf(reel.addresses()) }
    var chain by remember(reel.id) { mutableStateOf(ReelPlayback(reel.addresses())) }
    var playing by remember(reel.id) { mutableStateOf(true) }
    var failed by remember(reel.id) { mutableStateOf(false) }
    var progress by remember(reel.id) { mutableStateOf(0f) }
    var position by remember(reel.id) { mutableStateOf(0L) }
    var duration by remember(reel.id) { mutableStateOf(0L) }
    var speed by remember(reel.id) { mutableStateOf(1f) }

    /**
     * One step down the chain: the next address, the page read again, or the end.
     *
     * The high address is not always a codec this phone decodes, so the standard one is a real
     * path and not a decoration - and the page is only read again once all of them have failed.
     */
    suspend fun step(next: ReelPlayback.Step) {
        when (next) {
            is ReelPlayback.Step.Play -> {
                android.util.Log.i("Chouf", "reel " + reel.id + " -> address " + chain.index + " of " + chain.size())
                urls = listOf(next.url)
            }
            ReelPlayback.Step.Refetch -> {
                android.util.Log.i("Chouf", "reel " + reel.id + " -> every address failed, reading the page again")
                val fresh = withContext(Dispatchers.IO) {
                    runCatching { Reels.fetch(reel.id) }.getOrDefault(emptyList())
                }.firstOrNull { it.id == reel.id }
                val after = chain.refreshed(fresh?.addresses().orEmpty())
                step(after)
            }
            ReelPlayback.Step.GiveUp -> {
                android.util.Log.i("Chouf", "reel " + reel.id + " -> nothing plays")
                failed = true
            }
        }
    }

    val player = remember(reel.id, urls) {
        if (urls.isEmpty()) null else ExoPlayer.Builder(context)
            .setLoadControl(Media.loadControl())
            .build()
            .apply {
                setMediaSource(Media.source(urls.first()))
                prepare()
                playWhenReady = active && playing
            }
    }

    DisposableEffect(player) {
        onDispose { player?.release() }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                scope.launch { step(chain.failed()) }
            }
        }
        player?.addListener(listener)
        onDispose { player?.removeListener(listener) }
    }

    LaunchedEffect(player, active, playing) {
        if (player == null) return@LaunchedEffect
        player.playWhenReady = active && playing
        if (active && playing) player.play() else player.pause()
    }

    LaunchedEffect(player, active) {
        if (player == null) return@LaunchedEffect
        while (active) {
            val total = player.duration
            position = player.currentPosition.coerceAtLeast(0L)
            duration = total.coerceAtLeast(0L)
            progress = if (total > 0) (position.toFloat() / total).coerceIn(0f, 1f) else 0f
            delay(250)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { playing = !playing }
    ) {
        if (player != null) {
            AndroidView(
                factory = { view ->
                    PlayerView(view).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                        this.player = player
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (!playing) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(40.dp))
                    .background(Color(0x66000000))
                    .padding(horizontal = 26.dp, vertical = 20.dp)
            ) {
                Text("تشغيل", color = Color.White, fontSize = 17.sp)
            }
        }

        if (failed) {
            Text(
                "تعذّر تشغيل هذا الريلز",
                color = Color.White,
                fontSize = 14.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        ReelControls(
            backdrop = backdrop,
            progress = progress,
            position = position,
            duration = duration,
            playing = playing,
            speed = speed,
            onPlay = { playing = !playing },
            onSeek = { by -> player?.let { it.seekTo((it.currentPosition + by).coerceIn(0L, it.duration)) } },
            onSpeed = {
                val next = when (speed) {
                    1f -> 1.5f
                    1.5f -> 2f
                    2f -> 0.5f
                    else -> 1f
                }
                speed = next
                player?.setPlaybackSpeed(next)
            },
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }
}

/**
 * The glass bar under a reel, drawn from the comp: the red progress line with its dot above one
 * row that reads, right to left, the play button, ten seconds forward, ten back, the speed, and
 * the time.
 */
@Composable
private fun ReelControls(
    backdrop: com.kyant.backdrop.Backdrop,
    progress: Float,
    position: Long,
    duration: Long,
    playing: Boolean,
    speed: Float,
    onPlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onSpeed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val effects = Glass.EffectsEnabled.current
    val fill = if (effects) Color(0x520B0B0B) else Color(0xF20B0B0B)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassSurface(
                backdrop = backdrop,
                shape = RoundedCornerShape(24.dp),
                effects = effects,
                blurRadius = 18.dp
            ) { drawRect(fill) }
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        androidx.compose.foundation.Canvas(
            modifier = Modifier.fillMaxWidth().height(10.dp)
        ) {
            val y = size.height / 2f
            val radius = 5.dp.toPx()
            val track = Color(0x4DFFFFFF)
            val done = Color(0xFFFA2D48)
            // The line runs right to left, the way the row under it reads.
            drawLine(track, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), strokeWidth = 2.dp.toPx())
            val head = size.width * (1f - progress.coerceIn(0f, 1f))
            drawLine(done, androidx.compose.ui.geometry.Offset(head, y), androidx.compose.ui.geometry.Offset(size.width, y), strokeWidth = 2.dp.toPx())
            drawCircle(done, radius = radius, center = androidx.compose.ui.geometry.Offset(head, y))
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onPlay() }
                    .padding(2.dp)
            ) {
                androidx.compose.foundation.Canvas(modifier = Modifier.width(20.dp).height(20.dp)) {
                    val ink = Color.White
                    if (playing) {
                        drawRect(ink, size = androidx.compose.ui.geometry.Size(size.width * 0.3f, size.height))
                        drawRect(ink, topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.7f, 0f), size = androidx.compose.ui.geometry.Size(size.width * 0.3f, size.height))
                    } else {
                        val path = androidx.compose.ui.graphics.Path().apply {
                            moveTo(0f, 0f)
                            lineTo(size.width, size.height / 2f)
                            lineTo(0f, size.height)
                            close()
                        }
                        drawPath(path, ink)
                    }
                }
            }
            ControlText("10»") { onSeek(10_000L) }
            ControlText("«10") { onSeek(-10_000L) }
            ControlText(if (speed == speed.toInt().toFloat()) "${speed.toInt()}×" else "${speed}×") { onSpeed() }
            Spacer(Modifier.weight(1f))
            Text(
                text = clock(position) + " / " + clock(duration),
                fontSize = 14.sp,
                color = Color(0xCCFFFFFF)
            )
        }
    }
}

/** One label in the control row: a target, and nothing that ripples. */
@Composable
private fun ControlText(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        fontSize = 15.sp,
        color = Color.White,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClick() }
            .padding(horizontal = 4.dp, vertical = 6.dp)
    )
}

/** Seconds as the comp writes them: one minute and fifteen seconds is 1:15. */
private fun clock(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L) / 1000
    val minutes = safe / 60
    val rest = safe % 60
    return minutes.toString() + ":" + (if (rest < 10) "0" else "") + rest
}
