package com.islamic.sangi.ui.screens

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.app.ServiceCompat
import androidx.lifecycle.AndroidViewModel
import com.islamic.sangi.MainActivity
import com.islamic.sangi.R
import com.islamic.sangi.logic.AdhanPlayer
import com.islamic.sangi.logic.Notifications
import com.islamic.sangi.logic.QuranIndex
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.Fs
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssText
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

// ======================================================================
// AudioScreen: PART 1 - SCREEN UI (Compose)
// ======================================================================
/*
 * Section #audio of the HTML (CSS "Quran audio page", js/14-quran-audio.js): header, hero picture with its three invisible
 * buttons, "Select Reciter" card, "Surah List" card, the green player bar at the bottom (title, seek bar, previous /
 * play / next / repeat) and the duration of every row. The Home player lives in HomeScreen.
 *
 * The #audio colors are fixed in the CSS (they do not follow the theme), so they are constants here.
 */
private val AqBg = Color(0xFFD8E8C7)
private val AqPaper = Color(0xFFFBF9F0)
private val AqLine = Color(0xFFE8ECD9)
private val AqInk = Color(0xFF0B5230)
private val AqIcon = Color(0xFF0B6A37)
private val AqCardLine = Color(0xFFE3E9D6)
private val AqCardHi = Color(0xFFFAF8EE)
private val AqCardLo = Color(0xFFF2F1E3)
private val AqLime = Color(0xFF9BE05A) // CSS --aq-lime

/** CSS --row-h */
private val RowH = 68.dp

/** What the page does. */
class AudioActions(
    val onNavigate: (route: String) -> Unit = {},
    /** Hero button (HTML `tog`). */
    val onToggle: () -> Unit = {},
    val onReciter: (index: Int) -> Unit = {},
    /** [n] = surah 1..114 (HTML rows click). */
    val onRow: (n: Int) -> Unit = {},
    /** "See All" / "Show Less". */
    val onToggleAll: () -> Unit = {},
    /** Address of the mp3 behind the "⋮" button of a row. */
    val fileUrl: (n: Int) -> String? = { null },
    /** Player bar: previous (HTML `nav(-1)`), next, repeat. */
    val onPrev: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onRepeat: () -> Unit = {},
    /** Seek bar released at [ms]. */
    val onSeek: (ms: Int) -> Unit = {},
    /** Key of the length of surah [n] ("" = no address). */
    val durationKey: (n: Int) -> String = { "" },
    /** A row shows up / leaves the screen: the length is looked up / given up. */
    val onNeedDuration: (n: Int) -> Unit = {},
    val onDropDuration: (key: String) -> Unit = {},
)

@Composable
fun AudioScreen(
    state: AudioState,
    expanded: Boolean,
    progress: StateFlow<AudioProgress>,
    durations: StateFlow<Map<String, String>>,
    actions: AudioActions,
) {
    val c = AppTheme.colors
    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_audio),
                onNotifications = { actions.onNavigate("notifications") },
                onSettings = { actions.onNavigate("settings") },
            )
            MainZoom {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(AqBg)
                        .verticalScroll(rememberScrollState())
                        // #audio padding-bottom 14 (body[data-page=audio] main has no padding at all)
                        .padding(bottom = 14.dp),
                ) {
                    Hero(state.playing, actions)
                    Spacer(Modifier.height(5.dp)) // .aq-hero margin-bottom 5
                    ReciterCard(state, actions)
                    Spacer(Modifier.height(12.dp)) // .aq-card margin-bottom 12
                    SurahCard(state, expanded, durations, actions)
                    Spacer(Modifier.height(16.dp)) // .aq-player margin-top 16 (wins over the card's 12, flex does not collapse)
                    PlayerBar(state, progress, durations, actions)
                }
            }
            BottomBar(selected = null) { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
    }
}

// ------------------------------------------------------------------ hero

/**
 * `.aq-hero`: the picture (1024 x 564, full width) with three invisible round buttons laid on it, placed in percent of
 * the picture: bell, gear and the small play button. A button is at least 44 x 44. While playing, the picture's play
 * button is covered by a white disc with a pause sign (`.aq-hplay.on:after`, 7.4% of the width).
 */
@Composable
private fun Hero(playing: Boolean, actions: AudioActions) {
    val c = AppTheme.colors
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val w = maxWidth
        val h = w * (564f / 1024f)
        Image(
            painterResource(R.drawable.aq_hero),
            contentDescription = stringResource(R.string.title_audio),
            modifier = Modifier.fillMaxWidth().height(h),
            contentScale = ContentScale.FillBounds,
        )
        HeroHit(w, h, 0.829f, 0.227f, 0.088f, 0.16f, stringResource(R.string.cd_notifications),
            onClick = { actions.onNavigate("notifications") },
        )
        HeroHit(w, h, 0.928f, 0.227f, 0.088f, 0.16f, stringResource(R.string.cd_settings),
            onClick = { actions.onNavigate("settings") },
        )
        HeroHit(
            w, h, 0.912f, 0.833f, 0.076f, 0.136f,
            stringResource(if (playing) R.string.cd_aq_pause else R.string.cd_aq_play),
            onClick = actions.onToggle,
        ) {
            if (playing) {
                val d = w * 0.074f
                Box(Modifier.size(d).background(c.surface, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Pause, null, Modifier.size(d * 0.46f), tint = Color(0xFF0A5D2C))
                }
            }
        }
    }
}

/** `.aq-hit`: centered on ([cx], [cy]) of the picture, size = [wPct] x [hPct] of it, never smaller than 44. */
@Composable
private fun HeroHit(
    w: Dp, h: Dp, cx: Float, cy: Float, wPct: Float, hPct: Float,
    desc: String,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val bw = (w * wPct).coerceAtLeast(44.dp)
    val bh = (h * hPct).coerceAtLeast(44.dp)
    Box(
        Modifier
            .offset(x = w * cx - bw / 2, y = h * cy - bh / 2)
            .size(bw, bh)
            .clip(CircleShape)
            .semantics {
                contentDescription = desc
                role = Role.Button
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

// ------------------------------------------------------------------ cards

/**
 * `.aq-card`: margin 0 12, padding 10 12, radius 8, 1px --aq-card-line border, vertical gradient, and
 * `--shadow-sm` = a 1px --line ring around the border.
 */
@Composable
private fun AqCard(content: @Composable ColumnScope.() -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    Column(
        Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .drawBehind {
                val r = 1.dp.toPx()
                drawRoundRect(c.line, Offset(-r, -r), Size(size.width + 2 * r, size.height + 2 * r), CornerRadius(Radius.lg.toPx() + r))
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(AqCardHi, AqCardLo)))
            .border(1.dp, AqCardLine, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        content = content,
    )
}

/** `.aq-card h3`: 22 / 600 --aq-ink, 22px icon in #0b6a37, gap 12. */
@Composable
private fun CardTitle(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, Modifier.size(22.dp), tint = AqIcon)
        Text(text, style = cssText(Fs.s7, 600, 1.65f), color = AqInk)
    }
}

// ------------------------------------------------------------------ select reciter

@Composable
private fun ReciterCard(state: AudioState, actions: AudioActions) {
    val visible = AudioReciters.all.indices.filter { it !in state.hiddenReciters }
    AqCard {
        CardTitle(AppIcons.AqMic, stringResource(R.string.aq_select_reciter))
        // .aq-chips: flex-wrap, gap 8, margin-top 8; every chip is "flex: 1 1 calc(50% - 4px)": two per row, a lone one fills its row
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            visible.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { i ->
                        ReciterChip(
                            AudioReciters.all[i].nameBn, i == state.reciter, Modifier.weight(1f),
                        ) { actions.onReciter(i) }
                    }
                }
            }
        }
    }
}

/**
 * `.aq-chip`: min-height 44, padding 4 8, radius 8, 16sp / 1.35 centered. Off: 1px --line border on --tint-2.
 * On: green gradient (#14893f to #0a5d2c), white text, glow shadow, and the wave badge before the name (gap 8).
 */
