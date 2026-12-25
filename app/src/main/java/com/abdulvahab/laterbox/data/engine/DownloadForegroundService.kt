package com.abdulvahab.laterbox.data.engine

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.abdulvahab.laterbox.LaterBoxApp
import com.abdulvahab.laterbox.MainActivity
import com.abdulvahab.laterbox.R
import com.abdulvahab.laterbox.data.local.MediaPublisher
import com.abdulvahab.laterbox.data.model.DownloadStatus
import com.abdulvahab.laterbox.data.model.DownloadTask
import com.abdulvahab.laterbox.data.model.FormatOption
import com.abdulvahab.laterbox.data.model.VideoItem
import com.abdulvahab.laterbox.data.model.formatDurationSeconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Foreground dataSync service executing sequential YouTube downloads with live
 * StateFlow progress, native MediaMuxer merging for 1080p–4K, MediaStore publishing,
 * persistent progress notification, and instant cancellation.
 */
class DownloadForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var workerJob: Job? = null
    private val queue = ConcurrentLinkedQueue<DownloadTask>()
    private val activeProcesses = ConcurrentHashMap<String, String>()
    private val cancelledIds = ConcurrentHashMap.newKeySet<String>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID).orEmpty()
                if (taskId.isNotBlank()) {
                    cancelTask(taskId)
                }
            }
            ACTION_ENQUEUE -> {
                val pending = pendingEnqueue.poll()
                if (pending != null) {
                    promoteForeground("Preparing ${pending.title}…", 0)
                    queue.add(pending)
                    upsertTask(pending)
                    ensureWorkerRunning()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        activeProcesses.values.forEach { YtDlpEngine.cancelProcess(it) }
        serviceScope.cancel()
    }

    private fun ensureWorkerRunning() {
        if (workerJob?.isActive == true) return
        workerJob = serviceScope.launch {
            while (true) {
                val next = queue.poll() ?: break
                if (cancelledIds.remove(next.taskId)) {
                    updateTask(next.taskId) {
                        it.copy(status = DownloadStatus.CANCELLED, statusDetail = "Cancelled")
                    }
                    continue
                }
                executeTask(next)
            }
            stopForegroundCompat()
            stopSelf()
        }
    }

    private suspend fun executeTask(task: DownloadTask) {
        val workDir = File(cacheDir, "lb_work/${task.taskId}").apply { mkdirs() }
        val processId = "lb_${task.taskId}"
        activeProcesses[task.taskId] = processId

        try {
            updateTask(task.taskId) {
                it.copy(status = DownloadStatus.PREPARING, statusDetail = "Initializing engine…", progress = 0f)
            }
            updateNotification(task, "Starting…", 0)

            YtDlpEngine.ensureInitialized(applicationContext).getOrThrow()

            val finalFile: File
            var finalExt = task.ext

            if (task.isSplitStream && !task.isAudioOnly) {
                val vSelector = task.videoFormatId ?: task.formatSelector
                val aSelector = task.audioFormatId ?: "bestaudio[ext=m4a]/bestaudio[acodec^=mp4a]/bestaudio"
                val vTemplate = File(workDir, "video.%(ext)s").absolutePath
                val aTemplate = File(workDir, "audio.%(ext)s").absolutePath

                // 1) Download video-only track (0..75%)
                updateTask(task.taskId) {
                    it.copy(status = DownloadStatus.DOWNLOADING_VIDEO, statusDetail = "Downloading video…")
                }
                YtDlpEngine.downloadStream(
                    context = applicationContext,
                    url = task.webpageUrl,
                    formatSelector = vSelector,
                    outputTemplate = vTemplate,
                    processId = processId
                ) { pct, eta, _ ->
                    val scaled = (pct * 0.72f).coerceIn(0f, 72f)
                    val etaTxt = if (eta > 0) " · ${formatDurationSeconds(eta)} left" else ""
                    updateTask(task.taskId) {
                        it.copy(
                            progress = scaled,
                            etaSeconds = eta,
                            statusDetail = "Video ${pct.toInt()}%$etaTxt"
                        )
                    }
                    updateNotification(task, "Video ${pct.toInt()}%$etaTxt", scaled.toInt())
                }

                if (cancelledIds.contains(task.taskId)) throw CancellationException("Cancelled")

                val videoFile = workDir.listFiles()?.firstOrNull { it.name.startsWith("video.") && it.length() > 0L }
                    ?: error("Downloaded video stream missing")

                // 2) Download audio-only track (75..92%)
                updateTask(task.taskId) {
                    it.copy(status = DownloadStatus.DOWNLOADING_AUDIO, statusDetail = "Downloading audio…", progress = 74f)
                }
                YtDlpEngine.downloadStream(
                    context = applicationContext,
                    url = task.webpageUrl,
                    formatSelector = aSelector,
                    outputTemplate = aTemplate,
                    processId = processId
                ) { pct, eta, _ ->
                    val scaled = (74f + pct * 0.18f).coerceIn(74f, 92f)
                    updateTask(task.taskId) {
                        it.copy(
                            progress = scaled,
                            etaSeconds = eta,
                            statusDetail = "Audio ${pct.toInt()}%"
                        )
                    }
                    updateNotification(task, "Audio ${pct.toInt()}%", scaled.toInt())
                }

                if (cancelledIds.contains(task.taskId)) throw CancellationException("Cancelled")

                val audioFile = workDir.listFiles()?.firstOrNull { it.name.startsWith("audio.") && it.length() > 0L }
                    ?: error("Downloaded audio stream missing")

                // 3) Losslessly mux with Android MediaMuxer
                updateTask(task.taskId) {
                    it.copy(status = DownloadStatus.MERGING, statusDetail = "Merging video & audio…", progress = 94f)
                }
                updateNotification(task, "Merging MP4…", 94)

                val muxed = File(workDir, "merged.mp4")
                val muxResult = NativeMediaMuxer.mux(videoFile, audioFile, muxed)
                if (muxResult.isSuccess) {
                    finalFile = muxResult.getOrThrow()
                    finalExt = "mp4"
                } else {
                    // Graceful fallback: download highest-quality pre-muxed MP4 so user never hits a dead end.
                    updateTask(task.taskId) {
                        it.copy(status = DownloadStatus.DOWNLOADING_VIDEO, statusDetail = "Fallback: downloading compatible MP4…", progress = 40f)
                    }
                    val fbTemplate = File(workDir, "fallback.%(ext)s").absolutePath
                    YtDlpEngine.downloadStream(
                        context = applicationContext,
                        url = task.webpageUrl,
                        formatSelector = "best[ext=mp4][vcodec^=avc1]/22/18/best[ext=mp4]/best",
                        outputTemplate = fbTemplate,
                        processId = processId
                    ) { pct, eta, _ ->
                        updateTask(task.taskId) {
                            it.copy(progress = pct.coerceIn(0f, 95f), etaSeconds = eta, statusDetail = "MP4 ${pct.toInt()}%")
                        }
                    }
                    finalFile = workDir.listFiles()?.firstOrNull { it.name.startsWith("fallback.") && it.length() > 0L }
                        ?: throw (muxResult.exceptionOrNull() ?: IllegalStateException("Mux failed"))
                    finalExt = finalFile.extension.ifBlank { "mp4" }
                }
            } else {
                val template = File(workDir, "media.%(ext)s").absolutePath
                updateTask(task.taskId) {
                    it.copy(
                        status = if (task.isAudioOnly) DownloadStatus.DOWNLOADING_AUDIO else DownloadStatus.DOWNLOADING_VIDEO,
                        statusDetail = "Downloading…"
                    )
                }
                YtDlpEngine.downloadStream(
                    context = applicationContext,
                    url = task.webpageUrl,
                    formatSelector = task.formatSelector,
                    outputTemplate = template,
                    processId = processId
                ) { pct, eta, _ ->
                    val etaTxt = if (eta > 0) " · ${formatDurationSeconds(eta)} left" else ""
                    updateTask(task.taskId) {
                        it.copy(
                            progress = pct.coerceIn(0f, 96f),
                            etaSeconds = eta,
                            statusDetail = "${pct.toInt()}%$etaTxt"
                        )
                    }
                    updateNotification(task, "${pct.toInt()}%$etaTxt", pct.toInt())
                }
                if (cancelledIds.contains(task.taskId)) throw CancellationException("Cancelled")
                finalFile = workDir.listFiles()?.firstOrNull { it.name.startsWith("media.") && it.length() > 0L }
                    ?: error("Downloaded media file missing")
                finalExt = finalFile.extension.ifBlank { task.ext }
            }

            // 4) Publish to public Downloads/LaterBox/
            updateTask(task.taskId) {
                it.copy(status = DownloadStatus.MERGING, statusDetail = "Saving to Downloads/LaterBox…", progress = 98f)
            }
            val published = MediaPublisher.publishToDownloads(
                context = applicationContext,
                sourceFile = finalFile,
                desiredTitle = task.title,
                ext = finalExt,
                isAudioOnly = task.isAudioOnly
            ).getOrThrow()

            val completed = task.copy(
                ext = finalExt,
                progress = 100f,
                etaSeconds = 0L,
                status = DownloadStatus.COMPLETED,
                statusDetail = "Saved to Downloads/LaterBox",
                savedUri = published.uriString,
                savedPath = published.displayPath,
                fileSizeBytes = published.sizeBytes
            )
            updateTask(task.taskId) { completed }
            persistHistory()
            showCompletionNotification(completed)
        } catch (ce: CancellationException) {
            updateTask(task.taskId) {
                it.copy(status = DownloadStatus.CANCELLED, statusDetail = "Cancelled")
            }
            persistHistory()
        } catch (t: Throwable) {
            if (cancelledIds.remove(task.taskId)) {
                updateTask(task.taskId) {
                    it.copy(status = DownloadStatus.CANCELLED, statusDetail = "Cancelled")
                }
            } else {
                val msg = t.message?.lines()?.lastOrNull { it.isNotBlank() }?.take(140)
                    ?: "Download failed"
                updateTask(task.taskId) {
                    it.copy(status = DownloadStatus.FAILED, statusDetail = msg)
                }
            }
            persistHistory()
        } finally {
            activeProcesses.remove(task.taskId)
            cancelledIds.remove(task.taskId)
            runCatching { workDir.deleteRecursively() }
        }
    }

    private fun cancelTask(taskId: String) {
        cancelledIds.add(taskId)
        activeProcesses[taskId]?.let { YtDlpEngine.cancelProcess(it) }
        updateTask(taskId) {
            it.copy(status = DownloadStatus.CANCELLED, statusDetail = "Cancelling…")
        }
    }

    private fun persistHistory() {
        val db = (application as LaterBoxApp).database
        db.saveDownloads(_tasks.value)
    }

    private fun promoteForeground(text: String, progress: Int) {
        val notification = buildProgressNotification("LaterBox", text, progress, null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun updateNotification(task: DownloadTask, detail: String, progress: Int) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.notify(NOTIF_ID, buildProgressNotification(task.title, detail, progress, task.taskId))
    }

    private fun showCompletionNotification(task: DownloadTask) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val openIntent = PendingIntent.getActivity(
            this,
            task.taskId.hashCode(),
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_DOWNLOADS, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(this, LaterBoxApp.CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle("Saved · ${task.qualityLabel}")
            .setContentText(task.title)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build()
        nm.notify(task.taskId.hashCode(), n)
    }

    private fun buildProgressNotification(
        title: String,
        text: String,
        progress: Int,
        taskId: String?
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_DOWNLOADS, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(this, LaterBoxApp.CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, progress.coerceIn(0, 100), progress <= 0)

        if (!taskId.isNullOrBlank()) {
            val cancelIntent = PendingIntent.getService(
                this,
                taskId.hashCode(),
                Intent(this, DownloadForegroundService::class.java).apply {
                    action = ACTION_CANCEL
                    putExtra(EXTRA_TASK_ID, taskId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Cancel", cancelIntent)
        }
        return builder.build()
    }

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    companion object {
        const val ACTION_ENQUEUE = "com.abdulvahab.laterbox.ACTION_ENQUEUE"
        const val ACTION_CANCEL = "com.abdulvahab.laterbox.ACTION_CANCEL"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_OPEN_DOWNLOADS = "extra_open_downloads"
        private const val NOTIF_ID = 4201

        private val pendingEnqueue = ConcurrentLinkedQueue<DownloadTask>()
        private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
        val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

        fun seedHistory(history: List<DownloadTask>) {
            if (_tasks.value.isEmpty() && history.isNotEmpty()) {
                _tasks.value = history
            }
        }

        fun removeTask(context: Context, task: DownloadTask, deleteFile: Boolean) {
            if (deleteFile) {
                MediaPublisher.deleteMedia(context, task.savedUri, task.savedPath)
            }
            _tasks.update { list -> list.filterNot { it.taskId == task.taskId } }
            (context.applicationContext as LaterBoxApp).database.saveDownloads(_tasks.value)
        }

        fun enqueue(context: Context, video: VideoItem, format: FormatOption) {
            val task = DownloadTask(
                taskId = UUID.randomUUID().toString().take(8),
                videoId = video.id,
                title = video.title,
                channel = video.channel,
                thumbnailUrl = video.resolvedThumbnailUrl,
                webpageUrl = video.webpageUrl,
                qualityLabel = format.label,
                ext = format.ext,
                isAudioOnly = format.isAudioOnly,
                formatSelector = format.formatSelector,
                videoFormatId = format.videoFormatId,
                audioFormatId = format.audioFormatId,
                isSplitStream = format.isSplitStream,
                status = DownloadStatus.QUEUED,
                statusDetail = "Queued…"
            )
            pendingEnqueue.add(task)
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_ENQUEUE
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun cancel(context: Context, taskId: String) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_CANCEL
                putExtra(EXTRA_TASK_ID, taskId)
            }
            context.startService(intent)
        }

        private fun upsertTask(task: DownloadTask) {
            _tasks.update { current ->
                listOf(task) + current.filterNot { it.taskId == task.taskId }
            }
        }

        private fun updateTask(taskId: String, transform: (DownloadTask) -> DownloadTask) {
            _tasks.update { current ->
                current.map { if (it.taskId == taskId) transform(it) else it }
            }
        }
    }
}
