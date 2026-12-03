package tv.own.owntv.player

import io.github.peerless2012.ass.media.kt.withAssSupport
import android.content.Context
import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import tv.own.owntv.core.settings.SettingsRepository
import tv.own.owntv.core.settings.SubtitleStyle
import tv.own.owntv.ui.theme.asAndroidTypeface

private const val SURFACE_LAYOUT_NUDGES = 30
private const val SURFACE_LAYOUT_NUDGE_MS = 100L

private class MpvSurfaceView(context: Context, private val player: OwnTVPlayer) :
    SurfaceView(context), SurfaceHolder.Callback {

    private var pendingFps = 0f

    init {
        holder.addCallback(this)
    }

    /** Ask the display to switch to a refresh rate matching the video (TVs that support it drop the
     *  3:2-pulldown judder of 24fps content on a fixed 60Hz panel). Re-applied on each fps change and
     *  on surface (re)create. No-op below Android 11, or where the panel can't switch (harmless). */
    fun applyVideoFrameRate(fps: Float) {
        pendingFps = fps
        val surface = holder.surface ?: return
        SurfaceFrameRate.apply(surface, fps, seamlessOnly = false) // a TV may do a real mode switch
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        player.attachSurface(holder.surface)
        if (pendingFps > 0f) applyVideoFrameRate(pendingFps) // re-assert after a surface recreate
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        player.setSurfaceSize(width, height)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        player.detachSurface()
    }
}

