package com.youssef.chouf

/**
 * The reels the tab opens on.
 *
 * These are public reels whose pages were read from this app's own client before shipping: each
 * one answers with its media addresses and with the window of reels around it. They are a starting
 * point, not a catalogue - pasting a link in the tab adds his own.
 */
object ReelSeeds {
    val bundled: List<String> = listOf(
        "682865820350105",
        "1477351986513354",
        "1302909287860907",
        "1154405389788353",
        "1358770708721294",
        "1709084886519976",
        "1071663631344530",
        "1831154631431993"
    )
}
