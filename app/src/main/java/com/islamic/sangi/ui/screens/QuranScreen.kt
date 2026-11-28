package com.islamic.sangi.ui.screens

import android.app.Application
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.islamic.sangi.R
import com.islamic.sangi.logic.Bn
import com.islamic.sangi.logic.Bookmark
import com.islamic.sangi.logic.BookmarkStore
import com.islamic.sangi.logic.LastReadStore
import com.islamic.sangi.logic.QuranData
import com.islamic.sangi.logic.QuranIndex
import com.islamic.sangi.logic.SxData
import com.islamic.sangi.logic.SxSyn
import com.islamic.sangi.logic.TafsirData
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BannerSurface
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.NumRow
import com.islamic.sangi.ui.components.SettingsList
import com.islamic.sangi.ui.components.ToastHost
import com.islamic.sangi.ui.components.rememberToastState
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.FontArabic
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssEllipseGlow
import com.islamic.sangi.ui.theme.cssLinearGradient
import com.islamic.sangi.ui.theme.cssText
import java.text.Collator
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

// ======================================================================
// QuranScreen: PART 1 - SCREEN UI (Compose)
// ======================================================================
// ======================================================================
// QuranScreen
// ======================================================================
/** What the page does (HTML #quranTabs, #surahSearch, #quranList click). */
class QuranActions(
    val onNavigate: (route: String) -> Unit = {},
    val onTab: (QuranTab) -> Unit = {},
    val onQuery: (String) -> Unit = {},
    /** HTML openSurah(s, a); the caller then opens "quranread". */
    val onOpen: (s: Int, a: Int) -> Unit = { _, _ -> },
    /** True once when the page should focus the search box on opening (Home chips). */
    val consumeFocus: () -> Boolean = { false },
    /** HTML `.pill-more` (SX.more). */
    val onMore: (type: String) -> Unit = {},
    /** HTML `[data-tsug]` button: search for this topic name. */
    val onSuggest: (name: String) -> Unit = {},
    /** HTML `[data-tmore]` button: show 20 more ayahs of this topic. */
    val onTopicMore: (key: String) -> Unit = {},
    /** HTML `[data-wtype]` / `[data-wsort]` / words `.pill-more` / `[data-wk]`. */
    val onWordType: (type: String) -> Unit = {},
    val onWordSort: (sort: String) -> Unit = {},
    val onWordsMore: () -> Unit = {},
    val onWord: (word: String) -> Unit = {},
    /** The list's scroll position (px), kept for coming back from the reader. */
    val onScrolled: (y: Int) -> Unit = {},
    /** Called once the page has scrolled to the requested position. */
    val onScrollRestored: () -> Unit = {},
)

/**
 * Section #quran of the HTML. Measured in headless Chromium at 390px (all y relative to the page top):
 * banner 8 below the header, 119.3 high, 12 gap; search bar 42 high, 14 gap; pills 40 high, 12 gap; list rows 76
 * (last 75); the note 12 below the list; section 12 + main 8 below.
 * [input] = what is in the search box (every keystroke); [state] is the search result, which waits 120 ms after typing (like the HTML).
 */
@Composable
fun QuranScreen(state: QuranUiState, actions: QuranActions, restoreY: Int? = null, input: String = state.query) {
    val c = AppTheme.colors
    val scroll = rememberScrollState()
    LaunchedEffect(scroll) { snapshotFlow { scroll.value }.collect { actions.onScrolled(it) } }
    // HTML hooks.quran after the reader: back to where the search was (else to the top), once the list is long enough
    LaunchedEffect(restoreY) {
        val y = restoreY ?: return@LaunchedEffect
        withTimeoutOrNull(1000) { snapshotFlow { scroll.maxValue }.first { it != Int.MAX_VALUE && it >= y } }
        scroll.scrollTo(y)
        actions.onScrollRestored()
    }
    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_quran),
                onNotifications = { actions.onNavigate("notifications") },
                onSettings = { actions.onNavigate("settings") },
            )
            MainZoom {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(0f to c.rowLine, 0.42f to c.page, 1f to c.rowLine))
                        .verticalScroll(scroll)
                        .padding(top = 8.dp, bottom = 20.dp), // banner margin-top 8; below the note: section 12 + main 8
                ) {
                    Hero(Modifier.padding(horizontal = 8.dp))
                    Spacer(Modifier.height(12.dp)) // banner margin-bottom
                    SearchBar(input, actions, Modifier.padding(horizontal = 8.dp))
                    Spacer(Modifier.height(14.dp)) // bar margin-bottom (wins over the pills' 12)
                    Tabs(state.tab, actions.onTab)
                    Spacer(Modifier.height(12.dp)) // pills margin-bottom = list margin-top

                    SettingsList {
                        when {
                            state.tab == QuranTab.Word -> WordsBlock(state.words, actions)
                            state.empty == QuranEmpty.NoBookmarks -> EmptyText(stringResource(R.string.qr_empty_bm))
                            state.empty == QuranEmpty.NoMatch -> EmptyText(stringResource(R.string.qr_empty_match))
                            state.results != null -> ResultRows(state.results, actions)
                            else -> state.rows.forEachIndexed { i, r ->
                                NumRow(
                                    r.num, r.title, r.sub, r.arabic, last = i == state.rows.lastIndex,
                                ) { actions.onOpen(r.s, r.a) }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp)) // list margin-bottom
                    Note(Modifier.padding(horizontal = 8.dp))
                }
            }
            BottomBar(selected = "quran") { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
    }
}

/**
 * `.banner.qs-hero`: the shared banner (the HTML `.qs-art` does not show on this page), the Quran icon (40 in a 75.25 high box), and a centred
 * gold-gradient title (clamp(26px, 7.4vw, 30px) / 700 / 1.3) over a white line (16 / 500 / 1.55, 5 above).
 */
@Composable
private fun Hero(modifier: Modifier) {
    val c = AppTheme.colors
    val vw = LocalConfiguration.current.screenWidthDp
    val titleSp = (vw * 0.074f).coerceIn(26f, 30f)
    BannerSurface(modifier) {
        Box(Modifier.size(width = 40.dp, height = 75.25.dp), Alignment.Center) {
            Icon(AppIcons.QuranSolid, null, Modifier.size(40.dp), tint = c.goldSoft)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(R.string.qr_hero_title),
                style = cssText(titleSp.sp, 700, 1.3f).copy(
                    brush = Brush.verticalGradient(listOf(Color(0xFFFFE58A), Color(0xFFE0A92F))),
                ),
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            Text(
                stringResource(R.string.qr_hero_sub),
                style = cssText(16.sp, 500, 1.55f), color = Color.White, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
            )
        }
    }
}

/**
 * `.qs-bar`: pill, 1px gold border (.75), 3 / 3 / 3 / 18 padding, 8 gap, shadow 0 2 6; input 16sp, placeholder --muted;
 * the round gold search button is 34. Focus-within: --gold-soft border and a 3px halo.
 */
@Composable
private fun SearchBar(query: String, actions: QuranActions, modifier: Modifier) {
    val c = AppTheme.colors
    val pill = RoundedCornerShape(999.dp)
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var focused by remember { mutableStateOf(false) }
    // The box keeps its own text so the cursor never jumps; the ViewModel value is only followed when it changes elsewhere
    var text by remember { mutableStateOf(query) }
    LaunchedEffect(query) { if (text != query) text = query }
    LaunchedEffect(Unit) {
        if (actions.consumeFocus()) {
            delay(80) // HTML setTimeout(focus, 80)
            focus.requestFocus()
            keyboard?.show()
        }
    }
    Row(
        modifier
            .fillMaxWidth()
            .shadow(2.dp, pill, ambientColor = Color(0x1F042819), spotColor = Color(0x1F042819))
            .drawBehind {
                if (focused) {
                    val w = 3.dp.toPx()
                    drawRoundRect(
                        Color(0x40F0C64E), Offset(-w / 2, -w / 2),
                        androidx.compose.ui.geometry.Size(size.width + w, size.height + w),
                        CornerRadius(size.height / 2 + w / 2), Stroke(w),
                    )
                }
            }
            .border(1.dp, if (focused) c.goldSoft else Color(0xBFF0C64E), pill)
            .padding(start = 18.dp, top = 3.dp, end = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.weight(1f)) {
            if (text.isEmpty()) {
                Text(
                    stringResource(R.string.qr_search_hint),
                    style = cssText(16.sp, 400, 1.75f), color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = text,
                onValueChange = { text = it; actions.onQuery(it) },
                singleLine = true,
                textStyle = cssText(16.sp, 400, 1.75f).copy(color = c.ink),
                cursorBrush = SolidColor(c.ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }), // HTML: Enter keeps the result list
                modifier = Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { focused = it.isFocused },
            )
        }
        Box(
            Modifier
                .size(34.dp)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(c.goldSoft, Color(0xFFE3B23C))))
                // HTML #qsGo: text in the box -> blur (hide the keyboard), empty -> focus it
                .clickable(role = Role.Button) {
                    if (text.trim().isNotEmpty()) focusManager.clearFocus() else { focus.requestFocus(); keyboard?.show() }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(AppIcons.Find, null, Modifier.size(17.dp), tint = Color(0xFF3B2A06))
        }
    }
}

/** `.pills#quranTabs`: scrolls sideways, gap 8, 8 from the screen edges; the chosen pill is filled --g. */
@Composable
private fun Tabs(selected: QuranTab, onTab: (QuranTab) -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Pill(stringResource(R.string.qr_tab_surah), selected == QuranTab.Surah) { onTab(QuranTab.Surah) }
        Pill(stringResource(R.string.qr_tab_juz), selected == QuranTab.Juz) { onTab(QuranTab.Juz) }
        Pill(stringResource(R.string.qr_tab_bm), selected == QuranTab.Bookmarks) { onTab(QuranTab.Bookmarks) }
        Pill(stringResource(R.string.qr_tab_word), selected == QuranTab.Word) { onTab(QuranTab.Word) }
    }
}

/** `.pill`: 40 high, pill shape, 1px --line border, padding 8 14, 16sp; `.pill.on` white on --g. */
@Composable
private fun Pill(label: String, on: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(999.dp)
    Box(
        Modifier
            .height(40.dp)
            .clip(shape)
            .background(if (on) c.g else Color.Transparent)
            .border(BorderStroke(1.dp, if (on) c.g else c.line), shape)
            .clickable(role = Role.Tab, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = cssText(16.sp, 400, 1.2f), color = if (on) Color.White else c.ink, maxLines = 1, softWrap = false)
    }
}

/** `.empty.muted` inside the list: padding 18 / 4, centred, 16 / 1.6 in --muted. */
@Composable
private fun EmptyText(text: String) {
    Text(
        text,
        style = cssText(16.sp, 500, 1.6f), color = AppTheme.colors.muted, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 18.dp),
    )
}

/** `.note`: --cream-2 box, 1px --cream-line, radius 6, padding 11, 14sp / 1.5 in --gold-text. */
@Composable
private fun Note(modifier: Modifier) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.sm)
    Text(
        stringResource(R.string.qr_note),
        style = cssText(14.sp, 400, 1.5f), color = c.goldText,
        modifier = modifier
            .fillMaxWidth()
            .background(c.cream2, shape)
            .border(1.dp, c.creamLine, shape)
            .padding(11.dp),
    )
}

/**
 * `.tp-sug`: flex, wrap, centred, gap 8, padding 10 4 0, 15sp in --muted; each button is padding 4 14, 0.65 --rule border,
 * pill, --cream background, --g-t2, weight 800. [SxRow.TopicSug.question] adds the "?" after the buttons.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopicSug(r: SxRow.TopicSug, onSuggest: (String) -> Unit) {
    val c = AppTheme.colors
    FlowRow(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(r.label, style = cssText(15.sp, 400, 1.75f), color = c.muted, modifier = Modifier.align(Alignment.CenterVertically))
        r.names.forEach { name ->
            val shape = RoundedCornerShape(999.dp)
            Text(
                name, style = cssText(15.sp, 800, 1.75f), color = c.gT2,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .clip(shape)
                    .background(c.cream, shape)
                    .border(BorderStroke(0.65.dp, c.rule), shape)
                    .clickable(role = Role.Button, interactionSource = remember { MutableInteractionSource() }, indication = null) { onSuggest(name) }
                    .padding(horizontal = 14.dp, vertical = 4.dp),
            )
        }
        if (r.question) Text("?", style = cssText(15.sp, 400, 1.75f), color = c.muted, modifier = Modifier.align(Alignment.CenterVertically))
    }
}

/**
 * The Words pill (HTML SX.words): `.pills.pills-gap` (flex, gap 8, margin 12 0 8; no side padding, the list is full width),
 * the `.muted.muted-pad` count line, `.item.tap` rows (the number is the position, the word is `b`, Arabic in `.ar-xl`),
 * and the centred `.pill-more`.
 */
@Composable
private fun WordsBlock(v: WordsView?, actions: QuranActions) {
    val c = AppTheme.colors
    if (v == null) return // the word list is still being built in the background
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Pill("আরবি শব্দ", v.type == "ar") { actions.onWordType("ar") }
        Pill("বাংলা শব্দ", v.type == "bn") { actions.onWordType("bn") }
        Pill("বেশি আগে", v.sort == "freq") { actions.onWordSort("freq") }
        Pill("বর্ণানুক্রম", v.sort == "alpha") { actions.onWordSort("alpha") }
    }
    Text(
        v.summary, style = cssText(16.sp, 500, 1.6f), color = c.muted,
        modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 8.dp),
    )
    v.rows.forEachIndexed { i, r ->
        NumRow(r.num, r.word, r.sub, null, last = i == v.rows.lastIndex && v.moreLabel == null, arabicTitle = r.arabic) { actions.onWord(r.word) }
    }
    if (v.moreLabel != null) Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), Alignment.Center) {
        Pill(v.moreLabel, false) { actions.onWordsMore() }
    }
}

/** The smart-search list: `.group-title`, `.item` rows and `.pill-more` inside the one `.list`. */
@Composable
private fun ResultRows(rows: List<SxRow>, actions: QuranActions) {
    val c = AppTheme.colors
    rows.forEachIndexed { i, r ->
        val last = i == rows.lastIndex
        when (r) {
            // .group-title inside .list: margin 18 6 8, 16sp / 500 in --muted
            is SxRow.Head -> Text(
                r.text, style = cssText(16.sp, 500, 1.75f), color = c.muted,
                modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 18.dp, bottom = 8.dp),
            )
            is SxRow.Item -> NumRow(r.row.num, r.row.title, r.row.sub, r.row.arabic, last) { actions.onOpen(r.row.s, r.row.a) }
            is SxRow.Ayah -> AyahRow(r, last) { actions.onOpen(r.s, r.a) }
            // .muted.muted-pad: 16 / 1.6 in --muted, padding 2 6 8
            is SxRow.Note -> Text(
                r.text, style = cssText(16.sp, 500, 1.6f), color = c.muted,
                modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 8.dp),
            )
            // .pill-more: margin 8 auto, centred
            is SxRow.More -> Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), Alignment.Center) {
                Pill(r.label, false) { actions.onMore(r.type) }
            }
            is SxRow.TopicSug -> TopicSug(r, actions.onSuggest)
            // .tp-h: flex, baseline, space-between, gap 10, padding 16 4 8; b 19 / 600 in --g-t2, small 14 in --muted
            is SxRow.TopicHead -> Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.Start),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(r.name, style = cssText(19.sp, 600, 1.75f), color = c.gT2, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.weight(1f))
                Text(r.small, style = cssText(14.sp, 400, 1.75f), color = c.muted)
            }
            // .tp-sub: margin 12 4 4, 14 / 700 in --gold-text
            is SxRow.TopicSub -> Text(
                r.text, style = cssText(14.sp, 700, 1.75f), color = c.goldText,
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 4.dp),
            )
            // .tp-more: block, margin 12 auto 4, padding 7 18, 1.3 --gold border, pill, --tint, 15 / 600 in --g-t2
            is SxRow.TopicMore -> Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), Alignment.Center) {
                val shape = RoundedCornerShape(999.dp)
                Text(
                    r.label, style = cssText(15.sp, 600, 1.75f), color = c.gT2,
                    modifier = Modifier
                        .clip(shape)
                        .background(c.tint, shape)
                        .border(BorderStroke(1.3.dp, c.gold), shape)
                        .clickable(role = Role.Button, interactionSource = remember { MutableInteractionSource() }, indication = null) { actions.onTopicMore(r.key) }
                        .padding(horizontal = 18.dp, vertical = 7.dp),
                )
            }
        }
    }
}

/**
 * ayItem(): `.item.tap` with the number circle, the title (18 / 500), the Arabic text (20sp, line 2, right aligned, margin 6 0,
 * --g-t2, Naskh; only when the row shows it) and the translation (16 / 1.6 in --muted, 2 above).
 */
