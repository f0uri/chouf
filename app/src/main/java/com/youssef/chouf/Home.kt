package com.youssef.chouf

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The clean home: one white panel that holds the field, the action and the update row, on a light
 * ground, with the tab bar floating under it.
 *
 * The structure is the study he picked, with two decisions of ours: his own accent instead of the
 * study's blue, and no clipboard button beside the field - reading the clipboard is exactly what he
 * asked us to remove from this app.
 */
data class HomePalette(
    val ground: Color,
    val surface: Color,
    val field: Color,
    val ink: Color,
    val secondary: Color,
    val action: Color,
    val actionInk: Color,
    val hair: Color
)

private val LightHome = HomePalette(
    ground = Color(0xFFF5F5F7),
    surface = Color(0xFFFFFFFF),
    field = Color(0xFFF0F0F3),
    ink = Color(0xFF1D1D1F),
    secondary = Color(0xFF616168),
    action = Tokens.Red,
    actionInk = Color(0xFFFFFFFF),
    hair = Color(0xFFE5E5EA)
)

private val DarkHome = HomePalette(
    ground = Color(0xFF101113),
    surface = Color(0xFF1C1C1E),
    field = Color(0xFF222328),
    ink = Color(0xFFF7F7FA),
    secondary = Color(0xFFBABBC4),
    action = Tokens.Red,
    actionInk = Color(0xFFFFFFFF),
    hair = Color(0xFF35363C)
)

@Composable
fun homePalette(): HomePalette = if (isSystemInDarkTheme()) DarkHome else LightHome

private fun Modifier.softPanel(fill: Color, shape: androidx.compose.ui.graphics.Shape, line: Color) =
    shadow(
        9.dp,
        shape,
        clip = false,
        ambientColor = Color.Black.copy(alpha = 0.28f),
        spotColor = Color.Black.copy(alpha = 0.16f)
    )
        .border(1.dp, line, shape)
        .background(fill, shape)

