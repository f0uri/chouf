package com.youssef.chouf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * The Worker that turns a Facebook link into something playable.
 *
 * The app never parses Facebook itself: the page refuses a plain client from a datacenter, the
 * media address expires, and both belong on the server side where they can be fixed without a
 * release. What comes back is either a stream to play or a reason to say out loud.
 */
@Serializable
data class WorkerAnswer(
    val ok: Boolean = false,
    val stream: String = "",
    val kind: String = "",
    val title: String = "",
    val expires: Long? = null,
    val reason: String = "",
    val detail: String = "",
    val image: String = "",
    val alt: String = ""
) {
    /** The refusal in one line for the screen, in the app's own words rather than the Worker's. */
    fun line(): String = when (reason) {
        "reel" -> "هذا رابط ريل، لا يمكن تشغيله في المشغّل"
        "login" -> "هذا الفيديو يحتاج تسجيل دخول، ولا نفتح حسابًا"
        "private" -> "هذا الفيديو خاص"
        "network" -> "تعذّر الوصول إلى فيسبوك من هذه الشبكة"
        "unresolved" -> "لم نجد فيديو في هذا الرابط"
        else -> if (detail.isNotBlank()) detail.take(120) else "تعذّر تجهيز هذا الرابط"
    }
}

object Worker {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    /**
     * Asks the Worker for one link.
     *
     * A Worker that is not reachable is not a crash: it is the same one line the screen shows
     * for any other refusal, because a phone must never sit on a spinner for a server it cannot
     * see.
     */
    fun resolve(base: String, link: String): WorkerAnswer {
        if (!Settings.looksUsable(base)) return WorkerAnswer(ok = false, reason = "unconfigured")
        val body = "{\"url\":${quote(link)}}".toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url(Settings.normalise(base) + "/")
            .post(body)
            .header("Accept", "application/json")
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    WorkerAnswer(ok = false, reason = "unresolved", detail = "HTTP " + response.code)
                } else {
                    parse(text)
                }
            }
        } catch (error: Exception) {
            WorkerAnswer(ok = false, reason = "unresolved", detail = error.javaClass.simpleName)
        }
    }

    /** The body as an answer, or a refusal that says the Worker answered something else. */
    fun parse(text: String): WorkerAnswer = try {
        json.decodeFromString(WorkerAnswer.serializer(), text)
    } catch (error: Exception) {
        WorkerAnswer(ok = false, reason = "unresolved", detail = "استجابة غير مفهومة")
    }

    /** A JSON string literal, so a link with a quote in it cannot break the body. */
    internal fun quote(value: String): String {
        val out = StringBuilder(value.length + 2)
        out.append('"')
        for (character in value) {
            when (character) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> if (character < ' ') out.append(String.format("\\u%04x", character.code))
                else out.append(character)
            }
        }
        out.append('"')
        return out.toString()
    }
}
