package com.joeysretro.joey64.launcher.screens

import androidx.compose.ui.res.stringResource
import com.joeysretro.joey64.R
import com.joeysretro.joey64.launcher.components.PopupRows
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.joeysretro.joey64.JLog
import com.joeysretro.joey64.emulation.EmuAuto
import com.joeysretro.joey64.emulation.EmuChoices
import com.joeysretro.joey64.emulation.EmuKey
import com.joeysretro.joey64.emulation.EmuSettings
import com.joeysretro.joey64.emulation.EmuStore
import com.joeysretro.joey64.emulation.ExpansionPak
import com.joeysretro.joey64.launcher.components.DescriptionLine
import com.joeysretro.joey64.launcher.components.Hint
import com.joeysretro.joey64.launcher.components.JoeyDialog
import com.joeysretro.joey64.launcher.components.JoeyRow
import com.joeysretro.joey64.launcher.components.PopupTitle
import com.joeysretro.joey64.launcher.components.SectionLabel
import com.joeysretro.joey64.launcher.components.initialFocus
import com.joeysretro.joey64.launcher.controls.Control
import com.joeysretro.joey64.launcher.data.LibraryDb
import com.joeysretro.joey64.states.GameStates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Settings › Emulation (approved mockup, 2026-11-08: scratchpad build_emu.py). Left, Console: the
 * Expansion Pak, set for one game only (greyed on All games, and for a game that needs it). Right,
 * Advanced: Overclock, CPU core, Thermal fallback. For one game ([target]) a row set for it has the
 * dot and Y puts it back. Performance mode was dropped (Joey 2026-11-08: measured, no difference on the Thor).
 */
