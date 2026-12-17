package com.personal.musicdl.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.personal.musicdl.Song

/**
 * Opción de menú. [short] = texto corto del modo simplificado, [detail] = información extra del modo detallado.
 * [quick] = aparece en la fila de accesos rápidos de abajo (modo detallado).
 */
data class MenuOption(
    val label: String,
    val icon: ImageVector,
    val short: String = label,
    val detail: String? = null,
    val danger: Boolean = false,
    val quick: Boolean = false,
    val action: () -> Unit,
)

/** Información mostrada en la cabecera del menú detallado. */
data class MenuInfo(val label: String, val value: String)

class ItemMenuState {
    var visible by mutableStateOf(false); private set
    var title by mutableStateOf(""); private set
    var subtitle by mutableStateOf(""); private set
    var song by mutableStateOf<Song?>(null); private set
    var options by mutableStateOf<List<MenuOption>>(emptyList()); private set
    var info by mutableStateOf<List<MenuInfo>>(emptyList()); private set

    fun open(title: String, options: List<MenuOption>, song: Song? = null, subtitle: String = "", info: List<MenuInfo> = emptyList()) {
        this.title = title; this.options = options; this.song = song; this.subtitle = subtitle; this.info = info
        visible = true
    }
    fun close() { visible = false }
    fun run(o: MenuOption) { close(); o.action() }
}

val LocalItemMenu = staticCompositionLocalOf { ItemMenuState() }

/** Mantener pulsado este elemento abre el menú de opciones. */
@Composable
fun Modifier.longPressMenu(
    key: Any,
    title: String,
    song: Song? = null,
    subtitle: String = "",
    info: () -> List<MenuInfo> = { emptyList() },
    options: () -> List<MenuOption>,
): Modifier {
    val menu = LocalItemMenu.current
    val haptic = LocalHapticFeedback.current
    val opts by rememberUpdatedState(options)
    val inf by rememberUpdatedState(info)
    return pointerInput(key) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val lp = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            menu.open(title, opts(), song, subtitle, inf())
            lp.consume()
            // Consumir el resto del gesto para que no cuente como toque
            while (true) {
                val ev = awaitPointerEvent(PointerEventPass.Initial)
                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                ch.consume()
                if (!ch.pressed) break
            }
        }
    }
}

@Composable
fun ItemMenuHost(state: ItemMenuState, detailed: Boolean) {
    if (!state.visible) return
    Dialog(onDismissRequest = state::close) {
        Surface(shape = RoundedCornerShape(28.dp), color = Pal.Surface, contentColor = Pal.Text, tonalElevation = 2.dp) {
            Column(Modifier.widthIn(max = 420.dp)) {
                // Cabecera
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (state.song != null) {
                        SongArtImage(state.song, Modifier.size(width = 84.dp, height = 56.dp), RoundedCornerShape(12.dp))
                        Spacer(Modifier.width(14.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(state.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        state.song?.let {
                            Text(it.artist, style = MaterialTheme.typography.bodySmall, color = Pal.TextDim, maxLines = 1)
                            if (detailed) Text(it.album, style = MaterialTheme.typography.bodySmall, color = Pal.TextDim, maxLines = 1)
                        }
                        if (state.subtitle.isNotBlank()) Text(state.subtitle, style = MaterialTheme.typography.bodySmall, color = Pal.TextDim, maxLines = 1)
                    }
                }
                HorizontalDivider(color = Pal.Outline.copy(alpha = 0.5f))
                if (detailed) DetailedMenu(state) else SimpleMenu(state)
            }
        }
    }
}

@Composable
private fun SimpleMenu(state: ItemMenuState) {
    LazyVerticalGrid(
        GridCells.Fixed(4),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.heightIn(max = 420.dp)
    ) {
        items(state.options) { o ->
            Column(
                Modifier.clip(RoundedCornerShape(16.dp)).clickable { state.run(o) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(if (o.danger) Pal.Ember2.copy(alpha = 0.18f) else Pal.MauveDark),
                    contentAlignment = Alignment.Center
                ) { Icon(o.icon, o.label, tint = if (o.danger) Pal.Ember2 else Pal.OnMauve) }
                Spacer(Modifier.height(6.dp))
                Text(o.short, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 2)
            }
        }
    }
}

@Composable
private fun DetailedMenu(state: ItemMenuState) {
    Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
        if (state.info.isNotEmpty()) {
            Surface(color = Pal.Card, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                Column(Modifier.padding(12.dp)) {
                    state.info.forEach { i ->
                        Row(Modifier.padding(vertical = 2.dp)) {
                            Text(i.label, style = MaterialTheme.typography.bodySmall, color = Pal.TextDim, modifier = Modifier.width(96.dp))
                            Text(i.value, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        state.options.filter { !it.quick }.forEach { o ->
            Row(
                Modifier.fillMaxWidth().clickable { state.run(o) }.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(o.icon, null, tint = if (o.danger) Pal.Ember2 else Pal.Mauve)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(o.label, style = MaterialTheme.typography.bodyLarge, color = if (o.danger) Pal.Ember2 else Pal.Text)
                    o.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Pal.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                if (o.detail != null) Icon(Icons.Rounded.ChevronRight, null, tint = Pal.TextDim)
            }
        }
        val quick = state.options.filter { it.quick }
        if (quick.isNotEmpty()) {
            HorizontalDivider(color = Pal.Outline.copy(alpha = 0.5f))
            Row(Modifier.fillMaxWidth().padding(8.dp)) {
                quick.forEach { o ->
                    Row(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { state.run(o) }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(o.icon, null, tint = Pal.Mauve)
                        Spacer(Modifier.width(8.dp))
                        Text(o.label, style = MaterialTheme.typography.labelLarge, maxLines = 2)
                    }
                }
            }
        }
    }
}
