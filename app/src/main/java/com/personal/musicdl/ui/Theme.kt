package com.personal.musicdl.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Paleta oscura AMOLED con acento malva (inspirada en reproductores tipo Namida) + brasas del dragón. */
object Pal {
    val Black = Color(0xFF000000)
    val Surface = Color(0xFF0D0C0F)
    val Card = Color(0xFF18161B)
    val CardHi = Color(0xFF221F26)
    val Mauve = Color(0xFFC9A3C4)
    val MauveDeep = Color(0xFF8C6A88)
    val MauveDark = Color(0xFF4A3A48)
    val Text = Color(0xFFF2ECF1)
    val TextDim = Color(0xFFA79FA6)
    val Ember1 = Color(0xFFFFB347)
    val Ember2 = Color(0xFFFF4F6D)
    val Ember3 = Color(0xFFA45CFF)
    val Fire = Brush.linearGradient(listOf(Ember1, Ember2, Ember3))
    val FireH = Brush.horizontalGradient(listOf(Ember1, Ember2, Ember3))
    val Playing = Brush.horizontalGradient(listOf(Color(0xFF5B4358), Color(0x00000000)))
}

private val colors = darkColorScheme(
    primary = Pal.Mauve,
    onPrimary = Color(0xFF2A1C28),
    primaryContainer = Pal.MauveDark,
    onPrimaryContainer = Color(0xFFF6DDF1),
    secondary = Pal.Ember2,
    secondaryContainer = Pal.CardHi,
    onSecondaryContainer = Pal.Text,
    background = Pal.Black,
    onBackground = Pal.Text,
    surface = Pal.Black,
    onSurface = Pal.Text,
    surfaceVariant = Pal.Card,
    onSurfaceVariant = Pal.TextDim,
    surfaceContainer = Pal.Card,
    surfaceContainerHigh = Pal.CardHi,
    surfaceContainerHighest = Color(0xFF2A262E),
    surfaceContainerLow = Pal.Surface,
    outline = Color(0xFF3A353E),
    outlineVariant = Color(0xFF2A262E),
)

private val base = Typography()
private fun TextStyle.b(w: FontWeight = FontWeight.Bold) = copy(fontWeight = w)

private val typography = Typography(
    displaySmall = base.displaySmall.b(FontWeight.ExtraBold),
    headlineLarge = base.headlineLarge.b(FontWeight.ExtraBold),
    headlineMedium = base.headlineMedium.b(FontWeight.ExtraBold),
    headlineSmall = base.headlineSmall.b(FontWeight.ExtraBold),
    titleLarge = base.titleLarge.b(),
    titleMedium = base.titleMedium.b(),
    titleSmall = base.titleSmall.b(),
    bodyLarge = base.bodyLarge.b(FontWeight.SemiBold),
    bodyMedium = base.bodyMedium.b(FontWeight.SemiBold),
    bodySmall = base.bodySmall.b(FontWeight.Medium).copy(fontSize = 12.5.sp),
    labelLarge = base.labelLarge.b(),
    labelMedium = base.labelMedium.b(),
    labelSmall = base.labelSmall.b(),
)

@Composable
fun MusicTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
