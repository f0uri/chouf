package com.youssef.chouf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reading a media address out of a Facebook page, on the device.
 *
 * The fixtures use the shapes the page has carried: JSON-escaped slashes, the sd/hd pair, the
 * playable_url family, escaped separators inside the query, and a page with no key at all where
 * only a plain address is left to find.
 */
class DeviceTest {

    @Test
    fun theHighestQualityIsChosenAndTheStandardIsKeptUnderIt() {
        val html = """
            {"browser_native_sd_url":"https:\/\/video.xx.fbcdn.net\/v\/sd.mp4?_nc_cat=1&oe=1",
             "browser_native_hd_url":"https:\/\/video.xx.fbcdn.net\/v\/hd.mp4?_nc_cat=1&oe=2"}
        """.trimIndent()

        val chosen = Device.parse(html)

        assertEquals("https://video.xx.fbcdn.net/v/hd.mp4?_nc_cat=1&oe=2", chosen)
        assertEquals(
            "https://video.xx.fbcdn.net/v/sd.mp4?_nc_cat=1&oe=1",
            Device.alternative(html, chosen.orEmpty())
        )
    }

    @Test
    fun aPageWithOnlyOneAddressHasNoAlternative() {
        val html = """{"playable_url":"https:\/\/video.xx.fbcdn.net\/v\/a.mp4"}"""

        assertEquals("https://video.xx.fbcdn.net/v/a.mp4", Device.parse(html))
        assertEquals("", Device.alternative(html, "https://video.xx.fbcdn.net/v/a.mp4"))
    }

    @Test
    fun aLivePlaylistIsAnAddressLikeAnyOther() {
        val html = """{"hls_playlist_url":"https:\/\/video.xx.fbcdn.net\/live\/index.m3u8"}"""

        assertEquals("https://video.xx.fbcdn.net/live/index.m3u8", Device.parse(html))
    }

    @Test
    fun theEscapedSeparatorsAreDecodedInTheAddress() {
        val html = """{"playable_url":"https:\/\/video.xx.fbcdn.net\/v\/a.mp4?token\u003D1\u0026oe\u003D2"}"""

        assertEquals("https://video.xx.fbcdn.net/v/a.mp4?token=1&oe=2", Device.parse(html))
    }

    @Test
    fun aPageWithNoKeyStillGivesUpItsPlainAddress() {
        val html = """
            <html><body><script>var x = "https:\/\/video.xx.fbcdn.net\/o1\/v\/t2\/clip.mp4?x=1";</script>
            <a href="https://example.com/page">no</a></body></html>
        """.trimIndent()

        assertEquals("https://video.xx.fbcdn.net/o1/v/t2/clip.mp4?x=1", Device.parse(html))
    }

    @Test
    fun aPlaylistIsKeptAsAnAddressToo() {
        val html = """<script src="https://video.xx.fbcdn.net/v/playlist.m3u8"></script>"""

        assertEquals("https://video.xx.fbcdn.net/v/playlist.m3u8", Device.parse(html))
    }

    @Test
    fun aPageWithNoMediaAtAllAnswersNothing() {
        assertNull(Device.parse("<html><body>Just a moment...</body></html>"))
        assertNull(Device.parse(null))
        assertTrue(Device.scan("<html><body>Nothing here</body></html>").isEmpty())
    }

    @Test
    fun theDataSavingTwinIsTheSameAddressOnTheOtherHost() {
        assertEquals(
            "https://z-m-video-sea5-1.xx.fbcdn.net/o1/v/a.mp4?token=1",
            Device.dataSaving("https://video-sea5-1.xx.fbcdn.net/o1/v/a.mp4?token=1")
        )
        // An address that is not on the video host has no twin.
        assertNull(Device.dataSaving("https://cdn.example/v/a.mp4"))
    }

    @Test
    fun theChosenAddressPlaysFirstAndTheStandardIsUnderIt() {
        val hd = "https://video-sea5-1.xx.fbcdn.net/o1/v/hd.mp4"
        val sd = "https://video-sea5-1.xx.fbcdn.net/o1/v/sd.mp4"
        val candidates = Play.candidates(hd, sd)

        assertEquals(listOf(hd, sd), candidates)
        // The twin is derived from whichever address is playing, not carried in this list.
        assertTrue(Device.dataSaving(hd)!!.startsWith("https://z-m-video"))
    }

    @Test
    fun aPageThatIsAPhotoSaysWhichPictureItIs() {
        val first = """<meta property="og:image" content="https://scontent.xx.fbcdn.net/v/photo.jpg?x=1&amp;y=2">"""
        val second = """<meta content="https://scontent.xx.fbcdn.net/v/photo2.jpg" property="og:image" />"""

        assertEquals("https://scontent.xx.fbcdn.net/v/photo.jpg?x=1&y=2", Device.photo(first))
        assertEquals("https://scontent.xx.fbcdn.net/v/photo2.jpg", Device.photo(second))
        assertNull(Device.photo("<html><body>no picture</body></html>"))
        assertNull(Device.photo(null))
    }