@Composable
private fun ReciterChip(name: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    val look = if (on) {
        Modifier
            .shadow(4.dp, shape, clip = false, ambientColor = Color(0x4D085A28), spotColor = Color(0x4D085A28))
            .background(Brush.verticalGradient(listOf(Color(0xFF14893F), Color(0xFF0A5D2C))), shape)
            .border(1.dp, Color(0xFF0A5D2C), shape)
    } else {
        Modifier
            .background(c.tint2, shape)
            .border(1.dp, c.line, shape)
    }
    Row(
        modifier
            .heightIn(min = 44.dp)
            .then(look)
            .clip(shape)
            .semantics { selected = on }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        if (on) Image(AppIcons.AqWave, null, Modifier.size(24.dp))
        Text(
            name,
            style = cssText(Fs.s3, 400, 1.35f),
            color = if (on) c.white else c.gInk,
            textAlign = TextAlign.Center,
        )
    }
}

// ------------------------------------------------------------------ surah list

@Composable
private fun SurahCard(
    state: AudioState,
    expanded: Boolean,
    durations: StateFlow<Map<String, String>>,
    actions: AudioActions,
) {
    val c = AppTheme.colors
    val ctx = LocalContext.current
    AqCard {
        // .aq-lh: title left, "See All" right
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            CardTitle(AppIcons.AqBook, stringResource(R.string.aq_surah_list))
            Row(
                Modifier
                    .heightIn(min = 44.dp)
                    .clickable(role = Role.Button, onClick = actions.onToggleAll)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    stringResource(if (expanded) R.string.aq_show_less else R.string.aq_see_all),
                    style = cssText(Fs.s3, 400, 1.65f),
                    color = c.gInk,
                )
                Icon(AppIcons.AqArrow, null, Modifier.size(18.dp), tint = c.gInk)
            }
        }
        SurahRows(state, expanded, durations, actions, Modifier.padding(top = 8.dp)) { n ->
            // HTML: window.open(url, "_blank"): the browser opens the mp3 address
            actions.fileUrl(n)?.let { u ->
                try {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
                } catch (e: ActivityNotFoundException) {
                    // no app can open it
                }
            }
        }
    }
}

/**
 * `#aqRows`: radius 8, 1px --aq-line border, --aq-paper. Short = exactly 4 rows (68 x 4 + 2 border), cannot be scrolled by hand;
 * long = 5.5 rows (68 x 5.5), scrolls. The surah that is open is brought into view like the HTML `reveal()`:
 * above the window -> it becomes the first row; below it -> short: first row, long: last row; inside -> nothing moves.
 * Closing the long list first goes back to the top (`rows.scrollTop = 0`).
 */
@Composable
private fun SurahRows(
    state: AudioState,
    expanded: Boolean,
    durationsFlow: StateFlow<Map<String, String>>,
    actions: AudioActions,
    modifier: Modifier,
    onOpenFile: (Int) -> Unit,
) {
    val durations by durationsFlow.collectAsState()
    val shape = RoundedCornerShape(Radius.lg)
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val rowPx = with(density) { RowH.toPx() }
    val outerH = if (expanded) RowH * 5.5f else RowH * 4 + 2.dp
    val viewPx = with(density) { (outerH - 2.dp).toPx() }

    var lastExpanded by remember { mutableStateOf(expanded) }
    LaunchedEffect(state.surah, expanded) {
        if (lastExpanded != expanded) {
            if (!expanded) listState.scrollToItem(0)
            lastExpanded = expanded
        }
        val y = (state.surah - 1) * rowPx
        val top = listState.firstVisibleItemIndex * rowPx + listState.firstVisibleItemScrollOffset
        val target = when {
            y < top -> y
            y + rowPx > top + viewPx -> if (!expanded) y else y + rowPx - viewPx
            else -> top
        }
        if (target != top) {
            val index = (target / rowPx).toInt()
            listState.scrollToItem(index, (target - index * rowPx).roundToInt())
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(outerH)
            .clip(shape)
            .background(AqPaper)
            .border(1.dp, AqLine, shape)
            .padding(1.dp),
    ) {
        LazyColumn(Modifier.fillMaxSize(), state = listState, userScrollEnabled = expanded) {
            items(114, key = { it }) { i ->
                val n = i + 1
                // HTML IntersectionObserver: a row that is on the screen asks for its length, one that leaves gives it up.
                // The key changes with the reciter and when the API answer changes the address (HTML `times()`).
                val key = remember(state.reciter, state.apiRev) { actions.durationKey(n) }
                DisposableEffect(n, key) {
                    if (key.isNotEmpty()) actions.onNeedDuration(n)
                    onDispose { if (key.isNotEmpty()) actions.onDropDuration(key) }
                }
                SurahRow(
                    n = n,
                    name = QuranIndex.BN[i],
                    current = n == state.surah,
                    playing = n == state.surah && state.playing,
                    last = n == 114,
                    onPick = { actions.onRow(n) },
                    onOpenFile = { onOpenFile(n) },
                    time = if (key.isEmpty()) "--:--" else durations[key] ?: "--:--",
                )
            }
        }
    }
}

/**
 * `.aq-row`: height 68, padding 0 4 0 12, 1px --aq-line under every row but the last.
 * Pick area (`.aq-pick`): 36 green disc with a 14 white play / pause sign, name (18, 600 when it is the open surah, gap 14),
 * duration box (`.aq-time`: min 49 x 23, radius 6, --tint-2, 18sp --g-t2). Then the 44 x 44 "⋮" button (margin-left 8).
 * [time] is the length found by [AudioDurations] while the row is visible ("--:--" until then).
 */
@Composable
private fun SurahRow(
    n: Int,
    name: String,
    current: Boolean,
    playing: Boolean,
    last: Boolean,
    onPick: () -> Unit,
    onOpenFile: () -> Unit,
    time: String = "--:--",
) {
    val c = AppTheme.colors
    val discShadow = Color(0x4D085A28) // rgba(8,90,40,.3)
    Box(
        Modifier
            .fillMaxWidth()
            .height(RowH)
            .drawBehind {
                if (!last) drawRect(AqLine, Offset(0f, size.height - 1.dp.toPx()), Size(size.width, 1.dp.toPx()))
            },
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = 4.dp, bottom = if (last) 0.dp else 1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(role = Role.Button, onClick = onPick),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(36.dp)
                        .shadow(2.dp, CircleShape, clip = false, ambientColor = discShadow, spotColor = discShadow)
                        .background(Brush.verticalGradient(listOf(Color(0xFF128A42), Color(0xFF0A5B2A))), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (playing) AppIcons.Pause else AppIcons.Play, null, Modifier.size(14.dp), tint = c.white)
                }
                Text(
                    name,
                    style = cssText(Fs.s4, if (current) 600 else 400, 1.65f),
                    color = c.gInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 14.dp),
                )
                Box(
                    Modifier
                        .defaultMinSize(minWidth = 49.dp)
                        .height(23.dp)
                        .background(c.tint2, RoundedCornerShape(Radius.sm))
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(time, style = cssText(Fs.s4, 400, 1.0f), color = c.gT2, maxLines = 1)
                }
            }
            Box(
                Modifier
                    .padding(start = 8.dp)
                    .size(44.dp)
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.cd_aq_open_file), onClick = onOpenFile),
                contentAlignment = Alignment.Center,
            ) {
                Icon(AppIcons.AqDots, stringResource(R.string.cd_aq_open_file), Modifier.size(18.dp), tint = c.gInk)
            }
        }
    }
}

// ------------------------------------------------------------------ player bar

/**
 * `.aq-player`: margin 0 12, height 79, border 2 rgba(150,230,160,.85), radius 12, vertical gradient #128540 to #0a5a2b,
 * glow shadow; inside (padding 0 14, gap 10): round music badge (48), 1px divider, the middle part (title, seek bar,
 * times) and the controls (previous, play / pause 44, next, repeat).
 *
 * Position and length come from [progress] (collected here, so only the bar redraws 4 times a second). While the finger is
 * on the seek bar the bar shows the finger's place; the file is moved when the finger is lifted (HTML `dg`, pointerup).
 * When the file has no length yet the length found for the row is shown (HTML `D[dkn(st.n)]`).
 */
