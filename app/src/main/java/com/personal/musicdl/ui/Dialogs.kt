package com.personal.musicdl.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
        Surface(color = Color(0xF00A090C), modifier = Modifier.fillMaxSize()) {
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
fun SettingsDialog(vm: MainViewModel, onClose: () -> Unit) {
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

