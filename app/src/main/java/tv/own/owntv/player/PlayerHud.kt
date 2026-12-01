package tv.own.owntv.player

import tv.own.owntv.ui.theme.hudShade
import tv.own.owntv.ui.theme.hudInk
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import tv.own.owntv.R
import tv.own.owntv.core.i18n.HorizontalDirection
import tv.own.owntv.core.i18n.horizontalDirection
import tv.own.owntv.core.settings.PlayerDpadUpDownAction
import tv.own.owntv.core.settings.PlayerRemoteOptions
import tv.own.owntv.core.settings.RemoteShortcutAction
import tv.own.owntv.core.settings.RemoteShortcutPress
import tv.own.owntv.ui.components.LocalRemoteShortcuts
import tv.own.owntv.ui.components.OwnTVIcon
import tv.own.owntv.ui.components.displayText // PlayerFailureReason.displayText, for the error overlay
import tv.own.owntv.ui.theme.gradientWash

/**
 * The full-screen player HUD. This file owns the HUD's STATE — visibility, direct tune, the dialog the
 * user has open, the zap/engine flashes — and composes the pieces that draw it. Those pieces live in
 * sibling files: [PlayerHudChrome] (top bar, OSD cards, transport, bottom bar), [PlayerHudControls]
 * (buttons, seek bars, shared formatters) and [PlayerHudDialogs] (every dialog the HUD opens).
 */

@Composable
private fun PlaybackFailure.displayText(): String {
    // Resolved through the same [describe] mapping the toast renderer uses. LocalConfiguration is read
    // so a language change still recomposes this, exactly as stringResource would.
    androidx.compose.ui.platform.LocalConfiguration.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    return describe { id, args -> resources.getString(id, *args.toTypedArray()) }
}

internal const val DIRECT_TUNE_TIMEOUT_MS = 2_000L
private const val DIRECT_TUNE_FEEDBACK_MS = 1_500L
private const val DIRECT_TUNE_PLAYBACK_WAIT_MS = 8_000L
/** glcn: how long the next-episode card counts down once the end credits start. */
private const val CREDITS_COUNTDOWN_MS = 15_000L
private const val MAX_DIRECT_TUNE_DIGITS = 5
private const val PLAYER_SHORTCUT_LONG_PRESS_MS = 600L
/** "Skip button: first 10 seconds" — how long it stays after the playhead reaches the part. */
private const val SKIP_BUTTON_FIRST_MS = 10_000L
/** Where the skip button sits: above the controls' dock, so the two never touch. */
private val SKIP_PILL_BOTTOM = 150.dp

/** Re-poll for late-arriving audio/subtitle tracks while the track menu is open and still empty.
 *  20 × 300 ms = 6 s, comfortably past the slowest observed HDR/DTS track report, then it stops. */
private const val TRACK_POLL_MS = 300L
private const val TRACK_POLL_TRIES = 20

/** A stall shorter than this is an ordinary re-buffer and gets the plain spinner. Past it, a line under the
 *  spinner says the stream is reconnecting by itself, so a long outage doesn't look like a hung app.
 *  Counted from the stall, which itself only starts once the buffer (~10s) has run dry. */
private const val RECONNECT_NOTICE_AFTER_MS = 10_000L

internal enum class HudDialog { NONE, AUDIO, SUBS, SPEED, ZOOM, QUALITY, VOLUME, JUMP_BACK, SLEEP_TIMER, SOURCES }

/**
 * "Sources": the other versions of the live channel playing ([tv.own.owntv.core.live.ChannelVersions]).
 * [load] is read as the list opens, never on a zap; [playingId] marks the one on screen; [onPick]
 * tunes the pick through Live TV's normal tune.
 */
class HudSources(
    val load: suspend () -> List<tv.own.owntv.core.live.ChannelVersion>,
    val playingId: Long,
    val onPick: (tv.own.owntv.core.database.entity.ChannelEntity) -> Unit,
)

/** The guide's answer for "Go back to…"'s first row; held in a box so "answered: no row" differs from "not answered yet". */
private class Lookup(val start: tv.own.owntv.core.live.CatchupProgrammeStart?)

/** What the top-left channel OSD shows for direct tune: the digits being typed, the channel a number
 *  resolved to, or a failure message. All three render as the same card as the channel OSD. */
private sealed interface TuneOsd {
    data class Entry(val digits: String) : TuneOsd
    data class Tuned(val info: DirectTuneChannelInfo) : TuneOsd
    data class Message(val digits: String, val text: String) : TuneOsd
}

