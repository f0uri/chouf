package com.youssef.chouf

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The paste sheet the bubble opens, drawn to the comp.
 *
 * The clipboard is read only when he taps «لصق», never on open, and the line under the buttons
 * always says what happened: which path was taken, or why nothing was.
 */
@Composable
fun LinkSheet(onFinished: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var link by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var needsLogin by remember { mutableStateOf(false) }

    fun paste() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty().trim()
        if (text.isBlank()) {
            status = "الحافظة فارغة"
        } else {
            link = text
            status = ""
        }
    }

    fun play() {
        if (busy) return
        val target = Links.extract(link)
        if (target == null || !Links.looksFacebook(target)) {
            status = "الصق رابط فيسبوك"
            return
        }
        Timing.tap()
        busy = true
        status = "جارٍ التجهيز"
        scope.launch {
            val answer = runCatching { withContext(Dispatchers.IO) { Resolve.link(context, target) } }
                .getOrElse { WorkerAnswer(reason = "network", detail = "تعذّر تجهيز هذا الرابط") }
            busy = false
            if (answer.ok && answer.stream.isNotBlank()) {
                status = ""
                Play.player(context, answer.stream, answer.title, target, answer.alt)
                onFinished()
            } else if (answer.ok && answer.image.isNotBlank()) {
                status = ""
                Play.photo(context, answer.image, target)
                onFinished()
            } else {
                status = answer.line()
                needsLogin = answer.reason == "login"
                // A reel has no address to play, so the page is opened instead of failing. Any
                // other link stays here with the reason on screen.
                if (Links.isReel(target)) {
                    Play.browser(context, target, reel = true)
                    onFinished()
                }
            }
        }
    }

    val serviceOn = AccessibilityState.isEnabled(context)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(20.dp)
    ) {
        Text("الصق رابط فيسبوك", fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface)
        if (!serviceOn) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "خدمة المشاركة غير مفعّلة",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Pill("تفعيل", filled = false) { AccessibilityState.openSettings(context) }
            }
        }
        Spacer(Modifier.height(12.dp))
        ChoufField(
            value = link,
            onValueChange = { link = it; status = "" },
            placeholder = "https://www.facebook.com/…"
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "إغلاق",
                fontSize = 15.sp,
                color = Tokens.Red,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onFinished
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
            Pill(if (busy) "…" else "شغّل", enabled = !busy) { play() }
            Pill("لصق", filled = false) { paste() }
        }
        if (needsLogin) {
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                Pill("افتح بفيسبوك", filled = false) {
                    val target = link.trim()
                    if (target.isNotEmpty()) {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(context, FacebookWebActivity::class.java)
                                    .putExtra(FacebookWebActivity.EXTRA_URL, target)
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                        onFinished()
                    }
                }
            }
        }
        if (status.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                status,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