@Composable
private fun Txt(
    text: String,
    size: Int,
    ink: Color,
    weight: FontWeight = FontWeight.Medium,
    modifier: Modifier = Modifier,
    tracking: TextUnit = TextUnit.Unspecified,
    ltr: Boolean = false,
    maxLines: Int = 1
) {
    BasicText(
        text,
        modifier,
        style = TextStyle(
            color = ink,
            fontSize = size.sp,
            fontWeight = weight,
            fontFamily = PlexArabic,
            letterSpacing = tracking,
            textDirection = if (ltr) TextDirection.Ltr else TextDirection.ContentOrRtl,
            fontFeatureSettings = "tnum"
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}

/** The one panel: the field, the action, a hairline, and the update row inside it. */
@Composable
internal fun HomeScreen(shared: String = "") {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val p = homePalette()
    var link by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var loginNeeded by remember { mutableStateOf(false) }
    var recent by remember { mutableStateOf(Recent.all(context)) }
    var update by remember { mutableStateOf<Update.Info?>(null) }
    var updateState by remember { mutableStateOf("") }
    var progress by remember { mutableStateOf(-1) }
    var ready by remember { mutableStateOf<File?>(null) }
    var installNote by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) recent = Recent.all(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // The tap opens the player and returns immediately. Everything that takes time - reading the
    // page, picking the address, the first byte - happens inside the player, which has its own
    // loading state and its own failure state. The home screen never waits on the network again.
    val play: (String) -> Unit = { raw ->
        val target = Links.extract(raw)
        if (target == null || !Links.looksFacebook(target)) {
            note = "الصق رابط فيسبوك"
        } else {
            note = ""
            Play.openLink(context, target)
        }
    }

    // A recognised reel starts resolving the moment it is in the field, so the tap finds the work
    // already done. Changing the link cancels this one and starts again; nothing on screen moves.
    LaunchedEffect(link) {
        val id = ReelRoute.idFor(link) ?: return@LaunchedEffect
        delay(400)
        withContext(Dispatchers.IO) { runCatching { Resolve.reel(link) } }
    }

    LaunchedEffect(shared) {
        if (shared.isNotBlank()) {
            val target = Links.extract(shared)
            if (target != null && Links.looksFacebook(target)) play(target)
        }
    }

    LaunchedEffect(Unit) {
        val found = withContext(Dispatchers.IO) { Update.latest() }
        if (found != null && Update.isNewer(found.version, BuildConfig.VERSION_NAME)) update = found
    }

    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.ground)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
        Spacer(Modifier.height(34.dp))

        // A crash from a previous run, offered once, and cleared the moment he copies it.
        var crash by remember { mutableStateOf(CrashReport.pending(context)) }
        if (crash != null) {
            Column(
                Modifier
                    .padding(horizontal = 22.dp)
                    .fillMaxWidth()
                    .softPanel(p.surface, RoundedCornerShape(22.dp), p.hair)
                    .padding(16.dp)
            ) {
                Txt("أُغلق شوف في المرة السابقة", 15, p.ink, FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Txt("التفاصيل تساعد على الإصلاح", 12, p.secondary)
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(p.field)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button
                        ) {
                            val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                            clipboard?.setPrimaryClip(
                                android.content.ClipData.newPlainText("شوف", crash.orEmpty())
                            )
                            CrashReport.clear(context)
                            crash = null
                        }
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                ) { Txt("نسخ الخطأ", 14, p.ink, FontWeight.Bold) }
            }
            Spacer(Modifier.height(14.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Txt("شوف", 55, p.ink, FontWeight.Bold, modifier = Modifier.weight(1f), tracking = (-1.1).sp)
            Brand(p.action, Modifier.size(37.dp))
        }
        Spacer(Modifier.height(27.dp))

        Column(
            modifier = Modifier
                .padding(horizontal = 22.dp)
                .fillMaxWidth()
                .softPanel(p.surface, RoundedCornerShape(22.dp), p.hair)
                .padding(14.dp)
        ) {
            HomeField(p, link, { link = it; note = "" })
            Spacer(Modifier.height(12.dp))
            HomeAction(p, busy) { play(link) }
            if (note.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Txt(note, 13, p.secondary, modifier = Modifier.padding(horizontal = 6.dp), maxLines = 2)
            }
            if (loginNeeded) {
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(p.field)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button
                        ) {
                            val target = Links.extract(link)
                            if (target != null) {
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(context, FacebookWebActivity::class.java)
                                            .putExtra(FacebookWebActivity.EXTRA_URL, target)
                                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) { Txt("افتح بفيسبوك", 14, p.ink, FontWeight.Bold) }
            }
            Spacer(Modifier.height(16.dp))
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(p.hair))
            Spacer(Modifier.height(8.dp))
            UpdateRow(
                p = p,
                version = BuildConfig.VERSION_NAME,
                found = update?.version,
                state = updateState,
                progress = progress,
                ready = ready != null,
                installNote = installNote,
                onCheck = {
                    scope.launch {
                        updateState = "جارٍ التحقق"
                        val latest = withContext(Dispatchers.IO) { Update.latest() }
                        if (latest != null && Update.isNewer(latest.version, BuildConfig.VERSION_NAME)) {
                            update = latest
                        }
                        updateState = if (latest == null) "تعذّر التحقق" else ""
                    }
                },
                onDownload = {
                    val found = update ?: return@UpdateRow
                    scope.launch {
                        progress = 0
                        updateState = ""
                        val file = withContext(Dispatchers.IO) {
                            Update.download(context, found.apkUrl) { percent -> progress = percent }
                        }
                        progress = -1
                        if (file != null) ready = file else updateState = "تعذّر التنزيل"
                    }
                },
                onInstall = {
                    val file = ready ?: return@UpdateRow
                    installNote = "أندرويد يطلب تأكيد التثبيت."
                    Update.install(context, file)
                }
            )
        }

        if (recent.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            RecentCard(recent, onPlay = { play(it) }, onDelete = {
                Recent.remove(context, it)
                recent = Recent.all(context)
            }, palette = p)
        }

        Spacer(Modifier.height(120.dp + bottom))
    }
}

