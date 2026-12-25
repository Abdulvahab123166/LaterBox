package com.abdulvahab.laterbox.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abdulvahab.laterbox.data.model.PlaylistSummary
import com.abdulvahab.laterbox.data.model.VideoItem
import com.abdulvahab.laterbox.ui.HomeTab
import com.abdulvahab.laterbox.ui.LaterBoxUiState
import com.abdulvahab.laterbox.ui.components.LaterBoxIcons
import com.abdulvahab.laterbox.ui.components.VideoRow

@Composable
fun HomeScreen(
    state: LaterBoxUiState,
    onSelectTab: (HomeTab) -> Unit,
    onRefreshWatchLater: () -> Unit,
    onRefreshPlaylists: () -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onClosePlaylist: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenPasteDialog: () -> Unit,
    onDismissPasteDialog: () -> Unit,
    onSubmitUrl: (String) -> Unit,
    onOpenSignIn: () -> Unit,
    onOpenSettings: () -> Unit,
    onWatchVideo: (VideoItem) -> Unit,
    onDownloadVideo: (VideoItem) -> Unit,
    onToggleSaveLocal: (VideoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val savedIds = remember(state.localSavedVideos) { state.localSavedVideos.map { it.id }.toSet() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Minimal top header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.selectedPlaylist != null && state.homeTab == HomeTab.MY_LISTS) {
                IconButton(
                    onClick = onClosePlaylist,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = LaterBoxIcons.Back,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = state.selectedPlaylist.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = "LaterBox",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            IconButton(onClick = onToggleSearch, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = if (state.isSearchOpen) LaterBoxIcons.Close else LaterBoxIcons.Search,
                    contentDescription = "Search",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onOpenPasteDialog, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = LaterBoxIcons.Plus,
                    contentDescription = "Paste link",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(21.dp)
                )
            }
            IconButton(
                onClick = {
                    when (state.homeTab) {
                        HomeTab.WATCH_LATER -> onRefreshWatchLater()
                        HomeTab.MY_LISTS -> {
                            val pl = state.selectedPlaylist
                            if (pl != null) onOpenPlaylist(pl) else onRefreshPlaylists()
                        }
                        HomeTab.SAVED -> Unit
                    }
                },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = LaterBoxIcons.Refresh,
                    contentDescription = "Refresh",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(19.dp)
                )
            }
            Box(
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        if (state.isSignedIn) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .clickable(onClick = if (state.isSignedIn) onOpenSettings else onOpenSignIn),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = LaterBoxIcons.User,
                    contentDescription = "Account",
                    tint = if (state.isSignedIn) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        if (state.isSearchOpen) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Filter title or channel…") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 10.dp)
            )
        }

        // Minimal segmented pill tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HomeTab.entries.forEach { tab ->
                val selected = tab == state.homeTab
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.onBackground
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 15.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (selected) MaterialTheme.colorScheme.background
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (state.isLoadingList || state.isImportingLink) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }

        // Tab content
        when (state.homeTab) {
            HomeTab.WATCH_LATER -> {
                if (!state.isSignedIn && state.watchLaterVideos.isEmpty()) {
                    EmptySignInCard(
                        onSignIn = onOpenSignIn,
                        onPasteLink = onOpenPasteDialog
                    )
                } else {
                    val filtered = filterVideos(state.watchLaterVideos, state.searchQuery)
                    if (filtered.isEmpty() && !state.isLoadingList) {
                        SimpleEmptyState(
                            title = state.listError ?: "No Watch Later videos yet",
                            subtitle = "Tap refresh to sync your YouTube Watch Later list, or paste any link.",
                            actionLabel = "Sync Watch Later",
                            onAction = onRefreshWatchLater
                        )
                    } else {
                        VideoList(
                            videos = filtered,
                            savedIds = savedIds,
                            onWatch = onWatchVideo,
                            onDownload = onDownloadVideo,
                            onToggleSaveLocal = onToggleSaveLocal,
                            onOpenExternal = { v ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(v.webpageUrl)))
                                }
                            },
                            onShare = { v ->
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, v.webpageUrl)
                                }
                                context.startActivity(Intent.createChooser(share, "Share link"))
                            }
                        )
                    }
                }
            }

            HomeTab.MY_LISTS -> {
                val activePl = state.selectedPlaylist
                if (activePl != null) {
                    val filtered = filterVideos(state.selectedPlaylistVideos, state.searchQuery)
                    if (filtered.isEmpty() && !state.isLoadingList) {
                        SimpleEmptyState(
                            title = state.listError ?: "Playlist is empty",
                            subtitle = "Pull down or tap refresh to reload this playlist.",
                            actionLabel = "Retry",
                            onAction = { onOpenPlaylist(activePl) }
                        )
                    } else {
                        VideoList(
                            videos = filtered,
                            savedIds = savedIds,
                            onWatch = onWatchVideo,
                            onDownload = onDownloadVideo,
                            onToggleSaveLocal = onToggleSaveLocal,
                            onOpenExternal = { v ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(v.webpageUrl)))
                                }
                            },
                            onShare = { v ->
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, v.webpageUrl)
                                }
                                context.startActivity(Intent.createChooser(share, "Share link"))
                            }
                        )
                    }
                } else if (!state.isSignedIn && state.userPlaylists.isEmpty()) {
                    EmptySignInCard(
                        onSignIn = onOpenSignIn,
                        onPasteLink = onOpenPasteDialog
                    )
                } else if (state.userPlaylists.isEmpty() && !state.isLoadingList) {
                    SimpleEmptyState(
                        title = state.listError ?: "No playlists loaded",
                        subtitle = "Refresh after signing in, or paste any YouTube playlist URL with +.",
                        actionLabel = "Load Playlists",
                        onAction = onRefreshPlaylists
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.userPlaylists, key = { it.id }) { pl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                    .clickable { onOpenPlaylist(pl) }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = LaterBoxIcons.ListIcon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pl.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1
                                    )
                                    if (pl.itemCount > 0) {
                                        Text(
                                            text = "${pl.itemCount} videos",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HomeTab.SAVED -> {
                val filtered = filterVideos(state.localSavedVideos, state.searchQuery)
                if (filtered.isEmpty()) {
                    SimpleEmptyState(
                        title = "Your private list is empty",
                        subtitle = "Bookmark videos from Watch Later or tap + to add any YouTube link.",
                        actionLabel = "Add link",
                        onAction = onOpenPasteDialog
                    )
                } else {
                    VideoList(
                        videos = filtered,
                        savedIds = savedIds,
                        onWatch = onWatchVideo,
                        onDownload = onDownloadVideo,
                        onToggleSaveLocal = onToggleSaveLocal,
                        onOpenExternal = { v ->
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(v.webpageUrl)))
                            }
                        },
                        onShare = { v ->
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, v.webpageUrl)
                            }
                            context.startActivity(Intent.createChooser(share, "Share link"))
                        }
                    )
                }
            }
        }
    }

    if (state.isPasteDialogOpen) {
        PasteLinkDialog(
            onDismiss = onDismissPasteDialog,
            onSubmit = onSubmitUrl
        )
    }
}

