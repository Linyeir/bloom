package net.linyeir.bloom.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import net.linyeir.bloom.ui.theme.LocalPalette
import kotlinx.coroutines.delay

private const val TAP_MS = 1_300
private const val TAPS = 2
private const val FADE_MS = 450
private const val STILL_MS = 4_000L

/**
 * A finger comes up from below, taps [word] twice and leaves. Each tap spreads a ring like a drop on water.
 * It never blocks a touch. With Android's animations switched off it rests on the word for a moment instead.
 */
@Composable
fun Modifier.tapHint(ink: Color, word: () -> Rect?): Modifier {
    val total = FADE_MS * 2 + TAP_MS * TAPS
    val time = remember { Animatable(0f) }
    val skin = LocalPalette.current.light
    val line = LocalPalette.current.ink
    LaunchedEffect(Unit) {
        delay(900) // read the sentence first
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) {
            time.snapTo(FADE_MS + TAP_MS * 0.4f)
            delay(STILL_MS)
            time.snapTo(total.toFloat())
            return@LaunchedEffect
        }
        time.animateTo(total.toFloat(), tween(total, easing = LinearEasing))
    }
    return drawWithContent {
        drawContent()
        val t = time.value
        val at = word() ?: return@drawWithContent
        if (t <= 0f || t >= total) return@drawWithContent
        val tip = Offset(at.center.x, at.top + at.height * 0.62f)
        val shown = minOf(t / FADE_MS, (total - t) / FADE_MS, 1f)
        val inTap = t - FADE_MS
        val phase = if (inTap in 0f..(TAP_MS * TAPS).toFloat()) (inTap % TAP_MS) / TAP_MS else 0f
        // Down in the first fifth, up again until the middle
        val press = when {
            phase < 0.2f -> smooth(phase / 0.2f)
            phase < 0.5f -> 1f - smooth((phase - 0.2f) / 0.3f)
            else -> 0f
        }
        if (phase > 0.2f) {
            val spread = (phase - 0.2f) / 0.8f
            repeat(2) { i ->
                val r = (spread - i * 0.18f).coerceAtLeast(0f)
                if (r > 0f) drawCircle(ink, (6 + 34 * smooth(r)).dp.toPx(), tip, alpha = (1f - r) * (0.7f - i * 0.25f), style = Stroke(2.dp.toPx()))
            }
        }
        hand(tip + Offset(0f, (1f - smooth(shown)) * 22.dp.toPx() + (1f - press) * 7.dp.toPx()), 1f - 0.06f * press, smooth(shown), skin, line)
    }
}

private fun smooth(x: Float) = x.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

/** Where the first tappable word lies. If it breaks across two lines, the part on the first one. */
fun TextLayoutResult.firstWord(): Rect? {
    val text = layoutInput.text
    val word = text.getLinkAnnotations(0, text.length).minByOrNull { it.start } ?: return null
    val line = getLineForOffset(word.start)
    val end = minOf(word.end, getLineEnd(line, visibleEnd = true))
    if (end <= word.start) return null
    return Rect(getBoundingBox(word.start).left, getLineTop(line), getBoundingBox(end - 1).right, getLineBottom(line))
}

/** The hand in a field of 24 x 30, the fingertip in the middle of the top edge of the long finger. */
private val Hand: Path = run {
    fun bar(l: Float, t: Float, r: Float, b: Float, radius: Float) =
        Path().apply { addRoundRect(RoundRect(Rect(l, t, r, b), CornerRadius(radius))) }
    val thumb = bar(-2f, -5.5f, 2f, 5.5f, 2f).apply {
        transform(Matrix().apply { translate(5f, 17.4f); rotateZ(-38f) })
    }
    listOf(
        bar(11.4f, 9.4f, 15.2f, 20f, 1.9f), bar(14.8f, 10.4f, 18.4f, 20f, 1.8f), bar(18f, 11.8f, 21.2f, 20f, 1.6f),
        bar(7.4f, 12.5f, 21.2f, 26f, 6f), thumb,
    ).fold(bar(7.4f, 0f, 11.6f, 18f, 2.1f)) { all, part -> Path.combine(PathOperation.Union, all, part) }
}
private val Fingertip = Offset(9.5f, 1.5f)

private fun DrawScope.hand(tip: Offset, scale: Float, alpha: Float, fill: Color, line: Color) {
    val s = 1.5f.dp.toPx() * scale
    withTransform({
        translate(tip.x, tip.y)
        rotate(-14f, Offset.Zero)
        scale(s, s, Offset.Zero)
        translate(-Fingertip.x, -Fingertip.y)
    }) {
        drawPath(Hand, fill, alpha)
        drawPath(Hand, line, alpha, Stroke(1.3f, join = StrokeJoin.Round))
    }
}
