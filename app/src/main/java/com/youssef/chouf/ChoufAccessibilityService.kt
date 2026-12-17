package com.youssef.chouf

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The share sheet, without the paste.
 *
 * Two phases, and the order matters. In the app's own window it only watches: it notes that a
 * share label appeared, and it never taps copy there. Once the share sheet is on the screen - the
 * system resolver, or a dialog inside the app that carries a share label - it looks for the copy
 * row, requires an exact label or the copy row's resource id, stamps the time, clicks, and then
 * accepts only a clipboard value set after that stamp.
 *
 * It only acts while the layer is armed with the bubble. A scripted tap inside Facebook that
 * nobody asked for would be a worse neighbour than one that works when he asked it to.
 *
 * What it cannot do: Facebook can rename that row and this stops finding it; the service can be
 * killed or its permission revoked and it silently stops; and a scripted tap on Facebook's own UI
 * may be treated as abuse by Facebook, which lands on his account.
 */
class ChoufAccessibilityService : AccessibilityService() {

    companion object {
        private const val CLICK_COOLDOWN_MS = 1_500L

        @Volatile
        var connected: Boolean = false
            private set

        @Volatile
        private var instance: ChoufAccessibilityService? = null

        /** Long press on the bubble: forget the point for the app he is in, and say so. */
        fun clearPointForCurrentApp(context: android.content.Context) {
            val service = instance
            val target = service?.lastPackage ?: Settings.lastSharePackage(context)
            if (target.isBlank()) {
                Diagnostics.set(Diagnostics.POINT_CLEARED)
                return
            }
            CopyPoint.clear(context, target)
            Diagnostics.set(Diagnostics.POINT_CLEARED)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var lastClickAt = 0L
    private var lastLink = ""
    private var lastPackage = ""
    private var teaching = false
    private var teachOverlay: android.view.View? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = true
        instance = this
    }

    override fun onDestroy() {
        connected = false
        instance = null
        removeTeachOverlay()
        super.onDestroy()
    }

    override fun onInterrupt() {
        connected = false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val packageName = event?.packageName?.toString() ?: return
        val sheetOnScreen = packageName in ShareSheet.SHEET_PACKAGES
        if (!sheetOnScreen && packageName !in TARGETS) return
        if (!Settings.glassWanted(this)) return
        if (System.currentTimeMillis() - lastClickAt < CLICK_COOLDOWN_MS) return

        // The share sheet is its own window: the active window is the page underneath, which is
        // what the dump showed. Every window is searched, and the one the row came from is named.
        lastPackage = packageName
        Settings.setLastSharePackage(this, packageName)

        val found = findCopyRowAnywhere()
        if (found == null) {
            // No label to match - Facebook Lite exposes none. The taught point is the route.
            val root = appWindowRoot()
            if (root != null && hasClickable(root)) {
                val spot = CopyPoint.get(this, packageName)
                if (spot != null) {
                    tapPoint(spot)
                } else {
                    showTeachOverlay(packageName)
                }
                return
            }
            Diagnostics.setDump(inspect(packageName))
            return
        }
        val row = found.node
        val score = ShareSheet.score(
            row.text?.toString() ?: row.contentDescription?.toString(),
            row.viewIdResourceName
        )
        if (!ShareSheet.shouldClick(score)) {
            Diagnostics.setDump(inspect(packageName))
            return
        }
        // The label sits in a text view; the thing that takes a tap is the row around it.
        val target = clickableAround(row) ?: row
        if (!target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            Diagnostics.setDump(inspect(packageName))
            return
        }

        val stamp = System.currentTimeMillis()
        lastClickAt = stamp

        // Only a clip written after that stamp counts; anything else is "copy_stale", not a video.
        Clipboard.readUntilFresh(this, stamp) { result ->
            val text = (result as? Clipboard.Result.Fresh)?.text
            if (text == null) {
                Diagnostics.set(
                    if (result is Clipboard.Result.Stale) Diagnostics.STALE else Diagnostics.NO_CLIPBOARD
                )
                return@readUntilFresh
            }
            val link = ShareLinks.linkFromClip(text)
            if (link == null) {
                Diagnostics.set(Diagnostics.NOT_ALLOWED)
                return@readUntilFresh
            }
            if (link == lastLink) return@readUntilFresh
            lastLink = link
            Diagnostics.set(Diagnostics.PLAYING)
            scope.launch {
                // On the device only: nothing about his links is sent anywhere.
                val answer = runCatching {
                    withContext(Dispatchers.IO) { Device.resolve(link) }
                }.getOrNull()
                if (answer != null && answer.ok && answer.stream.isNotBlank()) {
                    Settings.setLastLink(this@ChoufAccessibilityService, link)
                    BubbleService.startGlass(this@ChoufAccessibilityService, answer.stream, answer.alt)
                } else {
                    // The link arrived and the clipboard was read: the page is what did not
                    // answer, and "not supported" is the honest of the lines he asked for.
                    Diagnostics.set(Diagnostics.NOT_ALLOWED)
                }
            }
        }
    }

    private fun appWindowRoot(): AccessibilityNodeInfo? {
        val windows = runCatching { windows }.getOrNull().orEmpty()
        for (window in windows) {
            val root = runCatching { window.root }.getOrNull() ?: continue
            if (isTargetWindow(root)) return root
        }
        return null
    }

    /** One tap at a stored point, with the freshness stamp around it. */
    private fun tapPoint(spot: CopyPoint.Spot) {
        val metrics = resources.displayMetrics
        val point = CopyPoint.denormalize(spot, metrics.widthPixels, metrics.heightPixels)
        val path = android.graphics.Path().apply { moveTo(point.x, point.y) }
        val gesture = android.accessibilityservice.GestureDescription.Builder()
            .addStroke(
                android.accessibilityservice.GestureDescription.StrokeDescription(path, 0L, 60L)
            )
            .build()
        val stamp = System.currentTimeMillis()
        lastClickAt = stamp
        val sent = runCatching {
            dispatchGesture(gesture, null, null)
        }.getOrDefault(false)
        if (!sent) {
            Diagnostics.set(Diagnostics.NO_CLIPBOARD)
            return
        }
        // A tap that lands wrong hands us an old clip; the stamp refuses it.
        Clipboard.readUntilFresh(this, stamp) { result -> handleClip(result) }
    }

    private fun handleClip(result: Clipboard.Result) {
        val text = (result as? Clipboard.Result.Fresh)?.text
        if (text == null) {
            Diagnostics.set(
                if (result is Clipboard.Result.Stale) Diagnostics.STALE else Diagnostics.NO_CLIPBOARD
            )
            return
        }
        val link = ShareLinks.linkFromClip(text)
        if (link == null) {
            Diagnostics.set(Diagnostics.NOT_ALLOWED)
            return
        }
        if (link == lastLink) return
        lastLink = link
        Diagnostics.set(Diagnostics.PLAYING)
        scope.launch {
            val answer = runCatching {
                withContext(Dispatchers.IO) { Device.resolve(link) }
            }.getOrNull()
            if (answer != null && answer.ok && answer.stream.isNotBlank()) {
                Settings.setLastLink(this@ChoufAccessibilityService, link)
                BubbleService.startGlass(this@ChoufAccessibilityService, answer.stream, answer.alt)
            } else {
                Diagnostics.set(Diagnostics.NOT_ALLOWED)
            }
        }
    }

    /**
     * Ask him once: tap the copy row, and that point is kept for this app.
     *
     * The overlay is an accessibility overlay, not a system-alert window, so it needs nothing
     * beyond the service he already turned on. It is one line of text and it takes one tap.
     */
    private fun showTeachOverlay(packageName: String) {
        if (teaching) return
        val manager = getSystemService(WINDOW_SERVICE) as? android.view.WindowManager ?: return
        teaching = true
        Diagnostics.set(Diagnostics.TEACH)
        val view = android.widget.FrameLayout(this).apply {
            setBackgroundColor(0x66000000)
            addView(
                android.widget.TextView(this@ChoufAccessibilityService).apply {
                    text = Diagnostics.TEACH
                    setTextColor(android.graphics.Color.WHITE)
                    textSize = 15f
                    gravity = android.view.Gravity.CENTER
                    setPadding(48, 0, 48, 0)
                },
                android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                    android.view.Gravity.CENTER
                )
            )
            setOnTouchListener { _, event ->
                if (event.action == android.view.MotionEvent.ACTION_UP) {
                    val metrics = resources.displayMetrics
                    CopyPoint.normalize(
                        event.rawX,
                        event.rawY,
                        metrics.widthPixels,
                        metrics.heightPixels
                    )?.let { spot ->
                        CopyPoint.save(this@ChoufAccessibilityService, packageName, spot)
                        removeTeachOverlay()
                        // The tap he just made counts: tap the same point again, now with the
                        // freshness stamp, so this first attempt works.
                        tapPoint(spot)
                    }
                }
                true
            }
        }
        val params = android.view.WindowManager.LayoutParams(
            android.view.WindowManager.LayoutParams.MATCH_PARENT,
            android.view.WindowManager.LayoutParams.MATCH_PARENT,
            android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            android.graphics.PixelFormat.TRANSLUCENT
        )
        runCatching { manager.addView(view, params) }
        teachOverlay = view
    }

