package tv.own.owntv.features.shell.components

import tv.own.owntv.ui.stage.StageFocus
import tv.own.owntv.ui.stage.drawStageFocus
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import tv.own.owntv.glcn.groupGlyph
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tv.own.owntv.R
import tv.own.owntv.core.database.entity.ChannelEntity
import tv.own.owntv.core.database.entity.EpgProgrammeEntity
import tv.own.owntv.core.epg.displayLogoUrl
import tv.own.owntv.core.live.LiveKey
import tv.own.owntv.core.live.ProviderTags
import tv.own.owntv.features.live.LiveRailItem
import tv.own.owntv.features.live.liveCategoryEntries
import tv.own.owntv.ui.components.ChannelLogoTile
import tv.own.owntv.ui.components.OwnTVIcon
import tv.own.owntv.ui.stage.StageKeyHints
import tv.own.owntv.ui.stage.stageGlass
import tv.own.owntv.ui.stage.shownColor
import tv.own.owntv.ui.theme.StageColors
import tv.own.owntv.ui.theme.StageRadii
import tv.own.owntv.ui.theme.gradientWash
import tv.own.owntv.ui.theme.mpx
import tv.own.owntv.ui.theme.stageAccent
import tv.own.owntv.ui.theme.stageText

/**
 * glcn: the zap deck — ◀ over the playing channel, as TiviMate does it but in the app's own look. One sheet of
 * glass slides in from the left over the dimmed video: the groups in a narrow column (the playlists as chips
 * above them when there are several), the channels of a group with their logo, number, programme on air and how
 * far through it is, and on the right the focused channel's programme picture with what follows it — or its
 * schedule (▶ switches, remembered).
 *
 * It opens on the playing channel. One cursor glides between rows and the lists glide under it, the same in
 * every column; keys are handled by the deck itself, so nothing jumps while a list loads. ◀ goes to the groups
 * (moving there shows each group's channels a moment later), ▶ or OK comes back to the channels, ▲ from the first
 * group reaches the playlists, OK on a channel tunes it, Back closes. CH± pages.
 */
