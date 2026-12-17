package com.personal.musicdl

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val dateAdded: Long,      // segundos
    val dateModified: Long,   // segundos
    val year: Int,
    val size: Long,
    val folder: String,       // p. ej. "Music/MusicDL/"
    val fileName: String,
) {
    val uri: Uri get() = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
    val artUri: Uri get() = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
    val durationText: String get() = formatDuration(durationMs)
}

enum class SortKey(val label: String) {
    TITLE("Título"),
    ARTIST("Artista"),
    ALBUM("Álbum"),
    DATE_ADDED("Fecha en que se añadió"),
    DATE_MODIFIED("Fecha de modificación"),
    DURATION("Duración"),
    YEAR("Año"),
    SIZE("Tamaño"),
    FILE_NAME("Nombre de archivo"),
}

fun List<Song>.sortedBy(key: SortKey, ascending: Boolean): List<Song> {
    val c: Comparator<Song> = when (key) {
        SortKey.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
        SortKey.ARTIST -> compareBy<Song, String>(String.CASE_INSENSITIVE_ORDER) { it.artist }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
        SortKey.ALBUM -> compareBy<Song, String>(String.CASE_INSENSITIVE_ORDER) { it.album }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
        SortKey.DATE_ADDED -> compareBy { it.dateAdded }
        SortKey.DATE_MODIFIED -> compareBy { it.dateModified }
        SortKey.DURATION -> compareBy { it.durationMs }
        SortKey.YEAR -> compareBy { it.year }
        SortKey.SIZE -> compareBy { it.size }
        SortKey.FILE_NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.fileName }
    }
    return sortedWith(if (ascending) c else c.reversed())
}

fun formatDuration(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600
    return if (h > 0) "%d:%02d:%02d".format(h, (s % 3600) / 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
}

/** Escanea todas las fuentes de audio indexadas por Android (memoria interna, SD, descargas, WhatsApp, etc.). */
object Library {

    suspend fun scan(context: Context, minDurationMs: Long): List<Song> = withContext(Dispatchers.IO) {
        val proj = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.RELATIVE_PATH,
            MediaStore.Audio.Media.DISPLAY_NAME,
        )
        val sel = "${MediaStore.Audio.Media.DURATION} >= ?"
        val out = ArrayList<Song>()
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, proj, sel, arrayOf(minDurationMs.toString()), null
        )?.use { c ->
            val iId = c.getColumnIndexOrThrow(proj[0]); val iTitle = c.getColumnIndexOrThrow(proj[1])
            val iArtist = c.getColumnIndexOrThrow(proj[2]); val iAlbum = c.getColumnIndexOrThrow(proj[3])
            val iAlbumId = c.getColumnIndexOrThrow(proj[4]); val iDur = c.getColumnIndexOrThrow(proj[5])
            val iAdded = c.getColumnIndexOrThrow(proj[6]); val iMod = c.getColumnIndexOrThrow(proj[7])
            val iYear = c.getColumnIndexOrThrow(proj[8]); val iSize = c.getColumnIndexOrThrow(proj[9])
            val iPath = c.getColumnIndexOrThrow(proj[10]); val iName = c.getColumnIndexOrThrow(proj[11])
            while (c.moveToNext()) {
                val name = c.getString(iName) ?: ""
                out += Song(
                    id = c.getLong(iId),
                    title = c.getString(iTitle)?.takeIf { it.isNotBlank() } ?: name.substringBeforeLast('.'),
                    artist = c.getString(iArtist)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Artista desconocido",
                    album = c.getString(iAlbum)?.takeIf { it.isNotBlank() } ?: "Álbum desconocido",
                    albumId = c.getLong(iAlbumId),
                    durationMs = c.getLong(iDur),
                    dateAdded = c.getLong(iAdded),
                    dateModified = c.getLong(iMod),
                    year = c.getInt(iYear),
                    size = c.getLong(iSize),
                    folder = c.getString(iPath) ?: "",
                    fileName = name,
                )
            }
        }
        out
    }
}