@Composable
private fun AyahRow(r: SxRow.Ayah, last: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    val src = remember { MutableInteractionSource() }
    val rule = c.rule
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, interactionSource = src, indication = null, onClick = onClick)
            .drawBehind { if (!last) drawRect(rule, Offset(0f, size.height - 1f), androidx.compose.ui.geometry.Size(size.width, 1f)) }
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(c.mint), Alignment.Center) {
            Text(r.num, style = cssText(18.sp, 500, 1.75f), color = c.gT, maxLines = 1)
        }
        Column(Modifier.weight(1f)) {
            Text(r.title, style = cssText(18.sp, 500, 1.3f), color = c.ink)
            if (r.arabic != null) {
                Text(
                    r.arabic,
                    style = cssText(20.sp, 400, 2f, com.islamic.sangi.ui.theme.FontArabic)
                        .copy(textDirection = androidx.compose.ui.text.style.TextDirection.Rtl),
                    color = c.gT2, textAlign = TextAlign.Right,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                )
            }
            val small = cssText(16.sp, 500, 1.6f)
            if (r.marked != null) {
                val text = androidx.compose.ui.text.buildAnnotatedString {
                    if (r.marked.cutStart) append("… ")
                    r.marked.pieces.forEach { p ->
                        if (p.mark) withStyle(androidx.compose.ui.text.SpanStyle(background = Color(0xFFFFE08A))) { append(p.text) } else append(p.text)
                    }
                    if (r.marked.cutEnd) append(" …")
                }
                Text(text, style = small, color = c.muted, modifier = Modifier.padding(top = 2.dp))
            } else if (r.plain != null) {
                Text(r.plain, style = small, color = c.muted, modifier = Modifier.padding(top = 2.dp))
            }
        }
        Icon(AppIcons.RowChevron, null, Modifier.size(21.dp), tint = c.gT)
    }
}

// ======================================================================
// ReaderScreen
// ======================================================================
/** What the reader page does (HTML #quranread and #readList clicks). */
class ReaderActions(
    val onNavigate: (route: String) -> Unit = {},
    /** HTML `[data-nav="back"]`. */
    val onBack: () -> Unit = {},
    /** HTML `[data-nav="prev" / "next"]`: -1 or +1. */
    val onStep: (delta: Int) -> Unit = {},
    /** True once per render: scroll to the target ayah now. */
    val consumeScroll: (token: Int) -> Boolean = { false },
    val onMark: (ayah: Int) -> Unit = {},
    val onTafsir: (ayah: Int) -> Unit = {},
    /** HTML bmToggle: returns true if the ayah is saved now. */
    val onBookmark: (ayah: Int) -> Boolean = { false },
)

/** The list items before ayah 1: the header card and the first row of buttons. */
private const val HEADER_ITEMS = 2

private const val BISMILLAH = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"

/**
 * Section #quranread of the HTML. Measured in headless Chromium at 390px: card 8 below the header (245.7 high with the
 * bismillah line), 12 gap, buttons 38 high, 12 gap, the ayah list (4px gold line on top, 1.5 below), 12, buttons.
 * The ayahs are a LazyColumn (the HTML adds them in chunks of 60).
 */
@Composable
fun ReaderScreen(state: ReaderUiState, actions: ReaderActions) {
    val c = AppTheme.colors
    val list = rememberLazyListState()
    val toast = rememberToastState()
    val addedMsg = stringResource(R.string.rd_bm_added)
    val removedMsg = stringResource(R.string.rd_bm_removed)
    val markedMsg = stringResource(R.string.rd_marked)

    // HTML openSurah / prev / next: top of the page, or the target ayah in the middle of the screen
    LaunchedEffect(state.token, state.ayahs.isEmpty()) {
        if (state.ayahs.isEmpty() || !actions.consumeScroll(state.token)) return@LaunchedEffect
        if (state.target <= 1) {
            list.scrollToItem(0)
        } else {
            val index = HEADER_ITEMS + state.target - 1
            list.scrollToItem(index)
            val info = list.layoutInfo
            info.visibleItemsInfo.firstOrNull { it.index == index }?.let {
                val view = info.viewportEndOffset - info.viewportStartOffset
                list.scrollBy(-(view - it.size) / 2f)
            }
        }
    }

    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_quranread),
                onNotifications = { actions.onNavigate("notifications") },
                onSettings = { actions.onNavigate("settings") },
            )
            MainZoom {
                LazyColumn(
                    state = list,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(0f to c.rowLine, 0.42f to c.page, 1f to c.rowLine)),
                ) {
                    item(key = "head") {
                        SurahCard(state, Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 12.dp))
                    }
                    item(key = "nav-top") {
                        Column {
                            NavPills(state, actions)
                            Spacer(Modifier.height(12.dp))
                            Box(Modifier.fillMaxWidth().height(4.dp).background(c.gold))
                        }
                    }
                    items(
                        count = state.ayahs.size,
                        key = { "a${state.s}:${state.ayahs[it].n}" },
                    ) { i ->
                        val a = state.ayahs[i]
                        AyahItem(
                            a = a,
                            index = i,
                            count = state.ayahs.size,
                            marked = state.marked == a.n,
                            saved = a.n in state.bookmarked,
                            tafsir = state.tafsir,
                            onMark = { actions.onMark(a.n); toast.show(markedMsg) },
                            onTafsir = { actions.onTafsir(a.n) },
                            onBookmark = { toast.show(if (actions.onBookmark(a.n)) addedMsg else removedMsg) },
                        )
                    }
                    item(key = "nav-bottom") {
                        Column(Modifier.padding(bottom = 32.dp)) { // pills margin 12 + section 12 + main 8
                            Box(Modifier.fillMaxWidth().height(1.5.dp).background(c.gold))
                            Spacer(Modifier.height(12.dp))
                            NavPills(state, actions)
                        }
                    }
                }
            }
            BottomBar(selected = "quran") { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
        ToastHost(toast)
    }
}

/**
 * `#quranread > .card.tc`: radius 22, 1px gold border, padding 14, green gradient with a gold glow in the top right corner
 * and a faint 48px star pattern. Arabic name 16 / 600, title 18 / 600 gold (18 above and below), meta 16 / 500 / 1.6,
 * bismillah 28 / 2.2 under a thin gold line.
 */
@Composable
private fun SurahCard(s: ReaderUiState, modifier: Modifier) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(22.dp)
    val glowShadow = Color(0x2E02641C)
    Column(
        modifier
            .fillMaxWidth()
            .shadow(10.dp, shape, ambientColor = glowShadow, spotColor = glowShadow)
            .clip(shape)
            .drawBehind {
                drawRect(
                    cssLinearGradient(150f, listOf(Color(0xFF12A838), Color(0xFF078A26), Color(0xFF04601A)), listOf(0f, 0.45f, 1f)),
                )
                starPattern()
                cssEllipseGlow(size.width, 0f, size.width * 1.2f, size.height * 0.9f, Color(0x4DFFE28A), 0.55f)
            }
            .border(1.dp, c.gold, shape)
            .padding(15.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            s.arabicName,
            style = cssText(16.sp, 600, 1.75f, FontArabic).copy(
                textDirection = TextDirection.Rtl,
                shadow = Shadow(Color(0x40000000), Offset(0f, 4f), 12f),
            ),
            color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        Text(
            s.title, style = cssText(18.sp, 600, 1.75f), color = Color(0xFFFFE27A), textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
        )
        Text(
            s.meta, style = cssText(16.sp, 500, 1.6f), color = Color(0xE0FFFFFF), textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (s.bismillah) {
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x66FFE28A)))
            Text(
                BISMILLAH,
                style = cssText(28.sp, 400, 2.2f, FontArabic).copy(textDirection = TextDirection.Rtl),
                color = Color(0xFFFFE27A), textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp),
            )
        }
    }
}

/** The card's background tile (SVG 48x48: a square and a diamond, white at 7 %). */
internal fun DrawScope.starPattern() {
    val u = 1.dp.toPx()
    val tile = 48f * u
    val color = Color(0x12FFFFFF)
    val stroke = Stroke(u)
    val diamond = Path().apply {
        moveTo(24f * u, 4f * u); lineTo(44f * u, 24f * u); lineTo(24f * u, 44f * u); lineTo(4f * u, 24f * u); close()
    }
    var y = 0f
    while (y < size.height) {
        var x = 0f
        while (x < size.width) {
            withTransform({ translate(x, y) }) {
                drawRect(color, Offset(12f * u, 12f * u), Size(24f * u, 24f * u), style = stroke)
                drawPath(diamond, color, style = stroke)
            }
            x += tile
        }
        y += tile
    }
}

/** `#quranread .pills`: centred, gap 8; buttons 38 high, padding 0 16, 14sp. Prev / next are hidden at the two ends. */
@Composable
private fun NavPills(s: ReaderUiState, actions: ReaderActions) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (s.hasPrev) NavPill(stringResource(R.string.rd_prev)) { actions.onStep(-1) }
        NavPill(stringResource(
            when {
                s.fromBookmarks -> R.string.rd_back_bm
                s.fromSearch -> R.string.rd_back_search
                else -> R.string.rd_all
            },
        )) { actions.onBack() }
        if (s.hasNext) NavPill(stringResource(R.string.rd_next)) { actions.onStep(1) }
    }
}

@Composable
internal fun NavPill(label: String, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(999.dp)
    Box(
        Modifier
            .height(38.dp)
            .clip(shape)
            .border(BorderStroke(1.dp, c.line), shape)
            .clickable(role = Role.Button, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = cssText(14.sp, 400, 1.2f), color = c.ink, maxLines = 1, softWrap = false)
    }
}

/**
 * HTML ayahRow() inside #readList: padding 18 16 22, 14 between the parts: number star, Arabic (28 / 2.2), divider and
 * translation (19 / 500 / 2), the tafsir box (when open), the three buttons. Every second row has a faint gold wash.
 */
@Composable
private fun AyahItem(
    a: ReaderAyah,
    index: Int,
    count: Int,
    marked: Boolean,
    saved: Boolean,
    tafsir: TafsirState,
    onMark: () -> Unit,
    onTafsir: () -> Unit,
    onBookmark: () -> Unit,
) {
    val c = AppTheme.colors
    val open = a.n in tafsir.open
    val last = index == count - 1
    // The list background goes from --cream to --tint over its whole height
    val top = lerp(c.cream, c.tint, index.toFloat() / count)
    val bottom = lerp(c.cream, c.tint, (index + 1f) / count)
    val rule = if (c.isDark) Color(0x14FFFFFF) else Color(0x29786438)
    Column(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(Brush.verticalGradient(listOf(top, bottom)))
                if (index % 2 == 1) drawRect(Brush.horizontalGradient(listOf(Color(0x1AFFE28A), Color(0x00FFE28A))))
                if (!last) {
                    val h = 1.dp.toPx()
                    drawRect(rule, Offset(0f, size.height - h), Size(size.width, h))
                }
            }
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = if (last) 22.dp else 23.dp),
    ) {
        NumberStar(a.num)
        Text(
            a.arabic,
            style = cssText(28.sp, 400, 2.2f, FontArabic).copy(textDirection = TextDirection.Rtl),
            color = c.gT2, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 26.dp), // 14 gap + margin 10 / 12 + 14 gap
        )
        Divider(Modifier.fillMaxWidth().height(16.dp))
        Spacer(Modifier.height(14.dp))
        Text(
            a.bengali, style = cssText(19.sp, 500, 2f), color = c.ink2, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(14.dp))
        // tfIn: fades in from 4px above in .22s
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { -12 },
            exit = ExitTransition.None,
        ) {
            TafsirBox(tafsir, a.n, Modifier.padding(top = 10.dp))
        }
        Spacer(Modifier.height(20.dp)) // the (empty) tafsir row's 14 gap + margin 6
        Actions(marked, open, saved, onMark, onTafsir, onBookmark, Modifier.align(Alignment.CenterHorizontally))
    }
}

/** `.num` of the reader: two gold-edged squares (one turned 45 degrees) behind the number; 38px, 44 for 3 digits. */
@Composable
private fun NumberStar(num: String) {
    val c = AppTheme.colors
    val box = if (num.length >= 3) 44.dp else 38.dp
    val fs = when {
        num.length >= 3 -> 12.5.sp
        num.length == 2 -> 14.sp
        else -> 16.sp
    }
    Box(
        Modifier.size(box).drawBehind {
            val inset = 6.dp.toPx()
            val side = size.width - 2 * inset
            val topLeft = Offset(inset, inset)
            val radius = CornerRadius(3.dp.toPx())
            val line = 1.6.dp.toPx()
            fun square() {
                drawRoundRect(c.cream2, topLeft, Size(side, side), radius)
                drawRoundRect(
                    c.gold, topLeft + Offset(line / 2, line / 2), Size(side - line, side - line), radius, Stroke(line),
                )
            }
            square()
            rotate(45f) { square() }
        },
        contentAlignment = Alignment.Center,
    ) {
        Text(num, style = cssText(fs, 700, 1.75f), color = c.gT2, maxLines = 1)
    }
}

/** HTML `--divider` (SVG 320x16, drawn min(300px, 88 %) wide): two fading lines, a diamond, two leaves and dots. */
@Composable
private fun Divider(modifier: Modifier) {
    val shapes = remember {
        listOf(
            "M160 2.8L164.6 8L160 13.2L155.4 8Z",
            "M154.6 8C152.6 3.6 144.6 3.6 138.6 8C144.6 12.4 152.6 12.4 154.6 8Z",
            "M165.4 8C167.4 3.6 175.4 3.6 181.4 8C175.4 12.4 167.4 12.4 165.4 8Z",
        ).map { PathParser().parsePathString(it).toPath() }
    }
    Box(modifier.drawBehind {
        val gold = Color(0xFFB8962E)
        val clear = gold.copy(alpha = 0f)
        val w = minOf(300.dp.toPx(), size.width * 0.88f)
        val k = minOf(w / 320f, size.height / 16f)
        withTransform({
            translate((size.width - 320f * k) / 2f, (size.height - 16f * k) / 2f)
            scale(k, k, Offset.Zero)
        }) {
            drawRect(Brush.horizontalGradient(listOf(clear, gold), startX = 8f, endX = 128f), Offset(8f, 7.6f), Size(120f, 0.8f))
            drawRect(Brush.horizontalGradient(listOf(gold, clear), startX = 192f, endX = 312f), Offset(192f, 7.6f), Size(120f, 0.8f))
            shapes.forEach { drawPath(it, gold, style = Stroke(0.8f, join = StrokeJoin.Round)) }
            listOf(
                160f to 1.1f, 147f to 0.9f, 173f to 0.9f, 134.2f to 1.2f, 185.8f to 1.2f, 130.6f to 0.7f, 189.4f to 0.7f,
            ).forEach { (x, r) -> drawCircle(gold, r, Offset(x, 8f)) }
        }
    })
}

/** `.tf-box`: dashed gold border 1.2, radius 14, --cream, padding 12 14, 16.5 / 1.9 in --ink-2. */
@Composable
private fun TafsirBox(t: TafsirState, ayah: Int, modifier: Modifier) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val body = cssText(16.5.sp, 400, 1.9f)
    Column(
        modifier
            .fillMaxWidth()
            .background(c.cream, shape)
            .drawBehind {
                val w = 1.2.dp.toPx()
                drawRoundRect(
                    c.gold, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(14.dp.toPx()),
                    Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                )
            }
            .padding(horizontal = 15.2.dp, vertical = 13.2.dp),
    ) {
        val text = t.text
        when {
            text != null -> {
                Text(
                    stringResource(R.string.rd_tf_head),
                    style = cssText(14.sp, 700, 1.9f).copy(letterSpacing = 0.02.em), color = c.gT2,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                Text(text.getOrElse(ayah - 1) { "" }, style = body, color = c.ink2)
            }
            t.failed -> Text(stringResource(R.string.rd_tf_failed), style = body, color = c.ink2)
            else -> Text(stringResource(R.string.rd_tf_loading), style = body, color = c.ink2)
        }
    }
}

private class AyIcon(vararg d: String) {
    val paths: List<Path> = d.map { PathParser().parsePathString(it).toPath() }
}

/** `.ay-acts`: one pill with the three 44x36 buttons: last read (flag), tafsir, bookmark. */
@Composable
private fun Actions(
    marked: Boolean,
    tafsirOpen: Boolean,
    saved: Boolean,
    onMark: () -> Unit,
    onTafsir: () -> Unit,
    onBookmark: () -> Unit,
    modifier: Modifier,
) {
    val flag = remember { AyIcon("M5 21V4m0 0h12l-2 4 2 4H5") }
    val tafsir = remember { AyIcon("M12 4 2.5 9 12 14l9.5-5L12 4Z", "M6 11.5V16c0 1.5 2.7 3 6 3s6-1.5 6-3v-4.5") }
    val bookmark = remember { AyIcon("M6 6a2 2 0 0 1 2-2h5M6 6v15l6-4 6 4v-9", "M18 3v6M15 6h6") }
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier
            .clip(shape)
            .background(Color(0x8CFFFFFF), shape)
            .border(1.dp, Color(0x47786438), shape)
            .padding(1.dp),
    ) {
        ActionButton(flag, stringResource(R.string.rd_mark), on = marked, filled = marked, divider = false, onMark)
        ActionButton(tafsir, stringResource(R.string.rd_tafsir), on = tafsirOpen, filled = false, divider = true, onTafsir)
        ActionButton(bookmark, stringResource(R.string.rd_bookmark), on = saved, filled = saved, divider = true, onBookmark)
    }
}

