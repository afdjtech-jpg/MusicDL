package com.personal.musicdl.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.personal.musicdl.Song
import com.personal.musicdl.art

/** Portada de una canción local con icono de nota si no tiene. */
@Composable
fun SongArtImage(song: Song?, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(14.dp)) {
    Box(modifier.clip(shape).background(Pal.CardHi), contentAlignment = Alignment.Center) {
        if (song == null) {
            Icon(Icons.Rounded.MusicNote, null, tint = Pal.TextDim)
        } else {
            SubcomposeAsyncImage(
                model = song.art,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.MusicNote, null, tint = Pal.TextDim) } },
                loading = { Box(Modifier.fillMaxSize().background(Pal.CardHi)) },
            )
        }
    }
}

@Composable
fun ScreenHeader(title: String, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
        actions()
    }
}

@Composable
fun Pill(text: String, icon: ImageVector? = null, selected: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) Pal.MauveDark else Pal.Card,
        contentColor = if (selected) Color(0xFFF6DDF1) else Pal.Text,
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) { Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
fun RoundIconButton(icon: ImageVector, desc: String?, size: Dp = 44.dp, tint: Color = Pal.Text, bg: Color = Pal.Card, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = bg, modifier = Modifier.size(size)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, desc, tint = tint, modifier = Modifier.size(size * 0.5f)) }
    }
}

/** Fila de canción al estilo de la captura de "Pistas": portada, título, artista, álbum, duración, favorito, menú. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongRow(
    song: Song,
    playing: Boolean,
    favorite: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    menu: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .background(if (playing) Pal.Playing else androidx.compose.ui.graphics.SolidColor(Pal.Surface))
            .combinedClickable(onClick = onClick, onLongClick = { open = true })
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            SongArtImage(song, Modifier.size(62.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (playing) Color(0xFFF6DDF1) else Pal.Text)
                Text(song.artist, style = MaterialTheme.typography.bodySmall, color = Pal.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.album, style = MaterialTheme.typography.bodySmall, color = Pal.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(song.durationText, style = MaterialTheme.typography.labelMedium)
                IconButton(onClick = onFavorite, modifier = Modifier.size(32.dp)) {
                    Icon(
                        if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favorito",
                        tint = if (favorite) Pal.Ember2 else Pal.TextDim, modifier = Modifier.size(22.dp)
                    )
                }
            }
            Box {
                IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, "Más", tint = Pal.TextDim) }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) { menu { open = false } }
            }
        }
    }
}

@Composable
fun SectionTitle(icon: ImageVector, title: String, onMore: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Pal.Mauve)
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (onMore != null) IconButton(onClick = onMore) { Icon(Icons.Rounded.ChevronRight, null) }
    }
}

@Composable
fun EmptyState(icon: ImageVector, text: String, action: (@Composable () -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = Pal.MauveDeep, modifier = Modifier.size(64.dp))
        Spacer(Modifier.height(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Pal.TextDim, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (action != null) { Spacer(Modifier.height(16.dp)); action() }
    }
}
