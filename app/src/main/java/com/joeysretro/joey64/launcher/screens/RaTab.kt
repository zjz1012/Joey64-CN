package com.joeysretro.joey64.launcher.screens

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.isImeVisible
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.joeysretro.joey64.R
import com.joeysretro.joey64.achievements.OfflineBy
import com.joeysretro.joey64.achievements.PopupSpot
import com.joeysretro.joey64.achievements.RaBridge
import com.joeysretro.joey64.achievements.RaOptions
import com.joeysretro.joey64.achievements.RaSettings
import com.joeysretro.joey64.achievements.UnlockSound
import com.joeysretro.joey64.achievements.UnlockSoundChoice
import com.joeysretro.joey64.launcher.components.TwoColumns
import com.joeysretro.joey64.launcher.components.ControllerTextField
import com.joeysretro.joey64.launcher.components.PromptText
import com.joeysretro.joey64.launcher.components.PromptHeader
import com.joeysretro.joey64.launcher.components.JoeyOption
import com.joeysretro.joey64.launcher.components.DescriptionLine
import com.joeysretro.joey64.launcher.components.Hint
import com.joeysretro.joey64.launcher.components.JoeyButton
import com.joeysretro.joey64.launcher.components.JoeyDialog
import com.joeysretro.joey64.launcher.components.JoeyRow
import com.joeysretro.joey64.launcher.components.PopupNote
import com.joeysretro.joey64.launcher.components.PopupTitle
import com.joeysretro.joey64.launcher.components.SectionLabel
import com.joeysretro.joey64.launcher.components.initialFocus
import com.joeysretro.joey64.launcher.components.rowTextColor
import com.joeysretro.joey64.launcher.components.rowValueColor
import com.joeysretro.joey64.launcher.theme.JoeyTheme
import com.joeysretro.joey64.launcher.theme.PictureColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat

/**
 * Settings › RetroAchievements (approved 2026-11-05: sign-in, scratchpad build_signin.py; the tab,
 * build_ratab.py; the pop-up rows and pickers, build_rapop.py).
 *
 * Signed out: a trophy, "Sign in to RetroAchievements", a line on what it does, [Sign in], which
 * opens the sign-in popup. Signed in: two columns that scroll together. Left: Account (picture,
 * name, points), Achievements, Sign out; Play: Hardcore (locked, "Not approved yet"), Encore mode,
 * Spectator mode, Unofficial achievements; More: Screenshot on unlock, Save badges for offline,
 * Rich presence. Right: Pop-ups: Unlocks, Progress, Challenge badges, Leaderboards (locked, "Needs
 * Hardcore"), Game start summary, Pop-up place, Badge place, Pop-ups stay for; Sound: Unlock sound
 * (a picker that plays each as focus reaches it, and Your own sound, a file Joey64 keeps a copy
 * of), Volume (Left / Right in 10% steps, playing the sound at each). Sign out asks first only when unlocks are still unsent (the offline queue,
 * RaUnlockQueue): Stay signed in, or Sign out anyway, which drops them.
 */
@Composable
fun RaTab(onHints: (List<Hint>) -> Unit, modifier: Modifier = Modifier) {
    val account by RaBridge.account.collectAsStateWithLifecycle()
    var signingIn by remember { mutableStateOf(false) }
    val signedIn = account != null
    val landing = com.joeysretro.joey64.launcher.components.LocalFocusLanding.current
    // Signed in from the popup: it closes by itself. Signed in or out, the button or rows that had
    // focus are gone, so focus lands on the new screen's first stop (not the rail).
    // Only on a change, not when the tab opens (A8 2026-11-12: A on the tab dropped focus into the list).
    val wasSignedIn = remember { mutableStateOf(signedIn) }
    LaunchedEffect(signedIn) {
        if (signedIn) signingIn = false
        if (signedIn != wasSignedIn.value) { wasSignedIn.value = signedIn; landing?.arm() }
    }

    if (account == null) SignedOut(onHints, modifier) { signingIn = true }
    else SignedIn(account!!, onHints, modifier)

    if (signingIn) SignInPopup(onDismiss = { signingIn = false })
}

private val tabHints = listOf(Hint("B", "Back"))

@Composable
private fun SignedOut(onHints: (List<Hint>) -> Unit, modifier: Modifier, onSignIn: () -> Unit) {
    val c = JoeyTheme.colors
    LaunchedEffect(Unit) { onHints(listOf(Hint("A", "Sign in")) + tabHints) }
    Column(modifier.fillMaxSize().padding(horizontal = 40.dp).padding(bottom = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(56.dp).background(c.chip, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_trophy), contentDescription = null, tint = c.gold, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.more_ra_signin), style = JoeyTheme.type.heading, color = c.text)
        Text(stringResource(R.string.more_ra_intro),
            style = JoeyTheme.type.body, color = c.textDim, textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 520.dp).padding(top = 7.dp))
        Spacer(Modifier.height(20.dp))
        JoeyButton(stringResource(R.string.more_ra_signin_button), primary = true, modifier = Modifier.initialFocus(), onClick = onSignIn)
    }
}

/**
 * Username, Password, Sign in. The keyboard's Enter on the password signs in. While signing in the
 * fields are dimmed, the button spins and B cancels. A refused password is cleared and focused,
 * with "Wrong username or password" under it.
 */
