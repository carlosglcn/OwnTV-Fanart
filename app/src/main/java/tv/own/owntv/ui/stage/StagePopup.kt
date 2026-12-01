package tv.own.owntv.ui.stage

import tv.own.owntv.glcn.anchoredMenu
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.tv.material3.Text
import tv.own.owntv.ui.components.LocalTvImeMetrics
import tv.own.owntv.ui.components.OwnTVIcon
import tv.own.owntv.ui.components.OwnTVPopup
import tv.own.owntv.ui.components.trapAllFocusExit
import tv.own.owntv.ui.theme.StageColors
import tv.own.owntv.ui.theme.mpx
import tv.own.owntv.ui.theme.mpxSp
import tv.own.owntv.ui.theme.stageAccent
import tv.own.owntv.ui.theme.stageText

/**
 * The eyebrow a popup shows when it gives none of its own: a Settings page provides
 * "SETTINGS · PLAYER", so every popup opened from it is labelled with its path.
 */
val LocalPopupEyebrow = staticCompositionLocalOf<String?> { null }

/** glcn: true inside the focused row of a redesigned popup, whose fill is the accent — icons there take its ink. */
val LocalPopupRowLit = androidx.compose.runtime.compositionLocalOf { false }

/**
 * The Stage popup: the wash over the screen, one glass panel (radius 30, padding
 * 30) with the eyebrow 15/800, the title 38/800 and a muted 18 px text, then [content], then [buttons]
 * at the bottom right. Drawn in design pixels; the host applies Popup size and popup font size. While the TV keyboard is up the panel moves to the top and is capped to the room above the
 * keys, so the field being typed in stays visible. Focus never leaves it; Back closes it.
 *
 * [scroll] = false when [content] holds its own LazyColumn (give it `weight(1f, fill = false)`).
 */
