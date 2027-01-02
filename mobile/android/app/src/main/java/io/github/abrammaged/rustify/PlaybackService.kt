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
import android.graphics.Bitmap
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
import androidx.core.graphics.drawable.toBitmap
import androidx.media.app.NotificationCompat.MediaStyle
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Foreground playback service owning Android's MediaSession, lockscreen artwork & notification,
 * audio focus, and headphone-unplug handling while Rust's `rustify_player::Player` produces audio.
 */
class PlaybackService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var audioManager: AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private var resumedAfterFocusLoss = false
    private var wasDucked = false
    private var volumeBeforeDuck = 1f
    private var isForeground = false

    private var lastSnap: PlayerSnapshot? = null
    private var cachedArtUrl: String? = null
    private var loadingArtUrl: String? = null
    private var cachedArtBitmap: Bitmap? = null
    private var artLoadJob: Job? = null

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                if (lastSnap?.isRemote == true) return
                scope.launch { RustifyBridge.setPaused(true) }
            }
        }
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (lastSnap?.isRemote == true) return@OnAudioFocusChangeListener
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                resumedAfterFocusLoss = false
                val restoreVol = if (wasDucked) volumeBeforeDuck else null
                wasDucked = false
                scope.launch {
                    if (restoreVol != null) RustifyBridge.setVolume(restoreVol)
                    RustifyBridge.setPaused(true).onSuccess(::refreshNotification)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasAudioFocus = false
                scope.launch {
                    val snap = RustifyBridge.snapshot()
                    if (snap.isRemote) return@launch
                    resumedAfterFocusLoss = snap.isOn
                    if (snap.isOn) {
                        RustifyBridge.setPaused(true).onSuccess(::refreshNotification)
                    }
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                scope.launch {
                    val snap = RustifyBridge.snapshot()
                    if (snap.isRemote) return@launch
                    if (!wasDucked) {
                        volumeBeforeDuck = snap.volume
                        wasDucked = true
                    }
                    RustifyBridge.setVolume((volumeBeforeDuck * 0.25f).coerceIn(0.05f, 1f))
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                scope.launch {
                    if (wasDucked) {
                        wasDucked = false
                        RustifyBridge.setVolume(volumeBeforeDuck)
                    }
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
        if (startedForeground && !isForeground) {
            // Satisfy Android 12+ startForeground() immediately without blocking the main thread on JNI.
            enterForeground(buildPlaceholderNotification(lastSnap?.nowPlaying))
        }
        when (intent?.action) {
            ACTION_TOGGLE -> scope.launch { RustifyBridge.togglePause().onSuccess(::refreshNotification) }
            ACTION_NEXT -> scope.launch { RustifyBridge.next().onSuccess(::refreshNotification) }
            ACTION_PREV -> scope.launch { RustifyBridge.previous().onSuccess(::refreshNotification) }
            else -> scope.launch {
                val snap = RustifyBridge.snapshot()
                refreshNotification(snap)
                if (snap.nowPlaying == null) {
                    stopForegroundCompat()
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        artLoadJob?.cancel()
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
        lastSnap = snap
        val track = snap.nowPlaying
        if (track == null) {
            artLoadJob?.cancel()
            loadingArtUrl = null
            abandonFocus()
            mediaSession.isActive = false
            if (isForeground) {
                stopForegroundCompat()
            } else {
                runCatching { getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID) }
            }
            stopSelf()
            return
        }

        if (!mediaSession.isActive) mediaSession.isActive = true
        if (snap.isOn && !snap.isRemote) {
            requestFocus()
        } else if (snap.isRemote && hasAudioFocus) {
            abandonFocus()
        }

        val url = track.artUrl
        val art = if (url != null && url == cachedArtUrl) cachedArtBitmap else null
        postMediaAndNotification(snap, track, art)

        if (url != null && url != cachedArtUrl && url != loadingArtUrl) {
            artLoadJob?.cancel()
            loadingArtUrl = url
            artLoadJob = scope.launch {
                val bmp = loadArtBitmap(url)
                if (loadingArtUrl == url) loadingArtUrl = null
                if (bmp != null && lastSnap?.nowPlaying?.artUrl == url) {
                    cachedArtUrl = url
                    cachedArtBitmap = bmp
                    val current = lastSnap ?: snap
                    val currentTrack = current.nowPlaying ?: track
                    postMediaAndNotification(current, currentTrack, bmp)
                }
            }
        } else if (url == null) {
            artLoadJob?.cancel()
            loadingArtUrl = null
            cachedArtUrl = null
            cachedArtBitmap = null
        }
    }

    private suspend fun loadArtBitmap(url: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val request = ImageRequest.Builder(this@PlaybackService)
                .data(url)
                .size(512)
                // Software bitmap is required for MediaSession / Notification Binder IPC.
                .allowHardware(false)
                .build()
            val result = imageLoader.execute(request) as? SuccessResult ?: return@runCatching null
            result.drawable.toBitmap()
        }.getOrNull()
    }

    private fun postMediaAndNotification(snap: PlayerSnapshot, track: Track, art: Bitmap?) {
        val metaBuilder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, track.title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, track.artists)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, track.albumName ?: "")
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, snap.durationMs)
        if (art != null) {
            metaBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, art)
            metaBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_DISPLAY_ICON, art)
        }
        mediaSession.setMetadata(metaBuilder.build())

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

        val notification = buildNotification(track, snap.isOn && !snap.isRemote, art)
        if (snap.isOn && !snap.isRemote) {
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
        val promoted = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        }.getOrDefault(false)
        if (promoted) {
            isForeground = true
        } else {
            runCatching { getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification) }
        }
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

    private fun buildNotification(track: Track, isOn: Boolean, art: Bitmap?): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        fun serviceAction(action: String, code: Int, foreground: Boolean = false): PendingIntent {
            val intent = Intent(this, PlaybackService::class.java)
                .setAction(action)
                .putExtra(EXTRA_FOREGROUND, foreground)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            return if (foreground && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(this, code, intent, flags)
            } else {
                PendingIntent.getService(this, code, intent, flags)
            }
        }

        val playPauseIcon = if (isOn) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val playPauseLabel = if (isOn) "Pause" else "Play"

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(track.title)
            .setContentText(track.artists)
            .setSubText(track.albumName)
            .setContentIntent(openIntent)
            .setOngoing(isOn)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, "Previous", serviceAction(ACTION_PREV, 1))
            .addAction(playPauseIcon, playPauseLabel, serviceAction(ACTION_TOGGLE, 2, foreground = !isOn))
            .addAction(android.R.drawable.ic_media_next, "Next", serviceAction(ACTION_NEXT, 3))
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
        if (art != null) {
            builder.setLargeIcon(art)
        }
        return builder.build()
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
            if (snap.nowPlaying != null && snap.isOn && !snap.isRemote) {
                intent.putExtra(EXTRA_FOREGROUND, true)
                runCatching { ContextCompat.startForegroundService(context, intent) }
            } else if (snap.nowPlaying != null) {
                runCatching { context.startService(intent) }
            }
        }
    }
}
