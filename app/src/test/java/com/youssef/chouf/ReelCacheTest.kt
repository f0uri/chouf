package com.youssef.chouf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Five minutes, in memory, and never a stale address. */
class ReelCacheTest {

    @Test
    fun anAddressIsServedInsideTheWindowAndDroppedAfterIt() {
        ReelCache.clear()
        ReelCache.put("682865820350105", "https://video/a.mp4", "https://video/b.mp4", "https://video/c.mp4", now = 1_000L)

        assertEquals("https://video/a.mp4", ReelCache.get("682865820350105", now = 1_000L + 60_000L)?.stream)
        // 299 s is still inside five minutes.
        assertEquals("https://video/a.mp4", ReelCache.get("682865820350105", now = 1_000L + 299_000L)?.stream)
        // 300 s is not.
        assertNull(ReelCache.get("682865820350105", now = 1_000L + 300_000L))
    }

    @Test
    fun aDroppedEntryIsGone() {
        ReelCache.clear()
        ReelCache.put("1477351986513354", "https://video/a.mp4", "", "", now = 0L)
        ReelCache.drop("1477351986513354")
        assertNull(ReelCache.get("1477351986513354", now = 0L))
    }

    @Test
    fun anEmptyAddressIsNeverStored() {
        ReelCache.clear()
        ReelCache.put("x", "", "", "", now = 0L)
        assertNull(ReelCache.get("x", now = 0L))
    }
}