/** `.ay-act`: icon 19px, stroke 1.8, #5f6b62; on = #0b5a20 (flag and bookmark also get a light fill). */
@Composable
private fun ActionButton(
    icon: AyIcon,
    label: String,
    on: Boolean,
    filled: Boolean,
    divider: Boolean,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val color = if (on) Color(0xFF0B5A20) else Color(0xFF5F6B62)
    Box(
        Modifier
            .size(width = 44.dp, height = 36.dp)
            .background(if (pressed) Color(0x12000000) else Color.Transparent)
            .drawBehind { if (divider) drawRect(Color(0x33786438), Offset.Zero, Size(1.dp.toPx(), size.height)) }
            .clickable(role = Role.Button, interactionSource = src, indication = null, onClick = onClick)
            .semantics { contentDescription = label; selected = on },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(19.dp).drawBehind {
                val k = size.width / 24f
                withTransform({ scale(k, k, Offset.Zero) }) {
                    icon.paths.forEach { p ->
                        if (filled) drawPath(p, Color(0x2E0B5A20))
                        drawPath(p, color, style = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            },
        )
    }
}

// ======================================================================
// QuranScreen: PART 2 - PAGE LOGIC (engine, view model, state; formerly logic/QuranPage.kt)
// ======================================================================
// ======================================================================
// QuranSearch
// ======================================================================
/** The four pills of #quranTabs (HTML data-tab: surah | juz | bm | word). */
enum class QuranTab(val key: String) {
    Surah("surah"), Juz("juz"), Bookmarks("bm"), Word("word");

    companion object {
        fun fromKey(k: String) = values().firstOrNull { it.key == k } ?: Surah
    }
}

/** One `.item` of #quranList. [arabic] is the `.ar-name` (surah rows only). (s, a) = what the row opens. */
data class QuranRow(val num: String, val title: String, val sub: String, val arabic: String?, val s: Int, val a: Int)

/** The two `.empty.muted` messages of quranRows(). */
enum class QuranEmpty { NoMatch, NoBookmarks }

data class QuranUiState(
    val tab: QuranTab = QuranTab.Surah,
    val query: String = "",
    val rows: List<QuranRow> = emptyList(),
    val empty: QuranEmpty? = null,
    /** Smart-search rows (Surah pill with a text, HTML SX.run); null = show [rows]. */
    val results: List<SxRow>? = null,
    /** Words pill (HTML SX.words); null = not built yet or another pill. */
    val words: WordsView? = null,
)

/** Text helpers of the HTML (bnQ, bnN, normLat, normAr) used by the list filters. */
object QuranText {
    private val bnDigits = Regex("[০-৯]")
    private val arDigits = Regex("[٠-٩]")
    private val faDigits = Regex("[۰-۹]")
    private val dropForBn = Regex("['’ʻʿ`\\-‌‍\\s]")
    private val dropForLat = Regex("['’ʻʿ`\\-\\s]")
    private val arMarks = Regex("[ً-ٰٟـۖ-ۭ﻿]")
    private val arAlef = Regex("[ٱآأإ]")

    /** bnQ(): NFC, Bengali / Arabic-Indic / Persian digits to Latin digits, lower case. */
    fun bnQ(t: String): String = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFC)
        .replace(bnDigits) { (it.value[0].code - 0x09E6).toString() }
        .replace(arDigits) { (it.value[0].code - 0x0660).toString() }
        .replace(faDigits) { (it.value[0].code - 0x06F0).toString() }
        .lowercase()

    /** bnN(): bnQ without apostrophes, hyphens, joiners and spaces. */
    fun bnN(t: String): String = bnQ(t).replace(dropForBn, "").replace(SxText.SPACE, "") // JS \s is wider than Java \s

    /** normLat(): lower case without apostrophes, hyphens and spaces. */
    fun normLat(t: String): String = t.lowercase().replace(dropForLat, "").replace(SxText.SPACE, "")

    /** normAr(): strips marks / tatweel, unifies alef, teh marbuta and yeh forms. */
    fun normAr(t: String): String = t
        .replace(arMarks, "")
        .replace(arAlef, "ا")
        .replace("ة", "ه")
        .replace("ى", "ي")
}

/** HTML quranRows() for the Surah / Juz / Bookmarks pills. (Surah pill with a text goes to the smart search, Words pill to SxWords.) */
object QuranList {

    fun build(tab: QuranTab, rawQuery: String, bookmarks: List<Bookmark>): QuranUiState {
        val q = QuranText.bnQ(rawQuery.trim())
        val qn = QuranText.normLat(q)
        val qb = QuranText.bnN(q)
        val isNum = q.isNotEmpty() && q.all { it in '0'..'9' }
        val qNum = if (isNum) q.toLongOrNull() else null
        val en = QuranIndex.EN
        val bn = QuranIndex.BN
        val rows = ArrayList<QuranRow>()

        when (tab) {
            QuranTab.Surah -> {
                // A non-empty text never gets here (QuranViewModel sends it to the smart search, HTML SX.run); this is the plain list.
                for (i in 0 until 114) {
                    rows += QuranRow(
                        Bn.digits(i + 1), bn[i], "${Bn.digits(QuranIndex.AYAHS[i])} আয়াত", QuranIndex.AR[i], i + 1, 1,
                    )
                }
            }
            QuranTab.Juz -> QuranIndex.JUZ_START.forEachIndexed { i, (s, a) ->
                if (q.isNotEmpty()) {
                    val hit = if (isNum) (i + 1).toLong() == qNum
                    else QuranText.normLat("Juz ${i + 1} Para ${i + 1} ${en[s - 1]}").contains(qn) ||
                        QuranText.bnN("জুজ পারা ${i + 1} ${bn[s - 1]}").contains(qb)
                    if (!hit) return@forEachIndexed
                }
                rows += QuranRow(
                    Bn.digits(i + 1), "পারা ${Bn.digits(i + 1)}", "শুরু: ${bn[s - 1]} · আয়াত ${Bn.digits(a)}", null, s, a,
                )
            }
            QuranTab.Bookmarks -> for (b in bookmarks) {
                if (b.type != "ayah") continue
                if (q.isNotEmpty()) {
                    val hit = if (isNum) b.s.toLong() == qNum
                    else QuranText.normLat(en[b.s - 1] + b.a).contains(qn) || QuranText.bnN(bn[b.s - 1] + b.a).contains(qb)
                    if (!hit) continue
                }
                rows += QuranRow(Bn.digits(b.s), "${bn[b.s - 1]} · আয়াত ${Bn.digits(b.a)}", "সংরক্ষিত আয়াত", null, b.s, b.a)
            }
            QuranTab.Word -> Unit // handled by SxWords
        }

        val empty = when {
            tab == QuranTab.Word || rows.isNotEmpty() -> null
            tab == QuranTab.Bookmarks && q.isEmpty() -> QuranEmpty.NoBookmarks
            else -> QuranEmpty.NoMatch
        }
        return QuranUiState(tab, rawQuery, rows, empty)
    }
}

// ======================================================================
// QuranSearchIndex
// ======================================================================
/*
 * The search index and the name matching of the HTML smart search (SX, js/09-quran.js
 * lines 15379-15645, 15689-15706, 15764-15780). Pure Kotlin, no UI. Row building and the main
 * search (SX.run) come in the next steps and use these pieces.
 *
 * JS vs Kotlin: JS `\s` is wider than Java `\s` (no-break space, BOM, ...), so every `\s` of the HTML
 * is [SxText.WS] here; JS `$` is the very end of the text, so `\z` is used.
 */

/** HTML fb0 / fb / fbn / skAr / skBn / skLat / cz / qsk. All results are the same strings the browser gives. */
object SxText {
    /** JS `\s`. */
    const val WS = "[\\s\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]"
    val SPACE = Regex(WS)
    val SPACES = Regex("$WS+")

    private val joiners = Regex("[\u200C\u200D]")
    private val marks = Regex("[\u0981\u0983]")
    private val sadhuSpaceEnd = Regex("\u09CD(?=$WS|\\z)")
    private val punct = Regex("[\u0964,;:!?()\\[\\]\"\u201C\u201D\u2018\u2019'\\-\u2013\u2014\u2022\u00B7]")
    private val shaSsa = Regex("[\u09B6\u09B7]")
    private val bengali = Regex("[\u0980-\u09FF]")
    private val repeated = Regex("(.)\\1+")
    private val notLatin = Regex("[^a-z]")

    /** HTML fb0(): Bengali spelling folded to one form. */
    fun fb0(t: String): String = Normalizer.normalize(t, Normalizer.Form.NFC)
        .replace(joiners, "")
        .replace("\u09A1\u09BC", "\u09B0")
        .replace("\u09A2\u09BC", "\u09A2")
        .replace("\u09AF\u09BC", "\u09AF")
        .replace("\u09BC", "")
        .replace(marks, "")
        .replace("\u09C0", "\u09BF")
        .replace("\u09C2", "\u09C1")
        .replace("\u0988", "\u0987")
        .replace("\u098A", "\u0989")
        .replace("\u09A3", "\u09A8")
        .replace(shaSsa, "\u09B8")
        .replace("\u09CE", "\u09A4")
        .replace("\u09CD\u09AC", "")
        .replace(sadhuSpaceEnd, "")

    /** HTML fb(): bnQ + fb0, punctuation to spaces, single spaces. */
    fun fb(t: String): String = fb0(QuranText.bnQ(t))
        .replace(punct, " ")
        .replace(SPACES, " ")
        .trim(' ')

    /** HTML fbn(): fb without any space. */
    fun fbn(t: String): String = fb(t).replace(SPACE, "")

    /** HTML skAr(): sound key of Arabic text. */
    fun skAr(t: String): String {
        val s = QuranText.normAr(t)
        val o = StringBuilder()
        for (ch in s) SxData.AM[ch]?.let { o.append(it) }
        return o.toString()
    }

    /** HTML skBn(): sound key of Bengali text. */
    fun skBn(t: String): String {
        val s = Normalizer.normalize(fb0(t), Normalizer.Form.NFC)
        val o = StringBuilder()
        for (ch in s) SxData.BM[ch]?.let { o.append(it) }
        return o.toString()
    }

    /** HTML skLat(): sound key of Latin text. */
    fun skLat(t: String): String {
        val s = t.lowercase()
            .replace("kh", "k").replace("sh", "s").replace("th", "t").replace("dh", "d")
            .replace("gh", "g").replace("ph", "b").replace("ch", "j")
            .replace(notLatin, "")
        val o = StringBuilder()
        for (ch in s) SxData.LM[ch]?.let { o.append(it) }
        return o.toString()
    }

    /** HTML cz(): collapse repeated letters. */
    fun cz(x: String): String = x.replace(repeated, "$1")

    /** HTML qsk(): sound key of a query (Bengali or Latin). */
    fun qsk(t: String): String = cz(if (bengali.containsMatchIn(t)) skBn(t) else skLat(t))
}

/**
 * HTML IDX = build(): per ayah (Quran order, same flat index as [QuranData.Data]) the normalised Arabic
 * [ar], the folded Bengali [bf] and the Arabic sound key [sk].
 */
class SxIndex private constructor(
    private val data: QuranData.Data,
    val ar: Array<String>,
    val bf: Array<String>,
    val sk: Array<String>,
) {
    val n: Int get() = ar.size

    /** HTML `I.skc` (trans): the sound keys with repeated letters collapsed. */
    val skc: Array<String> by lazy { Array(sk.size) { SxText.cz(sk[it]) } }

    /**
     * HTML VOC / VOCK (fuzzyAlts): every translation word of 3+ letters with its count, in the order a JS object lists its keys
     * (integer-like keys first, ascending; the others in first-seen order).
     */
    val vocab: Pair<List<String>, Map<String, Int>> by lazy {
        val m = LinkedHashMap<String, Int>()
        for (t in bf) for (w in t.split(" ")) if (w.length >= 3) m[w] = (m[w] ?: 0) + 1
        val isIdx = { k: String -> k == "0" || (k.length <= 10 && k[0] in '1'..'9' && k.all { it in '0'..'9' } && k.toLong() < 4294967295L) }
        val ints = m.keys.filter(isIdx).sortedBy { it.toLong() }
        val keys = ints + m.keys.filter { !isIdx(it) }
        keys to m
    }

    /** Surah (1..114) of a flat index (HTML ref[i][0]). */
    fun surahAt(i: Int): Int = data.surahAt(i)

    /** Ayah (1-based) of a flat index (HTML ref[i][1]). */
    fun ayahAt(i: Int): Int = data.ayahAt(i)

    /** HTML ser(s, a): flat index of an ayah. Caller checks the numbers. */
    fun ser(s: Int, a: Int): Int = data.index(s, a)

    /** HTML rangeList(s, a1, a2): flat indexes of ayahs a1..a2 (a2 optional, cut to the surah, at most 60). */
    fun range(s: Int, a1: Int, a2: Int?): List<Int> {
        val last = minOf(if (a2 == null || a2 == 0) a1 else a2, QuranIndex.AYAHS[s - 1]) // JS `a2 || a1`
        val r = ArrayList<Int>()
        var x = a1
        while (x <= last && r.size < 60) {
            r += ser(s, x)
            x++
        }
        return r
    }

    companion object {
        @Volatile
        private var cached: SxIndex? = null

        /** The index if it is already built, else null (safe on the main thread). */
        fun cached(): SxIndex? = cached

        /** Builds on the IO dispatcher (loads the Quran text first if needed); later calls return at once. */
        suspend fun load(c: Context): SxIndex = cached ?: withContext(Dispatchers.IO) { buildBlocking(QuranData.loadBlocking(c)).also { it.vocab; it.skc } }

        /** Blocking build. Background thread only (about 6200 ayahs). */
        @Synchronized
        fun buildBlocking(data: QuranData.Data): SxIndex {
            cached?.let { return it }
            val n = data.total
            val ar = Array(n) { QuranText.normAr(data.arabicAt(it)).replace(SxText.SPACES, " ") }
            val bf = Array(n) { SxText.fb(data.bengaliAt(it)) }
            val sk = Array(n) { SxText.skAr(data.arabicAt(it)) }
            return SxIndex(data, ar, bf, sk).also { cached = it }
        }
    }
}

/** Surah name keys (HTML SNK = snk()): [k] = fold-matching keys, [sk] = sound keys. */
class SurahKey(val k: List<String>, val sk: List<String>)

/** HTML snk(), findSurahs(), resolve(): which surah(s) a typed text means. Indexes are 0-based (surah - 1). */
object SxNames {
    private val article = Regex(
        "^(\u0986\u09B2|\u0986\u09A8|\u0986\u09B0|\u0986\u09B8|\u0986\u09A4|\u0986\u09A6|\u0986\u09AF|\u0986\u09B8|" +
            "al|an|ar|as|at|ad|az|ash|\u0627\u0644)",
    )

    val keys: List<SurahKey> by lazy {
        (0 until 114).map { i ->
            val n = QuranIndex.EN[i]
            val bn0 = QuranIndex.BN[i]
            val k = ArrayList<String>()
            for (x in listOf(SxText.fbn(bn0), QuranText.normLat(n), QuranText.normAr(QuranIndex.AR[i]).replace(SxText.SPACE, ""))) {
                if (x.isEmpty()) continue
                k += x
                val y = x.replace(article, "")
                if (y.isNotEmpty() && y != x) k += y
            }
            val sv = ArrayList<String>()
            for (c in listOf(SxText.skBn(bn0), SxText.skLat(n))) {
                val x = SxText.cz(c)
                if (x.isNotEmpty()) {
                    sv += x
                    if (x.length > 3) sv += x.substring(1)
                }
            }
            SurahKey(k, sv)
        }
    }

    /** HTML findSurahs(t): every surah whose name contains the text, or whose sound key starts with it. */
    fun find(t: String): List<Int> {
        val f = SxText.fbn(t)
        val l = QuranText.normLat(t)
        val a = QuranText.normAr(t).replace(SxText.SPACE, "")
        val q = SxText.qsk(t)
        val r = ArrayList<Int>()
        if (f.isEmpty() && l.isEmpty() && a.isEmpty()) return r
        keys.forEachIndexed { i, key ->
            val byName = key.k.any { x -> x.indexOf(f) >= 0 || x.indexOf(l) >= 0 || (a.isNotEmpty() && x.indexOf(a) >= 0) }
            val bySound = q.length >= 3 && key.sk.any { x -> x.indexOf(q) == 0 }
            if (byName || bySound) r += i
        }
        return r
    }

    /** HTML resolve(t): the one surah the text clearly means, else -1. */
    fun resolve(t: String): Int {
        val f = SxText.fbn(t)
        val l = QuranText.normLat(t)
        val a = QuranText.normAr(t).replace(SxText.SPACE, "")
        val q = SxText.qsk(t)
        if (f.isEmpty() && l.isEmpty() && a.isEmpty()) return -1
        val ex = ArrayList<Int>()
        val st = ArrayList<Int>()
        keys.forEachIndexed { i, key ->
            if (key.k.any { x -> x == f || x == l || x == a }) ex += i
            else if (key.k.any { x -> (f.isNotEmpty() && x.indexOf(f) == 0) || (l.isNotEmpty() && x.indexOf(l) == 0) || (a.isNotEmpty() && x.indexOf(a) == 0) }) st += i
        }
        if (ex.size == 1) return ex[0]
        if (ex.isEmpty() && st.size == 1) return st[0]
        if (ex.isEmpty() && st.isEmpty() && q.length >= 2) {
            val sx = ArrayList<Int>()
            keys.forEachIndexed { i, key -> if (key.sk.indexOf(q) >= 0) sx += i }
            if (sx.size == 1) return sx[0]
        }
        return -1
    }
}

/** One piece of a highlighted verse text: [mark] = the word matched a search token. */
class SxPiece(val text: String, val mark: Boolean)

/** HTML hl() result: pieces, with "… " before and " …" after when the text was cut. */
class SxHl(val cutStart: Boolean, val pieces: List<SxPiece>, val cutEnd: Boolean)

object SxHighlight {
    /** JS `raw.split(/(\s+)/)`: text, space run, text, ... (starts and ends with text, which may be empty). */
    private fun splitKeep(raw: String): List<String> {
        val out = ArrayList<String>()
        var cur = 0
        for (m in SxText.SPACES.findAll(raw)) {
            out += raw.substring(cur, m.range.first)
            out += m.value
            cur = m.range.last + 1
        }
        out += raw.substring(cur)
        return out
    }

    /** HTML hl(raw, toks): marks the words whose folded form contains a token, and cuts to 16 pieces before / 44 after the first hit. */
    fun hl(raw: String, toks: List<String>): SxHl {
        val w = splitKeep(raw)
        var first = -1
        val marked = BooleanArray(w.size)
        w.forEachIndexed { k, x ->
            if (SxText.SPACES.replace(x, "").isEmpty()) return@forEachIndexed
            val f = SxText.fb(x)
            val hit = toks.any { t -> t.isNotEmpty() && f.indexOf(t) >= 0 }
            if (hit && first < 0) first = k
            marked[k] = hit
        }
        if (first < 0) first = 0
        val a = maxOf(0, first - 16)
        val b = minOf(w.size, first + 44)
        val pieces = (a until b).map { SxPiece(w[it], marked[it]) }
        return SxHl(a > 0, pieces, b < w.size)
    }
}

/** HTML juzSurahs(j): surah indexes (0-based) touched by Juz j (0-based). */
object SxJuz {
    fun surahs(j: Int): List<Int> {
        val js = QuranIndex.JUZ_START
        val a = js[j].first
        val e = if (j < 29) (if (js[j + 1].second == 1) js[j + 1].first - 1 else js[j + 1].first) else 114
        return (a..e).map { it - 1 }
    }
}

// ======================================================================
// QuranSearchRun
// ======================================================================
/*
 * SX.run of the HTML smart search (js/09-quran.js lines 15647-15665 surahItem, 15666-15688 juzItem,
 * 15707-15763 ayItem / head / ayList, 15781-15789 juzBlock, 15791-16002 run, 16646-16649 SX.more).
 *
 * What is here: understanding the query: special words (random, today, last read, bookmark, sajdah, makki / madani,
 * biggest / smallest, first / last surah), famous ayahs (FAM), "N ayahs", "ayah N", para / juz (number and name), surah
 * number, references (2:255, "সূরা বাকারা ২৫৫", ranges, "last N"), and the surah-name matches of the general search.
 *
 * The HTML builds one HTML string. Here the same thing is a list of [SxItem] (what the string is made of) and [SxRows]
 * turns it into the texts the screen shows. Pure Kotlin, no Android classes.
 *
 * JS vs Kotlin: JS `\s` is wider than Java `\s` (see [SxText.WS]); JS `$` is the very end of the text (`\z`); JS `\b` is ASCII;
 * numbers are parsed like JS `+m[1]` (Double), so a huge digit string behaves like in the browser.
 */

/** One part of the result list: `.group-title`, `.item` (surah / juz / ayah) or `.pill-more`. */
sealed class SxItem {
    /** HTML head(t, n): `.group-title` with " · " + the count in Bengali digits when [count] is given. */
    data class Head(val title: String, val count: Int? = null) : SxItem()

    /** HTML surahItem(i): [i] = surah - 1. */
    data class Surah(val i: Int) : SxItem()

    /** HTML juzItem(j): [j] = juz - 1. */
    data class Juz(val j: Int) : SxItem()

    /** HTML ayItem(sr, toks, showAr): [flat] = flat ayah index (HTML `ser`), [toks] = words to highlight. */
    data class Ayah(val flat: Int, val showAr: Boolean, val toks: List<String>? = null) : SxItem()

    /** HTML `.pill-more` (data-more = [type]); [left] ayahs are still hidden. */
    data class More(val type: String, val left: Int) : SxItem()

    /** HTML `.muted.muted-pad` line (the "close words" note of the typo help). */
    data class Note(val text: String) : SxItem()
}

/** HTML `last` ({ s, a }); null = nothing read yet (HTML `last.none`). */
data class LastRead(val s: Int, val a: Int)

/** What run() needs besides the text: the index, the saved ayahs (newest first), the last read ayah, a clock and a random source. */
class SxEnv(
    val index: SxIndex,
    val bookmarks: List<Bookmark>,
    val last: LastRead?,
    val nowMs: () -> Long = { System.currentTimeMillis() },
    val random: (Int) -> Int = { n -> kotlin.random.Random.nextInt(n) },
)

/**
 * HTML SX (the part-A half). Keeps the same module state as the HTML: LIM (how many rows of each list are shown), lastQ and
 * surahHit, so "আরও দেখান" and the 5-rows-after-a-surah-hit rule behave the same. Use one instance for the page.
 */
class SxSearch {
    private var lim = HashMap<String, Int>()
    private var lastQ = ""
    private var surahHit = false

    /** HTML SX.more(t) for the ayah lists: 40 more... the HTML adds 60 to what is shown (40 if nothing was set). */
    fun more(type: String) {
        lim[type] = (lim[type] ?: 40) + 60
    }

    // ---- helpers (head / ayList / juzBlock) ----
    private fun head(t: String, n: Int? = null) = SxItem.Head(t, n)

    private fun ayList(title: String, type: String, list: List<Int>, showAr: Boolean, toks: List<String>? = null): List<SxItem> {
        if (list.isEmpty()) return emptyList()
        val limit = lim[type] ?: (if (surahHit) 5 else 40)
        val out = ArrayList<SxItem>()
        out += head(title, list.size)
        for (sr in list.take(limit)) out += SxItem.Ayah(sr, showAr, toks)
        if (list.size > limit) out += SxItem.More(type, list.size - limit)
        return out
    }

    private fun juzBlock(j: Int): List<SxItem> {
        val out = ArrayList<SxItem>()
        out += head("পারা")
        out += SxItem.Juz(j)
        val ss = SxJuz.surahs(j)
        out += head("এই পারার সূরা", ss.size)
        for (i in ss) out += SxItem.Surah(i)
        return out
    }

    private fun ayahs(idx: List<Int>, showAr: Boolean) = idx.map { SxItem.Ayah(it, showAr) }

    /**
     * HTML run(raw, noPart). Empty list = the HTML returned "" (the page then shows "আপনার খোঁজার সাথে কিছু মেলেনি।").
     * [noPart] = HTML `window.__sxNoPart`: set when topic cards are shown above, so the Bengali search leaves out the
     * "partial match" list and the sound fallback.
     */
    fun run(raw: String, env: SxEnv, noPart: Boolean = false): List<SxItem> {
        val I = env.index
        val q = SxText.SPACES.replace(QuranText.bnQ(jsTrim(raw)), " ")
        if (q.isEmpty()) return emptyList()
        if (q != lastQ) {
            lim = HashMap()
            lastQ = q
        }
        val qs = q.split(" ").joinToString(" ") { w -> SxData.NW[w]?.toString() ?: w }

        // ---- special words ----
        if (RANDOM.matches(q)) return listOf(head("যেকোনো আয়াত"), SxItem.Ayah(env.random(I.n), true))
        if (TODAY.containsMatchIn(q)) {
            val day = Math.floorDiv(env.nowMs(), 86_400_000L)
            return listOf(head("আজকের আয়াত"), SxItem.Ayah((day % I.n).toInt(), true))
        }
        if (LASTREAD.matches(q)) {
            val l = env.last ?: return emptyList()
            return listOf(head("শেষ পাঠ")) + ayList("শেষ পাঠ", "lr", listOf(I.ser(l.s, l.a)), false)
        }
        if (BOOKMARK.containsMatchIn(q)) {
            val bl = env.bookmarks.filter { it.type == "ayah" }.map { I.ser(it.s, it.a) }
            return if (bl.isNotEmpty()) ayList("বুকমার্ক", "bm", bl, false) else emptyList()
        }
        if (SAJDA.containsMatchIn(q)) {
            return listOf(head("সিজদার আয়াত (হানাফি মতে ১৪টি)")) + ayahs(SxData.SAJ.map { I.ser(it.first, it.second) }, false)
        }
        val makki = MAKKI.containsMatchIn(q)
        val madani = MADANI.containsMatchIn(q)
        if (makki || madani) {
            val l = (0 until 114).filter { (QuranIndex.MADANI.contains(it + 1)) == madani }
            return listOf(head(if (madani) "মাদানী সূরা" else "মক্কী সূরা", l.size)) + l.map { SxItem.Surah(it) }
        }
        if (BIGSMALL.containsMatchIn(q)) {
            val big = BIG.containsMatchIn(q)
            var best = 0
            QuranIndex.AYAHS.forEachIndexed { i, n -> if (if (big) n > QuranIndex.AYAHS[best] else n < QuranIndex.AYAHS[best]) best = i }
            return listOf(head(if (big) "সবচেয়ে বড় সূরা" else "সবচেয়ে ছোট সূরা"), SxItem.Surah(best))
        }
        if (FIRST.matches(q)) return listOf(head("প্রথম সূরা"), SxItem.Surah(0))
        if (LASTSURAH.matches(q)) return listOf(head("শেষ সূরা"), SxItem.Surah(113))

        // ---- famous ayahs ----
        val fq = SxText.fb(q)
        for (f in SxData.FAM) {
            if (fq == SxText.fb(f.name)) return listOf(head(f.name)) + ayahs(I.range(f.s, f.a1, f.a2), true)
        }

        // ---- number of ayahs ----
        AYAH_COUNT.find(qs)?.let { m ->
            val c = jsNum(m.groupValues[1])
            val l2 = (0 until 114).filter { QuranIndex.AYAHS[it].toDouble() == c }
            return if (l2.isNotEmpty()) listOf(head(Bn.digits(jsStr(c)) + " আয়াতের সূরা", l2.size)) + l2.map { SxItem.Surah(it) }
            else listOf(head("এই সংখ্যার আয়াতবিশিষ্ট কোনো সূরা নেই"))
        }
        AYAH_N.find(qs)?.let { m ->
            val an = jsNum(m.groupValues[1])
            // HTML ser(i + 1, 0) would point to the ayah before it (and to -1 for the first surah, which makes the page throw): ayah 0 has no result here
            val l3 = if (an >= 1) (0 until 114).filter { QuranIndex.AYAHS[it] >= an }.map { I.ser(it + 1, an.toInt()) } else emptyList()
            return ayList("আয়াত " + Bn.digits(jsStr(an)), "an", l3, false)
        }

        // ---- para / juz ----
        (JUZ_A.find(qs) ?: JUZ_B.find(qs))?.let { m ->
            val j = jsNum(m.groupValues[1])
            return if (j in 1.0..30.0) juzBlock(j.toInt() - 1) else listOf(head("পারা ১ থেকে ৩০-এর মধ্যে হতে হবে"))
        }
        var ji = -1
        SxData.JN.forEachIndexed { k, n ->
            val f = SxText.fb(n)
            if (fq.length >= 3 &&
                (f == fq || SxText.SPACE.replace(f, "") == SxText.SPACE.replace(fq, "") || (fq.length >= 4 && f.indexOf(fq) == 0))
            ) ji = k
        }
        if (ji >= 0) return juzBlock(ji)

        // ---- surah number ----
        SURAH_NO.find(qs)?.let { m ->
            val n = jsNum(m.groupValues[1])
            val sr = SURAH_WORD.containsMatchIn(qs)
            if (n >= 1 && n <= 114) {
                val h = ArrayList<SxItem>()
                h += head("সূরা")
                h += SxItem.Surah(n.toInt() - 1)
                if (!sr && n <= 30) {
                    h += head("পারা")
                    h += SxItem.Juz(n.toInt() - 1)
                }
                return h
            }
            if (!sr && n > 114 && n <= 6236) return listOf(head("কুরআনের ক্রমিক আয়াত " + Bn.digits(jsStr(n))), SxItem.Ayah(n.toInt() - 1, true))
            return listOf(head("সূরা ১ থেকে ১১৪-এর মধ্যে হতে হবে"))
        }

        // ---- reference ----
        val s0 = jsTrim(
            SxText.SPACES.replace(
                REMOVE_BN.replace(REMOVE_EN.replace(qs, " "), " "),
                " ",
            ),
        )
        REF_NUM.find(s0)?.let { m ->
            val ss = m.groupValues[1].toInt()
            val aa = m.groupValues[2].toInt()
            val ab = m.groups[3]?.value?.toInt() ?: aa
            if (ss < 1 || ss > 114) return listOf(head("সূরা নম্বর ১ থেকে ১১৪-এর মধ্যে হতে হবে"))
            if (aa < 1 || aa > QuranIndex.AYAHS[ss - 1]) return listOf(head(noMoreAyahs(ss - 1)))
            return listOf(head("আয়াত")) + ayahs(I.range(ss, aa, ab), true) + listOf(head("সূরা"), SxItem.Surah(ss - 1))
        }
        REF_NAME.find(s0)?.let { m ->
            val si = SxNames.resolve(m.groupValues[1])
            if (si >= 0) {
                val a1 = m.groupValues[2].toInt()
                val a2 = m.groups[3]?.value?.toInt() ?: a1
                if (a1 < 1 || a1 > QuranIndex.AYAHS[si]) return listOf(head(noMoreAyahs(si)))
                return listOf(head("আয়াত")) + ayahs(I.range(si + 1, a1, a2), true) + listOf(head("সূরা"), SxItem.Surah(si))
            }
        }
        LAST_N.find(s0)?.let { m ->
            val s2 = SxNames.resolve(m.groupValues[1])
            if (s2 >= 0) {
                val cnt = m.groups[3]?.value?.let { jsNum(it) } ?: 1.0
                val tot = QuranIndex.AYAHS[s2]
                // Math.max(1, tot - cnt + 1): cnt is a number, so it can be larger than the surah
                val from = Math.max(1.0, tot - cnt + 1).toInt()
                return listOf(head("শেষ " + Bn.digits(jsStr(cnt)) + " আয়াত")) + ayahs(I.range(s2 + 1, from, tot), true)
            }
        }
        if (LAST_ONLY.containsMatchIn(s0) && AYAT.containsMatchIn(qs)) {
            val cn = jsNum(DIGITS.find(s0)!!.groupValues[1])
            if (cn == 2.0) return listOf(head("সূরা বাকারার শেষ ২ আয়াত")) + ayahs(I.range(2, 285, 286), true)
        }

        // ---- general search: surah names, then the text search ----
        val base = if (s0.isNotEmpty()) s0 else q
        val sn = if (base.split(" ").size <= 3) SxNames.find(base) else emptyList()
        surahHit = sn.isNotEmpty() && SxNames.resolve(base) >= 0
        val h = ArrayList<SxItem>()
        if (sn.isNotEmpty()) {
            h += head("সূরা", sn.size)
            for (i in sn) h += SxItem.Surah(i)
        }
        if (ARABIC.containsMatchIn(q)) {
            // HTML isAr branch: every ayah whose Arabic contains the text, or all the words of it
            val f = jsTrim(SxText.SPACES.replace(QuranText.normAr(q), " "))
            val ws = f.split(" ")
            val res = ArrayList<Int>()
            for (i in 0 until I.n) {
                val t = I.ar[i]
                if (t.indexOf(f) >= 0 || (ws.size > 1 && ws.all { t.indexOf(it) >= 0 })) res += i
            }
            h += ayList("আরবি শব্দ/অক্ষরে মিল", "ar", res, true)
        }
        else if (BENGALI.containsMatchIn(q)) h += bengali(q, I, base, sn.isNotEmpty(), noPart)
        else if (LATIN.containsMatchIn(q)) {
            // HTML hasLat branch: Latin letters = the Arabic sound (transliteration), only when no surah name was found
            if (!surahHit) {
                var tl = trans(SxText.skLat(base), I)
                if (tl.isEmpty()) {
                    val b2 = AL_PREFIX.replace(base, "")
                    if (b2.isNotEmpty() && b2 != base) tl = trans(SxText.skLat(b2), I)
                }
                h += tl
            }
        }
        return h
    }

    /** HTML trans(sk): the "sound" list ("আরবি উচ্চারণ অনুযায়ী মিল (আনুমানিক)"). */
    private fun trans(sk: String, I: SxIndex): List<SxItem> =
        ayList("আরবি উচ্চারণ অনুযায়ী মিল (আনুমানিক)", "tr", SxSynonyms.trans(sk, I), true)

    /** HTML `hasBn` branch (lines 16030-16218): "quoted phrases", OR (অথবা / বা / or / |), -not, the ranked search with synonyms and close words (typos). */
    private fun bengali(q: String, I: SxIndex, base: String, hasSurah: Boolean, noPart: Boolean): List<SxItem> {
        val ph = ArrayList<String>()
        val not = ArrayList<String>()
        val groups = ArrayList<ArrayList<String>>().apply { add(ArrayList()) }
        val tmp = QUOTE.replace(q) { m -> ph += SxText.fb(m.groups[1]?.value ?: m.groups[2]!!.value); " " }
        for (w in SxText.SPACES.split(tmp)) {
            if (w.isEmpty()) continue
            if (OR_WORD.matches(w)) { groups.add(ArrayList()); continue }
            if ((w[0] == '-' || w[0] == '\u2212') && w.length > 1) { not += SxText.fb(w.substring(1)); continue }
            val fw = SxText.fb(w)
            if (fw.isNotEmpty() && !NOISE_WORD.matches(w)) groups.last() += fw
        }
        for (p in ph) for (g in groups) g += p
        groups.removeAll { it.isEmpty() }
        val toks = ArrayList<String>()
        for (g in groups) for (t in g) for (x in t.split(" ")) toks += x
        var res2: List<Int> = emptyList()
        var part: List<Int> = emptyList()
        val fzn = ArrayList<String>()
        val simple = groups.size == 1 && ph.isEmpty() && not.isEmpty()
        if (simple) {
            var qt = ArrayList<String>()
            for (x in groups[0].joinToString(" ").split(" ")) if (x.isNotEmpty() && !qt.contains(x)) qt += x
            if (qt.size >= 3) {
                val qt2 = qt.filter { !SW.contains(it) }
                if (qt2.isNotEmpty()) qt = ArrayList(qt2)
            }
            val need = qt.size
            val st = qt.map { stem(it) }
            val phrase = qt.joinToString(" ")
            val minPart = if (need >= 3) Math.max(2, Math.ceil(need * 0.6).toInt()) else 1
            val synm = SxSynonyms.synm
            // alts[j] = the other words of the synonym group of word j
            val alts = qt.mapIndexed { i, x ->
                val o = ArrayList<String>()
                (synm[x] ?: synm[st[i]])?.forEach { y -> if (y != x && y != st[i] && !o.contains(y)) o += y }
                o
            }
            // typo help: a word with no synonym group and no exact word in the translations is matched with close words
            qt.forEachIndexed { j, x ->
                if (alts[j].isEmpty() && synm[x] == null && synm[st[j]] == null) {
                    val fzr = ArrayList(SxSynonyms.fuzzyAlts(st[j].ifEmpty { x }, I))
                    for (y in ArrayList(fzr)) (synm[y] ?: synm[stem(y)])?.forEach { z -> if (!fzr.contains(z)) fzr += z }
                    for (y in fzr) if (!alts[j].contains(y)) alts[j].add(y)
                    if (fzr.isNotEmpty()) fzn += "\u201C" + x + "\u201D অনুবাদে পাওয়া যায়নি, কাছাকাছি শব্দে খোঁজা হয়েছে: " + fzr.take(3).joinToString(", ")
                }
            }
            for (x in st) if (!toks.contains(x)) toks += x
            for (o in alts) for (y in o) for (z in listOf(y, stem(y))) if (!toks.contains(z)) toks += z
            val full = ArrayList<Pair<Int, Double>>()
            val partR = ArrayList<Pair<Int, Double>>()
            for (k in 0 until I.n) {
                val tx = I.bf[k]
                val tp = " $tx"
                // find(tok) = [position, weight, whole word]
                fun find(tok: String): DoubleArray? {
                    val i1 = tp.indexOf(" $tok")
                    if (i1 >= 0) return doubleArrayOf(i1.toDouble(), 1.0, if (tp.indexOf(" $tok ") >= 0) 1.0 else 0.0)
                    if (tok.length >= 4) {
                        val i2 = tx.indexOf(tok)
                        if (i2 >= 0) return doubleArrayOf(i2.toDouble(), 0.6, 0.0)
                    }
                    return null
                }
                var cnt = 0
                var wt = 0.0
                var ex = 0
                val pos = ArrayList<Double>()
                for (j in 0 until need) {
                    var best = find(qt[j])
                    if (best == null && st[j] != qt[j]) {
                        val r2 = find(st[j])
                        if (r2 != null) best = doubleArrayOf(r2[0], r2[1] * 0.8, r2[2])
                    }
                    if (best == null || best[1] < 1) {
                        for (y in alts[j]) for ((zi, z) in listOf(y, stem(y)).withIndex()) {
                            val r3 = find(z)
                            if (r3 != null) {
                                val w3 = r3[1] * 0.9 * (if (zi == 1) 0.9 else 1.0)
                                if (best == null || w3 > best[1]) best = doubleArrayOf(r3[0], w3, r3[2])
                            }
                        }
                    }
                    if (best != null) {
                        cnt++
                        wt += best[1]
                        pos += best[0]
                        if (best[2] != 0.0) ex++
                    }
                }
                if (cnt == 0) continue
                var sc = cnt * 100 + wt * 10 + ex * 4 + 5 * (1 - Math.min(tx.length, 1500) / 1500.0)
                if (cnt == need) {
                    if (need > 1) {
                        if (tx.indexOf(phrase) >= 0) sc += 1000
                        var ord = true
                        val span = pos.max() - pos.min()
                        for (j in 1 until pos.size) if (pos[j] < pos[j - 1]) ord = false
                        if (ord) sc += 300
                        sc -= Math.min(span, 400.0) / 10
                    }
                    full += k to sc
                } else if (cnt >= minPart) partR += k to sc
            }
            val cmp = Comparator<Pair<Int, Double>> { a, b -> val d = b.second.compareTo(a.second); if (d != 0) d else a.first - b.first }
            res2 = full.sortedWith(cmp).map { it.first }
            if (!noPart && (need >= 3 || (res2.isEmpty() && partR.size <= 40))) part = partR.sortedWith(cmp).map { it.first }
        } else if (groups.isNotEmpty()) {
            res2 = (0 until I.n).filter { k ->
                val t2 = I.bf[k]
                groups.any { g -> g.all { t2.indexOf(it) >= 0 } } && !not.any { t2.indexOf(it) >= 0 }
            }
        }
        val out = ArrayList<SxItem>()
        if (fzn.isNotEmpty()) out += SxItem.Note(fzn.joinToString(" · "))
        out += ayList("বাংলা অনুবাদে মিল", "bn", res2, true, toks)
        out += ayList("আংশিক মিল (সব শব্দ মেলেনি)", "bn2", part, true, toks)
        // nothing found at all (and no surah name): try the sound of the Bengali word against the Arabic
        if (res2.isEmpty() && part.isEmpty() && !hasSurah && !noPart) out += trans(SxText.skBn(base), I)
        return out
    }

    private fun noMoreAyahs(si: Int) = "সূরা " + QuranIndex.EN[si] + "-এ আছে " + Bn.digits(QuranIndex.AYAHS[si]) + "টি আয়াত"

    companion object {
        /** `re(p)`: a JS-like regex: `\s` is the JS whitespace set. */
        private fun re(p: String, ignoreCase: Boolean = false) =
            if (ignoreCase) Regex(p.replace("\\s", SxText.WS), RegexOption.IGNORE_CASE) else Regex(p.replace("\\s", SxText.WS))

        /** JS String.prototype.trim(): removes JS whitespace (and line terminators) from both ends. */
        fun jsTrim(s: String): String = s.replace(Regex("^${SxText.WS}+"), "").replace(Regex("${SxText.WS}+\\z"), "")

        /** JS `+"123"` for a digit string. */
        fun jsNum(d: String): Double = d.toDouble()

        /** JS String(number) for a whole non-negative number. */
        fun jsStr(d: Double): String = when {
            d >= 1e21 -> {
                val bd = java.math.BigDecimal(java.lang.Double.toString(d))
                val digits = bd.unscaledValue().toString().trimEnd('0').ifEmpty { "0" }
                val exp = bd.precision() - bd.scale() - 1
                (if (digits.length > 1) digits[0] + "." + digits.substring(1) else digits) + "e+" + exp
            }
            else -> java.math.BigDecimal(java.lang.Double.toString(d)).toPlainString().let { if (it.contains('.')) it.trimEnd('0').trimEnd('.') else it }
        }

        private val RANDOM = re("^(random|র‍্যান্ডম|র্যান্ডম|যেকোনো আয়াত|যেকোন আয়াত)\\z")
        private val TODAY = re("^(আজকের আয়াত|today)")
        private val LASTREAD = re("^(শেষ পাঠ|last read)\\z")
        private val BOOKMARK = re("^(বুকমার্ক|bookmark)")
        private val SAJDA = re("^(সিজদা|সেজদা|সিজদার আয়াত|sajda|sajdah)")
        private val MAKKI = re("মক্কী|মক্কি|makki|meccan")
        private val MADANI = re("মাদানী|মাদানি|madani|medinan")
        private val BIGSMALL = re("^(বড় সূরা|সবচেয়ে বড় সূরা|ছোট সূরা|সবচেয়ে ছোট সূরা|biggest|longest|smallest|shortest)")
        private val BIG = re("বড়|big|long")
        private val FIRST = re("^(প্রথম সূরা|first surah)\\z")
        private val LASTSURAH = re("^(শেষ সূরা|last surah)\\z")
        private val AYAH_COUNT = re("^(\\d+)\\s*(?:টি\\s*)?(?:আয়াত|ayahs?|verses?)\\z")
        private val AYAH_N = re("^(?:আয়াত|ayah|ayat|verse)\\s*(\\d+)\\z")
        private val JUZ_A = re("^(?:পারা|পাড়া|জুজ|জুয|juz|para|পারা নং|জুজ নং)\\s*(\\d+)(?:\\s.*)?\\z")
        private val JUZ_B = re("^(\\d+)\\s*(?:নম্বর|নং|ম|তম)?\\s*(?:পারা|পাড়া|জুজ|জুয|juz|para)\\z")
        private val SURAH_NO = re("^(?:সূরা|সুরা|surah|sura)?\\s*(\\d+)\\s*(?:নম্বর|নং|ম|তম)?\\s*(?:সূরা|সুরা|surah|sura)?\\z")
        private val SURAH_WORD = re("সূরা|সুরা|surah|sura")
        private const val AZ = "A-Za-z0-9_"
        private val REMOVE_EN = re("(?<![$AZ])(surah|sura|surat|ayah|ayat|verse|number|no)(?![$AZ])", ignoreCase = true)
        private val REMOVE_BN = re("সূরা|সুরা|আয়াত|আয়াতে|নাম্বারে|নম্বরে|নাম্বার|নাম্বর|নম্বর|নং")
        private val REF_NUM = re("^(\\d{1,3})\\s*[:.\\s]\\s*(\\d{1,3})(?:\\s*[-–]\\s*(\\d{1,3}))?\\z")
        private val REF_NAME = re("^(.+?)\\s*[:.,\\s]\\s*(\\d{1,3})(?:\\s*[-–]\\s*(\\d{1,3}))?\\z")
        private val LAST_N = re("^(.+?)\\s+(শেষ|last)(?:\\s*(\\d+))?\\z")
        private val LAST_ONLY = re("^(শেষ|last)\\s*(\\d+)\\s*\\z")
        private val AYAT = re("আয়াত")
        private val BENGALI = Regex("[\u0980-\u09FF]")
        private val QUOTE = Regex("\"([^\"]+)\"|\u201C([^\u201D]+)\u201D")
        private val OR_WORD = Regex("^(অথবা|বা|or|\\|)\\z")
        private val NOISE_WORD = Regex("^(সুরা|সূরা|আয়াত|নাম্বার|নাম্বর|নম্বর|নং)\\z")
        private val SUFB = listOf("দেরকে", "গুলো", "গুলি", "সমূহ", "দের", "েরা", "ের", "কে", "তে", "টি", "টা", "ায়", "ার", "রা", "র", "ে", "ি").map { SxText.fb0(it) }
        private val SW = listOf("এবং", "ও", "হে", "এই", "সে", "যে", "বা", "কিন্তু").map { SxText.fb0(it) }
        private fun stem(w: String): String {
            for (sf in SUFB) if (w.length - sf.length >= 3 && w.endsWith(sf)) return w.substring(0, w.length - sf.length)
            return w
        }
        private val ARABIC = Regex("[\u0600-\u06FF]")
        private val LATIN = Regex("[a-z]")
        private val AL_PREFIX = re("^(al|a l|ul)[\\s-]*", ignoreCase = true)
        private val DIGITS = re("(\\d+)")
    }
}

/**
 * The texts the screen shows for an [SxItem] list (what the HTML string looks like when it is displayed: Bengali digits,
 * the Arabic cut at 140 letters, the translation cut at 230 or highlighted).
 */
sealed class SxRow {
    /** `.group-title` */
    data class Head(val text: String) : SxRow()

    /** `.item` of a surah or a juz: the same [QuranRow] the plain lists use. */
    data class Item(val row: QuranRow) : SxRow()

    /** `.item` of an ayah: [arabic] only when the row shows it; the translation is [plain] (cut) or [marked] (highlighted). */
    data class Ayah(
        val num: String,
        val title: String,
        val arabic: String?,
        val plain: String?,
        val marked: SxHl?,
        val s: Int,
        val a: Int,
    ) : SxRow()

    /** `.pill.pill-more` */
    data class More(val type: String, val label: String) : SxRow()

    /** `.muted.muted-pad` */
    data class Note(val text: String) : SxRow()

    /** `.tp-sug`: [label], one button per name, a trailing "?" when [question]. A tap on a button searches for the name. */
    data class TopicSug(val label: String, val names: List<String>, val question: Boolean) : SxRow()

    /** `.tp-h`: topic name and the small count text. */
    data class TopicHead(val name: String, val small: String) : SxRow()

    /** `.tp-sub` */
    data class TopicSub(val text: String) : SxRow()

    /** `.tp-more` (data-tmore = [key]). */
    data class TopicMore(val key: String, val label: String) : SxRow()
}

object SxRows {
    private fun cut(t: String, n: Int) = if (t.length > n) t.substring(0, n) + "…" else t

    fun build(items: List<SxItem>, data: QuranData.Data): List<SxRow> = items.map { build(it, data) }

    fun build(item: SxItem, data: QuranData.Data): SxRow = when (item) {
        is SxItem.Head -> SxRow.Head(item.title + (item.count?.let { " · " + Bn.digits(it) } ?: ""))
        is SxItem.Surah -> {
            val i = item.i
            SxRow.Item(
                QuranRow(
                    Bn.digits(i + 1), QuranIndex.BN[i],
                    (if (QuranIndex.MADANI.contains(i + 1)) "মাদানী" else "মক্কী") + " · " + Bn.digits(QuranIndex.AYAHS[i]) + " আয়াত",
                    QuranIndex.AR[i], i + 1, 1,
                ),
            )
        }
        is SxItem.Juz -> {
            val (s, a) = QuranIndex.JUZ_START[item.j]
            SxRow.Item(
                QuranRow(
                    Bn.digits(item.j + 1), "পারা " + Bn.digits(item.j + 1) + " · " + SxData.JN[item.j],
                    "শুরু: " + QuranIndex.BN[s - 1] + " · আয়াত " + Bn.digits(a), null, s, a,
                ),
            )
        }
        is SxItem.Ayah -> {
            val s = data.surahAt(item.flat)
            val a = data.ayahAt(item.flat)
            val toks = item.toks
            SxRow.Ayah(
                Bn.digits(a), QuranIndex.BN[s - 1] + " · আয়াত " + Bn.digits(a),
                if (item.showAr) cut(data.arabicAt(item.flat), 140) else null,
                if (toks != null && toks.isNotEmpty()) null else cut(data.bengaliAt(item.flat), 230),
                if (toks != null && toks.isNotEmpty()) SxHighlight.hl(data.bengaliAt(item.flat), toks) else null,
                s, a,
            )
        }
        is SxItem.More -> SxRow.More(item.type, "আরও দেখান (" + Bn.digits(item.left) + "টি বাকি)")
        is SxItem.Note -> SxRow.Note(item.text)
    }
}

// ======================================================================
// SxFuzzy
// ======================================================================
/*
 * Synonyms (HTML synBuild / SYNM / ENM), the English-to-Bengali word switch (SX.en), typo help (lev, fuzzyAlts)
 * and the sound-key search (trans) of the HTML smart search (js/09-quran.js lines 16440-16524). Pure Kotlin, no UI.
 *
 * JS vs Kotlin: the maps are plain maps; `SYNM[x] || SYNM[y]` becomes `?:` (an empty list is still a hit in JS too).
 */
object SxSynonyms {
    /** HTML SYNM: folded Bengali word -> the folded Bengali words of its group (the same list object for the whole group). */
    val synm: Map<String, List<String>>

    /** HTML ENM: lower-case English word -> the first word of its group (the Bengali word to search for). */
    val enm: Map<String, String>

    init {
        val sm = HashMap<String, List<String>>()
        val em = HashMap<String, String>()
        val bnRe = Regex("[\u0980-\u09FF]")
        for (g in SxSyn.SYNG) {
            val bn = ArrayList<String>()
            val en = ArrayList<String>()
            for (x in g) if (bnRe.containsMatchIn(x)) bn += SxText.fb(x) else en += x.lowercase()
            for (x in bn) sm[x] = bn
            for (x in en) em[x] = g[0]
        }
        synm = sm
        enm = em
    }

    private val LATIN = Regex("[A-Za-z]")
    private val NOT_QUERY = Regex("[0-9\u09E6-\u09EF:]")
    private val NOT_A_Z = Regex("[^a-z]")

    /** HTML en(raw): when every English word of the text is a known synonym, the text with the Bengali words; else the text as it is. */
    fun en(raw: String): String {
        val q = raw
        if (!LATIN.containsMatchIn(q) || NOT_QUERY.containsMatchIn(q)) return q
        var ok = true
        var any = false
        val out = SxSearch.jsTrim(q).split(SxText.SPACES).map { w ->
            if (!LATIN.containsMatchIn(w)) return@map w
            val k = w.lowercase().replace(NOT_A_Z, "")
            val e = enm[k]
            if (e != null) { any = true; e } else { ok = false; w }
        }
        return if (any && ok) out.joinToString(" ") else q
    }

    /** HTML lev(a, b, m): edit distance, stops early and answers m + 1 when it is more than [m]. */
    fun lev(a: String, b: String, m: Int): Int {
        val la = a.length
        val lb = b.length
        if (Math.abs(la - lb) > m) return m + 1
        var prev = IntArray(lb + 1) { it }
        for (i in 1..la) {
            val cur = IntArray(lb + 1)
            cur[0] = i
            var mn = i
            for (j in 1..lb) {
                var t = prev[j - 1] + (if (a[i - 1] == b[j - 1]) 0 else 1)
                if (prev[j] + 1 < t) t = prev[j] + 1
                if (cur[j - 1] + 1 < t) t = cur[j - 1] + 1
                cur[j] = t
                if (t < mn) mn = t
            }
            if (mn > m) return m + 1
            prev = cur
        }
        return prev[lb]
    }

    /** HTML fuzzyAlts(tok): the words of the translations that are 1-2 letters away from [tok] (up to 5, the closest only). */
    fun fuzzyAlts(tok: String, I: SxIndex): List<String> {
        if (tok.isEmpty() || tok.length < 5) return emptyList()
        val (keys, count) = I.vocab
        for (w in keys) if (w.startsWith(tok)) return emptyList()
        val m = if (tok.length >= 7) 2 else 1
        val c = ArrayList<Triple<String, Int, Int>>()
        for (w in keys) {
            if (Math.abs(w.length - tok.length) > m + 3) continue
            var d = lev(tok, w, m)
            if (w.length > tok.length) d = Math.min(d, lev(tok, w.substring(0, tok.length), m))
            if (d <= m) c += Triple(w, d, count[w] ?: 0)
        }
        // stable sort: nearest first, then the more common word; equal ones stay in vocabulary order
        val sorted = c.sortedWith(Comparator { x, y -> if (x.second != y.second) x.second - y.second else y.third - x.third })
        if (sorted.isEmpty()) return emptyList()
        val best = sorted[0].second
        return sorted.filter { it.second == best }.take(5).map { it.first }
    }

    /** HTML trans(sk): the ayahs whose Arabic sound key contains [sk] (a sound key of the typed word). Empty when [sk] is shorter than 3. */
    fun trans(sk0: String, I: SxIndex): List<Int> {
        if (sk0.isEmpty() || sk0.length < 3) return emptyList()
        val sk = SxText.cz(sk0)
        if (sk.length < 3) return emptyList()
        val skc = I.skc
        val res = ArrayList<Int>()
        for (i in 0 until I.n) if (skc[i].indexOf(sk) >= 0) res += i
        return res
    }
}

// ======================================================================
// SxWords
// ======================================================================
/*
 * The Words pill of the Quran page (HTML SX words() / wordRows() / setW(), js/09-quran.js lines 16525-16641,
 * and the qTab === "word" part of quranRows 16664-16668). Pure Kotlin, no UI.
 *
 * words() = every distinct Arabic word (key = normAr) and Bengali word (key = fb) with its count and the number of ayahs.
 * The HTML builds it on first use; here it is built once in the background ([load]) and the four sorted lists
 * (ar / bn x freq / alpha) are made then too, because sorting with a Collator on every key press would be slow.
 * Filtering keeps the order of the sorted list, so "filter then sort" (HTML) = "sort then filter" (here).
 *
 * JS vs Kotlin: localeCompare = java.text.Collator (ar / bn for the alphabet sort, English for the tie in "most used").
 */

/** HTML `{ w, c, v, k }`: the word as first seen, how many times, in how many ayahs, and the folded key. */
class WordEntry(val w: String, var c: Int, var v: Int, val k: String)

/** One `.item` of the words list. [arabic] = the word is shown in the big Arabic style (HTML `b.ar-xl`). */
data class WordRowUi(val num: String, val word: String, val arabic: Boolean, val sub: String)

/** Everything the Words pill shows: the four pills, the count line, the rows and the "আরও দেখান" label (null = none). */
data class WordsView(
    val type: String, // "ar" | "bn"
    val sort: String, // "freq" | "alpha"
    val summary: String,
    val rows: List<WordRowUi>,
    val moreLabel: String?,
)

object SxWords {
    private class Index(val lists: Map<String, List<WordEntry>>, val totals: Map<String, Int>)

    @Volatile
    private var idx: Index? = null

    /** True once the word list is built (until then the Words pill shows nothing). */
    fun ready(): Boolean = idx != null

    /** Builds the word list on a background thread (HTML words()); later calls return at once. */
    suspend fun load(data: QuranData.Data) {
        if (idx != null) return
        idx = withContext(Dispatchers.Default) { build(data) }
    }

    private fun build(data: QuranData.Data): Index {
        val a = LinkedHashMap<String, WordEntry>()
        val b = LinkedHashMap<String, WordEntry>()
        val ws = Regex("${SxText.WS}+")
        val bnRun = Regex("[\u0980-\u09FF]+")
        val bnLetter = Regex("[\u0985-\u09B9\u09DC-\u09DF]")
        for (i in 0 until data.total) {
            val seen = HashSet<String>()
            for (tk in ws.split(data.arabicAt(i))) {
                val f = QuranText.normAr(tk)
                if (f.isEmpty()) continue
                val o = a.getOrPut(f) { WordEntry(tk, 0, 0, f) }
                o.c++
                if (seen.add(f)) o.v++
            }
            val sb = HashSet<String>()
            for (m in bnRun.findAll(data.bengaliAt(i))) {
                val tk = Normalizer.normalize(m.value, Normalizer.Form.NFC)
                if (!bnLetter.containsMatchIn(tk)) continue
                val o = b.getOrPut(tk) { WordEntry(tk, 0, 0, SxText.fb(tk)) }
                o.c++
                if (sb.add(tk)) o.v++
            }
        }
        val lists = HashMap<String, List<WordEntry>>()
        val totals = HashMap<String, Int>()
        val tie = Collator.getInstance(Locale.ENGLISH)
        for ((type, map) in listOf("ar" to a, "bn" to b)) {
            val all = map.values.toList()
            totals[type] = all.sumOf { it.c }
            lists[type + "freq"] = all.sortedWith(Comparator { x, y -> if (y.c != x.c) y.c - x.c else tie.compare(x.k, y.k) })
            val col = Collator.getInstance(Locale.forLanguageTag(type))
            lists[type + "alpha"] = all.sortedWith(Comparator { x, y -> col.compare(x.k, y.k) })
        }
        return Index(lists, totals)
    }

    /** Module state of the HTML (wType, wSort, LIM.w, LIM._wq, LIM._wk). One instance per page. */
    class Search {
        var type = "ar"
        var sort = "freq"
        private var lastQ: String? = null
        private var lastKey = ""
        private var limW = 0

        /** HTML SX.more("w"): LIM.w = (LIM.w || 150) + 150. */
        fun more() {
            limW = (if (limW != 0) limW else 150) + 150
        }

        private val HAS_BN = Regex("[\u0980-\u09FF]")
        private val HAS_AR = Regex("[\u0600-\u06FF]")

        /** HTML wordRows(q): [q] is the trimmed search text. Null = the list is not built yet. */
        fun view(q: String): WordsView? {
            val I = idx ?: return null
            if (q != lastQ) {
                lastQ = q
                if (HAS_BN.containsMatchIn(q)) type = "bn" else if (HAS_AR.containsMatchIn(q)) type = "ar"
            }
            val full = I.lists[type + sort] ?: return null
            val total = I.totals[type] ?: 0
            val fq = if (type == "ar") QuranText.normAr(q) else SxText.fb(q)
            val list = if (fq.isNotEmpty()) full.filter { it.k.indexOf(fq) >= 0 } else full
            val key = "w$type$sort$fq"
            if (key != lastKey) {
                lastKey = key
                limW = 0
            }
            val lim = if (limW != 0) limW else 150
            val summary = if (fq.isNotEmpty()) "মিলেছে " + Bn.digits(list.size) + "টি শব্দ"
            else "মোট " + Bn.digits(list.size) + "টি আলাদা শব্দ · " + Bn.digits(total) + " বার ব্যবহৃত"
            val rows = list.take(lim).mapIndexed { i, x ->
                WordRowUi(Bn.digits(i + 1), x.w, type == "ar", Bn.digits(x.c) + " বার · " + Bn.digits(x.v) + "টি আয়াতে")
            }
            val more = if (list.size > lim) "আরও দেখান (" + Bn.digits(list.size - lim) + "টি বাকি)" else null
            return WordsView(type, sort, summary, rows, more)
        }
    }
}

// ======================================================================
// SxTopics
// ======================================================================
/*
 * The topic cards ("এটা কি খুঁজছেন", topic headers with ayah rows) of the HTML smart search
 * (MODULE topic-search / window.TOPICSX, lines 19483-19800, and topicQ at 16656).
 *
 * Data: assets/topics.json, exported from the HTML by tools/export_topics.js (never hand-edit, regenerate):
 * ahkam (window.AHKAM), purpose (window.PURPOSE), fine (window.FINE), al (the AL aliases), map (MAP), qalias (QALIAS),
 * stop / suf / gen (STOP, SUF, GEN word lists, un-normalised: nz() is applied here like the HTML does).
 *
 * JS vs Kotlin: nz() keeps the HTML code points on purpose: after NFC the letters ড় / ঢ় / য় are base + nukta, and the
 * HTML regex matches that pair, so "ড়" becomes "র" (not "ড"). The pairs are written with \u escapes below.
 * The HTML returns an HTML string; here html() returns a list of [SxTopicItem] and [SxTopics.rows] turns it into screen rows.
 */

/** What the topic part of the result is made of (HTML `.tp-sug`, `.tp-h`, `.tp-sub`, ayah `.item`, `.tp-more`). */
sealed class SxTopicItem {
    /** `.tp-sug`: [label], then one button per name; [question] adds the trailing "?" the HTML puts after the buttons. */
    data class Sug(val label: String, val names: List<String>, val question: Boolean) : SxTopicItem()

    /** `.tp-h`: topic name + the small count text. */
    data class Head(val name: String, val small: String) : SxTopicItem()

    /** `.tp-sub` */
    data class Sub(val text: String) : SxTopicItem()

    /** ayah `.item`: [s] surah, [a] ayah, [note] the hand-written note (empty = show the translation). */
    data class Ayah(val s: Int, val a: Int, val note: String) : SxTopicItem()

    /** `.tp-more` (data-tmore = [key]); [left] ayahs are still hidden. */
    data class More(val key: String, val left: Int) : SxTopicItem()
}

object SxTopics {
    private const val ASSET = "topics.json"
    private const val WCAP = 40

    /** HTML `{ s, a, note, k }`: k 0 = hand picked, 1 = strong auto tag, 2 = weak auto tag. */
    class Pick(val s: Int, val a: Int, val note: String, val k: Int)

    /** HTML topic object `t`. */
    class Topic(val key: String, val name: String, val nn: String) {
        val nm = ArrayList<String>()
        val al = ArrayList<String>()
        val cur = ArrayList<Pick>()
        val st = ArrayList<Pick>()
        val wk = ArrayList<Pick>()
        val seen = HashSet<String>()
        val wd = HashSet<String>()
        val nw = HashSet<String>()
        var page = false
        var all: List<Pick> = emptyList()
        val isFine get() = key[0] == 'f'
    }

    // ---- nz (HTML nz0) ----
    private val NZ_REPLACE = Regex("[\u200c\u200d]|\u09A1\u09BC|\u09A2\u09BC|\u09AF\u09BC|[\u0981\u0983\u09BC]|[\u09C0\u0988\u09C2\u098A\u09A3\u09CE]")
    private val NZ_BA = Regex("([^\u09B8])\u09CD\u09AC")
    private val NZ_JJ = Regex("\u099C\u09CD\u099C")
    private val NZ_TT = Regex("\u09A4\u09CD\u09A4")
    private val NZ_OTHER = Regex("[^\u0980-\u09ffa-z0-9]+")

    private fun nzMap(m: String): String = when (m) {
        "\u09A1\u09BC" -> "\u09B0"
        "\u09A2\u09BC" -> "\u09A2"
        "\u09AF\u09BC" -> "\u09AF"
        "\u09C0" -> "\u09BF"
        "\u0988" -> "\u0987"
        "\u09C2" -> "\u09C1"
        "\u098A" -> "\u0989"
        "\u09A3" -> "\u09A8"
        "\u09CE" -> "\u09A4"
        else -> "" // \u200c \u200d \u0981 \u0983 \u09BC
    }

    fun nz(t: String): String {
        var s = Normalizer.normalize(t, Normalizer.Form.NFC).lowercase()
        s = NZ_REPLACE.replace(s) { nzMap(it.value) }
        s = NZ_BA.replace(s, "$1")
        s = NZ_JJ.replace(s, "\u099C")
        s = NZ_TT.replace(s, "\u09A4")
        s = NZ_OTHER.replace(s, " ")
        return s.trim()
    }

    // ---- loaded data ----
    private class Loaded(
        val top: List<Topic>,
        val stop: Set<String>,
        val suf: List<String>,
        val gen: List<String>,
        val df: HashMap<String, Int>,
        val map: Map<String, String>,
        val qalias: Map<String, String>,
    )

    @Volatile
    private var loaded: Loaded? = null

    /** True once the topics are built (HTML `TOP`); until then the topic cards are skipped. */
    fun ready(): Boolean = loaded != null

    /** Reads topics.json and builds the topic list (HTML build()) on the IO dispatcher; later calls return at once. */
    suspend fun load(c: Context) {
        if (loaded != null) return
        withContext(Dispatchers.IO) { loadBlocking(c) }
    }

    @Synchronized
    fun loadBlocking(c: Context) {
        if (loaded != null) return
        val text = c.applicationContext.assets.open(ASSET).use { it.readBytes().toString(Charsets.UTF_8) }
        loaded = buildFrom(JSONObject(text))
    }

    private fun strings(a: JSONArray): List<String> = List(a.length()) { a.getString(it) }

    private fun strMap(o: JSONObject): Map<String, String> {
        val m = HashMap<String, String>()
        val ks = o.keys()
        while (ks.hasNext()) { val k = ks.next(); m[k] = o.getString(k) }
        return m
    }

    private fun isP(key: String) = key.length > 1 && key[0] == 'p' && key.substring(1).all { it in '0'..'9' }

    /** HTML build(). */
    private fun buildFrom(j: JSONObject): Loaded {
        val stopList = j.getString("stop").split(",").map { nz(it) }
        val sufList = strings(j.getJSONArray("suf")).map { nz(it) }
        val genList = strings(j.getJSONArray("gen")).map { nz(it) }
        val al = strMap(j.getJSONObject("al"))
        val map = strMap(j.getJSONObject("map"))
        val qalias = strMap(j.getJSONObject("qalias"))
        val stop = stopList.toSet()

        fun strip(w: String): String {
            for (f in sufList) if (w.length - f.length >= 2 && w.endsWith(f)) return w.substring(0, w.length - f.length)
            return w
        }

        fun addw(t: Topic, x: String) {
            for (w in nz(x).split(" ")) {
                if (w.length < 3 || w in stop || w in genList) continue
                t.wd += w
                val s = strip(w)
                if (s.length >= 3) t.wd += s
            }
        }

        val list = ArrayList<Topic>()
        val by = HashMap<String, Topic>()

        fun mk(key: String, name: String, alias: String?): Topic {
            val nn = nz(name)
            val t = Topic(key, name, " $nn")
            t.nm += nn.replace(" ", "")
            for (w in nn.split(" ")) if (w.length >= 3) {
                t.nw += w
                val s = strip(w)
                if (s.length >= 3) t.nw += s
            }
            for (x in listOf(name) + (alias ?: "").split(",")) {
                val n = nz(x).replace(" ", "")
                if (key[0] == 'f' && n in genList) continue
                addw(t, x)
                if (n.isNotEmpty() && n !in t.al) t.al += n
            }
            by[key] = t
            list += t
            return t
        }

        // AHKAM (the HTML converts `v` to `items` in a small block above the module)
        val ahkam = j.getJSONArray("ahkam")
        val itemRe = Regex("^(\\d+):(\\d+)(?:-(\\d+))?\\|(.*)$")
        for (ix in 0 until ahkam.length()) {
            val a = ahkam.getJSONObject(ix)
            val id = a.getString("id")
            val name = a.getString("name")
            val t = mk(id, name, al[id])
            t.page = true
            for (p in name.split(Regex("[-_ ]+"))) {
                val n = nz(p).replace(" ", "")
                if (n.length >= 3 && n !in t.al) t.al += n
            }
            val v = a.getJSONArray("v")
            for (vi in 0 until v.length()) {
                val m = itemRe.find(v.getString(vi)) ?: continue
                val s = m.groupValues[1].toInt()
                val a0 = m.groupValues[2].toInt()
                val b0 = if (m.groups[3] != null) m.groupValues[3].toInt() else a0
                val note = m.groupValues[4]
                for (i in a0..b0) {
                    val k = "$s:$i"
                    if (!t.seen.add(k)) continue
                    t.cur += Pick(s, i, if (i == a0) note else "", 0)
                }
            }
        }

        // PURPOSE
        val purpose = j.optJSONObject("purpose")
        if (purpose != null) {
            val pn = strings(purpose.getJSONArray("n"))
            pn.forEachIndexed { idx, nm ->
                val tg = map[nm]?.let { by[it] }
                if (tg != null) {
                    val x = nz(nm).replace(" ", "")
                    if (x !in tg.al) tg.al += x
                    tg.nm += x
                } else mk("p$idx", nm.replace("_", " "), al[nm])
            }
            val pd = purpose.getJSONArray("d")
            for (si in 0 until pd.length()) {
                val es = pd.getString(si).split("|")
                for (ai in es.indices) {
                    val e = es[ai]
                    if (e.isEmpty()) continue
                    for (tok in e.split(",")) {
                        val weak = tok.endsWith("w")
                        val idx = tok.takeWhile { it in '0'..'9' }.toIntOrNull() ?: continue
                        val nm = pn.getOrNull(idx)
                        val mp = if (nm != null) map[nm] else null
                        val t = (if (mp != null) by[mp] else by["p$idx"]) ?: continue
                        val k = "${si + 1}:${ai + 1}"
                        if (!t.seen.add(k)) continue
                        (if (weak) t.wk else t.st).add(Pick(si + 1, ai + 1, "", if (weak) 2 else 1))
                    }
                }
            }
        }

        // FINE
        val fine = j.optJSONObject("fine")
        if (fine != null) {
            val fn = strings(fine.getJSONArray("n"))
            val fal = fine.getJSONObject("al")
            fn.forEachIndexed { i, nm -> mk("f$i", nm.replace("_", " "), if (fal.has(nm)) fal.getString(nm) else null) }
            val fd = fine.getJSONObject("d")
            val keys = ArrayList<String>()
            val ki = fd.keys()
            while (ki.hasNext()) keys += ki.next()
            keys.sortBy { it.toInt() } // JS lists integer keys in ascending order
            for (sn in keys) {
                val es = fd.getString(sn).split("|")
                for (ai in es.indices) {
                    val e = es[ai]
                    if (e.isEmpty()) continue
                    for (x in e.split(",")) {
                        val t = by["f$x"] ?: continue
                        val k = "$sn:${ai + 1}"
                        if (!t.seen.add(k)) continue
                        t.st += Pick(sn.toInt(), ai + 1, "", 1)
                    }
                }
            }
        }

        val df = HashMap<String, Int>()
        for (t in list) {
            t.all = t.cur + t.st + t.wk
            for (w in t.wd) df[w] = (df[w] ?: 0) + 1
        }
        return Loaded(list, stop, sufList, genList, df, map, qalias)
    }

    // ---- small helpers of the module ----
    private fun strip(L: Loaded, w: String): String {
        for (f in L.suf) if (w.length - f.length >= 2 && w.endsWith(f)) return w.substring(0, w.length - f.length)
        return w
    }

    /** HTML sw(): য <-> জ at the start of a word. */
    private fun sw(w: String): String {
        if (w.isEmpty()) return w
        val c = w[0]
        return if (c == '\u09AF') "\u099C" + w.substring(1) else if (c == '\u099C') "\u09AF" + w.substring(1) else w
    }

    /** HTML d1(): the two words are at most one edit apart. */
    private fun d1(a: String, b: String): Boolean {
        if (Math.abs(a.length - b.length) > 1) return false
        var i = 0
        var j = 0
        var e = 0
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) { i++; j++; continue }
            if (++e > 1) return false
            if (a.length > b.length) i++ else if (a.length < b.length) j++ else { i++; j++ }
        }
        return e + (a.length - i) + (b.length - j) <= 1
    }

    /** HTML sub(): q is a subsequence of k. */
    private fun sub(q: String, k: String): Boolean {
        var i = 0
        var j = 0
        while (i < q.length && j < k.length) { if (q[i] == k[j]) i++; j++ }
        return i == q.length
    }

    /** HTML sc(): how well the query word q matches the alias k (0 = no match). */
    private fun sc(q: String, k: String): Int {
        if (q == k) return 100
        if (q.length >= 2 && k.startsWith(q) && (q.length >= 4 || q.length.toDouble() / k.length >= 0.7)) return 85 - Math.min(20, k.length - q.length)
        if (k.length >= 3 && q.startsWith(k)) return 75
        if (q.length >= 3 && k.length >= 3) {
            if (d1(q, k)) return 70
            if (q.length >= 4 && q[0] == k[0]) {
                if (k.length > q.length && k.length - q.length <= 3 && d1(q, k.substring(0, q.length))) return 62
                if (sub(q, k) && q.length.toDouble() / k.length >= 0.6) return 58
            }
        }
        return 0
    }

    private val SPACES = Regex("${SxText.WS}+")
    private val ONLY_DIGITS_SPACES = Regex("^[0-9 ]+$")
    private val TOPIC_DROP = Regex("^(ইতিহাস|ঘটনা|কাহিনী|কাহিনি|জীবনী|গল্প|নবী|নবি|নবির|নবীর|নবীদের|নবিদের)$")
    private val SFX = listOf("ের", "কে", "র", "এর")

    /** HTML topicQ(q): drop story words from a long query when 1-2 real words are left. */
    fun topicQ(q: String): String {
        val w = SPACES.split(SxSearch.jsTrim(q))
        if (w.size <= 2) return q
        val k = w.filter { !TOPIC_DROP.matches(it) }
        return if (k.isNotEmpty() && k.size <= 2) k.joinToString(" ") else q
    }

    /** True if the topic cards are allowed for this query (HTML quranRows: at most 2 words, no digits). */
    fun allowed(rq: String, tq: String): Boolean =
        SPACES.split(SxSearch.jsTrim(tq)).size <= 2 && !Regex("[0-9\u09E6-\u09EF]").containsMatchIn(rq)

    private class Res(val t: Topic, var v: Int, val j: Boolean, val forced: Boolean = false)

    /** One instance per page: keeps the HTML `LIM` (how many ayahs each topic shows) and `lastQ`. */
    class Search {
        private var lim = HashMap<String, Int>()
        private var lastQ = ""

        /** HTML click on `.tp-more`: LIM[key] = (LIM[key] || 20) + 20. */
        fun more(key: String) {
            lim[key] = (lim[key] ?: 20) + 20
        }

        /** HTML html(raw). Empty list = the HTML returned "". */
        fun html(rawIn: String): List<SxTopicItem> {
            val L = loaded ?: return emptyList()
            val raw = SPACES.split(SxSearch.jsTrim(rawIn)).joinToString(" ") { w ->
                var out = w
                val direct = L.qalias[w]
                if (direct != null) out = direct
                else {
                    for (sf in SFX) {
                        if (w.length > sf.length + 2 && w.endsWith(sf)) {
                            val base = L.qalias[w.substring(0, w.length - sf.length)]
                            if (base != null) { out = base + sf; break }
                        }
                    }
                }
                out
            }
            val q = nz(raw)
            if (q.isEmpty() || q.length < 2 || ONLY_DIGITS_SPACES.matches(q)) return emptyList()
            val toks = q.split(" ").filter { it.isNotEmpty() && it !in L.stop }
            if (toks.isEmpty()) return emptyList()
            val T = L.top
            val gen = L.gen

            // only general words (শাস্তি, ভয় ...): ask for something more specific
            if (toks.all { w -> w in gen || strip(L, w) in gen }) {
                val gw = toks.flatMap { w -> listOf(w, strip(L, w)) }
                val gs = ArrayList<Topic>()
                val gf = ArrayList<Topic>()
                for (t in T) {
                    if (!gw.any { c -> c.length >= 3 && t.nn.indexOf(" $c") >= 0 }) continue
                    (if (t.isFine) gf else gs) += t
                }
                val gf2 = gf.sortedByDescending { it.all.size }
                val shown = (gs + gf2.take(6)).take(8)
                if (shown.isEmpty()) return emptyList()
                return listOf(SxTopicItem.Sug("আরও নির্দিষ্ট করে লিখুন:", shown.map { it.name }, false))
            }

            if (q != lastQ) { lim = HashMap(); lastQ = q }

            val qj = q.replace(" ", "")
            val cands = ArrayList<String>()
            for (w in toks) {
                cands += w
                for (f in L.suf) if (w.length - f.length >= 2 && w.endsWith(f)) {
                    val s2 = w.substring(0, w.length - f.length)
                    if (s2 !in cands) cands += s2
                }
            }
            if (toks.size > 1) cands += toks.joinToString("")
            cands += qj
            for (c in cands.toList()) { val v = sw(c); if (v != c && v !in cands) cands += v }

            var res: List<Res> = ArrayList()
            val resM = ArrayList<Res>()
            val jn = if (toks.size > 1) toks.joinToString("") else ""
            var jhit = false
            for (t in T) {
                var best = 0
                for (c in cands) {
                    if (c.length < 2) continue
                    val th = if (c.length <= 3) 75 else 58
                    for (k in t.al) {
                        var v = sc(c, k)
                        if (v > 97 && t.isFine && k != t.nm[0]) v = 97
                        if (v >= th && v > best) best = v
                    }
                }
                val ex = t.isFine && qj in t.nm
                if (qj in t.nm) best = 101
                var wv = 0
                if (toks.all { w -> w in t.nw || strip(L, w) in t.nw || sw(w) in t.nw || sw(strip(L, w)) in t.nw }) wv = 99
                else if (toks.all { w ->
                        val s = strip(L, w)
                        val w2 = sw(w)
                        val s2 = sw(s)
                        (w in t.wd || s in t.wd || w2 in t.wd || s2 in t.wd) &&
                            (toks.size > 1 || maxOf(L.df[w] ?: 0, L.df[s] ?: 0, L.df[w2] ?: 0, L.df[s2] ?: 0) <= WCAP)
                    }) wv = 96
                if (wv > best) best = wv
                val jx = ex || (jn.isNotEmpty() && (jn in t.al || jn in t.nm))
                if (jx) { jhit = true; best = 101 }
                if (best != 0) resM += Res(t, best, jx)
            }
            res = resM
            if (jhit) res = res.filter { it.j }
            val rel = ArrayList<Topic>()
            if (!jhit && res.any { it.t.page && it.v >= 100 }) {
                for (r in res) if (r.t.isFine && r.v >= 99) rel += r.t
                res = res.filter { it.t.page }
            }
            // broad category (p*) matched by name -> show the specific topics whose name contains the word instead
            var hasFin = false
            var fz = ""
            if (res.any { isP(it.t.key) }) {
                val fin = ArrayList<Res>()
                val fc = ArrayList(cands)
                var maxP = 0
                for (r in res) if (isP(r.t.key) && r.v > maxP) maxP = r.v
                val fDirect = res.any { it.t.isFine && it.v >= 99 }
                if (!fDirect) for (r in res) {
                    if (isP(r.t.key) && r.v < 99 && r.v == maxP) {
                        if (fz.isEmpty()) fz = r.t.name
                        for (w in r.t.nn.trim().split(" ")) if (w.length >= 3 && w !in fc) fc += w
                    }
                }
                for (t in T) {
                    if (!t.isFine) continue
                    if (fc.any { c -> c.length >= 3 && t.nn.indexOf(" $c") >= 0 }) fin += Res(t, 100, false, true)
                }
                if (fin.isNotEmpty()) {
                    hasFin = true
                    res = res.filter { !isP(it.t.key) && !it.t.isFine } + fin
                }
            }
            var nfBest = 0
            for (r in res) if (!r.t.isFine && r.v > nfBest) nfBest = r.v
            if (nfBest != 0) {
                res = res.filter { it.forced || !it.t.isFine || it.v > nfBest || it.t.all.size >= 5 || it.t.name.split(" ").size <= 3 }
            }
            if (res.isEmpty()) return emptyList()
            res = res.sortedWith(Comparator { a, b -> if (b.v != a.v) b.v - a.v else b.t.all.size - a.t.all.size })
            val top = res[0].v
            val minV = if (top >= 100) 99 else if (top >= 99) top - 20 else top - 8
            val okr = res.filter { it.v >= minV }
            val shown = okr.take(if (hasFin) 12 else 6)
            val out = ArrayList<SxTopicItem>()
            val sg = shown.filter { !it.t.isFine }
            if (fz.isNotEmpty() && top >= 99) out += SxTopicItem.Sug("এটা কি খুঁজছেন:", listOf(fz), true)
            if (top < 99) out += SxTopicItem.Sug("এটা কি খুঁজছেন:", (if (sg.isNotEmpty()) sg else shown).map { it.t.name }, true)
            if (top < 70) return out
            var relh: SxTopicItem? = null
            if (rel.isNotEmpty()) {
                val rs = rel.sortedByDescending { it.all.size }
                relh = SxTopicItem.Sug("সংশ্লিষ্ট টপিক:", rs.take(8).map { it.name }, false)
            }
            for (r in shown) {
                val t = r.t
                val n = t.all.size
                val limit = lim[t.key] ?: (if (shown.size > 3) 3 else 20)
                var wkShown = false
                val small = if (t.cur.isNotEmpty())
                    Bn.digits(t.cur.size) + "টি বাছাই" + (if (n > t.cur.size) " + " + Bn.digits(n - t.cur.size) + "টি স্বয়ংক্রিয়" else "")
                else Bn.digits(n) + "টি আয়াত"
                out += SxTopicItem.Head(t.name, small)
                for (p in t.all.take(limit)) {
                    if (p.k == 2 && !wkShown) { wkShown = true; out += SxTopicItem.Sub("সম্ভাব্য সম্পর্কিত আয়াত (স্বয়ংক্রিয় বাছাই)") }
                    out += SxTopicItem.Ayah(p.s, p.a, p.note)
                }
                if (n > limit) out += SxTopicItem.More(t.key, n - limit)
                if (relh != null && t.page) { out += relh; relh = null }
            }
            if (okr.size > shown.size && top >= 70) {
                out += SxTopicItem.Sug("আরও টপিক:", okr.subList(shown.size, Math.min(okr.size, shown.size + 10)).map { it.t.name }, false)
            }
            if (relh != null) out += relh
            return out
        }
    }

    private val NOT_WS = "[^" + SxText.WS.substring(1, SxText.WS.length - 1) + "]"
    private val CUT_TAIL = Regex("${SxText.WS}+$NOT_WS*\\z")

    /** HTML row(it): the text is the note, else the translation, cut at 118 letters (at a word end) when over 120. */
    private fun rowText(m: SxTopicItem.Ayah, data: QuranData.Data): String {
        var txt = if (m.note.isNotEmpty()) m.note else data.bengali(m.s, m.a)
        if (txt.length > 120) txt = CUT_TAIL.replace(txt.substring(0, 118), "") + "…"
        return txt
    }

    /** Turns the topic items into screen rows (the ayah row is the same `.item` with a number circle as everywhere). */
    fun rows(items: List<SxTopicItem>, data: QuranData.Data): List<SxRow> = items.map { m ->
        when (m) {
            is SxTopicItem.Sug -> SxRow.TopicSug(m.label, m.names, m.question)
            is SxTopicItem.Head -> SxRow.TopicHead(m.name, m.small)
            is SxTopicItem.Sub -> SxRow.TopicSub(m.text)
            is SxTopicItem.Ayah -> SxRow.Item(
                QuranRow(
                    Bn.digits(m.s), QuranIndex.BN[m.s - 1] + " · আয়াত " + Bn.digits(m.a),
                    rowText(m, data), null, m.s, m.a,
                ),
            )
            is SxTopicItem.More -> SxRow.TopicMore(m.key, "আরও দেখুন (" + Bn.digits(m.left) + ")")
        }
    }
}

