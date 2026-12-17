package com.personal.musicdl

import android.content.Context
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource

/** Reproductor de vídeo de YouTube dentro de la app (streaming directo, sin descargar). */
@OptIn(UnstableApi::class)
class VideoSession(context: Context) {

    val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext).build()

    var info by mutableStateOf<StreamInfo?>(null); private set
    var quality by mutableStateOf(720); private set
    var audioOnly by mutableStateOf(false); private set
    var loop by mutableStateOf(false); private set
    var speed by mutableStateOf(1f); private set
    var error by mutableStateOf<String?>(null); private set

    init {
        player.addListener(object : Player.Listener {
            override fun onPlayerError(e: PlaybackException) {
                error = "No se pudo reproducir: ${e.errorCodeName}"
            }
        })
    }

    fun load(stream: StreamInfo, startQuality: Int = quality) {
        info = stream
        error = null
        quality = stream.heights.firstOrNull { it <= startQuality } ?: stream.heights.lastOrNull() ?: startQuality
        prepare(0L)
    }

    private fun source(f: StreamFormat): MediaSource {
        val ds = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(f.headers)
            .apply { f.headers["User-Agent"]?.let { setUserAgent(it) } }
        return ProgressiveMediaSource.Factory(ds).createMediaSource(MediaItem.fromUri(f.url))
    }

    private fun prepare(positionMs: Long) {
        val s = info ?: return
        val src: MediaSource = if (audioOnly) {
            val a = s.bestAudio() ?: s.pick(quality)?.first ?: return fail()
            source(a)
        } else {
            val (v, a) = s.pick(quality) ?: return fail()
            if (a == null) source(v) else MergingMediaSource(true, source(v), source(a))
        }
        player.setMediaSource(src)
        player.prepare()
        player.seekTo(positionMs)
        player.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.setPlaybackSpeed(speed)
        player.playWhenReady = true
    }

    private fun fail() { error = "No hay formatos reproducibles para este vídeo" }

    fun changeQuality(h: Int) {
        if (h == quality && !audioOnly) return
        quality = h; audioOnly = false
        prepare(player.currentPosition)
    }

    fun toggleAudioOnly() {
        audioOnly = !audioOnly
        prepare(player.currentPosition)
    }

    fun toggleLoop() {
        loop = !loop
        player.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    fun changeSpeed(v: Float) { speed = v; player.setPlaybackSpeed(v) }

    fun seekBy(ms: Long) {
        val d = player.duration.takeIf { it != C.TIME_UNSET } ?: Long.MAX_VALUE
        player.seekTo((player.currentPosition + ms).coerceIn(0, d))
    }

    fun stop() {
        player.stop()
        player.clearMediaItems()
        info = null
        error = null
    }

    fun release() = player.release()
}
