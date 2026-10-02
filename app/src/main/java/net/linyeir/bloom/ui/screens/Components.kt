package net.linyeir.bloom.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import java.time.DayOfWeek
import java.util.Locale
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.linyeir.bloom.ui.theme.BloomType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import net.linyeir.bloom.ui.theme.LocalPalette

/** Blume E (Icon): große runde Blätter, vom Horizont angeschnitten, nur Tönungen. */
@Composable
fun BloomFlower(size: Dp, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Canvas(modifier.size(size)) {
        val u = this.size.width / 108f
        fun c(x: Float, y: Float, r: Float, col: Color) = drawCircle(col, r * u, Offset(x * u, y * u))
        c(63.4f, 78.9f, 12f, p.t1); c(44.6f, 78.9f, 12f, p.t1)
        c(69.2f, 61.1f, 12f, p.t2); c(38.8f, 61.1f, 12f, p.t2)
        c(54f, 50f, 12f, p.t25)
        c(54f, 66f, 10f, p.t3); c(54f, 66f, 5f, p.strong)
        drawRect(p.bg, Offset(10 * u, 70 * u), Size(88 * u, 30 * u))
        fun line(x1: Float, x2: Float, y: Float, col: Color) =
            drawLine(col, Offset(x1 * u, y * u), Offset(x2 * u, y * u), 3 * u, StrokeCap.Round)
        line(22f, 86f, 70f, p.strong); line(38f, 70f, 78f, p.t2); line(46f, 62f, 85f, p.t1)
    }
}

/** Langsam atmende Kreise (Meditation, Platzhalter für Figuren). 4 s ein, 6 s aus. */
@Composable
fun BreathingCircles(size: Dp, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val t = rememberInfiniteTransition(label = "breath")
    val k by t.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5_000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "k",
    )
    Canvas(modifier.size(size).semantics { contentDescription = "Breathing circle" }) {
        val r = this.size.minDimension / 2
        drawCircle(p.t2.copy(alpha = 0.35f), r * (0.72f + 0.26f * k))
        drawCircle(p.t2.copy(alpha = 0.6f), r * (0.52f + 0.22f * k))
        drawCircle(p.t3.copy(alpha = 0.85f), r * (0.32f + 0.16f * k))
    }
}

/** Restzeit-Ring. */
@Composable
fun TimerRing(progress: Float, size: Dp, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Canvas(modifier.size(size)) {
        val w = 7.dp.toPx()
        val inset = w / 2
        val s = Size(this.size.width - w, this.size.height - w)
        drawArc(p.line, 0f, 360f, false, Offset(inset, inset), s, style = Stroke(w))
        drawArc(p.strong, -90f, 360f * progress.coerceIn(0f, 1f), false, Offset(inset, inset), s, style = Stroke(w, cap = StrokeCap.Round))
    }
}

@Composable
fun SoftButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Button(
        onClick = onClick,
        modifier = modifier.height(60.dp).widthIn(min = 200.dp),
        shape = RoundedCornerShape(30.dp),
        colors = ButtonDefaults.buttonColors(containerColor = p.t2, contentColor = p.strong),
    ) { Text(text, style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.2f)) }
}

/** Ruhiger Text mit Pfeil (statt großer Buttons, Q57). */
@Composable
fun ArrowTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    TextButton(onClick = onClick, modifier = modifier.height(48.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text, style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.2f), color = p.strong)
            Glyph(GlyphKind.Arrow, p.strong, 22.dp)
        }
    }
}

enum class GlyphKind { Play, Pause, Next, Previous, Close, Arrow, Chevron, Back, Gear, Minus, Plus }

/** Kleine selbst gezeichnete Symbole (kein Icon-Paket nötig). */
@Composable
fun Glyph(kind: GlyphKind, color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { drawGlyph(kind, color) }
}

