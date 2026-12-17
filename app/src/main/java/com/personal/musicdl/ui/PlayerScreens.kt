package com.personal.musicdl.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.personal.musicdl.MainViewModel
import com.personal.musicdl.formatDuration
import kotlinx.coroutines.delay

@Composable
fun MiniPlayer(vm: MainViewModel, onOpen: () -> Unit) {
    val p = vm.player
    if (p.currentId == null && p.currentTitle.isEmpty()) return
    val song = vm.song(p.currentId)
    var pos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(p.isPlaying, p.currentId) { while (true) { pos = p.position(); delay(500) } }
    Surface(
        onClick = onOpen, color = Pal.MiniBg, shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Column {
            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                SongArtImage(song, Modifier.size(width = 72.dp, height = 52.dp), RoundedCornerShape(12.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.currentArtist.uppercase(), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(p.currentTitle.uppercase(), style = MaterialTheme.typography.labelSmall, color = Pal.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = p::previous) { Icon(Icons.Rounded.SkipPrevious, "Anterior") }
                Box(Modifier.size(50.dp).clip(CircleShape).background(Pal.MauveDeep).clickable { p.toggle() }, contentAlignment = Alignment.Center) {
                    Icon(if (p.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Reproducir", tint = Color.White)
                }
                IconButton(onClick = p::next) { Icon(Icons.Rounded.SkipNext, "Siguiente") }
            }
            val d = p.durationMs
            if (d > 0) LinearProgressIndicator(
                progress = { (pos.toFloat() / d).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(2.dp), color = Pal.Mauve, trackColor = Color.Transparent
            )
        }
    }
}

@Composable
fun NowPlayingScreen(vm: MainViewModel, onClose: () -> Unit, onArtist: (String) -> Unit) {
    val p = vm.player
    val song = vm.song(p.currentId)
    var pos by remember { mutableLongStateOf(0L) }
    var dragging by remember { mutableStateOf<Float?>(null) }
    var showQueue by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { if (dragging == null) pos = p.position(); delay(400) } }
    val d = p.durationMs.coerceAtLeast(1)

    Surface(Modifier.fillMaxSize(), color = Pal.Black, contentColor = Pal.Text) { Box(Modifier.fillMaxSize()) {
        if (Build.VERSION.SDK_INT >= 31) {
            SongArtImage(song, Modifier.fillMaxSize().blur(60.dp), RoundedCornerShape(0.dp))
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Pal.Black.copy(alpha = 0.6f), Pal.Black.copy(alpha = 0.95f), Pal.Black))))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "Cerrar") }
                Text("Reproduciendo", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                IconButton(onClick = { showQueue = !showQueue }) { Icon(Icons.Rounded.QueueMusic, "Cola", tint = if (showQueue) Pal.Mauve else Pal.Text) }
            }
            if (showQueue) {
                val q = remember(p.currentId) { p.queue() }
                val cur = p.currentIndex()
                LazyColumn(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    itemsIndexed(q) { i, item ->
                        val s = vm.song(item.mediaId.toLongOrNull())
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(if (i == cur) Pal.MauveDark else Color.Transparent)
                                .clickable { p.seekToIndex(i) }.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SongArtImage(s, Modifier.size(44.dp), RoundedCornerShape(10.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.mediaMetadata.title?.toString() ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
                                Text(item.mediaMetadata.artist?.toString() ?: "", maxLines = 1, color = Pal.TextDim, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            } else {
                Spacer(Modifier.weight(0.4f))
                SongArtImage(song, Modifier.fillMaxWidth().aspectRatio(1f), RoundedCornerShape(28.dp))
                Spacer(Modifier.weight(0.4f))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.currentTitle, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(p.currentArtist, style = MaterialTheme.typography.titleSmall, color = Pal.TextDim, maxLines = 1,
                        modifier = Modifier.clickable { onArtist(p.currentArtist) })
                }
                val fav = p.currentId?.let { it.toString() in vm.favorites } == true
                IconButton(onClick = { p.currentId?.let(vm::toggleFavorite) }) {
                    Icon(if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favorito", tint = if (fav) Pal.Ember2 else Pal.Text)
                }
            }
            Slider(
                value = dragging ?: (pos.toFloat() / d).coerceIn(0f, 1f),
                onValueChange = { dragging = it },
                onValueChangeFinished = { dragging?.let { p.seekTo((it * d).toLong()); pos = (it * d).toLong() }; dragging = null },
                colors = SliderDefaults.colors(thumbColor = Pal.Mauve, activeTrackColor = Pal.Mauve)
            )
            Row {
                Text(formatDuration(dragging?.let { (it * d).toLong() } ?: pos), style = MaterialTheme.typography.labelMedium, color = Pal.TextDim)
                Spacer(Modifier.weight(1f))
                Text(formatDuration(p.durationMs), style = MaterialTheme.typography.labelMedium, color = Pal.TextDim)
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = p::toggleShuffle) { Icon(Icons.Rounded.Shuffle, "Aleatorio", tint = if (p.shuffle) Pal.Mauve else Pal.TextDim) }
                IconButton(onClick = p::previous, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.SkipPrevious, "Anterior", Modifier.size(36.dp)) }
                Box(Modifier.size(76.dp).clip(CircleShape).background(Pal.MauveDeep).clickable { p.toggle() }, contentAlignment = Alignment.Center) {
                    Icon(if (p.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Reproducir", tint = Color.White, modifier = Modifier.size(42.dp))
                }
                IconButton(onClick = p::next, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.SkipNext, "Siguiente", Modifier.size(36.dp)) }
                IconButton(onClick = p::cycleRepeat) {
                    Icon(
                        if (p.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repetir",
                        tint = if (p.repeatMode == Player.REPEAT_MODE_OFF) Pal.TextDim else Pal.Mauve
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
}
