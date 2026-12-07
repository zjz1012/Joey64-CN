package com.joeysretro.joey64.launcher.screens

import androidx.compose.ui.res.stringResource
import com.joeysretro.joey64.R
import com.joeysretro.joey64.launcher.components.PopupRows
import com.joeysretro.joey64.launcher.components.TwoColumns
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.joeysretro.joey64.audio.AudioChoice
import com.joeysretro.joey64.audio.AudioChoices
import com.joeysretro.joey64.audio.AudioKey
import com.joeysretro.joey64.audio.AudioSettings
import com.joeysretro.joey64.audio.AudioStore
import com.joeysretro.joey64.launcher.components.DescriptionLine
import com.joeysretro.joey64.launcher.components.Hint
import com.joeysretro.joey64.launcher.components.JoeyDialog
import com.joeysretro.joey64.launcher.components.JoeyRow
import com.joeysretro.joey64.launcher.components.PopupTitle
import com.joeysretro.joey64.launcher.components.SectionLabel
import com.joeysretro.joey64.launcher.components.initialFocus
import com.joeysretro.joey64.launcher.controls.Control

/**
 * Settings › Audio (approved mockup, 2026-11-07: scratchpad build_audio.py). Left, Sound: Volume
 * (Left / Right on the row), Mute, Mono, Play alongside other apps. Right, Fast-forward: Fast-forward
 * sound; Advanced: Latency. For one game ([target], the header chip) only Volume and Latency can
 * differ; the other rows are greyed, being the same for every game. Y puts the focused row back.
 */
@Composable
fun AudioTab(target: String?, onHints: (List<Hint>) -> Unit, onControl: (((Control) -> Boolean)?) -> Unit, modifier: Modifier = Modifier,
             /** Game settings' changed row to open at. */
             start: AudioKey? = null) {
    val context = LocalContext.current
    val store = remember { AudioStore(context) }
    var version by remember { mutableIntStateOf(0) }
    @Suppress("UNUSED_EXPRESSION") version
    val all = remember(version) { store.all() }
    val own = remember(version, target) { target?.let { store.game(it) } ?: emptyMap() }
    val a = AudioSettings.resolve(all, own)
    var focused by remember { mutableStateOf(start ?: AudioKey.Volume) }
    var volumeFocused by remember { mutableStateOf(false) } // the ◀ ▶ only while it really has focus
    var popup by remember { mutableStateOf<AudioKey?>(null) }
    val game = target != null

    // From the store, not this composition's maps: the Y handler and popups can hold an older composition's
    // functions, which wrote the tab as it was then and undid the changes since (code audit 3, M26).
    fun set(k: AudioKey, value: String) {
        if (target == null) store.saveAll(store.all() + (k to value)) else store.saveGame(target, (store.game(target) ?: emptyMap()) + (k to value))
        version++
    }
    fun reset(k: AudioKey) {
        if (target == null) store.saveAll(store.all() - k) else store.saveGame(target, (store.game(target) ?: emptyMap()) - k)
        version++
    }
    fun dot(k: AudioKey) = game && k in own
    // A game's greyed rows: the same for every game, so nothing to change or reset here.
    fun fixed(k: AudioKey) = game && k !in AudioKey.PER_GAME

    // The handler is set once per target; it calls this composition's Y through rememberUpdatedState.
    val onY by rememberUpdatedState { if (popup == null && !fixed(focused)) { reset(focused); true } else false }
    LaunchedEffect(target) {
        onControl { ctl -> if (ctl == Control.Search) onY() else false }
    }
    val y = Hint("Y", if (target == null) stringResource(R.string.audio_reset) else stringResource(R.string.audio_global))
    val hints = when {
        fixed(focused) -> listOf(Hint("B", stringResource(R.string.audio_back)))
        focused == AudioKey.Volume -> listOf(Hint("◀▶", stringResource(R.string.audio_change)), y, Hint("B", stringResource(R.string.audio_back)))
        else -> listOf(Hint("A", stringResource(R.string.audio_change)), y, Hint("B", stringResource(R.string.audio_back)))
    }
    // One list with the panel beside it (approved 2026-11-11): the focused row's help and choices.
    val panel = com.joeysretro.joey64.launcher.components.rememberListPanel()
    val (title, text) = describe(focused)
    val help = when {
        dot(focused) -> stringResource(R.string.audio_override_help, localizedValue(focused, AudioSettings.resolve(all, null)[focused]))
        fixed(focused) -> stringResource(R.string.audio_fixed)
        else -> text
    }
    val fk = focused
    val info = if (fk == AudioKey.Volume || fixed(fk)) com.joeysretro.joey64.launcher.components.PanelInfo(title, help)
        else AudioChoices.of(fk).let { chs ->
            com.joeysretro.joey64.launcher.components.PanelInfo(title, help,
                chs.map { com.joeysretro.joey64.launcher.components.PanelChoice(stringResource(it.labelRes), choiceDetail(it), it.value == a[fk], it.experimental) }) { i -> set(fk, chs[i].value) }
        }

    com.joeysretro.joey64.launcher.components.ListPanel(panel, info, hints, onHints, modifier) {
        @Composable
        fun row(k: AudioKey, label: String) =
            JoeyRow(label, Modifier.initialFocus(start == k), value = localizedValue(k, a[k]), sideways = true, enabled = !fixed(k),
                dot = dot(k), experimental = AudioChoices.of(k).any { it.value == a[k] && it.experimental },
                onFocused = { if (it) focused = k }) { if (!panel.enter()) popup = k }
        run {
            SectionLabel(stringResource(R.string.audio_sound))
            StepRow(stringResource(R.string.audio_volume), "${a.volume}%", AudioChoices.volumeSteps, a.volume, volumeFocused, first = start == null || start == AudioKey.Volume,
                dot = dot(AudioKey.Volume), onFocused = { volumeFocused = it; if (it) focused = AudioKey.Volume }) { set(AudioKey.Volume, it.toString()) }
            row(AudioKey.Mute, stringResource(R.string.audio_mute))
            row(AudioKey.Mono, stringResource(R.string.audio_mono))
            row(AudioKey.Apps, stringResource(R.string.audio_apps))
            SectionLabel(stringResource(R.string.audio_fast_forward))
            row(AudioKey.FfSound, stringResource(R.string.audio_ff_sound))
            SectionLabel(stringResource(R.string.audio_advanced))
            row(AudioKey.Latency, stringResource(R.string.audio_latency))
        }
    }

    popup?.let { k ->
        AudioChoicePopup(k, a[k], onDismiss = { popup = null }) { set(k, it); popup = null }
    }
}

