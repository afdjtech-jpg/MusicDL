package com.personal.musicdl

import android.app.Application
import android.content.IntentSender
import android.provider.MediaStore
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

enum class RecState { IDLE, LISTENING, IDENTIFYING, FOUND, NOT_FOUND, ERROR }

class DownloadTask(val id: Int, val video: Video, val format: Format) {
    var progress by mutableStateOf(0f)
    var line by mutableStateOf("En cola")
    var state by mutableStateOf(State.QUEUED)
    enum class State { QUEUED, RUNNING, DONE, FAILED, CANCELED }
}

/** Elemento de la lista de descarga múltiple. */
class BatchItem(val video: Video) {
    var heights by mutableStateOf<List<Int>?>(null)   // calidades disponibles (null = aún no se sabe)
    var loading by mutableStateOf(false)
    var failed by mutableStateOf(false)
    var override by mutableStateOf<Format?>(null)      // calidad individual (null = la común)

    fun formats(): List<Format> = Format.entries.filter { f -> f.height == null || heights == null || f.height!! in heights!! }
}

class MainViewModel(app: Application) : AndroidViewModel(app) {

    val prefs = Prefs(app)
    private val recognizer = Recognizer(app)
    private val downloader = Downloader(app)
    val player = PlayerConnection(app) { id -> onSongStarted(id) }
    val video = VideoSession(app)

    // ---------- Mensajes ----------
    var message by mutableStateOf<String?>(null)
    fun toast(m: String) { message = m }

    // ---------- Biblioteca local ----------
    var hasPermission by mutableStateOf(false)
    var scanning by mutableStateOf(false); private set
    private var allSongs by mutableStateOf<List<Song>>(emptyList())
    var excluded by mutableStateOf(prefs.excludedFolders); private set
    var sortKey by mutableStateOf(prefs.sortKey); private set
    var sortAsc by mutableStateOf(prefs.sortAsc); private set
    var libraryFilter by mutableStateOf("")
    var favorites by mutableStateOf(prefs.favorites); private set
    var history by mutableStateOf(prefs.history); private set
    var historyTotal by mutableStateOf(prefs.historyTotal); private set
    var counts by mutableStateOf(prefs.playCounts); private set
    var minDurationSec by mutableStateOf(prefs.minDurationSec); private set

    /** Todas las carpetas (fuentes) detectadas, con su número de pistas. */
    val allFolders by derivedStateOf {
        allSongs.groupingBy { it.folder }.eachCount().toSortedMap(String.CASE_INSENSITIVE_ORDER)
    }

    val songs by derivedStateOf {
        val q = libraryFilter.trim()
        allSongs.asSequence()
            .filter { it.folder !in excluded }
            .filter { q.isEmpty() || it.title.contains(q, true) || it.artist.contains(q, true) || it.album.contains(q, true) }
            .toList()
            .sortedBy(sortKey, sortAsc)
    }

    private val byId by derivedStateOf { allSongs.associateBy { it.id } }
    fun song(id: Long?): Song? = id?.let { byId[it] }

    val artists by derivedStateOf {
        songs.groupBy { it.artist }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
    }
    val folders by derivedStateOf {
        songs.groupBy { it.folder }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
    }
    val recentlyAdded by derivedStateOf { songs.sortedByDescending { it.dateAdded }.take(20) }
    val recentlyPlayed by derivedStateOf { history.distinct().mapNotNull { byId[it] }.take(20) }
    val mostPlayed by derivedStateOf {
        counts.entries.sortedByDescending { it.value }.mapNotNull { e -> byId[e.key]?.let { it to e.value } }
    }
    val favoriteSongs by derivedStateOf { songs.filter { it.id.toString() in favorites } }

    fun refreshLibrary() {
        if (!hasPermission) return
        viewModelScope.launch {
            scanning = true
            allSongs = try { Library.scan(getApplication(), minDurationSec * 1000L) } catch (e: Exception) {
                toast("Error leyendo la biblioteca: ${e.message}"); emptyList()
            }
            scanning = false
        }
    }

    fun setSort(key: SortKey) {
        if (key == sortKey) sortAsc = !sortAsc else { sortKey = key; sortAsc = key in setOf(SortKey.TITLE, SortKey.ARTIST, SortKey.ALBUM, SortKey.FILE_NAME) }
        prefs.sortKey = sortKey; prefs.sortAsc = sortAsc
    }

    fun toggleFolder(folder: String) {
        excluded = if (folder in excluded) excluded - folder else excluded + folder
        prefs.excludedFolders = excluded
    }

