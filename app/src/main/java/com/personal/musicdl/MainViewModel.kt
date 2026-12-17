package com.personal.musicdl

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val recognizer = Recognizer(app)
    private val downloader = Downloader(app)

    var ready by mutableStateOf(false); private set
    var status by mutableStateOf("Preparando yt-dlp…"); private set
    var listening by mutableStateOf(false); private set
    var countdown by mutableStateOf(0); private set
    var song by mutableStateOf<Song?>(null); private set
    var query by mutableStateOf("")
    var searching by mutableStateOf(false); private set
    val results = mutableStateListOf<Video>()

    var pending by mutableStateOf<Video?>(null)   // vídeo elegido, esperando formato
    var downloading by mutableStateOf<Video?>(null); private set
    var progress by mutableStateOf(0f); private set
    var progressLine by mutableStateOf(""); private set

    var auddToken by mutableStateOf(prefs.getString("audd_token", "") ?: "")
        private set

    fun saveToken(t: String) {
        auddToken = t.trim()
        prefs.edit().putString("audd_token", auddToken).apply()
    }

    init {
        viewModelScope.launch {
            status = try {
                downloader.init()
                ready = true
                "Listo · yt-dlp ${downloader.version() ?: ""}"
            } catch (e: Exception) {
                "Error iniciando yt-dlp: ${e.message}"
            }
        }
    }

    fun recognize() {
        if (listening) return
        if (auddToken.isBlank()) { status = "Falta el token de AudD (⚙ Ajustes)"; return }
        viewModelScope.launch {
            listening = true; song = null
            try {
                val sample = recognizer.record(10) { countdown = it; status = "Escuchando… $it s" }
                status = "Identificando…"
                val s = recognizer.identify(sample, auddToken)
                if (s == null) {
                    status = "No se reconoció. Prueba más cerca del altavoz."
                } else {
                    song = s
                    status = "Encontrada: ${s.query}"
                    query = s.query
                    search()
                }
            } catch (e: Exception) {
                status = "Error: ${e.message}"
            } finally {
                listening = false; countdown = 0
            }
        }
    }

    fun search() {
        val q = query.trim()
        if (q.isEmpty() || !ready) return
        viewModelScope.launch {
            searching = true
            try {
                if (isYoutubeUrl(q)) {
                    val v = downloader.info(q)
                    results.clear(); results.add(v)
                    pending = v
                } else {
                    val list = downloader.search(q)
                    results.clear(); results.addAll(list)
                    if (list.isEmpty()) status = "Sin resultados"
                }
            } catch (e: Exception) {
                status = "Error buscando: ${e.message?.take(200)}"
            } finally {
                searching = false
            }
        }
    }

    fun download(video: Video, format: Format) {
        pending = null
        if (downloading != null) { status = "Ya hay una descarga en curso"; return }
        viewModelScope.launch {
            downloading = video; progress = 0f; progressLine = ""
            try {
                val name = downloader.download(video, format, PROCESS_ID) { p, line ->
                    progress = p.coerceIn(0f, 100f) / 100f
                    progressLine = line
                }
                status = "✔ Guardado: $name (${if (format.isVideo) "Películas" else "Música"}/MusicDL)"
            } catch (e: Exception) {
                status = "Error descargando: ${e.message?.take(300)}"
            } finally {
                downloading = null
            }
        }
    }

    fun cancelDownload() { downloader.cancel(PROCESS_ID) }

    fun updateYtDlp() {
        viewModelScope.launch {
            status = "Actualizando yt-dlp…"
            status = try { "Actualización: ${downloader.update()}" } catch (e: Exception) { "Error: ${e.message}" }
        }
    }

    fun onSharedText(text: String) {
        val url = Regex("""https?://\S+""").find(text)?.value ?: text
        query = url
        if (ready) search()
    }

    companion object {
        private const val PROCESS_ID = "musicdl-download"
        fun isYoutubeUrl(s: String) =
            Regex("""^https?://(www\.|m\.|music\.)?(youtube\.com|youtu\.be)/""").containsMatchIn(s)
    }
}
