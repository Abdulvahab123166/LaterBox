package com.abdulvahab.laterbox.data.engine

import android.content.Context
import com.abdulvahab.laterbox.data.local.CookieStore
import com.abdulvahab.laterbox.data.model.FormatOption
import com.abdulvahab.laterbox.data.model.PlaylistSummary
import com.abdulvahab.laterbox.data.model.VideoItem
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Wrapper around youtubedl-android (yt-dlp) that handles:
 * - Lazy one-time initialization & self-updating
 * - Authenticated Watch Later (WL) and custom playlist fetching via private cookies.txt
 * - Format discovery for crisp multi-resolution downloads (360p to 4K + Audio M4A)
 * - Direct stream URL resolution for ad-free Media3 ExoPlayer playback
 */
object YtDlpEngine {
    const val WATCH_LATER_URL = "https://www.youtube.com/playlist?list=WL"
    const val PLAYLISTS_FEED_URL = "https://www.youtube.com/feed/playlists"

    private val initMutex = Mutex()
    @Volatile
    private var initialized = false

    suspend fun ensureInitialized(context: Context): Result<Unit> = withContext(Dispatchers.IO) {
        if (initialized) return@withContext Result.success(Unit)
        initMutex.withLock {
            if (initialized) return@withContext Result.success(Unit)
            runCatching {
                YoutubeDL.getInstance().init(context.applicationContext)
                initialized = true
            }
        }
    }

    suspend fun getVersion(context: Context): String = withContext(Dispatchers.IO) {
        ensureInitialized(context)
        runCatching { YoutubeDL.getInstance().version(context.applicationContext) }
            .getOrNull()
            .orEmpty()
            .ifBlank { "Bundled" }
    }

    suspend fun updateEngine(context: Context): Result<String> = withContext(Dispatchers.IO) {
        ensureInitialized(context).getOrElse { return@withContext Result.failure(it) }
        runCatching {
            val status = YoutubeDL.getInstance().updateYoutubeDL(
                context.applicationContext,
                YoutubeDL.UpdateChannel.NIGHTLY
            )
            val newVer = YoutubeDL.getInstance().version(context.applicationContext).orEmpty()
            when (status) {
                YoutubeDL.UpdateStatus.DONE -> "Updated to ${newVer.ifBlank { "latest nightly" }}"
                YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "Already up to date (${newVer.ifBlank { "latest" }})"
                else -> "Engine ready (${newVer.ifBlank { "bundled" }})"
            }
        }
    }