@Composable
private fun VideoList(
    videos: List<VideoItem>,
    savedIds: Set<String>,
    onWatch: (VideoItem) -> Unit,
    onDownload: (VideoItem) -> Unit,
    onToggleSaveLocal: (VideoItem) -> Unit,
    onOpenExternal: (VideoItem) -> Unit,
    onShare: (VideoItem) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        items(videos, key = { it.id }) { video ->
            VideoRow(
                video = video,
                isSavedLocally = savedIds.contains(video.id),
                onWatch = { onWatch(video) },
                onDownload = { onDownload(video) },
                onToggleSaveLocal = { onToggleSaveLocal(video) },
                onOpenExternal = { onOpenExternal(video) },
                onShare = { onShare(video) }
            )
        }
    }
}

@Composable
private fun EmptySignInCard(
    onSignIn: () -> Unit,
    onPasteLink: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = LaterBoxIcons.Clock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Your Watch Later, ad-free",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Sign in with Gmail privately on-device to sync your real Watch Later queue and download in any resolution.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onSignIn,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text("Sign in with Gmail / YouTube", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onPasteLink,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
        ) {
            Text("Or paste a YouTube link")
        }
    }
}

@Composable
private fun SimpleEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        OutlinedButton(onClick = onAction, shape = RoundedCornerShape(10.dp)) {
            Text(actionLabel)
        }
    }
}

@Composable
private fun PasteLinkDialog(
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Add YouTube link") },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("https://youtu.be/… or playlist URL") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = {
                        val clip = clipboard.getText()?.text.orEmpty()
                        if (clip.isNotBlank()) text = clip
                    }
                ) {
                    Text("Paste from clipboard")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(text) },
                enabled = text.isNotBlank()
            ) {
                Text("Fetch")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun filterVideos(items: List<VideoItem>, query: String): List<VideoItem> {
    if (query.isBlank()) return items
    val q = query.trim().lowercase()
    return items.filter {
        it.title.lowercase().contains(q) || it.channel.lowercase().contains(q)
    }
}
