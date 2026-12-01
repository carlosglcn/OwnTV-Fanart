package tv.own.owntv.glcn

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import tv.own.owntv.R
import tv.own.owntv.core.theme.GLCN_BACKDROP_FANART
import tv.own.owntv.core.theme.GLCN_BACKDROP_PLAIN
import tv.own.owntv.core.theme.GLCN_BACKDROP_THEME
import tv.own.owntv.core.theme.GLCN_MODE_AUTO
import tv.own.owntv.core.theme.GLCN_MODE_DARK
import tv.own.owntv.core.theme.GLCN_MODE_LIGHT
import tv.own.owntv.core.theme.GlcnStyle
import tv.own.owntv.core.theme.GlcnTheme
import tv.own.owntv.ui.stage.StageGroupLabel
import tv.own.owntv.ui.stage.StagePopup
import tv.own.owntv.ui.stage.StageSurface
import tv.own.owntv.ui.theme.StageColors
import tv.own.owntv.ui.theme.mpx
import tv.own.owntv.ui.theme.stageAccent
import tv.own.owntv.ui.theme.stageText

/**
 * glcn: Appearance — three choices and nothing else in sight: the theme (eight, each with a night and a day side),
 * the mode (automatic, dark, light) and the background (plain, the theme's own, the picture in focus). Changes show at
 * once behind the popup. What a theme does not need changed — accent, focus, sounds — waits under Personalise, and the
 * styles of earlier versions under their own row, for whoever had one.
 */
