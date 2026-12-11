package app.totality.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

// The Totality mark, same geometry as the logo, the website and the Mac app:
// 100-unit grid, corona ring 50→38, moon r=28. The ring ends at 12 o'clock and
// reaches back `fraction` of a turn; the gap right after 12 is the time left.
// At 5/6 it is exactly the logo.

const val LOGO_FRACTION = 5f / 6f

/** Draws the ring as a thick arc: centre line at r=44, width 12. */
private fun DrawScope.corona(fraction: Float, color: Color, glow: Boolean = false) {
    if (fraction <= 0f) return
    val unit = size.minDimension / 100f
    val r = 44f * unit
    val topLeft = Offset(center.x - r, center.y - r)
    val arcSize = Size(r * 2, r * 2)
    val sweep = 360f * fraction.coerceAtMost(1f)
    val start = -90f - sweep // ends at 12 o'clock, reaches back counter-clockwise
    if (glow) {
        // Soft halo: wider, fainter strokes underneath.
        listOf(26f to 0.08f, 18f to 0.16f).forEach { (w, a) ->
            drawArc(color.copy(alpha = a), start, sweep, false, topLeft, arcSize, style = Stroke(w * unit))
        }
    }
    drawArc(color, start, sweep, false, topLeft, arcSize, style = Stroke(12f * unit))
}

/** The logo mark in one colour. */
@Composable
fun EclipseMark(modifier: Modifier = Modifier, color: Color = Brand.Umbra, fraction: Float = LOGO_FRACTION) {
    Canvas(modifier.aspectRatio(1f)) {
        corona(fraction, color)
        drawCircle(color, radius = 28f * size.minDimension / 100f)
    }
}

/**
 * The session view: a black moon in a black sky, only visible through its
 * corona, which fills and glows as time passes.
 */
@Composable
fun LiveEclipse(fraction: Float, modifier: Modifier = Modifier) {
    val animated by animateFloatAsState(fraction, tween(1000, easing = LinearEasing), label = "corona")
    Canvas(modifier.aspectRatio(1f)) {
        corona(1f, Brand.Penumbra)
        corona(animated, Brand.Corona, glow = true)
    }
}
