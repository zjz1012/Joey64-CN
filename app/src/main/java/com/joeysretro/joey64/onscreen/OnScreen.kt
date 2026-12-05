package com.joeysretro.joey64.onscreen

import androidx.annotation.StringRes
import com.joeysretro.joey64.R
import com.joeysretro.joey64.launcher.ingame.InGamePopup.Kind as K
import android.content.Context
import com.joeysretro.joey64.JLog
import com.joeysretro.joey64.achievements.PopupSpot
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Settings › On screen › Stats (approved Stats overlay mockup, 2026-11-07: scratchpad build_stats.py). */
enum class StatsMode(val label: String, @StringRes val labelRes: Int, val detail: String, @StringRes val detailRes: Int?) {
    Off("Off", R.string.value_off, "Nothing over the game", R.string.value_off_detail),
    Simple("Simple", R.string.value_simple, "FPS and speed, one line", R.string.value_simple_detail),
    Full("Full", R.string.value_full, "Speed, frame times, load, battery, heat, RAM, device", R.string.value_full_detail),
    Custom("Custom", R.string.value_custom, "The lines you pick", R.string.value_custom_detail);

    /** The hotkey's step: Off, Simple, Full, Custom, then Off again. */
    val next: StatsMode get() = entries[(ordinal + 1) % entries.size]
}

enum class StatsCorner(val label: String, @StringRes val labelRes: Int, val spot: PopupSpot) {
    TopRight("Top right", R.string.value_tr, PopupSpot.TopRight), TopLeft("Top left", R.string.value_tl, PopupSpot.TopLeft),
    BottomRight("Bottom right", R.string.value_br, PopupSpot.BottomRight), BottomLeft("Bottom left", R.string.value_bl, PopupSpot.BottomLeft);

    val top get() = this == TopRight || this == TopLeft
    val left get() = this == TopLeft || this == BottomLeft
}

/** Text size in sp: the mockup's 11, 13 and 15 px at its 870 px screen. */
enum class StatsSize(val label: String, @StringRes val labelRes: Int, val sp: Float) { Small("Small", R.string.value_small, 11f), Medium("Medium", R.string.value_medium, 13f), Large("Large", R.string.value_large, 15f) }

/**
 * Layout (approved stats mockup 2, 2026-11-10: scratchpad build_stats2.py): Auto puts the stats down the black bar
 * beside the picture when it is wide enough, else in the corner.
 */
enum class StatsLayout(val label: String, @StringRes val labelRes: Int, val detail: String, @StringRes val detailRes: Int?) {
    Auto("Auto", R.string.value_auto, "Down the side when the picture leaves room, else in the corner", R.string.value_auto_detail),
    Side("Down the side", R.string.value_side, "One stat a line", R.string.value_side_detail),
    Corner("In the corner", R.string.value_corner, "Several stats a line", R.string.value_corner_detail),
}

/** Graph (approved stats mockup 2): the frame times as a line (default) or bars. */
enum class StatsGraph(val label: String, @StringRes val labelRes: Int) { Line("Line", R.string.value_line), Bars("Bars", R.string.value_bars) }

/** The eleven lines of What it shows (Full is all eleven). Game settings: approved stats mockup 2, 2026-11-10. */
enum class StatsLine(val label: String) {
    Fps("FPS"), Vps("VPS"), Speed("Speed"), Graph("Frame times graph"), Load("CPU and GPU load"),
    Battery("Battery and heat"), Ram("RAM"), Device("Device, chip and GPU"), Driver("Driver and version"),
    Renderer("Renderer and resolution"), Game("Game settings");

    companion object {
        /** Custom's lines until changed, as the approved mockups show them (9 of 11). */
        val CUSTOM_DEFAULT: Set<StatsLine> = entries.toSet() - Ram - Driver
    }
}

/**
 * Settings › On screen: the same for every game. The achievement pop-up rows aren't here: they
 * are Settings › RetroAchievements' own (RaSettings popUnlocks, popProgress, popSummary), shown
 * on both tabs. Problems and account pop-ups always show.
 */
