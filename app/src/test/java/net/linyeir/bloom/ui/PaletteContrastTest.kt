package net.linyeir.bloom.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import net.linyeir.bloom.ui.theme.Palettes
import org.junit.Assert.assertTrue
import org.junit.Test

/** Text has to stay readable in every palette and every light (WCAG AA). */
class PaletteContrastTest {
    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    private fun check(what: String, text: Color, ground: Color, min: Float = 4.5f) =
        contrast(text, ground).let { assertTrue("$what: $it", it >= min) }

    @Test
    fun textOnEverySky() = Palettes.all.forEach { p ->
        listOf("dawn" to p.dawn, "day" to p.day, "dusk" to p.dusk).forEach { (name, sky) ->
            // Headings lie on the outer rings, in Settle the third one is behind large text only
            sky.rings.take(4).forEachIndexed { i, ring -> check("${p.id} $name ring $i", sky.ink, ring, if (sky.dark && i >= 2) 3f else 4.5f) }
            check("${p.id} $name Begin", p.ink, sky.sun)
            check("${p.id} $name Maybe later", p.ink, sky.reflection)
            check("${p.id} $name water", p.onWater, sky.water)
            check("${p.id} $name water, quiet", p.soft, sky.water)
            check("${p.id} $name light", p.light, sky.water)
        }
    }

    @Test
    fun controlsAndSettings() = Palettes.all.forEach { p ->
        check("${p.id} main button", p.ink, p.light)
        check("${p.id} second button", Color.White, p.raised)
        check("${p.id} settings", p.ink, p.ground)
        check("${p.id} settings, quiet", p.muted, p.ground)
        check("${p.id} settings, accent", p.water, p.ground)
        check("${p.id} chosen day", Color.White, p.water)
        check("${p.id} other day", p.ink, p.quiet)
    }

    @Test
    fun closedEyes() = listOf(Palettes.LidsWarm, Palettes.LidsHeavy, Palettes.LidsBreath, Palettes.LidsCool).forEach { lids ->
        check("ground", Palettes.LidText, lids.ground)
        // The formula lies over the two outer circles
        lids.circles.take(2).forEach { check("circle", Palettes.LidText, it) }
    }
}