@Composable
private fun PlayerBar(
    state: AudioState,
    progress: StateFlow<AudioProgress>,
    durations: StateFlow<Map<String, String>>,
    actions: AudioActions,
) {
    val p by progress.collectAsState()
    val known by durations.collectAsState()
    var drag by remember { mutableStateOf(-1f) }
    val shape = RoundedCornerShape(12.dp)
    val white = Color.White

    val d = p.durationMs
    val t = if (drag >= 0f && d > 0) (drag * d).toInt() else p.positionMs
    val f = if (d > 0) min(1f, t.toFloat() / d) else 0f
    val title = stringResource(
        when {
            state.bad -> R.string.aq_cant_play
            state.hasSource -> R.string.aq_now_playing
            else -> R.string.aq_selected
        },
    ) + " \u2022 " + QuranIndex.BN[state.surah - 1]
    val total = if (d > 0) {
        AudioDurations.fmt(d)
    } else {
        known[actions.durationKey(state.surah)] ?: "--:--"
    }

    Box(
        Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .height(79.dp)
            .shadow(10.dp, shape, clip = false, ambientColor = Color(0x7378DC82), spotColor = Color(0x4D085028))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF128540), Color(0xFF0A5A2B))))
            .border(2.dp, Color(0xD996E6A0), shape),
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 2.dp), // 2 border + 14 padding
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // .aq-music
            Box(
                Modifier
                    .size(48.dp)
                    .shadow(6.dp, CircleShape, clip = false, ambientColor = Color(0x998CE68C), spotColor = Color(0x998CE68C))
                    .background(Brush.radialGradient(listOf(Color(0xFF1E9A4A), Color(0xFF0D6A30))), CircleShape)
                    .border(2.dp, Color(0xFF8DE08F), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(AppIcons.AqMusic, null, Modifier.size(26.dp), tint = white)
            }
            // .aq-sep: width 1, margin 14 2
            Box(
                Modifier
                    .padding(horizontal = 2.dp, vertical = 14.dp)
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(Color(0x59FFFFFF)),
            )
            // .aq-mid
            Column(Modifier.weight(1f)) {
                Text(title, style = cssText(Fs.s4, 400, 1.65f), color = white, maxLines = 1, overflow = TextOverflow.Ellipsis)
                SeekBar(
                    frac = f,
                    enabled = d > 0,
                    desc = stringResource(R.string.cd_aq_seek),
                    onDrag = { drag = it },
                    onDone = { v ->
                        drag = -1f
                        if (d > 0) actions.onSeek((v * d).toInt())
                    },
                    onCancel = { drag = -1f },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(AudioDurations.fmt(t), style = cssText(Fs.s3, 400, 1.65f), color = white, maxLines = 1)
                    Text(total, style = cssText(Fs.s3, 400, 1.65f), color = white, maxLines = 1)
                }
            }
            // .aq-ctrl
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BarButton(AppIcons.Prev, stringResource(R.string.cd_aq_prev), white, actions.onPrev)
                PlayButton(state.playing, state.loading, actions.onToggle)
                BarButton(AppIcons.Next, stringResource(R.string.cd_aq_next), white, actions.onNext)
                BarButton(
                    AppIcons.Repeat, stringResource(R.string.cd_aq_repeat),
                    if (state.repeat) AqLime else white, actions.onRepeat,
                    selected = state.repeat,
                )
            }
        }
    }
}

/** `.aq-cb` / `.aq-rp`: 26 x 34, 22 icon. */
@Composable
private fun BarButton(icon: ImageVector, desc: String, tint: Color, onClick: () -> Unit, selected: Boolean? = null) {
    Box(
        Modifier
            .size(26.dp, 34.dp)
            .semantics {
                contentDescription = desc
                if (selected != null) this.selected = selected
            }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = tint)
    }
}

/** `.aq-pp`: 44 round button, 2px #e6ffd9 ring, glow; while loading a lime quarter ring turns around it (`.ld:after`). */
@Composable
private fun PlayButton(playing: Boolean, loading: Boolean, onClick: () -> Unit) {
    // the outer box is not clipped, so the turning ring (inset -6) can be drawn outside the button
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .shadow(6.dp, CircleShape, clip = false, ambientColor = Color(0x8CB4FFAA), spotColor = Color(0x8CB4FFAA))
                .background(Color(0x0FFFFFFF), CircleShape)
                .border(2.dp, Color(0xFFE6FFD9), CircleShape)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            val desc = stringResource(if (playing) R.string.cd_aq_pause else R.string.cd_aq_play)
            Icon(if (playing) AppIcons.Pause else AppIcons.Play, desc, Modifier.size(22.dp), tint = Color.White)
        }
        if (loading) Spinner()
    }
}

/** inset -6, 3px border, only the top side lime, 0.9 s per turn. */
@Composable
private fun Spinner() {
    val turn = rememberInfiniteTransition(label = "aqSpin").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "aqSpinAngle",
    )
    Canvas(Modifier.requiredSize(56.dp)) {
        val w = 3.dp.toPx()
        rotate(turn.value) {
            drawArc(
                color = AqLime,
                startAngle = -135f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(w / 2, w / 2),
                size = Size(size.width - w, size.height - w),
                style = Stroke(w),
            )
        }
    }
}

/**
 * `.aq-bar`: 20 high; 4px track (white 28%) 8px from the top, lime fill, 14px white knob. Touch or drag anywhere on it
 * (Compose widens the touch area to 48 like the CSS `:after inset -12px 0`); [onDone] gets the place where the finger
 * was lifted. Not usable until the length of the file is known ([enabled]).
 */
@Composable
private fun SeekBar(
    frac: Float,
    enabled: Boolean,
    desc: String,
    onDrag: (Float) -> Unit,
    onDone: (Float) -> Unit,
    onCancel: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(20.dp)
            .semantics {
                contentDescription = desc
                progressBarRangeInfo = ProgressBarRangeInfo(frac, 0f..1f)
                if (enabled) setProgress { v ->
                    onDone(v.coerceIn(0f, 1f))
                    true
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.toFloat()
                    var last = (down.position.x / w).coerceIn(0f, 1f)
                    onDrag(last)
                    val finished = drag(down.id) { ch ->
                        last = (ch.position.x / w).coerceIn(0f, 1f)
                        onDrag(last)
                        ch.consume()
                    }
                    if (finished) onDone(last) else onCancel()
                }
            }
            .drawBehind {
                val top = 8.dp.toPx()
                val bar = 4.dp.toPx()
                val r = CornerRadius(2.dp.toPx())
                drawRoundRect(Color(0x47FFFFFF), Offset(0f, top), Size(size.width, bar), r)
                drawRoundRect(AqLime, Offset(0f, top), Size(size.width * frac, bar), r)
                val cx = size.width * frac
                val cy = 10.dp.toPx()
                drawCircle(Color(0x59000000), 8.dp.toPx(), Offset(cx, cy + 1.dp.toPx())) // knob shadow 0 1 4
                drawCircle(Color.White, 7.dp.toPx(), Offset(cx, cy))
            },
    )
}

// ======================================================================
// AudioScreen: PART 2 - PAGE LOGIC (engine, view model, state; formerly logic/AudioPage.kt)
// ======================================================================
// ======================================================================
// QuranAudio
// ======================================================================
/**
 * What the Quran Audio page shows. Mirrors the HTML state object `st` plus the facts read from the `<audio>` element.
 *
 *  - [reciter] = index in [AudioReciters.all], [surah] = 1..114 (both are saved, HTML `aqState`).
 *  - [hasSource] = HTML `A.getAttribute("src")`: a surah was opened at least once.
 *  - [playing] = HTML `!A.paused && !A.ended`. It is also true while the file is still loading and about to start.
 *  - [loading] = the spinner on the play buttons (HTML `ld`).
 *  - [bad] = HTML `bad`: no server could play it ("Can't play").
 *  - [hiddenReciters] = HTML `c.x`: reciters the mp3quran API has no recording for.
 *  - [shuffle] / [speed] = HTML `st.shuf` / `st.spd` (saved). [favorites] = HTML `FV` (surah numbers, in the order added),
 *    [mark] = HTML `MK` (the one saved place). The buttons for them are on the Home player.
 *  - [apiRev] counts how often the API answer changed the addresses (row durations are looked up again then, HTML `times()`).
 */
data class AudioState(
    val reciter: Int = 0,
    val surah: Int = 1,
    val repeat: Boolean = false,
    val hasSource: Boolean = false,
    val playing: Boolean = false,
    val loading: Boolean = false,
    val bad: Boolean = false,
    val hiddenReciters: Set<Int> = emptySet(),
    val shuffle: Boolean = false,
    val speed: Float = 1f,
    val favorites: List<Int> = emptyList(),
    val mark: AudioMark? = null,
    val apiRev: Int = 0,
)

/** HTML `MK`: surah [n], reciter index [r], second [t] where the person put the bookmark. */
data class AudioMark(val n: Int, val r: Int, val t: Int)

