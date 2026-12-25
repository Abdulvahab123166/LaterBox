package com.abdulvahab.laterbox.data.model

data class VideoItem(
    val id: String,
    val title: String,
    val channel: String = "",
    val durationSeconds: Long = 0L,
    val thumbnailUrl: String = "",
    val webpageUrl: String = "https://www.youtube.com/watch?v=$id",
    val isLocalOnly: Boolean = false
) {
    val formattedDuration: String
        get() = formatDurationSeconds(durationSeconds)

    val resolvedThumbnailUrl: String
        get() = thumbnailUrl.ifBlank {
            if (id.isNotBlank() && !id.startsWith("url_")) {
                "https://i.ytimg.com/vi/$id/hqdefault.jpg"
            } else ""
        }
}

data class PlaylistSummary(
    val id: String,
    val title: String,
    val url: String,
    val itemCount: Int = 0
)

data class FormatOption(
    val id: String,
    val label: String,
    val subLabel: String,
    val height: Int,
    val isAudioOnly: Boolean = false,
    val isSplitStream: Boolean = false,
    val ext: String = "mp4",
    val formatSelector: String,
    val videoFormatId: String? = null,
    val audioFormatId: String? = null,
    val approxSizeBytes: Long = 0L
) {
    val formattedSize: String
        get() = if (approxSizeBytes > 0L) formatFileSize(approxSizeBytes) else ""
}

data class PlayableStream(
    val id: String,
    val label: String,
    val height: Int,
    val videoUrl: String,
    val audioUrl: String? = null,
    val isHls: Boolean = false,
    val headers: Map<String, String> = emptyMap(),
    val approxBitrateKbps: Int = 0
)

data class ResolvedPlayback(
    val title: String,
    val channel: String,
    val durationSeconds: Long,
    val streams: List<PlayableStream>,
    val defaultIndex: Int = 0
)

enum class DownloadStatus {
    QUEUED,
    PREPARING,
    DOWNLOADING_VIDEO,
    DOWNLOADING_AUDIO,
    MERGING,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class DownloadTask(
    val taskId: String,
    val videoId: String,
    val title: String,
    val channel: String = "",
    val thumbnailUrl: String = "",
    val webpageUrl: String,
    val qualityLabel: String,
    val ext: String,
    val isAudioOnly: Boolean,
    val formatSelector: String,
    val videoFormatId: String? = null,
    val audioFormatId: String? = null,
    val isSplitStream: Boolean = false,
    val progress: Float = 0f,
    val etaSeconds: Long = -1L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val statusDetail: String = "Waiting…",
    val savedUri: String = "",
    val savedPath: String = "",
    val fileSizeBytes: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis()
)

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark (OLED)"),
    LIGHT("Light")
}

enum class DefaultQuality(val label: String, val targetHeight: Int, val isAudioOnly: Boolean = false) {
    BEST("Best MP4", 2160),
    Q1080("1080p HD", 1080),
    Q720("720p HD", 720),
    Q480("480p", 480),
    Q360("360p", 360),
    AUDIO_M4A("Audio (M4A)", 0, isAudioOnly = true)
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val defaultQuality: DefaultQuality = DefaultQuality.Q720,
    val ytdlpVersion: String = "Bundled",
    val accountHint: String = "",
    val lastSyncMillis: Long = 0L
)

fun formatDurationSeconds(seconds: Long): String {
    if (seconds <= 0L) return ""
    val hrs = seconds / 3600
    val mins = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hrs > 0) {
        String.format("%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format("%d:%02d", mins, secs)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format("%.2f GB", gb)
        mb >= 1.0 -> String.format("%.1f MB", mb)
        kb >= 1.0 -> String.format("%.0f KB", kb)
        else -> "$bytes B"
    }
}

fun sanitizeFileName(raw: String, maxLen: Int = 80): String {
    val cleaned = raw
        .replace(Regex("[\\\\/:*?\"<>|\\r\\n\\t]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .trim('.')
    return cleaned.take(maxLen).ifBlank { "laterbox_media" }
}