@Composable
fun EmulationTab(target: String?, onHints: (List<Hint>) -> Unit, onControl: (((Control) -> Boolean)?) -> Unit, modifier: Modifier = Modifier,
                 /** Game settings' changed row to open at. */
                 start: EmuKey? = null) {
    val context = LocalContext.current
    val store = remember { EmuStore(context) }
    var version by remember { mutableIntStateOf(0) }
    @Suppress("UNUSED_EXPRESSION") version
    val all = remember(version) { store.all() }
    val own = remember(version, target) { target?.let { store.game(it) } ?: emptyMap() }
    val e = EmuSettings.resolve(all, own)
    // The focused row: an EmuKey's name, or one of the Speed group's ids (SPEED_*).
    var focused by remember { mutableStateOf(start?.name ?: EmuKey.ExpansionPak.name) }
    var popup by remember { mutableStateOf<EmuKey?>(null) }
    var speedPopup by remember { mutableStateOf<String?>(null) }
    // The Speed group (approved emuspeed_mock.png, Joey 2026-11-11): the same settings as Controls › Hotkeys'
    // Fast-forward, Slow motion and Rewind popups, in hotkeys.json; the same for every game.
    val controls = remember { com.joeysretro.joey64.controls.ControlsStore(context) }
    var hk by remember { mutableStateOf(controls.hotkeys()) }
    fun setHk(f: (com.joeysretro.joey64.controls.Hotkeys) -> com.joeysretro.joey64.controls.Hotkeys) {
        val h = f(controls.hotkeys()); controls.saveHotkeys(h); hk = h
    }
    val game = target != null
    // The game's header code, for Auto's pick and the Expansion Pak's needs list.
    val code by produceState<String?>(null, target) {
        val t = target ?: return@produceState
        value = withContext(Dispatchers.IO) {
            try { LibraryDb.get(context).gameWithFile(t, GameStates::saveNameOf)?.headerId }
            catch (x: Exception) { JLog.e("Joey64Emu", "can't look up $t: $x"); null }
        }
    }
    val needsPak = ExpansionPak.needed(code)
    val smoother = remember { context.getSharedPreferences("device", android.content.Context.MODE_PRIVATE).let { p ->
        if (p.contains("smoother")) p.getBoolean("smoother", false) else null } }

    // From the store, not this composition's maps: the Y handler and popups can hold an older composition's
    // functions, which wrote the tab as it was then and undid the changes since (code audit 3, M26).
    fun set(k: EmuKey, value: String) {
        if (target == null) store.saveAll(store.all() + (k to value)) else store.saveGame(target, (store.game(target) ?: emptyMap()) + (k to value))
        version++
    }
    fun reset(k: EmuKey) {
        if (target == null) store.saveAll(store.all() - k) else store.saveGame(target, (store.game(target) ?: emptyMap()) - k)
        version++
    }
    // Greyed: the Expansion Pak on All games, or for a game that needs it.
    // Thermal fallback, now in Speed, is the same for every game like the rest of the group (emuspeed_mock screen 4).
    // Overclock while Hardcore is on (this play's, or Settings › RetroAchievements' for the next): greyed, "Normal in
    // Hardcore", as Video's 60 fps row (approved mockup hardcore-overclock, Settings row A, 2026-11-17).
    val hardcore = remember { com.joeysretro.joey64.achievements.RaHardcore.on() || com.joeysretro.joey64.achievements.RaHardcore.wanted(context) }
    fun fixed(k: EmuKey) = (k == EmuKey.ExpansionPak && (!game || needsPak)) || (k == EmuKey.Thermal && game) ||
        (k == EmuKey.Overclock && hardcore)
    // No dot on a greyed row: a game that needs the pak keeps it on whatever its file says.
    fun dot(k: EmuKey) = game && k in own && !fixed(k)
    @Composable
    fun autoGives(k: EmuKey): String? = when (k) {
        EmuKey.CpuCore -> if (game) stringResource(R.string.emu_auto_result, emuValue(k, EmuAuto.cpuCore(code))) else null
        EmuKey.Overclock -> if (game) EmuAuto.overclock(code, smoother)?.let { stringResource(R.string.emu_auto_device, emuValue(k, it)) } else null
        else -> null
    }

    fun keyOf(id: String) = EmuKey.entries.firstOrNull { it.name == id }
    fun fixedRow(id: String) = keyOf(id)?.let { fixed(it) } ?: game
    val defaults = com.joeysretro.joey64.controls.Hotkeys()
    /** Y on a Speed row: back to its default (they have no All games / game split). */
    fun resetSpeed(id: String) = setHk { h -> when (id) {
        SPEED_FF -> h.copy(ffSpeed = defaults.ffSpeed); SPEED_FF_MODE -> h.copy(ffMode = defaults.ffMode)
        SPEED_SLOW -> h.copy(slowSpeed = defaults.slowSpeed); SPEED_SLOW_MODE -> h.copy(slowMode = defaults.slowMode)
        SPEED_RW -> h.copy(rewindOn = defaults.rewindOn); SPEED_RW_BACK -> h.copy(rewindSeconds = defaults.rewindSeconds); else -> h } }

    // The handler is set once per target; it calls this composition's Y (with the game's needs list as loaded since)
    // through rememberUpdatedState.
    val onY by rememberUpdatedState {
        if (popup != null || speedPopup != null || fixedRow(focused)) false
        else { keyOf(focused)?.let { reset(it) } ?: resetSpeed(focused); true }
    }
    LaunchedEffect(target) {
        onControl { ctl -> if (ctl == Control.Search) onY() else false }
    }
    val y = Hint("Y", if (target == null || keyOf(focused) == null) stringResource(R.string.audio_reset) else stringResource(R.string.audio_global))
    val hints = when {
        fixedRow(focused) -> listOf(Hint("B", stringResource(R.string.audio_back)))
        focused == SPEED_FF || focused == SPEED_SLOW -> listOf(Hint("◀▶", stringResource(R.string.audio_change)), y, Hint("B", stringResource(R.string.audio_back)))
        else -> listOf(Hint("A", stringResource(R.string.audio_change)), y, Hint("B", stringResource(R.string.audio_back)))
    }

    // One list with the panel beside it (approved 2026-11-11).
    val panel = com.joeysretro.joey64.launcher.components.rememberListPanel()
    val allE = EmuSettings.resolve(all, null)
    val fk = keyOf(focused)
    val sameForAll = stringResource(R.string.emulation_same_for_all)
    // Run-ahead's device note (approved runahead mockup screen 2): the Resolution note's lower tier.
    val runAheadNote = remember { com.joeysretro.joey64.video.ResNote.runAhead(com.joeysretro.joey64.video.ResNote.of(context)) }
    val info = if (fk != null) {
        val help = when {
            fk == EmuKey.ExpansionPak && !game -> stringResource(R.string.emulation_pak_every_game)
            fk == EmuKey.ExpansionPak && needsPak -> stringResource(R.string.emulation_pak_needed_help)
            fk == EmuKey.Thermal && game -> sameForAll
            fk == EmuKey.Overclock && hardcore -> describe(fk) + " Hardcore plays always run at Normal.\n\n" +
                "Turn Hardcore off in Settings › RetroAchievements to change it."
            dot(fk) -> stringResource(R.string.audio_override_help, emuValue(fk, allE[fk]))
            else -> listOfNotNull(describe(fk), autoGives(fk)?.let { "$it." }).joinToString(" ")
        }
        if (fixed(fk)) com.joeysretro.joey64.launcher.components.PanelInfo(title(fk), help)
        else EmuChoices.of(fk).let { chs -> com.joeysretro.joey64.launcher.components.PanelInfo(title(fk), help,
            chs.map { com.joeysretro.joey64.launcher.components.PanelChoice(it.labelRes?.let { id -> stringResource(id) } ?: it.label, it.detailRes?.let { id -> stringResource(id) }, it.value == e[fk]) },
            note = when (fk) { EmuKey.RunAhead -> runAheadNote?.let { stringResource(R.string.render_runahead) }; EmuKey.FrameSkip -> frameSkipNote(e); else -> null }) { i -> set(fk, chs[i].value) } }
    } else speedInfo(focused, hk, game, sameForAll) { f -> setHk(f) }

    com.joeysretro.joey64.launcher.components.ListPanel(panel, info, hints, onHints, modifier) {
        @Composable
        fun row(k: EmuKey, label: String, value: String = emuValue(k, e[k])) =
            JoeyRow(label, Modifier.initialFocus(focused == k.name), value = value, sideways = true, enabled = !fixed(k),
                dot = dot(k), onFocused = { if (it) focused = k.name }) { if (!fixed(k) && !panel.enter()) popup = k }
        @Composable
        fun speedRow(id: String, label: String, value: String) =
            JoeyRow(label, Modifier.initialFocus(focused == id), value = value, sideways = true, enabled = !game,
                onFocused = { if (it) focused = id }) {
                if (!game) {
                    if (id == SPEED_RW) setHk { it.copy(rewindOn = !it.rewindOn) } else if (!panel.enter()) speedPopup = id
                }
            }
        SectionLabel(stringResource(R.string.emulation_console))
        row(EmuKey.ExpansionPak, stringResource(R.string.emulation_pak), when {
            // All games: on for every game (Joey 2026-11-11: "On" rather than "Auto on"), greyed: it's set per game.
            !game -> stringResource(R.string.audio_choice_on)
            needsPak -> stringResource(R.string.emulation_pak_needed)
            else -> emuValue(EmuKey.ExpansionPak, e[EmuKey.ExpansionPak])
        })
        SectionLabel(stringResource(R.string.emulation_speed))
        val h = hk
        StepRow(stringResource(R.string.emulation_ff_speed), if (game) stringResource(R.string.emulation_same) else "${h.ffSpeed}%", com.joeysretro.joey64.controls.Hotkeys.FF_SPEEDS, h.ffSpeed, focused == SPEED_FF,
            first = focused == SPEED_FF, enabled = !game, onFocused = { if (it) focused = SPEED_FF }) { v -> setHk { it.copy(ffSpeed = v) } }
        speedRow(SPEED_FF_MODE, stringResource(R.string.emulation_ff_mode), if (game) stringResource(R.string.emulation_same) else stringResource(when (h.ffMode) {
            com.joeysretro.joey64.controls.FastForwardMode.Toggle -> R.string.emu_speed_toggle
            com.joeysretro.joey64.controls.FastForwardMode.Hold -> R.string.emu_speed_hold
            com.joeysretro.joey64.controls.FastForwardMode.Adaptive -> R.string.emu_speed_adaptive
        }) + "  ›")
        StepRow(stringResource(R.string.emulation_slow_speed), if (game) stringResource(R.string.emulation_same) else "${h.slowSpeed}%", com.joeysretro.joey64.controls.Hotkeys.SLOW_SPEEDS, h.slowSpeed, focused == SPEED_SLOW,
            first = focused == SPEED_SLOW, enabled = !game, onFocused = { if (it) focused = SPEED_SLOW }) { v -> setHk { it.copy(slowSpeed = v) } }
        speedRow(SPEED_SLOW_MODE, stringResource(R.string.emulation_slow_mode), if (game) stringResource(R.string.emulation_same) else stringResource(if (h.slowMode == com.joeysretro.joey64.controls.SlowMode.Toggle) R.string.emu_speed_toggle else R.string.emu_speed_hold) + "  ›")
        speedRow(SPEED_RW, stringResource(R.string.emulation_rewind), if (game) stringResource(R.string.emulation_same) else if (h.rewindOn) stringResource(R.string.audio_choice_on) else stringResource(R.string.audio_choice_off))
        speedRow(SPEED_RW_BACK, stringResource(R.string.emulation_rewind_depth), if (game) stringResource(R.string.emulation_same) else rewindDuration(h.rewindSeconds) + "  ›")
        // Thermal fallback moved here from Advanced: it only changes the fast-forward speed (emuspeed_mock screen 4).
        row(EmuKey.Thermal, stringResource(R.string.emulation_thermal), if (game) stringResource(R.string.emulation_same) else emuValue(EmuKey.Thermal, e[EmuKey.Thermal]))
        SectionLabel(stringResource(R.string.audio_advanced))
        row(EmuKey.RunAhead, stringResource(R.string.emulation_run_ahead))
        row(EmuKey.FrameSkip, stringResource(R.string.emulation_frame_skip))
        if (hardcore) row(EmuKey.Overclock, stringResource(R.string.emulation_overclock), stringResource(R.string.emulation_hardcore_normal)) else row(EmuKey.Overclock, stringResource(R.string.emulation_overclock))
        row(EmuKey.CpuCore, stringResource(R.string.emulation_cpu_core))
    }

    popup?.let { k ->
        EmuChoicePopup(k, e[k], autoGives(k), frameSkipNote(e).takeIf { k == EmuKey.FrameSkip }, onDismiss = { popup = null }) { set(k, it); popup = null }
    }
    // The narrow screens' popups for the Speed group's choice rows (no panel there).
    speedPopup?.let { id ->
        val i = speedInfo(id, hk, game, sameForAll) { f -> setHk(f) }
        JoeyDialog(onDismiss = { speedPopup = null }, hints = listOf(Hint("A", stringResource(R.string.audio_select)), Hint("B", stringResource(R.string.audio_close))), width = 470.dp) {
            Column {
                PopupTitle(i.title, i.help)
                i.choices.forEachIndexed { n, ch ->
                    JoeyRow(ch.label, Modifier.initialFocus(ch.on), detail = ch.detail, experimental = ch.experimental,
                        trailing = if (ch.on) { _ -> PickerTick() } else null) { i.onPick?.invoke(n); speedPopup = null }
                }
            }
        }
    }
}

