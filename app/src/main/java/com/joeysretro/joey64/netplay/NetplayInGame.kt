package com.joeysretro.joey64.netplay

import android.content.Context
import androidx.annotation.StringRes
import com.joeysretro.joey64.R
import com.joeysretro.joey64.controls.HotkeyAction

/**
 * What the game screen reads from the netplay room four times a second ([com.joeysretro.joey64.NativeBridge.netplayInfo]),
 * for the in-game netplay screens (approved mockup 2026-11-10, scratchpad build_netplay3.py / netplay3_mock.png,
 * "Approve as drawn"; room lost: OK only).
 */
data class NetInfo(
    val inRoom: Boolean,
    val hosting: Boolean,
    /** Players in the room, bit 0 = player 1 (the host only knows it). */
    val joined: Int,
    /** The games no longer match (the room's CP0 check). */
    val outOfStep: Boolean,
    /** Players who left, bit 0 = player 1. */
    val left: Int,
    /** The player (1-4) whose pause menu has the game stopped, 0 for none. */
    val pausedBy: Int,
    /** The player (1-4) the game is waiting for (their input is late), 0 for none. */
    val waitingFor: Int,
    /** This game's own player (1-4), 0 when the bridge doesn't say (an older one). */
    val me: Int = 0,
    /** The room's input delay in frames (the host's, or the one this joiner was given), 0 when not known. */
    val delay: Int = 0,
) {
    companion object {
        val OFF = NetInfo(false, false, 0, false, 0, 0, 0, 0)

        fun of(v: IntArray?): NetInfo {
            if (v == null || v.size < 4 || v[0] == 0) return OFF
            return NetInfo(true, v[1] != 0, v[2], v[3] and 1 != 0, (v[3] shr 1) and 0xF,
                v.getOrElse(4) { 0 }, v.getOrElse(5) { 0 }, v.getOrElse(6) { 0 }, v.getOrElse(7) { 0 })
        }
    }

    /** Players 1-4 in [mask] (bit 0 = player 1). */
    fun playersIn(mask: Int) = (1..4).filter { mask and (1 shl (it - 1)) != 0 }
}

object NetplayWords {
    /** The line under the pausing player's menu title, using the other player numbers when known. */
    fun waitingForYou(context: Context, others: List<Int>): String = when (others.size) {
        1 -> context.getString(R.string.net_game_waiting_you_one, others[0])
        2 -> context.getString(R.string.net_game_waiting_you_two, others[0], others[1])
        3 -> context.getString(R.string.net_game_waiting_you_three, others[0], others[1], others[2])
        4 -> context.getString(R.string.net_game_waiting_you_four, others[0], others[1], others[2], others[3])
        else -> context.getString(R.string.net_game_waiting_you_unknown)
    }

    /**
     * What a hotkey that does nothing in a room says (screen 6: "every player has to stay in step"), or null for one that
     * works in a room. Pause works: it pauses everyone, as the pause menu does.
     */
    @StringRes
    fun blockedMessage(action: HotkeyAction): Int? = when (action) {
        HotkeyAction.Save, HotkeyAction.Load, HotkeyAction.UndoLoad, HotkeyAction.UndoSave -> R.string.net_game_blocked_states
        HotkeyAction.Reset -> R.string.net_game_blocked_reset
        HotkeyAction.FastForward -> R.string.net_game_blocked_fast
        HotkeyAction.SlowMotion -> R.string.net_game_blocked_slow
        HotkeyAction.Rewind -> R.string.net_game_blocked_rewind
        HotkeyAction.FrameAdvance -> R.string.net_game_blocked_frame
        HotkeyAction.GameShark -> R.string.net_game_blocked_gs
        // A room renders at 1x (Joey 2026-11-10: "Keep netplay to 1x only, same way we turn off runahead").
        HotkeyAction.UpscaleUp, HotkeyAction.UpscaleDown -> R.string.net_game_blocked_upscale
        else -> null
    }

    /**
     * This device's player in the room: 1 when it hosts (N64_NETPLAY_SERVE joins as player 1), else the third field of
     * N64_NETPLAY ("host:port:player"); 0 when it can't tell.
     */
    fun myPlayer(hosting: Boolean, joinEnv: String?, fromBridge: Int = 0): Int = if (fromBridge in 1..4) fromBridge else
        if (hosting) 1 else joinEnv?.split(':')?.getOrNull(2)?.trim()?.toIntOrNull()?.takeIf { it in 1..4 } ?: 0
}