@Composable
fun PlayerHud(
    player: PlaybackEngine,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onPip: (() -> Unit)? = null,
    // Switch to audio-only mode (stops video decode, surfaces the top-bar now-playing bar). Null hides it.
    onAudioMode: (() -> Unit)? = null,
    // Live only, and only when Multiview is switched on in Settings: turn this channel into tile 1 of
    // the grid. Null hides the button entirely — the feature is opt-in, like the record button.
    onMultiview: (() -> Unit)? = null,
    // Live only, and only once "Record what I'm watching" is switched on in Settings: record the
    // channel already playing, over the connection already open. Null hides the button entirely —
    // the feature does not exist until the user has accepted the one-connection trade-off.
    onRecordThis: (() -> Unit)? = null,
    /** True while that recording is running, so the button can say Stop instead of Record. */
    recordingThis: Boolean = false,
    // True while the shell draws an overlay ABOVE the HUD (e.g. the channel-list overlay). The HUD goes
    // inert: its auto-hide timer pauses and — crucially — it makes no focus requests, so it can't yank
    // D-pad focus off the overlay. The existing dialog guard below covers only the HUD's OWN dialogs;
    // shell-level overlays need this flag. Default false = no behavior change for other callers.
    inert: Boolean = false,
    onChannelUp: (() -> Unit)? = null,
    onChannelDown: (() -> Unit)? = null,
    // Live: open the channel-list overlay (Left while the controls are hidden). Null = not a live channel.
    onOpenChannelList: (() -> Unit)? = null,
    /** glcn: held OK — the quick guide (the channel list with its picture, schedule and posters views). ◀ keeps the zap deck. */
    onOpenQuickGuide: (() -> Unit)? = null,
    // Live: open the watch-history list (Right while the controls are hidden) — jump straight back to a
    // recent channel without leaving full-screen. Null = not a live channel.
    onOpenHistoryList: (() -> Unit)? = null,
    /** glcn: the guide over the playing channel (the player docks into its mini window meanwhile). */
    onOpenGuide: (() -> Unit)? = null,
    // Live rewind / timeshift (catch-up channels). onRewindLive non-null = this live channel can rewind;
    // timeshiftOffsetSec non-null = currently watching that many seconds behind the live edge.
    onRewindLive: (() -> Unit)? = null,
    onForwardLive: (() -> Unit)? = null,
    onGoToLive: (() -> Unit)? = null,
    onScrubLive: ((Int) -> Unit)? = null, // timeline scrub: +sec = back, −sec = toward live
    // The playing channel's guide, for the timeline's programme ticks and the scrub bubble's name.
    liveProgrammes: List<LiveProgramme> = emptyList(),
    /** The saved copy's holes, for the rewind bar. */
    liveGaps: () -> List<LongRange> = { emptyList() },
    // "Go back to…": aim at a point in the archive instead of nudging toward it with rewind. Null =
    // not a catch-up channel. [jumpBackOptions] is read when the list opens so its clock times are
    // computed against the moment the user asked, not the moment the HUD was composed.
    jumpBackOptions: (() -> List<Int>)? = null,
    onJumpBack: ((Int) -> Unit)? = null,
    // When set, the catch-up button tries the channel's archive page (days and programmes) first; it returns
    // false when the channel has no guide, and the button then opens the "Go back to…" list.
    onOpenArchive: (suspend () -> Boolean)? = null,
    // Whether the catch-up button is labelled and acts as the Archive page.
    catchupOpensArchive: Boolean = false,
    // Back to the channel watched before this one. Null hides the button (no previous channel yet).
    onPreviousChannel: (() -> Unit)? = null,
    /** glcn (TV profile): ▼ with the controls hidden raises the TV strip instead of zapping. */
    onOpenStrip: (() -> Unit)? = null,
    /** glcn: the TV strip is up — its own card names the programme, so the zap card stays away. */
    stripOpen: Boolean = false,
    // Archive depth of the current channel, for the exact-time picker's day/HH:MM bounds.
    jumpBackWindowSec: (() -> Int)? = null,
    // The start of the programme on air, from the guide, offered first in "Go back to…". Looked up as
    // the list opens; null (or a null answer) = no such row.
    jumpBackProgrammeStart: (suspend () -> tv.own.owntv.core.live.CatchupProgrammeStart?)? = null,
    // Read as a lambda, not a value: the offset ticks once a second, and taking it as a plain Int?
    // made the shell (the caller) recompose on every tick just to hand it over. Invoked below, so the
    // per-second read lands in the HUD's own scope, which already recomposes with the position clock.
    timeshiftOffsetSec: (() -> Int?)? = null,
    // Direct tune: enter a provider channel number to switch channels. Null = disabled (not live / no channel).
    onTuneToNumber: (suspend (Int) -> DirectTuneResult)? = null,
    // Channel identity key for direct tune: changing this cancels any in-flight submission.
    directTuneContextKey: Long = 0L,
    remoteOptions: PlayerRemoteOptions = PlayerRemoteOptions(), // Settings › Remote shortcuts › Player buttons
    // Live "compatibility mode": pin this channel to the mpv engine (fixes UHD artifacts / undecodable
    // streams ExoPlayer can't handle). null = not a live channel; true = currently pinned to mpv.
    compatMode: Boolean? = null,
    onToggleCompatMode: (() -> Unit)? = null,
    // VOD engine toggle: switch THIS movie/episode between mpv and ExoPlayer (e.g. to reach tracks only
    // one engine exposes, or to try the other engine on a problem file). null = not a VOD;
    // true = currently playing on ExoPlayer.
    vodOnExo: Boolean? = null,
    onToggleVodEngine: (() -> Unit)? = null,
    // Movie/episode only: open the OpenSubtitles search from the Subtitles dialog.
    // Null for Live TV and when there's no current-item context, which hides the ADD SUBTITLES row.
    onSearchSubtitles: (() -> Unit)? = null,
    // Movie/episode only: pick a local subtitle file — no account needed, same gating.
    onSelectLocalSubtitle: (() -> Unit)? = null,
    // Movie/episode only: the subtitle files in the chosen folder, same gating.
    onFindSubtitleInFolder: (() -> Unit)? = null,
    // Favorite toggle for the CURRENT item (live channel / movie / series). Null hides the button
    // (no item context). [favorite] = current state — fills the star teal when true.
    favorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    // Live guide card (Before / Now playing / Next for the playing channel) — supplied by the shell
    // (the EPG data lives in LiveViewModel, not the player). Rendered on the right edge whenever the
    // controls are visible, like the top-bar channel card; informational only, never focusable.
    liveEpgCard: (@Composable () -> Unit)? = null,
    /** glcn: the programme on air drawn over the picture (Cine / Lateral banner, see [tv.own.owntv.glcn.LiveBanner]). */
    liveBannerWide: (@Composable (Modifier) -> Unit)? = null,
    // Now/next lines for the channel-change banner (the playing channel's guide). Null = name only.
    zapGuide: (@Composable () -> Unit)? = null,
    // The channel a CH+/- step moved to. The banner names it at once; the engine's metadata still
    // names the previous channel until the new stream opens, next to [zapGuide]'s new programme.
    zapChannel: DirectTuneChannelInfo? = null,
    // The archive's own wall-clock instant while catch-up/rewind is playing; null means the picture is
    // the present, and only the real clock shows. Drives the second, framed clock at top centre.
    // Lambda for the same reason as [timeshiftOffsetSec]: this instant advances every second too.
    watchingWallMs: (() -> Long?)? = null,
    // When the programme on air ends, read as the sleep timer opens. Null = no "End of programme".
    sleepProgrammeEndMs: (() -> Long?)? = null,
    // Settings → "Left and right rewind live TV": with the controls hidden, Left/Right on a
    // catch-up channel scrub instead of opening the lists. Films always seek.
    liveLeftRightRewinds: Boolean = false,
    /** glcn: told whenever the controls show or hide (the intro-skip button lives under them). */
    onControlsVisible: (Boolean) -> Unit = {},
    // Sports Hub — only for a channel started from a match; all null means the plain Live player.
    // The match's score line under the channel name, drawn only while the controls are up.
    matchLine: (@Composable () -> Unit)? = null,
    // The other channels showing the match, and their count for the tool's label.
    onOtherChannels: (() -> Unit)? = null,
    otherChannelsCount: Int = 0,
    /** glcn: live — pick another copy of this channel (FHD / HD / SD). Null = fewer than two copies. */
    onChannelCopies: (() -> Unit)? = null,
    /** glcn: live — the programme's own screen. When set, the Info button opens it (the technical data sit inside it). */
    onProgrammeInfo: (() -> Unit)? = null,
    // The match page.
    // A goal toast for another followed match is up: OK switches to it instead of showing the controls.
    onToastOk: (() -> Unit)? = null,
    /** glcn: films and episodes — the cinema chrome (banner + side panel). Null keeps the classic bar. */
    cinema: tv.own.owntv.glcn.CinemaInfo? = null,
    /** glcn: a film picked on the cast page (from the Info tab's faces) — its page, out of the player. */
    onOpenFilm: ((tv.own.owntv.core.database.entity.MovieEntity) -> Unit)? = null,
    /** glcn: the season playing (Episodes tab) and which one is on. */
    cinemaEpisodes: List<tv.own.owntv.glcn.CinemaEpisode> = emptyList(),
    cinemaEpisodeIndex: Int = -1,
    onPlayEpisode: ((Int) -> Unit)? = null,
    /** glcn: the next episode's picture (its still, or the show's fanart) and code ("T1 · E3"), for its card. */
    nextEpisodeArt: String? = null,
    nextEpisodeCode: String? = null,
    // Live only: the Sources button and its list. Null hides the button.
    sources: HudSources? = null,
) {
    // Nothing that ticks is read in this root scope: with the controls hidden it used to recompose
    // the whole HUD once a second for a position nobody could see. The offset, the archive clock and the
    // position are handed down as lambdas and read by the piece that draws them.
    val timeshiftOffset: () -> Int? = { timeshiftOffsetSec?.invoke() }
    val layoutDirection = LocalLayoutDirection.current
    val isPlaying by player.isPlaying.collectAsStateWithLifecycle()
    val position = player.position.collectAsStateWithLifecycle()
    val duration by player.duration.collectAsStateWithLifecycle()
    val buffering by player.buffering.collectAsStateWithLifecycle()
    val error by player.error.collectAsStateWithLifecycle()
    val errorInfo by player.errorInfo.collectAsStateWithLifecycle()
    val providerBackOff by player.providerBackOff.collectAsStateWithLifecycle()
    val stalledSinceMs by player.stalledSinceMs.collectAsStateWithLifecycle()
    val nav by player.nav.collectAsStateWithLifecycle()
    val volume by player.volume.collectAsStateWithLifecycle()
    val videoRes by player.videoRes.collectAsStateWithLifecycle()
    val streamChips by player.streamChips.collectAsStateWithLifecycle()
    val engineChip by player.engineChip.collectAsStateWithLifecycle()
    val audioCount by player.audioCount.collectAsStateWithLifecycle()
    val audioDelayMs by player.audioDelayMs.collectAsStateWithLifecycle()
    val audioDelayRemembered by player.audioDelayRemembered.collectAsStateWithLifecycle()
    val subCount by player.subCount.collectAsStateWithLifecycle()
    val zoomMode by player.zoomMode.collectAsStateWithLifecycle()
    val speed by player.speed.collectAsStateWithLifecycle()
    val isLive = player.isLiveContent
    val switchedToExo = stringResource(R.string.player_switch_exo)
    val switchedToMpv = stringResource(R.string.player_switch_mpv)
    val tuneNotFound = stringResource(R.string.player_channel_not_found)
    val multipleChannels = stringResource(R.string.player_multiple_channels)
    val tuneFailed = stringResource(R.string.player_tune_failed)

    val nextUpTitle by player.nextUpTitle.collectAsStateWithLifecycle()
    // The sleep timer's "End of episode" stops there, so there is no next to count down to.
    val stopsAtItemEnd by player.stopsAtItemEnd.collectAsStateWithLifecycle()

    var dialog by remember { mutableStateOf(HudDialog.NONE) }
    val playFocus = remember { FocusRequester() }
    val retryFocus = remember { FocusRequester() }
    val catchFocus = remember { FocusRequester() }
    val nextFocus = remember { FocusRequester() }
    // The timeline, and whether the next reveal of the controls lands on it rather than Play.
    val seekFocus = remember { FocusRequester() }
    var focusSeekOnShow by remember { mutableStateOf(false) }

    // Skip intro & credits: core decides what the button does and when the episode moves on.
    val skip = org.koin.compose.koinInject<tv.own.owntv.player.SkipSegmentController>()
    val activeSkip by skip.active.collectAsStateWithLifecycle()
    val coreUpNext by skip.upNext.collectAsStateWithLifecycle()
    val skipButtonShow by skip.buttonShow.collectAsStateWithLifecycle()
    val skipFocus = remember { FocusRequester() }

    // Next-episode countdown card (VOD queues only): appears at core's card time — 30 s before the
    // end of the file, or at the start of the end credits when they are known — counts down to the
    // advance, and offers Play now / Cancel. Skipping the end credits automatically shows a short
    // notice instead, which any key turns into watching the credits.
    var autoNextDismissed by remember { mutableStateOf(false) }
    // Re-arm when the queued next episode changes (i.e. after an advance to a new item).
    LaunchedEffect(nextUpTitle, nav.hasNext) { autoNextDismissed = false }
    // Derived, so the root recomposes when the card appears or goes, not on every position tick.
    // glcn: where the core knows no end credits for this episode but the file's own chapters name them, the card comes
    // with that chapter and counts down CREDITS_COUNTDOWN_MS from there (IntroSkip leaves creditsAt unset whenever
    // the core has times of its own, or end credits are switched off).
    val creditsAt by tv.own.owntv.glcn.IntroSkip.creditsAt.collectAsStateWithLifecycle()
    val chapterCredits = !isLive && creditsAt > 0L && duration > 0L && !coreUpNext.coreAdvances
    val upNext = if (chapterCredits) {
        tv.own.owntv.player.UpNext(creditsAt, minOf(duration - 8_000L, creditsAt + CREDITS_COUNTDOWN_MS), notice = false, coreAdvances = false)
    } else coreUpNext
    val msToAdvance: () -> Long = { if (!isLive && duration > 0L) upNext.advanceAtMs - position.value else Long.MAX_VALUE }
    val nextCardDue by remember(isLive, duration, upNext) {
        derivedStateOf { !isLive && duration > 0L && position.value >= upNext.cardAtMs && msToAdvance() >= 0L }
    }
    val nextDue = !isLive && error == null && nav.hasNext && nextUpTitle != null && !stopsAtItemEnd &&
        nextCardDue && !autoNextDismissed
    val showNextCard = nextDue && !upNext.notice
    val showNextNotice = nextDue && upNext.notice
    // glcn: that chapter's countdown ran out — the next episode starts now (the engine applies auto-play next).
    val creditsRanOut by remember(chapterCredits, upNext) { derivedStateOf { chapterCredits && msToAdvance() <= 0L } }
    LaunchedEffect(creditsRanOut) {
        if (creditsRanOut && !autoNextDismissed && nav.hasNext && !stopsAtItemEnd && error == null) {
            autoNextDismissed = true
            player.advanceAtCredits()
        }
    }

    var controlsVisible by remember { mutableStateOf(true) }
    LaunchedEffect(controlsVisible) { onControlsVisible(controlsVisible); SubtitleLift.raised = controlsVisible }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { SubtitleLift.raised = false } }
    var showInfo by remember { mutableStateOf(false) } // stream technical-info overlay
    // Used only by "Report this stream", which writes the current readout into the playback log.
    val reportContext = androidx.compose.ui.platform.LocalContext.current
    val reportResources = androidx.compose.ui.platform.LocalResources.current
    var wakeTick by remember { mutableIntStateOf(0) }
    // glcn: the cinema chrome — films and episodes only; its side panel, while open, keeps the controls up.
    val cinemaMode = !isLive && cinema != null
    // glcn: the person picked among the Info tab's faces; while set, their cast page is up.
    var castAt by remember { mutableStateOf<Int?>(null) }
    var cinemaTab by remember { mutableStateOf<CinemaTab?>(null) }
    val panelFocus = remember { FocusRequester() }
    androidx.compose.runtime.DisposableEffect(cinemaTab) {
        tv.own.owntv.glcn.CinemaStage.panelOpen = cinemaTab != null
        onDispose { tv.own.owntv.glcn.CinemaStage.panelOpen = false }
    }
    val forceShow = error != null || dialog != HudDialog.NONE || cinemaTab != null
    // glcn: the film's chapters (mpv reads them once the file is open — asked again when the length is known).
    val chapters by androidx.compose.runtime.produceState(emptyList<PlayerChapter>(), cinemaMode, duration, player) {
        value = if (cinemaMode && duration > 0) player.chapters() else emptyList()
    }
    // glcn: a film paused with the controls gone shows what it is after a few seconds (see CinemaPauseScreen).
    var pauseScreen by remember { mutableStateOf(false) }
    LaunchedEffect(cinemaMode, isPlaying, buffering, error, controlsVisible, cinemaTab) {
        pauseScreen = false
        if (cinemaMode && !isPlaying && !buffering && error == null && !controlsVisible && cinemaTab == null) {
            delay(PAUSE_SCREEN_AFTER_MS)
            pauseScreen = true
        }
    }
    // First Back hides the controls (instead of leaving the channel); with the controls already hidden
    // this handler is disabled, so Back falls through to the shell, which exits the player. Also disabled
    // while an error/dialog is up (a dialog handles its own Back; an error should exit).
    BackHandler(enabled = controlsVisible && !forceShow) { controlsVisible = false }
    // glcn: Back closes the cinema side panel first (registered after, so it wins while enabled).
    BackHandler(enabled = cinemaTab != null && dialog == HudDialog.NONE) { cinemaTab = null }
    // Channel zap (live only): a brief "now watching" card on up/down without revealing the full HUD.
    val canZap = onChannelUp != null && onChannelDown != null
    var channelFlash by remember { mutableIntStateOf(0) }
    var showFlash by remember { mutableStateOf(false) }
    // glcn: how long the controls and the channel banner stay up (Settings → On-screen info time).
    val osdSetting by org.koin.compose.koinInject<tv.own.owntv.core.settings.SettingsRepository>().osdSeconds
        .collectAsStateWithLifecycle(initialValue = 0)
    LaunchedEffect(channelFlash) { if (channelFlash > 0) { showFlash = true; delay(tv.own.owntv.core.settings.OsdRules.bannerMs(osdSetting)); showFlash = false } }

    // Engine-switch confirmation toast: a brief "Switched to MPV/ExoPlayer" at the bottom-center when the
    // user flips the engine via the HUD toggle. Mirrors the channel-flash pattern above.
    var engineMsg by remember { mutableStateOf<String?>(null) }
    var engineFlash by remember { mutableIntStateOf(0) }
    LaunchedEffect(engineFlash) { if (engineFlash > 0) { delay(1800); engineMsg = null } }

    // The skip button: for its first seconds (and whenever the controls are up), or the whole part.
    val skipWindowOpen by remember(activeSkip, skipButtonShow) {
        derivedStateOf {
            val a = activeSkip
            a != null && (skipButtonShow == tv.own.owntv.core.skip.SkipButtonShow.WHOLE ||
                position.value - a.enteredAtMs < SKIP_BUTTON_FIRST_MS)
        }
    }
    val showSkipPill = activeSkip != null && !isLive && error == null && !showNextCard && !showNextNotice &&
        (skipWindowOpen || controlsVisible)    // An automatic skip says so, in the same short toast the engine switch uses.
    val skippedTexts = mapOf(
        tv.own.owntv.core.skip.SkipKind.INTRO to stringResource(R.string.player_skipped_intro),
        tv.own.owntv.core.skip.SkipKind.RECAP to stringResource(R.string.player_skipped_recap),
        tv.own.owntv.core.skip.SkipKind.CREDITS to stringResource(R.string.player_skipped_credits),
        tv.own.owntv.core.skip.SkipKind.PREVIEW to stringResource(R.string.player_skipped_preview),
    )
    LaunchedEffect(skip) {
        skip.skipped.collect { kind -> engineMsg = skippedTexts[kind]; engineFlash++ }
    }
    // A channel juddering on ExoPlayer: say once that the other engine may play it smoothly. Longer than
    // the switch confirmation — this one has to be read.
    val smoothnessHint by player.smoothnessHint.collectAsStateWithLifecycle()
    val smoothnessHintText = stringResource(R.string.player_smoothness_hint)
    LaunchedEffect(smoothnessHint) {
        if (smoothnessHint) {
            engineMsg = smoothnessHintText
            delay(6_000)
            if (engineMsg == smoothnessHintText) engineMsg = null
        }
    }
    // Wrap the engine toggles so a click also surfaces the toast naming the engine we're switching TO.
    val toggleCompat: (() -> Unit)? = onToggleCompatMode?.let { cb -> {
        engineMsg = if (compatMode == true) switchedToExo else switchedToMpv; engineFlash++; cb()
    } }
    val toggleVod: (() -> Unit)? = onToggleVodEngine?.let { cb -> {
        engineMsg = if (vodOnExo == true) switchedToMpv else switchedToExo; engineFlash++; cb()
    } }

    // ---- Direct tune (channel-number entry) ----
    var digitBuffer by remember { mutableStateOf("") }
    var submissionRequest by remember { mutableStateOf<Int?>(null) }
    var submissionTick by remember { mutableIntStateOf(0) }

    var lookupInFlight by remember { mutableStateOf(false) }

    var tuneOsd by remember { mutableStateOf<TuneOsd?>(null) }
    var tuneOsdTick by remember { mutableIntStateOf(0) }

    val digitsActive = digitBuffer.isNotEmpty()
    val heldDigitKeys = remember { mutableSetOf<Key>() }

    val cancelDirectTune: () -> Unit = {
        digitBuffer = ""
        submissionRequest = null
        tuneOsd = null
        heldDigitKeys.clear()
        submissionTick++
        tuneOsdTick++
    }

    val zap: (Int) -> Unit = { d ->
        cancelDirectTune()
        (if (d < 0) onChannelUp else onChannelDown)?.invoke(); channelFlash++
    }

    // Restartable timeout: each new digit restarts the ~2 s window. On expiry, submit.
    LaunchedEffect(digitBuffer) {
        if (digitBuffer.isEmpty()) return@LaunchedEffect
        delay(DIRECT_TUNE_TIMEOUT_MS)
        val num = digitBuffer.toIntOrNull()
        digitBuffer = ""
        if (num != null) { submissionRequest = num; submissionTick++ }
        else tuneOsd = null
    }
    // Submission: keyed on the immutable tick so setting submissionRequest=null doesn't cancel us.
    // lookupInFlight covers only the suspend callback, not the result-display period.
    LaunchedEffect(submissionTick) {
        val num = submissionRequest ?: return@LaunchedEffect
        submissionRequest = null
        lookupInFlight = true
        val result = try {
            onTuneToNumber?.invoke(num)
        } finally {
            lookupInFlight = false
            // A KeyUp can be lost when focus or the window changes mid-entry (dialog, PiP, app switch),
            // which would strand that digit in the held set and make the key dead until the next KeyUp.
            // A completed submission ends the entry, so no held state can legitimately survive it.
            heldDigitKeys.clear()
        }
        tuneOsd = when (result) {
            is DirectTuneResult.Found -> TuneOsd.Tuned(result.channel)
            is DirectTuneResult.NotFound -> TuneOsd.Message(num.toString(), tuneNotFound)
            is DirectTuneResult.Ambiguous -> TuneOsd.Message(num.toString(), multipleChannels)
            is DirectTuneResult.Failed -> TuneOsd.Message(num.toString(), tuneFailed)
            is DirectTuneResult.Cancelled -> null
            null -> null
        }
        if (tuneOsd != null) tuneOsdTick++
    }
    // Result-feedback expiry, keyed on tuneOsdTick so a new entry invalidates the old timer. A tuned
    // channel holds the OSD until the new stream is actually on screen (the lookup returns the moment
    // playback is KICKED OFF, not when it starts) and then DIRECT_TUNE_FEEDBACK_MS longer.
    LaunchedEffect(tuneOsdTick) {
        when (val osd = tuneOsd) {
            is TuneOsd.Tuned -> {
                if (osd.info.restarted) {
                    withTimeoutOrNull(DIRECT_TUNE_PLAYBACK_WAIT_MS) {
                        // Two phases: the outgoing stream can still report playing for a beat (Stalker/mpv
                        // resolve their URL asynchronously), so wait for the teardown before the start.
                        snapshotFlow { isPlaying && !buffering && error == null }.first { !it }
                        snapshotFlow { (isPlaying && !buffering) || error != null }.first { it }
                    }
                }
                delay(DIRECT_TUNE_FEEDBACK_MS)
                tuneOsd = null
            }
            is TuneOsd.Message -> { delay(DIRECT_TUNE_FEEDBACK_MS); tuneOsd = null }
            is TuneOsd.Entry, null -> Unit
        }
    }
    // Cancellation triggers (CH+/-, D-pad, overlay open, HUD dialog open).
    LaunchedEffect(inert) { if (inert) cancelDirectTune() }
    LaunchedEffect(dialog) { if (dialog != HudDialog.NONE) cancelDirectTune() }
    // Channel-key cleanup: narrow to pending entry state only. Do not clear timed result feedback
    // from a successful tune that changed the playing channel.
    LaunchedEffect(directTuneContextKey) {
        if (digitBuffer.isNotEmpty() || submissionRequest != null) {
            digitBuffer = ""
            submissionRequest = null
            heldDigitKeys.clear()
            submissionTick++
            // Abandoned digits have no timer of their own — drop the card with the entry it belonged to.
            if (tuneOsd is TuneOsd.Entry) tuneOsd = null
        }
    }
    // Back cancels digit entry before it hides/exits controls.
    BackHandler(enabled = digitsActive) { digitBuffer = ""; tuneOsd = null }
    // glcn: Back on the next-episode card closes it (as Cancel), it does not leave the episode.
    BackHandler(enabled = showNextCard && !controlsVisible && !digitsActive) { autoNextDismissed = true; player.cancelAutoNext() }

    // Only for the "report this stream" button, whose readout is now gathered off the main thread.
    val hudScope = androidx.compose.runtime.rememberCoroutineScope()

    LaunchedEffect(forceShow) { if (forceShow) controlsVisible = true }
    // glcn: on live TV the chips (frame rate, bitrate) keep refreshing while the controls show.
    LaunchedEffect(controlsVisible, player, isLive) {
        if (!controlsVisible) return@LaunchedEffect
        player.refreshStreamChips()
        while (isLive) { kotlinx.coroutines.delay(2_500); player.refreshStreamChips() }
    }
    DisposableEffect(showInfo, player) {
        if (showInfo) player.refreshStreamChips()
        player.setBitrateTrackingEnabled(showInfo)
        onDispose { player.setBitrateTrackingEnabled(false) }
    }
    LaunchedEffect(controlsVisible, wakeTick, forceShow, inert, osdSetting) {
        // Don't auto-hide under an overlay — hiding is what triggers the catch-all focus grab below.
        // "Until Back" never hides them by itself; Back (the BackHandler above) does.
        val hideAfter = tv.own.owntv.core.settings.OsdRules.controlsMs(osdSetting)
        if (controlsVisible && !forceShow && !inert && hideAfter != null) { delay(hideAfter); controlsVisible = false }
    }
    // Keyed on the button only while the controls are hidden: with them up, the button appearing or going
    // must not move focus — it would pull a scrub on the timeline back to Play.
    val skipPillTakesFocus = showSkipPill && !controlsVisible
    LaunchedEffect(controlsVisible, error, dialog, inert, showNextCard, skipPillTakesFocus, cinemaTab) {
        // Never steal focus while a dialog is open (its rows own it) or while a shell overlay is up
        // (inert — the overlay owns the D-pad); when either closes this re-runs and hands focus back.
        if (dialog != HudDialog.NONE || inert) return@LaunchedEffect
        // glcn: the cinema panel owns focus while it is open (its selected tab).
        if (cinemaTab != null && error == null) {
            kotlinx.coroutines.delay(16)
            runCatching { panelFocus.requestFocus() }
            return@LaunchedEffect
        }
        // The next-episode countdown card owns focus while it's up so Play now / Cancel are reachable.
        if (showNextCard) { runCatching { nextFocus.requestFocus() }; return@LaunchedEffect }
        if (controlsVisible) {
            val toSeek = focusSeekOnShow
            focusSeekOnShow = false
            when {
                error != null -> runCatching { retryFocus.requestFocus() }
                // Falls back to Play when no timeline is drawn after all (no duration yet, say).
                toSeek -> runCatching { seekFocus.requestFocus() }.onFailure { runCatching { playFocus.requestFocus() } }
                else -> runCatching { playFocus.requestFocus() }
            }
        // With the controls hidden the skip button takes focus, so OK skips; the controls keep theirs.
        } else if (skipPillTakesFocus) {
            runCatching { skipFocus.requestFocus() }.onFailure { runCatching { catchFocus.requestFocus() } }
        } else runCatching { catchFocus.requestFocus() }
    }

    // The player sits over opaque video (never a glass surface — see Glass.kt), so its HUD buttons
    // stay flat regardless of glass mode: opt out of the DIALOGS default explicitly.
    val remoteShortcuts = LocalRemoteShortcuts.current
    var shortcutKeyCode by remember { mutableIntStateOf(android.view.KeyEvent.KEYCODE_UNKNOWN) }
    var shortcutPressedAt by remember { mutableStateOf(0L) }
    // glcn: a held shortcut acts once it has been held long enough, not only on release.
    var shortcutLongFired by remember { mutableStateOf(false) }
    val okPress = remember { PlayerOkPressTracker() }
    val okHoldScope = androidx.compose.runtime.rememberCoroutineScope()
    val okHoldJob = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
    // glcn: ▼ held for the previous channel — 0 idle, 1 down, 2 the hold fired.
    val downHold = remember { IntArray(1) }
    val downHoldJob = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
    val dispatchPlayerShortcut: (RemoteShortcutAction) -> Unit = { action ->
        when (action) {
            RemoteShortcutAction.OPEN_SUBTITLE_CONTROLS -> { controlsVisible = true; dialog = HudDialog.SUBS }
            RemoteShortcutAction.OPEN_AUDIO_CONTROLS -> { controlsVisible = true; dialog = HudDialog.AUDIO }
            RemoteShortcutAction.OPEN_ASPECT_CONTROLS -> { controlsVisible = true; dialog = HudDialog.ZOOM }
            RemoteShortcutAction.TOGGLE_PLAYBACK_INFO -> showInfo = !showInfo
            // glcn: the programme in full (its picture and synopsis); on films and episodes, their own info.
            RemoteShortcutAction.OPEN_PROGRAMME_INFO -> if (isLive && onProgrammeInfo != null) { controlsVisible = false; onProgrammeInfo() } else showInfo = !showInfo
            // glcn: the SHIELD remote's one-touch actions.
            RemoteShortcutAction.CHANNEL_NEXT -> if (canZap) zap(1)
            RemoteShortcutAction.CHANNEL_PREVIOUS -> if (canZap) zap(-1)
            RemoteShortcutAction.OPEN_CHANNEL_LIST -> onOpenChannelList?.invoke() ?: remoteShortcuts.dispatch(action)
            RemoteShortcutAction.TOGGLE_FAVORITE -> onToggleFavorite?.invoke()
            RemoteShortcutAction.RECORD -> onRecordThis?.invoke()
            RemoteShortcutAction.SLEEP_TIMER -> { controlsVisible = true; dialog = HudDialog.SLEEP_TIMER }
            RemoteShortcutAction.TOGGLE_ENGINE -> (onToggleCompatMode ?: onToggleVodEngine)?.invoke()
            RemoteShortcutAction.NEXT_AUDIO_TRACK -> {
                val tracks = player.audioTracks()
                if (tracks.size > 1) {
                    val i = tracks.indexOfFirst { it.selected }
                    player.selectAudio(tracks[(i + 1).mod(tracks.size)].mpvId)
                }
            }
            RemoteShortcutAction.TOGGLE_SUBTITLES -> {
                val subs = player.textTracks()
                if (subs.any { it.selected }) player.disableSubtitles()
                else subs.firstOrNull { !it.image } ?.let { player.selectSubtitle(it.mpvId) } ?: subs.firstOrNull()?.let { player.selectSubtitle(it.mpvId) }
            }
            else -> remoteShortcuts.dispatch(action)
        }
    }
    Box(
        modifier = modifier.fillMaxSize()
            .onPreviewKeyEvent { e ->
            // The 3-second "Next episode" notice at the end credits: any key stays on the credits.
            if (showNextNotice && !inert && dialog == HudDialog.NONE) {
                if (e.type == KeyEventType.KeyDown) { autoNextDismissed = true; player.cancelAutoNext() }
                return@onPreviewKeyEvent true
            }
            // ---- Direct-tune digit capture (before the existing KeyDown guard) ----
            // Number keys are consumed globally here, HUD visible or not: on a TV remote a digit press
            // during live playback can only mean "tune to this channel", and swallowing both KeyDown and
            // KeyUp keeps a half-typed number from leaking into whatever else is focused underneath.
            // onTuneToNumber is null outside fullscreen live (see OwnTVShell), so nothing else is affected.
            if (onTuneToNumber != null && !inert && dialog == HudDialog.NONE) {
                val digit = keyToDigit(e.key)
                if (digit != null) {
                    if (e.type == KeyEventType.KeyUp) {
                        heldDigitKeys.remove(e.key)
                        return@onPreviewKeyEvent true
                    }
                    if (e.type == KeyEventType.KeyDown) {
                        if (lookupInFlight || !heldDigitKeys.add(e.key)) {
                            return@onPreviewKeyEvent true
                        }
                        val enteredDigits = digitBuffer + digit
                        tuneOsd = TuneOsd.Entry(enteredDigits)
                        tuneOsdTick++
                        if (enteredDigits.length == MAX_DIRECT_TUNE_DIGITS) {
                            digitBuffer = ""
                            submissionRequest = enteredDigits.toIntOrNull()
                            submissionTick++
                        } else {
                            digitBuffer = enteredDigits
                        }
                        return@onPreviewKeyEvent true
                    }
                }
                // Enter/Center/NumpadEnter: submit immediately while digits are pending.
                if (e.type == KeyEventType.KeyDown && !lookupInFlight && digitsActive &&
                    (e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter)
                ) {
                    val num = digitBuffer.toIntOrNull()
                    digitBuffer = ""
                    if (num != null) { submissionRequest = num; submissionTick++ }
                    return@onPreviewKeyEvent true
                }
            }
            // A dedicated TV channel key belongs to the channel player for the whole session. Handle it
            // before configurable browse shortcuts so an OSD button, an engine handoff, or a paging binding
            // cannot temporarily claim it. KeyUp is swallowed too, keeping the complete press inside the HUD.
            if (canZap && (e.key == Key.ChannelUp || e.key == Key.ChannelDown)) {
                // glcn: one channel per press — a held key used to run through the list.
                if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) {
                    zap(zapDirection(up = e.key == Key.ChannelUp, remoteOptions))
                }
                return@onPreviewKeyEvent true
            }
            // Configured player shortcuts run inside this original, stable preview handler. Direct
            // tune above has first priority, so number keys keep changing live channels fullscreen.
            if (remoteShortcuts.enabled && !inert && dialog == HudDialog.NONE && !digitsActive) {
                val keyCode = e.nativeKeyEvent.keyCode
                val keyBindings = remoteShortcuts.bindings.filter {
                    it.keyCode == keyCode &&
                        it.action != RemoteShortcutAction.PAGE_TOWARD_FIRST &&
                        it.action != RemoteShortcutAction.PAGE_TOWARD_LAST &&
                        it.action != RemoteShortcutAction.JUMP_TO_FIRST &&
                        it.action != RemoteShortcutAction.JUMP_TO_LAST &&
                        // glcn: a live-TV action leaves the button to its own job elsewhere (⏪ ⏩ seek a film).
                        (canZap || it.action !in tv.own.owntv.core.settings.RemoteShortcutBindings.liveOnly)
                }
                if (keyBindings.isNotEmpty()) {
                    when (e.type) {
                        KeyEventType.KeyDown -> {
                            if (shortcutKeyCode != keyCode) {
                                shortcutKeyCode = keyCode
                                shortcutPressedAt = e.nativeKeyEvent.eventTime
                                shortcutLongFired = false
                            } else if (!shortcutLongFired &&
                                e.nativeKeyEvent.eventTime - shortcutPressedAt >= PLAYER_SHORTCUT_LONG_PRESS_MS
                            ) {
                                keyBindings.firstOrNull { it.press == RemoteShortcutPress.LONG }?.let {
                                    shortcutLongFired = true
                                    dispatchPlayerShortcut(it.action)
                                }
                            }
                            return@onPreviewKeyEvent true
                        }
                        KeyEventType.KeyUp -> if (shortcutKeyCode == keyCode) {
                            val heldLong = e.nativeKeyEvent.eventTime - shortcutPressedAt >= PLAYER_SHORTCUT_LONG_PRESS_MS
                            val binding = if (heldLong) {
                                keyBindings.firstOrNull { it.press == RemoteShortcutPress.LONG }
                                    ?: keyBindings.firstOrNull { it.press == RemoteShortcutPress.SHORT }
                            } else {
                                keyBindings.firstOrNull { it.press == RemoteShortcutPress.SHORT }
                            }
                            shortcutKeyCode = android.view.KeyEvent.KEYCODE_UNKNOWN
                            if (!shortcutLongFired) binding?.let { dispatchPlayerShortcut(it.action) }
                            shortcutLongFired = false
                            return@onPreviewKeyEvent true
                        }
                    }
                }
            }
            // Player buttons: OK with the controls hidden. No plan (the default) leaves OK to the code below.
            if (isPlayerOkKey(e.key) && e.type != KeyEventType.Unknown) {
                val okPlan = if (controlsVisible || showNextCard || showSkipPill || inert || dialog != HudDialog.NONE || digitsActive || onToastOk != null) null
                    else playerOkPlan(remoteOptions, PlayerOkTargets(channelList = onOpenChannelList != null, guide = isLive, programmeInfo = isLive))
                val ok = okPress.onKey(e.type == KeyEventType.KeyDown, e.nativeKeyEvent.repeatCount, e.nativeKeyEvent.eventTime, okPlan)
                val doOk: (PlayerOkOutcome) -> Unit = { outcome ->
                    when (outcome) {
                        PlayerOkOutcome.SHOW_CONTROLS -> controlsVisible = true
                        PlayerOkOutcome.CHANNEL_LIST -> (onOpenQuickGuide ?: onOpenChannelList)?.invoke()
                        PlayerOkOutcome.GUIDE -> dispatchPlayerShortcut(RemoteShortcutAction.OPEN_GUIDE)
                        PlayerOkOutcome.PROGRAMME_INFO -> channelFlash++
                    }
                }
                // glcn: the hold is timed from the first KeyDown, not left to the remote's key repeat.
                if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0 && okPlan?.hold != null) {
                    okHoldJob[0]?.cancel()
                    okHoldJob[0] = okHoldScope.launch {
                        kotlinx.coroutines.delay(PLAYER_OK_HOLD_MS)
                        okPress.holdDue(android.os.SystemClock.uptimeMillis())?.let(doOk)
                    }
                } else if (e.type == KeyEventType.KeyUp) {
                    okHoldJob[0]?.cancel(); okHoldJob[0] = null
                }
                if (ok is PlayerOkResult.Fire) doOk(ok.outcome)
                if (ok != PlayerOkResult.Pass) return@onPreviewKeyEvent true
            }
            // glcn: ▼ with the controls hidden — a tap zaps down as before (on release), holding it goes back to the
            // previous channel (and holding again returns), the "last channel" key of a set-top box.
            if (e.key == Key.DirectionDown && canZap && isLive && !controlsVisible && onPreviousChannel != null) {
                when (e.type) {
                    KeyEventType.KeyDown -> if (e.nativeKeyEvent.repeatCount == 0) {
                        downHold[0] = 1
                        downHoldJob[0]?.cancel()
                        downHoldJob[0] = okHoldScope.launch {
                            kotlinx.coroutines.delay(PLAYER_OK_HOLD_MS)
                            if (downHold[0] == 1) { downHold[0] = 2; onPreviousChannel() }
                        }
                    }
                    KeyEventType.KeyUp -> {
                        downHoldJob[0]?.cancel(); downHoldJob[0] = null
                        // glcn (TV profile): a tap raises the TV strip instead of zapping (CH± still zap).
                        if (downHold[0] == 1) { if (onOpenStrip != null) onOpenStrip() else zap(zapDirection(up = false, remoteOptions)) }
                        downHold[0] = 0
                    }
                    else -> Unit
                }
                return@onPreviewKeyEvent true
            }
            // ---- Existing key handling (unchanged, but skip for digit KeyUp already consumed above) ----
            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when {
                // Channel surfing: media prev/next always zap alongside the dedicated CH keys handled
                // above. D-pad Up/Down zap ONLY on live streams while the HUD is hidden (when it's visible,
                // Up/Down navigate the controls) —
                // this is the only way to change channels on remotes without CH keys (e.g. Fire TV).
                //
                // Direction is channel-number order, not list-position order: "up" (CH+, D-pad Up) is
                // the NEXT channel — further down an ascending list, delta +1 — matching the
                // de facto TV convention (Live Channels, YouTube TV, Pluto TV). CH and D-pad keys move together:
                // Swap channel up/down flips both (see zapDirection), never the media keys. Wrapping is
                // intended: CH-/Down from the first channel lands on the last, and vice versa.
                // glcn: a held key changes one channel, not one per key repeat (it ran through the list).
                canZap && e.key == Key.MediaNext -> { if (e.nativeKeyEvent.repeatCount == 0) zap(1); true }
                canZap && e.key == Key.MediaPrevious -> { if (e.nativeKeyEvent.repeatCount == 0) zap(-1); true }
                //
                // Player buttons can give D-pad Up/Down another job instead: Down shows the controls and
                // Up opens the recently watched channels (the controls when there is no such list), or
                // nothing at all. The CH keys above zap whatever the choice.
                !controlsVisible && isLive && (e.key == Key.DirectionUp || e.key == Key.DirectionDown) -> {
                    val up = e.key == Key.DirectionUp
                    val fresh = e.nativeKeyEvent.repeatCount == 0 // glcn: one step per press, not per key repeat
                    when (remoteOptions.dpadUpDown) {
                        // glcn: ▼ opens the channel strip where there is one; ▲ zaps.
                        PlayerDpadUpDownAction.ZAP -> if (!canZap) false else {
                            if (fresh) { if (!up && onOpenStrip != null) onOpenStrip() else zap(zapDirection(up, remoteOptions)) }
                            true
                        }
                        PlayerDpadUpDownAction.CONTROLS_AND_HISTORY -> {
                            if (fresh) { if (up && onOpenHistoryList != null) onOpenHistoryList() else controlsVisible = true }
                            true
                        }
                        PlayerDpadUpDownAction.DISABLED -> true
                    }
                }
                // Left/Right with the controls hidden: reveal them on the timeline and take the first
                // step, so the jump is seen and holding the key goes on scrubbing the bar itself. Physical
                // keys, like the bars: left is back in time in every locale. A film always does this; a
                // live channel only with its archive and the setting on — otherwise the lists below.
                // Decided in the bottom bar's own order: a channel with an archive draws the live timeline
                // even while rewound (when the engine is playing a file and calls it not live), so that
                // is what the keys scrub; only without one does a film's seek bar apply.
                !controlsVisible && error == null && (e.key == Key.DirectionLeft || e.key == Key.DirectionRight) &&
                    // glcn: with the next-episode card up, ◀ ▶ move between its buttons — ▶ used to seek to the
                    // end and start the next episode instead of reaching Cancel.
                    !showNextCard &&
                    // glcn: on a live channel ◀ always opens the zap deck; rewinding is OK, then ◀ on the bar (or ⏪).
                    !(isLive && onOpenChannelList != null && e.key == Key.DirectionLeft) &&
                    (if (onScrubLive != null) liveLeftRightRewinds else !isLive && duration > 0L) -> {
                    val back = e.key == Key.DirectionLeft
                    if (onScrubLive != null) {
                        onScrubLive(if (back) LIVE_SCRUB_STEP_SEC else -LIVE_SCRUB_STEP_SEC)
                    } else {
                        val step = player.seekStepMs.value
                        player.seekBy(if (back) -step else step)
                    }
                    focusSeekOnShow = true
                    controlsVisible = true
                    true
                }
                // The category list lives at logical Start; history lives at logical End.
                onOpenChannelList != null && !controlsVisible &&
                    e.key.horizontalDirection(layoutDirection) == HorizontalDirection.START -> { onOpenChannelList(); true }
                onOpenHistoryList != null && !controlsVisible &&
                    e.key.horizontalDirection(layoutDirection) == HorizontalDirection.END -> { onOpenHistoryList(); true }
                onToastOk != null && !controlsVisible &&
                    (e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter) -> { onToastOk(); true }
                controlsVisible -> { wakeTick++; false }
                else -> false
            }
        },
    ) {
        // glcn: the cast page, on the face picked in the Info tab (the film waits, paused).
        val castInfo = cinema
        castAt?.let { start ->
            if (castInfo != null) {
                val people = castInfo.people.ifEmpty { castInfo.cast.map { tv.own.owntv.core.metadata.CastMember(it) } }
                tv.own.owntv.glcn.CastPage(
                    film = castInfo.show ?: castInfo.title, backdrop = castInfo.backdropUrl, cast = people, currentId = castInfo.movieId ?: -1L,
                    onOpen = { m -> castAt = null; onOpenFilm?.invoke(m) }, onDismiss = { castAt = null }, startAt = start,
                )
            }
        }
        // glcn: the pause screen, a few seconds into a pause once the controls have gone (any key brings them back).
        if (pauseScreen && cinema != null && !showNextCard) {
            CinemaPauseScreen(cinema, position = { position.value }, duration = duration)
        }
        if (!controlsVisible && !showNextCard) {
            Box(
                Modifier.fillMaxSize().focusRequester(catchFocus).focusable()
                    .onKeyEvent { e -> if (e.type == KeyEventType.KeyDown && e.key != Key.Back) { controlsVisible = true; true } else false },
            )
        }

        // Stream technical info — drawn over everything (and kept up even when the controls auto-hide), so
        // you can read live bitrate/buffer while watching. Toggled from the bottom bar's info button.
        if (showInfo) {
            // Sits clear of the taller unified top strip (logo + guide) rather than under a title row.
            StreamInfoOverlay(player, modifier = Modifier.align(Alignment.TopEnd).padding(top = 112.dp, end = 20.dp))
        }

        // Top-left OSD stack: the channel card (briefly on a zap, or the freshly tuned channel) plus the
        // direct-tune card, which pushes down under it. Drawn outside the controls-visible block so both
        // zapping and digit entry stay visible with the HUD hidden. With the controls up the unified top
        // strip already names the channel, so only a direct tune — whose card names the channel the stream
        // is still switching to — draws here.
        val tuned = (tuneOsd as? TuneOsd.Tuned)?.info
        Column(
            modifier = Modifier.align(Alignment.TopStart)
                .padding(start = 44.dp, top = if (controlsVisible) 92.dp else 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isLive && !stripOpen && (tuned != null || (showFlash && !controlsVisible))) {
                // A fresh tune drives the card from the lookup result, not player metadata: the Stalker and
                // mpv paths publish their metadata after an async resolve, which would show the old channel.
                val named = tuned ?: zapChannel
                if (named != null) {
                    ChannelOsdCard(title = named.name, subtitle = named.number?.let { stringResource(R.string.player_channel_number, it) }, logoUrl = named.logoUrl, guide = zapGuide)
                } else {
                    ChannelCard(player, guide = zapGuide)
                }
            }
            when (val osd = tuneOsd) {
                is TuneOsd.Entry -> ChannelNumberCard(osd.digits)
                is TuneOsd.Message -> ChannelNumberCard(osd.digits, error = osd.text)
                is TuneOsd.Tuned, null -> Unit
            }
        }

        // The REC badge, and it is deliberately OUTSIDE `if (controlsVisible)`.
        //
        // The shell hides the status pill during fullscreen playback, so without this a recording
        // running behind the picture would be completely invisible — which is the one thing that
        // must not happen. It is drawn whenever anything is recording, HUD up or down, and it is not
        // focusable and not interactive: stopping a recording is the Recordings screen's job, and a
        // stop button one stray D-pad press from the middle of a programme is not a kindness.
        RecordingBadge(modifier = Modifier.align(Alignment.TopEnd))

        if (controlsVisible && cinemaMode && error == null && cinema != null) {
            // glcn: films and episodes — the cinema banner, or the side panel with the picture slid left.
            val tech = rememberCinemaTech(player)
            // glcn: 4K / HDR pictures slide left with the panel again — the crash was the libass layer, not the resize.
            androidx.compose.runtime.SideEffect { tv.own.owntv.glcn.CinemaStage.keepFullPicture = false }
            val openTab = cinemaTab
            if (openTab == null) {
                CinemaBanner(
                    player = player, info = cinema, tech = tech,
                    position = { position.value }, duration = duration, isPlaying = isPlaying,
                    hasNext = nav.hasNext, hasEpisodes = cinemaEpisodes.size > 1 && onPlayEpisode != null,
                    playFocus = playFocus, seekFocus = seekFocus,
                    onOpen = { cinemaTab = it },
                    onNext = { player.next() },
                    hasChapters = chapters.size > 1,
                    chapterMarks = chapters.map { it.startMs },
                )
                Box(Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 40.dp)) {
                    PlayerClock(watchingMs = watchingWallMs?.invoke())
                }
            } else {
                CinemaPanel(
                    tab = openTab, onTab = { cinemaTab = it },
                    player = player, info = cinema, tech = tech,
                    episodes = cinemaEpisodes, episodeIndex = cinemaEpisodeIndex, onPlayEpisode = onPlayEpisode,
                    actions = CinemaActions(
                        openDialog = { dialog = it },
                        vodOnExo = vodOnExo, onToggleEngine = toggleVod,
                        onPip = onPip?.let { pip -> { cinemaTab = null; pip() } },
                        onAudioOnly = onAudioMode?.let { a -> { cinemaTab = null; a() } },
                        favorite = favorite, onToggleFavorite = onToggleFavorite,
                        onTechDetails = { cinemaTab = null; showInfo = !showInfo },
                        onSearchSubtitles = onSearchSubtitles?.let { open -> { cinemaTab = null; open() } },
                        onLocalSubtitle = onSelectLocalSubtitle?.let { open -> { cinemaTab = null; open() } },
                        onCast = { i -> if (player.isPlaying.value) player.togglePlayPause(); cinemaTab = null; castAt = i },
                    ),
                    focus = panelFocus,
                    chapters = chapters,
                    position = { position.value },
                )
            }
        } else if (controlsVisible) {
            // glcn: the bar rises gently from the foot of the screen each time it is called (not in light mode).
            val rise = remember { androidx.compose.animation.core.Animatable(if (tv.own.owntv.glcn.LowRam.on) 1f else 0f) }
            val riseSpec = tv.own.owntv.ui.theme.ownTvTween<Float>(HUD_RISE_MS, androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f))
            LaunchedEffect(Unit) { rise.animateTo(1f, riseSpec) }
            var barHeightPx by remember { mutableIntStateOf(0) } // glcn: the dock's height, for the Cine / Lateral banner
            // glcn: rewound into the archive, the dock's own card is back (it shows the replayed programme).
            val wideBanner by remember(liveBannerWide) { androidx.compose.runtime.derivedStateOf { liveBannerWide != null && tv.own.owntv.glcn.LiveBanner.wide && watchingWallMs?.invoke() == null } }
            val risen = Modifier.graphicsLayer { translationY = (1f - rise.value) * HUD_RISE_DP.dp.toPx(); alpha = 0.25f + 0.75f * rise.value }
            // glcn: Cine banner — the shade and the controls stay dark with white ink in both themes (over the picture).
            val cinePalette = if (isLive && wideBanner && tv.own.owntv.glcn.LiveBanner.style == tv.own.owntv.glcn.LiveBanner.Style.CINE) tv.own.owntv.ui.theme.StagePalette.Dark else tv.own.owntv.ui.theme.LocalStagePalette.current
            // Scrims: a FLAT semi-transparent panel behind the controls, feathered to transparent only at
            // the inner edge. A pure gradient faded out exactly where the chips and the Now/Next text sit,
            // so those washed out on bright scenes; a hard-edged band would instead draw a visible seam
            // across the picture. The colour stops give the panel first, then the feather.
            // glcn: on live TV the top only carries the slim pill, which has its own shade — a short, light wash is
            // enough there, so the picture is not veiled (in the light theme it looked like fog over the match).
            Box(Modifier.align(Alignment.TopStart).fillMaxWidth().height(if (isLive) 120.dp else 210.dp)
                .gradientWash(
                    vertical = true,
                    0.0f to hudShade(if (isLive) 0.45f else 0.8f),
                    0.5f to hudShade(if (isLive) 0.25f else 0.72f),
                    1.0f to Color.Transparent,
                ))
            // glcn: live TV's bar has no panel of its own any more — this shade carries its text, a little deeper.
            // glcn: Lateral — no wash over the picture; the controls carry their own glass strip (see the BottomBar).
            val lateralBar = isLive && wideBanner && tv.own.owntv.glcn.LiveBanner.style == tv.own.owntv.glcn.LiveBanner.Style.LATERAL
            androidx.compose.runtime.CompositionLocalProvider(tv.own.owntv.ui.theme.LocalStagePalette provides cinePalette) {
            if (!lateralBar) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(if (isLive) 280.dp else 260.dp).graphicsLayer { alpha = rise.value }
                .gradientWash(
                    vertical = true,
                    0.0f to Color.Transparent,
                    // glcn: the feather starts lower, so the shade covers the bar and its words, not the picture above.
                    0.55f to hudShade(if (isLive) 0.74f else 0.68f),
                    1.0f to hudShade(if (isLive) 0.88f else 0.78f),
                ))
            }

            // The active engine (MPV/EXO) leads the mini chips so users can always tell which player is on.
            // One unified strip: back · logo · chips-over-channel-name · Now/Next guide. The channel name
            // used to be drawn twice (here and in a floating card below), with the guide stranded on the
            // right edge — that space belongs to the history list now.
            // glcn: live TV — the clock in the top-right corner with the programme card under it; the
            // channel itself moves down into the dock (see the header below). Films keep the top bar.
            if (isLive && error == null) {
                // Side by side, card then clock, on one line along the top: stacked, the card reached down
                // to the middle of the screen, where the play/pause controls sit.
                // glcn: the status pill in the top centre — the corners are where channels put their logo (right)
                // and their scoreboard (left).
                Row(
                    Modifier.align(Alignment.TopCenter).padding(top = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    PlayerClock(watchingMs = watchingWallMs?.invoke())
                }
            } else {
            TopBar(
                player, isLive, listOfNotNull(engineChip) + streamChips.ifEmpty { listOfNotNull(videoRes) }, duration, onBack,
                modifier = Modifier.align(Alignment.TopStart),
                below = matchLine,
                trailing = if (error == null) liveEpgCard else null,
                // Hidden behind an error overlay along with the rest of the chrome: a clock ticking
                // over a failure message just draws the eye to the wrong thing.
                centre = if (error == null) {
                    { PlayerClock(watchingMs = watchingWallMs?.invoke()) }
                } else null,
            )
            }

            // Hide the transport (play/seek/prev/next) and bottom bar while an error is up — the error
            // overlay owns the screen with its own Retry, so the play/rewind/forward must not show behind it.
            if (error == null) {
                // glcn: Cine / Lateral — the programme over the picture, clear of the dock (its height measured).
                // glcn: each banner style lays the whole bar out its own way (see the BottomBar call below):
                // Cine — words over the picture above a bare row of controls, the channel small in the top left;
                // Lateral — everything but the controls in a full-height column on the left, the controls beside it;
                // Ficha — one glass panel holding the channel, the programme and the controls (drawn in the bar).
                val bannerStyle = tv.own.owntv.glcn.LiveBanner.style
                if (isLive && liveBannerWide != null && wideBanner) {
                    val barDp = with(androidx.compose.ui.platform.LocalDensity.current) { barHeightPx.toDp() }
                    if (bannerStyle == tv.own.owntv.glcn.LiveBanner.Style.CINE) {
                        liveBannerWide(Modifier.align(Alignment.BottomStart).then(risen).padding(bottom = barDp))
                        CineChannelTag(player, streamChips.ifEmpty { listOfNotNull(videoRes) }, Modifier.align(Alignment.TopStart).then(risen).padding(start = 56.dp, top = 36.dp))
                    } else if (bannerStyle == tv.own.owntv.glcn.LiveBanner.Style.LATERAL) {
                        Column(
                            Modifier.align(Alignment.TopStart).then(risen).padding(start = 24.dp, top = 24.dp, bottom = 24.dp)
                                .fillMaxWidth(LATERAL_SHARE).fillMaxHeight()
                                .clip(RoundedCornerShape(24.dp)).background(hudShade(0.84f)).padding(18.dp),
                        ) {
                            LiveChannelHeader(player, streamChips.ifEmpty { listOfNotNull(videoRes) }, onBack)
                            Spacer(Modifier.height(14.dp))
                            liveBannerWide(Modifier.weight(1f))
                        }
                    }
                }
                CenterControls(player, nav, isPlaying, isLive, onRewindLive, onForwardLive, timeshiftOffset, playFocus, modifier = Modifier.align(Alignment.Center)
                    // glcn: clear of the now/next card's top edge. On a channel that can be rewound the bar below is taller
                    // (the timeline and the "on air now" line) and the programme card, wider since the Compact banner
                    // grew, came up over the transport: there it sits well above the card.
                    .offset(y = if (isLive && onRewindLive != null) REWIND_TRANSPORT_LIFT.dp else (-48).dp), buffering = buffering)

                val reportDuration = duration.takeIf { it > 0 }?.let { formatTime(it) }
                val reportSavedMessage = stringResource(R.string.player_report_saved)

                androidx.compose.runtime.CompositionLocalProvider(tv.own.owntv.ui.theme.LocalStagePalette provides cinePalette) {
                BottomBar(
                    seekFocus = seekFocus,
                    seekUpFocus = if (showSkipPill) skipFocus else null,
                    player = player, isLive = isLive, position = { position.value }, duration = duration,
                    volume = volume, audioCount = audioCount, subCount = subCount, zoomMode = zoomMode,
                    speedLabel = formatSpeed(speed),
                    onScrubLive = onScrubLive, timeshiftOffset = timeshiftOffset, onGoToLive = onGoToLive,
                    liveProgrammes = liveProgrammes,
                    liveGaps = liveGaps,
                    onOpenJumpBack = if (onJumpBack != null || onOpenArchive != null) { { hudScope.launch { if (onOpenArchive?.invoke() != true) dialog = HudDialog.JUMP_BACK } } } else null,
                    jumpBackIsArchive = catchupOpensArchive,
                    onPreviousChannel = onPreviousChannel,
                    onChannels = if (isLive) onOpenChannelList?.let { open -> { controlsVisible = false; open() } } else null,
                    onGuide = if (isLive) onOpenGuide?.let { open -> { controlsVisible = false; open() } } else null,
                    onOtherChannels = onOtherChannels, otherChannelsCount = otherChannelsCount, onChannelCopies = onChannelCopies,
                    hasSources = sources != null,
                    compatMode = compatMode, onToggleCompatMode = toggleCompat,
                    vodOnExo = vodOnExo, onToggleVodEngine = toggleVod,
                    onInfo = { if (isLive && onProgrammeInfo != null) { controlsVisible = false; onProgrammeInfo() } else showInfo = !showInfo }, infoOn = showInfo,
                    onReport = {
                        val meta = player.currentMeta.value
                        // The readout is gathered on the player's own thread now, so the report is
                        // written from a coroutine. The confirmation still flashes immediately — the user
                        // pressed a button and must see it acknowledged.
                        // Read at the press, not per tick.
                        val reportPosition = tv.own.owntv.ui.components.formatTimestamp(reportResources, position.value)
                        hudScope.launch {
                            val snapshot = buildString {
                                appendLine(player.streamInfo().joinToString("\n") { (k, v) -> "  $k: $v" })
                                appendLine("  position: $reportPosition${reportDuration?.let { " / $it" }.orEmpty()}")
                                // glcn: the file's own sheet, read before it played, against this device.
                                meta.contentKey?.let { tv.own.owntv.player.MediaProbe.sheet(it) }?.let { sheet ->
                                    tv.own.owntv.player.MediaProbe.verdict(sheet, tv.own.owntv.player.DeviceMediaMap.snapshot(reportContext))
                                }?.forEach { appendLine("  file · $it") }
                            }
                            PlaybackErrorLog.report(
                                context = reportContext,
                                engine = engineChip ?: "?",
                                live = isLive,
                                title = meta.title,
                                snapshot = snapshot,
                            )
                        }
                        engineMsg = reportSavedMessage
                        engineFlash++
                    },
                    favorite = favorite, onToggleFavorite = onToggleFavorite,
                    onOpenDialog = { dialog = it }, onPip = onPip, onAudioMode = onAudioMode,
                    onMultiview = onMultiview, onRecordThis = onRecordThis, recordingThis = recordingThis, onBack = onBack,
                    modifier = Modifier.align(Alignment.BottomStart).then(risen)
                        .then(
                            when {
                                !(isLive && wideBanner) -> Modifier
                                // Lateral: the controls beside the column, not under it.
                                bannerStyle == tv.own.owntv.glcn.LiveBanner.Style.LATERAL ->
                                    // Its bottom edge level with the column's, on a glass strip of the column's own shade.
                                    Modifier.padding(start = with(androidx.compose.ui.platform.LocalConfiguration.current) { screenWidthDp.dp } * LATERAL_SHARE + 40.dp, end = 24.dp, bottom = 24.dp)
                                        .clip(RoundedCornerShape(24.dp)).background(hudShade(0.84f)).padding(vertical = 2.dp)
                                // Ficha: one glass panel round the channel, the programme and the controls.
                                bannerStyle == tv.own.owntv.glcn.LiveBanner.Style.FICHA ->
                                    Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp).clip(RoundedCornerShape(26.dp)).background(hudShade(0.78f)).padding(vertical = 2.dp)
                                else -> Modifier
                            },
                        )
                        .onSizeChanged { barHeightPx = it.height },
                    // glcn: Ficha — the channel and the controls on one line, the programme under them.
                    toolsUp = isLive && wideBanner && bannerStyle == tv.own.owntv.glcn.LiveBanner.Style.FICHA,
                    belowHeader = if (isLive && wideBanner && bannerStyle == tv.own.owntv.glcn.LiveBanner.Style.FICHA) liveBannerWide?.let { b ->
                        {
                            Column {
                                FichaChannelLine(player, streamChips.ifEmpty { listOfNotNull(videoRes) })
                                b(Modifier)
                            }
                        }
                    } else null,
                    // glcn: the other styles keep an empty side, so the dock stays as low as with the card.
                    side = if (isLive && !wideBanner) liveEpgCard else if (isLive) ({ }) else null,
                    header = when {
                        !isLive -> null
                        // Cine and Lateral: the channel is elsewhere (top left / the column).
                        wideBanner && bannerStyle != tv.own.owntv.glcn.LiveBanner.Style.FICHA -> null
                        wideBanner && liveBannerWide != null -> { { LiveChannelHeader(player, streamChips.ifEmpty { listOfNotNull(videoRes) }, onBack) } }
                        else -> { { LiveChannelHeader(player, streamChips.ifEmpty { listOfNotNull(videoRes) }, onBack) } }
                    },
                )
                }
            }
        }

        // Next-episode countdown card (VOD queue only) — surfaces the automatic advance with Play now /
        // Cancel. Shown independently of the main controls so it appears even after they auto-hide.
        if (showNextCard && cinemaMode) {
            // glcn: films and episodes — the next one's picture in the corner.
            CinemaNextCard(
                seconds = { ((msToAdvance() + 999L) / 1000L).toInt().coerceIn(0, 30) },
                title = nextUpTitle ?: "",
                art = nextEpisodeArt, code = nextEpisodeCode,
                playFocus = nextFocus,
                onPlayNow = { autoNextDismissed = true; player.next() },
                onCancel = { autoNextDismissed = true; player.cancelAutoNext() },
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 48.dp, bottom = 48.dp),
            )
        } else if (showNextCard) {
            NextEpisodeCard(
                seconds = { ((msToAdvance() + 999L) / 1000L).toInt().coerceIn(0, 30) },
                title = nextUpTitle ?: "",
                playFocus = nextFocus,
                onPlayNow = { autoNextDismissed = true; player.next() },
                onCancel = { autoNextDismissed = true; player.cancelAutoNext() },
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 28.dp, bottom = 120.dp),
                atCredits = upNext.coreAdvances || chapterCredits,
            )
        }
        if (showNextNotice) {
            NextEpisodeNotice(
                title = nextUpTitle ?: "",
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 28.dp, bottom = 120.dp),
            )
        }
        // The skip button sits where the next-episode card does, which never shows at the same time.
        activeSkip?.let { a ->
            if (showSkipPill) {
                SkipPill(
                    action = a.action,
                    focus = skipFocus,
                    onSkip = { skip.skip() },
                    // With the controls hidden the button holds focus; any key but OK and Back still
                    // brings the controls up, as it would without the button.
                    // Clear of the controls' dock, which reaches higher than the next-episode card's spot.
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 28.dp, bottom = SKIP_PILL_BOTTOM)
                        .onKeyEvent { e ->
                            if (!controlsVisible && e.type == KeyEventType.KeyDown && e.key != Key.Back && !isPlayerOkKey(e.key)) {
                                controlsVisible = true
                                true
                            } else false
                        },
                )
            }
        }

        // Engine-switch confirmation toast (bottom-center, semi-transparent) — shown briefly after the
        // user flips the engine via the HUD's MPV/EXO toggle.
        engineMsg?.let { msg ->
            Box(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 104.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    msg,
                    style = tv.own.owntv.ui.theme.stageText(25, 600),
                    color = hudInk,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(hudShade(0.55f))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        // glcn: the one loading sign — a ring where the play button sits, which closes into the play sign when the
        // picture comes. Hidden while the HUD's own play button is up (that button wears the ring then).
        LoadMorph(
            loading = buffering && error == null,
            hidden = controlsVisible && error == null && !(cinemaMode && cinema != null),
            modifier = Modifier.align(Alignment.Center).offset(y = (-48).dp),
        )

        // Status overlay (always shown).
        when {
            error != null -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.player_playback_error), style = tv.own.owntv.ui.theme.stageText(40, 600), color = Color.White)
                Spacer(Modifier.height(8.dp))
                error?.let {
                    Text(it.displayText(), style = tv.own.owntv.ui.theme.stageText(25, 400), color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center)
                }
                // Structured technical detail so a user can report the real cause without adb/logcat:
                // plain reason → media spec (codec • resolution • decoder) → raw engine/codec line.
                errorInfo?.let { info ->
                    info.reason?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it.displayText(), style = tv.own.owntv.ui.theme.stageText(25, 400), color = Color.White.copy(alpha = 0.92f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(0.8f))
                    }
                    info.spec?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(it.displayText(), style = tv.own.owntv.ui.theme.stageText(22, 700), color = Color.White.copy(alpha = 0.55f), textAlign = TextAlign.Center)
                    }
                    info.raw?.takeIf { it.isNotBlank() }?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(stringResource(R.string.player_raw_error, it), style = tv.own.owntv.ui.theme.stageText(22, 400), color = Color.White.copy(alpha = 0.6f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(0.8f))
                    }
                }
                // While a recording is what took the picture away, this screen has TWO buttons
                // instead of a lone Retry, because Retry alone cannot work: the provider's only
                // stream is busy and trying again just fails again.
                //
                // The default protects the recording — a live programme is gone forever, a rewatch
                // is not — and the user can overrule it in one press. The parenthetical on the first
                // button is the whole point: nobody should stop a recording without being told.
                val recordingConflict = rememberRecordingConflict(error)
                Spacer(Modifier.height(18.dp))
                if (recordingConflict != null) {
                    Text(
                        stringResource(R.string.player_recording_conflict),
                        style = tv.own.owntv.ui.theme.stageText(25, 400),
                        color = Color.White.copy(alpha = 0.92f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(0.8f),
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        tv.own.owntv.ui.stage.StageButton(
                            stringResource(R.string.player_keep_watching_stop_recording),
                            onClick = { recordingConflict.stopAndRetry() },
                            modifier = Modifier.focusRequester(retryFocus),
                            icon = OwnTVIcon.PLAY,
                            tinted = true,
                        )
                        tv.own.owntv.ui.stage.StageButton(
                            stringResource(R.string.settings_close),
                            onClick = onBack,
                        )
                    }
                } else {
                    tv.own.owntv.ui.stage.StageButton(stringResource(R.string.common_retry), onClick = { player.retry() }, modifier = Modifier.focusRequester(retryFocus), icon = OwnTVIcon.PLAY, tinted = true)
                }
            }
            // A provider wait looks like loading, because that is what it is: the channel is queued behind
            // the panel's own countdown and the engine re-asks by itself. The line under the spinner says
            // why nothing is happening yet, so nobody reaches for Retry (or thinks the channel is dead).
            buffering -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                // The sign itself is [LoadMorph], above; the lines under it start below its ring.
                Spacer(Modifier.height(56.dp))
                val stalledSince = stalledSinceMs
                if (providerBackOff == null && stalledSince != null) {
                    val showNotice by produceState(false, stalledSince) {
                        delay(RECONNECT_NOTICE_AFTER_MS - (android.os.SystemClock.elapsedRealtime() - stalledSince))
                        value = true
                    }
                    if (showNotice) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            stringResource(R.string.player_reconnecting),
                            style = tv.own.owntv.ui.theme.stageText(25, 400),
                            color = Color.White.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(0.7f),
                        )
                    }
                }
                providerBackOff?.let { wait ->
                    Spacer(Modifier.height(14.dp))
                    Text(
                        stringResource(
                            R.string.player_provider_retry_after,
                            wait.httpCode,
                            wait.message ?: stringResource(R.string.player_provider_busy),
                            wait.secondsLeft,
                        ),
                        style = tv.own.owntv.ui.theme.stageText(25, 400),
                        color = Color.White.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(0.7f),
                    )
                }
            }
        }
    }

    when (dialog) {
        // Track lists are SNAPSHOT once when the dialog opens (re-polled only while still empty —
        // heavy HDR/DTS streams report their tracks late). Reading player.xxxTracks() directly in
        // composition handed the dialog a fresh list on every HUD recomposition, endlessly rebuilding
        // the rows and losing/yanking D-pad focus.
        //
        // The re-poll is BOUNDED: a stream that genuinely has no such track (most radio channels have
        // no subtitles) would otherwise wake the CPU every 300 ms for as long as the menu stays open.
        // Tracks that arrive later than TRACK_POLL_TRIES × 300 ms have never been observed.
        HudDialog.AUDIO -> {
            var audioTracks by remember { mutableStateOf(player.audioTracks()) }
            LaunchedEffect(Unit) {
                repeat(TRACK_POLL_TRIES) {
                    if (audioTracks.isNotEmpty()) return@LaunchedEffect
                    delay(TRACK_POLL_MS)
                    audioTracks = player.audioTracks()
                }
            }
            TrackDialog(
                stringResource(R.string.player_audio_track), audioTracks,
                onSelect = { player.selectAudio(it.mpvId); dialog = HudDialog.NONE }, onOff = null,
                onDismiss = { dialog = HudDialog.NONE },
                // A/V-sync nudge wherever the engine can actually shift audio: mpv, VOD *and* live (a live
                // stream can arrive with the provider's own drift baked in), on mpv and ExoPlayer alike.
                audioDelayMs = if (player.audioDelayAvailable()) audioDelayMs else null,
                onAdjustAudioDelay = if (player.audioDelayAvailable()) ({ d -> player.adjustAudioDelay(d) }) else null,
                audioDelayRemembered = audioDelayRemembered,
                onToggleRememberAudioDelay = if (player.audioDelayAvailable()) ({ player.toggleRememberAudioDelay() }) else null,
            )
        }
        HudDialog.SUBS -> {
            var subTracks by remember { mutableStateOf(player.textTracks()) }
            LaunchedEffect(Unit) {
                repeat(TRACK_POLL_TRIES) {
                    if (subTracks.isNotEmpty()) return@LaunchedEffect
                    delay(TRACK_POLL_MS)
                    subTracks = player.textTracks()
                }
            }
            val subDelay by player.subDelayMs.collectAsStateWithLifecycle()
            TrackDialog(
                stringResource(R.string.player_subtitles), subTracks,
                onSelect = { player.selectSubtitle(it.mpvId); dialog = HudDialog.NONE },
                onOff = { player.disableSubtitles(); dialog = HudDialog.NONE },
                onDismiss = { dialog = HudDialog.NONE },
                onSearchSubtitles = onSearchSubtitles?.let { open -> { dialog = HudDialog.NONE; open() } },
                onSelectLocalSubtitle = onSelectLocalSubtitle?.let { open -> { dialog = HudDialog.NONE; open() } },
                onFindSubtitleInFolder = onFindSubtitleInFolder?.let { open -> { dialog = HudDialog.NONE; open() } },
                // Subtitle timing: only when adjustment applies to the ACTIVE subtitle on the
                // current engine (any mpv text sub; external side-loads on ExoPlayer).
                subDelayMs = subDelay,
                onAdjustSubDelay = if (player.subtitleTimingAvailable()) player::adjustSubtitleDelay else null,
                onResetSubDelay = player::resetSubtitleDelay,
            )
        }
        HudDialog.SPEED -> SpeedDialog(current = speed, onSelect = { player.setSpeed(it); dialog = HudDialog.NONE }, onDismiss = { dialog = HudDialog.NONE })
        HudDialog.ZOOM -> ZoomDialog(current = zoomMode, onSelect = { player.setZoomModeByUser(it); dialog = HudDialog.NONE }, onDismiss = { dialog = HudDialog.NONE })
        HudDialog.QUALITY -> {
            // Snapshot as it opens, like the track lists above: a live list would rebuild the rows.
            val heights = remember { player.videoQualities.value }
            val pick by player.videoQualityPick.collectAsStateWithLifecycle()
            QualityDialog(heights, pick, onSelect = { player.selectVideoQuality(it); dialog = HudDialog.NONE }, onDismiss = { dialog = HudDialog.NONE })
        }
        HudDialog.VOLUME -> VolumeDialog(player, onDismiss = { dialog = HudDialog.NONE })
        HudDialog.SOURCES -> sources?.let { s ->
            SourcesDialog(s, onDismiss = { dialog = HudDialog.NONE })
        } ?: run { dialog = HudDialog.NONE }
        HudDialog.SLEEP_TIMER -> SleepTimerDialog(
            timer = org.koin.compose.koinInject(),
            programmeEndMs = remember { sleepProgrammeEndMs?.invoke() },
            onDismiss = { dialog = HudDialog.NONE },
        )
        // "Go back to…". The options are read here, as the list opens, so the clock times shown are
        // relative to the moment the user asked rather than to when the HUD was first composed.
        HudDialog.JUMP_BACK -> {
            val options = remember { jumpBackOptions?.invoke().orEmpty() }
            val windowSec = remember { jumpBackWindowSec?.invoke() ?: 0 }
            // The list waits for the guide's answer (bounded in core), so the first focus lands on the
            // "Start of …" row when there is one instead of moving there after the user has started to scroll.
            val programmeStart by produceState<Lookup?>(null) {
                value = Lookup(jumpBackProgrammeStart?.invoke())
            }
            val start = programmeStart?.start
            when {
                programmeStart == null -> Unit // still waiting for the guide
                options.isEmpty() && start == null -> dialog = HudDialog.NONE
                else -> tv.own.owntv.features.live.CatchupJumpDialog(
                    title = stringResource(R.string.content_catchup_jump),
                    offsetsSec = options,
                    windowSec = windowSec,
                    programmeStart = start,
                    onPick = { dialog = HudDialog.NONE; onJumpBack?.invoke(it) },
                    onDismiss = { dialog = HudDialog.NONE },
                )
            }
        }
        HudDialog.NONE -> Unit
    }
}

