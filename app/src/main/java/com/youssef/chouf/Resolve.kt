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
        val window = runCatching { Reels.fetch(id) }.getOrDefault(emptyList())
        val reel = window.firstOrNull { it.id == id } ?: window.firstOrNull() ?: return null
        val stream = reel.hd.ifBlank { reel.sd }
        if (stream.isBlank()) return null
        return WorkerAnswer(ok = true, stream = stream, alt = reel.sd, kind = "reel", title = "ريلز")
    }

    fun link(context: Context, link: String): WorkerAnswer {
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
