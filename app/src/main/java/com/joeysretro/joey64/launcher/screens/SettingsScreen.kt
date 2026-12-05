package com.joeysretro.joey64.launcher.screens

import com.joeysretro.joey64.launcher.components.TwoColumns
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.core.net.toUri
import androidx.compose.foundation.horizontalScroll
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onSizeChanged
import com.joeysretro.joey64.launcher.components.tabScroll
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.joeysretro.joey64.launcher.controls.Control
import com.joeysretro.joey64.launcher.controls.ControlBus
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.joeysretro.joey64.BuildConfig
import com.joeysretro.joey64.R
import com.joeysretro.joey64.launcher.components.DescriptionLine
import com.joeysretro.joey64.launcher.components.Hint
import com.joeysretro.joey64.launcher.components.InfoRow
import com.joeysretro.joey64.launcher.components.JoeyRow
import com.joeysretro.joey64.launcher.components.PageChip
import com.joeysretro.joey64.launcher.components.LocalFocusLanding
import com.joeysretro.joey64.launcher.components.SectionLabel
import com.joeysretro.joey64.launcher.components.initialFocus
import com.joeysretro.joey64.launcher.components.rowTextColor
import com.joeysretro.joey64.launcher.theme.JoeyTheme
import com.joeysretro.joey64.launcher.update.AppUpdates
import com.joeysretro.joey64.launcher.update.UpdateModel
import com.joeysretro.joey64.launcher.update.UpdateModel.RowState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.joeysretro.joey64.JLog

/** The Settings tabs built so far, in the approved order (General, Audio and Library come with their pages). */
enum class SettingsTab(val labelRes: Int, val helpRes: Int) {
    Appearance(R.string.settings_tab_appearance, R.string.settings_tab_appearance_help),
    Video(R.string.settings_tab_video, R.string.settings_tab_video_help),
    Emulation(R.string.settings_tab_emulation, R.string.settings_tab_emulation_help),
    Audio(R.string.settings_tab_audio, R.string.settings_tab_audio_help),
    OnScreen(R.string.settings_tab_on_screen, R.string.settings_tab_on_screen_help),
    Saves(R.string.settings_tab_saves, R.string.settings_tab_saves_help),
    Library(R.string.settings_tab_library, R.string.settings_tab_library_help),
    RetroAchievements(R.string.settings_tab_retro_achievements, R.string.settings_tab_retro_achievements_help),
    About(R.string.settings_tab_about, R.string.settings_tab_about_help),
}

/** The tab row's line after a tab's help, as Controls' tab row says it. */
internal const val TAB_ROW_HELP = "◀ ▶ and A pick a tab."
/** The All games chip's help in the panel (Joey 2026-11-12). */
internal const val CHIP_HELP = "These settings are for every game. Pick a game to give it its own."

/**
 * Settings (approved Settings mockups, 2026-11-05). The tabs that are built, L1/R1 (or a tap)
 * between them: Appearance ([AppearanceTab]), Video ([VideoTab], approved 2026-11-07),
 * RetroAchievements ([RaTab]) and About. On Video the header has the All games chip (a game's
 * own settings), opening the same popups as Controls'.
 */
