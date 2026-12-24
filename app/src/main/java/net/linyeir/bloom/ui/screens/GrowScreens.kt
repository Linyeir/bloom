package net.linyeir.bloom.ui.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import net.linyeir.bloom.R
import net.linyeir.bloom.grow.Feeling
import net.linyeir.bloom.grow.Group
import net.linyeir.bloom.grow.GrowPlanner
import net.linyeir.bloom.grow.GrowStep
import net.linyeir.bloom.grow.GrowStepKind
import net.linyeir.bloom.session.SessionUi
import net.linyeir.bloom.ui.Phrases
import net.linyeir.bloom.ui.scene.Pose
import net.linyeir.bloom.ui.scene.Scene
import net.linyeir.bloom.ui.theme.BloomType
import net.linyeir.bloom.ui.theme.LocalPalette

/** What the start screen says for Grow: a sentence that takes the greeting and [args], and a line on the water. */
data class GrowCard(@param:StringRes val sentence: Int, val args: List<Any>, val note: String)

/** One row of a before and after list: "Squats  18 → 26". */
data class GrowRow(val name: String, val before: Int, val after: Int)

// ---------------------------------------------------------------- setup: pick your three

/** One exercise per group. The three chosen ones are words in the sentence, the water offers what else there is. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GrowPickScreen(
    planner: GrowPlanner,
    initial: Map<Group, String>,
    onBack: () -> Unit,
    onNext: (Map<Group, String>) -> Unit,
) {
    val p = LocalPalette.current
    BackHandler(onBack = onBack)
    var legs by rememberSaveable { mutableStateOf(initial[Group.Legs] ?: planner.exercises(Group.Legs).first().id) }
    var core by rememberSaveable { mutableStateOf(initial[Group.Core] ?: planner.exercises(Group.Core).first().id) }
    var arms by rememberSaveable { mutableStateOf(initial[Group.Arms] ?: planner.exercises(Group.Arms).first().id) }
    var open by rememberSaveable { mutableStateOf(Group.Legs) }
    fun chosen(g: Group) = when (g) { Group.Legs -> legs; Group.Core -> core; Group.Arms -> arms }
    fun name(g: Group) = Phrases.inSentence(planner.exercise(chosen(g)).title)
    Scene(
        p.day, 420f,
        art = { rings(420f, listOf(420f, 330f, 240f, 160f)) },
        above = {
            Column(Modifier.fillMaxSize().padding(bottom = 14.dp)) {
                SceneTopBar(p.day.ink, kind = GlyphKind.Back, label = stringResource(R.string.back), onClick = onBack)
                Sentence(
                    stringResource(R.string.grow_pick, name(Group.Legs), name(Group.Core), name(Group.Arms)), p.day.ink,
                    Modifier.padding(horizontal = 24.dp, vertical = 8.dp).weight(1f, fill = false), Group.entries.map { g -> { open = g } },
                )
                Text(stringResource(R.string.grow_pick_text), style = BloomType.body, color = p.day.ink, modifier = Modifier.padding(horizontal = 24.dp))
            }
        },
    ) {
        Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 20.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(groupName(open)), style = BloomType.section, fontWeight = FontWeight.Normal, color = p.onWater)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    planner.exercises(open).forEach { ex ->
                        Chip(ex.title, ex.id == chosen(open)) {
                            when (open) { Group.Legs -> legs = ex.id; Group.Core -> core = ex.id; Group.Arms -> arms = ex.id }
                        }
                    }
                }
                Text(
                    stringResource(when (open) { Group.Legs -> R.string.grow_note_legs; Group.Core -> R.string.grow_note_core; Group.Arms -> R.string.grow_note_arms }),
                    style = BloomType.small, color = p.soft,
                )
            }
            // "Next" walks through the three groups first, so nobody has to find out that the words can be tapped
            val following = Group.entries.getOrNull(open.ordinal + 1)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                TextAction(stringResource(R.string.onb_next), {
                    if (following != null) open = following else onNext(Group.entries.associateWith(::chosen))
                }, p.light)
            }
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (selected) p.light else p.raised)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = BloomType.row, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) p.ink else Color.White)
    }
}

// ---------------------------------------------------------------- setup: your starting point

/** The maximum per exercise, a guess is fine. Starts week 1 right away. */
@Composable
fun GrowStartingPointScreen(
    planner: GrowPlanner,
    picks: Map<Group, String>,
    initial: Map<Group, Int>,
    onBack: () -> Unit,
    onStart: (Map<Group, Int>) -> Unit,
) {
    val p = LocalPalette.current
    BackHandler(onBack = onBack)
    val values = remember {
        Group.entries.associateWith { g ->
            val ex = planner.exercise(picks.getValue(g))
            mutableIntStateOf(initial[g] ?: if (ex.timed) DEFAULT_SECONDS else DEFAULT_REPS)
        }
    }
    Scene(
        p.day, 372f,
        art = { rings(372f, listOf(420f, 330f, 240f, 160f)); petals(372f, 3.6f, alpha = 0.4f); sun(372f, 40f) },
        surface = { glints(p.light, 90f, 60f) },
        above = {
            Column(Modifier.fillMaxSize().padding(bottom = 48.dp)) {
                SceneTopBar(p.day.ink, kind = GlyphKind.Back, label = stringResource(R.string.back), onClick = onBack)
                Sentence(stringResource(R.string.grow_start_text), p.day.ink, Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            }
        },
    ) {
        Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 50.dp, bottom = 20.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically)) {
                Group.entries.forEach { g ->
                    val ex = planner.exercise(picks.getValue(g))
                    val state = values.getValue(g)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(ex.title, style = BloomType.section.copy(fontSize = 25.sp), color = p.onWater)
                            Text(stringResource(if (ex.timed) R.string.grow_seconds_in_one_go else R.string.grow_reps_in_a_row), style = BloomType.small, color = p.soft)
                        }
                        val step = if (ex.timed) 5 else 1
                        RoundButton(
                            GlyphKind.Minus, stringResource(R.string.grow_less, ex.title), { state.intValue = (state.intValue - step).coerceAtLeast(0) },
                            Color.White, container = p.raised, enabled = state.intValue > 0,
                        )
                        Text(
                            "${state.intValue}", style = BloomType.number.copy(fontSize = 38.sp, letterSpacing = 0.sp), color = p.light,
                            textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 70.dp),
                        )
                        RoundButton(
                            GlyphKind.Plus, stringResource(R.string.grow_more, ex.title), { state.intValue = (state.intValue + step).coerceAtMost(MAX_ENTRY) },
                            Color.White, container = p.raised,
                        )
                    }
                }
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                TextAction(stringResource(R.string.grow_start_week_one), { onStart(values.mapValues { it.value.intValue }) }, p.light)
            }
        }
    }
}

