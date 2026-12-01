package tv.own.owntv.glcn

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate

/**
 * glcn (new windows): the layout pickers' pictures, drawn as the real screens in small — the same rail, top bar and
 * colours as the app (the page of the theme in use, its ink and accent), and in the content area only what tells one
 * layout from another. One item is focused, as the remote would leave it, in the accent.
 *
 * [bleed] is the picture that fills the whole screen behind the layouts that have one (Cinematic, Runway, Shelves).
 */
internal class LayoutSketch(val bleed: Pair<Color, Color>? = null, val draw: SketchScope.() -> Unit)

/** What a layout drawing works with: the content area's size in sketch units, and the theme's colours. */
internal class SketchScope(val d: DrawScope, val u: Float, val cw: Float, val ch: Float, val ink: Color, val accent: Color, val page: Color) {
    fun surface(x: Float, y: Float, w: Float, h: Float, r: Float = 4f) =
        d.drawRoundRect(ink.copy(alpha = 0.10f), Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(r * u, r * u))
    fun fill(x: Float, y: Float, w: Float, h: Float, c: Color, r: Float = 4f) =
        d.drawRoundRect(c, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(r * u, r * u))
    fun picture(x: Float, y: Float, w: Float, h: Float, i: Int, r: Float = 5f) {
        val (a, b) = SketchPosters[i % SketchPosters.size]
        d.drawRoundRect(Brush.linearGradient(listOf(a, b), Offset(x * u, y * u), Offset((x + w) * u, (y + h) * u)), Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(r * u, r * u))
    }
    fun ring(x: Float, y: Float, w: Float, h: Float, r: Float = 5f) {
        val p = 2f
        d.drawRoundRect(accent, Offset((x - p) * u, (y - p) * u), Size((w + 2 * p) * u, (h + 2 * p) * u), CornerRadius((r + p) * u, (r + p) * u), style = Stroke(1.8f * u))
    }
    fun text(x: Float, y: Float, w: Float, strong: Boolean = false) =
        fill(x, y, w, if (strong) 5.5f else 3.5f, if (strong) ink.copy(alpha = 0.85f) else ink.copy(alpha = 0.40f), 2f)
    fun title(x: Float, y: Float, widths: List<Float>) {
        widths.forEachIndexed { i, w -> text(x, y + if (i == 0) 0f else 4f + i * 7f, w, strong = i == 0) }
    }
}

/** Draws [sketch] as a small app screen: page (and its picture), rail, top bar, then the layout itself. */
internal fun DrawScope.drawLayoutScreen(sketch: LayoutSketch, ink: Color, accent: Color, page: Color) {
    val w = size.width
    val h = size.height
    val u = w / 300f
    val corner = CornerRadius(14 * u, 14 * u)
    val frame = androidx.compose.ui.graphics.Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, corner)) }
    clipPath(frame) {
        drawRect(page)
        sketch.bleed?.let { (a, b) ->
            drawRect(Brush.linearGradient(listOf(a, b), Offset(w * 0.3f, 0f), Offset(w, h)))
            drawRect(Brush.horizontalGradient(listOf(page, page.copy(alpha = 0.85f), Color.Transparent), 0f, w * 0.75f))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, page.copy(alpha = 0.55f)), h * 0.45f, h))
        }
        // rail and top bar
        drawRoundRect(ink.copy(alpha = 0.10f), Offset(6 * u, 26 * u), Size(10 * u, h - 34 * u), CornerRadius(5 * u, 5 * u))
        drawRoundRect(ink.copy(alpha = 0.10f), Offset(22 * u, 7 * u), Size(42 * u, 9 * u), CornerRadius(4.5f * u, 4.5f * u))
        drawRoundRect(ink.copy(alpha = 0.10f), Offset(w - 38 * u, 7 * u), Size(30 * u, 9 * u), CornerRadius(4.5f * u, 4.5f * u))
        translate(22 * u, 22 * u) {
            sketch.draw(SketchScope(this, u, (w / u) - 30f, (h / u) - 28f, ink, accent, page))
        }
    }
}

// --- Movies & Series ------------------------------------------------------------------------------------

/** Separate panels: the categories (one chosen), a grid of posters, the preview with its details. */
internal val sketchVodSeparate = LayoutSketch {
    repeat(6) { i -> if (i == 1) fill(0f, i * 13f, 50f, 9f, accent) else surface(0f, i * 13f, 50f, 9f) }
    repeat(2) { r -> repeat(3) { c ->
        val x = 58f + c * 36f; val y = r * 52f
        picture(x, y, 32f, 46f, r * 3 + c)
        if (r == 1 && c == 1) ring(x, y, 32f, 46f)
    } }
    picture(170f, 0f, cw - 170f, 50f, 4, 6f)
    title(170f, 58f, listOf(60f, 90f, 75f))
}

/** Cinematic: the title's picture behind the screen, its details, then a grid of posters. */
internal val sketchVodCinematic = LayoutSketch(SketchPosters[3]) {
    title(2f, 4f, listOf(70f, 110f, 90f))
    val pw = (cw - 6 * 4f) / 7f
    repeat(2) { r -> repeat(7) { c ->
        val x = c * (pw + 4f); val y = 38f + r * 46f
        picture(x, y, pw, 41f, r * 7 + c)
        if (r == 0 && c == 3) ring(x, y, pw, 41f)
    } }
}

