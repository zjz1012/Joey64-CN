package com.joeysretro.joey64.launcher.screens

import androidx.compose.ui.res.stringResource
import com.joeysretro.joey64.launcher.components.PopupRows
import com.joeysretro.joey64.launcher.components.TwoColumns
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.joeysretro.joey64.launcher.components.tabScroll
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.joeysretro.joey64.JLog
import com.joeysretro.joey64.R
import com.joeysretro.joey64.controls.AutoMap
import com.joeysretro.joey64.controls.ControlsEditor
import com.joeysretro.joey64.controls.ControlsStore
import com.joeysretro.joey64.controls.DeviceChoice
import com.joeysretro.joey64.controls.FastForwardMode
import com.joeysretro.joey64.controls.Hotkeys
import com.joeysretro.joey64.controls.HotkeyAction
import com.joeysretro.joey64.controls.InputNames
import com.joeysretro.joey64.controls.N64Button
import com.joeysretro.joey64.controls.PadDevices
import com.joeysretro.joey64.controls.PadInput
import com.joeysretro.joey64.controls.Pak
import com.joeysretro.joey64.controls.GameBoyFiles
import com.joeysretro.joey64.controls.RumbleOn
import com.joeysretro.joey64.controls.PakDb
import com.joeysretro.joey64.controls.PlayerSetup
import com.joeysretro.joey64.controls.QuitTo
import com.joeysretro.joey64.controls.SlowMode
import com.joeysretro.joey64.controls.StickSource
import com.joeysretro.joey64.launcher.components.ButtonRow
import com.joeysretro.joey64.launcher.components.Hint
import com.joeysretro.joey64.launcher.components.JoeyButton
import com.joeysretro.joey64.launcher.components.JoeyDialog
import com.joeysretro.joey64.launcher.components.JoeyRow
import com.joeysretro.joey64.launcher.components.LocalFocusLanding
import com.joeysretro.joey64.launcher.components.PageChip
import com.joeysretro.joey64.launcher.components.PopupDivider
import com.joeysretro.joey64.launcher.components.PopupNote
import com.joeysretro.joey64.launcher.components.PopupTitle
import com.joeysretro.joey64.launcher.components.PopupInfoNote
import com.joeysretro.joey64.launcher.components.PopupWarnNote
import com.joeysretro.joey64.launcher.components.DescriptionLine
import com.joeysretro.joey64.launcher.components.SectionLabel
import com.joeysretro.joey64.launcher.components.TabChip
import com.joeysretro.joey64.launcher.components.initialFocus
import com.joeysretro.joey64.launcher.controls.CaptureInput
import com.joeysretro.joey64.launcher.controls.Control
import com.joeysretro.joey64.launcher.controls.ControlBus
import com.joeysretro.joey64.launcher.data.LibraryDb
import com.joeysretro.joey64.launcher.data.LibraryGame
import com.joeysretro.joey64.launcher.library.GameLauncher
import com.joeysretro.joey64.launcher.theme.JoeyTheme
import com.joeysretro.joey64.states.GameStates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Controls (plan, Phase 4; approved mockups 1-11, Joey 2026-11-06). One page whose rows follow the
 * player picked with L / R: the Controller row first, then the N64 buttons, the D-pad and C button
 * groups (one row each, A opens the four directions: "Split" when they're not one thing), the stick,
 * its dead zone and the pak. The chips at the top: All games or one game, Hotkeys, Auto map, View
 * controller. Everything is saved as it changes (`files/controls/`, [ControlsStore]).
 *
 * Hosted by the launcher's rail ([ControlsScreen]) and by Game settings ([GameControlsPage]), in the
 * library or over the paused game, set to that game. The host passes the launcher's buttons in
 * through [ControlsSink] (X, Y, L / R) and asks it about B first.
 */
class ControlsSink {
    var onControl: (Control) -> Boolean = { false }
    /** B / Back: true when the page took it (closed a sub-page), false to close the page. */
    var onBack: () -> Boolean = { false }
}

/** Controls on the launcher's rail. */
@Composable
fun ControlsScreen(onHints: (List<Hint>) -> Unit, onClose: () -> Unit) {
    val sink = remember { ControlsSink() }
    BackHandler { if (!sink.onBack()) onClose() }
    DisposableEffect(Unit) {
        val handler: (Control) -> Boolean = { sink.onControl(it); true }
        ControlBus.push(handler)
        onDispose { ControlBus.pop(handler) }
    }
    val landing = LocalFocusLanding.current
    LaunchedEffect(Unit) { landing?.arm() }
    ControlsContent(game = null, gameTitle = null, inGame = false, sink = sink, onHints = onHints)
}

/** Controls set to one game, opened from Game settings at [player] (a changed "Player 2 · ..." row). B there goes back to Game settings.
 *  [inGame]: over the paused game (the pause menu's Game settings), so the touch editor shows the paused frame. */
@Composable
fun GameControlsPage(saveName: String, title: String, player: Int, sink: ControlsSink, onHints: (List<Hint>) -> Unit, inGame: Boolean = false) =
    ControlsContent(game = saveName, gameTitle = title, inGame = inGame, sink = sink, onHints = onHints, startPlayer = player)

private sealed interface Popup {
    data object Controller : Popup
    data object AutoConfirm : Popup
    data class OnePress(val layouts: List<AutoMap.Layout>) : Popup
    /** [back]: the popup to return to once a button is picked (Fast-forward's and Quit game's Button). */
    data class Remap(val target: Target, val back: Popup? = null) : Popup
    /** What presses one N64 button, on a narrow screen (no panel there; approved multimap mockup B1's card). */
    data class Inputs(val b: N64Button) : Popup
    /** The Hotkeys page's Fast-forward and Quit game rows (approved popups, 2026-11-07); [row] has focus on return. */
    data class FastForward(val row: String = "button") : Popup
    data object FfMode : Popup
    /** Slow motion and Rewind (approved Slow motion and Rewind mockup, 2026-11-08), Fast-forward's shape. */
    data class SlowMotion(val row: String = "button") : Popup
    data object SlowModeChoice : Popup
    data class Rewind(val row: String = "button") : Popup
    data object RewindBack : Popup
    data object RewindSteps : Popup
    data class QuitGame(val row: String = "button") : Popup
    /** Any other hotkey row (approved hotkeys mockup 2026-11-07): Button and Needs the hotkey button. */
    data class Hotkey(val action: HotkeyAction, val row: String = "button") : Popup
    data object QuitTo : Popup
    data object Stick : Popup
    /** Stick feel (approved mockup 2026-11-07); [row] has focus on return from a row's choices. */
    data class StickFeel(val row: String = com.joeysretro.joey64.controls.StickFeel.RANGE) : Popup
    data class FeelChoice(val row: String) : Popup
    data object PakChoice : Popup
    /** Approved paks mockup 2026-11-08 (scratchpad build_paks2.py): Rumble on, the Transfer Pak setup and its lists. */
    data object RumbleOnChoice : Popup
    data class TransferSetup(val row: String = "game") : Popup
    data object GbGame : Popup
    data object GbSave : Popup
    /** Game Boy folders (approved Game Boy folder mockup 2026-11-08); B goes back to the list it came from. */
    data class GbFolders(val games: Boolean) : Popup
    data object Games : Popup
    data object PickGame : Popup
    data object Diagram : Popup
    /** Hold for C buttons' choices (approved stickless mockup 2026-11-13, screen 4). */
    data object CHold : Popup
    /** Start: Reset tab for the player on screen (approved mockup B, 2026-11-07). */
    data object ResetPlayer : Popup
    /** Controls extras (approved mockup 2026-11-08): Tap to hold, Macros, Profiles. */
    data object Tap : Popup
    /** Turbo (approved mockup 2026-11-08, scratchpad build_turbo.py). */
    data object Turbo : Popup
    data object Macros : Popup
    data object Profiles : Popup
    /** Touch controls (approved mockup 2026-11-09): a row's choices (Show, Hide when not touched, Stick), the resets, All games ›. */
    data class TouchChoice(val row: String) : Popup
    data object TouchResetLayouts : Popup
    data object TouchResetPage : Popup
    data object TouchGames : Popup
    data object TouchPickGame : Popup
    /** Start: Reset tab on Connecting. */
    data object ResetConnecting : Popup
}

/** What a remap popup sets. */
private sealed interface Target {
    /** [slot]: null replaces everything on [b] with one button (Change); an index replaces that one; [ADD] adds one. */
    data class Button(val b: N64Button, val slot: Int? = null) : Target
    data object HotkeyButton : Target
    data class Hotkey(val action: HotkeyAction) : Target
    /** Hold for C buttons' Press a button… */
    data object CHold : Target
}

private const val DPAD = "DPad"
/** [Target.Button]'s slot for Add a button. */
private const val ADD = -1

/** An N64 button as Controls names it: "A", "D-pad up", "C left". */
private fun buttonName(b: N64Button) = when (b) {
    in N64Button.DPAD -> "D-pad ${b.label.lowercase()}"
    in N64Button.C -> "C ${b.label.lowercase()}"
    else -> b.label
}
private val DPAD_KEYS = setOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)
private const val CGROUP = "C"
private val DEAD_ZONES = listOf(0, 5, 10, 15, 20, 25, 30)
private val STRENGTHS = PlayerSetup.RUMBLE_STRENGTHS

