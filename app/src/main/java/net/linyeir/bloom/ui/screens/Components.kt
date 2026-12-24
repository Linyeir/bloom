package net.linyeir.bloom.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import net.linyeir.bloom.R
import net.linyeir.bloom.ui.scene.Scene
import net.linyeir.bloom.ui.theme.BloomPalette
import net.linyeir.bloom.ui.theme.BloomType
import net.linyeir.bloom.ui.theme.LocalPalette
import java.time.DayOfWeek
import java.util.Locale
import kotlin.math.abs

/** What controls look like where they are: on the water, or on the light ground of the settings. */
@Immutable
data class Tones(
    val text: Color,
    val soft: Color,
    /** Chosen, on, or the main thing to tap, and what is written on it. */
    val accent: Color,
    val onAccent: Color,
    /** Not chosen, and what is written on it. */
    val rest: Color,
    val onRest: Color,
    val switchOff: Color,
    val track: Color,
)

fun waterTones(p: BloomPalette) = Tones(p.onWater, p.soft, p.light, p.ink, p.raised, Color.White, p.waterTrack, p.waterTrack)
fun groundTones(p: BloomPalette) = Tones(p.ink, p.muted, p.water, Color.White, p.quiet, p.ink, p.off, p.track)

val LocalTones = compositionLocalOf<Tones> { error("No tones: wrap the screen in OnWater or OnGround") }

@Composable
fun OnWater(content: @Composable () -> Unit) = CompositionLocalProvider(LocalTones provides waterTones(LocalPalette.current), content = content)

@Composable
fun OnGround(content: @Composable () -> Unit) = CompositionLocalProvider(LocalTones provides groundTones(LocalPalette.current), content = content)

// ---------------------------------------------------------------- text

/**
 * A sentence that carries the screen. Words in [brackets] can be tapped, the first one calls the first of
 * [taps] and so on. The text shrinks when it does not fit its space, for example with a large font size.
 * With [hint] a finger taps the first of these words twice.
 */
@Composable
fun Sentence(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    taps: List<() -> Unit> = emptyList(),
    style: TextStyle = BloomType.sentence,
    min: TextUnit = 20.sp,
    align: TextAlign = TextAlign.Start,
    hint: Boolean = false,
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    BasicText(
        tappable(text, taps),
        modifier = modifier.semantics { heading() }.then(if (hint) Modifier.tapHint(color) { layout?.firstWord() } else Modifier),
        onTextLayout = { if (hint) layout = it },
        style = style.copy(color = color, textAlign = align),
        autoSize = TextAutoSize.StepBased(minFontSize = min, maxFontSize = style.fontSize, stepSize = 1.sp),
    )
}

private val WordInBrackets = Regex("\\[([^]]+)]")

private fun tappable(text: String, taps: List<() -> Unit>): AnnotatedString = buildAnnotatedString {
    var from = 0
    WordInBrackets.findAll(text).forEachIndexed { i, match ->
        append(text.substring(from, match.range.first))
        val word = match.groupValues[1]
        val tap = taps.getOrNull(i)
        if (tap == null) append(word)
        else {
            val look = SpanStyle(fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)
            withLink(LinkAnnotation.Clickable("word$i", TextLinkStyles(look)) { tap() }) { append(word) }
        }
        from = match.range.last + 1
    }
    append(text.substring(from))
}

// ---------------------------------------------------------------- buttons

/** The one button with a filled shape. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = LocalPalette.current.light,
    content: Color = LocalPalette.current.ink,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 60.dp),
        shape = RoundedCornerShape(30.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
    ) { Text(text, style = BloomType.button, textAlign = TextAlign.Center) }
}

/** Quiet bold text, with an arrow when it leads on (instead of big buttons, Q57). */
@Composable
fun TextAction(text: String, onClick: () -> Unit, color: Color, modifier: Modifier = Modifier, arrow: Boolean = true) {
    Row(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text, style = BloomType.button, color = color)
        if (arrow) Glyph(GlyphKind.Arrow, color, 22.dp)
    }
}

/** A round button with a symbol. Without [container] only the symbol shows. */
@Composable
fun RoundButton(
    kind: GlyphKind,
    label: String,
    onClick: () -> Unit,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    glyph: Dp = 24.dp,
    container: Color = Color.Transparent,
    enabled: Boolean = true,
) {
    Box(
        modifier.size(size).clip(CircleShape).background(container)
            .clickable(role = Role.Button, enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Glyph(kind, if (enabled) color else color.copy(alpha = 0.4f), glyph) }
}

/** Close or back on the left, a short title in the middle. */
@Composable
fun SceneTopBar(color: Color, modifier: Modifier = Modifier, title: String = "", kind: GlyphKind = GlyphKind.Close, label: String = "", onClick: (() -> Unit)? = null) {
    Box(modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp)) {
        if (onClick != null) RoundButton(kind, label, onClick, color, Modifier.align(Alignment.CenterStart))
        if (title.isNotEmpty()) {
            Text(title, style = BloomType.body, fontWeight = FontWeight.Bold, color = color, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center).padding(horizontal = 56.dp))
        }
    }
}