@Composable
fun ZapDeck(
    railItems: List<LiveRailItem>,
    railCounts: Map<LiveKey, Int>,
    /** The list the player zaps in, and its key (the group it came from). */
    channels: List<ChannelEntity>,
    currentKey: LiveKey?,
    /** True when [channels] really is [currentKey]'s list; false when the player came from elsewhere (a Home row). */
    listIsGroup: Boolean,
    currentId: Long?,
    showNumbers: Boolean,
    /** 0 = programme picture, 1 = schedule. */
    detail: Int,
    onCycleDetail: (() -> Unit)?,
    peekChannels: suspend (LiveKey) -> List<ChannelEntity>,
    loadNowMany: suspend (List<ChannelEntity>) -> Map<Long, EpgProgrammeEntity>,
    loadNow: suspend (ChannelEntity) -> Pair<EpgProgrammeEntity?, EpgProgrammeEntity?>,
    loadSchedule: suspend (ChannelEntity) -> List<EpgProgrammeEntity>,
    /** Makes [key] the list the player zaps in (a channel tuned from another group). */
    onArmCategory: (LiveKey) -> Unit,
    onTune: (ChannelEntity) -> Unit,
    /** glcn: OK held on a group hides it (undone in Settings › Customize); null = not offered. */
    onHideCategory: ((LiveKey) -> Unit)? = null,
    /**
     * glcn: channels of every active playlist whose name holds the text — the quick search (the magnifier beside
     * the list's name, ▲ from the first channel). Null = not offered.
     */
    searchChannels: (suspend (String) -> List<ChannelEntity>)? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (entries, _) = liveCategoryEntries(railItems, railCounts)
    val playlists = tv.own.owntv.features.live.LocalCategoryPlaylists.current?.takeIf { it.playlists.size > 1 }
    val allText = stringResource(R.string.content_all_playlists_short)
    val chips = remember(playlists?.playlists, allText) {
        playlists?.let { listOf(-1L to allText) + it.playlists.map { p -> p.id to p.name } }.orEmpty()
    }
    val activeChip = playlists?.activeId?.takeIf { it > 0L } ?: -1L
    // glcn: each playlist's coloured tag (its place in the profile picks the colour), for the categories and the heading.
    val marks = remember(playlists?.playlists) {
        playlists?.playlists?.withIndex()?.associate { (i, s) -> s.id to tv.own.owntv.ui.stage.PlaylistMark.forSource(s.id, s.name, i) }.orEmpty()
    }

    // 0 = groups, 1 = channels, -1 = the playlist chips, 2 = the focused channel's coming programmes.
    var column by remember { mutableIntStateOf(1) }
    // glcn: the coming programme picked in the schedule (column 2), and how many there are.
    var schedIdx by remember { mutableIntStateOf(0) }
    var schedCount by remember { mutableIntStateOf(0) }
    // glcn: the first programme of "Up next" (1 when the schedule starts with the one on air, else 0).
    var schedFirst by remember { mutableIntStateOf(1) }
    // glcn: the programme picked in "Up next" (its picture becomes the card's).
    var pickedProgramme by remember { mutableStateOf<EpgProgrammeEntity?>(null) }
    var groupIdx by remember { mutableIntStateOf(entries.indexOfFirst { it.item.key == currentKey }.coerceAtLeast(0)) }
    var chipIdx by remember { mutableIntStateOf(chips.indexOfFirst { it.first == activeChip }.coerceAtLeast(0)) }
    // The group whose channels are shown: the zap list itself when it is that group's, else the group read whole.
    // A channel opened from a Home row zaps in that row (twenty recent channels), not in its group, so the
    // group is read here rather than labelling those twenty with the group's name.
    fun usesZap(key: LiveKey?) = listIsGroup && key == currentKey
    var shownKey by remember { mutableStateOf(currentKey) }
    var loaded by remember { mutableStateOf<List<ChannelEntity>>(emptyList()) }
    var loadedFor by remember { mutableStateOf<Pair<LiveKey?, Long>?>(null) }
    // glcn: the quick search — its text, whether the field has the keyboard, and what it found (null = not searching).
    var searchText by remember { mutableStateOf(NO_SEARCH) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchList by remember { mutableStateOf<List<ChannelEntity>?>(null) }
    val list = searchList ?: if (usesZap(shownKey)) channels else loaded
    var chIdx by remember { mutableIntStateOf(if (listIsGroup) channels.indexOfFirst { it.id == currentId }.coerceAtLeast(0) else 0) }
    // glcn: a channel number typed on the remote — the cursor jumps to it as the digits come, and the number shows a moment.
    var typed by remember { mutableStateOf("") }
    var listVersion by remember { mutableIntStateOf(0) }
    var nowMap by remember { mutableStateOf<Map<Long, EpgProgrammeEntity>>(emptyMap()) }

    LaunchedEffect(Unit) {
        val key = currentKey ?: return@LaunchedEffect
        if (usesZap(key)) return@LaunchedEffect
        loaded = runCatching { peekChannels(key) }.getOrDefault(emptyList())
        loadedFor = key to activeChip
        chIdx = loaded.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        listVersion++
    }
    // Resting on a group shows its channels (read again when the playlist changes).
    LaunchedEffect(groupIdx, column, entries.size, activeChip) {
        if (column != 0) return@LaunchedEffect
        val key = entries.getOrNull(groupIdx)?.item?.key ?: return@LaunchedEffect
        if (usesZap(key)) {
            if (shownKey != key) {
                shownKey = key
                chIdx = channels.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
                listVersion++
            }
            return@LaunchedEffect
        }
        if (shownKey == key && loadedFor == key to activeChip) return@LaunchedEffect
        delay(220)
        val got = runCatching { peekChannels(key) }.getOrDefault(emptyList())
        loaded = got
        loadedFor = key to activeChip
        shownKey = key
        chIdx = got.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        listVersion++
    }
    // What is on: the rows around the cursor, read once the cursor rests.
    LaunchedEffect(listVersion, chIdx / 12, list.size) {
        delay(120)
        // glcn: read once, then clamped — the list may have changed group in the 120 ms (a crash: fromIndex past its end).
        val rows = list
        val at = chIdx.coerceIn(0, (rows.size - 1).coerceAtLeast(0))
        val window = rows.subList((at - 30).coerceAtLeast(0), (at + 31).coerceAtMost(rows.size)).filter { it.id !in nowMap }
        if (window.isNotEmpty()) {
            val got = runCatching { loadNowMany(window) }.getOrDefault(emptyMap())
            if (got.isNotEmpty()) nowMap = nowMap + got
        }
    }

    // glcn: programmes read once and kept for the deck's life; the rows around the cursor are read (and their
    // pictures decoded) ahead, so moving shows the next channel's picture in the same frame.
    val nowCache = remember { java.util.concurrent.ConcurrentHashMap<Long, Pair<EpgProgrammeEntity?, EpgProgrammeEntity?>>() }
    val cachedNow: suspend (ChannelEntity) -> Pair<EpgProgrammeEntity?, EpgProgrammeEntity?> = remember(loadNow) {
        { ch -> nowCache[ch.id] ?: loadNow(ch).also { nowCache[ch.id] = it } }
    }
    NeighbourArtPrefetch(list, chIdx, cachedNow)
    LaunchedEffect(chIdx, listVersion) {
        delay(200)
        for (d in buildList { for (k in 1..6) { add(k); add(-k) } }) list.getOrNull(chIdx + d)?.let { runCatching { loadSchedule(it) } }
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    // glcn: the search runs a moment after the last letter; under two letters there is nothing to look for.
    LaunchedEffect(searchText) {
        val find = searchChannels ?: return@LaunchedEffect
        val q = searchText.trim()
        if (q.length < DECK_SEARCH_MIN) { if (searchList != null && q.isEmpty() && !searchOpen) { searchList = null; listVersion++ }; return@LaunchedEffect }
        delay(DECK_SEARCH_WAIT_MS)
        val got = runCatching { find(q) }.getOrDefault(emptyList())
        searchList = got; chIdx = 0; listVersion++
    }
    // glcn: ◀ ◀ ◀ — the playlists panel (column -2), in the categories' place and at their width. It lists every
    // playlist of the profile, the switched-off ones too (dimmed), so one can be switched back on from here.
    var plIdx by remember { mutableIntStateOf(0) }
    var okPending by remember { mutableStateOf(false) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val offIds by tv.own.owntv.core.repository.SourceGlcnPrefs.disabled.collectAsState()
    val allSources by androidx.compose.runtime.produceState<List<tv.own.owntv.core.database.entity.SourceEntity>>(emptyList()) {
        runCatching {
            val k = org.koin.core.context.GlobalContext.get()
            val pid = k.get<tv.own.owntv.core.settings.SettingsRepository>().activeProfileId.first()
            k.get<tv.own.owntv.core.database.dao.SourceDao>().observeForProfile(pid).collect { value = it }
        }
    }
    val panelLists = remember(chips, allSources, offIds) {
        if (chips.isEmpty()) chips
        else chips + allSources.filter { it.id in offIds && chips.none { c -> c.first == it.id } }.map { it.id to it.name }
    }
    // glcn: "Manage groups" (column -3): every group of the playlist(s) shown, hidden ones too, each shown or hidden.
    var manageIdx by remember { mutableIntStateOf(0) }
    val deckScope = androidx.compose.runtime.rememberCoroutineScope()
    val manageRows by androidx.compose.runtime.produceState<List<ManagedGroup>>(emptyList(), activeChip, offIds) {
        runCatching {
            val k = org.koin.core.context.GlobalContext.get()
            val pid = k.get<tv.own.owntv.core.settings.SettingsRepository>().activeProfileId.first()
            val sourceIds = if (activeChip > 0L) listOf(activeChip)
                else k.get<tv.own.owntv.core.database.dao.SourceDao>().observeForProfile(pid).first().map { it.id }.filterNot { it in offIds }
            kotlinx.coroutines.flow.combine(
                k.get<tv.own.owntv.core.database.dao.CategoryDao>().observe(sourceIds, tv.own.owntv.core.model.MediaType.LIVE),
                k.get<tv.own.owntv.core.customize.CustomizationStore>().observe(pid, tv.own.owntv.core.model.MediaType.LIVE),
            ) { cats, cust ->
                cats.map { c ->
                    val key = tv.own.owntv.core.customize.CustomizeKeys.category(c)
                    ManagedGroup(c.id, c.sourceId, tv.own.owntv.features.live.cleanGroupLabel(c.name), key, key in cust.hiddenCategories)
                }
            }.collect { value = it }
        }
    }
    val toggleGroup: (ManagedGroup) -> Unit = { g ->
        deckScope.launch {
            runCatching {
                val k = org.koin.core.context.GlobalContext.get()
                val pid = k.get<tv.own.owntv.core.settings.SettingsRepository>().activeProfileId.first()
                k.get<tv.own.owntv.core.customize.CustomizationStore>().setCategoryHidden(pid, tv.own.owntv.core.model.MediaType.LIVE, g.key, !g.hidden)
            }
        }
    }
    val pickPlaylist: () -> Unit = {
        panelLists.getOrNull(plIdx)?.let { (id, _) ->
            // A switched-off playlist picked here is switched back on and shown.
            if (id > 0L && id in offIds) tv.own.owntv.core.repository.SourceGlcnPrefs.setDisabled(id, false)
            if (id != activeChip) { playlists?.onSelect?.invoke(id); groupIdx = 0 }
        }
        column = 0
    }
    BackHandler {
        when {
            // glcn: Back steps out of the search first — the keyboard, then the results — before closing the list.
            searchOpen -> { searchOpen = false; runCatching { focus.requestFocus() } }
            searchList != null || column == -4 -> {
                searchList = null; searchText = NO_SEARCH; listVersion++
                chIdx = (if (usesZap(shownKey)) channels else loaded).indexOfFirst { it.id == currentId }.coerceAtLeast(0); column = 1
            }
            column == -2 || column == -3 -> column = 0
            else -> onDismiss()
        }
    }

    // Slides in.
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(320, easing = FastOutSlowInEasing)) }
    val density = LocalDensity.current
    val slidePx = with(density) { 70.mpx.toPx() }

    fun tuneFocused() {
        val ch = list.getOrNull(chIdx) ?: return
        val key = shownKey
        // glcn: a channel found by the search zaps on in its own group.
        if (searchList != null) ch.categoryId?.let { onArmCategory(LiveKey.Folder(it)) }
        else if (key != null && !usesZap(key)) onArmCategory(key)
        onTune(ch)
    }

    val page = 8
    // glcn: the widths chosen in Settings → Layout → Panel widths; while the channels or the schedule have the
    // cursor the groups fold to their icons and the programme column takes the room they leave.
    val widths = tv.own.owntv.glcn.DeckWidths.shares
    val foldTarget = if (column == 1 || column == 2 || column == -4) 1f else 0f
    val fold by androidx.compose.animation.core.animateFloatAsState(
        foldTarget,
        if (tv.own.owntv.glcn.LowRam.on) androidx.compose.animation.core.snap<Float>() else tween<Float>(260, easing = FastOutSlowInEasing),
        label = "deckFold",
    )
    val shade = tv.own.owntv.ui.theme.stageTone(Color(2, 5, 6), Color(244, 247, 245))
    // glcn: squeeze-back — the picture shrinks into the free space right of the list (ZapStage) and the list stands
    // on a plain page beside it: nothing covers the picture, and nothing behind the words can make them hard to read.
    androidx.compose.runtime.DisposableEffect(Unit) {
        tv.own.owntv.glcn.ZapStage.liveWindow = true
        onDispose { tv.own.owntv.glcn.ZapStage.liveWindow = false; tv.own.owntv.glcn.ZapStage.frame = null }
    }
    var deckBox by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    // glcn: the picture's place is fixed — half the screen's width, up on the right — and set once: it never follows
    // the list's columns (folding groups, the schedule…), because every resize of a playing picture costs the box a
    // stutter. The programme is told under it, the groups open over the channels instead of pushing them.
    // glcn: the picture takes all the width the list leaves (from just past the list to the screen's edge), as large
    // as it can be while the programme and what follows it still have their room under it.
    val chW = tv.own.owntv.glcn.DeckWidths.width(widths.channels).coerceIn(320.mpx, 860.mpx)
    val pictureMargin = with(density) { 40.mpx.toPx() }
    val pictureTop = with(density) { 40.mpx.toPx() }
    val pictureGap = with(density) { 28.mpx.toPx() }
    val listEdge = with(density) { (14.mpx + chW).toPx() }
    val underRoom = with(density) { UNDER_PICTURE.toPx() }
    val pictureLocal = remember(deckBox.width, deckBox.height, listEdge) {
        var pw = (deckBox.width - pictureMargin - listEdge - pictureGap).coerceAtLeast(0f)
        val maxH = (deckBox.height - pictureTop - underRoom).coerceAtLeast(0f)
        if (pw * 9f / 16f > maxH) pw = maxH * 16f / 9f
        androidx.compose.ui.geometry.Rect(deckBox.width - pictureMargin - pw, pictureTop, deckBox.width - pictureMargin, pictureTop + pw * 9f / 16f)
    }
    LaunchedEffect(deckBox) {
        if (deckBox.width > 0f) tv.own.owntv.glcn.ZapStage.frame = pictureLocal.translate(deckBox.left, deckBox.top)
    }
    val pictureRadius = with(LocalDensity.current) { 18.mpx.toPx() }
    // glcn: a held ▲/▼ on the channels turns the list like a wheel — steps on the screen's frames at an even pace
    // instead of the key's own repeats, then coasts a few rows and stops — and what is under the picture waits
    // until it stands still (as Live TV's list does, glcn/ListWheel).
    val wheelScope = androidx.compose.runtime.rememberCoroutineScope()
    val wheelList = androidx.compose.runtime.rememberUpdatedState(list)
    var wheelHeld by remember { mutableStateOf(false) }
    var wheelTurning by remember { mutableStateOf(false) }
    // glcn: a held ▲ ▼ that has sped up — the list shows where it is (FastRunRail) until the key comes up.
    var fastRun by remember { mutableStateOf(false) }
    var wheelJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun turnWheel(dir: Int) {
        wheelHeld = true
        if (wheelJob?.isActive == true) return
        wheelTurning = true
        wheelJob = wheelScope.launch {
            try {
                var acc = 0f
                var speed = 0f
                var last = androidx.compose.runtime.withFrameNanos { it }
                val began = last
                while (wheelHeld) {
                    val now = androidx.compose.runtime.withFrameNanos { it }
                    val dt = ((now - last) / 1e9f).coerceIn(0f, 0.05f)
                    last = now
                    val t = (now - began) / 1e9f
                    speed = WHEEL_CRUISE * wheelEase((t / WHEEL_START_S).coerceIn(0f, 1f)) +
                        (WHEEL_TOP - WHEEL_CRUISE) * wheelEase(((t - WHEEL_RAMP_DELAY_S) / WHEEL_RAMP_S).coerceIn(0f, 1f))
                    acc += speed * dt
                    while (acc >= 1f) {
                        acc -= 1f
                        val next = chIdx + dir
                        if (next !in wheelList.value.indices) { wheelHeld = false; break }
                        chIdx = next
                    }
                }
                // Let go: it coasts on a few rows, each step a little slower, and stops.
                val extra = (speed * WHEEL_COAST_S).toInt().coerceIn(0, 4)
                for (k in 0 until extra) {
                    delay(70L + 55L * k)
                    val next = chIdx + dir
                    if (next !in wheelList.value.indices) break
                    chIdx = next
                }
            } finally {
                wheelHeld = false
                wheelTurning = false
            }
        }
    }
    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { deckBox = it.boundsInWindow() }
            .okAfterFreshPress()
            .graphicsLayer { alpha = enter.value; compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawWithContent {
                // The page, with a hole where the picture is on its way to (or sits in) its place.
                drawRect(shade)
                val hole = deckHole(size, deckBox, pictureRadius)
                drawRoundRect(
                    Color.Black, topLeft = hole.rect.topLeft, size = hole.rect.size,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(hole.radius),
                    blendMode = androidx.compose.ui.graphics.BlendMode.Clear,
                )
                drawContent()
            }
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { e ->
                // glcn: while the search field has the keyboard the keys are its own.
                if (searchOpen) {
                    // ▼ leaves the field for what it found (with the keyboard put away, nothing else would).
                    if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionDown) {
                        searchOpen = false; runCatching { focus.requestFocus() }
                        column = if (list.isNotEmpty() && searchList != null) 1 else -4
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }
                // glcn: the key comes up — the wheel coasts and stops.
                if (e.type == KeyEventType.KeyUp && (e.key == Key.DirectionUp || e.key == Key.DirectionDown) && wheelTurning) {
                    wheelTurning = false; fastRun = false; return@onPreviewKeyEvent true
                }
                // glcn: on the groups and the playlists OK acts when it comes up, so holding it can mean something else:
                // held on a group it hides the group, held on a playlist it switches the playlist off (or on).
                val okKey = e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter
                if (okKey && (column == 0 || column == -2)) {
                    when {
                        e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0 -> okPending = true
                        e.type == KeyEventType.KeyDown && okPending && e.nativeKeyEvent.repeatCount >= OK_HOLD_REPEATS -> {
                            okPending = false
                            // Held on a group: the groups to show or hide, with the cursor on that one (as TiviMate's
                            // "Manage groups"); nothing is hidden without a second, deliberate OK.
                            if (column == 0) {
                                val key = entries.getOrNull(groupIdx)?.item?.key
                                manageIdx = (key as? LiveKey.Folder)?.let { k -> manageRows.indexOfFirst { it.id == k.id } }?.takeIf { it >= 0 } ?: 0
                                column = -3
                            } else panelLists.getOrNull(plIdx)?.let { (id, _) ->
                                if (id > 0L) {
                                    val off = !tv.own.owntv.core.repository.SourceGlcnPrefs.isDisabled(id)
                                    tv.own.owntv.core.repository.SourceGlcnPrefs.setDisabled(id, off)
                                    if (off && id == activeChip) playlists?.onSelect?.invoke(-1L)
                                }
                            }
                        }
                        e.type == KeyEventType.KeyUp && okPending -> {
                            okPending = false
                            if (column == 0) { if (list.isNotEmpty() && entries.getOrNull(groupIdx)?.item?.key == shownKey) column = 1 }
                            else pickPlaylist()
                        }
                    }
                    return@onPreviewKeyEvent true
                }
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val first = e.nativeKeyEvent.repeatCount == 0
                when (e.key) {
                    Key.DirectionUp, Key.DirectionDown -> {
                        val up = e.key == Key.DirectionUp
                        // glcn: the wheel (turnWheel) is off: a held key steps row by row, the column's springs glide it; what
                        // is under the picture waits for the key to come up, so the run is not slowed by it.
                        if (column == 1 && !first) wheelTurning = true
                        when (column) {
                            // glcn: ▲ on the first of "Up next" gives the picture back, full screen (a fresh press, not a held run).
                            2 -> if (up && schedIdx <= schedFirst) { if (first) onDismiss() }
                                else schedIdx = (schedIdx + if (up) -1 else 1).coerceIn(schedFirst, (schedCount - 1).coerceAtLeast(schedFirst))
                            // glcn: ▲ on the first channel reaches the magnifier (a fresh press; a held run stops at the top).
                            1 -> if (up && chIdx == 0 && searchChannels != null) { if (first) column = -4 }
                            else if (list.size > 1) {
                                // glcn: held, the cursor speeds up — one row at a time for the first moment, then 3, then 6.
                                val held = e.nativeKeyEvent.eventTime - e.nativeKeyEvent.downTime
                                val step = when {
                                    first || held < ZAP_ACCEL_1_MS -> 1
                                    held < ZAP_ACCEL_2_MS -> ZAP_ACCEL_1_STEP
                                    else -> ZAP_ACCEL_2_STEP
                                }
                                fastRun = step > 1
                                chIdx = if (step == 1) (if (up) (if (chIdx == 0) list.lastIndex else chIdx - 1) else (if (chIdx == list.lastIndex) 0 else chIdx + 1))
                                    else (chIdx + if (up) -step else step).coerceIn(0, list.lastIndex)
                            }
                            0 -> when {
                                up && groupIdx == 0 && chips.isNotEmpty() -> { column = -1; chipIdx = chips.indexOfFirst { it.first == activeChip }.coerceAtLeast(0) }
                                // glcn: the groups go round — ▲ on the first reaches the last, ▼ on the last the first.
                                up -> groupIdx = if (groupIdx == 0) entries.lastIndex.coerceAtLeast(0) else groupIdx - 1
                                else -> groupIdx = if (groupIdx >= entries.lastIndex) 0 else groupIdx + 1
                            }
                            -1 -> if (!up) column = 0
                            -4 -> if (!up && list.isNotEmpty()) column = 1
                            -3 -> if (manageRows.isNotEmpty()) manageIdx = if (up) (if (manageIdx == 0) manageRows.lastIndex else manageIdx - 1) else (if (manageIdx >= manageRows.lastIndex) 0 else manageIdx + 1)
                            -2 -> plIdx = if (up) (if (plIdx == 0) panelLists.lastIndex else plIdx - 1) else (if (plIdx >= panelLists.lastIndex) 0 else plIdx + 1)
                        }
                        true
                    }
                    Key.ChannelUp, Key.ChannelDown, Key.PageUp, Key.PageDown -> {
                        val up = e.key == Key.ChannelUp || e.key == Key.PageUp
                        when (column) {
                            1 -> chIdx = (chIdx + if (up) -page else page).coerceIn(0, list.lastIndex.coerceAtLeast(0))
                            0 -> groupIdx = (groupIdx + if (up) -page else page).coerceIn(0, entries.lastIndex.coerceAtLeast(0))
                        }
                        true
                    }
                    // glcn: a number on the remote finds the channel with it (or the first after it) in this list.
                    Key.Zero, Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine,
                    Key.NumPad0, Key.NumPad1, Key.NumPad2, Key.NumPad3, Key.NumPad4, Key.NumPad5, Key.NumPad6, Key.NumPad7, Key.NumPad8, Key.NumPad9 -> {
                        val d = e.nativeKeyEvent.number.takeIf { it.isDigit() } ?: return@onPreviewKeyEvent false
                        if (!first || list.isEmpty()) return@onPreviewKeyEvent true
                        typed = (typed + d).takeLast(ZAP_DIGITS_MAX)
                        val target = typed.toIntOrNull() ?: return@onPreviewKeyEvent true
                        val exact = list.indexOfFirst { it.number == target }
                        val at = if (exact >= 0) exact else list.indexOfFirst { (it.number ?: -1) >= target }.takeIf { it >= 0 } ?: list.lastIndex
                        column = 1; chIdx = at
                        true
                    }
                    Key.DirectionLeft -> {
                        when (column) {
                            2 -> column = 1
                            1, -4 -> {
                                // glcn: back to the groups, the search put away.
                                if (searchList != null) { searchList = null; searchText = NO_SEARCH; listVersion++; chIdx = 0 }
                                column = 0; groupIdx = entries.indexOfFirst { it.item.key == shownKey }.takeIf { it >= 0 } ?: groupIdx
                            }
                            -3 -> column = 0
                            // glcn: ◀ ◀ ◀ from the picture — the quick playlist picker (as TiviMate, and as in Live TV).
                            0 -> if (chips.isNotEmpty()) { column = -2; plIdx = chips.indexOfFirst { it.first == activeChip }.coerceAtLeast(0) }
                            -1 -> chipIdx = (chipIdx - 1).coerceAtLeast(0)
                        }
                        true
                    }
                    Key.DirectionRight -> {
                        when (column) {
                            0 -> if (list.isNotEmpty() && entries.getOrNull(groupIdx)?.item?.key == shownKey) column = 1
                            // ▶ from the channels gives the picture back, as Back does.
                            // glcn: in the schedule view ▶ walks into the coming programmes (their picture and synopsis below).
                            1 -> if (first) {
                                if (schedCount > schedFirst) { column = 2; schedIdx = schedFirst } // glcn: into what follows, at the first of it
                                else onDismiss()
                            }
                            -1 -> chipIdx = (chipIdx + 1).coerceAtMost(chips.lastIndex)
                            -2 -> pickPlaylist()
                            -3 -> column = 0
                        }
                        true
                    }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        if (first) when (column) {
                            1, 2 -> tuneFocused()
                            -4 -> searchOpen = true
                            0 -> if (list.isNotEmpty() && entries.getOrNull(groupIdx)?.item?.key == shownKey) column = 1
                            -1 -> chips.getOrNull(chipIdx)?.let { (id, _) -> playlists?.onSelect?.invoke(id); column = 0; groupIdx = 0 }
                            -2 -> pickPlaylist()
                            -3 -> manageRows.getOrNull(manageIdx)?.let { toggleGroup(it) }
                        }
                        true
                    }
                    else -> false
                }
            },
    ) {
        // glcn: the focused programme's picture behind the page, soft, faint behind the list and fuller on the right;
        // it changes only once the cursor rests, so zapping through the list does not flicker.
        val restingChannel = list.getOrNull(chIdx)
        var backdropProgramme by remember { mutableStateOf<EpgProgrammeEntity?>(null) }
        LaunchedEffect(restingChannel?.id) {
            val ch = restingChannel ?: return@LaunchedEffect
            delay(BACKDROP_REST_MS)
            backdropProgramme = runCatching { cachedNow(ch).first }.getOrNull()
        }
        // glcn: walking "Up next", the picture follows the picked programme (once the cursor rests on it), and goes
        // back to the one on air when the cursor leaves the list.
        LaunchedEffect(pickedProgramme?.id, column) {
            val p = pickedProgramme?.takeIf { column == 2 }
            if (p != null) { delay(BACKDROP_REST_MS); backdropProgramme = p }
            else restingChannel?.let { ch -> backdropProgramme = runCatching { cachedNow(ch).first }.getOrNull() }
        }
        val backdropUrl = tv.own.owntv.ui.components.programmeArtOrTmdb(backdropProgramme)
        DeckBackdrop(
            url = backdropUrl,
            shade = shade,
            picture = pictureLocal,
            hole = { sz -> deckHole(sz, deckBox, pictureRadius) },
        )
        Row(
            Modifier
                .graphicsLayer { translationX = (1f - enter.value) * -slidePx }
                .align(Alignment.CenterStart)
                .padding(horizontal = 14.mpx, vertical = 8.mpx)
                .fillMaxHeight(),
        ) {
            // glcn: both parts on a share of the same glass, so the picture shows through everywhere, both solid
            // enough for their words to read over a bright picture or its subtitles.
            Box(Modifier.fillMaxHeight()) {
            // glcn: glass off makes it solid, as every player panel.
            val deckShare = tv.own.owntv.glcn.PlayerGlass.shareNow(DECK_LIST_GLASS)
            Box(Modifier.matchParentSize().graphicsLayer { alpha = deckShare }.stageGlass(StageRadii.Sheet, overContent = true))
            Row(Modifier.fillMaxHeight().padding(vertical = DECK_SHEET_INSET)) {
            // ---- Groups (and the playlists above them).
            // glcn: as TiviMate does — folded, the groups are not there at all (no column of initials); ◀ opens them
            // over the channels, which dim behind them, with their whole names, counts and playlist tags.
            // glcn: wide enough for the categories' whole names (the panel covers the channels, so it can take their room).
            // glcn: the categories cover the channel list exactly — the same width as the sheet under them.
            val groupsOpen = chW + 20.mpx
            val slideGroupsPx = with(density) { 40.mpx.toPx() }
            Box(Modifier.width(0.mpx).fillMaxHeight().wrapContentWidth(Alignment.Start, unbounded = true).zIndex(1f)) {
            // glcn: the panel reaches over the sheet's top and bottom margins, so its edge lies on the sheet's own —
            // it stopped 20 short, and the two edges showed as a double line at the top.
            if (fold < 0.999f) Box(
                Modifier.width(groupsOpen).fillMaxHeight()
                    .layout { m, c ->
                        val bleed = DECK_SHEET_INSET.roundToPx()
                        val h = c.maxHeight + 2 * bleed
                        val p = m.measure(c.copy(minHeight = h, maxHeight = h))
                        layout(p.width, c.maxHeight) { p.place(0, -bleed) }
                    }
                    .graphicsLayer { alpha = 1f - fold; translationX = -slideGroupsPx * fold },
            ) {
            Box(Modifier.matchParentSize().clip(RoundedCornerShape(StageRadii.Sheet)).background(shade))
            // glcn: the same glass as the channel list on top of the solid page — groups and playlists look like the list
            // they cover (glass on), while the words behind stay hidden.
            Box(Modifier.matchParentSize().graphicsLayer { alpha = deckShare }.stageGlass(StageRadii.Sheet, overContent = true))
            // glcn: a tab on the panel's right edge with a › — ▶ goes back to the channels.
            tv.own.owntv.glcn.EdgeTab(visible = column == 0 || column == -1 || column == -2 || column == -3, toRight = true, modifier = Modifier.align(Alignment.CenterEnd))
            // glcn: ‹ on the left edge while on the categories: ◀ opens the playlists.
            if (chips.isNotEmpty()) tv.own.owntv.glcn.EdgeTab(visible = column == 0, modifier = Modifier.align(Alignment.CenterStart))
            if (column == -3) Column(Modifier.fillMaxSize().padding(start = 14.mpx, end = 8.mpx + DECK_TAB_ROOM, top = DECK_SHEET_INSET, bottom = DECK_SHEET_INSET)) {
                Text(
                    stringResource(R.string.glcn_deck_manage_title), style = stageText(24, 800), color = StageColors.Text, maxLines = 1, softWrap = false,
                    modifier = Modifier.padding(start = 14.mpx, top = 10.mpx),
                )
                Text(
                    stringResource(R.string.glcn_deck_manage_hint), style = stageText(15, 500), color = StageColors.Muted, maxLines = 1, softWrap = false,
                    modifier = Modifier.padding(start = 14.mpx, top = 2.mpx, bottom = 10.mpx),
                )
                GlideColumn(
                    count = manageRows.size,
                    index = manageIdx,
                    rowHeight = 60.mpx,
                    active = true,
                    resetKey = activeChip,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) { i, focused ->
                    val g = manageRows.getOrNull(i) ?: return@GlideColumn
                    val ink = if (focused) litInk() else StageColors.Text
                    Row(
                        Modifier.fillMaxSize().padding(horizontal = 14.mpx),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.mpx),
                    ) {
                        Text(
                            g.name, style = stageText(18, 600), color = if (g.hidden && !focused) StageColors.Muted else ink,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false, modifier = Modifier.weight(1f),
                        )
                        if (activeChip == -1L) marks[g.sourceId]?.let { tv.own.owntv.ui.stage.StagePlaylistMark(it, onLight = focused) }
                        DeckSwitch(on = !g.hidden, focused = focused)
                    }
                }
            } else if (column == -2) Column(Modifier.fillMaxSize().padding(start = 14.mpx, end = 8.mpx + DECK_TAB_ROOM, top = DECK_SHEET_INSET, bottom = DECK_SHEET_INSET)) {
                DeckPlaylistsPanel(panelLists, activeChip, offIds, marks, playlists?.playlists, allSources, plIdx, resetKey = chips.size)
            } else Column(Modifier.fillMaxSize().padding(start = 14.mpx, end = 8.mpx + DECK_TAB_ROOM, top = DECK_SHEET_INSET, bottom = DECK_SHEET_INSET)) {
                if (chips.isNotEmpty()) {
                    DeckChips(chips, activeChip, if (column == -1) chipIdx else -1, colors = marks.mapValues { it.value.shownColor })
                    Spacer(Modifier.height(10.mpx))
                }
                Text(
                    stringResource(R.string.content_category_browser_title),
                    style = stageText(17, 700), color = StageColors.Dim, maxLines = 1, softWrap = false,
                    modifier = Modifier.padding(start = 14.mpx, bottom = 8.mpx),
                )
                // glcn: the width of the pictures' slot, in line-icon sizes: a logo's when any group has one, an icon's when
                // any has an icon, none otherwise.
                val glyphSlot = remember(entries) {
                    val glyphs = entries.map { (it.icon != null) to it.groupGlyph() }
                    when {
                        glyphs.any { it.second is tv.own.owntv.glcn.CategoryIcons.Glyph.Logo } -> tv.own.owntv.glcn.CATEGORY_LOGO_SLOT_BESIDE
                        glyphs.any { it.first || it.second != null } -> 1f
                        else -> 0f
                    }
                }
                GlideColumn(
                    count = entries.size,
                    index = groupIdx,
                    rowHeight = 60.mpx,
                    active = column == 0,
                    resetKey = entries.size to activeChip,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) { i, focused ->
                    val entry = entries.getOrNull(i) ?: return@GlideColumn
                    val shown = entry.item.key == shownKey
                    val lit = focused && column == 0
                    val groupNf = remember { java.text.NumberFormat.getIntegerInstance() }
                    val tint by animateColorAsState(
                        when {
                            lit -> litInk()
                            shown -> StageColors.Text
                            else -> StageColors.Muted
                        },
                        tween(140), label = "deckGroupText",
                    )
                    Row(
                        Modifier.fillMaxSize().padding(horizontal = 14.mpx),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.mpx),
                    ) {
                        // glcn: every name starts at the same place — the picture sits in a slot as wide as the list's
                        // widest (none when no group has one), so a group without one is not further left.
                        val glyph = entry.groupGlyph()
                        if (glyphSlot > 0f) Box(Modifier.width(20.mpx * glyphSlot), contentAlignment = Alignment.CenterStart) {
                            entry.icon?.let { OwnTVIcon(it, tint, Modifier.size(20.mpx)) }
                            glyph?.let { tv.own.owntv.glcn.CategoryGlyphView(it, tint, size = 20.mpx, name = entry.label) }
                        }
                        // glcn: name, playlist tag and count in a row of their own height, centred on the row — on the big
                        // row the baseline pair sat at its top, above the picture beside it.
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.mpx)) {
                            Text(
                                if (tv.own.owntv.glcn.CategoryIcons.hidesName(glyph)) "" else entry.label, style = stageText(19, if (shown) 800 else 600), color = tint,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false,
                                modifier = Modifier.weight(1f).alignByBaseline(),
                            )
                            // The playlist it comes from, when all playlists are listed together.
                            if (activeChip == -1L) entry.item.sourceId?.let(marks::get)?.let { tv.own.owntv.ui.stage.StagePlaylistMark(it, onLight = lit) }
                            // glcn: the count on the name's line, with grouped thousands.
                            entry.count?.let { Text(groupNf.format(it), style = stageText(15, 500), color = tint.copy(alpha = 0.7f), maxLines = 1, softWrap = false, modifier = Modifier.alignByBaseline()) }
                        }
                    }
                }
            }
            }
            }
            // ---- Channels of the shown group.
            Column(Modifier.width(chW).fillMaxHeight().graphicsLayer { alpha = 0.3f + 0.7f * fold }.padding(horizontal = 10.mpx)) {
                val shownEntry = entries.firstOrNull { it.item.key == shownKey }
                val groupName = shownEntry?.label.orEmpty()
                Row(
                    Modifier.padding(start = 14.mpx, end = 14.mpx, bottom = 12.mpx),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.mpx),
                ) {
                    // glcn: a ‹ before the group's name says the categories are there, to the left (◀ opens them).
                    OwnTVIcon(OwnTVIcon.CHEVRON_LEFT, StageColors.Muted, Modifier.size(22.mpx))
                    val searching = searchOpen || searchList != null
                    if (!searching) {
                        Text(groupName, style = stageText(26, 800), color = StageColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        shownEntry?.item?.sourceId?.let(marks::get)?.let { tv.own.owntv.ui.stage.StagePlaylistMark(it) }
                    }
                    if (searchChannels != null) DeckSearch(
                        text = searchText, open = searchOpen, lit = column == -4, wide = searching,
                        onText = { searchText = it },
                        onDone = { searchOpen = false; runCatching { focus.requestFocus() }; column = if (list.isNotEmpty() && searchList != null) 1 else -4 },
                        modifier = if (searching) Modifier.weight(1f) else Modifier,
                    )
                    Text(
                        pluralStringResource(R.plurals.content_live_channel_count, list.size, list.size),
                        style = stageText(17, 500), color = StageColors.Muted, maxLines = 1,
                    )
                }
                // glcn: each found channel says which group it is in.
                val groupNames = remember(entries) { entries.mapNotNull { e -> (e.item.key as? LiveKey.Folder)?.let { it.id to e.label } }.toMap() }
                val playingIdx = remember(list, currentId) { list.indexOfFirst { it.id == currentId } }
                val playingName = list.getOrNull(playingIdx)?.let { ProviderTags.displayName(it.name) }.orEmpty()
                Box(Modifier.weight(1f).fillMaxWidth()) {
                // glcn: a tab on the list's left edge says the categories are there; it nudges left as the list opens.
                tv.own.owntv.glcn.EdgeTab(visible = column == 1, modifier = Modifier.align(Alignment.CenterStart))
                GlideColumn(
                    count = list.size,
                    index = chIdx,
                    rowHeight = 84.mpx,
                    active = column == 1,
                    resetKey = listVersion,
                    modifier = Modifier.fillMaxSize().padding(start = DECK_TAB_ROOM),
                    pinIndex = playingIdx,
                    pinned = { above -> tv.own.owntv.glcn.WatchingPill(playingName, above) },
                ) { i, focused ->
                    val ch = list.getOrNull(i) ?: return@GlideColumn
                    DeckChannelRow(
                        channel = ch,
                        now = nowMap[ch.id],
                        group = if (searchList != null) ch.categoryId?.let { groupNames[it] } else null,
                        playing = ch.id == currentId,
                        lit = focused && column == 1,
                        showNumber = showNumbers,
                    )
                }
                FastRunRail(
                    visible = fastRun && column == 1, index = chIdx, count = list.size,
                    label = list.getOrNull(chIdx)?.let { c -> c.number?.toString() ?: ProviderTags.displayName(c.name).take(1).uppercase() }.orEmpty(),
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
                }
                StageKeyHints(
                    listOfNotNull(
                        stringResource(R.string.common_ok) to stringResource(R.string.content_key_watch),
                        "◀" to stringResource(R.string.content_category_browser_title),
                        "▶" to stringResource(R.string.glcn_zap_coming_up),
                        (if (onCycleDetail != null) stringResource(R.string.common_back) else "▶ / " + stringResource(R.string.common_back)) to stringResource(R.string.content_close),
                    ),
                    textSize = 15,
                    modifier = Modifier.padding(start = 14.mpx, top = 12.mpx),
                )
            }
            }
            }
        }
        // ---- The focused channel, under the picture: its programme, or its schedule.
        val panelHold = remember { arrayOfNulls<ChannelEntity>(1) }
        val focusedChannel = if (wheelTurning) panelHold[0] else list.getOrNull(chIdx).also { panelHold[0] = it }
        // glcn: over the programme's picture the text is light, as on a dark page.
        // With the light theme the card is light too, so the text keeps the theme's own (dark) ink.
        val onArt = !tv.own.owntv.glcn.LowRam.on && !tv.own.owntv.ui.theme.LocalStagePalette.current.isLight
        if (pictureLocal.width > 0f) androidx.compose.runtime.CompositionLocalProvider(
            tv.own.owntv.ui.theme.LocalStagePalette provides if (onArt) tv.own.owntv.ui.theme.StagePalette.Dark else tv.own.owntv.ui.theme.LocalStagePalette.current,
        ) { with(density) {
            Column(
                Modifier
                    .offset { androidx.compose.ui.unit.IntOffset((pictureLocal.left + 28.mpx.toPx()).toInt(), (pictureLocal.bottom + 30.mpx.toPx()).toInt()) }
                    .width((pictureLocal.width - 56.mpx.toPx()).coerceAtLeast(0f).toDp())
                    .height((deckBox.height - pictureLocal.bottom - 30.mpx.toPx() - DECK_FOOT.toPx() - 18.mpx.toPx()).coerceAtLeast(0f).toDp())
                    .graphicsLayer { alpha = enter.value }
                    .clipToBounds(),
            ) {
                androidx.compose.animation.Crossfade(focusedChannel, modifier = Modifier.fillMaxWidth().weight(1f), animationSpec = tween(140), label = "deckDetail") { ch ->
                    if (ch != null) DeckInfoPanel(
                        channel = ch, loadNow = cachedNow, loadSchedule = loadSchedule,
                        peek = { nowCache[it.id] },
                        selected = if (column == 2) schedIdx else -1,
                        onRowCount = { schedCount = it },
                        onFirstRow = { schedFirst = it },
                        onPicked = { pickedProgramme = it },
                    )
                }
            }
        } }
        // glcn: the number being typed, a moment; it clears itself.
        LaunchedEffect(typed) { if (typed.isNotEmpty()) { delay(ZAP_DIGIT_HOLD_MS); typed = "" } }
        if (typed.isNotEmpty()) {
            Box(
                Modifier.align(Alignment.TopCenter).padding(top = 40.mpx)
                    .background(Color(0xEE0E1726), RoundedCornerShape(18.mpx))
                    .padding(horizontal = 28.mpx, vertical = 10.mpx),
            ) {
                Text(typed, style = stageText(40, 800), color = Color.White, maxLines = 1)
            }
        }
    }
}