    @Test
    fun theHostHisPlanResetsIsRewrittenOntoTheOneItCarries() {
        assertEquals(
            "https://www.facebook.com/plugins/video.php?href=abc&show_text=false",
            Device.normalize("https://web.facebook.com/plugins/video.php?href=abc&show_text=false")
        )
        assertEquals(
            "https://m.facebook.com/reel/123/",
            Device.normalize("https://mbasic.facebook.com/reel/123/")
        )
        assertEquals(
            "https://www.facebook.com/watch/?v=9",
            Device.normalize("https://www.facebook.com/watch/?v=9")
        )
        assertEquals("https://example.com/a?b=1", Device.normalize("https://example.com/a?b=1"))
    }

    @Test
    fun theEmbedIsAskedForOnTheHostHisPlanCarries() {
        val embed = Device.embed("https://web.facebook.com/reel/123/")

        assertTrue(embed.startsWith("https://www.facebook.com/plugins/video.php?href="))
        assertTrue(embed.contains("https%3A%2F%2Fwww.facebook.com%2Freel%2F123%2F"))
        assertTrue(embed.contains("autoplay=1"))
    }

    @Test
    fun aReelIsRecognisedInAllThreeShapes() {
        assertTrue(Links.isReel("https://www.facebook.com/reel/1831154631431993/"))
        assertTrue(Links.isReel("https://www.facebook.com/share/r/18u9rEiAdR/"))
        assertTrue(Links.isReel("https://fb.watch/rAbCdEf/"))

        assertEquals(LinkKind.PAGE, Links.classify("https://www.facebook.com/watch/?v=10153231379946729"))
        assertEquals(LinkKind.PAGE, Links.classify("https://www.facebook.com/someone/videos/123456/"))
    }

    @Test
    fun theAddressIsTakenOutOfWhatHePasted() {
        // A share from Facebook is often the address with words around it.
        assertEquals(
            "https://www.facebook.com/watch/?v=9",
            Links.extract("شاهد هذا الفيديو https://www.facebook.com/watch/?v=9")
        )
        assertEquals(
            "https://fb.watch/abc/",
            Links.extract("https://fb.watch/abc/.")
        )
        assertNull(Links.extract("لا يوجد رابط هنا"))
        assertTrue(Links.looksFacebook("شاهد: https://www.facebook.com/reel/1/"))
        assertTrue(!Links.looksFacebook("https://example.com/v/1"))
    }

    @Test
    fun theOneRetryGoesBackToTheAddressThePageGave() {
        val original = "https://video-sea5-1.xx.fbcdn.net/o1/v/a.mp4"
        val twin = "https://z-m-video-sea5-1.xx.fbcdn.net/o1/v/a.mp4"

        assertEquals(original, Media.retryTarget(twin, original))
        // Already on the original, or nothing to go back to: no second try.
        assertNull(Media.retryTarget(original, original))
        assertNull(Media.retryTarget(twin, ""))
    }

    @Test
    fun theShareSheetRowIsRecognisedInBothLanguages() {
        assertTrue(ShareLinks.isCopyLabel("نسخ الرابط"))
        assertTrue(ShareLinks.isCopyLabel("Copy link"))
        assertTrue(ShareLinks.isCopyLabel("COPY LINK"))
        assertTrue(!ShareLinks.isCopyLabel("مشاركة"))
        assertTrue(!ShareLinks.isCopyLabel(null))
    }

    @Test
    fun anOrdinaryCopyDoesNothing() {
        // A bare "copy" row scores nothing at all, wherever it is.
        assertEquals(0, ShareSheet.score("نسخ", null))
        assertEquals(0, ShareSheet.score("copy", "com.facebook.lite:id/some_row"))
        assertTrue(!ShareSheet.shouldClick(0))
        // The exact label is the gate, and only the exact label.
        assertEquals(ShareSheet.SCORE_EXACT_LABEL, ShareSheet.score("نسخ الرابط", null))
        assertTrue(ShareSheet.shouldClick(ShareSheet.SCORE_EXACT_LABEL))
        assertTrue(!ShareSheet.shouldClick(ShareSheet.SCORE_RESOURCE_ID))
    }

    @Test
    fun theOtherRowsInFacebookLitesSheetScoreNothing() {
        assertEquals(0, ShareSheet.score("مشاركة على الموجز", null))
        assertEquals(0, ShareSheet.score("حالة واتساب", null))
        assertEquals(0, ShareSheet.score("الرسائل", null))
        assertEquals(0, ShareSheet.score("واتساب", null))
        assertEquals(0, ShareSheet.score("instagram", null))
        assertEquals(ShareSheet.SCORE_EXACT_LABEL, ShareSheet.score("نسخ الرابط", null))
        assertEquals(ShareSheet.SCORE_EXACT_LABEL, ShareSheet.score("Copy link", null))
    }