/**
 * Hosts the mpv video output (a [SurfaceView]) in Compose.
 *
 * The decoder always fills the surface edge-to-edge (mpv is told, via [OwnTVPlayer.setZoomMode], to
 * never letterbox/crop/override internally), so zoom/aspect is done entirely by **sizing the view
 * itself** — see [Modifier.videoZoom] for the shared sizing math (also used by the ExoPlayer live path,
 * so Live TV and VOD zoom behave identically).
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun MpvVideoSurface(
    player: OwnTVPlayer,
    modifier: Modifier = Modifier,
    // Settings › Picture › Frame rate: one switch for films and series, one for Live TV.
    autoFrameRateFilms: Boolean = true,
    autoFrameRateLive: Boolean = true,
    // Auto frame rate's two film extras (Settings › Picture › Frame rate). Ignored on live.
    afrMatchResolution: Boolean = false,
    afrHoldSecs: Int = 0,
) {
    val aspect by player.videoAspect.collectAsStateWithLifecycle()
    val videoSize by player.videoSize.collectAsStateWithLifecycle()
    val zoom by player.zoomMode.collectAsStateWithLifecycle()
    val fps by player.videoFps.collectAsStateWithLifecycle()
    val sdSize by player.sdSurfaceSize.collectAsStateWithLifecycle()

    // Auto frame rate, mechanism 2: window-level display-mode switch. Complements the per-surface
    // setFrameRate() hint below, which is a no-op before Android 11 (e.g. Fire OS 7 boxes). Read per
    // composition, and a new item always recomposes (its size arrives), so live vs film is current.
    val engine = androidx.compose.runtime.remember(player) { MpvPlaybackEngine(player) }
    val film = engine.takeIf { !player.isLiveContent }
    val autoFrameRate = if (film != null) autoFrameRateFilms else autoFrameRateLive
    AutoFrameRateEffect(fps, autoFrameRate, film = film, videoSize = videoSize, matchResolution = afrMatchResolution, holdSecs = afrHoldSecs)

    BoxWithConstraints(modifier.background(Color.Black).clipToBounds(), contentAlignment = Alignment.Center) {
        val viewModifier = Modifier.videoZoom(zoom, aspect, videoSize, maxWidth, maxHeight)
        // key(surfaceResetToken): when the player bumps the token, this whole AndroidView is disposed and
        // recreated — destroying the old Surface and making a FRESH one. The Realtek decoder needs a clean
        // Surface for a back-to-back 4K-class session (reusing the dirty one throws 0x80001000).
        val surfaceResetToken by player.surfaceResetToken.collectAsStateWithLifecycle()
        // The new SurfaceView gets its surface only once the window lays it out, and nothing else may ask
        // for a frame: zapped by deep link or autoplay with no key pressed, the screen sat idle and the
        // waiting load never started until the next remote press. Ask for layout until the surface comes.
        val hostView = androidx.compose.ui.platform.LocalView.current
        LaunchedEffect(surfaceResetToken) {
            if (surfaceResetToken == 0) return@LaunchedEffect
            repeat(SURFACE_LAYOUT_NUDGES) {
                hostView.requestLayout()
                hostView.invalidate()
                kotlinx.coroutines.delay(SURFACE_LAYOUT_NUDGE_MS)
                if (player.hasAttachedSurface) return@LaunchedEffect
            }
        }
        androidx.compose.runtime.key(surfaceResetToken) {
            AndroidView(
                modifier = viewModifier,
                factory = { ctx -> MpvSurfaceView(ctx, player) },
                // The surface-level hint is part of AFR too. Previously this stayed active when the
                // setting was Off, so Android 11+ TVs could still perform the exact HDMI handshake the
                // user had disabled AFR to avoid.
                update = {
                    it.applyVideoFrameRate(if (autoFrameRate) fps ?: 0f else 0f)
                    // glcn: an SD channel on a 4K TV is drawn at 4K, so the upscaler's work reaches the screen whole
                    // instead of being cut back to the app's 1080 window; the TV's video plane scales it into the box.
                    val fixed = sdSize
                    if (it.tag != fixed) {
                        it.tag = fixed
                        if (fixed != null) it.holder.setFixedSize(fixed.width, fixed.height) else it.holder.setSizeFromLayout()
                    }
                },
            )
        }
        // Image-subtitle (PGS/VOBSUB/DVB) overlay for the ExoPlayer handoff. Mounted ONLY while ExoPlayer
        // owns playback — putting ANY view over the SurfaceView (even an empty one) knocks it off the
        // hardware-overlay / direct scan-out path, which stutters 4K to a ~2 fps slideshow under GPU
        // composition. During normal mpv playback this isn't composed, so the surface scans out directly.
        // And only while a subtitle track is actually on, as the live path already does with
        // `subOn`: a film on ExoPlayer with subtitles off would otherwise keep an empty view over it.
        val exoActive by player.exoActiveState.collectAsStateWithLifecycle()
        val exoSubOn by player.exoSubtitleOn.collectAsStateWithLifecycle()
        if (exoActive && exoSubOn) {
            val cues by player.exoCues.collectAsStateWithLifecycle()
            // glcn: an ASS/SSA track is drawn by libass on a layer inside the same view, as made.
            val ass by player.exoAssHandler.collectAsStateWithLifecycle()
            StyledSubtitleView(cues = cues, modifier = viewModifier, ass = ass)
        }
        // Freeze-frame: the last mpv frame, shown over the surface during the mpv→ExoPlayer swap so the
        // decoder switch doesn't flash black. Same geometry as the surface; cleared on Exo's first frame.
        val freeze by player.freezeFrame.collectAsStateWithLifecycle()
        freeze?.let { bmp ->
            androidx.compose.foundation.Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                modifier = viewModifier,
                contentScale = androidx.compose.ui.layout.ContentScale.FillBounds,
            )
        }
    }
}

/**
 * Hosts the [LivePreviewEngine]'s ExoPlayer video (a [SurfaceView]) for the Live preview pane AND the
 * promoted full-screen live player. Zoom/aspect is done by sizing the view itself via [Modifier.videoZoom]
 * — the same math as the mpv path, so a Live channel zooms identically whether it plays on ExoPlayer
 * (the default live engine) or mpv (a "compatibility mode" pin). The surface is handed to the engine on
 * create and released on destroy. [keepAwake] holds the screen on (TV screensaver off) while actively
 * watching full-screen/PiP.
 */