/** Runway: one row — the chosen poster open wide with room on both sides, the rest narrow beside it. */
internal val sketchVodRunway = LayoutSketch(SketchPosters[2]) {
    title(2f, 6f, listOf(90f, 140f, 120f))
    val y = 46f
    val oh = (ch - y - 4f).coerceAtLeast(40f)
    picture(2f, y, oh * 1.78f, oh, 2, 6f)
    ring(2f, y, oh * 1.78f, oh, 6f)
    var x = 2f + oh * 1.78f + 10f
    var i = 3
    while (x + 30f < cw + 30f) { picture(x, y + oh * 0.12f, 30f, oh * 0.76f, i++, 5f); x += 36f }
}

/** Shelves: the details above, then rows of wide cards, each row with its name. */
internal val sketchVodShelves = LayoutSketch(SketchPosters[5]) {
    title(2f, 2f, listOf(70f, 100f))
    val cwid = (cw - 5 * 4f) / 6f
    repeat(2) { r ->
        val y = 26f + r * 44f
        fill(0f, y, 30f, 3.5f, ink.copy(alpha = 0.55f), 2f)
        repeat(6) { c ->
            val x = c * (cwid + 4f)
            picture(x, y + 7f, cwid, 28f, r * 2 + c, 4f)
            if (r == 0 && c == 1) ring(x, y + 7f, cwid, 28f, 4f)
        }
    }
}

// --- Live TV --------------------------------------------------------------------------------------------

private fun SketchScope.channelRow(x: Float, y: Float, w: Float, i: Int, focused: Boolean) {
    if (focused) {
        fill(x, y, w, 14f, accent.copy(alpha = 0.22f), 5f)
        d.drawRoundRect(accent, Offset(x * u, y * u), Size(w * u, 14f * u), CornerRadius(5 * u, 5 * u), style = Stroke(1.4f * u))
    } else surface(x, y, w, 14f, 5f)
    picture(x + 3f, y + 2.5f, 9f, 9f, i, 2f)
    text(x + 16f, y + 3f, w * 0.38f, strong = true)
    text(x + 16f, y + 9.5f, w * 0.55f)
}

/** The list: the channels in a column, the programme on now large beside it, with how far it has gone. */
internal val sketchLiveList = LayoutSketch {
    repeat(6) { i -> channelRow(0f, i * 17f, 108f, i, i == 2) }
    picture(116f, 0f, cw - 116f, 62f, 2, 6f)
    title(116f, 70f, listOf(70f, 110f))
    fill(116f, 90f, 90f, 3f, accent, 1.5f)
}

/** The guide: channels down the side, programmes along the time, the line of now. */
internal val sketchLiveGuide = LayoutSketch {
    repeat(5) { i -> fill(28f + i * 48f, 0f, 40f, 3f, ink.copy(alpha = 0.45f), 1.5f) }
    val rows = listOf(listOf(60f, 40f, 70f, 50f), listOf(35f, 80f, 45f, 60f), listOf(70f, 55f, 40f, 55f), listOf(45f, 45f, 90f, 40f), listOf(55f, 75f, 50f, 40f), listOf(80f, 40f, 60f, 40f))
    rows.forEachIndexed { r, widths ->
        val y = 8f + r * 17.5f
        picture(0f, y, 24f, 14f, r, 4f)
        var x = 27f
        widths.forEachIndexed { c, w ->
            if (r == 2 && c == 1) {
                fill(x, y, w - 3f, 14f, accent.copy(alpha = 0.22f), 4f)
                d.drawRoundRect(accent, Offset(x * u, y * u), Size((w - 3f) * u, 14f * u), CornerRadius(4 * u, 4 * u), style = Stroke(1.4f * u))
            } else surface(x, y, w - 3f, 14f, 4f)
            x += w
        }
    }
    fill(118f, 4f, 1.4f, ch - 4f, accent, 0.7f)
}

/** Stage: the preview and its information above, the channels as a row of picture cards. */
internal val sketchLiveStage = LayoutSketch {
    picture(0f, 0f, 110f, 62f, 2, 6f)
    title(118f, 4f, listOf(70f, 120f, 100f))
    fill(118f, 30f, 80f, 3f, accent, 1.5f)
    val cwid = (cw - 3 * 5f) / 4f
    repeat(4) { i ->
        val x = i * (cwid + 5f)
        picture(x, 72f, cwid, ch - 74f, i + 1, 5f)
        if (i == 0) ring(x, 72f, cwid, ch - 74f)
    }
}

/** Separate: the categories, the channel list and the preview, side by side. */
internal val sketchLiveSeparate = LayoutSketch {
    repeat(6) { i -> if (i == 0) fill(0f, i * 13f, 44f, 9f, accent) else surface(0f, i * 13f, 44f, 9f) }
    repeat(6) { i -> channelRow(50f, i * 17f, 100f, i, i == 2) }
    picture(158f, 0f, cw - 158f, 50f, 2, 6f)
    title(158f, 58f, listOf(55f, 80f, 70f))
}

/** Cinematic: the programme's picture behind everything, the channels as picture cards. */
internal val sketchLiveCinematic = LayoutSketch(SketchPosters[3]) {
    title(2f, 6f, listOf(90f, 130f, 110f))
    val cwid = (cw - 3 * 5f) / 4f
    repeat(4) { i ->
        val x = i * (cwid + 5f)
        picture(x, 60f, cwid, ch - 62f, i + 1, 5f)
        if (i == 0) ring(x, 60f, cwid, ch - 62f)
    }
}
