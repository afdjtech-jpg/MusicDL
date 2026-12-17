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
    val recognizePhone: () -> Unit,
    val settings: () -> Unit,
    val goOnline: (String?) -> Unit,
    val pickCategory: (Song) -> Unit,
    val openCategory: (String) -> Unit,
    val editCategory: (String?) -> Unit,   // null = crear nueva
)

/** Datos del archivo para el menú detallado. */
fun songInfo(song: Song): List<MenuInfo> = buildList {
    add(MenuInfo("Duración", song.durationText))
    add(MenuInfo("Formato", song.fileName.substringAfterLast('.', "?").uppercase()))
    add(MenuInfo("Tamaño", "%.1f MB".format(song.size / 1_048_576.0)))
    if (song.durationMs > 0) add(MenuInfo("Bitrate aprox.", "${(song.size * 8 / (song.durationMs / 1000.0) / 1000).toInt()} kbps"))
    if (song.year > 0) add(MenuInfo("Año", song.year.toString()))
    add(MenuInfo("Añadida", java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date(song.dateAdded * 1000))))
    add(MenuInfo("Carpeta", song.folder))
    add(MenuInfo("Archivo", song.fileName))
}

/** Opciones del menú de una canción. */
fun songOptions(a: Actions, song: Song, category: String? = null): List<MenuOption> {
    val vm = a.vm
    val fav = song.id.toString() in vm.favorites
    val cats = vm.categories.filterValues { song.id in it }.keys
    return buildList {
        add(MenuOption("Ir al álbum", Icons.Rounded.Album, "Álbum", detail = song.album) {
            a.openList(song.album) { vm.songs.filter { it.album == song.album } }
        })
        add(MenuOption("Ir al artista", Icons.Rounded.Person, "Artista", detail = song.artist) { a.openArtist(song.artist) })
        add(MenuOption("Ir a la carpeta", Icons.Rounded.Folder, "Carpeta", detail = song.folder.trimEnd('/').substringAfterLast('/')) {
            a.openList(song.folder.trimEnd('/').substringAfterLast('/')) { vm.folders[song.folder].orEmpty() }
        })
        if (category != null) add(MenuOption("Quitar de \"$category\"", Icons.Rounded.RemoveCircleOutline, "Quitar") { vm.removeFromCategory(category, song.id) })
        add(MenuOption("Categorías", Icons.Rounded.Label, "Categoría",
            detail = if (cats.isEmpty()) "Sin categoría" else cats.joinToString(", ")) { a.pickCategory(song) })
        add(MenuOption(if (fav) "Quitar de favoritos" else "Añadir a favoritos", if (fav) Icons.Rounded.HeartBroken else Icons.Rounded.Favorite,
            if (fav) "No favorito" else "Favorito") { vm.toggleFavorite(song.id) })
        add(MenuOption("Ver en YouTube", Icons.Rounded.SmartDisplay, "YouTube", detail = "${song.artist} - ${song.title}") {
            a.goOnline("${song.artist} - ${song.title}")
        })
        add(MenuOption("Compartir archivo", Icons.Rounded.Share, "Compartir") { a.share(song) })
        add(MenuOption("Eliminar del dispositivo", Icons.Rounded.DeleteOutline, "Eliminar", danger = true) { a.delete(song) })
        add(MenuOption("Reproducir a continuación", Icons.Rounded.QueuePlayNext, "Siguiente", quick = true) {
            vm.player.playNext(song); vm.toast("Se reproducirá a continuación")
        })
        add(MenuOption("Reproducir al final", Icons.Rounded.AddToQueue, "Al final", quick = true) {
            vm.player.addToQueue(song); vm.toast("Añadida al final de la cola")
        })
    }
}