private fun DrawScope.drawGlyph(kind: GlyphKind, color: Color) {
    val w = size.width
    val h = size.height
    val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round)
    when (kind) {
        GlyphKind.Play -> drawPath(Path().apply { moveTo(w * 0.28f, h * 0.18f); lineTo(w * 0.84f, h * 0.5f); lineTo(w * 0.28f, h * 0.82f); close() }, color)
        GlyphKind.Pause -> {
            drawRoundRect(color, Offset(w * 0.24f, h * 0.18f), Size(w * 0.17f, h * 0.64f), androidx.compose.ui.geometry.CornerRadius(w * 0.06f))
            drawRoundRect(color, Offset(w * 0.59f, h * 0.18f), Size(w * 0.17f, h * 0.64f), androidx.compose.ui.geometry.CornerRadius(w * 0.06f))
        }
        GlyphKind.Next -> {
            drawPath(Path().apply { moveTo(w * 0.2f, h * 0.2f); lineTo(w * 0.64f, h * 0.5f); lineTo(w * 0.2f, h * 0.8f); close() }, color, style = stroke)
            drawLine(color, Offset(w * 0.8f, h * 0.2f), Offset(w * 0.8f, h * 0.8f), w * 0.09f, StrokeCap.Round)
        }
        GlyphKind.Previous -> {
            drawPath(Path().apply { moveTo(w * 0.8f, h * 0.2f); lineTo(w * 0.36f, h * 0.5f); lineTo(w * 0.8f, h * 0.8f); close() }, color, style = stroke)
            drawLine(color, Offset(w * 0.2f, h * 0.2f), Offset(w * 0.2f, h * 0.8f), w * 0.09f, StrokeCap.Round)
        }
        GlyphKind.Close -> {
            drawLine(color, Offset(w * 0.25f, h * 0.25f), Offset(w * 0.75f, h * 0.75f), w * 0.09f, StrokeCap.Round)
            drawLine(color, Offset(w * 0.75f, h * 0.25f), Offset(w * 0.25f, h * 0.75f), w * 0.09f, StrokeCap.Round)
        }
        GlyphKind.Arrow -> {
            drawLine(color, Offset(w * 0.2f, h * 0.5f), Offset(w * 0.8f, h * 0.5f), w * 0.09f, StrokeCap.Round)
            drawPath(Path().apply { moveTo(w * 0.55f, h * 0.25f); lineTo(w * 0.8f, h * 0.5f); lineTo(w * 0.55f, h * 0.75f) }, color, style = stroke)
        }
        GlyphKind.Chevron ->
            drawPath(Path().apply { moveTo(w * 0.25f, h * 0.38f); lineTo(w * 0.5f, h * 0.63f); lineTo(w * 0.75f, h * 0.38f) }, color, style = stroke)
        GlyphKind.Back ->
            drawPath(Path().apply { moveTo(w * 0.62f, h * 0.2f); lineTo(w * 0.32f, h * 0.5f); lineTo(w * 0.62f, h * 0.8f) }, color, style = stroke)
        GlyphKind.Gear -> {
            // Weiches Zahnrad: Ring mit acht kurzen, runden Zähnen
            val c = Offset(w / 2, h / 2)
            drawCircle(color, w * 0.24f, c, style = Stroke(w * 0.09f))
            repeat(8) { i ->
                val a = i * PI.toFloat() / 4
                val dx = cos(a); val dy = sin(a)
                drawLine(color, Offset(c.x + dx * w * 0.32f, c.y + dy * h * 0.32f), Offset(c.x + dx * w * 0.42f, c.y + dy * h * 0.42f), w * 0.1f, StrokeCap.Round)
            }
        }
        GlyphKind.Minus -> drawLine(color, Offset(w * 0.25f, h * 0.5f), Offset(w * 0.75f, h * 0.5f), w * 0.09f, StrokeCap.Round)
        GlyphKind.Plus -> {
            drawLine(color, Offset(w * 0.25f, h * 0.5f), Offset(w * 0.75f, h * 0.5f), w * 0.09f, StrokeCap.Round)
            drawLine(color, Offset(w * 0.5f, h * 0.25f), Offset(w * 0.5f, h * 0.75f), w * 0.09f, StrokeCap.Round)
        }
    }
}

/** Schalter im Stil der Mockups: runde Spur, weißer Knopf, kräftige Farbe wenn an. */
@Composable
fun BloomSwitch(checked: Boolean, onChange: (Boolean) -> Unit, label: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(
        modifier
            .size(width = 52.dp, height = 32.dp)
            .background(if (checked) p.strong else p.line, RoundedCornerShape(16.dp))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .semantics { contentDescription = label }
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(26.dp).background(p.card, CircleShape))
    }
}

/** Zeile mit Beschriftung links und Schalter rechts, ohne Kasten (Q29). */
@Composable
fun SwitchRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, bold: Boolean = true) {
    val p = LocalPalette.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text, style = if (bold) BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f) else BloomType.body, color = p.ink, modifier = Modifier.weight(1f))
        BloomSwitch(checked, onChange, text)
    }
}

@Composable
fun BloomSlider(value: Float, onChange: (Float) -> Unit, label: String, modifier: Modifier = Modifier, onDone: () -> Unit = {}) {
    val p = LocalPalette.current
    Slider(
        value = value,
        onValueChange = onChange,
        onValueChangeFinished = onDone,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        colors = SliderDefaults.colors(thumbColor = p.strong, activeTrackColor = p.strong, inactiveTrackColor = p.line),
    )
}

/** Wochentage M T W T F S S als runde Knöpfe (Erinnerung). */
@Composable
fun DayPicker(days: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        DayOfWeek.entries.forEach { d ->
            val on = d in days
            val full = d.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH)
            Box(
                Modifier
                    .size(40.dp)
                    .background(if (on) p.strong else Color.Transparent, CircleShape)
                    .border(2.dp, if (on) p.strong else p.line, CircleShape)
                    .toggleable(value = on, role = Role.Checkbox) { onChange(if (it) days + d else days - d) }
                    .semantics { contentDescription = full },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    d.getDisplayName(java.time.format.TextStyle.NARROW, Locale.ENGLISH),
                    style = BloomType.label, color = if (on) p.bg else p.muted,
                )
            }
        }
    }
}

/** Uhrzeit als kleines Feld, Antippen öffnet den System-Zeitdialog. */
@Composable
fun TimeField(minutes: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val context = LocalContext.current
    Box(
        modifier
            .background(p.card, RoundedCornerShape(12.dp))
            .border(1.dp, p.line, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button) {
                TimePickerDialog(context, { _, h, m -> onChange(h * 60 + m) }, minutes / 60, minutes % 60, true).show()
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text("%d:%02d".format(minutes / 60, minutes % 60), style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.ink)
    }
}

/** Runder Abspielknopf für Hörproben. */
@Composable
fun PlayButton(playing: Boolean, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(
        modifier
            .size(52.dp)
            .background(if (playing) p.strong else p.t1, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Glyph(if (playing) GlyphKind.Pause else GlyphKind.Play, if (playing) p.bg else p.strong, 22.dp)
    }
}

/** Große Auswahlfläche (Onboarding „I like dots“ / „Keep it simple“, Stimmen). */
@Composable
fun ChoiceButton(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, height: Int = 56) {
    val p = LocalPalette.current
    Box(
        modifier
            .fillMaxWidth()
            .height(height.dp)
            .background(if (selected) p.t2 else Color.Transparent, RoundedCornerShape((height / 2).dp))
            .border(2.dp, if (selected) p.strong else p.line, RoundedCornerShape((height / 2).dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.ink)
    }
}
