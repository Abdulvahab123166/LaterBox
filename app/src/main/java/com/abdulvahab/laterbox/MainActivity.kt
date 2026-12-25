package com.abdulvahab.laterbox

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.abdulvahab.laterbox.data.engine.DownloadForegroundService
import com.abdulvahab.laterbox.data.model.DownloadStatus
import com.abdulvahab.laterbox.ui.LaterBoxViewModel
import com.abdulvahab.laterbox.ui.MainRoute
import com.abdulvahab.laterbox.ui.components.DownloadSheet
import com.abdulvahab.laterbox.ui.components.LaterBoxIcons
import com.abdulvahab.laterbox.ui.screens.DownloadsScreen
import com.abdulvahab.laterbox.ui.screens.HomeScreen
import com.abdulvahab.laterbox.ui.screens.PlayerScreen
import com.abdulvahab.laterbox.ui.screens.SettingsScreen
import com.abdulvahab.laterbox.ui.screens.SignInScreen
import com.abdulvahab.laterbox.ui.theme.LaterBoxTheme

class MainActivity : ComponentActivity() {
    private val viewModel: LaterBoxViewModel by viewModels()

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* optional permission */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        requestNotificationsIfNeeded()
        handleIncomingIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsState()
            val downloads by viewModel.downloads.collectAsState()
            val snackbarHost = remember { SnackbarHostState() }

            LaunchedEffect(state.statusBanner) {
                val msg = state.statusBanner
                if (!msg.isNullOrBlank()) {
                    snackbarHost.showSnackbar(msg)
                    viewModel.clearBanner()
                }
            }

            val activeCount = downloads.count {
                it.status == DownloadStatus.QUEUED ||
                    it.status == DownloadStatus.PREPARING ||
                    it.status == DownloadStatus.DOWNLOADING_VIDEO ||
                    it.status == DownloadStatus.DOWNLOADING_AUDIO ||
                    it.status == DownloadStatus.MERGING
            }

            LaterBoxTheme(themeMode = state.settings.themeMode) {
                val showBottomBar = state.route != MainRoute.SIGN_IN && state.route != MainRoute.PLAYER

                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .statusBarsPadding(),
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = {
                        SnackbarHost(snackbarHost) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onBackground,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    },
                    bottomBar = {
                        if (showBottomBar) {
                            MinimalBottomBar(
                                current = state.route,
                                activeDownloads = activeCount,
                                onSelect = { viewModel.navigate(it) }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (state.route) {
                            MainRoute.HOME -> HomeScreen(
                                state = state,
                                onSelectTab = viewModel::selectHomeTab,
                                onRefreshWatchLater = viewModel::refreshWatchLater,
                                onRefreshPlaylists = viewModel::refreshPlaylists,
                                onOpenPlaylist = viewModel::openPlaylist,
                                onClosePlaylist = viewModel::closePlaylist,
                                onToggleSearch = viewModel::toggleSearch,
                                onSearchChange = viewModel::setSearchQuery,
                                onOpenPasteDialog = { viewModel.setPasteDialogOpen(true) },
                                onDismissPasteDialog = { viewModel.setPasteDialogOpen(false) },
                                onSubmitUrl = { viewModel.handleIncomingUrl(it) },
                                onOpenSignIn = { viewModel.navigate(MainRoute.SIGN_IN) },
                                onOpenSettings = { viewModel.navigate(MainRoute.SETTINGS) },
                                onWatchVideo = viewModel::playVideoOnline,
                                onDownloadVideo = viewModel::openDownloadSheet,
                                onToggleSaveLocal = viewModel::toggleSaveLocal
                            )

                            MainRoute.DOWNLOADS -> DownloadsScreen(
                                tasks = downloads,
                                onPlayOffline = viewModel::playOfflineDownload
                            )

                            MainRoute.SETTINGS -> SettingsScreen(
                                state = state,
                                onOpenSignIn = { viewModel.navigate(MainRoute.SIGN_IN) },
                                onImportCookies = viewModel::importCookiesUri,
                                onSignOut = viewModel::signOut,
                                onThemeChange = viewModel::setThemeMode,
                                onDefaultQualityChange = viewModel::setDefaultQuality,
                                onUpdateEngine = viewModel::updateYtDlpEngine,
                                onClearCache = viewModel::clearCache
                            )

                            MainRoute.SIGN_IN -> SignInScreen(
                                onCaptureCookies = viewModel::onSignedInFromWebView,
                                onClose = { viewModel.navigate(MainRoute.HOME) }
                            )

                            MainRoute.PLAYER -> {
                                val target = state.playerTarget
                                if (target != null) {
                                    PlayerScreen(
                                        target = target,
                                        streamUrl = state.playerStreamUrl,
                                        isResolving = state.isResolvingStream,
                                        error = state.playerError,
                                        onDownload = { viewModel.openDownloadSheet(it) },
                                        onRetry = {
                                            target.videoItem?.let { viewModel.playVideoOnline(it) }
                                        },
                                        onClose = viewModel::closePlayer
                                    )
                                }
                            }
                        }
                    }
                }

                val sheetVideo = state.sheetVideo
                if (sheetVideo != null) {
                    DownloadSheet(
                        video = sheetVideo,
                        formats = state.sheetFormats,
                        isLoadingFormats = state.isLoadingFormats,
                        onSelectFormat = { format -> viewModel.startDownload(sheetVideo, format) },
                        onWatchNow = { viewModel.playVideoOnline(sheetVideo) },
                        onDismiss = viewModel::dismissDownloadSheet
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(DownloadForegroundService.EXTRA_OPEN_DOWNLOADS, false)) {
            viewModel.navigate(MainRoute.DOWNLOADS)
            return
        }
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            if (shared.isNotBlank()) {
                viewModel.handleIncomingUrl(shared)
            }
        }
    }

    private fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

@Composable
private fun MinimalBottomBar(
    current: MainRoute,
    activeDownloads: Int,
    onSelect: (MainRoute) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavItem(
                label = "Watch",
                icon = LaterBoxIcons.Clock,
                selected = current == MainRoute.HOME,
                badgeCount = 0,
                onClick = { onSelect(MainRoute.HOME) }
            )
            NavItem(
                label = "Downloads",
                icon = LaterBoxIcons.Download,
                selected = current == MainRoute.DOWNLOADS,
                badgeCount = activeDownloads,
                onClick = { onSelect(MainRoute.DOWNLOADS) }
            )
            NavItem(
                label = "Settings",
                icon = LaterBoxIcons.Settings,
                selected = current == MainRoute.SETTINGS,
                badgeCount = 0,
                onClick = { onSelect(MainRoute.SETTINGS) }
            )
        }
    }
}

@Composable
private fun NavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit
) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeCount.coerceAtMost(9).toString(),
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = tint
        )
    }
}
