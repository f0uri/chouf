package com.youssef.chouf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the Worker's two answers mean to the screen.
 *
 * The shapes are the contract: a stream to play, or a reason that gets its own line. A body the
 * app cannot read must never look like a success.
 */
class WorkerAnswerTest {

    @Test
    fun aPageAnswerCarriesTheStream() {
        val answer = Worker.parse(
            """{"ok":true,"stream":"https://cdn.example/v.mp4","kind":"page","title":"t","expires":1766000000}"""
        )

        assertTrue(answer.ok)
        assertEquals("https://cdn.example/v.mp4", answer.stream)
        assertEquals("page", answer.kind)
    }

    @Test
    fun aReelAnswerIsARefusalWithItsOwnLine() {
        val answer = Worker.parse("""{"ok":false,"reason":"reel","detail":"reels have no mp4"}""")

        assertFalse(answer.ok)
        assertEquals("هذا رابط ريل، لا يمكن تشغيله في المشغّل", answer.line())
    }

    @Test
    fun anUnreadableBodyIsARefusalNotASuccess() {
        val answer = Worker.parse("<html>not json</html>")

        assertFalse(answer.ok)
        // The app calls an unreadable body what it is: a link it could not resolve, not a
        // success and not a crash.
        assertEquals("لم نجد فيديو في هذا الرابط", answer.line())
    }

    @Test
    fun aLinkWithAQuoteCannotBreakTheRequestBody() {
        val quoted = Worker.quote("https://x/?a=\"b\"&c=\\d")

        assertTrue(quoted.startsWith("\"") && quoted.endsWith("\""))
        assertTrue(quoted.contains("\\\""))
        assertTrue(quoted.contains("\\\\"))
    }

    @Test
    fun anEmptyOrOddWorkerAddressIsNotUsable() {
        assertFalse(Settings.looksUsable(""))
        assertFalse(Settings.looksUsable("   "))
        assertTrue(Settings.looksUsable("chouf.example.workers.dev"))
        assertEquals("https://chouf.example.workers.dev", Settings.normalise("chouf.example.workers.dev/"))
    }
}
