@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package tv.own.owntv.features.movies

import tv.own.owntv.glcn.runwayPage
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import tv.own.owntv.ui.components.onDpadLeft
import tv.own.owntv.features.categorylock.focusListAfterSheet
import tv.own.owntv.features.live.LiveCategories
import tv.own.owntv.core.live.ProviderTags
import tv.own.owntv.core.live.hasFixedOrder
import tv.own.owntv.features.live.edgeScrollSpec
import tv.own.owntv.features.shell.components.VodCinematicBackdrop
import tv.own.owntv.features.shell.components.VodDetailsCard
import tv.own.owntv.features.shell.components.VodGroupDetails
import tv.own.owntv.features.shell.components.VodGroupLibrary
import tv.own.owntv.features.shell.components.VodGroupOrganise
import tv.own.owntv.features.shell.components.VodGroupWatch
import tv.own.owntv.features.shell.components.VodHeader
import tv.own.owntv.features.shell.components.VodHero
import tv.own.owntv.features.shell.components.VodListRow
import tv.own.owntv.features.shell.components.VodOptionsMenu
import tv.own.owntv.features.shell.components.VodPosterArt
import tv.own.owntv.features.shell.components.VodSortMenu
import tv.own.owntv.features.shell.components.VodSortTool
import tv.own.owntv.features.shell.components.VodFixedSortTool
import tv.own.owntv.features.shell.components.VodStepper
import tv.own.owntv.features.shell.components.VodTitleInfo
import tv.own.owntv.features.shell.components.cinematicQualityBadges
import tv.own.owntv.features.shell.components.vodCategoryEntries
import tv.own.owntv.features.shell.components.vodCount
import tv.own.owntv.features.shell.components.vodLine
import tv.own.owntv.features.shell.components.vodRating
import tv.own.owntv.features.shell.components.vodRuntime
import tv.own.owntv.features.shell.components.vodSortLabel
import tv.own.owntv.ui.stage.StageKeyHints
import tv.own.owntv.ui.stage.StagePoster
import tv.own.owntv.ui.stage.StageSearchField
import tv.own.owntv.ui.stage.StageSegmented
import tv.own.owntv.ui.stage.StageTool
import tv.own.owntv.ui.theme.mpx
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import tv.own.owntv.features.live.LiveRailItem
import tv.own.owntv.features.live.displayLabel
import org.koin.androidx.compose.koinViewModel
import tv.own.owntv.R
import tv.own.owntv.core.customize.CustomizeKeys
import tv.own.owntv.core.database.entity.ContentOrderEntity
import tv.own.owntv.core.database.entity.MovieEntity
import tv.own.owntv.features.customize.MoveToCategoryDialog
import tv.own.owntv.ui.components.TextInputDialog
import tv.own.owntv.features.live.displayLabel
import tv.own.owntv.core.settings.PanelSection
import tv.own.owntv.features.settings.data.computePanelWidths
import tv.own.owntv.core.settings.SettingsRepository
import tv.own.owntv.features.settings.rememberPanelShares
import tv.own.owntv.features.shell.components.RailCategoryMenu
import tv.own.owntv.features.shell.components.MediaDetailsScreen
import tv.own.owntv.ui.components.MoveOrderOverlay
import tv.own.owntv.ui.components.InAppToast
import tv.own.owntv.ui.components.rememberInAppToast
import tv.own.owntv.core.model.ContentMenu
import tv.own.owntv.ui.components.MenuAction
import tv.own.owntv.ui.components.OwnTVIcon
import tv.own.owntv.ui.components.ResumeDialog
import tv.own.owntv.ui.components.SetTmdbNameDialog
import tv.own.owntv.ui.components.TrailerPlayerScreen
import tv.own.owntv.ui.components.chNavPaging
import tv.own.owntv.ui.components.gridFocusTarget
import androidx.compose.foundation.layout.width
import tv.own.owntv.ui.format.localizedInteger
import tv.own.owntv.core.live.LiveKey

