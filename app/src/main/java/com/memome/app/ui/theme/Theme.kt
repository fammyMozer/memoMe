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

/** Red "ink on rose paper" palette. */
object Brand {
    val Paper = Color(0xFFFFF7F6)
    val PaperDark = Color(0xFF1C1314)
    val Ink = Color(0xFF4A0F17)
    val InkSoft = Color(0xFF8A3340)
    val Rose = Color(0xFFFBD3D8)
    val Red = Color(0xFFE2475B)
    val Blush = Color(0xFFFDE8EA)
}

private val LightColors = lightColorScheme(
    primary = Brand.Ink,
    onPrimary = Brand.Paper,
    primaryContainer = Brand.Rose,
    onPrimaryContainer = Brand.Ink,
    secondary = Brand.InkSoft,
    onSecondary = Color.White,
    secondaryContainer = Brand.Blush,
    onSecondaryContainer = Brand.Ink,
    tertiary = Brand.Red,
    background = Brand.Paper,
    onBackground = Brand.Ink,
    surface = Brand.Paper,
    onSurface = Brand.Ink,
    surfaceVariant = Brand.Blush,
    onSurfaceVariant = Brand.InkSoft,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFF0EF),
    surfaceContainer = Brand.Blush,
    surfaceContainerHigh = Color(0xFFF8D9DC),
    surfaceContainerHighest = Color(0xFFF3CACE),
    outline = Color(0xFFD99AA2),
    outlineVariant = Color(0xFFF2CDD1),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB3BC),
    onPrimary = Brand.Ink,
    primaryContainer = Color(0xFF6E1E2A),
    onPrimaryContainer = Color(0xFFFFD9DD),
    secondary = Color(0xFFF2A9B2),
    secondaryContainer = Color(0xFF3F2427),
    onSecondaryContainer = Color(0xFFFDE8EA),
    tertiary = Brand.Red,
    background = Brand.PaperDark,
    onBackground = Color(0xFFF8ECEC),
    surface = Brand.PaperDark,
    onSurface = Color(0xFFF8ECEC),
    surfaceVariant = Color(0xFF2E2023),
    onSurfaceVariant = Color(0xFFE2BFC3),
    surfaceContainerLowest = Color(0xFF140D0E),
    surfaceContainerLow = Color(0xFF221719),
    surfaceContainer = Color(0xFF2A1D20),
    surfaceContainerHigh = Color(0xFF332427),
    surfaceContainerHighest = Color(0xFF3D2C2F),
    outline = Color(0xFF8A6A6E),
    outlineVariant = Color(0xFF4F3A3D),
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

/**
 * Colors a memo can have. Each has a deep tone (title band, white text)
 * and a very light tint (the note body, black text).
 */
data class MemoColor(val key: String, val deep: Color, val tint: Color, val darkBody: Color)

val MEMO_COLORS: List<MemoColor> = listOf(
    MemoColor("default", Color(0xFF4A0F17), Color(0xFFFFF7F6), Color(0xFF2B2022)),
    MemoColor("yellow", Color(0xFF8A6100), Color(0xFFFFF8E1), Color(0xFF3A3020)),
    MemoColor("peach", Color(0xFFA8441F), Color(0xFFFFF0EA), Color(0xFF3B2620)),
    MemoColor("pink", Color(0xFF9C2E5A), Color(0xFFFFEEF4), Color(0xFF3A2129)),
    MemoColor("mint", Color(0xFF1E6B52), Color(0xFFEAF8F2), Color(0xFF1F3029)),
    MemoColor("sky", Color(0xFF1F5A99), Color(0xFFEBF3FD), Color(0xFF1E2A38)),
    MemoColor("lavender", Color(0xFF4B3F99), Color(0xFFF1F0FD), Color(0xFF26233A)),
)

fun memoColor(key: String): MemoColor = MEMO_COLORS.firstOrNull { it.key == key } ?: MEMO_COLORS[0]

/** The note body: a very light tint (a dark tone in dark mode). */
@Composable
fun MemoColor.background(): Color = if (isSystemInDarkTheme()) darkBody else tint

/** Text on the note body: black (light text in dark mode). */
@Composable
fun MemoColor.text(): Color = if (isSystemInDarkTheme()) Color(0xFFF5F0E6) else Color(0xFF1A1A1A)

/** The title band: the deep tone, with white text. */
fun MemoColor.header(): Color = deep
