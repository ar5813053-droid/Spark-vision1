package com.skvision.app.music

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import com.skvision.app.MainActivity
import org.json.JSONArray
import org.json.JSONObject

class MusicPlaybackService : Service(), MediaPlayer.OnCompletionListener, MediaPlayer.OnErrorListener {
    inner class LocalBinder : Binder() {
        fun getService(): MusicPlaybackService = this@MusicPlaybackService
    }

    private val binder = LocalBinder()
    private var player: MediaPlayer? = null
    private var session: MediaSessionCompat? = null
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null

    private val queue = ArrayList<Long>()
    private var index = 0
    private var shuffle = false
    private var repeatMode = 0 // 0 off, 1 one, 2 all
    private var playing = false
    private var currentId: Long = -1

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        session = MediaSessionCompat(this, "SparkMusic").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() { play() }
                override fun onPause() { pause() }
                override fun onSkipToNext() { next() }
                override fun onSkipToPrevious() { previous() }
                override fun onSeekTo(pos: Long) { seek(pos) }
                override fun onStop() { stopPlayback() }
            })
            isActive = true
        }
        ensureChannel()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "PLAY" -> play()
            "PAUSE" -> pause()
            "NEXT" -> next()
            "PREV" -> previous()
            "STOP" -> stopPlayback()
        }
        return START_STICKY
    }

    fun setQueue(ids: List<Long>, startIndex: Int = 0) {
        queue.clear()
        queue.addAll(ids)
        index = startIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))
    }

    fun addToQueue(id: Long) { if (!queue.contains(id)) queue.add(id) }
    fun clearQueue() { queue.clear(); index = 0 }
    fun setShuffle(on: Boolean) { shuffle = on }
    fun setRepeat(mode: Int) { repeatMode = mode.coerceIn(0, 2) }
    fun isPlaying(): Boolean = playing && player?.isPlaying == true
    fun position(): Long = try { player?.currentPosition?.toLong() ?: 0L } catch (_: Exception) { 0L }
    fun duration(): Long = try { player?.duration?.toLong() ?: 0L } catch (_: Exception) { 0L }
    fun currentTrackId(): Long = currentId
    fun queueIds(): List<Long> = queue.toList()
    fun shuffleOn(): Boolean = shuffle
    fun repeatMode(): Int = repeatMode

    fun playTrack(id: Long) {
        val ids = if (queue.isEmpty()) listOf(id) else queue
        if (!queue.contains(id)) {
            queue.clear()
            queue.add(id)
            index = 0
        } else {
            index = queue.indexOf(id).coerceAtLeast(0)
        }
        loadAndPlay(id)
    }

    fun play() {
        val p = player
        if (p != null) {
            requestFocus()
            p.start()
            playing = true
            updateSession()
            startFg()
            return
        }
        if (queue.isNotEmpty()) loadAndPlay(queue[index])
    }

    fun pause() {
        try { player?.pause() } catch (_: Exception) {}
        playing = false
        updateSession()
        startFg()
    }

    fun stopPlayback() {
        try { player?.stop() } catch (_: Exception) {}
        try { player?.release() } catch (_: Exception) {}
        player = null
        playing = false
        updateSession()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    fun next() {
        if (queue.isEmpty()) return
        if (shuffle && queue.size > 1) {
            index = (0 until queue.size).filter { it != index }.random()
        } else {
            index = (index + 1) % queue.size
        }
        loadAndPlay(queue[index])
    }

    fun previous() {
        if (queue.isEmpty()) return
        if (position() > 3000) {
            seek(0)
            return
        }
        index = if (index <= 0) queue.size - 1 else index - 1
        loadAndPlay(queue[index])
    }

    fun seek(ms: Long) {
        try { player?.seekTo(ms.toInt()) } catch (_: Exception) {}
        updateSession()
    }

    private fun loadAndPlay(id: Long) {
        val track = MusicLibrary.findById(this, id) ?: return
        try { player?.reset() } catch (_: Exception) {}
        try { player?.release() } catch (_: Exception) {}
        currentId = id
        player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            setOnCompletionListener(this@MusicPlaybackService)
            setOnErrorListener(this@MusicPlaybackService)
            setDataSource(applicationContext, android.net.Uri.parse(track.uri))
            prepare()
            requestFocus()
            start()
        }
        playing = true
        updateSession()
        startFg()
    }

    override fun onCompletion(mp: MediaPlayer?) {
        when (repeatMode) {
            1 -> loadAndPlay(currentId)
            2 -> next()
            else -> {
                if (index < queue.size - 1 || shuffle) next()
                else {
                    playing = false
                    updateSession()
                }
            }
        }
    }

    override fun onError(mp: MediaPlayer?, what: Int, extra: Int): Boolean {
        playing = false
        updateSession()
        return true
    }

    private fun requestFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener { }
                .build()
            focusRequest = req
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
    }

    private fun updateSession() {
        val track = MusicLibrary.findById(this, currentId)
        val state = if (playing) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
        session?.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackStateCompat.ACTION_SEEK_TO or PlaybackStateCompat.ACTION_STOP
                )
                .setState(state, position(), 1f)
                .build()
        )
        if (track != null) {
            session?.setMetadata(
                MediaMetadataCompat.Builder()
                    .putString(MediaMetadataCompat.METADATA_KEY_TITLE, track.title)
                    .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, track.artist)
                    .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, track.album)
                    .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, track.durationMs)
                    .build()
            )
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel("spark_music", "Spark Music", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun startFg() {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val track = MusicLibrary.findById(this, currentId)
        val title = track?.title ?: "Spark Music"
        val artist = track?.artist ?: ""
        val n: Notification = NotificationCompat.Builder(this, "spark_music")
            .setContentTitle(title)
            .setContentText(artist)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(open)
            .setOngoing(playing)
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(session?.sessionToken)
            )
            .build()
        startForeground(42, n)
    }

    fun stateJson(): String {
        val track = MusicLibrary.findById(this, currentId)
        return JSONObject().apply {
            put("playing", isPlaying())
            put("id", currentId)
            put("position", position())
            put("duration", duration())
            put("shuffle", shuffle)
            put("repeat", repeatMode)
            put("queue", JSONArray(queue))
            if (track != null) {
                put("title", track.title)
                put("artist", track.artist)
                put("album", track.album)
                put("albumId", track.albumId)
                put("art", MusicLibrary.albumArtUri(track.albumId))
            }
        }.toString()
    }

    override fun onDestroy() {
        try { player?.release() } catch (_: Exception) {}
        player = null
        session?.release()
        session = null
        super.onDestroy()
    }
}