@Composable
private fun SignInPopup(onDismiss: () -> Unit) {
    val c = JoeyTheme.colors
    val state by RaBridge.signInState.collectAsStateWithLifecycle()
    var user by remember { mutableStateOf(RaBridge.account.value?.user ?: "") }
    var password by remember { mutableStateOf("") }
    var focus by remember { mutableStateOf("user") }
    val passwordFocus = remember { FocusRequester() }
    val busyFocus = remember { FocusRequester() }
    val busy = state == RaBridge.SignInState.Busy
    LaunchedEffect(Unit) { RaBridge.clearSignInError() }
    fun submit() { if (!busy && user.isNotBlank() && password.isNotEmpty()) RaBridge.signIn(user, password) }
    fun close() { RaBridge.cancelSignIn(); onDismiss() }
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    val keyboardUp = androidx.compose.foundation.layout.WindowInsets.Companion.isImeVisible
    LaunchedEffect(state) {
        if (state == RaBridge.SignInState.Wrong) { password = ""; passwordFocus.requestFocus() }
    }
    // stringResource(R.string.ra_signing_in) is drawn only once the keyboard is down: the keyboard's Done signs in with it still up (TV audit
    // 2026-11-29: the request ran then, failed in the runCatching, and nothing was focused).
    LaunchedEffect(state, keyboardUp) {
        if (state == RaBridge.SignInState.Busy && !keyboardUp) { androidx.compose.runtime.withFrameNanos { }; runCatching { busyFocus.requestFocus() } }
    }

    JoeyDialog(
        onDismiss = ::close,
        hints = when {
            busy -> listOf(Hint("B", "Cancel"))
            keyboardUp && focus == "password" -> listOf(Hint("⏎", "Sign in"), Hint("B", "Cancel"))
            keyboardUp -> listOf(Hint("⏎", "Next"), Hint("B", "Cancel"))
            focus == "button" -> listOf(Hint("A", "Sign in"), Hint("B", "Cancel"))
            else -> listOf(Hint("A", "Type"), Hint("B", "Cancel"))
        },
        width = 420.dp,
        riseWithKeyboard = true,
    ) {
        Column {
            PopupTitle(stringResource(R.string.more_ra_signin))
          Column(Modifier.padding(horizontal = JoeyTheme.spacing.rowPadH)) {
            FieldLabel(stringResource(R.string.ra_username))
            if (busy) StaticField(user)
            else ControllerTextField(user, { user = it; RaBridge.clearSignInError() }, placeholder = "",
                modifier = (if (user.isEmpty()) Modifier.initialFocus() else Modifier).onFocusChanged { if (it.hasFocus) focus = "user" })
            FieldLabel(stringResource(R.string.ra_password))
            if (busy) StaticField("•".repeat(password.length))
            else ControllerTextField(password, { password = it; RaBridge.clearSignInError() }, placeholder = "", isPassword = true,
                onSubmit = ::submit,
                modifier = Modifier.focusRequester(passwordFocus).then(if (user.isNotEmpty()) Modifier.initialFocus() else Modifier)
                    .onFocusChanged { if (it.hasFocus) focus = "password" })
            val problem = when (val s = state) {
                RaBridge.SignInState.Wrong -> stringResource(R.string.ra_wrong)
                is RaBridge.SignInState.Failed -> stringResource(
                    if (s.retryConnection) R.string.ra_signin_connection else R.string.ra_signin_retry,
                )
                else -> null
            }
            if (problem != null) Row(Modifier.padding(start = 2.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_alert), contentDescription = null, tint = c.error, modifier = Modifier.size(15.dp))
                Text(problem, style = JoeyTheme.type.note, color = c.error, modifier = Modifier.padding(start = 7.dp))
            }
            if (!keyboardUp) {
                Row(Modifier.padding(top = 12.dp)) {
                    // The focus stop while signing in, so B still reaches the popup.
                    if (busy) Row(
                        Modifier.focusRequester(busyFocus).focusable()
                            .background(c.buttonPrimary, RoundedCornerShape(8.dp)).padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(Modifier.size(14.dp), color = c.onButtonPrimary, strokeWidth = 2.dp)
                        Text(stringResource(R.string.ra_signing_in), style = JoeyTheme.type.button, color = c.onButtonPrimary, modifier = Modifier.padding(start = 8.dp))
                    }
                    else JoeyButton(stringResource(R.string.more_ra_signin_button), primary = true, modifier = Modifier.onFocusChanged { if (it.hasFocus) focus = "button" }, onClick = ::submit)
                }
                if (busy || problem != null) Text(stringResource(R.string.ra_signin_key),
                    style = JoeyTheme.type.small, color = c.textDim, modifier = Modifier.padding(start = 2.dp, top = 10.dp))
            }
          }
        }
    }
}

/**
 * First run's last page (approved D3 2026-11-11, scratchpad rasetup1_mock.png, "approved as drawn"): Username,
 * Password, Sign in and Skip on one page. Focus starts on Username; A types, Down goes on. Skip or B goes on to
 * the library; a right sign-in goes straight there too (the library's scan then looks every game's achievements
 * up with the box art and cheats, no progress page of its own); a wrong one says so under the fields with focus
 * back on Password. Someone already signed in never sees it. [debugOnly]: the SHOW broadcast's copy, which signs
 * nobody in (Sign in shows the wrong-password line).
 */
