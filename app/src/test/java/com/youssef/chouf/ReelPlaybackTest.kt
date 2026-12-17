package com.youssef.chouf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The order a reel's addresses are tried in.
 *
 * The case that matters: a reel whose high address is a codec the phone cannot decode must reach
 * the standard address before anything is read again, and must only give up after both the first
 * list and the list the page was read again into have been spent.
 */
class ReelPlaybackTest {

    @Test
    fun theStandardAddressIsTriedBeforeThePageIsReadAgain() {
        val playback = ReelPlayback(listOf("hd.mp4", "sd.mp4"))

        assertEquals("hd.mp4", playback.current())

        val second = playback.failed()
        assertTrue(second is ReelPlayback.Step.Play)
        assertEquals("sd.mp4", (second as ReelPlayback.Step.Play).url)

        assertEquals(ReelPlayback.Step.Refetch, playback.failed())
    }

    @Test
    fun afterThePageIsReadAgainTheWholeNewListIsTriedOnceThenItGivesUp() {
        val playback = ReelPlayback(listOf("hd.mp4", "sd.mp4"))
        playback.failed()
        playback.failed()

        val fresh = playback.refreshed(listOf("hd2.mp4", "sd2.mp4"))
        assertEquals("hd2.mp4", (fresh as ReelPlayback.Step.Play).url)

        val next = playback.failed()
        assertEquals("sd2.mp4", (next as ReelPlayback.Step.Play).url)

        assertEquals(ReelPlayback.Step.GiveUp, playback.failed())
    }

    @Test
    fun aReelWithOneAddressReadsThePageAgainInsteadOfRetryingIt() {
        val playback = ReelPlayback(listOf("only.mp4"))

        assertEquals(ReelPlayback.Step.Refetch, playback.failed())
        assertEquals(ReelPlayback.Step.GiveUp, playback.failed())
    }

    @Test
    fun anEmptyRefetchIsTheEnd() {
        val playback = ReelPlayback(listOf("hd.mp4", "sd.mp4"))
        playback.failed()
        playback.failed()

        assertEquals(ReelPlayback.Step.GiveUp, playback.refreshed(emptyList()))
    }
}

/** The one rule the glass has to keep: no shader the device may refuse, and no effect below 12. */
class GlassGateTest {

    @Test
    fun theEffectsAreOnlyOnWhenThePlatformCanRunThem() {
        // The gate is a plain comparison against the API level, so it can be read here without a
        // device: 31 is Android 12, where a platform blur exists and no shader is compiled.
        assertEquals(android.os.Build.VERSION.SDK_INT >= 31, Glass.effectsSupported())
    }
}
