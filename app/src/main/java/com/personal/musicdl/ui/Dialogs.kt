package com.personal.musicdl.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.personal.musicdl.MainViewModel
import com.personal.musicdl.R
import com.personal.musicdl.RecState

@Composable
fun RecognizeDialog(vm: MainViewModel, onSearch: () -> Unit) {
    if (vm.recState == RecState.IDLE) return
    Dialog(onDismissRequest = vm::dismissRecognition, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = Pal.Black.copy(alpha = 0.96f), contentColor = Pal.Text, modifier = Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                val busy = vm.recState == RecState.LISTENING || vm.recState == RecState.IDENTIFYING
                val inf = rememberInfiniteTransition(label = "pulse")
                val pulse by inf.animateFloat(1f, 1.35f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "p")
                val rot by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "r")

                if (vm.recState == RecState.FOUND && vm.recognized != null) {
                    val s = vm.recognized!!
                    Box(Modifier.size(220.dp).clip(RoundedCornerShape(28.dp)).background(Pal.Card), contentAlignment = Alignment.Center) {
                        if (s.coverUrl != null) AsyncImage(s.coverUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else Icon(Icons.Rounded.MusicNote, null, Modifier.size(80.dp), tint = Pal.Mauve)
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(s.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    Text(s.artist, style = MaterialTheme.typography.titleMedium, color = Pal.Mauve, textAlign = TextAlign.Center)
                    listOfNotNull(s.album, s.releaseDate).joinToString(" · ").takeIf { it.isNotEmpty() }?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = Pal.TextDim, textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.height(28.dp))
                    Button(onClick = { vm.searchRecognized(); onSearch() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.SmartDisplay, null); Spacer(Modifier.width(8.dp)); Text("Ver y descargar en YouTube")
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { vm.recognize() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Mic, null); Spacer(Modifier.width(8.dp)); Text("Reconocer otra")
                    }
                } else {
                    Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
                        if (busy) {
                            Box(Modifier.size(200.dp).scale(pulse).clip(CircleShape).background(Pal.Ember2.copy(alpha = 0.10f)))
                            Box(Modifier.size(170.dp).scale(pulse * 0.92f).clip(CircleShape).background(Pal.Ember3.copy(alpha = 0.14f)))
                        }
                        Box(
                            Modifier.size(150.dp).graphicsLayer { rotationZ = if (busy) rot else 0f }
                                .border(3.dp, Pal.Fire, CircleShape)
                        )
                        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(190.dp))
                    }
                    Spacer(Modifier.height(24.dp))
                    val (title, sub) = when (vm.recState) {
                        RecState.LISTENING -> "Escuchando…" to "Acerca el móvil a la música · ${vm.countdown} s"
                        RecState.IDENTIFYING -> "Identificando…" to "Consultando la huella de audio"
                        RecState.NOT_FOUND -> "No se reconoció" to "Prueba más cerca del altavoz o con menos ruido"
                        RecState.ERROR -> "Algo falló" to vm.recError
                        else -> "" to ""
                    }
                    Text(title, style = MaterialTheme.typography.headlineSmall)
                    Text(sub, style = MaterialTheme.typography.bodyMedium, color = Pal.TextDim, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(28.dp))
                    if (!busy) Button(onClick = { vm.recognize() }) { Icon(Icons.Rounded.Mic, null); Spacer(Modifier.width(8.dp)); Text("Intentar de nuevo") }
                }
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = vm::dismissRecognition) { Text("Cerrar") }
            }
        }
    }
}

