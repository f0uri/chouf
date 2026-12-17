package com.youssef.chouf

/**
 * Which address to try next when a reel will not play.
 *
 * A reel page gives two addresses for the same video - the high one first and the standard one
 * under it - and the high one is not always a codec the phone can decode: one of four reels tested
 * on the live path was VP9. Retrying the same address after a refetch therefore has no way out on
 * such a device, so the order is: every address once, then read the page again and every address
 * once more, then stop and say so.
 *
 * This holds no player and no network: it is the order, so it can be tested.
 */
class ReelPlayback(candidates: List<String>) {

    private val addresses = ArrayList<String>()

    var index = 0
        private set

    private var refetched = false

    init {
        addresses.addAll(candidates.filter { it.isNotBlank() }.distinct())
    }

    /** The address to play now, or null when there is nothing to play. */
    fun current(): String? = addresses.getOrNull(index)

    /** How many addresses the current list holds. */
    fun size(): Int = addresses.size

    /** An attempt failed: the next address, the page read again, or nothing left to try. */
    fun failed(): Step {
        if (index + 1 < addresses.size) {
            index++
            return Step.Play(addresses[index])
        }
        if (!refetched) {
            refetched = true
            return Step.Refetch
        }
        return Step.GiveUp
    }

    /** The page was read again: the fresh addresses start the chain over, once. */
    fun refreshed(candidates: List<String>): Step {
        val fresh = candidates.filter { it.isNotBlank() }.distinct()
        if (fresh.isEmpty()) return Step.GiveUp
        addresses.clear()
        addresses.addAll(fresh)
        index = 0
        return Step.Play(addresses[0])
    }

    sealed interface Step {
        /** Play this address. */
        data class Play(val url: String) : Step

        /** Read the reel's page again and use what it gives. */
        data object Refetch : Step

        /** Nothing worked. */
        data object GiveUp : Step
    }
}
