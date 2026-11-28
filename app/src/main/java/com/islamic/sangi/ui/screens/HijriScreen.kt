package com.islamic.sangi.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R
import com.islamic.sangi.logic.HijriEvent
import com.islamic.sangi.logic.HijriUiState
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.FilterPill
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.SettingsList
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.FontArabic
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssLinearGradient
import com.islamic.sangi.ui.theme.cssText
import kotlin.math.hypot

/** What the page does (HTML `#hjCtl` buttons). */
class HijriActions(
    val onNavigate: (route: String) -> Unit = {},
    val onAdjust: (Int) -> Unit = {},
    val onMaghrib: () -> Unit = {},
)

/**
 * Section #hijri of the HTML: the green date card (gold 2px border), the note, four pills (day adjust and "new day at
 * Maghrib") and "Upcoming Islamic Days". The CSS numbers come from the stylesheet (.hj-hero, .hj-ev, .hj-left); they were not
 * measured in Chromium. The date card shows the shifted civil date, like the HTML (`t0` includes the adjustment).
 */
@Composable
fun HijriScreen(state: HijriUiState, actions: HijriActions) {
    val c = AppTheme.colors
    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_hijri),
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
                        .padding(top = 12.dp, bottom = 20.dp), // hero margin-top 12; section 12 + main 8 below the list
                ) {
                    Hero(state, Modifier.padding(horizontal = 8.dp))
                    Spacer(Modifier.height(12.dp)) // hero margin-bottom
                    Text(
                        stringResource(R.string.hj_note),
                        style = cssText(16.sp, 500, 1.6f), color = c.muted,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    Spacer(Modifier.height(12.dp)) // note margin-bottom 6 collapses into the pills' margin-top 12
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterPill(stringResource(R.string.hj_minus), state.adjust == -1) { actions.onAdjust(-1) }
                        FilterPill(stringResource(R.string.hj_default), state.adjust == 0) { actions.onAdjust(0) }
                        FilterPill(stringResource(R.string.hj_plus), state.adjust == 1) { actions.onAdjust(1) }
                        FilterPill(stringResource(R.string.hj_maghrib), state.afterMaghrib) { actions.onMaghrib() }
                    }
                    // h2: 22 / 600, margin 22 0 12 (the pills' 8 collapses into the 22)
                    Text(
                        stringResource(R.string.hj_upcoming),
                        style = cssText(22.sp, 600, 1.75f), color = c.ink,
                        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 22.dp, bottom = 12.dp),
                    )
                    SettingsList {
                        state.events.forEachIndexed { i, e -> EventRow(e, last = i == state.events.lastIndex) }
                    }
                }
            }
            BottomBar(selected = null) { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
    }
}

/** `.hj-hero`: centred, padding 22 16, radius 12, 2px #e9c65b border, the banner gradient; day 56 / 600 #ffe08a. */
@Composable
private fun Hero(s: HijriUiState, modifier: Modifier) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.xl)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .drawBehind {
                drawRect(cssLinearGradient(125f, listOf(c.gHi, c.gMid, c.gLo), listOf(0f, 0.6f, 1f)))
                val center = Offset(size.width * 0.88f, size.height * 0.15f)
                val radius = 0.3f * hypot(center.x, size.height - center.y)
                drawCircle(
                    Brush.radialGradient(0f to Color(0x2EFFFFFF), 1f to Color(0x00FFFFFF), center = center, radius = radius),
                    radius = radius, center = center,
                )
            }
            .border(2.dp, Color(0xFFE9C65B), shape)
            .padding(horizontal = 16.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(s.greg, style = cssText(16.sp, 400, 1.75f), color = Color(0xFFD6EEE0), textAlign = TextAlign.Center)
        Text(s.day, style = cssText(56.sp, 600, 1.1f), color = Color(0xFFFFE08A), textAlign = TextAlign.Center)
        Text(s.month, style = cssText(22.sp, 600, 1.75f), color = c.white, textAlign = TextAlign.Center)
        Text(
            s.arabic,
            style = cssText(24.sp, 400, 1.75f, FontArabic).copy(textDirection = TextDirection.Rtl),
            color = Color(0xFFE9F6EE), textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 2.dp).fillMaxWidth(),
        )
    }
}

/** `.item.hj-ev`: name (18) over the date (16, muted), and the mint "days left" box on the right (or "আজ"). */
@Composable
private fun EventRow(e: HijriEvent, last: Boolean) {
    val c = AppTheme.colors
    val rule = c.rule
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { 1f.toDp() }
    Row(
        Modifier
            .fillMaxWidth()
            .drawBehind { if (!last) drawRect(rule, Offset(0f, size.height - 1f), Size(size.width, 1f)) }
            .heightIn(min = 68.dp)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp + (if (last) 0.dp else px)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(e.name, style = cssText(18.sp, 500, 1.3f), color = c.ink)
            Text(e.date, style = cssText(16.sp, 500, 1.6f), color = c.muted)
        }
        Column(
            Modifier
                .clip(RoundedCornerShape(Radius.sm))
                .background(c.mint)
                .padding(horizontal = 11.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (e.days == 0) {
                Text(stringResource(R.string.hj_today), style = cssText(18.sp, 600, 1.3f), color = c.gT)
            } else {
                Text(e.daysText, style = cssText(18.sp, 600, 1.3f), color = c.gT)
                Text(stringResource(R.string.hj_days), style = cssText(14.sp, 500, 1.3f), color = c.gT)
            }
        }
    }
}