@Composable
fun LookPopup(
    style: GlcnStyle?,
    mode: Int?,
    backdrop: Int,
    onTheme: (GlcnTheme) -> Unit,
    onMode: (Int) -> Unit,
    onBackdrop: (Int) -> Unit,
    onAccent: () -> Unit,
    onFocus: () -> Unit,
    onSounds: () -> Unit,
    onOlder: () -> Unit,
    onGlass: () -> Unit,
    onDismiss: () -> Unit,
) {
    // glcn (new windows): a side sheet, with the app itself as the preview (LookSheet).
    if (WindowLook.isNew) {
        LookSheet(style, mode, backdrop, onTheme, onMode, onBackdrop, onAccent, onFocus, onSounds, onGlass, onOlder, onDismiss)
        return
    }
    val current = GlcnTheme.of(style)
    val first = remember { FocusRequester() }
    var customise by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(80); runCatching { first.requestFocus() } }
    // The side each sketch shows: the one in use now, so the tiles match the screen behind them.
    val light = style?.light == true
    StagePopup(onDismiss = onDismiss, title = stringResource(R.string.glcn_look_title), body = stringResource(R.string.glcn_look_desc), width = 1500.mpx) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.mpx)) {
            StageGroupLabel("1 · " + stringResource(R.string.glcn_look_theme), sheet = true)
            GlcnTheme.entries.chunked(THEMES_PER_ROW).forEachIndexed { r, row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.mpx)) {
                    row.forEachIndexed { c, theme ->
                        val picked = theme == current
                        val idx = r * THEMES_PER_ROW + c
                        if (WindowLook.isNew) {
                            val st = theme.style(light)
                            PickTile(
                                picked = picked, onClick = { onTheme(theme) },
                                label = theme.label(),
                                sub = stringResource(if (st.accent2Hex != null) R.string.glcn_look_kind_outline else if (st.glass) R.string.glcn_look_kind_glass else R.string.glcn_look_kind_filled),
                                modifier = Modifier.weight(1f).staggerAt(idx, step = 40)
                                    .then(if (picked || (current == null && idx == 0)) Modifier.focusRequester(first) else Modifier),
                            ) { StyleSketch(st, false, it) }
                        } else StageSurface(
                            onClick = { onTheme(theme) },
                            radius = 18.mpx,
                            modifier = Modifier.weight(1f).staggerAt(idx, step = 40)
                                .then(if (picked || (current == null && idx == 0)) Modifier.focusRequester(first) else Modifier),
                        ) { focused ->
                            Column(Modifier.padding(10.mpx), verticalArrangement = Arrangement.spacedBy(6.mpx)) {
                                StyleSketch(theme.style(light), focused, Modifier.fillMaxWidth().height(104.mpx))
                                Text(
                                    (if (picked) "✓ " else String()) + theme.label(), style = stageText(18, 800), maxLines = 1,
                                    color = if (focused) stageAccent.onAccent else if (picked) stageAccent.accent else StageColors.Text,
                                )
                            }
                        }
                    }
                    repeat(THEMES_PER_ROW - row.size) { Box(Modifier.weight(1f)) }
                }
            }

            if (WindowLook.isNew) {
                // glcn (new windows): the mode and the background as small pictures too, in the theme in use.
                val theme = current ?: GlcnTheme.RIA
                val inUse = style ?: theme.style(light)
                val chosenMode = mode ?: if (light) GLCN_MODE_LIGHT else GLCN_MODE_DARK
                Row(Modifier.fillMaxWidth().padding(top = 6.mpx), horizontalArrangement = Arrangement.spacedBy(40.mpx)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.mpx)) {
                        StageGroupLabel("2 · " + stringResource(R.string.glcn_look_mode), sheet = true)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.mpx)) {
                            PickTile(chosenMode == GLCN_MODE_AUTO, { onMode(GLCN_MODE_AUTO) }, stringResource(R.string.glcn_look_mode_auto), null, Modifier.weight(1f), small = true) {
                                AutoSketch(theme, it)
                            }
                            PickTile(chosenMode == GLCN_MODE_DARK, { onMode(GLCN_MODE_DARK) }, stringResource(R.string.glcn_look_mode_dark), null, Modifier.weight(1f), small = true) {
                                StyleSketch(theme.dark, false, it)
                            }
                            PickTile(chosenMode == GLCN_MODE_LIGHT, { onMode(GLCN_MODE_LIGHT) }, stringResource(R.string.glcn_look_mode_light), null, Modifier.weight(1f), small = true) {
                                StyleSketch(theme.light, false, it)
                            }
                        }
                        Text(stringResource(R.string.glcn_look_mode_auto_desc), style = stageText(14, 500), color = StageColors.Dim)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.mpx)) {
                        StageGroupLabel("3 · " + stringResource(R.string.glcn_look_backdrop), sheet = true)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.mpx)) {
                            listOf(
                                Triple(GLCN_BACKDROP_PLAIN, R.string.glcn_look_backdrop_plain, SKETCH_BACKDROP_PLAIN),
                                Triple(GLCN_BACKDROP_THEME, R.string.glcn_look_backdrop_theme, SKETCH_BACKDROP_THEME),
                                Triple(GLCN_BACKDROP_FANART, R.string.glcn_look_backdrop_fanart, SKETCH_BACKDROP_FANART),
                            ).forEach { (value, label, kind) ->
                                PickTile(backdrop == value, { onBackdrop(value) }, stringResource(label), null, Modifier.weight(1f), small = true) {
                                    StyleSketch(inUse, false, it, backdrop = kind)
                                }
                            }
                        }
                        Text(stringResource(R.string.glcn_look_backdrop_fanart_desc), style = stageText(14, 500), color = StageColors.Dim)
                    }
                }
            } else Row(Modifier.fillMaxWidth().padding(top = 6.mpx), horizontalArrangement = Arrangement.spacedBy(28.mpx)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.mpx)) {
                    StageGroupLabel("2 · " + stringResource(R.string.glcn_look_mode), sheet = true)
                    Segments(
                        listOf(
                            GLCN_MODE_AUTO to stringResource(R.string.glcn_look_mode_auto),
                            GLCN_MODE_DARK to stringResource(R.string.glcn_look_mode_dark),
                            GLCN_MODE_LIGHT to stringResource(R.string.glcn_look_mode_light),
                        ),
                        // Never chosen: the side in use is the mode it is in.
                        mode ?: if (light) GLCN_MODE_LIGHT else GLCN_MODE_DARK,
                        onMode,
                    )
                    Text(stringResource(R.string.glcn_look_mode_auto_desc), style = stageText(14, 500), color = StageColors.Dim)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.mpx)) {
                    StageGroupLabel("3 · " + stringResource(R.string.glcn_look_backdrop), sheet = true)
                    Segments(
                        listOf(
                            GLCN_BACKDROP_PLAIN to stringResource(R.string.glcn_look_backdrop_plain),
                            GLCN_BACKDROP_THEME to stringResource(R.string.glcn_look_backdrop_theme),
                            GLCN_BACKDROP_FANART to stringResource(R.string.glcn_look_backdrop_fanart),
                        ),
                        backdrop,
                        onBackdrop,
                    )
                    Text(stringResource(R.string.glcn_look_backdrop_fanart_desc), style = stageText(14, 500), color = StageColors.Dim)
                }
            }

            Wide(stringResource(R.string.glcn_look_customise), stringResource(R.string.glcn_look_customise_desc), open = customise) { customise = !customise }
            if (customise) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.mpx)) {
                    Small(stringResource(R.string.settings_accent), Modifier.weight(1f)) { onDismiss(); onAccent() }
                    Small(stringResource(R.string.settings_focus_highlight), Modifier.weight(1f)) { onDismiss(); onFocus() }
                    Small(stringResource(R.string.glcn_ui_sound_style_title), Modifier.weight(1f)) { onDismiss(); onSounds() }
                    // The glass's transparency lives on its own page (Glass & background); this is the way there.
                    Small(stringResource(R.string.glcn_look_glass), Modifier.weight(1f)) { onGlass() }
                    if (current != null) Small(stringResource(R.string.glcn_look_reset), Modifier.weight(1.4f)) { onTheme(current) }
                }
            }
            Wide(stringResource(R.string.glcn_look_older), null, open = false) { onDismiss(); onOlder() }
        }
    }
}

