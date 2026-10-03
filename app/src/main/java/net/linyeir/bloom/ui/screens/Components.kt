package net.linyeir.bloom.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import net.linyeir.bloom.R
import kotlin.math.abs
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
import androidx.compose.ui.semantics.Role
import java.time.DayOfWeek
import java.util.Locale
import androidx.compose.animation.animateColorAsState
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
import net.linyeir.bloom.ui.theme.LocalPalette

/** Flower E (the icon): big round petals cut by the horizon, tints of one hue only. */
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

/**
 * Slowly breathing circles (meditation, Settle, placeholder for figures). [glow] colours the two outer
 * rings, [core] the inner circle. Settle tints them per formula, and a change fades over a second.
 */
@Composable
fun BreathingCircles(size: Dp, modifier: Modifier = Modifier, glow: Color? = null, core: Color? = null) {
    val p = LocalPalette.current
    val glowColor by animateColorAsState(glow ?: p.t2, tween(1_000), label = "glow")
    val coreColor by animateColorAsState(core ?: p.t3, tween(1_000), label = "core")
    val t = rememberInfiniteTransition(label = "breath")
    val k by t.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5_000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "k",
    )
    Canvas(modifier.size(size).semantics { contentDescription = "Breathing circle" }) {
        val r = this.size.minDimension / 2
        drawCircle(glowColor.copy(alpha = 0.35f), r * (0.72f + 0.26f * k))
        drawCircle(glowColor.copy(alpha = 0.6f), r * (0.52f + 0.22f * k))
        drawCircle(coreColor.copy(alpha = 0.85f), r * (0.32f + 0.16f * k))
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

/** Quiet text with an arrow (instead of big buttons, Q57). */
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

enum class GlyphKind { Play, Pause, Next, Previous, Close, Arrow, Chevron, Back, Gear, Clock, Check, Minus, Plus }

/** The settings gear from the mockup (Feather "settings", 24 × 24 units). */
private val gearPath by lazy {
    PathParser().parsePathString(
        "M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1" +
            "a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3" +
            "a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9" +
            "a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1" +
            "a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z",
    ).toPath()
}

/** Small hand-drawn symbols (no icon package needed). */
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
        GlyphKind.Gear -> scale(w / 24f, h / 24f, pivot = Offset.Zero) {
            val line = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawCircle(color, 3f, Offset(12f, 12f), style = line)
            drawPath(gearPath, color, style = line)
        }
        GlyphKind.Clock -> scale(w / 24f, h / 24f, pivot = Offset.Zero) {
            val line = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawCircle(color, 9f, Offset(12f, 12f), style = line)
            drawPath(Path().apply { moveTo(12f, 7f); lineTo(12f, 12f); lineTo(15.5f, 14f) }, color, style = line)
        }
        GlyphKind.Check ->
            drawPath(Path().apply { moveTo(w * 0.21f, h * 0.5f); lineTo(w * 0.42f, h * 0.71f); lineTo(w * 0.79f, h * 0.29f) }, color, style = stroke)
        GlyphKind.Minus -> drawLine(color, Offset(w * 0.25f, h * 0.5f), Offset(w * 0.75f, h * 0.5f), w * 0.09f, StrokeCap.Round)
        GlyphKind.Plus -> {
            drawLine(color, Offset(w * 0.25f, h * 0.5f), Offset(w * 0.75f, h * 0.5f), w * 0.09f, StrokeCap.Round)
            drawLine(color, Offset(w * 0.5f, h * 0.25f), Offset(w * 0.5f, h * 0.75f), w * 0.09f, StrokeCap.Round)
        }
    }
}

/** Switch in the style of the mockups: round track, white knob, strong colour when on. */
@Composable
fun BloomSwitch(checked: Boolean, onChange: (Boolean) -> Unit, label: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(
        modifier
            .size(width = 52.dp, height = 32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (checked) p.strong else p.line)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .semantics { contentDescription = label }
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(26.dp).background(p.card, CircleShape))
    }
}

/** A row with the label on the left and the switch on the right, no box (Q29). */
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

/** Weekdays M T W T F S S as round buttons (reminder). */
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
                    .clip(CircleShape)
                    .background(if (on) p.strong else Color.Transparent)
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

/**
 * Time as a small field with a clock, as in the mockup. Tapping opens Bloom's own time wheels
 * instead of the system dialog, which only knows the old platform theme.
 */
