package tv.own.owntv.ui.stage

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.remember
import tv.own.owntv.core.theme.BackgroundStyle
import tv.own.owntv.ui.theme.GlassPositionElement
import tv.own.owntv.ui.theme.GlassPositionState
import tv.own.owntv.ui.theme.LocalBackground
import tv.own.owntv.ui.theme.LocalBlurredBackdrop
import tv.own.owntv.ui.theme.LocalGlass
import tv.own.owntv.ui.theme.drawBackdropSlice
import tv.own.owntv.ui.theme.LocalStagePalette
import tv.own.owntv.ui.theme.drawEllipticalGlow
import tv.own.owntv.ui.theme.gradientWash
import tv.own.owntv.ui.theme.mpx

/*
 * The CSS effects the Stage design uses, drawn the same way: `box-shadow` glows and outer rings,
 * the page background, and the glass panel.
 */

private fun roundRect(bounds: Rect, inflate: Float, radius: Float, dy: Float = 0f) = RoundRect(
    left = bounds.left - inflate, top = bounds.top - inflate + dy,
    right = bounds.right + inflate, bottom = bounds.bottom + inflate + dy,
    cornerRadius = CornerRadius((radius + inflate).coerceAtLeast(0f)),
)

private fun roundRectPath(rect: RoundRect) = Path().apply { addRoundRect(rect) }

/**
 * CSS `box-shadow: 0 <dy> <blur> <spread> <color>` outside this element's rounded box. Like the browser,
 * nothing is drawn under the element itself, so a translucent fill never shows the glow through it.
 *
 * A browser blurs with sigma = blur / 2; Android's shadow layer takes a radius that Skia turns into
 * sigma = 0.57735 × radius + 0.5, hence the conversion. Hardware shadow layers need API 28, which every
 * TV this app supports has. [bounds] is the box, when it is not the element itself.
 */
fun DrawScope.drawBoxShadow(
    color: Color,
    blur: Float,
    radius: Float,
    dy: Float = 0f,
    spread: Float = 0f,
    bounds: Rect = size.toRect(),
) {
    if (color.alpha <= 0f) return
    val shadowRadius = ((blur / 2f - 0.5f) / 0.57735f).coerceAtLeast(0.1f)
    // glcn: the blur is made once per look and kept as a picture cut in nine (ShadowAtlas); every frame after that
    // only copies it. A live shadow layer re-blurred, with a path clip, on every frame of every focus move — on the
    // weaker boxes the graphics chip spent most of each frame there.
    if (ShadowAtlas.draw(this, color, shadowRadius, radius, dy, spread, bounds)) return
    val box = roundRect(bounds, spread, radius, dy)
    clipPath(roundRectPath(roundRect(bounds, 0f, radius)), ClipOp.Difference) {
        drawIntoCanvas { canvas ->
            // The box itself must not show where spread or dy moves it past the element, so it is
            // painted at alpha 1/255. A non-opaque shadow colour keeps its own alpha (Paint docs),
            // and every Stage glow is non-opaque; a fully transparent paint could be skipped outright.
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color.copy(alpha = 1f / 255f).toArgb()
                setShadowLayer(shadowRadius, 0f, 0f, color.toArgb())
            }
            canvas.nativeCanvas.drawRoundRect(
                box.left, box.top, box.right, box.bottom, box.topLeftCornerRadius.x, box.topLeftCornerRadius.y, paint,
            )
        }
    }
}

/**
 * glcn: [drawBoxShadow]'s blur, made once in software for each look (colour, blur, corner, offset, spread) on a small
 * element and kept: the element's own box is cut out of it, as the clip did. To draw, it is cut in nine — the four
 * corners as they are, the edges stretched along, the middle (the element itself) left out — so one picture serves
 * every size. Elements too small for the corners fall back to the live shadow.
 */
private object ShadowAtlas {
    private class Entry(val image: androidx.compose.ui.graphics.ImageBitmap, val extent: Int, val core: Int)
    private data class Key(val color: Int, val shadow: Int, val corner: Int, val dy: Int, val spread: Int)

    private val cache = object : android.util.LruCache<Key, Entry>(MAX_BYTES) {
        override fun sizeOf(key: Key, value: Entry) = value.image.width * value.image.height * 4
    }