// ======================================================================
// ReaderState
// ======================================================================
/** HTML `reader = { s, a }`. [token] grows on every openSurah / prev / next (= a new renderReader of the HTML). */
data class ReaderTarget(
    val s: Int = 1,
    val a: Int = 1,
    val token: Int = 0,
    /** The back button says "← সার্চে ফিরুন" (the surah was opened from a search). */
    val fromSearch: Boolean = false,
    /** Opened from the Bookmarks page (HTML `bmBack`): the back button says "← বুকমার্কে ফিরুন" and returns there. */
    val fromBookmarks: Boolean = false,
)

/** The tafsir boxes of the shown surah: which are open, and the text once it is loaded. */
data class TafsirState(
    val open: Set<Int> = emptySet(),
    val text: List<String>? = null,
    val failed: Boolean = false,
)

data class ReaderAyah(val n: Int, val num: String, val arabic: String, val bengali: String)

/** Everything #quranread shows (HTML renderReader + ayahRow). */
data class ReaderUiState(
    val s: Int,
    /** The ayah to scroll to when the page is rendered (HTML scrollIntoView, only if > 1). */
    val target: Int,
    val token: Int,
    val fromSearch: Boolean,
    val fromBookmarks: Boolean = false,
    val arabicName: String,
    val title: String,
    val meta: String,
    val bismillah: Boolean,
    val hasPrev: Boolean,
    val hasNext: Boolean,
    /** Empty until the Quran text is loaded. */
    val ayahs: List<ReaderAyah>,
    val bookmarked: Set<Int>,
    /** The "last read" ayah if it is in this surah. */
    val marked: Int?,
    val tafsir: TafsirState,
)

