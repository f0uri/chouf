package com.youssef.chouf

import android.content.Intent
import android.os.Bundle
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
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
                    ChoufApp(shared)
                }
            }
        }
    }
}

/**
 * The three screens, and the bar that moves between them.
 *
 * الرئيسية holds the field and the list of what he played last; ريلز is the feed; آخر ما شفت is
 * the same list with room to breathe. The bar floats over the bottom of the screen, which is the
 * one thing on it that never moves.
 */
@Composable
internal fun ChoufApp(shared: String = "") {
    var tab by remember { mutableStateOf(0) }
    val page = MaterialTheme.colorScheme.background
    Box(modifier = Modifier.fillMaxSize().background(page)) {
        // The content is what the bar samples. It is drawn into a layer, and the bar floats over
        // it: the content never gets the effect itself, which is the rule the comps and the skill
        // both hold to.
        val backdrop = rememberLayerBackdrop {
            drawRect(page)
            drawContent()
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                when (tab) {
                    0 -> HomeScreen(shared)
                    1 -> ReelsScreen()
                    else -> RecentScreen()
                }
            }
            // Room for the bar to float over the content rather than push it.
            Spacer(Modifier.height(96.dp))
        }
        TabBar(
            selected = tab,
            onSelect = { tab = it },
            backdrop = backdrop,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

/**
 * The floating bar from the comp: three items, each an icon over its label, the chosen one in the
 * accent inside a soft pill, and nothing that ripples.
 */
@Composable
internal fun TabBar(
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: com.kyant.backdrop.Backdrop,
    modifier: Modifier = Modifier
) {
    val labels = listOf("الرئيسية", "ريلز", "آخر ما شفت")
    val shape = RoundedCornerShape(28.dp)
    val effects = Glass.EffectsEnabled.current
    val tint = if (effects) Glass.tint() else Glass.solidTint()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .glassSurface(backdrop = backdrop, shape = shape, effects = effects) { drawRect(tint) }
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        labels.forEachIndexed { index, label ->
            val chosen = index == selected
            val tint = if (chosen) Tokens.Red else MaterialTheme.colorScheme.onSurfaceVariant
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (chosen) Glass.selectedPill() else Color.Transparent)
                    .testTag("tab_" + index)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelect(index) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TabIcon(index = index, tint = tint)
                Text(text = label, fontSize = 12.sp, color = tint)
            }
        }
    }
}

/** The three marks: a house, a reel, a clock. Drawn rather than imported, so they match the comp. */
@Composable
private fun TabIcon(index: Int, tint: Color) {
    androidx.compose.foundation.Canvas(modifier = Modifier.width(24.dp).height(22.dp)) {
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = 1.8.dp.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round
        )
        val w = size.width
        val h = size.height
        when (index) {
            0 -> {
                val roof = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.08f, h * 0.42f)
                    lineTo(w * 0.5f, h * 0.08f)
                    lineTo(w * 0.92f, h * 0.42f)
                }
                drawPath(roof, tint, style = stroke)
                val body = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.18f, h * 0.42f)
                    lineTo(w * 0.18f, h * 0.92f)
                    lineTo(w * 0.82f, h * 0.92f)
                    lineTo(w * 0.82f, h * 0.42f)
                }
                drawPath(body, tint, style = stroke)
            }
            1 -> {
                drawRoundRect(
                    color = tint,
                    topLeft = androidx.compose.ui.geometry.Offset(w * 0.06f, h * 0.06f),
                    size = androidx.compose.ui.geometry.Size(w * 0.88f, h * 0.88f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.22f),
                    style = stroke
                )
                val play = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.40f, h * 0.32f)
                    lineTo(w * 0.70f, h * 0.5f)
                    lineTo(w * 0.40f, h * 0.68f)
                    close()
                }
                drawPath(play, tint)
            }
            else -> {
                drawCircle(
                    color = tint,
                    radius = w * 0.44f,
                    center = androidx.compose.ui.geometry.Offset(w * 0.5f, h * 0.5f),
                    style = stroke
                )
                drawLine(
                    tint,
                    androidx.compose.ui.geometry.Offset(w * 0.5f, h * 0.5f),
                    androidx.compose.ui.geometry.Offset(w * 0.5f, h * 0.24f),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
                drawLine(
                    tint,
                    androidx.compose.ui.geometry.Offset(w * 0.5f, h * 0.5f),
                    androidx.compose.ui.geometry.Offset(w * 0.68f, h * 0.60f),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            }
        }
    }
}