@Composable
fun ExoPreviewSurface(
    engine: LivePreviewEngine,
    modifier: Modifier = Modifier,
    keepAwake: Boolean = false,
    autoFrameRate: Boolean = false,
    /**
     * Draw through a [TextureView] instead of a [SurfaceView].
     *
     * A SurfaceView is a hole punched in the app's window that the display hardware fills directly.
     * It is the right thing for one full-screen picture — it is what keeps 4K and HDR on their
     * hardware path — but a television has only so many of those hardware video planes, and several
     * have exactly one. A second SurfaceView asking for a plane that does not exist gets no picture,
     * while its audio, which needs no plane at all, carries on. That is precisely the Multiview
     * symptom: one tile with sound and no image.
     *
     * A TextureView is an ordinary view composited by the GPU, so any number of them can draw at
     * once. It costs some GPU and gives up the hardware-overlay path, which is a fair trade for a
     * quarter-screen tile and a bad one for full screen — hence a parameter rather than a change.
     */
    useTextureView: Boolean = false,
    /** glcn: full screen — on a channel change the last picture stays (and fades out) instead of a black flash. */
    holdLastFrame: Boolean = false,
) {
    // Only the full-screen live player passes autoFrameRate = true — the in-pane preview must never
    // reconfigure the display while the user is just scrolling the channel list.
    val fps by engine.videoFps.collectAsStateWithLifecycle()
    // Media3 has its own Surface.setFrameRate path, independent of FrameRateController. Keep it off in
    // previews/mini-player and make the full-screen path obey the same AFR setting.
    LaunchedEffect(engine, autoFrameRate) { engine.setAutoFrameRateEnabled(autoFrameRate) }
    AutoFrameRateEffect(fps, autoFrameRate)
    BoxWithConstraints(modifier.background(Color.Black).clipToBounds(), contentAlignment = Alignment.Center) {
        val aspect by engine.videoAspect.collectAsStateWithLifecycle()
        val videoSize by engine.videoSize.collectAsStateWithLifecycle()
        val zoom by engine.zoomMode.collectAsStateWithLifecycle()
        // Keyed on the engine's surface generation: when it releases a 4K decoder it bumps the counter,
        // which drops this SurfaceView and builds a new one. Some hardware decoders only ever accept one
        // 4K codec per Surface — see LivePreviewEngine.recreateSurface.
        val surfaceGeneration by engine.surfaceGeneration.collectAsStateWithLifecycle()
        val viewModifier = Modifier.videoZoom(zoom, aspect, videoSize, maxWidth, maxHeight)
        val zapHold = androidx.compose.runtime.remember { ZapHold() }
        key(surfaceGeneration) {
            if (useTextureView) {
                AndroidView(
                    modifier = viewModifier,
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            // The Surface is ours to make and ours to release: a TextureView hands out
                            // a SurfaceTexture, not a Surface, and leaking one keeps a decoder alive.
                            var surface: Surface? = null
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
                                    surface = Surface(texture).also { engine.setSurface(it) }
                                }

                                override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = Unit

                                override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                                    surface?.let { engine.detachSurface(it); it.release() }
                                    surface = null
                                    return true
                                }

                                override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
                            }
                        }
                    },
                    update = { it.keepScreenOn = keepAwake },
                )
            } else {
                AndroidView(
                    modifier = viewModifier,
                    factory = { ctx ->
                        SurfaceView(ctx).apply {
                            zapHold.view = this
                            holder.addCallback(object : SurfaceHolder.Callback {
                                override fun surfaceCreated(holder: SurfaceHolder) = engine.setSurface(holder.surface)
                                override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}
                                override fun surfaceDestroyed(holder: SurfaceHolder) = engine.detachSurface(holder.surface)
                            })
                        }
                    },
                    update = { it.keepScreenOn = keepAwake },
                )
            }
        }
        if (holdLastFrame && !useTextureView && tv.own.owntv.glcn.DeviceClass.richMotion) ZapFreezeFrame(engine, zapHold)
        // Subtitle overlay — mounted ONLY while subs are on, so 4K live keeps its direct hardware-overlay path.
        // Sized like the video, not like the screen: at any zoom other than Fit the two differ, and
        // mounting this full-screen put the same subtitle in a different place depending on which engine
        // happened to be running. The picture is the reference, so a line stays inside the frame the user
        // is actually looking at.
        val subOn by engine.subtitleOn.collectAsStateWithLifecycle()
        val cues by engine.cues.collectAsStateWithLifecycle()
        if (subOn) {
            StyledSubtitleView(cues = cues, modifier = viewModifier)
        }
    }
}

