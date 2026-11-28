package com.islamic.sangi.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R
import com.islamic.sangi.logic.Bn
import com.islamic.sangi.logic.Rosary
import com.islamic.sangi.logic.TasbeehUiState
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.ToastHost
import com.islamic.sangi.ui.components.rememberToastState
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssLinearGradient
import com.islamic.sangi.ui.theme.cssText
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** What the page does (HTML `#tsTap` / `#tsRing` click, the settings sheet chips, Reset). */
class TasbeehActions(
    val onNavigate: (route: String) -> Unit = {},
    /** HTML `count`. Returns true when the daily goal was just reached (then the toast shows). */
    val onCount: () -> Boolean = { false },
    val onDhikr: (Int) -> Unit = {},
    val onGoal: (Int) -> Unit = {},
    val onReset: () -> Unit = {},
)

/**
 * Section #tasbeeh of the HTML: the green hero (settings cog, dhikr name between two arrows, the 33-bead ring with the
 * count inside, the gold TAP button, a message), the "Today's Progress" card and the settings bottom sheet.
 * The CSS numbers come from the stylesheet (.ts-*); they were not measured in Chromium. The CSS filter drop-shadow of the
 * ring and the inset highlight of the TAP button are approximated (a soft dark disc under each bead; no inset highlight).
 */
@Composable
fun TasbeehScreen(state: TasbeehUiState, actions: TasbeehActions) {
    val c = AppTheme.colors
    val toast = rememberToastState()
    val goalDone = stringResource(R.string.ts_goal_done)
    var sheet by rememberSaveable { mutableStateOf(false) }
    val count = { if (actions.onCount()) toast.show(goalDone) }

    // HTML: `.tb.pop` (0.28 s) on the bead just counted and `.ts-tap.hit` (0.4 s); idle = 1f. Not replayed when the page is reopened.
    var seen by remember { mutableIntStateOf(state.tick) }
    val pop = remember { Animatable(1f) }
    val ripple = remember { Animatable(1f) }
    LaunchedEffect(state.tick) {
        if (state.tick != seen) {
            seen = state.tick
            coroutineScope {
                launch { pop.snapTo(0f); pop.animateTo(1f, tween(280, easing = LinearEasing)) }
                launch { ripple.snapTo(0f); ripple.animateTo(1f, tween(400, easing = EaseOut)) }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_tasbeeh),
                onNotifications = { actions.onNavigate("notifications") },
                onSettings = { actions.onNavigate("settings") },
            )
            MainZoom {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(0f to c.rowLine, 0.42f to c.page, 1f to c.rowLine))
                        .verticalScroll(rememberScrollState())
                        // first child margin-top 8; bottom = #tasbeeh padding 4 + main 8
                        .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 12.dp),
                ) {
                    Hero(state, pop.value, ripple.value, onCount = count, onGear = { sheet = true })
                    ProgressCard(state)
                }
            }
            BottomBar(selected = null) { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
        if (sheet) SettingsSheet(state, actions, onClose = { sheet = false })
        ToastHost(toast)
    }
}

