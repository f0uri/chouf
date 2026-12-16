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
        if (!row.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return
        lastClickAt = System.currentTimeMillis()

        // The clip is written a moment after the click, and the window has to hold focus first.
        Clipboard.read(this) { text ->
            val link = ShareLinks.linkFromClip(text)
            if (link == null || link == lastLink) return@read
            lastLink = link
            scope.launch {
                val answer = runCatching {
                    withContext(Dispatchers.IO) { Resolve.link(this@ChoufAccessibilityService, link) }
                }.getOrNull()
                if (answer != null && answer.ok && answer.stream.isNotBlank()) {
                    Settings.setLastLink(this@ChoufAccessibilityService, link)
                    BubbleService.startGlass(this@ChoufAccessibilityService, answer.stream, answer.alt)
                }
            }
        }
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
