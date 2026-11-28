package com.islamic.sangi.ui.screens

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.view.MotionEvent
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.islamic.sangi.R
import com.islamic.sangi.logic.LocationFinder
import com.islamic.sangi.logic.MosqueEvent
import com.islamic.sangi.logic.MosqueMap
import com.islamic.sangi.logic.MosqueRow
import com.islamic.sangi.logic.MosqueUiState
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BannerSurface
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.FilterPill
import com.islamic.sangi.ui.components.GoldSearchBar
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.SettingsList
import com.islamic.sangi.ui.components.ToastHost
import com.islamic.sangi.ui.components.rememberToastState
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssText
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** What the page does (HTML `#mosqueSearch`, `#mosqueChips`, `#mosqueNear`, `.mq-item`). */
class MosqueActions(
    val onNavigate: (route: String) -> Unit = {},
    val onInput: (String) -> Unit = {},
    val onSearch: () -> Unit = {},
    val onChip: (query: String, hasPermission: Boolean) -> Unit = { _, _ -> },
    val onNear: (hasPermission: Boolean) -> Unit = {},
    val onLocate: () -> Unit = {},
    val onPermissionDenied: () -> Unit = {},
    val onRow: (String) -> Unit = {},
    val onMapFailed: () -> Unit = {},
    val onEventShown: () -> Unit = {},
)

/**
 * Section #mosque of the HTML: banner, gold search bar (searches on Enter / the gold button), two chips, the 300 high map,
 * the "find nearby mosques" button, status line, result list and the note. The map is Leaflet + OpenStreetMap inside a
 * WebView (exactly what the HTML loads); everything else is native. CSS numbers come from the stylesheet (.mq-*), not measured.
 */
@Composable
fun MosqueScreen(
    state: MosqueUiState,
    input: String,
    events: StateFlow<MosqueEvent?>,
    actions: MosqueActions,
) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val toast = rememberToastState()
    val event by events.collectAsState()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (LocationFinder.hasPermission(context)) actions.onLocate() else actions.onPermissionDenied()
    }
    LaunchedEffect(event) {
        when (val e = event) {
            is MosqueEvent.Toast -> { toast.show(e.text); actions.onEventShown() }
            MosqueEvent.NeedLocation -> { actions.onEventShown(); permission.launch(LocationFinder.PERMISSIONS) }
            null -> {}
        }
    }
    val hasPermission = { LocationFinder.hasPermission(context) }
    val directions = stringResource(R.string.mq_directions)
    val mapsLabel = stringResource(R.string.mq_open_maps)

    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_mosque),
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
                        .padding(top = 8.dp, bottom = 20.dp),
                ) {
                    BannerSurface(Modifier.padding(horizontal = 8.dp)) {
                        Box(Modifier.size(width = 40.dp, height = 75.dp), Alignment.Center) {
                            Icon(AppIcons.RowMosque, null, Modifier.size(40.dp), tint = c.goldSoft)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.mq_banner_title), style = cssText(22.sp, 600, 1.75f), color = c.white)
                            Text(
                                stringResource(R.string.mq_banner_sub),
                                style = cssText(14.sp, 400, 1.75f), color = Color(0xFFE3F7E6),
                                modifier = Modifier.padding(top = 5.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    GoldSearchBar(
                        value = input,
                        hint = stringResource(R.string.mq_search_hint),
                        description = stringResource(R.string.mq_search_cd),
                        onValue = actions.onInput,
                        onSearch = actions.onSearch,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val jame = "জামে মসজিদ"
                        val eid = "ঈদগাহ"
                        FilterPill(stringResource(R.string.mq_jame), state.filter == jame) { actions.onChip(jame, hasPermission()) }
                        FilterPill(stringResource(R.string.mq_eidgah), state.filter == eid) { actions.onChip(eid, hasPermission()) }
                    }
                    Spacer(Modifier.height(12.dp)) // pills margin-bottom 12, the map's margin-top 12 collapses into it
                    MapBox(state, directions, actions.onMapFailed, Modifier.padding(horizontal = 8.dp))
                    Spacer(Modifier.height(12.dp)) // map margin-bottom
                    NearButton(
                        label = stringResource(if (state.locating) R.string.mq_locating else R.string.mq_near),
                        enabled = !state.busy && !state.locating,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    ) { actions.onNear(hasPermission()) }
                    Spacer(Modifier.height(8.dp)) // .mq-near margin-bottom
                    StatusLine(state, mapsLabel, Modifier.padding(horizontal = 8.dp))
                    state.rows?.let { rows ->
                        Spacer(Modifier.height(12.dp)) // .list margin 12 -8
                        if (rows.isEmpty()) {
                            // .list holds `.empty.muted`: padding 18 4, centred
                            SettingsList {
                                Text(
                                    state.emptyText,
                                    style = cssText(16.sp, 500, 1.6f), color = c.muted, textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 18.dp),
                                )
                            }
                        } else {
                            SettingsList {
                                rows.forEach { r -> MosqueItem(r) { actions.onRow(r.id) } }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    // .note
                    val noteShape = RoundedCornerShape(Radius.sm)
                    Text(
                        stringResource(R.string.mq_note),
                        style = cssText(14.sp, 400, 1.5f), color = c.goldText,
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .fillMaxWidth()
                            .clip(noteShape)
                            .background(c.cream2)
                            .border(1.dp, c.creamLine, noteShape)
                            .padding(11.dp),
                    )
                }
            }
            BottomBar(selected = null) { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
        ToastHost(toast)
    }
}

/** `.btn.mq-near`: full width, 2px --g border, pill, padding 11 18, white 600 text on --g; disabled = opacity .65. */
@Composable
private fun NearButton(label: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.65f)
            .clip(shape)
            .background(c.g)
            .border(2.dp, c.g, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = cssText(16.sp, 600, 1.75f), color = Color.White, textAlign = TextAlign.Center)
    }
}

