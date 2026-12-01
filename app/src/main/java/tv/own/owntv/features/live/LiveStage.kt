package tv.own.owntv.features.live

import tv.own.owntv.glcn.edgeGive
import tv.own.owntv.glcn.groupGlyph
import tv.own.owntv.ui.theme.stageTone
import tv.own.owntv.ui.theme.stageShadow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import androidx.compose.foundation.layout.offset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import tv.own.owntv.R
import tv.own.owntv.core.database.entity.ChannelEntity
import tv.own.owntv.core.epg.displayLogoUrl
import tv.own.owntv.core.live.EpgNowNext
import tv.own.owntv.core.live.ProviderName
import tv.own.owntv.core.live.ProviderTags
import tv.own.owntv.core.parser.EpgDetails
import tv.own.owntv.core.parser.XtEpgEntry
import tv.own.owntv.features.home.timeLeftText
import tv.own.owntv.ui.components.ChannelLogoTile
import tv.own.owntv.ui.components.OwnTVIcon
import tv.own.owntv.ui.components.OwnTVSpinner
import tv.own.owntv.ui.components.trapVerticalFocusExit
import tv.own.owntv.ui.format.rememberSystemTimeFormatter
import tv.own.owntv.ui.stage.shownColor
import tv.own.owntv.ui.stage.PlaylistMark
import tv.own.owntv.ui.stage.StageGroupLabel
import tv.own.owntv.ui.stage.StageLiveBadge
import tv.own.owntv.ui.stage.StagePlaylistMark
import tv.own.owntv.ui.stage.StageProgress
import tv.own.owntv.ui.stage.StageRow
import tv.own.owntv.ui.stage.StageSearchField
import tv.own.owntv.ui.stage.StageSheetItem
import tv.own.owntv.ui.stage.StageSpecChip
import tv.own.owntv.ui.stage.StageSurface
import tv.own.owntv.ui.stage.StageTag
import tv.own.owntv.ui.stage.drawBoxShadow
import tv.own.owntv.ui.stage.drawInnerRing
import tv.own.owntv.ui.stage.stageGlass
import tv.own.owntv.ui.stage.stageSelectedBar
import tv.own.owntv.ui.theme.StageColors
import tv.own.owntv.ui.theme.StageRadii
import tv.own.owntv.ui.theme.mpx
import tv.own.owntv.ui.theme.mpxSp
import tv.own.owntv.ui.theme.stageAccent
import tv.own.owntv.ui.theme.stageText

/*
 * Live TV in the Stage design: the header, the channel rows, the stage on the right,
 * and the category list as a sheet (Stage layout) or a column (Separate panels). LiveScreen owns the
 * state and the focus plumbing; these only draw.
 */

private val Tabular = "tnum"

