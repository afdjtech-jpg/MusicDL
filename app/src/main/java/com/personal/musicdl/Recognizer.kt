package com.personal.musicdl

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class RecognizedSong(
    val title: String,
    val artist: String,
    val album: String?,
    val releaseDate: String?,
    val coverUrl: String?,
) {
    val query get() = "$artist - $title"
}

/** Graba un fragmento con el micrófono y lo identifica con la API de AudD (https://audd.io). */
class Recognizer(private val context: Context) {

    private val http = OkHttpClient.Builder()
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    /** Graba [seconds] segundos en AAC/M4A. Requiere permiso RECORD_AUDIO concedido. */
    suspend fun record(seconds: Int, onTick: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        val out = File(context.cacheDir, "sample.m4a").apply { delete() }
        @Suppress("DEPRECATION")
        val rec = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
        try {
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setAudioSamplingRate(44100)
            rec.setAudioEncodingBitRate(128_000)
            rec.setAudioChannels(1)
            rec.setOutputFile(out.absolutePath)
            rec.prepare()
            rec.start()
            for (left in seconds downTo 1) {
                withContext(Dispatchers.Main) { onTick(left) }
                delay(1000)
            }
            rec.stop()
        } finally {
            rec.release()
        }
        out
    }

    /** Devuelve la canción, o null si AudD no la reconoce. Lanza excepción si hay error de API/red. */
    suspend fun identify(sample: File, apiToken: String): RecognizedSong? = withContext(Dispatchers.IO) {
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("api_token", apiToken)
            .addFormDataPart("return", "spotify,apple_music")
            .addFormDataPart("file", sample.name, sample.asRequestBody((if (sample.extension == "wav") "audio/wav" else "audio/mp4").toMediaType()))
            .build()
        val req = Request.Builder().url("https://api.audd.io/").post(body).build()
        val text = http.newCall(req).execute().use { it.body?.string().orEmpty() }
        val json = JSONObject(text)
        if (json.optString("status") != "success") {
            val err = json.optJSONObject("error")
            throw IllegalStateException(err?.optString("error_message") ?: "Error de AudD: $text")
        }
        val r = json.optJSONObject("result") ?: return@withContext null
        val cover = r.optJSONObject("spotify")?.optJSONObject("album")
            ?.optJSONArray("images")?.optJSONObject(0)?.optString("url")
            ?: r.optJSONObject("apple_music")?.optJSONObject("artwork")?.optString("url")
                ?.replace("{w}", "300")?.replace("{h}", "300")
        RecognizedSong(
            title = r.optString("title"),
            artist = r.optString("artist"),
            album = r.optString("album").ifBlank { null },
            releaseDate = r.optString("release_date").ifBlank { null },
            coverUrl = cover,
        )
    }
}
