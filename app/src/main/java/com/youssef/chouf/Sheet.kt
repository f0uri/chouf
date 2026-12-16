package com.youssef.chouf

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
 * The paste sheet: one field, a paste button, and «شغّل».
 *
 * The clipboard is read only when he taps paste, never on open, and the line under the field
 * always says what happened: which path was taken, or why nothing was.
 */
@Composable
fun LinkSheet(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onFinished: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var link by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var browserOffer by remember { mutableStateOf<String?>(null) }

    fun paste() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        if (text.isBlank()) {
            status = "الحافظة فارغة"
        } else {
            link = text.trim()
            status = ""
            browserOffer = null
        }
    }

    fun play() {
        val target = link.trim()
        if (!Links.looksFacebook(target)) {
            status = "الصق رابط فيسبوك"
            return
        }
        val base = Settings.workerBase(context)
        if (!Settings.looksUsable(base)) {
            status = "لم يُضبط عنوان Worker بعد"
            browserOffer = target
            return
        }
        busy = true
        status = "جارٍ التجهيز"
        browserOffer = null
        scope.launch {
            val answer = withContext(Dispatchers.IO) { Worker.resolve(base, target) }
            busy = false
            if (answer.ok && answer.stream.isNotBlank()) {
                status = if (answer.kind == "page") "فيديو الصفحة" else "جاهز"
                Play.player(context, answer.stream, answer.title, target)
                onFinished()
            } else {
                status = answer.line()
                browserOffer = target
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(20.dp)
    ) {
        Text(
            text = "الصق رابط فيسبوك",
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 17.sp
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = link,
            onValueChange = { link = it; status = ""; browserOffer = null },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
            placeholder = { Text("https://www.facebook.com/…", fontSize = 14.sp) }
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { paste() }) { Text("لصق") }
            Button(
                onClick = { play() },
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = Accent)
            ) { Text(if (busy) "…" else "شغّل") }
            if (!compact) {
                TextButton(onClick = onFinished) { Text("إغلاق") }
            }
        }
        if (status.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = status,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        val offer = browserOffer
        if (offer != null) {
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = {
                Play.browser(context, offer)
                onFinished()
            }) { Text("افتح الصفحة في المتصفح", color = Accent) }
        }
    }
}