@Composable
fun MoviesScreen(
    onFullscreen: () -> Unit,
    onChildFocused: () -> Unit,
    modifier: Modifier = Modifier,
    restoreFocus: Boolean = false,
    onRestored: () -> Unit = {},
    /**
     * Pins the grid to one folder and takes the category rail away — how More → Favourites and
     * More → History show films without a second copy of this grid existing.
     */
    lockedKey: LiveKey? = null,
    /** Hands the shell this screen's way in from the rail (Separate: the open category; Cinematic: the title). */
    onEntryHook: (((() -> Boolean)?) -> Unit)? = null,
) {
    val vm: MovieViewModel = koinViewModel()
    val lockVm: tv.own.owntv.features.categorylock.CategoryLockViewModel = koinViewModel()
    // Locking and unlocking are one pair: the pin belongs to this screen's lifetime, not to the view
    // model's. On the television that view model is a single instance shared with the browse section,
    // so a pin left behind froze its category rail. `DisposableEffect` (not `LaunchedEffect`) also
    // means the pin is in place before the first frame, so the list never flashes the wrong folder.
    if (lockedKey != null) {
        val pinned = lockedKey
        DisposableEffect(pinned) {
            vm.lock(pinned)
            onDispose { vm.unlock() }
        }
    }
    val alreadyDownloadedMessage = stringResource(R.string.content_already_downloaded)
    val refetchingTmdbMessage = stringResource(R.string.content_refetching_tmdb)
    val researchingTmdbMessage = stringResource(R.string.content_researching_tmdb)
    val railItems by vm.railItems.collectAsStateWithLifecycle()
    val selectedKey by vm.selectedKey.collectAsStateWithLifecycle()
    val count by vm.count.collectAsStateWithLifecycle()
    val favoriteIds by vm.favoriteIds.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val sortMode by vm.sortMode.collectAsStateWithLifecycle()
    val storedViewMode by vm.viewMode.collectAsStateWithLifecycle()
    val selectedMovie by vm.selectedMovie.collectAsStateWithLifecycle()
    val selectedMovieMeta by vm.selectedMovieMeta.collectAsStateWithLifecycle()
    val metadataMode by vm.metadataMode.collectAsStateWithLifecycle()
    val moveState by vm.moveState.collectAsStateWithLifecycle()
    val categoryMoveState by vm.categoryMoveState.collectAsStateWithLifecycle()
    var contextMovie by remember { mutableStateOf<MovieEntity?>(null) }
    var contextCategory by remember { mutableStateOf<LiveRailItem?>(null) }
    // The rail row a category menu was opened from, kept after the menu closes so the cursor can go
    // back to that exact row. Held as a key, not an index: a Move changes the row's position.
    var contextCategoryKey by remember { mutableStateOf<LiveKey?>(null) }
    var railFocusRow by remember { mutableStateOf<Int?>(null) }
    val railFocus = remember { FocusRequester() }
    // The movie the "Move to category…" flow is moving, with the origin captured at
    // menu-open time (the rail can't change under the modal, but capturing is still safer).
    var moveItem by remember { mutableStateOf<MovieEntity?>(null) }
    var moveOriginKey by remember { mutableStateOf<String?>(null) }
    var moveOriginName by remember { mutableStateOf<String?>(null) }
    var creatingCategory by remember { mutableStateOf(false) }
    // Fullscreen TMDB details window; null = closed.
    var detailsMovie by remember { mutableStateOf<MovieEntity?>(null) }
    // "Set TMDB name" dialog target; null = closed.
    var setTmdbNameMovie by remember { mutableStateOf<MovieEntity?>(null) }
    // In-app trailer playback; non-null = fullscreen player open with this YouTube key.
    var trailerVideoKey by remember { mutableStateOf<String?>(null) }
    var trailerTitle by remember { mutableStateOf<String?>(null) }
    // Downloaded subtitles for the movie whose context menu is open; drives the
    // "Delete subtitles" action + its popup. Reloaded on menu open and after each delete.
    var contextMovieSubs by remember { mutableStateOf<List<tv.own.owntv.core.database.dao.LinkedSubtitle>>(emptyList()) }
    var showDeleteSubs by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val toast = rememberInAppToast()
    // Id + list position of the movie the context menu was opened on. The id re-focuses the same item
    // when it survives (Favourite/Download/Cancel); when the item is REMOVED (Remove from history, or
    // un-Favourite while on the Favorites category), it's gone from the paged list, so we re-focus the
    // nearest surviving neighbour by position instead of escaping to the category rail.
    var contextMovieId by remember { mutableStateOf<Long?>(null) }
    var contextMovieIndex by remember { mutableStateOf(-1) }
    val contextFocus = remember { FocusRequester() }
    val selectedProgress by vm.selectedProgress.collectAsStateWithLifecycle()
    val movieProgress by vm.movieProgress.collectAsStateWithLifecycle()
    val downloadStates by vm.downloadStates.collectAsStateWithLifecycle()
    val movies = vm.movies.collectAsLazyPagingItems()
    tv.own.owntv.glcn.SectionReady(movies.itemCount > 0)
    val resumeMode by vm.resumeMode.collectAsStateWithLifecycle()
    // Global external-player toggle: never mount the fullscreen in-app player (it spins up mpv)
    // when playback is handed to an external app.
    val externalPlayerOn by vm.externalPlayerOn.collectAsStateWithLifecycle()
    val goFullscreen: () -> Unit = { if (!externalPlayerOn) onFullscreen() }

    val selectedIndex = railItems.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
    val selectedItem = railItems.getOrNull(selectedIndex)
    val selectedLabel = selectedItem?.displayLabel(R.string.content_category_all_movies) ?: stringResource(R.string.content_category_all_movies)

    // Resume flow: AUTO continues silently, ASK prompts (≥10s saved), NEVER starts from zero.
    val scope = rememberCoroutineScope()
    var resumePrompt by remember { mutableStateOf<Pair<MovieEntity, Long>?>(null) }
    // glcn: "Page before watching" — choosing a film opens its page; Play there starts it as before.
    var titleMovie by remember { mutableStateOf<MovieEntity?>(null) }
    val playMovieNow: (MovieEntity) -> Unit = { m ->
        scope.launch {
            val pos = vm.savedPositionMs(m)
            when {
                resumeMode == SettingsRepository.ResumeMode.ASK && pos >= 10_000 -> resumePrompt = m to pos
                resumeMode == SettingsRepository.ResumeMode.AUTO && pos > 0 -> { vm.play(m, pos); goFullscreen() }
                else -> { vm.play(m, 0); goFullscreen() }
            }
        }
    }
    val startMovie: (MovieEntity) -> Unit = { m -> if (tv.own.owntv.glcn.DockPrefs.titlePage) titleMovie = m else playMovieNow(m) }

    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val selFocus = remember { FocusRequester() }
    val firstItemFocus = remember { FocusRequester() }
    // Right from the rail on an empty list: the list's search box, so a search with no results can be cleared.
    val listSearchFocus = remember { FocusRequester() }

    // CH+- key paging: shared settings + hoisted rail state. gridPaneFocused/railPaneFocused let
    // chNavPaging consume the keys only for whichever pane is focused.
    val settingsVm: tv.own.owntv.features.settings.SettingsViewModel = koinViewModel()
    val vodLayout by settingsVm.vodLayout.collectAsStateWithLifecycle()
    // Cinematic is the browse section's; More → Favourites / History pin the plain Separate list.
    val runway = vodLayout == SettingsRepository.VodLayout.RUNWAY && lockedKey == null
    // glcn: Shelves is Cinematic with rows above the posters of All.
    val shelvesOn = vodLayout == SettingsRepository.VodLayout.SHELVES && lockedKey == null
    val cinematic = (vodLayout == SettingsRepository.VodLayout.CINEMATIC || runway || shelvesOn) && lockedKey == null
    val cinematicDetailsPct by settingsVm.cinematicDetailsHeight(PanelSection.MOVIES).collectAsStateWithLifecycle()
    // Cinematic is grid-only: the List rows have nowhere to put a full-bleed backdrop. The stored
    // choice is deliberately not rewritten, so switching back to Separate restores the user's List.
    val viewMode = if (cinematic) SettingsRepository.VodViewMode.GRID else storedViewMode
    val chNavEnabled by settingsVm.chNavEnabled.collectAsStateWithLifecycle()
    val chNavUpSkip by settingsVm.chNavUpSkip.collectAsStateWithLifecycle()
    val chNavDownSkip by settingsVm.chNavDownSkip.collectAsStateWithLifecycle()
    val rememberMovies by settingsVm.rememberLastMovies.collectAsStateWithLifecycle()

    // "Remember last item per category": ON → each category keeps its own scroll position (per-category
    // grid + list states, so view-mode toggles also keep their offsets). OFF → reset the shared grid/list
    // states to the top whenever the category changes (fixes the cross-category scroll-leak bug).
    val perCategoryGrid = remember { mutableStateMapOf<LiveKey, LazyGridState>() }
    val perCategoryList = remember { mutableStateMapOf<LiveKey, LazyListState>() }
    val perCategoryMovieIds = remember { mutableStateMapOf<LiveKey, Long>() }
    // glcn: the last title focused in the posters themselves, per category — Keep watching above them also makes its
    // film the selected one, and the posters used to follow it (jumping to that film) instead of staying put.
    val gridTitleIds = remember { mutableStateMapOf<LiveKey, Long>() }
    // glcn: the Keep watching film played from the strip; coming back from the player returns to that card.
    // NOTE: plain constructors, not remember*State() — these are created lazily inside getOrPut, so a
    // @Composable/rememberSaveable call here would register slots conditionally and corrupt the slot table.
    val glideScope = androidx.compose.runtime.rememberCoroutineScope()
    val effectiveGridState = if (rememberMovies) perCategoryGrid.getOrPut(selectedKey) { LazyGridState() } else gridState
    val effectiveListState = if (rememberMovies) perCategoryList.getOrPut(selectedKey) { LazyListState() } else listState
    LaunchedEffect(selectedKey, rememberMovies) {
        if (!rememberMovies) { runCatching { gridState.scrollToItem(0) }; runCatching { listState.scrollToItem(0) } }
    }
    // The List view scrolls a LazyListState, the grids (Cinematic and Separate) a LazyGridState.
    val usesList = viewMode == SettingsRepository.VodViewMode.LIST
    // glcn: the Runway layout is one row of posters; it has no lazy state, only the index it is centred on.
    // glcn: saveable, so coming back from the player or a title's page the row is still on the poster left.
    var runwayAt by androidx.compose.runtime.saveable.rememberSaveable(selectedKey) { androidx.compose.runtime.mutableIntStateOf(0) }
    var runwayWindow by remember { mutableStateOf(0..0) }
    val runwayBackdrops = remember { androidx.compose.runtime.mutableStateMapOf<Long, String>() }
    // glcn: "Keep watching" above the posters, in All, while something is under way (the strip is the lists' first item).
    val stripMovies by vm.continueStrip.collectAsStateWithLifecycle()
    // glcn: the posters (not Keep watching above them) had the focus last: the Pasarela page then stands on them.
    var onPosters by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    // glcn: the menu opened from a card of Keep watching (it adds "out of Keep watching"), and the Runway's page.
    var stripMenuId by remember { mutableStateOf<Long?>(null) }
    var stripHasFocus by remember { mutableStateOf(false) }
    val stripFocus = remember { tv.own.owntv.glcn.StripFocus() }
    val runwayScroll = androidx.compose.foundation.rememberScrollState()
    remember { tv.own.owntv.glcn.StripDismissed.ensure(context) }
    val showStrip = tv.own.owntv.glcn.StripPref.on && stripMovies.isNotEmpty() && selectedKey == LiveKey.All && searchQuery.isBlank() && lockedKey == null
    val showStripNow by androidx.compose.runtime.rememberUpdatedState(showStrip)
    // glcn: before anything has had the focus the header already shows a film — the one ▼ from the menu lands on (the
    // first of Keep watching, else the first poster). The top half used to stay empty until the focus came down.
    LaunchedEffect(selectedMovie == null, movies.itemCount > 0, showStrip) {
        if (selectedMovie != null || movies.itemCount == 0) return@LaunchedEffect
        (stripMovies.firstOrNull()?.takeIf { showStrip } ?: movies.peek(0))?.let { vm.onMovieFocused(it) }
    }
    // glcn: the shelves (see VodShelves) — rows of the grid, after Keep watching and before the posters.
    val shelfData by (if (shelvesOn) vm.shelves else remember { kotlinx.coroutines.flow.MutableStateFlow(emptyList<tv.own.owntv.glcn.Shelf<MovieEntity>>()) })
        .collectAsStateWithLifecycle()
    val shelves = if (shelvesOn && selectedKey == LiveKey.All && searchQuery.isBlank()) shelfData else emptyList()
    val shelfFocus = remember { List(tv.own.owntv.glcn.ShelfKind.entries.size) { tv.own.owntv.glcn.StripFocus() } }
    // The shelf the focus was on last (-1: on a poster). It opens on the first shelf, and coming back from a film's page
    // or the player it returns to its shelf — not to that film's poster, far down the list.
    var shelfAt by androidx.compose.runtime.saveable.rememberSaveable(selectedKey, shelvesOn) { androidx.compose.runtime.mutableIntStateOf(if (shelvesOn && selectedKey == LiveKey.All) 0 else -1) }
    var shelfMenu by remember { androidx.compose.runtime.mutableIntStateOf(-1) }
    val shelfAsk = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
    val stripRows = if (showStrip && !runway) 1 else 0
    val stripOffset = stripRows + shelves.size
    val shelvesNow by androidx.compose.runtime.rememberUpdatedState(shelves)
    suspend fun toShelfRow(k: Int) {
        runCatching {
            if (tv.own.owntv.glcn.SmoothScroll.still) effectiveGridState.scrollToItem(stripRows + k) else effectiveGridState.animateScrollToItem(stripRows + k)
        }
    }
    /** The shelf that had the focus takes it again; false when the focus was on a poster (or there are no shelves). */
    fun shelfFocusNow(): Boolean {
        val f = shelfFocus.getOrNull(shelfAt)?.takeIf { shelfAt in shelves.indices } ?: return false
        if (!f.focusNow() && shelfAsk[0]?.isActive != true) { val k = shelfAt; shelfAsk[0] = scope.launch { runCatching { effectiveGridState.scrollToItem(stripRows + k) }; withFrameNanos { }; f.focus() } }
        return true
    }
    suspend fun scrollToIndex(i: Int) {
        if (runway) { runwayAt = i; return }
        if (shelfAt in shelves.indices) { runCatching { effectiveGridState.scrollToItem(stripRows + shelfAt) }; return }
        runCatching { if (usesList) effectiveListState.scrollToItem(i + stripOffset) else effectiveGridState.scrollToItem(i + stripOffset) }
    }
    val stepper = remember { VodStepper(scope) { effectiveListState } }
    val playlistMarks by vm.playlistMarks.collectAsStateWithLifecycle()
    // Separate keeps the categories on screen; Cinematic opens them as a sheet (◀, or the Categories tool).
    var categoriesOpen by remember { mutableStateOf(false) }
    var sheetHadFocus by remember { mutableStateOf(false) }
    var sortOpen by remember { mutableStateOf(false) }
    val sortFocus = remember { FocusRequester() }
    val categoriesVisible = lockedKey == null && (!cinematic || categoriesOpen)
    val railCounts by (if (categoriesVisible) vm.railCounts else remember { kotlinx.coroutines.flow.MutableStateFlow(emptyMap<LiveKey, Int>()) })
        .collectAsStateWithLifecycle()
    val catListState = rememberLazyListState()
    var gridPaneFocused by remember { mutableStateOf(false) }
    var railPaneFocused by remember { mutableStateOf(false) }
    // glcn: the shelves are read a moment after the posters: still at the top, the focus moves up to the first shelf.
    LaunchedEffect(shelves.isNotEmpty()) {
        if (shelves.isNotEmpty() && shelfAt >= 0 && effectiveGridState.firstVisibleItemIndex <= SHELF_TOP_REACH) {
            val k = shelfAt.coerceAtMost(shelves.lastIndex)
            runCatching { effectiveGridState.scrollToItem(stripRows + k) }
            withFrameNanos { }
            if (gridPaneFocused) shelfFocus[k].focus()
        }
    }
    // Tiles the provider gave no artwork for: ask for the TMDB poster already cached from an earlier
    // focus, so the placeholder is only shown when nothing at all is known. peek() reads the loaded
    // page without triggering a fetch.
    val cachedPosters by vm.cachedPosters.collectAsStateWithLifecycle()
    val overridden by vm.overriddenMovies.collectAsStateWithLifecycle()
    LaunchedEffect(effectiveGridState, effectiveListState, viewMode, movies, runway) {
        val grid = !usesList
        snapshotFlow {
            val info = if (runway) runwayWindow.toList() else if (grid) effectiveGridState.layoutInfo.visibleItemsInfo.map { it.index }
            else effectiveListState.layoutInfo.visibleItemsInfo.map { it.index }
            val shown = info.filter { it < movies.itemCount }.mapNotNull { movies.peek(it) }
            vm.onMoviesVisible(shown)
            shown.filter { it.posterUrl.isNullOrBlank() || it.id in overridden }
        }.distinctUntilChanged().collect { vm.onPosterlessVisible(it) }
    }
    // Returning from the player: scroll to and focus the movie you just played (waits for the grid to load).
    LaunchedEffect(restoreFocus, movies.itemCount) {
        if (!restoreFocus || movies.itemCount == 0) return@LaunchedEffect
        // glcn: played from Keep watching: back to that card; the posters below keep the place they had.
        val fromStrip = tv.own.owntv.glcn.StripReturn.movieId
        tv.own.owntv.glcn.StripReturn.movieId = null
        if (fromStrip != null && showStrip) {
            stripFocus.index = stripMovies.indexOfFirst { it.id == fromStrip }.coerceAtLeast(0)
            if (shelves.isNotEmpty()) scrollToIndex(0)
            withFrameNanos { }
            stripFocus.hold()
            for (attempt in 0 until STRIP_FOCUS_TRIES) {
                if (stripFocus.focus() || stripHasFocus) break
                withFrameNanos { }
            }
            onRestored()
            return@LaunchedEffect
        }
        val sel = selectedMovie
        val idx = if (sel != null) movies.itemSnapshotList.items.indexOfFirst { it.id == sel.id } else -1
        if (shelfAt in shelves.indices) {
            scrollToIndex(0)
            delay(60)
            shelfFocusNow()
        } else if (idx >= 0) {
            // Scroll whichever layout is on screen: scrolling only the grid state left LIST view
            // unscrolled, so a movie further down was never composed and focus fell to the category rail
            // instead of the film just played. Same defect as the Series back-from-show restore.
            scrollToIndex(idx)
            delay(60)
            runCatching { selFocus.requestFocus() }
        }
        onRestored()
    }
    // Search's "Go to movie": the same as Live TV's — scroll to where the movie sits, find its title by
    // id and focus it, re-asserting while the old category's titles may still be showing.
    val reveal by vm.reveal.collectAsStateWithLifecycle()
    LaunchedEffect(reveal, selectedKey) {
        val r = reveal ?: return@LaunchedEffect
        if (selectedKey != r.key) return@LaunchedEffect
        shelfAt = -1
        if (rememberMovies) perCategoryMovieIds[selectedKey] = r.id
        var found = false
        for (attempt in 0 until 50) {
            if (movies.itemCount > 0) {
                val idx = movies.itemSnapshotList.indexOfFirst { it?.id == r.id }
                if (idx >= 0) {
                    if (!gridPaneFocused) scrollToIndex(idx)
                    withFrameNanos { }
                    if (runCatching { selFocus.requestFocus() }.getOrDefault(false)) found = true
                    if (found && attempt >= 8) break
                } else {
                    scrollToIndex(r.position.coerceAtMost(movies.itemCount - 1))
                }
            }
            delay(100)
        }
        if (!found) runCatching { firstItemFocus.requestFocus() }
        vm.revealDone()
    }
    // Closing the long-press context menu must return focus inside this pane, never the category rail.
    //   - Item still present (Favourite toggle / Download / Cancel): re-focus the same item by id.
    //   - Item removed (Remove from history, or un-Favourite on the Favorites category): the paged
    //     list no longer contains it, so focus the NEAREST surviving neighbour by position (the item
    //     that slid into the removed slot, else the new last item, else first item). Only if the whole
    //     category is now empty do we let focus leave (there's nothing here to land on).
    LaunchedEffect(contextMovie, moveItem, creatingCategory, moveState) {
        if (contextMovie != null) return@LaunchedEffect
        // Opening the TMDB Details window or the Set TMDB name dialog closes the menu; don't yank focus
        // back to the grid — they need it (and trap it). The grid is refocused when they close (see below).
        if (detailsMovie != null) return@LaunchedEffect
        if (setTmdbNameMovie != null) return@LaunchedEffect
        if (trailerVideoKey != null) return@LaunchedEffect
        // The context menu closes before MoveToCategoryDialog (and its nested name prompt) opens, and
        // the reorder overlay owns focus while it is up. Do not focus the grid behind any of them;
        // this effect re-runs when the whole flow closes and restores the row below.
        if (moveItem != null || creatingCategory || moveState != null) return@LaunchedEffect

        // glcn: a menu opened from a shelf gives the focus back to that shelf.
        if (shelfMenu >= 0) {
            val f = shelfFocus.getOrNull(shelfMenu)
            shelfMenu = -1
            if (f != null && shelvesNow.isNotEmpty()) {
                withFrameNanos { }
                var got = false
                for (attempt in 0 until STRIP_FOCUS_TRIES) {
                    if (shelvesNow.isEmpty()) break
                    if (f.focus()) { got = true; break }
                    withFrameNanos { }
                }
                if (got) { contextMovieIndex = -1; return@LaunchedEffect }
            }
        }
        // glcn: a menu opened from Keep watching gives the focus back to the strip, not to the film's poster further down.
        if (stripMenuId != null) {
            stripMenuId = null
            if (showStrip) {
                withFrameNanos { }
                // Held for a moment: the card may still leave (seen, removed) and the focus stays on its place.
                stripFocus.hold()
                // The menu still holds the focus for some frames as it closes and refuses the first asks: keep asking
                // until the strip has it — giving up at once sent the focus to the title's poster instead.
                var got = false
                for (attempt in 0 until STRIP_FOCUS_TRIES) {
                    if (!showStripNow) break
                    if (stripFocus.focus() || stripHasFocus) { got = true; break }
                    withFrameNanos { }
                }
                if (got) { contextMovieIndex = -1; return@LaunchedEffect }
            }
        }
        val targetId = contextMovieId
        if (targetId == null) { contextMovieIndex = -1; return@LaunchedEffect }
        val items = movies.itemSnapshotList.items
        val idx = items.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            // Item survived — re-focus it directly.
            scrollToIndex(idx)
            withFrameNanos { }
            runCatching { contextFocus.requestFocus() }
        } else {
            // Item was removed. Wait for the paged list to settle, then land on the nearest survivor.
            withFrameNanos { }
            val settled = movies.itemSnapshotList.items.filterNotNull()
            if (settled.isEmpty()) {
                runCatching { firstItemFocus.requestFocus() } // nothing left; firstItemFocus attaches to the next item that loads
            } else {
                val neighbor = settled.getOrNull(contextMovieIndex.coerceAtLeast(0)) ?: settled.last()
                val neighborIdx = items.indexOfFirst { it.id == neighbor.id }.coerceAtLeast(0)
                scrollToIndex(neighborIdx)
                // selFocus is bound to selectedMovie; reuse the generic firstItemFocus path only if that
                // fails. Here we re-purpose contextFocus by re-binding it: re-request after a frame so the
                // neighbour row (now at contextMovieIndex) receives focus.
                contextMovieId = neighbor.id
                withFrameNanos { }
                runCatching { contextFocus.requestFocus() }
            }
        }
        contextMovieIndex = -1
    }

    // The title the cursor was on: after a long-press it carries contextFocus instead of selFocus
    // (gridFocusTarget prefers it), so both are tried before the first title (fix playbook 6).
    fun focusCurrentTitleNow(): Boolean =
        shelfFocusNow() ||
        runCatching { selFocus.requestFocus() }.getOrDefault(false) ||
            runCatching { contextFocus.requestFocus() }.getOrDefault(false) ||
            runCatching { firstItemFocus.requestFocus() }.getOrDefault(false)
    fun focusCurrentTitle(): Boolean {
        // glcn: Runway — only the posters around the centre exist, so the remembered title (coming back from its page
        // or the player) may not be there yet: centre the row on it first, then focus it a frame or two later.
        if (runway && movies.itemCount > 0) {
            val tid = if (rememberMovies) perCategoryMovieIds[selectedKey] ?: gridTitleIds[selectedKey] ?: selectedMovie?.id else gridTitleIds[selectedKey] ?: selectedMovie?.id
            val idx = tid?.let { id -> movies.itemSnapshotList.items.indexOfFirst { it.id == id } } ?: -1
            if (idx >= 0 && idx != runwayAt) {
                runwayAt = idx
                scope.launch { withFrameNanos { }; withFrameNanos { }; runCatching { selFocus.requestFocus() } }
                return true
            }
        }
        return focusCurrentTitleNow()
    }
    // From the categories to the titles: the remembered movie, else the first; a locked one's Enter PIN button; else the search field.
    fun focusTitles() {
        val targetId = if (rememberMovies) perCategoryMovieIds[selectedKey] ?: gridTitleIds[selectedKey] ?: selectedMovie?.id else gridTitleIds[selectedKey] ?: selectedMovie?.id
        scope.launch {
            if (movies.itemCount > 0) {
                val targetIdx = targetId?.let { id -> movies.itemSnapshotList.items.indexOfFirst { it.id == id }.takeIf { it >= 0 } } ?: 0
                scrollToIndex(targetIdx)
                withFrameNanos { }
                // A category just picked is still loading: the first attempt can land on a title of the
                // old list, which then vanishes and drops focus to the rail. So keep watching for about
                // 0.7 s and take focus back whenever the titles lost it.
                repeat(40) {
                    if (!gridPaneFocused) {
                        if (!shelfFocusNow() && !(targetId != null && focusCurrentTitle())) runCatching { firstItemFocus.requestFocus() }
                    }
                    withFrameNanos { }
                }
            } else if (!runCatching { firstItemFocus.requestFocus() }.getOrDefault(false)) {
                runCatching { listSearchFocus.requestFocus() }
            }
        }
    }

    // The way in from the rail: Separate lands on the open category in the column (as Live TV's
    // Separate panels), Cinematic on the title the hero shows. The shell's focus restorer would
    // otherwise return to whatever had focus last, such as the search field.
    DisposableEffect(onEntryHook, cinematic) {
        onEntryHook?.invoke {
            // The column's own row path (scrolls to it if needed), not the list's first child: the search field.
            if (!cinematic && lockedKey == null) { railFocusRow = selectedIndex; true } else focusCurrentTitle()
        }
        onDispose { onEntryHook?.invoke(null) }
    }

    // Manual panel widths (Settings → Layout → Panel widths), mapped onto Stage: Separate = the column,
    // the posters and the details card (Poster panel 0% = no card); Cinematic = the sheet and the hero height.
    val panelShares = rememberPanelShares(PanelSection.MOVIES, settingsVm)
    val cinematicSheetPct by settingsVm.cinematicSheetWidth(PanelSection.MOVIES).collectAsStateWithLifecycle()
    val selectedMeta = selectedMovieMeta?.takeIf { it.movieId == selectedMovie?.id }?.cache
    val titleInfo = selectedMovie?.takeUnless { selectedItem?.sealed == true || movies.itemCount == 0 }?.let { movieTitleInfo(it, selectedMeta, metadataMode.tmdbWins || it.id in overridden) }
    // glcn: once focus rests on a title, the backdrops of the titles around it are fetched and decoded ahead, so
    // the next step shows its picture at once (details from the local cache only; TMDB is never asked here).
    val prefetchContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(selectedMovie?.id) {
        val id = selectedMovie?.id ?: return@LaunchedEffect
        kotlinx.coroutines.delay(180)
        val items = movies.itemSnapshotList.items
        val at = items.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return@LaunchedEffect
        val reach = tv.own.owntv.glcn.ArtPrefetch.reach
        val around = ((1..reach).flatMap { listOf(at + it, at - it) }).mapNotNull { items.getOrNull(it) }
        val metas = vm.cachedMetaFor(around)
        tv.own.owntv.glcn.ArtPrefetch.backdrops(prefetchContext, around.map { movieTitleInfo(it, metas[it.id], metadataMode.tmdbWins || it.id in overridden).backdropUrl })
    }
    LaunchedEffect(selectedMovie?.id, titleInfo?.backdropUrl) {
        val id = selectedMovie?.id ?: return@LaunchedEffect
        titleInfo?.backdropUrl?.takeIf { it.isNotBlank() }?.let { runwayBackdrops[id] = it }
    }
    // glcn: platforms, genres, then the rest — each under its own heading.
    val vodSectionOf: (tv.own.owntv.features.live.LiveCategoryEntry) -> Int = { e -> tv.own.owntv.core.live.VodSections.of(e.name?.name ?: e.label) }
    val vodSectionTitles = tv.own.owntv.core.live.VodSections.TITLES
        .map { stringResource(it).uppercase(androidx.compose.ui.text.intl.Locale.current.platformLocale) }
    val (categoryEntries, groupsHeading) = vodCategoryEntries(railItems, railCounts, playlistMarks, series = false)
    val headerLabel = if (selectedItem?.key is LiveKey.Folder || selectedItem?.key is LiveKey.Custom) ProviderTags.parse(selectedLabel).name else selectedLabel

    // Back closes the sheet: one level out, to the current title (or the list's way in when a lock emptied it).
    BackHandler(enabled = categoriesOpen) { categoriesOpen = false; focusListAfterSheet(scope, ::focusCurrentTitle, { gridPaneFocused }, ::focusTitles) }
    LaunchedEffect(categoriesOpen) {
        if (categoriesOpen) { withFrameNanos { }; runCatching { railFocus.requestFocus() } }
        // However the sheet closed (Back, a pick, ◀ to the rail), the next one starts fresh.
        else sheetHadFocus = false
    }
    // CH± in the categories moves the highlight only; OK picks.
    var catFocusIndex by remember { mutableStateOf<Int?>(null) }
    val categoriesModifier = Modifier
        .onFocusChanged {
            railPaneFocused = it.hasFocus
            // The sheet closes when focus leaves it (◀ to the rail) — not while its own menus are open,
            // and not on the "unfocused" report every node gets when it first attaches.
            if (it.hasFocus) sheetHadFocus = true
            else if (sheetHadFocus && categoriesOpen && contextCategory == null && categoryMoveState == null && !lockVm.prompting) {
                sheetHadFocus = false
                categoriesOpen = false
            }
        }
        .chNavPaging(
            enabled = chNavEnabled,
            upSkip = chNavUpSkip,
            downSkip = chNavDownSkip,
            isFocused = { railPaneFocused },
            lastIndex = { railItems.size - 1 },
            currentTargetIndex = { catFocusIndex ?: selectedIndex },
            onJumpToIndex = { idx -> catFocusIndex = idx; railFocusRow = idx },
        )
    val onCategorySelect: (Int) -> Unit = { idx ->
        val item = railItems.getOrNull(idx)
        item?.let { vm.select(it.key) }
        if (item?.sealed == true) lockVm.open(tv.own.owntv.core.model.MediaType.MOVIE, item.key)
        else if (categoriesOpen) { categoriesOpen = false; focusTitles() }
    }
    val onCategoryLongSelect: (Int) -> Unit = { idx ->
        railItems.getOrNull(idx)?.let { item ->
            if (item.key is LiveKey.Folder || item.key is LiveKey.Custom) {
                contextCategory = item
                contextCategoryKey = item.key
            }
        }
    }
    val targetMovieId = if (rememberMovies) perCategoryMovieIds[selectedKey] ?: gridTitleIds[selectedKey] ?: selectedMovie?.id else gridTitleIds[selectedKey] ?: selectedMovie?.id
    // glcn: Runway — the row centres on the remembered title once the list is there, so restoring focus to it
    // finds it composed (only the posters around the centre exist).
    androidx.compose.runtime.LaunchedEffect(runway, selectedKey, movies.itemCount > 0) {
        if (!runway || movies.itemCount == 0) return@LaunchedEffect
        val id = targetMovieId ?: return@LaunchedEffect
        val idx = movies.itemSnapshotList.items.indexOfFirst { it.id == id }
        if (idx >= 0) runwayAt = idx
    }
    val openMenu: (MovieEntity, Int) -> Unit = { movie, index -> if (index >= 0) stripMenuId = null; contextMovie = movie; contextMovieId = movie.id; contextMovieIndex = index }
    val onMovieFocus: (MovieEntity) -> Unit = { movie ->
        vm.onMovieFocused(movie)
        gridTitleIds[selectedKey] = movie.id
        tv.own.owntv.glcn.StripReturn.movieId = null
        if (rememberMovies) perCategoryMovieIds[selectedKey] = movie.id
    }
    val stripCards = stripMovies.map { m ->
        val prog = movieProgress[m.id]
        val left = prog?.takeIf { it.durationMs > 0 }?.let { ((it.durationMs - it.positionMs) / 1000).toInt().coerceAtLeast(60) }
        tv.own.owntv.glcn.StripCard(
            key = m.id, title = m.name, image = m.backdropUrl ?: runwayBackdrops[m.id] ?: m.posterUrl,
            line = left?.let { stringResource(R.string.home_time_left, vodRuntime(it)) },
            progress = prog?.takeIf { it.durationMs > 0 }?.let { it.positionMs.toFloat() / it.durationMs },
        )
    }
    // glcn: ▲ from the first row of posters goes to Keep watching — scrolled away, the grid's own search did not find it.
    // glcn: the last card left the strip while it had the focus: the posters take it.
    LaunchedEffect(showStrip) {
        if (!showStrip && stripFocus.holding) { withFrameNanos { }; focusCurrentTitleNow() }
    }
    val toStrip: () -> Boolean = {
        // glcn: with shelves, ▲ from the first posters goes to the last of them.
        if (shelves.isNotEmpty()) {
            val k = shelves.lastIndex
            scope.launch { toShelfRow(k); withFrameNanos { }; shelfFocus[k].focus() }
            true
        } else if (!showStrip || runway) false else {
            scope.launch {
                runCatching {
                    if (tv.own.owntv.glcn.SmoothScroll.still) { if (usesList) effectiveListState.scrollToItem(0) else effectiveGridState.scrollToItem(0) }
                    else if (usesList) effectiveListState.animateScrollToItem(0) else effectiveGridState.animateScrollToItem(0)
                }
                withFrameNanos { }
                stripFocus.focus()
            }
            true
        }
    }
    val continueStrip: @Composable (Dp, Dp) -> Unit = { start, end ->
        tv.own.owntv.glcn.ContinueStrip(
            stripCards, start, end,
            onFocus = { i ->
                stripMovies.getOrNull(i)?.let { vm.onMovieFocused(it) }
                // glcn: above the shelves the strip is scrolled away: it comes back into view with the focus.
                if (shelves.isNotEmpty()) scope.launch { runCatching { if (tv.own.owntv.glcn.SmoothScroll.still) effectiveGridState.scrollToItem(0) else effectiveGridState.animateScrollToItem(0) } }
            },
            // OK plays it on from where it stopped; hold OK opens its menu (seen, out of Keep watching…).
            onClick = { i -> stripMovies.getOrNull(i)?.let { tv.own.owntv.glcn.StripReturn.movieId = it.id; playMovieNow(it) } },
            onLongClick = { i -> stripMovies.getOrNull(i)?.let { stripMenuId = it.id; openMenu(it, -1) } },
            modifier = Modifier.padding(bottom = 18.mpx).onFocusChanged { stripHasFocus = it.hasFocus; if (it.hasFocus) onPosters = false },
            focus = stripFocus,
        )
    }
    val posterOf: (MovieEntity) -> String? = {
        val own = it.posterUrl?.takeIf { u -> u.isNotBlank() }
        if (it.id in overridden) cachedPosters[it.id] ?: own else own ?: cachedPosters[it.id]
    }
    val playHint = stringResource(R.string.common_ok) to stringResource(R.string.content_play)
    val optionsHint = stringResource(R.string.content_key_hold_ok) to stringResource(R.string.content_key_options)

    // The toolbar and the titles: one focus group, entered on a title, never the search field.
    // glcn: Up from the search / sort row is a deliberate move to the menu above; from the grid it stays trapped (a held key
    // outrunning the lazy grid must not escape there).
    var toolbarHasFocus by remember { mutableStateOf(false) }
    val paneModifier = Modifier
        .onFocusChanged { gridPaneFocused = it.hasFocus }
        .chNavPaging(
            enabled = chNavEnabled,
            upSkip = chNavUpSkip,
            downSkip = chNavDownSkip,
            isFocused = { gridPaneFocused },
            // On the "All" list (every movie) a long-press jump to the very last item is
            // pointless and janks, so disable long-press there — short-press skipping stays.
            longPressEnabled = { selectedKey != LiveKey.All },
            lastIndex = { movies.itemCount - 1 },
            currentTargetIndex = {
                val sel = selectedMovie
                val idx = if (sel != null) movies.itemSnapshotList.items.indexOfFirst { it.id == sel.id } else -1
                if (idx >= 0) idx
                else if (usesList) effectiveListState.firstVisibleItemIndex
                else effectiveGridState.firstVisibleItemIndex
            },
            onJumpToIndex = { idx ->
                // Scroll the target into view, then set it as the selected movie so selFocus binds to it
                // (gridFocusTarget keys on selectedMovie.id), and request focus after one frame.
                scope.launch {
                    val item = movies.itemSnapshotList.items.getOrNull(idx)
                    shelfAt = -1
                    scrollToIndex(idx)
                    withFrameNanos { }
                    if (item != null) {
                        // The remembered title is the focus target, so it must move with the jump.
                        onMovieFocus(item)
                        withFrameNanos { }
                        runCatching { selFocus.requestFocus() }
                    } else {
                        runCatching { firstItemFocus.requestFocus() }
                    }
                }
            },
        )
        .focusProperties {
            onEnter = {
                val landed = shelfFocusNow() || (targetMovieId != null && focusCurrentTitle()) || runCatching { firstItemFocus.requestFocus() }.getOrDefault(false)
                // Landed on a title: stop the default entry, which would go on to the search field.
                if (landed) cancelFocusChange()
            }
        }
        .focusProperties {
            onExit = {
                when (requestedFocusDirection) {
                    // Cinematic's first column opens the sheet itself; in Separate, ◀ out of the first
                    // column reaches the category column. Nothing lies to the right.
                    androidx.compose.ui.focus.FocusDirection.Left -> if (cinematic) cancelFocusChange()
                    androidx.compose.ui.focus.FocusDirection.Right -> cancelFocusChange()
                    // Pinned (More) keeps Up for its tabs.
                    androidx.compose.ui.focus.FocusDirection.Up, androidx.compose.ui.focus.FocusDirection.Down ->
                        if (lockedKey == null && !(requestedFocusDirection == androidx.compose.ui.focus.FocusDirection.Up && toolbarHasFocus)) cancelFocusChange()
                    else -> Unit
                }
            }
        }
        .focusGroup()
    // ◀ from the search field goes to the menu, but not while typing, where ◀ moves the cursor.
    var searchEditing by remember { mutableStateOf(false) }
    val searchLeft = Modifier.onPreviewKeyEvent { e ->
        // glcn: ◀ is not taken here — the shell moves it to the menu.
        e.key == Key.Unknown
    }
    // glcn: the film's page — on this page itself under the Cinematic layout, so the picture and its trailer go on.
    val favIds by vm.favoriteIds.collectAsStateWithLifecycle()
    val titlePage: @Composable (MovieEntity, Boolean) -> Unit = { m, inPlace ->
        val metaHere = selectedMovieMeta?.takeIf { it.movieId == m.id }?.cache
        androidx.compose.runtime.key(m.id) { tv.own.owntv.glcn.TitleZoomBox(Modifier.fillMaxSize()) {
        MovieTitlePage(
            movie = m,
            meta = metaHere,
            info = movieTitleInfo(m, metaHere, metadataMode.tmdbWins || m.id in overridden),
            favorite = m.id in favIds,
            resumeMs = { vm.savedPositionMs(m) },
            onPlay = { pos -> titleMovie = null; vm.play(m, pos); goFullscreen() },
            loadVersions = { vm.versionsOf(m) },
            onPlayVersion = { v -> titleMovie = null; playMovieNow(v) },
            onToggleFavorite = { vm.toggleFavorite(m) },
            onDismiss = { titleMovie = null },
            loadRelated = { vm.relatedMoviesOf(m) },
            onOpenRelated = { r -> titleMovie = r },
            inPlace = inPlace,
        )
        } }
    }
    val inPlaceTitle = cinematic && titleMovie != null && titleMovie?.id == selectedMovie?.id
    // Back from the page drawn here: the focus goes back to the film it was opened from. glcn: while the page is open
    // and until the focus is put back, a poster that catches the focus on its own (Compose hands it to the first one
    // when the page's buttons go) does not become the selected film — that sent the focus back to the first film.
    val wasInPlace = remember { booleanArrayOf(false) }
    LaunchedEffect(inPlaceTitle) {
        if (inPlaceTitle) wasInPlace[0] = true
        else if (wasInPlace[0]) {
            // glcn: the guard stays on until the focus is back on the film (the Runway puts it there a couple of
            // frames later); lifted first, a poster grabbing the focus meanwhile became the selected film again.
            withFrameNanos { }
            focusCurrentTitle()
            repeat(4) { withFrameNanos { } }
            wasInPlace[0] = false
        }
    }
    val listAlpha by androidx.compose.animation.core.animateFloatAsState(if (inPlaceTitle) 0f else 1f, tv.own.owntv.ui.theme.ownTvTween(260), label = "titleListFade")
    fun openCategories() { if (cinematic) categoriesOpen = true else runCatching { railFocus.requestFocus() } }
    val listPin = tv.own.owntv.features.categorylock.rememberListPinFocus(movies.itemCount, firstItemFocus, { scrollToIndex(0) }) { focusTitles() }
    val sealed = selectedItem?.sealed == true
    val onEnterPin: () -> Unit = { selectedItem?.let { listPin.askedFromList(); lockVm.open(tv.own.owntv.core.model.MediaType.MOVIE, it.key) } }
    val emptyText = if (sealed) stringResource(R.string.content_category_locked_placeholder) else if (searchQuery.isNotBlank()) stringResource(R.string.content_no_movies_found, searchQuery.trim()) else stringResource(R.string.content_no_movies_here)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onFocusChanged { if (it.hasFocus) onChildFocused() },
    ) {
        // Horizontal geometry is a fraction of the 1920 design width, so every zoom reflows.
        val screenW = maxWidth
        fun fx(px: Int) = screenW * (px / 1920f)
        if (cinematic) {
            // glcn: with the menu on top the page is shorter by the bar's band: the header and hero move up into the room
            // the clock no longer needs and the hero gives up the rest, so the posters' titles stay on screen.
            val short = (1080.mpx - maxHeight).coerceAtLeast(0.mpx)
            val lift = minOf(short, 56.mpx)
            val heroTop = 122.mpx - lift
            val heroH = if (panelShares != null) maxHeight * (cinematicDetailsPct / 100f) else 464.mpx - (short - lift)
            val toolTop = heroTop + heroH
            Box(Modifier.fillMaxSize().then(if (categoriesOpen) Modifier.graphicsLayer { alpha = 0.36f } else Modifier)) {
                tv.own.owntv.ui.components.ArtTint(titleInfo?.backdropUrl.takeIf { tv.own.owntv.features.home.CinemaTrailer.playing == null }, Modifier.matchParentSize())
                // glcn: the trailer only once the film's page is open — playing one for every film the cursor rested on
                // made browsing stutter (each start is a web page) and filled the box's memory.
                VodCinematicBackdrop(titleInfo?.backdropUrl, series = false, Modifier.align(Alignment.TopEnd), trailer = selectedMeta?.trailerKey.takeIf { metadataMode.enrich && inPlaceTitle }, trailerTitle = selectedMovie?.name, focusKey = selectedMovie?.id)
                VodHeader(
                    section = stringResource(R.string.common_nav_movies), category = headerLabel, count = vodCount(false, count).takeUnless { sealed },
                    showChevron = true, modifier = Modifier.padding(start = fx(84), top = 52.mpx - lift * 0.7f).width(fx(900)).graphicsLayer { alpha = listAlpha },
                )
                titleInfo?.let { VodHero(it, Modifier.padding(start = fx(84), top = heroTop).width(fx(1000)).height(heroH).graphicsLayer { alpha = listAlpha }) }
                // glcn: the film's page, here over the same picture and trailer (the rest above has faded out).
                if (inPlaceTitle) titleMovie?.let { titlePage(it, true) }
                Column(Modifier.padding(top = toolTop).fillMaxSize().graphicsLayer { alpha = listAlpha }.then(paneModifier)) {
                    Row(
                        Modifier.padding(start = fx(68), end = fx(64)).fillMaxWidth()
                            // ▼ from the toolbar returns to the title the hero shows, not the poster below the tool.
                            .onPreviewKeyEvent { e -> e.type == KeyEventType.KeyDown && e.key == Key.DirectionDown && focusCurrentTitle() }
                            .onFocusChanged { toolbarHasFocus = it.hasFocus }
                            .focusGroup(),
                        horizontalArrangement = Arrangement.spacedBy(10.mpx),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StageSearchField(
                            query = searchQuery, onQueryChange = vm::setSearchQuery,
                            placeholder = stringResource(R.string.content_search_in, headerLabel),
                            modifier = Modifier.width(440.mpx).focusRequester(listSearchFocus).then(searchLeft),
                            onEditingChange = { searchEditing = it },
                        )
                        VodSortTool(sortMode, selectedKey.hasFixedOrder, Modifier.focusRequester(sortFocus)) { sortOpen = true }
                        StageTool(text = stringResource(R.string.content_category_browser_title), icon = OwnTVIcon.LIST, onClick = { categoriesOpen = true })
                        Spacer(Modifier.weight(1f))
                        StageKeyHints(listOf(playHint, optionsHint), overArt = true)
                    }
                    if (movies.itemCount == 0) {
                        tv.own.owntv.features.categorylock.CategoryEmptyState(emptyText, sealed, onEnterPin, firstItemFocus, Modifier.padding(start = fx(84), top = 60.mpx), onNavigateLeft = { openCategories() })
                    } else {
                        // The 196 × 294 posters, 26 apart, as many across as fit; the grid grows downwards
                        // (a grid, not a single row). Glow room on every side.
                        val glowRoom = 24.mpx
                        val rowW = screenW - fx(84) - fx(64)
                        val columns = ((rowW + 26.mpx) / 222.mpx).toInt().coerceAtLeast(1)
                        // A fixed gap under the toolbar that scrolling posters never enter; the grid's own
                        // top padding is only the room the focused poster's lift and ring need.
                        Spacer(Modifier.height(24.mpx))
                        val glide = remember(effectiveGridState) { tv.own.owntv.glcn.GlideScroller(effectiveGridState, glideScope) }
                        if (runway) {
                            Spacer(Modifier.height(10.mpx))
                            // glcn: Keep watching stays in view until the posters take the focus: it is where ▼ from the menu lands.
                            tv.own.owntv.glcn.RunwayPageFollow(runwayScroll, showStrip && !onPosters)
                            Column(Modifier.weight(1f).fillMaxWidth().runwayPage(runwayScroll)) {
                            if (showStrip) continueStrip(fx(84), fx(64))
                            tv.own.owntv.glcn.PosterRunway(
                                count = movies.itemCount,
                                focusedAt = runwayAt.coerceIn(0, (movies.itemCount - 1).coerceAtLeast(0)),
                                narrow = 196.mpx, wide = 520.mpx, gap = 26.mpx,
                                modifier = Modifier.padding(start = fx(84), end = fx(64)).fillMaxWidth().padding(top = 18.mpx, bottom = 48.mpx), // glcn: the open poster grows and its title sits under it — room above the screen edge
                                onWindow = { runwayWindow = it },
                            ) { index, wideness ->
                                val movie = movies[index]
                                if (movie == null) Spacer(Modifier.fillMaxWidth().height(294.mpx)) else {
                                    val prog = movieProgress[movie.id]
                                    val done = prog?.let { vm.isMovieCompleted(it) } == true
                                    StagePoster(
                                        title = movie.name,
                                        badges = androidx.compose.runtime.remember(movie.name, movie.qualityRank, movie.advertisedCapabilities) { tv.own.owntv.features.shell.components.posterQualityBadges(movie.name, movie.qualityRank, movie.advertisedCapabilities) },
                                        rating = movie.rating?.takeIf { it > 0 }?.let(::vodRating),
                                        width = 196.mpx, height = 294.mpx, fillWidth = true,
                                        progress = prog?.takeIf { it.durationMs > 0 }?.let { it.positionMs.toFloat() / it.durationMs },
                                        watched = done,
                                        fresh = tv.own.owntv.ui.stage.isFreshlyAdded(movie.addedAt),
                                        onClick = { startMovie(movie) },
                                        onLongClick = { openMenu(movie, index) },
                                        modifier = Modifier
                                            .gridFocusTarget(
                                                itemId = movie.id, index = index,
                                                contextId = contextMovieId, contextFocus = contextFocus,
                                                selectedId = targetMovieId, selectedFocus = selFocus,
                                                firstItemFocus = firstItemFocus,
                                            )
                                            .onFocusChanged { if (it.isFocused) onPosters = true; if (it.isFocused && !wasInPlace[0]) { onMovieFocus(movie); runwayAt = index } }
                                            .onPreviewKeyEvent { e ->
                                                if (e.type == KeyEventType.KeyDown && e.key == Key.Menu) { openMenu(movie, index); true }
                                                else e.type == KeyEventType.KeyDown && e.key == Key.DirectionUp && index < columns && toStrip()
                                            },
                                    ) {
                                        VodPosterArt(posterOf(movie), OwnTVIcon.MOVIES)
                                        val wide = runwayBackdrops[movie.id]
                                        if (wide != null) coil3.compose.AsyncImage(
                                            model = wide, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = wideness() },
                                        )
                                    }
                                }
                            }
                            }
                        } else
                        CompositionLocalProvider(LocalBringIntoViewSpec provides tv.own.owntv.glcn.NoBringIntoViewSpec) {
                            tv.own.owntv.glcn.SlideFocusHost(Modifier.fillMaxWidth().weight(1f)) {
                                LazyVerticalGrid(
                                    state = effectiveGridState,
                                    columns = GridCells.Fixed(columns),
                                    horizontalArrangement = Arrangement.spacedBy(26.mpx),
                                    verticalArrangement = Arrangement.spacedBy(30.mpx),
                                    contentPadding = PaddingValues(start = fx(84), end = fx(64), top = 14.mpx, bottom = glowRoom),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    if (showStrip) item(key = STRIP_KEY, span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }, contentType = STRIP_KEY) {
                                        // The strip spans the row, bleeding to the grid's edges.
                                        Box(Modifier.layout { m, c ->
                                            val bleed = (fx(84) + fx(64)).roundToPx()
                                            val pl = m.measure(c.copy(minWidth = c.maxWidth + bleed, maxWidth = c.maxWidth + bleed))
                                            layout(c.maxWidth, pl.height) { pl.place(-fx(84).roundToPx(), 0) }
                                        }) { continueStrip(fx(84), fx(64)) }
                                    }
                                    shelves.forEachIndexed { k, shelf ->
                                        item(key = SHELF_KEY + shelf.kind.name, span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }, contentType = STRIP_KEY) {
                                            val upright = remember(shelf) { tv.own.owntv.glcn.VodShelves.upright(shelf.items) { it.backdropUrl } }
                                            val cards = shelf.items.map { m ->
                                                val prog = movieProgress[m.id]
                                                tv.own.owntv.glcn.StripCard(
                                                    key = m.id, title = m.name,
                                                    image = if (upright) posterOf(m) else m.backdropUrl ?: runwayBackdrops[m.id] ?: posterOf(m),
                                                    line = listOfNotNull(m.rating?.takeIf { it > 0 }?.let { SHELF_STAR + vodRating(it) }, (m.year ?: m.parsedYear)?.toString()).joinToString(SHELF_DOT).ifBlank { null },
                                                    progress = prog?.takeIf { it.durationMs > 0 }?.let { it.positionMs.toFloat() / it.durationMs },
                                                )
                                            }
                                            Box(Modifier.layout { m, c ->
                                                val bleed = (fx(84) + fx(64)).roundToPx()
                                                val pl = m.measure(c.copy(minWidth = c.maxWidth + bleed, maxWidth = c.maxWidth + bleed))
                                                layout(c.maxWidth, pl.height) { pl.place(-fx(84).roundToPx(), 0) }
                                            }) {
                                                tv.own.owntv.glcn.ContinueStrip(
                                                    cards, fx(84), fx(64),
                                                    onFocus = { i ->
                                                        shelfAt = k
                                                        shelf.items.getOrNull(i)?.let { vm.onMovieFocused(it) }
                                                        scope.launch { toShelfRow(k) }
                                                    },
                                                    onClick = { i -> shelf.items.getOrNull(i)?.let { startMovie(it) } },
                                                    onLongClick = { i -> shelf.items.getOrNull(i)?.let { shelfMenu = k; openMenu(it, -1) } },
                                                    modifier = Modifier.padding(bottom = 18.mpx),
                                                    focus = shelfFocus[k],
                                                    title = stringResource(shelf.kind.title),
                                                    upright = upright,
                                                )
                                            }
                                        }
                                    }
                                    items(count = movies.itemCount, key = movies.itemKey { it.id }, contentType = movies.itemContentType { "movie" }) { index ->
                                        // glcn: a poster still on its way shows its shape, shimmering, instead of a gap.
                                        val movie = movies[index] ?: run { tv.own.owntv.glcn.SkeletonPoster(); return@items }
                                        val prog = movieProgress[movie.id]
                                        val done = prog?.let { vm.isMovieCompleted(it) } == true
                                        StagePoster(
                                            title = movie.name,
                                            badges = androidx.compose.runtime.remember(movie.name, movie.qualityRank, movie.advertisedCapabilities) { tv.own.owntv.features.shell.components.posterQualityBadges(movie.name, movie.qualityRank, movie.advertisedCapabilities) },
                                            rating = movie.rating?.takeIf { it > 0 }?.let(::vodRating),
                                            width = 196.mpx, height = 294.mpx,
                                            progress = prog?.takeIf { it.durationMs > 0 }?.let { it.positionMs.toFloat() / it.durationMs },
                                            watched = done,
                                        fresh = tv.own.owntv.ui.stage.isFreshlyAdded(movie.addedAt),
                                            onClick = { startMovie(movie) },
                                            onLongClick = { openMenu(movie, index) },
                                            modifier = Modifier
                                                .gridFocusTarget(
                                                    itemId = movie.id, index = index,
                                                    contextId = contextMovieId, contextFocus = contextFocus,
                                                    selectedId = targetMovieId, selectedFocus = selFocus,
                                                    firstItemFocus = firstItemFocus,
                                                )
                                                .onFocusChanged { if (it.isFocused && shelves.isNotEmpty()) shelfAt = -1; if (it.isFocused && !wasInPlace[0]) { onMovieFocus(movie); glide.focused(index + stripOffset) } }
                                                .onPreviewKeyEvent { e ->
                                                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                                    when (e.key) {
                                                        Key.Menu -> { openMenu(movie, index); true }
                                                        Key.DirectionUp -> index < columns && toStrip()
                                                        // ◀ from the first column goes to the menu; categories open from their button or a shortcut.
                                                        else -> false
                                                    }
                                                },
                                        ) { VodPosterArt(posterOf(movie), OwnTVIcon.MOVIES) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Separate panels: the category column, the titles, the details card.
            val locked = lockedKey != null
            val margin = if (locked) 0.dp else fx(64)
            val rightEdge = if (locked) screenW else fx(1880)
            val gapCol = if (locked) 0.dp else fx(26)
            val gapCard = fx(30)
            val cardShown = panelShares?.preview != 0
            val p = panelShares?.let { computePanelWidths(it, rightEdge - margin, gapCol + if (cardShown) gapCard else 0.dp) }
            val colW = if (locked) 0.dp else p?.category ?: fx(350)
            val cardW = if (!cardShown) 0.dp else p?.preview ?: fx(550)
            val listX = margin + colW + gapCol
            val listW = if (cardShown) (rightEdge - cardW - gapCard - listX) else rightEdge - listX
            val top = if (locked) 0.mpx else 128.mpx
            if (!locked) {
                VodHeader(
                    section = stringResource(R.string.common_nav_movies), category = headerLabel, count = vodCount(false, count).takeUnless { sealed },
                    showChevron = false, modifier = Modifier.padding(start = fx(84), top = 52.mpx).width(fx(860)),
                )
                LiveCategories(
                    searchQuery = vm.categoryQuery.collectAsStateWithLifecycle().value,
                    onSearchQueryChange = vm::setCategoryQuery,
                    entries = categoryEntries,
                    selectedIndex = selectedIndex,
                    groupsHeading = groupsHeading,
                    sectionOf = vodSectionOf, sectionTitles = vodSectionTitles,
                    sheet = false,
                    listState = catListState,
                    onSelect = onCategorySelect,
                    onLongSelect = onCategoryLongSelect,
                    onNavigateRight = { focusTitles() },
                    focusRequester = railFocus,
                    focusRowIndex = railFocusRow,
                    onRowFocused = { railFocusRow = null },
                    onRowFocus = { catFocusIndex = it },
                    modifier = categoriesModifier
                        .padding(start = margin, top = top, bottom = 24.mpx)
                        .width(colW)
                        .fillMaxHeight(),
                )
            }
            Column(Modifier.padding(start = listX, top = top).width(listW).fillMaxHeight().then(paneModifier)) {
                Row(
                    Modifier.fillMaxWidth().onFocusChanged { toolbarHasFocus = it.hasFocus }.focusGroup(),
                    horizontalArrangement = Arrangement.spacedBy(10.mpx),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StageSearchField(
                        query = searchQuery, onQueryChange = vm::setSearchQuery,
                        placeholder = stringResource(R.string.content_search_in, headerLabel),
                        modifier = Modifier.weight(1f).focusRequester(listSearchFocus).then(searchLeft),
                        onEditingChange = { searchEditing = it },
                    )
                    if (selectedKey.hasFixedOrder) {
                        VodFixedSortTool(Modifier.focusRequester(sortFocus))
                    } else {
                        StageTool(text = null, icon = OwnTVIcon.SORT, value = vodSortLabel(sortMode), trailingIcon = OwnTVIcon.CHEVRON_DOWN, onClick = { sortOpen = true }, modifier = Modifier.focusRequester(sortFocus))
                    }
                    StageSegmented(
                        options = listOf(stringResource(R.string.settings_view_grid), stringResource(R.string.settings_view_list)),
                        selected = if (viewMode == SettingsRepository.VodViewMode.LIST) 1 else 0,
                        icons = listOf(OwnTVIcon.GRID, OwnTVIcon.LIST),
                        onSelect = { i -> if ((i == 1) != (viewMode == SettingsRepository.VodViewMode.LIST)) vm.toggleViewMode() },
                    )
                }
                // The lists clip what is drawn outside them, which cut the focused card's glow: they are
                // laid out [glowRoom] wider at each side and padded back by the same amount.
                val glowRoom = 24.mpx
                val glowWide = Modifier.layout { measurable, constraints ->
                    val extra = glowRoom.roundToPx()
                    val placeable = measurable.measure(constraints.copy(minWidth = constraints.minWidth + extra * 2, maxWidth = constraints.maxWidth + extra * 2))
                    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(-extra, 0) }
                }
                if (movies.itemCount == 0) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        tv.own.owntv.features.categorylock.CategoryEmptyState(emptyText, sealed, onEnterPin, firstItemFocus, horizontalAlignment = Alignment.CenterHorizontally, onNavigateLeft = { openCategories() }.takeIf { lockedKey == null })
                    }
                } else if (viewMode == SettingsRepository.VodViewMode.LIST) {
                    Spacer(Modifier.height(20.mpx))
                    CompositionLocalProvider(LocalBringIntoViewSpec provides edgeScrollSpec) {
                        LazyColumn(
                            state = effectiveListState,
                            verticalArrangement = Arrangement.spacedBy(6.mpx),
                            contentPadding = PaddingValues(start = glowRoom, end = glowRoom, bottom = 16.mpx),
                            modifier = Modifier.fillMaxWidth().weight(1f).then(glowWide),
                        ) {
                            if (showStrip) item(key = STRIP_KEY, contentType = STRIP_KEY) { continueStrip(0.mpx, 0.mpx) }
                            items(count = movies.itemCount, key = movies.itemKey { it.id }, contentType = movies.itemContentType { "movie" }) { index ->
                                val movie = movies[index] ?: return@items
                                val prog = movieProgress[movie.id]
                                val done = prog?.let { vm.isMovieCompleted(it) } == true
                                VodListRow(
                                    title = movie.name,
                                    line = vodLine(movie.year, movie.rating, movie.durationSecs),
                                    posterUrl = posterOf(movie),
                                    placeholder = OwnTVIcon.MOVIES,
                                    progress = if (done || prog == null || prog.durationMs <= 0) null else prog.positionMs.toFloat() / prog.durationMs,
                                    mark = playlistMarks[movie.sourceId],
                                    onClick = { startMovie(movie) },
                                    onLongClick = { openMenu(movie, index) },
                                    modifier = Modifier
                                        .gridFocusTarget(
                                            itemId = movie.id, index = index,
                                            contextId = contextMovieId, contextFocus = contextFocus,
                                            selectedId = targetMovieId, selectedFocus = selFocus,
                                            firstItemFocus = firstItemFocus,
                                        )
                                        .focusRequester(stepper.focus(index))
                                        .onFocusChanged { if (it.isFocused) onMovieFocus(movie) }
                                        .onPreviewKeyEvent { e ->
                                            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                            when (e.key) {
                                                Key.Menu -> { openMenu(movie, index); true }
                                                Key.DirectionLeft -> !locked && run { runCatching { railFocus.requestFocus() }; true }
                                                // Step by row number: a held key outran the paged list and stopped (playbook 2).
                                                Key.DirectionDown -> (stepper.target ?: index).let { from -> from + 1 < movies.itemCount && run { stepper.stepTo(from + 1); true } }
                                                Key.DirectionUp -> (stepper.target ?: index).let { from -> if (from > 0) { stepper.stepTo(from - 1); true } else toStrip() }
                                                else -> false
                                            }
                                        },
                                )
                            }
                        }
                    }
                } else {
                    // 156 × 234 posters 20 apart (5 across in an 860 panel); a wider panel gains columns.
                    val columns = ((listW + 20.mpx) / 176.mpx).toInt().coerceAtLeast(1)
                    val posterW = (listW - 20.mpx * (columns - 1)) / columns
                    // A fixed gap under the toolbar that scrolled posters never enter (as Cinematic).
                    Spacer(Modifier.height(20.mpx))
                    CompositionLocalProvider(LocalBringIntoViewSpec provides edgeScrollSpec) {
                        tv.own.owntv.glcn.SlideFocusHost(Modifier.fillMaxWidth().weight(1f).then(glowWide)) {
                            LazyVerticalGrid(
                                state = effectiveGridState,
                                columns = GridCells.Fixed(columns),
                                horizontalArrangement = Arrangement.spacedBy(20.mpx),
                                verticalArrangement = Arrangement.spacedBy(30.mpx),
                                contentPadding = PaddingValues(start = glowRoom, end = glowRoom, top = 12.mpx, bottom = 24.mpx),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                if (showStrip) item(key = STRIP_KEY, span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }, contentType = STRIP_KEY) {
                                    continueStrip(0.mpx, 0.mpx)
                                }
                                items(count = movies.itemCount, key = movies.itemKey { it.id }, contentType = movies.itemContentType { "movie" }) { index ->
                                    val movie = movies[index] ?: return@items
                                    val prog = movieProgress[movie.id]
                                    val done = prog?.let { vm.isMovieCompleted(it) } == true
                                    StagePoster(
                                        title = movie.name,
                                        badges = androidx.compose.runtime.remember(movie.name, movie.qualityRank, movie.advertisedCapabilities) { tv.own.owntv.features.shell.components.posterQualityBadges(movie.name, movie.qualityRank, movie.advertisedCapabilities) },
                                        rating = movie.rating?.takeIf { it > 0 }?.let(::vodRating),
                                        width = posterW, height = posterW * 1.5f,
                                        compact = true,
                                        progress = prog?.takeIf { it.durationMs > 0 }?.let { it.positionMs.toFloat() / it.durationMs },
                                        watched = done,
                                        fresh = tv.own.owntv.ui.stage.isFreshlyAdded(movie.addedAt),
                                        onClick = { startMovie(movie) },
                                        onLongClick = { openMenu(movie, index) },
                                        modifier = Modifier
                                            .gridFocusTarget(
                                                itemId = movie.id, index = index,
                                                contextId = contextMovieId, contextFocus = contextFocus,
                                                selectedId = targetMovieId, selectedFocus = selFocus,
                                                firstItemFocus = firstItemFocus,
                                            )
                                            .onFocusChanged { if (it.isFocused) onMovieFocus(movie) }
                                            .onPreviewKeyEvent { e ->
                                                if (e.type == KeyEventType.KeyDown && e.key == Key.Menu) { openMenu(movie, index); true }
                                                else e.type == KeyEventType.KeyDown && e.key == Key.DirectionUp && index < columns && toStrip()
                                            },
                                    ) { VodPosterArt(posterOf(movie), OwnTVIcon.MOVIES) }
                                }
                            }
                        }
                    }
                }
            }
            if (cardShown) {
                VodDetailsCard(
                    info = titleInfo,
                    hints = listOf(playHint, optionsHint),
                    series = false,
                    modifier = Modifier
                        .padding(start = rightEdge - cardW, top = if (locked) 0.mpx else 118.mpx, bottom = if (locked) 0.mpx else 32.mpx)
                        .width(cardW)
                        .fillMaxHeight(),
                )
            }
        }

        if (categoriesOpen) {
            LiveCategories(
                searchQuery = vm.categoryQuery.collectAsStateWithLifecycle().value,
                onSearchQueryChange = vm::setCategoryQuery,
                entries = categoryEntries,
                selectedIndex = selectedIndex,
                groupsHeading = groupsHeading,
                    sectionOf = vodSectionOf, sectionTitles = vodSectionTitles,
                sheet = true,
                listState = catListState,
                onSelect = onCategorySelect,
                onLongSelect = onCategoryLongSelect,
                onNavigateRight = { categoriesOpen = false; focusTitles() },
                focusRequester = railFocus,
                focusRowIndex = railFocusRow,
                onRowFocused = { railFocusRow = null },
                onRowFocus = { catFocusIndex = it },
                sheetHint = stringResource(R.string.common_nav_movies),
                modifier = categoriesModifier
                    .padding(start = fx(24), top = 24.mpx, bottom = 24.mpx)
                    .width(
                        // Panel widths › Categories sheet (Cinematic): its own % of the screen, as Live TV's Stage sheet.
                        if (panelShares != null && cinematic) screenW * (cinematicSheetPct / 100f) else fx(450),
                    )
                    .fillMaxHeight(),
            )
        }
    }

    if (sortOpen) {
        VodSortMenu(
            series = false, current = sortMode,
            x = if (cinematic) 470f else 880f, top = if (cinematic) 250.mpx else 186.mpx,
            onPick = vm::setSort,
            onDismiss = { sortOpen = false; runCatching { sortFocus.requestFocus() } },
        )
    }

    resumePrompt?.let { (m, pos) ->
        ResumeDialog(
            positionMs = pos,
            onResume = { resumePrompt = null; vm.play(m, pos); goFullscreen() },
            onStartOver = { resumePrompt = null; vm.play(m, 0); goFullscreen() },
            onDismiss = { resumePrompt = null },
        )
    }

    // Load the opened movie's downloaded subtitles so the menu can show "Delete subtitles".
    LaunchedEffect(contextMovie?.id) {
        contextMovieSubs = contextMovie?.let { runCatching { vm.downloadedSubtitles(it) }.getOrDefault(emptyList()) } ?: emptyList()
    }

    // Long-press (or the remote's Menu key) on a movie → ☰ Title options.
    contextMovie?.let { m ->
        val alreadyDownloaded = downloadStates[m.id] != null
        // Movie details only when enrichment is on AND a confident match resolved for THIS movie.
        val cacheForM = selectedMovieMeta?.takeIf { it.movieId == m.id }?.cache
        val watched = selectedProgress?.takeIf { selectedMovie?.id == m.id }?.let { vm.isMovieCompleted(it) } ?: false
        val trailerKey = if (metadataMode.enrich) cacheForM?.trailerKey else null
        val inHistory by androidx.compose.runtime.produceState(selectedKey == LiveKey.History, m.id) { value = vm.isInHistory(m) }
        val canMove = selectedKey is LiveKey.Folder || selectedKey is LiveKey.Custom || selectedKey == LiveKey.Favorites
        val fromStrip = stripMenuId == m.id
        val actions = buildList {
            // glcn: from a card of Keep watching — out of the strip for good ("seen" is further down, as on any film).
            if (fromStrip) add(MenuAction("strip_remove", stringResource(R.string.glcn_remove_from_continue), OwnTVIcon.EYE_OFF, destructive = true, group = VodGroupWatch) {
                vm.dismissFromStrip(context, m); contextMovie = null
            })
            // glcn: the trailer playing behind the page — its sound, for remotes without Play/Pause.
            if (tv.own.owntv.features.home.CinemaTrailer.playing != null) add(MenuAction(
                "trailer_sound",
                stringResource(if (tv.own.owntv.features.home.CinemaTrailer.sound) R.string.glcn_trailer_sound_off else R.string.glcn_trailer_sound_on),
                if (tv.own.owntv.features.home.CinemaTrailer.sound) OwnTVIcon.VOLUME_MUTE else OwnTVIcon.VOLUME_HIGH,
                group = 0,
            ) { tv.own.owntv.features.home.CinemaTrailer.sound = !tv.own.owntv.features.home.CinemaTrailer.sound; contextMovie = null })
            add(MenuAction("play_trailer", stringResource(R.string.content_play_trailer), OwnTVIcon.PLAY_CIRCLE, group = VodGroupWatch) {
                trailerKey?.let { contextMovie = null; trailerTitle = m.name; trailerVideoKey = it }
            })
            // One-off external playback, independent of the global "External player" toggle.
            add(MenuAction("play_external", stringResource(R.string.content_play_external_short), OwnTVIcon.EXTERNAL, group = VodGroupWatch) {
                contextMovie = null; vm.playExternal(m)
            })
            add(MenuAction("favourite", stringResource(if (favoriteIds.contains(m.id)) R.string.content_remove_favourite else R.string.content_add_favourite), OwnTVIcon.FAVORITE, group = VodGroupLibrary) {
                vm.toggleFavorite(m); contextMovie = null
            })
            add(MenuAction("mark_watched", stringResource(if (watched) R.string.content_mark_unwatched else R.string.content_mark_watched), OwnTVIcon.CHECK, group = VodGroupLibrary) {
                if (watched) vm.markMovieUnwatched(m) else vm.markMovieWatched(m)
                contextMovie = null
            })
            add(MenuAction("download", stringResource(R.string.content_download), OwnTVIcon.DOWNLOADS, group = VodGroupLibrary) {
                contextMovie = null
                // Idempotent: don't re-queue an existing download — nudge to the Downloads menu.
                if (alreadyDownloaded) toast.show(alreadyDownloadedMessage) else vm.download(m)
            })
            add(MenuAction("remove_history", stringResource(R.string.content_remove_history), OwnTVIcon.HISTORY, destructive = true, group = VodGroupLibrary) {
                vm.removeFromHistory(m.id); contextMovie = null
            })
            if (canMove) {
                add(MenuAction("move", stringResource(R.string.content_move), OwnTVIcon.MOVE, group = VodGroupOrganise) {
                    contextMovie = null; vm.enterMoveMode(m, selectedKey)
                })
                // "Move to category…": send this movie into a user's combined category.
                add(MenuAction("move_to_category", stringResource(R.string.content_move_to_category), OwnTVIcon.FOLDER, group = VodGroupOrganise) {
                    moveOriginKey = when (val k = selectedKey) {
                        is LiveKey.Folder -> vm.folderKey(k.id)
                        is LiveKey.Custom -> k.id
                        LiveKey.Favorites -> ContentOrderEntity.FAV_CONTEXT
                        else -> null
                    }
                    moveOriginName = railItems.firstOrNull { it.key == selectedKey }?.title
                    moveItem = m
                    contextMovie = null
                })
            }
            add(MenuAction("hide", stringResource(R.string.common_hide), OwnTVIcon.EYE_OFF, destructive = true, group = VodGroupOrganise) { vm.hideMovie(m); contextMovie = null })
            add(MenuAction("tmdb_details", stringResource(R.string.content_movie_details), OwnTVIcon.INFO, group = VodGroupDetails) {
                if (cacheForM != null) { contextMovie = null; detailsMovie = m }
            })
            // Update details and Set TMDB name: only while enrichment is on.
            if (metadataMode.enrich) {
                add(MenuAction("refetch_tmdb", stringResource(R.string.content_refetch_tmdb), OwnTVIcon.REFRESH, group = VodGroupDetails) {
                    contextMovie = null
                    toast.show(refetchingTmdbMessage)
                    vm.refetchMovieMeta(m)
                })
                add(MenuAction("set_tmdb_name", stringResource(R.string.content_set_tmdb_name), OwnTVIcon.PENCIL, group = VodGroupDetails) {
                    contextMovie = null; setTmdbNameMovie = m
                })
            }
            add(MenuAction(tv.own.owntv.core.menu.CHECK_THEINTRODB_ACTION, stringResource(R.string.content_check_theintrodb), OwnTVIcon.SKIP_NEXT, group = VodGroupDetails) {
                contextMovie = null; tv.own.owntv.features.settings.TheIntroDbCheckRequests.movie(m)
            })
            add(MenuAction("delete_subtitles", stringResource(R.string.content_delete_subtitles), OwnTVIcon.SUBTITLE, destructive = true, group = VodGroupDetails) {
                if (contextMovieSubs.isNotEmpty()) showDeleteSubs = true
            })
        }
        VodOptionsMenu(
            title = m.name,
            subtitle = listOfNotNull(
                m.year?.toString(),
                m.categoryId?.let { id -> categoryEntries.firstOrNull { it.item.key == LiveKey.Folder(id) }?.label },
            ).joinToString(" · ").ifBlank { null },
            posterUrl = posterOf(m),
            x = if (cinematic) 1300f else 1320f,
            menu = ContentMenu.MOVIE,
            actions = actions,
            disabled = setOfNotNull(
                "play_trailer".takeIf { trailerKey == null },
                "remove_history".takeIf { !inHistory },
                "tmdb_details".takeIf { !(metadataMode.enrich && cacheForM != null) },
                "delete_subtitles".takeIf { contextMovieSubs.isEmpty() },
            ),
            firstFocusKey = if (fromStrip) "strip_remove" else if (tv.own.owntv.features.home.CinemaTrailer.playing != null) "trailer_sound" else "favourite",
            onDismiss = { contextMovie = null },
        )
    }

    // Move to… a combined category, incl. the "＋ New category…" name prompt.
    val moveTargets by vm.moveTargets.collectAsStateWithLifecycle()
    if (creatingCategory) {
        TextInputDialog(
            title = stringResource(R.string.settings_customize_new_category_title),
            hint = stringResource(R.string.settings_customize_new_category_description),
            confirmLabel = stringResource(R.string.common_create),
            allowBlank = false,
            onConfirm = { vm.createCustomCategory(it); creatingCategory = false },
            onDismiss = { creatingCategory = false },
        )
    } else {
        moveItem?.let { m ->
            val originKey = moveOriginKey
            if (originKey != null) {
                MoveToCategoryDialog(
                    moveTargets = moveTargets.filterNot { it.id == originKey },
                    originName = moveOriginName ?: stringResource(R.string.settings_customize_this_category),
                    onNewCategory = { creatingCategory = true },
                    onMove = { targetId, keepInOrigin ->
                        vm.moveToCategory(CustomizeKeys.movie(m), m.id, originKey, targetId, keepInOrigin)
                        moveItem = null
                    },
                    onDismiss = { moveItem = null },
                )
            }
        }
    }

    // Per-item "Delete subtitles" popup — individual deletion; closes when none remain.
    if (showDeleteSubs) {
        val m = contextMovie
        if (m == null || contextMovieSubs.isEmpty()) {
            showDeleteSubs = false
        } else {
            tv.own.owntv.features.subtitles.SubtitleDeletePopup(
                contentTitle = m.name,
                items = contextMovieSubs,
                onDelete = { sub ->
                    vm.deleteSubtitle(sub.cacheId)
                    contextMovieSubs = contextMovieSubs.filterNot { it.cacheId == sub.cacheId }
                    // Last one deleted → close the popup AND the context menu so focus returns to the
                    // movie tile (the menu's Delete action is gone anyway).
                    if (contextMovieSubs.isEmpty()) { showDeleteSubs = false; contextMovie = null }
                },
                onDismiss = { showDeleteSubs = false },
            )
        }
    }

    // When the TMDB Details window closes, return focus to the movie it was opened from (the window
    // trapped focus, so without this it would fall to the sidebar).
    LaunchedEffect(detailsMovie) {
        if (detailsMovie == null && contextMovieId != null) {
            withFrameNanos { }
            runCatching { contextFocus.requestFocus() }
        }
    }

    titleMovie?.let { m -> if (!inPlaceTitle) titlePage(m, false) }

    // Windowed TMDB details popup — read-only, Back exits.
    detailsMovie?.let { m ->
        val cache = selectedMovieMeta?.takeIf { it.movieId == m.id }?.cache
        val related by androidx.compose.runtime.produceState(emptyList<tv.own.owntv.features.shell.components.RelatedUi>(), m.id) {
            value = runCatching { vm.relatedTo(m) }.getOrDefault(emptyList())
        }
        MediaDetailsScreen(
            details = buildMovieDetails(m, cache, metadataMode.tmdbWins || m.id in overridden).copy(related = related),
            onExit = { detailsMovie = null },
        )
    }

    // "Set TMDB name" override dialog. Prefill once per target (saved override, else cleaned title).
    LaunchedEffect(setTmdbNameMovie) {
        if (setTmdbNameMovie == null && contextMovieId != null) {
            withFrameNanos { }
            runCatching { contextFocus.requestFocus() }
        }
    }
    setTmdbNameMovie?.let { m ->
        var prefill by remember(m.id) { mutableStateOf<MovieViewModel.TmdbNamePrefill?>(null) }
        LaunchedEffect(m.id) { prefill = vm.movieTmdbNamePrefill(m) }
        prefill?.let { p ->
            SetTmdbNameDialog(
                initialTitle = p.title,
                initialYear = p.year,
                hasOverride = p.hasOverride,
                initialTmdbId = p.tmdbId,
                onSave = { title, year, tmdbId ->
                    setTmdbNameMovie = null
                    vm.setMovieTmdbName(m, title, year, tmdbId)
                    toast.show(researchingTmdbMessage)
                },
                onClear = {
                    setTmdbNameMovie = null
                    vm.clearMovieTmdbName(m)
                    toast.show(researchingTmdbMessage)
                },
                onDismiss = { setTmdbNameMovie = null },
            )
        }
    }

    // In-app trailer player — fullscreen over everything; Back/Exit closes and refocuses the movie.
    LaunchedEffect(trailerVideoKey) {
        if (trailerVideoKey == null && contextMovieId != null) {
            withFrameNanos { }
            runCatching { contextFocus.requestFocus() }
        }
    }
    trailerVideoKey?.let { key ->
        TrailerPlayerScreen(videoKey = key, title = trailerTitle, onExit = { trailerVideoKey = null })
    }

    // Move mode overlay.
    moveState?.let { ms ->
        MoveOrderOverlay(
            title = stringResource(R.string.content_reorder_movie),
            itemNames = ms.items.map { it.name },
            activeIndex = ms.activeIndex,
            onMove = vm::move,
            onCommit = vm::commitMove,
            onCancel = vm::cancelMove,
        )
    }

    // Category Move mode overlay — intercepts D-pad Up/Down/OK/Back while reordering.
    categoryMoveState?.let { ms ->
        MoveOrderOverlay(
            title = stringResource(R.string.content_move),
            itemNames = ms.items,
            activeIndex = ms.activeIndex,
            onMove = vm::moveCategory,
            onCommit = vm::commitCategoryMove,
            onCancel = vm::cancelCategoryMove,
        )
    }

    // Gone in the same frame the move list opens, so two popups never hold focus at once.
    LaunchedEffect(categoryMoveState != null) { if (categoryMoveState != null) contextCategory = null }
    contextCategory?.takeIf { categoryMoveState == null }?.let { item ->
        RailCategoryMenu(
            item, item.displayLabel(R.string.content_category_all_movies), vm::categoryRestorePlan,
            onHide = vm::hideCategory, onMove = vm::enterCategoryMoveMode, onRestore = vm::restoreCategory,
            onToggleLock = { lockVm.toggleLock(tv.own.owntv.core.model.MediaType.MOVIE, it) },
            onSealedAction = { key, action -> lockVm.open(tv.own.owntv.core.model.MediaType.MOVIE, key, action) },
            onClose = { contextCategory = null },
        )
    }
    tv.own.owntv.features.categorylock.CategoryLockPrompts(
        tv.own.owntv.core.model.MediaType.MOVIE,
        onAction = { key, action -> action.run(key, vm::hideCategory, vm::enterCategoryMoveMode, vm::restoreCategory) },
    ) { key, opened ->
        if (listPin.takeClose(opened)) Unit
        else if (opened && categoriesOpen) { categoriesOpen = false; focusTitles(); listPin.openedFromCategories() }
        else railFocusRow = railItems.indexOfFirst { it.key == key }.takeIf { it >= 0 }
    }

    // Restore focus to the rail when the context menu or category move mode closes.
    // Land on the row the menu was opened from; fall back to the column if that row is gone (Hide).
    fun restoreToContextCategory() {
        val row = contextCategoryKey?.let { k -> railItems.indexOfFirst { it.key == k } }?.takeIf { it >= 0 }
        contextCategoryKey = null
        if (row != null) railFocusRow = row else runCatching { railFocus.requestFocus() }
    }
    var catMenuWasOpen by remember { mutableStateOf(false) }
    var categoryMoveWasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(contextCategory, categoryMoveState) {
        if (contextCategory != null) catMenuWasOpen = true
        if (categoryMoveState != null) categoryMoveWasOpen = true

        if (contextCategory == null && catMenuWasOpen && categoryMoveState == null) {
            catMenuWasOpen = false
            if (!categoryMoveWasOpen) {
                kotlinx.coroutines.delay(60)
                restoreToContextCategory()
            }
        }
        if (categoryMoveState == null && categoryMoveWasOpen) {
            categoryMoveWasOpen = false
            kotlinx.coroutines.delay(60)
            restoreToContextCategory()
        }
    }

    InAppToast(toast)
}

