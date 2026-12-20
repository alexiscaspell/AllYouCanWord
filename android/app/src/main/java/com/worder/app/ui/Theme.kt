package com.worder.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.worder.app.data.Settings
import com.worder.app.game.Mark

data class WorderColors(
    val bg: Color,
    val fg: Color,
    val muted: Color,
    val border: Color,
    val filledBorder: Color,
    val key: Color,
    val keyFg: Color,
    val correct: Color,
    val present: Color,
    val absent: Color,
    val onAccent: Color,
)

fun worderColors(settings: Settings): WorderColors {
    val dark = settings.dark
    val correct = when {
        settings.colorblind -> Color(0xFFF5793A)
        dark -> Color(0xFF538D4E)
        else -> Color(0xFF6AAA64)
    }
    val present = when {
        settings.colorblind -> Color(0xFF85C0F9)
        dark -> Color(0xFFB59F3B)
        else -> Color(0xFFC9B458)
    }
    return if (dark) {
        WorderColors(
            bg = Color(0xFF121213),
            fg = Color.White,
            muted = Color(0xFF818384),
            border = Color(0xFF3A3A3C),
            filledBorder = Color(0xFF565758),
            key = Color(0xFF818384),
            keyFg = Color.White,
            correct = correct,
            present = present,
            absent = Color(0xFF3A3A3C),
            onAccent = Color.White,
        )
    } else {
        WorderColors(
            bg = Color.White,
            fg = Color(0xFF1A1A1B),
            muted = Color(0xFF787C7E),
            border = Color(0xFFD3D6DA),
            filledBorder = Color(0xFF878A8C),
            key = Color(0xFFD3D6DA),
            keyFg = Color(0xFF1A1A1B),
            correct = correct,
            present = present,
            absent = Color(0xFF787C7E),
            onAccent = Color.White,
        )
    }
}

fun markColor(mark: Mark?, colors: WorderColors): Color? = when (mark) {
    Mark.CORRECT -> colors.correct
    Mark.PRESENT -> colors.present
    Mark.ABSENT -> colors.absent
    null -> null
}

@Composable
fun WorderTheme(settings: Settings, content: @Composable () -> Unit) {
    val colors = worderColors(settings)
    val scheme = if (settings.dark) {
        darkColorScheme(background = colors.bg, surface = colors.bg, onBackground = colors.fg, onSurface = colors.fg)
    } else {
        lightColorScheme(background = colors.bg, surface = colors.bg, onBackground = colors.fg, onSurface = colors.fg)
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

val ENGLISH_ROWS = listOf("QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM")
val SPANISH_ROWS = listOf("QWERTYUIOP", "ASDFGHJKLÑ", "ZXCVBNM")