@Composable
private fun describe(k: AudioKey): Pair<String, String> = when (k) {
    AudioKey.Volume -> stringResource(R.string.audio_volume) to stringResource(R.string.audio_volume_help)
    AudioKey.Mute -> stringResource(R.string.audio_mute) to stringResource(R.string.audio_mute_help)
    AudioKey.Mono -> stringResource(R.string.audio_mono) to stringResource(R.string.audio_mono_help)
    AudioKey.Apps -> stringResource(R.string.audio_apps) to stringResource(R.string.audio_apps_help)
    AudioKey.FfSound -> stringResource(R.string.audio_ff_sound) to stringResource(R.string.audio_ff_help)
    AudioKey.Latency -> stringResource(R.string.audio_latency) to stringResource(R.string.audio_latency_help)
}

/** The approved small popup (as Video's): a title and the choices with their lines, the tick on the one in use. */
@Composable
private fun AudioChoicePopup(k: AudioKey, current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    JoeyDialog(onDismiss = onDismiss, hints = listOf(Hint("A", stringResource(R.string.audio_select)), Hint("B", stringResource(R.string.audio_close))), width = 470.dp) {
        Column {
            val (title, help) = describe(k)
            PopupTitle(title, help) // the row's description (review sheet L9)
            PopupRows { for (ch in AudioChoices.of(k)) {
                val on = ch.value == current
                JoeyRow(stringResource(ch.labelRes), Modifier.initialFocus(on), detail = choiceDetail(ch), experimental = ch.experimental,
                    trailing = if (on) { _ -> PickerTick() } else null) { onPick(ch.value) }
            } }
        }
    }
}

@Composable
private fun localizedValue(key: AudioKey, value: String): String {
    val choice = AudioChoices.of(key).firstOrNull { it.value == value }
    return if (choice == null) AudioChoices.label(key, value) else stringResource(choice.labelRes)
}

@Composable
private fun choiceDetail(choice: AudioChoice): String? {
    val detail = choice.detailRes ?: return null
    return stringResource(detail)
}