private const val ZAP_ACCEL_1_MS = 600L
private const val ZAP_ACCEL_2_MS = 1_500L
private const val ZAP_ACCEL_1_STEP = 3
private const val ZAP_ACCEL_2_STEP = 8
private const val ZAP_DIGITS_MAX = 4
private const val DECK_SEARCH_MIN = 2
/** No search text (the search put away). */
private val NO_SEARCH = String()
private const val DECK_SEARCH_WAIT_MS = 350L
private const val ZAP_DIGIT_HOLD_MS = 1_500L

/** glcn: the categories panel at least this wide, so their names read whole. */

/** glcn: the room kept under the picture for the programme and what follows it. */
private val UNDER_PICTURE = 330.mpx

/** glcn: the channel wheel's pace (rows a second): from rest up to cruise, more only after a long hold; its coast. */
private const val WHEEL_CRUISE = 12f
private const val WHEEL_TOP = 18f
private const val WHEEL_START_S = 0.3f
private const val WHEEL_RAMP_DELAY_S = 1.4f
private const val WHEEL_RAMP_S = 1.6f
private const val WHEEL_COAST_S = 0.2f
private fun wheelEase(x: Float) = x * x * (3f - 2f * x)

/** glcn: how long the cursor rests on a channel before its programme's picture becomes the page's backdrop. */
private const val BACKDROP_REST_MS = 450L

