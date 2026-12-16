package com.youssef.chouf

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * A link that turned out to be a photo.
 *
 * The page's own picture, full width, in the same place the player would have opened, with the
 * way out he asked for: the post itself in a browser. It is read with the same user agent and the
 * same client as everything else, so it costs the same connection the page already paid for.
 */
class PhotoActivity : ComponentActivity() {

    companion object {
        const val EXTRA_IMAGE = "image"
        const val EXTRA_LINK = "link"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val image = intent.getStringExtra(EXTRA_IMAGE).orEmpty()
        val link = intent.getStringExtra(EXTRA_LINK).orEmpty()
        setContent { ChoufTheme { PhotoScreen(image, link) } }
    }
}

@Composable
private fun PhotoScreen(image: String, link: String) {
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(image) {
        val bytes = withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url(image)
                    .header("User-Agent", Ua.FB)
                    .header("Referer", Ua.REFERER)
                    .build()
                Http.media.newCall(request).execute().use { response ->
                    if (response.isSuccessful) response.body?.bytes() else null
                }
            }.getOrNull()
        }
        if (bytes != null) {
            val decoded = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (decoded != null) bitmap = decoded else failed = true
        } else {
            failed = true
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF1C1C1E))) {
        val shown = bitmap
        when {
            shown != null -> Image(
                bitmap = shown.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().align(Alignment.Center)
            )
            failed -> Text(
                "تعذّر عرض الصورة",
                color = Color.White,
                fontSize = 15.sp,
                modifier = Modifier.align(Alignment.Center)
            )
            else -> Text(
                "جارٍ تحميل الصورة",
                color = Color.White,
                fontSize = 15.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.Black)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { (context as? ComponentActivity)?.finish() },
                contentAlignment = Alignment.Center
            ) { Text("✕", color = Color.White, fontSize = 18.sp) }

            if (link.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse(link)
                                    ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) { Text("افتح في المتصفح", color = Color.White, fontSize = 15.sp) }
            }
        }
    }
}
