package us.mikeandwan.photos.ui.components.loading

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

private const val SWEEP_DURATION_MILLIS = 1400
private const val SWEEP_WIDTH = 500f

/**
 * The sweep shared by every placeholder on a loading screen, so they all move together.
 *
 * The position is held as a [State] and only read by [shimmer] while drawing.  Reading it while
 * composing - which is what handing a finished brush to `background` does - recomposes the whole
 * skeleton, lazy grid and all, on every frame of the animation.  Read at draw time, a frame only
 * redraws.
 */
@Stable
class Shimmer internal constructor(
    internal val offset: State<Float>,
    internal val base: Color,
    internal val highlight: Color,
)

@Composable
fun rememberShimmer(): Shimmer {
    val transition = rememberInfiniteTransition(label = "shimmer")

    val offset = transition.animateFloat(
        initialValue = -SWEEP_WIDTH,
        targetValue = SWEEP_WIDTH * 2,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = SWEEP_DURATION_MILLIS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerOffset",
    )

    val base = MaterialTheme.colorScheme.surfaceVariant
    val highlight = MaterialTheme.colorScheme.inverseOnSurface

    return remember(offset, base, highlight) { Shimmer(offset, base, highlight) }
}

/**
 * Fills the element with a highlight sweeping across it, so a screen that is still fetching looks
 * like the content it is about to show rather than a spinner.
 */
fun Modifier.shimmer(shimmer: Shimmer): Modifier =
    drawBehind {
        val offset = shimmer.offset.value

        drawRect(
            Brush.linearGradient(
                colors = listOf(shimmer.base, shimmer.highlight, shimmer.base),
                start = Offset(offset, 0f),
                end = Offset(offset + SWEEP_WIDTH, 0f),
            ),
        )
    }
