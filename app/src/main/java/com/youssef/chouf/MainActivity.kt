package com.youssef.chouf

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** شوف, drawn to the approved comps: the same cards, the same pills, the same red. */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shared = intent?.takeIf { it.action == Intent.ACTION_SEND }
            ?.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        setContent {
            ChoufTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    HomeScreen(shared)
                }
            }
        }
    }
}

/**
 * The home screen: a title, the bubble switch, one field with one red button, the recent list,
 * and one row for the update.
 *
 * Nothing on it explains what it already shows. Every action that can take a moment says so in
 * one short line under the button, and a link that does not resolve leaves its reason there
 * instead of returning the screen to the state it was in.
 */
@Composable
private fun HomeScreen(shared: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var overlayOn by remember { mutableStateOf(AndroidSettings.canDrawOverlays(context)) }
    var wantBubble by remember { mutableStateOf(AndroidSettings.canDrawOverlays(context)) }
    var link by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var recent by remember { mutableStateOf(Recent.all(context)) }
    var loginNeeded by remember { mutableStateOf(false) }
    var update by remember { mutableStateOf<Update.Info?>(null) }
    var updateState by remember { mutableStateOf("") }
    var progress by remember { mutableStateOf(-1) }

    // Coming back from the permission page or from the player: the switch and the list are read
    // again, so neither is left showing something that is no longer true.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayOn = AndroidSettings.canDrawOverlays(context)
                if (wantBubble && overlayOn) BubbleService.start(context)
                recent = Recent.all(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val play: () -> Unit = {
        if (!busy) {
            Timing.tap()
            val target = Links.extract(link)
            if (target == null || !Links.looksFacebook(target)) {
                note = "الصق رابط فيسبوك"
            } else {
                busy = true
                note = "جارٍ التجهيز"
                scope.launch {
                    val answer = runCatching {
                        withContext(Dispatchers.IO) { Resolve.link(context, target) }
                    }.getOrElse {
                        WorkerAnswer(reason = "network", detail = "تعذّر تجهيز هذا الرابط")
                    }
                    busy = false
                    if (answer.ok && answer.stream.isNotBlank()) {
                        note = ""
                        Play.player(context, answer.stream, answer.title, target, answer.alt)
                        recent = Recent.all(context)
                    } else if (answer.ok && answer.image.isNotBlank()) {
                        note = ""
                        Play.photo(context, answer.image, target)
                        recent = Recent.all(context)
                    } else {
                        note = answer.line()
                        loginNeeded = answer.reason == "login"
                        // A reel has no address to play, so the embed is opened. Any other link
                        // stays here with its reason on the screen.
                        if (Links.isReel(target)) Play.browser(context, target, reel = true)
                    }
                }
            }
        }
    }

    // A share from Facebook is played straight away: the sheet would be a step he already took.
    LaunchedEffect(shared) {
        if (shared.isNotBlank()) {
            val target = Links.extract(shared)
            if (target != null && Links.looksFacebook(target)) {
                Timing.tap()
                busy = true
                note = "جارٍ التجهيز"
                val answer = runCatching {
                    withContext(Dispatchers.IO) { Resolve.link(context, target) }
                }.getOrElse {
                    WorkerAnswer(reason = "network", detail = "تعذّر تجهيز هذا الرابط")
                }
                busy = false
                if (answer.ok && answer.stream.isNotBlank()) {
                    note = ""
                    Play.player(context, answer.stream, answer.title, target, answer.alt)
                    recent = Recent.all(context)
                } else if (answer.ok && answer.image.isNotBlank()) {
                    note = ""
                    Play.photo(context, answer.image, target)
                    recent = Recent.all(context)
                } else {
                    link = target
                    note = answer.line()
                    if (Links.isReel(target)) Play.browser(context, target, reel = true)
                }
            }
        }
    }

    // A silent check when the app opens: it only ever turns the row green.
    LaunchedEffect(Unit) {
        val found = withContext(Dispatchers.IO) { Update.latest() }
        if (found != null && Update.isNewer(found.version, BuildConfig.VERSION_NAME)) update = found
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Text(
            "شوف",
            fontSize = 34.sp,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Start
        )

        SectionLabel("الفقاعة")
        ChoufCard {
            SettingRow(
                title = "الفقاعة",
                subtitle = if (overlayOn) "فوق التطبيقات" else "تحتاج إذن الظهور",
                checked = overlayOn,
                onCheckedChange = { wanted ->
                    wantBubble = wanted
                    if (wanted && !AndroidSettings.canDrawOverlays(context)) {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:" + context.packageName)
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    } else if (wanted) {
                        BubbleService.start(context)
                        overlayOn = true
                    } else {
                        context.stopService(Intent(context, BubbleService::class.java))
                        overlayOn = false
                    }
                }
            )
        }

        Spacer(Modifier.height(14.dp))
        ChoufCard {
            ChoufField(
                value = link,
                onValueChange = { link = it; note = "" },
                placeholder = "https://www.facebook.com/…"
            )
            Spacer(Modifier.height(12.dp))
            BigButton(if (busy) "جارٍ التجهيز" else "شغّل") { play() }
            if (note.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    note,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (loginNeeded) {
                Spacer(Modifier.height(10.dp))
                Pill("افتح بفيسبوك", filled = false) {
                    val target = Links.extract(link)
                    if (target != null) {
                        runCatching {
                            context.startActivity(
                                Intent(context, FacebookWebActivity::class.java)
                                    .putExtra(FacebookWebActivity.EXTRA_URL, target)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                }
            }
        }

        if (recent.isNotEmpty()) {
            SectionLabel("آخر ما شغّلت")
            ChoufCard {
                recent.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "حذف",
                            fontSize = 15.sp,
                            color = Tokens.Red,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    Recent.remove(context, item.link)
                                    recent = Recent.all(context)
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(
                                item.title.take(60),
                                fontSize = 17.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                item.link.take(70),
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        SectionLabel("تحديث التطبيق")
        ChoufCard {
            val found = update
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "تحديث التطبيق",
                    fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.weight(1f))
                Text(
                    when {
                        updateState.isNotEmpty() -> updateState
                        found != null -> "v" + found.version
                        else -> "الإصدار " + BuildConfig.VERSION_NAME
                    },
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (found != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .background(Tokens.Green)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                scope.launch {
                                    progress = 0
                                    updateState = ""
                                    val file = withContext(Dispatchers.IO) {
                                        Update.download(context, found.apkUrl) { percent -> progress = percent }
                                    }
                                    progress = -1
                                    if (file != null) Update.install(context, file) else updateState = "تعذّر التنزيل"
                                }
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Text(
                            if (progress in 0..99) "$progress%" else "تثبيت",
                            color = androidx.compose.ui.graphics.Color.White,
                            fontSize = 15.sp
                        )
                    }
                } else {
                    Pill("تحقق", filled = false) {
                        scope.launch {
                            updateState = "جارٍ التحقق"
                            val latest = withContext(Dispatchers.IO) { Update.latest() }
                            if (latest != null && Update.isNewer(latest.version, BuildConfig.VERSION_NAME)) {
                                update = latest
                            }
                            updateState = if (latest == null) "تعذّر التحقق" else ""
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}
