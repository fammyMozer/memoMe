package com.memome.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Warm "paper and ink" palette. */
object Brand {
    val Paper = Color(0xFFFFFBF2)
    val PaperDark = Color(0xFF1C1915)
    val Ink = Color(0xFF412402)
    val InkSoft = Color(0xFF854F0B)
    val Honey = Color(0xFFFAC775)
    val HoneyDeep = Color(0xFFEF9F27)
    val Cream = Color(0xFFFAEEDA)
}

private val LightColors = lightColorScheme(
    primary = Brand.Ink,
    onPrimary = Brand.Cream,
    primaryContainer = Brand.Honey,
    onPrimaryContainer = Brand.Ink,
    secondary = Brand.InkSoft,
    onSecondary = Color.White,
    secondaryContainer = Brand.Cream,
    onSecondaryContainer = Brand.Ink,
    tertiary = Brand.HoneyDeep,
    background = Brand.Paper,
    onBackground = Brand.Ink,
    surface = Brand.Paper,
    onSurface = Brand.Ink,
    surfaceVariant = Brand.Cream,
    onSurfaceVariant = Brand.InkSoft,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFF6E6),
    surfaceContainer = Brand.Cream,
    surfaceContainerHigh = Color(0xFFF7E6C8),
    surfaceContainerHighest = Color(0xFFF2DDB8),
    outline = Color(0xFFD9B77A),
    outlineVariant = Color(0xFFEEDDB5),
)

private val DarkColors = darkColorScheme(
    primary = Brand.Honey,
    onPrimary = Brand.Ink,
    primaryContainer = Color(0xFF5C4300),
    onPrimaryContainer = Color(0xFFFFDF9E),
    secondary = Color(0xFFF2C98A),
    secondaryContainer = Color(0xFF3A2E1C),
    onSecondaryContainer = Color(0xFFFAEEDA),
    tertiary = Brand.HoneyDeep,
    background = Brand.PaperDark,
    onBackground = Color(0xFFF5F0E6),
    surface = Brand.PaperDark,
    onSurface = Color(0xFFF5F0E6),
    surfaceVariant = Color(0xFF2E2820),
    onSurfaceVariant = Color(0xFFD9C7A5),
    surfaceContainerLowest = Color(0xFF15130F),
    surfaceContainerLow = Color(0xFF221E18),
    surfaceContainer = Color(0xFF2A251E),
    surfaceContainerHigh = Color(0xFF332D24),
    surfaceContainerHighest = Color(0xFF3D362B),
    outline = Color(0xFF7A6A50),
    outlineVariant = Color(0xFF4A4134),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun MemoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        shapes = AppShapes,
        content = content,
    )
}

/** Background colors a memo can have, like sticky notes. */
data class MemoColor(val key: String, val light: Color, val dark: Color, val ink: Color)

val MEMO_COLORS: List<MemoColor> = listOf(
    MemoColor("default", Color(0xFFFFFFFF), Color(0xFF2A251E), Color(0xFF2C2C2A)),
    MemoColor("yellow", Color(0xFFFFE299), Color(0xFF5C4300), Color(0xFF412402)),
    MemoColor("peach", Color(0xFFF9CDB9), Color(0xFF6B3420), Color(0xFF4A1B0C)),
    MemoColor("pink", Color(0xFFF6CADA), Color(0xFF6A2840), Color(0xFF4B1528)),
    MemoColor("mint", Color(0xFFB7EAD7), Color(0xFF1E5446), Color(0xFF04342C)),
    MemoColor("sky", Color(0xFFC5DDF6), Color(0xFF1E4466), Color(0xFF042C53)),
    MemoColor("lavender", Color(0xFFD9D6F8), Color(0xFF3A3478), Color(0xFF26215C)),
)

fun memoColor(key: String): MemoColor = MEMO_COLORS.firstOrNull { it.key == key } ?: MEMO_COLORS[0]

@Composable
fun MemoColor.background(): Color = if (isSystemInDarkTheme()) dark else light

@Composable
fun MemoColor.text(): Color = if (isSystemInDarkTheme()) Color(0xFFF5F0E6) else ink
