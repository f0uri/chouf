package com.youssef.chouf

import android.util.Log

/**
 * The three gaps that decide how fast a link plays, printed to logcat under one tag.
 *
 * Nothing here changes behaviour: it only records when the tap happened, when the page answered,
 * when the address was chosen and when the first frame was drawn. Filter logcat by "Chouf".
 */
object Timing {

    private const val TAG = "Chouf"

    @Volatile
    private var tapAt = 0L

    @Volatile
    private var chosenAt = 0L

    fun tap() {
        tapAt = System.currentTimeMillis()
        chosenAt = 0L
        Log.i(TAG, "tap")
    }

    /** How long the page took to answer, and how long it took to read. */
    fun page(responseMs: Long, readMs: Long) {
        Log.i(TAG, "page answered in ${responseMs}ms, read in ${readMs}ms")
    }

    fun chosen(ms: Long) {
        chosenAt = System.currentTimeMillis()
        Log.i(TAG, "address chosen in ${ms}ms (${sinceTap()}ms from tap)")
    }

    fun refused(reason: String, ms: Long) {
        Log.i(TAG, "no address: $reason after ${ms}ms (${sinceTap()}ms from tap)")
    }

    fun firstFrame() {
        val now = System.currentTimeMillis()
        val fromChosen = if (chosenAt == 0L) -1L else now - chosenAt
        Log.i(TAG, "first frame in ${fromChosen}ms from the address (${sinceTap()}ms from tap)")
    }

    fun twin(used: Boolean, ms: Long) {
        Log.i(TAG, "twin ${if (used) "used" else "skipped"} after ${ms}ms")
    }

    private fun sinceTap(): Long = if (tapAt == 0L) -1L else System.currentTimeMillis() - tapAt
}