@Composable
fun StagePopup(
    onDismiss: () -> Unit,
    title: String?,
    modifier: Modifier = Modifier,
    eyebrow: String? = LocalPopupEyebrow.current,
    /** The eyebrow in accent ("✦ Auto-match EPG · 41 channels matched"), with an optional glyph. */
    eyebrowAccent: Boolean = false,
    eyebrowIcon: OwnTVIcon? = null,
    body: String? = null,
    width: Dp = 880.mpx,
    scroll: Boolean = true,
    dismissOnBackPress: Boolean = true,
    /** glcn (new windows): a tile before the title with the action's icon, in [iconTint] (Danger for what deletes). */
    icon: OwnTVIcon? = null,
    iconTint: Color? = null,
    /**
     * glcn (new windows): a list or a menu — drawn as a sheet down the right-hand side, the full height, sliding in, so
     * what it acts on stays in view. Centred as before while the TV keyboard is up.
     */
    sheet: Boolean = false,
    /** glcn (new windows): a held-OK menu — opens beside the focused item it acts on, at its height (MenuAnchor). */
    anchored: Boolean = false,
    buttons: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val look = tv.own.owntv.glcn.WindowLook.isNew
    val anchor = if (anchored) tv.own.owntv.glcn.rememberMenuAnchor() else null
    val radius = if (look) 28.mpx else 30.mpx
    OwnTVPopup(onDismissRequest = onDismiss, dismissOnBackPress = dismissOnBackPress, stageLayout = true) {
        val ime = LocalTvImeMetrics.current
        val density = LocalDensity.current
        // glcn: a popup opened by a held OK (Recent channels, Keep watching…) got the release of that same press, which
        // chose its first option and closed it at once. OK counts here only after a press that started inside.
        var armed by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        BoxWithConstraints(
            Modifier.fillMaxSize().background(StageColors.Scrim)
                .onPreviewKeyEvent { e ->
                    val ok = e.key == androidx.compose.ui.input.key.Key.DirectionCenter || e.key == androidx.compose.ui.input.key.Key.Enter ||
                        e.key == androidx.compose.ui.input.key.Key.NumPadEnter
                    if (!ok) return@onPreviewKeyEvent false
                    if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) armed = true
                    !armed
                }
                .trapAllFocusExit().focusGroup(),
            contentAlignment = if (ime.visible) Alignment.TopCenter else if (look && sheet) Alignment.CenterEnd else Alignment.Center,
        ) {
            if (look && sheet && !ime.visible) {
                NewSheet(width, radius, scroll, buttons, content) {
                    NewPopupHeading(title, eyebrow, eyebrowAccent, eyebrowIcon, body, icon, iconTint)
                }
                return@BoxWithConstraints
            }
            val edge = 40.mpx
            // glcn (new windows): a centred window appears and rises 0.2 s (fade only in the accessible mode; at once
            // with Animations off).
            val rise = look && !ime.visible && tv.own.owntv.ui.theme.animationsOn
            val enter = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (rise) 0f else 1f) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                if (rise) enter.animateTo(1f, androidx.compose.animation.core.tween(200, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            }
            val lift = !tv.own.owntv.glcn.Accessible.on
            // Room above the keyboard, less a gap; the whole height when it is down.
            val room = if (ime.visible) with(density) { ime.keyboardTopPx.toDp() } - edge - 24.mpx else maxHeight - edge * 2
            Column(
                (if (anchor != null && !ime.visible) with(density) {
                    Modifier.anchoredMenu(anchor, 24.mpx.toPx(), edge.toPx(), ((maxWidth - width) / 2).toPx())
                } else Modifier)
                    .then(modifier)
                    .graphicsLayer {
                        if (enter.value < 1f) {
                            alpha = enter.value
                            if (lift) translationY = (1f - enter.value) * 24.mpx.toPx()
                        }
                    }
                    .padding(top = if (ime.visible) edge else 0.mpx)
                    .width(width.coerceAtMost(maxWidth - edge * 2))
                    .heightIn(max = room.coerceAtLeast(120.mpx))
                    // glcn: a popup floats at the raised height (soft shadow), over the page at card height.
                    .shadow(tv.own.owntv.ui.theme.StageElevation.RAISED, androidx.compose.foundation.shape.RoundedCornerShape(radius), ambientColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.3f), spotColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.3f))
                    .stageGlass(radius, overContent = true)
                    .then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .then(if (look) Modifier.padding(start = 36.mpx, end = 36.mpx, top = 36.mpx, bottom = 26.mpx) else Modifier.padding(30.mpx)),
            ) {
                if (look) NewPopupHeading(title, eyebrow, eyebrowAccent, eyebrowIcon, body, icon, iconTint)
                else StagePopupHeading(title, eyebrow, eyebrowAccent, eyebrowIcon, body)
                // Text given no style of its own reads as the popup's body text.
                // glcn: a menu's items share one focus box that glides between them.
                if (scroll) tv.own.owntv.glcn.SlideFocusHost { Column { androidx.tv.material3.ProvideTextStyle(stageText(19, 500)) { content() } } }
                else androidx.tv.material3.ProvideTextStyle(stageText(19, 500)) { content() }
                if (buttons != null) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = if (look) 28.mpx else 24.mpx),
                        horizontalArrangement = Arrangement.spacedBy(if (look) 12.mpx else 14.mpx, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        content = buttons,
                    )
                    // glcn (new windows): the remote's keys that work here.
                    if (look) tv.own.owntv.glcn.WindowKeyHints(move = androidx.compose.ui.res.stringResource(tv.own.owntv.R.string.glcn_key_left_right))
                }
            }
        }
    }
}

/**
 * A Stage question with two answers: [title], [body], then Cancel and [confirm] (tinted) at the bottom
 * right. Focus starts on Cancel when [focusCancel] — for anything a mis-press must not trigger.
 */
@Composable
fun StageConfirm(
    title: String,
    body: String?,
    confirm: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    cancel: String = androidx.compose.ui.res.stringResource(tv.own.owntv.R.string.common_cancel),
    focusCancel: Boolean = false,
    eyebrow: String? = LocalPopupEyebrow.current,
    width: Dp = 760.mpx,
    /** What Back does, when it is not the same as [cancel] (the resume prompt: Back closes, Start over restarts). */
    onBack: () -> Unit = onCancel,
    /** glcn (new windows): the icon tile beside the title, in [iconTint] (accent when null). */
    icon: OwnTVIcon? = null,
    iconTint: Color? = null,
) {
    val first = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    // A popup opened by a long press is still under the finger: the OK being released would otherwise
    // click the focused button at once and close it before it could be read, so answers wait a moment.
    var armed by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(60); runCatching { first.requestFocus() }; kotlinx.coroutines.delay(500); armed = true }
    StagePopup(
        onDismiss = onBack, title = title, body = body, eyebrow = eyebrow, width = width, modifier = modifier,
        icon = icon, iconTint = iconTint,
        buttons = {
            val look = tv.own.owntv.glcn.WindowLook.isNew
            StageButton(cancel, onClick = { if (armed) onCancel() }, height = if (look) 52.mpx else 56.mpx, textSize = if (look) 18 else 19, pill = look, modifier = if (focusCancel) Modifier.focusRequester(first) else Modifier)
            StageButton(confirm, onClick = { if (armed) onConfirm() }, height = if (look) 52.mpx else 56.mpx, textSize = if (look) 18 else 19, tinted = true, pill = look, modifier = if (focusCancel) Modifier else Modifier.focusRequester(first))
        },
    )
}