@Composable
private fun HomeField(p: HomePalette, value: String, onChange: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(CircleShape)
            .background(p.field)
            .border(1.dp, p.hair, CircleShape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Glyph("link", p.secondary, 18)
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = "رابط الريل" },
            singleLine = true,
            cursorBrush = SolidColor(p.ink),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            textStyle = TextStyle(
                color = p.ink,
                fontSize = 14.sp,
                fontFamily = PlexArabic,
                textDirection = TextDirection.ContentOrLtr
            ),
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Txt("الصق رابط ريلز", 14, p.secondary)
                    inner()
                }
            }
        )
    }
}

@Composable
private fun HomeAction(p: HomePalette, busy: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(CircleShape)
            .background(p.action)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = !busy,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 22.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Glyph("play", p.actionInk, 17)
        Spacer(Modifier.width(8.dp))
        Txt(if (busy) "جارٍ التجهيز" else "شغّل", 16, p.actionInk, FontWeight.Bold)
    }
}

@Composable
private fun UpdateRow(
    p: HomePalette,
    version: String,
    found: String?,
    state: String,
    progress: Int,
    ready: Boolean,
    installNote: String,
    onCheck: () -> Unit,
    onDownload: () -> Unit,
    onInstall: () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp).heightIn(min = 64.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(35.dp).background(p.field, CircleShape),
                contentAlignment = Alignment.Center
            ) { Glyph("refresh", p.secondary, 18) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Txt("تحديث التطبيق", 15, p.ink, FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Txt(
                        when {
                            progress in 0..99 -> "جارٍ التنزيل $progress%"
                            state.isNotEmpty() -> state
                            ready -> "جاهز"
                            found != null -> "v" + found
                            else -> "الإصدار"
                        },
                        12,
                        p.secondary
                    )
                    if (!ready && found == null && progress !in 0..99 && state.isEmpty()) {
                        Txt(version, 12, p.secondary, ltr = true)
                    }
                }
            }
            val label = when {
                ready -> "تثبيت"
                progress in 0..99 -> "$progress%"
                found != null -> "تنزيل"
                else -> "تحقق"
            }
            Box(
                Modifier
                    .heightIn(min = 48.dp)
                    .widthIn(min = 64.dp)
                    .clip(CircleShape)
                    .background(if (ready) Tokens.Green else p.field)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button
                    ) {
                        when {
                            ready -> onInstall()
                            found != null -> onDownload()
                            else -> onCheck()
                        }
                    }
                    .padding(horizontal = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Txt(label, 13, if (ready) Color.White else p.ink, FontWeight.Bold)
            }
        }
        if (progress in 0..99) {
            Txt(
                "التنزيل يعمل على بيانات الهاتف أو Wi-Fi",
                12,
                p.secondary,
                modifier = Modifier.padding(start = 49.dp, bottom = 6.dp)
            )
        }
        if (installNote.isNotEmpty()) {
            Txt(installNote, 12, p.secondary, modifier = Modifier.padding(start = 49.dp, bottom = 6.dp))
        }
    }
}

