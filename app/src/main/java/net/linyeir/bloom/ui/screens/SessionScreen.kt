package net.linyeir.bloom.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.linyeir.bloom.R
import net.linyeir.bloom.engine.SessionEvent
import net.linyeir.bloom.session.SessionUi
import net.linyeir.bloom.ui.Phrases
import net.linyeir.bloom.ui.TimeLeft
import net.linyeir.bloom.ui.scene.FRAME_HEIGHT
import net.linyeir.bloom.ui.scene.OpenSky
import net.linyeir.bloom.ui.scene.Pose
import net.linyeir.bloom.ui.scene.Scene
import net.linyeir.bloom.ui.scene.SceneSize
import net.linyeir.bloom.ui.scene.SystemBars
import net.linyeir.bloom.ui.scene.atFrame
import net.linyeir.bloom.ui.theme.BloomType
import net.linyeir.bloom.ui.theme.Lids
import net.linyeir.bloom.ui.theme.LocalPalette
import net.linyeir.bloom.ui.theme.Palettes
import net.linyeir.bloom.ui.theme.Sky

@Composable
fun SessionScreen(
    ui: SessionUi,
    keepScreenOn: Boolean,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onEnd: () -> Unit,
    /** Meditation and Settle: end the stillness and go on to coming back or the closing. */
    onFinishEarly: () -> Unit = onNext,
) {
    // The screen stays on during the session (Q10)
    val view = LocalView.current
    DisposableEffect(keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    val step = ui.step
    val sky = LocalPalette.current.run { if (ui.programId == WAKE) dawn else day }
    val getReady = ui.programId == MOVE && step.type == "transition" && ui.index == 0
    when {
        step.type == "stillness" -> StillnessScreen(ui, onTogglePause, onNext, onFinishEarly)
        ui.programId == SETTLE -> ComingBackScreen(ui, onTogglePause, onNext, onEnd)
        step.type == "rest" -> CountdownSky(
            sky, ui, stringResource(R.string.breather, Phrases.inSentence(step.hint)), stringResource(R.string.skip_breather), onTogglePause, onNext, onEnd,
        )
        getReady -> CountdownSky(
            sky, ui, stringResource(R.string.get_ready, Phrases.inSentence(step.hint)), stringResource(R.string.start_now), onTogglePause, onNext, onEnd,
        )
        else -> ExerciseScreen(sky, ui, onTogglePause, onNext, onPrevious, onEnd)
    }
}

/**
 * An exercise: the figure on the horizon and what to do in the water. The sun rises over the whole session
 * instead of a progress bar. Wake says how long it takes in words, Move and Grow's warm-up count.
 */
@Composable
private fun ExerciseScreen(sky: Sky, ui: SessionUi, onTogglePause: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit, onEnd: () -> Unit) {
    val p = LocalPalette.current
    val pose = Pose.of(ui.step.pose)
    val breath by rememberBreath()
    val counting = ui.programId != WAKE && ui.step.showTimer
    val progress = ui.totalProgress
    Scene(
        sky, 516f, Modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) },
        art = {
            val at = 440f - 176f * progress
            // Without a drawing for the exercise the sun breathes, as something calm to look at
            val swell = if (pose == null) 0.94f + 0.1f * breath else 1f
            rings(at, listOf(420f, 320f * swell, 235f * swell, 165f * swell))
            sun(at, 112f * swell)
        },
        surface = {
            glints(p.light, 210f, 120f)
            pose?.let { figure(it, p, 1.14f) }
        },
        above = { SceneTopBar(sky.ink, title = ui.step.title.ifEmpty { ui.step.sectionTitle }, label = stringResource(R.string.end_session), onClick = onEnd) },
    ) {
        Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 46.dp, bottom = 16.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val hint = ui.step.hint.ifEmpty { stringResource(R.string.lovely) }
                if (counting) {
                    Row(Modifier.weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Number(ui.remainingMs, 104)
                        Sentence(hint, p.onWater, Modifier.weight(1f), style = BloomType.sentence.copy(fontSize = 26.sp), min = 16.sp)
                    }
                } else {
                    Sentence(hint, p.onWater, Modifier.weight(1f, fill = false), style = BloomType.sentence.copy(fontSize = 29.sp), min = 17.sp)
                }
                if (ui.step.showTimer) whatIsNext(ui, counting)?.let { Text(it, style = BloomType.small, color = p.soft) }
            }
            Controls(ui.paused, onTogglePause, onNext, onPrevious)
        }
    }
}

