@file:OptIn(ExperimentalTextApi::class)

package dev.pschmitt.augh

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

/** The app's own words. Signs use [signFamily]. */
internal val AppFont =
    FontFamily(
        listOf(400, 500, 600, 700, 800).map {
            Font(
                R.font.archivo_text,
                weight = FontWeight(it),
                variationSettings = FontVariation.Settings(FontVariation.weight(it)),
            )
        }
    )

/** The heaviest weight, in any width from 62 to 125. */
private fun wide(width: Float) =
    FontFamily(
        Font(
            R.font.archivo_sign,
            weight = FontWeight.Black,
            variationSettings = FontVariation.Settings(FontVariation.width(width)),
        )
    )

/** For the name of the app and big headings. */
internal val WideFont = wide(118f)

private val signFamilies = mutableMapOf<Int, FontFamily>()

internal fun signFamily(font: FontChoice, width: Float): FontFamily =
    if (font.stretches) {
        synchronized(signFamilies) {
            signFamilies.getOrPut(width.toInt()) {
                wide(width.toInt().toFloat())
            }
        }
    } else font.systemFamily

private val Ink = Palette.INK.color
private val Cream = Palette.CREAM.color
private val Lemon = Palette.LEMON.color

private val DarkColors =
    darkColorScheme(
        primary = Lemon,
        onPrimary = Ink,
        primaryContainer = Cream,
        onPrimaryContainer = Ink,
        secondary = Palette.LILAC.color,
        onSecondary = Ink,
        secondaryContainer = Color(0xFF4A4156),
        onSecondaryContainer = Cream,
        tertiary = Palette.MINT.color,
        onTertiary = Ink,
        background = Ink,
        onBackground = Cream,
        surface = Ink,
        onSurface = Cream,
        surfaceVariant = Color(0xFF332C3D),
        onSurfaceVariant = Color(0xFFD5CCDB),
        surfaceContainerLowest = Color(0xFF110E16),
        surfaceContainerLow = Color(0xFF221C2A),
        surfaceContainer = Color(0xFF2A2333),
        surfaceContainerHigh = Color(0xFF332C3D),
        surfaceContainerHighest = Color(0xFF3E3649),
        inverseSurface = Cream,
        inverseOnSurface = Ink,
        inversePrimary = Color(0xFF6C2E70),
        outline = Color(0xFF9C93A8),
        outlineVariant = Color(0xFF4A4353),
        error = Color(0xFFFFB3AE),
        onError = Color(0xFF5C0A10),
    )

private val LightColors =
    lightColorScheme(
        primary = Ink,
        onPrimary = Lemon,
        primaryContainer = Ink,
        onPrimaryContainer = Cream,
        secondary = Palette.PLUM.color,
        onSecondary = Cream,
        secondaryContainer = Color(0xFFF0DDC4),
        onSecondaryContainer = Ink,
        tertiary = Color(0xFF236B54),
        onTertiary = Cream,
        background = Cream,
        onBackground = Ink,
        surface = Cream,
        onSurface = Ink,
        surfaceVariant = Color(0xFFF3E6D0),
        onSurfaceVariant = Color(0xFF564C5E),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFFBF0DE),
        surfaceContainer = Color(0xFFF7EAD5),
        surfaceContainerHigh = Color(0xFFF3E6D0),
        surfaceContainerHighest = Color(0xFFEBDCC3),
        inverseSurface = Ink,
        inverseOnSurface = Cream,
        inversePrimary = Lemon,
        outline = Color(0xFF7C7185),
        outlineVariant = Color(0xFFD9CBB6),
        error = Color(0xFFB3202C),
        onError = Color.White,
    )

private fun Typography.withFont(family: FontFamily): Typography {
    fun TextStyle.own() = copy(fontFamily = family)
    return Typography(
        displayLarge = displayLarge.own(),
        displayMedium = displayMedium.own(),
        displaySmall = displaySmall.own(),
        headlineLarge = headlineLarge.own(),
        headlineMedium = headlineMedium.own(),
        headlineSmall = headlineSmall.own(),
        titleLarge = titleLarge.own(),
        titleMedium = titleMedium.own(),
        titleSmall = titleSmall.own(),
        bodyLarge = bodyLarge.own(),
        bodyMedium = bodyMedium.own(),
        bodySmall = bodySmall.own(),
        labelLarge = labelLarge.own(),
        labelMedium = labelMedium.own(),
        labelSmall = labelSmall.own(),
    )
}

@Composable
internal fun AughTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = Typography().withFont(AppFont),
        content = content,
    )
}