    @Test
    fun theEnglishSheetClicksOnlyCopyLink() {
        // His blue app is in English: these are the rows on that sheet, and one of them is ours.
        assertEquals(ShareSheet.SCORE_EXACT_LABEL, ShareSheet.score("Copy link", null))
        listOf("Share now", "Feed", "Public", "Meta AI", "WhatsApp", "Messenger", "Group")
            .forEach { assertEquals(0, ShareSheet.score(it, null)) }
        assertTrue(!ShareSheet.shouldClick(0))
    }

    @Test
    fun theDumpSaysWhatTheServiceActuallySaw() {
        val samples = listOf(
            Diagnostics.Sample("نسخ الرابط", "com.facebook.lite:id/copy_link"),
            Diagnostics.Sample("مشاركة على الموجز", null),
            Diagnostics.Sample("هذا النص طويل جدًا ويجب أن يُقطع", null),
            Diagnostics.Sample("رابع لا يظهر", null)
        )
        val text = Diagnostics.format(
            "com.facebook.lite",
            listOf("تطبيق: نقر", "لوحة: لا"),
            42,
            samples,
            clickable = true
        )

        assertTrue(text.startsWith("com.facebook.lite"))
        assertTrue(text.contains("نافذة: تطبيق: نقر"))
        assertTrue(text.contains("نافذة: لوحة: لا"))
        assertTrue(text.contains("عُقد: 42"))
        // Three samples at most, each cut to twenty characters.
        assertTrue(text.contains("نسخ الرابط | copy_link"))
        assertTrue(text.contains("مشاركة على الموجز"))
        assertTrue(text.contains("هذا النص طويل جدًا و"))
        assertTrue(!text.contains("هذا النص طويل جدًا ويجب"))
        assertTrue(!text.contains("رابع لا يظهر"))
        assertTrue(text.endsWith("قابل للنقر: نعم"))
        assertTrue(
            Diagnostics.format("com.facebook.katana", emptyList(), 3, emptyList(), false)
                .endsWith("قابل للنقر: لا")
        )
    }

    @Test
    fun theTaughtPointIsKeptAsAFractionOfTheScreen() {
        val spot = CopyPoint.normalize(540f, 1200f, 1080, 2400)!!
        assertEquals(0.5f, spot.x, 0.0001f)
        assertEquals(0.5f, spot.y, 0.0001f)
        // The same fraction on another screen size lands in the same relative place.
        val point = CopyPoint.denormalize(spot, 720, 1600)
        assertEquals(360f, point.x, 0.01f)
        assertEquals(800f, point.y, 0.01f)
        // A tap outside the screen is not a point.
        assertNull(CopyPoint.normalize(-5f, 10f, 1080, 2400))
        assertNull(CopyPoint.normalize(10f, 10f, 0, 0))
        // Each app keeps its own.
        assertEquals("point_com.facebook.lite", CopyPoint.key("com.facebook.lite"))
    }

    @Test
    fun aReelPageIsReadAsADesktopBrowserReadsIt() {
        val html = """
            {"video_id":"1831154631431993",
             "browser_native_sd_url":"https:\/\/video-dfw5-1.xx.fbcdn.net\/o1\/v\/sd.mp4?oe=6B291BCA",
             "browser_native_hd_url":"https:\/\/video-dfw5-1.xx.fbcdn.net\/o1\/v\/hd.mp4?oe=6B2924C3"}
        """.trimIndent()

        val reel = Reels.parse(html)!!

        assertEquals("1831154631431993", reel.id)
        assertEquals(0x6B2924C3L, reel.expiresAt)
        // The highest quality first, the standard one under it.
        assertTrue(reel.addresses().first().contains("/hd.mp4"))
        assertTrue(reel.addresses().last().contains("/sd.mp4"))
        // A page with no address is not a reel.
        assertNull(Reels.parse("<html>nothing</html>"))
    }

