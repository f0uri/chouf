package com.youssef.chouf

import android.content.Context

/**
 * The one point he taught us, per app.
 *
 * Facebook Lite draws its share sheet without exposing a single label, so no text matcher can find
 * the copy row there. The answer is a point: he taps the row once, and from then on the service
 * taps that point. It is stored as a fraction of the screen, so a different density or a rotation
 * does not put the tap somewhere else. Each package keeps its own, because the two apps lay their
 * sheets out differently.
 */
object CopyPoint {

    private const val PREFS = "chouf_points"

    data class Spot(val x: Float, val y: Float)

    /** A point in pixels on this screen. Plain numbers, so the maths is testable off a device. */
    data class Px(val x: Float, val y: Float)

    fun key(packageName: String): String = "point_" + packageName

    fun normalize(x: Float, y: Float, width: Int, height: Int): Spot? {
        if (width <= 0 || height <= 0) return null
        if (x < 0f || y < 0f || x > width || y > height) return null
        return Spot((x / width).coerceIn(0f, 1f), (y / height).coerceIn(0f, 1f))
    }

    fun denormalize(spot: Spot, width: Int, height: Int): Px =
        Px(spot.x * width, spot.y * height)

    fun save(context: Context, packageName: String, spot: Spot) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(key(packageName), spot.x.toString() + "," + spot.y.toString())
            .apply()
    }

    fun get(context: Context, packageName: String): Spot? {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(key(packageName), null) ?: return null
        val parts = raw.split(',')
        if (parts.size != 2) return null
        val x = parts[0].toFloatOrNull() ?: return null
        val y = parts[1].toFloatOrNull() ?: return null
        return Spot(x, y)
    }

    fun clear(context: Context, packageName: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(key(packageName))
            .apply()
    }
}
