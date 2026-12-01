package tv.own.owntv.glcn

import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import tv.own.owntv.R
import tv.own.owntv.core.theme.GlcnStyle
import tv.own.owntv.ui.stage.StagePopup
import tv.own.owntv.ui.stage.StageSurface
import tv.own.owntv.ui.theme.StageColors
import tv.own.owntv.ui.theme.mpx
import tv.own.owntv.ui.theme.stageAccent
import tv.own.owntv.ui.theme.stageText

/**
 * glcn: the way to choose a colour style — every style drawn as a small Home in its own colours, two rows
 * of five, and "My own colours" under them. OK picks one.
 */
@Composable
fun StylePickerPopup(current: GlcnStyle?, onPick: (GlcnStyle?) -> Unit, onDismiss: () -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(80); runCatching { first.requestFocus() } }
    StagePopup(onDismiss = onDismiss, title = stringResource(R.string.glcn_style_title), body = stringResource(R.string.glcn_style_desc), width = 1700.mpx) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.mpx)) {
            // glcn: three groups in the one picker — the newest look (an accent in two colours, focus drawn as an outline:
            // Brasa, Alba), the classic styles and the ones on a gradient backdrop — each sketch in its real colours.
            var shown = 0
            listOf(
                R.string.glcn_style_group_outline to GlcnStyle.entries.filter { it.accent2Hex != null },
                R.string.glcn_style_group_classic to GlcnStyle.entries.filter { !it.isGradient && it.accent2Hex == null },
                R.string.glcn_style_group_gradient to GlcnStyle.entries.filter { it.isGradient },
            ).forEach { (heading, group) ->
            tv.own.owntv.ui.stage.StageGroupLabel(stringResource(heading), sheet = true)
            group.chunked(5).forEach { row ->
                val r = shown / 5
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.mpx)) {
                    row.forEachIndexed { c0, st ->
                        val c = c0
                        val idx = shown + c0
                        val picked = st == current
                        StageSurface(
                            onClick = { onPick(st); onDismiss() },
                            radius = 18.mpx,
                            modifier = Modifier.weight(1f).staggerAt(idx, step = 45).then(if ((current == null && idx == 0) || picked) Modifier.focusRequester(first) else Modifier),
                        ) { focused ->
                            Column(Modifier.padding(10.mpx), verticalArrangement = Arrangement.spacedBy(6.mpx)) {
                                StyleSketch(st, focused, Modifier.fillMaxWidth().height(112.mpx))
                                Text(
                                    st.label(), style = stageText(18, 800), maxLines = 1,
                                    color = if (focused) stageAccent.onAccent else if (picked) stageAccent.accent else StageColors.Text,
                                )
                                Text(
                                    st.kind(), style = stageText(13, 500), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    color = if (focused) stageAccent.onAccent.copy(alpha = 0.9f) else StageColors.Dim,
                                )
                            }
                        }
                    }
                    // Keep the row's columns even when it is short.
                    repeat(5 - row.size) { Box(Modifier.weight(1f)) }
                }
                shown += row.size
            }
            }
            StageSurface(onClick = { onPick(null); onDismiss() }, radius = 14.mpx, modifier = Modifier.fillMaxWidth().staggerIn(GlcnStyle.entries.size * 55 + 40)) { focused ->
                Column(Modifier.padding(horizontal = 18.mpx, vertical = 12.mpx)) {
                    Text(
                        stringResource(R.string.glcn_style_none), style = stageText(19, 800),
                        color = if (focused) stageAccent.onAccent else if (current == null) stageAccent.accent else StageColors.Text,
                    )
                    Text(
                        stringResource(R.string.glcn_style_none_desc), style = stageText(14, 500), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (focused) stageAccent.onAccent.copy(alpha = 0.9f) else StageColors.Dim,
                    )
                }
            }
        }
    }
}

/** A Home in the style's own colours: its page, its panels (glass ones see-through), its accent and text. */
@Composable
internal fun StyleSketch(style: GlcnStyle, focused: Boolean, modifier: Modifier, backdrop: Int = SKETCH_BACKDROP_THEME) {
    val newLook = WindowLook.isNew
    Box(modifier) {
        Canvas(Modifier.matchParentSize()) { if (newLook) drawStyleScreen(style, backdrop) else drawStyle(style) }
    }
}

/** glcn: what the background row's sketches show — the theme's page alone, its own backdrop, or a picture's colours. */
internal const val SKETCH_BACKDROP_PLAIN = 0
internal const val SKETCH_BACKDROP_THEME = 1
internal const val SKETCH_BACKDROP_FANART = 2