/** One of several choices: a dot of light in front of the chosen one, no box. */
@Composable
fun ChoiceRow(title: String, note: String?, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, style: TextStyle = BloomType.choice) {
    val t = LocalTones.current
    Row(
        modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(16.dp)).selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(16.dp).background(if (selected) t.accent else Color.Transparent, CircleShape))
        Column(Modifier.weight(1f)) {
            Text(title, style = style, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = t.text)
            if (!note.isNullOrEmpty()) Text(note, style = BloomType.small, color = t.soft)
        }
    }
}

// ---------------------------------------------------------------- motion

/** One slow breath in and out, 0 to 1 and back in ten seconds. Stands still when Android's animations are off. */
@Composable
fun rememberBreath(): State<Float> = rememberInfiniteTransition(label = "breath").animateFloat(
    initialValue = 0f, targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(5_000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "breath",
)

// ---------------------------------------------------------------- symbols

enum class GlyphKind { Play, Pause, Next, Previous, Close, Arrow, Back, Sliders, Minus, Plus }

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
            drawRoundRect(color, Offset(w * 0.24f, h * 0.18f), Size(w * 0.17f, h * 0.64f), CornerRadius(w * 0.06f))
            drawRoundRect(color, Offset(w * 0.59f, h * 0.18f), Size(w * 0.17f, h * 0.64f), CornerRadius(w * 0.06f))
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
        GlyphKind.Back ->
            drawPath(Path().apply { moveTo(w * 0.62f, h * 0.2f); lineTo(w * 0.32f, h * 0.5f); lineTo(w * 0.62f, h * 0.8f) }, color, style = stroke)
        GlyphKind.Sliders -> scale(w / 24f, h / 24f, pivot = Offset.Zero) {
            val line = Stroke(width = 2f, cap = StrokeCap.Round)
            listOf(Offset(4f, 8f) to Offset(13f, 8f), Offset(19f, 8f) to Offset(20f, 8f), Offset(4f, 16f) to Offset(5f, 16f), Offset(11f, 16f) to Offset(20f, 16f))
                .forEach { (from, to) -> drawLine(color, from, to, 2f, StrokeCap.Round) }
            drawCircle(color, 2.6f, Offset(16f, 8f), style = line)
            drawCircle(color, 2.6f, Offset(8f, 16f), style = line)
        }
        GlyphKind.Minus -> drawLine(color, Offset(w * 0.25f, h * 0.5f), Offset(w * 0.75f, h * 0.5f), w * 0.09f, StrokeCap.Round)
        GlyphKind.Plus -> {
            drawLine(color, Offset(w * 0.25f, h * 0.5f), Offset(w * 0.75f, h * 0.5f), w * 0.09f, StrokeCap.Round)
            drawLine(color, Offset(w * 0.5f, h * 0.25f), Offset(w * 0.5f, h * 0.75f), w * 0.09f, StrokeCap.Round)
        }
    }
}

// ---------------------------------------------------------------- settings and onboarding controls

/** Switch: round track with a knob of light when on. */
@Composable
fun BloomSwitch(checked: Boolean, onChange: (Boolean) -> Unit, label: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val t = LocalTones.current
    Box(
        modifier
            .size(width = 54.dp, height = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.fillMaxWidth().height(32.dp).background(if (checked) t.accent else t.switchOff, CircleShape).padding(3.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) { Box(Modifier.size(26.dp).background(if (checked) p.light else Color.White, CircleShape)) }
    }
}

/** A row with the label on the left and the switch on the right, no box (Q29). */
@Composable
fun SwitchRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, note: String? = null) {
    val t = LocalTones.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            Text(text, style = BloomType.row, color = t.text)
            note?.let { Text(it, style = BloomType.small, color = t.soft) }
        }
        BloomSwitch(checked, onChange, text)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BloomSlider(value: Float, onChange: (Float) -> Unit, label: String, modifier: Modifier = Modifier, onDone: () -> Unit = {}) {
    val t = LocalTones.current
    Slider(
        value = value,
        onValueChange = onChange,
        onValueChangeFinished = onDone,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        thumb = { Box(Modifier.size(28.dp).background(t.accent, CircleShape)) },
        track = { state ->
            Box(Modifier.fillMaxWidth().height(6.dp).background(t.track, CircleShape)) {
                Box(Modifier.fillMaxWidth(state.value.coerceIn(0f, 1f)).height(6.dp).background(t.accent, CircleShape))
            }
        },
    )
}

