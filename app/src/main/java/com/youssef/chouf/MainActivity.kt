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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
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

@Composable
private fun HomeScreen(shared: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var overlayOn by remember { mutableStateOf(AndroidSettings.canDrawOverlays(context)) }
    var base by remember { mutableStateOf(Settings.workerBase(context)) }
    var configured by remember { mutableStateOf(Settings.isConfigured(context)) }
    var recent by remember { mutableStateOf(Recent.all(context)) }
    var status by remember { mutableStateOf("") }
    var loginNeeded by remember { mutableStateOf(false) }
    var update by remember { mutableStateOf<Update.Info?>(null) }
    var updateState by remember { mutableStateOf("") }
    var progress by remember { mutableStateOf(-1) }

    // A share from Facebook is played straight away: the sheet would be a step he already took.
    LaunchedEffect(shared) {
        if (shared.isNotBlank() && Links.looksFacebook(shared)) {
            val target = shared.substringAfter("http").let { "http$it" }.substringBefore(' ')
            val answer = withContext(Dispatchers.IO) { Resolve.link(context, target) }
            if (answer.ok && answer.stream.isNotBlank()) {
                Play.player(context, answer.stream, answer.title, target)
                recent = Recent.all(context)
            } else {
                status = answer.line()
                Play.browser(context, target, reel = true)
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
        Text("شوف", fontSize = 34.sp, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
        Text(
            "فقاعة صغيرة فوق التطبيقات: الصق رابط فيسبوك وشغّله في مشغّلنا.",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )

        SectionLabel("الفقاعة")
        ChoufCard {
            SettingRow(
                title = "الفقاعة",
                subtitle = if (overlayOn) "مسموح بها فوق التطبيقات" else "تحتاج إذن الظهور فوق التطبيقات",
                checked = overlayOn,
                onCheckedChange = { wanted ->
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
        if (!overlayOn) {
            Spacer(Modifier.height(10.dp))
            BigButton("تشغيل الفقاعة") {
                runCatching {
                    context.startActivity(
                        Intent(
                            AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + context.packageName)
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        }
        Text(
            "يمكن إخفاؤها في أي وقت من الإشعار.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            textAlign = TextAlign.Center
        )

        SectionLabel("Worker (اختياري)")
        ChoufCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (configured) "مضبوط" else "غير مستخدم",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("Worker (اختياري)", fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                "التشغيل يعمل من الهاتف مباشرة. هذا العنوان لحالة واحدة: رابط لا يقرأه الهاتف.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            ChoufField(
                value = base,
                onValueChange = { base = it },
                placeholder = "https://…workers.dev"
            )
            Spacer(Modifier.height(12.dp))
            BigButton("حفظ") {
                Settings.setWorkerBase(context, base)
                base = Settings.workerBase(context)
                configured = Settings.isConfigured(context)
            }
        }

        Spacer(Modifier.height(14.dp))
        ChoufCard {
            Text("الصق رابط فيسبوك", fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(10.dp))
            ChoufField(
                value = status.takeIf { it.startsWith("http") }.orEmpty(),
                onValueChange = { status = it },
                placeholder = "https://www.facebook.com/…"
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                Pill("لصق", filled = false) {
                    val text = clipboardText(context)
                    if (text.isBlank()) status = "الحافظة فارغة" else status = text
                }
                Pill("شغّل") {
                    val target = status.trim()
                    if (!Links.looksFacebook(target)) {
                        status = "الصق رابط فيسبوك"
                    } else {
                        scope.launch {
                            val answer = withContext(Dispatchers.IO) { Resolve.link(context, target) }
                            if (answer.ok && answer.stream.isNotBlank()) {
                                Play.player(context, answer.stream, answer.title, target)
                                recent = Recent.all(context)
                                status = ""
                            } else {
                                status = answer.line()
                                loginNeeded = answer.reason == "login"
                                Play.browser(context, target, reel = Links.classify(target) != LinkKind.PAGE)
                            }
                        }
                    }
                }
            }
            if (loginNeeded) {
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                    Pill("افتح بفيسبوك", filled = false) {
                        val target = status.trim().takeIf { it.startsWith("http") }.orEmpty()
                        if (target.isNotEmpty()) {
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
                Text(
                    "فيسبوك داخل شوف: تسجّل الدخول مرة واحدة، والتشغيل بأدوات فيسبوك نفسها.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (status.isNotEmpty() && !status.startsWith("http")) {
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
        val found = update
        if (found != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Tokens.Green)
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0x33FFFFFF))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            scope.launch {
                                progress = 0
                                updateState = "جارٍ التنزيل"
                                val file = withContext(Dispatchers.IO) {
                                    Update.download(context, found.apkUrl) { percent -> progress = percent }
                                }
                                updateState = ""
                                if (file != null) Update.install(context, file) else updateState = "تعذّر التنزيل"
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text(
                        if (progress in 0..99) "$progress%" else "تثبيت",
                        color = Color.White,
                        fontSize = 15.sp
                    )
                }
                Column(
                    modifier = Modifier.weight(1f).padding(start = 14.dp)
                ) {
                    Text(
                        "يتوفر تحديث v" + found.version,
                        fontSize = 17.sp,
                        color = Color.White
                    )
                    Text(
                        if (updateState.isNotEmpty()) updateState else "اضغط تثبيت ليتثبت من داخل التطبيق.",
                        fontSize = 14.sp,
                        color = Color(0xCCFFFFFF)
                    )
                }
            }
        } else {
            ChoufCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Pill("تحقق من التحديث", filled = false) {
                        scope.launch {
                            updateState = "جارٍ التحقق"
                            val latest = withContext(Dispatchers.IO) { Update.latest() }
                            if (latest != null && Update.isNewer(latest.version, BuildConfig.VERSION_NAME)) {
                                update = latest
                            }
                            updateState = if (latest == null) "تعذّر التحقق" else ""
                        }
                    }
                    Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                        Text("تحديث التطبيق", fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            if (updateState.isNotEmpty()) updateState
                            else "الإصدار " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}

private fun clipboardText(context: android.content.Context): String {
    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
        as? android.content.ClipboardManager ?: return ""
    return clipboard.primaryClip?.takeIf { it.itemCount > 0 }
        ?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty().trim()
}
