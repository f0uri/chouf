package com.youssef.chouf

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * The token sheet, as approved: the same colours, the same type scale, the same radii as سكون.
 *
 * No lineHeight is set on Arabic: the font's own leading is what keeps the diacritics off the
 * line above, and a fixed line height is what used to cut them.
 */
object Tokens {
    val Red = Color(0xFFFA2D48)
    val Green = Color(0xFF34C759)
    val InkLight = Color(0xFF000000)
    val InkDark = Color(0xFFFFFFFF)
    val PageLight = Color(0xFFF2F2F7)
    val PageDark = Color(0xFF000000)
    val CardLight = Color(0xFFFFFFFF)
    val CardDark = Color(0xFF1C1C1E)
    /** #767680 at 12% in the light theme, the same fill in the dark one. */
    val FieldLight = Color(0x1F767680)
    val FieldDark = Color(0x33EBEBF5)
    val MutedLight = Color(0x993C3C43)
    val MutedDark = Color(0x99EBEBF5)
}

val PlexArabic = FontFamily(
    Font(R.font.ibm_plex_sans_arabic_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_arabic_semibold, FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_arabic_bold, FontWeight.Bold)
)

private val ChoufType = Typography(
    displaySmall = TextStyle(fontFamily = PlexArabic, fontWeight = FontWeight.SemiBold, fontSize = 34.sp),
    titleMedium = TextStyle(fontFamily = PlexArabic, fontWeight = FontWeight.Medium, fontSize = 17.sp),
    bodyMedium = TextStyle(fontFamily = PlexArabic, fontWeight = FontWeight.Normal, fontSize = 14.sp),
    labelSmall = TextStyle(fontFamily = PlexArabic, fontWeight = FontWeight.Normal, fontSize = 13.sp)
)

private val Light = lightColorScheme(
    primary = Tokens.Red,
    secondary = Tokens.Green,
    background = Tokens.PageLight,
    surface = Tokens.CardLight,
    onBackground = Tokens.InkLight,
    onSurface = Tokens.InkLight,
    surfaceVariant = Tokens.FieldLight,
    onSurfaceVariant = Tokens.MutedLight
)

private val Dark = darkColorScheme(
    primary = Tokens.Red,
    secondary = Tokens.Green,
    background = Tokens.PageDark,
    surface = Tokens.CardDark,
    onBackground = Tokens.InkDark,
    onSurface = Tokens.InkDark,
    surfaceVariant = Tokens.FieldDark,
    onSurfaceVariant = Tokens.MutedDark
)

@Composable
fun ChoufTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = ChoufType,
        content = content
    )
}
