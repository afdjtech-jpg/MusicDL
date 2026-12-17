package com.personal.musicdl

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.abs

/**
 * Escucha el audio que suena DENTRO del teléfono (cualquier app que lo permita) durante unos segundos
 * y lo identifica con AudD. Si la app que suena bloquea la captura (silencio), usa el micrófono.
 * Se lanza desde el mosaico de Ajustes rápidos, el widget o el botón "Audio del teléfono".
 */
class CaptureService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var projection: MediaProjection? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannels(this)
        val code = intent?.getIntExtra(EXTRA_CODE, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
            else @Suppress("DEPRECATION") intent?.getParcelableExtra(EXTRA_DATA)
        val internal = code == Activity.RESULT_OK && data != null

        val notif = NotificationCompat.Builder(this, CH_LISTEN)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Escuchando…")
            .setContentText(if (internal) "Identificando lo que suena en el teléfono" else "Identificando con el micrófono")
            .setOngoing(true)
            .setProgress(0, 0, true)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 29) {
            if (internal) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else 0
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIF_LISTEN, notif, type) else startForeground(NOTIF_LISTEN, notif)

        if (internal) {
            val mpm = getSystemService(MediaProjectionManager::class.java)
            projection = mpm.getMediaProjection(code, data!!)
            projection?.registerCallback(object : MediaProjection.Callback() {}, Handler(Looper.getMainLooper()))
        }

        scope.launch {
            val result = runCatching { listenAndIdentify() }
            showResult(result)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private suspend fun listenAndIdentify(): RecognizedSong? {
        val token = Prefs(this).auddToken
        if (token.isBlank()) throw IllegalStateException("Falta tu token de AudD (Ajustes de MusicDL)")
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            throw IllegalStateException("MusicDL necesita permiso de micrófono/audio")

        var pcm = projection?.let { record(it, SECONDS) }
        if (pcm == null || isSilent(pcm)) pcm = record(null, SECONDS)   // la app bloquea la captura → micrófono
        val wav = File(cacheDir, "capture.wav")
        writeWav(wav, pcm, RATE)
        val song = Recognizer(this).identify(wav, token)
        if (song != null) {
            val p = Prefs(this)
            p.recognized = (listOf(song.query) + p.recognized.filter { it != song.query }).take(30)
        }
        return song
    }

    @Suppress("MissingPermission")
    private fun record(mp: MediaProjection?, seconds: Int): ByteArray {
        val fmt = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(RATE)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val builder = AudioRecord.Builder().setAudioFormat(fmt).setBufferSizeInBytes(min * 4)
        if (mp != null) {
            builder.setAudioPlaybackCaptureConfig(
                AudioPlaybackCaptureConfiguration.Builder(mp)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .build()
            )
        } else {
            builder.setAudioSource(MediaRecorder.AudioSource.MIC)
        }
        val rec = builder.build()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(min)
        val total = RATE * 2 * seconds
        try {
            rec.startRecording()
            while (out.size() < total) {
                val n = rec.read(buf, 0, buf.size)
                if (n < 0) break
                out.write(buf, 0, n)
            }
            rec.stop()
        } finally {
            rec.release()
        }
        return out.toByteArray()
    }

    private fun isSilent(pcm: ByteArray): Boolean {
        var peak = 0
        var i = 0
        while (i + 1 < pcm.size) {
            val v = (pcm[i].toInt() and 0xFF) or (pcm[i + 1].toInt() shl 8)
            peak = maxOf(peak, abs(v.toShort().toInt()))
            i += 2
        }
        return peak < 300
    }

    private fun writeWav(f: File, pcm: ByteArray, rate: Int) {
        RandomAccessFile(f, "rw").use { r ->
            r.setLength(0)
            fun le32(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte())
            fun le16(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte())
            r.write("RIFF".toByteArray()); r.write(le32(36 + pcm.size)); r.write("WAVE".toByteArray())
            r.write("fmt ".toByteArray()); r.write(le32(16)); r.write(le16(1)); r.write(le16(1))
            r.write(le32(rate)); r.write(le32(rate * 2)); r.write(le16(2)); r.write(le16(16))
            r.write("data".toByteArray()); r.write(le32(pcm.size)); r.write(pcm)
        }
    }

    private fun showResult(result: Result<RecognizedSong?>) {
        val song = result.getOrNull()
        val text: String; val title: String
        when {
            result.isFailure -> { title = "No se pudo reconocer"; text = result.exceptionOrNull()?.message ?: "Error" }
            song == null -> { title = "Canción no encontrada"; text = "Sube el volumen o inténtalo en otra parte de la canción" }
            else -> { title = "🎵 ${song.title}"; text = song.artist + (song.album?.let { " · $it" } ?: "") }
        }
        val open = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .apply { if (song != null) putExtra(MainActivity.EXTRA_SEARCH, song.query) }
        val pi = PendingIntent.getActivity(this, 7, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n: Notification = NotificationCompat.Builder(this, CH_RESULT)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .apply { if (song != null) addAction(0, "Ver y descargar", pi) }
            .build()
        getSystemService(NotificationManager::class.java).notify(NOTIF_RESULT, n)
    }

    override fun onDestroy() {
        projection?.stop()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        private const val RATE = 16000
        private const val SECONDS = 10
        private const val CH_LISTEN = "listen"
        private const val CH_RESULT = "result"
        private const val NOTIF_LISTEN = 41
        private const val NOTIF_RESULT = 42

        fun createChannels(ctx: Context) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CH_LISTEN, "Escuchando", NotificationManager.IMPORTANCE_LOW))
            nm.createNotificationChannel(NotificationChannel(CH_RESULT, "Canción reconocida", NotificationManager.IMPORTANCE_HIGH))
        }
    }
}