@Composable
fun SettingsScreen(updates: UpdateModel, library: com.joeysretro.joey64.launcher.LibraryModel, onHints: (List<Hint>) -> Unit, onImport: () -> Unit = {}, onFzImport: () -> Unit = {}, startTab: SettingsTab = SettingsTab.entries.first(), startRow: String? = null,
                   /** Video's game chip to start on (save name, title): a texture pack notification tapped. */
                   startTarget: Pair<String, String>? = null, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val landing = LocalFocusLanding.current
    val c = JoeyTheme.colors
    val s = JoeyTheme.spacing
    var tab by remember { mutableStateOf(startTab) }
    // Video's or Audio's game ([GamesForPopup]): null = All games.
    var target by remember { mutableStateOf<String?>(startTarget?.first) }
    var targetTitle by remember { mutableStateOf<String?>(startTarget?.second) }
    var gamesPopup by remember { mutableStateOf(0) } // 1 = Video for / Audio for, 2 = Pick a game
    // The open tab's own buttons (Video: Y), offered what Settings doesn't use itself.
    var tabControl by remember { mutableStateOf<((Control) -> Boolean)?>(null) }
    val tabLabel = stringResource(tab.labelRes)
    val context = LocalContext.current
    val videoStore = remember { com.joeysretro.joey64.video.VideoStore(context) }
    val audioStore = remember { com.joeysretro.joey64.audio.AudioStore(context) }
    val emuStore = remember { com.joeysretro.joey64.emulation.EmuStore(context) }
    val perGame = tab == SettingsTab.Video || tab == SettingsTab.Emulation || tab == SettingsTab.Audio
    // Start: Reset tab (approved mockup B, 2026-11-07). Library, RetroAchievements and About have nothing to reset.
    // Not while Saves runs a backup, restore or move: the tab is built again after a reset, which would stop it.
    var savesBusy by remember { mutableStateOf(false) }
    val resettable = tab in RESETTABLE && !(tab == SettingsTab.Saves && savesBusy)
    var resetAsk by remember { mutableStateOf(false) }
    // Bumped by a reset: the tab is built again and reads its settings anew.
    var resetGen by remember { mutableIntStateOf(0) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // The tab row has focus: its own hints. The tab's hints are kept for when focus goes back down.
    var onTabs by remember { mutableStateOf(false) }
    var pageHints by remember { mutableStateOf(listOf(Hint("B", "Back"))) }
    // The game chip has its own too (it showed the rows' hints with no A, Thor 2026-11-12).
    var onChip by remember { mutableStateOf(false) }
    LaunchedEffect(onTabs, onChip, pageHints) { onHints(when {
        onTabs -> listOf(Hint("A", "Open"), Hint("B", "Back"))
        onChip -> listOf(Hint("A", "Change"), Hint("B", "Back"))
        else -> pageHints
    }) }
    val setHints: (List<Hint>) -> Unit = { pageHints = it }
    // Each tab lands focus on its first row as it opens (L1 / R1); one opened from the tab row keeps focus there.
    LaunchedEffect(tab) { if (!onTabs) landing?.arm() }
    // A reset builds the tab again: focus lands on its first row, not the rail.
    LaunchedEffect(resetGen) { if (resetGen > 0) landing?.arm() }
    DisposableEffect(Unit) {
        val handler: (Control) -> Boolean = { ctl ->
            val tabs = SettingsTab.entries
            when (ctl) {
                // Armed here, at the press: by the time LaunchedEffect(tab) runs, the old page's focused row is gone
                // and focus may have fallen onto the tab row, which skipped the landing (outline left on the tabs).
                // L2 / R2 too (Joey 2026-11-13): in the launcher L1 / R1 move along the top bar, so they are the tabs' keys.
                Control.TabPrev, Control.PagePrev -> { if (!onTabs) landing?.arm(); tab = tabs[(tab.ordinal + tabs.size - 1) % tabs.size]; true }
                Control.TabNext, Control.PageNext -> { if (!onTabs) landing?.arm(); tab = tabs[(tab.ordinal + 1) % tabs.size]; true }
                Control.Options -> { if (tab in RESETTABLE && !(tab == SettingsTab.Saves && savesBusy)) resetAsk = true; true }
                else -> tabControl?.invoke(ctl) ?: false
            }
        }
        ControlBus.push(handler)
        onDispose { ControlBus.pop(handler) }
    }
    // The tab row first under the bar: 2 dp + the row's own 6 (room for the focus outline), 8 dp in all (Joey 2026-11-12,
    // "Yes trim"; it was 20). With the All games chip first (Video, Emulation, Audio) the chip keeps the pages' 14.
    Column(Modifier.fillMaxSize().padding(horizontal = s.margin).padding(top = if (perGame) 14.dp else 2.dp, bottom = 8.dp)) {
        // No title under the top bar; the game chip is the first thing on the page (approved top bar, 2026-11-11).
        val tabsEntry = remember { androidx.compose.ui.focus.FocusRequester() }
        if (perGame) com.joeysretro.joey64.launcher.components.PageHeader(null) {
            PageChip((targetTitle?.let { com.joeysretro.joey64.launcher.components.gameName(it) } ?: stringResource(R.string.ui_global)) + "  ›", R.drawable.ic_sliders, Modifier.focusProperties { down = tabsEntry },
                on = target != null, onFocused = { onChip = it }) { gamesPopup = 1 }
        }
        var focusedTab by remember { mutableIntStateOf(0) }
        SettingsTabs(SettingsTab.entries.map { stringResource(it.labelRes) }, tab.ordinal, onFocused = { onTabs = it }, onTabFocused = { focusedTab = it },
            entry = tabsEntry) { tab = SettingsTab.entries[it] }
        val tabHelp = if (onTabs) SettingsTab.entries[focusedTab].let { com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(it.labelRes), stringResource(it.helpRes) + " " + stringResource(R.string.settings_tab_navigation)) }
            // The All games chip's own help (Joey 2026-11-12); it showed the first row's.
            else if (onChip && target == null) com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(R.string.ui_global), stringResource(R.string.settings_global_help))
            else com.joeysretro.joey64.launcher.components.LocalPanelHelp.current
        androidx.compose.runtime.CompositionLocalProvider(com.joeysretro.joey64.launcher.components.LocalPanelHelp provides tabHelp) {
        key(tab, target, resetGen) {
            if (!perGame && tab != SettingsTab.OnScreen) tabControl = null
            val onHints = setHints
            val hints: (List<Hint>) -> Unit = { onHints(if (resettable) withResetHint(it) else it) }
            when (tab) {
                SettingsTab.Appearance -> AppearanceTab(hints, Modifier.weight(1f))
                SettingsTab.Video -> VideoTab(target, hints, { tabControl = it }, Modifier.weight(1f), start = if (startTarget != null && startRow == "tex") "tex" else null)
                SettingsTab.Emulation -> EmulationTab(target, hints, { tabControl = it }, Modifier.weight(1f))
                SettingsTab.Audio -> AudioTab(target, hints, { tabControl = it }, Modifier.weight(1f))
                SettingsTab.OnScreen -> OnScreenTab(hints, { tabControl = it }, Modifier.weight(1f))
                SettingsTab.Saves -> SavesTab({ h -> onHints(if (tab in RESETTABLE && !savesBusy) withResetHint(h) else h) }, onImport, Modifier.weight(1f),
                    startRow ?: "quit", onBusy = { savesBusy = it }, onFzImport = onFzImport)
                SettingsTab.Library -> LibraryTab(library, onHints, Modifier.weight(1f))
                SettingsTab.RetroAchievements -> RaTab(onHints, Modifier.weight(1f))
                SettingsTab.About -> AboutTab(updates, { onHints(it) }, Modifier.weight(1f))
            }
        }
        }
    }
    when (gamesPopup) {
        1 -> if (tab == SettingsTab.Emulation) GamesForPopup("Emulation for", "A game's own settings are used instead of global when it starts.", target,
            gamesWithOwn = { emuStore.gamesWithOwn() }, changeCount = { emuStore.game(it)?.size ?: 0 },
            what = "emulation", onDismiss = { gamesPopup = 0 },
            onPick = { save, title -> target = save; targetTitle = title; gamesPopup = 0 },
            onPickGame = { gamesPopup = 2 }, onRemoved = { emuStore.removeGame(it) })
        else if (tab == SettingsTab.Audio) GamesForPopup("Audio for", "A game's own Volume and Latency are used instead of global when it starts.", target,
            gamesWithOwn = { audioStore.gamesWithOwn() }, changeCount = { audioStore.game(it)?.size ?: 0 },
            what = "audio", onDismiss = { gamesPopup = 0 },
            onPick = { save, title -> target = save; targetTitle = title; gamesPopup = 0 },
            onPickGame = { gamesPopup = 2 }, onRemoved = { audioStore.removeGame(it) })
        else GamesForPopup("Video for", "A game's own settings are used instead of global when it starts.", target,
            gamesWithOwn = { videoStore.gamesWithOwn() }, changeCount = { videoStore.game(it)?.size ?: 0 },
            what = "video", onDismiss = { gamesPopup = 0 },
            onPick = { save, title -> target = save; targetTitle = title; gamesPopup = 0 },
            onPickGame = { gamesPopup = 2 }, onRemoved = { videoStore.removeGame(it) })
        2 -> PickGamePopup("Its settings start as global's.", { gamesPopup = 1 }) { save, title -> target = save; targetTitle = title; gamesPopup = 0 }
    }
    if (resetAsk) {
        val close = { resetAsk = false }
        fun done() { resetAsk = false; resetGen++; JLog.i("Joey64Settings", "reset tab ${tab.name}${if (target != null) " for a game" else ""}") }
        val game = target
        if (perGame && game != null) {
            // A game picked in the chip: drop its own settings on this tab, as X on it in the chip's list does.
            val name = targetTitle ?: game
            val n = when (tab) {
                SettingsTab.Video -> videoStore.game(game)?.size ?: 0
                SettingsTab.Emulation -> emuStore.game(game)?.size ?: 0
                else -> audioStore.game(game)?.size ?: 0
            }
            if (n == 0) NothingToResetPopup("$name uses global $tabLabel", "It has no $tabLabel settings of its own.", close)
            else ResetTabPopup("Use global for $name?", "${changesGo(n, "on this tab")}, and it uses global $tabLabel again.",
                "Keep its settings", "Use global", close) {
                when (tab) {
                    SettingsTab.Video -> videoStore.removeGame(game)
                    SettingsTab.Emulation -> emuStore.removeGame(game)
                    else -> audioStore.removeGame(game)
                }
                done()
            }
        } else {
            val note = when (tab) {
                SettingsTab.Video, SettingsTab.Emulation, SettingsTab.Audio -> "Every row goes back to its default for global. Games with their own $tabLabel settings keep them."
                SettingsTab.OnScreen -> "Every row goes back to its default. The achievement pop-ups are RetroAchievements' too, so they change there as well."
                SettingsTab.Saves -> "Every row goes back to its default. The data folder, your saves, save states and backups stay as they are."
                else -> "Every row goes back to its default."
            }
            ResetTabPopup("Reset $tabLabel?", note, "Keep my settings", "Reset to defaults", close) {
                when (tab) {
                    SettingsTab.Appearance -> {
                        val d = com.joeysretro.joey64.launcher.settings.LauncherSettings()
                        val store = com.joeysretro.joey64.launcher.settings.SettingsStore(context)
                        scope.launch { store.setTheme(d.theme); store.setPopupTheme(d.popupTheme) }
                    }
                    SettingsTab.Video -> videoStore.saveAll(emptyMap())
                    SettingsTab.Emulation -> {
                        emuStore.saveAll(emptyMap())
                        // Its Speed rows live in hotkeys.json: "every row" means them too (code audit 4, E1-M3).
                        com.joeysretro.joey64.controls.ControlsStore(context).let { it.saveHotkeys(it.hotkeys().withSpeedDefaults()) }
                    }
                    SettingsTab.Audio -> audioStore.saveAll(emptyMap())
                    SettingsTab.OnScreen -> {
                        com.joeysretro.joey64.onscreen.OnScreenStore(context).save(com.joeysretro.joey64.onscreen.OnScreen())
                        val dr = com.joeysretro.joey64.achievements.RaOptions()
                        com.joeysretro.joey64.achievements.RaSettings.update(context) {
                            it.copy(popUnlocks = dr.popUnlocks, popProgress = dr.popProgress, popSummary = dr.popSummary)
                        }
                    }
                    SettingsTab.Saves -> com.joeysretro.joey64.saves.SavesStore(context).save(com.joeysretro.joey64.saves.SavesOptions())
                    else -> {}
                }
                done()
            }
        }
    }
}

