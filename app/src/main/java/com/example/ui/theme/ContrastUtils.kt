package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Pure WCAG 2.1 contrast helpers for verifying foreground/background pairings in tests.
 */
object ContrastUtils {
    const val WCAG_AA_NORMAL_TEXT = 4.5
    const val WCAG_AA_LARGE_TEXT_OR_UI = 3.0

    fun relativeLuminance(color: Color): Double {
        val r = linearizeChannel(color.red.toDouble())
        val g = linearizeChannel(color.green.toDouble())
        val b = linearizeChannel(color.blue.toDouble())
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun contrastRatio(foreground: Color, background: Color): Double {
        val effectiveFg = if (foreground.alpha < 1f) {
            compositeOver(foreground, background)
        } else {
            foreground
        }
        val l1 = relativeLuminance(effectiveFg)
        val l2 = relativeLuminance(background)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun compositeOver(foreground: Color, background: Color): Color {
        val a = foreground.alpha.coerceIn(0f, 1f)
        val inv = 1f - a
        return Color(
            red = foreground.red * a + background.red * inv,
            green = foreground.green * a + background.green * inv,
            blue = foreground.blue * a + background.blue * inv,
            alpha = 1f
        )
    }

    fun meetsNormalText(foreground: Color, background: Color): Boolean =
        contrastRatio(foreground, background) >= WCAG_AA_NORMAL_TEXT

    fun meetsLargeTextOrUi(foreground: Color, background: Color): Boolean =
        contrastRatio(foreground, background) >= WCAG_AA_LARGE_TEXT_OR_UI

    private fun linearizeChannel(channel: Double): Double {
        val c = channel.coerceIn(0.0, 1.0)
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
}
