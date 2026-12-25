package com.abdulvahab.laterbox.ui.screens

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.abdulvahab.laterbox.data.model.PlayableStream
import com.abdulvahab.laterbox.data.model.ResolvedPlayback
import com.abdulvahab.laterbox.data.model.VideoItem
import com.abdulvahab.laterbox.data.model.formatDurationSeconds
import com.abdulvahab.laterbox.ui.ActivePlayerTarget
import com.abdulvahab.laterbox.ui.components.LaterBoxIcons
import com.abdulvahab.laterbox.ui.theme.LaterBoxColors
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    target: ActivePlayerTarget,
    resolvedPlayback: ResolvedPlayback?,
    selectedStreamIndex: Int,
    isResolving: Boolean,
    error: String?,
    onSelectStream: (Int) -> Unit,
    onFallbackNextStream: () -> Boolean,
    onDownload: (VideoItem) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val rootView = LocalView.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    var isFullscreen by remember { mutableStateOf(false) }
    var isZoomed by remember { mutableStateOf(false) }
    var isLocked by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    val speeds = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)

    // Live ExoPlayer state
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var playbackEnded by remember { mutableStateOf(false) }
    var localPlayerError by remember { mutableStateOf<String?>(null) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var bufferedMs by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPosMs by remember { mutableLongStateOf(0L) }
    var resumePositionMs by remember { mutableLongStateOf(0L) }

    // Gesture feedback HUD
    var seekBadgeText by remember { mutableStateOf<String?>(null) }
    var seekBadgeIsForward by remember { mutableStateOf(true) }
    var hudLabel by remember { mutableStateOf<String?>(null) }
    var hudValue by remember { mutableFloatStateOf(0f) }
    var hudIsVolume by remember { mutableStateOf(false) }
    var viewportWidthPx by remember { mutableIntStateOf(1) }
    var currentBrightness by remember {
        val current = activity?.window?.attributes?.screenBrightness ?: -1f
        mutableFloatStateOf(if (current in 0f..1f) current else 0.5f)
    }

    val activeStream: PlayableStream? = resolvedPlayback?.streams?.getOrNull(selectedStreamIndex)
    val isOffline = !target.localUri.isNullOrBlank()
    val mediaKey = if (isOffline) "local:${target.localUri}" else "net:${activeStream?.id}:${activeStream?.videoUrl}"

    fun setFullscreenMode(enable: Boolean) {
        isFullscreen = enable
        activity?.let { act ->
            act.requestedOrientation = if (enable) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            if (enable) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler {
        when {
            isLocked -> isLocked = false
            isFullscreen -> setFullscreenMode(false)
            else -> onClose()
        }
    }

    // Build ONE persistent native ExoPlayer instance with proper audio focus & media attributes
    val exoPlayer = remember {
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.CONTENT_TYPE_MOVIE)
            .build()
        ExoPlayer.Builder(context)
            .setAudioAttributes(audioAttrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    // Keep screen awake only while actively playing
    DisposableEffect(isPlaying, rootView) {
        val prev = rootView.keepScreenOn
        rootView.keepScreenOn = isPlaying
        onDispose { rootView.keepScreenOn = prev }
    }

    // Listen to ExoPlayer state & handle real stream errors with automatic fallback
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) localPlayerError = null
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                playbackEnded = playbackState == Player.STATE_ENDED
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    localPlayerError = null
                }
            }

            override fun onPlayerError(playbackException: PlaybackException) {
                isBuffering = false
                if (!isOffline) {
                    // Remember position and automatically try next available stream/fallback!
                    resumePositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val switched = onFallbackNextStream()
                    if (!switched) {
                        localPlayerError = "Stream error (${playbackException.errorCodeName}). Tap Retry or Download."
                    }
                } else {
                    localPlayerError = "Could not play this offline file."
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Pause cleanly when app goes to background
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Restore orientation and system bars on exit
    DisposableEffect(Unit) {
        onDispose {
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(act.window, act.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Load MediaSource (with exact yt-dlp headers + MergingMediaSource for native HD!) whenever stream changes
    LaunchedEffect(mediaKey) {
        localPlayerError = null
        val source: MediaSource? = when {
            isOffline -> {
                val uri = Uri.parse(target.localUri!!)
                ProgressiveMediaSource.Factory(DefaultDataSource.Factory(context))
                    .createMediaSource(MediaItem.fromUri(uri))
            }
            activeStream != null -> buildNativeMediaSource(activeStream)
            else -> null
        }

        if (source != null) {
            val startPos = resumePositionMs
            resumePositionMs = 0L
            exoPlayer.setMediaSource(source)
            exoPlayer.playbackParameters = PlaybackParameters(speed)
            exoPlayer.prepare()
            if (startPos > 0L) exoPlayer.seekTo(startPos)
            exoPlayer.playWhenReady = true
        }
    }

    // Poll progress cleanly while playing
    LaunchedEffect(exoPlayer, isPlaying) {
        while (true) {
            if (!isScrubbing) {
                currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                bufferedMs = exoPlayer.bufferedPosition.coerceAtLeast(0L)
                val d = exoPlayer.duration
                if (d > 0L) durationMs = d
            }
            delay(if (isPlaying) 250L else 500L)
        }
    }

    // Auto-hide controls after 3.2s when actively playing
    LaunchedEffect(controlsVisible, isPlaying, isLocked, isScrubbing) {
        if (controlsVisible && isPlaying && !isLocked && !isScrubbing) {
            delay(3200L)
            controlsVisible = false
        }
    }

    // Auto-hide seek badge & volume/brightness HUD
    LaunchedEffect(seekBadgeText) {
        if (seekBadgeText != null) {
            delay(700L)
            seekBadgeText = null
        }
    }
    LaunchedEffect(hudLabel) {
        if (hudLabel != null) {
            delay(900L)
            hudLabel = null
        }
    }

    val effectiveError = error ?: localPlayerError

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Native Video Viewport
        Box(
            modifier = (if (isFullscreen) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            })
                .background(Color.Black)
                .onSizeChanged { viewportWidthPx = it.width.coerceAtLeast(1) }
                .pointerInput(isLocked) {
                    detectTapGestures(
                        onTap = {
                            controlsVisible = !controlsVisible
                        },
                        onDoubleTap = { offset ->
                            if (isLocked) return@detectTapGestures
                            val isRight = offset.x >= viewportWidthPx / 2f
                            val delta = if (isRight) 10_000L else -10_000L
                            val targetPos = (exoPlayer.currentPosition + delta)
                                .coerceIn(0L, durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE)
                            exoPlayer.seekTo(targetPos)
                            currentPosMs = targetPos
                            seekBadgeIsForward = isRight
                            seekBadgeText = if (isRight) "+10s" else "−10s"
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    )
                }
                .pointerInput(isLocked, viewportWidthPx) {
                    if (isLocked) return@pointerInput
                    var dragIsVolume = true
                    var accumulatedDelta = 0f
                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            dragIsVolume = startOffset.x >= viewportWidthPx / 2f
                            accumulatedDelta = 0f
                        },
                        onVerticalDrag = { _, dragAmount ->
                            accumulatedDelta -= dragAmount
                            val sensitivity = 420f
                            val fractionDelta = accumulatedDelta / sensitivity
                            if (kotlin.math.abs(fractionDelta) < 0.03f) return@detectVerticalDragGestures
                            accumulatedDelta = 0f

                            if (dragIsVolume) {
                                val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                val deltaVol = (fractionDelta * maxVolume).let {
                                    if (it > 0) kotlin.math.ceil(it).toInt()
                                    else kotlin.math.floor(it).toInt()
                                }
                                val newVol = (currentVol + deltaVol).coerceIn(0, maxVolume)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVol, 0)
                                hudIsVolume = true
                                hudValue = newVol.toFloat() / maxVolume.toFloat()
                                hudLabel = "${(hudValue * 100).toInt()}%"
                            } else {
                                val nextBrightness = (currentBrightness + fractionDelta).coerceIn(0.05f, 1f)
                                currentBrightness = nextBrightness
                                activity?.window?.let { win ->
                                    val lp = win.attributes
                                    lp.screenBrightness = nextBrightness
                                    win.attributes = lp
                                }
                                hudIsVolume = false
                                hudValue = nextBrightness
                                hudLabel = "${(nextBrightness * 100).toInt()}%"
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            // Raw hardware-accelerated video surface — ZERO stock web-style PlayerView controls
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        player = exoPlayer
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { view ->
                    view.player = exoPlayer
                    view.resizeMode = if (isZoomed) {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Resolving / Buffering spinner
            if ((isResolving || isBuffering) && effectiveError == null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = LaterBoxColors.Accent,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(34.dp)
                    )
                    if (isResolving) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Preparing native stream…",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // Real error overlay with Retry
            if (effectiveError != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xCC000000))
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = effectiveError,
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(onClick = {
                        localPlayerError = null
                        onRetry()
                    }) {
                        Text("Retry", color = Color.White)
                    }
                }
            }

            // Double-tap seek indicator pill
            androidx.compose.animation.AnimatedVisibility(
                visible = seekBadgeText != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(if (seekBadgeIsForward) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 36.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xB3000000))
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (seekBadgeIsForward) LaterBoxIcons.Forward10 else LaterBoxIcons.Replay10,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = seekBadgeText.orEmpty(),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Vertical swipe Volume / Brightness HUD
            androidx.compose.animation.AnimatedVisibility(
                visible = hudLabel != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 24.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xCC0D0D12))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (hudIsVolume) LaterBoxIcons.Volume else LaterBoxIcons.Brightness,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    LinearProgressIndicator(
                        progress = { hudValue.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .width(72.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = LaterBoxColors.Accent,
                        trackColor = Color.White.copy(alpha = 0.25f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = hudLabel.orEmpty(),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Lock button overlay when locked
            if (isLocked) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = controlsVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 18.dp)
                ) {
                    IconButton(
                        onClick = { isLocked = false },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0x99000000))
                    ) {
                        Icon(
                            imageVector = LaterBoxIcons.Lock,
                            contentDescription = "Unlock controls",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Custom Native Controls Overlay
            androidx.compose.animation.AnimatedVisibility(
                visible = controlsVisible && !isLocked && effectiveError == null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color(0x99000000),
                                0.35f to Color.Transparent,
                                0.65f to Color.Transparent,
                                1f to Color(0xCC000000)
                            )
                        )
                ) {
                    // Top overlay bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { if (isFullscreen) setFullscreenMode(false) else onClose() }) {
                            Icon(
                                imageVector = LaterBoxIcons.Back,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                        Text(
                            text = resolvedPlayback?.title ?: target.title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isOffline && resolvedPlayback != null && resolvedPlayback.streams.size > 1) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0x66FFFFFF))
                                    .clickable { showQualitySheet = true }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = activeStream?.label?.substringBefore(" ") ?: "HD",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                        }
                        IconButton(onClick = { isLocked = true }) {
                            Icon(
                                imageVector = LaterBoxIcons.Unlock,
                                contentDescription = "Lock controls",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    // Center transport controls
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                val next = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                exoPlayer.seekTo(next)
                                currentPosMs = next
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(0x66000000))
                        ) {
                            Icon(
                                imageVector = LaterBoxIcons.Replay10,
                                contentDescription = "Back 10 seconds",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(Color(0xB3000000))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (playbackEnded) {
                                        exoPlayer.seekTo(0)
                                        exoPlayer.play()
                                    } else if (exoPlayer.isPlaying) {
                                        exoPlayer.pause()
                                    } else {
                                        exoPlayer.play()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) LaterBoxIcons.Pause else LaterBoxIcons.Play,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                val max = durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
                                val next = (exoPlayer.currentPosition + 10_000L).coerceAtMost(max)
                                exoPlayer.seekTo(next)
                                currentPosMs = next
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(0x66000000))
                        ) {
                            Icon(
                                imageVector = LaterBoxIcons.Forward10,
                                contentDescription = "Forward 10 seconds",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Bottom scrubber bar + fullscreen/zoom toggles
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        val displayPos = if (isScrubbing) scrubPosMs else currentPosMs
                        val safeDuration = durationMs.coerceAtLeast(1L)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = formatDurationSeconds(displayPos / 1000L).ifEmpty { "0:00" },
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = " / ${formatDurationSeconds(durationMs / 1000L).ifEmpty { "--:--" }}",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 11.sp
                            )
                            Spacer(Modifier.weight(1f))
                            IconButton(
                                onClick = { isZoomed = !isZoomed },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = LaterBoxIcons.FitScreen,
                                    contentDescription = "Fit or fill screen",
                                    tint = if (isZoomed) LaterBoxColors.Accent else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { setFullscreenMode(!isFullscreen) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = LaterBoxIcons.Fullscreen,
                                    contentDescription = "Toggle fullscreen",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Slider(
                            value = (displayPos.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f),
                            onValueChange = { fraction ->
                                isScrubbing = true
                                scrubPosMs = (fraction * safeDuration).toLong()
                            },
                            onValueChangeFinished = {
                                exoPlayer.seekTo(scrubPosMs)
                                currentPosMs = scrubPosMs
                                isScrubbing = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = LaterBoxColors.Accent,
                                activeTrackColor = LaterBoxColors.Accent,
                                inactiveTrackColor = Color.White.copy(alpha = 0.30f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                        )
                    }
                }
            }
        }

        // Native video details, quality/speed pills & quick Download button in portrait mode
        if (!isFullscreen) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Text(
                    text = resolvedPlayback?.title ?: target.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                val channel = resolvedPlayback?.channel?.takeIf { it.isNotBlank() } ?: target.channel
                if (channel.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isOffline) "Offline · $channel" else channel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Quick gesture hint chip
                Text(
                    text = "Tip: Double-tap edges ±10s · Swipe left/right for brightness & volume",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(16.dp))

                // Quality selector row (online playback)
                if (!isOffline && resolvedPlayback != null && resolvedPlayback.streams.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { showQualitySheet = true }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = LaterBoxIcons.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Quality",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = activeStream?.label ?: "Auto",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                }

                Text(
                    text = "Playback speed",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    speeds.forEach { s ->
                        val active = s == speed
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.onBackground
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable {
                                    speed = s
                                    exoPlayer.playbackParameters = PlaybackParameters(s)
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (s % 1f == 0f) "${s.toInt()}x" else "${s}x",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (active) MaterialTheme.colorScheme.background
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (target.videoItem != null) {
                    Spacer(Modifier.height(22.dp))
                    Button(
                        onClick = { onDownload(target.videoItem) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = LaterBoxIcons.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Download video / audio", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    // Native Quality Switcher Bottom Sheet
    if (showQualitySheet && resolvedPlayback != null) {
        ModalBottomSheet(
            onDismissRequest = { showQualitySheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "Streaming quality",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(10.dp))
                resolvedPlayback.streams.forEachIndexed { idx, stream ->
                    val selected = idx == selectedStreamIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                            .clickable {
                                resumePositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                onSelectStream(idx)
                                showQualitySheet = false
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stream.label,
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = when {
                                    stream.isHls -> "Adaptive HLS"
                                    stream.audioUrl != null -> "Adaptive HD (H.264 + AAC)"
                                    else -> "Direct MP4"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = LaterBoxIcons.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
private fun buildNativeMediaSource(stream: PlayableStream): MediaSource {
    val userAgent = stream.headers["User-Agent"]
        ?: stream.headers["user-agent"]
        ?: "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    val safeHeaders = stream.headers
        .filterKeys { !it.equals("User-Agent", ignoreCase = true) && !it.equals("Content-Length", ignoreCase = true) }

    val httpFactory = DefaultHttpDataSource.Factory()
        .setUserAgent(userAgent)
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(15_000)
        .setReadTimeoutMs(20_000)
        .setDefaultRequestProperties(safeHeaders)

    val videoUri = Uri.parse(stream.videoUrl)
    return if (stream.isHls) {
        HlsMediaSource.Factory(httpFactory)
            .createMediaSource(MediaItem.fromUri(videoUri))
    } else if (!stream.audioUrl.isNullOrBlank()) {
        val videoSource = ProgressiveMediaSource.Factory(httpFactory)
            .createMediaSource(MediaItem.fromUri(videoUri))
        val audioSource = ProgressiveMediaSource.Factory(httpFactory)
            .createMediaSource(MediaItem.fromUri(Uri.parse(stream.audioUrl)))
        MergingMediaSource(true, true, videoSource, audioSource)
    } else {
        ProgressiveMediaSource.Factory(httpFactory)
            .createMediaSource(MediaItem.fromUri(videoUri))
    }
}