/** The tabs Start resets (approved mockup B): the ones with settings of their own. */
private val RESETTABLE = setOf(SettingsTab.Appearance, SettingsTab.Video, SettingsTab.Emulation, SettingsTab.Audio, SettingsTab.OnScreen, SettingsTab.Saves)

/**
 * Settings' tab row, also Game settings' Video, Emulation and Audio and a game's achievement sets: L1 / R1 move along
 * it, a tap picks one, and the D-pad reaches it ([TabRow]: Up from the page, ◀ ▶, A opens). [onFocused]: a tab has focus.
 */
@Composable
internal fun SettingsTabs(
    labels: List<String>, on: Int,
    /** A count after each label, dimmer (a game's set tabs: "Bonus 48"). */
    counts: List<Int?> = emptyList(),
    /** Tabs with a dot after the label (a set with an active challenge). */
    dots: Set<Int> = emptySet(),
    onFocused: ((Boolean) -> Unit)? = null,
    /** The tab that has focus, for the panel's help (F5). */
    onTabFocused: ((Int) -> Unit)? = null,
    /** Focuses the tab in use: a chip above the row points its Down here. */
    entry: androidx.compose.ui.focus.FocusRequester? = null,
    /** Where Up from a tab goes (chips above the row that Compose's search passes over). */
    up: androidx.compose.ui.focus.FocusRequester? = null,
    onTap: (Int) -> Unit,
) {
    val c = JoeyTheme.colors
    // More tabs than the width holds (eight since Library): the row scrolls, keeping the one in use
    // in view, and a label never wraps or shrinks.
    val bring = remember(labels.size) { List(labels.size) { androidx.compose.foundation.relocation.BringIntoViewRequester() } }
    // A tab comes into view with 8 dp to spare each side, so its focus outline shows at the row's ends.
    val sizes = remember(labels.size) { IntArray(labels.size) }
    val spare = with(androidx.compose.ui.platform.LocalDensity.current) { 8.dp.toPx() }
    suspend fun show(i: Int) {
        val w = sizes.getOrNull(i) ?: return
        bring[i].bringIntoView(androidx.compose.ui.geometry.Rect(-spare, 0f, w + spare, 1f))
    }
    val scope = rememberCoroutineScope()
    LaunchedEffect(on) { if (on in labels.indices) show(on) }
    com.joeysretro.joey64.launcher.components.TabRow(labels.size, on,
        Modifier.fillMaxWidth().tabScroll(rememberScrollState()).padding(top = 6.dp, bottom = 8.dp), onFocused, entry, up, onTap) { i, m ->
            val label = labels[i]
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier
                .bringIntoViewRequester(bring[i])
                .onSizeChanged { sizes[i] = it.width }
                .onFocusChanged { if (it.isFocused) { onTabFocused?.invoke(i); scope.launch { show(i) } } }
                .then(m)
                .then(if (i in dots) Modifier.semantics { stateDescription = "Active challenge" } else Modifier)
                .then(if (i == on) Modifier.background(c.chip, RoundedCornerShape(6.dp)) else Modifier)
                .padding(horizontal = 12.dp, vertical = 4.dp)) {
                val count = counts.getOrNull(i)
                val text = if (count == null) androidx.compose.ui.text.AnnotatedString(label) else androidx.compose.ui.text.buildAnnotatedString {
                    append(label)
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = if (i == on) c.textSecondary else c.textDim, fontWeight = androidx.compose.ui.text.font.FontWeight.Normal))
                    append("  $count")
                    pop()
                }
                Text(text, style = JoeyTheme.type.tab, color = if (i == on) c.text else c.textSecondary, maxLines = 1, softWrap = false)
                if (i in dots) Box(Modifier.padding(start = 6.dp).size(7.dp).background(c.tagChallenge, androidx.compose.foundation.shape.CircleShape))
            }
    }
}

