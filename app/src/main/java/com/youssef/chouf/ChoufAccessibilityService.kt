package com.youssef.chouf

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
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
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var lastClickAt = 0L
    private var lastLink = ""
    private var shareLabelSeen = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = true
    }

    override fun onDestroy() {
        connected = false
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

        val root = rootInActiveWindow ?: return
        val labels = collect(root) { node -> node.text?.toString() ?: node.contentDescription?.toString() }

        // The app's own window: watch for the share label, and never tap anything here.
        if (!sheetOnScreen) {
            if (labels.any { ShareSheet.isShareLabel(it) }) shareLabelSeen = true
            return
        }
        // The share sheet: a weak match waits for the next event instead of guessing.
        if (System.currentTimeMillis() - lastClickAt < CLICK_COOLDOWN_MS) return
        val row = findCopyRow(root) ?: return
        val score = ShareSheet.score(
            row.text?.toString() ?: row.contentDescription?.toString(),
            row.viewIdResourceName
        )
        val containers = ancestorsOf(root, row)
        val dialog = containers.any { ShareSheet.isContainer(it) }
        if (!ShareSheet.shouldClick(score, sheetOnScreen, shareLabelSeen, dialog)) return
        if (!row.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return

        val stamp = System.currentTimeMillis()
        lastClickAt = stamp
        shareLabelSeen = false

        // Only a clip written after that stamp counts; anything else is "copy_stale", not a video.
        Clipboard.readUntilFresh(this, stamp) { result ->
            val text = (result as? Clipboard.Result.Fresh)?.text
            if (text == null) {
                Toast.makeText(this, "لم نقرأ الرابط من الحافظة", Toast.LENGTH_SHORT).show()
                return@readUntilFresh
            }
            val link = ShareLinks.linkFromClip(text) ?: return@readUntilFresh
            if (link == lastLink) return@readUntilFresh
            lastLink = link
            scope.launch {
                // On the device only: nothing about his links is sent anywhere.
                val answer = runCatching {
                    withContext(Dispatchers.IO) { Device.resolve(link) }
                }.getOrNull()
                if (answer != null && answer.ok && answer.stream.isNotBlank()) {
                    Settings.setLastLink(this@ChoufAccessibilityService, link)
                    BubbleService.startGlass(this@ChoufAccessibilityService, answer.stream, answer.alt)
                }
            }
        }
    }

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
            if (score >= ShareSheet.THRESHOLD) return node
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
