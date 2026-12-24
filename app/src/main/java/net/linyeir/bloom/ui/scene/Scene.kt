package net.linyeir.bloom.ui.scene

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import net.linyeir.bloom.ui.theme.BloomPalette
import net.linyeir.bloom.ui.theme.Sky
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The frame every screen was drawn in (design canvas "Bloom, A und C"). Positions are given in its units. */
const val FRAME_WIDTH = 390f
const val FRAME_HEIGHT = 844f

/**
 * A screen as a landscape: sky above the [horizon], water below, and everything Bloom says in one of the two.
 * [horizon] is a height in the 844 units of the frame and moves with the height of the phone. [art] is
 * drawn between sky and water, so a low sun sinks behind the horizon.
 */
@Composable
fun Scene(
    sky: Sky,
    horizon: Float,
    modifier: Modifier = Modifier,
    /** Drawn before the water. */
    art: SceneArt.() -> Unit = {},
    /** Drawn on top of the water: glints, reflections and the figure. */
    surface: SceneArt.() -> Unit = {},
    above: @Composable BoxScope.(SceneSize) -> Unit = {},
    below: @Composable BoxScope.(SceneSize) -> Unit = {},
) {
    SystemBars(darkTop = sky.dark, darkBottom = true)
    BoxWithConstraints(modifier.fillMaxSize().background(sky.water)) {
        val size = SceneSize(maxWidth, maxHeight, horizon)
        Canvas(Modifier.fillMaxSize()) {
            drawRect(sky.rings.first(), size = Size(this.size.width, this.size.height * horizon / FRAME_HEIGHT))
            SceneArt(this, sky, horizon).run {
                clipRect(bottom = horizonY) { art() }
                surface()
            }
        }
        Box(Modifier.fillMaxWidth().height(size.horizon).statusBarsPadding()) { above(size) }
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(maxHeight - size.horizon).navigationBarsPadding(),
        ) { below(size) }
    }
}

/** Only sky, without a horizon (breather and switch). */
@Composable
fun OpenSky(sky: Sky, modifier: Modifier = Modifier, art: SceneArt.() -> Unit, content: @Composable BoxScope.(SceneSize) -> Unit) {
    SystemBars(darkTop = sky.dark, darkBottom = sky.dark)
    BoxWithConstraints(modifier.fillMaxSize().background(sky.rings.first()).clipToBounds()) {
        Canvas(Modifier.fillMaxSize()) { SceneArt(this, sky, FRAME_HEIGHT).art() }
        content(SceneSize(maxWidth, maxHeight, FRAME_HEIGHT))
    }
}

/** Measures of a scene on this phone. */
class SceneSize(val width: Dp, val height: Dp, horizon: Float) {
    /** Size of one frame unit for round things. */
    val unit: Dp = minOf(width / FRAME_WIDTH, height / FRAME_HEIGHT * 1.15f)
    val horizon: Dp = height * (horizon / FRAME_HEIGHT)
}

/** Drawing in the units of the frame: heights follow the phone, circles keep their shape. */
class SceneArt(private val scope: DrawScope, private val sky: Sky, horizon: Float) {
    private val w = scope.size.width
    private val h = scope.size.height
    val unit = minOf(w / FRAME_WIDTH, h / FRAME_HEIGHT * 1.15f)
    val horizonY = h * horizon / FRAME_HEIGHT
    private val centre = w / 2

    fun y(frame: Float) = h * frame / FRAME_HEIGHT

    private fun circle(x: Float, y: Float, r: Float, color: Color, alpha: Float = 1f) = scope.drawCircle(color, r, Offset(x, y), alpha)

    /** The light around the sun, [radii] for the four inner rings from the outside in. */
    fun rings(at: Float, radii: List<Float>, colors: List<Color> = sky.rings) =
        colors.drop(1).zip(radii).forEach { (color, r) -> circle(centre, y(at), r * unit, color) }

    fun sun(at: Float, radius: Float, color: Color = sky.sun) = circle(centre, y(at), radius * unit, color)

    /**
     * Petals around the sun. [u] sizes the flower (12 u per petal), the first [filled] petals clockwise from the
     * top have the petal colour and the others wait in white.
     */
    fun petals(at: Float, u: Float, count: Int = 5, filled: Int = count, alpha: Float = 0.75f) = repeat(count) { i ->
        val angle = 2 * PI * i / count - PI / 2
        val on = i < filled
        circle(
            centre + (cos(angle) * 16 * u * unit).toFloat(), y(at) + (sin(angle) * 16 * u * unit).toFloat(), 12 * u * unit,
            if (on) sky.petal else Color.White, if (on) alpha else 0.75f,
        )
    }

    /** The sun and its petals mirrored on the water, only faintly. */
    fun reflection(radius: Float, u: Float) = with(scope) {
        clipRect(top = horizonY) {
            listOf(0f to -16f, 15.2f to -4.9f, -15.2f to -4.9f).forEach { (px, py) ->
                circle(centre + px * u * unit, horizonY - py * u * unit, 12 * u * unit, sky.reflection, 0.16f)
            }
            // Mixed instead of see-through, so the petals do not show inside the sun
            circle(centre, horizonY, radius * unit, lerp(sky.water, sky.reflection, 0.38f))
        }
    }

    /** Strips of light on the water, getting shorter and fainter. */
    fun glints(color: Color, vararg widths: Float) = widths.forEachIndexed { i, width ->
        val height = 5 * unit
        scope.drawRoundRect(
            color, Offset(centre - width / 2 * unit, horizonY + (14 + i * 15) * unit), Size(width * unit, height),
            CornerRadius(height / 2), alpha = 0.75f - i * 0.22f,
        )
    }

    fun figure(pose: Pose, palette: BloomPalette, size: Float) =
        scope.figure(pose, palette, centre, horizonY, size * unit)
}

/** Places something at a height of the frame, measured from the top of the screen. */
fun Modifier.atFrame(size: SceneSize, y: Float): Modifier = offset(y = size.height * (y / FRAME_HEIGHT))

/** Light or dark status bar and navigation bar icons, depending on what lies behind them. */
@Composable
fun SystemBars(darkTop: Boolean, darkBottom: Boolean) {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, view).run {
            isAppearanceLightStatusBars = !darkTop
            isAppearanceLightNavigationBars = !darkBottom
        }
    }
}
