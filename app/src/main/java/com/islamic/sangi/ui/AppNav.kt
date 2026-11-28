package com.islamic.sangi.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.islamic.sangi.logic.VoiceQuery
import com.islamic.sangi.ui.components.VoiceFab
import com.islamic.sangi.ui.components.VoiceSearchSheet
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.ui.res.stringResource
import com.islamic.sangi.R
import com.islamic.sangi.logic.AdhanSoundViewModel
import com.islamic.sangi.logic.AdhanViewModel
import com.islamic.sangi.ui.screens.AudioDurations
import com.islamic.sangi.ui.screens.AudioReciters
import com.islamic.sangi.ui.screens.AudioViewModel
import com.islamic.sangi.logic.BookmarksViewModel
import com.islamic.sangi.logic.HijriViewModel
import com.islamic.sangi.logic.NamesViewModel
import com.islamic.sangi.logic.Notifications
import com.islamic.sangi.logic.NotificationsViewModel
import com.islamic.sangi.ui.screens.QuranAudio
import com.islamic.sangi.logic.QuranIndex
import com.islamic.sangi.ui.screens.QuranViewModel
import com.islamic.sangi.logic.PrayerViewModel
import com.islamic.sangi.logic.SettingsViewModel
import com.islamic.sangi.logic.TasbeehViewModel
import com.islamic.sangi.logic.ZakatViewModel
import com.islamic.sangi.logic.sizeZoom
import com.islamic.sangi.ui.components.LocalSizeZoom
import com.islamic.sangi.ui.screens.AdhanActions
import com.islamic.sangi.ui.screens.AdhanScreen
import com.islamic.sangi.ui.screens.AdhanSoundActions
import com.islamic.sangi.ui.screens.AdhanSoundScreen
import com.islamic.sangi.ui.screens.AudioActions
import com.islamic.sangi.ui.screens.AudioScreen
import com.islamic.sangi.ui.screens.BookmarksActions
import com.islamic.sangi.ui.screens.BookmarksScreen
import com.islamic.sangi.ui.screens.HijriActions
import com.islamic.sangi.ui.screens.HijriScreen
import com.islamic.sangi.ui.screens.HomeActions
import com.islamic.sangi.ui.screens.HomeScreen
import com.islamic.sangi.ui.screens.HomeUiState
import com.islamic.sangi.ui.screens.NamesActions
import com.islamic.sangi.ui.screens.NamesScreen
import com.islamic.sangi.ui.screens.NotificationsActions
import com.islamic.sangi.ui.screens.NotificationsScreen
import com.islamic.sangi.logic.DuaViewModel
import com.islamic.sangi.logic.MosqueViewModel
import com.islamic.sangi.logic.QiblaViewModel
import com.islamic.sangi.ui.screens.ProfileActions
import com.islamic.sangi.ui.screens.ProfileScreen
import com.islamic.sangi.ui.screens.QiblaActions
import com.islamic.sangi.ui.screens.QiblaScreen
import com.islamic.sangi.ui.screens.PrayerActions
import com.islamic.sangi.ui.screens.PrayerScreen
import com.islamic.sangi.ui.screens.QuranActions
import com.islamic.sangi.ui.screens.QuranScreen
import com.islamic.sangi.ui.screens.ReaderActions
import com.islamic.sangi.ui.screens.ReaderScreen
import com.islamic.sangi.ui.screens.DuaActions
import com.islamic.sangi.ui.screens.DuaReadActions
import com.islamic.sangi.ui.screens.DuaReadScreen
import com.islamic.sangi.ui.screens.DuaScreen
import com.islamic.sangi.ui.screens.MosqueActions
import com.islamic.sangi.ui.screens.MosqueScreen
import com.islamic.sangi.ui.screens.SettingsActions
import com.islamic.sangi.ui.screens.SettingsScreen
import com.islamic.sangi.ui.screens.TasbeehActions
import com.islamic.sangi.ui.screens.TasbeehScreen
import com.islamic.sangi.ui.screens.AboutActions
import com.islamic.sangi.ui.screens.AboutScreen
import com.islamic.sangi.ui.screens.ZakatActions
import com.islamic.sangi.ui.screens.ZakatHistoryActions
import com.islamic.sangi.ui.screens.ZakatHistoryScreen
import com.islamic.sangi.ui.screens.ZakatResultActions
import com.islamic.sangi.ui.screens.ZakatResultScreen
import com.islamic.sangi.ui.screens.ZakatScreen

