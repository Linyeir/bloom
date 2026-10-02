package net.linyeir.bloom.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import net.linyeir.bloom.R

/** Farbtöne einer Palette. t1 (hellste) … t3, strong (kräftig, für Text und Akzente). */
@Immutable
data class BloomPalette(
    val id: String,
    /** Anzeigename in Onboarding und Einstellungen. */
    val name: String,
    val bg: Color,
    val card: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val t1: Color,
    val t2: Color,
    val t25: Color,
    val t3: Color,
    val strong: Color,
    val dim: Color,
    /** Zweit- und Drittfarbe der Palette (Pfirsich/Minze usw.), für Vorschau und Illustrationen. */
    val a2: Color,
    val a3: Color,
    val skin1: Color = Color(0xFFF6CDB8),
    val skin2: Color = Color(0xFFE4A992),
    val hair: Color = Color(0xFF3E3550),
    val leaf: Color = Color(0xFF8DC0A6),
)

object Palettes {
    val Lavender = BloomPalette(
        "lavender", "Lavender", bg = Color(0xFFFBF5EE), card = Color(0xFFFFFBF6), ink = Color(0xFF3E3550), muted = Color(0xFF6B6279),
        line = Color(0xFFEAE0D6), t1 = Color(0xFFEDE6FA), t2 = Color(0xFFD9CCF4), t25 = Color(0xFFC8B9EC), t3 = Color(0xFFB7A5E3),
        strong = Color(0xFF6B579C), dim = Color(0xFFE7E0DA), a2 = Color(0xFFF9D3BA), a3 = Color(0xFFD3EEDF),
    )
    val Rose = BloomPalette(
        "rose", "Rosé", bg = Color(0xFFFCF4EF), card = Color(0xFFFFFAF6), ink = Color(0xFF4A3338), muted = Color(0xFF775E63),
        line = Color(0xFFEEE0D8), t1 = Color(0xFFFBE3E7), t2 = Color(0xFFF4CDD3), t25 = Color(0xFFECB8C1), t3 = Color(0xFFE3A3AE),
        strong = Color(0xFF984A5A), dim = Color(0xFFE9DFD9), a2 = Color(0xFFD6E5CE), a3 = Color(0xFFFAEBB6), hair = Color(0xFF4A3338), leaf = Color(0xFF9FBF94),
    )
    val Sky = BloomPalette(
        "sky", "Sky", bg = Color(0xFFF8F5EF), card = Color(0xFFFFFCF8), ink = Color(0xFF2E3950), muted = Color(0xFF5E6780),
        line = Color(0xFFE5E1DA), t1 = Color(0xFFE4EFFA), t2 = Color(0xFFCCE0F5), t25 = Color(0xFFB9D2EF), t3 = Color(0xFFA5C3E8),
        strong = Color(0xFF47629A), dim = Color(0xFFE3E0DA), a2 = Color(0xFFE2D4F2), a3 = Color(0xFFFBDABD), hair = Color(0xFF2E3950), leaf = Color(0xFF8DBFA8),
    )
    val all = listOf(Lavender, Rose, Sky)
    fun byId(id: String) = all.firstOrNull { it.id == id } ?: Lavender
}

val LocalPalette = staticCompositionLocalOf { Palettes.Lavender }

@OptIn(ExperimentalTextApi::class)
val Fraunces = FontFamily(
    Font(R.font.fraunces, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.fraunces, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
)

@OptIn(ExperimentalTextApi::class)
val Nunito = FontFamily(
    Font(R.font.nunito, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.nunito, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.nunito, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

object BloomType {
    val display = TextStyle(fontFamily = Fraunces, fontWeight = FontWeight.SemiBold, fontSize = 36.sp, lineHeight = 40.sp)
    val title = TextStyle(fontFamily = Fraunces, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 34.sp)
    val cardTitle = TextStyle(fontFamily = Fraunces, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
    val body = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp)
    val label = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    val overline = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 0.8.sp)
    val bigNumber = TextStyle(fontFamily = Fraunces, fontWeight = FontWeight.SemiBold, fontSize = 64.sp)
}

@Composable
fun BloomTheme(palette: BloomPalette = Palettes.Lavender, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(
            colorScheme = lightColorScheme(
                primary = palette.strong,
                background = palette.bg,
                surface = palette.card,
                onBackground = palette.ink,
                onSurface = palette.ink,
            ),
            content = content,
        )
    }
}