@Composable
private fun metaLine(movie: MovieEntity, meta: tv.own.owntv.core.database.entity.MetadataCacheEntity? = null, tmdbWins: Boolean = false): String {
    val parts = mutableListOf<String>()
    // Precedence flips with the source mode.
    val year = if (tmdbWins) meta?.year ?: movie.year else movie.year ?: meta?.year
    val rating = if (tmdbWins) meta?.rating?.takeIf { it > 0 } ?: movie.rating?.takeIf { it > 0 }
        else movie.rating?.takeIf { it > 0 } ?: meta?.rating?.takeIf { it > 0 }
    year?.let { parts.add(localizedInteger(it, grouping = false)) }
    rating?.let { parts.add(stringResource(R.string.content_rating, it)) }
    movie.durationSecs?.takeIf { it > 0 }?.let { secs ->
        val h = secs / 3600
        val m = (secs % 3600) / 60
        parts.add(if (h > 0) stringResource(R.string.content_duration_hours, h, m) else stringResource(R.string.content_duration_minutes, m))
    }
    return parts.joinToString(stringResource(R.string.content_metadata_separator))
}

/** Build the fullscreen TMDB-details payload for a movie, applying the source mode's merge precedence. */
@Composable
private fun buildMovieDetails(
    movie: MovieEntity,
    meta: tv.own.owntv.core.database.entity.MetadataCacheEntity?,
    tmdbWins: Boolean,
): tv.own.owntv.features.shell.components.MediaDetailsUi {
    val providerPoster = movie.posterUrl?.takeIf { it.isNotBlank() }
    val tmdbPoster = tv.own.owntv.core.metadata.MetadataImages.poster(meta?.posterPath)
    val poster = if (tmdbWins) tmdbPoster ?: providerPoster else providerPoster ?: tmdbPoster
    // Backdrop is TMDB-only (providers don't carry one); fall back to the provider's if it exists.
    val backdrop = tv.own.owntv.core.metadata.MetadataImages.backdrop(meta?.backdropPath)
        ?: movie.backdropUrl?.takeIf { it.isNotBlank() }
    val plot = if (tmdbWins) meta?.overview ?: movie.plot else movie.plot?.takeIf { it.isNotBlank() } ?: meta?.overview
    return tv.own.owntv.features.shell.components.MediaDetailsUi(
        title = movie.name,
        backdropUrl = backdrop,
        logoUrl = tv.own.owntv.core.metadata.MetadataImages.logo(meta?.logoPath),
        trailerKey = meta?.trailerKey,
        posterUrl = poster,
        metaLine = metaLine(movie, meta, tmdbWins),
        genres = jsonList(meta?.genresJson),
        plot = plot,
        cast = tv.own.owntv.core.metadata.MetadataCast.parse(meta?.castJson),
        crew = tv.own.owntv.core.metadata.MetadataCast.crew(meta?.castJson),
    )
}

