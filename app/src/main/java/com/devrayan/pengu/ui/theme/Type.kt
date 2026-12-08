@file:OptIn(ExperimentalTextApi::class)

package com.devrayan.pengu.ui.theme

import android.graphics.Typeface
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.sp
import java.io.File

/**
 * Resolves the active [FontFamily] from the user's selected font index or uploaded `.ttf`/`.otf` file.
 */
fun resolveAppFontFamily(fontIndex: Int, customFontPath: String = ""): FontFamily =
    when (fontIndex) {
        1 -> FontFamily.SansSerif
        2 -> FontFamily.Serif
        3 -> FontFamily.Monospace
        4 ->
            if (customFontPath.isNotBlank()) {
                runCatching {
                    val file = File(customFontPath)
                    if (file.exists() && file.length() > 0L) {
                        FontFamily(Typeface.createFromFile(file))
                    } else {
                        FontFamily.Default
                    }
                }.getOrDefault(FontFamily.Default)
            } else {
                FontFamily.Default
            }
        else -> FontFamily.Default
    }

/**
 * Builds a Material 3 [Typography] hierarchy using the requested [fontFamily].
 */
fun typographyFor(fontFamily: FontFamily): Typography =
    Typography().run {
        copy(
            displayLarge = displayLarge.copy(fontFamily = fontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp).applyTextDirection(),
            displayMedium = displayMedium.copy(fontFamily = fontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp).applyTextDirection(),
            displaySmall = displaySmall.copy(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp).applyTextDirection(),
            headlineLarge = headlineLarge.copy(fontFamily = fontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp).applyTextDirection(),
            headlineMedium = headlineMedium.copy(fontFamily = fontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp).applyTextDirection(),
            headlineSmall = headlineSmall.copy(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp).applyTextDirection(),
            titleLarge = titleLarge.copy(fontFamily = fontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp).applyTextDirection(),
            titleMedium = titleMedium.copy(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp).applyTextDirection(),
            titleSmall = titleSmall.copy(fontFamily = fontFamily, fontWeight = FontWeight.Medium, letterSpacing = (-0.1).sp).applyTextDirection(),
            bodyLarge = bodyLarge.copy(fontFamily = fontFamily, fontWeight = FontWeight.Normal, letterSpacing = (-0.1).sp).applyLinebreak().applyTextDirection(),
            bodyMedium = bodyMedium.copy(fontFamily = fontFamily, fontWeight = FontWeight.Normal).applyLinebreak().applyTextDirection(),
            bodySmall = bodySmall.copy(fontFamily = fontFamily, fontWeight = FontWeight.Normal).applyLinebreak().applyTextDirection(),
            labelLarge = labelLarge.copy(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold).applyTextDirection(),
            labelMedium = labelMedium.copy(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold).applyTextDirection(),
            labelSmall = labelSmall.copy(fontFamily = fontFamily, fontWeight = FontWeight.Medium).applyTextDirection(),
        )
    }

/**
 * Apple SF Pro-inspired typography hierarchy with crisp weights and tracking
 */
val Typography = typographyFor(FontFamily.Default)

private fun TextStyle.applyLinebreak(): TextStyle = this.copy(lineBreak = LineBreak.Paragraph)

private fun TextStyle.applyTextDirection(): TextStyle =
    this.copy(textDirection = TextDirection.Content)
