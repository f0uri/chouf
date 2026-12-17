package com.youssef.chouf

import android.content.Context

/**
 * Where the Worker lives.
 *
 * It is a setting, not a constant: he deploys the Worker himself and pastes its address here.
 * Until it is set the app says so instead of failing at the first link.
 */
object Settings {

    private const val PREFS = "chouf"
    private const val KEY_BASE = "worker_base"

    fun workerBase(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_BASE, "").orEmpty()

    fun setWorkerBase(context: Context, value: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BASE, normalise(value))
            .apply()
    }

    /** Trimmed, with a scheme and without a trailing slash. */
    fun normalise(value: String): String {
        var text = value.trim()
        if (text.isEmpty()) return ""
        if (!text.startsWith("http://") && !text.startsWith("https://")) text = "https://" + text
        return text.trimEnd('/')
    }

    /** True when what he pasted can be called at all. */
    fun looksUsable(value: String): Boolean {
        val text = normalise(value)
        if (text.isEmpty()) return false
        val rest = text.removePrefix("https://").removePrefix("http://")
        return rest.contains('.') && !rest.startsWith(".") && !rest.contains(' ')
    }

    fun isConfigured(context: Context): Boolean = looksUsable(workerBase(context))

    private const val KEY_GLASS = "glass_wanted"
    private const val KEY_STREAM = "last_stream"
    private const val KEY_ALT = "last_alt"
    private const val KEY_LINK = "last_link"

    /** The bubble is the switch for the layer over other apps. */
    fun glassWanted(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_GLASS, false)

    fun setGlassWanted(context: Context, wanted: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_GLASS, wanted)
            .apply()
    }

    fun lastStream(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_STREAM, "").orEmpty()

    fun lastAlt(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ALT, "").orEmpty()

    private const val KEY_SHARE_PACKAGE = "last_share_package"

    fun lastSharePackage(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SHARE_PACKAGE, "").orEmpty()

    fun setLastSharePackage(context: Context, packageName: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SHARE_PACKAGE, packageName)
            .apply()
    }

    fun lastLink(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LINK, "").orEmpty()

    fun setLastLink(context: Context, link: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LINK, link)
            .apply()
    }

    fun setLastStream(context: Context, stream: String, alt: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STREAM, stream)
            .putString(KEY_ALT, alt)
            .apply()
    }
}