/**
 * Media3's [androidx.media3.ui.SubtitleView] with the user's subtitle appearance applied —
 * shared by Live TV (the default live engine) and the VOD image-subtitle handoff, so a subtitle
 * looks the same on both.
 *
 * Every option is independent, and each one that's left on "Default" (or the whole thing while the
 * master toggle is off) leaves this the plain, unstyled view it has always been. In particular
 * `applyEmbeddedStyles` is only switched off once a color or a background transparency is actually
 * chosen: that discards broadcaster CEA-608/teletext styling, which is the only way an override can
 * take effect — and exactly what is wanted, since the opaque black box comes from the broadcaster.
 * Whichever of the two is still on "Default" falls back to [androidx.media3.ui.CaptionStyleCompat]'s
 * own value rather than to the (now discarded) embedded one.
 *
 * **Position** re-anchors each cue. `bottomPaddingFraction` can't do it: it only moves cues without
 * an explicit `line`, which is precisely what embedded live captions *do* carry. Bitmap cues
 * (PGS/VOBSUB/DVB) are passed through untouched — they're pre-rendered images whose placement is
 * part of the picture.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun StyledSubtitleView(
    cues: List<androidx.media3.common.text.Cue>,
    modifier: Modifier = Modifier,
    ass: io.github.peerless2012.ass.media.AssHandler? = null,
) {
    val settings = org.koin.compose.koinInject<SettingsRepository>()
    val styleOn by settings.subtitleStyleEnabled.collectAsStateWithLifecycle(initialValue = false)
    // Media3 cues, so this is the ExoPlayer size — both the live ExoPlayer path and the VOD
    // image-subtitle handoff render through here.
    val scale by settings.subtitleScaleExo.collectAsStateWithLifecycle(initialValue = SubtitleStyle.SCALE_DEFAULT)
    val font by settings.subtitleFont.collectAsStateWithLifecycle(initialValue = null)
    val colorHex by settings.subtitleColor.collectAsStateWithLifecycle(initialValue = SubtitleStyle.COLOR_DEFAULT)
    val position by settings.subtitlePosition.collectAsStateWithLifecycle(initialValue = SubtitleStyle.Position.DEFAULT)
    val bgOpacity by settings.subtitleBgOpacity.collectAsStateWithLifecycle(initialValue = SubtitleStyle.OPACITY_DEFAULT)

    val customColor = styleOn && SubtitleStyle.hasColor(colorHex)
    val customBackground = styleOn && SubtitleStyle.hasOpacity(bgOpacity)
    val customFont = styleOn && font != null
    val customPosition = if (styleOn) position else SubtitleStyle.Position.DEFAULT
    val textScale = if (styleOn) scale else SubtitleStyle.SCALE_DEFAULT
    val lifted = SubtitleLift.raised

    androidx.compose.runtime.key(ass) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            androidx.media3.ui.SubtitleView(ctx).also { v ->
                ass?.let { h -> v.withAssSupport(h) }
            }
        },
        update = { view ->
            val stock = androidx.media3.ui.CaptionStyleCompat.DEFAULT
            if (customColor || customBackground || customFont) {
                view.setApplyEmbeddedStyles(false)
                view.setStyle(
                    androidx.media3.ui.CaptionStyleCompat(
                        if (customColor) SubtitleStyle.colorArgb(colorHex) else stock.foregroundColor,
                        if (customBackground) SubtitleStyle.backgroundArgb(bgOpacity) else stock.backgroundColor,
                        android.graphics.Color.TRANSPARENT,
                        androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                        android.graphics.Color.BLACK,
                        if (customFont) font?.asAndroidTypeface(view.context) else null,
                    ),
                )
            } else {
                view.setApplyEmbeddedStyles(true)
                view.setStyle(stock)
            }
            view.setFractionalTextSize(androidx.media3.ui.SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * textScale)
            // glcn: while the player's controls are up, the lines sit above them instead of behind the bar.
            view.setBottomPaddingFraction(if (lifted) SUBTITLE_LIFTED_FRACTION else androidx.media3.ui.SubtitleView.DEFAULT_BOTTOM_PADDING_FRACTION)
            view.setCues(
                if (customPosition == SubtitleStyle.Position.DEFAULT) cues else cues.map { anchor(it, customPosition) },
            )
        },
    )
    }
}

/** Re-anchor a text cue to one of the six fixed screen positions; bitmap cues pass through as-is. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private fun anchor(cue: androidx.media3.common.text.Cue, position: SubtitleStyle.Position): androidx.media3.common.text.Cue {
    if (cue.bitmap != null) return cue
    return cue.buildUpon()
        .setLine(SubtitleStyle.lineFraction(position), androidx.media3.common.text.Cue.LINE_TYPE_FRACTION)
        .setLineAnchor(
            if (position.isTop) androidx.media3.common.text.Cue.ANCHOR_TYPE_START
            else androidx.media3.common.text.Cue.ANCHOR_TYPE_END,
        )
        .setPosition(SubtitleStyle.positionFraction(position))
        .setPositionAnchor(
            when {
                position.isLeft -> androidx.media3.common.text.Cue.ANCHOR_TYPE_START
                position.isRight -> androidx.media3.common.text.Cue.ANCHOR_TYPE_END
                else -> androidx.media3.common.text.Cue.ANCHOR_TYPE_MIDDLE
            },
        )
        // Let the box wrap its text: a cue carrying an explicit width would otherwise still span the
        // screen, and left/right would look identical to center.
        .setSize(androidx.media3.common.text.Cue.DIMEN_UNSET)
        .setTextAlignment(
            when {
                position.isLeft -> android.text.Layout.Alignment.ALIGN_NORMAL
                position.isRight -> android.text.Layout.Alignment.ALIGN_OPPOSITE
                else -> android.text.Layout.Alignment.ALIGN_CENTER
            },
        )
        .build()
}

/** glcn: the live picture's view and the last small copy of what it showed. */
private class ZapHold {
    var view: SurfaceView? = null
    var frame: android.graphics.Bitmap? = null
}