/** "Live TV" 46/800, then the crumb: "‹ **Sky Cinema** · 9 channels" (no ‹ when the column is on screen). */
@Composable
internal fun LiveHeader(category: String, count: Int?, showChevron: Boolean, modifier: Modifier = Modifier, showTitle: Boolean = true) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(22.mpx), verticalAlignment = Alignment.Bottom) {
        // glcn: Cinematic leaves the section's name to the menu (it stood again, large, in the middle of the page).
        if (showTitle) Text(stringResource(R.string.common_nav_live_tv), style = stageText(46, 800, (-1).mpxSp), color = StageColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(
            Modifier.padding(bottom = 3.mpx),
            horizontalArrangement = Arrangement.spacedBy(12.mpx),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showChevron) OwnTVIcon(OwnTVIcon.CHEVRON_LEFT, StageColors.Muted, Modifier.size(20.mpx))
            Text(
                category, style = stageText(20, 700), color = stageAccent.ink,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            if (count != null) Text(
                "· " + pluralStringResource(R.plurals.content_live_channel_count, count, count),
                style = stageText(20, 500), color = StageColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * `.chrow`: 84 high, 20 padding, 18 gap — number (50, right-aligned, 20/600 dim), white logo plate
 * 76×54, name 22/700, "programme · time left" 17 muted (the time part at 60%), a 300×4 progress line;
 * then the provider tags, ↺ for catch-up, ♥ when a favourite, and the playlist mark. Focused = FX.
 * [trailing] replaces that end group (the player's History sheet shows when each was watched).
 */
@Composable
internal fun LiveStageRow(
    channel: ChannelEntity,
    name: ProviderName,
    now: XtEpgEntry?,
    nowTitle: String?,
    isFavorite: Boolean,
    showNumber: Boolean,
    mark: PlaylistMark?,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    nowMs: Long = System.currentTimeMillis(),
    trailing: (@Composable () -> Unit)? = null,
    /** glcn: what follows on this channel — shown under the programme on the focused row only. */
    next: XtEpgEntry? = null,
    /** glcn: the logo on its glass tile (TV en directo's page); the lists over the video draw it bare. */
    logoTile: Boolean = true,
) {
    val formatTime = rememberSystemTimeFormatter()
    StageRow(
        onClick = onClick,
        onLongClick = onLongClick,
        // glcn: the row grows with a larger text size (Settings › Fonts), so its three lines still fit.
        height = 82.mpx * tv.own.owntv.ui.theme.LocalUiFontScaleFactor.current.coerceAtLeast(1f),
        modifier = modifier.fillMaxWidth().onFocusChanged { if (it.hasFocus) onFocus() },
    ) { focused ->
        if (showNumber) {
            // glcn: the number quieter — the logo and the name carry the row.
            Text(
                channel.number?.toString().orEmpty(),
                style = stageText(17, 600).copy(textAlign = TextAlign.End, fontFeatureSettings = Tabular),
                color = if (focused) stageTone(Color(0xFFE6F2EE), StageColors.FxLine) else StageColors.Dim.copy(alpha = 0.7f),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(40.mpx),
            )
        }
        // glcn: every logo on the same rounded glass tile, one size — "1" and "2" no longer tower over the others.
        // glcn: on the focused row the logo knows the row's fill from the surface (LocalLogoInk).
        LivePlate(channel.displayLogoUrl, 80.mpx, 56.mpx, radius = 14.mpx, tile = logoTile)
        Box(Modifier.weight(1f)) {
        // glcn: on the focused row, the channel's logo peeks in faint and grey on the right, behind the words (Ghosts).
        if (focused) tv.own.owntv.glcn.GhostLogo(
            channel.displayLogoUrl,
            Modifier.align(Alignment.CenterEnd).offset(x = LIVE_GHOST_W * 0.25f).size(LIVE_GHOST_W, 76.mpx),
            alpha = tv.own.owntv.glcn.Ghosts.ALPHA_STRONG,
        )
        // glcn: the lines that fit the row, centred; a line that would be cut (a large font or a bigger interface
        // size) is left out — "what's next" first — instead of drawn half off the row.
        FitLines(Modifier.fillMaxWidth().align(Alignment.CenterStart)) {
            Text(name.name, style = stageText(20, 700), color = if (focused) StageColors.FxText else StageColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val title = now?.title ?: nowTitle
            if (title != null) {
                Spacer(Modifier.height(1.mpx))
                Text(
                    title, style = stageText(16, 400), color = if (focused) StageColors.FxLine else StageColors.Muted,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            // glcn: the focused row also says what comes next, so two channels can be compared without looking right.
            if (focused && next != null) {
                Spacer(Modifier.height(2.mpx))
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontFeatureSettings = Tabular)) { append(formatTime(next.startMs)) }
                        append("  ")
                        append(next.title)
                    },
                    style = stageText(14, 500), color = StageColors.FxLine.copy(alpha = 0.75f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        }
        if (trailing != null) trailing()
        else Row(horizontalArrangement = Arrangement.spacedBy(10.mpx), verticalAlignment = Alignment.CenterVertically) {
            name.tags.forEach { StageTag(it) }
            if (channel.catchup) OwnTVIcon(OwnTVIcon.REWIND, StageColors.Dim, Modifier.size(22.mpx))
            if (isFavorite) OwnTVIcon(OwnTVIcon.FAVORITE, stageAccent.ink, Modifier.size(22.mpx), filled = true)
            mark?.let { StagePlaylistMark(it) }
            // glcn: how much is left as a small ring with the minutes in it, instead of a cut-off "quedan …" and a thin line.
            if (now != null) TimeLeftRing(progressOf(now, nowMs), minutesLeft(now, nowMs), focused)
        }
    }
}

/**
 * glcn: a column that keeps only the children that fit its height whole, in order (a later one that would be cut is
 * dropped with all after it), and centres those it keeps.
 */
@Composable
private fun FitLines(modifier: Modifier, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content, modifier) { measurables, c ->
        val loose = c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)
        val placeables = measurables.map { it.measure(loose) }
        var used = 0
        val kept = placeables.takeWhile { p -> (used + p.height <= c.maxHeight).also { if (it) used += p.height } }
        val w = c.maxWidth.takeIf { it != androidx.compose.ui.unit.Constraints.Infinity } ?: (kept.maxOfOrNull { it.width } ?: 0)
        val h = used.coerceIn(c.minHeight, c.maxHeight)
        layout(w, h) {
            var y = (h - used) / 2
            kept.forEach { it.placeRelative(0, y); y += it.height }
        }
    }
}

/** glcn: a 44 ring filling as the programme runs, the minutes left in it ("56'", "2h"). */
@Composable
private fun TimeLeftRing(progress: Float, minutes: Long, focused: Boolean) {
    val track = if (focused) StageColors.FxLine.copy(alpha = 0.25f) else StageColors.Dim.copy(alpha = 0.3f)
    val fill = if (focused) StageColors.FxText else stageAccent.accent
    Box(Modifier.size(40.mpx), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val w = 3.5f * density
            val inset = w / 2
            val size = androidx.compose.ui.geometry.Size(this.size.width - w, this.size.height - w)
            val tl = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(track, 0f, 360f, false, tl, size, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
            drawArc(fill, -90f, 360f * progress, false, tl, size, style = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }
        val label = if (minutes >= 60) "${minutes / 60}h" else "$minutes'"
        Text(label, style = stageText(12, 700).copy(fontFeatureSettings = Tabular), color = if (focused) StageColors.FxText else StageColors.Muted, maxLines = 1)
    }
}

/**
 * `.plate`: the logo, radius 12 (the guide's 10). Transparent logos keep their transparency; only one
 * that would be unreadable on the dark UI gets a plate ([ChannelLogoTile]). A white plate under every
 * logo made white-ink logos (Sky) vanish.
 */
@Composable
internal fun LivePlate(
    logoUrl: String?,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    radius: androidx.compose.ui.unit.Dp = StageRadii.Plate,
    tile: Boolean = true,
    /** glcn: the brightness of what is behind the logo when it is not the page (the focused row's accent fill). */
    behind: Float? = null,
) {
    // glcn: a visible glass tile with the logo set inside it (room on every side), so every channel's logo reads the same
    // size — a bare "1" or "2" filled its whole box and towered over the others.
    val light = tv.own.owntv.ui.theme.LocalStagePalette.current.isLight
    Box(
        Modifier.size(width, height).then(
            if (!tile) Modifier else Modifier.clip(RoundedCornerShape(radius))
                .background(if (light) Color.Black.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.07f))
                .border(1.mpx, if (light) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.08f), RoundedCornerShape(radius)),
        ),
        contentAlignment = Alignment.Center,
    ) {
        ChannelLogoTile(logoUrl = logoUrl, modifier = Modifier.fillMaxSize().padding(horizontal = width * 0.16f, vertical = height * 0.18f), fill = Color.Transparent, surfaceLuminance = behind ?: if (light) 0.9f else 0.02f) {
            OwnTVIcon(OwnTVIcon.LIVE_TV, tint = StageColors.Dim, modifier = Modifier.align(Alignment.Center).size(height * 0.5f))
        }
    }
}

internal fun minutesLeft(p: XtEpgEntry, nowMs: Long = System.currentTimeMillis()): Long =
    ((p.stopMs - nowMs).coerceAtLeast(0) + 59_999) / 60_000

internal fun progressOf(p: XtEpgEntry, nowMs: Long = System.currentTimeMillis()): Float {
    val span = (p.stopMs - p.startMs).coerceAtLeast(1)
    return ((nowMs - p.startMs).toFloat() / span).coerceIn(0f, 1f)
}

/**
 * The wall clock, ticking on each minute boundary. A row's time left and progress read the clock only
 * when it recomposes, and a row whose programme has not changed is skipped — so without a ticking
 * input they freeze at the moment the list was drawn.
 */
@Composable
internal fun rememberMinuteClock(): Long {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000 - (System.currentTimeMillis() % 60_000))
            nowMs = System.currentTimeMillis()
        }
    }
    return nowMs
}

/** "18:45 – 20:30 · Horror · 2026 · FSK 16": the time range, then only the details the feed carries. */
@Composable
internal fun detailsLine(now: XtEpgEntry, details: EpgDetails?): String {
    val formatTime = rememberSystemTimeFormatter()
    val length = details?.lengthMin?.let { stringResource(R.string.player_duration_minutes, it) }
    return (
        listOf(stringResource(R.string.content_live_time_range_plain, formatTime(now.startMs), formatTime(now.stopMs))) +
            details?.categoryList.orEmpty() +
            listOfNotNull(details?.year?.toString(), details?.rating, length)
        ).joinToString(" · ")
}

/**
 * The stage (`cLiveStage`): the preview video (16:9, radius 28) with the LIVE badge, the stream facts
 * and the channel in the lower corner; below it the programme title 42/800, the details line, the
 * progress and time left, the synopsis, and what is on next (accent time) and later. ▶ from the list
 * enters next / later ([scheduleFocus]); OK on one opens it through [onOpenProgramme].
 */
@Composable
internal fun LiveStagePane(
    channel: ChannelEntity?,
    channelName: String?,
    nowNext: EpgNowNext?,
    previewEngine: tv.own.owntv.player.LivePreviewEngine,
    showVideo: Boolean,
    singleSessionBlocked: Boolean,
    scheduleFocus: FocusRequester,
    onOpenProgramme: (XtEpgEntry) -> Unit,
    onBackToList: () -> Unit,
    modifier: Modifier = Modifier,
    /** glcn: the channel's guide rows (with their pictures), for the pictures over what follows. */
    loadSchedule: (suspend (ChannelEntity) -> List<tv.own.owntv.core.database.entity.EpgProgrammeEntity>)? = null,
) {
    // glcn: the coming programmes' pictures, read once the cursor rests on a channel (not while it races past).
    // Null while it is being read: the cards then show a quiet plate, never the logo first and the picture after.
    val laterArt by androidx.compose.runtime.produceState<Map<Long, String>?>(null, channel?.id) {
        value = null
        val ch = channel ?: return@produceState
        val load = loadSchedule ?: return@produceState
        kotlinx.coroutines.delay(LATER_ART_SETTLE_MS)
        value = runCatching { load(ch) }.getOrDefault(emptyList())
            .mapNotNull { r -> r.imageUrl?.takeIf { it.isNotBlank() }?.let { r.startMs to it } }.toMap()
    }
    val channelLogo = channel?.displayLogoUrl?.takeIf { it.isNotBlank() }
    val previewState by previewEngine.state.collectAsStateWithLifecycle()
    val streamChips by previewEngine.streamChips.collectAsStateWithLifecycle()
    val playing = showVideo && previewState != tv.own.owntv.player.LivePreviewEngine.State.ERROR &&
        previewState != tv.own.owntv.player.LivePreviewEngine.State.IDLE
    val loading = showVideo && previewState == tv.own.owntv.player.LivePreviewEngine.State.LOADING
    val videoR = 28.mpx
    val videoShadow = tv.own.owntv.ui.theme.stageShadow(0.55f)
    // glcn: [tv.own.owntv.glcn.LivePaneLayout.FICHA] — the programme's page first (title, a long synopsis, what follows)
    // with the video small in its top right corner; the older layout keeps the big video on top.
    val ficha = tv.own.owntv.glcn.LivePaneLayout.FICHA
    // glcn: Ficha — a programme the guide gives no picture is looked up once (cached) by its title, so the video box
    // still shows something of it; only after the focus has settled on the channel.
    val artResolver: tv.own.owntv.core.metadata.ProgrammeArtResolver = org.koin.compose.koinInject()
    val nowTitle = nowNext?.now?.title
    androidx.compose.runtime.LaunchedEffect(nowNext?.nowDetails?.imageUrl) { nowNext?.nowDetails?.imageUrl?.takeIf { it.isNotBlank() }?.let { tv.own.owntv.glcn.FanartAmbient.url = it } }
    val lentArt by androidx.compose.runtime.produceState<String?>(null, nowTitle, ficha) {
        value = null
        val t = nowTitle?.takeIf { ficha && it.isNotBlank() } ?: return@produceState
        if (!nowNext?.nowDetails?.imageUrl.isNullOrBlank()) return@produceState
        kotlinx.coroutines.delay(500)
        value = runCatching { artResolver.detailsFor(t, nowNext?.nowDetails?.categories) }.getOrNull()?.backdropUrl
        // glcn: shared with the screen, so the lent picture is the ambient backdrop too, not only in the video box.
        tv.own.owntv.glcn.LentLiveArt.set(t, value)
    }
    @Composable
    fun Video(videoModifier: Modifier) {
        Box(
            videoModifier
                .aspectRatio(16f / 9f)
                .drawBehind {
                    drawBoxShadow(videoShadow, 80.mpx.toPx(), videoR.toPx(), dy = 30.mpx.toPx())
                }
                .clip(RoundedCornerShape(videoR))
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            // glcn: until the video plays — and while a new channel loads — the frame holds the channel's logo alone;
            // the programme's picture is already the screen's backdrop.
            // glcn: a TextureView — drawn with the page, so it follows the section's entrance; a SurfaceView's hole stayed
            // where the entrance left it, a black band behind the page until the preview was rebuilt.
            if (playing) tv.own.owntv.player.ExoPreviewSurface(engine = previewEngine, modifier = Modifier.fillMaxSize(), useTextureView = true)
            // glcn: Ficha — until the video plays (or with the preview off) the box shows the programme's picture, not a
            // black frame with the channel's number.
            val still = (nowNext?.nowDetails?.imageUrl?.takeIf { it.isNotBlank() } ?: lentArt)?.takeIf { ficha && (!playing || loading) }
            if (still != null) {
                tv.own.owntv.ui.components.ProgrammeArt(url = still, modifier = Modifier.fillMaxSize(), tolerance = 10f)
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.45f), 0.5f to Color.Transparent)))
            } else if (channel != null && (!playing || loading)) {
                // The channel's logo, large and soft toward the right — you can tell which channel it is
                // without it competing with the programme.
                if (loading) Box(Modifier.fillMaxSize().background(Color.Black))
                ChannelLogoTile(
                    logoUrl = channel.displayLogoUrl,
                    modifier = (if (ficha) Modifier.align(Alignment.Center).fillMaxWidth(0.34f).fillMaxHeight(0.34f) else Modifier.align(Alignment.CenterEnd).padding(end = 28.mpx).fillMaxWidth(0.62f).fillMaxHeight(0.62f)).graphicsLayer { alpha = if (ficha) 0.5f else 0.34f },
                    fill = Color.Transparent, surfaceLuminance = 0.02f,
                ) { OwnTVIcon(OwnTVIcon.LIVE_TV, tint = StageColors.Dim, modifier = Modifier.size(56.mpx)) }
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.55f), 0.5f to Color.Transparent)))
            }
            if (loading) OwnTVSpinner(sizeDp = 28)
            // `.shade`: black 72% at the bottom, clear by 42% up — a video-sized gradient, one pass.
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.58f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.72f))))
            Box(Modifier.fillMaxSize().drawBehind { drawInnerRing(Color.White.copy(alpha = 0.08f), 1.mpx.toPx(), videoR.toPx()) })
            if (channel != null) {
                // glcn: the live badge only on a programme that is really live (a match, a "DIRECTO" broadcast), as
                // before — not on every channel.
                val reallyLive = nowTitle?.let { t -> tv.own.owntv.core.live.SportsNow.displayTitle(t) != t } ?: false
                if (reallyLive) Box(Modifier.align(Alignment.TopStart).padding(start = 24.mpx, top = 22.mpx)) { StageLiveBadge(stringResource(R.string.player_live)) }
                if (playing && streamChips.isNotEmpty()) {
                    // glcn: at the foot, level with the channel's name — at the top right they sat over the channel's own
                    // on-screen logo.
                    Row(Modifier.align(Alignment.BottomEnd).padding(end = 22.mpx, bottom = 24.mpx), horizontalArrangement = Arrangement.spacedBy(6.mpx)) {
                        // Three facts — quality, frame rate, sound: the
                        // engine's aspect ratio ("16:9") and declared bitrate ("4.2 Mbps") are left out.
                        streamChips.filterNot { it.contains(':') || it.endsWith("Mbps") }.forEach { StageSpecChip(it) }
                    }
                }
                Row(
                    Modifier.align(Alignment.BottomStart).padding(start = 26.mpx, bottom = 22.mpx),
                    horizontalArrangement = Arrangement.spacedBy(14.mpx),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    channel.number?.takeIf { tv.own.owntv.glcn.LocalShowChannelNumbers.current }?.let { Text(it.toString(), style = stageText(30, 800), color = stageAccent.ink, maxLines = 1) }
                    Text(channelName.orEmpty(), style = stageText(24, 700), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (singleSessionBlocked && !playing) {
                Text(
                    stringResource(R.string.content_preview_single_stream),
                    style = stageText(15, 700), color = Color.White,
                    modifier = Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(8.mpx)).padding(horizontal = 12.mpx, vertical = 6.mpx),
                )
            }
        }
    }
    @Composable
    fun Info(infoModifier: Modifier, tall: Boolean, showTop: Boolean = true, showSchedule: Boolean = true, rowSchedule: Boolean = false) {
        val now = nowNext?.now
        val clockMs = rememberMinuteClock()
        Box(infoModifier) {
        Column(Modifier.fillMaxWidth().then(if (tall || rowSchedule) Modifier.fillMaxHeight() else Modifier).padding(start = 4.mpx, end = 4.mpx, top = if (tall || !showTop) 0.mpx else if (rowSchedule) 22.mpx else 34.mpx)) {
        if (showTop) Row(Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            if (now != null) {
                if (!tall) Text(tv.own.owntv.glcn.guideTitle(now.title, now.sourceId), style = stageText(if (rowSchedule) 30 else 42, 800, (-0.5).mpxSp), color = StageColors.Text, maxLines = if (rowSchedule) 1 else 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(
                        detailsLine(now, nowNext.nowDetails).takeIf { it.isNotBlank() },
                        // glcn: Ficha — the time left sits with the times, not alone at the end of the bar.
                        timeLeftText(minutesLeft(now, clockMs)).takeIf { rowSchedule },
                        tv.own.owntv.ui.components.rememberTmdbRating(now.title, nowNext.nowDetails?.categories),
                    ).joinToString("  ·  "),
                    style = stageText(if (rowSchedule) 17 else 19, 400), color = StageColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = if (tall) 0.mpx else if (rowSchedule) 6.mpx else 8.mpx, bottom = if (rowSchedule) 12.mpx else 16.mpx),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.mpx)) {
                    StageProgress(progressOf(now, clockMs), Modifier.weight(1f))
                    if (!rowSchedule) Text(timeLeftText(minutesLeft(now, clockMs)), style = stageText(17, 400).copy(fontFeatureSettings = Tabular), color = StageColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        }
        // glcn: the synopsis runs the full width.
        val resolver: tv.own.owntv.core.metadata.ProgrammeArtResolver = org.koin.compose.koinInject()
        val lentOverview by androidx.compose.runtime.produceState<String?>(null, now?.title) {
            value = null
            val n = now ?: return@produceState
            if (!n.description.isNullOrBlank()) return@produceState
            kotlinx.coroutines.delay(300)
            value = runCatching { resolver.detailsFor(n.title, null) }.getOrNull()?.overview
        }
        // glcn: without the genres some guides repeat in brackets at the start (the line above already has them).
        if (showTop) (now?.description?.takeIf { it.isNotBlank() }?.let { tv.own.owntv.glcn.SynopsisText.withoutGenres(it, nowNext?.nowDetails?.categories) }?.takeIf { it.isNotBlank() } ?: lentOverview)?.let {
            tv.own.owntv.features.shell.components.DriftingSynopsis(
                it,
                sourceId = now?.sourceId ?: 0L,
                modifier = Modifier.padding(top = 14.mpx).then(if (rowSchedule) Modifier.weight(1f) else if (tall) Modifier.weight(1f, fill = false) else Modifier), // glcn: Ficha — the synopsis takes all the room down to the cards at the foot
                // glcn: Ficha — a little smaller and as many lines as the room under the video holds, so it reads at once.
                style = if (rowSchedule) stageText(17, 400).copy(lineHeight = (17 * 1.4f).mpxSp) else stageText(19, 400).copy(lineHeight = (19 * 1.55f).mpxSp),
                color = stageTone(Color(0xFFCCD6D2), StageColors.Body),
                lines = if (tall) 6 else if (rowSchedule) 12 else 3,
            )
        }
        val next = nowNext?.next
        // glcn: what follows, several — the next one and the two after it.
        // glcn: a guide listing one programme twice (same start, same title) shows it once.
        val later = nowNext?.upcoming.orEmpty()
            .filterNot { next != null && it.startMs == next.startMs && it.title == next.title }
            .distinctBy { it.startMs to it.title }
            .take(if (tall || !showTop) 4 else 2)
        if (showSchedule && next != null) {
            // ◀ from what follows goes back to the channel it belongs to, not to whatever lies to the left.
            val back = Modifier.onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionLeft) { onBackToList(); true } else false
            }
            if (rowSchedule) {
                // glcn: Ficha — what follows in one row across the column, so the picture under it stays in view.
                Row(
                    Modifier.fillMaxWidth().padding(top = if (showTop) 18.mpx else 0.mpx).focusGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.mpx),
                ) {
                    LiveScheduleItem(next, accentTime = true, onClick = { onOpenProgramme(next) }, modifier = Modifier.weight(1f).focusRequester(scheduleFocus).then(back), chip = true, art = laterArt?.get(next.startMs), logo = channelLogo.takeIf { laterArt != null }, withArt = loadSchedule != null)
                    later.take(2).forEach { l ->
                        LiveScheduleItem(l, accentTime = false, onClick = { onOpenProgramme(l) }, modifier = Modifier.weight(1f), chip = true, art = laterArt?.get(l.startMs), logo = channelLogo.takeIf { laterArt != null }, withArt = loadSchedule != null)
                    }
                }
            } else Column(
                Modifier
                    .padding(top = if (showTop) 14.mpx else 0.mpx)
                    .offset(x = (-12).mpx)
                    .focusGroup(),
            ) {
                LiveScheduleItem(next, accentTime = true, onClick = { onOpenProgramme(next) }, modifier = Modifier.focusRequester(scheduleFocus).then(back))
                later.forEach { l ->
                    LiveScheduleItem(l, accentTime = false, onClick = { onOpenProgramme(l) }, modifier = back)
                }
            }
        }
        }
        }
    }
    if (ficha) {
        // glcn: the video across the whole column at the top; under it, full width, the title, the details, a longer
        // synopsis and what follows in one row — the programme's picture shows through at the bottom.
        Column(modifier.fillMaxHeight().padding(bottom = 70.mpx)) { // glcn: the cards lower, nearer the foot (the hints fade after a moment)
            // glcn: the video a little narrower (and so lower), centred over the text — the synopsis keeps its room.
            Video(Modifier.align(Alignment.CenterHorizontally).fillMaxWidth(tv.own.owntv.glcn.LivePaneLayout.FICHA_VIDEO_W))
            // The details take what is left under the video: the synopsis gives way (and drifts) so what follows
            // is always on screen above the key hints.
            Info(Modifier.fillMaxWidth().weight(1f), tall = false, rowSchedule = true)
        }
    } else {
        Column(modifier) {
            Video(Modifier.fillMaxWidth())
            Info(Modifier.fillMaxWidth(), tall = false)
        }
    }
}