    private fun removeTeachOverlay() {
        teachOverlay?.let {
            val manager = getSystemService(WINDOW_SERVICE) as? android.view.WindowManager
            runCatching { manager?.removeView(it) }
        }
        teachOverlay = null
        teaching = false
    }

    private class Match(val node: AccessibilityNodeInfo, val windowType: Int)

    /**
     * The copy row, from any window the service can see, newest first.
     *
     * A share sheet on modern Android is an application window of its own, so the active window
     * root never contains it. Application and application-attached windows are the ones that can
     * carry it; a row found elsewhere is not taken.
     */
    private fun findCopyRowAnywhere(): Match? {
        val windows = runCatching { windows }.getOrNull().orEmpty()
        for (window in windows) {
            val type = window.type
            if (type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
            val root = runCatching { window.root }.getOrNull() ?: continue
            // Only the app's own windows. The dump showed the search landing in the notification
            // shade while Facebook's window sat beside it.
            if (!isTargetWindow(root)) continue
            val row = findCopyRow(root) ?: continue
            return Match(row, type)
        }
        return null
    }

    /**
     * One line per window the service can see: its type, and whether its root holds anything
     * clickable at all. That is what tells a window we may not read from one whose rows carry
     * no labels.
     */
    private fun windowLines(): List<String> {
        val windows = runCatching { windows }.getOrNull().orEmpty()
        return windows.map { window ->
            val root = runCatching { window.root }.getOrNull()
            val clickable = root != null && hasClickable(root)
            val name = runCatching { root?.packageName?.toString() }.getOrNull().orEmpty()
            typeName(window.type) + ": " + (if (name.isBlank()) "؟" else name) + ": " +
                if (clickable) "نقر" else "لا"
        }
    }

    private fun isTargetWindow(root: AccessibilityNodeInfo): Boolean {
        val name = runCatching { root.packageName?.toString() }.getOrNull().orEmpty()
        return name in TARGETS || name in ShareSheet.SHEET_PACKAGES
    }

    private fun hasClickable(root: AccessibilityNodeInfo): Boolean {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var walked = 0
        while (queue.isNotEmpty() && walked < 400) {
            val node = queue.removeFirst()
            walked++
            if (node.isClickable) return true
            for (index in 0 until node.childCount) {
                node.getChild(index)?.let { queue.add(it) }
            }
        }
        return false
    }

    private fun typeName(type: Int): String = when (type) {
        AccessibilityWindowInfo.TYPE_APPLICATION -> "تطبيق"
        AccessibilityWindowInfo.TYPE_INPUT_METHOD -> "لوحة"
        AccessibilityWindowInfo.TYPE_SYSTEM -> "نظام"
        AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY -> "طبقة"
        AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER -> "تقسيم"
        else -> "أخرى"
    }

    /**
     * A short dump of every window the service can see: how many nodes were walked, the first
     * three labels with their resource ids, and whether anything at all can be clicked.
     */
    private fun inspect(packageName: String): String {
        val samples = ArrayList<Diagnostics.Sample>()
        var walked = 0
        var clickable = false
        val windows = runCatching { windows }.getOrNull().orEmpty()
        for (window in windows) {
            val root = runCatching { window.root }.getOrNull() ?: continue
            if (!isTargetWindow(root)) continue
            val queue = ArrayDeque<AccessibilityNodeInfo>()
            queue.add(root)
            while (queue.isNotEmpty() && walked < 400) {
                val node = queue.removeFirst()
                walked++
                if (node.isClickable) clickable = true
                val label = node.text?.toString() ?: node.contentDescription?.toString()
                if (!label.isNullOrBlank() && samples.size < 3) {
                    samples.add(Diagnostics.Sample(label.trim(), node.viewIdResourceName))
                }
                for (index in 0 until node.childCount) {
                    node.getChild(index)?.let { queue.add(it) }
                }
            }
        }
        return Diagnostics.format(packageName, windowLines(), walked, samples, clickable)
    }

    /**
     * A short dump of the tree: how many nodes were walked, the first three labels with their
     * resource ids, and whether anything at all can be clicked.
     */
    /** Every label in the window, so the share label beside the copy row can be found. */
    private fun collect(root: AccessibilityNodeInfo, label: (AccessibilityNodeInfo) -> String?): List<String?> {
        val out = ArrayList<String?>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 400) {
            val node = queue.removeFirst()
            visited++
            label(node)?.let { out.add(it) }
            for (index in 0 until node.childCount) {
                node.getChild(index)?.let { queue.add(it) }
            }
        }
        return out
    }