/** glcn: where the page is open onto the playing picture, on its way to (or in) its place beside the list. */
private class DeckHole(val rect: androidx.compose.ui.geometry.Rect, val radius: Float)

private fun deckHole(size: androidx.compose.ui.geometry.Size, deckBox: androidx.compose.ui.geometry.Rect, radius: Float): DeckHole {
    val p = tv.own.owntv.glcn.ZapStage.progress
    val f = tv.own.owntv.glcn.ZapStage.frame ?: return DeckHole(androidx.compose.ui.geometry.Rect(Offset.Zero, size), 0f)
    val r = f.translate(-deckBox.left, -deckBox.top)
    val w = size.width + (r.width - size.width) * p
    val h = size.height + (r.height - size.height) * p
    return DeckHole(androidx.compose.ui.geometry.Rect(Offset(r.left * p, r.top * p), androidx.compose.ui.geometry.Size(w, h)), radius * p)
}

/**
 * glcn: a dark card under the playing picture, as wide as it, its foot rounded — the picture and what is on form one
 * piece. The programme's picture sits whole (16:9) at its right, melting into the card towards the left, where the
 * programme is told in light text.
 */
@Composable
private fun DeckBackdrop(url: String?, shade: Color, picture: androidx.compose.ui.geometry.Rect, hole: (androidx.compose.ui.geometry.Size) -> DeckHole) {
    if (tv.own.owntv.glcn.LowRam.on || picture.width <= 0f) return
    val density = LocalDensity.current
    val radius = with(density) { 18.mpx.toPx() }
    val top = picture.bottom - radius // tucked under the picture's rounded foot
    val footGap = with(density) { DECK_FOOT.toPx() }
    // glcn: the card follows the theme — light with the light theme; with the dark one, a deep tone taken from the
    // programme's own picture (navy when it has no colour). The veil over the picture is as strong as its brightness
    // needs for every word over it to read, and no stronger.
    val palette = tv.own.owntv.ui.theme.LocalStagePalette.current
    val light = palette.isLight
    // glcn: with the light theme the card is the channel list's own glass colour, so both read as one sheet.
    val lightCard = palette.glassTint.copy(alpha = 1f)
    val tone by tv.own.owntv.glcn.ArtTone.of(url)
    val card by animateColorAsState(
        if (light) lightCard else tone?.darkCard() ?: DECK_CARD,
        tween(600), label = "deckCard",
    )
    Box(
        Modifier
            .fillMaxSize()
            .drawWithContent {
                val h = hole(size)
                val path = androidx.compose.ui.graphics.Path().apply {
                    addRoundRect(androidx.compose.ui.geometry.RoundRect(h.rect, androidx.compose.ui.geometry.CornerRadius(h.radius)))
                }
                clipPath(path, androidx.compose.ui.graphics.ClipOp.Difference) { this@drawWithContent.drawContent() }
            },
    ) {
        Box(
            Modifier.layout { m, c ->
                val w = picture.width.toInt().coerceAtLeast(1)
                val h = (c.maxHeight - top - footGap).toInt().coerceAtLeast(1)
                val pl = m.measure(androidx.compose.ui.unit.Constraints.fixed(w, h))
                layout(c.maxWidth, c.maxHeight) { pl.place(picture.left.toInt(), top.toInt()) }
            }
                .clip(RoundedCornerShape(bottomStart = 18.mpx, bottomEnd = 18.mpx))
                .drawBehind { drawRect(card) },
        ) {
            androidx.compose.animation.Crossfade(url, animationSpec = tween(600), label = "deckBackdrop") { u ->
                if (u != null) androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                    val artW = maxHeight * 16f / 9f
                    val artTone by tv.own.owntv.glcn.ArtTone.of(u)
                    val veil by androidx.compose.animation.core.animateFloatAsState(artTone?.veil(light) ?: VEIL_UNREAD, tween(300), label = "deckVeil")
                    Box(Modifier.align(Alignment.CenterEnd).width(artW).fillMaxHeight()) {
                        coil3.compose.AsyncImage(
                            model = u,
                            contentDescription = null,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            Modifier.fillMaxSize().drawBehind {
                                // Melts into the card on its left; a light veil over the rest, for the list that crosses it.
                                drawRect(card.copy(alpha = veil))
                                drawRect(
                                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                                        0f to card, 0.45f to card.copy(alpha = 0.55f), 1f to card.copy(alpha = 0f),
                                    ),
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

/** glcn: the card under the picture, and the room left under it. */
// glcn: a neutral graphite when the picture has no colour of its own (it was navy, so every grey picture read blue).
private val DECK_CARD = Color(0xFF15191D)
/** The veil until the picture has been read: strong, so text never shows unreadable for a moment. */
private const val VEIL_UNREAD = 0.7f
private val DECK_FOOT = 28.mpx

/**
 * glcn: a guide's synopsis without what the guide tacks on — "(Genre, Genre)" in front, "País: …", "Año: …" after —
 * returned apart: the genres (shown as a tag) and the text.
 */
internal fun cleanSynopsis(raw: String?): Pair<List<String>, String> {
    var text = raw?.trim().orEmpty()
    var genres = emptyList<String>()
    SYNOPSIS_GENRES.find(text)?.let { m ->
        genres = m.groupValues[1].split(',', '/').map { it.trim() }.filter { it.isNotEmpty() }
        text = text.substring(m.range.last + 1).trim()
    }
    text = text.replace(SYNOPSIS_FACTS, "").replace(SYNOPSIS_SPACES, " ").trim().trimEnd('·').trim()
    return genres to text
}

private val SYNOPSIS_GENRES = Regex("""^\(([^()]{2,60})\)""")
private val SYNOPSIS_FACTS = Regex("""\s*·?\s*\b(País|Año|Pais)\s*:\s*[^·\n]*""")
private val SYNOPSIS_SPACES = Regex("""[ \t]{2,}""")

/**
 * glcn: under the playing picture, two columns. On the left the programme — on air, or the one picked on the right
 * with ▶ ▲ ▼ — its title, time (and what is left of it), progress and synopsis; on the right what follows, one row a
 * programme, as many as fit, the window following the pick down the evening.
 */
@Composable
private fun DeckInfoPanel(
    channel: ChannelEntity,
    loadNow: suspend (ChannelEntity) -> Pair<EpgProgrammeEntity?, EpgProgrammeEntity?>,
    loadSchedule: suspend (ChannelEntity) -> List<EpgProgrammeEntity>,
    peek: (ChannelEntity) -> Pair<EpgProgrammeEntity?, EpgProgrammeEntity?>?,
    /** The programme picked (an index of the schedule, 0 = on air), or -1. */
    selected: Int,
    onRowCount: (Int) -> Unit,
    onFirstRow: (Int) -> Unit = {},
    onPicked: (EpgProgrammeEntity?) -> Unit = {},
) {
    var onAir by remember(channel.id) { mutableStateOf(peek(channel)?.first) }
    LaunchedEffect(channel.id) {
        if (onAir == null) onAir = runCatching { loadNow(channel).first }.getOrNull()
    }
    var rows by remember(channel.id) { mutableStateOf<List<EpgProgrammeEntity>>(emptyList()) }
    LaunchedEffect(channel.id) {
        delay(120) // a channel only passed over reads nothing
        val now = System.currentTimeMillis()
        rows = runCatching { loadSchedule(channel) }.getOrDefault(emptyList()).filter { it.stopMs > now }.sortedBy { it.startMs }
        onFirstRow(if (rows.firstOrNull()?.let { now >= it.startMs } == true) 1 else 0)
        onRowCount(rows.size)
    }
    // The schedule's rows are the guide's light ones: the picked one's synopsis is read on its own.
    val guideReader: tv.own.owntv.core.live.GuideReader = org.koin.compose.koinInject()
    // A coming programme picked on the right (not the one on air, which the column already tells).
    val picked = rows.getOrNull(selected)?.takeIf { it.startMs > System.currentTimeMillis() }
    LaunchedEffect(picked?.id) { onPicked(picked) }
    var pickedWhole by remember(picked?.id) { mutableStateOf(picked) }
    LaunchedEffect(picked?.id) {
        val p = picked ?: return@LaunchedEffect
        if (p.description.isNullOrBlank()) {
            delay(150)
            pickedWhole = p.copy(description = runCatching { guideReader.description(p.id) }.getOrNull())
        }
    }
    val p = pickedWhole ?: onAir ?: rows.firstOrNull()
    val fmt = remember { java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT) }
    val nowMs = remember(channel.id, rows) { System.currentTimeMillis() }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(36.mpx)) {
        // ---- The programme.
        Column(Modifier.weight(1.15f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.mpx)) {
            if (p == null) {
                Text(ProviderTags.displayName(channel.name), style = stageText(28, 800), color = StageColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                return@Column
            }
            Text(tv.own.owntv.glcn.guideTitle(p.title, p.sourceId), style = stageText(28, 800), color = StageColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val live = nowMs in p.startMs until p.stopMs
            val time = fmt.format(java.util.Date(p.startMs)) + " – " +
                if (live) stringResource(R.string.content_live_time_remaining, fmt.format(java.util.Date(p.stopMs)), ((p.stopMs - nowMs) / 60_000L).toInt().coerceAtLeast(0))
                else fmt.format(java.util.Date(p.stopMs))
            val (genres, synopsis) = remember(p.description) { cleanSynopsis(p.description) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.mpx)) {
                Text(time, style = stageText(18, 500), color = StageColors.Muted, maxLines = 1)
                if (genres.isNotEmpty()) Text(
                    genres.take(2).joinToString(" · "), style = stageText(14, 700), color = StageColors.Text, maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(8.mpx)).background(StageColors.Ink.copy(alpha = 0.12f)).padding(horizontal = 10.mpx, vertical = 3.mpx),
                )
            }
            if (live) {
                val span = (p.stopMs - p.startMs).coerceAtLeast(1L)
                val f = ((nowMs - p.startMs).toFloat() / span).coerceIn(0f, 1f)
                Box(Modifier.padding(vertical = 4.mpx).fillMaxWidth().height(5.mpx).clip(RoundedCornerShape(3.mpx)).background(StageColors.Ink.copy(alpha = 0.18f))) {
                    Box(Modifier.fillMaxWidth(f).height(5.mpx).background(stageAccent.accent))
                }
            }
            synopsis.takeIf { it.isNotBlank() }?.let {
                Text(it, style = stageText(17, 400), color = StageColors.Body, maxLines = 5, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.mpx))
            }
        }
        // ---- What follows.
        val coming = rows.withIndex().filter { (i, r) -> i > 0 || r.startMs > nowMs }
        if (coming.isNotEmpty()) Column(Modifier.weight(1f).fillMaxHeight()) {
            Text(
                stringResource(R.string.content_live_next).uppercase(), style = stageText(16, 800), color = deckAccentInk(),
                maxLines = 1, modifier = Modifier.height(37.mpx).wrapContentHeight(Alignment.CenterVertically).padding(start = 12.mpx),
            )
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val fit = (maxHeight / 50.mpx).toInt().coerceAtLeast(1)
                val at = coming.indexOfFirst { it.index == selected }
                val start = if (at >= fit) at - fit + 1 else 0
                val schedAccent = stageAccent
                val schedPalette = tv.own.owntv.ui.theme.LocalStagePalette.current
                Column(verticalArrangement = Arrangement.spacedBy(2.mpx)) {
                    for ((i, r) in coming.drop(start).take(fit)) {
                        val lit = i == selected
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(48.mpx)
                                .clip(RoundedCornerShape(12.mpx))
                                // glcn: with glass on, the lit row is the glass focus (its words in the glass ink) — the
                                // solid accent bar under glass-ink words read as a blank white bar.
                                .then(
                                    if (!lit) Modifier
                                    else if (tv.own.owntv.glcn.GlassFocus.active) Modifier.drawBehind { drawStageFocus(StageFocus.FX, 12.mpx, schedAccent, schedPalette) }
                                    else Modifier.background(stageAccent.accent),
                                )
                                .padding(horizontal = 12.mpx),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.mpx),
                        ) {
                            Text(
                                fmt.format(java.util.Date(r.startMs)), style = stageText(19, 700),
                                color = if (lit) litInk() else deckAccentInk(), maxLines = 1, modifier = Modifier.width(70.mpx),
                            )
                            Text(
                                r.title, style = stageText(19, if (lit) 800 else 600), color = if (lit) litInk() else StageColors.Text,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * glcn: a column of fixed-height rows with one highlight that glides to the focused row while the list glides
 * under it, keeping the row near the middle. Both are springs that keep their speed when the target moves again,
 * so a held key runs smoothly instead of in steps. Not focusable itself — the deck moves [index].
 */
@Composable
internal fun GlideColumn(
    count: Int,
    index: Int,
    rowHeight: Dp,
    active: Boolean,
    resetKey: Any,
    modifier: Modifier = Modifier,
    /** A row to keep in sight: when it is scrolled out, [pinned] is shown at the edge it went past (true = above). */
    pinIndex: Int = -1,
    pinned: (@Composable (Boolean) -> Unit)? = null,
    row: @Composable (Int, Boolean) -> Unit,
) {
    val density = LocalDensity.current
    val h = with(density) { rowHeight.toPx() }
    val cursor = androidx.compose.runtime.rememberUpdatedState(index)
    val liveCount = androidx.compose.runtime.rememberUpdatedState(count)
    val accent = stageAccent.accent
    val fill by animateColorAsState(if (active) accent else accent.copy(alpha = 0.20f), tween(180), label = "deckFill")
    // glcn: Glass on — the lit row is the app's glass focus (tinted wash, sheen, ring), not a solid bar.
    val glassFocus = tv.own.owntv.glcn.GlassFocus.active
    val sweep = tv.own.owntv.glcn.EmberFocus.second?.let { second ->
        androidx.compose.ui.graphics.Brush.horizontalGradient(tv.own.owntv.glcn.EmberFocus.sweepOf(accent, second))
    }
    val focusAccent = stageAccent
    val focusPalette = tv.own.owntv.ui.theme.LocalStagePalette.current
    val glassAlpha by androidx.compose.animation.core.animateFloatAsState(if (active) 1f else GLASS_IDLE_ALPHA, tween(180), label = "deckGlassFocus")
    BoxWithConstraints(modifier.clipToBounds()) {
        val viewH = constraints.maxHeight.toFloat()
        val maxScroll = (count * h - viewH).coerceAtLeast(0f)
        val target = ((index + 0.5f) * h - viewH / 2f).coerceIn(0f, maxScroll)
        val scroll = remember(resetKey) { Animatable(target) }
        val glide = remember(resetKey) { Animatable(index * h) }
        val listState = remember(resetKey) {
            androidx.compose.foundation.lazy.LazyListState((target / h).toInt(), (target - (target / h).toInt() * h).toInt())
        }
        LaunchedEffect(resetKey, target) {
            scroll.animateTo(target, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 380f))
        }
        LaunchedEffect(resetKey, index) {
            glide.animateTo(index * h, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 760f))
        }
        // glcn: the list is laid out again only when the glide passes a whole row (it is placed on that row);
        // the part of a row in between is a translation of the drawn layer, read in drawing. Placing the list
        // on every frame (as before) measured it again sixty times a second, and in whole pixels, which is
        // what made the scroll judder, worst of all on slower boxes.
        val firstRow by remember(resetKey) { derivedStateOf { (scroll.value / h).toInt().coerceAtLeast(0) } }
        // Asked of the list's next layout (no forced re-measure from inside a coroutine, which is where a list that had
        // just become shorter could be read past its end).
        LaunchedEffect(listState, firstRow) { listState.requestScrollToItem(firstRow.coerceAtMost(liveCount.value), 0) }
        if (count > 0) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(rowHeight)
                    .graphicsLayer { translationY = glide.value - scroll.value; if (glassFocus) alpha = glassAlpha }
                    .then(
                        if (glassFocus) Modifier.drawBehind { drawStageFocus(StageFocus.FX, 14.mpx, focusAccent, focusPalette) }
                        // glcn: in a theme whose accent is a gradient (Brasa, Alba, Ría…) the lit row carries it, as the
                        // app's menus and buttons do — it was the one flat bar left.
                        else if (sweep != null) Modifier.clip(RoundedCornerShape(14.mpx)).background(sweep, alpha = if (active) 1f else IDLE_SWEEP_ALPHA)
                        else Modifier.clip(RoundedCornerShape(14.mpx)).background(fill),
                    ),
            )
        }
        LazyColumn(
            state = listState,
            userScrollEnabled = false,
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .height(with(density) { (viewH + h).toDp() })
                .graphicsLayer {
                    // Where the list really is (after its last layout), so a new placement and its offset land together.
                    val placed = listState.firstVisibleItemIndex * h + listState.firstVisibleItemScrollOffset
                    translationY = placed - scroll.value
                },
        ) {
            items(count) { i ->
                // Only the row that gains or loses the cursor is composed again, not every row on screen.
                val lit by remember(i) { derivedStateOf { cursor.value == i } }
                // glcn: a row the list still holds (the focused one is kept composed) can outlive a shorter list for a
                // frame; it draws nothing then rather than read past the end (the crash of 28 Oct: index 4, size 4).
                Box(Modifier.fillMaxWidth().height(rowHeight)) { if (i < liveCount.value) row(i, lit) }
            }
            // Room below the last row, so the list can always be placed on the row the glide is in.
            item { Spacer(Modifier.fillMaxWidth().height(rowHeight)) }
        }
        // glcn: the pinned row, when out of sight: a pill at the edge it went past. Only its side is read in composition.
        if (pinned != null && pinIndex in 0 until count) {
            val side by remember(resetKey, pinIndex) {
                derivedStateOf {
                    val mid = (pinIndex + 0.5f) * h - scroll.value
                    when { mid < 0f -> 1; mid > viewH -> 2; else -> 0 }
                }
            }
            val shownSide = remember { mutableIntStateOf(0) }
            if (side != 0) shownSide.intValue = side
            androidx.compose.animation.AnimatedVisibility(
                visible = side == 1,
                enter = androidx.compose.animation.fadeIn(tween(160)) + androidx.compose.animation.slideInVertically(tween(200)) { -it / 2 },
                exit = androidx.compose.animation.fadeOut(tween(140)),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.mpx),
            ) { pinned(true) }
            androidx.compose.animation.AnimatedVisibility(
                visible = side == 2,
                enter = androidx.compose.animation.fadeIn(tween(160)) + androidx.compose.animation.slideInVertically(tween(200)) { it / 2 },
                exit = androidx.compose.animation.fadeOut(tween(140)),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.mpx),
            ) { pinned(false) }
        }
    }
}

private const val PLAYING_WASH = 0.16f
/** glcn: the gradient bar while the list is not the one in use (the flat bar's 20 %). */
private const val IDLE_SWEEP_ALPHA = 0.20f

@Composable
private fun DeckChannelRow(channel: ChannelEntity, now: EpgProgrammeEntity?, playing: Boolean, lit: Boolean, showNumber: Boolean, group: String? = null) {
    val accent = stageAccent.accent
    val text by animateColorAsState(if (lit) litInk() else StageColors.Text, tween(140), label = "deckRowText")
    val sub by animateColorAsState(if (lit) litInk().copy(alpha = 0.8f) else StageColors.Muted, tween(140), label = "deckRowSub")
    Row(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 12.mpx)
            .then(
                // glcn: the playing channel — a soft accent wash over the whole row (the focus is the solid one).
                if (playing && !lit) Modifier.drawBehind {
                    drawRoundRect(accent.copy(alpha = PLAYING_WASH), cornerRadius = androidx.compose.ui.geometry.CornerRadius(14.mpx.toPx()))
                } else Modifier,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.mpx),
    ) {
        if (showNumber) {
            Text(channel.number?.toString().orEmpty(), style = stageText(17, 700), color = sub, maxLines = 1, modifier = Modifier.width(50.mpx))
        }
        // glcn: the lit row is the solid accent — the logo goes on it as on any focused fill.
        androidx.compose.runtime.CompositionLocalProvider(tv.own.owntv.ui.components.LocalLogoInk provides (if (lit) litInk() else null)) {
            ChannelLogoTile(logoUrl = channel.displayLogoUrl, modifier = Modifier.width(72.mpx).height(48.mpx), fill = Color.Transparent) { }
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.mpx)) {
                if (playing) tv.own.owntv.glcn.EqualizerBars(if (lit) litInk() else accent, Modifier.size(18.mpx))
                Text(ProviderTags.displayName(channel.name), style = stageText(20, if (playing) 800 else 700), color = text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                // glcn: in the search's results, the group the channel is in.
                if (group != null) Text(group, style = stageText(14, 600), color = sub, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            }
            if (now != null) {
                Text(now.title, style = stageText(16, 400), color = sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val span = (now.stopMs - now.startMs).coerceAtLeast(1L)
                val f = ((System.currentTimeMillis() - now.startMs).toFloat() / span).coerceIn(0f, 1f)
                Box(Modifier.padding(top = 5.mpx).fillMaxWidth(0.9f).height(3.mpx).clip(RoundedCornerShape(2.mpx)).background(sub.copy(alpha = 0.25f))) {
                    Box(Modifier.fillMaxWidth(f).height(3.mpx).background(if (lit) litInk() else accent))
                }
            }
        }
    }
}

/**
 * glcn: the deck's quick search. At rest it is a magnifier beside the list's name ([lit] when the cursor is on it);
 * OK opens the field with the TV's keyboard, and what is typed finds channels in every active playlist as it is
 * written. The keyboard's search key, or Back, gives the keys back to the list.
 */
@Composable
private fun DeckSearch(text: String, open: Boolean, lit: Boolean, wide: Boolean, onText: (String) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val field = remember { FocusRequester() }
    LaunchedEffect(open) { if (open) runCatching { field.requestFocus() } }
    val ink = if (lit && !open) litInk() else StageColors.Text
    Row(
        modifier
            .clip(RoundedCornerShape(12.mpx))
            .background(if (lit && !open) stageAccent.accent else if (wide) StageColors.Text.copy(alpha = 0.08f) else Color.Transparent)
            .padding(horizontal = 10.mpx, vertical = 6.mpx),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.mpx),
    ) {
        OwnTVIcon(OwnTVIcon.SEARCH, if (lit && !open) ink else StageColors.Muted, Modifier.size(22.mpx))
        if (wide) Box(Modifier.weight(1f)) {
            if (text.isEmpty()) Text(stringResource(R.string.glcn_deck_search), style = stageText(20, 500), color = StageColors.Muted, maxLines = 1)
            androidx.compose.foundation.text.BasicTextField(
                value = text, onValueChange = onText, singleLine = true, enabled = open,
                textStyle = stageText(20, 700).copy(color = ink),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(stageAccent.accent),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { onDone() }, onDone = { onDone() }),
                modifier = Modifier.fillMaxWidth().focusRequester(field),
            )
        }
    }
}

@Composable
private fun DeckChips(chips: List<Pair<Long, String>>, activeId: Long, cursor: Int, colors: Map<Long, Color> = emptyMap()) {
    val appAccent = stageAccent.accent
    // Whole names on one row that slides to the chip under the cursor (or the active one).
    val rowState = androidx.compose.foundation.lazy.rememberLazyListState()
    val target = if (cursor >= 0) cursor else chips.indexOfFirst { it.first == activeId }.coerceAtLeast(0)
    LaunchedEffect(target) { runCatching { rowState.animateScrollToItem((target - 1).coerceAtLeast(0)) } }
    androidx.compose.foundation.lazy.LazyRow(
        state = rowState,
        userScrollEnabled = false,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.mpx),
        horizontalArrangement = Arrangement.spacedBy(8.mpx),
    ) {
        items(chips.size) { i ->
            val (id, name) = chips.getOrNull(i) ?: return@items
            val focused = i == cursor
            val on = id == activeId
            // glcn: a playlist's chip wears that playlist's own colour (its tag's); "All" the app's accent.
            val accent = colors[id] ?: appAccent
            val onChip = if (accent.luminance() > 0.55f) Color(0xFF111418) else Color.White
            val bg by animateColorAsState(
                when {
                    focused -> accent
                    on -> accent.copy(alpha = 0.22f)
                    else -> StageColors.Ink.copy(alpha = 0.06f)
                },
                tween(160), label = "deckChip",
            )
            Text(
                name,
                style = stageText(16, if (on) 800 else 600),
                color = if (focused) onChip else if (on) StageColors.Text else StageColors.Muted,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(max = 240.mpx)
                    .clip(RoundedCornerShape(50))
                    .background(bg)
                    .padding(horizontal = 14.mpx, vertical = 7.mpx),
            )
        }
    }
}

