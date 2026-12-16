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
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import kotlin.math.abs

/**
 * The bubble, and the service that keeps it alive.
 *
 * Android may kill anything that is not a foreground service, so the bubble lives in one, with a
 * quiet notification that also carries the way to hide it. The bubble is a plain view added to
 * the window manager over other apps, dragged with the finger, and a tap opens the paste sheet.
 */
class BubbleService : Service() {

    companion object {
        private const val CHANNEL = "bubble"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "com.youssef.chouf.STOP_BUBBLE"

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
    }

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var bubble: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var playerVisible = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        startForeground(NOTIFICATION_ID, notification())
        addBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        addBubble()
        return START_STICKY
    }

    override fun onDestroy() {
        instance = null
        removeBubble()
        super.onDestroy()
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

    /** Drag to move, a tap without movement to open the sheet. */
    private inner class DragListener : View.OnTouchListener {
        private var startX = 0
        private var startY = 0
        private var touchX = 0f
        private var touchY = 0f

        override fun onTouch(view: View, event: MotionEvent): Boolean {
            val layout = params ?: return false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = layout.x
                    startY = layout.y
                    touchX = event.rawX
                    touchY = event.rawY
                }
                MotionEvent.ACTION_MOVE -> {
                    layout.x = startX + (event.rawX - touchX).toInt()
                    layout.y = startY + (event.rawY - touchY).toInt()
                    runCatching { windowManager?.updateViewLayout(view, layout) }
                }
                MotionEvent.ACTION_UP -> {
                    val moved = abs(event.rawX - touchX) > 12 || abs(event.rawY - touchY) > 12
                    if (!moved) {
                        runCatching {
                            startActivity(
                                Intent(this@BubbleService, PasteActivity::class.java)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                }
            }
            return true
        }
    }
}
