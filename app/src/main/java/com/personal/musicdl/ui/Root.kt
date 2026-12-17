package com.personal.musicdl.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.personal.musicdl.MainViewModel
import com.personal.musicdl.Song
import com.personal.musicdl.Video

private data class Tab(val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("Inicio", Icons.Rounded.Home),
    Tab("Pistas", Icons.Rounded.MusicNote),
    Tab("Artistas", Icons.Rounded.People),
    Tab("Listas", Icons.Rounded.LibraryMusic),
    Tab("Carpetas", Icons.Rounded.Folder),
    Tab("YouTube", Icons.Rounded.SmartDisplay),
)

private sealed interface Detail {
    data class Artist(val name: String) : Detail
    data class Listing(val title: String, val songs: () -> List<Song>) : Detail
    data class Category(val name: String) : Detail
}

private fun audioPermission() =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

@Composable
fun AppRoot(vm: MainViewModel, inPip: Boolean) {
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val details = remember { mutableStateListOf<Detail>() }
    var nowPlaying by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var formatFor by remember { mutableStateOf<Video?>(null) }
    val snack = remember { SnackbarHostState() }
    val itemMenu = remember { ItemMenuState() }
    var splash by remember { mutableStateOf<Song?>(null) }
    var lastSongId by remember { mutableStateOf<Long?>(-1L) }
    LaunchedEffect(vm.player.currentId) {
        val id = vm.player.currentId
        if (lastSongId != -1L && id != null && id != lastSongId && vm.dropAnimation) splash = vm.song(id)
        lastSongId = id
    }
    var catPickerFor by remember { mutableStateOf<Song?>(null) }
    var catEdit by remember { mutableStateOf<String?>(null) }   // "" = nueva
    SideEffect {
        CoverStore.file = if (vm.coverVersion >= 0) vm.coverFile else null
        CoverStore.version = vm.coverVersion
    }
    val coverLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(vm::setDefaultCover)
    }

    // ---- Permisos
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        vm.hasPermission = res[audioPermission()] == true ||
            ContextCompat.checkSelfPermission(ctx, audioPermission()) == PackageManager.PERMISSION_GRANTED
        vm.refreshLibrary()
    }
    fun requestPerms() {
        val list = mutableListOf(audioPermission())
        if (Build.VERSION.SDK_INT >= 33) list += Manifest.permission.POST_NOTIFICATIONS
        permLauncher.launch(list.toTypedArray())
    }
    LaunchedEffect(Unit) {
        vm.hasPermission = ContextCompat.checkSelfPermission(ctx, audioPermission()) == PackageManager.PERMISSION_GRANTED
        if (vm.hasPermission) vm.refreshLibrary() else requestPerms()
    }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) vm.recognize() else vm.toast("Sin permiso de micrófono no puedo escuchar")
    }
    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) { vm.toast("Eliminada"); vm.refreshLibrary() }
    }

    LaunchedEffect(vm.openTabRequest) {
        vm.openTabRequest?.let { tab = it; details.clear(); nowPlaying = false; vm.openTabRequest = null }
    }
    LaunchedEffect(vm.message) { vm.message?.let { snack.showSnackbar(it); vm.message = null } }

    val actions = Actions(
        vm = vm,
        openArtist = { details.add(Detail.Artist(it)); nowPlaying = false },
        openList = { t, s -> details.add(Detail.Listing(t, s)) },
        delete = { song -> vm.deleteRequest(listOf(song))?.let { deleteLauncher.launch(IntentSenderRequest.Builder(it).build()) } },
        share = { song ->
            val i = Intent(Intent.ACTION_SEND).setType("audio/*").putExtra(Intent.EXTRA_STREAM, song.uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            ctx.startActivity(Intent.createChooser(i, "Compartir"))
        },
        recognize = {
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.recognize()
            else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        },
        settings = { settings = true },
        goOnline = { q -> tab = 5; details.clear(); nowPlaying = false; if (q != null) vm.search(q) },
        pickCategory = { catPickerFor = it },
        openCategory = { details.add(Detail.Category(it)) },
        editCategory = { catEdit = it ?: "" },
        recognizePhone = {
            ctx.startActivity(Intent(ctx, com.personal.musicdl.RecognizeActivity::class.java)
                .putExtra(com.personal.musicdl.RecognizeActivity.EXTRA_FORCE_INTERNAL, true))
        },
    )

    // En modo ventana flotante solo se ve el vídeo
    if (inPip && vm.videoOpen != null) {
        VideoPlayerView(vm, false, Modifier.fillMaxSize())
        return
    }

    BackHandler(enabled = vm.videoOpen != null || nowPlaying || details.isNotEmpty() || tab != 0) {
        when {
            vm.videoOpen != null -> vm.closeVideo()
            nowPlaying -> nowPlaying = false
            details.isNotEmpty() -> details.removeAt(details.lastIndex)
            else -> tab = 0
        }
    }

    CompositionLocalProvider(LocalItemMenu provides itemMenu) {
    Box(Modifier.fillMaxSize().background(Pal.Black)) {
        Scaffold(
            containerColor = Pal.Black,
            snackbarHost = { SnackbarHost(snack) },
            bottomBar = {
                Column(Modifier.background(Color.Transparent)) {
                    MiniPlayer(vm) { nowPlaying = true }
                    NavigationBar(containerColor = Pal.Black, tonalElevation = 0.dp) {
                        tabs.forEachIndexed { i, t ->
                            NavigationBarItem(
                                selected = tab == i && details.isEmpty(),
                                onClick = { tab = i; details.clear() },
                                icon = { Icon(t.icon, t.label) },
                                label = { Text(t.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                                alwaysShowLabel = false,
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = Pal.MauveDark,
                                    selectedIconColor = Pal.OnMauve,
                                    selectedTextColor = Pal.Text,
                                    unselectedIconColor = Pal.TextDim,
                                )
                            )
                        }
                    }
                }
            }
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(top = pad.calculateTopPadding())) {
                val d = details.lastOrNull()
                when {
                    d is Detail.Artist -> DetailScreen(actions, d.name, vm.artists[d.name].orEmpty(), { details.removeAt(details.lastIndex) }, round = true)
                    d is Detail.Listing -> DetailScreen(actions, d.title, d.songs(), { details.removeAt(details.lastIndex) })
                    d is Detail.Category -> DetailScreen(actions, d.name, vm.categorySongs(d.name), { details.removeAt(details.lastIndex) }, category = d.name)
                    tab == 0 -> HomeScreen(actions, ::requestPerms)
                    tab == 1 -> TracksScreen(actions)
                    tab == 2 -> ArtistsScreen(actions)
                    tab == 3 -> ListsScreen(actions)
                    tab == 4 -> FoldersScreen(actions)
                    else -> OnlineScreen(actions) { formatFor = it }
                }
            }
        }

        AnimatedVisibility(nowPlaying, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
            NowPlayingScreen(vm, onClose = { nowPlaying = false }, onArtist = actions.openArtist)
        }
        AnimatedVisibility(vm.videoOpen != null, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
            VideoScreen(vm, onDownload = { formatFor = it }, onClose = vm::closeVideo)
        }
        splash?.let { DropSplash(it) { splash = null } }
        ItemMenuHost(itemMenu, detailed = vm.menuStyle == 1)
    }
    }

    RecognizeDialog(vm) { tab = 5; details.clear(); nowPlaying = false }
    if (settings) SettingsDialog(
        vm,
        onPickCover = { coverLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onAddWidget = {
            val mgr = android.appwidget.AppWidgetManager.getInstance(ctx)
            if (mgr.isRequestPinAppWidgetSupported)
                mgr.requestPinAppWidget(android.content.ComponentName(ctx, com.personal.musicdl.RecognizeWidget::class.java), null, null)
            else vm.toast("Mantén pulsado el escritorio → Widgets → MusicDL")
        },
        onAddTile = {
            if (Build.VERSION.SDK_INT >= 33) {
                ctx.getSystemService(android.app.StatusBarManager::class.java).requestAddTileService(
                    android.content.ComponentName(ctx, com.personal.musicdl.RecognizeTile::class.java),
                    "Reconocer canción",
                    android.graphics.drawable.Icon.createWithResource(ctx, com.personal.musicdl.R.drawable.ic_launcher_monochrome),
                    ContextCompat.getMainExecutor(ctx)
                ) { }
            } else vm.toast("Desliza Ajustes rápidos → ✏ Editar → arrastra \"Reconocer canción\"")
        },
    ) { settings = false }
    catPickerFor?.let { s -> CategoryPicker(vm, s) { catPickerFor = null } }
    catEdit?.let { old ->
        CategoryEditDialog(vm, old.ifEmpty { null }) { newName ->
            catEdit = null
            // si se renombró la categoría abierta, actualizar la pila
            if (old.isNotEmpty() && newName != null) {
                val i = details.indexOfFirst { it is Detail.Category && it.name == old }
                if (i >= 0) details[i] = Detail.Category(newName)
            }
        }
    }
    formatFor?.let { v -> FormatSheet(v, onPick = { f -> vm.download(v, f); formatFor = null }, onDismiss = { formatFor = null }) }
}

