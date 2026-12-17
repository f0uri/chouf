package com.youssef.chouf

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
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
    val home = homePalette()
    val page = home.ground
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
    val p = homePalette()
    val labels = listOf("الرئيسية", "ريلز", "آخر ما شفت")
    val icons = listOf("home", "reel", "clock")
    val shape = CircleShape
    val effects = Glass.EffectsEnabled.current
    val fill = if (effects) Glass.tint() else Glass.solidTint()
    val pill = Glass.selectedPill()
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp)
            .height(64.dp)
            .glassSurface(backdrop = backdrop, shape = shape, effects = effects) { drawRect(fill) }
            .padding(4.dp)
            .selectableGroup()
    ) {
        val width = maxWidth / 3
        val pos = animateFloatAsState(
            selected.toFloat(),
            tween(360, easing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)),
            label = "tab"
        ).value
        Box(
            Modifier
                .offset(x = width * pos)
                .width(width)
                .fillMaxHeight()
                .background(pill, CircleShape)
        )
        Row(Modifier.fillMaxSize()) {
            labels.forEachIndexed { index, label ->
                val chosen = index == selected
                val ink = if (chosen) Tokens.Red else p.secondary
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .testTag("tab_" + index)
                        .selectable(
                            selected = chosen,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab
                        ) { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Glyph(if (index == 0 && chosen) "homefill" else icons[index], ink, 21)
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        color = ink,
                        fontFamily = PlexArabic,
                        fontWeight = if (chosen) FontWeight.Bold else FontWeight.SemiBold
                    )
                }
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
            RecentCard(recent, palette = homePalette(), onPlay = { link ->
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