/** "Under a minute, then circle arms." or, where a number is on screen anyway, "Then we breathe." */
@Composable
private fun whatIsNext(ui: SessionUi, counting: Boolean): String? {
    val next = ui.nextTitle?.takeIf { it.isNotEmpty() }?.let(Phrases::inSentence)
    if (counting) return when {
        ui.programId == MOVE && next == "breathe" -> stringResource(R.string.then_we_breathe)
        ui.programId == MOVE || next == null -> null
        else -> stringResource(R.string.then_next, next)
    }
    val time = when (val left = Phrases.timeLeft(ui.remainingMs)) {
        TimeLeft.Breaths -> stringResource(R.string.left_breaths)
        TimeLeft.UnderAMinute -> stringResource(R.string.left_under_a_minute)
        TimeLeft.AboutAMinute -> stringResource(R.string.left_about_a_minute)
        is TimeLeft.Minutes -> stringResource(R.string.left_minutes, left.count)
    }
    return if (next == null) "$time." else stringResource(R.string.time_then_next, time, next)
}

/** The seconds left, large. Longer steps show minutes as well. */
@Composable
private fun Number(ms: Long, size: Int) {
    val seconds = ((ms + 999) / 1000).toInt()
    Text(
        if (seconds < 100) "$seconds" else clock(seconds), // m:ss reads like h:mm
        style = BloomType.number.copy(fontSize = (if (seconds < 100) size else size * 2 / 3).sp), color = LocalPalette.current.light,
    )
}

@Composable
private fun Controls(paused: Boolean, onTogglePause: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(26.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        RoundButton(GlyphKind.Previous, stringResource(R.string.previous_step), onPrevious, p.onWater, size = 56.dp, glyph = 26.dp)
        RoundButton(
            if (paused) GlyphKind.Play else GlyphKind.Pause, stringResource(if (paused) R.string.resume else R.string.pause), onTogglePause,
            p.ink, size = 76.dp, glyph = 32.dp, container = p.light,
        )
        RoundButton(GlyphKind.Next, stringResource(R.string.next_step), onNext, p.onWater, size = 56.dp, glyph = 26.dp)
    }
}

/** A few seconds between two things: only sky, the number in the sun and what comes next. */
@Composable
fun CountdownSky(
    sky: Sky,
    ui: SessionUi,
    sentence: String,
    skip: String,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
    onEnd: () -> Unit,
    title: String = "",
    note: String = "",
    /** Grow: rounds done, as petals around the sun. */
    petals: Pair<Int, Int>? = null,
) {
    OpenSky(sky, art = {
        rings(330f, listOf(400f, 312f, 232f, 164f))
        petals?.let { (done, all) -> petals(330f, 6.2f, all, done, 0.8f) }
        sun(330f, if (petals == null) 106f else 74f)
    }) { size ->
        InTheSun(size, 330f) {
            Text(
                "${(ui.remainingMs + 999) / 1000}", color = sky.ink,
                style = BloomType.number.copy(fontSize = with(size) { ((if (petals == null) 104 else 84) * unit.value).sp }),
            )
        }
        SceneTopBar(sky.ink, Modifier.statusBarsPadding(), title, label = stringResource(R.string.end_session), onClick = onEnd)
        Column(Modifier.atFrame(size, 556f).fillMaxWidth().height(size.height * (288f / FRAME_HEIGHT)).navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 20.dp)) {
            Column(Modifier.weight(1f)) {
                Sentence(sentence, sky.ink, Modifier.weight(1f, fill = false))
                if (note.isNotEmpty()) Text(note, style = BloomType.small, color = sky.ink, modifier = Modifier.padding(top = 8.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextAction(stringResource(if (ui.paused) R.string.resume else R.string.pause), onTogglePause, sky.ink, arrow = false)
                TextAction(skip, onNext, sky.ink)
            }
        }
    }
}

/** Centres something in a sun at height [y] of the frame. */
@Composable
fun InTheSun(size: SceneSize, y: Float, content: @Composable () -> Unit) =
    Box(Modifier.fillMaxWidth().height(size.height * (2 * y / FRAME_HEIGHT)), contentAlignment = Alignment.Center) { content() }

// ---------------------------------------------------------------- closed eyes

/**
 * Meditation (Q54) and Settle: the colours behind closed eyelids, breathing slowly, no clock. Tapping shows
 * the controls. Settle adds the step name, a mark per formula and the formula to read along.
 */
@Composable
private fun StillnessScreen(ui: SessionUi, onTogglePause: () -> Unit, onNext: () -> Unit, onFinishEarly: () -> Unit) {
    var controls by remember { mutableStateOf(false) }
    val settle = ui.programId == SETTLE
    val lids = lidsFor(ui.step.id)
    val fade = tween<androidx.compose.ui.graphics.Color>(1_500)
    val ground by animateColorAsState(lids.ground, fade, label = "ground")
    val circles = lids.circles.mapIndexed { i, c -> animateColorAsState(c, fade, label = "circle$i") }
    val breath by rememberBreath()
    val text = Palettes.LidText
    SystemBars(darkTop = true, darkBottom = true)
    BoxWithConstraints(
        Modifier.fillMaxSize().background(ground)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = stringResource(R.string.tap_for_controls)) { controls = !controls },
    ) {
        val frame = SceneSize(maxWidth, maxHeight, FRAME_HEIGHT)
        Canvas(Modifier.fillMaxSize()) {
            val centre = Offset(size.width / 2, size.height * (if (settle) 330f else 400f) / FRAME_HEIGHT)
            listOf(330f, 250f, 176f, 108f).forEachIndexed { i, r ->
                drawCircle(circles[i].value, r * frame.unit.toPx() * (0.8f + 0.2f * breath), centre)
            }
        }
        if (settle) {
            Column(Modifier.statusBarsPadding().fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                SceneTopBar(text, title = ui.step.title)
                if (ui.marks > 1) FormulaMarks(ui.marks, ui.mark)
            }
        }
        Column(
            Modifier.atFrame(frame, 566f).fillMaxWidth().height(maxHeight * (278f / FRAME_HEIGHT)).navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                if (ui.step.hint.isNotEmpty()) Sentence(ui.step.hint, text, style = BloomType.sentence.copy(fontSize = 40.sp), align = TextAlign.Center)
            }
            if (controls) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(stringResource(if (ui.paused) R.string.resume else R.string.pause), onTogglePause, Modifier.weight(1f), text, lids.ground)
                    // Settle: skip to the next formula
                    if (settle) PillButton(stringResource(R.string.onb_next), onNext, Modifier.weight(1f), text, lids.ground)
                    PillButton(stringResource(R.string.finish_early), onFinishEarly, Modifier.weight(1.45f), text, lids.ground)
                }
                if (settle) Text(stringResource(R.string.finish_early_settle), style = BloomType.small, color = text, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
            } else {
                Text(stringResource(R.string.tap_for_controls), style = BloomType.small, color = text)
            }
        }
    }
}