@Composable
fun TimeField(minutes: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .clip(shape)
            .background(p.card)
            .border(1.dp, p.line, shape)
            .clickable(role = Role.Button) { open = true }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("%d:%02d".format(minutes / 60, minutes % 60), style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.ink)
        Glyph(GlyphKind.Clock, p.ink, 20.dp)
    }
    if (open) {
        TimeDialog(minutes, onDismiss = { open = false }, onConfirm = { onChange(it); open = false })
    }
}

private val WheelItem = 48.dp
private const val WHEEL_VISIBLE = 5

/** Two soft wheels for hours and minutes (5-minute steps, the reminder has a 10-minute window anyway). */
@Composable
private fun TimeDialog(minutes: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val p = LocalPalette.current
    val rounded = ((minutes + 2) / 5 * 5) % (24 * 60)
    var hour by remember { mutableIntStateOf(rounded / 60) }
    var minute by remember { mutableIntStateOf(rounded % 60) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .width(300.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(p.card)
                .padding(start = 20.dp, end = 12.dp, top = 22.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.time), style = BloomType.cardTitle, color = p.ink,
                modifier = Modifier.align(Alignment.Start).padding(start = 4.dp),
            )
            Spacer(Modifier.height(12.dp))
            Box(Modifier.padding(end = 8.dp), contentAlignment = Alignment.Center) {
                // The soft band behind the chosen time
                Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxWidth().height(WheelItem).clip(RoundedCornerShape(WheelItem / 2)).background(p.t1))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Wheel((0..23).toList(), hour, { hour = it }, { "$it" }, stringResource(R.string.hours))
                    Text(":", style = BloomType.cardTitle.copy(fontSize = 28.sp), color = p.strong)
                    Wheel((0..55 step 5).toList(), minute, { minute = it }, { "%02d".format(it) }, stringResource(R.string.minutes))
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                    Text(stringResource(R.string.cancel), style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.muted)
                }
                ArrowTextButton(stringResource(R.string.done), onClick = { onConfirm(hour * 60 + minute) })
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Wheel(values: List<Int>, value: Int, onValue: (Int) -> Unit, label: (Int) -> String, description: String) {
    val p = LocalPalette.current
    val pad = WHEEL_VISIBLE / 2
    // Item i of the list sits in the middle when the list starts at i, because of the empty rows on top.
    val state = rememberLazyListState(initialFirstVisibleItemIndex = values.indexOf(value).coerceAtLeast(0))
    val fling = rememberSnapFlingBehavior(lazyListState = state)
    val itemPx = with(LocalDensity.current) { WheelItem.toPx() }
    val center by remember {
        derivedStateOf {
            (state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > itemPx / 2) 1 else 0).coerceIn(0, values.lastIndex)
        }
    }
    val latest by rememberUpdatedState(onValue)
    LaunchedEffect(state) { snapshotFlow { center }.collect { latest(values[it]) } }
    val scope = rememberCoroutineScope()
    LazyColumn(
        state = state,
        flingBehavior = fling,
        modifier = Modifier.height(WheelItem * WHEEL_VISIBLE).width(84.dp).semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(pad) { Spacer(Modifier.height(WheelItem)) }
        itemsIndexed(values) { i, v ->
            val distance = abs(i - center)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(WheelItem)
                    .clip(RoundedCornerShape(WheelItem / 2))
                    .clickable { scope.launch { state.animateScrollToItem(i) } },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(v),
                    style = BloomType.cardTitle.copy(fontSize = if (distance == 0) 30.sp else 24.sp),
                    color = when (distance) {
                        0 -> p.strong
                        1 -> p.muted.copy(alpha = 0.6f)
                        else -> p.muted.copy(alpha = 0.3f)
                    },
                )
            }
        }
        items(pad) { Spacer(Modifier.height(WheelItem)) }
    }
}

/** Round play button for samples. */
@Composable
fun PlayButton(playing: Boolean, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(
        modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(if (playing) p.strong else p.t1)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Glyph(if (playing) GlyphKind.Pause else GlyphKind.Play, if (playing) p.bg else p.strong, 22.dp)
    }
}

/** Large choice button (onboarding "I like dots" / "Keep it simple", voices). */
@Composable
fun ChoiceButton(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, height: Int = 56) {
    val p = LocalPalette.current
    Box(
        modifier
            .fillMaxWidth()
            .height(height.dp)
            .clip(RoundedCornerShape((height / 2).dp))
            .background(if (selected) p.t2 else Color.Transparent)
            .border(2.dp, if (selected) p.strong else p.line, RoundedCornerShape((height / 2).dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.ink)
    }
}