@Composable
fun RaSetupStep(debugOnly: Boolean = false, onDone: () -> Unit) {
    val c = JoeyTheme.colors
    val account by RaBridge.account.collectAsStateWithLifecycle()
    val state by RaBridge.signInState.collectAsStateWithLifecycle()
    var user by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var fakeWrong by remember { mutableStateOf(false) }
    val passwordFocus = remember { FocusRequester() }
    val busyFocus = remember { FocusRequester() }
    val busy = state == RaBridge.SignInState.Busy
    // The page lands on Username: the step before it (Import) had already landed, so nothing was pending and the real
    // first run showed no highlight until a D-pad press (Odin 3 Portal 2026-11-12).
    val landing = com.joeysretro.joey64.launcher.components.LocalFocusLanding.current
    LaunchedEffect(Unit) { RaBridge.clearSignInError(); landing?.arm() }
    LaunchedEffect(account) { if (account != null && !debugOnly) onDone() }
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    val keyboardUp = androidx.compose.foundation.layout.WindowInsets.Companion.isImeVisible
    LaunchedEffect(state, fakeWrong) {
        if (state == RaBridge.SignInState.Wrong || fakeWrong) { password = ""; runCatching { passwordFocus.requestFocus() } }
    }
    // As the Settings popup: the busy stop is there only once the keyboard is down.
    LaunchedEffect(state, keyboardUp) {
        if (state == RaBridge.SignInState.Busy && !keyboardUp) { androidx.compose.runtime.withFrameNanos { }; runCatching { busyFocus.requestFocus() } }
    }
    fun submit() {
        if (busy || user.isBlank() || password.isEmpty()) return
        if (debugOnly) fakeWrong = true else RaBridge.signIn(user, password)
    }
    fun skip() { RaBridge.cancelSignIn(); onDone() }
    androidx.activity.compose.BackHandler { if (busy) RaBridge.cancelSignIn() else skip() }

    com.joeysretro.joey64.launcher.components.SetupPage {
        com.joeysretro.joey64.launcher.components.SetupHeading(stringResource(R.string.more_ra_signin))
        com.joeysretro.joey64.launcher.components.SetupBody(stringResource(R.string.ra_setup_intro))
        Column(Modifier.padding(top = 14.dp).widthIn(max = 360.dp).fillMaxWidth()) {
            FieldLabel(stringResource(R.string.ra_username))
            if (busy) StaticField(user)
            else ControllerTextField(user, { user = it; fakeWrong = false; RaBridge.clearSignInError() }, placeholder = stringResource(R.string.ra_username),
                modifier = Modifier.initialFocus())
            FieldLabel(stringResource(R.string.ra_password))
            if (busy) StaticField("•".repeat(password.length))
            else ControllerTextField(password, { password = it; fakeWrong = false; RaBridge.clearSignInError() }, placeholder = stringResource(R.string.ra_password),
                isPassword = true, onSubmit = ::submit, modifier = Modifier.focusRequester(passwordFocus))
            val problem = when (val s = state) {
                RaBridge.SignInState.Wrong -> stringResource(R.string.ra_wrong)
                is RaBridge.SignInState.Failed -> stringResource(
                    if (s.retryConnection) R.string.ra_signin_connection else R.string.ra_signin_retry,
                )
                else -> if (fakeWrong) stringResource(R.string.ra_wrong) else null
            }
            if (problem != null) Text(problem, style = JoeyTheme.type.note, color = c.error, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        }
        if (!keyboardUp) {
            com.joeysretro.joey64.launcher.components.ButtonRow(Modifier.padding(top = com.joeysretro.joey64.launcher.components.SetupButtonsTop)) {
                // The focus stop while signing in, so B still reaches the page.
                if (busy) Row(
                    Modifier.focusRequester(busyFocus).focusable()
                        .background(c.buttonPrimary, RoundedCornerShape(8.dp)).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(14.dp), color = c.onButtonPrimary, strokeWidth = 2.dp)
                    Text(stringResource(R.string.ra_signing_in), style = JoeyTheme.type.button, color = c.onButtonPrimary, modifier = Modifier.padding(start = 8.dp))
                }
                else JoeyButton(stringResource(R.string.more_ra_signin_button), primary = true, onClick = ::submit)
                JoeyButton(stringResource(R.string.ra_skip), primary = false, onClick = ::skip)
            }
            com.joeysretro.joey64.launcher.components.SetupSmall(stringResource(R.string.ra_setup_later))
        }
    }
}

/**
 * The same sign-in popup over the paused game (a tap on the Sign-in expired pop-up). It closes by
 * itself once signed in; the game's achievements then load (the host's loginDone).
 */
@Composable
fun InGameSignIn(onDone: () -> Unit) {
    val account by RaBridge.account.collectAsStateWithLifecycle()
    LaunchedEffect(account) { if (account != null) onDone() }
    SignInPopup(onDismiss = onDone)
}

