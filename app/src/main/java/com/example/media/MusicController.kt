package com.example.media

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.core.database.MediaDao
import com.example.core.database.MediaItemEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class MusicPlayerState(
    val currentTrack: MediaItemEntity? = null,
    val queue: List<MediaItemEntity> = emptyList(),
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingSec: Int = 0,
    val eqPreset: String = "Normal",
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    val audioEffectsSupported: Boolean = false
)

class MusicController(
    context: Context,
    private val mediaDao: MediaDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .setUsage(C.USAGE_MEDIA)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private val _state = MutableStateFlow(MusicPlayerState())
    val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

    private var equalizer: Equalizer? = null
    private var bassBoostFx: BassBoost? = null
    private var virtualizerFx: Virtualizer? = null
    private var tickerJob: Job? = null
    private var sleepJob: Job? = null

    val eqPresets = listOf("Normal", "Bass Boost", "Rock", "Pop", "Jazz", "Classical", "Electronic", "Vocal", "Custom")

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.value = _state.value.copy(isPlaying = isPlaying)
                if (isPlaying) startTicker() else stopTicker()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val uri = mediaItem?.mediaId ?: return
                val track = _state.value.queue.find { it.uri == uri }
                _state.value = _state.value.copy(
                    currentTrack = track,
                    positionMs = 0L,
                    durationMs = player.duration.coerceAtLeast(track?.durationMs ?: 0L)
                )
                track?.let {
                    scope.launch(Dispatchers.IO) {
                        mediaDao.updatePlayback(it.uri, 0L, System.currentTimeMillis(), 1)
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    _state.value = _state.value.copy(durationMs = player.duration.coerceAtLeast(0L))
                    attachAudioEffects()
                }
            }
        })
    }

    private fun attachAudioEffects() {
        val sessionId = player.audioSessionId
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
        if (equalizer != null) return
        runCatching {
            equalizer = Equalizer(0, sessionId).apply { enabled = true }
            bassBoostFx = BassBoost(0, sessionId).apply { enabled = true }
            virtualizerFx = Virtualizer(0, sessionId).apply { enabled = true }
            _state.value = _state.value.copy(audioEffectsSupported = true)
            applyEqualizerPreset(_state.value.eqPreset)
        }.onFailure {
            _state.value = _state.value.copy(audioEffectsSupported = false)
        }
    }

    fun playQueue(tracks: List<MediaItemEntity>, startIndex: Int = 0, shuffle: Boolean? = null) {
        if (tracks.isEmpty()) return
        val orderedTracks = if (shuffle == true) tracks.shuffled() else tracks
        val safeIndex = if (shuffle == true) 0 else startIndex.coerceIn(0, orderedTracks.lastIndex)
        val mediaItems = orderedTracks.map { track ->
            MediaItem.Builder()
                .setMediaId(track.uri)
                .setUri(Uri.parse(track.uri))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(track.displayName)
                        .setArtist(track.artist.ifBlank { "Unknown Artist" })
                        .setAlbumTitle(track.album.ifBlank { "LEMBATA PRIME" })
                        .build()
                )
                .build()
        }
        if (shuffle != null) {
            player.shuffleModeEnabled = shuffle
        }
        _state.value = _state.value.copy(
            queue = orderedTracks,
            currentTrack = orderedTracks[safeIndex],
            durationMs = orderedTracks[safeIndex].durationMs,
            shuffleEnabled = player.shuffleModeEnabled
        )
        player.setMediaItems(mediaItems, safeIndex, 0L)
        player.prepare()
        player.play()
        val chosen = orderedTracks[safeIndex]
        scope.launch(Dispatchers.IO) {
            mediaDao.updatePlayback(chosen.uri, 0L, System.currentTimeMillis(), 1)
        }
    }

    fun setShuffleEnabled(enabled: Boolean) {
        player.shuffleModeEnabled = enabled
        _state.value = _state.value.copy(shuffleEnabled = enabled)
    }

    fun setRepeatMode(mode: Int) {
        player.repeatMode = mode
        _state.value = _state.value.copy(repeatMode = mode)
    }

    fun togglePlayPause() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun seekTo(ms: Long) {
        player.seekTo(ms.coerceAtLeast(0L))
        _state.value = _state.value.copy(positionMs = ms.coerceAtLeast(0L))
    }

    fun next() {
        if (player.hasNextMediaItem()) player.seekToNextMediaItem()
        else if (player.mediaItemCount > 1 && player.repeatMode == Player.REPEAT_MODE_ALL) player.seekTo(0, 0L)
    }

    fun previous() {
        if (player.currentPosition > 3000L) player.seekTo(0L)
        else if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem()
    }

    fun toggleShuffle() {
        setShuffleEnabled(!player.shuffleModeEnabled)
    }

    fun cycleRepeatMode() {
        val next = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        setRepeatMode(next)
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 4.0f)
        player.playbackParameters = PlaybackParameters(clamped)
        _state.value = _state.value.copy(playbackSpeed = clamped)
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            _state.value = _state.value.copy(sleepTimerRemainingSec = 0)
            return
        }
        var remaining = minutes * 60
        _state.value = _state.value.copy(sleepTimerRemainingSec = remaining)
        sleepJob = scope.launch {
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining--
                _state.value = _state.value.copy(sleepTimerRemainingSec = remaining)
            }
            if (remaining <= 0) {
                player.pause()
            }
        }
    }

    fun applyEqualizerPreset(presetName: String) {
        _state.value = _state.value.copy(eqPreset = presetName)
        val eq = equalizer ?: return
        runCatching {
            val bands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val max = range[1].toInt()
            val profile = when (presetName) {
                "Bass Boost" -> listOf(0.8f, 0.6f, 0.1f, 0f, 0.1f)
                "Rock" -> listOf(0.6f, 0.3f, -0.1f, 0.3f, 0.6f)
                "Pop" -> listOf(-0.1f, 0.3f, 0.6f, 0.3f, -0.1f)
                "Jazz" -> listOf(0.4f, 0.2f, -0.2f, 0.2f, 0.4f)
                "Classical" -> listOf(0.5f, 0.3f, -0.1f, 0.3f, 0.5f)
                "Electronic" -> listOf(0.7f, 0.4f, 0.0f, 0.4f, 0.7f)
                "Vocal" -> listOf(-0.3f, -0.1f, 0.5f, 0.5f, 0.1f)
                else -> listOf(0f, 0f, 0f, 0f, 0f)
            }
            for (b in 0 until bands) {
                val factor = profile.getOrElse(b) { 0f }
                eq.setBandLevel(b.toShort(), (max * factor).toInt().toShort())
            }
        }
    }

    fun setBassBoost(strength: Int) {
        val v = strength.coerceIn(0, 1000)
        _state.value = _state.value.copy(bassBoost = v)
        runCatching { bassBoostFx?.setStrength(v.toShort()) }
    }

    fun setVirtualizer(strength: Int) {
        val v = strength.coerceIn(0, 1000)
        _state.value = _state.value.copy(virtualizer = v)
        runCatching { virtualizerFx?.setStrength(v.toShort()) }
    }

    fun removeFromQueue(uri: String) {
        val currentQueue = _state.value.queue.toMutableList()
        val idx = currentQueue.indexOfFirst { it.uri == uri }
        if (idx >= 0) {
            currentQueue.removeAt(idx)
            player.removeMediaItem(idx)
            _state.value = _state.value.copy(queue = currentQueue)
        }
    }

    fun stopAndClear() {
        player.stop()
        player.clearMediaItems()
        stopTicker()
        _state.value = _state.value.copy(currentTrack = null, isPlaying = false, positionMs = 0L)
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                _state.value = _state.value.copy(
                    positionMs = player.currentPosition.coerceAtLeast(0L),
                    durationMs = player.duration.coerceAtLeast(_state.value.durationMs)
                )
                delay(400L)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    fun release() {
        stopTicker()
        sleepJob?.cancel()
        runCatching { equalizer?.release() }
        runCatching { bassBoostFx?.release() }
        runCatching { virtualizerFx?.release() }
        player.release()
    }
}
