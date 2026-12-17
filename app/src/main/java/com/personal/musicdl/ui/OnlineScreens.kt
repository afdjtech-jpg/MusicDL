package com.personal.musicdl.ui

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.util.Rational
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.personal.musicdl.DownloadTask
import com.personal.musicdl.Format
import com.personal.musicdl.MainViewModel
import com.personal.musicdl.Video
import com.personal.musicdl.formatCount

// ------------------------------------------------------------------ Pestaña YouTube (buscar + descargas)

@Composable
fun OnlineScreen(a: Actions, onDownload: (Video) -> Unit) {
    val vm = a.vm
    val focus = LocalFocusManager.current
    var tab by remember { mutableIntStateOf(0) }
    var showBatch by remember { mutableStateOf(false) }
    val active = vm.downloads.count { it.state == DownloadTask.State.RUNNING || it.state == DownloadTask.State.QUEUED }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("YouTube") {
            IconButton(onClick = a.settings) { Icon(Icons.Rounded.Tune, "Ajustes") }
        }
        // Barra de búsqueda tipo pastilla
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(50))
                .border(1.dp, Pal.Outline, RoundedCornerShape(50)).background(Pal.Surface)
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Download, null, tint = Pal.TextDim)
            TextField(
                value = vm.query, onValueChange = { vm.query = it },
                placeholder = { Text("Busca o pega un enlace") }, singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); tab = 0; vm.search() }),
                modifier = Modifier.weight(1f)
            )
            if (vm.query.isNotEmpty()) IconButton(onClick = { vm.query = "" }) { Icon(Icons.Rounded.Close, "Borrar") }
            IconButton(onClick = a.recognize) { Icon(Icons.Rounded.Mic, "Reconocer", tint = Pal.Ember2) }
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Pal.Fire).clickable { focus.clearFocus(); tab = 0; vm.search() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Search, "Buscar", tint = Color.White) }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Resultados", Icons.Rounded.SmartDisplay, tab == 0) { tab = 0 }
            Pill(if (active > 0) "Descargas ($active)" else "Descargas", Icons.Rounded.DownloadForOffline, tab == 1) { tab = 1 }
        }
        if (!vm.ytReady) Text(vm.ytStatus, style = MaterialTheme.typography.bodySmall, color = Pal.TextDim, modifier = Modifier.padding(horizontal = 20.dp))
        if (vm.searching) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp), color = Pal.Ember2)

        if (tab == 1) DownloadsList(vm)
        else if (vm.results.isEmpty() && !vm.searching) SearchSuggestions(vm, a)
        else LazyColumn(contentPadding = PaddingValues(bottom = 170.dp)) {
            items(vm.results, key = { it.id }) { v ->
                VideoCard(v, onOpen = { vm.openVideo(v) }, onDownload = { onDownload(v) },
                    inList = vm.inBatch(v.id), onToggleList = { vm.toggleBatch(v) })
            }
        }
    }
    // Barra flotante de la lista de descarga
    if (vm.batch.isNotEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Surface(
            onClick = { showBatch = true }, shape = RoundedCornerShape(50), color = Pal.Ember2,
            modifier = Modifier.padding(bottom = 170.dp)
        ) {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PlaylistAddCheck, null, tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text("Lista de descarga (${vm.batch.size}) · Revisar", color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    if (showBatch) BatchSheet(vm) { showBatch = false }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BatchSheet(vm: MainViewModel, onClose: () -> Unit) {
    LaunchedEffect(vm.batch.size) { vm.loadBatchInfo() }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Pal.Surface) {
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Lista de descarga", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.clearBatch(); onClose() }) { Text("Vaciar") }
            }
            val loading = vm.batch.any { it.loading }
            Text(
                if (loading) "Comprobando calidades disponibles…" else "Formato para todas (solo los que tienen todas):",
                style = MaterialTheme.typography.bodySmall, color = Pal.TextDim
            )
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 6.dp), color = Pal.Ember2)
            FlowRow(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                vm.commonFormats.forEach { f ->
                    Pill(f.shortLabel(), if (f.isVideo) Icons.Rounded.Movie else Icons.Rounded.MusicNote, vm.batchFormat == f) { vm.batchFormat = f }
                }
            }
            Text("Toca la calidad de una canción para cambiarla solo a ella.", style = MaterialTheme.typography.bodySmall, color = Pal.TextDim)
            LazyColumn(Modifier.heightIn(max = 380.dp).padding(vertical = 8.dp)) {
                items(vm.batch.toList(), key = { it.video.id }) { item ->
                    var open by remember { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(item.video.thumb, null, contentScale = ContentScale.Crop,
                            modifier = Modifier.width(80.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.video.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Box {
                                val f = item.override ?: vm.batchFormat
                                Text(
                                    (if (item.override != null) "★ " else "") + f.shortLabel() +
                                        (if (item.loading) " · comprobando…" else if (item.failed) " · sin info" else "") + "  ▾",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (item.override != null) Pal.Ember2 else Pal.Mauve,
                                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { open = true }.padding(vertical = 4.dp)
                                )
                                DropdownMenu(open, { open = false }) {
                                    DropdownMenuItem(text = { Text("Igual que todas") }, onClick = { item.override = null; open = false })
                                    item.formats().forEach { opt ->
                                        DropdownMenuItem(text = { Text(opt.label) }, onClick = { item.override = opt; open = false })
                                    }
                                }
                            }
                        }
                        IconButton(onClick = { vm.toggleBatch(item.video) }) { Icon(Icons.Rounded.Close, "Quitar") }
                    }
                }
            }
            Button(onClick = { vm.downloadBatch(); onClose() }, enabled = vm.batch.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Download, null); Spacer(Modifier.width(8.dp)); Text("Descargar todo (${vm.batch.size})")
            }
        }
    }
}

