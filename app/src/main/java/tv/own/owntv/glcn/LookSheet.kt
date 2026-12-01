package tv.own.owntv.glcn

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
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
import tv.own.owntv.core.theme.AccentColor
import tv.own.owntv.ui.theme.OwnTVTheme
import tv.own.owntv.ui.theme.StageAccent
import tv.own.owntv.ui.theme.StageColors
import tv.own.owntv.ui.theme.mpx
import tv.own.owntv.ui.theme.ownTvColors
import tv.own.owntv.ui.theme.stageAccent
import tv.own.owntv.ui.theme.stageAccentOf
import tv.own.owntv.ui.theme.stageText

/**
 * glcn (new windows): Appearance as a side sheet, with the app itself as the preview. Moving over a theme puts it on the
 * real screen beside the sheet a moment later; OK keeps it (✓); leaving the theme list, or closing with Back, returns
 * to the one kept. Each theme is a name, one line about it and a small swatch of what sets it apart (its page or
 * backdrop, its focus — a gradient outline or a solid ring — and its accent). Mode and background are three buttons
 * each. Customise and the older styles stay as two rows at the end.
 */
@Composable
internal fun LookSheet(
    style: GlcnStyle?,
    mode: Int?,
    backdrop: Int,
    onTheme: (GlcnTheme) -> Unit,
    onMode: (Int) -> Unit,
    onBackdrop: (Int) -> Unit,
    onAccent: () -> Unit,
    onFocus: () -> Unit,
    onSounds: () -> Unit,
    onGlass: () -> Unit,
    onOlder: () -> Unit,
    onDismiss: () -> Unit,
) {
    val light = style?.light == true
    val initial = remember { GlcnTheme.of(style) }
    var kept by remember { mutableStateOf(initial) }
    // The theme on screen: the one focused for a moment, else the one kept.
    var hovered by remember { mutableStateOf<GlcnTheme?>(null) }
    var shown by remember { mutableStateOf(initial) }
    LaunchedEffect(hovered, kept) {
        val target = hovered ?: kept ?: return@LaunchedEffect
        if (target == shown) return@LaunchedEffect
        if (hovered != null) delay(PREVIEW_SETTLE_MS)
        shown = target
        onTheme(target)
    }
    val close = {
        val k = kept
        if (k != null && shown != k) onTheme(k)
        onDismiss()
    }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(80); runCatching { first.requestFocus() } }

    StagePopup(onDismiss = close, title = stringResource(R.string.glcn_look_title), width = 560.mpx, sheet = true) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.mpx)) {
            StageGroupLabel(stringResource(R.string.glcn_look_theme), sheet = true)
            GlcnTheme.entries.forEachIndexed { i, theme ->
                val st = theme.style(light)
                val isKept = theme == kept
                // The focus wears this theme's accent at once; the page and the rest follow after PREVIEW_SETTLE_MS.
                val own = themeAccent(st)
                StageSurface(
                    onClick = { kept = theme; hovered = null },
                    radius = 16.mpx,
                    accent = own,
                    modifier = Modifier.fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) hovered = theme else if (hovered == theme) hovered = null }
                        .then(if (isKept || (kept == null && i == 0)) Modifier.focusRequester(first) else Modifier),
                ) { focused ->
                    Row(Modifier.padding(horizontal = 8.mpx, vertical = 6.mpx), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.mpx)) {
                        ThemeSwatch(st, Modifier.size(76.mpx, 46.mpx))
                        Column(Modifier.weight(1f)) {
                            Text(theme.label(), style = stageText(18, 800), maxLines = 1, color = if (focused) own.onAccent else StageColors.Text)
                            Text(
                                stringResource(themeLine(theme)), style = stageText(13, 500), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = if (focused) own.onAccent.copy(alpha = 0.8f) else StageColors.Dim,
                            )
                        }
                        if (isKept) Text("✓", style = stageText(20, 800), color = if (focused) own.onAccent else stageAccent.accent)
                    }
                }
            }
            androidx.compose.foundation.layout.Spacer(Modifier.size(10.mpx))
            StageGroupLabel(stringResource(R.string.glcn_look_mode), sheet = true)
            Choices(
                listOf(
                    GLCN_MODE_AUTO to stringResource(R.string.glcn_look_mode_auto),
                    GLCN_MODE_DARK to "☾ " + stringResource(R.string.glcn_look_mode_dark),
                    GLCN_MODE_LIGHT to "☀ " + stringResource(R.string.glcn_look_mode_light),
                ),
                mode ?: if (light) GLCN_MODE_LIGHT else GLCN_MODE_DARK,
                onMode,
            )
            androidx.compose.foundation.layout.Spacer(Modifier.size(10.mpx))
            StageGroupLabel(stringResource(R.string.glcn_look_backdrop), sheet = true)
            Choices(
                listOf(
                    GLCN_BACKDROP_PLAIN to stringResource(R.string.glcn_look_backdrop_plain),
                    GLCN_BACKDROP_THEME to stringResource(R.string.glcn_look_backdrop_theme),
                    GLCN_BACKDROP_FANART to stringResource(R.string.glcn_look_backdrop_fanart),
                ),
                backdrop,
                onBackdrop,
            )
            var customise by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().padding(top = 12.mpx), horizontalArrangement = Arrangement.spacedBy(10.mpx)) {
                Link(stringResource(R.string.glcn_look_customise) + if (customise) " ▾" else String(), Modifier.weight(1f)) { customise = !customise }
                Link(stringResource(R.string.glcn_look_older), Modifier.weight(1f)) { close(); onOlder() }
            }
            if (customise) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.mpx)) {
                    Link(stringResource(R.string.settings_accent), Modifier.weight(1f)) { close(); onAccent() }
                    Link(stringResource(R.string.settings_focus_highlight), Modifier.weight(1f)) { close(); onFocus() }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.mpx)) {
                    Link(stringResource(R.string.glcn_ui_sound_style_title), Modifier.weight(1f)) { close(); onSounds() }
                    Link(stringResource(R.string.glcn_look_glass), Modifier.weight(1f)) { onGlass() }
                }
            }
        }
    }
}