// ---------------------------------------------------------------- the running session

/**
 * A Grow session or check-in while it runs. Warm-up and the check-in intro use the normal session screen,
 * sets and tests have their own screen with a large number and + and −, the switch shows the countdown.
 */
@Composable
fun GrowSessionScreen(
    ui: SessionUi,
    keepScreenOn: Boolean,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onEnd: () -> Unit,
    onAdjust: (Int) -> Unit,
    onSetReps: (Int) -> Unit,
    onSound: (String) -> Unit,
) {
    val grow = ui.step.grow
    when (grow?.kind) {
        GrowStepKind.Set, GrowStepKind.Test -> {
            KeepScreenOn(keepScreenOn)
            GrowSetScreen(ui, grow, onNext, onEnd, onAdjust, onSetReps, onSound)
        }
        GrowStepKind.Switch -> {
            KeepScreenOn(keepScreenOn)
            CountdownSky(
                LocalPalette.current.day, ui, switchSentence(grow), stringResource(R.string.grow_ready), onTogglePause, onNext, onEnd,
                title = growTitle(grow), note = grow.nextHint, petals = petals(grow, afterThis = true),
            )
        }
        else -> SessionScreen(ui, keepScreenOn, onTogglePause, onNext, onPrevious, onEnd)
    }
}

