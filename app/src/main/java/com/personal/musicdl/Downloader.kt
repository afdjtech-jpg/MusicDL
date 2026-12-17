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
    val views: Long = 0,
) {
    val url get() = "https://www.youtube.com/watch?v=$id"
    val thumb get() = "https://i.ytimg.com/vi/$id/hqdefault.jpg"
    val durationText get() = if (durationSec <= 0) "" else formatDuration(durationSec * 1000L)
    val viewsText get() = formatCount(views)
}

fun formatCount(n: Long): String = when {
    n <= 0 -> ""
    n >= 1_000_000_000 -> "%.1f mil M vistas".format(n / 1e9)
    n >= 1_000_000 -> "%.1f M vistas".format(n / 1e6)
    n >= 1_000 -> "%d k vistas".format(n / 1000)
    else -> "$n vistas"
}

/** Un formato de YouTube (pista de vídeo o de audio) obtenido con yt-dlp -J. */
data class StreamFormat(
    val url: String,
    val height: Int,
    val ext: String,
    val vcodec: String,
    val acodec: String,
    val bitrate: Double,
    val headers: Map<String, String>,
) {
    val hasVideo get() = vcodec != "none" && vcodec.isNotBlank()
    val hasAudio get() = acodec != "none" && acodec.isNotBlank()
}

/** Información completa de un vídeo para reproducirlo en la app. */
data class StreamInfo(
    val video: Video,
    val description: String,
    val likes: Long,
    val uploadDate: String,
    val formats: List<StreamFormat>,
) {
    /** Alturas de vídeo disponibles (p. ej. 1080, 720, 480, 360). */
    val heights: List<Int> get() = formats.filter { it.hasVideo }.map { it.height }.filter { it > 0 }.distinct().sortedDescending()

    /** Elige vídeo (sin audio) ≤ maxHeight, preferiendo H.264/MP4, y el mejor audio M4A. */
    fun pick(maxHeight: Int): Pair<StreamFormat, StreamFormat?>? {
        val videoOnly = formats.filter { it.hasVideo && !it.hasAudio && it.height in 1..maxHeight && !it.url.contains(".m3u8") }
        val v = videoOnly.sortedWith(
            compareByDescending<StreamFormat> { it.height }
                .thenByDescending { it.vcodec.startsWith("avc") }
                .thenByDescending { it.bitrate }
        ).firstOrNull()
        val a = formats.filter { it.hasAudio && !it.hasVideo && !it.url.contains(".m3u8") }
            .sortedWith(compareByDescending<StreamFormat> { it.ext == "m4a" }.thenByDescending { it.bitrate })
            .firstOrNull()
        if (v != null && a != null) return v to a
        // Alternativa: formato progresivo con audio y vídeo juntos
        val muxed = formats.filter { it.hasVideo && it.hasAudio && it.height <= maxHeight && !it.url.contains(".m3u8") }
            .maxByOrNull { it.height } ?: return null
        return muxed to null
    }

    fun bestAudio(): StreamFormat? = formats.filter { it.hasAudio && !it.hasVideo && !it.url.contains(".m3u8") }
        .sortedWith(compareByDescending<StreamFormat> { it.ext == "m4a" }.thenByDescending { it.bitrate })
        .firstOrNull()
}

/** Formatos reales disponibles ("mp5" no existe; para vídeo el estándar es MP4). */
enum class Format(val label: String, val isVideo: Boolean, val ext: String) {
    MP3("MP3 · audio 320 kbps", false, "mp3"),
    M4A("M4A · audio AAC original", false, "m4a"),
    MP4_1080("MP4 · 1080p Full HD", true, "mp4"),
    MP4_720("MP4 · 720p HD", true, "mp4"),
    MP4_480("MP4 · 480p", true, "mp4"),
    MP4_360("MP4 · 360p", true, "mp4");

    /** Altura de vídeo de este formato (null si es audio). */
    val height: Int? get() = if (isVideo) name.substringAfter('_').toInt() else null