private const val PREVIEW_SETTLE_MS = 350L

/**
 * The focus colours [style] will have once applied, worked out the way applying it does (its accent becomes the
 * custom accent): so a theme row focuses in its own colour at once, not in the one of the theme on screen. A focus
 * colour the user chose (Personalise › Focus) is kept, as applying a theme keeps it. Keyed on the colours in use, so
 * it is never left on those of the theme the sheet opened with.
 */
@Composable
private fun themeAccent(style: GlcnStyle): StageAccent {
    val now = OwnTVTheme.colors
    return remember(style, now.primary, now.focusBorder) {
        val c = ownTvColors(isDark = !style.light, accent = AccentColor.TEAL, customAccent = style.accentHex)
        val focus = if (now.focusBorder != now.primary) now.focusBorder else c.primary
        stageAccentOf(
            c.primary, c.onPrimary, focus, style.light, Color(style.text),
            second = style.accent2Hex?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() },
            ownSecond = true,
        )
    }
}

private fun themeLine(theme: GlcnTheme): Int = when (theme) {
    GlcnTheme.RIA -> R.string.glcn_theme_line_ria
    GlcnTheme.BRASA -> R.string.glcn_theme_line_brasa
    GlcnTheme.LUMEN -> R.string.glcn_theme_line_lumen
    GlcnTheme.AURORA -> R.string.glcn_theme_line_aurora
    GlcnTheme.CREPUSCULO -> R.string.glcn_theme_line_crepusculo
    GlcnTheme.ESTUDIO -> R.string.glcn_theme_line_estudio
    GlcnTheme.NEON -> R.string.glcn_theme_line_neon
    GlcnTheme.VITRINA -> R.string.glcn_theme_line_vitrina
}

