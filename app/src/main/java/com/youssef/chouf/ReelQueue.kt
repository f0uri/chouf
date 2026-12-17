package com.youssef.chouf

/**
 * The feed's order, and the promise that nothing plays twice.
 *
 * Ids are appended as windows arrive, an id already seen is dropped, and the caller is told when
 * it is close enough to the end to ask for another window. The last id it has not shown is what a
 * re-seed starts from.
 */
class ReelQueue(private val seed: List<String> = emptyList(), private val threshold: Int = 2) {

    private val order = ArrayList<String>()
    private val seen = HashSet<String>()

    init {
        append(seed)
    }

    val size: Int get() = order.size

    fun ids(): List<String> = order.toList()

    fun idAt(index: Int): String? = order.getOrNull(index)

    /** Adds what has not been seen, in order, and reports how many were new. */
    fun append(ids: List<String>): Int {
        var added = 0
        for (id in ids) {
            if (id.isBlank()) continue
            if (!seen.add(id)) continue
            order.add(id)
            added++
        }
        return added
    }

    /** True when the pager is near the end and another window should be fetched. */
    fun needsMore(index: Int): Boolean = index >= order.size - threshold

    /** The id a re-seed starts from: the last one he has not been shown yet. */
    fun reseedFrom(index: Int): String? {
        for (i in index + 1 until order.size) {
            order.getOrNull(i)?.let { return it }
        }
        return order.lastOrNull()
    }

    fun contains(id: String): Boolean = seen.contains(id)

    /** An id that turned out to carry nothing is taken out of the order, for good. */
    fun drop(id: String): Boolean {
        if (!order.remove(id)) return false
        seen.remove(id)
        return true
    }
}