@Composable
private fun ControlsContent(game: String?, gameTitle: String?, inGame: Boolean, sink: ControlsSink, onHints: (List<Hint>) -> Unit, startPlayer: Int = 0) {
    val context = LocalContext.current
    val c = JoeyTheme.colors
    val s = JoeyTheme.spacing
    val store = remember { ControlsStore(context) }
    remember(store) {
        if (store.hasAll()) PadDevices.fixStickless(store.all())?.let { store.saveAll(it); JLog.i(TAG, "controls: this device has no sticks, moved to the stickless setup") }
        PadDevices.fixToggleFaceOnce(store) { JLog.i(TAG, it) }
    }
    LaunchedEffect(Unit) {
        val first = PadDevices.firstSet(com.joeysretro.joey64.launcher.layout.Tv.isTv(context))
        if (!store.hasAll()) store.saveAll(first) else store.fillButtonsFrom(first)
    }
    var target by remember { mutableStateOf(game) }
    var targetTitle by remember { mutableStateOf(gameTitle) }
    val editor = remember(target) {
        ControlsEditor(store, target) { setup -> PadDevices.autoSetup(PadDevices.deviceFor(setup.device), setup.device, keep = null) }
    }
    var version by remember { mutableIntStateOf(0) }
    fun edit(block: () -> Unit) { block(); version++ }
    var player by remember { mutableIntStateOf(startPlayer) }
    var hotkeysOpen by remember { mutableStateOf(false) }
    // Connecting, the tab after Hotkeys (approved newpad3 mockup 2026-11-17): the same for every game and player.
    var connectingOpen by remember { mutableStateOf(false) }
    /** The tab in use: Player 1-4, Hotkeys, Connecting. */
    fun tabNow() = if (connectingOpen) CONNECTING_TAB else if (hotkeysOpen) HOTKEYS_TAB else player
    // Controls › Touch controls (approved mockup 2026-11-09): a page of its own from Player 1's chip, and its layout editor.
    var touchOpen by remember { mutableStateOf(false) }
    var touchEdit by remember { mutableStateOf<Boolean?>(null) }
    val touchStore = remember { com.joeysretro.joey64.touch.TouchStore(context) }
    var touchVer by remember { mutableIntStateOf(0) }
    val touchNow = remember(target, touchVer) { touchStore.forGame(target) }
    val touchBase = remember(target, touchVer) { if (target == null) com.joeysretro.joey64.touch.TouchSettings() else touchStore.all() }
    fun setTouch(t: com.joeysretro.joey64.touch.TouchSettings) { touchStore.save(target, t); touchVer++ }
    // Renames and deletes made while the layout editor is open, for the layout it saves at Done.
    var macroRenames by remember { mutableStateOf(mapOf<String, String>()) }
    var macroRemoved by remember { mutableStateOf(setOf<String>()) }
    /** A player's macros changed; player 1's Macro buttons follow a rename or delete (code audit 4, D-M3). */
    fun setMacros(p: Int, setup: com.joeysretro.joey64.controls.PlayerSetup, m: List<com.joeysretro.joey64.controls.Macro>) {
        val old = setup.macros.map { it.name }
        edit { editor.set(p, setup.copy(macros = m)) }
        if (p != 0) return
        val new = m.map { it.name }
        if (old.size == new.size) old.zip(new).filter { (a, b) -> a != b }.forEach { (a, b) ->
            macroRenames = macroRenames.mapValues { (_, v) -> if (v == a) b else v } + (a to b) }
        macroRemoved = macroRemoved + ((old.toSet() - new.toSet()) - macroRenames.keys)
        touchStore.macrosChanged(old, new) { save -> store.forGame(save).players[0].macros.map { it.name } }
        touchVer++
    }
    var popup by remember { mutableStateOf<Popup?>(null) }
    var focused by remember { mutableStateOf("Controller") }
    var connectVer by remember { mutableIntStateOf(0) }
    var open by remember { mutableStateOf(setOf<String>()) }
    fun openTab(n: Int) { hotkeysOpen = n == HOTKEYS_TAB; connectingOpen = n == CONNECTING_TAB; if (n < HOTKEYS_TAB) player = n; open = emptySet() }
    // Devices change while the page is open (a pad connects): read again whenever a popup closes.
    val pads = remember(popup, version) { PadDevices.pads() }

    @Suppress("UNUSED_EXPRESSION") version // edits recompose through it
    val shown = editor.shown
    val setup = shown.players[player]
    val dev = remember(setup.device, pads) { PadDevices.deviceFor(setup.device) }
    val face = remember(dev) { faceFor(dev) }
    // N64-shaped pads: their C buttons read "C ↑", not "R stick ↑" (5g option A, Joey 2026-11-28).
    val cn = remember(dev) { dev?.let { InputNames.cNames(PadDevices.layouts(it).firstOrNull()) } }
    // No sticks on this device's own pad (approved stickless mockup 2026-11-13).
    val stickless = remember(dev) { PadDevices.noSticks(dev) }
    val off = setup.device == DeviceChoice.None
    val changed = editor.changed(player)

    // Auto pak on a game says which pak it picks.
    var autoPak by remember(target) { mutableStateOf<Pak?>(null) }
    // A game with no Rumble Pak support that uses the Controller Pak: Rumble Pak is greyed (PakDb.resolve).
    var cpOnly by remember(target) { mutableStateOf(false) }
    // The Game Boy games this game's Transfer Pak takes (TransferPakDb); null: any.
    var tpakGroup by remember(target) { mutableStateOf<String?>(null) }
    LaunchedEffect(target) {
        val t = target ?: return@LaunchedEffect
        withContext(Dispatchers.IO) {
            try {
                val game = LibraryDb.get(context).gameWithFile(t, GameStates::saveNameOf)
                val md5 = game?.md5
                autoPak = PakDb.auto(PakDb.load(context), PakDb.loadTransferAuto(context), md5)
                cpOnly = PakDb.controllerOnly(PakDb.loadControllerOnly(context), md5)
                tpakGroup = com.joeysretro.joey64.controls.TransferPakDb.groupOf(com.joeysretro.joey64.controls.TransferPakDb.load(context), md5)
            } catch (e: Exception) { JLog.e(TAG, "Auto pak: can't look up $t: $e") }
        }
    }

    // ---- the launcher's buttons ----
    val current by rememberUpdatedState(Triple(focused, player, hotkeysOpen))
    // The player page's list panel, here so X inside a button's list removes the focused input.
    val panel = com.joeysretro.joey64.launcher.components.rememberListPanel()
    val touchPage by rememberUpdatedState(touchOpen)
    // A tab change from a row lands on the new tab's first row (as Settings does); from the tab row focus stays there.
    // Without it R2 onto Hotkeys left focus on the top bar (Odin 2 Portal 2026-11-13).
    val tabLanding = LocalFocusLanding.current
    sink.onControl = { control ->
        val (row, p, hk) = current
        if (touchPage) when (control) {
            Control.TabPrev, Control.TabNext, Control.PagePrev, Control.PageNext, Control.Extra -> true
            Control.Search -> {
                when (row) {
                    "Tap", "Macros" -> if (target != null) edit { resetRow(editor, 0, row) }
                    "tResetLayouts", "tChipGame", "tChipEdit" -> {}
                    else -> setTouch(touchNow.rowFrom(row, touchBase))
                }
                true
            }
            Control.Options -> { popup = Popup.TouchResetPage; true }
            else -> false
        } else if (connectingOpen) when (control) {
            Control.TabPrev, Control.PagePrev -> { if (row != "tabs") tabLanding?.arm(); openTab((tabNow() + TAB_COUNT - 1) % TAB_COUNT); true }
            Control.TabNext, Control.PageNext -> { if (row != "tabs") tabLanding?.arm(); openTab((tabNow() + 1) % TAB_COUNT); true }
            // Its two rows have nothing to clear or reset one by one; Start resets the tab.
            Control.Extra, Control.Search -> true
            Control.Options -> { popup = Popup.ResetConnecting; true }
            else -> false
        } else when (control) {
            // L2 / R2 too (Joey 2026-11-13): Player 1-4, Hotkeys and Connecting; in the launcher L1 / R1 move along the top bar.
            Control.TabPrev, Control.PagePrev -> { if (row != "tabs") tabLanding?.arm(); openTab((tabNow() + TAB_COUNT - 1) % TAB_COUNT); true }
            Control.TabNext, Control.PageNext -> { if (row != "tabs") tabLanding?.arm(); openTab((tabNow() + 1) % TAB_COUNT); true }
            Control.Extra -> {
                val b = N64Button.entries.firstOrNull { it.name == row }
                if (!hk && b != null && panel.isInside) {
                    // Inside the button's list: X removes the focused input; the last one stays (X on the row clears it).
                    val s = editor.shown.players[p]
                    val i = panel.focusedChoice
                    if (s.inputs(b).size > 1 && i in s.inputs(b).indices) { edit { editor.set(p, s.withRemoved(b, i)) }; panel.reland() }
                } else edit { if (hk) clearHotkey(editor, row) else clearRow(editor, p, row) }
                true
            }
            // Tap to hold and Macros: Y is Use All games on a game; on All games they have no default but none.
            Control.Search -> { if (!(row in EXTRA_ROWS && target == null)) edit { if (hk) resetHotkey(editor, row) else resetRow(editor, p, row) }; true }
            Control.Options -> { if (!hk && editor.shown.players[p].device != DeviceChoice.None) popup = Popup.ResetPlayer; true }
            else -> false
        }
    }
    sink.onBack = {
        if (touchOpen) { touchOpen = false; focused = "chipTouch"; true }
        else false
    }

    // ---- hints ----
    val backLabel = "Back"
    val ctlHints = (when {
            focused == "chipTouch" -> listOf(Hint("A", "Open"), Hint("B", backLabel))
            focused == "tabs" -> listOf(Hint("A", "Open"), Hint("B", backLabel))
            // The list panel adds "▶ Choices" after A.
            connectingOpen -> listOf(Hint("A", "Change"), Hint("Start", "Reset tab"), Hint("B", backLabel))
            hotkeysOpen -> listOf(Hint("A", if (focused == "hkFastForward" || focused == "hkQuit") "Open" else "Change"), Hint("X", "Clear"),
                Hint("Y", "Reset to default"), Hint("B", "Back"))
            focused.startsWith("chip") -> listOf(Hint("A", "Select"), Hint("B", backLabel))
            focused == "DeadZone" || (focused == "RumbleStrength" && !off) -> listOf(Hint("◀▶", "Change"), Hint("Y", if (target == null) "Reset to default" else "Use global"),
                Hint("B", backLabel))
            focused == "Controller" -> listOf(Hint("A", "Change"), Hint("B", backLabel))
            // Pak and Rumble on: nothing for X to clear (approved paks mockup screen 1's hints).
            (focused == "Pak" || focused == "RumbleOn") && !off -> listOf(Hint("A", "Change"),
                Hint("Y", if (target == null) "Reset to default" else "Use global"), Hint("B", backLabel))
            focused == "StickFeel" && !off -> listOf(Hint("A", "Open"), Hint("Y", if (target == null) "Reset to default" else "Use global"),
                Hint("B", backLabel))
            off -> listOf(Hint("B", backLabel))
            focused in EXTRA_ROWS -> listOfNotNull(Hint("A", "Change"), if (target == null) null else Hint("Y", "Use global"),
                Hint("B", backLabel))
            else -> listOf(Hint("A", "Change"), Hint("X", "Clear"), Hint("Y", if (target == null) "Reset to default" else "Use global"),
                Hint("B", backLabel))
        }).let { if (hotkeysOpen || connectingOpen || off) it else withResetHint(it) }

    val landing = LocalFocusLanding.current
    LaunchedEffect(touchOpen) { landing?.arm() }

    // "Mario Kart loaded" after a profile loads (mockup 9), for 3 seconds.
    var loaded by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(loaded) { if (loaded != null) { kotlinx.coroutines.delay(3_000L); loaded = null } }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().padding(horizontal = s.margin).padding(top = 14.dp, bottom = 6.dp)) {
        if (touchOpen) {
            TouchControlsPage(touchNow, shown.players[0], targetTitle, if (target == null) emptySet() else touchNow.changedFrom(touchBase),
                editor.changed(0), focused, onFocused = { focused = it }, onGames = { popup = Popup.TouchGames },
                onEdit = { touchEdit = it },
                onPopup = { row -> popup = when (row) { "Tap" -> Popup.Tap; "Macros" -> Popup.Macros; "tResetLayouts" -> Popup.TouchResetLayouts
                    else -> Popup.TouchChoice(row) } },
                onSet = { setTouch(it) }, hints = touchPageHints(focused, target != null, backLabel), onHints = onHints, modifier = Modifier.weight(1f))
        } else {
            // Down from the chip lands on the player tab in use (A8 2026-11-12: it skipped the tabs to Auto map).
            val tabsEntry = remember { androidx.compose.ui.focus.FocusRequester() }
            @Composable
            fun headerChips() {
                PageChip((targetTitle?.let { com.joeysretro.joey64.launcher.components.gameName(it) } ?: stringResource(R.string.ui_global)) + "  ›", R.drawable.ic_sliders,
                    androidx.compose.ui.Modifier.focusProperties { down = tabsEntry }, on = target != null,
                    onFocused = { if (it) focused = "chipGame" }) { popup = Popup.Games }
            }
            // No title under the top bar; the chips are the first thing on the page (approved top bar, 2026-11-11).
            // Connecting is for the device, every game alike: no All games chip (approved newpad3 mockup, screen 1).
            if (!connectingOpen) com.joeysretro.joey64.launcher.components.PageHeader(null) { headerChips() }
            // Scrolls sideways on a narrow screen rather than wrapping "Player 4".
            // A focus stop too (Joey 2026-11-09): Up from the chips, ◀ ▶, A picks the player.
            // Hotkeys is the fifth tab, after Player 4 (Joey 2026-11-11): the same for every game and player.
            com.joeysretro.joey64.launcher.components.TabRow(TAB_COUNT, tabNow(), Modifier.padding(top = 6.dp).tabScroll(rememberScrollState()),
                onFocused = { if (it) focused = "tabs" }, entry = tabsEntry, onPick = { i -> if (i != tabNow()) openTab(i) }) { i, m ->
                TabChip(when (i) { HOTKEYS_TAB -> stringResource(R.string.pad_hotkeys); CONNECTING_TAB -> stringResource(R.string.pad_connecting); else -> stringResource(R.string.pad_player, i + 1) }, i == tabNow(), m)
            }
            if (connectingOpen) {
                ConnectingPage(store, focused, ctlHints, onHints, connectVer) { focused = it }
            } else if (hotkeysOpen) {
                HotkeysPage(editor, version, focused, ctlHints, onHints, onFocused = { focused = it }, onOpen = { popup = it }) { popup = Popup.Remap(it) }
            } else {
            // C3: 12 dp apart and 12 under the tabs, so a focused chip's or tab's outline stays off its neighbours.
            Row(Modifier.padding(top = 12.dp, bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PageChip(stringResource(R.string.pad_auto_map), R.drawable.ic_wand, onFocused = { if (it) focused = "chipAuto" }) { if (!off) popup = Popup.AutoConfirm }
                PageChip(stringResource(R.string.pad_view_pad), R.drawable.ic_eye, onFocused = { if (it) focused = "chipView" }) { popup = Popup.Diagram }
                PageChip(stringResource(R.string.pad_profiles), R.drawable.ic_bookmark, onFocused = { if (it) focused = "chipProfiles" }) { if (!off) popup = Popup.Profiles }
                // Touch controls are Player 1's (approved mockup 2026-11-09, screen 7).
                if (player == 0 && remember { com.joeysretro.joey64.launcher.layout.Tv.hasTouch(context) }) PageChip(stringResource(R.string.pad_touch), R.drawable.ic_hand_click, modifier = Modifier.initialFocus(focused == "chipTouch"),
                    onFocused = { if (it) focused = "chipTouch" }) { touchOpen = true; focused = com.joeysretro.joey64.touch.TouchSettings.ROW_SHOW }
            }
            // One list with the panel beside it (approved 2026-11-11): the focused row's help, and the choices of
            // Stick, Pak and Rumble on.
            val (ctlTitle, ctlHelp) = controlsRowHelp(focused, setup, face, cn, off, stickless, wide = panel.isWide)
            val focusedButton = N64Button.entries.firstOrNull { it.name == focused }
            val ctlInfo = when {
                off -> com.joeysretro.joey64.launcher.components.PanelInfo(ctlTitle, ctlHelp)
                focused == "CHold" -> com.joeysretro.joey64.launcher.components.PanelInfo(ctlTitle, ctlHelp,
                    holdChoices(setup).map { com.joeysretro.joey64.launcher.components.PanelChoice(it.label, it.detail, it.on) }) { i ->
                    if (i == HOLD_PRESS) popup = Popup.Remap(Target.CHold) else edit { editor.set(player, withHold(setup, HOLD_KEYS[i], face)) } }
                focused == "Stick" -> StickSource.entries.let { all -> com.joeysretro.joey64.launcher.components.PanelInfo(ctlTitle, ctlHelp,
                    all.map { com.joeysretro.joey64.launcher.components.PanelChoice(it.label, it.detail, it == setup.stick) }) { i ->
                    edit { editor.set(player, setup.copy(stick = all[i])) } } }
                focused == "RumbleOn" -> {
                    val motor = com.joeysretro.joey64.launcher.layout.Tv.hasVibrator(context)
                    val ons = if (motor) RumbleOn.entries else RumbleOn.entries.filter { it != RumbleOn.Device }
                    com.joeysretro.joey64.launcher.components.PanelInfo(ctlTitle, ctlHelp,
                        ons.map { com.joeysretro.joey64.launcher.components.PanelChoice(it.label, if (!motor && it == RumbleOn.Controller) "Its own motor" else it.detail,
                            it == setup.rumbleOn) }) { i -> edit { editor.set(player, setup.copy(rumbleOn = ons[i])) } }
                }
                focusedButton != null -> inputsInfo(focusedButton, setup, face, cn, ctlTitle, ctlHelp) { slot ->
                    popup = Popup.Remap(Target.Button(focusedButton, slot)) }
                else -> com.joeysretro.joey64.launcher.components.PanelInfo(ctlTitle, ctlHelp)
            }
            // A on a button row: Change (one button) beside the panel; on a narrow screen, the button's list.
            fun onButton(b: N64Button) { popup = if (panel.isWide) Popup.Remap(Target.Button(b)) else Popup.Inputs(b) }
            com.joeysretro.joey64.launcher.components.ListPanel(panel, ctlInfo, ctlHints, onHints, Modifier.weight(1f)) {
                SectionLabel(stringResource(R.string.pad_controller))
                JoeyRow(stringResource(R.string.pad_controller), Modifier.initialFocus(focused == "Controller"), value = controllerDeviceName(setup.device) + (if (stickless) " · no sticks" else "") + "  ›", sideways = true,
                    onFocused = { if (it) focused = "Controller" }) { popup = Popup.Controller }
                SectionLabel(stringResource(R.string.pad_buttons))
                for (b in N64Button.BUTTONS) BindingRow(b, b.label, setup, face, cn, off, b.name in changed, { focused = it }) { onButton(b) }
                SectionLabel(stringResource(R.string.control_groups))
                for ((key, label, dirs) in listOf(Triple(DPAD, stringResource(R.string.ctl_dpad), N64Button.DPAD), Triple(CGROUP, stringResource(R.string.ctl_c), N64Button.C))) {
                    // The D-pad moves the stick: its row is greyed (approved stickless mockup 2026-11-13, screen 2).
                    val dpadIsStick = key == DPAD && setup.stick.usesDPad
                    val expanded = key in open && !dpadIsStick
                    val hold = setup.cHold?.takeIf { key == CGROUP }
                    val value = when {
                        dpadIsStick -> stringResource(R.string.control_moves_stick)
                        hold != null && expanded -> "Hold " + InputNames.key(hold.code, null)
                        hold != null -> holdSummary(setup)
                        else -> when (val group = InputNames.group(setup, dirs, cn)) {
                            "D-pad" -> stringResource(R.string.ctl_dpad)
                            "Right stick" -> stringResource(R.string.control_stick_right)
                            InputNames.NOT_SET -> stringResource(R.string.control_unbound)
                            null -> stringResource(R.string.control_split)
                            else -> group
                        }
                    }
                    JoeyRow(label, value = value + if (expanded) "  ∨" else "  ›", enabled = !off && !dpadIsStick, sideways = true,
                        dot = dirs.any { it.name in changed } || (key == CGROUP && "CHold" in changed),
                        onFocused = { if (it) focused = key }) { if (!dpadIsStick) open = if (expanded) open - key else open + key }
                    if (expanded && key == CGROUP) JoeyRow(stringResource(R.string.ctl_hold), Modifier.padding(start = 16.dp),
                        value = (setup.cHold?.let { InputNames.key(it.code, null) } ?: "None") + "  ›", enabled = !off, sideways = true,
                        dot = "CHold" in changed, onFocused = { if (it) focused = "CHold" }) { if (!panel.enter()) popup = Popup.CHold }
                    if (expanded) for (b in dirs) BindingRow(b, arrow(b) + " " + b.label, setup, face, cn, off, b.name in changed, { focused = it }, indent = true,
                        prefix = hold?.let { InputNames.key(it.code, null) + " + " } ?: "") {
                        onButton(b)
                    }
                }
                SectionLabel(stringResource(R.string.control_analog))
                JoeyRow(stringResource(R.string.ctl_stick), value = stringResource(when (setup.stick) {
                    com.joeysretro.joey64.controls.StickSource.LeftStick -> R.string.control_stick_left
                    com.joeysretro.joey64.controls.StickSource.RightStick -> R.string.control_stick_right
                    com.joeysretro.joey64.controls.StickSource.DPad -> R.string.control_stick_dpad
                    com.joeysretro.joey64.controls.StickSource.LeftStickDPad -> R.string.control_stick_both
                }) + "  ›", enabled = !off, sideways = true,
                    dot = "Stick" in changed,
                    onFocused = { if (it) focused = "Stick" }) { if (!panel.enter()) popup = Popup.Stick }
                JoeyRow(stringResource(R.string.ctl_dead), Modifier.onPreviewKeyEvent { e ->
                    val n = e.nativeKeyEvent
                    val step = when (n.keyCode) { KeyEvent.KEYCODE_DPAD_LEFT -> -1; KeyEvent.KEYCODE_DPAD_RIGHT -> 1; else -> 0 }
                    if (step == 0 || off || stickless) return@onPreviewKeyEvent false
                    if (n.action == KeyEvent.ACTION_DOWN) {
                        val i = (DEAD_ZONES.indexOfFirst { it >= setup.deadZone }.takeIf { it >= 0 } ?: DEAD_ZONES.lastIndex) + step
                        edit { editor.set(player, setup.copy(deadZone = DEAD_ZONES[i.coerceIn(0, DEAD_ZONES.lastIndex)])) }
                    }
                    true
                }, value = if (stickless) stringResource(R.string.control_no_stick) else "◀ ${setup.deadZone}% ▶", enabled = !off && !stickless, sideways = true,
                    dot = "DeadZone" in changed,
                    onFocused = { if (it) focused = "DeadZone" })
                JoeyRow(stringResource(R.string.ctl_feel), value = if (stickless) stringResource(R.string.control_no_stick) else stringResource(if (setup.feel.isDefault) R.string.picture_state_default else R.string.picture_state_changed) + "  ›", enabled = !off && !stickless, sideways = true,
                    dot = changed.any { it.startsWith("Feel.") },
                    onFocused = { if (it) focused = "StickFeel" }) { popup = Popup.StickFeel() }
                SectionLabel(stringResource(R.string.ctl_pak))
                JoeyRow(stringResource(R.string.ctl_pak), value = (if (setup.pak == Pak.Rumble && cpOnly) "Controller Pak · no rumble here"
                        else pakValue(setup.pak, autoPak, setup)) + "  ›", enabled = !off, sideways = true,
                    dot = "Pak" in changed,
                    // A opens the pak popup at once, never the panel's column first (Joey 2026-11-17: the column, then a
                    // popup for the Transfer Pak, was two steps for one choice).
                    onFocused = { if (it) focused = "Pak" }) { popup = Popup.PakChoice }
                // Greyed when the pak can't be a Rumble Pak (approved paks mockup 2026-11-08, screens 1 and 4a).
                val rumble = !off && when (setup.pak) { Pak.Rumble -> !cpOnly; Pak.Auto -> autoPak == null || autoPak == Pak.Rumble; else -> false }
                JoeyRow(stringResource(R.string.ctl_rumble), value = stringResource(when (setup.rumbleOn) {
                    RumbleOn.Controller -> R.string.pad_controller
                    RumbleOn.Device -> R.string.control_rumble_device
                    RumbleOn.Off -> R.string.value_off
                }) + "  ›", enabled = rumble, sideways = true,
                    dot = "RumbleOn" in changed,
                    onFocused = { if (it) focused = "RumbleOn" }) { if (rumble && !panel.enter()) popup = Popup.RumbleOnChoice }
                val strengthWorks = remember(setup.device, setup.rumbleOn, pads) { rumbleStrengthWorks(context, dev, setup) }
                JoeyRow(stringResource(R.string.ctl_strength), Modifier.onPreviewKeyEvent { e ->
                    val n = e.nativeKeyEvent
                    val step = when (n.keyCode) { KeyEvent.KEYCODE_DPAD_LEFT -> -1; KeyEvent.KEYCODE_DPAD_RIGHT -> 1; else -> 0 }
                    if (step == 0) return@onPreviewKeyEvent false
                    if (rumble && strengthWorks && n.action == KeyEvent.ACTION_DOWN) {
                        val i = (STRENGTHS.indexOfFirst { it >= setup.rumbleStrength }.takeIf { it >= 0 } ?: STRENGTHS.lastIndex) + step
                        edit { editor.set(player, setup.copy(rumbleStrength = STRENGTHS[i.coerceIn(0, STRENGTHS.lastIndex)])) }
                    }
                    true
                }, value = if (strengthWorks) "◀ ${setup.rumbleStrength}% ▶" else stringResource(R.string.control_full), enabled = rumble, sideways = true,
                    dot = "RumbleStrength" in changed,
                    onFocused = { if (it) focused = "RumbleStrength" })
                SectionLabel(stringResource(R.string.control_extras))
                JoeyRow(stringResource(R.string.ctl_tap), value = (if (setup.latch.isEmpty()) stringResource(R.string.value_off) else com.joeysretro.joey64.controls.latchLabel(setup.latch)) + "  ›", enabled = !off, sideways = true,
                    dot = "Tap" in changed, onFocused = { if (it) focused = "Tap" }) { popup = Popup.Tap }
                JoeyRow(stringResource(R.string.ctl_turbo), value = (if (setup.turbo.isEmpty()) stringResource(R.string.value_off) else com.joeysretro.joey64.controls.turboLabel(setup.turbo)) + "  ›", enabled = !off, sideways = true,
                    dot = "Turbo" in changed, onFocused = { if (it) focused = "Turbo" }) { popup = Popup.Turbo }
                JoeyRow(stringResource(R.string.ctl_macro), value = (if (setup.macros.isEmpty()) stringResource(R.string.pad_none) else androidx.compose.ui.res.pluralStringResource(R.plurals.control_macro_count, setup.macros.size, setup.macros.size)) + "  ›", enabled = !off, sideways = true,
                    dot = "Macros" in changed, onFocused = { if (it) focused = "Macros" }) { popup = Popup.Macros }
            }
        }
        }
        }
    loaded?.let { name ->
        com.joeysretro.joey64.launcher.components.JoeyToast(R.drawable.ic_circle_check, "Profiles", "$name loaded",
            "Player ${player + 1}, ${targetTitle ?: "Global"}", Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 16.dp))
    }
    }

    // ---- popups ----
    val close = { popup = null }
    when (val p = popup) {
        null -> {}
        Popup.ResetConnecting -> ResetTabPopup("Reset Connecting?", "When a controller connects and Built-in controls go back to " +
            "Ask every time and Move to the next free player. Players keep their controllers.", "Keep my settings", "Reset to defaults", close) {
            store.saveConnecting(com.joeysretro.joey64.controls.ConnectSettings()); connectVer++; close() }
        Popup.Controller -> ControllerPopup(player, shown.players.map { it.device }, pads, close) { choice, d ->
            edit { editor.setDevice(player, choice, PadDevices.autoSetup(d, choice, keep = setup)) }
            close()
        }
        Popup.AutoConfirm -> AutoMapConfirm(player, deviceName(setup.device), dev, close) {
            val layouts = dev?.let { PadDevices.layouts(it) }.orEmpty()
            if (layouts.size > 1) popup = Popup.OnePress(layouts)
            else { edit { editor.autoMap(player, PadDevices.autoSetup(dev, setup.device)) }; close() }
        }
        is Popup.OnePress -> OnePressPopup(deviceName(setup.device)) { code ->
            val layout = code?.let { AutoMap.pickByPress(p.layouts, it) }
            val mapped = if (layout != null) AutoMap.fromLayout(setup.device, layout, face ?: AutoMap.FaceCodes.POSITION)
                else AutoMap.byPosition(setup.device, PadDevices.face(dev))
            edit { editor.autoMap(player, mapped) }
            close()
        }
        is Popup.Remap -> RemapPopup(p.target, setup, editor, face, cn) { input, keyCode ->
            if (input != null || keyCode != null) edit {
                when (val t = p.target) {
                    is Target.Button -> editor.set(player, when {
                        t.slot == null -> setup.with(t.b, input)
                        input == null -> setup
                        t.slot == ADD -> setup.withAdded(t.b, input)
                        else -> setup.withReplaced(t.b, t.slot, input)
                    })
                    Target.HotkeyButton -> keyCode?.let { editor.setHotkeys(editor.hotkeys.withButton(it)) }
                    is Target.Hotkey -> keyCode?.let { editor.setHotkeys(editor.hotkeys.withKey(t.action, it)) }
                    Target.CHold -> keyCode?.let { editor.set(player, withHold(setup, it, face)) }
                }
            }
            popup = p.back
        }
        is Popup.Inputs -> InputsPopup(p.b, setup, face, cn, close, onPick = { slot -> popup = Popup.Remap(Target.Button(p.b, slot), p) }) { i ->
            edit { editor.set(player, setup.withRemoved(p.b, i)) }
        }
        is Popup.Hotkey -> HotkeyPopup(p.action, editor, version, p.row, close, player1 = editor.shown.players[0],
            onButton = { popup = Popup.Remap(Target.Hotkey(p.action), Popup.Hotkey(p.action, "button")) }) { h -> edit { editor.setHotkeys(h) } }
        is Popup.FastForward -> FastForwardPopup(editor, version, p.row, close, editor.shown.players[0],
            onButton = { popup = Popup.Remap(Target.Hotkey(HotkeyAction.FastForward), Popup.FastForward("button")) },
            onMode = { popup = Popup.FfMode }) { h -> edit { editor.setHotkeys(h) } }
        Popup.FfMode -> ChoicePopup("Mode", null,
            FastForwardMode.entries.map { Choice(it.label, it.detail, it == editor.hotkeys.ffMode, experimental = it.experimental) }, { popup = Popup.FastForward("mode") }) { i ->
            edit { editor.setHotkeys(editor.hotkeys.copy(ffMode = FastForwardMode.entries[i])) }; popup = Popup.FastForward("mode")
        }
        is Popup.SlowMotion -> SlowMotionPopup(editor, version, p.row, close, editor.shown.players[0],
            onButton = { popup = Popup.Remap(Target.Hotkey(HotkeyAction.SlowMotion), Popup.SlowMotion("button")) },
            onMode = { popup = Popup.SlowModeChoice }) { h -> edit { editor.setHotkeys(h) } }
        Popup.SlowModeChoice -> ChoicePopup("Mode", null,
            SlowMode.entries.map { Choice(it.label, it.detail, it == editor.hotkeys.slowMode) }, { popup = Popup.SlowMotion("mode") }) { i ->
            edit { editor.setHotkeys(editor.hotkeys.copy(slowMode = SlowMode.entries[i])) }; popup = Popup.SlowMotion("mode")
        }
        is Popup.Rewind -> RewindPopup(editor, version, p.row, close, editor.shown.players[0],
            onButton = { popup = Popup.Remap(Target.Hotkey(HotkeyAction.Rewind), Popup.Rewind("button")) },
            onBack = { popup = Popup.RewindBack }, onSteps = { popup = Popup.RewindSteps }) { h -> edit { editor.setHotkeys(h) } }
        Popup.RewindBack -> ChoicePopup("How far back", "Longer takes more memory.",
            Hotkeys.REWIND_SECONDS.map { s -> Choice(Hotkeys.rewindSecondsLabel(s), "About ${Hotkeys.rewindMb(s, editor.hotkeys.rewindEvery)} MB of memory",
                s == editor.hotkeys.rewindSeconds) }, { popup = Popup.Rewind("back") }) { i ->
            edit { editor.setHotkeys(editor.hotkeys.copy(rewindSeconds = Hotkeys.REWIND_SECONDS[i])) }; popup = Popup.Rewind("back")
        }
        Popup.RewindSteps -> ChoicePopup("Steps", "How often a moment is kept. More often goes back more smoothly and takes more memory.",
            Hotkeys.REWIND_STEPS.map { n -> Choice(Hotkeys.rewindEveryLabel(n), "About ${Hotkeys.rewindMb(editor.hotkeys.rewindSeconds, n)} MB for ${Hotkeys.rewindSecondsLabel(editor.hotkeys.rewindSeconds)}",
                n == editor.hotkeys.rewindEvery) }, { popup = Popup.Rewind("steps") }) { i ->
            edit { editor.setHotkeys(editor.hotkeys.copy(rewindEvery = Hotkeys.REWIND_STEPS[i])) }; popup = Popup.Rewind("steps")
        }
        is Popup.QuitGame -> QuitGamePopup(editor, version, p.row, close, editor.shown.players[0],
            onButton = { popup = Popup.Remap(Target.Hotkey(HotkeyAction.Quit), Popup.QuitGame("button")) },
            onQuitTo = { popup = Popup.QuitTo }) { h -> edit { editor.setHotkeys(h) } }
        Popup.QuitTo -> ChoicePopup("Quit to", null,
            QuitTo.entries.map { Choice(it.label, it.detail, it == editor.hotkeys.quitTo) }, { popup = Popup.QuitGame("to") }) { i ->
            edit { editor.setHotkeys(editor.hotkeys.copy(quitTo = QuitTo.entries[i])) }; popup = Popup.QuitGame("to")
        }
        Popup.Stick -> ChoicePopup("Player ${player + 1} stick", "What moves the N64 stick.",
            StickSource.entries.map { Choice(it.label, it.detail, it == setup.stick) }, close) { i ->
            edit { editor.set(player, setup.copy(stick = StickSource.entries[i])) }; close()
        }
        is Popup.StickFeel -> StickFeelPopup(player, setup, changed, if (target == null) null else editor.all.players[player].feel, p.row, close,
            onSet = { f -> edit { editor.set(player, setup.copy(feel = f)) } },
            onReset = { row -> edit { editor.resetRow(player, row) } },
            onChoice = { row -> popup = Popup.FeelChoice(row) })
        is Popup.FeelChoice -> {
            val choices = feelChoices(setup.feel, p.row)
            ChoicePopup(feelLabelLocalized(p.row), null, choices.map { it.first }, { popup = Popup.StickFeel(p.row) }) { i ->
                edit { editor.set(player, setup.copy(feel = choices[i].second)) }; popup = Popup.StickFeel(p.row)
            }
        }
        Popup.PakChoice -> ChoicePopup(stringResource(R.string.pad_player_pak, player + 1), stringResource(R.string.pad_pak_help),
            Pak.entries.map {
                // Transfer Pak is set for one game: each game needs its own Game Boy game (screen 2).
                val oneGame = it == Pak.Transfer && target == null
                val noRumble = it == Pak.Rumble && cpOnly
                Choice(pakValue(it, autoPak), if (oneGame) "For one game: pick it in the chip." else if (noRumble) NO_RUMBLE else pakDetail(it),
                    it == setup.pak, enabled = !oneGame && !noRumble)
            }, close) { i ->
            val pak = Pak.entries[i]
            edit { editor.set(player, setup.copy(pak = pak)) }
            // Transfer Pak opens its setup (screen 4), also when it was already the pak.
            popup = if (pak == Pak.Transfer) Popup.TransferSetup() else null
        }
        Popup.RumbleOnChoice -> {
            // A TV has no motor of its own: no This device (Android TV mockup 2026-11-09, screen 7).
            val motor = com.joeysretro.joey64.launcher.layout.Tv.hasVibrator(context)
            val ons = if (motor) RumbleOn.entries else RumbleOn.entries.filter { it != RumbleOn.Device }
            ChoicePopup("Player ${player + 1} rumble", "Where the Rumble Pak's shaking goes.",
                ons.map { Choice(it.label, if (!motor && it == RumbleOn.Controller) "Its own motor" else it.detail, it == setup.rumbleOn) }, close) { i ->
                edit { editor.set(player, setup.copy(rumbleOn = ons[i])) }; close()
            }
        }
        is Popup.TransferSetup -> TransferSetupPopup(targetTitle ?: target ?: "", setup, p.row, close,
            onGame = { popup = Popup.GbGame }, onSave = { popup = Popup.GbSave })
        Popup.GbGame -> GameBoyListPopup(games = true, setup = setup, group = tpakGroup, n64Title = targetTitle ?: target ?: "", onDismiss = { popup = Popup.TransferSetup("game") },
            onFolders = { popup = Popup.GbFolders(true) }) { game, save ->
            edit { editor.set(player, setup.copy(gbGame = game, gbSave = save)) }; popup = Popup.TransferSetup("game")
        }
        Popup.GbSave -> GameBoyListPopup(games = false, setup = setup, group = tpakGroup, n64Title = targetTitle ?: target ?: "", onDismiss = { popup = Popup.TransferSetup("save") },
            onFolders = { popup = Popup.GbFolders(false) }, onDefaultSave = { save -> edit { editor.set(player, setup.copy(gbSave = save)) } }) { save, _ ->
            edit { editor.set(player, setup.copy(gbSave = save)) }; popup = Popup.TransferSetup("save")
        }
        is Popup.GbFolders -> GameBoyFoldersPopup { popup = if (p.games) Popup.GbGame else Popup.GbSave }
        Popup.Games -> GamesForPopup("Controls for", "A game's own controls are used instead of global when it starts.", target,
            gamesWithOwn = { editor.gamesWithOwn() }, changeCount = { editor.changeCount(it) }, what = "controls",
            onDismiss = close, onPick = { save, title -> target = save; targetTitle = title; close() },
            onPickGame = { popup = Popup.PickGame }, onRemoved = { save -> edit { editor.removeGame(save) } })
        Popup.PickGame -> PickGamePopup("Its controls start as a copy of global.", { popup = Popup.Games }) { save, title -> target = save; targetTitle = title; close() }
        Popup.Diagram -> JoeyDialog(onDismiss = close, hints = listOf(Hint("B", "Close")), width = 760.dp) {
            ControllerDiagram(player, deviceName(setup.device), setup, face, cn)
        }
        Popup.CHold -> ChoicePopup("Hold for C buttons", "Hold it, then the face buttons press the C buttons.", holdChoices(setup), close) { i ->
            if (i == HOLD_PRESS) popup = Popup.Remap(Target.CHold) else { edit { editor.set(player, withHold(setup, HOLD_KEYS[i], face)) }; close() }
        }
        Popup.Tap -> TapToHoldPopup(player, setup.latch, { l -> edit { editor.set(player, setup.copy(latch = l)) } }, close)
        Popup.Turbo -> TurboPopup(player, setup.turbo, setup.turboSpeed, setup.latch,
            { t, s -> edit { editor.set(player, setup.copy(turbo = t, turboSpeed = s)) } }, close)
        Popup.Macros -> MacrosPopup(player, setup.macros, editor.hotkeys, { m -> setMacros(player, setup, m) }, close)
        Popup.Profiles -> ProfilesPopup(player, deviceName(setup.device), targetTitle ?: target, editor, version,
            onChanged = { version++ }, onLoaded = { name -> loaded = name; close() }, onDismiss = close)
        is Popup.TouchChoice -> when (p.row) {
            com.joeysretro.joey64.touch.TouchSettings.ROW_SHOW -> ChoicePopup("Show touch controls", null,
                com.joeysretro.joey64.touch.TouchShow.entries.map { Choice(it.label, it.detail, it == touchNow.show) }, close) { i ->
                setTouch(touchNow.copy(show = com.joeysretro.joey64.touch.TouchShow.entries[i])); close() }
            com.joeysretro.joey64.touch.TouchSettings.ROW_HIDE -> ChoicePopup("Hide when not touched", "Touch the screen to bring them back.",
                com.joeysretro.joey64.touch.TouchSettings.HIDE_STEPS.map { Choice(com.joeysretro.joey64.touch.TouchSettings.hideLabel(it), null, it == touchNow.hideAfter) }, close) { i ->
                setTouch(touchNow.copy(hideAfter = com.joeysretro.joey64.touch.TouchSettings.HIDE_STEPS[i])); close() }
            else -> ChoicePopup("Stick", "How the on-screen stick follows your thumb.",
                com.joeysretro.joey64.touch.TouchStick.entries.map { Choice(it.label, it.detail, it == touchNow.stick) }, close) { i ->
                setTouch(touchNow.copy(stick = com.joeysretro.joey64.touch.TouchStick.entries[i])); close() }
        }
        Popup.TouchResetLayouts -> ResetTabPopup("Reset layouts?",
            "Landscape and portrait go back to " + (if (target == null) "the layouts Joey64 starts with." else "the global layouts."),
            "Keep my layouts", "Reset layouts", close) {
            setTouch(touchNow.copy(landscape = touchBase.landscape, portrait = touchBase.portrait)); close()
        }
        Popup.TouchResetPage -> {
            val g = targetTitle ?: target
            if (target == null) ResetTabPopup("Reset touch controls?", "Every row on this page and both layouts go back to their defaults. " +
                "Tap to hold and Macros stay: they're Player 1's Controls rows.", "Keep my settings", "Reset to defaults", close) {
                setTouch(com.joeysretro.joey64.touch.TouchSettings()); JLog.i(TAG, "reset page: touch controls, All games"); close()
            } else if (touchNow.changedFrom(touchBase).isEmpty()) NothingToResetPopup("$g uses global touch controls", "It has none of its own.", close)
            else ResetTabPopup("Use global for touch controls?", "$g's own touch controls go, and it uses global again.",
                "Keep its settings", "Use global", close) {
                touchStore.removeGame(target!!); touchVer++; JLog.i(TAG, "reset page: touch controls, a game"); close()
            }
        }
        Popup.TouchGames -> GamesForPopup("Touch controls for", "A game's own touch controls are used instead of global when it starts.", target,
            gamesWithOwn = { touchStore.gamesWithOwn() }, changeCount = { touchStore.changeCount(it) }, what = "touch controls",
            onDismiss = close, onPick = { save, title -> target = save; targetTitle = title; close() },
            onPickGame = { popup = Popup.TouchPickGame }, onRemoved = { save -> touchStore.removeGame(save); touchVer++ })
        Popup.TouchPickGame -> PickGamePopup("Its touch controls start as a copy of global.", { popup = Popup.TouchGames }) { save, title ->
            target = save; targetTitle = title; close() }
        Popup.ResetPlayer -> {
            val who = "Player ${player + 1}"
            val g = targetTitle ?: target
            if (target == null) ResetTabPopup("Reset $who?", "$who's buttons, stick, dead zone, stick feel and pak go back to what Auto map gives " +
                "${deviceName(setup.device)}. The controller and the hotkeys stay.", "Keep my settings", "Reset to defaults", close) {
                edit { editor.resetPlayer(player) }; JLog.i(TAG, "reset tab: player ${player + 1}, All games"); close()
            } else if (changed.isEmpty()) NothingToResetPopup("$who uses global controls", "$g has none of its own for $who.", close)
            else ResetTabPopup("Use global for $who?", "${changesGo(changed.size, "for $who in $g")}, and $who uses global controls again.",
                "Keep its settings", "Use global", close) {
                edit { editor.resetPlayer(player) }; JLog.i(TAG, "reset tab: player ${player + 1}, a game"); close()
            }
        }
    }

    // The layout editor (approved mockup screens 3-6), over the paused game or, in the launcher, a screenshot.
    touchEdit?.let { portrait ->
        val p1 = editor.shown.players[0]
        TouchEditor(portrait, touchNow.layout(portrait), touchBase.layout(portrait), touchNow.opacity, p1.macros, inGame,
            macrosPopup = { onClose -> MacrosPopup(0, editor.shown.players[0].macros, editor.hotkeys,
                { m -> setMacros(0, editor.shown.players[0], m) }, onClose) }) { edited ->
            touchEdit = null
            // The editor's own list still has the names from when it opened.
            val seen = editor.shown.players[0].macros.map { it.name }.toSet()
            val list = com.joeysretro.joey64.touch.TouchSettings(landscape = edited).withMacros(macroRenames, macroRemoved, seen).landscape ?: edited
            macroRenames = emptyMap(); macroRemoved = emptySet()
            // Back to the starting layout on All games: kept as "the approved one", so a later default change reaches it.
            val keep = if (target == null && list == com.joeysretro.joey64.touch.TouchSettings().layout(portrait)) null else list
            setTouch(touchNow.withLayout(portrait, keep))
            JLog.i(TAG, "touch controls: ${if (portrait) "portrait" else "landscape"} layout saved, ${list.count { !it.hidden }} controls shown")
        }
    }
}

