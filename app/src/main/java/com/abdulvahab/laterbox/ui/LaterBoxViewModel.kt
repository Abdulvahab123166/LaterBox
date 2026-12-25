package com.abdulvahab.laterbox.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.abdulvahab.laterbox.LaterBoxApp
import com.abdulvahab.laterbox.data.engine.DownloadForegroundService
import com.abdulvahab.laterbox.data.engine.YtDlpEngine
import com.abdulvahab.laterbox.data.local.CookieStore
import com.abdulvahab.laterbox.data.model.AppSettings
import com.abdulvahab.laterbox.data.model.DefaultQuality
import com.abdulvahab.laterbox.data.model.DownloadTask
import com.abdulvahab.laterbox.data.model.FormatOption
import com.abdulvahab.laterbox.data.model.PlaylistSummary
import com.abdulvahab.laterbox.data.model.ThemeMode
import com.abdulvahab.laterbox.data.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class HomeTab(val label: String) {
    WATCH_LATER("Watch Later"),
    MY_LISTS("My Lists"),
    SAVED("Saved")
}

enum class MainRoute {
    HOME,
    DOWNLOADS,
    SETTINGS,
    SIGN_IN,
    PLAYER
}

data class ActivePlayerTarget(
    val title: String,
    val channel: String,
    val webpageUrl: String,
    val localUri: String? = null,
    val videoItem: VideoItem? = null
)

data class LaterBoxUiState(
    val route: MainRoute = MainRoute.HOME,
    val homeTab: HomeTab = HomeTab.WATCH_LATER,
    val isSignedIn: Boolean = false,
    val watchLaterVideos: List<VideoItem> = emptyList(),
    val userPlaylists: List<PlaylistSummary> = emptyList(),
    val selectedPlaylist: PlaylistSummary? = null,
    val selectedPlaylistVideos: List<VideoItem> = emptyList(),
    val localSavedVideos: List<VideoItem> = emptyList(),
    val searchQuery: String = "",
    val isSearchOpen: Boolean = false,
    val isLoadingList: Boolean = false,
    val listError: String? = null,
    val statusBanner: String? = null,
    val settings: AppSettings = AppSettings(),
    val isUpdatingEngine: Boolean = false,
    val sheetVideo: VideoItem? = null,
    val sheetFormats: List<FormatOption> = emptyList(),
    val isLoadingFormats: Boolean = false,
    val playerTarget: ActivePlayerTarget? = null,
    val playerStreamUrl: String? = null,
    val isResolvingStream: Boolean = false,
    val playerError: String? = null,
    val isPasteDialogOpen: Boolean = false,
    val isImportingLink: Boolean = false
)

class LaterBoxViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LaterBoxApp
    private val db = app.database

    private val _uiState = MutableStateFlow(LaterBoxUiState())
    val uiState: StateFlow<LaterBoxUiState> = _uiState.asStateFlow()

    val downloads: StateFlow<List<DownloadTask>> = DownloadForegroundService.tasks

    private var formatJob: Job? = null
    private var streamJob: Job? = null

    init {
        val savedSettings = db.loadSettings()
        val cachedWl = db.loadWatchLater()
        val cachedPlaylists = db.loadPlaylists()
        val cachedLocal = db.loadLocalList()
        val signedIn = CookieStore.hasCookies(app)
        DownloadForegroundService.seedHistory(db.loadDownloads())

        _uiState.update {
            it.copy(
                isSignedIn = signedIn,
                watchLaterVideos = cachedWl,
                userPlaylists = cachedPlaylists,
                localSavedVideos = cachedLocal,
                settings = savedSettings
            )
        }

        // Refresh version string silently in background.
        viewModelScope.launch {
            val ver = YtDlpEngine.getVersion(app)
            if (ver != savedSettings.ytdlpVersion) {
                updateSettings { copy(ytdlpVersion = ver) }
            }
        }
    }

    fun navigate(route: MainRoute) {
        _uiState.update { it.copy(route = route, statusBanner = null) }
    }

    fun selectHomeTab(tab: HomeTab) {
        _uiState.update { it.copy(homeTab = tab, listError = null) }
        if (tab == HomeTab.MY_LISTS && _uiState.value.userPlaylists.isEmpty() && _uiState.value.isSignedIn) {
            refreshPlaylists()
        }
    }

    fun toggleSearch() {
        _uiState.update {
            if (it.isSearchOpen) it.copy(isSearchOpen = false, searchQuery = "")
            else it.copy(isSearchOpen = true)
        }
    }

    fun setSearchQuery(q: String) {
        _uiState.update { it.copy(searchQuery = q) }
    }

    fun setPasteDialogOpen(open: Boolean) {
        _uiState.update { it.copy(isPasteDialogOpen = open) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun refreshWatchLater() {
        if (!CookieStore.hasCookies(app)) {
            _uiState.update {
                it.copy(isSignedIn = false, listError = "Sign in with Gmail to load your YouTube Watch Later.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingList = true, listError = null) }
            val result = YtDlpEngine.fetchPlaylistVideos(app, YtDlpEngine.WATCH_LATER_URL)
            result.onSuccess { items ->
                db.saveWatchLater(items)
                updateSettings { copy(lastSyncMillis = System.currentTimeMillis()) }
                _uiState.update {
                    it.copy(
                        watchLaterVideos = items,
                        isLoadingList = false,
                        listError = if (items.isEmpty()) "Your Watch Later playlist is empty." else null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingList = false,
                        listError = friendlyError(err, "Couldn't load Watch Later. Try signing in again.")
                    )
                }
            }
        }
    }

    fun refreshPlaylists() {
        if (!CookieStore.hasCookies(app)) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingList = true, listError = null) }
            val result = YtDlpEngine.fetchUserPlaylists(app)
            result.onSuccess { list ->
                db.savePlaylists(list)
                _uiState.update {
                    it.copy(
                        userPlaylists = list,
                        isLoadingList = false,
                        listError = if (list.isEmpty()) "No playlists found on this account." else null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingList = false,
                        listError = friendlyError(err, "Couldn't load your playlists.")
                    )
                }
            }
        }
    }

    fun openPlaylist(playlist: PlaylistSummary) {
        val cached = db.loadPlaylistCache(playlist.id)
        _uiState.update {
            it.copy(
                selectedPlaylist = playlist,
                selectedPlaylistVideos = cached,
                isLoadingList = true,
                listError = null
            )
        }
        viewModelScope.launch {
            val result = YtDlpEngine.fetchPlaylistVideos(app, playlist.url)
            result.onSuccess { items ->
                db.savePlaylistCache(playlist.id, items)
                _uiState.update {
                    it.copy(
                        selectedPlaylistVideos = items,
                        isLoadingList = false
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingList = false,
                        listError = friendlyError(err, "Couldn't load playlist items.")
                    )
                }
            }
        }
    }

    fun closePlaylist() {
        _uiState.update { it.copy(selectedPlaylist = null, selectedPlaylistVideos = emptyList(), listError = null) }
    }

    fun onSignedInFromWebView() {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { CookieStore.exportFromWebView(app) }
            res.onSuccess { count ->
                _uiState.update {
                    it.copy(
                        isSignedIn = true,
                        route = MainRoute.HOME,
                        homeTab = HomeTab.WATCH_LATER,
                        statusBanner = "Connected ($count session cookies). Syncing Watch Later…"
                    )
                }
                refreshWatchLater()
                refreshPlaylists()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(statusBanner = err.message ?: "Finish signing into YouTube first.")
                }
            }
        }
    }

    fun importCookiesUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val text = app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Could not read selected file")
                    CookieStore.importNetscapeContent(app, text).getOrThrow()
                }
            }
            result.onSuccess { count ->
                _uiState.update {
                    it.copy(
                        isSignedIn = true,
                        statusBanner = "Imported $count cookies. Syncing Watch Later…"
                    )
                }
                refreshWatchLater()
            }.onFailure { err ->
                _uiState.update { it.copy(statusBanner = err.message ?: "Invalid cookies.txt file.") }
            }
        }
    }

    fun signOut() {
        CookieStore.clearCookies(app)
        db.saveWatchLater(emptyList())
        db.savePlaylists(emptyList())
        _uiState.update {
            it.copy(
                isSignedIn = false,
                watchLaterVideos = emptyList(),
                userPlaylists = emptyList(),
                selectedPlaylist = null,
                selectedPlaylistVideos = emptyList(),
                statusBanner = "Signed out and cleared all cookies."
            )
        }
    }

    fun toggleSaveLocal(video: VideoItem) {
        val current = _uiState.value.localSavedVideos
        val exists = current.any { it.id == video.id }
        val updated = if (exists) {
            current.filterNot { it.id == video.id }
        } else {
            listOf(video.copy(isLocalOnly = true)) + current
        }
        db.saveLocalList(updated)
        _uiState.update {
            it.copy(
                localSavedVideos = updated,
                statusBanner = if (exists) "Removed from Saved List" else "Added to LaterBox Saved List"
            )
        }
    }

    fun handleIncomingUrl(rawText: String, autoOpenSheet: Boolean = true) {
        val url = extractFirstUrl(rawText) ?: run {
            _uiState.update { it.copy(statusBanner = "No valid link found.") }
            return
        }

        // If the user pastes a playlist URL, open it directly!
        if (url.contains("list=") && !url.contains("watch?v=")) {
            val plId = Uri.parse(url).getQueryParameter("list").orEmpty().ifBlank { "custom" }
            _uiState.update {
                it.copy(
                    isPasteDialogOpen = false,
                    route = MainRoute.HOME,
                    homeTab = HomeTab.MY_LISTS
                )
            }
            openPlaylist(PlaylistSummary(id = plId, title = "Playlist", url = url))
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isImportingLink = true, isPasteDialogOpen = false) }
            val metaResult = YtDlpEngine.fetchSingleVideoMeta(app, url)
            val video = metaResult.getOrElse {
                VideoItem(
                    id = "url_${url.hashCode()}",
                    title = "Video link",
                    channel = Uri.parse(url).host.orEmpty(),
                    webpageUrl = url
                )
            }
            _uiState.update { it.copy(isImportingLink = false) }
            if (autoOpenSheet) {
                openDownloadSheet(video)
            }
        }
    }

    fun openDownloadSheet(video: VideoItem) {
        formatJob?.cancel()
        _uiState.update {
            it.copy(
                sheetVideo = video,
                sheetFormats = YtDlpEngine.quickPresetFormats(),
                isLoadingFormats = true
            )
        }
        formatJob = viewModelScope.launch {
            val res = YtDlpEngine.fetchAvailableFormats(app, video.webpageUrl)
            res.onSuccess { (meta, formats) ->
                _uiState.update { state ->
                    if (state.sheetVideo?.id == video.id) {
                        state.copy(
                            sheetVideo = meta ?: video,
                            sheetFormats = formats,
                            isLoadingFormats = false
                        )
                    } else state
                }
            }.onFailure {
                _uiState.update { it.copy(isLoadingFormats = false) }
            }
        }
    }

    fun dismissDownloadSheet() {
        formatJob?.cancel()
        _uiState.update { it.copy(sheetVideo = null, sheetFormats = emptyList(), isLoadingFormats = false) }
    }

    fun startDownload(video: VideoItem, format: FormatOption) {
        DownloadForegroundService.enqueue(app, video, format)
        dismissDownloadSheet()
        _uiState.update {
            it.copy(
                statusBanner = "Downloading ${format.label} in background"
            )
        }
    }

    fun playVideoOnline(video: VideoItem) {
        dismissDownloadSheet()
        streamJob?.cancel()
        _uiState.update {
            it.copy(
                route = MainRoute.PLAYER,
                playerTarget = ActivePlayerTarget(
                    title = video.title,
                    channel = video.channel,
                    webpageUrl = video.webpageUrl,
                    videoItem = video
                ),
                playerStreamUrl = null,
                isResolvingStream = true,
                playerError = null
            )
        }
        streamJob = viewModelScope.launch {
            val result = YtDlpEngine.resolveStreamUrl(app, video.webpageUrl)
            result.onSuccess { url ->
                _uiState.update {
                    it.copy(playerStreamUrl = url, isResolvingStream = false)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isResolvingStream = false,
                        playerError = friendlyError(err, "Couldn't stream this video right now. Try downloading it or updating yt-dlp.")
                    )
                }
            }
        }
    }

    fun playOfflineDownload(task: DownloadTask) {
        streamJob?.cancel()
        _uiState.update {
            it.copy(
                route = MainRoute.PLAYER,
                playerTarget = ActivePlayerTarget(
                    title = task.title,
                    channel = task.qualityLabel,
                    webpageUrl = task.webpageUrl,
                    localUri = task.savedUri
                ),
                playerStreamUrl = task.savedUri,
                isResolvingStream = false,
                playerError = null
            )
        }
    }

    fun closePlayer() {
        streamJob?.cancel()
        _uiState.update {
            it.copy(
                route = if (it.playerTarget?.localUri != null) MainRoute.DOWNLOADS else MainRoute.HOME,
                playerTarget = null,
                playerStreamUrl = null,
                isResolvingStream = false,
                playerError = null
            )
        }
    }

    fun setThemeMode(mode: ThemeMode) = updateSettings { copy(themeMode = mode) }

    fun setDefaultQuality(quality: DefaultQuality) = updateSettings { copy(defaultQuality = quality) }

    fun updateYtDlpEngine() {
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingEngine = true, statusBanner = "Updating yt-dlp engine…") }
            val result = YtDlpEngine.updateEngine(app)
            val version = YtDlpEngine.getVersion(app)
            updateSettings { copy(ytdlpVersion = version) }
            _uiState.update {
                it.copy(
                    isUpdatingEngine = false,
                    statusBanner = result.getOrElse { e -> e.message ?: "Update failed" }
                )
            }
        }
    }

    fun clearCache() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { app.cacheDir.deleteRecursively() }
            _uiState.update { it.copy(statusBanner = "Temporary cache cleared.") }
        }
    }

    private fun updateSettings(transform: AppSettings.() -> AppSettings) {
        val updated = _uiState.value.settings.transform()
        db.saveSettings(updated)
        _uiState.update { it.copy(settings = updated) }
    }

    companion object {
        fun extractFirstUrl(text: String): String? {
            val regex = Regex("https?://\\S+")
            return regex.find(text)?.value?.trimEnd(')', ']', ',', '.', '"', '\'')
        }

        private fun friendlyError(err: Throwable, fallback: String): String {
            val raw = err.message.orEmpty()
            return when {
                raw.contains("Sign in to confirm", ignoreCase = true) ||
                    raw.contains("login", ignoreCase = true) ||
                    raw.contains("cookies", ignoreCase = true) ->
                    "YouTube needs a fresh sign-in. Open Settings → Reconnect Gmail."
                raw.contains("Unable to resolve host", ignoreCase = true) ||
                    raw.contains("network", ignoreCase = true) ->
                    "No internet connection."
                else -> raw.lines().lastOrNull { it.isNotBlank() }?.take(140) ?: fallback
            }
        }
    }
}
