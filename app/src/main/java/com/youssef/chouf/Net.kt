package com.youssef.chouf

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * Which connection the phone is on.
 *
 * Only one thing in the app cares: the archive harvest waits for Wi-Fi, because a few megabytes
 * of index costs him real money on data. The update download never waits - an update that only
 * arrives on Wi-Fi is an update he does not get - and the reels themselves never wait either.
 */
object Net {

    fun onWifi(context: Context): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}
