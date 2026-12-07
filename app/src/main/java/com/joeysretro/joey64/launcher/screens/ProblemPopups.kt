package com.joeysretro.joey64.launcher.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.joeysretro.joey64.R
import com.joeysretro.joey64.launcher.LibraryModel
import com.joeysretro.joey64.launcher.components.Hint
import com.joeysretro.joey64.launcher.components.InfoRow
import com.joeysretro.joey64.launcher.components.JoeyDialog
import com.joeysretro.joey64.launcher.components.JoeyOption
import com.joeysretro.joey64.launcher.components.PopupTitle
import com.joeysretro.joey64.launcher.components.PromptText
import com.joeysretro.joey64.launcher.components.initialFocus
import com.joeysretro.joey64.launcher.library.DetailsText
import com.joeysretro.joey64.launcher.theme.JoeyTheme

/**
 * Screens 1-2 of the approved problem screens (scratchpad build_problems2.py / problems2_mock.png, "Approve as drawn"
 * 2026-11-08): a game the library started that didn't start. "<game> won't start" with OK and Details; the text says
 * the file looks damaged only when it has a No-Intro name but not that copy's MD5 ([LibraryModel.StartFailed.damaged]),
 * else "Joey64 couldn't start it". Details: File, Folder, Size, MD5, What happened, then OK; B goes back.
 */
@Composable
internal fun StartFailedPopup(model: LibraryModel) {
    val f = model.startFailed.collectAsStateWithLifecycle().value ?: return
    var details by remember(f) { mutableStateOf(false) }
    val c = JoeyTheme.colors
    JoeyDialog(
        onDismiss = { model.startFailedSeen() },
        hints = if (details) listOf(Hint("A", "OK"), Hint("B", "Back")) else listOf(Hint("A", "Select"), Hint("B", "Close")),
        interceptBack = { if (details) { details = false; true } else false },
        width = 470.dp,
    ) {
        // Built again on each step, so focus starts on its first option.
        key(details) { Column {
            LandAgain()
            if (!details) {
                val where = (listOf(f.file) + listOfNotNull(f.folders.joinToString(" › ").ifEmpty { null })).joinToString(" · ")
                PopupTitle(stringResource(R.string.problem_start_title, com.joeysretro.joey64.launcher.components.gameName(f.game.title)),
                    (if (f.damaged) stringResource(R.string.problem_broken_rom)
                    else stringResource(R.string.problem_cannot_start)) + "\n" + where)
                JoeyOption(stringResource(R.string.net_room_ok), Modifier.initialFocus()) { model.startFailedSeen() }
                JoeyOption(stringResource(R.string.net_room_details)) { details = true }
            } else {
                PopupTitle(com.joeysretro.joey64.launcher.components.gameName(f.game.title), stringResource(R.string.problem_why_title))
                @Composable
                fun Row(label: String, value: String, code: Boolean = false) =
                    InfoRow(label, value, labelColor = c.textDim, valueColor = c.text,
                        valueStyle = if (code) JoeyTheme.type.code else JoeyTheme.type.row,
                        // The reason and a long file name wrap rather than cut (code audit 4, E1-M4).
                        valueLines = if (code) 1 else 3)
                Row(stringResource(R.string.problem_file), f.file)
                val folder = (listOfNotNull(f.place) + f.folders).joinToString(" › ")
                if (folder.isNotEmpty()) Row(stringResource(R.string.problem_folder), folder)
                DetailsText.size(f.size).takeIf { it.isNotEmpty() }?.let { Row(stringResource(R.string.problem_size), it) }
                Row("MD5", f.game.md5, code = true)
                Row(stringResource(R.string.problem_reason), stringResource(when (f.why) {
                    com.joeysretro.joey64.launcher.GameStartFailed.Why.Unreadable -> R.string.problem_unreadable
                    com.joeysretro.joey64.launcher.GameStartFailed.Why.Refused -> R.string.problem_refused
                    com.joeysretro.joey64.launcher.GameStartFailed.Why.Stopped -> R.string.problem_stopped
                }))
                JoeyOption(stringResource(R.string.net_room_ok), Modifier.initialFocus()) { model.startFailedSeen() }
            }
        } }
    }
}

/**
 * Netplay's library popups. The room is lost (approved netplay mockup 2026-11-10, screen 4, "OK only": "The netplay game
 * ended"); Couldn't reach the room and Your copy doesn't match the host's (Play together v2, approved 2026-11-06), the
 * joiner's side of a join that failed; Couldn't join the room (the room is full or the place is taken: approved mockup B
 * 2026-11-10, scratchpad build_netplay4.py, Try again starts the same join again). The host's name and copy aren't sent by
 * the room yet, so they read "the host".
 * Details (mismatch): this player's file and MD5.
 */