/** A field while the sign-in is under way: its text, dimmed, nothing to press. */
@Composable
private fun StaticField(text: String) {
    val c = JoeyTheme.colors
    val shape = RoundedCornerShape(JoeyTheme.spacing.rowCorner)
    Box(Modifier.fillMaxWidth().background(c.chip, shape).border(1.dp, c.border, shape).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(text, style = JoeyTheme.type.row, color = c.textDim, maxLines = 1)
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, style = JoeyTheme.type.small, color = JoeyTheme.colors.textDim, modifier = Modifier.padding(start = 2.dp, top = 6.dp, bottom = 4.dp))
}

@Composable
private fun SignedIn(account: RaBridge.Account, onHints: (List<Hint>) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val o = RaSettings.options(context).collectAsStateWithLifecycle().value ?: RaOptions()
    var focused by remember { mutableStateOf("ach") }
    var picker by remember { mutableStateOf<String?>(null) }
    var volumeFocused by remember { mutableStateOf(false) }
    fun set(change: (RaOptions) -> RaOptions) = RaSettings.update(context, change)
    // Offline unlocks: RAOfflineProxy running or not, and Joey64's waiting unlocks, kept current while the tab is open.
    val proxyRunning = RaBridge.proxyHost.collectAsStateWithLifecycle().value != null
    val waiting by produceState(RaBridge.unsentCount()) {
        while (true) { value = RaBridge.unsentCount(); kotlinx.coroutines.delay(2_000L) }
    }

    // Hardcore (approved part B mockup 2026-11-16, screen 1): a choice once RetroAchievements approves Joey64 (until
    // then debug builds with files/dev_hardcore), else locked until approval.
    val hcAvailable = remember { com.joeysretro.joey64.achievements.RaHardcore.available(context) }
    val hints = when (focused) {
        "lb" -> if (hcAvailable) listOf(Hint("A", "Change")) + tabHints else tabHints
        "hc" -> if (hcAvailable) listOf(Hint("A", "Change")) + tabHints else tabHints
        "out" -> listOf(Hint("A", stringResource(R.string.ra_settings_logout))) + tabHints
        else -> listOf(Hint("A", "Change")) + tabHints
    }

    @Composable
    fun Toggle(key: String, label: String, on: Boolean, first: Boolean = false, change: (RaOptions, Boolean) -> RaOptions) =
        JoeyRow(label, value = stringResource(if (on) R.string.value_on else R.string.value_off), sideways = true,
            // Up from a column's top row goes to the tab row (Joey 2026-11-09, D-pad tabs; it was kept from the other column's).
            modifier = if (first) Modifier.initialFocus() else Modifier,
            onFocused = { if (it) focused = key }) { set { change(it, !on) } }

    // One list with the panel beside it (approved 2026-11-11). The pickers here (places, how long, sounds, offline
    // unlocks) have pictures or previews of their own, so A opens them; the panel shows what's set.
    val panel = com.joeysretro.joey64.launcher.components.rememberListPanel()
    val (title, text) = if (focused == "off") stringResource(R.string.ra_settings_offline) to offlineDescription(o.offlineBy, proxyRunning, waiting)
        else describe(focused, account, hcAvailable)
    val now = when (focused) {
        "place" -> localizedSpot(o.popPlace); "bplace" -> localizedSpot(o.badgePlace); "dur" -> stringResource(R.string.ra_settings_seconds, o.popSeconds)
        "snd" -> localizedSound(o.unlockSound); "off" -> offlineValue(o.offlineBy, proxyRunning, waiting); else -> null
    }
    val info = if (focused == "hc" && hcAvailable) com.joeysretro.joey64.launcher.components.PanelInfo(stringResource(R.string.ra_settings_hardcore), stringResource(R.string.ra_settings_hardcore_help),
        listOf(com.joeysretro.joey64.launcher.components.PanelChoice(stringResource(R.string.value_on), stringResource(R.string.ra_settings_hardcore_on_help), on = o.hardcore),
            com.joeysretro.joey64.launcher.components.PanelChoice(stringResource(R.string.value_off), stringResource(R.string.ra_settings_hardcore_off_help), on = !o.hardcore))) { i ->
        RaSettings.setHardcore(context, i == 0)
    } else com.joeysretro.joey64.launcher.components.PanelInfo(title, text, lines = listOfNotNull(now?.let { stringResource(R.string.ra_settings_now) to it }))
    com.joeysretro.joey64.launcher.components.ListPanel(panel, info, hints, onHints, modifier) {
        run {
                SectionLabel(stringResource(R.string.ra_settings_account))
                AccountBlock(account)
                Toggle("ach", stringResource(R.string.ra_settings_achievements), o.achievements, first = true) { x, v -> x.copy(achievements = v) }
                JoeyRow(stringResource(R.string.ra_settings_offline), sideways = true, value = offlineValue(o.offlineBy, proxyRunning, waiting) + "  ›",
                    onFocused = { if (it) focused = "off" }) { picker = "off" }
                JoeyRow(stringResource(R.string.ra_settings_logout), sideways = true, onFocused = { if (it) focused = "out" }) {
                    if (RaBridge.unsentCount() > 0) picker = "out" else RaBridge.signOut()
                }
                SectionLabel(stringResource(R.string.ra_settings_play))
                if (hcAvailable) JoeyRow(stringResource(R.string.ra_settings_hardcore), sideways = true, value = stringResource(if (o.hardcore) R.string.value_on else R.string.value_off),
                    onFocused = { if (it) focused = "hc" }) { if (!panel.enter()) picker = "hc" }
                else JoeyRow(stringResource(R.string.ra_settings_hardcore), sideways = true, value = stringResource(R.string.ra_settings_pending), enabled = false, lock = true, onFocused = { if (it) focused = "hc" })
                Toggle("enc", stringResource(R.string.ra_settings_encore), o.encore) { x, v -> x.copy(encore = v) }
                Toggle("spec", stringResource(R.string.ra_settings_spectator), o.spectator) { x, v -> x.copy(spectator = v) }
                Toggle("unof", stringResource(R.string.ra_settings_unofficial), o.unofficial) { x, v -> x.copy(unofficial = v) }
                SectionLabel(stringResource(R.string.ra_settings_more))
                Toggle("shot", stringResource(R.string.ra_settings_shot), o.screenshotOnUnlock) { x, v -> x.copy(screenshotOnUnlock = v) }
                Toggle("badge", stringResource(R.string.ra_settings_cache), o.saveBadges) { x, v -> x.copy(saveBadges = v) }
                Toggle("rp", stringResource(R.string.ra_settings_presence), o.richPresence) { x, v -> x.copy(richPresence = v) }
                SectionLabel(stringResource(R.string.ra_settings_popups))
                Toggle("pun", stringResource(R.string.ra_settings_unlocks), o.popUnlocks) { x, v -> x.copy(popUnlocks = v) }
                Toggle("ppr", stringResource(R.string.ra_settings_progress), o.popProgress) { x, v -> x.copy(popProgress = v) }
                Toggle("pch", stringResource(R.string.ra_settings_badges), o.popChallenges) { x, v -> x.copy(popChallenges = v) }
                if (hcAvailable) Toggle("lb", stringResource(R.string.ra_settings_leaderboards), o.popLeaderboards) { x, v -> x.copy(popLeaderboards = v) }
                else JoeyRow(stringResource(R.string.ra_settings_leaderboards), sideways = true, value = stringResource(R.string.ra_settings_needs_hardcore), enabled = false, lock = true, onFocused = { if (it) focused = "lb" })
                Toggle("psum", stringResource(R.string.ra_settings_summary), o.popSummary) { x, v -> x.copy(popSummary = v) }
                JoeyRow(stringResource(R.string.ra_settings_popup_place), sideways = true, value = localizedSpot(o.popPlace), onFocused = { if (it) focused = "place" }) { picker = "place" }
                JoeyRow(stringResource(R.string.ra_settings_badge_place), sideways = true, value = localizedSpot(o.badgePlace), onFocused = { if (it) focused = "bplace" }) { picker = "bplace" }
                JoeyRow(stringResource(R.string.ra_settings_duration), sideways = true, value = stringResource(R.string.ra_settings_seconds, o.popSeconds), onFocused = { if (it) focused = "dur" }) { picker = "dur" }
                SectionLabel(stringResource(R.string.ra_settings_sound))
                JoeyRow(stringResource(R.string.ra_settings_unlock_sound), sideways = true, value = localizedSound(o.unlockSound), onFocused = { if (it) focused = "snd" }) { picker = "snd" }
                StepRow(stringResource(R.string.audio_volume), "${o.soundVolume}%", UnlockSound.VOLUME_STEPS, o.soundVolume, volumeFocused, first = false,
                    enabled = o.unlockSound != UnlockSoundChoice.None,
                    onFocused = { volumeFocused = it; if (it) focused = "vol" }) { v ->
                    set { it.copy(soundVolume = v) }
                    UnlockSound.play(context, o.unlockSound, v)
                }
        }
    }

    when (picker) {
        "place" -> PlacePicker(stringResource(R.string.ra_settings_popup_place), stringResource(R.string.ra_settings_pop_place_help), o.popPlace, taken = o.badgePlace, takenBy = "Badges",
            onDismiss = { picker = null }) { spot -> set { it.copy(popPlace = spot) }; picker = null }
        "bplace" -> PlacePicker(stringResource(R.string.ra_settings_badge_place), stringResource(R.string.ra_settings_badge_place_help), o.badgePlace, taken = o.popPlace, takenBy = stringResource(R.string.ra_settings_popups),
            badges = true, onDismiss = { picker = null }) { spot -> set { it.copy(badgePlace = spot) }; picker = null }
        "dur" -> StayPicker(o.popSeconds, onDismiss = { picker = null }) { s -> set { it.copy(popSeconds = s) }; picker = null }
        "snd" -> SoundPicker(o.unlockSound, o.soundVolume, onDismiss = { UnlockSound.stop(); picker = null }) { s ->
            set { it.copy(unlockSound = s) }; picker = null
        }
        "hc" -> com.joeysretro.joey64.launcher.components.JoeyDialog(onDismiss = { picker = null },
            hints = listOf(Hint("A", "Select"), Hint("B", "Close"))) {
            // A narrow screen has no panel: the same two choices as a popup.
            androidx.compose.foundation.layout.Column {
                com.joeysretro.joey64.launcher.components.PopupTitle(stringResource(R.string.ra_settings_hardcore), stringResource(R.string.ra_settings_hardcore_help))
                for (on in listOf(true, false)) com.joeysretro.joey64.launcher.components.JoeyRow(stringResource(if (on) R.string.value_on else R.string.value_off),
                    if (on == o.hardcore) Modifier.initialFocus() else Modifier,
                    detail = if (on) stringResource(R.string.ra_settings_hardcore_on_help) else stringResource(R.string.ra_settings_hardcore_off_help)) {
                    RaSettings.setHardcore(context, on); picker = null
                }
            }
        }
        "out" -> SignOutPrompt(RaBridge.unsentCount(), onDismiss = { picker = null }) { picker = null; RaBridge.signOut() }
        "off" -> OfflinePicker(o.offlineBy, proxyRunning, onDismiss = { picker = null }) { by -> set { it.copy(offlineBy = by) }; picker = null }
    }
}

