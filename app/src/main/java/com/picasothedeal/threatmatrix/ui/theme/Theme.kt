package com.picasothedeal.threatmatrix.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.picasothedeal.threatmatrix.R

// the same colors as the website, see web/src/index.css
@Immutable
data class Palette(
    val paper: Color,
    val ink: Color,
    val dim: Color,
    val faint: Color,
    val rule: Color,
    val overlay: Color,
    val critical: Color,
    val high: Color,
    val medium: Color,
    val low: Color
)

private val LightPalette = Palette(
    paper = Color(0xFFF1EFE9),
    ink = Color(0xFF111110),
    dim = Color(0xFF55534D),
    faint = Color(0xFF8D8A82),
    rule = Color(0xFFD6D3CA),
    overlay = Color(0x47111110),
    critical = Color(0xFFD63A1A),
    high = Color(0xFFB85A00),
    medium = Color(0xFF86700A),
    low = Color(0xFF4C7059)
)

private val DarkPalette = Palette(
    paper = Color(0xFF0C0C0B),
    ink = Color(0xFFE9E7E0),
    dim = Color(0xFFA09D95),
    faint = Color(0xFF6B6963),
    rule = Color(0xFF2A2927),
    overlay = Color(0x99000000),
    critical = Color(0xFFFF6A45),
    high = Color(0xFFEBA25A),
    medium = Color(0xFFD6BF5C),
    low = Color(0xFF8FB89E)
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

val HankenGrotesk = FontFamily(
    Font(R.font.hanken_grotesk_regular, FontWeight.Normal),
    Font(R.font.hanken_grotesk_medium, FontWeight.Medium)
)

val FragmentMono = FontFamily(Font(R.font.fragment_mono, FontWeight.Normal))

private val AppTypography = Typography(
    bodyLarge = TextStyle(fontFamily = HankenGrotesk, fontSize = 15.sp, lineHeight = 21.75.sp, letterSpacing = 0.em)
)

@Composable
fun ThreatMatrixTheme(dark: Boolean, content: @Composable () -> Unit) {
    val palette = if (dark) DarkPalette else LightPalette
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val controller = WindowCompat.getInsetsController((view.context as Activity).window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    val scheme = if (dark) {
        darkColorScheme(primary = palette.ink, onPrimary = palette.paper, background = palette.paper, onBackground = palette.ink, surface = palette.paper, onSurface = palette.ink)
    } else {
        lightColorScheme(primary = palette.ink, onPrimary = palette.paper, background = palette.paper, onBackground = palette.ink, surface = palette.paper, onSurface = palette.ink)
    }

    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
    }
}