/** D6: the Speed group with a game picked (these are set once for every game). */
private const val SPEED_FF = "speed_ff"
private const val SPEED_FF_MODE = "speed_ff_mode"
private const val SPEED_SLOW = "speed_slow"
private const val SPEED_SLOW_MODE = "speed_slow_mode"
private const val SPEED_RW = "speed_rw"
private const val SPEED_RW_BACK = "speed_rw_back"

/** The Speed group's panel (emuspeed_mock): its help, which button turns it on, and the choices of a mode row. */
@Composable
private fun speedInfo(id: String, h: com.joeysretro.joey64.controls.Hotkeys, game: Boolean, sameForAll: String,
                      set: ((com.joeysretro.joey64.controls.Hotkeys) -> com.joeysretro.joey64.controls.Hotkeys) -> Unit):
    com.joeysretro.joey64.launcher.components.PanelInfo {
    @Composable
    fun button(a: com.joeysretro.joey64.controls.HotkeyAction) = stringResource(R.string.emulation_button) to (if (h.keys[a] == null) stringResource(R.string.emulation_button_unset)
        else hotkeyValue(h, a) + stringResource(R.string.emulation_button_change))
    fun g(help: String) = if (game) sameForAll else help
    val hk = com.joeysretro.joey64.controls.Hotkeys
    return when (id) {
        SPEED_FF -> com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(R.string.emulation_ff_speed),
            g(stringResource(R.string.emulation_ff_speed_help)),
            lines = listOf(button(com.joeysretro.joey64.controls.HotkeyAction.FastForward), stringResource(R.string.emulation_ff_range) to stringResource(R.string.emulation_ff_default)))
        SPEED_FF_MODE -> if (game) com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(R.string.emulation_ff_mode), sameForAll)
            else com.joeysretro.joey64.controls.FastForwardMode.entries.let { m ->
                com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(R.string.emulation_ff_mode), stringResource(R.string.emulation_button_mode),
                    m.map { com.joeysretro.joey64.launcher.components.PanelChoice(it.label, it.detail, it == h.ffMode, it.experimental) }) { i ->
                    set { x -> x.copy(ffMode = m[i]) } } }
        SPEED_SLOW -> com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(R.string.emulation_slow_speed),
            g(stringResource(R.string.emulation_slow_speed_help)),
            lines = listOf(button(com.joeysretro.joey64.controls.HotkeyAction.SlowMotion), stringResource(R.string.emulation_slow_range) to stringResource(R.string.emulation_slow_default)))
        SPEED_SLOW_MODE -> if (game) com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(R.string.emulation_slow_mode), sameForAll)
            else com.joeysretro.joey64.controls.SlowMode.entries.let { m ->
                com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(R.string.emulation_slow_mode), stringResource(R.string.emulation_button_mode),
                    m.map { com.joeysretro.joey64.launcher.components.PanelChoice(it.label, it.detail, it == h.slowMode) }) { i ->
                    set { x -> x.copy(slowMode = m[i]) } } }
        SPEED_RW -> com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(R.string.emulation_rewind),
            g(stringResource(R.string.emulation_rewind_help)),
            lines = listOf(button(com.joeysretro.joey64.controls.HotkeyAction.Rewind),
                stringResource(R.string.emulation_memory) to "About ${hk.rewindMb(h.rewindSeconds, h.rewindEvery)} MB for ${hk.rewindSecondsLabel(h.rewindSeconds)}"))
        else -> if (game) com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(R.string.emulation_rewind_depth), sameForAll)
            else hk.REWIND_SECONDS.let { secs ->
                com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(R.string.emulation_rewind_depth), stringResource(R.string.emulation_rewind_depth_help),
                    secs.map { com.joeysretro.joey64.launcher.components.PanelChoice(hk.rewindSecondsLabel(it), "About ${hk.rewindMb(it, h.rewindEvery)} MB", it == h.rewindSeconds) }) { i ->
                    set { x -> x.copy(rewindSeconds = secs[i]) } } }
    }
}

