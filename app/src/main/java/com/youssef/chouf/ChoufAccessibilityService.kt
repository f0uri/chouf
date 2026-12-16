package com.youssef.chouf

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The share sheet, without the paste.
 *
 * Restricted to the three Facebook-family packages in its configuration, this service watches for
 * the sheet's "copy link" row and clicks it, then reads the clipboard through a briefly focusable
 * window and hands the link to the player in the layer.
 *
 * It only acts while the layer is switched on: an automation that clicks inside Facebook whenever
 * it likes would be a worse neighbour than one that works when he asked it to.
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
        if (packageName !in TARGETS) return
        // Nothing is clicked unless he has armed the layer with the bubble.
        if (!Settings.glassWanted(this)) return
        if (System.currentTimeMillis() - lastClickAt < CLICK_COOLDOWN_MS) return

        val root = rootInActiveWindow ?: return
        val row = findCopyRow(root) ?: return
        // The row alone is not enough: the window has to be a share sheet, with a share label in
        // it and a dialog or sheet container above the row, before anything is tapped.
        val labels = collect(root) { node -> node.text?.toString() ?: node.contentDescription?.toString() }
        val containers = ancestorsOf(root, row)
        if (!ShareSheet.shouldClick(row.text?.toString() ?: row.contentDescription?.toString(), labels, containers)) return
        if (!row.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return
        val clickedAt = System.currentTimeMillis()
        lastClickAt = clickedAt

        // The clip is written a moment after the click, and the window has to hold focus first.
        Clipboard.read(this) { clip ->
            // A clip that was already there before the tap is not the link he shared.
            if (clip.at < clickedAt) return@read
            val link = ShareLinks.linkFromClip(clip.text)
            if (link == null || link == lastLink) return@read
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
            val parent = node.parent
            if (parent == null) break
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
            val label = node.text?.toString() ?: node.contentDescription?.toString()
            if (ShareLinks.isCopyLabel(label)) return node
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