@Composable
private fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun growTitle(g: GrowStep) = if (g.checkIn) stringResource(R.string.grow_check_in) else stringResource(R.string.grow_week_day, g.week, g.day)

/** Finished rounds of all rounds, or finished tests in a check-in. A switch already names the round it leads to. */
private fun petals(g: GrowStep, afterThis: Boolean = false): Pair<Int, Int> =
    if (g.checkIn) (if (afterThis) g.number else g.number - 1) to g.count else (g.round - 1) to g.rounds

@Composable
private fun switchSentence(g: GrowStep): String {
    val next = Phrases.inSentence(g.nextTitle.orEmpty())
    return when {
        g.checkIn -> stringResource(R.string.grow_switch, next)
        g.nextTimed -> stringResource(R.string.grow_switch_seconds, g.nextTarget, next)
        g.nextTarget == 1 -> stringResource(R.string.grow_switch_one, next)
        else -> stringResource(R.string.grow_switch_reps, g.nextTarget, next)
    }
}

/** What follows the large number: "lunges. Take your time." */
@Composable
private fun setSentence(title: String, g: GrowStep): String {
    val name = Phrases.inSentence(title)
    val test = g.kind == GrowStepKind.Test
    return stringResource(
        when {
            test && g.timed -> R.string.grow_test_seconds
            test -> R.string.grow_test_reps
            g.last && g.timed -> R.string.grow_last_seconds
            g.last -> R.string.grow_last_reps
            g.timed -> R.string.grow_set_seconds
            else -> R.string.grow_set_reps
        },
        name,
    )
}

@Composable
private fun roundText(g: GrowStep): String {
    val ordinals = stringArrayResource(R.array.ordinals)
    val numbers = stringArrayResource(R.array.numbers)
    return when {
        g.kind == GrowStepKind.Test -> stringResource(R.string.grow_test_of, g.number, g.count)
        g.last -> stringResource(R.string.grow_last_round)
        g.round in 1..ordinals.size && g.rounds in 1..numbers.size -> stringResource(R.string.grow_round, ordinals[g.round - 1], numbers[g.rounds - 1])
        else -> stringResource(R.string.grow_round_numbers, g.round, g.rounds)
    }
}

