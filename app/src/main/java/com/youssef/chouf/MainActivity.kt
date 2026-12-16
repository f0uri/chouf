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
        setContent {
            ChoufTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    HomeScreen()
                }
            }
        }
    }
}

/**
 * The home screen: a title, the bubble switch, the recent list, and one row for the update.
 *
 * There is no field here, because there is no pasting anywhere in this app: the bubble switches the
 * layer on, and the share sheet inside Facebook fills it. Tapping a row in the recent list is the
 * one other way to play something.
 */
@Composable
private fun HomeScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var overlayOn by remember { mutableStateOf(AndroidSettings.canDrawOverlays(context)) }
    var wantBubble by remember { mutableStateOf(AndroidSettings.canDrawOverlays(context)) }
    var recent by remember { mutableStateOf(Recent.all(context)) }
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
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    scope.launch {
                                        val answer = runCatching {
                                            withContext(Dispatchers.IO) { Resolve.link(context, item.link) }
                                        }.getOrNull()
                                        if (answer != null && answer.ok && answer.stream.isNotBlank()) {
                                            Settings.setGlassWanted(context, true)
                                            BubbleService.startGlass(context, answer.stream, answer.alt)
                                        }
                                    }
                                }
                        ) {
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