    fun setMinDuration(sec: Int) {
        minDurationSec = sec; prefs.minDurationSec = sec
        refreshLibrary()
    }

    fun toggleFavorite(id: Long) {
        val k = id.toString()
        favorites = if (k in favorites) favorites - k else favorites + k
        prefs.favorites = favorites
    }

    private fun onSongStarted(id: Long) {
        history = (listOf(id) + history).take(500); prefs.history = history
        historyTotal += 1; prefs.historyTotal = historyTotal
        counts = counts + (id to ((counts[id] ?: 0) + 1)); prefs.playCounts = counts
    }

    fun play(list: List<Song>, index: Int, shuffle: Boolean = false) {
        video.player.pause()
        player.play(list, index, shuffle)
    }

    /** Petición del sistema para borrar archivos (Android pide confirmación). */
    fun deleteRequest(songs: List<Song>): IntentSender? = runCatching {
        if (android.os.Build.VERSION.SDK_INT >= 30)
            MediaStore.createDeleteRequest(getApplication<Application>().contentResolver, songs.map { it.uri }).intentSender
        else {
            songs.forEach { getApplication<Application>().contentResolver.delete(it.uri, null, null) }
            refreshLibrary(); null
        }
    }.getOrElse { toast("No se pudo borrar: ${it.message}"); null }

    /** Pestaña que la actividad pide abrir (p. ej. al tocar la notificación de una canción reconocida). */
    var openTabRequest by mutableStateOf<Int?>(null)

    // ---------- Preferencias de interfaz ----------
    var menuStyle by mutableStateOf(prefs.menuStyle); private set
    fun changeMenuStyle(v: Int) { menuStyle = v; prefs.menuStyle = v }
    var dropAnimation by mutableStateOf(prefs.dropAnimation); private set
    fun changeDropAnimation(v: Boolean) { dropAnimation = v; prefs.dropAnimation = v }
    var quickMode by mutableStateOf(prefs.quickMode); private set
    fun changeQuickMode(v: Int) { quickMode = v; prefs.quickMode = v }

    // ---------- Tema ----------
    var themeMode by mutableStateOf(prefs.themeMode); private set
    fun setTheme(m: Int) { themeMode = m; prefs.themeMode = m }

    // ---------- Carátula predeterminada ----------
    val coverFile get() = java.io.File(getApplication<Application>().filesDir, "default_cover.jpg")
    var coverVersion by mutableStateOf(if (coverFile.exists()) prefs.coverVersion else -1); private set