/**
 * Offline unlocks (approved mockup 2026-11-08, scratchpad build_proxy2.py): Joey64 or RAOfflineProxy, one at
 * a time; RAOfflineProxy's line says whether it's running right now. Applies from the next game.
 */
@Composable
private fun OfflinePicker(current: OfflineBy, proxyRunning: Boolean, onDismiss: () -> Unit, onPick: (OfflineBy) -> Unit) {
    val c = JoeyTheme.colors
    JoeyDialog(onDismiss = onDismiss, hints = listOf(Hint("A", "Pick"), Hint("B", "Close")), width = 520.dp) {
        Column {
            PopupTitle(stringResource(R.string.ra_settings_offline), stringResource(R.string.ra_offline_who))
            for (by in OfflineBy.entries) {
                val on = by == current
                JoeyRow(by.label,
                    modifier = if (on) Modifier.initialFocus() else Modifier,
                    detail = when (by) {
                        OfflineBy.Joey64 -> stringResource(R.string.ra_offline_local)
                        OfflineBy.Proxy -> stringResource(R.string.ra_offline_proxy)
                    },
                    value = if (by == OfflineBy.Proxy) (if (proxyRunning) stringResource(R.string.ra_offline_running) else stringResource(R.string.ra_offline_stopped)) else null,
                    trailing = { f ->
                        if (on) Icon(painterResource(R.drawable.ic_tick), contentDescription = stringResource(R.string.ra_offline_selected), tint = rowValueColor(c, f), modifier = Modifier.size(16.dp))
                    }) { onPick(by) }
            }
            PopupNote(stringResource(R.string.ra_offline_next))
        }
    }
}