@Composable
private fun title(k: EmuKey) = when (k) {
    EmuKey.Overclock -> stringResource(R.string.emulation_overclock)
    EmuKey.CpuCore -> stringResource(R.string.emulation_cpu_core)
    EmuKey.ExpansionPak -> stringResource(R.string.emulation_pak)
    EmuKey.Thermal -> stringResource(R.string.emulation_thermal)
    EmuKey.RunAhead -> stringResource(R.string.emulation_run_ahead)
    EmuKey.FrameSkip -> stringResource(R.string.emulation_frame_skip)
}

/** The frameskip mockup's box (screen 2): run-ahead's extra frames are what fall behind, so the two don't mix. */
@Composable
private fun frameSkipNote(e: com.joeysretro.joey64.emulation.EmuSettings): String? =
    if (e[EmuKey.FrameSkip] != "off" && e[EmuKey.RunAhead] != "off")
        stringResource(R.string.emulation_frame_conflict) else null

@Composable
private fun describe(k: EmuKey, includeApply: Boolean = true): String {
    val body = stringResource(when (k) {
        EmuKey.Overclock -> R.string.emulation_description_overclock
        EmuKey.CpuCore -> R.string.emulation_description_cpucore
        EmuKey.ExpansionPak -> R.string.emulation_description_expansionpak
        EmuKey.Thermal -> R.string.emulation_description_thermal
        EmuKey.RunAhead -> R.string.emulation_description_runahead
        EmuKey.FrameSkip -> R.string.emulation_description_frameskip
    })
    return if (includeApply) body + " " + stringResource(R.string.emulation_applies) else body
}

