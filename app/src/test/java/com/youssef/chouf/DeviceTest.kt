package com.youssef.chouf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reading a stream address out of a Facebook page, on the device.
 *
 * The fixtures use the shapes the page has carried: JSON-escaped slashes, the sd/hd pair, the
 * playable_url family, and the same address written twice. The order is the app's own decision:
 * the standard quality is h264 and plays, the high quality has come back vp9 and av1.
 */
class DeviceTest {

    @Test
    fun theStandardQualityIsChosenBeforeTheHighOne() {
        val html = """
            {"browser_native_hd_url":"https:\/\/video.xx.fbcdn.net\/v\/hd.mp4?_nc_cat=1&oe=2",
             "browser_native_sd_url":"https:\/\/video.xx.fbcdn.net\/v\/sd.mp4?_nc_cat=1&oe=1"}
        """.trimIndent()

        val urls = Device.parseStreams(html)

        assertEquals("https://video.xx.fbcdn.net/v/sd.mp4?_nc_cat=1&oe=1", urls.first())
        assertTrue(urls.any { it.endsWith("hd.mp4?_nc_cat=1&oe=2") })
    }

    @Test
    fun theSameAddressTwiceIsKeptOnce() {
        val html = """
            {"playable_url":"https:\/\/video.xx.fbcdn.net\/v\/a.mp4","sd_src":"https:\/\/video.xx.fbcdn.net\/v\/a.mp4"}
        """.trimIndent()

        assertEquals(1, Device.parseStreams(html).size)
    }

    @Test
    fun aPageWithNoVideoAddressAnswersNothing() {
        assertTrue(Device.parseStreams("<html><body>Just a moment...</body></html>").isEmpty())
        assertTrue(Device.parseStreams(null).isEmpty())
    }

    @Test
    fun theDataSavingHostIsDerivedFromTheSameAddress() {
        assertEquals(
            "https://z-m-video.xx.fbcdn.net/v/a.mp4?token=1",
            Device.dataSaving("https://video.xx.fbcdn.net/v/a.mp4?token=1")
        )
        // A host Facebook does not serve this way is left alone.
        assertNull(Device.dataSaving("https://cdn.example/v/a.mp4"))
    }

    @Test
    fun theEmbedAddressCarriesTheLinkEncoded() {
        val embed = Device.embed("https://www.facebook.com/share/v/18u9rEiAdR/")

        assertTrue(embed.startsWith("https://www.facebook.com/plugins/video.php?href=https%3A%2F%2F"))
        assertTrue(embed.contains("autoplay=1"))
    }
}