private const val TAG = "Joey64Controls"
private val EXTRA_ROWS = setOf("Tap", "Turbo", "Macros")

/** The Macros row's value: "None", "1 macro", "2 macros". */
/** The player page's panel title and help for the focused row (approved list + panel, 2026-11-11). */
@Composable
private fun controlsRowHelp(row: String, setup: PlayerSetup, face: AutoMap.FaceCodes?, cn: Map<PadInput, N64Button>?, off: Boolean, stickless: Boolean = false,
                            wide: Boolean = true): Pair<String, String> {
    if (off) return stringResource(R.string.pad_no_pad) to stringResource(R.string.ctl_no_device)
    N64Button.entries.firstOrNull { it.name == row }?.let { b ->
        // Titled as the popups are, "C up" / "D-pad up", not the row's bare "Up" (5g, Joey 2026-11-28).
        return buttonName(b) to stringResource(R.string.ctl_controls_button, buttonName(b), InputNames.list(setup.inputs(b), face, cn)) + " " +
            if (wide) stringResource(R.string.ctl_button_wide) else stringResource(R.string.ctl_button_small)
    }
    val hold = setup.cHold?.let { InputNames.key(it.code, null) }
    return when (row) {
        "Controller" -> stringResource(R.string.pad_controller) to (if (stickless && setup.device == DeviceChoice.BuiltIn)
            if (hold == null) stringResource(R.string.ctl_digital_stick) else stringResource(R.string.ctl_digital_stick_hold, hold)
            else stringResource(R.string.pad_pad_help))
        DPAD -> stringResource(R.string.ctl_dpad) to (if (setup.stick.usesDPad) stringResource(R.string.ctl_dpad_stick)
            else stringResource(R.string.ctl_dpad_help))
        CGROUP -> stringResource(R.string.ctl_c) to (if (hold != null) stringResource(R.string.ctl_c_hold, hold)
            else stringResource(R.string.ctl_c_help))
        "CHold" -> stringResource(R.string.ctl_hold) to stringResource(R.string.ctl_hold_help)
        "Stick" -> stringResource(R.string.ctl_stick) to stringResource(R.string.ctl_stick_help)
        "DeadZone" -> stringResource(R.string.ctl_dead) to (if (stickless) stringResource(R.string.ctl_no_stick) else stringResource(R.string.ctl_dead_help))
        "StickFeel" -> stringResource(R.string.ctl_feel) to (if (stickless) stringResource(R.string.ctl_no_stick) else stringResource(R.string.ctl_feel_help))
        "Pak" -> stringResource(R.string.ctl_pak) to stringResource(R.string.ctl_pak_auto)
        "RumbleOn" -> stringResource(R.string.ctl_rumble) to stringResource(R.string.ctl_rumble_help)
        "RumbleStrength" -> stringResource(R.string.ctl_strength) to stringResource(R.string.ctl_strength_help)
        "Tap" -> stringResource(R.string.ctl_tap) to stringResource(R.string.ctl_tap_help)
        "Turbo" -> stringResource(R.string.ctl_turbo) to stringResource(R.string.ctl_turbo_help)
        "Macros" -> stringResource(R.string.ctl_macro) to stringResource(R.string.ctl_macro_help)
        "tabs" -> stringResource(R.string.ctl_players) to stringResource(R.string.ctl_tabs_help)
        "chipGame" -> stringResource(R.string.ctl_global_game) to stringResource(R.string.ctl_global_game_help)
        "chipAuto" -> stringResource(R.string.pad_auto_map) to stringResource(R.string.ctl_auto_help)
        "chipView" -> stringResource(R.string.pad_view_pad) to stringResource(R.string.ctl_view_help)
        "chipProfiles" -> stringResource(R.string.pad_profiles) to stringResource(R.string.ctl_profiles_help)
        "chipTouch" -> stringResource(R.string.pad_touch) to stringResource(R.string.ctl_touch_help)
        else -> "" to ""
    }
}

