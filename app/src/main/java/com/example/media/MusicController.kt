package com.example.media

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.example.core.database.MediaDao
import com.example.core.database.MediaItemEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
    val pitch: Float = 1.0f,
    val volume: Float = 1.0f,
    val sleepTimerRemainingSec: Int = 0,
    val eqEnabled: Boolean = true,
    val eqPreset: String = "Normal",
    val bandFactors: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    val loudnessGain: Int = 0,
    val skipSilence: Boolean = false,
    val isMuted: Boolean = false,
    val audioEffectsSupported: Boolean = false,
    val errorMessage: String? = null
)

@OptIn(UnstableApi::class)
class MusicController(
    context: Context,
    private val mediaDao: MediaDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val player: ExoPlayer = run {
        val appCtx = context.applicationContext
        ExoPlayer.Builder(appCtx)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    private val _state = MutableStateFlow(MusicPlayerState())
    val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

    private val fxEngine = AudioEffectsEngine()
    private var tickerJob: Job? = null
    private var sleepJob: Job? = null
    private var lastVolume: Float = 1f

    val eqPresets: List<String> = AudioGenres.NAMES

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.value = _state.value.copy(
                    isPlaying = isPlaying,
                    errorMessage = if (isPlaying) null else _state.value.errorMessage
                )
                if (isPlaying) startTicker() else stopTicker()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val uri = mediaItem?.mediaId ?: return
                val track = _state.value.queue.find { it.uri == uri }
                val rawDur = player.duration
                _state.value = _state.value.copy(
                    currentTrack = track,
                    positionMs = 0L,
                    durationMs = if (rawDur > 0L) rawDur else (track?.durationMs ?: 0L),
                    errorMessage = null
                )
                track?.let {
                    scope.launch(Dispatchers.IO) {
                        runCatching { mediaDao.updatePlayback(it.uri, 0L, System.currentTimeMillis(), 1) }
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val rawDur = player.duration
                    if (rawDur > 0L) {
                        _state.value = _state.value.copy(durationMs = rawDur, errorMessage = null)
                    } else {
                        _state.value = _state.value.copy(errorMessage = null)
                    }
                    attachAudioEffects()
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                stopTicker()
                _state.value = _state.value.copy(
                    isPlaying = false,
                    errorMessage = "Gagal memutar audio: file tidak dapat diakses atau format tidak didukung."
                )
            }
        })
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    private fun attachAudioEffects() {
        val s = _state.value
        val supported = fxEngine.attach(
            audioSessionId = player.audioSessionId,
            presetName = s.eqPreset,
            bass = s.bassBoost,
            virtualizer = s.virtualizer,
            loudness = s.loudnessGain,
            enabled = s.eqEnabled,
            customBands = s.bandFactors
        )
        _state.value = _state.value.copy(audioEffectsSupported = supported)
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
            runCatching { mediaDao.updatePlayback(chosen.uri, 0L, System.currentTimeMillis(), 1) }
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
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
            }
            _state.value = _state.value.copy(errorMessage = null)
            player.play()
        }
    }

    fun seekTo(ms: Long) {
        val clamped = ms.coerceAtLeast(0L)
        player.seekTo(clamped)
        _state.value = _state.value.copy(positionMs = clamped)
    }

    fun seekBy(deltaMs: Long) {
        val target = (player.currentPosition + deltaMs).coerceIn(0L, player.duration.coerceAtLeast(0L))
        seekTo(target)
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
        val clamped = speed.coerceIn(0.5f, 2.5f)
        player.playbackParameters = PlaybackParameters(clamped, _state.value.pitch)
        _state.value = _state.value.copy(playbackSpeed = clamped)
    }

    fun setPitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.6f, 1.5f)
        player.playbackParameters = PlaybackParameters(_state.value.playbackSpeed, clamped)
        _state.value = _state.value.copy(pitch = clamped)
    }

    fun setVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        player.volume = clamped
        if (clamped > 0f) lastVolume = clamped
        _state.value = _state.value.copy(volume = clamped, isMuted = clamped == 0f)
    }

    fun setSkipSilence(enabled: Boolean) {
        player.skipSilenceEnabled = enabled
        _state.value = _state.value.copy(skipSilence = enabled)
    }

    fun toggleMute() {
        val nowMuted = !_state.value.isMuted
        if (nowMuted) {
            lastVolume = player.volume.coerceAtLeast(0.1f)
            player.volume = 0f
            _state.value = _state.value.copy(isMuted = true, volume = 0f)
        } else {
            player.volume = lastVolume
            _state.value = _state.value.copy(isMuted = false, volume = lastVolume)
        }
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

    fun setEqEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(eqEnabled = enabled)
        fxEngine.setEnabled(enabled)
    }

    fun selectGenre(presetName: String) {
        val preset = AudioGenres.find(presetName)
        _state.value = _state.value.copy(
            eqEnabled = true,
            eqPreset = preset.name,
            bandFactors = preset.bandFactors,
            bassBoost = preset.defaultBass,
            virtualizer = preset.defaultVirtualizer,
            loudnessGain = preset.defaultLoudness
        )
        fxEngine.setEnabled(true)
        fxEngine.applyBands(preset.bandFactors)
        fxEngine.setBassBoost(preset.defaultBass)
        fxEngine.setVirtualizer(preset.defaultVirtualizer)
        fxEngine.setLoudnessGain(preset.defaultLoudness)
    }

    fun setBandFactor(bandIndex: Int, factor: Float) {
        val clamped = factor.coerceIn(-1f, 1f)
        val updated = _state.value.bandFactors.toMutableList()
        while (updated.size <= bandIndex) updated.add(0f)
        updated[bandIndex] = clamped
        _state.value = _state.value.copy(eqPreset = "Custom", bandFactors = updated, eqEnabled = true)
        fxEngine.setEnabled(true)
        fxEngine.setBandFactor(bandIndex, clamped)
    }

    fun applyEqualizerPreset(presetName: String) {
        val preset = AudioGenres.find(presetName)
        _state.value = _state.value.copy(eqEnabled = true, eqPreset = presetName, bandFactors = preset.bandFactors)
        fxEngine.setEnabled(true)
        fxEngine.applyBands(preset.bandFactors)
    }

    fun setBassBoost(strength: Int) {
        val v = strength.coerceIn(0, 1000)
        _state.value = _state.value.copy(bassBoost = v)
        fxEngine.setBassBoost(v)
    }

    fun setVirtualizer(strength: Int) {
        val v = strength.coerceIn(0, 1000)
        _state.value = _state.value.copy(virtualizer = v)
        fxEngine.setVirtualizer(v)
    }

    fun setLoudnessGain(gainMb: Int) {
        val v = gainMb.coerceIn(0, 1000)
        _state.value = _state.value.copy(loudnessGain = v)
        fxEngine.setLoudnessGain(v)
    }

    fun resetAudioEffects() {
        val flat = listOf(0f, 0f, 0f, 0f, 0f)
        player.playbackParameters = PlaybackParameters(1.0f, 1.0f)
        fxEngine.setEnabled(false)
        fxEngine.applyBands(flat)
        fxEngine.setBassBoost(0)
        fxEngine.setVirtualizer(0)
        fxEngine.setLoudnessGain(0)
        _state.value = _state.value.copy(
            playbackSpeed = 1.0f,
            pitch = 1.0f,
            eqPreset = "Normal",
            bandFactors = flat,
            bassBoost = 0,
            virtualizer = 0,
            loudnessGain = 0
        )
    }

    fun removeFromQueue(uri: String) {
        val currentQueue = _state.value.queue.toMutableList()
        val idx = currentQueue.indexOfFirst { it.uri == uri }
        if (idx >= 0) {
            val wasCurrent = _state.value.currentTrack?.uri == uri
            currentQueue.removeAt(idx)
            player.removeMediaItem(idx)
            if (currentQueue.isEmpty()) {
                _state.value = _state.value.copy(queue = emptyList())
                stopAndClear()
            } else {
                val activeTrack = if (wasCurrent) {
                    currentQueue.getOrNull(player.currentMediaItemIndex) ?: currentQueue.first()
                } else {
                    _state.value.currentTrack
                }
                _state.value = _state.value.copy(
                    queue = currentQueue,
                    currentTrack = activeTrack,
                    durationMs = if (wasCurrent) (activeTrack?.durationMs ?: 0L) else _state.value.durationMs
                )
            }
        }
    }

    fun stopAndClear() {
        player.stop()
        player.clearMediaItems()
        stopTicker()
        _state.value = _state.value.copy(currentTrack = null, isPlaying = false, positionMs = 0L, durationMs = 0L, errorMessage = null)
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                val rawDur = player.duration
                _state.value = _state.value.copy(
                    positionMs = player.currentPosition.coerceAtLeast(0L),
                    durationMs = if (rawDur > 0L) rawDur else _state.value.durationMs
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
        fxEngine.release()
        player.release()
        scope.cancel()
    }
}
