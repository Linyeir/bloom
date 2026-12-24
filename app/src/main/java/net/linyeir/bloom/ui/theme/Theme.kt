package net.linyeir.bloom.ui.theme

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import net.linyeir.bloom.R

/** A sky over water: flat rings around the sun, from the outside in, and the solid water below. */
@Immutable
data class Sky(
    /** Five rings, the outermost first. */
    val rings: List<Color>,
    val petal: Color,
    val sun: Color,
    /** Text on this sky. */
    val ink: Color,
    val water: Color,
    /** The sun's reflection just under the horizon. */
    val reflection: Color,
    /** Dark sky, so the status bar icons have to be light. */
    val dark: Boolean = false,
)

/** A palette is a morning: three skies and the tones for everything on the water and in the settings. */
@Immutable
data class BloomPalette(
    val id: String,
    /** Display name in onboarding and settings. */
    val name: String,
    /** Wake: first light. */
    val dawn: Sky,
    /** Move, Grow and the done screen: a clear morning. */
    val day: Sky,
    /** Settle: the light is going. */
    val dusk: Sky,
    /** Dark text on light ground, also on [light]. */
    val ink: Color,
    val water: Color,
    /** Glints, main buttons and chosen things on the water. */
    val light: Color,
    val onWater: Color,
    /** Quieter text on the water. */
    val soft: Color,
    /** Second buttons on the water, with white text. */
    val raised: Color,
    val waterTrack: Color,
    /** Settings: the ground, quieter text and the "off" tones on it. */
    val ground: Color,
    val muted: Color,
    val off: Color,
    val quiet: Color,
    val track: Color,
    /** The figure's outfit, light to dark. */
    val outfit: List<Color>,
)

/** Full-screen tones for closed eyes: the background and four breathing circles, from the outside in. */
@Immutable
data class Lids(val ground: Color, val circles: List<Color>)

private fun colors(vararg argb: Long) = argb.map { Color(it) }

object Palettes {
    val Lavender = BloomPalette(
        "lavender", "Lavender",
        dawn = Sky(
            colors(0xFFB7A5E3, 0xFFC9B4EA, 0xFFDEC3EC, 0xFFF3CDDD, 0xFFFCD8C8),
            petal = Color(0xFFB7A5E3), sun = Color(0xFFFFEFC8), ink = Color(0xFF2A1F4C), water = Color(0xFF5D4A92), reflection = Color(0xFFD9C6EA),
        ),
        day = Sky(
            colors(0xFFC3D3F7, 0xFFD3DDF9, 0xFFE6E3F7, 0xFFF8E5E6, 0xFFFFEBD3),
            petal = Color(0xFFB7A5E3), sun = Color(0xFFFFE9B4), ink = Color(0xFF2A1F4C), water = Color(0xFF5D4A92), reflection = Color(0xFFD9C6EA),
        ),
        dusk = Sky(
            colors(0xFF45376F, 0xFF594580, 0xFF74558F, 0xFF9A6C93, 0xFFC68D93),
            petal = Color(0xFF7C62A6), sun = Color(0xFFFFDDB0), ink = Color(0xFFF8F1FF), water = Color(0xFF2C2250), reflection = Color(0xFFC3A5BD), dark = true,
        ),
        ink = Color(0xFF2A1F4C), water = Color(0xFF5D4A92), light = Color(0xFFFFE9BE), onWater = Color(0xFFF8F1FF), soft = Color(0xFFDCD0F5),
        raised = Color(0xFF7360AB), waterTrack = Color(0xFF7F6DB5),
        ground = Color(0xFFECE4FB), muted = Color(0xFF5A4C80), off = Color(0xFFBCABDF), quiet = Color(0xFFD9CCF2), track = Color(0xFFCDBEEB),
        outfit = colors(0xFFA48FDB, 0xFF7E68BD, 0xFF46367A),
    )
    val Rose = BloomPalette(
        "rose", "Rosé",
        dawn = Sky(
            colors(0xFFE79DAE, 0xFFEEB0B7, 0xFFF5C3BE, 0xFFFAD3C0, 0xFFFCE1C5),
            petal = Color(0xFFE79DAE), sun = Color(0xFFFFF1CE), ink = Color(0xFF451A29), water = Color(0xFF8C4055), reflection = Color(0xFFF0C3C3),
        ),
        day = Sky(
            colors(0xFFF6CBD5, 0xFFF9D8DB, 0xFFFBE3DF, 0xFFFDEBDD, 0xFFFFF0D3),
            petal = Color(0xFFE79DAE), sun = Color(0xFFFFE6AE), ink = Color(0xFF451A29), water = Color(0xFF8C4055), reflection = Color(0xFFF0C3C3),
        ),
        dusk = Sky(
            colors(0xFF542439, 0xFF6B3047, 0xFF874156, 0xFFA95F6C, 0xFFD08E88),
            petal = Color(0xFF9A4F66), sun = Color(0xFFFFDDB0), ink = Color(0xFFFFF2F1), water = Color(0xFF35152A), reflection = Color(0xFFCBA3AC), dark = true,
        ),
        ink = Color(0xFF451A29), water = Color(0xFF8C4055), light = Color(0xFFFFE3BC), onWater = Color(0xFFFFF2F1), soft = Color(0xFFF6CFD2),
        raised = Color(0xFFA5536A), waterTrack = Color(0xFFB06A7D),
        ground = Color(0xFFFBE7E7), muted = Color(0xFF7A4353), off = Color(0xFFDCA9B2), quiet = Color(0xFFF3CED3), track = Color(0xFFE9BFC5),
        outfit = colors(0xFFDE8597, 0xFFB85C70, 0xFF6E2B3F),
    )
    val Sky = BloomPalette(
        "sky", "Sky",
        dawn = Sky(
            colors(0xFF97B9EA, 0xFFADC9EF, 0xFFC5D9F2, 0xFFDEE2EE, 0xFFF8DFCD),
            petal = Color(0xFF97B9EA), sun = Color(0xFFFFF0CC), ink = Color(0xFF16233F), water = Color(0xFF3B568F), reflection = Color(0xFFBFD2EE),
        ),
        day = Sky(
            colors(0xFFBFDDF6, 0xFFD0E6F8, 0xFFE0EDF7, 0xFFF0EFEC, 0xFFFDECD2),
            petal = Color(0xFF97B9EA), sun = Color(0xFFFFE8B2), ink = Color(0xFF16233F), water = Color(0xFF3B568F), reflection = Color(0xFFBFD2EE),
        ),
        dusk = Sky(
            colors(0xFF233560, 0xFF314777, 0xFF48608E, 0xFF76809F, 0xFFC39F9C),
            petal = Color(0xFF5570A6), sun = Color(0xFFFFDDB0), ink = Color(0xFFF1F6FF), water = Color(0xFF142040), reflection = Color(0xFFABB4CC), dark = true,
        ),
        ink = Color(0xFF16233F), water = Color(0xFF3B568F), light = Color(0xFFFFE6BC), onWater = Color(0xFFF1F6FF), soft = Color(0xFFCBDBF6),
        raised = Color(0xFF4F6CAB), waterTrack = Color(0xFF6480BB),
        ground = Color(0xFFE3ECFA), muted = Color(0xFF445980), off = Color(0xFFA6BCDE), quiet = Color(0xFFCADAF2), track = Color(0xFFBCCEEB),
        outfit = colors(0xFF84A5DE, 0xFF5478BE, 0xFF28427A),
    )
    val all = listOf(Lavender, Rose, Sky)
    fun byId(id: String) = all.firstOrNull { it.id == id } ?: Lavender