/**
 * About (approved About mockup, 2026-11-05: scratchpad build_about.py and build_update.py).
 * Left column: the app, Version (touch only: seven taps switch testing builds), Check for
 * updates, Core, Renderer, Device, Copy device info. Right column: the licence, and what's new in
 * this version when it came through the updater (the Updated toast points here). The Open-source
 * licences list and the credits for box art, the game list and cheats come with those features.
 */
@Composable
private fun AboutTab(updates: UpdateModel, onHints: (List<Hint>) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val landing = LocalFocusLanding.current
    val inputMode = LocalInputModeManager.current
    val c = JoeyTheme.colors
    val s = JoeyTheme.spacing
    val row by updates.row.collectAsStateWithLifecycle()
    val testing by updates.testing.collectAsStateWithLifecycle()
    var focused by remember { mutableStateOf("chk") }
    var copied by remember { mutableStateOf(false) }
    // The popup open over About: "oss" (the licences list), "gpl" (Joey64's licence) or "reports" (Send reports).
    var open by remember { mutableStateOf<String?>(null) }
    var reportsOn by remember { mutableStateOf(com.joeysretro.joey64.reports.ReportPrefs.on(context)) }
    var askStates by remember { mutableStateOf(com.joeysretro.joey64.staterequest.StateRequests.asking(context)) }
    // "Checked 10 minutes ago" stays true as time passes.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }
    val info = remember { AboutInfo.read(context) }
    val scope = rememberCoroutineScope()
    val logSessions = remember { com.joeysretro.joey64.LogFiles.sessionCount(context) }

    val aboutHints = when (focused) {
        "chk" -> if (row == RowState.Checking) listOf(Hint("B", "Back")) else listOf(Hint("A", "Check"), Hint("B", "Back"))
        "copy" -> listOf(Hint("A", "Copy"), Hint("B", "Back"))
        "logs" -> listOf(Hint("A", "Share"), Hint("B", "Back"))
        "gpl", "oss" -> listOf(Hint("A", "Read"), Hint("B", "Back"))
        "rep", "ask" -> listOf(Hint("A", "Change"), Hint("B", "Back"))
        "src" -> listOf(Hint("A", "Open"), Hint("B", "Back"))
        else -> listOf(Hint("B", "Back"))
    }
    val (aboutTitle, aboutText) = when (focused) {
        "chk" -> stringResource(R.string.audit_about_update) to checkText(row, testing, updates.installed)
        "core" -> stringResource(R.string.audit_about_core) to stringResource(R.string.about_core_help, info.coreDetail)
        "rdr" -> stringResource(R.string.audit_about_renderer) to stringResource(R.string.about_renderer_help)
        "dev" -> stringResource(R.string.audit_about_device) to info.deviceDetail
        "rep" -> stringResource(R.string.audit_about_send) to stringResource(R.string.about_reports_help)
        "ask" -> stringResource(R.string.about_ask) to stringResource(R.string.about_ask_help)
        "gpl" -> stringResource(R.string.about_free) to stringResource(R.string.about_license_help)
        // The core is GPL code we changed, so its source is named too (code audit 3, M25).
        "src" -> stringResource(R.string.about_source) to stringResource(R.string.about_source_help, JOEY64_LICENCE.url, info.coreSource)
        "oss" -> stringResource(R.string.about_oss) to stringResource(R.string.about_oss_help)
        "art" -> stringResource(R.string.about_art) to stringResource(R.string.about_art_help)
        "db" -> stringResource(R.string.about_games) to stringResource(R.string.about_games_help)
        "cht" -> stringResource(R.string.about_cheats) to stringResource(R.string.about_cheats_help)
        "ctl" -> stringResource(R.string.about_controllers) to stringResource(R.string.about_controls_help)
        "logs" -> stringResource(R.string.audit_about_logs) to stringResource(R.string.about_logs_help)
        else -> stringResource(R.string.audit_about_copy) to stringResource(R.string.about_copy_help)
    }
    // One list with the panel beside it (approved 2026-11-11).
    val aboutPanel = com.joeysretro.joey64.launcher.components.rememberListPanel()
    com.joeysretro.joey64.launcher.components.ListPanel(aboutPanel,
        com.joeysretro.joey64.launcher.components.PanelInfo(aboutTitle, aboutText), aboutHints, onHints, modifier) {
        run {
            Row(Modifier.padding(start = 8.dp, top = 2.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.rail_logo), contentDescription = null, modifier = Modifier.size(52.dp))
                Column(Modifier.padding(start = 14.dp)) {
                    Text("Joey64", style = JoeyTheme.type.popupTitle, color = c.text)
                    Text(stringResource(R.string.later_about_platform), style = JoeyTheme.type.note, color = c.textDim)
                }
            }
            // A tap leaves nothing focused, and Compose won't focus a row in touch mode: back to
            // controller mode, then focus goes to Check for updates, as the mockup shows.
            VersionRow(updates, testing) { inputMode.requestInputMode(InputMode.Keyboard); landing?.arm() }
            JoeyRow(stringResource(R.string.audit_about_update), modifier = Modifier.initialFocus(), sideways = true, onFocused = { if (it) focused = "chk" },
                trailing = { f -> CheckValue(row, updates.lastCheck, now, f) }) { updates.checkNow() }
            JoeyRow(stringResource(R.string.audit_about_core), value = info.core, sideways = true, onFocused = { if (it) focused = "core" })
            JoeyRow(stringResource(R.string.audit_about_renderer), value = AboutInfo.renderer(context), sideways = true, onFocused = { if (it) focused = "rdr" })
            JoeyRow(stringResource(R.string.audit_about_device), value = info.device, sideways = true, onFocused = { if (it) focused = "dev" })
            JoeyRow(stringResource(R.string.audit_about_copy), value = if (copied) stringResource(R.string.about_copied) else null, sideways = true, onFocused = { if (it) focused = "copy" }) {
                val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clip.setPrimaryClip(ClipData.newPlainText("Joey64 device info", AboutInfo.report(context, info)))
                copied = true
            }
            // Share logs (Joey 2026-11-10: in Settings › About): the kept sessions' logs in one zip, through Android's share sheet.
            JoeyRow(stringResource(R.string.audit_about_logs), value = pluralStringResource(R.plurals.about_log_sessions, logSessions, logSessions), sideways = true,
                onFocused = { if (it) focused = "logs" }) { shareLogs(context, scope) }
            // Reports (approved reports mockup 2026-11-08, screen 1): at the top of the right column.
            SectionLabel(stringResource(R.string.audit_about_reports))
            JoeyRow(stringResource(R.string.audit_about_send), value = stringResource(R.string.about_more, stringResource(if (reportsOn) R.string.value_on else R.string.value_off)), sideways = true, onFocused = { if (it) focused = "rep" }) { open = "reports" }
            // State requests' way back from Don't ask again (approved mockup 2026-11-12, screen 4): A switches it.
            JoeyRow(stringResource(R.string.about_ask), value = stringResource(if (askStates) R.string.value_on else R.string.value_off), sideways = true, onFocused = { if (it) focused = "ask" }) {
                askStates = !askStates
                com.joeysretro.joey64.staterequest.StateRequests.setAsking(context, askStates)
            }
            SectionLabel(stringResource(R.string.about_license))
            JoeyRow(stringResource(R.string.about_free), value = stringResource(R.string.about_gpl), sideways = true, onFocused = { if (it) focused = "gpl" }) { open = "gpl" }
            JoeyRow(stringResource(R.string.about_source), value = stringResource(R.string.about_github), sideways = true, onFocused = { if (it) focused = "src" }) {
                try { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, "https://${JOEY64_LICENCE.url}".toUri())) }
                catch (e: Exception) { /* no browser */ }
            }
            SectionLabel(stringResource(R.string.about_credits))
            JoeyRow(stringResource(R.string.about_oss), value = "${OSS_ENTRIES.size} ›", sideways = true, onFocused = { if (it) focused = "oss" }) { open = "oss" }
            JoeyRow(stringResource(R.string.about_art), value = "ScreenScraper", sideways = true, onFocused = { if (it) focused = "art" })
            JoeyRow(stringResource(R.string.about_games), value = "No-Intro · libretro", sideways = true, onFocused = { if (it) focused = "db" })
            JoeyRow(stringResource(R.string.about_cheats), value = "Project64 · RMG · FZ · libretro", sideways = true, onFocused = { if (it) focused = "cht" })
            JoeyRow(stringResource(R.string.about_controllers), value = "SDL · RetroArch", sideways = true, onFocused = { if (it) focused = "ctl" })
            // The notes of the release this build came from, kept when the updater downloaded it.
            val notes = remember { AppUpdates.notes(context, updates.installed) }
            if (!notes.isNullOrBlank()) {
                SectionLabel(stringResource(R.string.about_new, updates.installed))
                Text(notes, style = JoeyTheme.type.note, color = c.textSecondary,
                    modifier = Modifier.padding(horizontal = s.rowPadH), maxLines = 8,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
    }
    when (open) {
        "oss" -> OssListPopup { open = null }
        "gpl" -> LicenceTextPopup(JOEY64_LICENCE) { open = null }
        "reports" -> SendReportsPopup(reportsOn, onDismiss = { open = null },
            onSet = { on -> com.joeysretro.joey64.reports.ReportPrefs.setOn(context, on); reportsOn = on; open = null },
            onResetId = { com.joeysretro.joey64.reports.ReportPrefs.newId(context) })
    }
}