@Composable
private fun BindingRow(b: N64Button, label: String, setup: PlayerSetup, face: AutoMap.FaceCodes?, cn: Map<PadInput, N64Button>?, off: Boolean, changed: Boolean,
                      onFocused: (String) -> Unit, indent: Boolean = false, prefix: String = "", onClick: () -> Unit) {
    val inputs = setup.inputs(b)
    val inputLabel = when (inputs.size) {
        0 -> stringResource(R.string.control_unbound)
        1 -> localizedBinding(inputs[0], face, cn)
        2 -> stringResource(R.string.bind_two_inputs, localizedBinding(inputs[0], face, cn), localizedBinding(inputs[1], face, cn))
        3 -> stringResource(R.string.bind_three_inputs, localizedBinding(inputs[0], face, cn), localizedBinding(inputs[1], face, cn), localizedBinding(inputs[2], face, cn))
        else -> stringResource(R.string.bind_more_inputs, localizedBinding(inputs[0], face, cn), inputs.size - 1)
    }
    JoeyRow(label, Modifier.padding(start = if (indent) 16.dp else 0.dp), value = prefix + inputLabel,
        enabled = !off, sideways = true, dot = changed,
        onFocused = { if (it) onFocused(b.name) }, onClick = onClick)
}

/**
 * A button row's panel (approved multimap mockup A1/A2): what presses it, each one A to change and X to remove, then
 * Add a button (greyed at [PlayerSetup.MAX_INPUTS]). ▶ goes in, landing on Add a button.
 */