/** Three buttons in a row, round; the chosen one tinted in the accent. */
@Composable
private fun Choices(items: List<Pair<Int, String>>, chosen: Int, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.mpx)) {
        items.forEach { (value, label) ->
            val on = value == chosen
            StageSurface(
                onClick = { onPick(value) }, radius = 24.mpx, modifier = Modifier.weight(1f),
                idle = if (on) Modifier.background(stageAccent.accent.copy(alpha = 0.16f), androidx.compose.foundation.shape.RoundedCornerShape(24.mpx)) else Modifier,
            ) { focused ->
                Text(
                    label, style = stageText(15, if (on) 800 else 600), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (focused) stageAccent.onAccent else if (on) stageAccent.accent else StageColors.Text,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 11.mpx),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun Link(title: String, modifier: Modifier, onClick: () -> Unit) {
    StageSurface(onClick = onClick, radius = 14.mpx, modifier = modifier) { focused ->
        Text(
            if (title.endsWith(" ▾")) title else "$title ›", style = stageText(15, 700), maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (focused) stageAccent.onAccent else StageColors.Muted,
            modifier = Modifier.padding(horizontal = 14.mpx, vertical = 10.mpx),
        )
    }
}

/** A theme in small: its page (or backdrop), a picture with the theme's focus round it, and its accent. */
@Composable
private fun ThemeSwatch(style: GlcnStyle, modifier: Modifier) {
    Canvas(modifier) { drawSwatch(style) }
}

private fun DrawScope.drawSwatch(style: GlcnStyle) {
    val w = size.width
    val h = size.height
    val corner = CornerRadius(h * 0.22f, h * 0.22f)
    val accent = Color(android.graphics.Color.parseColor(style.accentHex))
    val accent2 = style.accent2Hex?.let { Color(android.graphics.Color.parseColor(it)) }
    val frame = androidx.compose.ui.graphics.Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, corner)) }
    clipPath(frame) {
        drawRect(Color(style.page))
        style.gradient?.map { Color(it) }?.let { stops ->
            if (style.motion == GlcnStyle.MOTION_STILL) drawStill(stops) else drawLights(stops.take(3), stops.last(), 0.18f)
        }
        if (style.glass && !style.isGradient) {
            drawRect(Brush.radialGradient(listOf(accent.copy(alpha = 0.3f), Color.Transparent), Offset(w * 0.8f, h * 0.2f), w * 0.7f))
        }
    }
    drawRoundRect(Color(style.text).copy(alpha = 0.12f), size = size, cornerRadius = corner, style = Stroke(1.5f))
    // the picture and the theme's focus round it
    val px = w * 0.10f
    val py = h * 0.16f
    val pw = w * 0.30f
    val ph = h * 0.68f
    val (a, b) = SketchPosters[0]
    drawRoundRect(Brush.linearGradient(listOf(a, b), Offset(px, py), Offset(px + pw, py + ph)), Offset(px, py), Size(pw, ph), CornerRadius(5f, 5f))
    val ring = if (accent2 != null) Brush.linearGradient(listOf(accent, accent2), Offset(px, py), Offset(px + pw, py + ph)) else SolidColor(accent)
    val g = 3f
    drawRoundRect(ring, Offset(px - g, py - g), Size(pw + 2 * g, ph + 2 * g), CornerRadius(7f, 7f), style = Stroke(2.6f))
    // the accent, as the theme's buttons wear it
    val bx = w * 0.50f
    val bw = w * 0.40f
    val bh = h * 0.24f
    val by = h - bh - h * 0.18f
    val fill = if (accent2 != null) Brush.horizontalGradient(listOf(accent, accent2), bx, bx + bw) else SolidColor(accent)
    drawRoundRect(fill, Offset(bx, by), Size(bw, bh), CornerRadius(bh / 2, bh / 2))
    drawRoundRect(Color(style.text).copy(alpha = 0.55f), Offset(bx, h * 0.20f), Size(bw * 0.8f, h * 0.1f), CornerRadius(3f, 3f))
}
