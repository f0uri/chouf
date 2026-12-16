package com.youssef.chouf

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

/**
 * Our own player, full screen.
 *
 * The address comes from the Worker already resolved, so nothing here talks to Facebook. The
 * bubble is hidden while this is open, because a floating shortcut over a video is in the way.
 */
// PlayerView and its resize mode are media3's unstable surface: the annotation says we know and
// take the coupling, rather than silencing the check for the whole module.
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    companion object {
        const val EXTRA_URL = "url"
        const val EXTRA_TITLE = "title"
        const val EXTRA_LINK = "link"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent.getStringExtra(EXTRA_URL).orEmpty()
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val link = intent.getStringExtra(EXTRA_LINK).orEmpty()
        if (link.isNotEmpty()) {
            Recent.add(this, RecentItem(link = link, title = title.ifBlank { link }, at = System.currentTimeMillis()))
        }
        setContent {
            ChoufTheme {
                val player = remember {
                    ExoPlayer.Builder(this).build().apply {
                        setMediaItem(MediaItem.fromUri(url))
                        prepare()
                        playWhenReady = true
                    }
                }
                DisposableEffect(Unit) {
                    player.play()
                    onDispose { player.release() }
                }
                var speed by remember { mutableStateOf(1f) }
                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    AndroidView(
                        factory = { context ->
                            PlayerView(context).apply {
                                this.player = player
                                useController = true
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    // Playback speed, and a skip either way. The speed is the app's own control
                    // because the player's built-in menu does not offer it on every device.
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { player.seekBack() }) {
                            Text("-10", color = Color.White, fontSize = 13.sp)
                        }
                        TextButton(onClick = { player.seekForward() }) {
                            Text("+10", color = Color.White, fontSize = 13.sp)
                        }
                        TextButton(onClick = {
                            speed = nextSpeed(speed)
                            player.setPlaybackSpeed(speed)
                        }) {
                            Text(formatSpeed(speed), color = Color.White, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }

    private fun nextSpeed(current: Float): Float {
        val steps = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
        val index = steps.indexOfFirst { it == current }
        return steps[(index + 1) % steps.size]
    }

    private fun formatSpeed(speed: Float): String =
        if (speed == speed.toInt().toFloat()) speed.toInt().toString() + "x" else speed.toString() + "x"

    override fun onStart() {
        super.onStart()
        BubbleService.setPlayerVisible(true)
    }

    override fun onStop() {
        super.onStop()
        BubbleService.setPlayerVisible(false)
    }
}