    fun applyTo(r: YoutubeDLRequest) {
        when (this) {
            MP3 -> r.addOption("-f", "bestaudio/best")
                .addOption("-x").addOption("--audio-format", "mp3").addOption("--audio-quality", "0")
                .addOption("--embed-thumbnail").addOption("--convert-thumbnails", "jpg")
            M4A -> r.addOption("-f", "bestaudio[ext=m4a]/bestaudio/best")
                .addOption("-x").addOption("--audio-format", "m4a")
            else -> {
                val h = name.substringAfter('_')
                r.addOption(
                    "-f",
                    "bv*[height<=$h][ext=mp4]+ba[ext=m4a]/bv*[height<=$h]+ba/b[height<=$h]/b"
                ).addOption("--merge-output-format", "mp4")
            }
        }
        r.addOption("--embed-metadata")
        // "Artista - Título" en el nombre del vídeo → etiquetas artista/título
        r.addOption("--parse-metadata", "title:(?P<artist>.+?) - (?P<title>.+)")
    }
}

/** Búsqueda, reproducción y descarga usando yt-dlp + ffmpeg embebidos (youtubedl-android). */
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
        val msg = if (status == YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE) "ya estaba al día" else "actualizado"
        "$msg · yt-dlp ${ydl.versionName(context) ?: ""}"
    }

    suspend fun version(): String? = withContext(Dispatchers.IO) { ydl.versionName(context) }

    suspend fun search(query: String, max: Int = 20): List<Video> = withContext(Dispatchers.IO) {
        val req = YoutubeDLRequest("ytsearch$max:$query")
            .addOption("--flat-playlist")
            .addOption("-J")
        val json = JSONObject(ydl.execute(req).out)
        val entries = json.optJSONArray("entries") ?: return@withContext emptyList()
        (0 until entries.length()).mapNotNull { i ->
            val e = entries.optJSONObject(i) ?: return@mapNotNull null
            val id = e.optString("id").ifBlank { return@mapNotNull null }
            if (e.optString("ie_key").let { it.isNotBlank() && it != "Youtube" }) return@mapNotNull null
            Video(
                id = id,
                title = e.optString("title"),
                channel = e.optString("channel").ifBlank { e.optString("uploader") },
                durationSec = e.optDouble("duration", 0.0).toInt(),
                views = e.optLong("view_count", 0),
            )
        }.distinctBy { it.id }
    }

    /** Obtiene la información completa y las URLs de reproducción de un vídeo. */
    suspend fun streamInfo(url: String): StreamInfo = withContext(Dispatchers.IO) {
        val req = YoutubeDLRequest(url).addOption("--no-playlist").addOption("-J")
        val j = JSONObject(ydl.execute(req).out)
        val fmts = j.optJSONArray("formats")
        val list = ArrayList<StreamFormat>()
        if (fmts != null) for (i in 0 until fmts.length()) {
            val f = fmts.optJSONObject(i) ?: continue
            val u = f.optString("url")
            if (u.isBlank()) continue
            val proto = f.optString("protocol")
            if (proto.isNotBlank() && !proto.startsWith("http")) continue
            val hdr = f.optJSONObject("http_headers")
            val headers = hdr?.keys()?.asSequence()?.associateWith { hdr.optString(it) } ?: emptyMap()
            list += StreamFormat(
                url = u,
                height = f.optInt("height", 0),
                ext = f.optString("ext"),
                vcodec = f.optString("vcodec", "none"),
                acodec = f.optString("acodec", "none"),
                bitrate = f.optDouble("tbr", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                headers = headers,
            )
        }
        val id = j.optString("id")
        StreamInfo(
            video = Video(
                id = id,
                title = j.optString("title"),
                channel = j.optString("channel").ifBlank { j.optString("uploader") },
                durationSec = j.optDouble("duration", 0.0).toInt(),
                views = j.optLong("view_count", 0),
            ),
            description = j.optString("description"),
            likes = j.optLong("like_count", 0),
            uploadDate = j.optString("upload_date").let {
                if (it.length == 8) "${it.substring(6)}/${it.substring(4, 6)}/${it.substring(0, 4)}" else ""
            },
            formats = list,
        )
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
        val failure = try {
            ydl.execute(req, processId, false) { progress, _, line -> onProgress(progress, line) }
            null
        } catch (e: YoutubeDL.CanceledException) {
            throw e
        } catch (e: Exception) {
            e // p. ej. falló solo la portada: si el archivo existe, lo guardamos igual
        }

        val file = dir.listFiles()
            ?.filter { it.isFile && it.extension.equals(format.ext, true) }
            ?.maxByOrNull { it.length() }
            ?: dir.listFiles()?.filter { it.isFile && it.extension !in setOf("jpg", "webp", "png", "part") }?.maxByOrNull { it.length() }
            ?: throw (failure ?: IllegalStateException("yt-dlp no generó ningún archivo"))
        saveToMediaStore(file, format.isVideo)
        dir.deleteRecursively()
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
