package com.abdulvahab.laterbox.data.local

import android.content.Context
import com.abdulvahab.laterbox.data.model.AppSettings
import com.abdulvahab.laterbox.data.model.DefaultQuality
import com.abdulvahab.laterbox.data.model.DownloadStatus
import com.abdulvahab.laterbox.data.model.DownloadTask
import com.abdulvahab.laterbox.data.model.PlaylistSummary
import com.abdulvahab.laterbox.data.model.ThemeMode
import com.abdulvahab.laterbox.data.model.VideoItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Zero-overhead local JSON store inside app-private filesDir.
 * Keeps Watch Later cache, custom playlists, local saved list, download history,
 * and preferences instantaneously readable without KSP/Room bloat.
 */
class LaterBoxDatabase(context: Context) {
    private val storeDir = File(context.filesDir, "laterbox_db").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("laterbox_settings", Context.MODE_PRIVATE)

    private val watchLaterFile = File(storeDir, "watch_later.json")
    private val localListFile = File(storeDir, "local_list.json")
    private val playlistsFile = File(storeDir, "playlists.json")
    private val downloadsFile = File(storeDir, "downloads.json")

    fun loadSettings(): AppSettings {
        val theme = runCatching {
            ThemeMode.valueOf(prefs.getString("theme_mode", ThemeMode.DARK.name) ?: ThemeMode.DARK.name)
        }.getOrDefault(ThemeMode.DARK)
        val quality = runCatching {
            DefaultQuality.valueOf(
                prefs.getString("default_quality", DefaultQuality.Q720.name) ?: DefaultQuality.Q720.name
            )
        }.getOrDefault(DefaultQuality.Q720)
        return AppSettings(
            themeMode = theme,
            defaultQuality = quality,
            ytdlpVersion = prefs.getString("ytdlp_version", "Bundled").orEmpty().ifBlank { "Bundled" },
            accountHint = prefs.getString("account_hint", "").orEmpty(),
            lastSyncMillis = prefs.getLong("last_sync_ms", 0L)
        )
    }

    fun saveSettings(settings: AppSettings) {
        prefs.edit()
            .putString("theme_mode", settings.themeMode.name)
            .putString("default_quality", settings.defaultQuality.name)
            .putString("ytdlp_version", settings.ytdlpVersion)
            .putString("account_hint", settings.accountHint)
            .putLong("last_sync_ms", settings.lastSyncMillis)
            .apply()
    }

    fun loadWatchLater(): List<VideoItem> = readVideos(watchLaterFile)
    fun saveWatchLater(items: List<VideoItem>) = writeVideos(watchLaterFile, items)

    fun loadLocalList(): List<VideoItem> = readVideos(localListFile)
    fun saveLocalList(items: List<VideoItem>) = writeVideos(localListFile, items)

    fun loadPlaylists(): List<PlaylistSummary> = runCatching {
        if (!playlistsFile.exists()) return emptyList()
        val arr = JSONArray(playlistsFile.readText())
        buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    PlaylistSummary(
                        id = obj.optString("id"),
                        title = obj.optString("title"),
                        url = obj.optString("url"),
                        itemCount = obj.optInt("itemCount", 0)
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    fun savePlaylists(items: List<PlaylistSummary>) {
        val arr = JSONArray()
        items.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("title", p.title)
                    .put("url", p.url)
                    .put("itemCount", p.itemCount)
            )
        }
        playlistsFile.writeText(arr.toString())
    }

    fun loadPlaylistCache(playlistId: String): List<VideoItem> =
        readVideos(File(storeDir, "pl_${playlistId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.json"))

    fun savePlaylistCache(playlistId: String, items: List<VideoItem>) =
        writeVideos(File(storeDir, "pl_${playlistId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.json"), items)

    fun loadDownloads(): List<DownloadTask> = runCatching {
        if (!downloadsFile.exists()) return emptyList()
        val arr = JSONArray(downloadsFile.readText())
        buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val status = runCatching {
                    DownloadStatus.valueOf(obj.optString("status", DownloadStatus.COMPLETED.name))
                }.getOrDefault(DownloadStatus.COMPLETED)
                add(
                    DownloadTask(
                        taskId = obj.optString("taskId"),
                        videoId = obj.optString("videoId"),
                        title = obj.optString("title"),
                        channel = obj.optString("channel"),
                        thumbnailUrl = obj.optString("thumbnailUrl"),
                        webpageUrl = obj.optString("webpageUrl"),
                        qualityLabel = obj.optString("qualityLabel"),
                        ext = obj.optString("ext", "mp4"),
                        isAudioOnly = obj.optBoolean("isAudioOnly", false),
                        formatSelector = obj.optString("formatSelector"),
                        progress = obj.optDouble("progress", 0.0).toFloat(),
                        status = status,
                        statusDetail = obj.optString("statusDetail"),
                        savedUri = obj.optString("savedUri"),
                        savedPath = obj.optString("savedPath"),
                        fileSizeBytes = obj.optLong("fileSizeBytes", 0L),
                        createdAtMillis = obj.optLong("createdAtMillis", 0L)
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    fun saveDownloads(items: List<DownloadTask>) {
        // Persist completed, failed, and cancelled items cleanly (in-flight items are tracked live in service).
        val arr = JSONArray()
        items.take(250).forEach { d ->
            arr.put(
                JSONObject()
                    .put("taskId", d.taskId)
                    .put("videoId", d.videoId)
                    .put("title", d.title)
                    .put("channel", d.channel)
                    .put("thumbnailUrl", d.thumbnailUrl)
                    .put("webpageUrl", d.webpageUrl)
                    .put("qualityLabel", d.qualityLabel)
                    .put("ext", d.ext)
                    .put("isAudioOnly", d.isAudioOnly)
                    .put("formatSelector", d.formatSelector)
                    .put("progress", d.progress.toDouble())
                    .put("status", d.status.name)
                    .put("statusDetail", d.statusDetail)
                    .put("savedUri", d.savedUri)
                    .put("savedPath", d.savedPath)
                    .put("fileSizeBytes", d.fileSizeBytes)
                    .put("createdAtMillis", d.createdAtMillis)
            )
        }
        downloadsFile.writeText(arr.toString())
    }

    private fun readVideos(file: File): List<VideoItem> = runCatching {
        if (!file.exists()) return emptyList()
        val arr = JSONArray(file.readText())
        buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    VideoItem(
                        id = obj.optString("id"),
                        title = obj.optString("title"),
                        channel = obj.optString("channel"),
                        durationSeconds = obj.optLong("durationSeconds", 0L),
                        thumbnailUrl = obj.optString("thumbnailUrl"),
                        webpageUrl = obj.optString("webpageUrl"),
                        isLocalOnly = obj.optBoolean("isLocalOnly", false)
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun writeVideos(file: File, items: List<VideoItem>) {
        val arr = JSONArray()
        items.forEach { v ->
            arr.put(
                JSONObject()
                    .put("id", v.id)
                    .put("title", v.title)
                    .put("channel", v.channel)
                    .put("durationSeconds", v.durationSeconds)
                    .put("thumbnailUrl", v.thumbnailUrl)
                    .put("webpageUrl", v.webpageUrl)
                    .put("isLocalOnly", v.isLocalOnly)
            )
        }
        file.writeText(arr.toString())
    }
}
