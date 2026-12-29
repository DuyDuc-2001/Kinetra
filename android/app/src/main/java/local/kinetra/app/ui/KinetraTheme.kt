package local.kinetra.app.ui

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import local.kinetra.app.R

internal val LocalKinetraDarkTheme = staticCompositionLocalOf { false }

internal fun kinetraWindowBackground(dark: Boolean) = if (dark) Color(0xFF080B10) else Color(0xFFF4F7FC)

val ActionBlue = Color(0xFF1263FA)
val BrandNavy = Color(0xFF041854)
val SuccessGreen = Color(0xFF09BF81)
val BeVietnamPro = FontFamily(
    Font(R.font.be_vietnam_pro_400, FontWeight.Normal),
    Font(R.font.be_vietnam_pro_500, FontWeight.Medium),
    Font(R.font.be_vietnam_pro_600, FontWeight.SemiBold),
    Font(R.font.be_vietnam_pro_700, FontWeight.Bold),
    Font(R.font.be_vietnam_pro_800, FontWeight.ExtraBold),
)

private fun type(size: Int, line: Int, weight: FontWeight = FontWeight.Medium, spacing: Float = -.25f) =
    TextStyle(fontFamily = BeVietnamPro, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = spacing.sp)

@Composable
fun KinetraTheme(dark: Boolean, content: @Composable () -> Unit) {
    val colors = if (dark) darkColorScheme(
        primary = Color(0xFF589AFF), onPrimary = Color.White,
        background = kinetraWindowBackground(dark), onBackground = Color(0xFFF6F8FF),
        surface = Color(0xFF161A22), onSurface = Color(0xFFF6F8FF),
        onSurfaceVariant = Color(0xFF9BAAC0), outline = Color(0xFF272E3D),
        outlineVariant = Color(0xFF272E3D), secondaryContainer = Color(0xFF182D4E),
        onSecondaryContainer = Color(0xFF589AFF), surfaceVariant = Color(0xFF1B252F),
    ) else lightColorScheme(
        primary = ActionBlue, onPrimary = Color.White,
        background = kinetraWindowBackground(dark), onBackground = Color(0xFF121E35),
        surface = Color.White, onSurface = Color(0xFF121E35),
        onSurfaceVariant = Color(0xFF687890), outline = Color(0xFFE6ECF5),
        outlineVariant = Color(0xFFE6ECF5), secondaryContainer = Color(0xFFEAF2FF),
        onSecondaryContainer = ActionBlue, surfaceVariant = Color(0xFFE6EBF0),
    )
    CompositionLocalProvider(LocalKinetraDarkTheme provides dark) {
    MaterialTheme(
        colorScheme = colors,
        typography = Typography(
            displayLarge = type(60, 68, FontWeight.Bold, -3f),
            displayMedium = type(43, 58, FontWeight.Bold, -2f),
            displaySmall = type(41, 48, FontWeight.Bold, -2f),
            headlineLarge = type(24, 32, FontWeight.Bold, -1f),
            headlineMedium = type(23, 32, FontWeight.Bold, -.6f),
            headlineSmall = type(20, 28, FontWeight.Bold, -.6f),
            titleLarge = type(24, 32, FontWeight.Bold, -1f),
            titleMedium = type(17, 24, FontWeight.Bold, -.55f),
            titleSmall = type(14, 21, FontWeight.Bold),
            bodyLarge = type(15, 24), bodyMedium = type(13, 20), bodySmall = type(12, 19),
            labelLarge = type(15, 22, FontWeight.Bold),
            labelMedium = type(11, 17, FontWeight.Medium), labelSmall = type(10, 15, FontWeight.SemiBold),
        ), content = content,
    )
    }
}