/**
 * Zips the kept session logs off the main thread and hands the zip to Android's share sheet. A press while one is being
 * made is ignored: two zipped into the same file at once could share a broken zip (code audit 3, p2 L12).
 */
private var sharingLogs = false

private fun shareLogs(context: Context, scope: kotlinx.coroutines.CoroutineScope) {
    if (sharingLogs) return
    sharingLogs = true
    scope.launch {
        try {
            val uri = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val zip = com.joeysretro.joey64.LogFiles.zip(context)
                    androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".launch", zip)
                }.getOrNull()
            } ?: return@launch
            val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("application/zip")
                .putExtra(android.content.Intent.EXTRA_STREAM, uri).putExtra(android.content.Intent.EXTRA_SUBJECT, "Joey64 logs")
                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            runCatching { context.startActivity(android.content.Intent.createChooser(send, null).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
        } finally {
            sharingLogs = false
        }
    }
}

/** Version and build number; seven taps switch testing builds on or off (from the third, it counts down). */
@Composable
private fun VersionRow(updates: UpdateModel, testing: Boolean, onTap: () -> Unit) {
    val c = JoeyTheme.colors
    var taps by remember { mutableIntStateOf(0) }
    var lastTap by remember { mutableLongStateOf(0L) }
    val base = "${updates.installed} (${updates.installedCode})"
    val left = TAPS - taps
    val value = when {
        taps >= 3 -> pluralStringResource(
            if (testing) R.plurals.about_disable_testing else R.plurals.about_enable_testing, left, base, left,
        )
        testing -> stringResource(R.string.about_testing_status, base)
        else -> base
    }
    InfoRow(stringResource(R.string.audit_about_version), value, valueColor = if (taps >= 3 || testing) c.gold else null) {
        val t = SystemClock.elapsedRealtime()
        if (t - lastTap > 3000) taps = 0
        lastTap = t
        onTap()
        taps++
        if (taps >= TAPS) { taps = 0; updates.toggleTesting() }
    }
}

