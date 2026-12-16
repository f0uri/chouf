package com.youssef.chouf

import android.annotation.SuppressLint
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * The page itself, in a browser view.
 *
 * For a reel the page is loaded through Facebook's own embed, and the video element it mounts is
 * watched: if it exposes an mp4 the address is handed to our player, which is the only way a
 * reel becomes playable here. If nothing appears in thirty seconds the screen says so instead of
 * spinning. No login is offered and none is attempted.
 */
class BrowserActivity : ComponentActivity() {

    companion object {
        const val EXTRA_URL = "url"
        const val EXTRA_EMBED = "embed"
        private const val GIVE_UP_MS = 30_000L
        private const val PROBE_MS = 900L
        private const val FIRST_PROBE_MS = 1_200L

        /** The largest video on the page, and the address it is actually playing. */
        private const val PROBE =
            "(function(){var v=document.querySelectorAll('video');var best=null;var area=0;" +
                "for(var i=0;i<v.length;i++){var r=v[i].getBoundingClientRect();" +
                "var a=(r.width||0)*(r.height||0);if(a>=area&&(v[i].currentSrc||v[i].src)){area=a;best=v[i];}}" +
                "return best?(best.currentSrc||best.src||''):''})()"
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val link = intent.getStringExtra(EXTRA_URL).orEmpty()
        val embed = intent.getBooleanExtra(EXTRA_EMBED, false)
        val target = Device.normalize(if (embed) embedUrl(link) else link)
        setContent {
            ChoufTheme {
                var message by remember { mutableStateOf("جارٍ تحميل الصفحة") }
                var reloads by remember { mutableStateOf(0) }
                val handler = remember { Handler(Looper.getMainLooper()) }
                val web = remember { mutableStateOf<WebView?>(null) }
                val started = remember { java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis()) }
                var handedOver by remember { mutableStateOf(false) }

                val probe = remember {
                    object : Runnable {
                        override fun run() {
                            val view = web.value ?: return
                            if (handedOver) return
                            view.evaluateJavascript(PROBE) { raw ->
                                val url = raw.orEmpty().trim().trim('"')
                                if (!handedOver && url.startsWith("http") && url.contains(".mp4")) {
                                    handedOver = true
                                    Play.player(this@BrowserActivity, url, "ريل")
                                    finish()
                                } else if (System.currentTimeMillis() - started.get() > GIVE_UP_MS) {
                                    // Nothing in thirty seconds: the embed is loaded once more
                                    // before the screen gives up on it.
                                    if (reloads < 1) {
                                        reloads += 1
                                        started.set(System.currentTimeMillis())
                                        message = "جارٍ إعادة التحميل"
                                        web.value?.loadUrl(target)
                                        handler.postDelayed(this, PROBE_MS)
                                    } else {
                                        message = "لم يظهر فيديو في هذه الصفحة"
                                    }
                                } else {
                                    handler.postDelayed(this, PROBE_MS)
                                }
                            }
                        }
                    }
                }

                DisposableEffect(Unit) {
                    handler.postDelayed(probe, FIRST_PROBE_MS)
                    onDispose {
                        handler.removeCallbacksAndMessages(null)
                        web.value?.destroy()
                    }
                }

                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { context ->
                            WebView(context).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.databaseEnabled = true
                                settings.mediaPlaybackRequiresUserGesture = false
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                settings.cacheMode = WebSettings.LOAD_DEFAULT
                                // The same client Facebook's own app presents, so the embed
                                // answers a player instead of a wall.
                                settings.userAgentString = Ua.FB
                                CookieManager.getInstance().setAcceptCookie(true)
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                webChromeClient = WebChromeClient()
                                webViewClient = object : WebViewClient() {
                                    private var rewritten = 0

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView,
                                        request: WebResourceRequest
                                    ): Boolean {
                                        val url = request.url.toString()
                                        val fixed = Device.normalize(url)
                                        if (fixed == url) return false
                                        // web.facebook.com is not on his plan, so it is followed
                                        // as www instead - once or twice, never in a loop.
                                        if (rewritten >= 2) return true
                                        rewritten++
                                        view.loadUrl(fixed)
                                        return true
                                    }

                                    override fun onReceivedError(
                                        view: WebView,
                                        request: WebResourceRequest,
                                        error: WebResourceError
                                    ) {
                                        if (request.isForMainFrame) {
                                            message = "تعذّر الوصول إلى فيسبوك من هذه الشبكة"
                                        }
                                    }
                                }
                                loadUrl(target)
                                web.value = this
                            }
                        }
                    )
                    if (message.isNotEmpty()) {
                        Text(
                            message,
                            color = Color.White,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(16.dp)
                        )
                    }
                }
            }
        }
    }

    private fun embedUrl(link: String): String {
        val encoded = runCatching { java.net.URLEncoder.encode(link, "UTF-8") }.getOrDefault(link)
        return "https://www.facebook.com/plugins/video.php?href=$encoded&show_text=false&autoplay=1&mute=1"
    }
}