data class OnScreen(
    val stats: StatsMode = StatsMode.Off,
    val corner: StatsCorner = StatsCorner.TopRight,
    val size: StatsSize = StatsSize.Medium,
    val layout: StatsLayout = StatsLayout.Auto,
    val graph: StatsGraph = StatsGraph.Line,
    val custom: Set<StatsLine> = StatsLine.CUSTOM_DEFAULT,
    val popStates: Boolean = true,
    val popScreenshots: Boolean = true,
    val popReset: Boolean = true,
    /** The volume, mute, resolution and stats overlay pop-ups when their hotkeys are used (approved hotkeys mockup 2026-11-07). */
    val popHotkeys: Boolean = true,
    /** Queue 5m (approved mockup popups5m 2026-11-28): the slow motion, fast forward and rewind boxes. */
    val popSpeed: Boolean = true,
    /** A known controller connecting ("Controller connected · Player 1"). */
    val popPads: Boolean = true,
    /** The notes a game can show as it starts: texture pack, sides of the picture, Continue on Play, no sticks. */
    val popStartup: Boolean = true,
    /** What Auto's driver trial and speed check say. */
    val popGpu: Boolean = true,
) {
    /**
     * False when the switch [p]'s kind is on is off (queue 5m). What has no switch ([PopSwitch.Always]) and the cases
     * that answer a press or say something didn't work always show; RetroAchievements' own switches are read where
     * those pop-ups are made (RaPopups).
     */
    fun shows(p: com.joeysretro.joey64.launcher.ingame.InGamePopup): Boolean = when (PopSwitch.of(p.kind)) {
        PopSwitch.States -> popStates || p.name == NOTHING_TO_UNDO
        PopSwitch.Screenshots -> popScreenshots
        PopSwitch.Reset -> popReset
        PopSwitch.Hotkeys -> popHotkeys || p.name == NO_TURBO || p.name == NO_STICK_ON_DPAD
        PopSwitch.Speed -> popSpeed || p.warn
        PopSwitch.Pads -> popPads
        PopSwitch.StartUp -> popStartup
        PopSwitch.Gpu -> popGpu
        PopSwitch.RetroAchievements, PopSwitch.Always -> true
    }

    /** The lines the overlay shows now (none when Off). */
    val lines: Set<StatsLine> get() = when (stats) {
        StatsMode.Off -> emptySet()
        StatsMode.Simple -> setOf(StatsLine.Fps, StatsLine.Speed)
        StatsMode.Full -> StatsLine.entries.toSet()
        StatsMode.Custom -> custom
    }

    /**
     * Where pop-ups go: Pop-up place (Settings › RetroAchievements), unless the stats are in that
     * corner; then the other corner on the same edge (stats top left: pop-ups top right).
     */
    fun popupSpot(place: PopupSpot): PopupSpot {
        if (stats == StatsMode.Off || place != corner.spot) return place
        return when (place) {
            PopupSpot.TopLeft -> PopupSpot.TopRight
            PopupSpot.TopRight -> PopupSpot.TopLeft
            PopupSpot.BottomLeft -> PopupSpot.BottomRight
            PopupSpot.BottomRight -> PopupSpot.BottomLeft
            else -> place
        }
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("version", 1)
        put("stats", stats.name); put("corner", corner.name); put("size", size.name)
        put("layout", layout.name); put("graph", graph.name)
        put("custom", JSONArray(StatsLine.entries.filter { it in custom }.map { it.name }))
        put("popStates", popStates); put("popScreenshots", popScreenshots); put("popReset", popReset); put("popHotkeys", popHotkeys)
        put("popSpeed", popSpeed); put("popPads", popPads); put("popStartup", popStartup); put("popGpu", popGpu)
    }

    companion object {
        /** The pop-ups that answer a press with nothing done, shown with their switch off. */
        const val NOTHING_TO_UNDO = "Nothing to undo"
        const val NO_TURBO = "No turbo buttons"
        const val NO_STICK_ON_DPAD = "The D-pad is the N64 D-pad"

        fun fromJson(o: JSONObject): OnScreen {
            val d = OnScreen()
            fun <E : Enum<E>> pick(entries: List<E>, key: String, def: E) = entries.firstOrNull { it.name == o.optString(key) } ?: def
            val custom = o.optJSONArray("custom")?.let { a -> (0 until a.length()).mapNotNull { i -> StatsLine.entries.firstOrNull { it.name == a.optString(i) } }.toSet() }
            return OnScreen(
                stats = pick(StatsMode.entries, "stats", d.stats),
                corner = pick(StatsCorner.entries, "corner", d.corner),
                size = pick(StatsSize.entries, "size", d.size),
                layout = pick(StatsLayout.entries, "layout", d.layout),
                graph = pick(StatsGraph.entries, "graph", d.graph),
                custom = custom ?: d.custom,
                popStates = o.optBoolean("popStates", d.popStates),
                popScreenshots = o.optBoolean("popScreenshots", d.popScreenshots),
                popReset = o.optBoolean("popReset", d.popReset),
                popHotkeys = o.optBoolean("popHotkeys", d.popHotkeys),
                popSpeed = o.optBoolean("popSpeed", d.popSpeed),
                popPads = o.optBoolean("popPads", d.popPads),
                popStartup = o.optBoolean("popStartup", d.popStartup),
                popGpu = o.optBoolean("popGpu", d.popGpu),
            )
        }
    }
}

