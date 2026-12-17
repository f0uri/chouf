package com.youssef.chouf

/**
 * A resolved reel, kept for five minutes in memory.
 *
 * Opening the same reel twice inside that window should not cost a second page read, and the
 * prefetch that starts while he is still looking at the screen lands here so the tap finds it
 * ready. It is deliberately short: the media addresses are signed and expire, so an entry that
 * outlived the window is dropped rather than served, and an entry that comes back 403 or 410, or
 * that fails to play, is dropped the moment we know.
 */
object ReelCache {

    private const val TTL_MS = 5 * 60_000L

    data class Entry(
        val id: String,
        val stream: String,
        val alt: String,
        val high: String,
        val at: Long
    )

    private val entries = HashMap<String, Entry>()

    fun put(id: String, stream: String, alt: String, high: String, now: Long = System.currentTimeMillis()) {
        if (id.isBlank() || stream.isBlank()) return
        entries[id] = Entry(id, stream, alt, high, now)
    }

    /** The entry for [id], or null when there is none or it is older than the window. */
    fun get(id: String, now: Long = System.currentTimeMillis()): Entry? {
        val entry = entries[id] ?: return null
        if (now - entry.at >= TTL_MS) {
            entries.remove(id)
            return null
        }
        return entry
    }

    fun drop(id: String) {
        if (id.isNotBlank()) entries.remove(id)
    }

    fun clear() = entries.clear()
}
