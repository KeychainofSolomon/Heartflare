package dev.dimension.flare.ui.component.platform

import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import dev.dimension.flare.ui.component.TurningLotus
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import io.github.composefluent.FluentTheme
import io.github.composefluent.component.ProgressBar
import io.github.composefluent.component.ProgressRing

@Composable
internal actual fun PlatformLinearProgressIndicator(
    progress: () -> Float,
    modifier: Modifier,
    color: Color?,
) {
    ProgressBar(
        progress = progress.invoke(),
        modifier = modifier,
        color = color ?: FluentTheme.colors.fillAccent.default,
    )
}

@Composable
internal actual fun PlatformLinearProgressIndicator(
    modifier: Modifier,
    color: Color?,
) {
    ProgressBar(
        modifier = modifier,
        color = color ?: FluentTheme.colors.fillAccent.default,
    )
}

@Composable
internal actual fun PlatformCircularProgressIndicator(
    progress: () -> Float,
    modifier: Modifier,
    color: Color?,
) {
    ProgressRing(
        progress = progress.invoke(),
        modifier = modifier,
        color = color ?: FluentTheme.colors.fillAccent.default,
    )
}

@Composable
internal actual fun PlatformCircularProgressIndicator(
    modifier: Modifier,
    color: Color?,
) {
    // Heartflare: a slowly turning lotus instead of the Windows ring.
    TurningLotus(
        modifier = modifier.size(32.dp),
        color = color ?: FluentTheme.colors.text.text.primary,
    )
}