/** `.mq-status`: min-height 20, margin 6 2, muted 14sp; the Google Maps link is underlined and opens outside the app. */
@Composable
private fun StatusLine(state: MosqueUiState, linkLabel: String, modifier: Modifier) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val s = state.status
    val text: AnnotatedString = buildAnnotatedString {
        append(s.text)
        if (s.link != null) {
            append(" ")
            withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(linkLabel) }
        }
    }
    Text(
        text,
        style = cssText(14.sp, 400, 1.6f), color = c.muted,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 20.dp)
            .padding(horizontal = 2.dp, vertical = 6.dp)
            .then(
                if (s.link != null) Modifier.clickable(role = Role.Button) { openLink(context, s.link) } else Modifier,
            ),
    )
}

/** `.mq-item`: row, gap 10, padding 12, radius 12, surface, 1px #ddd (the HTML's `var(--border,#ddd)` fallback), margin-bottom 8. */
@Composable
private fun MosqueItem(r: MosqueRow, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, Color(0xFFDDDDDD), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("🕌", style = cssText(16.sp, 400, 1.75f))
        Column(Modifier.weight(1f)) {
            Text(r.name, style = cssText(16.sp, 700, 1.75f), color = c.ink)
            if (r.street.isNotEmpty()) Text(r.street, style = cssText(14.sp, 400, 1.6f), color = c.muted)
        }
        Text(r.distance, style = cssText(16.sp, 600, 1.75f), color = c.ink, maxLines = 1, overflow = TextOverflow.Clip, softWrap = false)
    }
}

private fun openLink(context: android.content.Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
    }
}

