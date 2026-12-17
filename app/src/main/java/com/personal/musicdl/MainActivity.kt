package com.personal.musicdl

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleShare(intent)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) { Screen(vm) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    private fun handleShare(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND) {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let(vm::onSharedText)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Screen(vm: MainViewModel) {
    val ctx = LocalContext.current
    var showSettings by remember { mutableStateOf(false) }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) vm.recognize()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("MusicDL") },
                actions = { TextButton(onClick = { showSettings = true }) { Text("⚙ Ajustes") } }
            )
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).padding(horizontal = 16.dp).fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Botón de reconocimiento
            Button(
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    if (granted) vm.recognize() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                enabled = !vm.listening,
                shape = CircleShape,
                modifier = Modifier.padding(top = 8.dp).size(140.dp)
            ) {
                Text(
                    if (vm.listening) "${vm.countdown}" else "🎵\nEscuchar",
                    style = MaterialTheme.typography.titleLarge
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(vm.status, style = MaterialTheme.typography.bodyMedium)

            vm.song?.let { s ->
                Card(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (s.coverUrl != null) {
                            AsyncImage(s.coverUrl, null, Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)))
                            Spacer(Modifier.width(12.dp))
                        }
                        Column {
                            Text(s.title, fontWeight = FontWeight.Bold)
                            Text(s.artist)
                            listOfNotNull(s.album, s.releaseDate).joinToString(" · ").takeIf { it.isNotEmpty() }
                                ?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }

            // Búsqueda manual o enlace
            OutlinedTextField(
                value = vm.query,
                onValueChange = { vm.query = it },
                label = { Text("Buscar en YouTube o pegar enlace") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { vm.search() }),
                trailingIcon = {
                    TextButton(onClick = vm::search, enabled = vm.ready && !vm.searching) { Text("Buscar") }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            )

            vm.downloading?.let { v ->
                Card(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Descargando: ${v.title}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        LinearProgressIndicator(progress = { vm.progress }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
                        Text(vm.progressLine, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        TextButton(onClick = vm::cancelDownload) { Text("Cancelar") }
                    }
                }
            }

            if (vm.searching) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))

            LazyColumn(Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp)) {
                items(vm.results, key = { it.id }) { v ->
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.pending = v }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            v.thumb, null,
                            Modifier.width(120.dp).height(68.dp).clip(RoundedCornerShape(6.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(v.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOf(v.channel, v.durationText).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }

    vm.pending?.let { v ->
        AlertDialog(
            onDismissRequest = { vm.pending = null },
            title = { Text("Descargar", maxLines = 1) },
            text = {
                Column {
                    Text(v.title, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                    Spacer(Modifier.height(8.dp))
                    Format.entries.forEach { f ->
                        TextButton(onClick = { vm.download(v, f) }, modifier = Modifier.fillMaxWidth()) {
                            Text(f.label, Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { vm.pending = null }) { Text("Cancelar") } }
        )
    }

    if (showSettings) {
        var token by remember { mutableStateOf(vm.auddToken) }
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("Ajustes") },
            text = {
                Column {
                    OutlinedTextField(token, { token = it }, label = { Text("Token API de AudD") }, singleLine = true)
                    Text("Consíguelo en dashboard.audd.io", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = { vm.updateYtDlp(); showSettings = false }) {
                        Text("Actualizar yt-dlp")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.saveToken(token); showSettings = false }) { Text("Guardar") }
            }
        )
    }
}