/**
 * glcn: changing channel without a black flash. While a channel plays full screen, a small copy of the picture is
 * taken now and then (PixelCopy, a few hundred pixels — not on 4K, whose path stays untouched). When the next channel
 * starts tuning, that copy covers the hole, slightly dimmed, and fades out as soon as the new picture runs. The
 * cover is only there for the change, so the picture keeps its direct hardware path the rest of the time.
 */
@Composable
private fun ZapFreezeFrame(engine: LivePreviewEngine, hold: ZapHold) {
    val size by engine.videoSize.collectAsStateWithLifecycle()
    val playing by engine.isPlaying.collectAsStateWithLifecycle()
    val buffering by engine.buffering.collectAsStateWithLifecycle()
    val running = size != null && playing && !buffering
    val shown = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<android.graphics.Bitmap?>(null) }
    val fade = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    // Copies while it runs (only SD/HD; a 4K picture is left alone).
    LaunchedEffect(running, size) {
        val (w, h) = size ?: return@LaunchedEffect
        if (!running || h > ZAP_COPY_MAX_SOURCE) return@LaunchedEffect
        kotlinx.coroutines.delay(ZAP_COPY_FIRST_MS)
        while (true) {
            copyFrame(hold, w, h)
            kotlinx.coroutines.delay(ZAP_COPY_EVERY_MS)
        }
    }
    // A change: the picture's size is forgotten as the next channel starts. Cover the hole with the last copy.
    val hadPicture = androidx.compose.runtime.remember { booleanArrayOf(false) }
    LaunchedEffect(size == null) {
        if (size != null) { hadPicture[0] = true; return@LaunchedEffect }
        val last = hold.frame
        if (!hadPicture[0] || last == null) return@LaunchedEffect
        shown.value = last
        fade.snapTo(1f)
        // Not forever: a channel that never starts gives its own message, not an old picture.
        kotlinx.coroutines.delay(ZAP_HOLD_MAX_MS)
        fade.animateTo(0f, androidx.compose.animation.core.tween(ZAP_FADE_MS))
        shown.value = null
    }
    LaunchedEffect(running) {
        if (!running || shown.value == null) return@LaunchedEffect
        hold.frame = null
        kotlinx.coroutines.delay(ZAP_SETTLE_MS) // the first frames on screen before the cover lifts
        fade.animateTo(0f, androidx.compose.animation.core.tween(ZAP_FADE_MS))
        shown.value = null
    }
    val bmp = shown.value ?: return
    val image = androidx.compose.runtime.remember(bmp) { bmp.asImageBitmap() }
    androidx.compose.foundation.Image(
        image, contentDescription = null,
        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = fade.value },
        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color.Black.copy(alpha = ZAP_DIM), androidx.compose.ui.graphics.BlendMode.SrcAtop),
    )
}


