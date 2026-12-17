package com.youssef.chouf

import android.content.Context

/**
 * How a link becomes playable, in the order that costs him least.
 *
 * The device answers first: the page and the video are both on Facebook's hosts, so nothing
 * leaves the phone and nothing needs a server to be running. The Worker is an optional fallback
 * for a link the phone cannot read - a page that answers a wall here and a player elsewhere - and
 * it is only ever asked when he has given one an address.
 */
object Resolve {

    /**
     * A reel, read the way the reels tab reads it.
     *
     * The mobile page the rest of this file walks is not the page a reel needs: it answers 200 and
     * carries nothing the extractor can use, which is what made a pasted reel cost half a minute
     * and then land on an embed that draws black. The reel's own page read as a desktop browser is
     * the path that works, so a reel goes there first and does not touch the other one.
     */
    fun reel(link: String): WorkerAnswer? {
        val id = ReelRoute.idFor(link) ?: return null
        Diag.start()
        Diag.step("بدأ")
        // A reel resolved in the last five minutes is served from memory: the prefetch that ran
        // while he was looking at the screen lands here, and so does a second open.
        ReelCache.get(id)?.let { entry ->
            Diag.step("من الذاكرة")
            Diag.url = entry.stream
            return WorkerAnswer(
                ok = true,
                stream = entry.stream,
                alt = entry.alt,
                kind = "reel",
                title = "ريلز",
                image = entry.high
            )
        }
        val window = runCatching { Reels.fetch(id) }.getOrDefault(emptyList())
        Diag.step("قراءة الصفحة")
        val reel = window.firstOrNull { it.id == id } ?: window.firstOrNull() ?: return null
        // The standard address first, on the host some Moroccan carriers zero-rate: the first frame
        // arrives with the first bytes. The high address is kept and offered once it plays.
        val standard = reel.sd.ifBlank { reel.hd }
        val stream = Device.dataSaving(standard) ?: standard
        if (stream.isBlank()) return null
        Diag.step("استخراج العنوان")
        Diag.url = stream
        // The first byte is measured here, before the player is opened: if this request fails, the
        // diagnostics say so instead of the player showing a black screen with no explanation.
        runCatching {
            val request = okhttp3.Request.Builder()
                .url(stream)
                .header("Range", "bytes=0-1023")
                .header("User-Agent", Ua.FB)
                .header("Referer", Ua.REFERER)
                .build()
            Http.media.newCall(request).execute().use { response ->
                Diag.status = response.code
                Diag.contentType = response.header("Content-Type").orEmpty()
                response.body?.close()
            }
        }
        Diag.step("أول بايت")
        // A dead address is not kept: the next attempt reads the page again rather than replaying
        // an address the host has already refused.
        if (Diag.status == 403 || Diag.status == 410) {
            ReelCache.drop(id)
            return null
        }
        // alt is the address the player falls to if the first fails; the high one travels beside
        // it so the screen can offer it once something is playing.
        val fallback = listOf(standard, reel.hd).firstOrNull { it.isNotBlank() && it != stream }.orEmpty()
        ReelCache.put(id = id, stream = stream, alt = fallback, high = reel.hd)
        return WorkerAnswer(
            ok = true,
            stream = stream,
            alt = fallback,
            kind = "reel",
            title = "ريلز",
            image = reel.hd
        )
    }

    /**
     * The link resolved, trying the shapes Facebook hands out in the order that costs least.
     *
     * A /share/v/ link is tried exactly as he pasted it, and the rewritten shape is tried once
     * more only when that page was reached and carried no address: a dead connection is not worth
     * a second shape, and when the retry fails too the answer he sees is the one for his own link.
     */
    fun link(context: Context, link: String): WorkerAnswer {
        val order = Links.attempts(link)
        val first = one(context, order.first())
        val worthRetry = order.size > 1 && first.stream.isBlank() && first.reason != "network"
        if (!worthRetry) return first
        val second = one(context, order[1])
        return if (second.ok) second else first
    }

    private fun one(context: Context, link: String): WorkerAnswer {
        reel(link)?.let { return it }
        val onDevice = Device.resolve(link)
        if (onDevice.ok) return onDevice
        val base = Settings.workerBase(context)
        if (!Settings.looksUsable(base)) return onDevice
        val viaWorker = Worker.resolve(base, link)
        return if (viaWorker.ok) viaWorker else onDevice
    }
}

/** Which reel id a link carries, if it carries one. Kept apart so it can be tested. */
object ReelRoute {
    fun idFor(link: String?): String? {
        val target = Links.extract(link ?: return null) ?: return null
        if (!Links.isReel(target)) return null
        return Reels.idFromLink(target)
    }
}
