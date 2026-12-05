package com.joeysretro.joey64.launcher.screens

import androidx.compose.ui.res.stringResource
import com.joeysretro.joey64.launcher.settings.lastSettings
import com.joeysretro.joey64.launcher.components.TwoColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.joeysretro.joey64.JLog
import com.joeysretro.joey64.R
import com.joeysretro.joey64.launcher.LibraryModel
import com.joeysretro.joey64.launcher.components.DescriptionLine
import com.joeysretro.joey64.launcher.components.Hint
import com.joeysretro.joey64.launcher.components.JoeyDialog
import com.joeysretro.joey64.launcher.components.JoeyRow
import com.joeysretro.joey64.launcher.components.LocalFocusLanding
import com.joeysretro.joey64.launcher.components.PopupDivider
import com.joeysretro.joey64.launcher.components.PopupTitle
import com.joeysretro.joey64.launcher.components.SectionLabel
import com.joeysretro.joey64.launcher.components.initialFocus
import com.joeysretro.joey64.launcher.data.LibraryGame
import com.joeysretro.joey64.launcher.layout.LocalScreenLayout
import com.joeysretro.joey64.launcher.library.BetaMode
import com.joeysretro.joey64.launcher.library.CoverSize
import com.joeysretro.joey64.launcher.library.LibraryArrange
import com.joeysretro.joey64.launcher.library.LookFor
import com.joeysretro.joey64.launcher.library.NameStyle
import com.joeysretro.joey64.launcher.library.NamesMode
import com.joeysretro.joey64.launcher.library.RegionGroup
import com.joeysretro.joey64.launcher.library.SortBy
import com.joeysretro.joey64.launcher.settings.SettingsStore
import com.joeysretro.joey64.launcher.storage.BiosImport
import com.joeysretro.joey64.launcher.storage.DataFolders
import com.joeysretro.joey64.launcher.storage.FolderNames
import com.joeysretro.joey64.launcher.storage.RomFolders
import com.joeysretro.joey64.launcher.theme.JoeyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The Library tab's popups (approved mockup 2026-11-08, screens 2-10). */
private enum class LibPopup { Sort, Regions, Betas, Hidden, Size, Names, Style, Folders, Look }

/**
 * Settings › Library (approved mockup 2026-11-08, scratchpad build_libtab.py / libtab_mock.png, "Approve as
 * drawn"); the same for every game, so no "for" chip. Left: Show (Sort by, Regions, Hidden games) and Covers
 * (Cover size, Names, Name style, greyed while Names is Off). Right: Games (ROM folders, a popup with each
 * folder and its games, A removes it after a question, and Add a folder; Look for new games; Look now), BIOS
 * and Downloads. Every row applies to the library at once.
 *
 * A removed folder's files leave the library; its games' play time, favourites, collections, saves and states
 * stay, and come back with the folder. The last folder can't be removed (the library would go back to first run).
 */
/**
 * The library's Sort by (Settings › Library's row, and the Library's Sort chip by the filter: approved as drawn
 * 2026-11-12, scratchpad build_sortchip.py / sortchip_mock.png, one setting in both places): the four sorts, the
 * one in use ticked (A picks it and closes), then Favourites first (A switches it).
 */
@Composable
fun LibrarySortPopup(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { SettingsStore(context) }
    val s = store.settings.collectAsState(initial = lastSettings).value ?: return
    fun set(block: suspend SettingsStore.() -> Unit) { scope.launch { store.block() } }
    JoeyDialog(onDismiss = onDismiss, hints = listOf(Hint("A", "Select"), Hint("B", "Close")), width = 470.dp) {
        Column {
            PopupTitle(stringResource(R.string.audit_lib_sort))
            for (by in SortBy.entries) JoeyRow(by.label, Modifier.initialFocus(by == s.sortBy), detail = by.detail,
                trailing = if (by == s.sortBy) { _ -> PickerTick() } else null) { set { setSortBy(by) }; onDismiss() }
            PopupDivider()
            JoeyRow(stringResource(R.string.audit_lib_fav_first), detail = "Favourites at the top, then the rest", value = if (s.favouritesFirst) "On" else "Off",
                sideways = true) { set { setFavouritesFirst(!s.favouritesFirst) } }
        }
    }
}