/**
 * One "20:30  Kingdom of the Planet of the Apes" entry under the stage, 18 px. Next has the accent
 * time and full-colour title, later is muted. Focused = FILLED.
 */
@Composable
private fun LiveScheduleItem(
    p: XtEpgEntry, accentTime: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, chip: Boolean = false,
    /** glcn: the programme's picture over the chip (the channel's logo stands in when there is none). */
    art: String? = null, logo: String? = null, withArt: Boolean = false,
) {
    val formatTime = rememberSystemTimeFormatter()
    val a = stageAccent
    val cardR = tv.own.owntv.glcn.WindowLook.card(12.mpx)  // glcn (new windows): the common card corner
    StageSurface(
        onClick = onClick, radius = cardR, modifier = modifier,
        // glcn: as a chip (Ficha's row of what follows) it sits on a faint glass pill.
        idle = if (chip) Modifier.background(StageColors.ControlFill, RoundedCornerShape(cardR)) else Modifier,
    ) { focused ->
        // glcn: with pictures, the picture fills the card (wide, so it stays low) with the time and title over its foot —
        // big enough to see, short enough that the synopsis above keeps its lines.
        if (chip && withArt) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(LATER_CARD_RATIO).clip(RoundedCornerShape(cardR)).background(StageColors.Ink.copy(alpha = 0.06f)),
            ) {
                // glcn: the focused card is plain to see — the picture covers the surface's own focus fill, so a ring
                // in the accent with a white edge inside it is drawn over the picture.
                if (art != null) coil3.compose.AsyncImage(model = art, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else if (logo != null) coil3.compose.AsyncImage(
                    model = logo, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.mpx).fillMaxWidth(0.4f).aspectRatio(2f),
                )
                Column(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth()
                        .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))))
                        .padding(start = 10.mpx, end = 10.mpx, top = 22.mpx, bottom = 7.mpx),
                ) {
                    Text(formatTime(p.startMs), style = stageText(14, 800).copy(fontFeatureSettings = Tabular), color = if (accentTime) Color(0xFF8FD3FF) else Color.White.copy(alpha = 0.85f), maxLines = 1)
                    Text(p.title, style = stageText(15, 600), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (focused) {
                    Box(Modifier.matchParentSize().border(4.mpx, a.accent, RoundedCornerShape(cardR)))
                    Box(Modifier.matchParentSize().padding(4.mpx).border(1.5.mpx, Color.White.copy(alpha = 0.85f), RoundedCornerShape(cardR - 3.mpx)))
                }
            }
            return@StageSurface
        }
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontFeatureSettings = Tabular, color = if (focused) a.onAccent else if (accentTime) a.accent else StageColors.Muted)) {
                    append(formatTime(p.startMs))
                }
                append("  ")
                append(p.title)
            },
            style = stageText(18, 400), color = if (focused) a.onAccent else if (accentTime) StageColors.Text else StageColors.Muted,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.mpx, vertical = 6.mpx),
        )
    }
}