@Composable
private fun inputsInfo(b: N64Button, setup: PlayerSetup, face: AutoMap.FaceCodes?, cn: Map<PadInput, N64Button>?, title: String, help: String,
                       onSlot: (Int) -> Unit): com.joeysretro.joey64.launcher.components.PanelInfo {
    val ins = setup.inputs(b)
    val full = ins.size >= PlayerSetup.MAX_INPUTS
    val head = stringResource(R.string.bind_title, buttonName(b))
    val choices = ins.mapIndexed { i, x -> com.joeysretro.joey64.launcher.components.PanelChoice(localizedBinding(x, face, cn), section = if (i == 0) head else null) } +
        com.joeysretro.joey64.launcher.components.PanelChoice(stringResource(R.string.bind_add),
            if (full) stringResource(R.string.bind_limit, PlayerSetup.MAX_INPUTS) else stringResource(R.string.bind_also, buttonName(b)),
            enabled = !full, section = if (ins.isEmpty()) head else null)
    return com.joeysretro.joey64.launcher.components.PanelInfo(title, help, choices, enterLabel = stringResource(R.string.bind_more), landAt = ins.size,
        insideHints = { i ->
            if (i in ins.indices) listOfNotNull(Hint("A", "Change"), if (ins.size > 1) Hint("X", "Remove") else null, Hint("◀", "Back"))
            else listOf(Hint("A", "Add"), Hint("◀", "Back"))
        }) { i -> onSlot(if (i in ins.indices) i else ADD) }
}

/** Narrow screens: a button's list as a card (approved multimap mockup B1). */
@Composable
private fun InputsPopup(b: N64Button, setup: PlayerSetup, face: AutoMap.FaceCodes?, cn: Map<PadInput, N64Button>?, onDismiss: () -> Unit, onPick: (Int) -> Unit,
                        onRemove: (Int) -> Unit) {
    val ins = setup.inputs(b)
    val full = ins.size >= PlayerSetup.MAX_INPUTS
    var focused by remember { mutableIntStateOf(-1) }
    JoeyDialog(onDismiss = onDismiss, width = 460.dp,
        hints = if (focused in ins.indices) listOfNotNull(Hint("A", "Change"), if (ins.size > 1) Hint("X", "Remove") else null, Hint("B", "Back"))
            else listOf(Hint("A", "Add"), Hint("B", "Back")),
        onPadButton = { code -> if (code == KeyEvent.KEYCODE_BUTTON_X && focused in ins.indices && ins.size > 1) onRemove(focused) }) {
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
            PopupTitle(buttonName(b), stringResource(R.string.bind_title, buttonName(b)))
            ins.forEachIndexed { i, x ->
                JoeyRow(localizedBinding(x, face, cn), Modifier.initialFocus(full && i == 0), onFocused = { if (it) focused = i }) { onPick(i) }
            }
            JoeyRow(stringResource(R.string.bind_add), Modifier.initialFocus(!full), enabled = !full,
                detail = if (full) stringResource(R.string.bind_limit, PlayerSetup.MAX_INPUTS) else stringResource(R.string.bind_also, buttonName(b)),
                onFocused = { if (it) focused = -1 }) { onPick(ADD) }
        }
    }
}

private fun arrow(b: N64Button) = when (b) {
    N64Button.DUp, N64Button.CUp -> "↑"; N64Button.DDown, N64Button.CDown -> "↓"
    N64Button.DLeft, N64Button.CLeft -> "←"; else -> "→"
}

/** Face buttons are named with where they sit on gamepads; N64-style pads Joey64 knows show the plain names. */
private fun faceFor(dev: android.view.InputDevice?): AutoMap.FaceCodes? = when {
    dev == null -> AutoMap.FaceCodes.POSITION
    PadDevices.layouts(dev).isNotEmpty() -> null
    else -> PadDevices.face(dev)
}

@Composable
private fun controllerDeviceName(d: DeviceChoice): String = when (d) {
    DeviceChoice.BuiltIn -> stringResource(R.string.pad_builtin)
    DeviceChoice.None -> stringResource(R.string.pad_none)
    is DeviceChoice.Pad -> d.name
}

internal fun deviceName(d: DeviceChoice) = when (d) {
    DeviceChoice.BuiltIn -> "Built-in controls"
    DeviceChoice.None -> "None"
    is DeviceChoice.Pad -> d.name
}

/** C buttons' value with Hold for C buttons: "Hold R2 + A B X Y" (the C buttons' keys, by name). */
private fun holdSummary(setup: PlayerSetup): String {
    val hold = setup.cHold ?: return ""
    val keys = N64Button.C.map { setup.buttons[it] }
    val names = if (keys.all { it is PadInput.Key }) keys.map { InputNames.key((it as PadInput.Key).code, null) }.sorted().joinToString(" ") else null
    return "Hold " + InputNames.key(hold.code, null) + (names?.let { " + $it" } ?: "")
}

/** Hold for C buttons' choices, in order: R2, L2, Press a button…, None (approved stickless mockup 2026-11-13, screen 4). */
private val HOLD_KEYS = listOf(KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_BUTTON_L2, null, null)
private const val HOLD_PRESS = 2

private fun holdChoices(setup: PlayerSetup): List<Choice> {
    val now = setup.cHold?.code
    fun detail(code: Int): String {
        val takers = N64Button.entries.filter { it !in N64Button.C && (setup.buttons[it] as? PadInput.Key)?.code == code }
        if (takers.isEmpty() || code == now) return "Not used by anything else" + if (code == AutoMap.C_HOLD) " (recommended)" else ""
        val who = takers.joinToString(" and ") { it.label }
        return if (now != null) "$who moves to ${InputNames.key(now, null)}." else "Takes it from $who."
    }
    return listOf(
        Choice("R2", detail(KeyEvent.KEYCODE_BUTTON_R2), now == KeyEvent.KEYCODE_BUTTON_R2),
        Choice("L2", detail(KeyEvent.KEYCODE_BUTTON_L2), now == KeyEvent.KEYCODE_BUTTON_L2),
        Choice("Press a button…", "Any button on the controller", now != null && now != KeyEvent.KEYCODE_BUTTON_R2 && now != KeyEvent.KEYCODE_BUTTON_L2),
        Choice("None", "C buttons get buttons of their own.", now == null),
    )
}

/**
 * [setup] with Hold for C buttons on [code] (null: None). A button that had [code] moves to the old hold button (the
 * choice's line says so); turning it on puts the C buttons on the face buttons; None clears the C buttons that share a
 * key with another button.
 */
private fun withHold(setup: PlayerSetup, code: Int?, face: AutoMap.FaceCodes?): PlayerSetup {
    var s = setup
    val old = s.cHold
    if (code == old?.code) return s
    if (code != null) {
        for (b in N64Button.entries) if (b !in N64Button.C && (s.buttons[b] as? PadInput.Key)?.code == code) s = s.with(b, old)
        if (old == null) s = s.copy(buttons = s.buttons + AutoMap.faceC(face ?: AutoMap.FaceCodes.POSITION))
    } else {
        val others = s.buttons.filterKeys { it !in N64Button.C }.values.toSet()
        for (b in N64Button.C) if (s.buttons[b] in others) s = s.with(b, null)
    }
    return s.copy(cHold = code?.let { PadInput.Key(it) })
}

@Composable
internal fun pakValue(p: Pak, auto: Pak?, setup: PlayerSetup? = null): String = when {
    p == Pak.Auto && auto != null -> stringResource(R.string.pad_auto) + " · " + pakName(auto)
    p == Pak.Transfer && setup != null -> pakName(p) + " · " +
        (setup.gbGame?.let { GameBoyFiles.title(it.name) } ?: stringResource(R.string.pad_no_game))
    else -> pakName(p)
}

@Composable
private fun pakName(p: Pak): String = stringResource(when (p) {
    Pak.Auto -> R.string.pad_auto
    Pak.Controller -> R.string.pad_controller_pak
    Pak.Rumble -> R.string.pad_rumble_pak
    Pak.Transfer -> R.string.pad_transfer_pak
    Pak.None -> R.string.pad_none
})

/**
 * Whether Rumble strength can do anything for [setup]'s motor: Android sets the strength only on motors with amplitude
 * control; the others shake at full (the row says "Full only").
 */
private fun rumbleStrengthWorks(context: android.content.Context, dev: android.view.InputDevice?, setup: PlayerSetup): Boolean {
    val pad = if (setup.rumbleOn == RumbleOn.Device || dev == null || setup.device == DeviceChoice.BuiltIn) null
        else (if (android.os.Build.VERSION.SDK_INT >= 31) dev.vibratorManager.defaultVibrator else @Suppress("DEPRECATION") dev.vibrator)
            .takeIf { it.hasVibrator() }
    val sys = if (android.os.Build.VERSION.SDK_INT >= 31)
        (context.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE) as android.os.VibratorManager).defaultVibrator
        else @Suppress("DEPRECATION") context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as android.os.Vibrator
    val v = pad ?: sys.takeIf { it.hasVibrator() } ?: return true
    return v.hasAmplitudeControl()
}

/** A Controller-Pak-only game's greyed Rumble Pak (PakDb.resolve). */
internal const val NO_RUMBLE ="This game has no Rumble Pak support: it gets the Controller Pak."

@Composable
internal fun pakDetail(p: Pak): String = stringResource(when (p) {
    Pak.Auto -> R.string.pad_auto_detail
    Pak.Controller -> R.string.pad_controller_detail
    Pak.Rumble -> R.string.pad_rumble_detail
    Pak.Transfer -> R.string.pad_transfer_detail
    Pak.None -> R.string.pad_none_detail
})

private fun clearRow(editor: ControlsEditor, p: Int, row: String) {
    val s = editor.shown.players[p]
    if (s.device == DeviceChoice.None) return
    when (row) {
        DPAD -> editor.set(p, N64Button.DPAD.fold(s) { a, b -> a.with(b, null) })
        CGROUP -> editor.set(p, N64Button.C.fold(s) { a, b -> a.with(b, null) }.copy(cHold = null))
        "CHold" -> editor.set(p, withHold(s, null, null))
        else -> N64Button.entries.firstOrNull { it.name == row }?.let { editor.set(p, s.with(it, null)) }
    }
}

private fun resetRow(editor: ControlsEditor, p: Int, row: String) {
    if (editor.shown.players[p].device == DeviceChoice.None) return
    when (row) {
        DPAD -> editor.resetGroup(p, N64Button.DPAD)
        CGROUP -> editor.resetGroup(p, N64Button.C)
        "Controller" -> {}
        else -> if (!row.startsWith("chip")) editor.resetRow(p, row)
    }
}

private fun clearHotkey(editor: ControlsEditor, row: String) {
    val a = HotkeyAction.entries.firstOrNull { "hk" + it.name == row } ?: return
    editor.setHotkeys(editor.hotkeys.withKey(a, null))
}