/** A Stage message with one answer: [title], [body] and a tinted [ok] (OK by default) at the bottom right. */
@Composable
fun StageNotice(
    title: String,
    body: String?,
    onDismiss: () -> Unit,
    ok: String = androidx.compose.ui.res.stringResource(tv.own.owntv.R.string.common_ok),
    eyebrow: String? = LocalPopupEyebrow.current,
) {
    val first = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(60); runCatching { first.requestFocus() } }
    StagePopup(
        onDismiss = onDismiss, title = title, body = body, eyebrow = eyebrow, width = 760.mpx,
        buttons = {
            val look = tv.own.owntv.glcn.WindowLook.isNew
            StageButton(ok, onClick = onDismiss, height = if (look) 52.mpx else 56.mpx, textSize = if (look) 18 else 19, tinted = true, pill = look, modifier = Modifier.focusRequester(first))
        },
    )
}

/**
 * glcn: the redesigned sheet — the full height at the right, 24 from the edges, at most 620 wide. It slides in from the
 * right in 0.25 s (only fades in accessible mode) on the GPU layer, so nothing behind it is laid out again. The heading and
 * [content] take the room above the remote's keys, which sit at the foot. Lite mode: no shadow.
 */
@Composable
private fun NewSheet(
    width: Dp,
    radius: Dp,
    scroll: Boolean,
    buttons: (@Composable RowScope.() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
    heading: @Composable ColumnScope.() -> Unit,
) {
    // glcn: at once with Animations off.
    val animate = tv.own.owntv.ui.theme.animationsOn
    val enter = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (animate) 0f else 1f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (animate) enter.animateTo(1f, androidx.compose.animation.core.tween(250, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    val slide = !tv.own.owntv.glcn.Accessible.on
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(radius)
    Column(
        Modifier
            .padding(24.mpx)
            .width(width.coerceAtMost(620.mpx))
            .fillMaxHeight()
            .graphicsLayer {
                alpha = enter.value
                if (slide) translationX = (1f - enter.value) * 64.mpx.toPx()
            }
            .then(
                if (tv.own.owntv.glcn.LowRam.on) Modifier
                else Modifier.shadow(tv.own.owntv.ui.theme.StageElevation.RAISED, shape, ambientColor = Color.Black.copy(alpha = 0.3f), spotColor = Color.Black.copy(alpha = 0.3f)),
            )
            .stageGlass(radius, overContent = true)
            .padding(start = 26.mpx, end = 26.mpx, top = 34.mpx, bottom = 22.mpx),
    ) {
        Column(Modifier.weight(1f).then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)) {
            heading()
            if (scroll) tv.own.owntv.glcn.SlideFocusHost { Column { androidx.tv.material3.ProvideTextStyle(stageText(19, 500)) { content() } } }
            else androidx.tv.material3.ProvideTextStyle(stageText(19, 500)) { content() }
            if (buttons != null) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 24.mpx),
                    horizontalArrangement = Arrangement.spacedBy(12.mpx, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    content = buttons,
                )
            }
        }
        tv.own.owntv.glcn.WindowKeyHints(move = androidx.compose.ui.res.stringResource(tv.own.owntv.R.string.glcn_key_up_down))
    }
}

/**
 * glcn: the redesigned heading — an optional icon tile beside the eyebrow (13/800, spaced) and the title in the display
 * face (34), then the body at 17 in the body colour.
 */
