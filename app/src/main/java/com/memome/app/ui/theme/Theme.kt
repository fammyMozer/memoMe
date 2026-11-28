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

/** Background colors a memo can have, like sticky notes. */
data class MemoColor(val key: String, val light: Color, val dark: Color, val ink: Color)

val MEMO_COLORS: List<MemoColor> = listOf(
    MemoColor("default", Color(0xFFFFFFFF), Color(0xFF2B2022), Color(0xFF4A0F17)),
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
