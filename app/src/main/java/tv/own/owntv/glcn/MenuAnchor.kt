package tv.own.owntv.glcn

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

/**
 * glcn (new windows): a long-press menu opens next to the item it acts on — beside the channel or the poster with focus,
 * at its height — instead of at a fixed place on the screen. The focused item reports where it is ([reportFocusBounds],
 * from StageSurface); the menu reads it once as it opens ([rememberMenuAnchor]) and places itself with [anchoredMenu].
 */
object LastFocus {
    /** Bounds in the window of the item that last took focus. */
    @Volatile var rect: Rect = Rect.Zero
}

/** Keeps [LastFocus] up to date while this item holds focus — one item at a time, so it costs nothing. */
fun Modifier.reportFocusBounds(focused: Boolean): Modifier =
    if (focused) onGloballyPositioned { LastFocus.rect = it.boundsInWindow() } else this

/** The item the menu was opened over, read once as the menu opens; null with the previous look or nothing known. */
@Composable
fun rememberMenuAnchor(): Rect? = remember { LastFocus.rect.takeIf { WindowLook.isNew && it != Rect.Zero && it.width > 0f } }

/**
 * Places the menu beside [anchor]: to its right when it fits, else to its left, else at [fallbackX]; its top level with the
 * item's, moved up as far as needed to stay on the screen. Fills the parent (a full-screen popup box) to do so.
 */
fun Modifier.anchoredMenu(anchor: Rect, gapPx: Float, marginPx: Float, fallbackX: Float): Modifier = layout { measurable, constraints ->
    val maxW = constraints.maxWidth
    val maxH = constraints.maxHeight
    val margin = marginPx.roundToInt()
    val placeable = measurable.measure(Constraints(0, maxW, 0, (maxH - 2 * margin).coerceAtLeast(0)))
    val w = placeable.width
    val h = placeable.height
    val right = (anchor.right + gapPx).roundToInt()
    val left = (anchor.left - gapPx).roundToInt() - w
    val x = when {
        right + w <= maxW - margin -> right
        left >= margin -> left
        else -> fallbackX.roundToInt().coerceIn(margin, (maxW - w - margin).coerceAtLeast(margin))
    }
    val y = anchor.top.roundToInt().coerceIn(margin, (maxH - h - margin).coerceAtLeast(margin))
    layout(maxW, maxH) { placeable.place(x, y) }
}
