package com.pulseeq.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.pulseeq.studio.R

/**
 * 1979 Vintage Hi-Fi Receiver & Studio Rack Palette
 * Walnut side panels, brushed dark anodized aluminum, warm tungsten amber,
 * phosphor green VU/LED meters, and cream silkscreen faceplate legends.
 */
object StudioColors {
    // Chassis & Wood
    val Obsidian = Color(0xFF14100D)        // Deep espresso-charcoal chassis background
    val NavBar = Color(0xFF1C1612)          // Brushed dark bronze bottom deck
    val SurfaceCard = Color(0xFF231C17)     // Anodized faceplate aluminum
    val SurfaceElevated = Color(0xFF2E251F) // Recessed control bay / button cap
    val SurfaceStroke = Color(0xFF524336)   // Beveled champagne/brass edge highlight
    val WoodDark = Color(0xFF3E2414)        // Walnut cheek shadow
    val WoodMid = Color(0xFF6B3E22)         // Walnut grain highlight
    val ScrewBrass = Color(0xFFA8895A)      // Corner faceplate screw heads

    // Warm Retro Illuminated Accents
    val Cyan = Color(0xFFFFB03A)            // Primary warm Tungsten Amber / Nixie glow
    val CyanDim = Color(0xFF8C5514)         // Dimmed amber trace
    val Amber = Color(0xFFFF7A2F)           // Warm Vacuum-Tube Orange (dynamics/BBS)
    val AmberDim = Color(0xFF7D3712)
    val Emerald = Color(0xFF59E88A)         // Vintage Phosphor Green (active / safe LED)
    val Violet = Color(0xFF5CE0C8)          // Retro VFD Aqua-Teal (PEQ / 3D stage)
    val Coral = Color(0xFFFF4D3D)           // Red Peak / Power Pilot Lamp LED

    // Dial Glass & Silkscreen Text
    val DialGlass = Color(0xFF0E0B08)       // Smoked glass display well
    val VuCream = Color(0xFFF3E4C2)         // Warm backlit VU meter dial face
    val TextPrimary = Color(0xFFF2E6D0)     // Cream engraved legend
    val TextSecondary = Color(0xFFBCA98D)   // Warm silver-taupe secondary label
    val TextMuted = Color(0xFF7A6A57)       // Subtle tick label
}

/**
 * Custom bundled OFL 1980s Hi-Fi retro typography:
 * - Display: Audiowide (iconic chrome/audio faceplate wordmark)
 * - Body:    Chakra Petch (geometric chamfered retro-tech UI)
 * - Mono:    Share Tech Mono (authentic VFD / oscilloscope numeric readouts)
 */
object StudioFonts {
    val Display = FontFamily(
        Font(R.font.audiowide_regular, FontWeight.Normal),
        Font(R.font.audiowide_regular, FontWeight.Bold),
        Font(R.font.audiowide_regular, FontWeight.ExtraBold)
    )
    val Engraved = FontFamily(
        Font(R.font.michroma_regular, FontWeight.Normal),
        Font(R.font.michroma_regular, FontWeight.Bold)
    )
    val Body = FontFamily(
        Font(R.font.chakra_petch_regular, FontWeight.Normal),
        Font(R.font.chakra_petch_medium, FontWeight.Medium),
        Font(R.font.chakra_petch_semibold, FontWeight.SemiBold),
        Font(R.font.chakra_petch_bold, FontWeight.Bold)
    )
    val Mono = FontFamily(
        Font(R.font.share_tech_mono, FontWeight.Normal),
        Font(R.font.share_tech_mono, FontWeight.Medium),
        Font(R.font.share_tech_mono, FontWeight.SemiBold),
        Font(R.font.share_tech_mono, FontWeight.Bold)
    )
}

private val RetroPalette = darkColorScheme(
    primary = StudioColors.Cyan,
    onPrimary = StudioColors.Obsidian,
    secondary = StudioColors.Amber,
    onSecondary = StudioColors.Obsidian,
    tertiary = StudioColors.Emerald,
    background = StudioColors.Obsidian,
    onBackground = StudioColors.TextPrimary,
    surface = StudioColors.SurfaceCard,
    onSurface = StudioColors.TextPrimary,
    surfaceVariant = StudioColors.SurfaceElevated,
    onSurfaceVariant = StudioColors.TextSecondary,
    outline = StudioColors.SurfaceStroke,
    error = StudioColors.Coral
)

private val RetroTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = StudioFonts.Display,
        fontWeight = FontWeight.Normal,
        fontSize = 20.sp,
        letterSpacing = 0.8.sp,
        color = StudioColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = StudioFonts.Display,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        letterSpacing = 0.7.sp,
        color = StudioColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = StudioFonts.Body,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        letterSpacing = 0.5.sp,
        color = StudioColors.TextPrimary
    ),
    titleSmall = TextStyle(
        fontFamily = StudioFonts.Body,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        letterSpacing = 0.4.sp,
        color = StudioColors.TextPrimary
    ),
    labelLarge = TextStyle(
        fontFamily = StudioFonts.Body,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        letterSpacing = 0.7.sp,
        color = StudioColors.TextPrimary
    ),
    labelMedium = TextStyle(
        fontFamily = StudioFonts.Mono,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        letterSpacing = 0.6.sp,
        color = StudioColors.TextSecondary
    ),
    labelSmall = TextStyle(
        fontFamily = StudioFonts.Mono,
        fontWeight = FontWeight.Normal,
        fontSize = 9.sp,
        letterSpacing = 0.5.sp,
        color = StudioColors.TextMuted
    ),
    bodyLarge = TextStyle(
        fontFamily = StudioFonts.Body,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        color = StudioColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = StudioFonts.Body,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        color = StudioColors.TextSecondary
    ),
    bodySmall = TextStyle(
        fontFamily = StudioFonts.Body,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        color = StudioColors.TextMuted
    )
)

@Composable
fun PulseEqTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RetroPalette,
        typography = RetroTypography,
        content = content
    )
}