/** glcn: the player bar's rise when it is called — how long, and from how far below. */
private const val HUD_RISE_MS = 420
private const val HUD_RISE_DP = 90

/** glcn: how long a film stays paused, with the controls gone, before the pause screen comes up. */
private const val PAUSE_SCREEN_AFTER_MS = 5_000L

/** glcn: Lateral banner — the column's share of the screen's width. */
private const val LATERAL_SHARE = 0.30f

/** glcn: Cine banner — the channel, small, in the top left ("#7  Movistar Plus HD"). */
@Composable
private fun CineChannelTag(player: PlaybackEngine, chips: List<String>, modifier: Modifier = Modifier) {
    val meta by player.currentMeta.collectAsStateWithLifecycle()
    val name = meta.title?.takeIf { it.isNotBlank() } ?: return
    // glcn: the stream's facts (resolution, Hz, HDR…) under the channel, as the other banner styles show them.
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            meta.subtitle?.takeIf { it.isNotBlank() }?.let { Text(it, style = tv.own.owntv.ui.theme.stageText(20, 600), color = Color.White.copy(alpha = 0.7f), maxLines = 1) }
            Text(name, style = tv.own.owntv.ui.theme.stageText(22, 700), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        StreamChipRow(chips, Color.White, Modifier.padding(top = 6.dp), size = 14)
    }
}

