package dev.dimension.flare.ui.component.status

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import dev.dimension.flare.ui.model.UiMedia
import dev.dimension.flare.ui.model.UiTimelineV2

public enum class TimelineMediaMenuAction {
    Download,
    DownloadAll,
    ShareImage,
    CopyLink,
}

public fun interface TimelineMediaActionHandler {
    public fun handle(
        post: UiTimelineV2.Post,
        media: UiMedia,
        action: TimelineMediaMenuAction,
    )
}

public data class TimelineMediaActionConfig(
    public val showShareImage: Boolean,
    public val handler: TimelineMediaActionHandler,
    public val canSaveUgoira: Boolean = false,
    public val quickSave: TimelineMediaQuickSave? = null,
)

/**
 * Heartflare: a one-click save shown as a heart on top of a hovered image.
 * Null on platforms that do not offer it.
 */
public interface TimelineMediaQuickSave {
    public val label: String

    public fun supports(media: UiMedia): Boolean

    public fun isSaved(
        post: UiTimelineV2.Post,
        media: UiMedia,
    ): Boolean

    public fun save(
        post: UiTimelineV2.Post,
        media: UiMedia,
    )
}

public val LocalTimelineMediaActionConfig: ProvidableCompositionLocal<TimelineMediaActionConfig?> =
    staticCompositionLocalOf {
        null
    }