/** A set or a test. Every finished round fills a petal around the sun, when the flower is full the session is done. */
@Composable
private fun GrowSetScreen(
    ui: SessionUi,
    g: GrowStep,
    onDone: () -> Unit,
    onEnd: () -> Unit,
    onAdjust: (Int) -> Unit,
    onSetReps: (Int) -> Unit,
    onSound: (String) -> Unit,
) {
    val p = LocalPalette.current
    val reps = ui.reps ?: g.target
    val pose = Pose.of(ui.step.pose)
    // Count down from the target in sets 1 to 4, count up in the last set and in tests ("as long as feels good").
    val timer = if (g.timed) rememberSetTimer(ui.index, reps, g.kind == GrowStepKind.Test || g.last, ui.paused, onSetReps, onSound) else null
    val (done, all) = petals(g)
    Scene(
        p.day, 462f,
        art = {
            rings(268f, listOf(410f, 320f, 246f, 186f))
            petals(268f, 6f, all, done, 0.85f)
            sun(268f, 74f)
        },
        surface = {
            glints(p.light, 250f)
            pose?.let { figure(it, p, 1.08f) }
        },
        above = { size ->
            SceneTopBar(p.day.ink, title = growTitle(g), label = stringResource(R.string.end_session), onClick = onEnd)
            if (timer != null && timer.started) {
                // The sun sits at 268 of 462, measured from the horizon because of the status bar
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = size.height * ((462f - 268f) / 844f) - 36.dp).heightIn(min = 72.dp), contentAlignment = Alignment.Center) {
                    Text(timer.text, style = BloomType.number.copy(fontSize = 52.sp, letterSpacing = (-1).sp), color = p.day.ink)
                }
            }
        },
    ) {
        Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 30.dp, bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                RoundButton(GlyphKind.Minus, stringResource(R.string.grow_less, ui.step.title), { onAdjust(-1) }, Color.White, size = 56.dp, container = p.raised, enabled = reps > 0)
                Text("$reps", style = BloomType.number, color = p.light)
                RoundButton(GlyphKind.Plus, stringResource(R.string.grow_more, ui.step.title), { onAdjust(1) }, Color.White, size = 56.dp, container = p.raised)
            }
            Column(Modifier.weight(1f).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
                Sentence(setSentence(ui.step.title, g), p.onWater, Modifier.weight(1f, fill = false), style = BloomType.sentence.copy(fontSize = 28.sp), min = 17.sp, align = TextAlign.Center)
                Text(roundText(g), style = BloomType.small, color = p.soft)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                timer?.let { PillButton(it.label, it.toggle, Modifier.widthIn(min = 130.dp), p.raised, Color.White) }
                PillButton(stringResource(R.string.done), onDone, Modifier.widthIn(min = if (timer == null) 180.dp else 130.dp))
            }
        }
    }
}

private class SetTimer(val started: Boolean, val text: String, val label: String, val toggle: () -> Unit)

/**
 * A small timer for plank and wall sit. Counting down ends with the gong, three soft ticks before.
 * Counting up stops on tap and takes the seconds as the result.
 */
@Composable
private fun rememberSetTimer(key: Int, target: Int, countUp: Boolean, paused: Boolean, onStop: (Int) -> Unit, onSound: (String) -> Unit): SetTimer {
    var running by rememberSaveable(key) { mutableStateOf(false) }
    var elapsedMs by rememberSaveable(key) { mutableLongStateOf(0L) }
    val latestStop by rememberUpdatedState(onStop)
    val latestSound by rememberUpdatedState(onSound)
    LaunchedEffect(key, running, paused) {
        if (!running || paused) return@LaunchedEffect
        var last = System.nanoTime()
        while (running) {
            delay(100)
            val now = System.nanoTime()
            val before = elapsedMs
            elapsedMs += (now - last) / 1_000_000
            last = now
            if (!countUp) {
                val leftBefore = target * 1000L - before
                val leftNow = target * 1000L - elapsedMs
                // A tick when crossing 3, 2 and 1 seconds left, the gong at zero
                if ((1..3).any { s -> leftBefore > s * 1000L && leftNow <= s * 1000L }) latestSound("tick")
                if (leftNow <= 0) {
                    latestSound("gong")
                    running = false
                    latestStop(target)
                }
            }
        }
    }
    val shown = if (countUp) elapsedMs / 1000 else ((target * 1000L - elapsedMs + 999) / 1000).coerceAtLeast(0)
    val label = stringResource(if (running) R.string.grow_timer_stop else if (elapsedMs > 0) R.string.grow_timer_again else R.string.grow_timer_start)
    return SetTimer(running || elapsedMs > 0, clock(shown.toInt()), label) {
        if (running) {
            running = false
            if (countUp) latestStop((elapsedMs / 1000).toInt())
        } else {
            elapsedMs = 0
            running = true
        }
    }
}

// ---------------------------------------------------------------- after a session