object Reader {
    /** The ayah rows of one surah (rebuilt only when the surah changes). */
    fun ayahs(s: Int, data: QuranData.Data): List<ReaderAyah> =
        (1..QuranIndex.AYAHS[s - 1]).map { ReaderAyah(it, Bn.digits(it), data.arabic(s, it), data.bengali(s, it)) }

    fun build(t: ReaderTarget, ayahs: List<ReaderAyah>, bm: List<Bookmark>, last: LastRead?, tafsir: TafsirState) = ReaderUiState(
        s = t.s,
        target = t.a,
        token = t.token,
        fromSearch = t.fromSearch,
        fromBookmarks = t.fromBookmarks,
        arabicName = "سُورَةُ " + QuranIndex.AR[t.s - 1],
        title = "সূরা " + QuranIndex.BN[t.s - 1],
        meta = (if (t.s in QuranIndex.MADANI) "মাদানী" else "মক্কী") + " · " + Bn.digits(QuranIndex.AYAHS[t.s - 1]) + " আয়াত",
        bismillah = t.s != 1 && t.s != 9,
        hasPrev = t.s > 1,
        hasNext = t.s < 114,
        ayahs = ayahs,
        bookmarked = bm.filter { it.type == "ayah" && it.s == t.s }.map { it.a }.toSet(),
        marked = last?.takeIf { it.s == t.s }?.a,
        tafsir = tafsir,
    )

