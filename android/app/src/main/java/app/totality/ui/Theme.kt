package app.totality.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.totality.R

/** Brand tokens — black and white only (see brand/). */
object Brand {
    val Daylight = Color(0xFFEEEEEA)
    val Corona = Color(0xFFFAFAF8)
    val HalfLight = Color(0xFF8D8D91)
    val Penumbra = Color(0xFF2C2C30)
    val Umbra = Color(0xFF0E0E10)
    val Muted = Color(0xFF5D5D61)
}

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, weight: Int) =
    Font(res, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

object Fonts {
    val Heading = FontFamily(variable(R.font.schibsted_grotesk, 800))
    val Body = FontFamily(variable(R.font.ibm_plex_sans, 400), variable(R.font.ibm_plex_sans, 600))
    val Mono = FontFamily(variable(R.font.jetbrains_mono, 500))
}

@Composable
fun TotalityTheme(dark: Boolean = false, content: @Composable () -> Unit) {
    val colors = if (dark) {
        darkColorScheme(
            background = Brand.Umbra, surface = Brand.Umbra, onBackground = Brand.Corona, onSurface = Brand.Corona,
            primary = Brand.Corona, onPrimary = Brand.Umbra, outline = Brand.Penumbra,
        )
    } else {
        lightColorScheme(
            background = Brand.Daylight, surface = Brand.Daylight, onBackground = Brand.Umbra, onSurface = Brand.Umbra,
            primary = Brand.Umbra, onPrimary = Brand.Corona, outline = Brand.Umbra,
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}