    fun draw(scope: DrawScope, color: Color, shadowRadius: Float, radius: Float, dy: Float, spread: Float, bounds: Rect): Boolean {
        // Made at full strength and drawn at the colour's own alpha: a glow fading in reuses one picture. The blur is
        // kept in steps of 2 px, so a growing glow makes a few pictures, not one per frame.
        val key = Key(color.copy(alpha = 1f).toArgb(), (kotlin.math.round(shadowRadius / 2f) * 2f).toInt(), kotlin.math.round(radius).toInt(), kotlin.math.round(dy).toInt(), kotlin.math.round(spread).toInt())
        val entry = cache.get(key) ?: build(key)?.also { cache.put(key, it) } ?: return false
        val e = entry.extent
        val k = entry.core
        val w = kotlin.math.round(bounds.width).toInt()
        val h = kotlin.math.round(bounds.height).toInt()
        if (w < 2 * k + 1 || h < 2 * k + 1) return false
        val img = entry.image
        val side = e + k
        val left = kotlin.math.round(bounds.left).toInt() - e
        val top = kotlin.math.round(bounds.top).toInt() - e
        val midW = w - 2 * k
        val midH = h - 2 * k
        val src = img.width - side
        fun piece(sx: Int, sy: Int, sw: Int, sh: Int, dx: Int, dyy: Int, dw: Int, dh: Int) {
            if (dw <= 0 || dh <= 0) return
            scope.drawImage(
                img, srcOffset = androidx.compose.ui.unit.IntOffset(sx, sy), srcSize = androidx.compose.ui.unit.IntSize(sw, sh),
                dstOffset = androidx.compose.ui.unit.IntOffset(dx, dyy), dstSize = androidx.compose.ui.unit.IntSize(dw, dh),
                alpha = color.alpha,
                filterQuality = androidx.compose.ui.graphics.FilterQuality.Low,
            )
        }
        val rightX = left + side + midW
        val bottomY = top + side + midH
        piece(0, 0, side, side, left, top, side, side)
        piece(side, 0, 1, side, left + side, top, midW, side)
        piece(src, 0, side, side, rightX, top, side, side)
        piece(0, side, side, 1, left, top + side, side, midH)
        piece(src, side, side, 1, rightX, top + side, side, midH)
        piece(0, src, side, side, left, bottomY, side, side)
        piece(side, src, 1, side, left + side, bottomY, midW, side)
        piece(src, src, side, side, rightX, bottomY, side, side)
        return true
    }

    private fun build(key: Key): Entry? = runCatching {
        // Skia's blur reaches about three sigmas; sigma = 0.57735 × radius + 0.5.
        val sigma = 0.57735f * key.shadow + 0.5f
        val extent = kotlin.math.ceil(3f * sigma).toInt() + kotlin.math.abs(key.spread) + kotlin.math.abs(key.dy) + 2
        val core = key.corner + kotlin.math.abs(key.spread) + kotlin.math.abs(key.dy) + 2
        val inner = 2 * core + 1
        val size = inner + 2 * extent
        if (size > MAX_SIDE) return null
        val bmp = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        val el = Rect(extent.toFloat(), extent.toFloat(), (extent + inner).toFloat(), (extent + inner).toFloat())
        val box = roundRect(el, key.spread.toFloat(), key.corner.toFloat(), key.dy.toFloat())
        val c = Color(key.color)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            this.color = c.copy(alpha = 1f / 255f).toArgb()
            setShadowLayer(key.shadow.toFloat().coerceAtLeast(0.1f), 0f, 0f, key.color)
        }
        canvas.drawRoundRect(box.left, box.top, box.right, box.bottom, box.topLeftCornerRadius.x, box.topLeftCornerRadius.y, paint)
        val clear = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
        }
        val r = key.corner.toFloat().coerceAtLeast(0f)
        canvas.drawRoundRect(el.left, el.top, el.right, el.bottom, r, r, clear)
        Entry(bmp.asImageBitmap().also { it.prepareToDraw() }, extent, core)
    }.getOrNull()

    private const val MAX_BYTES = 24 * 1024 * 1024
    private const val MAX_SIDE = 1400
}

/** CSS `box-shadow: 0 0 0 <width> <color>`: a solid ring just outside the element, starting at [inset] out. */
fun DrawScope.drawOuterRing(color: Color, width: Float, radius: Float, inset: Float = 0f) {
    val half = width / 2f
    val r = roundRect(size.toRect(), inset + half, radius)
    drawRoundRect(
        color = color,
        topLeft = Offset(r.left, r.top),
        size = Size(r.width, r.height),
        cornerRadius = r.topLeftCornerRadius,
        style = Stroke(width),
    )
}

/** CSS `box-shadow: inset 0 0 0 <width> <color>`: a ring inside the element's edge. */
fun DrawScope.drawInnerRing(color: Color, width: Float, radius: Float) {
    val half = width / 2f
    val r = roundRect(size.toRect(), -half, radius)
    drawRoundRect(
        color = color,
        topLeft = Offset(r.left, r.top),
        size = Size(r.width, r.height),
        cornerRadius = r.topLeftCornerRadius,
        style = Stroke(width),
    )
}