/** Position and length of the file that is open, in milliseconds (0 = unknown). Used by the player bar. */
data class AudioProgress(val positionMs: Int = 0, val durationMs: Int = 0)

/**
 * Android side of js/14-quran-audio.js: the hidden `<audio id="aqAudio">` and everything that drives it.
 *
 * App-wide object (not per screen) so the recitation keeps playing while the person moves between pages, and so the
 * Home player can use it later. Call everything from the main thread (UI and ViewModels do).
 *
 * Covers: reciter / surah state and its saving, mp3quran API lookup, URL list with fallback server, play / pause,
 * previous / next, repeat, seek, auto-advance, retry on errors, one-sound-at-a-time with the adhan, speed, shuffle,
 * favorites, bookmark, remembered surah durations ([AudioDurations]), audio focus, the notification + background
 * service ([QuranAudioService]), and retry when the network is back.
 */
object QuranAudio {
    private const val PREFS = "quran_audio"
    private const val API_URL = "https://www.mp3quran.net/api/v3/reciters?language=eng"

    /** HTML `SPD`: the speed button goes through these in this order. */
    val SPEEDS = listOf(1f, 1.25f, 1.5f, 2f, 0.75f)
    private val apiHost = Regex("^https://[\\w.-]*mp3quran\\.net/")
    private val murattal = Regex("murattal", RegexOption.IGNORE_CASE)
    private val hafs = Regex("hafs", RegexOption.IGNORE_CASE)
    private val mujawwad = Regex("mujawwad", RegexOption.IGNORE_CASE)

    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val attrs: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private var app: Context? = null

    private val _state = MutableStateFlow(AudioState())
    val state: StateFlow<AudioState> = _state.asStateFlow()

    private val _progress = MutableStateFlow(AudioProgress())
    val progress: StateFlow<AudioProgress> = _progress.asStateFlow()

    private var player: MediaPlayer? = null
    private var prepared = false
    private var lastPos = 0

    /** HTML `U` (the urls of the open surah), `ui` (which one is in use), `tries`. */
    private var urls: List<String> = emptyList()
    private var ui = 0
    private var tries = 0

    /** HTML `gt`: a newer go() makes an older, still waiting one give up. */
    private var gen = 0

    /** HTML `pend` (start here, ms), `pf` (start at this fraction, used when the reciter changes), `rs` (resume point after "Can't play"). */
    private var pend = 0
    private var pf = 0f
    private var rs = 0

    /** True when the file should start as soon as it is ready (HTML: play() was called). */
    private var wantPlay = true

    private var apiJob: Job? = null
    private var apiLoaded = false
    private var apiT = 0L

    /** Audio focus (HTML has none; a native app must not talk over other apps' sound). */
    private var focusRequest: AudioFocusRequest? = null

    /** True when a pause was caused by a transient focus loss (another app's short sound), not by the person. */
    private var pausedByFocus = false

    /** Keeps Wi-Fi at full speed while a recitation plays with the screen off (the wake lock only keeps the CPU awake). */
    private var wifiLock: WifiManager.WifiLock? = null

