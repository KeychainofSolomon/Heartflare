package dev.dimension.flare.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import dev.dimension.flare.ui.theme.PlatformContentColor

/**
 * Heartflare: a lotus seen from above, drawn as plain line work.
 * Eight outer petals, eight inner petals set between them, and the seed pod in the middle.
 */
@Composable
public fun LotusRosette(
    modifier: Modifier = Modifier,
    color: Color = PlatformContentColor.current,
    rotation: Float = 0f,
) {
    Canvas(modifier) {
        val radius = size.minDimension / 2f
        val line =
            Stroke(
                width = (radius / 20f).coerceAtLeast(1f),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )

        fun petal(
            inner: Float,
            outer: Float,
            width: Float,
        ): Path =
            Path().apply {
                val middle = center.y - (inner + outer) / 2f
                moveTo(center.x, center.y - inner)
                quadraticTo(center.x - width, middle, center.x, center.y - outer)
                quadraticTo(center.x + width, middle, center.x, center.y - inner)
                close()
            }
        val outerPetal = petal(radius * 0.30f, radius * 0.96f, radius * 0.44f)
        val innerPetal = petal(radius * 0.17f, radius * 0.64f, radius * 0.32f)
        rotate(rotation) {
            repeat(8) { index ->
                rotate(index * 45f + 22.5f) {
                    drawPath(outerPetal, color, style = line)
                }
            }
            repeat(8) { index ->
                rotate(index * 45f) {
                    drawPath(innerPetal, color, style = line)
                }
            }
            drawCircle(color, radius = radius * 0.13f, style = line)
        }
    }
}

/** The lotus, turning slowly: Heartflare's "busy" sign. */
@Composable
public fun TurningLotus(
    modifier: Modifier = Modifier,
    color: Color = PlatformContentColor.current,
) {
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var start = 0L
        while (true) {
            withFrameNanos { now ->
                if (start == 0L) start = now
                angle = ((now - start) / 1_000_000_000f * 40f) % 360f
            }
        }
    }
    LotusRosette(modifier = modifier, color = color, rotation = angle)
}