    /** Closed eyes look the same in every palette, their colours belong to the formulas. */
    val LidText = Color(0xFFFFF3E6)
    val LidsWarm = Lids(Color(0xFF7A3F5E), colors(0xFF844763, 0xFF92516A, 0xFFA66073, 0xFFC27C80))
    val LidsHeavy = Lids(Color(0xFF3F3266), colors(0xFF483A72, 0xFF554583, 0xFF675597, 0xFF8270B0))
    val LidsBreath = Lids(Color(0xFF2B5457), colors(0xFF325F62, 0xFF3D6E70, 0xFF508483, 0xFF72A39D))
    val LidsCool = Lids(Color(0xFF304B7A), colors(0xFF395787, 0xFF466798, 0xFF5C7DAD, 0xFF83A1CA))
}

val LocalPalette = staticCompositionLocalOf { Palettes.Lavender }

val AlegreyaSans = FontFamily(
    Font(R.font.alegreya_sans_regular, FontWeight.Normal),
    Font(R.font.alegreya_sans_medium, FontWeight.Medium),
    Font(R.font.alegreya_sans_bold, FontWeight.Bold),
)

/** One family for everything. Line heights are relative, so text that shrinks to fit keeps its rhythm. */
object BloomType {
    private val base = TextStyle(fontFamily = AlegreyaSans, fontFeatureSettings = "lnum")

    /** The sentence that carries a screen. */
    val sentence = base.copy(fontSize = 37.sp, lineHeight = 1.16.em, letterSpacing = (-0.3).sp)
    val choice = base.copy(fontSize = 30.sp, lineHeight = 1.18.em)
    val section = base.copy(fontSize = 27.sp, lineHeight = 1.18.em, fontWeight = FontWeight.Bold)
    val button = base.copy(fontSize = 21.sp, lineHeight = 1.24.em, fontWeight = FontWeight.Bold)
    val row = base.copy(fontSize = 21.sp, lineHeight = 1.3.em)
    val body = base.copy(fontSize = 19.sp, lineHeight = 1.4.em)
    val small = base.copy(fontSize = 18.sp, lineHeight = 1.36.em)
    val number = base.copy(fontSize = 112.sp, lineHeight = 1.em, fontWeight = FontWeight.Medium, letterSpacing = (-3).sp, fontFeatureSettings = "lnum, tnum")
}

@Composable
fun BloomTheme(palette: BloomPalette = Palettes.Lavender, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = palette.water,
            background = palette.ground,
            surface = palette.ground,
            onBackground = palette.ink,
            onSurface = palette.ink,
        ),
    ) {
        CompositionLocalProvider(LocalPalette provides palette, LocalTextStyle provides BloomType.body, content = content)
    }
}