    /** The class names of the row and everything above it: the dialog or sheet it lives in. */
    private fun ancestorsOf(root: AccessibilityNodeInfo, row: AccessibilityNodeInfo): List<String?> {
        val out = ArrayList<String?>()
        out.add(row.className?.toString())
        var node: AccessibilityNodeInfo? = row
        var depth = 0
        while (node != null && depth < 12) {
            val parent = node.parent ?: break
            out.add(parent.className?.toString())
            node = parent
            depth++
        }
        out.add(root.className?.toString())
        return out
    }

    /** The nearest ancestor that takes a tap, which is the row around the label. */
    private fun clickableAround(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 6) {
            if (current.isClickable) return current
            current = current.parent
            depth++
        }
        return null
    }

    private fun findCopyRow(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 400) {
            val node = queue.removeFirst()
            visited++
            val score = ShareSheet.score(
                node.text?.toString() ?: node.contentDescription?.toString(),
                node.viewIdResourceName
            )
            if (score >= ShareSheet.SCORE_EXACT_LABEL) return node
            for (index in 0 until node.childCount) {
                node.getChild(index)?.let { queue.add(it) }
            }
        }
        return null
    }

    private val TARGETS = setOf(
        "com.facebook.lite",
        "com.facebook.katana",
        "com.instagram.android"
    )
}
