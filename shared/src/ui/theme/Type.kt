package id.andreasmlbngaol.agent.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import id.andreasmlbngaol.agent.resources.GoogleSansFlex_24pt_Bold
import id.andreasmlbngaol.agent.resources.GoogleSansFlex_24pt_Medium
import id.andreasmlbngaol.agent.resources.GoogleSansFlex_24pt_Regular
import id.andreasmlbngaol.agent.resources.Res
import org.jetbrains.compose.resources.Font

enum class FontScalePreset(val label: String, val scale: Float) {
    SMALL("Small", 0.9f),
    NORMAL("Normal", 1.0f),
    LARGE("Large", 1.12f),
    XLARGE("X-Large", 1.24f);

    companion object {
        fun fromName(raw: String?): FontScalePreset =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NORMAL
    }
}

@Composable
fun agentFontFamily(): FontFamily = FontFamily(
    Font(Res.font.GoogleSansFlex_24pt_Regular, FontWeight.Normal),
    Font(Res.font.GoogleSansFlex_24pt_Medium, FontWeight.Medium),
    Font(Res.font.GoogleSansFlex_24pt_Bold, FontWeight.Bold),
)

private fun ts(f: FontFamily, size: Int, line: Int, track: Double, w: FontWeight, scale: Float) =
    TextStyle(
        fontFamily = f,
        fontSize = (size * scale).sp,
        lineHeight = (line * scale).sp,
        letterSpacing = (track * scale).sp,
        fontWeight = w,
    )

// Design tokens mirrored from Studio (Google Sans Flex + Emphasized styles) with user font scale.
@Composable
fun agentTypography(fontScale: Float = 1.0f): Typography {
    val f = agentFontFamily()
    return Typography(
        displayLarge = ts(f, 57, 64, -0.25, FontWeight.Normal, fontScale),
        displayMedium = ts(f, 45, 52, 0.0, FontWeight.Normal, fontScale),
        displaySmall = ts(f, 36, 44, 0.0, FontWeight.Normal, fontScale),
        headlineLarge = ts(f, 32, 40, 0.0, FontWeight.Normal, fontScale),
        headlineMedium = ts(f, 28, 36, 0.0, FontWeight.Normal, fontScale),
        headlineSmall = ts(f, 24, 32, 0.0, FontWeight.Normal, fontScale),
        titleLarge = ts(f, 22, 28, 0.0, FontWeight.Normal, fontScale),
        titleMedium = ts(f, 16, 24, 0.15, FontWeight.Medium, fontScale),
        titleSmall = ts(f, 14, 20, 0.1, FontWeight.Medium, fontScale),
        bodyLarge = ts(f, 16, 24, 0.5, FontWeight.Normal, fontScale),
        bodyMedium = ts(f, 14, 20, 0.25, FontWeight.Normal, fontScale),
        bodySmall = ts(f, 12, 16, 0.4, FontWeight.Normal, fontScale),
        labelLarge = ts(f, 14, 20, 0.1, FontWeight.Medium, fontScale),
        labelMedium = ts(f, 12, 16, 0.5, FontWeight.Medium, fontScale),
        labelSmall = ts(f, 11, 16, 0.5, FontWeight.Medium, fontScale),
        displayLargeEmphasized = ts(f, 57, 64, -0.25, FontWeight.Bold, fontScale),
        displayMediumEmphasized = ts(f, 45, 52, 0.0, FontWeight.Bold, fontScale),
        displaySmallEmphasized = ts(f, 36, 44, 0.0, FontWeight.Bold, fontScale),
        headlineLargeEmphasized = ts(f, 32, 40, 0.0, FontWeight.Bold, fontScale),
        headlineMediumEmphasized = ts(f, 28, 36, 0.0, FontWeight.Bold, fontScale),
        headlineSmallEmphasized = ts(f, 24, 32, 0.0, FontWeight.Bold, fontScale),
        titleLargeEmphasized = ts(f, 22, 28, 0.0, FontWeight.Bold, fontScale),
        titleMediumEmphasized = ts(f, 16, 24, 0.15, FontWeight.Bold, fontScale),
        titleSmallEmphasized = ts(f, 14, 20, 0.1, FontWeight.Bold, fontScale),
        labelLargeEmphasized = ts(f, 14, 20, 0.1, FontWeight.Bold, fontScale),
        labelMediumEmphasized = ts(f, 12, 16, 0.5, FontWeight.Bold, fontScale),
        labelSmallEmphasized = ts(f, 11, 16, 0.5, FontWeight.Bold, fontScale),
    )
}
