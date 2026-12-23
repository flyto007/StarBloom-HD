package com.starbloom.hd.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** StarBloom HD design tokens: deep-space navy, mint aurora, sky blue and warm starlight. */
object SB {
    val BgDeep = Color(0xFF050E1A)
    val Bg = Color(0xFF071525)
    val PanelTop = Color(0xFF132C45)
    val PanelBottom = Color(0xFF0B1B2D)
    val PanelSolid = Color(0xFF0F2237)
    val Mint = Color(0xFF6EF2D2)
    val MintSoft = Color(0xFF9AF7E1)
    val Sky = Color(0xFF69C8FF)
    val SkySoft = Color(0xFF9ADFFF)
    val Gold = Color(0xFFFFD58A)
    val Cream = Color(0xFFFFF3D6)
    val Coral = Color(0xFFFF8C95)
    val Amber = Color(0xFFFFBF69)
    val Violet = Color(0xFFB6A6FF)
    val TextPrimary = Color(0xFFF2F8FF)
    val TextSecondary = Color(0xFFB9CCDF)
    val TextMuted = Color(0xFF8099B3)
    val Ink = Color(0xFF042126)
    val Divider = Color(0xFF1C3852)
    val Outline = Color(0x24FFFFFF)
    val SuccessSurface = Color(0xFF0D332F)
    val WarningSurface = Color(0xFF332511)
    val Danger = Color(0xFFFF929B)
}

object SBType {
    val Brand = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = 0.4.sp, color = SB.TextPrimary)
    val PageTitle = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.3).sp, color = SB.TextPrimary)
    val PageSubtitle = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp, color = SB.TextSecondary)
    val Overline = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.6.sp, color = SB.Mint)
    val CardTitle = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp, color = SB.TextPrimary)
    val Body = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 22.sp, color = SB.TextSecondary)
    val Small = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 18.sp, color = SB.TextMuted)
    val Label = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 0.2.sp, color = SB.TextSecondary)
    val Mono = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 18.sp, color = SB.MintSoft)
}

private val StarBloomColorScheme = darkColorScheme(
    primary = SB.Mint,
    onPrimary = SB.Ink,
    primaryContainer = SB.SuccessSurface,
    onPrimaryContainer = SB.MintSoft,
    secondary = SB.Sky,
    onSecondary = SB.Ink,
    background = SB.BgDeep,
    onBackground = SB.TextPrimary,
    surface = SB.PanelSolid,
    onSurface = SB.TextPrimary,
    surfaceVariant = SB.PanelTop,
    onSurfaceVariant = SB.TextSecondary,
    error = SB.Danger,
    onError = SB.Ink,
    outline = SB.Divider
)

private val StarBloomTypography = Typography(
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 15.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 22.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
)

@Composable
fun StarBloomTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StarBloomColorScheme,
        typography = StarBloomTypography,
        content = content
    )
}