/** `.ts-hero`: padding 14 16 16, 1px border rgba(240,198,78,.4), radius 12, 115deg gradient, 1px --g-lo outline (shadow-lg). */
@Composable
private fun Hero(state: TasbeehUiState, pop: Float, ripple: Float, onCount: () -> Unit, onGear: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.xl)
    val screenW = LocalConfiguration.current.screenWidthDp
    val ringSize = minOf(screenW * 0.66f, 252f).dp // min(66vw, 252px)
    val messages = listOf(R.string.ts_msg_begin, R.string.ts_msg_going, R.string.ts_goal_done)
    val dhikrNames = stringArrayResource(R.array.ts_dhikr)
    Box(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val e = 1.dp.toPx()
                drawRoundRect(c.gLo, Offset(-e, -e), Size(size.width + 2 * e, size.height + 2 * e), CornerRadius(Radius.xl.toPx() + e))
            }
            .clip(shape)
            .background(cssLinearGradient(115f, listOf(c.gHi, Color(0xFF06992A), Color(0xFF036B19)), listOf(0f, 0.45f, 1f)), shape)
            .border(1.dp, Color(0x66F0C64E), shape),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // .ts-dhikr: margin 2 40 0, gap 10, 22 / 400 / 1.3
            Row(
                Modifier.padding(start = 40.dp, end = 40.dp, top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            ) {
                DhikrArrow(mirrored = false)
                Text(
                    dhikrNames[state.dhikr.coerceIn(0, dhikrNames.lastIndex)],
                    style = cssText(22.sp, 400, 1.3f), color = c.white, textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false),
                )
                DhikrArrow(mirrored = true)
            }
            // .ts-ring: margin 30 auto 0; a tap anywhere on it counts
            val ringSrc = remember { MutableInteractionSource() }
            val tapCd = stringResource(R.string.ts_tap_cd)
            Box(
                Modifier
                    .padding(top = 30.dp)
                    .size(ringSize)
                    .semantics { contentDescription = tapCd }
                    .clickable(interactionSource = ringSrc, indication = null, role = Role.Button, onClick = onCount),
                contentAlignment = Alignment.Center,
            ) {
                val tassel = c.plGold
                val lit = state.lit
                Canvas(Modifier.fillMaxSize()) { drawRosary(lit, lit - 1, popScale(pop), tassel) }
                Face(state, ringSize.value, screenW)
            }
            TapButton(ripple, onCount)
            Text(
                stringResource(messages[state.message]),
                style = cssText(16.sp, 400, 1.4f), color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        // .ts-gear: absolute top 12 right 12, 36 circle, 1px rgba(255,255,255,.22), rgba(255,255,255,.08)
        val gearCd = stringResource(R.string.ts_settings_cd)
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 12.dp, end = 12.dp)
                .size(36.dp)
                .clip(CircleShape)
                .background(Color(0x14FFFFFF))
                .border(1.dp, Color(0x38FFFFFF), CircleShape)
                .semantics { contentDescription = gearCd }
                .clickable(role = Role.Button, onClick = onGear),
            contentAlignment = Alignment.Center,
        ) {
            Icon(AppIcons.TsGear, null, Modifier.size(20.dp), tint = c.goldSoft)
        }
    }
}