/** The marks, drawn from the study's own paths so they match what he approved. */
@Composable
internal fun Glyph(name: String, ink: Color, size: Int) {
    val paths = remember(name) {
        when (name) {
            "home" -> listOf("M3 10.5 12 3l9 7.5 M5 9.5V20a1 1 0 0 0 1 1h4v-6h4v6h4a1 1 0 0 0 1-1V9.5")
            "homefill" -> listOf(
                "M2.7 10.1 11 3.1a1.55 1.55 0 0 1 2 0l8.3 7a.95.95 0 0 1-1.22 1.46l-.55-.46v8.1a1.64 1.64 0 0 1-1.64 1.64h-3.73v-6.05H9.85v6.05H6.1a1.64 1.64 0 0 1-1.65-1.64v-8.1l-.54.46a.95.95 0 0 1-1.22-1.46Z"
            )
            "reel" -> listOf(
                "M5 8l12.94-3.47a2 2 0 0 1 2.45 1.41l.6 2.24L6.63 12.03 5 8Z M7 12h13v6a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V9 M9 7l2 3 M14 5.7l2 3"
            )
            "clock" -> listOf("M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0 M12 7v5l3.3 2")
            "link" -> listOf(
                "M10 13a4 4 0 0 0 6.1.4l3-3a4 4 0 0 0-5.65-5.65l-1.7 1.7 M14 11a4 4 0 0 0-6.1-.4l-3 3a4 4 0 0 0 5.65 5.65l1.7-1.7"
            )
            "refresh" -> listOf("M20 10a8 8 0 1 0 .02 4 M20 4v6h-6")
            else -> listOf("M8 4.7a.8.8 0 0 0-1.2.7v13.2a.8.8 0 0 0 1.2.7l11-6.6a.8.8 0 0 0 0-1.4Z")
        }.map { PathParser().parsePathString(it).toPath() }
    }
    androidx.compose.foundation.Canvas(Modifier.size(size.dp)) {
        scale(this.size.width / 24f, this.size.height / 24f, pivot = Offset.Zero) {
            paths.forEach {
                drawPath(
                    it,
                    ink,
                    style = if (name == "play" || name == "homefill") Fill else Stroke(1.75f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

/** The mark beside the title: a frame and a play, as the study draws it. */
@Composable
internal fun Brand(ink: Color, modifier: Modifier = Modifier) {
    val mark = remember {
        PathParser().parsePathString(
            "M7 3.5H5A2.5 2.5 0 0 0 2.5 6v2 M17 3.5h2A2.5 2.5 0 0 1 21.5 6v2 M7 20.5H5A2.5 2.5 0 0 1 2.5 18v-2 M17 20.5h2a2.5 2.5 0 0 0 2.5-2.5v-2"
        ).toPath()
    }
    val play = remember {
        PathParser().parsePathString(
            "M10 7.2c-.6-.35-1.3.06-1.3.76v8.1c0 .7.7 1.1 1.3.76l6.7-4.05a.9.9 0 0 0 0-1.53Z"
        ).toPath()
    }
    androidx.compose.foundation.Canvas(modifier) {
        scale(size.width / 24f, size.height / 24f, Offset.Zero) {
            drawPath(mark, ink, style = Stroke(1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(play, ink)
        }
    }
}

/** The list itself: a row per link, a delete on one side, the link itself on the other. */
@Composable
internal fun RecentCard(
    items: List<RecentItem>,
    onPlay: (String) -> Unit,
    onDelete: (String) -> Unit,
    palette: HomePalette = homePalette()
) {
    Column(
        Modifier
            .padding(horizontal = 22.dp)
            .fillMaxWidth()
            .softPanel(palette.surface, RoundedCornerShape(22.dp), palette.hair)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        items.forEachIndexed { index, item ->
            if (index > 0) {
                Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.hair))
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Txt(
                    "حذف",
                    15,
                    Tokens.Red,
                    FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button
                        ) { onDelete(item.link) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button
                        ) { onPlay(item.link) }
                ) {
                    Txt(item.title.take(60), 16, palette.ink, FontWeight.Medium)
                    Txt(item.link.take(70), 13, palette.secondary)
                }
            }
        }
    }
}

/** آخر ما شفت: the same panel and the same ground as the home, with the whole screen to itself. */
@Composable
internal fun RecentScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val p = homePalette()
    var recent by remember { mutableStateOf(Recent.all(context)) }
    var note by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) recent = Recent.all(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.ground)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
        Spacer(Modifier.height(34.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Txt("آخر ما شفت", 40, p.ink, FontWeight.Bold, modifier = Modifier.weight(1f), tracking = (-0.8).sp)
        }
        Spacer(Modifier.height(22.dp))
        if (recent.isEmpty()) {
            Column(
                Modifier
                    .padding(horizontal = 22.dp)
                    .fillMaxWidth()
                    .softPanel(p.surface, RoundedCornerShape(22.dp), p.hair)
                    .padding(20.dp)
            ) {
                Txt("لا يوجد شيء بعد", 15, p.secondary)
            }
        } else {
            RecentCard(
                recent,
                onPlay = { link -> Play.openLink(context, link) },
                onDelete = {
                    Recent.remove(context, it)
                    recent = Recent.all(context)
                },
                palette = p
            )
        }
        if (note.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Txt(note, 13, p.secondary, modifier = Modifier.padding(horizontal = 28.dp))
        }
        Spacer(Modifier.height(120.dp + bottom))
    }
}
