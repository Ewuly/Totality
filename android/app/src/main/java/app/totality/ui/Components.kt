package app.totality.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun Wordmark(color: Color = Brand.Umbra, size: Int = 20) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        EclipseMark(Modifier.size((size * 1.1f).dp), color)
        Text(
            "totality",
            Modifier.padding(start = (size * 0.4f).dp),
            style = TextStyle(fontFamily = Fonts.Heading, fontSize = size.sp, letterSpacing = (-0.03 * size).sp, color = color),
        )
    }
}

/** Ending early takes a deliberate 3-second press: friction, not a wall. */
@Composable
fun HoldToEnd(onEnd: () -> Unit, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val currentOnEnd = rememberUpdatedState(onEnd)
    Box(
        modifier
            .clip(CircleShape)
            .border(1.dp, Brand.Penumbra, CircleShape)
            .drawBehind {
                // The press fills the pill from the left.
                drawRect(Brand.Penumbra, size = size.copy(width = size.width * progress.value))
            }
            .semantics(mergeDescendants = true) {
                contentDescription = "Hold for three seconds to end the session early"
                onLongClick { currentOnEnd.value(); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    val job = scope.launch {
                        progress.animateTo(1f, tween(3000, easing = LinearEasing))
                        currentOnEnd.value()
                    }
                    waitForUpOrCancellation()
                    if (progress.value < 1f) {
                        job.cancel()
                        scope.launch { progress.animateTo(0f, tween(200)) }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "Hold to end early",
            Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
            style = TextStyle(fontFamily = Fonts.Body, fontSize = 14.sp, color = if (progress.value > 0f) Brand.Corona else Brand.HalfLight),
        )
    }
}