@Composable
internal fun NetEndedPopup(model: LibraryModel) {
    val n = model.netEnded.collectAsStateWithLifecycle().value ?: return
    var details by remember(n) { mutableStateOf(false) }
    val c = JoeyTheme.colors
    val context = LocalContext.current
    val turned = n.need == com.joeysretro.joey64.launcher.GameStartFailed.Need.NetTurnedDown
    JoeyDialog(
        onDismiss = { model.netEndedSeen() },
        hints = when {
            details -> listOf(Hint("A", "OK"), Hint("B", "Back"))
            turned -> listOf(Hint("A", "Select"), Hint("B", "Close"))
            else -> listOf(Hint("A", if (n.need == com.joeysretro.joey64.launcher.GameStartFailed.Need.NetMismatch) "Select" else "OK"))
        },
        interceptBack = { if (details) { details = false; true } else false },
        width = 470.dp,
    ) {
        key(details) { Column {
            LandAgain()
            when {
                details && n.game != null -> {
                    PopupTitle(com.joeysretro.joey64.launcher.components.gameName(n.game.title), stringResource(R.string.net_room_your_copy))
                    InfoRow(stringResource(R.string.net_room_file), n.file, labelColor = c.textDim, valueColor = c.text)
                    InfoRow("MD5", n.game.md5, labelColor = c.textDim, valueColor = c.text, valueStyle = JoeyTheme.type.code)
                    JoeyOption(stringResource(R.string.net_room_ok), Modifier.initialFocus()) { model.netEndedSeen() }
                }
                n.need == com.joeysretro.joey64.launcher.GameStartFailed.Need.NetLost -> {
                    PopupTitle(stringResource(R.string.net_room_game_ended))
                    PromptText(AnnotatedStringOf(stringResource(R.string.net_room_connection_lost)))
                    JoeyOption(stringResource(R.string.net_room_ok), Modifier.initialFocus()) { model.netEndedSeen() }
                }
                // Joey 2026-11-12: when the host leaves on purpose, say so.
                n.need == com.joeysretro.joey64.launcher.GameStartFailed.Need.NetHostClosed -> {
                    PopupTitle(stringResource(R.string.net_room_game_ended))
                    PromptText(AnnotatedStringOf(stringResource(R.string.net_room_closed_by_host)))
                    JoeyOption(stringResource(R.string.net_room_ok), Modifier.initialFocus()) { model.netEndedSeen() }
                }
                turned -> {
                    val host = n.hostName ?: stringResource(R.string.net_room_host)
                    PopupTitle(if (n.hostName != null) stringResource(R.string.net_room_full_named, n.hostName) else stringResource(R.string.net_room_full))
                    PromptText(AnnotatedStringOf(stringResource(R.string.net_room_full_help, host)))
                    JoeyOption(stringResource(R.string.net_room_retry), Modifier.initialFocus()) { model.netTryAgain { context.startActivity(it) } }
                    JoeyOption(stringResource(R.string.net_room_ok)) { model.netEndedSeen() }
                }
                n.need == com.joeysretro.joey64.launcher.GameStartFailed.Need.NetUnreachable -> {
                    PopupTitle(if (n.hostName != null) stringResource(R.string.net_room_unreachable_named, n.hostName) else stringResource(R.string.net_room_unreachable))
                    val h = n.hostName
                    // A room picked from a list had no code typed (Joey 2026-11-10: "That room didn't answer...").
                    PromptText(AnnotatedStringOf(when {
                        !n.fromCode -> stringResource(R.string.net_room_no_answer)
                        h != null -> stringResource(R.string.net_room_router_named, h)
                        else -> stringResource(R.string.net_room_router)
                    }))
                    JoeyOption(stringResource(R.string.net_room_ok), Modifier.initialFocus()) { model.netEndedSeen() }
                }
                else -> {
                    PopupTitle(stringResource(R.string.net_room_mismatch))
                    // As approved (v2 screen f): "The host has <theirs>; yours is <mine>." once the room says its copy.
                    val named = com.joeysretro.joey64.launcher.components.gameName(n.hostGame ?: n.game?.title ?: "")
                    val title = com.joeysretro.joey64.launcher.library.LibraryArrange.shortTitle(named)
                    val explanation = stringResource(R.string.net_room_mismatch_help, title)
                    val copies = when {
                        n.hostGame != null && n.game != null -> stringResource(R.string.net_room_both_copies, n.hostGame, n.file)
                        n.hostGame != null -> stringResource(R.string.net_room_missing_copy, n.hostGame)
                        else -> stringResource(R.string.net_room_own_copy, n.file)
                    }
                    PromptText(AnnotatedStringOf(explanation + " " + copies))
                    JoeyOption(stringResource(R.string.net_room_ok), Modifier.initialFocus()) { model.netEndedSeen() }
                    if (n.game != null) JoeyOption(stringResource(R.string.net_room_details)) { details = true }
                }
            }
        } }
    }
}

private fun AnnotatedStringOf(s: String) = androidx.compose.ui.text.AnnotatedString(s)

/**
 * Screen 3: a ROM folder that can't be reached (the SD card is out, or Android took the permission away). Its games are
 * greyed; this asks once when the library opens, and again on A on a greyed game. Try again reads the folder; Choose the
 * folder again opens Android's folder picker; Not now (and B) closes it.
 */
@Composable
internal fun LostFolderPopup(model: LibraryModel) {
    val ask = model.lostFolder.collectAsStateWithLifecycle().value ?: return
    val context = LocalContext.current
    val store = remember { com.joeysretro.joey64.launcher.settings.SettingsStore(context) }
    val folders = store.settings.collectAsStateWithLifecycle(initialValue = null).value?.romFolders.orEmpty().map { it.toUri() }
    val picker = rememberBiosPicker { uri -> uri?.let { model.lostChosen(it, folders) } }
    JoeyDialog(onDismiss = { model.lostNotNow() }, hints = listOf(Hint("A", "Select"), Hint("B", "Not now")), width = 470.dp) {
        key(ask) { Column {
            LandAgain()
            PopupTitle(stringResource(R.string.problem_lost_folder))
            PromptText(AnnotatedStringOf(stringResource(R.string.problem_lost_help, ask.path)))
            JoeyOption(stringResource(R.string.net_room_retry), Modifier.initialFocus()) { model.lostTryAgain(folders) }
            JoeyOption(stringResource(R.string.problem_choose_again)) { picker.launch(null) }
            JoeyOption(stringResource(R.string.problem_later)) { model.lostNotNow() }
        } }
    }
}