/**
 * The page behind a Stage screen (`.mine .bg`), following Glass & background:
 * - Stage colours: three soft lights over a dark 160° wash (the accent light is the switchable one);
 * - Plain: #070B0A, with Accent light a faint 7% accent light (today's Glass-off page);
 * - Picture: nothing here — MainActivity draws the picture under the whole app — except the Accent
 *   light, drawn over the picture (`wp-soft`).
 * Each light is a cached texture (see GradientTextures), never a brush. The 160° wash runs between
 * three near-black stops that differ by at most 5 per channel, so it is drawn as a vertical fade.
 */
@Composable
fun Modifier.stageBackground(accent: Color): Modifier {
    val bg = LocalBackground.current
    // `.mine.light .bg`: the same lights over paper (#F8FAF9 → #F1F5F3 → #EEF1F6); Plain is #F4F7F5.
    val isLight = LocalStagePalette.current.isLight
    return when {
        bg.showsPicture -> if (bg.accentLight) drawBehindLights { w, h ->
            light(accent, 0.22f, Offset(w * 0.08f, h * 0.04f), 900.mpx.toPx(), 620.mpx.toPx(), 0.62f)
        } else this
        bg.style == BackgroundStyle.PLAIN -> this
            .drawBehind { drawRect(if (isLight) Color(0xFFF4F7F5) else Color(0xFF070B0A)) }
            .then(if (bg.accentLight) Modifier.drawBehindLights { _, _ ->
                light(accent, if (isLight) 0.06f else 0.07f, Offset.Zero, 1200.mpx.toPx(), 700.mpx.toPx(), 0.60f)
            } else Modifier)
        isLight -> this
            .gradientWash(true, 0f to Color(0xFFF8FAF9), 0.55f to Color(0xFFF1F5F3), 1f to Color(0xFFEEF1F6))
            .drawBehindLights { w, h ->
                light(Color(255, 160, 120), 0.10f, Offset(w * 0.70f, h * 0.18f), 700.mpx.toPx(), 500.mpx.toPx(), 0.60f)
                light(Color(96, 120, 255), 0.10f, Offset(w, h), 1100.mpx.toPx(), 760.mpx.toPx(), 0.60f)
                if (bg.accentLight) light(accent, 0.15f, Offset(w * 0.08f, h * 0.04f), 900.mpx.toPx(), 620.mpx.toPx(), 0.62f)
            }
        else -> this
            .gradientWash(true, 0f to Color(0xFF0B1216), 0.55f to Color(0xFF06090B), 1f to Color(0xFF070A10))
            .drawBehindLights { w, h ->
                light(Color(255, 160, 120), 0.07f, Offset(w * 0.70f, h * 0.18f), 700.mpx.toPx(), 500.mpx.toPx(), 0.60f)
                light(Color(96, 120, 255), 0.16f, Offset(w, h), 1100.mpx.toPx(), 760.mpx.toPx(), 0.60f)
                if (bg.accentLight) light(accent, 0.20f, Offset(w * 0.08f, h * 0.04f), 900.mpx.toPx(), 620.mpx.toPx(), 0.62f)
            }
    }
}

private fun Modifier.drawBehindLights(lights: DrawScope.(Float, Float) -> Unit) = drawWithCache {
    onDrawBehind { lights(size.width, size.height) }
}

private fun DrawScope.light(color: Color, alpha: Float, center: Offset, rx: Float, ry: Float, end: Float) =
    drawEllipticalGlow(
        colors = listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)),
        positions = listOf(0f, end),
        center = center,
        radiusX = rx,
        radiusY = ry,
    )

/**
 * The Stage glass panel (`.mine .glass`), for chrome only: rail, sheets, menus, pills, cards.
 *
 * Glass on: the #121A1E tint at the user's Glass opacity (56% by default), a 1 px top highlight
 * (white 10%), a 1 px rim (white 7%) and the drop shadow `0 24 60` black 45%. Over a picture the panel
 * first draws the matching slice of the blurred picture — a `backdrop-filter`, without a live
 * blur pass (the G10 cannot afford one): the picture is blurred once when it is chosen.
 * Glass off: solid #121A1C, rim white 5%, shadow black 50%.
 *
 * [overContent] chrome — the rail, menus and popups, which float over text — keeps at least 80% so the
 * words behind it are never readable through it; above that the user's opacity applies.
 */
