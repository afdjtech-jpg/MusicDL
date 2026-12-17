package com.personal.musicdl.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.musicdl.MainViewModel
import com.personal.musicdl.R
import com.personal.musicdl.Song
import com.personal.musicdl.SortKey

/** Acciones de UI compartidas entre pantallas. */
class Actions(
    val vm: MainViewModel,
    val openArtist: (String) -> Unit,
    val openList: (title: String, songs: () -> List<Song>) -> Unit,
    val delete: (Song) -> Unit,
    val share: (Song) -> Unit,
    val recognize: () -> Unit,
    val settings: () -> Unit,
    val goOnline: (String?) -> Unit,
)

@Composable
fun SongMenuItems(a: Actions, song: Song, close: () -> Unit) {
    DropdownMenuItem(text = { Text("Reproducir siguiente") }, leadingIcon = { Icon(Icons.Rounded.QueuePlayNext, null) },
        onClick = { a.vm.player.playNext(song); a.vm.toast("Se reproducirá a continuación"); close() })
    DropdownMenuItem(text = { Text("Añadir a la cola") }, leadingIcon = { Icon(Icons.Rounded.AddToQueue, null) },
        onClick = { a.vm.player.addToQueue(song); a.vm.toast("Añadida a la cola"); close() })
    DropdownMenuItem(text = { Text("Ir al artista") }, leadingIcon = { Icon(Icons.Rounded.Person, null) },
        onClick = { a.openArtist(song.artist); close() })
    DropdownMenuItem(text = { Text("Buscar vídeo en YouTube") }, leadingIcon = { Icon(Icons.Rounded.SmartDisplay, null) },
        onClick = { a.goOnline("${song.artist} - ${song.title}"); close() })
    DropdownMenuItem(text = { Text("Compartir archivo") }, leadingIcon = { Icon(Icons.Rounded.Share, null) },
        onClick = { a.share(song); close() })
    DropdownMenuItem(text = { Text("Eliminar del dispositivo") }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = Pal.Ember2) },
        onClick = { a.delete(song); close() })
}

@Composable
fun SongList(a: Actions, songs: List<Song>, header: @Composable () -> Unit = {}) {
    val vm = a.vm
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 170.dp)) {
        item { header() }
        itemsIndexed(songs, key = { _, s -> s.id }) { i, s ->
            SongRow(
                song = s,
                playing = vm.player.currentId == s.id,
                favorite = s.id.toString() in vm.favorites,
                onClick = { vm.play(songs, i) },
                onFavorite = { vm.toggleFavorite(s.id) },
            ) { close -> SongMenuItems(a, s, close) }
        }
    }
}

// ------------------------------------------------------------------ Inicio

@Composable
fun HomeScreen(a: Actions, requestPermission: () -> Unit) {
    val vm = a.vm
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 170.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(52.dp))
                Text("MusicDL", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = a.settings) { Icon(Icons.Rounded.Tune, "Ajustes") }
            }
        }
        item { RecognizeCard(onClick = a.recognize) }
        if (!vm.hasPermission) item {
            Card(Modifier.fillMaxWidth().padding(16.dp), colors = CardDefaults.cardColors(containerColor = Pal.Card)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Permite el acceso a tu música", style = MaterialTheme.typography.titleMedium)
                    Text("Para leer tus canciones de todas las carpetas del teléfono.", color = Pal.TextDim, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = requestPermission) { Text("Conceder permiso") }
                }
            }
        } else item {
            Surface(
                onClick = { a.openList("Todas las pistas") { vm.songs } },
                color = Pal.Card, shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = Pal.Mauve)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Tu biblioteca", style = MaterialTheme.typography.titleMedium)
                        Text("${vm.songs.size} pistas · ${vm.artists.size} artistas · ${vm.folders.size} carpetas",
                            style = MaterialTheme.typography.bodySmall, color = Pal.TextDim)
                    }
                    if (vm.scanning) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Rounded.ChevronRight, null)
                }
            }
        }
        if (vm.recentlyPlayed.isNotEmpty()) {
            item { SectionTitle(Icons.Rounded.History, "Escuchado recientemente") { a.openList("Historial") { vm.recentlyPlayed } } }
            item { SongCarousel(vm.recentlyPlayed) { i -> vm.play(vm.recentlyPlayed, i) } }
        }
        if (vm.recentlyAdded.isNotEmpty()) {
            item { SectionTitle(Icons.Rounded.NewReleases, "Añadidas recientemente") { a.openList("Añadidas recientemente") { vm.recentlyAdded } } }
            item { SongCarousel(vm.recentlyAdded) { i -> vm.play(vm.recentlyAdded, i) } }
        }
        if (vm.mostPlayed.isNotEmpty()) {
            val top = vm.mostPlayed.map { it.first }.take(20)
            item { SectionTitle(Icons.Rounded.EmojiEvents, "Más reproducidas") { a.openList("Más reproducidas") { vm.mostPlayed.map { it.first } } } }
            item { SongCarousel(top) { i -> vm.play(top, i) } }
        }
    }
}