    @Suppress("DEPRECATION")
    private fun holdWifi(on: Boolean) {
        try {
            if (on) {
                if (wifiLock == null) {
                    val wm = app?.applicationContext?.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
                    wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "quran_audio").apply { setReferenceCounted(false) }
                }
                if (wifiLock?.isHeld == false) wifiLock?.acquire()
            } else if (wifiLock?.isHeld == true) {
                wifiLock?.release()
            }
        } catch (e: Exception) {
            // no Wi-Fi service / permission: playback goes on without the lock
        }
    }
    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                pausedByFocus = false
                pauseInternal(abandon = true)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (_state.value.playing) {
                    pausedByFocus = true
                    pauseInternal(abandon = false)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                try { player?.setVolume(0.25f, 0.25f) } catch (e: Exception) { /* ignore */ }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                try { player?.setVolume(1f, 1f) } catch (e: Exception) { /* ignore */ }
                if (pausedByFocus) {
                    pausedByFocus = false
                    play()
                }
            }
        }
    }

    // ---------------------------------------------------------------- start up

    /** Reads the saved state (HTML `aqState` and `aqApi`). Safe to call more than once. */
    fun attach(c: Context) {
        if (app != null) return
        val a = c.applicationContext
        app = a
        AudioDurations.attach(a)
        val sp = a.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        var r = sp.getInt("r", 0)
        if (r !in AudioReciters.all.indices) r = 0
        var n = sp.getInt("n", 1)
        if (n !in 1..114) n = 1
        try {
            val o = JSONObject(sp.getString("api", "{}") ?: "{}")
            AudioReciters.all.forEachIndexed { i, rc ->
                val v = o.optString(i.toString(), "")
                if (apiHost.containsMatchIn(v)) rc.api = v
            }
        } catch (e: Exception) {
            // a damaged value is ignored, like the HTML try / catch
        }
        val fav = ArrayList<Int>()
        try {
            val arr = JSONArray(sp.getString("fav", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val v = arr.optInt(i, 0)
                if (v in 1..114 && v !in fav) fav.add(v)
            }
        } catch (e: Exception) {
            // a damaged list is ignored
        }
        var mark: AudioMark? = null
        try {
            val o = JSONObject(sp.getString("mark", "") ?: "")
            val mn = o.optInt("n", 0)
            val mr = o.optInt("r", -1)
            val mt = o.optInt("t", -1)
            if (mn in 1..114 && mr in AudioReciters.all.indices && mt >= 0) mark = AudioMark(mn, mr, mt)
        } catch (e: Exception) {
            // no bookmark, or a damaged one (HTML: MK = null)
        }
        val spd = sp.getFloat("spd", 1f)
        _state.value = AudioState(
            reciter = r, surah = n, repeat = sp.getBoolean("rep", false),
            shuffle = sp.getBoolean("shuf", false), speed = if (spd in SPEEDS) spd else 1f,
            favorites = fav, mark = mark,
        )
    }

    private fun save() {
        val s = _state.value
        app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
            ?.putInt("r", s.reciter)?.putInt("n", s.surah)?.putBoolean("rep", s.repeat)
            ?.putBoolean("shuf", s.shuffle)?.putFloat("spd", s.speed)?.apply()
    }

    // ---------------------------------------------------------------- addresses

    /** HTML `urls(n)`: the api server first (when it differs), then the fixed one. */
    fun urlsFor(n: Int, reciter: Int = _state.value.reciter): List<String> {
        loadApi()
        return buildUrls(n, reciter)
    }

    /** Same list, but never asks the API: safe to call while the screen is being drawn. */
    fun peekUrls(n: Int, reciter: Int = _state.value.reciter): List<String> = buildUrls(n, reciter)

    private fun buildUrls(n: Int, reciter: Int): List<String> {
        val c = AudioReciters.all[reciter]
        val file = n.toString().padStart(3, '0') + ".mp3" // never String.format: some locales use other digits
        val api = c.api
        val bases = if (api != null && api != c.fallback) listOf(api, c.fallback) else listOf(c.fallback)
        return bases.filterNotNull().map { it + file }
    }

    /** HTML `loadApi()`: asks the mp3quran API once (again after 15 s if it failed) which servers have each reciter. */
    private fun loadApi(): Job? {
        apiJob?.let { if (it.isActive) return it }
        if (apiLoaded) return null
        if (System.currentTimeMillis() - apiT < 15_000L) return null
        apiT = System.currentTimeMillis()
        val job = scope.launch {
            try {
                val json = withContext(Dispatchers.IO) { JSONObject(download(API_URL)) }
                applyApi(json)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // HTML: apiReq = null, so a later call may try again
            }
        }
        apiJob = job
        return job
    }

    private fun download(u: String): String {
        val c = URL(u).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            c.setRequestProperty("Accept", "application/json")
            if (c.responseCode !in 200..299) throw IOException("api")
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private fun applyApi(j: JSONObject) {
        val list = j.optJSONArray("reciters")
        if (list != null) {
            for (i in 0 until list.length()) {
                val x = list.optJSONObject(i) ?: continue
                val name = x.optString("name", "")
                val moshaf = x.optJSONArray("moshaf") ?: continue
                for (c in AudioReciters.all) {
                    if (!c.matches(name)) continue
                    for (k in 0 until moshaf.length()) {
                        val m = moshaf.optJSONObject(k) ?: continue
                        val server = m.optString("server", "")
                        if (m.optInt("surah_total", 0) != 114 || server.isEmpty()) continue
                        val mn = m.optString("name", "")
                        val s = (if (murattal.containsMatchIn(mn)) 2 else 0) +
                            (if (hafs.containsMatchIn(mn)) 1 else 0) -
                            (if (mujawwad.containsMatchIn(mn)) 3 else 0)
                        if (s > (c.score ?: -9)) {
                            c.score = s
                            c.api = if (server.endsWith("/")) server else "$server/"
                        }
                    }
                }
            }
        }
        apiLoaded = true
        val saved = JSONObject()
        val hidden = HashSet<Int>()
        AudioReciters.all.forEachIndexed { i, c ->
            c.api?.let { saved.put(i.toString(), it) }
            c.unavailable = c.api == null && c.fallback == null
            if (c.unavailable) hidden.add(i)
        }
        app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putString("api", saved.toString())?.apply()
        _state.update { s ->
            s.copy(hiddenReciters = hidden, reciter = if (s.reciter in hidden) 0 else s.reciter, apiRev = s.apiRev + 1)
        }
        save()
    }

    // ---------------------------------------------------------------- what the buttons do

    /** HTML `tog()`: the play / pause button (also the hero button and the row of the surah that is open). */
    fun toggle() {
        val s = _state.value
        when {
            s.bad -> {
                apiT = 0L
                go(s.surah, true, rs)
            }
            !s.hasSource -> go(s.surah, true, markStartMs(s))
            s.playing -> pause()
            else -> play()
        }
    }

    /** HTML `go(n, auto, at)`: open surah [n]; [auto] = start playing; [at] = start position in ms. */
    fun go(n: Int, auto: Boolean = true, at: Int = 0) {
        val k = ++gen
        _state.update { it.copy(surah = n, bad = false) }
        pf = 0f
        save()
        urls = urlsFor(n)
        ui = 0
        pend = if (at > 0) at else 0
        if (urls.isNotEmpty()) {
            start(auto)
            return
        }
        // no address yet: the reciter has no fixed server and the API has not answered
        release()
        _state.update { it.copy(hasSource = false, playing = false, loading = false) }
        val job = loadApi()
        scope.launch {
            job?.join()
            if (k != gen) return@launch
            urls = urlsFor(n)
            if (urls.isNotEmpty()) {
                start(auto)
            } else {
                rs = if (at > 0) at else 0
                _state.update { it.copy(bad = true) }
            }
        }
    }

    /** HTML `step(d, wrap)`. */
    fun step(d: Int, wrap: Boolean) {
        var n = _state.value.surah + d
        if (_state.value.shuffle && d > 0) {
            // HTML: a random surah, never the one that is open
            do {
                n = 1 + Random.nextInt(114)
            } while (n == _state.value.surah)
        }
        if (n < 1 || n > 114) {
            if (!wrap) return
            n = (n + 113) % 114 + 1
        }
        go(n, true)
    }

    /** HTML `nav(d)`: Previous restarts the surah when more than 3 s have played. */
    fun nav(d: Int) {
        if (d < 0 && _state.value.hasSource && currentPos() > 3000) {
            seekTo(0)
            return
        }
        step(d, true)
    }

    fun toggleRepeat() {
        val v = !_state.value.repeat
        _state.update { it.copy(repeat = v) }
        try {
            player?.isLooping = v
        } catch (e: Exception) {
            // player in a state that cannot loop: the new value is used when the next file opens
        }
        save()
    }

    /** HTML chip click: another reciter. A surah that is open continues at the same fraction, with the new voice. */
    fun selectReciter(i: Int) {
        val s = _state.value
        if (i == s.reciter || i !in AudioReciters.all.indices) return
        val was = s.playing
        val p = _progress.value
        val f = if (p.durationMs > 0) p.positionMs.toFloat() / p.durationMs else 0f
        _state.update { it.copy(reciter = i) }
        save()
        if (s.hasSource) {
            go(s.surah, was)
            pf = f
        }
    }

    /** HTML `tog()` when nothing is open yet: continue at the bookmark when it is this surah of this reciter. */
    private fun markStartMs(s: AudioState): Int {
        val m = s.mark
        return if (m != null && m.n == s.surah && m.r == s.reciter) m.t * 1000 else 0
    }

    /** HTML shuffle button. */
    fun toggleShuffle() {
        _state.update { it.copy(shuffle = !it.shuffle) }
        save()
    }

    /** HTML speed button: next value of [SPEEDS]. A file that is playing changes speed at once. */
    fun cycleSpeed() {
        val cur = _state.value.speed
        val v = SPEEDS[(SPEEDS.indexOf(cur) + 1) % SPEEDS.size]
        _state.update { it.copy(speed = v) }
        save()
        val p = player
        if (p != null && prepared && _state.value.playing) applySpeed(p)
    }

    /**
     * Sets the speed of a player. Called only right after `start()` or while the file plays: on some Android versions
     * changing the speed of a paused MediaPlayer starts it.
     */
    private fun applySpeed(p: MediaPlayer) {
        try {
            p.playbackParams = PlaybackParams().setSpeed(_state.value.speed)
        } catch (e: Exception) {
            // this file / device cannot change speed: it plays at 1x
        }
    }

    /** HTML heart button. Returns true when the surah was added (the page shows "Added to favorites"). */
    fun toggleFavorite(): Boolean {
        val n = _state.value.surah
        val list = _state.value.favorites
        val added = n !in list
        val next = if (added) list + n else list - n
        _state.update { it.copy(favorites = next) }
        app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putString("fav", JSONArray(next).toString())?.apply()
        return added
    }

    /** HTML bookmark button: saves the place (surah, reciter, second) or removes it. Returns true when it was saved. */
    fun toggleMark(): Boolean {
        val s = _state.value
        val m = s.mark
        val saved = !(m != null && m.n == s.surah && m.r == s.reciter)
        val next = if (saved) AudioMark(s.surah, s.reciter, currentPos() / 1000) else null
        _state.update { it.copy(mark = next) }
        val e = app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
        if (next == null) e?.remove("mark") else e?.putString("mark", JSONObject().put("n", next.n).put("r", next.r).put("t", next.t).toString())
        e?.apply()
        return saved
    }

    fun play() {
        val p = player ?: return
        AdhanPlayer.stop() // HTML: starting one <audio> pauses the others
        wantPlay = true
        requestFocus()
        ensureService()
        if (prepared) {
            try {
                p.start()
            } catch (e: Exception) {
                onError(p)
                return
            }
            applySpeed(p)
            holdWifi(true)
            _state.update { it.copy(playing = true, loading = false) }
            tick()
        } else {
            holdWifi(true)
            _state.update { it.copy(playing = true, loading = true) }
        }
    }

    /** Also called by [AdhanPlayer] when an adhan starts (the person's own choice: focus is given up). */
    fun pause() = pauseInternal(abandon = true)

    /** [abandon] = false when the pause is only a transient focus loss, so focus is kept to hear [AudioManager.AUDIOFOCUS_GAIN]. */
    private fun pauseInternal(abandon: Boolean) {
        val p = player ?: return
        wantPlay = false
        if (prepared) {
            try {
                if (p.isPlaying) p.pause()
            } catch (e: Exception) {
                // already stopped
            }
        }
        _state.update { it.copy(playing = false, loading = false) }
        tick()
        holdWifi(false)
        if (abandon) abandonFocus()
    }

    // ---------------------------------------------------------------- audio focus (the HTML has none)

    private fun requestFocus() {
        val a = app ?: return
        val am = a.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener(focusListener, main)
            .build()
        focusRequest = req
        am.requestAudioFocus(req) // best-effort: playback still starts even when focus is refused
    }

    private fun abandonFocus() {
        val a = app ?: return
        val req = focusRequest ?: return
        focusRequest = null
        try {
            (a.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.abandonAudioFocusRequest(req)
        } catch (e: Exception) {
            // ignore
        }
    }

    /** Keeps the recitation going with the app closed / the screen off (foreground service + notification). */
    private fun ensureService() {
        val a = app ?: return
        QuranAudioService.start(a)
    }

    /** HTML `window.addEventListener("online", ...)`: retry once the network is back, only while "Can't play" is shown. */
    fun retryIfOnline() {
        main.post {
            if (!_state.value.bad) return@post
            apiT = 0L
            go(_state.value.surah, false, rs)
        }
    }

    /** HTML `(st.spd % 1 ? st.spd : st.spd.toFixed(1)) + "x"`. Never String.format (some locales print other digits). */
    fun speedLabel(v: Float): String {
        val whole = v == v.toInt().toFloat()
        return if (whole) "${v.toInt()}.0x" else "${v}x"
    }

    fun seekTo(ms: Int) {
        val p = player ?: return
        if (!prepared) return
        try {
            p.seekTo(ms.coerceAtLeast(0))
            lastPos = ms
            _progress.update { it.copy(positionMs = ms) }
        } catch (e: Exception) {
            // ignore: the file is not ready for seeking
        }
    }

    // ---------------------------------------------------------------- the player

    private fun start(auto: Boolean) {
        tries = 0
        wantPlay = auto
        if (auto) AdhanPlayer.stop()
        open(urls[0])
    }

    /** Sets the source of a new MediaPlayer (HTML `A.src = ...`). */
    private fun open(url: String) {
        val a = app ?: return
        release()
        _progress.value = AudioProgress()
        lastPos = 0
        val p = MediaPlayer()
        player = p
        _state.update { it.copy(hasSource = true, playing = wantPlay, loading = wantPlay, bad = false) }
        try {
            p.setAudioAttributes(attrs)
            p.setWakeMode(a, PowerManager.PARTIAL_WAKE_LOCK)
            p.isLooping = _state.value.repeat
            p.setOnPreparedListener { onPrepared(it) }
            p.setOnCompletionListener { onCompleted(it) }
            p.setOnErrorListener { pl, _, _ ->
                onError(pl)
                true
            }
            p.setOnInfoListener { pl, what, _ ->
                onInfo(pl, what)
                false
            }
            p.setDataSource(url)
            p.prepareAsync()
        } catch (e: Exception) {
            onError(p)
        }
    }

    private fun onPrepared(p: MediaPlayer) {
        if (player !== p) return
        prepared = true
        val d = try { p.duration } catch (e: Exception) { 0 }
        try {
            if (pend > 0 && d > 0 && pend < d) {
                p.seekTo(pend)
                lastPos = pend
            } else if (pf > 0f && d > 0) {
                lastPos = (pf * d).toInt()
                p.seekTo(lastPos)
            }
        } catch (e: Exception) {
            // start from the beginning
        }
        pend = 0
        pf = 0f
        _progress.value = AudioProgress(lastPos, if (d > 0) d else 0)
        // HTML loadedmetadata: remember the length for the row of this surah
        if (d > 0) urls.getOrNull(ui)?.let { AudioDurations.put(AudioDurations.key(it), AudioDurations.fmt(d)) }
        if (wantPlay) {
            AdhanPlayer.stop()
            requestFocus()
            ensureService()
            try {
                p.start()
            } catch (e: Exception) {
                onError(p)
                return
            }
            applySpeed(p)
            holdWifi(true)
            _state.update { it.copy(playing = true, loading = false) }
        } else {
            holdWifi(false)
            _state.update { it.copy(playing = false, loading = false) }
        }
        tick()
    }

    /** HTML `ended`: the next surah (a repeating file never ends, MediaPlayer loops it). */
    private fun onCompleted(p: MediaPlayer) {
        if (player !== p) return
        _state.update { it.copy(playing = false) }
        if (!_state.value.repeat) step(1, true)
    }

    private fun onInfo(p: MediaPlayer, what: Int) {
        if (player !== p) return
        when (what) {
            MediaPlayer.MEDIA_INFO_BUFFERING_START -> setLoading(true)
            MediaPlayer.MEDIA_INFO_BUFFERING_END -> setLoading(false)
        }
    }

    /**
     * HTML `error` handler: after more than 1 s of playing try the same address again (twice), then the next address,
     * and at last show "Can't play" (the place is kept in [rs] for the retry button).
     */
    private fun onError(p: MediaPlayer) {
        if (player !== p) return
        val t = lastPos
        if (t > 1000) pend = t
        wantPlay = true
        if (t > 1000 && tries < 2) {
            tries++
            open(urls[ui])
        } else if (ui < urls.size - 1) {
            ui++
            open(urls[ui])
        } else {
            release()
            rs = if (t > 1000) t else 0
            holdWifi(false)
            _state.update { it.copy(bad = true, playing = false, loading = false) }
        }
    }

    private fun setLoading(v: Boolean) {
        _state.update { if (it.loading == v) it else it.copy(loading = v) }
    }

    private fun release() {
        val p = player
        player = null
        prepared = false
        main.removeCallbacks(ticker)
        if (p != null) {
            try {
                p.setOnPreparedListener(null)
                p.setOnCompletionListener(null)
                p.setOnErrorListener(null)
                p.setOnInfoListener(null)
            } catch (e: Exception) {
                // ignore
            }
            try {
                p.release()
            } catch (e: Exception) {
                // ignore
            }
        }
    }

    private fun currentPos(): Int {
        val p = player ?: return 0
        if (!prepared) return 0
        return try { p.currentPosition } catch (e: Exception) { lastPos }
    }

    // ---------------------------------------------------------------- progress (HTML timeupdate)

    private val ticker = object : Runnable {
        override fun run() {
            val p = player
            if (p != null && prepared) {
                val pos = try { p.currentPosition } catch (e: Exception) { lastPos }
                val d = try { p.duration } catch (e: Exception) { 0 }
                lastPos = pos
                _progress.value = AudioProgress(pos, if (d > 0) d else 0)
            }
            if (_state.value.playing) main.postDelayed(this, 250L)
        }
    }

    private fun tick() {
        main.removeCallbacks(ticker)
        main.post(ticker)
    }
}

// ======================================================================
// QuranAudioService
// ======================================================================
/**
 * Background piece: keeps the recitation going (and controllable) with the app closed or the screen off.
 * The HTML has no equivalent (a browser tab simply keeps playing); this mirrors what a native media app does:
 * a foreground service (type mediaPlayback) that owns a platform [MediaSession] (play/pause/seek/skip, also usable
 * from a Bluetooth headset or a watch) and a notification built with [Notification.MediaStyle] (previous / play-pause /
 * next). It never decides what to play: all of that stays in [QuranAudio]; this class only reflects its state.
 *
 * Lifecycle: started by [QuranAudio] the moment a surah begins playing ([start]); stays in the foreground while
 * playing, drops to a plain (dismissible) notification while paused with a surah still open, and stops itself the
 * moment nothing is open any more (HTML `A.getAttribute("src")` false) or the notification's "Close" action is used.
 */
class QuranAudioService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var collectJob: Job? = null
    private var progressJob: Job? = null
    private var session: MediaSession? = null
    private var lastWasForeground = false

    /** Where the session thinks the file is: [basePos] ms at [baseTime] (elapsedRealtime), moving at the speed when playing. */
    private var basePos = 0L
    private var baseTime = 0L
    private var metaDuration = -1L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        val s = MediaSession(this, "quran_audio")
        s.setCallback(object : MediaSession.Callback() {
            override fun onPlay() {
                // HTML `tog()`, minus the "already playing" branch (play() is never sent then)
                val st = QuranAudio.state.value
                if (st.bad || !st.hasSource) QuranAudio.toggle() else if (!st.playing) QuranAudio.play()
            }
            override fun onPause() {
                if (QuranAudio.state.value.playing) QuranAudio.pause()
            }
            override fun onSkipToPrevious() = QuranAudio.nav(-1)
            override fun onSkipToNext() = QuranAudio.nav(1)
            override fun onSeekTo(pos: Long) = QuranAudio.seekTo(pos.toInt())
        })
        s.isActive = true
        session = s
        // Reflect QuranAudio as long as the service lives; render() decides foreground vs. plain vs. stop.
        collectJob = scope.launch {
            QuranAudio.state.collectLatest { st ->
                render(st)
            }
        }
        // A seek (in the app, or from the notification) or a newly known length: tell the session at once, so the
        // notification's bar is right. Normal playing is extrapolated by the system, so nothing is sent for it.
        progressJob = scope.launch {
            QuranAudio.progress.collect { p ->
                val st = QuranAudio.state.value
                if (!st.hasSource || session == null) return@collect
                if (p.durationMs.toLong() != metaDuration) pushMeta(st)
                val now = SystemClock.elapsedRealtime()
                val expected = if (st.playing && !st.loading) basePos + ((now - baseTime) * st.speed).toLong() else basePos
                if (abs(p.positionMs - expected) > 1500L) pushState(st, p.positionMs.toLong())
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForegroundService() promises that startForeground() follows within seconds, whatever the state is now
        // (a pause or an error may have come in between). Only the plain start has that promise; the button intents do not.
        if (intent?.action == null) promote(QuranAudio.state.value)
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> QuranAudio.toggle()
            ACTION_PREV -> QuranAudio.nav(-1)
            ACTION_NEXT -> QuranAudio.nav(1)
            ACTION_CLOSE -> {
                if (QuranAudio.state.value.playing) QuranAudio.toggle()
                finish()
                return START_NOT_STICKY
            }
        }
        // the first start (and every later one): make sure the current state is shown right away
        render(QuranAudio.state.value)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        collectJob?.cancel()
        progressJob?.cancel()
        session?.release()
        session = null
        super.onDestroy()
    }

    private fun render(st: AudioState) {
        if (!st.hasSource) {
            finish()
            return
        }
        val surah = QuranIndex.BN.getOrNull(st.surah - 1) ?: ""
        val reciter = if (st.bad) getString(com.islamic.sangi.R.string.aq_cant_play) else AudioReciters.all.getOrNull(st.reciter)?.nameBn.orEmpty()
        pushMeta(st)
        pushState(st, QuranAudio.progress.value.positionMs.toLong())

        val notification = buildNotification(st, surah, reciter)
        if (st.playing) {
            lastWasForeground = true
            try {
                val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
            } catch (e: Exception) {
                // Android refused the foreground start: fall back to a plain notification, never crash
                (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIFICATION_ID, notification)
            }
        } else {
            if (lastWasForeground) {
                lastWasForeground = false
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
            }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun pushMeta(st: AudioState) {
        val surah = QuranIndex.BN.getOrNull(st.surah - 1) ?: ""
        val reciter = if (st.bad) getString(com.islamic.sangi.R.string.aq_cant_play) else AudioReciters.all.getOrNull(st.reciter)?.nameBn.orEmpty()
        val dur = QuranAudio.progress.value.durationMs.toLong()
        metaDuration = dur
        session?.setMetadata(
            android.media.MediaMetadata.Builder()
                .putString(android.media.MediaMetadata.METADATA_KEY_TITLE, surah)
                .putString(android.media.MediaMetadata.METADATA_KEY_ARTIST, reciter)
                .putLong(android.media.MediaMetadata.METADATA_KEY_DURATION, if (dur > 0) dur else -1L)
                .build(),
        )
    }

    private fun pushState(st: AudioState, pos: Long) {
        basePos = pos
        baseTime = SystemClock.elapsedRealtime()
        val playbackState = if (st.loading) {
            PlaybackState.STATE_BUFFERING
        } else if (st.playing) {
            PlaybackState.STATE_PLAYING
        } else {
            PlaybackState.STATE_PAUSED
        }
        session?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_SEEK_TO,
                )
                .setState(playbackState, pos, if (st.playing && !st.loading) st.speed else 0f)
                .build(),
        )
    }

    /** First thing after a plain start: go to the foreground with the notification of the current state. */
    private fun promote(st: AudioState) {
        val surah = QuranIndex.BN.getOrNull(st.surah - 1) ?: ""
        val reciter = AudioReciters.all.getOrNull(st.reciter)?.nameBn.orEmpty()
        try {
            val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
            ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(st, surah, reciter), type)
            lastWasForeground = true
        } catch (e: Exception) {
            // Android refused: render() falls back to a plain notification
        }
    }

    private fun buildNotification(st: AudioState, surah: String, reciter: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        fun action(id: Int, action: String): Notification.Action {
            val pi = PendingIntent.getService(
                this, action.hashCode(),
                Intent(this, QuranAudioService::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            return Notification.Action.Builder(id, "", pi).build()
        }
        val playPauseIcon = if (st.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val b = Notification.Builder(this, CHANNEL)
            .setSmallIcon(com.islamic.sangi.R.drawable.ic_notification)
            .setContentTitle(surah)
            .setContentText(reciter)
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setOngoing(st.playing)
            .addAction(action(android.R.drawable.ic_media_previous, ACTION_PREV))
            .addAction(action(playPauseIcon, ACTION_PLAY_PAUSE))
            .addAction(action(android.R.drawable.ic_media_next, ACTION_NEXT))
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(session?.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2),
            )
        return b.build()
    }

    private fun ensureChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
            val ch = NotificationChannel(CHANNEL, "কুরআন অডিও", NotificationManager.IMPORTANCE_LOW)
            ch.setSound(null, null)
            nm.createNotificationChannel(ch)
        }
    }

    private fun finish() {
        main.post {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    companion object {
        private const val CHANNEL = "quran_audio_playing"
        private const val NOTIFICATION_ID = 3002
        private const val ACTION_PLAY_PAUSE = "com.islamic.sangi.AUDIO_PLAY_PAUSE"
        private const val ACTION_PREV = "com.islamic.sangi.AUDIO_PREV"
        private const val ACTION_NEXT = "com.islamic.sangi.AUDIO_NEXT"
        private const val ACTION_CLOSE = "com.islamic.sangi.AUDIO_CLOSE"

        /** Safe to call often: Android ignores a foreground-service start once it is already running. */
        fun start(c: Context) {
            try {
                androidx.core.content.ContextCompat.startForegroundService(
                    c.applicationContext,
                    Intent(c.applicationContext, QuranAudioService::class.java),
                )
            } catch (e: Exception) {
                // Android refused it (rare background-start restriction): the recitation still plays in-process,
                // it is only the notification / lock-screen controls that are missing until the app is reopened
            }
        }
    }
}

// ======================================================================
// AudioViewModel
// ======================================================================
/**
 * Logic of #audio. The player itself is the app-wide [QuranAudio]; this class only keeps what belongs to the page.
 * Created once in AppNav (activity scope), so "See All" stays open when the person leaves and comes back, like the
 * HTML page that is never destroyed.
 */
class AudioViewModel(app: Application) : AndroidViewModel(app) {
    init {
        QuranAudio.attach(app)
    }

    val state: StateFlow<AudioState> = QuranAudio.state

    /** Position and length of the open file, 4 times a second while playing. Collect it only where it is shown (the bar). */
    val progress: StateFlow<AudioProgress> = QuranAudio.progress

    /** Lengths of the surahs for the rows (see [AudioDurations]). */
    val durations: StateFlow<Map<String, String>> = AudioDurations.map

    private val _expanded = MutableStateFlow(false)

    /** HTML `#aqRows.aq-long`: the surah list shows 5.5 rows and scrolls instead of 4 rows. */
    val expanded: StateFlow<Boolean> = _expanded.asStateFlow()

    fun toggleExpanded() {
        _expanded.value = !_expanded.value
    }

    /** Hero button and player button (HTML `tog`). */
    fun toggle() = QuranAudio.toggle()

    /** HTML rows click: the open surah toggles play / pause, any other surah starts. */
    fun onRow(n: Int) {
        val s = state.value
        if (n == s.surah && s.hasSource) QuranAudio.toggle() else QuranAudio.go(n)
    }

    fun onReciter(i: Int) = QuranAudio.selectReciter(i)

    /** Player bar buttons (HTML `nav(-1)`, `nav(1)`, repeat button) and its seek bar. */
    fun onPrev() = QuranAudio.nav(-1)

    fun onNext() = QuranAudio.nav(1)

    fun onRepeat() = QuranAudio.toggleRepeat()

    fun onSeek(ms: Int) = QuranAudio.seekTo(ms)

    /** Home wave bar: [f] = 0..1 of the open file. The length is read now, never from an old screen state. */
    fun onSeekFraction(f: Float) {
        val d = QuranAudio.progress.value.durationMs
        if (d > 0) QuranAudio.seekTo((f.coerceIn(0f, 1f) * d).toInt())
    }

    /** Key of the length of surah [n] with the reciter that is selected now (never asks the API, safe while drawing). */
    fun durationKey(n: Int): String = AudioDurations.key(QuranAudio.peekUrls(n).firstOrNull())

    /** A row came into view / left the view (HTML IntersectionObserver). */
    fun needDuration(n: Int) {
        QuranAudio.urlsFor(n).firstOrNull()?.let { AudioDurations.request(it) }
    }

    fun dropDuration(key: String) = AudioDurations.cancel(key)

    /** The address behind the "⋮" button of a row (HTML `window.open(urls(n)[0])`). */
    fun fileUrl(n: Int): String? = QuranAudio.urlsFor(n).firstOrNull()

    /**
     * Android 13+: the recitation notification (lock-screen buttons) needs the notifications permission. True once, the
     * first time it is missing; the screen then shows the system question. Playing never waits for the answer.
     */
    fun shouldAskNotifications(): Boolean {
        val a = getApplication<Application>()
        if (!Notifications.needsRuntimePermission || Notifications.isEnabled(a)) return false
        val sp = a.getSharedPreferences("quran_audio", android.content.Context.MODE_PRIVATE)
        if (sp.getBoolean("notif_asked", false)) return false
        sp.edit().putBoolean("notif_asked", true).apply()
        return true
    }

    // ---------------------------------------------------------------- Home player

    fun onShuffle() = QuranAudio.toggleShuffle()

    fun onSpeed() = QuranAudio.cycleSpeed()

    /** HTML `hpFav` click. Returns the toast text, in Bengali like the rest of the app. */
    fun onFavorite(): String = getApplication<Application>().getString(
        if (QuranAudio.toggleFavorite()) R.string.toast_fav_added else R.string.toast_fav_removed,
    )

    /** HTML `hpMark` click. Returns the toast text, in Bengali like the rest of the app. */
    fun onMark(): String = getApplication<Application>().getString(
        if (QuranAudio.toggleMark()) R.string.toast_bm_saved else R.string.toast_bm_removed,
    )
}

// ======================================================================
// AudioDurations
// ======================================================================
/**
 * The length ("12:34") shown in every surah row. Android side of the HTML `D` object, `dk()`, `dur()`, `dload()`, `dnext()`
 * and `dsave()` in js/14-quran-audio.js.
 *
 *  - [map]: key = address without "https://" and ".mp3" (HTML `dk`), value = text. Saved in SharedPreferences "quran_audio"
 *    (key "dur"), at most 1.5 s after the last change (HTML `dsave`).
 *  - A row that is on the screen calls [request]; a row that leaves the screen calls [cancel]. At most 2 files are read at
 *    the same time and the newest request is served first (HTML `da < 2`, `dq.pop()`).
 *  - A file that cannot be read in 15 s is given up for now; the row asks again the next time it shows up.
 *  - The length of the surah that is playing is stored by [QuranAudio] when its file opens (HTML `loadedmetadata`).
 *
 * Main thread only (UI and [QuranAudio] call it from there); the file is read on a background thread.
 */
object AudioDurations {
    private const val PREFS = "quran_audio"
    private const val KEY = "dur"
    private const val PARALLEL = 2
    private const val TIMEOUT_MS = 15_000L

    private val scheme = Regex("^https?://")
    private val ext = Regex("\\.mp3$")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _map = MutableStateFlow<Map<String, String>>(emptyMap())
    val map: StateFlow<Map<String, String>> = _map.asStateFlow()

    private var app: Context? = null
    private val queue = ArrayList<String>()
    private var active = 0
    private var saveJob: Job? = null

    /** Reads the saved lengths. Safe to call more than once. */
    fun attach(c: Context) {
        if (app != null) return
        val a = c.applicationContext
        app = a
        try {
            val o = JSONObject(a.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "{}") ?: "{}")
            val m = HashMap<String, String>()
            for (k in o.keys()) {
                val v = o.optString(k, "")
                if (v.isNotEmpty() && v.length <= 9) m[k] = v
            }
            _map.value = m
        } catch (e: Exception) {
            // a damaged value is ignored, like the HTML store.get fallback
        }
    }

    /** HTML `dk(u)`. An empty text means "this reciter has no address for the surah". */
    fun key(url: String?): String = if (url.isNullOrEmpty()) "" else url.replace(scheme, "").replace(ext, "")

    /** HTML `fmt(s)` for a length in milliseconds: "mm:ss", or "h:mm:ss" from one hour. Never String.format (other digits). */
    fun fmt(ms: Int): String {
        if (ms < 0) return "--:--"
        val s = ms / 1000
        val h = s / 3600
        val m = s % 3600 / 60
        val c = s % 60
        return (if (h > 0) "$h:" else "") + m.toString().padStart(2, '0') + ":" + c.toString().padStart(2, '0')
    }

    /** A row wants the length of [url]. Nothing happens when it is known already. */
    fun request(url: String) {
        val k = key(url)
        if (k.isEmpty() || _map.value.containsKey(k)) return
        if (!queue.contains(url)) queue.add(url)
        pump()
    }

    /** The row left the screen: a file that is still waiting is dropped (one that is being read is finished). */
    fun cancel(key: String) {
        queue.removeAll { key(it) == key }
    }

    fun put(key: String, text: String) {
        if (key.isEmpty() || _map.value[key] == text) return
        _map.update { it + (key to text) }
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(1500L)
            persist()
        }
    }

    private fun persist() {
        val o = JSONObject()
        for ((k, v) in _map.value) o.put(k, v)
        app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putString(KEY, o.toString())?.apply()
    }

    private fun pump() {
        while (active < PARALLEL && queue.isNotEmpty()) {
            val u = queue.removeAt(queue.size - 1) // newest first, like dq.pop()
            if (_map.value.containsKey(key(u))) continue
            load(u)
        }
    }

    private fun load(url: String) {
        active++
        scope.launch {
            var ms = 0
            try {
                val job = async(Dispatchers.IO) { probe(url) }
                ms = withTimeoutOrNull(TIMEOUT_MS) { job.await() } ?: 0
                if (ms == 0) job.cancel()
            } catch (e: CancellationException) {
                active--
                throw e
            } catch (e: Exception) {
                ms = 0
            }
            if (ms > 0) put(key(url), fmt(ms))
            active--
            pump()
        }
    }

    /** Reads only the header of the file (HTML `preload = "metadata"`). Returns 0 when it cannot be read. */
    private fun probe(url: String): Int {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(url, HashMap<String, String>())
            val v = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            v.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        } catch (e: Exception) {
            0
        } finally {
            try {
                r.release()
            } catch (e: Exception) {
                // ignore
            }
        }
    }
}