@Composable
fun LibraryTab(library: LibraryModel, onHints: (List<Hint>) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val landing = LocalFocusLanding.current
    val scope = rememberCoroutineScope()
    val store = remember { SettingsStore(context) }
    val settings by store.settings.collectAsState(initial = lastSettings)
    val s = settings ?: return
    val folders = s.romFolders.sorted()
    var counts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    val games by library.games.collectAsState()
    val hidden by library.hidden.collectAsState()
    // Counted again when a read ends: a folder added holds games already in the library, so the list may not change.
    val reading by library.reading.collectAsState()
    val looking by library.looking.collectAsState()
    val lookResult by library.lookResult.collectAsState()
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { library.clearLookResult() } }
    LaunchedEffect(folders, games, reading == null) { if (reading == null) counts = library.folderCounts() }
    var focused by remember { mutableStateOf("sort") }
    var popup by remember { mutableStateOf<LibPopup?>(null) }
    // Regions: the hint says Select on Betas and demos (a popup, not a tick); back from its choices, focus lands on it.
    var onBetas by remember { mutableStateOf(false) }
    var backFromBetas by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<String?>(null) }
    // Add a folder's outcome ("Added · 82 games"), or "Looking…" while it reads.
    var addStatus by remember { mutableStateOf<String?>(null) }
    // 64DD BIOS (approved 2026-11-07): what bios/ holds, read again after a pick; the pick's outcome popup.
    var biosHave by remember { mutableStateOf<Map<String, BiosImport.Ipl?>?>(null) }
    var biosLooking by remember { mutableStateOf(false) }
    var biosFound by remember { mutableStateOf<List<BiosImport.Ipl>?>(null) }
    LaunchedEffect(Unit) { biosHave = withContext(Dispatchers.IO) { BiosImport.installed(context) } }
    val biosPicker = rememberBiosPicker { uri ->
        landing?.arm()
        uri ?: return@rememberBiosPicker
        biosLooking = true
        tabWork.launch {
            val found = withContext(Dispatchers.IO) {
                try { BiosImport.importFolder(context, uri) } catch (e: Exception) { JLog.e(TAG, "64DD BIOS: $e"); emptyList() }
            }
            biosHave = withContext(Dispatchers.IO) { BiosImport.installed(context) }
            biosLooking = false
            biosFound = found
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        landing?.arm()
        uri ?: return@rememberLauncherForActivityResult
        if (uri.toString() in s.romFolders) {
            // A folder on the list whose permission Android dropped (an uninstall and restore, RG477M 2026-12-01: "it won't
            // let me"): picking it again is how the player gives it back, so take the grant and read the folders again; the
            // lost-folder popup and greyed games clear once it reads.
            try { RomFolders.keep(context, uri, write = false) } catch (e: SecurityException) { JLog.w(TAG, "can't keep $uri: $e") }
            val all = folders.map { it.toUri() }
            library.checkFolders(all)
            library.refresh(all)
            addStatus = "Already in the list"
            return@rememberLauncherForActivityResult
        }
        addStatus = "Looking…"
        tabWork.launch {
            val look = try { library.look(uri) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { JLog.e(TAG, "can't look in $uri: $e"); null }
            addStatus = when {
                look == null -> "Couldn't read it"
                look.roms == 0 -> "No N64 games in ${look.folders.lastOrNull() ?: look.place}"
                else -> {
                    RomFolders.keep(context, uri, write = false)
                    store.addRomFolder(uri.toString())
                    JLog.i(TAG, "ROM folder added: ${look.roms} games")
                    if (look.roms == 1) "Added · 1 game" else "Added · ${look.roms} games"
                }
            }
        }
    }

    fun set(block: suspend SettingsStore.() -> Unit) { scope.launch { store.block() } }
    @Composable
    fun row(key: String, label: String, value: String?, enabled: Boolean = true, onClick: () -> Unit) =
        JoeyRow(label, Modifier.initialFocus(focused == key), value = value, enabled = enabled, sideways = true,
            onFocused = { if (it) focused = key }, onClick = onClick)

    val hiddenCount = androidx.compose.ui.res.pluralStringResource(R.plurals.search_results, hidden.size, hidden.size)
    // One list with the panel beside it (approved 2026-11-11).
    val panel = com.joeysretro.joey64.launcher.components.rememberListPanel()
    val base = LocalScreenLayout.current.boxArtColumns
    val (title, text) = describe(focused)
    fun <T> pick(all: List<T>, cur: T, label: (T) -> String, detail: (T) -> String?, on: (T) -> Unit) =
        com.joeysretro.joey64.launcher.components.PanelInfo(title, text,
            all.map { com.joeysretro.joey64.launcher.components.PanelChoice(label(it), detail(it), it == cur) }) { i -> on(all[i]) }
    val coverLabels = CoverSize.entries.associateWith { stringResource(it.uiLabel) }
    val namesLabels = NamesMode.entries.associateWith { stringResource(it.uiLabel) }
    val styleLabels = NameStyle.entries.associateWith { stringResource(it.uiLabel) }
    val lookLabels = LookFor.entries.associateWith { stringResource(it.uiLabel) }
    val info = when (focused) {
        "size" -> pick(CoverSize.entries, s.coverSize, { coverLabels.getValue(it) }, { "${LibraryArrange.columns(base, it)} across on this screen" }) { z -> set { setCoverSize(z) } }
        "names" -> pick(NamesMode.entries, s.names, { namesLabels.getValue(it) }, { it.detail }) { n -> set { setNames(n) } }
        "style" -> if (s.names == NamesMode.Off) com.joeysretro.joey64.launcher.components.PanelInfo(title, text)
            else pick(NameStyle.entries, s.nameStyle, { styleLabels.getValue(it) }, { if (it == NameStyle.Short) "Conker's Bad Fur Day" else "Conker's Bad Fur Day (Europe)" }) { n -> set { setNameStyle(n) } }
        "look" -> pick(LookFor.entries, s.lookFor, { lookLabels.getValue(it) }, { it.detail }) { l -> set { setLookFor(l) } }
        // Rows that open a popup of their own: what's set inside.
        "sort" -> com.joeysretro.joey64.launcher.components.PanelInfo(title, text,
            lines = listOf(stringResource(R.string.audit_lib_sort) to stringResource(s.sortBy.labelRes), stringResource(R.string.audit_lib_fav_first) to (stringResource(if (s.favouritesFirst) R.string.value_on else R.string.value_off))))
        "regions" -> com.joeysretro.joey64.launcher.components.PanelInfo(title, text,
            lines = listOf(stringResource(R.string.audit_lib_regions) to localizedRegions(s.regions), "One version per game" to (stringResource(if (s.oneVersion) R.string.value_on else R.string.value_off)),
                "Betas and demos" to s.betas.label))
        "hidden" -> com.joeysretro.joey64.launcher.components.PanelInfo(title, text, lines = hidden.take(8).map { it.title to "Hidden" })
        else -> com.joeysretro.joey64.launcher.components.PanelInfo(title, text)
    }
    com.joeysretro.joey64.launcher.components.ListPanel(panel, info, listOf(Hint("A", "Change"), Hint("B", "Back")), onHints, modifier) {
        run {
            SectionLabel(stringResource(R.string.audit_lib_show))
            row("sort", stringResource(R.string.audit_lib_sort), stringResource(s.sortBy.labelRes) + "  ›") { popup = LibPopup.Sort }
            row("regions", stringResource(R.string.audit_lib_regions), localizedRegions(s.regions) + "  ›") { backFromBetas = false; popup = LibPopup.Regions }
            row("hidden", stringResource(R.string.lib_hidden), (if (hidden.isEmpty()) stringResource(R.string.video_none) else hiddenCount) + "  ›") { popup = LibPopup.Hidden }
            SectionLabel(stringResource(R.string.audit_lib_covers))
            row("size", stringResource(R.string.audit_lib_size), stringResource(s.coverSize.uiLabel) + "  ›") { if (!panel.enter()) popup = LibPopup.Size }
            row("names", stringResource(R.string.audit_lib_names), stringResource(s.names.uiLabel) + "  ›") { if (!panel.enter()) popup = LibPopup.Names }
            row("style", stringResource(R.string.audit_lib_style), stringResource(s.nameStyle.uiLabel) + "  ›", enabled = s.names != NamesMode.Off) { if (!panel.enter()) popup = LibPopup.Style }
            // Not greyed with Names Off (code audit 4, E1-M2): it also names games in popups, page headers and Search.
            row("tidy", stringResource(R.string.lib_tidy), stringResource(if (s.tidyNames) R.string.value_on else R.string.value_off)) { set { setTidyNames(!s.tidyNames) } }
            SectionLabel(stringResource(R.string.audit_lib_games))
            row("folders", stringResource(R.string.audit_lib_rom), androidx.compose.ui.res.pluralStringResource(R.plurals.lib_folder_count, folders.size, folders.size) + "  ›") { popup = LibPopup.Folders }
            row("look", stringResource(R.string.audit_lib_new), stringResource(s.lookFor.uiLabel) + "  ›") { if (!panel.enter()) popup = LibPopup.Look }
            val r = reading
            row("now", stringResource(R.string.lib_look_now), when { r != null -> "Reading ${r.done} of ${r.total}"; looking -> "Looking…"; else -> lookResult }) {
                library.lookNow(folders.map { it.toUri() })
            }
            SectionLabel("BIOS")
            val biosLabel = biosHave?.let { BiosImport.label(it) }
            row("bios", "64DD BIOS", when { biosLooking -> "Looking…"; biosLabel != null -> "$biosLabel ✓"; biosHave == null -> null; else -> stringResource(R.string.lib_not_set) }) {
                if (!biosLooking) biosPicker.launch(null)
            }
            SectionLabel(stringResource(R.string.lib_downloads))
            row("art", stringResource(R.string.lib_art_download), stringResource(if (s.downloadBoxArt) R.string.value_on else R.string.value_off)) { set { setDownloadBoxArt(!s.downloadBoxArt) } }
            row("artq", stringResource(R.string.lib_art_quality), if (s.boxArtLow) stringResource(R.string.lib_quality_low) else stringResource(R.string.lib_quality_high)) { set { setBoxArtLow(!s.boxArtLow) } }
            row("cheats", stringResource(R.string.lib_cheat_download), stringResource(if (s.downloadCheats) R.string.value_on else R.string.value_off)) { set { setDownloadCheats(!s.downloadCheats) } }
        }
    }

    val close = { popup = null }
    when (popup) {
        LibPopup.Sort -> LibrarySortPopup(close)
        LibPopup.Regions -> JoeyDialog(onDismiss = close, hints = listOf(Hint("A", if (onBetas) "Select" else "Tick"), Hint("B", "Close")), width = 470.dp) {
            Column {
                PopupTitle(stringResource(R.string.audit_lib_regions), "Games from the ticked regions show in the library.")
                RegionGroup.entries.forEachIndexed { i, r ->
                    val on = r in s.regions
                    JoeyRow(r.label, Modifier.initialFocus(i == 0 && !backFromBetas), detail = r.detail, leading = { _ -> TickBox(on) }) {
                        // The last tick stays: an empty library would look like lost games.
                        if (!on) set { setRegions(s.regions + r) } else if (s.regions.size > 1) set { setRegions(s.regions - r) }
                    }
                }
                PopupDivider()
                JoeyRow("One version per game", detail = "Several regions or revisions of a game: show one.", value = if (s.oneVersion) "On" else "Off",
                    sideways = true) { set { setOneVersion(!s.oneVersion) } }
                // Approved mockup 1A (2026-11-11): what One version per game does with betas and demos; with it Off,
                // every copy has its own tile, so the row is grey.
                JoeyRow("Betas and demos", Modifier.initialFocus(backFromBetas),
                    detail = if (s.oneVersion) "Betas, protos, demos and kiosk copies" else "Needs One version per game",
                    value = s.betas.label + "  ›", enabled = s.oneVersion, sideways = true,
                    onFocused = { onBetas = it }) { popup = LibPopup.Betas }
            }
        }
        LibPopup.Betas -> ChoiceList("Betas and demos", BetaMode.entries.map { b -> Triple(b.label, b.detail, b == s.betas) },
            { backFromBetas = true; popup = LibPopup.Regions }) { i ->
            set { setBetas(BetaMode.entries[i]) }; backFromBetas = true; popup = LibPopup.Regions
        }
        LibPopup.Size -> ChoiceList(stringResource(R.string.audit_lib_size), CoverSize.entries.map { z ->
            Triple(z.label, "${LibraryArrange.columns(base, z)} across on this screen", z == s.coverSize) }, close) { i ->
            set { setCoverSize(CoverSize.entries[i]) }; popup = null
        }
        LibPopup.Names -> ChoiceList(stringResource(R.string.audit_lib_names), NamesMode.entries.map { n -> Triple(n.label, n.detail, n == s.names) }, close) { i ->
            set { setNames(NamesMode.entries[i]) }; popup = null
        }
        LibPopup.Style -> ChoiceList(stringResource(R.string.audit_lib_style), listOf(
            Triple(NameStyle.Short.label, "Conker's Bad Fur Day", s.nameStyle == NameStyle.Short),
            Triple(NameStyle.Full.label, "Conker's Bad Fur Day (Europe)", s.nameStyle == NameStyle.Full)), close) { i ->
            set { setNameStyle(NameStyle.entries[i]) }; popup = null
        }
        LibPopup.Look -> ChoiceList(stringResource(R.string.audit_lib_new), LookFor.entries.map { l -> Triple(l.label, l.detail, l == s.lookFor) }, close) { i ->
            set { setLookFor(LookFor.entries[i]) }; popup = null
        }
        LibPopup.Hidden -> HiddenPopup(hidden, close) { library.setHidden(it, false) }
        LibPopup.Folders -> if (removing == null) JoeyDialog(onDismiss = close, hints = listOf(Hint("A", "Select"), Hint("B", "Close")), width = 520.dp) {
            Column {
                PopupTitle(stringResource(R.string.audit_lib_rom), "Joey64 reads N64 games from these folders.")
                folders.forEachIndexed { i, tree ->
                    val name = remember(tree) { folderName(context, tree) }
                    JoeyRow(name.first, Modifier.initialFocus(i == 0), value = counts[tree]?.let { context.resources.getQuantityString(R.plurals.search_results, it, it) }, detail = name.second,
                        sideways = true) { removing = tree }
                }
                PopupDivider()
                JoeyRow("Add a folder", detail = "Pick a folder with N64 games.", value = addStatus ?: "›", sideways = true) {
                    if (addStatus != "Looking…") picker.launch(RomFolders.initialPickerUri(context))
                }
            }
        }
        null -> {}
    }

    biosFound?.let { found ->
        JoeyDialog(onDismiss = { biosFound = null }, hints = listOf(Hint("A", "Select"), Hint("B", "Close")), width = 470.dp) {
            Column {
                if (found.isNotEmpty()) {
                    PopupTitle(foundBiosTitle(found))
                    JoeyRow("OK", Modifier.initialFocus(true)) { biosFound = null }
                } else {
                    PopupTitle(NO_BIOS)
                    JoeyRow("Choose again", Modifier.initialFocus(true)) { biosFound = null; biosPicker.launch(null) }
                    JoeyRow("Cancel") { biosFound = null }
                }
            }
        }
    }

    removing?.let { tree ->
        val name = remember(tree) { folderName(context, tree) }
        val only = folders.size <= 1
        JoeyDialog(onDismiss = { removing = null }, hints = listOf(Hint("A", "Select"), Hint("B", "Close")), width = 470.dp) {
            Column {
                if (only) {
                    PopupTitle(name.first, "Joey64 needs a ROM folder. Add another one before removing this one.")
                    JoeyRow("OK", Modifier.initialFocus(true)) { removing = null }
                } else {
                    var leaving by remember(tree) { mutableStateOf<Int?>(null) }
                    LaunchedEffect(tree) { leaving = library.gamesOnlyIn(tree) }
                    val n = leaving ?: counts[tree] ?: 0
                    PopupTitle("Remove ${name.first}?", if (leaving == 0) "Its games are in another folder too, so the library stays the same."
                        else (if (n == 1) "1 game leaves" else "$n games leave") +
                            " the library. Their saves, save states, play time and collections stay, and come back if you add the folder again.")
                    JoeyRow("Keep it", Modifier.initialFocus(true)) { removing = null }
                    JoeyRow("Remove from the library") {
                        removing = null
                        scope.launch {
                            store.removeRomFolder(tree)
                            addStatus = null
                            library.removeFolder(tree)
                            // The data folder or a Game Boy folder may be the same folder: its grant stays.
                            RomFolders.releaseIfUnused(context, tree)
                            JLog.i(TAG, "ROM folder removed")
                        }
                    }
                }
            }
        }
    }
}

/** Hidden games (screen 8): each with when it was hidden; A shows it again. None: the popup says so. */
@Composable
private fun HiddenPopup(hidden: List<LibraryGame>, onDismiss: () -> Unit, onShow: (LibraryGame) -> Unit) {
    val day = remember { java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.UK) }
    val zone = remember { java.time.ZoneId.systemDefault() }
    JoeyDialog(onDismiss = onDismiss, hints = listOf(Hint("A", if (hidden.isEmpty()) "OK" else "Show again"), Hint("B", "Close")), width = 520.dp) {
        Column {
            if (hidden.isEmpty()) {
                PopupTitle(stringResource(R.string.audit_lib_hidden), "None hidden. A game's options (Start in the library) have Hide game.")
                JoeyRow("OK", Modifier.initialFocus(true), onClick = onDismiss)
            } else {
                PopupTitle(stringResource(R.string.audit_lib_hidden), "Not in the library, Search or the filters. Their saves are kept.")
                hidden.forEachIndexed { i, g ->
                    val at = g.hiddenAt?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).format(day) }
                    JoeyRow(com.joeysretro.joey64.launcher.components.gameName(g.title), Modifier.initialFocus(i == 0), detail = at?.let { "Hidden $it" }, value = "Show again", sideways = true) { onShow(g) }
                }
            }
        }
    }
}