private const val LATER_ART_SETTLE_MS = 350L
private const val LATER_CARD_RATIO = 2.1f

/**
 * glcn: fixed focus — every step scrolls the list so the focused channel comes back to one height
 * ([tv.own.owntv.glcn.FIXED_FOCUS_PIVOT]); the highlight, sliding with the same spring, stays put while the channels
 * pass under it. At the list's ends there is nothing to scroll and the highlight walks to the first and last rows.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
internal val fixedFocusSpec = object : androidx.compose.foundation.gestures.BringIntoViewSpec {
    override val scrollAnimationSpec: androidx.compose.animation.core.AnimationSpec<Float>
        get() = if (tv.own.owntv.glcn.SmoothScroll.still) androidx.compose.animation.core.snap()
        else androidx.compose.animation.core.spring(
            dampingRatio = if (tv.own.owntv.ui.stage.GlcnMotion.subtle) 1f else tv.own.owntv.glcn.FIXED_FOCUS_DAMPING,
            stiffness = tv.own.owntv.glcn.FIXED_FOCUS_STIFFNESS,
        )
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        if (tv.own.owntv.glcn.ListWheel.active) return 0f
        return offset - (containerSize - size).coerceAtLeast(0f) * tv.own.owntv.glcn.FIXED_FOCUS_PIVOT
    }
}

/** glcn: Live TV's channel list — fixed focus when asked for (Settings › Layout), else scrolling at its edges. */
internal val channelListSpec: androidx.compose.foundation.gestures.BringIntoViewSpec
    @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
    get() = if (tv.own.owntv.glcn.ListFocusPref.fixed) fixedFocusSpec else edgeScrollSpec

