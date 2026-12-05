package dev.dimension.flare.common

import androidx.compose.runtime.mutableStateMapOf
import dev.dimension.flare.ui.component.status.TimelineMediaQuickSave
import dev.dimension.flare.ui.model.UiMedia
import dev.dimension.flare.ui.model.UiTimelineV2
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Heartflare: saves a post's picture straight into the Heartscape library.
 *
 * Heartscape keeps its pictures in a normal folder (Pictures/Heartscape); things saved from
 * outside wait in its "Saved" folder. The picture's details (who posted it, the post's
 * hashtags, a link back) are dropped into ".flare-inbox" for Heartscape to pick up.
 */
internal class HeartscapeQuickSave(
    private val scope: CoroutineScope,
    private val downloadManager: DesktopDownloadManager,
    private val library: File,
) : TimelineMediaQuickSave {
    override val label: String = "Save to Heartscape"

    // file name without extension -> true once saved, false while it is downloading
    private val saved = mutableStateMapOf<String, Boolean>()

    init {
        scope.launch {
            val found = withContext(Dispatchers.IO) { existingStems(library) }
            found.forEach { if (it !in saved) saved[it] = true }
        }
    }

    override fun supports(media: UiMedia): Boolean = media is UiMedia.Image || media is UiMedia.Gif || media is UiMedia.Video

    override fun isSaved(
        post: UiTimelineV2.Post,
        media: UiMedia,
    ): Boolean = saved[stemOf(post, media)] == true

    override fun save(
        post: UiTimelineV2.Post,
        media: UiMedia,
    ) {
        val stem = stemOf(post, media)
        if (saved.containsKey(stem)) return
        saved[stem] = false
        scope.launch {
            val ok = runCatching { store(post, media, stem) }.getOrDefault(false)
            if (ok) saved[stem] = true else saved.remove(stem)
        }
    }

    private suspend fun store(
        post: UiTimelineV2.Post,
        media: UiMedia,
        stem: String,
    ): Boolean {
        val savedDir = File(library, SAVED_FOLDER)
        val guess = guessExtension(media)
        val first = File(savedDir, "$stem.$guess")
        if (!downloadManager.download(media = media, targetFile = first, overwrite = true)) return false
        withContext(Dispatchers.IO) {
            // Trust the file's first bytes over its web address (Mastodon "GIFs" are really mp4 videos).
            val real = sniffExtension(first)
            if (real != null && real != guess) {
                Files.move(first.toPath(), File(savedDir, "$stem.$real").toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            runCatching { writeDetails(post, stem) }
        }
        return true
    }

    private fun writeDetails(
        post: UiTimelineV2.Post,
        stem: String,
    ) {
        val handle =
            post.user
                ?.handle
                ?.canonical
                ?.trim()
                ?.trimStart('@')
                .orEmpty()
        val hashtags =
            HASHTAG
                .findAll(post.content.original.innerText)
                .map { it.groupValues[1].lowercase() }
                .distinct()
                .take(100)
                .toList()
        val id = post.statusKey.id
        val link =
            if (handle.isNotEmpty() && id.isNotEmpty() && id.all { it in '0'..'9' }) {
                "https://${post.statusKey.host}/@$handle/$id"
            } else {
                ""
            }
        val artist = listOfNotNull(handle.takeIf { it.isNotEmpty() })
        val json =
            buildString {
                append("{\"key\":").append(quote(stem))
                append(",\"tags\":").append(array(artist + hashtags))
                append(",\"groups\":[")
                append(
                    listOf("Artist" to artist, "General" to hashtags)
                        .filter { it.second.isNotEmpty() }
                        .joinToString(",") { "[" + quote(it.first) + "," + array(it.second) + "]" },
                )
                append("],\"rating\":\"\"")
                append(",\"author\":").append(quote(handle))
                append(",\"source\":").append(quote(link))
                append(",\"site\":").append(quote(post.statusKey.host))
                append("}")
            }
        val inbox = File(library, INBOX_FOLDER).apply { mkdirs() }
        val part = File(inbox, "$stem.json.part")
        part.writeText(json, Charsets.UTF_8)
        Files.move(part.toPath(), File(inbox, "$stem.json").toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

    private fun stemOf(
        post: UiTimelineV2.Post,
        media: UiMedia,
    ): String {
        val index = post.images.indexOf(media).coerceAtLeast(0) + 1
        val site = clean(post.statusKey.host).ifEmpty { "post" }
        val id =
            clean(
                post.statusKey.id
                    .trimEnd('/')
                    .substringAfterLast('/'),
            ).takeLast(40)
                .trim('-', '.')
                .ifEmpty {
                    media.url
                        .hashCode()
                        .toUInt()
                        .toString(16)
                }
        return "${site}_${id}_$index"
    }

    internal companion object {
        private const val SAVED_FOLDER = "Saved"
        private const val INBOX_FOLDER = ".flare-inbox"
        private val HASHTAG = Regex("#([\\p{L}\\p{N}_]+)")
        private val UNSAFE = Regex("[^A-Za-z0-9.-]+")
        private val COPY_SUFFIX = Regex(" \\(\\d+\\)$")
        private val SIMPLE_EXTENSION = Regex("[a-z0-9]{2,5}")

        /** The Heartscape library folder, or null when Heartscape has never been set up on this computer. */
        fun findLibrary(): File? {
            val chosen = System.getenv("HEARTSCAPE_DIR")?.takeIf { it.isNotBlank() }
            val home = File(System.getProperty("user.home"))
            val pictures = File(home, "Pictures")
            val dir = if (chosen != null) File(chosen) else File(if (pictures.isDirectory) pictures else home, "Heartscape")
            return dir.takeIf { it.isDirectory }
        }

        private fun clean(text: String): String = UNSAFE.replace(text, "-").trim('-', '.')

        private fun existingStems(library: File): Set<String> {
            val stems = HashSet<String>()

            fun add(file: File) {
                stems += COPY_SUFFIX.replace(file.name.substringBeforeLast('.'), "")
            }
            library.listFiles()?.forEach { entry ->
                if (entry.isFile) {
                    add(entry)
                } else if (entry.isDirectory && !entry.name.startsWith(".")) {
                    entry.listFiles()?.forEach { if (it.isFile) add(it) }
                }
            }
            return stems
        }

        private fun guessExtension(media: UiMedia): String {
            val fromAddress =
                runCatching { MediaFileNamePolicy.rawMediaFileName(media) }
                    .getOrDefault("")
                    .substringAfterLast('.', "")
                    .lowercase()
            return when {
                SIMPLE_EXTENSION.matches(fromAddress) -> fromAddress
                media is UiMedia.Video -> "mp4"
                media is UiMedia.Gif -> "gif"
                else -> "jpg"
            }
        }

        private fun sniffExtension(file: File): String? {
            val head = ByteArray(16)
            val count = file.inputStream().use { it.read(head) }
            if (count < 12) return null

            fun text(
                from: Int,
                length: Int,
            ) = String(head, from, length, Charsets.ISO_8859_1)
            return when {
                head[0] == 0xFF.toByte() && head[1] == 0xD8.toByte() && head[2] == 0xFF.toByte() -> "jpg"
                head[0] == 0x89.toByte() && text(1, 3) == "PNG" -> "png"
                text(0, 4) == "GIF8" -> "gif"
                text(0, 4) == "RIFF" && text(8, 4) == "WEBP" -> "webp"
                text(4, 4) == "ftyp" ->
                    when (text(8, 4)) {
                        "avif", "avis" -> "avif"
                        "qt  " -> "mov"
                        else -> "mp4"
                    }
                head[0] == 0x1A.toByte() && head[1] == 0x45.toByte() && head[2] == 0xDF.toByte() && head[3] == 0xA3.toByte() -> "webm"
                else -> null
            }
        }

        private fun array(items: List<String>): String = items.joinToString(",", "[", "]") { quote(it) }

        private fun quote(text: String): String =
            buildString {
                append('"')
                for (c in text) {
                    when {
                        c == '"' -> append("\\\"")
                        c == '\\' -> append("\\\\")
                        c < ' ' -> append("\\u").append(c.code.toString(16).padStart(4, '0'))
                        else -> append(c)
                    }
                }
                append('"')
            }
    }
}