@Composable
private fun NewPopupHeading(title: String?, eyebrow: String?, accent: Boolean, eyebrowIcon: OwnTVIcon?, body: String?, icon: OwnTVIcon?, iconTint: Color?) {
    val a = stageAccent
    Row(horizontalArrangement = Arrangement.spacedBy(14.mpx), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            val tint = iconTint ?: a.accent
            Box(
                Modifier.size(48.mpx).background(tint.copy(alpha = 0.16f), androidx.compose.foundation.shape.RoundedCornerShape(14.mpx)),
                contentAlignment = Alignment.Center,
            ) { OwnTVIcon(icon, tint, Modifier.size(24.mpx)) }
        }
        Column {
            if (eyebrow != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.mpx), verticalAlignment = Alignment.CenterVertically) {
                    if (eyebrowIcon != null) OwnTVIcon(eyebrowIcon, if (accent) a.accent else StageColors.Dim, Modifier.size(16.mpx))
                    Text(
                        if (accent) eyebrow else eyebrow.uppercase(),
                        style = if (accent) stageText(16, 700) else stageText(13, 800, 0.14.em),
                        color = if (accent) a.accent else StageColors.Dim,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (title != null) {
                Text(
                    title, style = tv.own.owntv.ui.theme.stageDisplay(34, 600), color = StageColors.Text,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = if (eyebrow != null) 2.mpx else 0.mpx),
                )
            }
        }
    }
    if (body != null) {
        Text(
            body, style = stageText(17, 500).copy(lineHeight = (17 * 1.5f).mpxSp), color = StageColors.Body,
            modifier = Modifier.padding(top = 16.mpx),
        )
    }
    if (title != null || body != null || eyebrow != null) Box(Modifier.height(20.mpx))
}

@Composable
private fun StagePopupHeading(title: String?, eyebrow: String?, accent: Boolean, icon: OwnTVIcon?, body: String?) {
    val a = stageAccent
    if (eyebrow != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.mpx), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) OwnTVIcon(icon, if (accent) a.accent else StageColors.Dim, Modifier.size(20.mpx))
            Text(
                eyebrow,
                style = if (accent) stageText(19, 700) else stageText(15, 800, 0.12.em),
                color = if (accent) a.accent else StageColors.Dim,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (title != null) {
        Text(
            title, style = stageText(38, 800, (-0.5).mpxSp), color = StageColors.Text,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = if (eyebrow != null) 6.mpx else 0.mpx),
        )
    }
    if (body != null) {
        Text(
            body, style = stageText(18, 400).copy(lineHeight = (18 * 1.45f).mpxSp), color = StageColors.Muted,
            modifier = Modifier.padding(top = 10.mpx),
        )
    }
    if (title != null || body != null || eyebrow != null) Box(Modifier.height(22.mpx))
}

/**
 * `.opt`: a popup row — [leading] (a radio, a check or an icon), a 21/600 title over an optional 15 px
 * muted line, then an optional accent [value] with ›; 76 high with a line, 62 without; focused = FX.
 */