/** The approved popup (mockup screens 3 to 5): the choices with their lines, the tick on the one in use, "Auto gives ..." under the title. */
@Composable
private fun EmuChoicePopup(k: EmuKey, current: String, autoGives: String?, note: String?, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    JoeyDialog(onDismiss = onDismiss, hints = listOf(Hint("A", stringResource(R.string.audio_select)), Hint("B", stringResource(R.string.audio_close))), width = 500.dp) {
        Column {
            // The row's description (review sheet L9), then "Auto gives ..."; the note below says when it applies.
            PopupTitle(title(k), listOfNotNull(describe(k, includeApply = false), autoGives).joinToString("\n"))
            if (k == EmuKey.RunAhead) { val ctx = LocalContext.current
                remember { com.joeysretro.joey64.video.ResNote.runAhead(com.joeysretro.joey64.video.ResNote.of(ctx)) }
                    ?.let { com.joeysretro.joey64.launcher.components.DeviceNote(stringResource(R.string.render_runahead)) } }
            PopupRows {
            note?.let { com.joeysretro.joey64.launcher.components.DeviceNote(it) }
            for (ch in EmuChoices.of(k)) {
                val on = ch.value == current
                JoeyRow(ch.labelRes?.let { stringResource(it) } ?: ch.label, Modifier.initialFocus(on), detail = ch.detailRes?.let { stringResource(it) },
                    trailing = if (on) { _ -> PickerTick() } else null) { onPick(ch.value) }
            }
            com.joeysretro.joey64.launcher.components.PopupNote(stringResource(R.string.emulation_applies))
            }
        }
    }
}

@Composable
private fun emuValue(key: EmuKey, value: String): String {
    val choice = EmuChoices.of(key).firstOrNull { it.value == value } ?: return value
    return choice.labelRes?.let { stringResource(it) } ?: choice.label
}

@Composable
private fun rewindDuration(seconds: Int): String = if (seconds < 60) {
    stringResource(R.string.emu_rewind_seconds, seconds)
} else {
    stringResource(R.string.emu_rewind_minutes, seconds / 60)
}