/** Weekdays M T W T F S S as round buttons (reminder). */
@Composable
fun DayPicker(days: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit, modifier: Modifier = Modifier) {
    val t = LocalTones.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        DayOfWeek.entries.forEach { d ->
            val on = d in days
            val full = d.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH)
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (on) t.accent else t.rest)
                    .toggleable(value = on, role = Role.Checkbox) { onChange(if (it) days + d else days - d) }
                    .semantics { contentDescription = full },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    d.getDisplayName(java.time.format.TextStyle.NARROW, Locale.ENGLISH),
                    style = BloomType.body, fontWeight = FontWeight.Bold, color = if (on) t.onAccent else t.onRest,
                )
            }
        }
    }
}

/** Round play button for samples. */
@Composable
fun PlayButton(playing: Boolean, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, strong: Boolean = true) {
    val t = LocalTones.current
    RoundButton(
        if (playing) GlyphKind.Pause else GlyphKind.Play, label, onClick, if (strong) t.onAccent else t.onRest, modifier,
        size = 52.dp, glyph = 22.dp, container = if (strong) t.accent else t.rest,
    )
}

// ---------------------------------------------------------------- time

fun clock(minutes: Int): String = "%d:%02d".format(Locale.ENGLISH, minutes / 60, minutes % 60)

private val WheelItem = 62.dp
private const val WHEEL_VISIBLE = 5

/** "When shall Bloom say hello?" Two soft wheels in five-minute steps, the reminder has a ten-minute window anyway. */
@Composable
fun TimeScreen(minutes: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val p = LocalPalette.current
    val rounded = ((minutes + 2) / 5 * 5) % (24 * 60)
    var hour by rememberSaveable { mutableIntStateOf(rounded / 60) }
    var minute by rememberSaveable { mutableIntStateOf(rounded % 60) }
    Scene(
        p.dawn, 330f,
        art = { rings(300f, listOf(400f, 310f, 226f, 150f)); sun(300f, 76f) },
        surface = { glints(p.light, 130f, 80f) },
        above = {
            Column {
                SceneTopBar(p.dawn.ink, label = stringResource(R.string.time_keep), onClick = onDismiss)
                Sentence(stringResource(R.string.time_title), p.dawn.ink, Modifier.padding(horizontal = 24.dp))
            }
        },
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp).padding(bottom = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BoxWithConstraints(Modifier.weight(1f).padding(top = 40.dp, bottom = 12.dp), contentAlignment = Alignment.Center) {
                // On a short phone the rows move closer together
                val item = minOf(WheelItem, maxHeight / WHEEL_VISIBLE)
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Wheel((0..23).toList(), hour, { hour = it }, { "$it" }, stringResource(R.string.hours), item)
                    Wheel((0..55 step 5).toList(), minute, { minute = it }, { "%02d".format(Locale.ENGLISH, it) }, stringResource(R.string.minutes), item)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PillButton(stringResource(R.string.time_keep), onDismiss, Modifier.weight(1f), p.raised, Color.White)
                PillButton(stringResource(R.string.done), { onConfirm(hour * 60 + minute) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Wheel(values: List<Int>, value: Int, onValue: (Int) -> Unit, label: (Int) -> String, description: String, item: Dp) {
    val p = LocalPalette.current
    val pad = WHEEL_VISIBLE / 2
    // Item i of the list sits in the middle when the list starts at i, because of the empty rows on top.
    val state = rememberLazyListState(initialFirstVisibleItemIndex = values.indexOf(value).coerceAtLeast(0))
    val fling = rememberSnapFlingBehavior(lazyListState = state)
    val itemPx = with(LocalDensity.current) { item.toPx() }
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
        modifier = Modifier.height(item * WHEEL_VISIBLE).width(110.dp).semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(pad) { Spacer(Modifier.height(item)) }
        itemsIndexed(values) { i, v ->
            val distance = abs(i - center)
            Box(
                Modifier.fillMaxWidth().height(item).clip(CircleShape).clickable { scope.launch { state.animateScrollToItem(i) } },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(v),
                    style = BloomType.choice.copy(
                        fontSize = when (distance) { 0 -> if (item < WheelItem) 36.sp else 54.sp; 1 -> if (item < WheelItem) 24.sp else 30.sp; else -> 22.sp },
                        fontFeatureSettings = "lnum, tnum",
                    ),
                    fontWeight = if (distance == 0) FontWeight.Bold else FontWeight.Normal,
                    color = if (distance == 0) p.light else p.soft,
                )
            }
        }
        items(pad) { Spacer(Modifier.height(item)) }
    }
}
