package com.personal.musicdl.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.personal.musicdl.Song
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private fun easeOutBack(x: Float): Float {
    val c1 = 1.70158f; val c3 = c1 + 1f
    return 1f + c3 * (x - 1f).pow(3) + c1 * (x - 1f).pow(2)
}

/**
 * Animación al empezar una canción: una gota cae al agua, salpica, y de las ondas
 * emerge la carátula con el título. No bloquea los toques.
 */
@Composable
fun DropSplash(song: Song, onEnd: () -> Unit) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(song.id) {
        t.snapTo(0f)
        t.animateTo(1f, tween(2800, easing = LinearEasing))
        onEnd()
    }
    val p = t.value
    val fade = if (p > 0.82f) 1f - (p - 0.82f) / 0.18f else 1f
    val density = LocalDensity.current
    val accent = Pal.Mauve
    val ember = Pal.Ember2

    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { alpha = fade }) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val cx = w / 2f
        val waterY = h * 0.46f
        val dp = density.density

        Canvas(Modifier.fillMaxSize()) {
            // Velo para resaltar la escena
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f), Color.Transparent),
                startY = waterY - 260 * dp, endY = waterY + 200 * dp))
            // Superficie del agua
            drawLine(
                Brush.horizontalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.6f), Color.Transparent)),
                Offset(0f, waterY), Offset(w, waterY), strokeWidth = 2 * dp
            )
            // 1) La gota cae (0 → 0.28)
            if (p < 0.28f) {
                val k = p / 0.28f
                val y = -30 * dp + (waterY + 30 * dp) * k * k
                val r = 9 * dp
                val path = Path().apply {
                    moveTo(cx, y - r * 2.6f)
                    cubicTo(cx + r * 0.3f, y - r * 1.6f, cx + r, y - r * 0.6f, cx + r, y)
                    cubicTo(cx + r, y + r * 1.4f, cx - r, y + r * 1.4f, cx - r, y)
                    cubicTo(cx - r, y - r * 0.6f, cx - r * 0.3f, y - r * 1.6f, cx, y - r * 2.6f)
                    close()
                }
                drawPath(path, Brush.verticalGradient(listOf(Color.White, accent), startY = y - r * 2.6f, endY = y + r))
            } else {
                val k = (p - 0.28f) / 0.72f
                // 2) Ondas en el agua
                for (i in 0..3) {
                    val kk = (k * 1.4f - i * 0.16f).coerceIn(0f, 1f)
                    if (kk <= 0f || kk >= 1f) continue
                    val rx = kk * w * 0.48f
                    drawOval(
                        color = (if (i % 2 == 0) accent else ember).copy(alpha = (1f - kk) * 0.9f),
                        topLeft = Offset(cx - rx, waterY - rx * 0.18f),
                        size = Size(rx * 2, rx * 0.36f),
                        style = Stroke(width = (3f - i * 0.5f) * dp)
                    )
                }
                // 3) Salpicadura: gotitas que saltan y caen
                if (k < 0.55f) {
                    val q = k / 0.55f
                    for (j in 0 until 12) {
                        val ang = Math.toRadians(200.0 + j * (140.0 / 11))
                        val v = (90 + (j * 37) % 70) * dp
                        val x = cx + (cos(ang) * v * q).toFloat()
                        val y = waterY + (sin(ang) * v * q * 1.6f).toFloat() + 220 * dp * q * q
                        drawCircle(
                            color = if (j % 3 == 0) ember else accent,
                            radius = (4.5f - j % 3) * dp * (1f - q * 0.7f),
                            center = Offset(x, y),
                            alpha = 1f - q * 0.6f
                        )
                    }
                }
            }
        }

        // 4) La carátula emerge del agua con rebote y el título aparece debajo
        val q = ((p - 0.32f) / 0.22f).coerceIn(0f, 1f)
        if (q > 0f) {
            val s = easeOutBack(q)
            val size = 150.dp
            val half = with(density) { (size / 2).roundToPx() }
            val rise = with(density) { (1f - q) * 50.dp.toPx() }
            Box(
                Modifier
                    .offset { IntOffset((cx - half).roundToInt(), (waterY - half * 2 - 24 * dp + rise).roundToInt()) }
                    .size(size)
                    .graphicsLayer { scaleX = s; scaleY = s; alpha = q }
                    .border(3.dp, Pal.Fire, CircleShape)
                    .padding(5.dp)
            ) { SongArtImage(song, Modifier.fillMaxSize(), CircleShape) }

            val tq = ((p - 0.42f) / 0.2f).coerceIn(0f, 1f)
            Column(
                Modifier
                    .offset { IntOffset(0, (waterY + 18 * dp + (1f - tq) * 20 * dp).roundToInt()) }
                    .fillMaxWidth()
                    .graphicsLayer { alpha = tq },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(song.title, style = MaterialTheme.typography.titleLarge, color = Color.White, textAlign = TextAlign.Center,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 32.dp))
                Text(song.artist, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f), maxLines = 1)
            }
        }
    }
}

