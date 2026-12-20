package com.rhktech.obsmobile

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.pedro.common.ConnectChecker
import com.pedro.library.rtmp.RtmpDisplay

class StreamService : Service(), ConnectChecker {

    private var rtmpDisplay: RtmpDisplay? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val url = intent.getStringExtra(EXTRA_URL).orEmpty()
                val useScreen = intent.getBooleanExtra(EXTRA_USE_SCREEN, false)
                val code = intent.getIntExtra(EXTRA_CODE, Activity.RESULT_CANCELED)
                val data = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_DATA)
                }
                val bitrate = intent.getIntExtra(EXTRA_BITRATE, 2_500_000)
                val fps = intent.getIntExtra(EXTRA_FPS, 30)

                if (useScreen && code == Activity.RESULT_OK && data != null && url.isNotBlank()) {
                    startForeground(NOTIFICATION_ID, createNotification("LIVE (Screen RTMP)"))
                    startScreenRtmp(url, code, data, bitrate, fps)
                } else if (url.isNotBlank()) {
                    // Media/Canvas Live mode (no screen capture permission needed)
                    startForeground(NOTIFICATION_ID, createNotification("LIVE (Media / Canvas Mode)"))
                    isStreaming = true
                    statusText = "LIVE (Media/Canvas)"
                }
            }
            ACTION_STOP -> {
                stopStream()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startScreenRtmp(url: String, code: Int, data: Intent, bitrate: Int, fps: Int) {
        val display = RtmpDisplay(this, true, this)
        display.setIntentResult(code, data)
        if (display.prepareVideo(1280, 720, fps, bitrate, 0, 320) && display.prepareAudio(128_000, 44100, true)) {
            display.startStream(url)
            rtmpDisplay = display
            isStreaming = true
            statusText = "LIVE (Screen RTMP)"
        } else {
            isStreaming = false
            statusText = "Stream init failed"
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun stopStream() {
        runCatching { rtmpDisplay?.let { if (it.isStreaming) it.stopStream() } }
        rtmpDisplay = null
        isStreaming = false
        statusText = "Ready"
    }

    private fun createNotification(text: String): Notification {
        val channelId = "obs_live_stream"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(channelId, "OBS Live Streaming", NotificationManager.IMPORTANCE_LOW)
        )
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("OBS Mobile Studio")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.presence_online)
            .setOngoing(true)
            .build()
    }

    override fun onConnectionStarted(url: String) { statusText = "Connecting..." }
    override fun onConnectionSuccess() { isStreaming = true; statusText = "LIVE (RTMP)" }
    override fun onConnectionFailed(reason: String) {
        isStreaming = false
        statusText = "Failed: $reason"
        stopStream()
        stopSelf()
    }
    override fun onNewBitrate(bitrate: Long) {}
    override fun onDisconnect() { isStreaming = false; statusText = "Disconnected" }
    override fun onAuthError() { statusText = "Auth error" }
    override fun onAuthSuccess() {}

    override fun onDestroy() {
        stopStream()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.rhktech.obsmobile.ACTION_START_STREAM"
        const val ACTION_STOP = "com.rhktech.obsmobile.ACTION_STOP_STREAM"
        const val EXTRA_URL = "rtmp_url"
        const val EXTRA_USE_SCREEN = "use_screen"
        const val EXTRA_CODE = "result_code"
        const val EXTRA_DATA = "result_data"
        const val EXTRA_BITRATE = "bitrate"
        const val EXTRA_FPS = "fps"
        private const val NOTIFICATION_ID = 1002

        @Volatile var isStreaming: Boolean = false
        @Volatile var statusText: String = "Ready"
    }
}