private const val TAPS = 7

@Composable
private fun CheckValue(row: RowState, lastCheck: Long, now: Long, focused: Boolean) {
    val c = JoeyTheme.colors
    when (row) {
        RowState.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(13.dp), color = rowTextColor(c, focused, c.value), strokeWidth = 2.dp)
            Text(stringResource(R.string.about_checking), style = JoeyTheme.type.rowValue, color = rowTextColor(c, focused, c.value), modifier = Modifier.padding(start = 6.dp))
        }
        RowState.UpToDate -> Text(stringResource(R.string.about_current), style = JoeyTheme.type.rowValue, color = rowTextColor(c, focused, c.good))
        RowState.Failed -> Text(stringResource(R.string.later_about_failed), style = JoeyTheme.type.rowValue, color = rowTextColor(c, focused, c.error))
        RowState.Idle -> Text(checkedAgo(lastCheck, now), style = JoeyTheme.type.rowValue, color = rowTextColor(c, focused, c.value))
    }
}

@Composable
private fun checkedAgo(last: Long, now: Long): String {
    if (last <= 0) return stringResource(R.string.about_never_checked)
    val min = (now - last) / 60_000
    return when {
        min < 1 -> stringResource(R.string.about_just_checked)
        min < 60 -> pluralStringResource(R.plurals.about_checked_minutes, (min).toInt(), min)
        min < 48 * 60 -> pluralStringResource(R.plurals.about_checked_hours, (min / 60).toInt(), min / 60)
        else -> pluralStringResource(R.plurals.about_checked_days, (min / (24 * 60)).toInt(), min / (24 * 60))
    }
}