/** Opciones para un grupo de canciones (carpeta, artista, categoría). */
fun groupOptions(a: Actions, songs: () -> List<Song>, extra: List<MenuOption> = emptyList()): List<MenuOption> = listOf(
    MenuOption("Reproducir", Icons.Rounded.PlayArrow, "Reproducir") { a.vm.play(songs(), 0) },
    MenuOption("Aleatorio", Icons.Rounded.Shuffle, "Aleatorio") { songs().let { l -> a.vm.play(l, l.indices.randomOrNull() ?: 0, true) } },
    MenuOption("Añadir a la cola", Icons.Rounded.AddToQueue, "A la cola") { songs().forEach { a.vm.player.addToQueue(it) }; a.vm.toast("Añadidas a la cola") },
) + extra

@Composable
fun SongList(a: Actions, songs: List<Song>, category: String? = null, header: @Composable () -> Unit = {}) {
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
                info = { songInfo(s) },
                options = { songOptions(a, s, category) },
            )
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
        item { RecognizeCard(onClick = a.recognize, onPhone = a.recognizePhone) }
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
            item { SongCarousel(a, vm.recentlyPlayed) { i -> vm.play(vm.recentlyPlayed, i) } }
        }
        if (vm.recentlyAdded.isNotEmpty()) {
            item { SectionTitle(Icons.Rounded.NewReleases, "Añadidas recientemente") { a.openList("Añadidas recientemente") { vm.recentlyAdded } } }
            item { SongCarousel(a, vm.recentlyAdded) { i -> vm.play(vm.recentlyAdded, i) } }
        }
        if (vm.mostPlayed.isNotEmpty()) {
            val top = vm.mostPlayed.map { it.first }.take(20)
            item { SectionTitle(Icons.Rounded.EmojiEvents, "Más reproducidas") { a.openList("Más reproducidas") { vm.mostPlayed.map { it.first } } } }
            item { SongCarousel(a, top) { i -> vm.play(top, i) } }
        }
    }
}

@Composable
fun RecognizeCard(onClick: () -> Unit, onPhone: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Pal.Card,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
            .border(1.5.dp, Pal.Fire, RoundedCornerShape(24.dp))
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(Pal.Fire), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Mic, null, tint = Color.White, modifier = Modifier.size(34.dp))
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Reconocer canción", style = MaterialTheme.typography.titleLarge)
                    Text("Con el micrófono: acerca el móvil a la música", style = MaterialTheme.typography.bodySmall, color = Pal.TextDim)
                }
            }
            Spacer(Modifier.height(10.dp))
            Surface(onClick = onPhone, shape = RoundedCornerShape(50), color = Pal.CardHi, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PhoneAndroid, null, tint = Pal.Ember2)
                    Spacer(Modifier.width(10.dp))
                    Text("Lo que suena en el teléfono (otra app)", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ChevronRight, null, tint = Pal.TextDim)
                }
            }
        }
    }
}