private const val THEMES_PER_ROW = 4

/**
 * glcn (new windows): a choice shown as a small picture. The chosen one carries a ✓ on its picture, which stays as it
 * is; the remote's focus is a ring round the tile (it never fills it, so the picture is never hidden).
 */
@Composable
internal fun PickTile(
    picked: Boolean,
    onClick: () -> Unit,
    label: String,
    sub: String?,
    modifier: Modifier = Modifier,
    small: Boolean = false,
    sketch: @Composable (Modifier) -> Unit,
) {
    StageSurface(onClick = onClick, radius = 18.mpx, focusStyle = tv.own.owntv.ui.stage.StageFocus.POSTER, modifier = modifier) { _ ->
        Column(Modifier.padding(if (small) 6.mpx else 8.mpx), verticalArrangement = Arrangement.spacedBy(if (small) 6.mpx else 8.mpx)) {
            Box(Modifier.fillMaxWidth()) {
                sketch(Modifier.fillMaxWidth().aspectRatio(if (small) 1.9f else 2f))
                if (picked) PickedMark(Modifier.align(androidx.compose.ui.Alignment.TopEnd).padding(if (small) 5.mpx else 8.mpx), if (small) 22.mpx else 28.mpx)
            }
            Row(verticalAlignment = androidx.compose.ui.Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.mpx)) {
                Text(
                    label, style = stageText(if (small) 15 else 18, if (picked) 800 else 700), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (picked || !small) StageColors.Text else StageColors.Muted,
                )
                sub?.let { Text(it, style = stageText(13, 500), maxLines = 1, overflow = TextOverflow.Ellipsis, color = StageColors.Dim) }
            }
        }
    }
}

/** glcn: the ✓ on a chosen picture — a disc in the accent. */
@Composable
internal fun PickedMark(modifier: Modifier, size: androidx.compose.ui.unit.Dp) {
    Box(
        modifier.size(size).background(stageAccent.accent, androidx.compose.foundation.shape.CircleShape),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        Text("✓", style = stageText(if (size > 24.mpx) 16 else 13, 800), color = stageAccent.onAccent)
    }
}

/** glcn: the automatic mode — the theme's day side and night side, cut corner to corner, with a sun and a moon. */
@Composable
private fun AutoSketch(theme: GlcnTheme, modifier: Modifier) {
    Box(modifier) {
        androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
            drawStyleScreen(theme.light)
            val night = androidx.compose.ui.graphics.Path().apply {
                moveTo(size.width, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close()
            }
            clipPath(night) { drawStyleScreen(theme.dark) }
        }
        Text("☀", style = stageText(14, 700), color = Color(0xFFFFB020), modifier = Modifier.align(androidx.compose.ui.Alignment.TopStart).padding(4.mpx))
        Text("☾", style = stageText(14, 700), color = Color.White, modifier = Modifier.align(androidx.compose.ui.Alignment.BottomEnd).padding(4.mpx))
    }
}

/** A row of choices: the chosen one filled, the rest plain; OK chooses. */
@Composable
private fun Segments(items: List<Pair<Int, String>>, chosen: Int, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.mpx)) {
        items.forEach { (value, label) ->
            val on = value == chosen
            StageSurface(onClick = { onPick(value) }, radius = 22.mpx, modifier = Modifier.weight(1f)) { focused ->
                Text(
                    (if (on) "● " else String()) + label, style = stageText(17, if (on) 800 else 600), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (focused) stageAccent.onAccent else if (on) stageAccent.accent else StageColors.Text,
                    modifier = Modifier.padding(horizontal = 16.mpx, vertical = 11.mpx),
                )
            }
        }
    }
}

@Composable
private fun Wide(title: String, desc: String?, open: Boolean, onClick: () -> Unit) {
    StageSurface(onClick = onClick, radius = 14.mpx, modifier = Modifier.fillMaxWidth()) { focused ->
        Row(Modifier.padding(horizontal = 18.mpx, vertical = 12.mpx)) {
            Column(Modifier.weight(1f)) {
                Text(title, style = stageText(18, 800), color = if (focused) stageAccent.onAccent else StageColors.Text)
                desc?.let {
                    Text(it, style = stageText(14, 500), maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (focused) stageAccent.onAccent.copy(alpha = 0.9f) else StageColors.Dim)
                }
            }
            Text(if (open) "▾" else "›", style = stageText(22, 700), color = if (focused) stageAccent.onAccent else stageAccent.accent)
        }
    }
}

@Composable
private fun Small(title: String, modifier: Modifier, onClick: () -> Unit) {
    StageSurface(onClick = onClick, radius = 14.mpx, modifier = modifier) { focused ->
        Text(
            title, style = stageText(16, 700), maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (focused) stageAccent.onAccent else StageColors.Text,
            modifier = Modifier.padding(horizontal = 16.mpx, vertical = 12.mpx),
        )
    }
}
