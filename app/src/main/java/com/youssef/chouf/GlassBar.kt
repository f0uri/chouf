package com.youssef.chouf

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay

/**
 * The controls of the layer over other apps, built from the player he sent.
 *
 * The video surface cannot live in this window: this one is the only one that takes touch, and a
 * full-screen touchable window would eat every scroll underneath it. So the picture sits in a
 * window that ignores touch and this bar, at the bottom, holds the scrubber, the play button, the
 * speed and the zoom toggle - the same pieces as the player he sent, over the same player.
 */
@Composable
fun GlassBar(player: ExoPlayer, onClose: () -> Unit) {
    var playing by remember { mutableStateOf(player.isPlaying) }
    var position by remember { mutableLongStateOf(0L) }
    var buffered by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var scrubbing by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    var zoomed by remember { mutableStateOf(false) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (player.duration > 0L) duration = player.duration
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(player, scrubbing) {
        while (true) {
            if (!scrubbing) {
                position = player.currentPosition.coerceAtLeast(0L)
                buffered = player.bufferedPosition.coerceAtLeast(0L)
                if (player.duration > 0L) duration = player.duration
            }
            delay(250L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xCC000000))
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        YouTubeScrubber(
            currentPosition = position,
            bufferedPosition = buffered,
            duration = duration,
            onSeekStarted = { scrubbing = true },
            onSeekChanged = { preview -> position = preview },
            onSeekFinished = { target ->
                player.seekTo(target)
                position = target
                scrubbing = false
            }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircleControlButton(size = 40.dp, onClick = onClose) {
                Text("✕", color = Color.White, fontSize = 16.sp)
            }
            CircleControlButton(size = 40.dp, onClick = {
                if (player.isPlaying) player.pause() else player.play()
            }) {
                if (playing) PauseIcon() else PlayIcon()
            }
            CircleControlButton(size = 40.dp, onClick = { player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0L)) }) {
                Text("«10", color = Color.White, fontSize = 12.sp)
            }
            CircleControlButton(size = 40.dp, onClick = { player.seekTo(player.currentPosition + 10_000) }) {
                Text("10»", color = Color.White, fontSize = 12.sp)
            }
            CircleControlButton(size = 40.dp, onClick = {
                speed = when (speed) {
                    1f -> 1.25f
                    1.25f -> 1.5f
                    1.5f -> 2f
                    2f -> 0.5f
                    0.5f -> 0.75f
                    else -> 1f
                }
                player.setPlaybackSpeed(speed)
            }) {
                Text(formatSpeed(speed), color = Color.White, fontSize = 12.sp)
            }
            CircleControlButton(size = 40.dp, onClick = { zoomed = !zoomed }) {
                ZoomToggleIcon(isZoomed = zoomed)
            }
            Box(modifier = Modifier.weight(1f))
            Text(formatTime(position), color = Color.White, fontSize = 12.sp)
            Text("/", color = Color(0x99FFFFFF), fontSize = 12.sp)
            Text(formatTime(duration), color = Color.White, fontSize = 12.sp)
        }
    }
}

/**
 * One line, where the close button already is.
 *
 * It says which step the share attempt reached and stays until he dismisses it.
 */
@Composable
fun GlassNote(note: String, onClose: () -> Unit, small: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xCC000000))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircleControlButton(size = 40.dp, onClick = onClose) {
            Text("✕", color = Color.White, fontSize = 16.sp)
        }
        Text(
            note,
            color = Color.White,
            fontSize = if (small) 11.sp else 13.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * The layer before there is anything to play.
 *
 * One line, and only when it is true: the share-sheet service is off, so no share can reach the
 * layer. With it on, the layer is silent - he taps Facebook's share button and the video appears.
 */
@Composable
fun GlassEmpty(serviceOn: Boolean, onEnable: () -> Unit, onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xCC000000))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircleControlButton(size = 40.dp, onClick = onClose) {
            Text("✕", color = Color.White, fontSize = 16.sp)
        }
        if (!serviceOn) {
            Text(
                "خدمة المشاركة غير مفعّلة",
                color = Color.White,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(Tokens.Red)
                    .clickable { onEnable() }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text("تفعيل", color = Color.White, fontSize = 13.sp)
            }
        } else {
            Box(modifier = Modifier.weight(1f))
        }
    }
}