fun Format.shortLabel(): String = when (this) {
    Format.MP3 -> "MP3"
    Format.M4A -> "M4A"
    else -> "MP4 ${height}p"
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchSuggestions(vm: MainViewModel, a: Actions) {
    LazyColumn(contentPadding = PaddingValues(bottom = 170.dp)) {
        item { RecognizeCard(onClick = a.recognize, onPhone = a.recognizePhone) }
        if (vm.searchHistory.isNotEmpty()) {
            item {
                Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Búsquedas recientes", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = vm::clearSearchHistory) { Text("Borrar") }
                }
            }
            item {
                FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    vm.searchHistory.forEach { q -> Pill(q, Icons.Rounded.History) { vm.search(q) } }
                }
            }
        }
        if (vm.recognizedHistory.isNotEmpty()) {
            item { SectionTitle(Icons.Rounded.GraphicEq, "Reconocidas") }
            items(vm.recognizedHistory.take(10)) { q ->
                ListItem(
                    headlineContent = { Text(q, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingContent = { Icon(Icons.Rounded.Mic, null, tint = Pal.Ember2) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { vm.search(q) }
                )
            }
        }
    }
}

@Composable
fun VideoCard(v: Video, onOpen: () -> Unit, onDownload: () -> Unit, inList: Boolean = false, onToggleList: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(16.dp)).background(Pal.Card)) {
            AsyncImage(v.thumb, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            if (v.durationText.isNotEmpty()) Text(
                v.durationText, color = Color.White, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(RoundedCornerShape(6.dp))
                    .background(Color(0xCC000000)).padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Box(
                Modifier.align(Alignment.Center).size(54.dp).clip(CircleShape).background(Color(0x88000000)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(34.dp)) }
        }
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(Pal.MauveDark), contentAlignment = Alignment.Center) {
                Text(v.channel.take(1).uppercase(), style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(v.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(listOf(v.channel, v.viewsText).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = Pal.TextDim, maxLines = 1)
            }
            if (onToggleList != null) IconButton(onClick = onToggleList) {
                Icon(
                    if (inList) Icons.Rounded.PlaylistAddCheck else Icons.Rounded.PlaylistAdd, "Lista de descarga",
                    tint = if (inList) Pal.Ember2 else Pal.TextDim
                )
            }
            IconButton(onClick = onDownload) { Icon(Icons.Rounded.Download, "Descargar", tint = Pal.Mauve) }
        }
    }
}

@Composable
private fun DownloadsList(vm: MainViewModel) {
    if (vm.downloads.isEmpty()) { EmptyState(Icons.Rounded.DownloadForOffline, "Aún no hay descargas.\nToca ⬇ en un vídeo para elegir formato."); return }
    LazyColumn(contentPadding = PaddingValues(bottom = 170.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = vm::clearFinished) { Text("Limpiar terminadas") }
            }
        }
        items(vm.downloads, key = { it.id }) { t ->
            Surface(color = Pal.Card, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(t.video.thumb, null, contentScale = ContentScale.Crop,
                        modifier = Modifier.width(96.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.video.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(t.format.label, style = MaterialTheme.typography.bodySmall, color = Pal.Mauve)
                        when (t.state) {
                            DownloadTask.State.RUNNING -> LinearProgressIndicator(
                                progress = { t.progress }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), color = Pal.Ember2)
                            else -> {}
                        }
                        Text(t.line, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            color = when (t.state) {
                                DownloadTask.State.FAILED -> Pal.Ember2
                                DownloadTask.State.DONE -> Pal.Good
                                else -> Pal.TextDim
                            })
                    }
                    when (t.state) {
                        DownloadTask.State.RUNNING, DownloadTask.State.QUEUED ->
                            IconButton(onClick = { vm.cancel(t) }) { Icon(Icons.Rounded.Close, "Cancelar") }
                        DownloadTask.State.DONE -> Icon(Icons.Rounded.CheckCircle, null, tint = Pal.Good, modifier = Modifier.padding(12.dp))
                        DownloadTask.State.FAILED -> IconButton(onClick = { vm.download(t.video, t.format) }) { Icon(Icons.Rounded.Replay, "Reintentar") }
                        else -> {}
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Hoja de formatos

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormatSheet(v: Video, onPick: (Format) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Pal.Surface) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(v.thumb, null, contentScale = ContentScale.Crop,
                    modifier = Modifier.width(110.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)))
                Spacer(Modifier.width(12.dp))
                Text(v.title, style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(14.dp))
            Text("Audio", style = MaterialTheme.typography.labelLarge, color = Pal.Mauve)
            Format.entries.filter { !it.isVideo }.forEach { FormatRow(it, Icons.Rounded.MusicNote) { onPick(it) } }
            Spacer(Modifier.height(8.dp))
            Text("Vídeo", style = MaterialTheme.typography.labelLarge, color = Pal.Mauve)
            Format.entries.filter { it.isVideo }.forEach { FormatRow(it, Icons.Rounded.Movie) { onPick(it) } }
        }
    }
}