/** Scroll only as far as the focused item, plus one row of room, needs (the TV default pins it a third down). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
internal val edgeScrollSpec = object : androidx.compose.foundation.gestures.BringIntoViewSpec {
    // glcn: the channel lists move with a little give (SmoothScroll.elasticAnimation).
    override val scrollAnimationSpec: androidx.compose.animation.core.AnimationSpec<Float> get() = tv.own.owntv.glcn.SmoothScroll.elasticAnimation
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        // glcn: a held ▲/▼ turns the list itself (ListWheel); focus only follows, so it must not scroll too.
        if (tv.own.owntv.glcn.ListWheel.active) return 0f
        // One row of room kept ahead of the highlight, so the next row is already laid out: a held
        // ▲/▼ otherwise outran the list at the edge and stopped.
        val room = size.coerceAtMost((containerSize - size).coerceAtLeast(0f) / 2f)
        val lead = offset - room
        val trailing = offset + size + room - containerSize
        return when {
            lead >= 0f && trailing <= 0f -> 0f
            lead < 0f || size > containerSize -> lead
            else -> trailing
        }
    }
}

/**
 * glcn: the playlists the category sheet offers above the categories (several playlists only) and how
 * to switch to one. Provided once by the shell, read by [LiveCategories] where `showPlaylists` is set.
 */
@androidx.compose.runtime.Immutable
internal data class CategoryPlaylists(
    val playlists: List<tv.own.owntv.core.database.entity.SourceEntity>,
    /** The active playlist's id; 0 or below means all playlists. */
    val activeId: Long,
    val onSelect: (Long) -> Unit,
)

internal val LocalCategoryPlaylists = androidx.compose.runtime.staticCompositionLocalOf<CategoryPlaylists?> { null }

/** A category as the Stage sheet / column shows it: the rail item, its parsed name and its count. */
/** glcn: a group's name without web addresses, "@" handles' at-signs, or the separators left around them. */
internal fun cleanGroupLabel(label: String): String {
    val cleaned = label
        .replace(Regex("""https?://\S+|www\.\S+"""), " ")
        .replace(Regex("""(^|\s)@(\w)"""), "$1$2")
        .replace(Regex("""\s{2,}"""), " ")
        .trim(' ', '|', '-', '–', '·', ':', '/', ',')
    return cleaned.ifBlank { label }
}

internal data class LiveCategoryEntry(
    val item: LiveRailItem,
    val label: String,
    val name: ProviderName?,
    val icon: OwnTVIcon?,
    val count: Int?,
    val mark: PlaylistMark?,
)

/**
 * Live TV's category list as the sheet and column draw it — the fixed entries with their icons, the
 * provider groups parsed into name and tags — and the "GROUPS · DE" heading above the groups. The TV
 * Guide's category sheet is this same list.
 */
@Composable
internal fun liveCategoryEntries(railItems: List<LiveRailItem>, railCounts: Map<tv.own.owntv.core.live.LiveKey, Int>): Pair<List<LiveCategoryEntry>, String> {
    val recentLabel = stringResource(R.string.content_category_recently_watched)
    val entries = railItems.map { item ->
        val label = if (item.key == tv.own.owntv.core.live.LiveKey.History) recentLabel else item.displayLabel()
        val parsed = if (!item.nested && (item.key is tv.own.owntv.core.live.LiveKey.Folder || item.key is tv.own.owntv.core.live.LiveKey.Custom)) ProviderTags.parse(label) else null
        LiveCategoryEntry(
            item = item,
            label = parsed?.name ?: label,
            name = parsed,
            icon = when (item.key) {
                tv.own.owntv.core.live.LiveKey.Favorites -> OwnTVIcon.FAVORITE
                tv.own.owntv.core.live.LiveKey.History -> OwnTVIcon.HISTORY
                tv.own.owntv.core.live.LiveKey.Catchup -> OwnTVIcon.REWIND
                tv.own.owntv.core.live.LiveKey.All -> OwnTVIcon.LIVE_TV
                // glcn: a group inside Favourites — a folder, set in under it; a locked category shows its lock.
                else -> if (item.locked) OwnTVIcon.LOCK else if (item.nested) OwnTVIcon.FOLDER else null
            },
            count = if (item.sealed) null else railCounts[item.key],
            mark = null,
        )
    }
    val groupCountry = ProviderTags.sharedCountry(entries.mapNotNull { it.name })
    // A group keeps its "UK|" unless the heading below says it for every group.
    val labelled = entries.map { e -> e.name?.let { e.copy(label = ProviderTags.groupLabel(it, groupCountry)) } ?: e }
        // glcn: groups named with an address or a handle ("@LaQuay https://github.com/LaQuay/…") show just the name.
        .map { e -> e.copy(label = cleanGroupLabel(e.label)) }
    val heading = (if (groupCountry != null) stringResource(R.string.content_live_groups_country, groupCountry) else stringResource(R.string.content_live_groups))
        .uppercase(androidx.compose.ui.text.intl.Locale.current.platformLocale)
    return labelled to heading
}