private fun resetHotkey(editor: ControlsEditor, row: String) {
    if (row == "hkButton") { editor.setHotkeys(editor.hotkeys.withButton(KeyEvent.KEYCODE_BUTTON_SELECT)); return }
    val a = HotkeyAction.entries.firstOrNull { "hk" + it.name == row } ?: return
    val d = Hotkeys()
    // The default button and on-its-own; a hotkey that had that press goes to Not set.
    var h = editor.hotkeys.copy(alone = if (a.aloneByDefault) editor.hotkeys.alone + a else editor.hotkeys.alone - a).withKey(a, a.default)
    // Fast-forward and Quit game: the popup's other settings go back to theirs too.
    if (a == HotkeyAction.FastForward) h = h.copy(ffMode = d.ffMode, ffSpeed = d.ffSpeed)
    if (a == HotkeyAction.Quit) h = h.copy(quitTo = d.quitTo)
    editor.setHotkeys(h)
}

// ---- Hotkeys (mockups 6 and 7) ----

/** A button in a hotkey's name: the D-pad's directions short ("Select + Right"), the rest as the Controls page names them. */
fun hotkeyKey(code: Int) = when (code) {
    KeyEvent.KEYCODE_DPAD_UP -> "Up"; KeyEvent.KEYCODE_DPAD_DOWN -> "Down"
    KeyEvent.KEYCODE_DPAD_LEFT -> "Left"; KeyEvent.KEYCODE_DPAD_RIGHT -> "Right"
    else -> InputNames.key(code, null)
}

/** The Controls tab row's Hotkeys tab (after Player 1-4), and Connecting after it (approved newpad3 mockup 2026-11-17). */
private const val HOTKEYS_TAB = 4
private const val CONNECTING_TAB = 5
private const val TAB_COUNT = 6

/**
 * Controls › Connecting (approved newpad3 mockup 2026-11-17, screens 1-2): what happens when a controller connects, the same
 * for every game and player, one list with the panel. The new controller card has the same two rows at its foot.
 */
@Composable
private fun ConnectingPage(store: ControlsStore, focused: String, hints: List<Hint>, onHints: (List<Hint>) -> Unit, version: Int,
                           onFocused: (String) -> Unit) {
    var c by remember(version) { mutableStateOf(store.connecting()) }
    fun set(n: com.joeysretro.joey64.controls.ConnectSettings) { c = n; store.saveConnecting(n) }
    val panel = com.joeysretro.joey64.launcher.components.rememberListPanel()
    val askChoices = com.joeysretro.joey64.controls.AskWhen.entries.map { option ->
        val (label, detail) = when (option) {
            com.joeysretro.joey64.controls.AskWhen.Once -> R.string.connect_once to R.string.connect_once_help
            com.joeysretro.joey64.controls.AskWhen.Every -> R.string.connect_every to R.string.connect_every_help
            com.joeysretro.joey64.controls.AskWhen.Never -> R.string.connect_never to R.string.connect_never_help
        }
        com.joeysretro.joey64.launcher.components.PanelChoice(stringResource(label), stringResource(detail), option == c.ask)
    }
    val builtInChoices = com.joeysretro.joey64.controls.BuiltInTaken.entries.map { option ->
        val (label, detail) = when (option) {
            com.joeysretro.joey64.controls.BuiltInTaken.Move -> R.string.connect_move to R.string.connect_move_help
            com.joeysretro.joey64.controls.BuiltInTaken.Off -> R.string.connect_off to R.string.connect_off_help
        }
        com.joeysretro.joey64.launcher.components.PanelChoice(stringResource(label), stringResource(detail), option == c.builtIn)
    }
    val info = when (focused) {
        "cnAsk" -> com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(R.string.connect_when), stringResource(R.string.connect_ask_help),
            askChoices) { i ->
            set(c.copy(ask = com.joeysretro.joey64.controls.AskWhen.entries[i])) }
        "cnBuiltIn" -> com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(R.string.pad_builtin), stringResource(R.string.connect_builtin_help),
            builtInChoices) { i ->
            set(c.copy(builtIn = com.joeysretro.joey64.controls.BuiltInTaken.entries[i])) }
        "tabs" -> com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(R.string.ctl_players), stringResource(R.string.ctl_tabs_help))
        else -> com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(R.string.pad_connecting), stringResource(R.string.connect_tab_help))
    }
    com.joeysretro.joey64.launcher.components.ListPanel(panel, info, hints, onHints, Modifier.fillMaxSize()) {
        SectionLabel(stringResource(R.string.connect_group))
        JoeyRow(stringResource(R.string.connect_when), Modifier.initialFocus(), value = askChoices[c.ask.ordinal].label + "  ›", sideways = true,
            onFocused = { if (it) onFocused("cnAsk") }) { panel.enter() }
        JoeyRow(stringResource(R.string.pad_builtin), value = builtInChoices[c.builtIn.ordinal].label + "  ›", sideways = true,
            onFocused = { if (it) onFocused("cnBuiltIn") }) { panel.enter() }
    }
}

@Composable
private fun HotkeysPage(editor: ControlsEditor, version: Int, focused: String, hints: List<Hint>, onHints: (List<Hint>) -> Unit,
                        onFocused: (String) -> Unit, onOpen: (Popup) -> Unit, onChange: (Target) -> Unit) {
    val c = JoeyTheme.colors
    @Suppress("UNUSED_EXPRESSION") version
    val h = editor.hotkeys
    // Fast-forward and Quit game open their own popups (their button and how they work); every other row opens HotkeyPopup.
    val popupRows = mapOf(HotkeyAction.FastForward to Popup.FastForward(), HotkeyAction.SlowMotion to Popup.SlowMotion(),
        HotkeyAction.Rewind to Popup.Rewind(), HotkeyAction.Quit to Popup.QuitGame())
    @Composable
    fun row(a: HotkeyAction) = JoeyRow(hotkeyActionLabel(a), value = localizedHotkeyValue(h, a) + if (a in popupRows) "  ›" else "", sideways = true,
        onFocused = { if (it) onFocused("hk" + a.name) }) {
        onOpen(popupRows[a] ?: Popup.Hotkey(a))
    }
    Column(Modifier.fillMaxSize()) {
    // One list with the panel beside it (approved 2026-11-11, Hotkeys included).
    val hkPanel = com.joeysretro.joey64.launcher.components.rememberListPanel()
    val hkInfo = if (focused == "hkButton") com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(R.string.bind_hotkey),
            stringResource(R.string.hotkey_help_modifier),
            lines = listOf(stringResource(R.string.ra_settings_now) to hotkeyKey(h.button)))
        else HotkeyAction.entries.firstOrNull { "hk" + it.name == focused }?.let { a ->
            com.joeysretro.joey64.launcher.components.PanelInfo(hotkeyActionLabel(a), hotkeyDescription(a) ?: "", lines = listOf(stringResource(R.string.extra_macro_button) to localizedHotkeyValue(h, a)) + when (a) {
                // D6 (approved 2026-11-11): the panel shows each speed hotkey's mode and speed too.
                HotkeyAction.FastForward -> listOf("Mode" to h.ffMode.label, "Speed" to "${h.ffSpeed}%")
                HotkeyAction.SlowMotion -> listOf("Mode" to h.slowMode.label, "Speed" to "${h.slowSpeed}%")
                HotkeyAction.Rewind -> listOf("Rewind" to (if (h.rewindOn) "On" else "Off"),
                    "How far back" to Hotkeys.rewindSecondsLabel(h.rewindSeconds))
                else -> emptyList()
            })
        } ?: if (focused == "tabs") com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(R.string.ctl_players), stringResource(R.string.ctl_tabs_help))
        else com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(R.string.pad_hotkeys), "")
    com.joeysretro.joey64.launcher.components.ListPanel(hkPanel, hkInfo, hints, onHints, Modifier.weight(1f)) {
            SectionLabel(stringResource(R.string.bind_hotkey))
            JoeyRow(stringResource(R.string.bind_hotkey), Modifier.initialFocus(), value = hotkeyKey(h.button) + "  ›", sideways = true,
                onFocused = { if (it) onFocused("hkButton") }) { onChange(Target.HotkeyButton) }
            SectionLabel(stringResource(R.string.display_save_states))
            for (a in listOf(HotkeyAction.Save, HotkeyAction.Load, HotkeyAction.NextSlot, HotkeyAction.PrevSlot, HotkeyAction.UndoLoad, HotkeyAction.UndoSave)) row(a)
            SectionLabel(stringResource(R.string.settings_tab_audio))
            for (a in listOf(HotkeyAction.VolumeUp, HotkeyAction.VolumeDown, HotkeyAction.Mute)) row(a)
            SectionLabel(stringResource(R.string.settings_tab_video))
            for (a in listOf(HotkeyAction.UpscaleUp, HotkeyAction.UpscaleDown, HotkeyAction.NextShader, HotkeyAction.ShaderToggle)) row(a)
            SectionLabel(stringResource(R.string.audit_lib_games))
            for (a in listOf(HotkeyAction.PauseMenu, HotkeyAction.Pause, HotkeyAction.FrameAdvance, HotkeyAction.FastForward, HotkeyAction.SlowMotion, HotkeyAction.Rewind, HotkeyAction.Turbo, HotkeyAction.DPadSwap, HotkeyAction.Screenshot, HotkeyAction.Stats,
                HotkeyAction.Achievements, HotkeyAction.GameShark, HotkeyAction.Reset, HotkeyAction.Quit)) row(a)
    }
    }
}

/** A hotkey's value on the page and in its popup: "Select + R1", just "Back" on its own, or Not set. */
/** The tab row's help, on a player's tab and on Hotkeys (it was a bare stringResource(R.string.pad_hotkeys) there, Thor 2026-11-12). */
private const val TABS_HELP = "Each player's controller and buttons, then the hotkeys and what happens when a controller connects. ◀ ▶ and A pick one."

internal fun hotkeyValue(h: Hotkeys, a: HotkeyAction): String {
    val k = h.keys[a] ?: return InputNames.NOT_SET
    return if (h.isAlone(a)) hotkeyKey(k) else hotkeyKey(h.button) + " + " + hotkeyKey(k)
}

/** The page's line for a focused hotkey (approved hotkeys mockup 2026-11-07 for Volume up and Upscale up). */
@Composable
private fun hotkeyDescription(a: HotkeyAction): String? = when (a) {
    HotkeyAction.FastForward -> stringResource(R.string.hotkey_help_fast_forward)
    HotkeyAction.Quit -> stringResource(R.string.hotkey_help_quit)
    HotkeyAction.SlowMotion -> stringResource(R.string.hotkey_help_slow_motion)
    HotkeyAction.Rewind -> stringResource(R.string.hotkey_help_rewind)
    HotkeyAction.Stats -> stringResource(R.string.hotkey_help_stats)
    HotkeyAction.VolumeUp -> stringResource(R.string.hotkey_help_volume_up)
    HotkeyAction.VolumeDown -> stringResource(R.string.hotkey_help_volume_down)
    HotkeyAction.Mute -> stringResource(R.string.hotkey_help_mute)
    HotkeyAction.UpscaleUp -> stringResource(R.string.hotkey_help_upscale_up)
    HotkeyAction.UpscaleDown -> stringResource(R.string.hotkey_help_upscale_down)
    HotkeyAction.Pause -> stringResource(R.string.hotkey_help_pause)
    HotkeyAction.FrameAdvance -> stringResource(R.string.hotkey_help_frame_advance)
    HotkeyAction.Achievements -> stringResource(R.string.hotkey_help_achievements)
    HotkeyAction.UndoLoad -> stringResource(R.string.hotkey_help_undo_load)
    HotkeyAction.UndoSave -> stringResource(R.string.hotkey_help_undo_save)
    HotkeyAction.Turbo -> stringResource(R.string.hotkey_help_turbo)
    HotkeyAction.DPadSwap -> stringResource(R.string.hotkey_help_d_pad_swap)
    HotkeyAction.NextShader -> stringResource(R.string.hotkey_help_next_shader)
    HotkeyAction.ShaderToggle -> stringResource(R.string.hotkey_help_shader_toggle)
    else -> null
}

/** The popup's line under its title: what the hotkey does. */
@Composable
private fun hotkeyPopupLine(a: HotkeyAction): String = when (a) {
    HotkeyAction.Save -> stringResource(R.string.hotkey_popup_save)
    HotkeyAction.Load -> stringResource(R.string.hotkey_popup_load)
    HotkeyAction.NextSlot -> stringResource(R.string.hotkey_popup_next_slot)
    HotkeyAction.PrevSlot -> stringResource(R.string.hotkey_popup_prev_slot)
    HotkeyAction.VolumeUp -> stringResource(R.string.hotkey_popup_volume_up)
    HotkeyAction.VolumeDown -> stringResource(R.string.hotkey_popup_volume_down)
    HotkeyAction.Mute -> stringResource(R.string.hotkey_popup_mute)
    HotkeyAction.UpscaleUp -> stringResource(R.string.hotkey_popup_upscale_up)
    HotkeyAction.UpscaleDown -> stringResource(R.string.hotkey_popup_upscale_down)
    HotkeyAction.PauseMenu -> stringResource(R.string.hotkey_popup_pause_menu)
    HotkeyAction.Pause -> stringResource(R.string.hotkey_popup_pause)
    HotkeyAction.FrameAdvance -> stringResource(R.string.hotkey_popup_frame_advance)
    HotkeyAction.Screenshot -> stringResource(R.string.hotkey_popup_screenshot)
    HotkeyAction.Stats -> stringResource(R.string.hotkey_popup_stats)
    HotkeyAction.Achievements -> stringResource(R.string.hotkey_popup_achievements)
    HotkeyAction.GameShark -> stringResource(R.string.hotkey_popup_game_shark)
    HotkeyAction.Reset -> stringResource(R.string.hotkey_popup_reset)
    HotkeyAction.UndoLoad -> stringResource(R.string.hotkey_popup_undo_load)
    HotkeyAction.UndoSave -> stringResource(R.string.hotkey_popup_undo_save)
    HotkeyAction.Turbo -> stringResource(R.string.hotkey_popup_turbo)
    HotkeyAction.DPadSwap -> stringResource(R.string.hotkey_popup_d_pad_swap)
    HotkeyAction.NextShader -> stringResource(R.string.hotkey_popup_next_shader)
    HotkeyAction.ShaderToggle -> stringResource(R.string.hotkey_popup_shader_toggle)
    HotkeyAction.FastForward, HotkeyAction.SlowMotion, HotkeyAction.Rewind, HotkeyAction.Quit -> ""
}