private val VoiceFabRoutes = setOf("quran", "bookmarks", "profile")

/** Like the HTML hash router: opening the page you are already on does nothing; "home" returns to the start. */
private fun NavHostController.go(route: String) {
    if (route == currentBackStackEntry?.destination?.route) return
    if (route == "home") popBackStack("home", false) else navigate(route) { launchSingleTop = true }
}

@Composable
fun AppNav(
    nav: NavHostController = rememberNavController(),
    prayerVm: PrayerViewModel = viewModel(),
    settingsVm: SettingsViewModel = viewModel(),
    adhanVm: AdhanViewModel = viewModel(),
    soundVm: AdhanSoundViewModel = viewModel(), // created here so it can repair a missing custom file at app start
    noticesVm: NotificationsViewModel = viewModel(),
    quranVm: QuranViewModel = viewModel(),
    audioVm: AudioViewModel = viewModel(),
    bookmarksVm: BookmarksViewModel = viewModel(),
    namesVm: NamesViewModel = viewModel(),
    hijriVm: HijriViewModel = viewModel(),
    qiblaVm: QiblaViewModel = viewModel(),
    mosqueVm: MosqueViewModel = viewModel(),
    duaVm: DuaViewModel = viewModel(),
    tasbeehVm: TasbeehViewModel = viewModel(),
    zakatVm: ZakatViewModel = viewModel(),
) {
    val prayer by prayerVm.state.collectAsState()
    val settings by settingsVm.state.collectAsState()
    val prefs by settingsVm.prefs.collectAsState()
    val adhan by adhanVm.state.collectAsState()
    val sound by soundVm.state.collectAsState()
    val notices by noticesVm.state.collectAsState()
    val quran by quranVm.state.collectAsState()
    val quranScroll by quranVm.listScroll.collectAsState()
    val quranInput by quranVm.input.collectAsState()
    val lastRead by quranVm.lastReadLabel.collectAsState()
    val audio by audioVm.state.collectAsState()
    // Android 13+: ask once for the notification permission when a recitation starts (lock-screen buttons need it)
    val askNotif = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { }
    val afterPlay: () -> Unit = { if (audioVm.shouldAskNotifications()) askNotif.launch(Notifications.PERMISSION) }
    val audioExpanded by audioVm.expanded.collectAsState()
    // HTML #vsSheet: the voice search sheet (opened by the floating mic or the Home mic)
    var showVoice by remember { mutableStateOf(false) }
    // Built once: a new HomeActions every recomposition would force the whole Home page to redraw on every tick.
    val homeActions = remember(nav, audioVm, quranVm) {
        HomeActions(
            onNavigate = nav::go,
            onVoiceSearch = { showVoice = true },
            onLastRead = { quranVm.openLast(); nav.go("quranread") },
            // HTML homeQ(tab, q): the Home search opens the Quran page with that tab and text
            onSearch = { q -> quranVm.startFromHome("surah", q, focus = false); nav.go("quran") },
            onSearchTab = { t ->
                // the "ayah" chip is the Surah pill with the cursor in the box
                quranVm.startFromHome(if (t == "ayah") "surah" else t, "", focus = t == "ayah")
                nav.go("quran")
            },
            onPlayPause = { audioVm.toggle(); afterPlay() },
            onPrev = audioVm::onPrev,
            onNext = audioVm::onNext,
            onShuffle = audioVm::onShuffle,
            onRepeat = audioVm::onRepeat,
            onSpeed = audioVm::onSpeed,
            onBookmark = audioVm::onMark,
            onFavorite = audioVm::onFavorite,
            onSeek = audioVm::onSeekFraction,
        )
    }
    // HTML page hooks of the Quran pages (see QuranViewModel.onRoute)
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    LaunchedEffect(route) { route?.let(quranVm::onRoute); route?.let(duaVm::onRoute) }
    // HTML html[data-size] main { zoom }: screens opt in with MainZoom { } around their scrolling body.
    CompositionLocalProvider(LocalSizeZoom provides sizeZoom(prefs.size)) {
        Box(Modifier.fillMaxSize()) {
        NavHost(nav, startDestination = "home") {
            composable("home") {
                // The Home mini player (collected here, so only the Home screen redraws while it plays)
                val audioProgress by audioVm.progress.collectAsState()
                val audioDurations by audioVm.durations.collectAsState()
                val d = audioProgress.durationMs
                val t = audioProgress.positionMs
                val cantPlay = stringResource(R.string.aq_cant_play)
                val surahTitle = stringResource(R.string.player_surah_fmt, QuranIndex.BN.getOrNull(audio.surah - 1).orEmpty())
                HomeScreen(
                    state = HomeUiState(
                        nextName = prayer.nextName, nextTime = prayer.nextTime, nextLeft = prayer.nextLeft, lastRead = lastRead,
                        playerSurah = surahTitle,
                        playerReciter = if (audio.bad) cantPlay else AudioReciters.all.getOrNull(audio.reciter)?.nameBn.orEmpty(),
                        isPlaying = audio.playing,
                        isLoading = audio.loading,
                        progress = if (d > 0) (t.toFloat() / d).coerceIn(0f, 1f) else 0f,
                        currentTime = AudioDurations.fmt(t),
                        durationTime = if (d > 0) AudioDurations.fmt(d) else (audioDurations[audioVm.durationKey(audio.surah)] ?: "--:--"),
                        bookmarked = audio.mark?.let { it.n == audio.surah && it.r == audio.reciter } ?: false,
                        favorite = audio.surah in audio.favorites,
                        shuffle = audio.shuffle,
                        repeat = audio.repeat,
                        speed = QuranAudio.speedLabel(audio.speed),
                    ),
                    actions = homeActions,
                )
            }
            composable("prayer") {
                PrayerScreen(prayer, PrayerActions(onNavigate = nav::go, onIqama = prayerVm::cycleIqama))
            }
            composable("settings") {
                SettingsScreen(
                    settings,
                    SettingsActions(
                        onNavigate = nav::go,
                        onCycleMethod = settingsVm::cycleMethod,
                        onCycleAsr = settingsVm::cycleAsr,
                        onCycleAppearance = settingsVm::cycleTheme,
                        onCycleSize = settingsVm::cycleSize,
                        onSetLocation = settingsVm::setLocation,
                    ),
                )
            }
            composable("adhan") {
                AdhanScreen(
                    adhan,
                    AdhanActions(
                        onNavigate = nav::go,
                        onSetNotify = adhanVm::setNotify,
                        onToggleRemind = adhanVm::toggleRemind,
                        onCycleLead = adhanVm::cycleLead,
                        onToggleVibrate = adhanVm::toggleVibrate,
                        onTogglePray = adhanVm::togglePray,
                        onStopSound = adhanVm::stopSound,
                    ),
                )
            }
            composable("adhansound") {
                AdhanSoundScreen(
                    sound,
                    soundVm.messages,
                    AdhanSoundActions(
                        onNavigate = nav::go,
                        onSelect = soundVm::select,
                        onFile = soundVm::onFileChosen,
                    ),
                )
            }
            composable("quran") {
                QuranScreen(
                    quran,
                    QuranActions(
                        onNavigate = nav::go,
                        onTab = quranVm::setTab,
                        onQuery = quranVm::setQuery,
                        onOpen = { s, a -> quranVm.open(s, a); nav.go("quranread") },
                        consumeFocus = quranVm::consumeFocus,
                        onMore = quranVm::more,
                        onSuggest = quranVm::suggest,
                        onTopicMore = quranVm::topicMore,
                        onWordType = quranVm::setWordType,
                        onWordSort = quranVm::setWordSort,
                        onWordsMore = quranVm::wordsMore,
                        onWord = quranVm::pickWord,
                        onScrolled = quranVm::onListScrolled,
                        onScrollRestored = quranVm::listScrollDone,
                    ),
                    restoreY = quranScroll,
                    input = quranInput,
                )
            }
            composable("quranread") {
                // collected here so that only the reader redraws when its state changes
                val reader by quranVm.reader.collectAsState()
                ReaderScreen(
                    reader,
                    ReaderActions(
                        onNavigate = nav::go,
                        // HTML back button: show("quran"); the Quran page is usually right under the reader
                        onBack = {
                            if (reader.fromBookmarks) {
                                // HTML bmBack: show("bookmarks")
                                if (!nav.popBackStack("bookmarks", false)) {
                                    nav.navigate("bookmarks") { popUpTo("quranread") { inclusive = true } }
                                }
                            } else if (!nav.popBackStack("quran", false)) {
                                nav.navigate("quran") { popUpTo("quranread") { inclusive = true } }
                            }
                        },
                        onStep = quranVm::step,
                        consumeScroll = quranVm::consumeReaderScroll,
                        onMark = quranVm::markLast,
                        onTafsir = quranVm::toggleTafsir,
                        onBookmark = quranVm::toggleBookmark,
                    ),
                )
            }
            composable("audio") {
                // progress / durations are collected inside the screen, so only the bar and the rows redraw while playing
                AudioScreen(
                    audio,
                    audioExpanded,
                    audioVm.progress,
                    audioVm.durations,
                    AudioActions(
                        onNavigate = nav::go,
                        onToggle = { audioVm.toggle(); afterPlay() },
                        onReciter = audioVm::onReciter,
                        onRow = { n -> audioVm.onRow(n); afterPlay() },
                        onToggleAll = audioVm::toggleExpanded,
                        fileUrl = audioVm::fileUrl,
                        onPrev = audioVm::onPrev,
                        onNext = audioVm::onNext,
                        onRepeat = audioVm::onRepeat,
                        onSeek = audioVm::onSeek,
                        durationKey = audioVm::durationKey,
                        onNeedDuration = audioVm::needDuration,
                        onDropDuration = audioVm::dropDuration,
                    ),
                )
            }
            composable("bookmarks") {
                val bm by bookmarksVm.state.collectAsState()
                BookmarksScreen(
                    bm,
                    BookmarksActions(
                        onNavigate = nav::go,
                        onSort = bookmarksVm::toggleOrder,
                        onClear = bookmarksVm::clearAll,
                        onRemove = bookmarksVm::remove,
                        onUndo = bookmarksVm::undo,
                        onOpen = { s, a -> quranVm.openFromBookmark(s, a); nav.go("quranread") },
                        onOpenDua = { id -> duaVm.openFromBookmarks(id); nav.go("duaread") },
                    ),
                )
            }
            composable("names") {
                val names by namesVm.state.collectAsState()
                val namesInput by namesVm.input.collectAsState()
                NamesScreen(
                    names,
                    namesInput,
                    namesVm.message,
                    NamesActions(
                        onNavigate = nav::go,
                        onQuery = namesVm::setQuery,
                        onFilter = namesVm::setFilter,
                        onToggle = namesVm::toggle,
                        onReset = namesVm::reset,
                        onMessageShown = namesVm::messageShown,
                    ),
                )
            }
            composable("hijri") {
                val hijri by hijriVm.state.collectAsState()
                HijriScreen(
                    hijri,
                    HijriActions(onNavigate = nav::go, onAdjust = hijriVm::setAdjust, onMaghrib = hijriVm::toggleMaghrib),
                )
            }
            composable("qibla") {
                val qibla by qiblaVm.state.collectAsState()
                // Built once: the state ticks ~30x per second while the compass is live.
                val qiblaActions = remember(nav, qiblaVm) {
                    QiblaActions(
                        onNavigate = nav::go,
                        onEnable = qiblaVm::enable,
                        onCalibrate = qiblaVm::showCalibrateTip,
                        onAttach = qiblaVm::attach,
                        onDetach = qiblaVm::detach,
                    )
                }
                QiblaScreen(qibla, qiblaActions)
            }
            composable("profile") {
                ProfileScreen(
                    ProfileActions(
                        onNavigate = nav::go,
                        onOpenLast = { quranVm.openLast(); nav.go("quranread") },
                    ),
                )
            }
            composable("mosque") {
                val mosque by mosqueVm.state.collectAsState()
                val mosqueInput by mosqueVm.input.collectAsState()
                MosqueScreen(
                    mosque,
                    mosqueInput,
                    mosqueVm.event,
                    MosqueActions(
                        onNavigate = nav::go,
                        onInput = mosqueVm::setInput,
                        onSearch = mosqueVm::search,
                        onChip = mosqueVm::toggleFilter,
                        onNear = mosqueVm::nearTapped,
                        onLocate = mosqueVm::locate,
                        onPermissionDenied = mosqueVm::permissionDenied,
                        onRow = mosqueVm::rowTapped,
                        onMapFailed = mosqueVm::mapFailed,
                        onEventShown = mosqueVm::eventShown,
                    ),
                )
            }
            composable("dua") {
                val dua by duaVm.state.collectAsState()
                DuaScreen(
                    dua,
                    duaVm.tabs,
                    DuaActions(
                        onNavigate = nav::go,
                        onTab = duaVm::setCat,
                        onOpen = { id -> duaVm.open(id); nav.go("duaread") },
                    ),
                )
            }
            composable("duaread") {
                val reader by duaVm.reader.collectAsState()
                val r = reader
                if (r == null) {
                    // HTML hooks.duaread: no dua chosen yet -> show the list
                    LaunchedEffect(Unit) { nav.go("dua") }
                } else {
                    DuaReadScreen(
                        r,
                        DuaReadActions(
                            onNavigate = nav::go,
                            onBack = {
                                // HTML show(duaBack ? "bookmarks" : "dua")
                                val target = if (r.fromBookmarks) "bookmarks" else "dua"
                                if (!nav.popBackStack(target, false)) nav.navigate(target) { popUpTo("duaread") { inclusive = true } }
                            },
                            onStep = duaVm::step,
                            onBookmark = duaVm::toggleBookmark,
                        ),
                    )
                }
            }
            composable("tasbeeh") {
                val ts by tasbeehVm.state.collectAsState()
                LaunchedEffect(Unit) { tasbeehVm.onShow() }
                TasbeehScreen(
                    ts,
                    TasbeehActions(
                        onNavigate = nav::go,
                        onCount = tasbeehVm::count,
                        onDhikr = tasbeehVm::setDhikr,
                        onGoal = tasbeehVm::setGoal,
                        onReset = tasbeehVm::reset,
                    ),
                )
            }
            composable("notifications") {
                NotificationsScreen(
                    notices,
                    NotificationsActions(onNavigate = nav::go, onClear = noticesVm::clear, onShow = noticesVm::refresh),
                )
            }
            composable("zakat") {
                val zs by zakatVm.state.collectAsState()
                LaunchedEffect(Unit) { zakatVm.onShow() }
                ZakatScreen(
                    zs,
                    ZakatActions(
                        onNavigate = nav::go,
                        onToggleRow = zakatVm::toggleRow,
                        onMoney = zakatVm::setMoney,
                        onGoldPrice = zakatVm::setGoldPrice,
                        onSilverPrice = zakatVm::setSilverPrice,
                        onPriceUnit = zakatVm::setPriceUnit,
                        onStandard = zakatVm::setStandard,
                        onGold = zakatVm::setGold,
                        onSilver = zakatVm::setSilver,
                        onAddGold = zakatVm::addGold,
                        onAddSilver = zakatVm::addSilver,
                        onDeleteGold = zakatVm::deleteGold,
                        onDeleteSilver = zakatVm::deleteSilver,
                        onClear = zakatVm::clearAll,
                        onGo = zakatVm::go,
                    ),
                )
            }
            composable("zakatresult") {
                val rep by zakatVm.report.collectAsState()
                // HTML hooks.zakatresult: no calculation yet -> back to #zakat
                LaunchedEffect(Unit) { if (zakatVm.resultMissing()) nav.go("zakat") }
                ZakatResultScreen(
                    rep,
                    ZakatResultActions(
                        onNavigate = nav::go,
                        onBack = { if (!nav.popBackStack("zakat", false)) nav.go("zakat") },
                        onSave = zakatVm::saveReport,
                    ),
                )
            }
            composable("zakathistory") {
                val hs by zakatVm.history.collectAsState()
                ZakatHistoryScreen(
                    hs,
                    ZakatHistoryActions(
                        onNavigate = nav::go,
                        onBack = { if (!nav.popBackStack("zakat", false)) nav.go("zakat") },
                        onDelete = zakatVm::deleteHist,
                        onClear = zakatVm::clearHist,
                    ),
                )
            }
            composable("about") {
                AboutScreen(AboutActions(onNavigate = nav::go))
            }
        }
        // HTML CSS: the floating mic is shown only on quran / bookmarks / profile
        if (route in VoiceFabRoutes && !showVoice) {
            VoiceFab(
                onClick = { showVoice = true },
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 16.dp, bottom = 86.dp),
            )
        }
        if (showVoice) {
            VoiceSearchSheet(
                onDismiss = { showVoice = false },
                // HTML submit(): close the sheet, then runSearch(q) opens the Quran page with the best candidate
                onSubmit = { q ->
                    showVoice = false
                    quranVm.voiceSearch(VoiceQuery.candidates(q))
                    nav.go("quran")
                },
            )
        }
        }
    }
}