private suspend fun copyFrame(hold: ZapHold, w: Int, h: Int) {
    val view = hold.view ?: return
    if (!view.holder.surface.isValid) return
    val outW = ZAP_COPY_WIDTH
    val outH = (outW * h / w.coerceAtLeast(1)).coerceIn(1, outW)
    val bmp = runCatching { android.graphics.Bitmap.createBitmap(outW, outH, android.graphics.Bitmap.Config.ARGB_8888) }.getOrNull() ?: return
    val ok = kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        runCatching {
            android.view.PixelCopy.request(view, bmp, { result -> if (cont.isActive) cont.resumeWith(Result.success(result == android.view.PixelCopy.SUCCESS)) }, android.os.Handler(android.os.Looper.getMainLooper()))
        }.onFailure { if (cont.isActive) cont.resumeWith(Result.success(false)) }
    }
    // A tunnelled or protected picture copies as black: keep nothing rather than a black cover.
    if (ok && !looksBlack(bmp)) hold.frame = bmp else bmp.recycle()
}

private fun looksBlack(bmp: android.graphics.Bitmap): Boolean {
    var sum = 0L
    var n = 0
    val stepX = (bmp.width / 8).coerceAtLeast(1)
    val stepY = (bmp.height / 6).coerceAtLeast(1)
    var y = stepY / 2
    while (y < bmp.height) {
        var x = stepX / 2
        while (x < bmp.width) {
            val c = bmp.getPixel(x, y)
            sum += ((c shr 16) and 0xFF) + ((c shr 8) and 0xFF) + (c and 0xFF)
            n++
            x += stepX
        }
        y += stepY
    }
    return n == 0 || sum / (n * 3) < ZAP_BLACK_LEVEL
}

private const val ZAP_COPY_WIDTH = 480
private const val ZAP_COPY_MAX_SOURCE = 1088
private const val ZAP_COPY_FIRST_MS = 500L
private const val ZAP_COPY_EVERY_MS = 2_500L
private const val ZAP_HOLD_MAX_MS = 8_000L
private const val ZAP_SETTLE_MS = 120L
private const val ZAP_FADE_MS = 320
private const val ZAP_DIM = 0.28f
private const val ZAP_BLACK_LEVEL = 10

/** glcn: whether the player's controls are on screen, so subtitles can rise above the bar. */
internal object SubtitleLift {
    var raised by androidx.compose.runtime.mutableStateOf(false)
}

/** glcn: where subtitles sit while the controls are up — above the dock's bar. */
private const val SUBTITLE_LIFTED_FRACTION = 0.32f