/** "Needs the hotkey button" (approved hotkeys mockup 2026-11-07): A turns it On or Off. */
@Composable
private fun NeedsHotkeyRow(h: Hotkeys, a: HotkeyAction, start: Boolean, onRow: () -> Unit, onSet: (Hotkeys) -> Unit) {
    val alone = h.isAlone(a)
    JoeyRow(stringResource(R.string.hotkey_needs_modifier), Modifier.initialFocus(start), value = stringResource(if (alone) R.string.value_off else R.string.value_on),
        detail = if (alone) "Off: the button does it on its own." else "On: hold ${hotkeyKey(h.button)}, then press the button.",
        onFocused = { if (it) onRow() }) { onSet(h.withAlone(a, !alone)) }
}

/** On its own on one of Player 1's N64 buttons: the game doesn't get that button while the hotkey has it. */
@Composable
private fun TakenFromPlayer1(h: Hotkeys, a: HotkeyAction, player1: PlayerSetup) {
    val k = h.keys[a] ?: return
    if (!h.isAlone(a)) return
    val b = N64Button.entries.firstOrNull { b -> player1.inputs(b).any { (it as? PadInput.Key)?.code == k } }
    val name = when {
        b == null -> if (player1.stick.usesDPad && k in DPAD_KEYS) "the stick" else return
        b in N64Button.DPAD -> "D-pad ${b.label.lowercase()}"
        b in N64Button.C -> "C ${b.label.lowercase()}"
        else -> b.label
    }
    PopupWarnNote("${hotkeyKey(k)} is $name for Player 1. While ${a.label} has it on its own, the game doesn't get $name.")
}

/** Approved hotkeys mockup (2026-11-07): a hotkey's Button and whether it needs the hotkey button. */
@Composable
private fun HotkeyPopup(a: HotkeyAction, editor: ControlsEditor, version: Int, startRow: String, onDismiss: () -> Unit,
                        player1: PlayerSetup, onButton: () -> Unit, onSet: (Hotkeys) -> Unit) {
    @Suppress("UNUSED_EXPRESSION") version
    val h = editor.hotkeys
    var row by remember { mutableStateOf(startRow) }
    JoeyDialog(onDismiss = onDismiss, width = 420.dp, hints = listOf(Hint("A", "Select"), Hint("B", "Close"))) {
        Column {
            PopupTitle(hotkeyActionLabel(a), hotkeyPopupLine(a))
            JoeyRow(stringResource(R.string.extra_macro_button), Modifier.initialFocus(startRow == "button"), value = (h.keys[a]?.let { hotkeyKey(it) } ?: InputNames.NOT_SET) + "  ›",
                onFocused = { if (it) row = "button" }, onClick = onButton)
            NeedsHotkeyRow(h, a, startRow == "alone", { row = "alone" }, onSet)
            TakenFromPlayer1(h, a, player1)
        }
    }
}

/** Approved fast-forward popup (2026-11-07): Button (set like the other hotkeys), Mode, Speed (Left / Right). */
@Composable
private fun FastForwardPopup(editor: ControlsEditor, version: Int, startRow: String, onDismiss: () -> Unit, player1: PlayerSetup,
                             onButton: () -> Unit, onMode: () -> Unit, onSet: (Hotkeys) -> Unit) {
    @Suppress("UNUSED_EXPRESSION") version
    val h = editor.hotkeys
    var row by remember { mutableStateOf(startRow) }
    val button = h.keys[HotkeyAction.FastForward]
    val buttonName = hotkeyValue(h, HotkeyAction.FastForward)
    JoeyDialog(onDismiss = onDismiss, width = 400.dp,
        hints = when (row) {
            "speed" -> listOf(Hint("◀▶", "Change"), Hint("B", "Close"))
            "button" -> listOf(Hint("A", "Change"), Hint("X", "Clear"), Hint("B", "Close"))
            else -> listOf(Hint("A", "Select"), Hint("B", "Close"))
        },
        onPadButton = { code -> if (code == KeyEvent.KEYCODE_BUTTON_X && row == "button") onSet(h.withKey(HotkeyAction.FastForward, null)) }) {
        Column {
            PopupTitle(hotkeyActionLabel(HotkeyAction.FastForward))
            JoeyRow(stringResource(R.string.extra_macro_button), Modifier.initialFocus(startRow == "button"), value = buttonName, onFocused = { if (it) row = "button" }, onClick = onButton)
            NeedsHotkeyRow(h, HotkeyAction.FastForward, startRow == "alone", { row = "alone" }, onSet)
            JoeyRow(stringResource(R.string.hotkey_mode), Modifier.initialFocus(startRow == "mode"), value = h.ffMode.label + "  ›", experimental = h.ffMode.experimental,
                onFocused = { if (it) row = "mode" }, onClick = onMode)
            JoeyRow(stringResource(R.string.extra_turbo_speed), Modifier.initialFocus(startRow == "speed").onPreviewKeyEvent { e ->
                val n = e.nativeKeyEvent
                val step = when (n.keyCode) { KeyEvent.KEYCODE_DPAD_LEFT -> -1; KeyEvent.KEYCODE_DPAD_RIGHT -> 1; else -> 0 }
                if (step == 0) return@onPreviewKeyEvent false
                if (n.action == KeyEvent.ACTION_DOWN) {
                    val i = (Hotkeys.FF_SPEEDS.indexOf(h.ffSpeed).takeIf { it >= 0 } ?: Hotkeys.FF_SPEEDS.lastIndex) + step
                    onSet(h.copy(ffSpeed = Hotkeys.FF_SPEEDS[i.coerceIn(0, Hotkeys.FF_SPEEDS.lastIndex)]))
                }
                true
            }, value = "◀ ${h.ffSpeed}% ▶", sideways = true, onFocused = { if (it) row = "speed" })
            if (h.ffMode == FastForwardMode.Adaptive && button != null && !Hotkeys.hasPressure(button))
                PopupInfoNote("${hotkeyKey(button)} can't sense how hard it's pressed, so Adaptive works like Hold.")
            if (row == "alone") TakenFromPlayer1(h, HotkeyAction.FastForward, player1)
            Spacer(Modifier.height(6.dp))
            when (row) {
                "speed" -> DescriptionLine("Speed", "The top speed. Adaptive goes from normal speed up to this as you press harder.")
                "mode" -> DescriptionLine("Mode", "Toggle, Hold or Adaptive. Adaptive is experimental.")
                "alone" -> {}
                else -> DescriptionLine("Button", if (h.isAlone(HotkeyAction.FastForward)) "On its own, without the hotkey button." else "Held with ${hotkeyKey(h.button)}, the hotkey button.")
            }
        }
    }
}

/** The Button row of the Slow motion and Rewind popups: X clears it, as Fast-forward's. */
private fun buttonHints(row: String, extra: List<Hint> = emptyList()) = when (row) {
    "button" -> listOf(Hint("A", "Change"), Hint("X", "Clear"), Hint("B", "Close"))
    else -> extra.ifEmpty { listOf(Hint("A", "Select"), Hint("B", "Close")) }
}

/** Approved Slow motion popup (2026-11-08): Button, Needs the hotkey button, Mode (Toggle or Hold), Speed 20-90%. */
@Composable
private fun SlowMotionPopup(editor: ControlsEditor, version: Int, startRow: String, onDismiss: () -> Unit, player1: PlayerSetup,
                            onButton: () -> Unit, onMode: () -> Unit, onSet: (Hotkeys) -> Unit) {
    @Suppress("UNUSED_EXPRESSION") version
    val h = editor.hotkeys
    var row by remember { mutableStateOf(startRow) }
    val a = HotkeyAction.SlowMotion
    JoeyDialog(onDismiss = onDismiss, width = 400.dp,
        hints = buttonHints(row, if (row == "speed") listOf(Hint("◀▶", "Change"), Hint("B", "Close")) else emptyList()),
        onPadButton = { code -> if (code == KeyEvent.KEYCODE_BUTTON_X && row == "button") onSet(h.withKey(a, null)) }) {
        Column {
            PopupTitle(hotkeyActionLabel(HotkeyAction.SlowMotion), stringResource(R.string.hotkey_slow_help))
            JoeyRow(stringResource(R.string.extra_macro_button), Modifier.initialFocus(startRow == "button"), value = localizedHotkeyValue(h, a) + "  ›", onFocused = { if (it) row = "button" }, onClick = onButton)
            NeedsHotkeyRow(h, a, startRow == "alone", { row = "alone" }, onSet)
            JoeyRow(stringResource(R.string.hotkey_mode), Modifier.initialFocus(startRow == "mode"), value = h.slowMode.label + "  ›", onFocused = { if (it) row = "mode" }, onClick = onMode)
            JoeyRow(stringResource(R.string.extra_turbo_speed), Modifier.initialFocus(startRow == "speed").onPreviewKeyEvent { e ->
                val n = e.nativeKeyEvent
                val step = when (n.keyCode) { KeyEvent.KEYCODE_DPAD_LEFT -> -1; KeyEvent.KEYCODE_DPAD_RIGHT -> 1; else -> 0 }
                if (step == 0) return@onPreviewKeyEvent false
                if (n.action == KeyEvent.ACTION_DOWN) {
                    val i = (Hotkeys.SLOW_SPEEDS.indexOf(h.slowSpeed).takeIf { it >= 0 } ?: Hotkeys.SLOW_SPEEDS.indexOf(Hotkeys.SLOW_SPEED_DEFAULT)) + step
                    onSet(h.copy(slowSpeed = Hotkeys.SLOW_SPEEDS[i.coerceIn(0, Hotkeys.SLOW_SPEEDS.lastIndex)]))
                }
                true
            }, value = "◀ ${h.slowSpeed}% ▶", sideways = true, onFocused = { if (it) row = "speed" })
            if (row == "alone") TakenFromPlayer1(h, a, player1)
            Spacer(Modifier.height(6.dp))
            when (row) {
                "speed" -> DescriptionLine("Speed", "How slow: ${h.slowSpeed}% is ${if (h.slowSpeed == 50) "half" else "${h.slowSpeed}% of full"} speed.")
                "mode" -> DescriptionLine("Mode", "Toggle or Hold.")
                "alone" -> {}
                else -> DescriptionLine("Button", if (h.isAlone(a)) "On its own, without the hotkey button." else "Held with ${hotkeyKey(h.button)}, the hotkey button.")
            }
        }
    }
}

/** Approved Rewind popup (2026-11-08): Button, Needs the hotkey button, Rewind (records while playing), How far back, Steps, and what it costs. */
@Composable
private fun RewindPopup(editor: ControlsEditor, version: Int, startRow: String, onDismiss: () -> Unit, player1: PlayerSetup,
                        onButton: () -> Unit, onBack: () -> Unit, onSteps: () -> Unit, onSet: (Hotkeys) -> Unit) {
    @Suppress("UNUSED_EXPRESSION") version
    val h = editor.hotkeys
    var row by remember { mutableStateOf(startRow) }
    val a = HotkeyAction.Rewind
    JoeyDialog(onDismiss = onDismiss, width = 420.dp, hints = buttonHints(row),
        onPadButton = { code -> if (code == KeyEvent.KEYCODE_BUTTON_X && row == "button") onSet(h.withKey(a, null)) }) {
        Column {
            PopupTitle(hotkeyActionLabel(HotkeyAction.Rewind), stringResource(R.string.hotkey_rewind_help))
            JoeyRow(stringResource(R.string.extra_macro_button), Modifier.initialFocus(startRow == "button"), value = localizedHotkeyValue(h, a) + "  ›", onFocused = { if (it) row = "button" }, onClick = onButton)
            NeedsHotkeyRow(h, a, startRow == "alone", { row = "alone" }, onSet)
            JoeyRow("Rewind", Modifier.initialFocus(startRow == "on"), value = stringResource(if (h.rewindOn) R.string.value_on else R.string.value_off),
                detail = if (h.rewindOn) "Records while you play." else "Not recording",
                onFocused = { if (it) row = "on" }) { onSet(h.copy(rewindOn = !h.rewindOn)) }
            JoeyRow(stringResource(R.string.hotkey_rewind_depth), Modifier.initialFocus(startRow == "back"), value = Hotkeys.rewindSecondsLabel(h.rewindSeconds) + "  ›",
                onFocused = { if (it) row = "back" }, onClick = onBack)
            JoeyRow(stringResource(R.string.hotkey_rewind_steps), Modifier.initialFocus(startRow == "steps"), value = Hotkeys.rewindEveryLabel(h.rewindEvery) + "  ›",
                onFocused = { if (it) row = "steps" }, onClick = onSteps)
            PopupInfoNote("About ${Hotkeys.rewindMb(h.rewindSeconds, h.rewindEvery)} MB of memory for ${Hotkeys.rewindSecondsLabel(h.rewindSeconds)} at " +
                "${Hotkeys.rewindEveryLabel(h.rewindEvery).lowercase()}, and about 3 ms of work for each moment kept (Thor).")
            if (row == "alone") TakenFromPlayer1(h, a, player1)
            Spacer(Modifier.height(6.dp))
            when (row) {
                "on" -> DescriptionLine("Rewind", "Off by default: recording takes memory and a little work every frame.")
                "back" -> DescriptionLine("How far back", "The oldest moment rewind can go back to.")
                "steps" -> DescriptionLine("Steps", "How often a moment is kept.")
                "alone" -> {}
                else -> DescriptionLine("Button", if (h.isAlone(a)) "On its own, without the hotkey button." else "Held with ${hotkeyKey(h.button)}, the hotkey button.")
            }
        }
    }
}