@Composable
private fun FormatRow(f: Format, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Pal.Card, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Pal.Ember1)
            Spacer(Modifier.width(12.dp))
            Text(f.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.Download, null, tint = Pal.TextDim)
        }
    }
}

// ------------------------------------------------------------------ Reproductor de vídeo

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerView(vm: MainViewModel, controls: Boolean, modifier: Modifier) {
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                player = vm.video.player
                setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShowNextButton(false); setShowPreviousButton(false)
                setBackgroundColor(android.graphics.Color.BLACK)
            }
        },
        update = { it.useController = controls; it.player = vm.video.player },
        modifier = modifier.background(Color.Black)
    )
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoScreen(vm: MainViewModel, onDownload: (Video) -> Unit, onClose: () -> Unit) {
    val v = vm.videoOpen ?: return
    val s = vm.video
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var showDesc by remember { mutableStateOf(false) }
    val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

    fun pip() {
        activity?.enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build())
    }
    fun fullscreen(on: Boolean) {
        activity?.requestedOrientation = if (on) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
    DisposableEffect(Unit) { onDispose { fullscreen(false) } }

    Surface(Modifier.fillMaxSize(), color = Pal.Black) {
        if (landscape) {
            Box(Modifier.fillMaxSize()) {
                VideoPlayerView(vm, true, Modifier.fillMaxSize())
                IconButton(onClick = { fullscreen(false) }, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                    Icon(Icons.Rounded.FullscreenExit, "Salir", tint = Color.White)
                }
            }
            return@Surface
        }
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                VideoPlayerView(vm, true, Modifier.fillMaxSize())
                if (vm.videoLoading) {
                    AsyncImage(v.thumb, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    CircularProgressIndicator(Modifier.align(Alignment.Center), color = Pal.Ember2)
                }
                IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopStart)) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Cerrar", tint = Color.White)
                }
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
                item {
                    Column(Modifier.padding(16.dp)) {
                        s.error?.let { Text(it, color = Pal.Ember2, style = MaterialTheme.typography.bodySmall) }
                        Text(v.title, style = MaterialTheme.typography.titleMedium)
                        val info = s.info
                        Text(
                            listOfNotNull(v.channel.takeIf { it.isNotBlank() }, v.viewsText.takeIf { it.isNotBlank() },
                                info?.uploadDate?.takeIf { it.isNotBlank() },
                                info?.likes?.takeIf { it > 0 }?.let { "👍 " + formatCount(it).removeSuffix(" vistas") }
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = Pal.TextDim
                        )
                    }
                }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Pill("Descargar", Icons.Rounded.Download, true) { onDownload(v) } }
                        item { Pill(if (vm.inBatch(v.id)) "En la lista" else "A la lista", Icons.Rounded.PlaylistAdd, vm.inBatch(v.id)) { vm.toggleBatch(v) } }
                        item { Pill("Solo audio", Icons.Rounded.Headphones, s.audioOnly) { s.toggleAudioOnly() } }
                        item { Pill("Repetir", Icons.Rounded.Repeat, s.loop) { s.toggleLoop() } }
                        item {
                            Pill("${s.speed}x", Icons.Rounded.Speed, s.speed != 1f) {
                                s.changeSpeed(speeds[(speeds.indexOf(s.speed) + 1) % speeds.size])
                            }
                        }
                        item { Pill("-10 s", Icons.Rounded.Replay10) { s.seekBy(-10_000) } }
                        item { Pill("+10 s", Icons.Rounded.Forward10) { s.seekBy(10_000) } }
                        item { Pill("Ventana", Icons.Rounded.PictureInPictureAlt) { pip() } }
                        item { Pill("Pantalla completa", Icons.Rounded.Fullscreen) { fullscreen(true) } }
                    }
                }
                val heights = s.info?.heights.orEmpty()
                if (heights.isNotEmpty()) item {
                    Text("Calidad", style = MaterialTheme.typography.labelLarge, color = Pal.Mauve, modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp))
                    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        heights.forEach { h -> Pill("${h}p", null, !s.audioOnly && s.quality == h) { s.changeQuality(h) } }
                    }
                }
                val desc = s.info?.description.orEmpty()
                if (desc.isNotBlank()) item {
                    Surface(onClick = { showDesc = !showDesc }, color = Pal.Card, shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(desc, style = MaterialTheme.typography.bodySmall, maxLines = if (showDesc) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(12.dp))
                    }
                }
                val others = vm.results.filter { it.id != v.id }
                if (others.isNotEmpty()) {
                    item { Text("Más resultados", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp)) }
                    items(others, key = { "o" + it.id }) { o ->
                        VideoCard(o, onOpen = { vm.openVideo(o) }, onDownload = { onDownload(o) }, inList = vm.inBatch(o.id), onToggleList = { vm.toggleBatch(o) })
                    }
                }
            }
        }
    }
}