@Composable
fun RecognizeCard(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = Pal.Card,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
            .border(1.5.dp, Pal.Fire, RoundedCornerShape(24.dp))
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(Pal.Fire), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Mic, null, tint = Color.White, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Reconocer canción", style = MaterialTheme.typography.titleLarge)
                Text("Toca y acerca el móvil a la música que suena", style = MaterialTheme.typography.bodySmall, color = Pal.TextDim)
            }
        }
    }
}

@Composable
fun SongCarousel(songs: List<Song>, onClick: (Int) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(songs, key = { _, s -> s.id }) { i, s ->
            Column(Modifier.width(140.dp).clip(RoundedCornerShape(14.dp)).background(Pal.Card).clickable { onClick(i) }) {
                SongArtImage(s, Modifier.size(140.dp), RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                Column(Modifier.padding(10.dp)) {
                    Text(s.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(s.artist, style = MaterialTheme.typography.bodySmall, color = Pal.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Pistas

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TracksScreen(a: Actions) {
    val vm = a.vm
    var searchOpen by remember { mutableStateOf(vm.libraryFilter.isNotEmpty()) }
    var sortOpen by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Pistas") {
            IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) vm.libraryFilter = "" }) { Icon(Icons.Rounded.Search, "Buscar") }
            IconButton(onClick = { vm.refreshLibrary() }) { Icon(Icons.Rounded.Refresh, "Re-escanear") }
        }
        if (searchOpen) {
            OutlinedTextField(
                value = vm.libraryFilter, onValueChange = { vm.libraryFilter = it },
                placeholder = { Text("Buscar título, artista o álbum") }, singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                shape = RoundedCornerShape(50),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RoundIconButton(Icons.Rounded.Shuffle, "Aleatorio", 40.dp) { vm.play(vm.songs, (vm.songs.indices).randomOrNull() ?: 0, shuffle = true) }
            RoundIconButton(Icons.Rounded.PlayArrow, "Reproducir", 40.dp) { vm.play(vm.songs, 0) }
            Pill("${vm.songs.size} pistas", Icons.Rounded.LibraryMusic) {}
            Spacer(Modifier.weight(1f))
            Box {
                Pill(vm.sortKey.label, if (vm.sortAsc) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward) { sortOpen = true }
                DropdownMenu(sortOpen, { sortOpen = false }) {
                    SortKey.entries.forEach { k ->
                        DropdownMenuItem(
                            text = { Text(k.label) },
                            trailingIcon = { if (k == vm.sortKey) Icon(if (vm.sortAsc) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward, null) },
                            onClick = { vm.setSort(k); sortOpen = false }
                        )
                    }
                }
            }
        }
        if (!vm.hasPermission) EmptyState(Icons.Rounded.Lock, "Concede el permiso de música en Inicio para ver tus pistas.")
        else if (vm.songs.isEmpty() && !vm.scanning) EmptyState(Icons.Rounded.MusicOff, "No se encontraron canciones.")
        else SongList(a, vm.songs)
    }
}

// ------------------------------------------------------------------ Artistas

@Composable
fun ArtistsScreen(a: Actions) {
    val vm = a.vm
    val names = vm.artists.keys.toList()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Artistas") { Pill("${names.size} artistas", Icons.Rounded.People) {} ; Spacer(Modifier.width(8.dp)) }
        LazyVerticalGrid(
            GridCells.Fixed(3), Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 170.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(names, key = { it }) { name ->
                val list = vm.artists[name].orEmpty()
                Column(Modifier.clickable { a.openArtist(name) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    SongArtImage(list.firstOrNull(), Modifier.fillMaxWidth().aspectRatio(1f), CircleShape)
                    Spacer(Modifier.height(6.dp))
                    Text(name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    Text("${list.size} pistas", style = MaterialTheme.typography.bodySmall, color = Pal.TextDim)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Listas

@Composable
fun ListsScreen(a: Actions) {
    val vm = a.vm
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Listas")
        val cards = listOf(
            Triple("Historial", Icons.Rounded.History, Color(0xFF2A2A2E)) to vm.historyTotal,
            Triple("Más reproducidas", Icons.Rounded.EmojiEvents, Color(0xFF1E2B22)) to vm.mostPlayed.size,
            Triple("Favoritos", Icons.Rounded.Favorite, Color(0xFF2E1D20)) to vm.favoriteSongs.size,
            Triple("Descargadas", Icons.Rounded.Download, Color(0xFF1C2333)) to vm.songs.count { it.folder.contains("MusicDL") },
        )
        LazyVerticalGrid(
            GridCells.Fixed(2), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(cards) { (meta, count) ->
                val (title, icon, color) = meta
                Surface(
                    onClick = {
                        when (title) {
                            "Historial" -> a.openList(title) { vm.history.mapNotNull { vm.song(it) } }
                            "Más reproducidas" -> a.openList(title) { vm.mostPlayed.map { it.first } }
                            "Favoritos" -> a.openList(title) { vm.favoriteSongs }
                            else -> a.openList(title) { vm.songs.filter { it.folder.contains("MusicDL") }.sortedByDescending { it.dateAdded } }
                        }
                    },
                    color = color, shape = RoundedCornerShape(16.dp)
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, tint = Pal.Mauve)
                        Spacer(Modifier.width(10.dp))
                        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("$count", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
        if (vm.recognizedHistory.isNotEmpty()) {
            SectionTitle(Icons.Rounded.GraphicEq, "Canciones reconocidas")
            LazyColumn(contentPadding = PaddingValues(bottom = 170.dp)) {
                items(vm.recognizedHistory) { q ->
                    ListItem(
                        headlineContent = { Text(q, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingContent = { Icon(Icons.Rounded.Mic, null, tint = Pal.Ember2) },
                        trailingContent = { Icon(Icons.Rounded.Search, null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { a.goOnline(q) }
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Carpetas

@Composable
fun FoldersScreen(a: Actions) {
    val vm = a.vm
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Carpetas") { Pill("${vm.allFolders.size} fuentes", Icons.Rounded.Folder) {}; Spacer(Modifier.width(8.dp)) }
        Text(
            "Todas las carpetas con audio que encontró Android. Desactiva las que no quieras en tu biblioteca.",
            style = MaterialTheme.typography.bodySmall, color = Pal.TextDim, modifier = Modifier.padding(horizontal = 20.dp)
        )
        LazyColumn(contentPadding = PaddingValues(bottom = 170.dp, top = 8.dp)) {
            items(vm.allFolders.entries.toList(), key = { it.key }) { (folder, count) ->
                val on = folder !in vm.excluded
                ListItem(
                    headlineContent = { Text(folder.trimEnd('/').substringAfterLast('/').ifBlank { "Raíz" }, maxLines = 1) },
                    supportingContent = { Text("$folder · $count pistas", maxLines = 1, overflow = TextOverflow.Ellipsis, color = Pal.TextDim) },
                    leadingContent = {
                        Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(if (on) Pal.MauveDark else Pal.Card), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Folder, null, tint = if (on) Pal.Mauve else Pal.TextDim)
                        }
                    },
                    trailingContent = { Switch(checked = on, onCheckedChange = { vm.toggleFolder(folder) }) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable(enabled = on) {
                        a.openList(folder.trimEnd('/').substringAfterLast('/')) { vm.folders[folder].orEmpty() }
                    }
                )
            }
        }
    }
}

// ------------------------------------------------------------------ Detalle (artista / carpeta / lista)

@Composable
fun DetailScreen(a: Actions, title: String, songs: List<Song>, onBack: () -> Unit, round: Boolean = false) {
    val vm = a.vm
    Surface(Modifier.fillMaxSize(), color = Pal.Black) {
        SongList(a, songs) {
            Column {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "Atrás") }
                }
                Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    SongArtImage(songs.firstOrNull(), Modifier.size(110.dp), if (round) CircleShape else RoundedCornerShape(20.dp))
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${songs.size} pistas · ${com.personal.musicdl.formatDuration(songs.sumOf { it.durationMs })}",
                            style = MaterialTheme.typography.bodySmall, color = Pal.TextDim)
                    }
                }
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { vm.play(songs, 0) }, enabled = songs.isNotEmpty()) {
                        Icon(Icons.Rounded.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("Reproducir")
                    }
                    FilledTonalButton(onClick = { vm.play(songs, songs.indices.randomOrNull() ?: 0, true) }, enabled = songs.isNotEmpty()) {
                        Icon(Icons.Rounded.Shuffle, null); Spacer(Modifier.width(6.dp)); Text("Aleatorio")
                    }
                }
            }
        }
    }
}
