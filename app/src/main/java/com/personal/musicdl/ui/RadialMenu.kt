package com.personal.musicdl.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

data class RadialOption(val label: String, val icon: ImageVector, val danger: Boolean = false, val action: () -> Unit)

/** Estado del menú semicircular: se abre con pulsación larga y se elige arrastrando o tocando. */
class RadialMenuState {
    var visible by mutableStateOf(false); private set
    var title by mutableStateOf(""); private set
    var options by mutableStateOf<List<RadialOption>>(emptyList()); private set
    var anchor by mutableStateOf(Offset.Zero); private set
    var pointer by mutableStateOf<Offset?>(null)
    var dragging by mutableStateOf(false); private set
    var hovered by mutableIntStateOf(-1)
    var hitTest: (Offset) -> Int = { -1 }
    var onHover: (Int) -> Unit = {}

    fun move(p: Offset) {
        pointer = p
        val i = hitTest(p)
        if (i != hovered) { hovered = i; if (i >= 0) onHover(i) }
    }

    fun open(at: Offset, title: String, options: List<RadialOption>, drag: Boolean) {
        anchor = at; this.title = title; this.options = options
        dragging = drag; pointer = if (drag) at else null; hovered = -1; hitTest = { -1 }; visible = true
    }

    /** Al soltar el dedo: ejecuta la opción señalada o deja el menú abierto para tocar. */
    fun release() {
        dragging = false
        val i = hovered
        if (i in options.indices) { close(); options[i].action() }
        pointer = null
    }

    fun select(i: Int) { if (i in options.indices) { val o = options[i]; close(); o.action() } else close() }
    fun close() { visible = false; hovered = -1; pointer = null }
}

val LocalRadial = staticCompositionLocalOf { RadialMenuState() }

/** Pulsación larga (y arrastre) sobre este elemento abre el menú radial. */
@Composable
fun Modifier.radialMenu(key: Any, title: String, options: () -> List<RadialOption>): Modifier {
    val radial = LocalRadial.current
    val haptic = LocalHapticFeedback.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    val opts by rememberUpdatedState(options)
    return this
        .onGloballyPositioned { origin = it.positionInRoot() }
        .pointerInput(key) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val lp = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                radial.open(origin + lp.position, title, opts(), drag = true)
                lp.consume()
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    radial.move(origin + ch.position)
                    ch.consume()
                    if (!ch.pressed) { radial.release(); break }
                }
            }
        }
}

private val SegColorsNight = listOf(Color(0xFF5E17EB), Color(0xFF2A2630), Color(0xFFC86DE6))
private val SegColorsDay = listOf(Color(0xFF5E17EB), Color(0xFF3A3340), Color(0xFFB054D6))

@Composable
fun RadialMenuHost(state: RadialMenuState) {
    if (!state.visible) return
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val outer = with(density) { 138.dp.toPx() }
    val inner = with(density) { 58.dp.toPx() }
    val mid = (outer + inner) / 2
    val margin = with(density) { 12.dp.toPx() }
    val appear = remember { Animatable(0f) }
    LaunchedEffect(state.anchor) { appear.snapTo(0f); appear.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val up = state.anchor.y > h * 0.42f      // abajo de la pantalla → semicírculo hacia arriba
        val cx = state.anchor.x.coerceIn(outer + margin, w - outer - margin)
        val cy = if (up) state.anchor.y.coerceAtLeast(outer + margin * 4) else state.anchor.y.coerceAtMost(h - outer - margin * 4)
        val c = Offset(cx, cy)
        val n = state.options.size.coerceAtLeast(1)
        val base = if (up) 180f else 0f
        val seg = 180f / n

        fun hit(p: Offset): Int {
            val d = p - c
            val dist = hypot(d.x, d.y)
            if (dist < inner * 0.45f || dist > outer * 1.7f) return -1
            var ang = Math.toDegrees(atan2(d.y, d.x).toDouble()).toFloat()
            if (ang < 0) ang += 360f
            val rel = ang - base
            if (rel < -12f || rel > 192f) return -1
            return ((rel.coerceIn(0f, 179.99f)) / seg).toInt().coerceIn(0, n - 1)
        }

        // Seguir el dedo mientras se arrastra
        SideEffect {
            state.hitTest = ::hit
            state.onHover = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
        }
        state.hitTest = ::hit

        val colors = if (Pal.dark) SegColorsNight else SegColorsDay
        Box(
            Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f * appear.value.coerceIn(0f, 1f)))
                .pointerInput(c) { detectTapGestures { pos -> state.select(hit(pos)) } }
        ) {
            Canvas(Modifier.fillMaxSize().graphicsLayer {
                val s = 0.4f + 0.6f * appear.value
                scaleX = s; scaleY = s
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(cx / w, cy / h)
            }) {
                // Anillo guía (como el contorno de la referencia)
                drawArc(
                    color = Pal.Text.copy(alpha = 0.35f), startAngle = base + 180f, sweepAngle = 180f, useCenter = false,
                    topLeft = Offset(cx - mid, cy - mid), size = Size(mid * 2, mid * 2), style = Stroke(width = 2.dp.toPx())
                )
                state.options.forEachIndexed { i, o ->
                    val hov = i == state.hovered
                    val thick = (outer - inner) * (if (hov) 1.22f else 1f)
                    val r = mid + if (hov) 10.dp.toPx() else 0f
                    drawArc(
                        color = if (o.danger && hov) Pal.Ember2 else if (hov) Pal.Ember2.copy(alpha = 0.95f) else colors[i % colors.size],
                        startAngle = base + i * seg + 1.2f, sweepAngle = (seg - 2.4f) * appear.value.coerceAtMost(1f),
                        useCenter = false, topLeft = Offset(cx - r, cy - r), size = Size(r * 2, r * 2),
                        style = Stroke(width = thick)
                    )
                }
            }
            // Iconos
            state.options.forEachIndexed { i, o ->
                val hov = i == state.hovered
                val a = Math.toRadians((base + i * seg + seg / 2).toDouble())
                val r = (mid + if (hov) with(density) { 10.dp.toPx() } else 0f) * (0.4f + 0.6f * appear.value)
                val pos = Offset(cx + (cos(a) * r).toFloat(), cy + (sin(a) * r).toFloat())
                val half = with(density) { 14.dp.toPx() }
                Icon(
                    o.icon, o.label, tint = Color.White,
                    modifier = Modifier
                        .offset { IntOffset((pos.x - half).roundToInt(), (pos.y - half).roundToInt()) }
                        .size(28.dp)
                        .graphicsLayer { val s = if (hov) 1.25f else 1f; scaleX = s; scaleY = s }
                )
            }
            // Etiqueta en el centro
            val label = state.options.getOrNull(state.hovered)?.label ?: state.title
            val lw = with(density) { 150.dp.toPx() }
            Text(
                label, style = MaterialTheme.typography.labelLarge, color = Pal.Text, textAlign = TextAlign.Center,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .offset { IntOffset((cx - lw / 2).roundToInt(), (cy + if (up) 8.dp.roundToPx() else -40.dp.roundToPx()).roundToInt()) }
                    .width(150.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Pal.Card.copy(alpha = 0.92f))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}