@Composable
private fun checkText(row: RowState, testing: Boolean, installed: String) = when (row) {
    RowState.Checking -> stringResource(R.string.about_contacting)
    RowState.UpToDate -> if (testing) stringResource(R.string.about_current_test, installed)
        else stringResource(R.string.about_current_public, installed)
    RowState.Failed -> stringResource(R.string.later_about_failed_help)
    RowState.Idle -> if (testing) stringResource(R.string.about_testing_help)
        else stringResource(R.string.about_check_schedule)
}

/** What About shows about this build and device. */
private data class AboutInfo(val core: String, val coreDetail: String, val coreSource: String, val device: String, val deviceDetail: String) {
    companion object {
        fun read(context: Context): AboutInfo {
            val lines = try { context.assets.open("core-version.txt").bufferedReader().readLines() } catch (e: Exception) { emptyList() }
            fun field(k: String) = lines.firstOrNull { it.startsWith("$k:") }?.substringAfter(':')?.trim().orEmpty()
            val commit = field("commit").substringBefore(' ')
            val repo = field("repo").substringAfterLast('/').ifEmpty { "joey64-core" }
            val core = if (commit.isEmpty()) repo else "$repo $commit"
            val branch = field("branch")
            // The bundled core's source: its repo at the commit bundle-core.sh wrote down.
            val coreRepo = "github.com/" + field("repo").ifEmpty { "JoeysRetroHandhelds/joey64-core" }
            val coreSource = if (commit.isEmpty()) coreRepo else "$coreRepo, commit ${commit.take(7)}"
            val soc = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN } else null
            val device = "${name()} · Android ${Build.VERSION.RELEASE}"
            return AboutInfo(
                core = core,
                coreDetail = if (branch.isEmpty()) core else "$core, branch $branch",
                coreSource = coreSource,
                device = device,
                deviceDetail = listOfNotNull(name(), soc, "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})").joinToString(", ") + ".",
            )
        }

        private fun maker() = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }

        /** "AYN Thor", not "AYN AYN Thor": many models already start with the maker's name. */
        private fun name() = if (Build.MODEL.startsWith(Build.MANUFACTURER, ignoreCase = true)) Build.MODEL else "${maker()} ${Build.MODEL}"

        /** The renderer MainActivity picked at the last game start, or a note that none has run yet. */
        fun renderer(context: Context): String = when (context.getSharedPreferences("device", Context.MODE_PRIVATE).getString("renderer", null)) {
            "parallel" -> "parallel-RDP · Vulkan"
            "gliden64" -> "GLideN64 · OpenGL ES"
            else -> context.getString(R.string.about_renderer_after_play)
        }

        fun report(context: Context, info: AboutInfo): String = listOf(
            "Joey64 ${AppUpdates.installedVersion(context)} (${AppUpdates.installedCode(context)}), commit ${BuildConfig.GIT_COMMIT}${if (BuildConfig.GIT_DIRTY) " (changed)" else ""}",
            "Core: ${info.coreDetail}",
            "Renderer: ${renderer(context)}",
            "Device: ${info.deviceDetail}",
            "Testing builds: ${if (AppUpdates.testing(context)) "on" else "off"}",
        ).joinToString("\n")
    }
}