@Composable
fun SongCarousel(a: Actions, songs: List<Song>, onClick: (Int) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(songs, key = { _, s -> s.id }) { i, s ->
            Column(Modifier.width(140.dp).clip(RoundedCornerShape(14.dp)).background(Pal.Card)
                .longPressMenu(s.id, s.title, s, info = { songInfo(s) }) { songOptions(a, s) }.clickable { onClick(i) }) {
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
                Column(
                    Modifier.longPressMenu(name, name, subtitle = "${vm.artists[name].orEmpty().size} pistas") { groupOptions(a, { vm.artists[name].orEmpty() }) }.clickable { a.openArtist(name) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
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
    data class Card(val title: String, val icon: ImageVector, val count: Int, val songs: () -> List<Song>)
    val cards = listOf(
        Card("Historial", Icons.Rounded.History, vm.historyTotal) { vm.history.mapNotNull { vm.song(it) } },
        Card("Más reproducidas", Icons.Rounded.EmojiEvents, vm.mostPlayed.size) { vm.mostPlayed.map { it.first } },
        Card("Favoritos", Icons.Rounded.Favorite, vm.favoriteSongs.size) { vm.favoriteSongs },
        Card("Descargadas", Icons.Rounded.Download, vm.songs.count { it.folder.contains("MusicDL") }) {
            vm.songs.filter { it.folder.contains("MusicDL") }.sortedByDescending { it.dateAdded }
        },
    )
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 170.dp)) {
        item { ScreenHeader("Listas") }
        items(cards.chunked(2)) { row ->
            Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEachIndexed { j, c ->
                    Surface(
                        onClick = { a.openList(c.title, c.songs) },
                        color = Pal.tint(cards.indexOf(c)), shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).longPressMenu(c.title, c.title) { groupOptions(a, c.songs) }
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(c.icon, null, tint = Pal.Mauve)
                            Spacer(Modifier.width(10.dp))
                            Text(c.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${c.count}", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }

        // ---- Categorías del usuario
        item {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Label, null, tint = Pal.Mauve)
                Spacer(Modifier.width(10.dp))
                Text("Mis categorías", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = { a.editCategory(null) }) {
                    Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(4.dp)); Text("Nueva")
                }
            }
        }
        if (vm.categories.isEmpty()) item {
            Text(
                "Crea categorías (Gym, Para dormir, Fiesta…) y añade canciones manteniéndolas pulsadas → Categorías. " +
                    "Al tocar una categoría solo suenan sus canciones.",
                style = MaterialTheme.typography.bodySmall, color = Pal.TextDim, modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
        items(vm.categories.keys.toList(), key = { "cat_$it" }) { name ->
            val list = vm.categorySongs(name)
            Surface(
                onClick = { a.openCategory(name) },
                color = Pal.Card, shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)
                    .longPressMenu("cat_$name", name, subtitle = "Categoría") {
                        groupOptions(a, { vm.categorySongs(name) }, listOf(
                            MenuOption("Renombrar", Icons.Rounded.Edit, "Renombrar") { a.editCategory(name) },
                            MenuOption("Borrar categoría", Icons.Rounded.DeleteOutline, "Borrar", danger = true) { vm.deleteCategory(name) },
                        ))
                    }
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    SongArtImage(list.firstOrNull(), Modifier.size(56.dp), RoundedCornerShape(14.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${list.size} pistas", style = MaterialTheme.typography.bodySmall, color = Pal.TextDim)
                    }
                    IconButton(onClick = { vm.play(list, 0) }, enabled = list.isNotEmpty()) {
                        Icon(Icons.Rounded.PlayCircle, "Reproducir", tint = Pal.Mauve, modifier = Modifier.size(34.dp))
                    }
                }
            }
        }

        if (vm.recognizedHistory.isNotEmpty()) {
            item { SectionTitle(Icons.Rounded.GraphicEq, "Canciones reconocidas") }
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
                    modifier = Modifier
                        .longPressMenu(folder, folder.trimEnd('/').substringAfterLast('/'), subtitle = folder) {
                            groupOptions(a, { vm.folders[folder].orEmpty() }, listOf(
                                MenuOption(if (on) "Ocultar carpeta" else "Mostrar carpeta", if (on) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (on) "Ocultar" else "Mostrar") { vm.toggleFolder(folder) }
                            ))
                        }
                        .clickable(enabled = on) {
                            a.openList(folder.trimEnd('/').substringAfterLast('/')) { vm.folders[folder].orEmpty() }
                        }
                )
            }
        }
    }
}

// ------------------------------------------------------------------ Detalle (artista / carpeta / lista)

@Composable
fun DetailScreen(a: Actions, title: String, songs: List<Song>, onBack: () -> Unit, round: Boolean = false, category: String? = null) {
    val vm = a.vm
    Surface(Modifier.fillMaxSize(), color = Pal.Black) {
        SongList(a, songs, category) {
            Column {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "Atrás") }
                    Spacer(Modifier.weight(1f))
                    if (category != null) {
                        IconButton(onClick = { a.editCategory(category) }) { Icon(Icons.Rounded.Edit, "Renombrar") }
                    }
                }
                if (category != null && songs.isEmpty()) Text(
                    "Categoría vacía. Mantén pulsada una canción y elige \"Categorías\" para añadirla aquí.",
                    style = MaterialTheme.typography.bodySmall, color = Pal.TextDim, modifier = Modifier.padding(20.dp)
                )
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