    /** The Home "last read" card (HTML paintLast), with the Bengali surah name and digits. */
    fun lastReadLabel(last: LastRead?): String =
        if (last == null) "পড়া শুরু করুন · আল-ফাতিহা"
        else "সূরা " + QuranIndex.BN[last.s - 1] + " · আয়াত " + Bn.digits(last.a)
}

// ======================================================================
// QuranViewModel
// ======================================================================
/** HTML `qBack = { tab, q, y }`: the search the person left to open a surah, so coming back can restore it. */
data class SearchBack(val tab: QuranTab, val query: String, val y: Int)

/**
 * Logic of #quran and #quranread (HTML `qTab`, the search input, `quranRows`, `homeQ`, `openSurah`, `renderReader`).
 * Activity scope (created in AppNav): the pill and the search text stay while the person moves between pages, like the HTML.
 */
class QuranViewModel(private val app: Application) : AndroidViewModel(app) {
    private val tab = MutableStateFlow(QuranTab.Surah)
    /** What is in the search box right now (every keystroke). The box itself follows this value, never the delayed one. */
    private val query = MutableStateFlow("")

    /** The text the search actually runs on: [query] after the 120 ms pause of the HTML (`qSearchT`), or at once (see [applyNow]). */
    private val applied = MutableStateFlow("")
    private var applyJob: Job? = null

