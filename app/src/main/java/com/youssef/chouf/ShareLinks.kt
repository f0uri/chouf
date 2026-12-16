package com.youssef.chouf

import java.net.URI

/**
 * What Facebook's share sheet says, and which links this app will take from it.
 *
 * Two rules are absolute here. The host is read from the parsed address and checked against an
 * exact list - a query string or a lookalike domain can never smuggle one in - and only these
 * hosts are ever resolved, on the device. His links do not leave the phone.
 */
object ShareLinks {

    /** The labels Facebook uses on the copy row, as they appear on the phone he has. */
    private val COPY_LABELS = listOf(
        "نسخ الرابط",
        "نسخ رابط",
        "نسخ",
        "copy link",
        "copier le lien"
    )

    /** The host has to be one of these, or a real subdomain of one of them. */
    private val ALLOWED = listOf("facebook.com", "fb.watch", "fb.me", "instagram.com")

    fun isCopyLabel(text: String?): Boolean {
        val value = text?.trim()?.lowercase() ?: return false
        if (value.isEmpty()) return false
        return COPY_LABELS.any { value == it }
    }

    /**
     * The address inside a clip, or null.
     *
     * The scheme must be http or https, the authority must not carry a user part, and the host -
     * parsed, not searched for - must be on the list.
     */
    fun linkFromClip(text: String?): String? {
        val address = Links.extract(text ?: return null) ?: return null
        return if (isAllowed(address)) address else null
    }

    fun isAllowed(url: String): Boolean {
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "http" && scheme != "https") return false
        val raw = uri.rawAuthority ?: return false
        // "facebook.com@evil.example" and "facebook.com:8080@evil.example" are not Facebook.
        if (raw.contains('@')) return false
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
        if (host.isEmpty()) return false
        return ALLOWED.any { allowed ->
            host == allowed || host.endsWith("." + allowed)
        }
    }
}