/** glcn: how much of the stage glass the panel draws: the list keeps enough to read; the detail lets more picture through. */
private const val DECK_LIST_GLASS = 0.74f
// glcn: as solid as the list — at 0.5 the schedule mixed with the subtitles of the picture behind it.
private const val DECK_DETAIL_GLASS = 0.74f

/** glcn: the accent as text on the deck's card — the theme's ink instead when the accent would vanish on it (a white accent on the light card, a near-black one on the dark). */
@Composable
private fun deckAccentInk(): Color {
    val a = stageAccent.accent
    val light = tv.own.owntv.ui.theme.LocalStagePalette.current.isLight
    val l = a.luminance()
    return if ((light && l > 0.5f) || (!light && l < 0.06f)) StageColors.Text else a
}

/** glcn: room on the channel list's left for the categories tab. */
private val DECK_TAB_ROOM = tv.own.owntv.glcn.EDGE_TAB_ROOM


/** glcn: a playlist ending within this many days says so in days, in the warning colour (as in Playlists). */
private const val PLAYLIST_SOON_DAYS = 15

/** glcn: OK held this long (key repeats, about half a second) is a long press in the deck. */
private const val OK_HOLD_REPEATS = 8

/** glcn: a group in "Manage groups": its customization key and whether it is hidden. */
private data class ManagedGroup(val id: Long, val sourceId: Long, val name: String, val key: String, val hidden: Boolean)

