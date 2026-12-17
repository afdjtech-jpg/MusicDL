package com.personal.musicdl

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

data class Video(
    val id: String,
    val title: String,
    val channel: String,
    val durationSec: Int,
) {
    val url get() = "https://www.youtube.com/watch?v=$id"
    val thumb get() = "https://i.ytimg.com/vi/$id/mqdefault.jpg"
    val durationText get() = if (durationSec <= 0) "" else "%d:%02d".format(durationSec / 60, durationSec % 60)
}

/** Formatos reales disponibles ("mp5" no existe; para vídeo el estándar es MP4). */
enum class Format(val label: String, val isVideo: Boolean, val ext: String) {
    MP3("MP3 · audio (máx. calidad)", false, "mp3"),
    M4A("M4A · audio AAC (sin recodificar)", false, "m4a"),
    MP4_1080("MP4 · vídeo 1080p", true, "mp4"),
    MP4_720("MP4 · vídeo 720p", true, "mp4"),
    MP4_480("MP4 · vídeo 480p", true, "mp4"),
    MP4_360("MP4 · vídeo 360p", true, "mp4");

    fun applyTo(r: YoutubeDLRequest) {
        when (this) {
            MP3 -> r.addOption("-f", "bestaudio/best")
                .addOption("-x").addOption("--audio-format", "mp3").addOption("--audio-quality", "0")
                .addOption("--embed-metadata")
            M4A -> r.addOption("-f", "bestaudio[ext=m4a]/bestaudio/best")
                .addOption("-x").addOption("--audio-format", "m4a")
                .addOption("--embed-metadata")
            else -> {
                val h = name.substringAfter('_')
                r.addOption(
                    "-f",
                    "bv*[height<=$h][ext=mp4]+ba[ext=m4a]/bv*[height<=$h]+ba/b[height<=$h]/b"
                ).addOption("--merge-output-format", "mp4")
                    .addOption("--embed-metadata")
            }
        }
    }
}

/** Búsqueda y descarga usando yt-dlp + ffmpeg embebidos (youtubedl-android). */
class Downloader(private val context: Context) {

    private val ydl = YoutubeDL.getInstance()

    /** La primera vez descomprime Python y ffmpeg (tarda unos segundos). */
    suspend fun init() = withContext(Dispatchers.IO) {
        ydl.init(context)
        FFmpeg.getInstance().init(context)
    }

    /** yt-dlp se rompe a menudo cuando YouTube cambia; actualizarlo suele arreglarlo. */
    suspend fun update(): String = withContext(Dispatchers.IO) {
        val status = ydl.updateYoutubeDL(context, YoutubeDL.UpdateChannel.STABLE)
        "${status?.name ?: "?"} · yt-dlp ${ydl.versionName(context) ?: ""}"
    }

    suspend fun version(): String? = withContext(Dispatchers.IO) { ydl.versionName(context) }

    suspend fun search(query: String, max: Int = 10): List<Video> = withContext(Dispatchers.IO) {
        val req = YoutubeDLRequest("ytsearch$max:$query")
            .addOption("--flat-playlist")
            .addOption("-J")
        val json = JSONObject(ydl.execute(req).out)
        val entries = json.optJSONArray("entries") ?: return@withContext emptyList()
        (0 until entries.length()).mapNotNull { i ->
            val e = entries.optJSONObject(i) ?: return@mapNotNull null
            val id = e.optString("id").ifBlank { return@mapNotNull null }
            Video(
                id = id,
                title = e.optString("title"),
                channel = e.optString("channel").ifBlank { e.optString("uploader") },
                durationSec = e.optDouble("duration", 0.0).toInt(),
            )
        }.distinctBy { it.id }
    }

    /** Obtiene título/canal de un enlace directo de YouTube. */
    suspend fun info(url: String): Video = withContext(Dispatchers.IO) {
        val i = ydl.getInfo(YoutubeDLRequest(url).addOption("--no-playlist"))
        Video(i.id ?: url, i.title ?: url, i.uploader ?: "", i.duration)
    }

    /**
     * Descarga al caché y luego copia a Música/MusicDL o Películas/MusicDL.
     * Devuelve el nombre del archivo guardado.
     */
    suspend fun download(
        video: Video,
        format: Format,
        processId: String,
        onProgress: (Float, String) -> Unit,
    ): String = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "dl").apply { deleteRecursively(); mkdirs() }
        val req = YoutubeDLRequest(video.url)
            .addOption("--no-playlist")
            .addOption("--no-mtime")
            .addOption("-o", dir.absolutePath + "/%(title).150B.%(ext)s")
        format.applyTo(req)
        ydl.execute(req, processId, false) { progress, _, line -> onProgress(progress, line) }

        val file = dir.listFiles()
            ?.filter { it.isFile && it.extension.equals(format.ext, true) }
            ?.maxByOrNull { it.lastModified() }
            ?: dir.listFiles()?.filter { it.isFile }?.maxByOrNull { it.length() }
            ?: error("yt-dlp no generó ningún archivo")
        saveToMediaStore(file, format.isVideo)
        file.delete()
        file.name
    }

    fun cancel(processId: String) = ydl.destroyProcessById(processId)

    private fun saveToMediaStore(file: File, isVideo: Boolean): Uri {
        val mime = when (file.extension.lowercase()) {
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "mp4" -> "video/mp4"
            "webm" -> if (isVideo) "video/webm" else "audio/webm"
            else -> if (isVideo) "video/*" else "audio/*"
        }
        val collection = if (isVideo)
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        else
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, if (isVideo) "Movies/MusicDL" else "Music/MusicDL")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(collection, values) ?: error("No se pudo crear el archivo de destino")
        resolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return uri
    }
}