/** The Regions popup's tick box: gold and ticked when on. */
@Composable
internal fun TickBox(on: Boolean) {
    val c = JoeyTheme.colors
    val shape = RoundedCornerShape(4.dp)
    Box(Modifier.padding(end = 10.dp).size(18.dp).then(if (on) Modifier.background(c.gold, shape) else Modifier.border(2.dp, c.textDim, shape)),
        contentAlignment = Alignment.Center) {
        if (on) Icon(painterResource(R.drawable.ic_tick), contentDescription = "Ticked", tint = c.page, modifier = Modifier.size(14.dp))
    }
}

/** The description line under the tab for the focused row. */
@Composable
private fun describe(key: String): Pair<String, String> = when (key) {
    "sort" -> stringResource(R.string.audit_lib_sort) to stringResource(R.string.later_lib_sort_help)
    "regions" -> "Regions" to "Which regions' games the library shows, from each game's header. One version per game shows one copy of a game you have in several regions or revisions; the game's options › Version picks which one, and Search still has them all."
    "hidden" -> "Hidden games" to "Games hidden from their options. They're not in the library, Search or the filters, and their saves are kept."
    "size" -> "Cover size" to "How big the library's covers are: Small fits more across, Large fewer."
    "names" -> "Names" to "Whether the library shows game names: under every cover, only on games without box art, or not at all."
    "style" -> "Name style" to "Short leaves out the tags in brackets. Full keeps them, which tells apart two versions of a game."
    "tidy" -> "Tidy names" to "Puts a name's The, A or An back in front: Legend of Zelda, The shows as The Legend of Zelda. The order of the library stays the same."
    "folders" -> "ROM folders" to "Where Joey64 finds your games. Removing one keeps their saves, save states and play time."
    "look" -> "Look for new games" to "When Joey64 reads the ROM folders for new, changed and removed games. A folder you add is always read."
    "now" -> "Look now" to "Reads the ROM folders for new, changed and removed games."
    "art" -> "Download box art" to "Covers from ScreenScraper, once per game. Off: no downloads; covers already here stay."
    "artq" -> "Box art quality" to "High: covers 640 pixels wide. Low: 320, a quarter of the space and quicker to download. Covers already here stay as they are."
    "bios" -> "64DD BIOS" to "Only 64DD disks need a BIOS; cartridge games don't. The one to have is the Japan 64DD IPL v1.2 (MD5 8d3d9f294b6e174bc7b1d2fd1c727530), which starts every retail disk. Any file name works, zipped or not: pick the folder it's in and Joey64 keeps a copy."
    else -> "Download cheats" to "Each game's cheat lists from joey64-data. Off: no downloads; lists already here stay."
}

