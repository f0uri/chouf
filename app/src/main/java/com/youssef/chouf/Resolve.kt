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

    fun link(context: Context, link: String): WorkerAnswer {
        val onDevice = Device.resolve(link)
        if (onDevice.ok) return onDevice
        val base = Settings.workerBase(context)
        if (!Settings.looksUsable(base)) return onDevice
        val viaWorker = Worker.resolve(base, link)
        return if (viaWorker.ok) viaWorker else onDevice
    }
}