/** glcn: a small on/off switch: a pill that fills with the accent when on, its knob sliding across. */
@Composable
private fun DeckSwitch(on: Boolean, focused: Boolean) {
    val a = stageAccent
    val x by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, tween(160), label = "deckSwitch")
    val track = when {
        focused -> a.onAccent.copy(alpha = if (on) 0.9f else 0.35f)
        on -> a.accent
        else -> StageColors.Ink.copy(alpha = 0.18f)
    }
    val knob = if (focused && on) a.accent else Color.White
    Box(Modifier.size(52.mpx, 30.mpx).clip(RoundedCornerShape(50)).background(track).padding(3.mpx)) {
        Box(Modifier.graphicsLayer { translationX = x * 22.mpx.toPx() }.size(24.mpx).clip(RoundedCornerShape(50)).background(knob))
    }
}

/**
 * glcn: while a held ▲ ▼ runs fast through a long list, where it is: a rail down the list's right edge with a mark at
 * the cursor's place, and beside the mark a bubble with the channel's number (or its initial). Gone when the key
 * comes up.
 */
@Composable
private fun FastRunRail(visible: Boolean, index: Int, count: Int, label: String, modifier: Modifier = Modifier) {
    val shown by androidx.compose.animation.core.animateFloatAsState(if (visible) 1f else 0f, tween(if (visible) 120 else 380), label = "fastRun")
    if (shown <= 0f || count < 2) return
    val at = (index.toFloat() / (count - 1)).coerceIn(0f, 1f)
    val place by androidx.compose.animation.core.animateFloatAsState(at, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 900f), label = "fastRunAt")
    val accent = stageAccent
    BoxWithConstraints(modifier.fillMaxHeight().width(150.mpx).graphicsLayer { alpha = shown }) {
        val railH = maxHeight - FAST_BUBBLE_H
        Box(
            Modifier.align(Alignment.TopEnd).padding(top = FAST_BUBBLE_H / 2, end = 6.mpx).width(6.mpx).height(railH)
                .clip(RoundedCornerShape(3.mpx)).background(StageColors.Text.copy(alpha = 0.18f)),
        )
        Row(
            Modifier.align(Alignment.TopEnd).graphicsLayer { translationY = railH.toPx() * place },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.height(FAST_BUBBLE_H).clip(RoundedCornerShape(FAST_BUBBLE_H / 2)).background(accent.accent).padding(horizontal = 18.mpx),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = stageText(26, 800), color = accent.onAccent, maxLines = 1)
            }
            Box(Modifier.padding(start = 8.mpx).width(10.mpx).height(34.mpx).clip(RoundedCornerShape(5.mpx)).background(accent.accent))
        }
    }
}

