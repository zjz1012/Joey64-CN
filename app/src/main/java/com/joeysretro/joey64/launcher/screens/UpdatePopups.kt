package com.joeysretro.joey64.launcher.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.joeysretro.joey64.R
import com.joeysretro.joey64.launcher.components.Hint
import com.joeysretro.joey64.launcher.components.JoeyDialog
import com.joeysretro.joey64.launcher.components.JoeyOption
import com.joeysretro.joey64.launcher.components.LocalFocusLanding
import com.joeysretro.joey64.launcher.components.ProgressLine
import com.joeysretro.joey64.launcher.components.PromptHeader
import com.joeysretro.joey64.launcher.components.PromptNotes
import com.joeysretro.joey64.launcher.components.PromptText
import com.joeysretro.joey64.launcher.components.initialFocus
import com.joeysretro.joey64.launcher.library.Progress
import com.joeysretro.joey64.launcher.update.Releases
import com.joeysretro.joey64.launcher.update.UpdateModel
import com.joeysretro.joey64.launcher.update.UpdateModel.Prompt

/**
 * The updater's popups over the library (approved 2026-11-05, scratchpad build_update.py):
 *  - Update available (a testing build carries the "Testing build" tag): Update or Later. It must
 *    be answered: B, Back and a tap outside do nothing.
 *  - Updating Joey64: the download with Cancel.
 *  - Let Joey64 install its updates: Install unknown apps is off. Open Android settings or Not now.
 *  - Couldn't download the update: Try again or Later (B is Later).
 */
@Composable
fun UpdatePopup(prompt: Prompt, model: UpdateModel) {
    val r = prompt.release
    val installed = model.installed
    // One popup window for every step, its contents changing: a JoeyDialog per step closed one
    // window and opened another, and the library showed through undimmed in between (Joey saw it
    // flicker on Update; filmed on the Thor, 2026-11-06).
    val failed = prompt is Prompt.Failed
    val hints = when (prompt) {
        is Prompt.Downloading -> listOf(Hint("A", "Cancel"))
        is Prompt.Failed -> listOf(Hint("A", "Select"), Hint("B", "Later"))
        else -> listOf(Hint("A", "Select"))
    }
    JoeyDialog(onDismiss = { if (failed) model.later() }, dismissible = failed, hints = hints, width = 440.dp) {
        // The window stays, so focus has to land again on each new step's first option.
        val landing = LocalFocusLanding.current
        LaunchedEffect(prompt::class) { landing?.arm() }
        Column {
            when (prompt) {
                is Prompt.Available -> {
                    if (r.testing) {
                        PromptHeader(
                            R.drawable.ic_flask,
                            stringResource(R.string.update_available_title),
                            tag = stringResource(R.string.update_testing_tag),
                            tagIcon = R.drawable.ic_flask,
                        )
                        PromptText(boldToken(stringResource(R.string.update_available_testing_body, r.version, installed), r.version))
                    } else {
                        PromptHeader(R.drawable.ic_download, stringResource(R.string.update_available_title))
                        val body = if (r.bytes > 0) {
                            stringResource(R.string.update_available_body_size, r.version, installed, Releases.megabytes(r.bytes))
                        } else {
                            stringResource(R.string.update_available_body, r.version, installed)
                        }
                        PromptText(boldToken(body, r.version))
                    }
                    if (r.notes.isNotBlank()) PromptNotes(stringResource(R.string.update_whats_new, r.version), r.notes)
                    JoeyOption(stringResource(R.string.update_action), modifier = Modifier.initialFocus()) { model.update() }
                    JoeyOption(stringResource(R.string.pause_later)) { model.later() }
                }
                is Prompt.Downloading -> {
                    PromptHeader(R.drawable.ic_download, stringResource(R.string.update_downloading_title))
                    PromptText(boldToken(stringResource(R.string.update_downloading_body, r.version), r.version))
                    val total = if (r.bytes > 0) r.bytes else prompt.bytes
                    ProgressLine(
                        Progress(done = Releases.megabytes(prompt.bytes).toInt(), total = Releases.megabytes(total).toInt(),
                            startedAt = prompt.startedAt, doneBytes = prompt.bytes, totalBytes = r.bytes, unit = " MB"),
                        width = 400.dp, centred = false,
                        modifier = Modifier.padding(horizontal = 10.dp).padding(bottom = 10.dp),
                    )
                    JoeyOption(stringResource(R.string.pause_cancel), modifier = Modifier.initialFocus()) { model.cancel() }
                }
                is Prompt.NeedPermission -> {
                    PromptHeader(R.drawable.ic_shield_check, stringResource(R.string.update_permission_title))
                    val source = stringResource(R.string.update_permission_source)
                    PromptText(boldToken(stringResource(R.string.update_permission_body, source), source))
                    JoeyOption(stringResource(R.string.update_open_android_settings), modifier = Modifier.initialFocus()) { model.openPermission() }
                    JoeyOption(stringResource(R.string.update_not_now)) { model.notNow() }
                }
                is Prompt.Failed -> {
                    PromptHeader(R.drawable.ic_wifi_off, stringResource(R.string.update_failed_title))
                    val body = if (prompt.bytes > 0 && r.bytes > 0) {
                        stringResource(
                            R.string.update_failed_dropped,
                            Releases.megabytes(prompt.bytes),
                            Releases.megabytes(r.bytes),
                            installed,
                        )
                    } else {
                        stringResource(R.string.update_failed_not_started, installed)
                    }
                    PromptText(AnnotatedString(body))
                    JoeyOption(stringResource(R.string.voice_try_again), modifier = Modifier.initialFocus()) { model.update() }
                    JoeyOption(stringResource(R.string.pause_later)) { model.later() }
                }
            }
        }
    }
}

/** Highlights the first occurrence of [strong] in [full] in bold. */
private fun boldToken(full: String, strong: String) = buildAnnotatedString {
    val at = full.indexOf(strong)
    if (at < 0) {
        append(full)
        return@buildAnnotatedString
    }
    append(full.substring(0, at))
    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(strong) }
    append(full.substring(at + strong.length))
}