/** Small marks under the step name: the current one longer, what is still to come faint. */
@Composable
private fun FormulaMarks(count: Int, current: Int) {
    Row(Modifier.clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            Box(Modifier.size(if (i == current) 18.dp else 6.dp, 6.dp).background(Palettes.LidText.copy(alpha = if (i <= current) 1f else 0.4f), CircleShape))
        }
    }
}

/** Lilac for calm, heaviness and rest, warm rose for warmth, heart and belly, green for the breath, cool blue for the forehead. */
private fun lidsFor(stepId: String): Lids = when (stepId) {
    "warmth", "solar_plexus", "heart", "kaya_sthairyam" -> Palettes.LidsWarm
    "breath" -> Palettes.LidsBreath
    "forehead" -> Palettes.LidsCool
    else -> Palettes.LidsHeavy
}

/** Settle's end: it gets light again, and the three things to do light up as the voice says them. */
@Composable
private fun ComingBackScreen(ui: SessionUi, onTogglePause: () -> Unit, onDone: () -> Unit, onEnd: () -> Unit) {
    val p = LocalPalette.current
    val lines = listOf(R.string.back_fists, R.string.back_breath, R.string.back_eyes)
    // The first line the voice says is the lead, the next three belong to the lines on screen
    val said = ui.step.events.count { it.event is SessionEvent.Say && it.atMs <= ui.elapsedInStepMs }
    val current = (said - 2).coerceAtMost(lines.lastIndex)
    val rise = ui.stepProgress
    Scene(
        p.dawn, 420f,
        art = { val at = 400f - 60f * rise; rings(at, listOf(410f, 320f, 240f, 170f)); sun(at, 100f) },
        surface = { glints(p.light, 190f, 130f, 70f) },
        above = {
            Column {
                SceneTopBar(p.dawn.ink, title = ui.step.title, label = stringResource(R.string.end_session), onClick = onEnd)
                Sentence(stringResource(R.string.back_lead), p.dawn.ink, Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
            }
        },
    ) {
        Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 72.dp, bottom = 20.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                lines.forEachIndexed { i, line ->
                    Text(
                        stringResource(line), style = BloomType.sentence.copy(fontSize = 28.sp),
                        fontWeight = if (i == current) FontWeight.Bold else FontWeight.Normal, color = if (i == current) p.light else p.soft,
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextAction(stringResource(if (ui.paused) R.string.resume else R.string.pause), onTogglePause, p.onWater, arrow = false)
                TextAction(stringResource(R.string.done), onDone, p.light)
            }
        }
    }
}