/** Parse a stored JSON array of strings (genres/cast) back to a list; empty on null/blank/bad JSON. */
private fun jsonList(json: String?): List<String> {
    if (json.isNullOrBlank()) return emptyList()
    return runCatching {
        val arr = org.json.JSONArray(json)
        (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
    }.getOrDefault(emptyList())
}

/**
 * What the hero and the details card show for [movie], with the source mode's precedence: provider first,
 * TMDB filling the gaps — flipped when the source mode is TMDB-only. Genres, cast and title art are TMDB's.
 */
internal fun movieTitleInfo(
    movie: MovieEntity,
    meta: tv.own.owntv.core.database.entity.MetadataCacheEntity?,
    tmdbWins: Boolean,
): VodTitleInfo {
    val providerPlot = movie.plot?.takeIf { it.isNotBlank() }
    val providerPoster = movie.posterUrl?.takeIf { it.isNotBlank() }
    val tmdbPoster = tv.own.owntv.core.metadata.MetadataImages.poster(meta?.posterPath)
    return VodTitleInfo(
        title = movie.name,
        logoUrl = tv.own.owntv.core.metadata.MetadataImages.logo(meta?.logoPath),
        // glcn: one picture per title, chosen the same way every time: the playlist's own wide picture when it has one
        // (it is there at once, so the hero never swaps it when TMDB answers a moment later), TMDB's only when the
        // playlist has none — or first, when TMDB is set to win.
        backdropUrl = (if (tmdbWins) tv.own.owntv.core.metadata.MetadataImages.backdrop(meta?.backdropPath, size = "w1280") ?: movie.backdropUrl?.takeIf { it.isNotBlank() }
            else movie.backdropUrl?.takeIf { it.isNotBlank() } ?: tv.own.owntv.core.metadata.MetadataImages.backdrop(meta?.backdropPath, size = "w1280"))
            // glcn: no wide picture (yet) — the cover itself fills the hero, so the space is never empty.
            ?: providerPoster ?: tmdbPoster,
        posterUrl = if (tmdbWins) tmdbPoster ?: providerPoster else providerPoster ?: tmdbPoster,
        year = if (tmdbWins) meta?.year ?: movie.year else movie.year ?: meta?.year,
        genres = jsonList(meta?.genresJson),
        runtimeSecs = movie.durationSecs?.takeIf { it > 0 },
        rating = if (tmdbWins) meta?.rating?.takeIf { it > 0 } ?: movie.rating?.takeIf { it > 0 }
            else movie.rating?.takeIf { it > 0 } ?: meta?.rating?.takeIf { it > 0 },
        tags = tv.own.owntv.core.catalog.ProviderCatalogMetadataParser.badges(movie.name).ifEmpty { cinematicQualityBadges(movie.qualityRank, movie.advertisedCapabilities) },
        plot = if (tmdbWins) meta?.overview ?: providerPlot else providerPlot ?: meta?.overview,
        cast = tv.own.owntv.core.metadata.MetadataCast.parse(meta?.castJson),
        crew = tv.own.owntv.core.metadata.MetadataCast.crew(meta?.castJson),
        tmdbId = meta?.tmdbId,
    )
}

/** glcn: the Keep watching strip's key in the lists (never a film id). */
private const val STRIP_KEY = "glcn_strip"
private const val SHELF_KEY = "glcn_shelf_"
private const val SHELF_STAR = "★ "
private const val SHELF_DOT = " · "
private const val SHELF_TOP_REACH = 12

/** glcn: frames the strip is asked for the focus after its menu closes (about half a second). */
private const val STRIP_FOCUS_TRIES = 30