/**
 * `.mq-map`: 300 high, radius 16, 1px #ddd border, surface background. Before the first search it holds the placeholder text
 * (`.mq-ph`); after that a WebView with Leaflet 1.9.4 + OpenStreetMap tiles (the same sources as the HTML).
 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
private fun MapBox(state: MosqueUiState, directions: String, onFailed: () -> Unit, modifier: Modifier) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, Color(0xFFDDDDDD), shape),
    ) {
        if (!state.hasMap) {
            Box(Modifier.fillMaxSize().padding(20.dp), Alignment.Center) {
                Text(stringResource(R.string.mq_map_ph), style = cssText(16.sp, 400, 1.75f), color = c.muted, textAlign = TextAlign.Center)
            }
        } else {
            // evaluateJavascript before the page is loaded would find no setData(): wait for onPageFinished
            var pageReady by remember { androidx.compose.runtime.mutableStateOf(false) }
            val web = remember {
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.userAgentString = settings.userAgentString + " IslamicSangi/0.1"
                    setBackgroundColor(0x00000000)
                    // the map pans with the finger: the page behind must not scroll at the same time
                    setOnTouchListener { v, e ->
                        when (e.actionMasked) {
                            MotionEvent.ACTION_DOWN -> v.parent?.requestDisallowInterceptTouchEvent(true)
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                        false
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String?) { pageReady = true }
                        // popup links ("দিক নির্দেশনা") open in Google Maps / the browser, not inside the map
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            openLink(context, request.url.toString())
                            return true
                        }
                    }
                    addJavascriptInterface(object {
                        @JavascriptInterface
                        fun failed() { post { onFailed() } }
                    }, "Native")
                    loadDataWithBaseURL("https://islamicsangi.app/", mapPage(directions), "text/html", "utf-8", null)
                }
            }
            androidx.compose.runtime.DisposableEffect(Unit) { onDispose { web.destroy() } }
            AndroidView({ web }, Modifier.fillMaxSize())
            LaunchedEffect(state.map.version, pageReady) {
                if (pageReady && state.map.version > 0) web.evaluateJavascript("setData(${mapJson(state.map)})", null)
            }
            LaunchedEffect(state.focus, pageReady) {
                if (pageReady) state.focus?.let { web.evaluateJavascript("focusPin(${JSONObject.quote(it.first)})", null) }
            }
        }
    }
}

/** The data for `setData(...)` in [mapPage], as a JS string literal holding JSON. */
private fun mapJson(m: MosqueMap): String {
    val o = JSONObject()
    o.put("lat", m.centerLat).put("lng", m.centerLng).put("recenter", m.recenter)
    val pins = JSONArray()
    m.pins.forEach { pins.put(JSONObject().put("id", it.id).put("lat", it.lat).put("lng", it.lng).put("name", it.name)) }
    o.put("pins", pins)
    return JSONObject.quote(o.toString())
}

/** HTML `initMap` / `render` / popup, as one small page. Leaflet comes from the same CDN as in the HTML. */
private fun mapPage(directions: String): String = """
<!doctype html><html><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
<link rel="stylesheet" href="https://cdnjs.cloudflare.com/ajax/libs/leaflet/1.9.4/leaflet.css">
<style>html,body,#m{height:100%;margin:0;background:#e8efe9}.mq-pin{font-size:22px;line-height:28px;text-align:center}
.leaflet-popup-content{font:16px sans-serif}.leaflet-popup-content a{color:#077a26}</style></head>
<body><div id="m"></div>
<script src="https://cdnjs.cloudflare.com/ajax/libs/leaflet/1.9.4/leaflet.js" onerror="Native.failed()"></script>
<script>
var map=null,layer=null,pins={},DIR=${JSONObject.quote(directions)};
function esc(x){return String(x).replace(/[&<>"]/g,function(c){return{"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;"}[c]})}
function setData(j){
  if(!window.L)return; // the script failed to load: Native.failed() already told the page
  var d=JSON.parse(j);
  if(!map){
    map=L.map('m').setView([d.lat,d.lng],15);
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:19,attribution:'© OpenStreetMap'}).addTo(map);
    layer=L.layerGroup().addTo(map);
  }
  setTimeout(function(){map.invalidateSize()},250);
  if(d.recenter)map.setView([d.lat,d.lng],15);
  layer.clearLayers();pins={};
  L.circleMarker([d.lat,d.lng],{radius:8,color:'#fff',weight:3,fillColor:'#1a73e8',fillOpacity:1}).addTo(layer);
  var b=[[d.lat,d.lng]];
  d.pins.forEach(function(x){
    var m=L.marker([x.lat,x.lng],{icon:L.divIcon({className:'mq-pin',html:'🕌',iconSize:[28,28]})}).addTo(layer);
    m.bindPopup('<b>'+esc(x.name)+'</b><br><a href="https://www.google.com/maps/dir/?api=1&destination='+x.lat+','+x.lng+'">'+esc(DIR)+'</a>');
    pins[x.id]=m;if(b.length<12)b.push([x.lat,x.lng]);
  });
  if(b.length>1)map.fitBounds(b,{padding:[30,30],maxZoom:17});
}
function focusPin(id){var m=pins[id];if(m&&map){map.setView(m.getLatLng(),17);m.openPopup()}}
</script></body></html>
""".trimIndent()