@Composable
fun SettingsDialog(vm: MainViewModel, onPickCover: () -> Unit, onAddWidget: () -> Unit, onAddTile: () -> Unit, onClose: () -> Unit) {
    var token by remember { mutableStateOf(vm.auddToken) }
    var minDur by remember { mutableFloatStateOf(vm.minDurationSec.toFloat()) }
    val uri = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Pal.Surface,
        title = { Text("Ajustes") },
        text = {
            LazyColumn {
                item {
                    Text("Apariencia", style = MaterialTheme.typography.labelLarge, color = Pal.Mauve)
                    Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Sistema" to Icons.Rounded.BrightnessAuto, "Día" to Icons.Rounded.LightMode, "Noche" to Icons.Rounded.DarkMode)
                            .forEachIndexed { i, (label, icon) -> Pill(label, icon, vm.themeMode == i) { vm.setTheme(i) } }
                    }
                    Text("Menú al mantener pulsado", style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Pill("Simplificado", Icons.Rounded.Apps, vm.menuStyle == 0) { vm.changeMenuStyle(0) }
                        Pill("Detallado", Icons.Rounded.ViewList, vm.menuStyle == 1) { vm.changeMenuStyle(1) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Animación de gota al cambiar de canción", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(vm.dropAnimation, vm::changeDropAnimation)
                    }
                    Text("Carátula predeterminada (canciones sin portada)", style = MaterialTheme.typography.bodySmall)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
                        DefaultCover(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            TextButton(onClick = onPickCover) { Text("Elegir imagen") }
                            if (vm.coverVersion >= 0) TextButton(onClick = vm::resetDefaultCover) { Text("Usar el dragón") }
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text("Accesos rápidos", style = MaterialTheme.typography.labelLarge, color = Pal.Mauve)
                    Text("Reconocen lo que suena en el teléfono desde cualquier app.", style = MaterialTheme.typography.bodySmall, color = Pal.TextDim)
                    OutlinedButton(onClick = onAddWidget, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(Icons.Rounded.Widgets, null); Spacer(Modifier.width(6.dp)); Text("Añadir widget al inicio")
                    }
                    OutlinedButton(onClick = onAddTile) {
                        Icon(Icons.Rounded.DashboardCustomize, null); Spacer(Modifier.width(6.dp)); Text("Añadir a Ajustes rápidos")
                    }
                    Text("El mosaico y el widget escuchan con:", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                    Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Pill("Audio interno", Icons.Rounded.PhoneAndroid, vm.quickMode == 0) { vm.changeQuickMode(0) }
                        Pill("Micrófono", Icons.Rounded.Mic, vm.quickMode == 1) { vm.changeQuickMode(1) }
                    }
                    Text(
                        if (vm.quickMode == 0) "Capta el sonido de otras apps (aunque uses audífonos). Android pide permiso cada vez: el sistema no deja guardarlo."
                        else "Sin aviso de permiso. Escucha por el micrófono: funciona con el altavoz, no con audífonos.",
                        style = MaterialTheme.typography.bodySmall, color = Pal.TextDim
                    )
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text("Reconocimiento (AudD)", style = MaterialTheme.typography.labelLarge, color = Pal.Mauve)
                    OutlinedTextField(token, { token = it }, label = { Text("Token API de AudD") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    TextButton(onClick = { uri.openUri("https://dashboard.audd.io/") }) { Text("Conseguir token gratis en dashboard.audd.io") }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text("Motor de descargas", style = MaterialTheme.typography.labelLarge, color = Pal.Mauve)
                    Text(vm.ytStatus, style = MaterialTheme.typography.bodySmall, color = Pal.TextDim)
                    OutlinedButton(onClick = { vm.updateYtDlp() }, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(Icons.Rounded.SystemUpdate, null); Spacer(Modifier.width(6.dp)); Text("Actualizar yt-dlp")
                    }
                    Text("Si la búsqueda o descarga deja de funcionar, actualiza.", style = MaterialTheme.typography.bodySmall, color = Pal.TextDim)
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text("Biblioteca", style = MaterialTheme.typography.labelLarge, color = Pal.Mauve)
                    Text("Ignorar audios de menos de ${minDur.toInt()} s (notas de voz, tonos…)", style = MaterialTheme.typography.bodySmall)
                    Slider(minDur, { minDur = it }, valueRange = 0f..120f, steps = 11,
                        onValueChangeFinished = { vm.setMinDuration(minDur.toInt()) })
                    Text("Carpetas: actívalas o desactívalas en la pestaña Carpetas.", style = MaterialTheme.typography.bodySmall, color = Pal.TextDim)
                    OutlinedButton(onClick = { vm.refreshLibrary(); vm.toast("Escaneando…") }, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(Icons.Rounded.Refresh, null); Spacer(Modifier.width(6.dp)); Text("Volver a escanear")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { vm.saveToken(token); onClose() }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cerrar") } }
    )
}

/** Elegir en qué categorías está una canción (y crear nuevas). */
@Composable
fun CategoryPicker(vm: MainViewModel, song: com.personal.musicdl.Song, onClose: () -> Unit) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Pal.Surface,
        title = { Text("Categorías", maxLines = 1) },
        text = {
            Column {
                Text(song.title, style = MaterialTheme.typography.bodySmall, color = Pal.TextDim, maxLines = 1)
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    items(vm.categories.keys.toList()) { name ->
                        val inCat = song.id in vm.categories[name].orEmpty()
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .clickable { vm.toggleInCategory(name, song.id) }.padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(inCat, { vm.toggleInCategory(name, song.id) })
                            Text(name, modifier = Modifier.weight(1f))
                            Text("${vm.categories[name].orEmpty().size}", color = Pal.TextDim, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(newName, { newName = it }, label = { Text("Nueva categoría") }, singleLine = true, modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        if (vm.createCategory(newName)) { vm.toggleInCategory(newName.trim(), song.id); newName = "" }
                    }) { Icon(Icons.Rounded.AddCircle, "Crear", tint = Pal.Mauve) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Listo") } }
    )
}

/** Crear (old = null) o renombrar una categoría. */
@Composable
fun CategoryEditDialog(vm: MainViewModel, old: String?, onDone: (String?) -> Unit) {
    var name by remember { mutableStateOf(old ?: "") }
    AlertDialog(
        onDismissRequest = { onDone(null) },
        containerColor = Pal.Surface,
        title = { Text(if (old == null) "Nueva categoría" else "Renombrar categoría") },
        text = { OutlinedTextField(name, { name = it }, label = { Text("Nombre") }, singleLine = true) },
        confirmButton = {
            TextButton(onClick = {
                if (old == null) { if (vm.createCategory(name)) onDone(name.trim()) }
                else { vm.renameCategory(old, name); onDone(name.trim()) }
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = { onDone(null) }) { Text("Cancelar") } }
    )
}