/** Approved Quit game popup (2026-11-07): Button, and Quit to (the library, or out of Joey64). */
@Composable
private fun QuitGamePopup(editor: ControlsEditor, version: Int, startRow: String, onDismiss: () -> Unit, player1: PlayerSetup,
                          onButton: () -> Unit, onQuitTo: () -> Unit, onSet: (Hotkeys) -> Unit) {
    @Suppress("UNUSED_EXPRESSION") version
    val h = editor.hotkeys
    var row by remember { mutableStateOf(startRow) }
    val buttonName = hotkeyValue(h, HotkeyAction.Quit)
    JoeyDialog(onDismiss = onDismiss, width = 400.dp,
        hints = if (row == "button") listOf(Hint("A", "Change"), Hint("X", "Clear"), Hint("B", "Close")) else listOf(Hint("A", "Select"), Hint("B", "Close")),
        onPadButton = { code -> if (code == KeyEvent.KEYCODE_BUTTON_X && row == "button") onSet(h.withKey(HotkeyAction.Quit, null)) }) {
        Column {
            PopupTitle(hotkeyActionLabel(HotkeyAction.Quit))
            JoeyRow(stringResource(R.string.extra_macro_button), Modifier.initialFocus(startRow == "button"), value = buttonName, onFocused = { if (it) row = "button" }, onClick = onButton)
            NeedsHotkeyRow(h, HotkeyAction.Quit, startRow == "alone", { row = "alone" }, onSet)
            JoeyRow(stringResource(R.string.hotkey_quit_to), Modifier.initialFocus(startRow == "to"), value = h.quitTo.label + "  ›", onFocused = { if (it) row = "to" }, onClick = onQuitTo)
            if (row == "alone") TakenFromPlayer1(h, HotkeyAction.Quit, player1)
            Spacer(Modifier.height(6.dp))
            when (row) {
                "to" -> DescriptionLine("Quit to", "Where you land after quitting. An auto save state is made either way.")
                "alone" -> {}
                else -> DescriptionLine("Button", (if (h.isAlone(HotkeyAction.Quit)) "On its own, without the hotkey button." else "Held with ${hotkeyKey(h.button)}, the hotkey button.") +
                    " The pause menu's Quit follows Quit to.")
            }
        }
    }
}

// ---- popups ----

internal data class Choice(val label: String, val detail: String?, val on: Boolean, val value: String? = null, val experimental: Boolean = false,
                            /** False: greyed, A does nothing (Transfer Pak on All games). */ val enabled: Boolean = true)

@Composable
private fun Tick() {
    Icon(painterResource(R.drawable.ic_tick), contentDescription = "Chosen", tint = JoeyTheme.colors.gold, modifier = Modifier.size(18.dp))
}

@Composable
internal fun ChoicePopup(title: String, subtitle: String?, choices: List<Choice>, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    JoeyDialog(onDismiss = onDismiss, hints = listOf(Hint("A", "Select"), Hint("B", "Close")), width = 470.dp) {
        Column {
            PopupTitle(title, subtitle)
            PopupRows { choices.forEachIndexed { i, ch ->
                JoeyRow(ch.label, Modifier.initialFocus(ch.on), value = ch.value, detail = ch.detail, experimental = ch.experimental,
                    enabled = ch.enabled, trailing = if (ch.on) { _ -> Tick() } else null) { if (ch.enabled) onPick(i) }
            } }
        }
    }
}

/** Mockup 2: one controller per player; one another player has says so, and picking it swaps the two. */
@Composable
private fun ControllerPopup(player: Int, devices: List<DeviceChoice>, pads: List<android.view.InputDevice>, onDismiss: () -> Unit,
                            onPick: (DeviceChoice, android.view.InputDevice?) -> Unit) {
    val mine = devices[player]
    @Composable
    fun takenBy(d: DeviceChoice) = devices.indices.firstOrNull { it != player && devices[it] == d }?.let { stringResource(R.string.pad_player, it + 1) }
    val builtInDetail = stringResource(R.string.control_device_detail)
    val connected = stringResource(R.string.control_connected)
    val disconnected = stringResource(R.string.control_disconnected)
    val entries = buildList {
        val builtIn = pads.firstOrNull { PadDevices.isBuiltIn(it) }
        if (builtIn != null || mine == DeviceChoice.BuiltIn || devices.contains(DeviceChoice.BuiltIn))
            add(Triple(DeviceChoice.BuiltIn as DeviceChoice, builtIn, builtInDetail))
        for (d in pads) if (!PadDevices.isBuiltIn(d)) add(Triple(PadDevices.choiceFor(d), d, if (d.isExternal) connected else null))
        // Controllers players have that aren't connected now.
        for (d in devices) if (d is DeviceChoice.Pad && none { it.first == d }) add(Triple(d as DeviceChoice, null, disconnected))
    }
    JoeyDialog(onDismiss = onDismiss, hints = listOf(Hint("A", "Select"), Hint("B", "Close")), width = 470.dp) {
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
            PopupTitle(stringResource(R.string.control_pick_title, player + 1), stringResource(R.string.control_pick_help, player + 1))
            for ((choice, d, detail) in entries) {
                val on = choice == mine
                JoeyRow(controllerDeviceName(choice), Modifier.initialFocus(on), detail = detail, value = takenBy(choice),
                    trailing = if (on) { _ -> Tick() } else null) { onPick(choice, d) }
            }
            PopupDivider()
            JoeyRow(stringResource(R.string.pad_none), Modifier.initialFocus(mine == DeviceChoice.None), detail = stringResource(R.string.control_no_player, player + 1),
                trailing = if (mine == DeviceChoice.None) { _ -> Tick() } else null) { onPick(DeviceChoice.None, null) }
        }
    }
}

/** Mockup 4: asks first, since it replaces changes made by hand. */
@Composable
private fun AutoMapConfirm(player: Int, name: String, dev: android.view.InputDevice?, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val known = dev?.let { PadDevices.layouts(it) }.orEmpty()
    val p = "Player ${player + 1}"
    val text = if (known.isNotEmpty())
        "Sets $p's buttons from Joey64's list for this controller (${known.first().name}${if (known.size > 1) ", or another that shares its ID" else ""}). Buttons you changed for $p go back to these."
    else "Sets $p's buttons by where they sit on this controller: A on the bottom face button, B on the left one, Z on the left trigger, " +
        "the C buttons on the right stick. Buttons you changed for $p go back to these."
    JoeyDialog(onDismiss = onDismiss, hints = listOf(Hint("A", "Select"), Hint("B", "Cancel")), width = 470.dp) {
        Column {
            PopupTitle("Auto map $name?")
            PopupNote(text)
            ButtonRow(Modifier.padding(horizontal = 10.dp).padding(top = 12.dp, bottom = 2.dp)) {
                JoeyButton("Auto map", primary = true, modifier = Modifier.initialFocus(), onClick = onConfirm)
                JoeyButton("Cancel", primary = false, onClick = onDismiss)
            }
        }
    }
}

/** The 5 s bar: runs down, then [onTimeout]. */
@Composable
internal fun TimeBar(onTimeout: () -> Unit) {
    val c = JoeyTheme.colors
    val left = remember { Animatable(1f) }
    val timeout by rememberUpdatedState(onTimeout)
    LaunchedEffect(Unit) {
        left.animateTo(0f, tween(5_000, easing = LinearEasing))
        timeout()
    }
    Box(Modifier.fillMaxWidth().height(4.dp).background(c.separator, RoundedCornerShape(2.dp))) {
        Box(Modifier.fillMaxWidth(left.value).fillMaxHeight().background(c.gold, RoundedCornerShape(2.dp)))
    }
}

@Composable
internal fun PressBody(title: String, line: String, note: String) {
    val c = JoeyTheme.colors
    PopupTitle(title)
    Text(line, style = JoeyTheme.type.body, color = c.text, modifier = Modifier.padding(horizontal = 10.dp).padding(top = 6.dp, bottom = 12.dp))
}

/** Mockup 4b: one press of A tells which layout a shared ID is. The bar running out, or a button no layout has, maps by position. */
@Composable
private fun OnePressPopup(name: String, onResult: (Int?) -> Unit) {
    var done by remember { mutableStateOf(false) }
    fun finish(code: Int?) { if (!done) { done = true; onResult(code) } }
    JoeyDialog(onDismiss = { finish(null) }, hints = listOf(Hint("", "Any button you press is used")), dismissible = false, width = 400.dp) {
        CaptureInput(active = !done) { input, _ -> if (input is PadInput.Key) finish(input.code) }
        Column(Modifier.padding(horizontal = 8.dp)) {
            PressBody("Auto map $name", "Press A on the controller.", "")
            Box(Modifier.padding(horizontal = 10.dp)) { TimeBar { finish(null) } }
            PopupNote("Several controllers share this one's ID. The button you press tells Joey64 which one it is.")
        }
    }
}

/** Mockups 5 and 7: press the button to use; the bar runs out in 5 s and the row keeps what it had. Any button counts, even B. */
@Composable
private fun RemapPopup(target: Target, setup: PlayerSetup, editor: ControlsEditor, face: AutoMap.FaceCodes?, cn: Map<PadInput, N64Button>?, onResult: (PadInput?, Int?) -> Unit) {
    var done by remember { mutableStateOf(false) }
    fun finish(input: PadInput?, code: Int?) { if (!done) { done = true; onResult(input, code) } }
    var refused by remember { mutableStateOf(false) }
    val h = editor.hotkeys
    val (title, line, note) = when (target) {
        is Target.Button -> {
            val name = buttonName(target.b)
            val ins = setup.inputs(target.b)
            val names = ins.map { InputNames.of(it, face, cn) }
            when (val slot = target.slot) {
                // Add a button (approved multimap mockup 3): "Adds it: A and R2 stay".
                ADD -> Triple(name, stringResource(R.string.bind_press_another), when (names.size) {
                    0 -> stringResource(R.string.bind_keep_unset)
                    1 -> stringResource(R.string.bind_add_one, names[0])
                    else -> stringResource(R.string.bind_add_many, names.dropLast(1).joinToString(", "), names.last())
                })
                null -> Triple(name, stringResource(R.string.bind_press), if (ins.isEmpty()) stringResource(R.string.bind_keep_unset)
                    else stringResource(R.string.bind_keep, InputNames.list(ins, face, cn)))
                else -> Triple(name, stringResource(R.string.bind_press), stringResource(R.string.bind_keep, names.getOrElse(slot) { stringResource(R.string.control_unbound) }))
            }
        }
        Target.CHold -> Triple(stringResource(R.string.ctl_hold), stringResource(R.string.bind_press_hold),
            setup.cHold?.let { stringResource(R.string.bind_keep, InputNames.key(it.code, null)) } ?: stringResource(R.string.bind_keep_none))
        Target.HotkeyButton -> Triple(stringResource(R.string.bind_hotkey), stringResource(R.string.bind_press_hotkey),
            stringResource(R.string.bind_reserved, hotkeyKey(h.button)))
        is Target.Hotkey -> {
            val now = h.keys[target.action]
            Triple(hotkeyActionLabel(target.action), if (h.isAlone(target.action)) stringResource(R.string.bind_press) else stringResource(R.string.bind_press_with, hotkeyKey(h.button)),
                if (now == null) stringResource(R.string.bind_keep_unset) else stringResource(R.string.bind_keep, hotkeyKey(now)))
        }
    }
    JoeyDialog(onDismiss = { finish(null, null) }, hints = listOf(Hint("", stringResource(R.string.bind_any))), dismissible = false, width = 380.dp) {
        CaptureInput(active = !done, keysOnly = target !is Target.Button) { input, _ ->
            val code = (input as? PadInput.Key)?.code
            // A hotkey on the hotkey button's own key can't be pressed ("L3 + L3"): that press isn't taken.
            if (target is Target.Hotkey && code != null && code == h.button) refused = true else finish(input, code)
        }
        Column(Modifier.padding(horizontal = 8.dp)) {
            PressBody(title, line, note)
            Box(Modifier.padding(horizontal = 10.dp)) { TimeBar { finish(null, null) } }
            PopupNote(if (refused) "${hotkeyKey(h.button)} is the hotkey button. Press another button." else note)
        }
    }
}

@Composable
private fun localizedHotkeyValue(hotkeys: Hotkeys, action: HotkeyAction): String =
    if (hotkeys.keys[action] == null) stringResource(R.string.control_unbound) else hotkeyValue(hotkeys, action)

@Composable
private fun hotkeyActionLabel(action: HotkeyAction): String = stringResource(when (action) {
    HotkeyAction.Save -> R.string.hotkey_action_save
    HotkeyAction.Load -> R.string.hotkey_action_load
    HotkeyAction.NextSlot -> R.string.hotkey_action_next_slot
    HotkeyAction.PrevSlot -> R.string.hotkey_action_prev_slot
    HotkeyAction.VolumeUp -> R.string.hotkey_action_volume_up
    HotkeyAction.VolumeDown -> R.string.hotkey_action_volume_down
    HotkeyAction.Mute -> R.string.hotkey_action_mute
    HotkeyAction.UpscaleUp -> R.string.hotkey_action_upscale_up
    HotkeyAction.UpscaleDown -> R.string.hotkey_action_upscale_down
    HotkeyAction.NextShader -> R.string.hotkey_action_next_shader
    HotkeyAction.ShaderToggle -> R.string.hotkey_action_shader_toggle
    HotkeyAction.PauseMenu -> R.string.hotkey_action_pause_menu
    HotkeyAction.Pause -> R.string.hotkey_action_pause
    HotkeyAction.FrameAdvance -> R.string.hotkey_action_frame_advance
    HotkeyAction.FastForward -> R.string.hotkey_action_fast_forward
    HotkeyAction.SlowMotion -> R.string.hotkey_action_slow_motion
    HotkeyAction.Rewind -> R.string.hotkey_action_rewind
    HotkeyAction.Screenshot -> R.string.hotkey_action_screenshot
    HotkeyAction.Stats -> R.string.hotkey_action_stats
    HotkeyAction.Achievements -> R.string.hotkey_action_achievements
    HotkeyAction.UndoLoad -> R.string.hotkey_action_undo_load
    HotkeyAction.UndoSave -> R.string.hotkey_action_undo_save
    HotkeyAction.Turbo -> R.string.hotkey_action_turbo
    HotkeyAction.DPadSwap -> R.string.hotkey_action_d_pad_swap
    HotkeyAction.GameShark -> R.string.hotkey_action_game_shark
    HotkeyAction.Reset -> R.string.hotkey_action_reset
    HotkeyAction.Quit -> R.string.hotkey_action_quit
})

@Composable
private fun localizedBinding(input: PadInput, face: AutoMap.FaceCodes?, cn: Map<PadInput, N64Button>?): String {
    if (input !is PadInput.Key || cn?.containsKey(input) == true) return InputNames.of(input, face, cn)
    val position = InputNames.facePosition(input.code, face) ?: return InputNames.key(input.code, null)
    return stringResource(when (position) {
        InputNames.FacePosition.Bottom -> R.string.bind_face_bottom
        InputNames.FacePosition.Right -> R.string.bind_face_right
        InputNames.FacePosition.Left -> R.string.bind_face_left
        InputNames.FacePosition.Top -> R.string.bind_face_top
    }, InputNames.key(input.code, null))
}