    /** The search box text, for the box to follow when it is changed from outside (restore, tapped word, tapped suggestion). */
    val input: StateFlow<String> = query
    private val bookmarks = BookmarkStore.flow(app)

    private val sx = SxSearch()
    private val topics = SxTopics.Search()
    private val words = SxWords.Search()
    private val moreTick = MutableStateFlow(0)
    private val ready = MutableStateFlow(false)

    /** Surah pill with a text = HTML SX.run (smart search); everything else = the plain lists. */
    private fun compute(t: QuranTab, q: String, b: List<Bookmark>): QuranUiState {
        if (t == QuranTab.Word) return QuranUiState(t, q, words = words.view(SxSearch.jsTrim(q))) // HTML SX.words(value.trim())
        if (t == QuranTab.Surah && q.trim().isNotEmpty()) {
            val idx = SxIndex.cached()
            val data = QuranData.cached()
            if (idx == null || data == null) return QuranUiState(t, q, emptyList(), null, emptyList()) // index still loading
            val env = SxEnv(idx, b, LastReadStore.read(app))
            val rq = SxSynonyms.en(q) // HTML quranRows: rq = SX.en(input)
            val tq = SxTopics.topicQ(rq)
            var items = sx.run(rq, env)
            var topicRows: List<SxRow> = emptyList()
            // HTML: topic cards only for 1-2 words without digits, and not when the result starts with a para (পারা) block
            val startsPara = (items.firstOrNull() as? SxItem.Head)?.title?.startsWith("পারা") == true
            if (SxTopics.ready() && SxTopics.allowed(rq, tq) && !startsPara) {
                val tx = topics.html(tq)
                if (tx.isNotEmpty()) {
                    topicRows = SxTopics.rows(tx, data)
                    items = sx.run(rq, env, noPart = true) // HTML SX.run(rq, true)
                }
            }
            val rows = topicRows + SxRows.build(items, data)
            return QuranUiState(t, q, emptyList(), if (rows.isEmpty()) QuranEmpty.NoMatch else null, rows)
        }
        return QuranList.build(t, q, b)
    }

