package com.joeysretro.joey64.launcher.ingame

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.joeysretro.joey64.R
import com.joeysretro.joey64.saves.SaveManager
import com.joeysretro.joey64.states.StateSlots

internal fun stateSlotLabel(context: Context, slot: Int): String = when {
    slot == SaveManager.RECOVERY -> context.getString(R.string.state_slot_recovery)
    slot == StateSlots.AUTO -> context.getString(R.string.more_slot_auto)
    StateSlots.isAuto(slot) -> context.getString(R.string.state_slot_older_auto, StateSlots.autoNumber(slot))
    else -> context.getString(R.string.more_slot_number, slot)
}

@Composable
internal fun displayStateSlot(slot: Int): String = when {
    slot == SaveManager.RECOVERY -> stringResource(R.string.state_slot_recovery)
    slot == StateSlots.AUTO -> stringResource(R.string.more_slot_auto)
    StateSlots.isAuto(slot) -> stringResource(R.string.state_slot_older_auto, StateSlots.autoNumber(slot))
    else -> stringResource(R.string.more_slot_number, slot)
}