/** `.ts-arrow`: 20 x 10 (viewBox 22 x 10, centred), gold-soft stroke 1.4; the right one is mirrored. */
@Composable
private fun DhikrArrow(mirrored: Boolean) {
    val color = AppTheme.colors.goldSoft
    val path = remember { PathParser().parsePathString("M2 5h17M14.2 1.4 19 5l-4.8 3.6M5.2 2 8 5 5.2 8").toPath() }
    Canvas(Modifier.size(width = 20.dp, height = 10.dp)) {
        val k = minOf(size.width / 22f, size.height / 10f)
        withTransform({
            if (mirrored) scale(-1f, 1f, Offset(size.width / 2f, size.height / 2f))
            translate((size.width - 22f * k) / 2f, (size.height - 10f * k) / 2f)
            scale(k, k, Offset.Zero)
        }) {
            drawPath(path, color, style = Stroke(1.4f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
    }
}

/** `.ts-face`: moon (10% of the ring), the count (white, size by length), "TAPS" (14 / 500, white 75%). */
@Composable
private fun Face(state: TasbeehUiState, ring: Float, screenW: Int) {
    val c = AppTheme.colors
    val vw = screenW / 100f
    val size = when {
        state.countLength >= 6 -> (8.5f * vw).coerceIn(28f, 34f) // .xlong
        state.countLength >= 4 -> (11f * vw).coerceIn(36f, 44f) // .long
        else -> (14f * vw).coerceIn(44f, 56f)
    }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
        Icon(AppIcons.Brand, null, Modifier.size((ring * 0.1f).dp), tint = c.goldSoft)
        Text(state.countText, style = cssText(size.sp, 400, 1.1f), color = c.white, maxLines = 1)
        Text(stringResource(R.string.ts_taps), style = cssText(14.sp, 500, 1.3f), color = Color.White.copy(alpha = 0.75f))
    }
}

/**
 * `.ts-tap`: 84 gold circle (radial gradient at 36% 28%), 5px white 16% ring (spread, grows to 18px and fades while `.hit`),
 * soft shadow, press scale .94 (0.12 s). [ripple] is 1f when idle.
 */
@Composable
private fun TapButton(ripple: Float, onClick: () -> Unit) {
    val c = AppTheme.colors
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(120), label = "tsTapScale")
    val tapCd = stringResource(R.string.ts_tap_cd)
    Box(
        Modifier
            .padding(top = 14.dp)
            .size(84.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(8.dp, CircleShape, clip = false, ambientColor = Color(0xFF002808), spotColor = Color(0xFF002808))
            .drawBehind {
                val running = ripple < 1f
                val spread = if (running) 5f + 13f * ripple else 5f
                val alpha = if (running) 0.35f * (1f - ripple) else 0.16f
                drawCircle(Color.White.copy(alpha = alpha), size.width / 2f + spread.dp.toPx())
                drawCircle(
                    Brush.radialGradient(
                        0f to c.plGoldHi, 0.55f to c.gold, 1f to c.plGoldLo,
                        center = Offset(size.width * 0.36f, size.height * 0.28f),
                        radius = hypot(size.width * 0.64f, size.height * 0.72f), // farthest-corner
                    ),
                )
            }
            .clip(CircleShape)
            .semantics { contentDescription = tapCd }
            .clickable(interactionSource = src, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.ts_tap), style = cssText(18.sp, 600, 1f), color = c.gInk)
    }
}

// ---------------------------------------------------------------------------------------------------------------
// The bead ring (SVG viewBox 300 x 300 of the HTML, drawn in the same units)
// ---------------------------------------------------------------------------------------------------------------

private val PearlStops = arrayOf(0f to Color(0xFFFFFFFF), 0.55f to Color(0xFFF1E6CC), 1f to Color(0xFFC9B78D))
private val GoldStops = arrayOf(0f to Color(0xFFFFF3BD), 0.5f to Color(0xFFF0C64E), 1f to Color(0xFFA87A14))
private val ImamStops = arrayOf(0f to Color(0xFF2F9A58), 0.55f to Color(0xFF0B5A2A), 1f to Color(0xFF03280F))
private val BeadInk = Color(0xFF022B0D)

/** SVG radialGradient in objectBoundingBox units (fx, fy = focus as a fraction of the box, radius .85 of its width). */
private fun beadBrush(stops: Array<Pair<Float, Color>>, cx: Float, cy: Float, r: Float, fx: Float, fy: Float): Brush =
    Brush.radialGradient(*stops, center = Offset(cx - r + fx * 2f * r, cy - r + fy * 2f * r), radius = 1.7f * r)

/** HTML tsPop: 0 -> 1 -> 1.45 at 50% -> 1 (ease-out in each half). [p] is 0..1, 1f = idle. */
private fun popScale(p: Float): Float =
    if (p >= 1f) 1f else if (p < 0.5f) 1f + 0.45f * EaseOut.transform(p * 2f) else 1f + 0.45f * (1f - EaseOut.transform((p - 0.5f) * 2f))

/**
 * The 33 beads on a circle (r 120 around 150,150) at slots 1..33 of 34 (slot 0 is the imam bead at the top), the first
 * [lit] gold and the rest pearl; the bead at [popIndex] is scaled by [popScale]; then the tassel and the imam bead.
 */
private fun DrawScope.drawRosary(lit: Int, popIndex: Int, popScale: Float, tassel: Color) {
    val k = size.width / 300f
    withTransform({ scale(k, k, Offset.Zero) }) {
        val step = (2.0 * PI / 34.0).toFloat()
        val xs = FloatArray(Rosary.BEADS) { 150f + 120f * sin((it + 1) * step) }
        val ys = FloatArray(Rosary.BEADS) { 150f - 120f * cos((it + 1) * step) }

        // string
        drawCircle(BeadInk.copy(alpha = 0.55f), 120f, Offset(150f, 150f), style = Stroke(1.6f))

        // drop-shadow approximation (CSS: drop-shadow(0 4px 5px rgba(0,40,10,.4))): a soft disc under every bead
        val shadow = Color(0xFF00280A).copy(alpha = 0.4f)
        fun soft(cx: Float, cy: Float, r: Float) = drawCircle(
            Brush.radialGradient(0f to shadow, r / (r + 5f) to shadow, 1f to shadow.copy(alpha = 0f), center = Offset(cx, cy + 4f), radius = r + 5f),
            r + 5f, Offset(cx, cy + 4f),
        )
        for (i in 0 until Rosary.BEADS) soft(xs[i], ys[i], 9.7f)
        soft(150f, 30f, 13.5f)

        // beads
        for (i in 0 until Rosary.BEADS) {
            val x = xs[i]
            val y = ys[i]
            val brush = if (i < lit) beadBrush(GoldStops, x, y, 9.7f, 0.35f, 0.3f) else beadBrush(PearlStops, x, y, 9.7f, 0.36f, 0.3f)
            val s = if (i == popIndex) popScale else 1f
            withTransform({ scale(s, s, Offset(x, y)) }) {
                drawCircle(brush, 9.7f, Offset(x, y))
                drawCircle(BeadInk.copy(alpha = 0.35f), 9.7f, Offset(x, y), style = Stroke(0.7f))
            }
            // .tbh highlight: ellipse 3.6 x 2.2 at (-3, -3.6) from the centre, rotated -35 degrees
            val hx = x - 3f
            val hy = y - 3.6f
            withTransform({ rotate(-35f, Offset(hx, hy)) }) {
                drawOval(Color.White.copy(alpha = 0.55f), Offset(hx - 3.6f, hy - 2.2f), Size(7.2f, 4.4f))
            }
        }

        // tassel (.ts-tassel: stroke --pl-gold 1.5, round caps)
        val tasselStroke = Stroke(1.5f, cap = StrokeCap.Round)
        drawPath(Path().apply { moveTo(150f, 18f); lineTo(150f, 9f) }, tassel, style = tasselStroke)
        val ends = listOf(141f to 145.5f, 144f to 147f, 147f to 148.5f, 150f to 150f, 153f to 151.5f, 156f to 153f, 159f to 154.5f)
        for ((endX, ctrlX) in ends) {
            drawPath(Path().apply { moveTo(150f, 9f); quadraticBezierTo(ctrlX, 0f, endX, -15f) }, tassel, style = tasselStroke)
        }
        drawCircle(beadBrush(GoldStops, 150f, 9f, 3.2f, 0.35f, 0.3f), 3.2f, Offset(150f, 9f))

        // imam bead at (150, 30): r 13.5, two gold bands, highlight
        drawCircle(beadBrush(ImamStops, 150f, 30f, 13.5f, 0.36f, 0.3f), 13.5f, Offset(150f, 30f))
        drawCircle(BeadInk.copy(alpha = 0.5f), 13.5f, Offset(150f, 30f), style = Stroke(1f))
        withTransform({ rotate(-35f, Offset(145.5f, 25f)) }) {
            drawOval(Color.White.copy(alpha = 0.35f), Offset(140.5f, 22f), Size(10f, 6f))
        }
        val band = Color(0xFFF0C64E).copy(alpha = 0.85f)
        drawLine(band, Offset(137f, 26.8f), Offset(163f, 26.8f), strokeWidth = 1.3f)
        drawLine(band, Offset(137f, 33.2f), Offset(163f, 33.2f), strokeWidth = 1.3f)
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Today's Progress card
// ---------------------------------------------------------------------------------------------------------------

/** `.card.ts-card`: margin 12 0 0, padding 12 14 14, 1px --line border + 1px --line outline, radius 8, --surface. */
@Composable
private fun ProgressCard(state: TasbeehUiState) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    val frac by animateFloatAsState(state.pct / 100f, tween(300, easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)), label = "tsFill")
    Column(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .drawBehind {
                val e = 1.dp.toPx()
                drawRoundRect(c.line, Offset(-e, -e), Size(size.width + 2 * e, size.height + 2 * e), CornerRadius(Radius.lg.toPx() + e))
            }
            .clip(shape)
            .background(c.surface, shape)
            .border(1.dp, c.line, shape)
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Text(stringResource(R.string.ts_progress), style = cssText(16.sp, 600, 1.65f), color = c.ink)
            Text(state.progText, style = cssText(18.sp, 600, 1.65f), color = c.gDk)
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(c.mint)) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(frac)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(c.gHi, c.g))),
                )
            }
            Text(
                state.pctText,
                style = cssText(14.sp, 400, 1.65f), color = c.muted, textAlign = TextAlign.End,
                modifier = Modifier.widthIn(min = 36.dp),
            )
        }
        // .ts-card-foot: margin-top 12, padding-top 10, dashed top border
        Row(
            Modifier
                .padding(top = 12.dp)
                .fillMaxWidth()
                .drawBehind {
                    val d = 3.dp.toPx()
                    drawLine(c.line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(d, d)))
                }
                .padding(top = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(AppIcons.TsTarget, null, Modifier.size(20.dp), tint = c.gT)
                Text(stringResource(R.string.ts_goal_row), style = cssText(16.sp, 400, 1.65f), color = c.muted)
            }
            val goalLabel = stringResource(R.string.ts_goal_label)
            Text(
                buildAnnotatedString {
                    append("$goalLabel ")
                    withStyle(SpanStyle(color = c.gDk, fontWeight = FontWeight.SemiBold)) { append(state.goalText) }
                },
                style = cssText(16.sp, 400, 1.65f), color = c.muted,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Settings bottom sheet (#tsSheet)
// ---------------------------------------------------------------------------------------------------------------

/**
 * `.ts-sheet`: full-screen scrim rgba(4,30,15,.55), the card at the bottom (max 430 wide, padding 10 18 18, top corners 12):
 * grab bar, title, Dhikr chips, Daily Goal chips, "Reset Count" (first tap arms it for 3 s) and "Done".
 * Back closes the sheet, like Escape in the HTML.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsSheet(state: TasbeehUiState, actions: TasbeehActions, onClose: () -> Unit) {
    val c = AppTheme.colors
    var arm by remember { mutableStateOf(false) }
    LaunchedEffect(arm) { if (arm) { delay(3000); arm = false } }
    val close = { arm = false; onClose() }
    BackHandler(onBack = close)
    val dhikrNames = stringArrayResource(R.array.ts_dhikr)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x8C041E0F))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = close),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 430.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = Radius.xl, topEnd = Radius.xl))
                .background(c.surface)
                // taps on the card must not reach the scrim
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 18.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(width = 40.dp, height = 4.dp).clip(CircleShape).background(c.line))
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.ts_sheet_title), style = cssText(22.sp, 600, 1.65f), color = c.ink)
            OptTitle(stringResource(R.string.ts_dhikr_title))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dhikrNames.forEachIndexed { i, name -> Chip(name, i == state.dhikr) { actions.onDhikr(i) } }
            }
            OptTitle(stringResource(R.string.ts_goal_title))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Rosary.GOALS.forEach { g -> Chip(Bn.digits(g), g == state.goal) { actions.onGoal(g) } }
            }
            // .ts-reset (margin-top 18) and .ts-done (margin-top 10)
            Spacer(Modifier.height(18.dp))
            val resetColor = if (arm) Color(0xFFC0392B) else c.ink
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .clip(CircleShape)
                    .border(1.dp, if (arm) Color(0xFFD9604F) else c.line, CircleShape)
                    .clickable(role = Role.Button) {
                        if (!arm) {
                            arm = true
                        } else {
                            actions.onReset()
                            close()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(if (arm) R.string.ts_reset_confirm else R.string.ts_reset),
                    style = cssText(16.sp, 400, 1.65f), color = resetColor,
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .clip(CircleShape)
                    .background(cssLinearGradient(100f, listOf(Color(0xFF087A4C), Color(0xFF00623D))))
                    .clickable(role = Role.Button, onClick = close),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.ts_done), style = cssText(16.sp, 600, 1.65f), color = c.white)
            }
        }
    }
}

/** `.ts-opt-title`: margin 14 0 8, 14sp, --muted. */
@Composable
private fun OptTitle(text: String) {
    Text(text, style = cssText(14.sp, 400, 1.65f), color = AppTheme.colors.muted, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
}

/** `.ts-chip`: min 40 high, padding 8 14, 1px --line, radius 8, --mint; `aria-pressed` = --g fill, white text. */
@Composable
private fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    Box(
        Modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(if (on) c.g else c.mint, shape)
            .border(1.dp, if (on) c.g else c.line, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = cssText(16.sp, 400, 1.65f), color = if (on) c.white else c.ink)
    }
}