/**
 * The categories: the glass sheet (450 wide, radius 32, "Categories · Live TV") or the flat
 * column (the Movies column). Search, the fixed entries with icons and counts, then
 * "GROUPS · DE" and the provider groups with their tags, counts and playlist marks. The selected
 * category is accent text plus the dot (sheet) or the 4 px bar (column).
 *
 * Focus rules: entering lands on the open category, never a row only browsed;
 * vertical exits are trapped; Right hands focus to the channel list ([onNavigateRight]).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun LiveCategories(
    entries: List<LiveCategoryEntry>,
    selectedIndex: Int,
    groupsHeading: String,
    sheet: Boolean,
    listState: LazyListState,
    onSelect: (Int) -> Unit,
    onLongSelect: (Int) -> Unit,
    onNavigateRight: () -> Unit,
    /** glcn: whether the cursor rests on the playlist chips, where ◀ moves between them. */
    onChipsFocused: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    focusRowIndex: Int? = null,
    onRowFocused: () -> Unit = {},
    /** Which row has focus as the user moves (Movies / Series: CH± steps from it without selecting). */
    onRowFocus: (Int) -> Unit = {},
    /** The sheet's heading and the line beside it; the TV Guide says "Guide category · Same list as Live TV". */
    sheetTitle: String = stringResource(R.string.content_category_browser_title),
    sheetHint: String = stringResource(R.string.common_nav_live_tv),
    /** The category search, held by the screen's view model so it survives the player (issue: a
     *  search for one of 100 categories was gone on return). Null = kept here, for this composition. */
    searchQuery: String? = null,
    onSearchQueryChange: ((String) -> Unit)? = null,
    /** The category search is being typed in (the player's sheet then leaves ◀ to the text cursor). */
    onSearchEditingChange: (Boolean) -> Unit = {},
    /** glcn: Movies / Series — each provider group's section ([tv.own.owntv.glcn.VodSections]) and the sections' titles;
     *  the groups are shown section by section, a heading over each. Null = one heading over all the groups. */
    sectionOf: ((LiveCategoryEntry) -> Int)? = null,
    sectionTitles: List<String> = emptyList(),
    /** glcn: list the playlists (when there are several) with the active one opened onto its categories. */
    showPlaylists: Boolean = false,
    /** glcn: the share of glass a sheet draws (below 1 over the player, so the picture shows through). */
    sheetGlass: Float = 1f,
    /** glcn: each change opens the quick playlist picker (◀ once more from the player's categories). */
    pickerRequest: Int = 0,
) {
    var localQuery by remember { mutableStateOf("") }
    val query = searchQuery ?: localQuery
    val setQuery: (String) -> Unit = onSearchQueryChange ?: { localQuery = it }
    // glcn: entries hidden with a long press (Recent, Favourites, a playlist) — only the list, never the channels.
    val appCtx = androidx.compose.ui.platform.LocalContext.current.applicationContext
    androidx.compose.runtime.remember { tv.own.owntv.glcn.HiddenCategories.ensure(appCtx) }
    val hiddenKeys by tv.own.owntv.glcn.HiddenCategories.keys.collectAsStateWithLifecycle()
    val hideable = remember { setOf("Favorites", "History", "Catchup") }
    val hiddenEntries = remember(entries, hiddenKeys) { entries.indices.count { entries[it].item.key.toString().let { k -> k in hideable && k in hiddenKeys } } }
    fun isGroup(e: LiveCategoryEntry) = !e.item.nested && (e.item.key is tv.own.owntv.core.live.LiveKey.Folder || e.item.key is tv.own.owntv.core.live.LiveKey.Custom)
    val visible = remember(entries, query, hiddenKeys, sectionOf) {
        val q = query.trim()
        val shown = entries.indices.filter { i ->
            val k = entries[i].item.key.toString()
            !(k in hideable && k in hiddenKeys) && (q.isEmpty() || entries[i].label.contains(q, ignoreCase = true))
        }
        // glcn: section by section (stable — each section keeps the list's own order); the fixed entries first.
        if (sectionOf == null || q.isNotEmpty()) shown
        else shown.sortedBy { i -> if (isGroup(entries[i])) 1 + sectionOf(entries[i]) else 0 }
    }
    val rowFocusers = remember(visible.size) { List(visible.size) { FocusRequester() } }
    val searchFocus = remember { FocusRequester() }
    // glcn: playlist rows — "All playlists" then each playlist; the active one sits open above its categories.
    val switcher = if (showPlaylists) LocalCategoryPlaylists.current?.takeIf { it.playlists.size > 1 } else null
    // glcn: "All" on the chip, so the three chips fit the sheet and the row never scrolls sideways when the cursor moves.
    val allPlaylistsText = stringResource(R.string.content_all_playlists_short)
    val activePlaylist = if (switcher != null && switcher.activeId > 0L) switcher.activeId else -1L
    val allPlaylistRows = remember(switcher?.playlists, allPlaylistsText) {
        switcher?.let { listOf(-1L to allPlaylistsText) + it.playlists.map { src -> src.id to src.name } }.orEmpty()
    }
    // glcn: playlists are a row of chips right under the search, never buried below hundreds of groups.
    val playlistRows = remember(allPlaylistRows, hiddenKeys, activePlaylist) {
        allPlaylistRows.filter { (id, _) -> id <= 0L || id == activePlaylist || tv.own.owntv.glcn.HiddenCategories.playlistKey(id) !in hiddenKeys }
    }
    val hiddenPlaylists = allPlaylistRows.size - playlistRows.size
    // Items above the first category: the search field and the playlist chips.
    val headerCount = if (playlistRows.isEmpty()) 1 else 2
    val scope = rememberCoroutineScope()
    val entryLong: (LiveCategoryEntry, Int) -> Unit = { entry, index ->
        val k = entry.item.key.toString()
        if (k in hideable) {
            tv.own.owntv.glcn.HiddenCategories.hide(appCtx, k)
            tv.own.owntv.ui.components.AppToast.show(appCtx, R.string.glcn_category_hidden_toast)
        } else onLongSelect(index)
    }
    // CH+/− in the categories changes the selection; the highlight follows it there.
    var hasFocus by remember { mutableStateOf(false) }
    // glcn: while the cursor rests on the playlist chips, switching list must not pull it down to a row.
    var chipsFocused by remember { mutableStateOf(false) }
    LaunchedEffect(chipsFocused) { onChipsFocused(chipsFocused) }
    // The chip the cursor last rested on; cleared when it moves to the search or a row. Switching list rebuilds
    // the rows below, and the cursor must not be dragged down with them.
    var lastChipId by remember { mutableStateOf<Long?>(null) }
    var pickerOpen by remember { mutableStateOf(false) }
    LaunchedEffect(pickerRequest) { if (pickerRequest > 0) pickerOpen = true }
    // glcn: keyed by the chips' ids, not the list instance — switching list rebuilds the rows but the chips are the
    // same, and new focus requesters on them dropped the cursor for a frame (the highlight blinked).
    val chipIds = if (playlistRows.isEmpty()) emptyList() else listOf(PICKER_CHIP)
    val chipFocusers = remember(chipIds) { chipIds.associateWith { FocusRequester() } }
    LaunchedEffect(entries) {
        val id = lastChipId ?: return@LaunchedEffect
        val target = chipFocusers[id] ?: return@LaunchedEffect
        withFrameNanos { }
        if (!chipsFocused) {
            if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
                runCatching { listState.scrollToItem(0) }
                withFrameNanos { }
            }
            runCatching { target.requestFocus() }
        }
    }
    // glcn: ▲ ▼ by row number, as the channel list does. A held key outran the lazy list: the row it was heading for
    // was not composed yet, focus was lost, and coming back in landed on the selected category far away — the list
    // went off to a group and returned. Scroll just enough, wait a frame, then focus the row; the newest press wins.
    // Where the fixed entries end and the provider groups begin (the "GROUPS · DE" heading).
    val firstGroup = entries.indexOfFirst { !it.item.nested && (it.item.key is tv.own.owntv.core.live.LiveKey.Folder || it.item.key is tv.own.owntv.core.live.LiveKey.Custom) }
    var stepTarget by remember { mutableStateOf<Int?>(null) }
    var lastStepAt by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    var stepJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    // glcn: the headings over the groups, by row position — one ("GROUPS · DE"), or one per section.
    val headingAt: Map<Int, String> = remember(visible, query, firstGroup, groupsHeading, sectionOf, sectionTitles) {
        if (query.isNotBlank()) emptyMap()
        else if (sectionOf == null) visible.indexOf(firstGroup).takeIf { firstGroup >= 0 && it >= 0 }?.let { mapOf(it to groupsHeading) } ?: emptyMap()
        else buildMap {
            var last = -1
            visible.forEachIndexed { pos, i ->
                val e = entries[i]
                if (isGroup(e)) {
                    val sec = sectionOf(e)
                    if (sec != last) { put(pos, sectionTitles.getOrNull(sec) ?: groupsHeading); last = sec }
                }
            }
        }
    }
    fun lazyIndexOf(pos: Int): Int = headerCount + pos + headingAt.keys.count { it <= pos }
    fun stepTo(pos: Int) {
        stepTarget = pos
        stepJob?.cancel()
        // glcn: a held ▲▼ (steps closer than a key repeat and a half): the list moves with the row at once instead
        // of starting a glide every step — each glide was cancelled by the next press, so on a long list the
        // highlight ran ahead of rows not drawn yet and showed empty.
        val now = android.os.SystemClock.uptimeMillis()
        val fast = now - lastStepAt < FAST_STEP_MS
        lastStepAt = now
        stepJob = scope.launch {
            val li = lazyIndexOf(pos)
            val info = listState.layoutInfo
            val row = info.visibleItemsInfo.firstOrNull { it.index == li }
            val step = (info.visibleItemsInfo.lastOrNull { it.index >= headerCount }?.size ?: 56).toFloat()
            val delta = when {
                row == null -> if (li > (info.visibleItemsInfo.lastOrNull()?.index ?: 0)) step * 2 else -step * 2
                row.offset - step < info.viewportStartOffset -> row.offset - step - info.viewportStartOffset
                row.offset + row.size + step > info.viewportEndOffset -> row.offset + row.size + step - info.viewportEndOffset
                else -> 0f
            }
            if (row != null) {
                // glcn: the row is already composed — the highlight moves at once and the list glides under it.
                if (fast) {
                    if (delta != 0f) runCatching { listState.scrollBy(delta) }
                    runCatching { rowFocusers[pos].requestFocus() }
                } else {
                    runCatching { rowFocusers[pos].requestFocus() }
                    if (delta != 0f) runCatching {
                        listState.animateScrollBy(delta, androidx.compose.animation.core.tween(150, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
                    }
                }
            } else {
                if (delta != 0f) runCatching { listState.scrollBy(delta) }
                if (listState.layoutInfo.visibleItemsInfo.none { it.index == li }) runCatching { listState.scrollToItem(li) }
                withFrameNanos { }
                runCatching { rowFocusers[pos].requestFocus() }
            }
            stepTarget = null
        }
    }
    LaunchedEffect(selectedIndex) {
        val pos = visible.indexOf(selectedIndex)
        if (!hasFocus || chipsFocused || pos < 0) return@LaunchedEffect
        runCatching { listState.scrollToItem(lazyIndexOf(pos)) } // the search field and playlist rows come first
        withFrameNanos { }
        runCatching { rowFocusers[pos].requestFocus() }
    }
    LaunchedEffect(focusRowIndex, visible) {
        val target = focusRowIndex ?: return@LaunchedEffect
        if (chipsFocused) return@LaunchedEffect
        visible.indexOf(target).takeIf { it >= 0 }?.let { pos ->
            // A row further than the screen (a CH± jump) is not composed yet: scroll to it first.
            if (!runCatching { rowFocusers[pos].requestFocus() }.getOrDefault(false)) {
                runCatching { listState.scrollToItem(lazyIndexOf(pos)) } // the search field and playlist rows come first
                withFrameNanos { }
                runCatching { rowFocusers[pos].requestFocus() }
            }
        }
        onRowFocused()
    }
    // The search stays until it is cleared: Back inside the list clears it and returns to the field,
    // so a long filtered list is one press from the top. With no search, Back does what it always did.
    androidx.activity.compose.BackHandler(enabled = hasFocus && query.isNotEmpty()) {
        setQuery("")
        scope.launch {
            runCatching { listState.scrollToItem(0) }
            withFrameNanos { }
            runCatching { searchFocus.requestFocus() }
        }
    }
    val rightKey = Modifier.onPreviewKeyEvent { e ->
        if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionRight) { onNavigateRight(); true } else false
    }
    val a = stageAccent
    if (pickerOpen) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { pickerOpen = false }) {
            val first = remember { FocusRequester() }
            LaunchedEffect(Unit) { withFrameNanos { }; runCatching { first.requestFocus() } }
            Column(Modifier.width(560.mpx).stageGlass(StageRadii.Sheet, overContent = true).padding(horizontal = 16.mpx, vertical = 22.mpx)) {
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 560.mpx)) {
                    items(playlistRows.size, key = { playlistRows[it].first }) { row ->
                        val (id, name) = playlistRows[row]
                        StageSheetItem(
                            text = name,
                            onClick = { pickerOpen = false; if (id != activePlaylist) switcher?.onSelect?.invoke(id) },
                            selected = id == activePlaylist,
                            onLongClick = if (id > 0L && id != activePlaylist) ({
                                tv.own.owntv.glcn.HiddenCategories.hide(appCtx, tv.own.owntv.glcn.HiddenCategories.playlistKey(id))
                                tv.own.owntv.ui.components.AppToast.show(appCtx, R.string.glcn_category_hidden_toast)
                            }) else null,
                            modifier = if (id == activePlaylist || (activePlaylist <= 0L && id == -1L)) Modifier.focusRequester(first) else Modifier,
                        )
                    }
                }
            }
        }
    }
    Column(
        modifier
            .then(if (sheet) Modifier.stageGlass(StageRadii.Sheet, overContent = true, share = sheetGlass).padding(horizontal = 16.mpx, vertical = 26.mpx) else Modifier),
    ) {
        if (sheet) {
            Row(
                Modifier.fillMaxWidth().padding(start = 14.mpx, end = 14.mpx, bottom = 16.mpx),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(sheetTitle, style = stageText(26, 800), color = StageColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Text(sheetHint, style = stageText(17, 400), color = StageColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 16.mpx))
            }
        }
        // Edge-only scrolling, as the channel list (no double step on ▼).
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides channelListSpec) {
        val fixedFocus = tv.own.owntv.glcn.ListFocusPref.fixed
        tv.own.owntv.glcn.SlideFocusHost(
            Modifier.fillMaxWidth().weight(1f).edgeGive(),
            stiffness = if (fixedFocus) tv.own.owntv.glcn.FIXED_FOCUS_STIFFNESS else 700f,
            damping = if (fixedFocus) tv.own.owntv.glcn.FIXED_FOCUS_DAMPING else 1f,
        ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onFocusChanged { hasFocus = it.hasFocus }
                .focusProperties {
                    onEnter = {
                        val pos = visible.indexOf(selectedIndex)
                        val target = if (pos in rowFocusers.indices) rowFocusers[pos] else searchFocus
                        if (!runCatching { target.requestFocus() }.getOrDefault(false)) {
                            scope.launch {
                                runCatching { listState.scrollToItem(if (pos >= 0) lazyIndexOf(pos) else 0) }
                                withFrameNanos { }
                                runCatching { target.requestFocus() }
                            }
                        }
                    }
                }
                .trapVerticalFocusExit()
                .focusGroup(),
            // Room for the 2 px outer focus ring, which the list would otherwise clip.
            contentPadding = PaddingValues(start = 4.mpx, end = 4.mpx, top = 4.mpx, bottom = 8.mpx),
        ) {
            item(key = "__search__") {
                StageSearchField(
                    query = query,
                    onQueryChange = setQuery,
                    placeholder = stringResource(R.string.content_search_categories).trimEnd('…'),
                    onEditingChange = onSearchEditingChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = if (sheet) 8.mpx else 0.mpx, end = if (sheet) 8.mpx else 0.mpx, bottom = if (sheet) 14.mpx else 16.mpx)
                        .focusRequester(searchFocus)
                        .then(if (query.isEmpty()) rightKey else Modifier),
                    height = if (sheet) 54.mpx else 48.mpx,
                    radius = if (sheet) 16.mpx else 15.mpx,
                    horizontalPadding = if (sheet) 16.mpx else 18.mpx,
                )
            }
            if (playlistRows.isNotEmpty()) item(key = "__playlists__") {
                // glcn: one button with the current list; OK opens a quick picker. Nothing is chosen by resting on it,
                // so moving past the list never reloads the categories under the cursor.
                val current = playlistRows.firstOrNull { it.first == activePlaylist }?.second ?: allPlaylistsText
                StageSurface(
                    onClick = { pickerOpen = true },
                    radius = 22.mpx,
                    modifier = Modifier.fillMaxWidth()
                        .padding(start = if (sheet) 8.mpx else 0.mpx, end = if (sheet) 8.mpx else 0.mpx, bottom = if (sheet) 14.mpx else 12.mpx)
                        .height(46.mpx)
                        .focusRequester(chipFocusers.getValue(PICKER_CHIP))
                        .onFocusChanged { chipsFocused = it.hasFocus; if (it.hasFocus) lastChipId = PICKER_CHIP }
                        .onPreviewKeyEvent { e ->
                            if (e.type == KeyEventType.KeyDown && (e.key == Key.DirectionDown || e.key == Key.DirectionUp)) lastChipId = null
                            e.type == KeyEventType.KeyDown && e.key == Key.DirectionLeft
                        },
                ) { focused ->
                    Row(Modifier.padding(horizontal = 18.mpx).fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            current, style = stageText(18, 700), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (focused) a.onAccent else a.accent, modifier = Modifier.weight(1f),
                        )
                        Text("▾", style = stageText(18, 700), color = if (focused) a.onAccent else StageColors.Muted)
                    }
                }
            }
            visible.forEachIndexed { pos, index ->
                val entry = entries[index]
                headingAt[pos]?.let { heading ->
                    item(key = "__groups__$pos") {
                        if (sheet) StageGroupLabel(heading, sheet = true)
                        else Text(
                            heading, style = stageText(12.5f, 800, 0.13.em), color = StageColors.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 14.mpx, top = 8.mpx, bottom = 8.mpx),
                        )
                    }
                }
                item(key = entry.item.key.toString()) {
                    val baseRow = Modifier.focusRequester(rowFocusers[pos]).then(rightKey)
                        .onFocusChanged { if (it.hasFocus) onRowFocus(index) }
                        .onPreviewKeyEvent { e ->
                            val down = e.key == Key.DirectionDown
                            if (e.type != KeyEventType.KeyDown || (!down && e.key != Key.DirectionUp)) return@onPreviewKeyEvent false
                            val to = (stepTarget ?: pos) + if (down) 1 else -1
                            when {
                                to < 0 -> false // ▲ from the first row goes on to the playlists or the search
                                to >= visible.size -> true
                                else -> { stepTo(to); true }
                            }
                        }
                    val selected = index == selectedIndex
                    // glcn: Favourites' groups sit in under it.
                    val rowModifier = if (entry.item.nested) baseRow.padding(start = NESTED_INDENT) else baseRow
                    if (sheet) {
                        val glyph = entry.groupGlyph()
                        StageSheetItem(
                            text = if (tv.own.owntv.glcn.CategoryIcons.hidesName(glyph)) "" else entry.label,
                            onClick = { onSelect(index) },
                            icon = entry.icon,
                            count = entry.count?.let { tv.own.owntv.ui.components.formatCount(it) },
                            selected = selected,
                            maxLines = 2,
                            tags = if (entry.name?.tags.isNullOrEmpty()) null else { focused ->
                                entry.name.tags.forEach { StageTag(it, onAccent = if (focused) a.onAccent else null) }
                            },
                            // glcn: not on a platform's row (Netflix, HBO…) — those only come from Emby / Jellyfin.
                            trailing = entry.mark?.takeUnless { entry.name?.name?.let(tv.own.owntv.glcn.CategoryIcons::isPlatform) == true }?.let { m -> { focused -> StagePlaylistMark(m, onLight = focused) } },
                            onLongClick = { entryLong(entry, index) },
                            leading = glyph?.let { g -> { tint -> tv.own.owntv.glcn.CategoryGlyphView(g, tint, name = entry.label) } },
                            modifier = rowModifier,
                        )
                    } else {
                        LiveColumnItem(entry, selected, onClick = { onSelect(index) }, onLongClick = { entryLong(entry, index) }, modifier = rowModifier)
                    }
                }
            }
            if (query.isBlank() && (hiddenEntries > 0 || hiddenPlaylists > 0)) item(key = "__show_hidden__") {
                StageSheetItem(
                    text = stringResource(R.string.glcn_show_hidden_categories, hiddenEntries + hiddenPlaylists),
                    onClick = { tv.own.owntv.glcn.HiddenCategories.showAll(appCtx) },
                    icon = OwnTVIcon.LAYERS,
                    modifier = Modifier.padding(top = 6.mpx).then(rightKey),
                )
            }
        }
        }
        }
    }
}

