package com.youssef.chouf

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlin.math.abs

/**
 * The bubble, and the service that keeps it alive.
 *
 * Android may kill anything that is not a foreground service, so the bubble lives in one, with a
 * quiet notification that also carries the way to hide it. The bubble is a plain view added to
 * the window manager over other apps, dragged with the finger, and a tap opens the paste sheet.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class BubbleService : Service(), LifecycleOwner, SavedStateRegistryOwner {

    companion object {
        private const val CHANNEL = "bubble"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "com.youssef.chouf.STOP_BUBBLE"
        private const val ACTION_GLASS = "com.youssef.chouf.GLASS"
        private const val ACTION_GLASS_OFF = "com.youssef.chouf.GLASS_OFF"
        private const val EXTRA_STREAM = "stream"
        private const val EXTRA_ALT = "alt"

        @Volatile
        private var instance: BubbleService? = null

        fun start(context: Context) {
            val intent = Intent(context, BubbleService::class.java)
            runCatching { context.startForegroundService(intent) }
        }

        /**
         * The bubble is taken off the screen while our player is open and put back afterwards:
         * a floating shortcut over a video is in the way, and this is the only place that knows.
         */
        fun setPlayerVisible(visible: Boolean) {
            val service = instance ?: return
            service.handler.post { service.applyPlayerVisible(visible) }
        }

        /** The bubble switched the layer on: this is the video that goes over his screen. */
        fun startGlass(context: Context, stream: String, alt: String) {
            val intent = Intent(context, BubbleService::class.java)
                .setAction(ACTION_GLASS)
                .putExtra(EXTRA_STREAM, stream)
                .putExtra(EXTRA_ALT, alt)
            runCatching { context.startForegroundService(intent) }
        }

        fun stopGlass(context: Context) {
            Settings.setGlassWanted(context, false)
            val service = instance ?: return
            service.handler.post { service.hideGlass() }
        }
    }

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var glassVideo: PlayerView? = null
    private var glassControls: View? = null
    private var player: ExoPlayer? = null
    private var playingUrl = ""
    private var originalUrl = ""
    private var retried = false
    private var lastPosition = 0L
    private var windowManager: WindowManager? = null
    private var bubble: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var playerVisible = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.STARTED
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        startForeground(NOTIFICATION_ID, notification())
        addBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                hideGlass()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_GLASS -> {
                val stream = intent.getStringExtra(EXTRA_STREAM).orEmpty()
                val alt = intent.getStringExtra(EXTRA_ALT).orEmpty()
                if (stream.isNotBlank()) handler.post { showGlass(stream, alt) }
            }
            ACTION_GLASS_OFF -> handler.post { hideGlass() }
        }
        addBubble()
        return START_STICKY
    }

    override fun onDestroy() {
        hideGlass()
        removeBubble()
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        if (instance === this) instance = null
        super.onDestroy()
    }

    /**
     * The layer: a picture over everything, in a window that ignores touch, and one small bar at
     * the bottom that takes touch. Nothing underneath is paused, reloaded or moved, so closing it
     * leaves him exactly where he was.
     */
    private fun showGlass(stream: String, alt: String) {
        val manager = windowManager ?: return
        if (player != null && playingUrl == stream && stream.isNotBlank()) return
        hideGlass(keepWanted = true)
        originalUrl = stream
        playingUrl = stream
        retried = false
        lastPosition = 0L
        Settings.setGlassWanted(this, true)
        if (stream.isBlank()) {
            // The layer is up and waiting for the share sheet. Nothing else on the screen.
            addGlassControls(null)
            refreshBubble()
            return
        }
        Settings.setLastStream(this, stream, alt)

        val exo = ExoPlayer.Builder(this).setLoadControl(Media.loadControl()).build()
        player = exo

        val view = PlayerView(this).apply {
            useController = false
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            setShutterBackgroundColor(Color.TRANSPARENT)
            setKeepContentOnPlayerReset(true)
            this.player = exo
        }
        val videoParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        runCatching { manager.addView(view, videoParams) }
        glassVideo = view

        exo.setMediaSource(Media.source(stream))
        exo.prepare()
        exo.playWhenReady = true
        exo.addListener(object : Player.Listener {
            override fun onRenderedFirstFrame() {
                Timing.firstFrame()
                // It played: the line has done its job.
                Diagnostics.clear()
            }

            override fun onPlayerError(error: PlaybackException) {
                val at = lastPosition
                val again = if (retried) null else Media.retryTarget(playingUrl, originalUrl)
                if (again != null) {
                    retried = true
                    playingUrl = again
                    exo.setMediaSource(Media.source(again))
                    exo.seekTo(at)
                    exo.prepare()
                    exo.playWhenReady = true
                } else {
                    Toast.makeText(this@BubbleService, "تعذّر تشغيل هذا الفيديو", Toast.LENGTH_LONG).show()
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) lastPosition = exo.currentPosition
            }
        })

        // The position is kept as it goes, so the one retry resumes where the video was.
        val tick = object : Runnable {
            override fun run() {
                player?.let { if (it.isPlaying) lastPosition = it.currentPosition }
                handler.postDelayed(this, 500L)
            }
        }
        handler.post(tick)

        addGlassControls(exo)
        refreshBubble()
    }

    private fun addGlassControls(exo: ExoPlayer?) {
        val manager = windowManager ?: return
        val bar = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@BubbleService)
            setViewTreeSavedStateRegistryOwner(this@BubbleService)
            setContent {
                ChoufTheme {
                    val note = Diagnostics.line.value
                    val dump = Diagnostics.dump.value
                    when {
                        dump.isNotEmpty() -> GlassNote(dump, small = true, onClose = {
                            Diagnostics.clear()
                            hideGlass()
                        })
                        note.isNotEmpty() -> GlassNote(note, onClose = {
                            Diagnostics.clear()
                            hideGlass()
                        })
                        exo == null -> GlassEmpty(
                            serviceOn = AccessibilityState.isEnabled(this@BubbleService),
                            onEnable = { AccessibilityState.openSettings(this@BubbleService) },
                            onClose = { hideGlass() }
                        )
                        else -> GlassBar(player = exo, onClose = { hideGlass() })
                    }
                }
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM
        }
        val added = runCatching { manager.addView(bar, params) }.isSuccess
        if (added) {
            glassControls = bar
        } else {
            // No controls means no way out of the layer: take it down rather than trap him.
            Toast.makeText(this, "تعذّر عرض أدوات التحكم", Toast.LENGTH_LONG).show()
            hideGlass()
        }
    }

    private fun hideGlass(keepWanted: Boolean = false) {
        glassControls?.let { runCatching { windowManager?.removeView(it) } }
        glassVideo?.let { runCatching { windowManager?.removeView(it) } }
        glassControls = null
        glassVideo = null
        player?.let { exo ->
            runCatching {
                exo.stop()
                exo.release()
            }
        }
        player = null
        playingUrl = ""
        if (!keepWanted) Settings.setGlassWanted(this, false)
        if (!playerVisible) refreshBubble()
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    /** The bubble is the switch: on shows the layer, off takes it down. Nothing else is offered. */
    private fun toggleGlass() {
        if (player != null || glassControls != null) {
            hideGlass()
            return
        }
        Settings.setGlassWanted(this, true)
        showGlass("", "")
    }

    private fun notification(): Notification {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager != null) {
            val channel = NotificationChannel(
                CHANNEL,
                getString(R.string.bubble_channel),
                NotificationManager.IMPORTANCE_LOW
            )
            channel.setShowBadge(false)
            manager.createNotificationChannel(channel)
        }
        val stop = PendingIntent.getService(
            this,
            2,
            Intent(this, BubbleService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val open = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle(getString(R.string.bubble_title))
            .setContentText(getString(R.string.bubble_hide))
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(open)
            .addAction(0, getString(R.string.bubble_hide), stop)
            .build()
    }

    private fun addBubble() {
        if (bubble != null || playerVisible) return
        val manager = windowManager ?: return
        val size = (56 * resources.displayMetrics.density).toInt()
        val view = TextView(this).apply {
            text = "شوف"
            setTextColor(Color.WHITE)
            textSize = 15f
            gravity = Gravity.CENTER
            // The comp's red, taken from the token sheet and with no tint left on the view that
            // could recolour it.
            backgroundTintList = null
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Tokens.Red.toArgb())
                // Armed: a white ring, so he can see the layer is on before he shares.
                if (armed()) setStroke((3 * resources.displayMetrics.density).toInt(), Color.WHITE)
            }
            setOnTouchListener(DragListener())
        }
        val layout = WindowManager.LayoutParams(
            size,
            size,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = (resources.displayMetrics.heightPixels / 3)
        }
        runCatching {
            manager.addView(view, layout)
            bubble = view
            params = layout
        }
    }

    /** True while the layer is up: the bubble wears a ring for it. */
    private fun armed(): Boolean = player != null || glassControls != null

    private fun refreshBubble() {
        removeBubble()
        addBubble()
    }

    private fun removeBubble() {
        val view = bubble ?: return
        runCatching { windowManager?.removeView(view) }
        bubble = null
        params = null
    }

    private fun applyPlayerVisible(visible: Boolean) {
        playerVisible = visible
        if (visible) removeBubble() else addBubble()
    }

    /** Drag to move, a tap to switch the layer on or off. */
    private inner class DragListener : View.OnTouchListener {
        private var startX = 0
        private var startY = 0
        private var touchX = 0f
        private var touchY = 0f
        private var downAt = 0L

        override fun onTouch(view: View, event: MotionEvent): Boolean {
            val layout = params ?: return false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = layout.x
                    startY = layout.y
                    touchX = event.rawX
                    touchY = event.rawY
                    downAt = System.currentTimeMillis()
                }
                MotionEvent.ACTION_MOVE -> {
                    layout.x = startX + (event.rawX - touchX).toInt()
                    layout.y = startY + (event.rawY - touchY).toInt()
                    runCatching { windowManager?.updateViewLayout(view, layout) }
                }
                MotionEvent.ACTION_UP -> {
                    val moved = abs(event.rawX - touchX) > 12 || abs(event.rawY - touchY) > 12
                    if (!moved) {
                        // A long press forgets the taught point, so it can be taught again.
                        if (System.currentTimeMillis() - downAt > 600L) {
                            ChoufAccessibilityService.clearPointForCurrentApp(this@BubbleService)
                        } else {
                            toggleGlass()
                        }
                    }
                }
            }
            return true
        }
    }
}
