package com.youssef.chouf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which path a pasted address takes.
 *
 * A page video can play in our player; a reel cannot, and the app must know the difference
 * before it promises anything. A share link is the one the phone hands out and it points at a
 * reel as often as not, so it is not assumed to be a page.
 */
class LinksTest {

    @Test
    fun aPageVideoIsAPageLink() {
        assertEquals(LinkKind.PAGE, Links.classify("https://www.facebook.com/cnn/videos/10155529876156509/"))
        assertEquals(LinkKind.PAGE, Links.classify("https://www.facebook.com/watch/?v=10153231379946729"))
    }

    @Test
    fun aReelIsItsOwnKind() {
        assertEquals(LinkKind.REEL, Links.classify("https://www.facebook.com/reel/1831154631431993/"))
    }

    @Test
    fun aShareLinkIsNotAssumedToBeAPage() {
        assertEquals(LinkKind.UNKNOWN, Links.classify("https://www.facebook.com/share/v/18u9rEiAdR/"))
    }

    @Test
    fun somethingThatIsNotFacebookIsRefusedBeforeTheWorker() {
        assertFalse(Links.looksFacebook("https://youtube.com/watch?v=1"))
        assertFalse(Links.looksFacebook(""))
        assertTrue(Links.looksFacebook("https://www.facebook.com/share/v/18u9rEiAdR/"))
    }
}