private const val PICKER_CHIP = -2L

/** glcn: steps closer than this are a held key — the category list follows at once, without a glide. */
private const val FAST_STEP_MS = 120L

/**
 * `.fcat` (the Separate column): 52 high, radius 15, 18.5/600, gap 12, 2 px between rows; the
 * selected one is accent text with the 4 px glowing bar at its left edge; one tag, the count 15/700
 * dim, and the playlist's 7 px dot. Focused = FILLED.
 */
@Composable
private fun LiveColumnItem(
    entry: LiveCategoryEntry,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val a = stageAccent
    StageSurface(
        onClick = onClick,
        onLongClick = onLongClick,
        radius = 15.mpx,
        modifier = modifier.fillMaxWidth().padding(bottom = 2.mpx).heightIn(min = 52.mpx)
            .then(if (selected) Modifier.stageSelectedBar(a.accent, 14.mpx) else Modifier),
    ) { focused ->
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.mpx, vertical = 7.mpx),
            horizontalArrangement = Arrangement.spacedBy(12.mpx),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val on = if (focused) a.onAccent else null
            entry.icon?.let { OwnTVIcon(it, on ?: StageColors.Muted, Modifier.size(20.mpx)) }
            val glyph = entry.groupGlyph()
            glyph?.let { tv.own.owntv.glcn.CategoryGlyphView(it, on ?: StageColors.Muted, size = 20.mpx, name = entry.label) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.mpx)) {
                if (!tv.own.owntv.glcn.CategoryIcons.hidesName(glyph)) Text(
                    entry.label, style = stageText(17, 600),
                    color = on ?: if (selected) a.accent else stageTone(Color(0xFFCDD7D3), StageColors.ItemText),
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                // Tags on their own line, so a long name is never cut for them.
                val tags = entry.name?.tags.orEmpty()
                if (tags.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.mpx)) { tags.forEach { StageTag(it, onAccent = on) } }
            }
            entry.count?.let { Text(tv.own.owntv.ui.components.formatCount(it), style = stageText(15, 700), color = on ?: StageColors.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            entry.mark?.takeUnless { entry.name?.name?.let(tv.own.owntv.glcn.CategoryIcons::isPlatform) == true }
                ?.let { m -> Box(Modifier.size(7.mpx).background(m.shownColor, RoundedCornerShape(50))) }
        }
    }
}

/** glcn: the share of the glass the categories sheet draws over the player, so the picture shows through. */
internal const val PLAYER_SHEET_GLASS = 0.78f

/** glcn: how far a group inside Favourites sits in under it. */
private val NESTED_INDENT = 28.mpx

/** glcn: the faint logo on the focused channel row. */
private val LIVE_GHOST_W = 150.mpx