/**
 * The On screen switch each pop-up kind is on (approved mockup popups5m 2026-11-28, screen 6). The `when` has no else,
 * so a new kind can't be added without a place here; [Always] is the "Always shown" row's list.
 */
enum class PopSwitch {
    States, Screenshots, Reset, Hotkeys, Speed, Pads, StartUp, Gpu, RetroAchievements, Always;

    companion object {
        fun of(k: com.joeysretro.joey64.launcher.ingame.InGamePopup.Kind): PopSwitch {
            return when (k) {
                K.Saved, K.Loaded, K.Slot, K.Undo -> States
                K.Screenshot -> Screenshots
                K.Reset -> Reset
                K.Volume, K.Mute, K.Resolution, K.Shader, K.Turbo, K.TurboOff, K.Stats, K.DPadSwap -> Hotkeys
                K.SlowMotion, K.FastForward, K.Rewind -> Speed
                K.PadConnected -> Pads
                K.TexPack, K.Sides, K.PlayNote, K.NoSticks -> StartUp
                K.GpuOk, K.GpuFaster, K.GpuBack -> Gpu
                K.Achievement, K.Game, K.Progress, K.ChallengeFailed, K.Leaderboard, K.LeaderboardResult -> RetroAchievements
                K.Problem, K.Paused, K.Held, K.NetWait, K.NetBlocked, K.Hardcore, K.HardcoreOff, K.Account, K.AchievementsOff,
                K.NoAchievements, K.TexPackNote, K.GpuNote, K.MicOff -> Always
            }
        }

        /** The kinds with no switch (the "Always shown" row's count). */
        val always get() = com.joeysretro.joey64.launcher.ingame.InGamePopup.Kind.entries.filter { of(it) == Always }
    }
}

/** `files/onscreen/onscreen.json`, written whole (`.part`, then renamed). */
class OnScreenStore(private val dir: File) {
    constructor(context: Context) : this(File(context.filesDir, "onscreen"))

    private val file = File(dir, "onscreen.json")

    fun read(): OnScreen {
        if (!file.isFile) return OnScreen()
        return try { OnScreen.fromJson(JSONObject(file.readText())) } catch (e: Exception) { JLog.e(TAG, "can't read ${file.name}: $e"); OnScreen() }
    }

    fun save(o: OnScreen) {
        try {
            dir.mkdirs()
            val part = File(dir, file.name + ".part")
            part.writeText(o.toJson().toString(1))
            if (!part.renameTo(file)) { file.delete(); if (!part.renameTo(file)) throw java.io.IOException("can't rename ${part.name}") }
        } catch (e: Exception) {
            JLog.e(TAG, "can't write ${file.name}: $e")
        }
    }

    fun update(change: (OnScreen) -> OnScreen): OnScreen = change(read()).also { save(it) }

    private companion object { const val TAG = "Joey64OnScreen" }
}
