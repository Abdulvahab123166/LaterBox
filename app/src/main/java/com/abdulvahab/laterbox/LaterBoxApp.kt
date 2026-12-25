package com.abdulvahab.laterbox

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.abdulvahab.laterbox.data.engine.YtDlpEngine
import com.abdulvahab.laterbox.data.local.LaterBoxDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LaterBoxApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var database: LaterBoxDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        database = LaterBoxDatabase(this)
        createNotificationChannel()
        // Warm up yt-dlp off the main thread so cold start stays instantaneous.
        appScope.launch {
            YtDlpEngine.ensureInitialized(this@LaterBoxApp)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_DOWNLOADS,
                getString(R.string.notification_channel_downloads),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_downloads_desc)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_DOWNLOADS = "laterbox_downloads"
    }
}
