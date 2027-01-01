package io.github.abrammaged.rustify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media.app.NotificationCompat.MediaStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground playback service owning Android's MediaSession, lockscreen notification,
 * audio focus, and headphone-unplug handling while Rust's `rustify_player::Player`
 * produces audio.
 */
class PlaybackService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var audioManager: AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private var resumedAfterFocusLoss = false
    private var volumeBeforeDuck = 1f
    private var isForeground = false

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                scope.launch { RustifyBridge.setPaused(true) }
            }
        }
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                resumedAfterFocusLoss = false
                scope.launch { RustifyBridge.setPaused(true).onSuccess(::refreshNotification) }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasAudioFocus = false
                scope.launch {
                    val snap = RustifyBridge.snapshot()
                    resumedAfterFocusLoss = snap.isOn
                    if (snap.isOn) {
                        RustifyBridge.setPaused(true).onSuccess(::refreshNotification)
                    }
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                scope.launch {
                    val snap = RustifyBridge.snapshot()
                    volumeBeforeDuck = snap.volume
                    RustifyBridge.setVolume((volumeBeforeDuck * 0.25f).coerceIn(0.05f, 1f))
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                scope.launch {
                    RustifyBridge.setVolume(volumeBeforeDuck)
                    if (resumedAfterFocusLoss) {
                        resumedAfterFocusLoss = false
                        RustifyBridge.setPaused(false).onSuccess(::refreshNotification)
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        RustifyBridge.init(this)
        audioManager = getSystemService(AudioManager::class.java)
        createChannel()

        mediaSession = MediaSessionCompat(this, "RustifyPlayback").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    requestFocus()
                    scope.launch { RustifyBridge.setPaused(false) }
                }

                override fun onPause() {
                    scope.launch { RustifyBridge.setPaused(true) }
                }

                override fun onSkipToNext() {
                    scope.launch { RustifyBridge.next() }
                }

                override fun onSkipToPrevious() {
                    scope.launch { RustifyBridge.previous() }
                }

                override fun onSeekTo(pos: Long) {
                    scope.launch { RustifyBridge.seekMs(pos.coerceAtLeast(0L)) }
                }

                override fun onStop() {
                    scope.launch {
                        RustifyBridge.stop()
                        stopForegroundCompat()
                        stopSelf()
                    }
                }
            })
            isActive = true
        }

        ContextCompat.registerReceiver(
            this,
            noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        scope.launch {
            RustifyBridge.playbackChanged.collect {
                refreshNotification(RustifyBridge.snapshot())
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val startedForeground = intent?.getBooleanExtra(EXTRA_FOREGROUND, false) == true
        when (intent?.action) {
            ACTION_TOGGLE -> scope.launch { RustifyBridge.togglePause().onSuccess(::refreshNotification) }
            ACTION_NEXT -> scope.launch { RustifyBridge.next().onSuccess(::refreshNotification) }
            ACTION_PREV -> scope.launch { RustifyBridge.previous().onSuccess(::refreshNotification) }
            else -> {
                val snap = RustifyBridge.snapshotSync()
                if (startedForeground && (!snap.isOn || snap.nowPlaying == null)) {
                    // Android 12+ requires startForeground() after startForegroundService() even if playback paused in transit.
                    enterForeground(buildPlaceholderNotification(snap.nowPlaying))
                    refreshNotification(snap)
                    if (snap.nowPlaying == null) stopSelf()
                } else {
                    refreshNotification(snap)
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        unregisterReceiver(noisyReceiver)
        abandonFocus()
        mediaSession.isActive = false
        mediaSession.release()
        scope.cancel()
        super.onDestroy()
    }

    private fun requestFocus() {
        if (hasAudioFocus) return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener(focusListener)
            .build()
        focusRequest = req
        hasAudioFocus = audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
        hasAudioFocus = false
    }

    private fun refreshNotification(snap: PlayerSnapshot) {
        val track = snap.nowPlaying
        if (track == null) {
            if (isForeground) {
                stopForegroundCompat()
            }
            return
        }

        if (snap.isOn) {
            requestFocus()
        }

        val metadata = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, track.title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, track.artists)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, track.albumName ?: "")
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, snap.durationMs)
            .build()
        mediaSession.setMetadata(metadata)

        val stateCode = when {
            snap.audioLoading -> PlaybackStateCompat.STATE_BUFFERING
            snap.isPlaying -> PlaybackStateCompat.STATE_PLAYING
            else -> PlaybackStateCompat.STATE_PAUSED
        }
        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
            PlaybackStateCompat.ACTION_SEEK_TO or
            PlaybackStateCompat.ACTION_STOP

        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(stateCode, snap.positionMs, if (snap.isPlaying) 1f else 0f)
                .build()
        )

        val notification = buildNotification(track, snap.isOn)
        if (snap.isOn) {
            enterForeground(notification)
        } else {
            val nm = getSystemService(NotificationManager::class.java)
            nm.notify(NOTIFICATION_ID, notification)
            if (isForeground) {
                stopForeground(STOP_FOREGROUND_DETACH)
                isForeground = false
            }
        }
    }

    private fun enterForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        isForeground = true
    }

    private fun buildPlaceholderNotification(track: Track?): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(track?.title ?: "Rustify")
            .setContentText(track?.artists ?: "")
            .setOnlyAlertOnce(true)
            .build()

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        isForeground = false
    }

    private fun buildNotification(track: Track, isOn: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        fun serviceAction(action: String, code: Int) = PendingIntent.getService(
            this,
            code,
            Intent(this, PlaybackService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val playPauseIcon = if (isOn) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val playPauseLabel = if (isOn) "Pause" else "Play"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(track.title)
            .setContentText(track.artists)
            .setSubText(track.albumName)
            .setContentIntent(openIntent)
            .setOngoing(isOn)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, "Previous", serviceAction(ACTION_PREV, 1))
            .addAction(playPauseIcon, playPauseLabel, serviceAction(ACTION_TOGGLE, 2))
            .addAction(android.R.drawable.ic_media_next, "Next", serviceAction(ACTION_NEXT, 3))
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Playback",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Media playback controls"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "rustify_playback"
        private const val NOTIFICATION_ID = 1001
        private const val ACTION_PREV = "io.github.abrammaged.rustify.PREV"
        private const val ACTION_TOGGLE = "io.github.abrammaged.rustify.TOGGLE"
        private const val ACTION_NEXT = "io.github.abrammaged.rustify.NEXT"
        private const val EXTRA_FOREGROUND = "extra_foreground"

        fun sync(context: Context, snap: PlayerSnapshot) {
            val intent = Intent(context, PlaybackService::class.java)
            if (snap.nowPlaying != null && snap.isOn) {
                intent.putExtra(EXTRA_FOREGROUND, true)
                ContextCompat.startForegroundService(context, intent)
            } else if (snap.nowPlaying != null) {
                runCatching { context.startService(intent) }
            }
        }
    }
}