// ======================================================================
// AudioReciters
// ======================================================================
/**
 * One reciter of the Quran Audio page (HTML `RC` entry in js/14-quran-audio.js).
 *
 *  - [fallback] = the fixed mp3quran server `fb` (null for a reciter that has none).
 *  - [api] = the server found in the mp3quran API (best "murattal / hafs" recording with all 114 surahs).
 *  - [matches] = HTML `m(s)`: does an API reciter name belong to this reciter?
 *
 * [api], [score] and [unavailable] are changed only by [QuranAudio] on the main thread.
 */
class Reciter(
    val nameEn: String,
    val nameBn: String,
    val fallback: String?,
    private val test: (String) -> Boolean,
) {
    var api: String? = null
    var score: Int? = null
    var unavailable: Boolean = false

    fun matches(apiName: String): Boolean = test(apiName)
}

object AudioReciters {
    private val ic = RegexOption.IGNORE_CASE
    private val afasy = Regex("afas[iy]", ic)
    private val basit = Regex("(abdul|abdel)\\s*-?\\s*(basit|baset|basset)", ic)
    private val saad = Regex("sa[a']?d", ic)
    private val ghamdi = Regex("gh?amdi", ic)
    private val taha = Regex("taha", ic)
    private val junaid = Regex("(jun[ae]?[iy]d|fun[ae]?[iy]d)", ic)

    /** Same order as the HTML `RC` array: the saved reciter is stored as this index. */
    val all: List<Reciter> = listOf(
        Reciter("Mishary Rashid Alafasy", "মিশারি রাশিদ আল-আফাসি", "https://server8.mp3quran.net/afs/") {
            afasy.containsMatchIn(it)
        },
        Reciter("Abdul Basit", "আব্দুল বাসিত", "https://server7.mp3quran.net/basit/") {
            basit.containsMatchIn(it)
        },
        Reciter("Saad Al-Ghamdi", "সাদ আল-গামিদি", "https://server7.mp3quran.net/s_gmd/") {
            saad.containsMatchIn(it) && ghamdi.containsMatchIn(it)
        },
        Reciter("Taha Al-Junaid", "তাহা আল-জুনাইদ", null) {
            taha.containsMatchIn(it) && junaid.containsMatchIn(it)
        },
    )
}