/**
 * Sign out while unlocks still wait to reach RetroAchievements (the offline queue): they belong to
 * this account, so signing out drops them. Staying is first.
 */
@Composable
private fun SignOutPrompt(count: Int, onDismiss: () -> Unit, onSignOut: () -> Unit) {
    JoeyDialog(onDismiss = onDismiss, hints = listOf(Hint("A", "Select"), Hint("B", "Close")), width = 440.dp) {
        Column {
            PromptHeader(R.drawable.ic_wifi_off, if (count == 1) "1 unlock isn't sent yet" else "$count unlocks aren't sent yet")
            PromptText(androidx.compose.ui.text.AnnotatedString(
                (if (count == 1) "It hasn't" else "They haven't") + " reached RetroAchievements. Joey64 sends " +
                    (if (count == 1) "it" else "them") + " once you're online and not playing. Signing out now loses " +
                    (if (count == 1) "it." else "them.")))
            JoeyOption(stringResource(R.string.ra_settings_stay), modifier = Modifier.initialFocus()) { onDismiss() }
            JoeyOption(stringResource(R.string.ra_settings_logout_anyway)) { onSignOut() }
        }
    }
}

/** Hardcore's panel help (approved part B mockup 2026-11-16, screen 1). */
@Composable
private fun describe(key: String, account: RaBridge.Account, lbOpen: Boolean): Pair<String, String> = when (key) {
    "ach" -> stringResource(R.string.ra_settings_achievements) to stringResource(R.string.ra_help_ach)
    "out" -> stringResource(R.string.ra_settings_logout) to stringResource(R.string.ra_help_out, account.display)
    "hc" -> stringResource(R.string.ra_settings_hardcore) to stringResource(R.string.ra_help_hc)
    "enc" -> stringResource(R.string.ra_settings_encore) to stringResource(R.string.ra_help_enc)
    "spec" -> stringResource(R.string.ra_settings_spectator) to stringResource(R.string.ra_help_spec)
    "unof" -> stringResource(R.string.ra_settings_unofficial) to stringResource(R.string.ra_help_unof)
    "shot" -> stringResource(R.string.ra_settings_shot) to stringResource(R.string.ra_help_shot)
    "badge" -> stringResource(R.string.ra_settings_cache) to stringResource(R.string.ra_help_badge)
    "rp" -> stringResource(R.string.ra_settings_presence) to stringResource(R.string.ra_help_rp)
    "pun" -> stringResource(R.string.ra_settings_unlocks) to stringResource(R.string.ra_help_pun)
    "ppr" -> stringResource(R.string.ra_settings_progress) to stringResource(R.string.ra_help_ppr)
    "pch" -> stringResource(R.string.ra_settings_badges) to stringResource(R.string.ra_help_pch)
    "lb" -> stringResource(R.string.ra_settings_leaderboards) to if (lbOpen)
        stringResource(R.string.ra_help_lb)
        else stringResource(R.string.ra_help_lb_locked)
    "psum" -> stringResource(R.string.ra_settings_summary) to stringResource(R.string.ra_help_psum)
    "place" -> stringResource(R.string.ra_settings_popup_place) to stringResource(R.string.ra_help_place)
    "bplace" -> stringResource(R.string.ra_settings_badge_place) to stringResource(R.string.ra_help_bplace)
    "snd" -> stringResource(R.string.ra_settings_unlock_sound) to stringResource(R.string.ra_help_snd)
    "vol" -> stringResource(R.string.audio_volume) to stringResource(R.string.ra_help_vol)
    else -> stringResource(R.string.ra_settings_duration) to stringResource(R.string.ra_help_duration)
}