    fun setDefaultCover(uri: android.net.Uri) {
        viewModelScope.launch {
            try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)!!.use { inp ->
                        coverFile.outputStream().use { inp.copyTo(it) }
                    }
                }
                prefs.coverVersion = prefs.coverVersion + 1
                coverVersion = prefs.coverVersion
                toast("Carátula predeterminada actualizada")
            } catch (e: Exception) { toast("No se pudo usar esa imagen: ${e.message}") }
        }
    }

    fun resetDefaultCover() { coverFile.delete(); coverVersion = -1 }

    // ---------- Categorías ----------
    var categories by mutableStateOf(prefs.categories); private set

    private fun saveCats(m: Map<String, List<Long>>) { categories = m; prefs.categories = m }

    fun createCategory(name: String): Boolean {
        val n = name.trim()
        if (n.isEmpty() || n in categories) { toast(if (n.isEmpty()) "Escribe un nombre" else "Ya existe \"$n\""); return false }
        saveCats(categories + (n to emptyList())); return true
    }

    fun renameCategory(old: String, new: String) {
        val n = new.trim()
        if (n.isEmpty() || n == old || n in categories) return
        saveCats(categories.entries.associate { (k, v) -> (if (k == old) n else k) to v })
    }

    fun deleteCategory(name: String) { saveCats(categories - name) }

    fun toggleInCategory(name: String, id: Long) {
        val list = categories[name] ?: return
        saveCats(categories + (name to if (id in list) list - id else list + id))
    }

    fun removeFromCategory(name: String, id: Long) {
        val list = categories[name] ?: return
        saveCats(categories + (name to (list - id)))
    }

    fun categorySongs(name: String): List<Song> = categories[name].orEmpty().mapNotNull { byId[it] }

    // ---------- yt-dlp ----------
    var ytReady by mutableStateOf(false); private set
    var ytStatus by mutableStateOf("Preparando motor de descargas…"); private set

    init {
        viewModelScope.launch {
            ytStatus = try {
                downloader.init()
                ytReady = true
                "yt-dlp ${downloader.version() ?: ""}"
            } catch (e: Exception) {
                "Error iniciando yt-dlp: ${e.message}"
            }
        }
    }

    fun updateYtDlp() {
        viewModelScope.launch {
            toast("Actualizando yt-dlp…")
            toast(try { "yt-dlp ${downloader.update()}" } catch (e: Exception) { "Error al actualizar: ${e.message}" })
            ytStatus = "yt-dlp ${downloader.version() ?: ""}"
        }
    }

    // ---------- Búsqueda online ----------
    var query by mutableStateOf("")
    var searching by mutableStateOf(false); private set
    val results = mutableStateListOf<Video>()
    var searchHistory by mutableStateOf(prefs.searchHistory); private set
    private var searchJob: Job? = null

    fun search(q: String = query) {
        val text = q.trim()
        if (text.isEmpty()) return
        query = text
        if (!ytReady) {
            // Si el motor aún se está preparando, reintentar cuando esté listo
            viewModelScope.launch {
                while (!ytReady && !ytStatus.startsWith("Error")) kotlinx.coroutines.delay(300)
                if (ytReady) search(text) else toast(ytStatus)
            }
            return
        }
        if (isYoutubeUrl(text)) { openVideo(Video(extractId(text) ?: text, text, "", 0), text); return }
        searchHistory = (listOf(text) + searchHistory.filter { it != text }).take(15)
        prefs.searchHistory = searchHistory
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            searching = true
            try {
                val list = downloader.search(text)
                results.clear(); results.addAll(list)
                if (list.isEmpty()) toast("Sin resultados")
            } catch (e: Exception) {
                toast("Error buscando: ${e.message?.take(160)}")
            } finally {
                searching = false
            }
        }
    }

    fun clearSearchHistory() { searchHistory = emptyList(); prefs.searchHistory = emptyList() }

    // ---------- Vídeo en la app ----------
    var videoOpen by mutableStateOf<Video?>(null); private set
    var videoLoading by mutableStateOf(false); private set
    private var videoJob: Job? = null

    fun openVideo(v: Video, url: String = v.url) {
        // Un doble toque no debe cancelar la carga en curso del mismo vídeo
        if (videoOpen?.id == v.id && (videoLoading || video.info?.video?.id == v.id)) return
        player.pause()
        video.stop()
        videoOpen = v
        videoJob?.cancel()
        val job = viewModelScope.launch {
            videoLoading = true
            try {
                if (!ytReady) {
                    while (!ytReady && !ytStatus.startsWith("Error")) kotlinx.coroutines.delay(300)
                }
                val info = downloader.streamInfo(url)
                videoOpen = info.video
                video.load(info)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e   // se abrió otro vídeo o se cerró: no es un error
            } catch (e: Exception) {
                toast("No se pudo abrir el vídeo: ${e.message?.lines()?.lastOrNull { it.isNotBlank() }?.take(160)}")
            } finally {
                if (videoJob == coroutineContext[Job]) videoLoading = false
            }
        }
        videoJob = job
    }

    fun closeVideo() {
        videoJob?.cancel()
        video.stop()
        videoOpen = null
    }

    // ---------- Descargas ----------
    val downloads = mutableStateListOf<DownloadTask>()
    private val queue = Channel<DownloadTask>(Channel.UNLIMITED)
    private var nextId = 1
    private var running: DownloadTask? = null

    init {
        viewModelScope.launch { for (task in queue) runDownload(task) }
    }

    fun download(v: Video, f: Format) {
        val t = DownloadTask(nextId++, v, f)
        downloads.add(0, t)
        queue.trySend(t)
        toast("Añadido a descargas: ${f.label}")
    }

    private suspend fun runDownload(t: DownloadTask) {
        if (t.state == DownloadTask.State.CANCELED) return
        running = t
        t.state = DownloadTask.State.RUNNING
        t.line = "Iniciando…"
        try {
            val name = downloader.download(t.video, t.format, "dl-${t.id}") { p, line ->
                t.progress = p.coerceIn(0f, 100f) / 100f
                t.line = line
            }
            t.state = DownloadTask.State.DONE
            t.progress = 1f
            t.line = "Guardado en ${if (t.format.isVideo) "Películas" else "Música"}/MusicDL"
            toast("✔ $name")
            if (!t.format.isVideo) refreshLibrary()
        } catch (e: Exception) {
            if (t.state != DownloadTask.State.CANCELED) {
                t.state = DownloadTask.State.FAILED
                t.line = e.message?.lines()?.lastOrNull { it.isNotBlank() }?.take(200) ?: "Error"
            }
        } finally {
            running = null
        }
    }

    fun cancel(t: DownloadTask) {
        val wasRunning = t.state == DownloadTask.State.RUNNING
        t.state = DownloadTask.State.CANCELED
        t.line = "Cancelada"
        if (wasRunning) downloader.cancel("dl-${t.id}")
    }

    // ---------- Lista de descarga múltiple ----------
    val batch = mutableStateListOf<BatchItem>()
    var batchFormat by mutableStateOf(Format.MP3)
    private val infoLimit = kotlinx.coroutines.sync.Semaphore(3)

    fun inBatch(id: String) = batch.any { it.video.id == id }

    fun toggleBatch(v: Video) {
        val i = batch.indexOfFirst { it.video.id == v.id }
        if (i >= 0) batch.removeAt(i) else { batch.add(BatchItem(v)); toast("Añadida a la lista (${batch.size})") }
    }

    fun clearBatch() = batch.clear()

    /** Consulta las calidades disponibles de cada vídeo de la lista (3 a la vez). */
    fun loadBatchInfo() {
        batch.filter { it.heights == null && !it.loading }.forEach { item ->
            item.loading = true; item.failed = false
            viewModelScope.launch {
                try {
                    infoLimit.acquire()
                    try { item.heights = downloader.streamInfo(item.video.url).heights } finally { infoLimit.release() }
                } catch (e: kotlinx.coroutines.CancellationException) { throw e
                } catch (e: Exception) { item.failed = true
                } finally { item.loading = false }
            }
        }
    }

    /** Formatos que tienen TODOS los vídeos de la lista. */
    val commonFormats by derivedStateOf {
        Format.entries.filter { f -> f.height == null || batch.all { it.heights == null || f.height!! in it.heights!! } }
    }

    fun downloadBatch() {
        val common = batchFormat.takeIf { it in commonFormats } ?: Format.MP3
        batch.forEach { download(it.video, it.override ?: common) }
        toast("${batch.size} descargas en cola")
        batch.clear()
    }

    fun clearFinished() { downloads.removeAll { it.state != DownloadTask.State.RUNNING && it.state != DownloadTask.State.QUEUED } }

    // ---------- Reconocimiento ----------
    var auddToken by mutableStateOf(prefs.auddToken); private set
    var recState by mutableStateOf(RecState.IDLE); private set
    var countdown by mutableStateOf(0); private set
    var recognized by mutableStateOf<RecognizedSong?>(null); private set
    var recError by mutableStateOf(""); private set
    var recognizedHistory by mutableStateOf(prefs.recognized); private set
    private var recJob: Job? = null

    fun saveToken(t: String) { auddToken = t.trim(); prefs.auddToken = auddToken }

    fun recognize() {
        if (recState == RecState.LISTENING || recState == RecState.IDENTIFYING) return
        if (auddToken.isBlank()) {
            recState = RecState.ERROR
            recError = "Falta tu token de AudD. Ponlo en Ajustes (icono ⚙)."
            return
        }
        val wasPlaying = player.isPlaying
        player.pause(); video.player.pause()
        recJob = viewModelScope.launch {
            recognized = null
            try {
                recState = RecState.LISTENING
                val sample = recognizer.record(10) { countdown = it }
                recState = RecState.IDENTIFYING
                val s = recognizer.identify(sample, auddToken)
                if (s == null) {
                    recState = RecState.NOT_FOUND
                } else {
                    recognized = s
                    recState = RecState.FOUND
                    recognizedHistory = (listOf(s.query) + recognizedHistory.filter { it != s.query }).take(30)
                    prefs.recognized = recognizedHistory
                }
            } catch (e: Exception) {
                recError = e.message ?: "Error desconocido"
                recState = RecState.ERROR
            } finally {
                countdown = 0
                if (wasPlaying && recState != RecState.FOUND) player.toggle()
            }
        }
    }

    fun dismissRecognition() {
        recJob?.cancel()
        recState = RecState.IDLE
    }

    fun searchRecognized() {
        recognized?.let { search(it.query) }
        recState = RecState.IDLE
    }

    fun onSharedText(text: String) {
        val url = Regex("""https?://\S+""").find(text)?.value ?: text
        query = url
        search(url)
    }

    override fun onCleared() {
        player.release()
        video.release()
    }

    companion object {
        fun isYoutubeUrl(s: String) =
            Regex("""^https?://(www\.|m\.|music\.)?(youtube\.com|youtu\.be)/""").containsMatchIn(s)

        fun extractId(url: String): String? =
            Regex("""(?:v=|youtu\.be/|shorts/|embed/)([A-Za-z0-9_-]{11})""").find(url)?.groupValues?.get(1)
    }
}