private const val TAG = "Joey64LibraryTab"

/**
 * Add a folder's read and the 64DD BIOS import run here, not in the tab's scope (code audit 4, E1-M1: leaving the tab
 * while "Looking…" cancelled the read, and the catch-all took the cancellation for a failure, so nothing was added and
 * nothing said). The tab shows the outcome when it's still open.
 */
private val tabWork = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main.immediate)

/** The folder's own name, and where it is ("SD Card › ROMs"). */
private fun folderName(context: android.content.Context, tree: String): Pair<String, String?> = try {
    val n = FolderNames.of(context, tree.toUri())
    val last = n.folders.lastOrNull()
    if (last == null) n.place to null else last to (listOf(n.place) + n.folders.dropLast(1)).joinToString(" › ")
} catch (e: Exception) { "ROM folder" to null }

private val CoverSize.uiLabel: Int get() = when (this) {
    CoverSize.Small -> R.string.value_small
    CoverSize.Medium -> R.string.value_medium
    CoverSize.Large -> R.string.value_large
}

private val NamesMode.uiLabel: Int get() = when (this) {
    NamesMode.Off -> R.string.value_off
    NamesMode.Under -> R.string.lib_names_under
    NamesMode.NoArt -> R.string.lib_names_no_art
}

private val NameStyle.uiLabel: Int get() = when (this) {
    NameStyle.Short -> R.string.lib_names_short
    NameStyle.Full -> R.string.lib_names_full
}

private val LookFor.uiLabel: Int get() = when (this) {
    LookFor.Start -> R.string.lib_look_start
    LookFor.Daily -> R.string.lib_look_daily
    LookFor.Asked -> R.string.lib_look_asked
}

@Composable
private fun localizedRegions(regions: Set<RegionGroup>): String {
    if (regions.containsAll(RegionGroup.entries)) return stringResource(R.string.lib_all_regions)
    return RegionGroup.entries.filter { it in regions }.map {
        stringResource(when (it) {
            RegionGroup.USA -> R.string.lib_region_usa
            RegionGroup.Europe -> R.string.lib_region_europe
            RegionGroup.Japan -> R.string.lib_region_japan
            RegionGroup.Other -> R.string.lib_region_other
        })
    }.joinToString(", ")
}