private val FAST_BUBBLE_H = 52.mpx

/** glcn: words on the lit row — on the accent bar, the accent's own ink; on the glass focus (Glass on), the glass's. */
@Composable
internal fun litInk(): Color = if (tv.own.owntv.glcn.GlassFocus.active) tv.own.owntv.ui.theme.LocalStagePalette.current.fxText else stageAccent.onAccent

/** glcn: the glass focus on a list that is not the one being moved through — still there, quieter. */
private const val GLASS_IDLE_ALPHA = 0.35f

/** glcn: the sheet's margin above and below the lists — the categories panel reaches over it. */
private val DECK_SHEET_INSET = 20.mpx

/**
 * glcn: the playlists, each a card of its own — its colour and initial, its name, what is in it (channels, films, series)
 * and how it stands (when it ends, when it was last updated). In the player's deck and the player's categories alike.
 */
@Composable
internal fun androidx.compose.foundation.layout.ColumnScope.DeckPlaylistsPanel(
    panelLists: List<Pair<Long, String>>,
    activeChip: Long,
    offIds: Set<Long>,
    marks: Map<Long, tv.own.owntv.ui.stage.PlaylistMark>,
    shownPlaylists: List<tv.own.owntv.core.database.entity.SourceEntity>?,
    allSources: List<tv.own.owntv.core.database.entity.SourceEntity>,
    plIdx: Int,
    resetKey: Any,
) {
    // glcn: the playlists, each a card of its own: its colour and initial, its name, what is in it (channels,
    // films, series) and how it stands (when it ends, when it was last updated).
    val counts by androidx.compose.runtime.produceState<Map<Long, Triple<Int, Int, Int>>>(emptyMap(), panelLists) {
        val k = org.koin.core.context.GlobalContext.get()
        val ch = runCatching { k.get<tv.own.owntv.core.database.dao.ChannelDao>() }.getOrNull()
        val mv = runCatching { k.get<tv.own.owntv.core.database.dao.MovieDao>() }.getOrNull()
        val sr = runCatching { k.get<tv.own.owntv.core.database.dao.SeriesDao>() }.getOrNull()
        value = panelLists.filter { it.first > 0L }.associate { (id, _) ->
            id to Triple(
                ch?.let { runCatching { it.countForSourceOnce(id) }.getOrNull() } ?: 0,
                mv?.let { runCatching { it.countForSourceOnce(id) }.getOrNull() } ?: 0,
                sr?.let { runCatching { it.countForSourceOnce(id) }.getOrNull() } ?: 0,
            )
        }
    }
    val sources = remember(shownPlaylists) { shownPlaylists?.associateBy { it.id }.orEmpty() }
    Text(
        stringResource(R.string.settings_playlists),
        style = stageText(24, 800), color = StageColors.Text, maxLines = 1, softWrap = false,
        modifier = Modifier.padding(start = 14.mpx, top = 10.mpx, bottom = 14.mpx),
    )
    GlideColumn(
        count = panelLists.size,
        index = plIdx,
        rowHeight = 104.mpx,
        active = true,
        resetKey = resetKey,
        modifier = Modifier.weight(1f).fillMaxWidth(),
    ) { i, focused ->
        val (id, name) = panelLists.getOrNull(i) ?: return@GlideColumn
        val on = id == activeChip
        val switchedOff = id in offIds
        val tint by animateColorAsState(if (focused) litInk() else StageColors.Text, tween(140), label = "deckPlaylistText")
        val sub by animateColorAsState(if (focused) litInk().copy(alpha = 0.8f) else StageColors.Muted, tween(140), label = "deckPlaylistSub")
        val color = if (id > 0L) marks[id]?.shownColor ?: stageAccent.accent else stageAccent.accent
        val sep = stringResource(R.string.content_epg_bits_separator)
        // Grouped thousands ("14.734"), not a bare run of digits.
        val nf = remember { java.text.NumberFormat.getIntegerInstance() }
        val c = if (id > 0L) counts[id] else counts.filterKeys { it !in offIds }.values.takeIf { it.isNotEmpty() }?.let { v ->
            Triple(v.sumOf { it.first }, v.sumOf { it.second }, v.sumOf { it.third })
        }
        val what = c?.let { (ch, mv, sr) ->
            listOfNotNull(
                ch.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.glcn_deck_channels, it, nf.format(it)) },
                mv.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.glcn_deck_films, it, nf.format(it)) },
                sr.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.glcn_deck_series, it, nf.format(it)) },
            ).ifEmpty { listOf(pluralStringResource(R.plurals.glcn_deck_channels, 0, nf.format(0))) }.joinToString(sep)
        }
        // When it ends (soon is said in days, and in the warning colour) and when it was last updated.
        val src = sources[id]
        val expiryMs = if (id > 0L) remember(id) { tv.own.owntv.core.repository.SourceGlcnPrefs.expiry(id) } else null
        val daysLeft = expiryMs?.let { kotlin.math.floor((it - System.currentTimeMillis()) / 86_400_000.0).toInt() }
        val ends = when {
            daysLeft == null -> null
            daysLeft < 0 -> stringResource(R.string.glcn_src_expired)
            daysLeft == 0 -> stringResource(R.string.glcn_src_expires_today)
            daysLeft <= PLAYLIST_SOON_DAYS -> pluralStringResource(R.plurals.glcn_src_expires_days, daysLeft, daysLeft)
            else -> stringResource(R.string.settings_sources_expiry, java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(expiryMs)))
        }
        val src2 = src ?: allSources.firstOrNull { it.id == id }
        val synced = src2?.lastSyncAt?.let {
            stringResource(R.string.glcn_src_synced_ago, android.text.format.DateUtils.getRelativeTimeSpanString(it, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString().replaceFirstChar { ch -> ch.lowercase() })
        }
        val warn = daysLeft != null && daysLeft <= PLAYLIST_SOON_DAYS
        Row(
            Modifier.fillMaxSize().graphicsLayer { alpha = if (switchedOff && !focused) 0.5f else 1f }.padding(horizontal = 14.mpx),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.mpx),
        ) {
            // glcn: the logo chosen for the playlist (Playlists › Logo), else the service's own when the name says it
            // (Emby, Jellyfin, Plex), else its initial. A logo gets a wider tile (a wordmark is lost in a square), and
            // on a light ground or a lit row the service's version for light backgrounds.
            val logoVersion by tv.own.owntv.core.repository.SourceGlcnPrefs.version.collectAsState()
            val chosenLogo = if (id > 0L) remember(id, logoVersion) { tv.own.owntv.core.repository.SourceGlcnPrefs.logo(id) } else null
            val context = androidx.compose.ui.platform.LocalContext.current
            val lightGround = focused || tv.own.owntv.ui.theme.LocalStagePalette.current.isLight
            val serviceLogo = if (id > 0L && chosenLogo == null) remember(name, lightGround) { tv.own.owntv.ui.stage.sourceLogoRes(context, name, light = lightGround) } else 0
            val hasLogo = chosenLogo != null || serviceLogo != 0
            Box(
                Modifier.size(width = if (hasLogo) 104.mpx else 52.mpx, height = 52.mpx).clip(RoundedCornerShape(14.mpx))
                    .background(if (focused) litInk().copy(alpha = 0.18f) else color.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    chosenLogo != null -> tv.own.owntv.glcn.PlaylistLogoImage(chosenLogo, Modifier.padding(8.mpx).fillMaxSize())
                    serviceLogo != 0 -> androidx.compose.foundation.Image(
                        androidx.compose.ui.res.painterResource(serviceLogo), contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit, modifier = Modifier.padding(8.mpx).fillMaxSize(),
                    )
                    id > 0L -> Text(name.trim().take(1).uppercase(), style = stageText(24, 800), color = if (focused) litInk() else color)
                    else -> OwnTVIcon(OwnTVIcon.LIVE_TV, if (focused) litInk() else color, Modifier.size(26.mpx))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(name, style = stageText(20, if (on) 800 else 700), color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                if (what != null) Text(what, style = stageText(15, 600), color = sub, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                val state = listOfNotNull(if (switchedOff) stringResource(R.string.glcn_pl_off) else null, ends, synced).joinToString(sep)
                if (state.isNotEmpty()) Text(
                    state, style = stageText(14, if (warn) 700 else 500),
                    color = if (warn && !focused) Color(0xFFD9822B) else sub, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false,
                )
            }
            if (on) OwnTVIcon(OwnTVIcon.CHECK, tint, Modifier.size(22.mpx))
        }
    }
}

/** glcn: what the playlists panel needs, for a screen other than the deck (the player's categories). */
internal class DeckPlaylists(
    val shown: List<tv.own.owntv.core.database.entity.SourceEntity>,
    /** "All" first, then each playlist shown, then those switched off (so they can be switched back on here). */
    val panelLists: List<Pair<Long, String>>,
    val activeChip: Long,
    val offIds: Set<Long>,
    val marks: Map<Long, tv.own.owntv.ui.stage.PlaylistMark>,
    val allSources: List<tv.own.owntv.core.database.entity.SourceEntity>,
)

/** glcn: the playlists panel's data, or null with one playlist (nothing to pick). */
@Composable
internal fun rememberDeckPlaylists(playlists: tv.own.owntv.features.live.CategoryPlaylists?): DeckPlaylists? {
    val many = playlists?.takeIf { it.playlists.size > 1 }
    val allText = stringResource(R.string.content_all_playlists_short)
    val offIds by tv.own.owntv.core.repository.SourceGlcnPrefs.disabled.collectAsState()
    val allSources by androidx.compose.runtime.produceState<List<tv.own.owntv.core.database.entity.SourceEntity>>(emptyList()) {
        runCatching {
            val k = org.koin.core.context.GlobalContext.get()
            val pid = k.get<tv.own.owntv.core.settings.SettingsRepository>().activeProfileId.first()
            k.get<tv.own.owntv.core.database.dao.SourceDao>().observeForProfile(pid).collect { value = it }
        }
    }
    many ?: return null
    val chips = remember(many.playlists, allText) { listOf(-1L to allText) + many.playlists.map { p -> p.id to p.name } }
    val marks = remember(many.playlists) {
        many.playlists.withIndex().associate { (i, s) -> s.id to tv.own.owntv.ui.stage.PlaylistMark.forSource(s.id, s.name, i) }
    }
    val panelLists = remember(chips, allSources, offIds) {
        chips + allSources.filter { it.id in offIds && chips.none { c -> c.first == it.id } }.map { it.id to it.name }
    }
    return DeckPlaylists(many.playlists, panelLists, many.activeId.takeIf { it > 0L } ?: -1L, offIds, marks, allSources)
}