/**
 * الرئيسية: the title, one field with one red button, the list of what he played last, and the
 * update row.
 *
 * Nothing on it explains what it already shows. An action that takes a moment says so in one short
 * line under the button, and a link that does not resolve leaves its reason there instead of
 * returning the screen to the state it was in.
 */
@Composable
internal fun HomeScreen(shared: String = "") {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var link by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var recent by remember { mutableStateOf(Recent.all(context)) }
    var loginNeeded by remember { mutableStateOf(false) }
    var update by remember { mutableStateOf<Update.Info?>(null) }
    var updateState by remember { mutableStateOf("") }
    var progress by remember { mutableStateOf(-1) }
    var ready by remember { mutableStateOf<java.io.File?>(null) }
    var installNote by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) recent = Recent.all(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val play: (String) -> Unit = { raw ->
        if (!busy) {
            val target = Links.extract(raw)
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
                    } else {
                        note = answer.line()
                        loginNeeded = answer.reason == "login"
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
            if (target != null && Links.looksFacebook(target)) play(target)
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

        Spacer(Modifier.height(14.dp))
        ChoufCard {
            ChoufField(
                value = link,
                onValueChange = { link = it; note = "" },
                placeholder = "https://www.facebook.com/…"
            )
            Spacer(Modifier.height(12.dp))
            BigButton(if (busy) "جارٍ التجهيز" else "شغّل") { play(link) }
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
            RecentCard(recent, onPlay = { play(it) }, onDelete = {
                Recent.remove(context, it)
                recent = Recent.all(context)
            })
        }

        Spacer(Modifier.height(18.dp))
        ChoufCard {
            val found = update
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("تحديث التطبيق", fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.weight(1f))
                Text(
                    when {
                        progress in 0..99 -> "جارٍ التنزيل $progress%"
                        updateState.isNotEmpty() -> updateState
                        ready != null -> "جاهز"
                        found != null -> "v" + found.version
                        else -> "الإصدار " + BuildConfig.VERSION_NAME
                    },
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (ready != null) {
                    val file = ready!!
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .background(Tokens.Green)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                installNote = "أندرويد يطلب تأكيد التثبيت."
                                Update.install(context, file)
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Text("تثبيت", color = Color.White, fontSize = 15.sp)
                    }
                } else if (found != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .background(Tokens.Green)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                enabled = progress !in 0..99
                            ) {
                                scope.launch {
                                    progress = 0
                                    updateState = ""
                                    val file = withContext(Dispatchers.IO) {
                                        Update.download(context, found.apkUrl) { percent -> progress = percent }
                                    }
                                    progress = -1
                                    if (file != null) {
                                        ready = file
                                    } else {
                                        updateState = "تعذّر التنزيل"
                                    }
                                }
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Text(
                            if (progress in 0..99) "$progress%" else "تنزيل",
                            color = Color.White,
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
            if (progress in 0..99) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "التنزيل يعمل على بيانات الهاتف أو Wi-Fi",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (installNote.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    installNote,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}

/** آخر ما شفت: the same list as the home screen, with the whole screen to itself. */
@Composable
internal fun RecentScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var recent by remember { mutableStateOf(Recent.all(context)) }
    var note by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) recent = Recent.all(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Text(
            "آخر ما شفت",
            fontSize = 34.sp,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Start
        )
        Spacer(Modifier.height(14.dp))
        if (recent.isEmpty()) {
            ChoufCard {
                Text(
                    "لا يوجد شيء بعد",
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            RecentCard(recent, onPlay = { link ->
                scope.launch {
                    note = "جارٍ التجهيز"
                    val answer = runCatching {
                        withContext(Dispatchers.IO) { Resolve.link(context, link) }
                    }.getOrNull()
                    note = ""
                    if (answer != null && answer.ok && answer.stream.isNotBlank()) {
                        Play.player(context, answer.stream, answer.title, link, answer.alt)
                    } else {
                        note = "تعذّر تشغيل هذا الرابط"
                    }
                }
            }, onDelete = {
                Recent.remove(context, it)
                recent = Recent.all(context)
            })
        }
        if (note.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(note, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(20.dp))
    }
}

/** The list itself: a row per link, a delete on one side, the link itself on the other. */
@Composable
private fun RecentCard(
    items: List<RecentItem>,
    onPlay: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    ChoufCard {
        items.forEachIndexed { index, item ->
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
                        ) { onDelete(item.link) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onPlay(item.link) }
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
