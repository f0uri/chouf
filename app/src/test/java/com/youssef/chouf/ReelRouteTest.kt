package com.youssef.chouf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Which links go to the scraper, and which do not. */
class ReelRouteTest {

    @Test
    fun aReelLinkGoesToTheScraperWithItsOwnId() {
        assertEquals("682865820350105", ReelRoute.idFor("https://www.facebook.com/reel/682865820350105/"))
        assertEquals("682865820350105", ReelRoute.idFor("https://www.facebook.com/reels/682865820350105"))
        // The link as it arrives from a share sheet, with words around it.
        assertEquals("682865820350105", ReelRoute.idFor("شوف هذا https://www.facebook.com/reel/682865820350105/ رائع"))
    }

    @Test
    fun aPageVideoKeepsThePagePath() {
        // A /videos/ or /watch/ link is a page video, not a reel: it resolves through the page,
        // which is the path that works for it. Sending it to the scraper would be a substitute.
        assertNull(ReelRoute.idFor("https://www.facebook.com/watch/?v=10153231379946729"))
        assertNull(ReelRoute.idFor("https://www.facebook.com/someone/videos/123456789012345/"))
    }

    @Test
    fun anythingElseDoesNot() {
        assertNull(ReelRoute.idFor("https://example.com/reel/682865820350105/"))
        assertNull(ReelRoute.idFor("https://www.facebook.com/somepage"))
        assertNull(ReelRoute.idFor(""))
        assertNull(ReelRoute.idFor(null))
    }
}
