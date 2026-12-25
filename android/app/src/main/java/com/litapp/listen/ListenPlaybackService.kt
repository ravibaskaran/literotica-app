package com.litapp.listen

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground media playback facade for [ListenPlaybackController]. The
 * controller stays the single playback owner; this service only publishes the
 * notification and platform MediaSession, with generic metadata and no stored
 * story text.
 */
class ListenPlaybackService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var controller: ListenPlaybackController
    private var mediaSession: MediaSession? = null
    private var foregroundStarted = false
    private var foregroundPromotedOnce = false
    private var destroyed = false

    override fun onCreate() {
        super.onCreate()
        controller = ListenPlaybackRuntime.controller(applicationContext)
        createChannel()
        val session = MediaSession(this, "LitAppNarration").apply {
            setMetadata(
                MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, "LitApp narration")
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, "LitApp")
                    .build(),
            )
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = this@ListenPlaybackService.controller.resume()
                override fun onPause() = this@ListenPlaybackService.controller.pause()
                override fun onStop() = this@ListenPlaybackService.controller.stop()
                override fun onSkipToNext() = this@ListenPlaybackService.controller.nextSentence()
                override fun onSkipToPrevious() = this@ListenPlaybackService.controller.previousSentence()
            })
            isActive = true
        }
        mediaSession = session
        serviceScope.launch {
            controller.state.collectLatest { latest ->
                if (!destroyed) updateNotification(latest)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != null) {
            when (intent.action) {
                ACTION_PLAY -> controller.resume()
                ACTION_PAUSE -> controller.pause()
                ACTION_STOP -> controller.stop()
                ACTION_NEXT -> controller.nextSentence()
                ACTION_PREVIOUS -> controller.previousSentence()
            }
        }
        updateNotification(controller.state.value)
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        controller.stop()
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        destroyed = true
        if (::controller.isInitialized && serviceDestroyShouldStopPlayback(controller.state.value)) {
            controller.stop()
        }
        serviceScope.cancel()
        val session = mediaSession
        mediaSession = null
        runCatching { session?.isActive = false }
        runCatching { session?.release() }
        if (foregroundStarted) {
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            foregroundStarted = false
        } else if (!foregroundPromotedOnce) {
            ListenServiceSignals.failed("Background narration couldn't start.")
        }
        super.onDestroy()
    }

    private fun createChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Narration",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Playback controls for LitApp narration"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun updateNotification(state: ListenPlaybackState) {
        if (destroyed) return
        if (state.status == ListenPlaybackStatus.Idle && !state.isActive) {
            if (foregroundStarted) {
                runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                foregroundStarted = false
            }
            stopSelf()
            return
        }
        val notification = buildNotification(state)
        val promoted = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        }.getOrDefault(false)
        if (!promoted) {
            ListenServiceSignals.failed("Background narration couldn't start. Keep the app open or retry.")
            stopSelf()
            return
        }
        foregroundStarted = true
        foregroundPromotedOnce = true
        ListenServiceSignals.ready()
        val session = mediaSession ?: return
        val playing = state.status == ListenPlaybackStatus.Playing || state.status == ListenPlaybackStatus.Preparing
        val playbackState = when (state.status) {
            ListenPlaybackStatus.Playing -> PlaybackState.STATE_PLAYING
            ListenPlaybackStatus.Preparing -> PlaybackState.STATE_BUFFERING
            ListenPlaybackStatus.Completed -> PlaybackState.STATE_STOPPED
            ListenPlaybackStatus.Idle -> PlaybackState.STATE_STOPPED
            else -> PlaybackState.STATE_PAUSED
        }
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_STOP or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS,
                )
                .setState(playbackState, PlaybackState.PLAYBACK_POSITION_UNKNOWN, if (playing) 1f else 0f)
                .build(),
        )
    }

    private fun buildNotification(state: ListenPlaybackState): Notification {
        val playing = state.status == ListenPlaybackStatus.Playing || state.status == ListenPlaybackStatus.Preparing
        val statusText = when (state.status) {
            ListenPlaybackStatus.Preparing -> "Preparing narration"
            ListenPlaybackStatus.Playing -> "Narrating"
            ListenPlaybackStatus.Paused -> "Paused"
            ListenPlaybackStatus.PausedForPrivacy -> "Paused for privacy"
            ListenPlaybackStatus.PausedForFocus -> "Paused for audio focus"
            ListenPlaybackStatus.Gap -> "Paused while the next passage loads"
            ListenPlaybackStatus.Exhausted -> "Paused. Choose a voice"
            ListenPlaybackStatus.Completed -> "Narration complete"
            ListenPlaybackStatus.Failed -> "Narration stopped"
            ListenPlaybackStatus.Idle -> "Ready"
        }
        val builder = Notification.Builder(this, CHANNEL_ID)
        val contentIntent = packageManager.getLaunchIntentForPackage(packageName)?.let { intent ->
            PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
        builder
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("LitApp narration")
            .setContentText(statusText)
            .setContentIntent(contentIntent)
            .setOngoing(playing)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setShowWhen(false)
        if (playing) {
            builder.addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_media_pause),
                    "Pause",
                    servicePendingIntent(ACTION_PAUSE, 1),
                ).build(),
            )
        } else {
            builder.addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_media_play),
                    "Play",
                    servicePendingIntent(ACTION_PLAY, 2),
                ).build(),
            )
        }
        builder.addAction(
            Notification.Action.Builder(
                Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
                "Stop",
                servicePendingIntent(ACTION_STOP, 3),
            ).build(),
        )
        val style = Notification.MediaStyle()
        mediaSession?.let { style.setMediaSession(it.sessionToken) }
        style.setShowActionsInCompactView(0, 1)
        builder.setStyle(style)
        return builder.build()
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, ListenPlaybackService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_ID = "litapp_narration"
        const val NOTIFICATION_ID = 4101
        const val ACTION_PLAY = "com.litapp.listen.action.PLAY"
        const val ACTION_PAUSE = "com.litapp.listen.action.PAUSE"
        const val ACTION_STOP = "com.litapp.listen.action.STOP"
        const val ACTION_NEXT = "com.litapp.listen.action.NEXT"
        const val ACTION_PREVIOUS = "com.litapp.listen.action.PREVIOUS"

        fun ensureStarted(context: Context): Boolean {
            val intent = Intent(context, ListenPlaybackService::class.java)
            return runCatching { context.startForegroundService(intent) != null }.getOrDefault(false)
        }

        fun stopService(context: Context) {
            runCatching { context.stopService(Intent(context, ListenPlaybackService::class.java)) }
        }
    }
}