    /**
     * Fetches Watch Later items (or any YouTube playlist URL) using --flat-playlist for speed.
     */
    suspend fun fetchPlaylistVideos(
        context: Context,
        playlistUrl: String = WATCH_LATER_URL,
        maxItems: Int = 100
    ): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        ensureInitialized(context).getOrElse { return@withContext Result.failure(it) }
        runCatching {
            val request = YoutubeDLRequest(playlistUrl).apply {
                addOption("--flat-playlist")
                addOption("--dump-single-json")
                addOption("--no-warnings")
                addOption("--ignore-errors")
                addOption("--playlist-end", maxItems.toString())
                addCookiesIfPresent(context, this)
            }
            val response = YoutubeDL.getInstance().execute(request, null, null)
            val jsonText = response.out.trim()
            if (jsonText.isBlank()) {
                error("YouTube returned no items. Sign in again if this is Watch Later.")
            }
            parsePlaylistJson(jsonText)
        }
    }

    /**
     * Fetches playlists visible on the signed-in user's YouTube Playlists feed.
     */
    suspend fun fetchUserPlaylists(context: Context): Result<List<PlaylistSummary>> =
        withContext(Dispatchers.IO) {
            ensureInitialized(context).getOrElse { return@withContext Result.failure(it) }
            runCatching {
                val request = YoutubeDLRequest(PLAYLISTS_FEED_URL).apply {
                    addOption("--flat-playlist")
                    addOption("--dump-single-json")
                    addOption("--no-warnings")
                    addOption("--ignore-errors")
                    addOption("--playlist-end", "40")
                    addCookiesIfPresent(context, this)
                }
                val response = YoutubeDL.getInstance().execute(request, null, null)
                parsePlaylistsFeedJson(response.out.trim())
            }
        }

    /**
     * Fetches metadata for a single video or playlist URL pasted/shared by the user.
     */
    suspend fun fetchSingleVideoMeta(context: Context, url: String): Result<VideoItem> =
        withContext(Dispatchers.IO) {
            ensureInitialized(context).getOrElse { return@withContext Result.failure(it) }
            runCatching {
                val request = YoutubeDLRequest(url).apply {
                    addOption("--dump-single-json")
                    addOption("--no-playlist")
                    addOption("--no-warnings")
                    addCookiesIfPresent(context, this)
                }
                val response = YoutubeDL.getInstance().execute(request, null, null)
                parseVideoJsonToItem(JSONObject(response.out.trim()))
            }
        }

    /**
     * Discovers available resolutions and audio options for a video, pairing H.264 MP4 video
     * tracks with AAC M4A audio so our native Android MediaMuxer merges them cleanly without FFmpeg.
     */
    suspend fun fetchAvailableFormats(
        context: Context,
        videoUrl: String
    ): Result<Pair<VideoItem?, List<FormatOption>>> = withContext(Dispatchers.IO) {
        ensureInitialized(context).getOrElse { return@withContext Result.failure(it) }
        runCatching {
            val request = YoutubeDLRequest(videoUrl).apply {
                addOption("--dump-single-json")
                addOption("--no-playlist")
                addOption("--no-warnings")
                addCookiesIfPresent(context, this)
            }
            val response = YoutubeDL.getInstance().execute(request, null, null)
            val root = JSONObject(response.out.trim())
            val meta = parseVideoJsonToItem(root)
            val formats = parseFormatOptions(root)
            meta to formats
        }
    }

    /**
     * Resolves a single direct playable URL for ad-free in-app ExoPlayer playback.
     * Uses progressive MP4/HLS fallbacks to guarantee instant playback without PO token errors.
     */
    suspend fun resolveStreamUrl(context: Context, videoUrl: String): Result<String> =
        withContext(Dispatchers.IO) {
            ensureInitialized(context).getOrElse { return@withContext Result.failure(it) }
            val strategies = listOf(
                listOf("-f", "best[ext=mp4][vcodec^=avc1]/best[ext=mp4]/22/18/best"),
                listOf(
                    "--extractor-args", "youtube:player_client=android,web",
                    "-f", "best[ext=mp4]/22/18/best"
                ),
                listOf(
                    "--extractor-args", "youtube:player_client=ios",
                    "-f", "best[ext=mp4]/best"
                )
            )

            var lastError: Throwable? = null
            for (args in strategies) {
                val result = runCatching {
                    val request = YoutubeDLRequest(videoUrl).apply {
                        addOption("-g")
                        addOption("--no-playlist")
                        addOption("--no-warnings")
                        var i = 0
                        while (i < args.size) {
                            if (i + 1 < args.size) {
                                addOption(args[i], args[i + 1])
                                i += 2
                            } else {
                                addOption(args[i])
                                i++
                            }
                        }
                        addCookiesIfPresent(context, this)
                    }
                    val out = YoutubeDL.getInstance().execute(request, null, null).out
                    val url = out.lines().firstOrNull { it.trim().startsWith("http") }?.trim()
                        ?: error("No playable stream URL returned")
                    url
                }
                if (result.isSuccess) return@withContext result
                lastError = result.exceptionOrNull()
            }
            Result.failure(lastError ?: IllegalStateException("Could not resolve playable stream"))
        }

    /**
     * Executes a single yt-dlp download command into [outputTemplate].
     */
    fun downloadStream(
        context: Context,
        url: String,
        formatSelector: String,
        outputTemplate: String,
        processId: String,
        onProgress: (Float, Long, String) -> Unit
    ) {
        val request = YoutubeDLRequest(url).apply {
            addOption("-f", formatSelector)
            addOption("-o", outputTemplate)
            addOption("--no-playlist")
            addOption("--no-mtime")
            addOption("--no-warnings")
            addOption("--newline")
            addOption("--retries", "3")
            addOption("--fragment-retries", "3")
            addCookiesIfPresent(context, this)
        }
        YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
            onProgress(progress.coerceIn(0f, 100f), etaInSeconds, line)
        }
    }

    fun cancelProcess(processId: String) {
        runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
    }

    /**
     * Instant fallback format list shown immediately before yt-dlp finishes inspecting exact sizes.
     */
    fun quickPresetFormats(): List<FormatOption> = listOf(
        FormatOption(
            id = "preset_1080",
            label = "1080p HD",
            subLabel = "MP4 · Full HD (merged natively)",
            height = 1080,
            isSplitStream = true,
            ext = "mp4",
            formatSelector = "bestvideo[height<=1080][ext=mp4][vcodec^=avc1]/bestvideo[height<=1080][ext=mp4]",
            videoFormatId = "bestvideo[height<=1080][ext=mp4][vcodec^=avc1]/best[height<=1080][ext=mp4]",
            audioFormatId = "bestaudio[ext=m4a]/bestaudio[acodec^=mp4a]"
        ),
        FormatOption(
            id = "preset_720",
            label = "720p HD",
            subLabel = "MP4 · Crisp & fast",
            height = 720,
            isSplitStream = false,
            ext = "mp4",
            formatSelector = "best[height<=720][ext=mp4][vcodec^=avc1]/22/best[height<=720][ext=mp4]/18/best"
        ),
        FormatOption(
            id = "preset_480",
            label = "480p",
            subLabel = "MP4 · Data saver",
            height = 480,
            isSplitStream = true,
            ext = "mp4",
            formatSelector = "bestvideo[height<=480][ext=mp4][vcodec^=avc1]/bestvideo[height<=480][ext=mp4]",
            videoFormatId = "bestvideo[height<=480][ext=mp4][vcodec^=avc1]/best[height<=480][ext=mp4]",
            audioFormatId = "bestaudio[ext=m4a]/bestaudio[acodec^=mp4a]"
        ),
        FormatOption(
            id = "preset_360",
            label = "360p",
            subLabel = "MP4 · Lightweight",
            height = 360,
            isSplitStream = false,
            ext = "mp4",
            formatSelector = "18/best[height<=360][ext=mp4]/worst[ext=mp4]/best"
        ),
        FormatOption(
            id = "preset_audio",
            label = "Audio Only",
            subLabel = "M4A · Clean AAC audio",
            height = 0,
            isAudioOnly = true,
            isSplitStream = false,
            ext = "m4a",
            formatSelector = "bestaudio[ext=m4a]/bestaudio[acodec^=mp4a]/bestaudio"
        )
    )

    private fun addCookiesIfPresent(context: Context, request: YoutubeDLRequest) {
        val file: File = CookieStore.cookieFile(context)
        if (file.exists() && file.length() > 32L) {
            request.addOption("--cookies", file.absolutePath)
        }
    }

    internal fun parsePlaylistJson(jsonText: String): List<VideoItem> {
        val root = JSONObject(jsonText)
        val entries: JSONArray = root.optJSONArray("entries") ?: return emptyList()
        return buildList(entries.length()) {
            for (i in 0 until entries.length()) {
                val obj = entries.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val title = obj.optString("title").trim()
                if (id.isBlank() || title.isBlank()) continue
                if (title == "[Private video]" || title == "[Deleted video]") continue
                add(parseVideoJsonToItem(obj))
            }
        }
    }

    internal fun parsePlaylistsFeedJson(jsonText: String): List<PlaylistSummary> {
        val root = JSONObject(jsonText)
        val entries: JSONArray = root.optJSONArray("entries") ?: return emptyList()
        return buildList(entries.length()) {
            for (i in 0 until entries.length()) {
                val obj = entries.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val title = obj.optString("title").trim()
                val url = obj.optString("url").ifBlank {
                    if (id.isNotBlank()) "https://www.youtube.com/playlist?list=$id" else ""
                }
                if (title.isBlank() || url.isBlank()) continue
                // Watch Later has its own dedicated tab.
                if (id == "WL") continue
                add(
                    PlaylistSummary(
                        id = id.ifBlank { title.hashCode().toString() },
                        title = title,
                        url = url,
                        itemCount = obj.optInt("playlist_count", 0)
                    )
                )
            }
        }
    }

    internal fun parseVideoJsonToItem(obj: JSONObject): VideoItem {
        val id = obj.optString("id").ifBlank { "url_${obj.optString("webpage_url").hashCode()}" }
        val channel = obj.optString("channel")
            .ifBlank { obj.optString("uploader") }
            .ifBlank { obj.optString("creator") }
        val thumb = obj.optString("thumbnail").ifBlank {
            val thumbs = obj.optJSONArray("thumbnails")
            if (thumbs != null && thumbs.length() > 0) {
                thumbs.optJSONObject(thumbs.length() - 1)?.optString("url").orEmpty()
            } else ""
        }
        val rawUrl = obj.optString("webpage_url").ifBlank { obj.optString("url") }
        val fullUrl = when {
            rawUrl.startsWith("http") -> rawUrl
            id.isNotBlank() && !id.startsWith("url_") -> "https://www.youtube.com/watch?v=$id"
            else -> rawUrl
        }
        return VideoItem(
            id = id,
            title = obj.optString("title").ifBlank { "Untitled Video" },
            channel = channel,
            durationSeconds = obj.optLong("duration", 0L),
            thumbnailUrl = thumb,
            webpageUrl = fullUrl
        )
    }

    internal fun parseFormatOptions(root: JSONObject): List<FormatOption> {
        val formats = root.optJSONArray("formats") ?: return quickPresetFormats()

        data class RawFormat(
            val id: String,
            val ext: String,
            val vcodec: String,
            val acodec: String,
            val height: Int,
            val fps: Int,
            val abr: Double,
            val size: Long
        )

        val list = buildList(formats.length()) {
            for (i in 0 until formats.length()) {
                val f = formats.optJSONObject(i) ?: continue
                val id = f.optString("format_id")
                if (id.isBlank()) continue
                val size = f.optLong("filesize", 0L).takeIf { it > 0L }
                    ?: f.optLong("filesize_approx", 0L)
                add(
                    RawFormat(
                        id = id,
                        ext = f.optString("ext"),
                        vcodec = f.optString("vcodec", "none"),
                        acodec = f.optString("acodec", "none"),
                        height = f.optInt("height", 0),
                        fps = f.optInt("fps", 0),
                        abr = f.optDouble("abr", 0.0),
                        size = size
                    )
                )
            }
        }

        val bestM4a = list
            .filter { it.vcodec == "none" && it.acodec != "none" && (it.ext == "m4a" || it.acodec.startsWith("mp4a")) }
            .maxByOrNull { it.abr }

        val targetHeights = listOf(2160, 1440, 1080, 720, 480, 360, 240, 144)
        val options = mutableListOf<FormatOption>()

        for (h in targetHeights) {
            val progressive = list
                .filter { it.height == h && it.vcodec != "none" && it.acodec != "none" && it.ext == "mp4" }
                .maxByOrNull { it.size }

            val splitH264 = list
                .filter {
                    it.height == h &&
                        it.vcodec.startsWith("avc1") &&
                        it.acodec == "none" &&
                        it.ext == "mp4"
                }
                .maxWithOrNull(compareBy<RawFormat> { it.fps }.thenBy { it.size })

            if (progressive != null && h <= 720) {
                options.add(
                    FormatOption(
                        id = "prog_$h",
                        label = qualityTitle(h, progressive.fps),
                        subLabel = "MP4 · Direct fast download",
                        height = h,
                        isSplitStream = false,
                        ext = "mp4",
                        formatSelector = progressive.id,
                        approxSizeBytes = progressive.size
                    )
                )
            } else if (splitH264 != null && bestM4a != null) {
                val combinedSize = if (splitH264.size > 0 && bestM4a.size > 0) {
                    splitH264.size + bestM4a.size
                } else 0L
                options.add(
                    FormatOption(
                        id = "mux_$h",
                        label = qualityTitle(h, splitH264.fps),
                        subLabel = "MP4 · H.264 + AAC (native merge)",
                        height = h,
                        isSplitStream = true,
                        ext = "mp4",
                        formatSelector = splitH264.id,
                        videoFormatId = splitH264.id,
                        audioFormatId = bestM4a.id,
                        approxSizeBytes = combinedSize
                    )
                )
            } else if (progressive != null) {
                options.add(
                    FormatOption(
                        id = "prog_$h",
                        label = qualityTitle(h, progressive.fps),
                        subLabel = "MP4 · Direct",
                        height = h,
                        isSplitStream = false,
                        ext = "mp4",
                        formatSelector = progressive.id,
                        approxSizeBytes = progressive.size
                    )
                )
            }
        }

        if (bestM4a != null) {
            options.add(
                FormatOption(
                    id = "audio_m4a",
                    label = "Audio Only",
                    subLabel = if (bestM4a.abr > 0) "M4A · ~${bestM4a.abr.toInt()} kbps AAC" else "M4A · Clean AAC audio",
                    height = 0,
                    isAudioOnly = true,
                    isSplitStream = false,
                    ext = "m4a",
                    formatSelector = bestM4a.id,
                    approxSizeBytes = bestM4a.size
                )
            )
        } else {
            options.add(quickPresetFormats().last())
        }

        return options.ifEmpty { quickPresetFormats() }
    }

    private fun qualityTitle(height: Int, fps: Int): String {
        val base = when (height) {
            2160 -> "4K (2160p)"
            1440 -> "2K (1440p)"
            1080 -> "1080p HD"
            720 -> "720p HD"
            else -> "${height}p"
        }
        return if (fps >= 50) "$base · ${fps}fps" else base
    }
}