/** The account's picture, name and points (points come when the server answers). */
@Composable
private fun AccountBlock(account: RaBridge.Account) {
    val c = JoeyTheme.colors
    val picture by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, account.avatar, account.avatar?.lastModified()) {
        value = account.avatar?.let { f -> withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(f.path)?.asImageBitmap() }.getOrNull() } }
    }
    Row(Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        val shape = CircleShape
        if (picture != null) Image(picture!!, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(44.dp).clip(shape))
        else Box(Modifier.size(44.dp).background(Brush.linearGradient(listOf(PictureColors.avatarFrom, PictureColors.avatarTo)), shape))
        Column(Modifier.padding(start = 12.dp)) {
            Text(account.display, style = JoeyTheme.type.row.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = c.text)
            val n = NumberFormat.getIntegerInstance()
            if (account.score != null) Text(stringResource(R.string.ra_account_points, n.format(account.score), n.format(account.softcore ?: 0)),
                style = JoeyTheme.type.small, color = c.textDim)
        }
    }
}

/** A popup choice with the tick on the one in use; [note] greys it out with a word on why (the badges' spot). */
@Composable
internal fun TickOption(label: String, on: Boolean, modifier: Modifier = Modifier, note: String? = null, onFocused: ((Boolean) -> Unit)? = null, onClick: () -> Unit) {
    val c = JoeyTheme.colors
    JoeyRow(label, modifier = modifier, enabled = note == null, onFocused = onFocused, trailing = { f ->
        if (note != null) Text(note, style = JoeyTheme.type.small, color = c.textFaint)
        else if (on) Icon(painterResource(R.drawable.ic_tick), contentDescription = "Chosen", tint = rowValueColor(c, f), modifier = Modifier.size(16.dp))
    }, onClick = onClick)
}

/**
 * Pop-up place / Badge place: the six spots, the other one's spot greyed ("Badges"), and a live
 * 16:9 preview with a 4:3 game showing where the focused choice puts it.
 */
@Composable
private fun PlacePicker(
    title: String, subtitle: String, current: PopupSpot, taken: PopupSpot, takenBy: String,
    badges: Boolean = false, onDismiss: () -> Unit, onPick: (PopupSpot) -> Unit,
) {
    var shown by remember { mutableStateOf(current) }
    JoeyDialog(onDismiss = onDismiss, hints = listOf(Hint("A", "Pick"), Hint("B", "Close")), width = 600.dp) {
        Column {
            PopupTitle(title, subtitle)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.width(230.dp)) {
                    for (spot in PopupSpot.entries) {
                        TickOption(localizedSpot(spot), spot == current, note = if (spot == taken) takenBy else null,
                            modifier = if (spot == current) Modifier.initialFocus() else Modifier,
                            onFocused = { if (it) shown = spot }) { onPick(spot) }
                    }
                }
                Column(Modifier.weight(1f)) {
                    PlacePreview(if (badges) taken else shown, if (badges) shown else taken)
                    PopupNote("The preview is a 16:9 screen with a 4:3 game. Pop-ups sit just in from the screen's corner, over the black bars when there are any.")
                }
            }
        }
    }
}

@Composable
private fun PlacePreview(popup: PopupSpot, badges: PopupSpot) {
    val c = JoeyTheme.colors
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(PictureColors.screen, RoundedCornerShape(4.dp)).border(1.dp, c.border, RoundedCornerShape(4.dp))) {
        // The 4:3 game in the middle.
        Box(Modifier.fillMaxHeight().aspectRatio(4f / 3f).align(Alignment.Center)
            .background(Brush.verticalGradient(listOf(PictureColors.gameSky, PictureColors.gameGround))))
        Box(Modifier.align(popup.alignment()).padding(6.dp).width(64.dp).height(16.dp)
            .background(c.surface, RoundedCornerShape(3.dp)).border(1.dp, c.gold, RoundedCornerShape(3.dp)))
        Row(Modifier.align(badges.alignment()).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Box(Modifier.size(11.dp).background(PictureColors.badgeBlue, RoundedCornerShape(2.dp)))
            Box(Modifier.size(11.dp).background(PictureColors.badgeGreen, RoundedCornerShape(2.dp)))
        }
    }
}