@Composable
fun Modifier.stageGlass(radius: Dp, overContent: Boolean = false, share: Float = 1f): Modifier {
    val config = LocalGlass.current
    val on = config.enabled
    // Over content (sheets, the rail, menus) the opacity is scaled into 55-100% rather than floored at 80%:
    // the floor made every setting below 80% look the same; the scale keeps text
    // readable and still answers each step (50% -> 78%).
    val palette = LocalStagePalette.current
    // Light glass is white 74% at the 56% default, so the flat opacity is lifted (0.3 + 0.8 x).
    val flat = if (palette.isLight) (0.3f + 0.8f * config.alpha).coerceIn(0f, 1f) else config.alpha
    // glcn: over content the scale starts higher (80-100%, 90% at the default): at 78% a menu over a row of
    // cards still showed the words behind it.
    // glcn (new windows): on the light page (Alba) a sheet or menu over content is white and all but solid — the cards
    // behind showed through as grey smudges.
    val lightSheet = palette.isLight && overContent && tv.own.owntv.glcn.WindowLook.isNew
    val fill0 = if (on) palette.glassTint.copy(alpha = if (lightSheet) 0.96f else if (overContent) 0.80f + 0.20f * config.alpha.coerceIn(0f, 1f) else flat) else palette.glassOff
    // glcn: [share] < 1 — a panel over the picture (the player's sheets) lets the video show through: a share of the
    // fill, no frosted slice behind it, a lighter shadow.
    // glcn: glass off means solid everywhere — the player's panels too, whatever "Panels over the video" says.
    val cut = if (on) share else 1f
    val fill = if (cut < 1f) fill0.copy(alpha = fill0.alpha * cut) else fill0
    // `.mine.light .glass`: highlight white 90%, rim ink 7% (8% glass off), shadow rgb(20,40,32) 16% (14% off, 0 20 50).
    val shadow = (if (palette.isLight) Color(20, 40, 32).copy(alpha = if (on) 0.16f else 0.14f) else Color.Black.copy(alpha = if (on) 0.45f else 0.5f))
        .let { if (cut < 1f) it.copy(alpha = it.alpha * cut * 0.6f) else it }
    val shadowBlur = if (palette.isLight && !on) 50 else 60
    val shadowDy = if (palette.isLight && !on) 20 else 24
    val highlight = Color.White.copy(alpha = if (palette.isLight) 0.9f else 0.10f)
    val rim = palette.ink.copy(alpha = if (palette.isLight) (if (on) 0.07f else 0.08f) else (if (on) 0.07f else 0.05f))
    // glcn: chrome over content does not frost the background picture: it sits over the page's words and
    // cards, not over the picture, and the picture's tint (a light photo turned menus grey-teal) made it hard to read.
    val blurred = if (on && share >= 1f && !overContent && LocalBackground.current.showsPicture) LocalBlurredBackdrop.current else null
    val frost = blurred?.frostFor(0.9f)
    val position = if (frost != null) remember { GlassPositionState() } else null
    return (if (position != null) this.then(GlassPositionElement(position)) else this).drawWithCache {
        val r = radius.toPx()
        val px = 1.mpx.toPx()
        val shape = roundRectPath(roundRect(size.toRect(), 0f, r))
        val shifted = roundRectPath(roundRect(size.toRect(), 0f, r, dy = px))
        onDrawBehind {
            drawBoxShadow(shadow, shadowBlur.mpx.toPx(), r, dy = shadowDy.mpx.toPx())
            if (blurred != null && frost != null && position != null) {
                clipPath(shape) { drawBackdropSlice(blurred, frost, position.bounds) }
            }
            drawPath(shape, fill)
            if (on) {
                // inset 0 1px 0: the sliver of the box its own copy, moved 1 px down, does not cover.
                clipPath(shape) {
                    clipPath(shifted, ClipOp.Difference) { drawRect(highlight) }
                }
            }
            drawInnerRing(rim, px, r)
            // glcn: iOS 27's glass — a darker edge along the foot gives the pane its depth against what is behind it.
            if (on) {
                val edge = GLASS_FOOT * px
                drawRoundRect(
                    Brush.verticalGradient(0.6f to Color.Transparent, 1f to Color.Black.copy(alpha = if (palette.isLight) 0.10f else 0.34f)),
                    topLeft = Offset(edge / 2f, edge / 2f),
                    size = Size(size.width - edge, size.height - edge),
                    cornerRadius = CornerRadius((r - edge / 2f).coerceAtLeast(0f)),
                    style = Stroke(edge),
                )
            }
        }
    }
}

private const val GLASS_FOOT = 2f


/**
 * The left wash a backdrop photo fades into the page with, at the dark theme's [darkStops] (position to
 * alpha). Light fades into the paper sooner (`.mine.light .fadeimg`: 0 → 25% at 30% → 100% at 62%), so a
 * dark title never sits on the middle of a photo.
 */
@Composable
fun Modifier.backdropLeftWash(vararg darkStops: Pair<Float, Float>): Modifier {
    val palette = LocalStagePalette.current
    val stops = if (palette.isLight) arrayOf(0f to 1f, 0.30f to 0.75f, 0.62f to 0f, 1f to 0f) else darkStops
    return gradientWash(false, *stops.map { (x, alpha) -> x to palette.wash.copy(alpha = alpha) }.toTypedArray())
}