/** glcn: the colours the little posters of the sketches are painted in (pairs, top-left → bottom-right). */
internal val SketchPosters = listOf(
    Color(0xFF3B5B7A) to Color(0xFFC98B5A), Color(0xFF7A2E3B) to Color(0xFFE0A35A), Color(0xFF2D5A46) to Color(0xFF9BD0A0),
    Color(0xFF4B3B7A) to Color(0xFFC08AD9), Color(0xFF6A5A2E) to Color(0xFFE6CF7A), Color(0xFF2E4A6A) to Color(0xFF8EC5E6),
)

/**
 * glcn (new windows): a theme drawn as a small Home in its own colours — rail, top bar, the title with its buttons and
 * picture, a row of posters — showing only what sets the theme apart: its page and backdrop, its surfaces (glass where
 * it has it), the focused button (a gradient where the theme has two accents) and its focus on a picture (an outline in
 * that gradient, or a solid ring).
 */
internal fun DrawScope.drawStyleScreen(style: GlcnStyle, backdrop: Int = SKETCH_BACKDROP_THEME) {
    val w = size.width
    val h = size.height
    val page = Color(style.page)
    val accent = Color(android.graphics.Color.parseColor(style.accentHex))
    val accent2 = style.accent2Hex?.let { Color(android.graphics.Color.parseColor(it)) }
    val text = Color(style.text)
    val muted = Color(style.muted)
    val corner = CornerRadius(w * 0.045f, w * 0.045f)
    val frame = androidx.compose.ui.graphics.Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, corner)) }
    clipPath(frame) {
        drawRect(page)
        when (backdrop) {
            SKETCH_BACKDROP_THEME -> style.gradient?.map { Color(it) }?.let { stops ->
                if (style.motion == GlcnStyle.MOTION_STILL) drawStill(stops) else drawLights(stops.take(3), stops.last(), 0.18f)
            }
            SKETCH_BACKDROP_FANART -> {
                val (a, b) = SketchPosters[1]
                drawRect(Brush.radialGradient(listOf(b.copy(alpha = 0.6f), Color.Transparent), Offset(w * 0.75f, h * 0.2f), w * 0.6f))
                drawRect(Brush.radialGradient(listOf(a.copy(alpha = 0.8f), Color.Transparent), Offset(w * 0.2f, h * 0.85f), w * 0.7f))
            }
        }
        fun surface(x: Float, y: Float, bw: Float, bh: Float, r: Float) {
            if (style.glass) {
                drawRoundRect((if (style.light) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.10f)), Offset(x, y), Size(bw, bh), CornerRadius(r, r))
                drawRoundRect(text.copy(alpha = 0.14f), Offset(x, y), Size(bw, bh), CornerRadius(r, r), style = Stroke(1.2f))
            } else {
                drawRoundRect(Color(style.glassTint), Offset(x, y), Size(bw, bh), CornerRadius(r, r))
            }
        }
        fun line(x: Float, y: Float, lw: Float, th: Float, c: Color) = drawRoundRect(c, Offset(x, y), Size(lw, th), CornerRadius(th / 2, th / 2))
        val u = w / 300f
        // rail and top bar
        surface(6 * u, 26 * u, 10 * u, h - 34 * u, 5 * u)
        surface(22 * u, 7 * u, 42 * u, 9 * u, 4.5f * u)
        surface(w - 38 * u, 7 * u, 30 * u, 9 * u, 4.5f * u)
        // the title, its lines and buttons (the first focused), the picture to the right
        val x0 = 24 * u
        line(x0, 30 * u, 80 * u, 6.4f * u, text)
        line(x0, 41 * u, 120 * u, 4 * u, muted.copy(alpha = 0.6f))
        line(x0, 49 * u, 100 * u, 4 * u, muted.copy(alpha = 0.6f))
        val by = 61 * u
        if (accent2 != null) drawRoundRect(Brush.horizontalGradient(listOf(accent, accent2), x0, x0 + 40 * u), Offset(x0, by), Size(40 * u, 11 * u), CornerRadius(5.5f * u, 5.5f * u))
        else drawRoundRect(accent, Offset(x0, by), Size(40 * u, 11 * u), CornerRadius(5.5f * u, 5.5f * u))
        surface(x0 + 45 * u, by, 28 * u, 11 * u, 5.5f * u)
        val (pa, pb) = SketchPosters[0]
        drawRoundRect(Brush.linearGradient(listOf(pa, pb), Offset(w - 104 * u, 26 * u), Offset(w - 8 * u, 82 * u)), Offset(w - 104 * u, 26 * u), Size(96 * u, 56 * u), CornerRadius(9 * u, 9 * u))
        // a row of posters, the first focused in the theme's own way
        val py = 90 * u
        val pw = 40 * u
        val ph = (h - py - 8 * u).coerceAtLeast(20 * u)
        repeat(6) { i ->
            val px = x0 + i * (pw + 7 * u) + if (i > 0) 4 * u else 0f
            val (a, b) = SketchPosters[(i + 1) % SketchPosters.size]
            drawRoundRect(Brush.linearGradient(listOf(a, b), Offset(px, py), Offset(px + pw, py + ph)), Offset(px, py), Size(pw, ph), CornerRadius(7 * u, 7 * u))
        }
        val pad = 2.5f * u
        val ringBrush = if (accent2 != null) Brush.linearGradient(listOf(accent, accent2), Offset(x0, py), Offset(x0 + pw, py + ph)) else androidx.compose.ui.graphics.SolidColor(accent)
        drawRoundRect(ringBrush, Offset(x0 - pad, py - pad), Size(pw + 2 * pad, ph + 2 * pad), CornerRadius(9.5f * u, 9.5f * u), style = Stroke(2.2f * u))
    }
}