/** glcn: Ficha banner — the channel, small, over the programme ("#37  WARNERTV"); the controls hold the top line. */
@Composable
private fun FichaChannelLine(player: PlaybackEngine, chips: List<String>) {
    val meta by player.currentMeta.collectAsStateWithLifecycle()
    val name = meta.title?.takeIf { it.isNotBlank() } ?: return
    Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!meta.logoUrl.isNullOrBlank()) coil3.compose.AsyncImage(model = meta.logoUrl, contentDescription = null, modifier = Modifier.size(width = 40.dp, height = 26.dp))
        meta.subtitle?.takeIf { it.isNotBlank() }?.let { Text(it, style = tv.own.owntv.ui.theme.stageText(18, 600), color = tv.own.owntv.ui.theme.hudInk.copy(alpha = 0.55f), maxLines = 1) }
        Text(name, style = tv.own.owntv.ui.theme.stageText(19, 700), color = tv.own.owntv.ui.theme.hudInk, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        // glcn: the stream's facts on the same line, after the name.
        StreamChipRow(chips, tv.own.owntv.ui.theme.hudInk, Modifier.padding(start = 6.dp), size = 14)
    }
}

/** glcn: how far above the centre the transport sits on a live channel with an archive (see its call). */
private const val REWIND_TRANSPORT_LIFT = -176

/** glcn: from this height a picture is 4K (kept full size behind the side panel). */
private const val UHD_HEIGHT = 2000