/** "Nicely done. How did today feel?" Shown while the closing line plays and after it. */
@Composable
fun GrowFeedbackScreen(hints: Map<String, String>, onContinue: (Feeling) -> Unit) {
    val p = LocalPalette.current
    var feeling by rememberSaveable { mutableStateOf(Feeling.Right) }
    Scene(
        p.day, 400f,
        art = { rings(400f, listOf(420f, 330f, 240f, 160f)); petals(400f, 5f, alpha = 0.8f); sun(400f, 54f) },
        surface = { glints(p.light, 110f, 70f) },
        above = { Sentence(stringResource(R.string.grow_feedback), p.day.ink, Modifier.padding(horizontal = 24.dp).padding(top = 54.dp)) },
    ) {
        Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 52.dp, bottom = 20.dp)) {
            OnWater {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Feeling.entries.forEach { f -> ChoiceRow(stringResource(feelingName(f)), hints[f.key], f == feeling, { feeling = f }) }
                }
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { TextAction(stringResource(R.string.grow_continue), { onContinue(feeling) }, p.light) }
        }
    }
}

/** After a check-in in weeks 2 and 4: "Squats  18 → 26" (Q87). */
@Composable
fun GrowCheckInScreen(rows: List<GrowRow>, onContinue: () -> Unit) {
    BeforeAfter(stringResource(R.string.grow_check_in_text), rows, flower = 3.2f) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            TextAction(stringResource(R.string.grow_continue), onContinue, LocalPalette.current.light)
        }
    }
}

/** After six weeks: before and after, then another round with the new maximum or new exercises (Q90). */
@Composable
fun GrowResultScreen(rows: List<GrowRow>, onNewExercises: () -> Unit, onAnotherRound: () -> Unit) {
    BeforeAfter(stringResource(R.string.grow_six_weeks), rows, flower = 3.9f) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PillButton(stringResource(R.string.grow_new_exercises), onNewExercises, Modifier.weight(1f))
            PillButton(stringResource(R.string.grow_another_round), onAnotherRound, Modifier.weight(1f))
        }
    }
}

/** [flower] is the size of the flower: it has grown a little more after six weeks. */
@Composable
private fun BeforeAfter(sentence: String, rows: List<GrowRow>, flower: Float, actions: @Composable () -> Unit) {
    val p = LocalPalette.current
    Scene(
        p.day, 420f,
        art = { rings(268f, listOf(410f, 320f, 240f, 170f)); petals(272f, flower, alpha = 0.78f); sun(272f, 10.4f * flower, FlowerHeart) },
        surface = { glints(p.light, 150f, 90f) },
        above = { Sentence(sentence, p.day.ink, Modifier.padding(horizontal = 24.dp).padding(top = 14.dp)) },
    ) {
        Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 52.dp, bottom = 24.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEach { r ->
                    val spoken = stringResource(R.string.grow_from_to, r.name, r.before, r.after)
                    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = spoken }, verticalAlignment = Alignment.CenterVertically) {
                        Text(r.name, style = BloomType.section.copy(fontSize = 24.sp), fontWeight = FontWeight.Normal, color = p.onWater, modifier = Modifier.weight(1f))
                        Text("${r.before}", style = BloomType.row.copy(fontSize = 24.sp), color = p.soft)
                        Glyph(GlyphKind.Arrow, p.soft, 18.dp, Modifier.padding(horizontal = 12.dp))
                        Text(
                            "${r.after}", style = BloomType.number.copy(fontSize = 44.sp, letterSpacing = 0.sp), color = p.light,
                            textAlign = TextAlign.End, modifier = Modifier.widthIn(min = 52.dp),
                        )
                    }
                }
            }
            actions()
        }
    }
}

// ---------------------------------------------------------------- names

private fun groupName(g: Group) = when (g) {
    Group.Legs -> R.string.grow_for_legs
    Group.Core -> R.string.grow_for_core
    Group.Arms -> R.string.grow_for_arms
}

private fun feelingName(f: Feeling) = when (f) {
    Feeling.Easy -> R.string.grow_easy
    Feeling.Right -> R.string.grow_just_right
    Feeling.Tough -> R.string.grow_tough
}

private const val DEFAULT_REPS = 10
private const val DEFAULT_SECONDS = 30
private const val MAX_ENTRY = 999