private fun DrawScope.drawStyle(style: GlcnStyle) {
    val w = size.width
    val h = size.height
    val page = Color(style.page)
    val accent = Color(android.graphics.Color.parseColor(style.accentHex))
    val text = Color(style.text)
    val muted = Color(style.muted)
    val panel = Color(style.glassTint)
    val corner = CornerRadius(14f, 14f)
    drawRoundRect(page, size = size, cornerRadius = corner)
    // glcn: gradient styles show their real backdrop (the lights at rest, or the still gradient).
    style.gradient?.map { Color(it) }?.let { stops ->
        clipPath(androidx.compose.ui.graphics.Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, corner)) }) {
            if (style.motion == GlcnStyle.MOTION_STILL) drawStill(stops) else drawLights(stops.take(3), stops.last(), 0.18f)
        }
    }
    // Glass styles show a soft glow of the accent through their panels; flat ones stay flat.
    if (style.glass && !style.isGradient) {
        drawRoundRect(
            Brush.radialGradient(listOf(accent.copy(alpha = 0.35f), Color.Transparent), Offset(w * 0.75f, h * 0.2f), w * 0.6f),
            size = size, cornerRadius = corner,
        )
    }
    val panelAlpha = if (style.glass) 0.55f else 1f
    fun block(x: Float, y: Float, bw: Float, bh: Float, c: Color, r: Float = 8f) =
        drawRoundRect(c, Offset(x, y), Size(bw, bh), CornerRadius(r, r))
    // The rail.
    block(w * 0.03f, h * 0.12f, w * 0.06f, h * 0.76f, panel.copy(alpha = panelAlpha))
    if (style.glass) drawRoundRect(text.copy(alpha = 0.14f), Offset(w * 0.03f, h * 0.12f), Size(w * 0.06f, h * 0.76f), CornerRadius(8f, 8f), style = Stroke(1.5f))
    // The billboard: the accent over the page, with a title and a line in the style's text colours.
    drawRoundRect(
        Brush.linearGradient(listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.25f)), Offset(w * 0.40f, 0f), Offset(w * 0.96f, h * 0.5f)),
        Offset(w * 0.40f, h * 0.08f), Size(w * 0.56f, h * 0.42f), CornerRadius(10f, 10f),
    )
    block(w * 0.14f, h * 0.14f, w * 0.20f, 8f, text, 4f)
    block(w * 0.14f, h * 0.14f + 15f, w * 0.14f, 6f, muted, 3f)
    block(w * 0.14f, h * 0.14f + 28f, w * 0.17f, 6f, muted, 3f)
    // The cards: the style's panel colour, one of them with the accent's focus ring.
    repeat(4) { i ->
        val x = w * (0.14f + i * 0.2f)
        block(x, h * 0.60f, w * 0.17f, h * 0.30f, panel.copy(alpha = panelAlpha))
        if (style.glass) drawRoundRect(text.copy(alpha = 0.12f), Offset(x, h * 0.60f), Size(w * 0.17f, h * 0.30f), CornerRadius(8f, 8f), style = Stroke(1.2f))
        block(x + w * 0.015f, h * 0.84f, w * 0.1f, 5f, if (i == 0) accent else muted.copy(alpha = 0.7f), 3f)
    }
    drawRoundRect(accent, Offset(w * 0.14f, h * 0.60f), Size(w * 0.17f, h * 0.30f), CornerRadius(8f, 8f), style = Stroke(3f))
}
