package com.youssef.chouf

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One link he played, kept so he can find it again without pasting it. */
@Serializable
data class RecentItem(
    val link: String,
    val title: String,
    val at: Long
)

/**
 * The last few links, newest first.
 *
 * A link that no longer resolves is still worth keeping: the entry is a reminder of what he
 * watched, not a promise that it plays again. Deleting one is immediate and permanent, which is
 * what a delete control should mean.
 */
object Recent {

    private const val PREFS = "chouf_recent"
    private const val KEY = "items"
    private const val LIMIT = 12

    private val json = Json { ignoreUnknownKeys = true }

    fun all(context: Context): List<RecentItem> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString(ListSerializer, raw) }.getOrDefault(emptyList())
    }

    fun add(context: Context, item: RecentItem) {
        val kept = all(context).filterNot { it.link == item.link }
        val next = (listOf(item) + kept).take(LIMIT)
        write(context, next)
    }

    fun remove(context: Context, link: String) {
        write(context, all(context).filterNot { it.link == link })
    }

    private fun write(context: Context, items: List<RecentItem>) {
        val raw = runCatching { json.encodeToString(ListSerializer, items) }.getOrDefault("")
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, raw).apply()
    }

    private val ListSerializer = kotlinx.serialization.builtins.ListSerializer(RecentItem.serializer())
}