private fun PopupSpot.alignment(): Alignment = when (this) {
    PopupSpot.TopLeft -> Alignment.TopStart
    PopupSpot.TopMiddle -> Alignment.TopCenter
    PopupSpot.TopRight -> Alignment.TopEnd
    PopupSpot.BottomLeft -> Alignment.BottomStart
    PopupSpot.BottomMiddle -> Alignment.BottomCenter
    PopupSpot.BottomRight -> Alignment.BottomEnd
}

@Composable
private fun StayPicker(current: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    JoeyDialog(onDismiss = onDismiss, hints = listOf(Hint("A", "Pick"), Hint("B", "Close"))) {
        Column {
            PopupTitle(stringResource(R.string.ra_settings_duration), stringResource(R.string.ra_settings_duration_help))
            for (s in RaOptions.STAY_SECONDS) {
                TickOption(stringResource(R.string.ra_settings_seconds, s), s == current, modifier = if (s == current) Modifier.initialFocus() else Modifier) { onPick(s) }
            }
            PopupNote(stringResource(R.string.ra_settings_sequential))
        }
    }
}

/**
 * Unlock sound: None, Joey64's three, Your own sound ›. Each plays as focus moves to it (not the
 * one focused when it opens). Your own sound opens Android's file picker; a file that goes in is
 * picked and played, one that doesn't says why under the list.
 */
@Composable
private fun SoundPicker(current: UnlockSoundChoice, volume: Int, onDismiss: () -> Unit, onPick: (UnlockSoundChoice) -> Unit) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var problem by remember { mutableStateOf<String?>(null) }
    var opened by remember { mutableStateOf(false) }
    val files = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val err = withContext(Dispatchers.IO) { UnlockSound.importOwn(context, uri) }
            problem = err
            if (err == null) { UnlockSound.play(context, UnlockSoundChoice.Own, volume); onPick(UnlockSoundChoice.Own) }
        }
    }
    fun focusedOn(s: UnlockSoundChoice, has: Boolean) {
        if (!has) return
        if (!opened) { opened = true; return }
        if (s != UnlockSoundChoice.Own || UnlockSound.ownFile(context).isFile) UnlockSound.play(context, s, volume) else UnlockSound.stop()
    }
    JoeyDialog(onDismiss = onDismiss, hints = listOf(Hint("A", "Pick"), Hint("B", "Close"))) {
        Column {
            PopupTitle(stringResource(R.string.ra_settings_unlock_sound), stringResource(R.string.ra_settings_preview_sound))
            for (s in UnlockSoundChoice.entries) {
                val own = s == UnlockSoundChoice.Own
                TickOption(if (own) stringResource(R.string.ra_settings_own_sound) else localizedSound(s), s == current,
                    modifier = if (s == current) Modifier.initialFocus() else Modifier,
                    onFocused = { focusedOn(s, it) }) {
                    if (own) files.launch(arrayOf("audio/wav", "audio/x-wav", "audio/ogg", "audio/mpeg", "audio/*"))
                    else onPick(s)
                }
            }
            problem?.let { msg ->
                Row(Modifier.padding(start = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_alert), contentDescription = null, tint = JoeyTheme.colors.error, modifier = Modifier.size(15.dp))
                    Text(msg, style = JoeyTheme.type.note, color = JoeyTheme.colors.error, modifier = Modifier.padding(start = 7.dp))
                }
            }
            PopupNote("Your own sound: a .wav, .ogg or .mp3 file from your device. Joey64 keeps a copy, so moving the file later doesn't break it.")
        }
    }
}

@Composable
private fun offlineValue(by: OfflineBy, proxyRunning: Boolean, waiting: Int): String = when (by) {
    OfflineBy.Joey64 -> if (waiting > 0) stringResource(R.string.ra_offline_waiting, waiting) else by.label
    OfflineBy.Proxy -> if (proxyRunning) by.label else stringResource(R.string.ra_offline_proxy_row)
}

@Composable
private fun offlineDescription(by: OfflineBy, proxyRunning: Boolean, waiting: Int): String = when {
    by == OfflineBy.Proxy && proxyRunning -> stringResource(R.string.ra_offline_proxy_active)
    by == OfflineBy.Proxy -> stringResource(R.string.ra_offline_proxy_inactive)
    waiting > 0 -> stringResource(R.string.ra_offline_pending_help, waiting)
    else -> stringResource(R.string.ra_offline_default_help)
}

@Composable
private fun localizedSpot(spot: PopupSpot): String = stringResource(when (spot) {
    PopupSpot.TopLeft -> R.string.ra_spot_top_left
    PopupSpot.TopMiddle -> R.string.ra_spot_top_middle
    PopupSpot.TopRight -> R.string.ra_spot_top_right
    PopupSpot.BottomLeft -> R.string.ra_spot_bottom_left
    PopupSpot.BottomMiddle -> R.string.ra_spot_bottom_middle
    PopupSpot.BottomRight -> R.string.ra_spot_bottom_right
})

@Composable
private fun localizedSound(sound: UnlockSoundChoice): String = stringResource(when (sound) {
    UnlockSoundChoice.None -> R.string.pad_none
    UnlockSoundChoice.Chime -> R.string.ra_sound_chime
    UnlockSoundChoice.Ping -> R.string.ra_sound_ping
    UnlockSoundChoice.Coin -> R.string.ra_sound_coin
    UnlockSoundChoice.Own -> R.string.ra_sound_own
})