    @Test
    fun aPageWithNeighboursGivesEveryReelInItsOwnOrder() {
        fun block(id: String, sd: String, hd: String) = """
            "dash_manifest_url":"https://www.facebook.com/dash_mpd_debug.mpd?v=$id&dummy=.mpd",
            "browser_native_sd_url":"https:\/\/video-dfw5-1.xx.fbcdn.net\/$sd?oe=6B290B55",
            "browser_native_hd_url":"https:\/\/video-dfw5-1.xx.fbcdn.net\/$hd?oe=6B25008C"
        """.trimIndent()
        val html = listOf(
            block("682865820350105", "a.mp4", "a-hd.mp4"),
            block("1477351986513354", "b.mp4", "b-hd.mp4"),
            block("1302909287860907", "c.mp4", "c-hd.mp4")
        ).joinToString(",")

        val reels = Reels.window(html)

        assertEquals(listOf("682865820350105", "1477351986513354", "1302909287860907"), reels.map { it.id })
        assertTrue(reels[1].hd.contains("b-hd.mp4"))
        assertTrue(reels[1].sd.contains("b.mp4"))
        // A page with one reel is a window of one, not an error.
        assertEquals(1, Reels.window(block("1831154631431993", "x.mp4", "x-hd.mp4")).size)
        assertEquals(0, Reels.window("<html>nothing</html>").size)
    }

    @Test
    fun aPastedLinkGivesItsReelId() {
        assertEquals("1831154631431993", Reels.idFromLink("https://www.facebook.com/reel/1831154631431993/"))
        assertEquals("10153231379946729", Reels.idFromLink("https://www.facebook.com/watch/?v=10153231379946729"))
        assertEquals("123456789012345", Reels.idFromLink("https://www.facebook.com/someone/videos/123456789012345/"))
        assertNull(Reels.idFromLink("https://example.com/reel/123456789012345/"))
        assertNull(Reels.idFromLink(""))
    }

    @Test
    fun theFeedNeverShowsTheSameReelTwice() {
        val queue = ReelQueue(listOf("a1", "b2"))

        assertEquals(0, queue.append(listOf("a1", "b2")))
        assertEquals(2, queue.append(listOf("c3", "c3", "d4")))
        assertEquals(listOf("a1", "b2", "c3", "d4"), queue.ids())
        // Near the end, the pager asks for more.
        assertTrue(queue.needsMore(2))
        assertTrue(!queue.needsMore(0))
        // A re-seed starts from the last one he has not been shown.
        assertEquals("d4", queue.reseedFrom(2))
    }

    @Test
    fun aStaleClipIsRefused() {
        assertTrue(Clipboard.isFresh(clipAt = 2_000L, stamp = 1_000L))
        assertTrue(Clipboard.isFresh(clipAt = 1_000L, stamp = 1_000L))
        assertTrue(!Clipboard.isFresh(clipAt = 900L, stamp = 1_000L))
        assertTrue(!Clipboard.isFresh(clipAt = 0L, stamp = 1_000L))
    }

    @Test
    fun aHostIsAllowedOnlyWhenItIsParsedAndExact() {
        assertTrue(ShareLinks.isAllowed("https://www.facebook.com/reel/1/"))
        assertTrue(ShareLinks.isAllowed("https://m.facebook.com/watch/?v=1"))
        assertTrue(ShareLinks.isAllowed("https://mbasic.facebook.com/reel/1/"))
        assertTrue(ShareLinks.isAllowed("https://fb.watch/abc/"))
        assertTrue(ShareLinks.isAllowed("https://www.instagram.com/reel/xyz/"))
        // A query string cannot smuggle a host in.
        assertTrue(!ShareLinks.isAllowed("https://evil.example/?next=facebook.com"))
        assertTrue(!ShareLinks.isAllowed("https://facebook.com.evil.example/reel/1/"))
        assertTrue(!ShareLinks.isAllowed("https://facebook.com@evil.example/reel/1/"))
        assertTrue(!ShareLinks.isAllowed("ftp://facebook.com/reel/1/"))
        assertTrue(!ShareLinks.isAllowed("not a url"))
    }

    @Test
    fun sharingOneReelStillGivesTheLink() {
        assertEquals(
            "https://www.facebook.com/reel/1831154631431993/",
            ShareLinks.linkFromClip("شاهد هذا الريل https://www.facebook.com/reel/1831154631431993/")
        )
    }

    @Test
    fun onlyTheThreeHostsComeBackFromTheClipboard() {
        assertEquals(
            "https://www.facebook.com/reel/1/",
            ShareLinks.linkFromClip("نسخ: https://www.facebook.com/reel/1/")
        )
        assertEquals("https://fb.watch/abc/", ShareLinks.linkFromClip("https://fb.watch/abc/"))
        assertEquals(
            "https://www.instagram.com/reel/xyz/",
            ShareLinks.linkFromClip("https://www.instagram.com/reel/xyz/")
        )
        assertNull(ShareLinks.linkFromClip("https://example.com/v/1"))
        assertNull(ShareLinks.linkFromClip(""))
    }

    @Test
    fun theUserAgentIsTheOneFacebookAnswers() {
        assertTrue(Ua.FB.contains("[FBAN/EMA;FBLC/ar_AR;FB_WAB/368.0.0.5.95]"))
        assertTrue(Ua.FB.contains("Chrome/88.0.4324.93"))
        assertTrue(Ua.DESKTOP.contains("Windows NT 10.0"))
    }
}
