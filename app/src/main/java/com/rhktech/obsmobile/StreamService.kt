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
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val data = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_DATA)
                }
                val rtmpUrl = intent.getStringExtra(EXTRA_RTMP_URL).orEmpty()

                if (resultCode == Activity.RESULT_OK && data != null && rtmpUrl.isNotBlank()) {
                    startForeground(NOTIFICATION_ID, createNotification("Connecting to live stream..."))
                    startLiveStream(resultCode, data, rtmpUrl)
                }
            }
            ACTION_STOP -> {
                stopLiveStream()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startLiveStream(resultCode: Int, data: Intent, rtmpUrl: String) {
        val display = RtmpDisplay(this, true, this)
        display.setIntentResult(resultCode, data)

        val videoOk = display.prepareVideo(1280, 720, 30, 2_500_000, 0, 320)
        val audioOk = display.prepareAudio(128_000, 44100, true)

        if (videoOk && audioOk) {
            display.startStream(rtmpUrl)
            rtmpDisplay = display
            isStreaming = true
            statusText = "LIVE (RTMP)"
        } else {
            isStreaming = false
            statusText = "Stream init failed"
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun stopLiveStream() {
        try {
            rtmpDisplay?.let {
                if (it.isStreaming) it.stopStream()
            }
        } catch (_: Exception) {
        }
        rtmpDisplay = null
        isStreaming = false
        statusText = "Disconnected"
    }

    private fun createNotification(text: String): Notification {
        val channelId = "obs_live_stream"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            channelId,
            "OBS Live Streaming",
            NotificationManager.IMPORTANCE_LOW
        )
        nm.createNotificationChannel(channel)

        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("OBS Mobile Studio")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.presence_online)
            .setOngoing(true)
            .build()
    }

    override fun onConnectionStarted(url: String) {
        statusText = "Connecting..."
    }

    override fun onConnectionSuccess() {
        isStreaming = true
        statusText = "LIVE (Streaming only)"
    }

    override fun onConnectionFailed(reason: String) {
        isStreaming = false
        statusText = "Failed: $reason"
        stopLiveStream()
        stopSelf()
    }

    override fun onNewBitrate(bitrate: Long) {}
    override fun onDisconnect() {
        isStreaming = false
        statusText = "Disconnected"
    }
    override fun onAuthError() {
        statusText = "Auth error"
    }
    override fun onAuthSuccess() {}

    override fun onDestroy() {
        stopLiveStream()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.rhktech.obsmobile.ACTION_START_STREAM"
        const val ACTION_STOP = "com.rhktech.obsmobile.ACTION_STOP_STREAM"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "result_data"
        const val EXTRA_RTMP_URL = "rtmp_url"
        private const val NOTIFICATION_ID = 1002

        @Volatile
        var isStreaming: Boolean = false

        @Volatile
        var statusText: String = ""
    }
}