    val state: StateFlow<QuranUiState> = combine(tab, applied, bookmarks, moreTick, ready) { t, q, b, _, _ -> compute(t, q, b) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, compute(tab.value, applied.value, bookmarks.value))

    /** HTML click on `.pill-more` (SX.more + quranRows). */
    fun more(type: String) {
        sx.more(type)
        moreTick.value++
    }

    /** HTML click on `[data-wtype]` (SX.setW(type, null)). */
    fun setWordType(type: String) {
        words.type = type
        moreTick.value++
    }

    /** HTML click on `[data-wsort]` (SX.setW(null, sort)). */
    fun setWordSort(sort: String) {
        words.sort = sort
        moreTick.value++
    }

    /** HTML click on the words `.pill-more` (SX.more("w")). */
    fun wordsMore() {
        words.more()
        moreTick.value++
    }

    /** HTML click on `[data-wk]`: the word goes into the search box and the Surah pill is shown. */
    fun pickWord(word: String) {
        tab.value = QuranTab.Surah
        applyNow(word)
    }

    /** HTML click on `.tp-more` (LIM + quranRows). */
    fun topicMore(key: String) {
        topics.more(key)
        moreTick.value++
    }

    /** HTML click on a `.tp-sug` button: the input gets the topic name and the search runs again (the pill stays). */
    fun suggest(name: String) { applyNow(name) }

    /** HTML `qBack`: set by [open] when a search was active; used up the next time the Quran page shows. */
    private var back: SearchBack? = null

    /** The scroll position of the Quran page list (px), reported by the screen. */
    private var listY = 0

    private val _listScroll = MutableStateFlow<Int?>(null)

    /** Where the Quran page must scroll after coming back from the reader (HTML `window.scrollTo(qBack.y)`, else top). */
    val listScroll: StateFlow<Int?> = _listScroll

    private val target = MutableStateFlow(ReaderTarget())
    private val tafsir = MutableStateFlow(TafsirState())
    private val text = MutableStateFlow<QuranData.Data?>(null)
    private val last = LastReadStore.flow(app)
    private var tafsirJob: Job? = null

    /** The token of the render the reader page has already scrolled for. */
    private var scrolledToken = -1

    private var route: String? = null

    /** The rows of the shown surah, built once per surah (bookmark / tafsir taps reuse them). */
    private var rowsCache: Pair<Int, List<ReaderAyah>>? = null

    private fun rowsOf(s: Int, d: QuranData.Data?): List<ReaderAyah> {
        if (d == null) return emptyList()
        rowsCache?.let { if (it.first == s) return it.second }
        return Reader.ayahs(s, d).also { rowsCache = s to it }
    }

    val reader: StateFlow<ReaderUiState> = combine(target, text, bookmarks, last, tafsir) { t, d, b, l, tf ->
        Reader.build(t, rowsOf(t.s, d), b, l, tf)
    }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Reader.build(target.value, emptyList(), bookmarks.value, last.value, tafsir.value))

    /** HTML paintLast(): the text of the Home "last read" card. */
    val lastReadLabel: StateFlow<String> = last.map { Reader.lastReadLabel(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Reader.lastReadLabel(last.value))

    private var focusPending = false

    init {
        // Build the search index in the background so the smart search finds it ready.
        viewModelScope.launch {
            runCatching { SxIndex.load(app); ready.value = true }.onFailure { android.util.Log.e("QuranSearch", "search index failed", it) }
        }
    }

    init {
        // The topic cards (HTML TOPICSX build(), run when idle there) are built in the background too; redraw when ready.
        viewModelScope.launch {
            runCatching { SxTopics.load(app); moreTick.value++ }.onFailure { android.util.Log.e("QuranSearch", "topics failed", it) }
        }
    }

    init {
        // The word list (HTML words(), built on first use there) is built in the background; redraw when it is ready.
        viewModelScope.launch {
            runCatching { SxWords.load(QuranData.load(app)); moreTick.value++ }.onFailure { android.util.Log.e("QuranSearch", "words failed", it) }
        }
    }

    init {
        // The reader needs the Quran text.
        viewModelScope.launch {
            runCatching { text.value = QuranData.load(app) }.onFailure { android.util.Log.e("QuranReader", "Quran text failed", it) }
        }
    }

    /** HTML click on a pill: quranRows() runs on the text that is in the box right now (no waiting for the 120 ms pause). */
    fun setTab(t: QuranTab) {
        applyJob?.cancel()
        applied.value = query.value
        tab.value = t
    }

    /**
     * HTML `input` handler of #surahSearch: an empty box searches at once, a text waits 120 ms after the last keystroke
     * (the fuzzy search over the whole vocabulary then runs once per pause instead of once per key).
     */
    fun setQuery(q: String) {
        query.value = q
        applyJob?.cancel()
        if (q.trim().isEmpty()) {
            applied.value = q
        } else {
            applyJob = viewModelScope.launch {
                delay(120)
                applied.value = q
            }
        }
    }

    /** The search box is set from code (HTML `input.value = ...; quranRows()`): search at once. */
    private fun applyNow(q: String) {
        applyJob?.cancel()
        query.value = q
        applied.value = q
    }

    /** HTML list click -> openSurah(s, a): remember the search, clear the input, render the reader at (s, a). */
    fun open(s: Int, a: Int) {
        back = if (query.value.trim().isNotEmpty()) SearchBack(tab.value, query.value, listY) else null
        applyNow("")
        render(s, a, fromSearch = back != null)
    }

    /** HTML Bookmarks list click: qBack = null; openSurah(s, a); bmBack = true. */
    fun openFromBookmark(s: Int, a: Int) {
        back = null
        applyNow("")
        render(s, a, fromSearch = false, fromBookmarks = true)
    }

    /** HTML click on the Home "last read" card: openSurah(last.s, last.a); 1:1 when nothing is marked yet. */
    fun openLast() {
        val l = last.value
        back = null
        applyNow("")
        render(l?.s ?: 1, l?.a ?: 1, fromSearch = false)
    }

    /** HTML `[data-nav="prev" / "next"]`: the neighbouring surah from its first ayah. */
    fun step(delta: Int) {
        val t = target.value.s + delta
        if (t in 1..114) render(t, 1, target.value.fromSearch, target.value.fromBookmarks)
    }

    private fun render(s: Int, a: Int, fromSearch: Boolean, fromBookmarks: Boolean = false) {
        if (!BookmarkStore.okRef(s, a)) return
        tafsirJob?.cancel()
        tafsirJob = null
        tafsir.value = TafsirState() // a new render starts with every tafsir box closed
        target.value = ReaderTarget(s, a, target.value.token + 1, fromSearch, fromBookmarks)
    }

    /** True once per render: the reader page then scrolls to the target ayah (or to the top). */
    fun consumeReaderScroll(token: Int): Boolean = (token != scrolledToken).also { scrolledToken = token }

    /** HTML bmToggle from the reader. Returns true if the ayah is saved now. */
    fun toggleBookmark(a: Int): Boolean = BookmarkStore.toggleAyah(app, target.value.s, a)

    /** HTML `[data-mark]`: this ayah is the "last read" one. */
    fun markLast(a: Int) {
        LastReadStore.write(app, target.value.s, a)
        moreTick.value++ // the smart search answers "last read" from the same value
    }

    /** HTML tfToggle(): open / close the tafsir box of ayah [a]; the surah's text is loaded on the first opening. */
    fun toggleTafsir(a: Int) {
        val t = tafsir.value
        if (a in t.open) {
            tafsir.value = t.copy(open = t.open - a)
            return
        }
        tafsir.value = t.copy(open = t.open + a, failed = false)
        if (t.text != null || tafsirJob?.isActive == true) return
        val s = target.value.s
        tafsirJob = viewModelScope.launch {
            try {
                val list = TafsirData.load(app, s)
                if (target.value.s == s) tafsir.value = tafsir.value.copy(text = list, failed = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("QuranReader", "tafsir $s failed", e)
                if (target.value.s == s) tafsir.value = tafsir.value.copy(failed = true)
            }
        }
    }

    /**
     * The HTML page hooks, called by AppNav with every page that shows:
     * leaving the reader puts "সব সূরা" back on its button (`~quranread`); showing the Quran page right after the reader
     * restores the search and its scroll position, any other way of showing it forgets them (`hooks.quran`).
     */
    fun onRoute(newRoute: String) {
        val prev = route
        if (newRoute == prev) return
        route = newRoute
        if (prev == "quranread") target.value = target.value.copy(fromSearch = false)
        if (newRoute == "quran") {
            val fromReader = prev == "quranread"
            _listScroll.value = if (fromReader) back?.y ?: 0 else null
            if (fromReader) back?.let { tab.value = it.tab; applyNow(it.query) }
            back = null
        }
    }

    fun onListScrolled(y: Int) { listY = y }

    fun listScrollDone() { _listScroll.value = null }

    /** HTML homeQ(tab, q) (+ the focus the Home chips and card give the input): called from the Home search before opening. */
    fun startFromHome(tabKey: String, q: String, focus: Boolean) {
        tab.value = QuranTab.fromKey(tabKey)
        applyNow(q)
        focusPending = focus
    }

    /**
     * HTML voice-search runSearch(q): try each candidate on the Surah pill and keep the first that finds something
     * (no "no match" message); if none does, show the first candidate.
     */
    fun voiceSearch(cands: List<String>) {
        if (cands.isEmpty()) return
        for (c in cands) {
            startFromHome("surah", c, false)
            if (compute(QuranTab.Surah, c, bookmarks.value).empty == null) return
        }
        startFromHome("surah", cands[0], false)
    }

    /** True once if the page should put the cursor in the search box when it opens (HTML `setTimeout(focus, 80)`). */
    fun consumeFocus(): Boolean = focusPending.also { focusPending = false }
}
