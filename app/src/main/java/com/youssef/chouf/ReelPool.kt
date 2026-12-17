package com.youssef.chouf

import android.content.Context

/**
 * The reels this phone has to play, and the ones it has already played.
 *
 * A pool rather than a feed: the ids are collected ahead of time - the ones that ship with the app
 * and the ones the archive hands back - and a reel is resolved only when it is about to play,
 * because its media address is signed and expires in a few days. What was shown stays shown, so
 * the same reel never comes back.
 */
object ReelPool {

    private const val PREFS = "chouf_reels"
    private const val KEY_IDS = "ids"
    private const val KEY_SHOWN = "shown"
    private const val LOW = 40

    fun ids(context: Context): List<String> =
        read(context, KEY_IDS).split(',').filter { it.isNotBlank() }

    fun shown(context: Context): Set<String> =
        read(context, KEY_SHOWN).split(',').filter { it.isNotBlank() }.toSet()

    /** Adds what is new, oldest first, and reports how many were taken. */
    fun add(context: Context, ids: List<String>): Int {
        val kept = ids(context)
        val known = kept.toHashSet()
        var added = 0
        val next = ArrayList(kept)
        for (id in ids) {
            if (id.isBlank() || !known.add(id)) continue
            next.add(id)
            added++
        }
        if (added > 0) write(context, KEY_IDS, next.take(20_000).joinToString(","))
        return added
    }

    fun markShown(context: Context, id: String) {
        if (id.isBlank()) return
        val now = shown(context).toMutableSet()
        if (!now.add(id)) return
        write(context, KEY_SHOWN, now.toList().takeLast(5_000).joinToString(","))
    }

    /** An id whose page carried no media: it leaves the pool and does not come back. */
    fun drop(context: Context, id: String) {
        val kept = ids(context)
        if (id !in kept) return
        write(context, KEY_IDS, kept.filterNot { it == id }.joinToString(","))
        markShown(context, id)
    }

    /** The next ids to play, none of them already shown. */
    fun take(context: Context, count: Int): List<String> {
        val seen = shown(context)
        return ids(context).asSequence().filter { it !in seen }.take(count).toList()
    }

    /** True when there is little left to play and the archive is worth asking. */
    fun low(context: Context): Boolean = take(context, LOW).size < LOW

    /** The first open of the app: what ships with it becomes the pool. */
    fun seed(context: Context) {
        if (ids(context).isEmpty()) add(context, ReelSeeds.bundled)
    }

    private fun read(context: Context, key: String): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key, "").orEmpty()

    private fun write(context: Context, key: String, value: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(key, value).apply()
    }
}