@Composable
fun StagePopupOption(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    /** The title in the danger colour ("Delete"). */
    danger: Boolean = false,
    /** The title in accent while idle: the chosen row of a list without radios. */
    chosen: Boolean = false,
    leading: (@Composable RowScope.(focused: Boolean) -> Unit)? = null,
    trailing: (@Composable RowScope.(focused: Boolean) -> Unit)? = null,
) {
    val a = stageAccent
    StageSurface(
        onClick = onClick,
        radius = 18.mpx,
        modifier = modifier.fillMaxWidth().heightIn(min = if (subtitle != null) 76.mpx else 62.mpx).alpha(if (enabled) 1f else 0.45f),
        // glcn (new windows): the focused row is a filled pill in the accent, its text in the accent's ink.
        focusStyle = if (tv.own.owntv.glcn.WindowLook.isNew) StageFocus.FILLED else StageFocus.FX,
        enabled = enabled,
        onLongClick = onLongClick,
    ) { focused ->
        val lit = focused && tv.own.owntv.glcn.WindowLook.isNew
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 22.mpx, vertical = 10.mpx),
            horizontalArrangement = Arrangement.spacedBy(18.mpx),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.runtime.CompositionLocalProvider(LocalPopupRowLit provides lit) { leading?.invoke(this, focused) }
            Column(Modifier.weight(1f)) {
                Text(
                    title, style = stageText(21, 600),
                    color = when {
                        lit -> a.onAccent
                        danger -> StageColors.Danger
                        chosen && !focused -> a.accent
                        else -> StageColors.Text
                    },
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(subtitle, style = stageText(15, 500), color = if (lit) a.onAccent.copy(alpha = 0.75f) else StageColors.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            if (value != null) {
                Text("$value ›", style = stageText(18, 700), color = if (lit) a.onAccent else a.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            androidx.compose.runtime.CompositionLocalProvider(LocalStageLit provides stageLit(focused)) { trailing?.invoke(this, focused) }
        }
    }
}

/** `.radio`: 24 px, a 2 px dim ring; chosen = a 7 px accent ring (white on the focused row). */
@Composable
fun StagePopupRadio(on: Boolean, focused: Boolean) {
    val a = stageAccent
    val dim = StageColors.Dim
    Box(
        Modifier.size(24.mpx).drawBehind {
            val r = size.minDimension / 2f
            if (on) drawInnerRing(if (focused) a.onAccent else a.accent, 7.mpx.toPx(), r)
            else drawInnerRing(dim, 2.mpx.toPx(), r)
        },
    )
}

/** A tick box for multi-select rows: 24 px, a 2 px dim ring; ticked = accent fill with a tick (white fill on the focused row). */
@Composable
fun StagePopupCheck(on: Boolean, focused: Boolean) {
    val a = stageAccent
    // glcn: on the focused row the mark takes the accent's ink — white on a white accent vanished.
    val fill = if (focused) a.onAccent else a.accent
    val dim = StageColors.Dim
    Box(
        Modifier.size(24.mpx).drawBehind {
            val r = 7.mpx.toPx()
            if (on) drawRoundRect(fill, cornerRadius = androidx.compose.ui.geometry.CornerRadius(r))
            else drawRoundRect(dim, cornerRadius = androidx.compose.ui.geometry.CornerRadius(r), style = androidx.compose.ui.graphics.drawscope.Stroke(2.mpx.toPx()))
        },
        contentAlignment = Alignment.Center,
    ) {
        if (on) OwnTVIcon(OwnTVIcon.CHECK, if (focused) a.accent else a.onAccent, Modifier.size(17.mpx))
    }
}

/** A popup row's icon, 21 px in text colour, as the Navigation popup draws them. */
@Composable
fun StagePopupIcon(icon: OwnTVIcon, tint: Color? = null) {
    // glcn: on a filled (new windows) focused row the icon takes the accent's ink, like the text.
    OwnTVIcon(icon, tint ?: if (LocalPopupRowLit.current) stageAccent.onAccent else StageColors.Text, Modifier.size(21.mpx))
}

/** The 1 px line between a popup's parts. */
@Composable
fun StagePopupDivider() {
    Box(Modifier.padding(vertical = 18.mpx).fillMaxWidth().height(1.mpx).background(StageColors.Ink.copy(alpha = 0.10f)))
}

/** A dim group label inside a popup ("PRESETS", "HEX CODE"). Passed in capitals; see [StageGroupLabel]. */
@Composable
fun StagePopupLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text, style = stageText(14, 800, 0.12.em), color = StageColors.Dim,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(top = 6.mpx, bottom = 10.mpx),
    )
}

/**
 * A button inside a popup's content: the main action ([primary]) on accent 20% in accent text, the
 * others on white 8% in text colour, radius 14; focused = the FILLED treatment (accent fill, focus
 * ring, glow). Disabled at 45%.
 */
@Composable
fun StagePopupButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    icon: OwnTVIcon? = null,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    // Denser (tighter padding + smaller icon) for space-constrained popups like the storage picker.
    compact: Boolean = false,
) {
    val a = stageAccent
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
    StageSurface(
        onClick = onClick,
        onLongClick = onLongClick,
        radius = 14.dp,
        enabled = enabled,
        modifier = modifier.then(if (enabled) Modifier else Modifier.alpha(0.45f)),
        idle = Modifier.background(if (primary) a.accent.copy(alpha = 0.2f) else StageColors.Ink.copy(alpha = 0.08f), shape),
        contentAlignment = Alignment.Center,
    ) { focused ->
        val light = tv.own.owntv.ui.theme.LocalStagePalette.current.isLight
        val content = when {
            focused -> a.onAccent
            // glcn: a pale accent (turquoise, pink…) as text on the light page all but vanished — darkened there.
            primary && light -> androidx.compose.ui.graphics.lerp(a.accent, androidx.compose.ui.graphics.Color.Black, 0.35f)
            // …and a deep accent (dark teal, navy…) on the dark page the same way, lifted towards white.
            primary && a.accent.luminance() < 0.3f -> androidx.compose.ui.graphics.lerp(a.accent, androidx.compose.ui.graphics.Color.White, 0.5f)
            primary -> a.accent
            else -> StageColors.Text
        }
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 13.dp else 22.dp, vertical = if (compact) 6.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
        ) {
            if (icon != null) OwnTVIcon(icon = icon, tint = content, filled = true, modifier = Modifier.size(if (compact) 14.dp else 20.dp))
            Text(
                text = label,
                style = (if (compact) tv.own.owntv.ui.theme.stageText(16, 700) else tv.own.owntv.ui.theme.stageText(19, 700))
                    .copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}
