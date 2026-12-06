package com.joeysretro.joey64.launcher.ingame

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.joeysretro.joey64.controls.Pak
import com.joeysretro.joey64.controls.PakSummary
import com.joeysretro.joey64.launcher.gamesettings.GameSummary
import com.joeysretro.joey64.BuildConfig

/** Runs the actual pause UI in the debug launcher without starting a ROM. */
@Composable
internal fun DebugPausePreview(close: () -> Unit) {
    if (!BuildConfig.DEBUG) return
    val context = LocalContext.current
    var screen by remember { mutableStateOf<PauseScreen>(PauseScreen.Menu()) }
    val slots = remember { (1..10).map { SlotView(it, null, null) } }
    val actions = object : PauseActions {
        override val gameSettingsLabel: String get() = GameSummary(emptyList()).displayLabel(context)
        override val paksLabel: String get() = PakSummary.displayLabel(context, listOf(Pak.Controller))
        override fun resume() = close()
        override fun openSave() { screen = PauseScreen.Picker(true, slots, 1) }
        override fun openLoad() { screen = PauseScreen.Picker(false, slots, 1) }
        override fun openGameSettings() = Unit
        override fun closeGameSettings() = Unit
        override fun restartNow() = Unit
        override fun restartLater() = Unit
        override fun openCheats() = Unit
        override fun closeCheats() = Unit
        override fun openAchievements() = Unit
        override fun closeAchievements() = Unit
        override fun closeSignIn() = Unit
        override fun pressGameShark() = Unit
        override fun reset() = Unit
        override fun quit() = close()
        override fun backToMenu(from: MenuRow) { screen = PauseScreen.Menu(from) }
        override fun pick(save: Boolean, slot: Int) { backToMenu(if (save) MenuRow.Save else MenuRow.Load) }
    }
    PausePopup(screen, "Joey64", 1, 0, actions)
}
