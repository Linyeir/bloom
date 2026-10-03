package net.linyeir.bloom.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import net.linyeir.bloom.R
import net.linyeir.bloom.grow.Feeling
import net.linyeir.bloom.grow.Group
import net.linyeir.bloom.grow.GrowPlanner
import net.linyeir.bloom.grow.GrowStepKind
import net.linyeir.bloom.session.SessionUi
import net.linyeir.bloom.ui.theme.BloomType
import net.linyeir.bloom.ui.theme.LocalPalette

/** What the start screen shows for Grow instead of variant cards. */
data class GrowCard(val title: String, val subtitle: String, val minutes: Int?)

/** One row of a before and after list: "Squats  18 → 26". */
data class GrowRow(val name: String, val before: Int, val after: Int)

// ---------------------------------------------------------------- start screen card

@Composable
fun GrowCardView(card: GrowCard) {
    val p = LocalPalette.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(p.t2)
            .border(2.dp, p.strong, RoundedCornerShape(22.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Text(card.title, style = BloomType.cardTitle, color = p.ink, modifier = Modifier.weight(1f))
            card.minutes?.let { Text(stringResource(R.string.grow_about_minutes, it), style = BloomType.label, color = p.ink) }
        }
        Text(card.subtitle, style = BloomType.body.copy(fontSize = BloomType.body.fontSize * 0.88f), color = p.muted)
    }
}

// ---------------------------------------------------------------- setup: pick your three

/** "Pick your three": one exercise per group, as chips. */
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
    Column(Modifier.fillMaxSize().background(p.bg).systemBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            GrowBackButton(onBack)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.grow_pick_overline), style = BloomType.label, color = p.strong)
                Text(stringResource(R.string.grow_pick_title), style = BloomType.title, color = p.ink)
                Text(stringResource(R.string.grow_pick_text), style = BloomType.body, color = p.muted)
            }
            Group.entries.forEach { g ->
                val chosen = when (g) { Group.Legs -> legs; Group.Core -> core; Group.Arms -> arms }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(groupName(g)).uppercase(), style = BloomType.overline, color = p.muted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        planner.exercises(g).forEach { ex ->
                            Chip(ex.title, ex.id == chosen) {
                                when (g) { Group.Legs -> legs = ex.id; Group.Core -> core = ex.id; Group.Arms -> arms = ex.id }
                            }
                        }
                    }
                }
            }
            Text(stringResource(R.string.grow_pick_note), style = BloomType.body.copy(fontSize = 14.sp), color = p.muted)
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            ArrowTextButton(stringResource(R.string.onb_next), { onNext(mapOf(Group.Legs to legs, Group.Core to core, Group.Arms to arms)) })
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) p.t1 else Color.Transparent)
            .border(2.dp, if (selected) p.strong else p.line, RoundedCornerShape(20.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = BloomType.label, color = if (selected) p.strong else p.ink)
    }
}

// ---------------------------------------------------------------- setup: your starting point

/** "Your starting point": the maximum per exercise, a guess is fine. Starts week 1 right away. */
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
    Column(Modifier.fillMaxSize().background(p.bg).systemBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
        GrowBackButton(onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.grow_start_title), style = BloomType.title, color = p.ink)
                Text(stringResource(R.string.grow_start_text), style = BloomType.body, color = p.muted)
            }
            Group.entries.forEach { g ->
                val ex = planner.exercise(picks.getValue(g))
                val state = values.getValue(g)
                val step = if (ex.timed) 5 else 1
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(ex.title, style = BloomType.cardTitle, color = p.ink)
                        Text(
                            stringResource(if (ex.timed) R.string.grow_seconds_in_one_go else R.string.grow_reps_in_a_row),
                            style = BloomType.body.copy(fontSize = 14.sp), color = p.muted,
                        )
                    }
                    GrowStepper(
                        value = state.intValue,
                        onChange = { state.intValue = it.coerceIn(0, MAX_ENTRY) },
                        step = step,
                        label = ex.title,
                        big = false,
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            ArrowTextButton(stringResource(R.string.grow_start_week_one), { onStart(values.mapValues { it.value.intValue }) })
        }
    }
}

// ---------------------------------------------------------------- the running session

/**
 * A Grow session or check-in while it runs. Warm-up and the check-in intro use the normal session screen,
 * sets and tests have their own screen with a large number and subtle + and −, the switch shows the countdown.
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
            GrowSetScreen(ui, onNext, onEnd, onAdjust, onSetReps, onSound)
        }
        GrowStepKind.Switch -> {
            KeepScreenOn(keepScreenOn)
            GrowSwitchScreen(ui, onNext, onEnd)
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
private fun GrowSetScreen(
    ui: SessionUi,
    onDone: () -> Unit,
    onEnd: () -> Unit,
    onAdjust: (Int) -> Unit,
    onSetReps: (Int) -> Unit,
    onSound: (String) -> Unit,
) {
    val p = LocalPalette.current
    val g = ui.step.grow ?: return
    val test = g.kind == GrowStepKind.Test
    val reps = ui.reps ?: g.target
    Column(
        Modifier.fillMaxSize().background(p.bg).systemBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GrowTopBar(
            title = if (g.checkIn) stringResource(R.string.grow_check_in) else stringResource(R.string.grow_week_day, g.week, g.day),
            right = if (test) "${g.number} / ${g.count}" else stringResource(R.string.grow_round, g.round, g.rounds),
            onEnd = onEnd,
        )
        Spacer(Modifier.height(14.dp))
        SetBars(done = g.number - 1, count = g.count)
        // Placeholder for the figure, as in the other programs
        Box(Modifier.fillMaxWidth().height(210.dp), contentAlignment = Alignment.Center) {
            BreathingCircles(190.dp)
        }
        Text(ui.step.title, style = BloomType.title, color = p.ink, textAlign = TextAlign.Center)
        Text(
            when {
                test && g.timed -> stringResource(R.string.grow_test_seconds)
                test -> stringResource(R.string.grow_test_reps)
                g.last -> stringResource(R.string.grow_last_round)
                else -> stringResource(R.string.grow_take_your_time)
            },
            style = BloomType.body, color = p.muted, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        GrowStepper(value = reps, onChange = { onAdjust(it - reps) }, step = 1, label = ui.step.title, big = true)
        Text(
            stringResource(if (g.timed) R.string.grow_seconds else R.string.grow_reps),
            style = BloomType.body.copy(fontSize = 14.sp), color = p.muted,
        )
        if (g.timed) {
            // Count down from the target in sets 1 to 4, count up in the last set and in tests ("as long as feels good").
            Spacer(Modifier.height(10.dp))
            SetTimer(
                key = ui.index,
                target = reps,
                countUp = test || g.last,
                paused = ui.paused,
                onStop = { seconds -> onSetReps(seconds) },
                onSound = onSound,
            )
        }
        Spacer(Modifier.weight(1f))
        SoftButton(stringResource(R.string.done), onClick = onDone)
        Spacer(Modifier.height(8.dp))
    }
}

/**
 * A small timer for plank and wall sit. Counting down ends with the gong, three soft ticks before.
 * Counting up stops on tap and takes the seconds as the result.
 */
@Composable
private fun SetTimer(key: Int, target: Int, countUp: Boolean, paused: Boolean, onStop: (Int) -> Unit, onSound: (String) -> Unit) {
    val p = LocalPalette.current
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
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        if (running || elapsedMs > 0) {
            Text("%d:%02d".format(shown / 60, shown % 60), style = BloomType.label.copy(fontSize = 20.sp), color = p.ink)
        }
        val label = stringResource(if (running) R.string.grow_timer_stop else if (elapsedMs > 0) R.string.grow_timer_again else R.string.grow_timer_start)
        Box(
            Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(p.t1)
                .clickable(role = Role.Button) {
                    if (running) {
                        running = false
                        if (countUp) latestStop((elapsedMs / 1000).toInt())
                    } else {
                        elapsedMs = 0
                        running = true
                    }
                }
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = BloomType.label, color = p.strong)
        }
    }
}

@Composable
private fun GrowSwitchScreen(ui: SessionUi, onReady: () -> Unit, onEnd: () -> Unit) {
    val p = LocalPalette.current
    val g = ui.step.grow ?: return
    Column(
        Modifier.fillMaxSize().background(p.t1).systemBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GrowTopBar(
            title = "",
            right = if (g.checkIn) "${g.number + 1} / ${g.count}" else stringResource(R.string.grow_round, g.round, g.rounds),
            onEnd = onEnd,
        )
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.grow_switch).uppercase(), style = BloomType.overline, color = p.muted)
            Box(Modifier.size(170.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(150.dp).background(p.card, CircleShape))
                TimerRing(1f - ui.stepProgress, 170.dp)
                Text("${((ui.remainingMs + 999) / 1000)}", style = BloomType.bigNumber, color = p.strong)
            }
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.grow_next), style = BloomType.body, color = p.muted)
            g.nextTitle?.let { Text(it, style = BloomType.title, color = p.ink, textAlign = TextAlign.Center) }
            val amount = if (g.checkIn) null else g.nextTarget
            amount?.let {
                Text(
                    when {
                        g.nextTimed -> stringResource(R.string.grow_n_seconds, it)
                        it == 1 -> stringResource(R.string.grow_one_rep)
                        else -> stringResource(R.string.grow_n_reps, it)
                    },
                    style = BloomType.body, color = p.muted,
                )
            }
            if (g.nextHint.isNotEmpty()) {
                Text(
                    g.nextHint, style = BloomType.body.copy(fontSize = 14.sp), color = p.muted,
                    textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 300.dp),
                )
            }
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            ArrowTextButton(stringResource(R.string.grow_ready), onReady)
        }
    }
}

// ---------------------------------------------------------------- after a session

/** "Nicely done. How did today feel?" Shown while the closing line plays and after it. */
@Composable
fun GrowFeedbackScreen(hints: Map<String, String>, onContinue: (Feeling) -> Unit) {
    val p = LocalPalette.current
    var feeling by rememberSaveable { mutableStateOf(Feeling.Right) }
    Column(Modifier.fillMaxSize().background(p.bg).systemBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.grow_nicely_done), style = BloomType.title, color = p.ink)
                Text(stringResource(R.string.grow_how_did_it_feel), style = BloomType.body, color = p.muted)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Feeling.entries.forEach { f ->
                    val on = f == feeling
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(if (on) p.t1 else Color.Transparent)
                            .selectable(selected = on, role = Role.RadioButton) { feeling = f }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(stringResource(feelingName(f)), style = BloomType.cardTitle.copy(fontSize = 19.sp), color = p.ink)
                        hints[f.key]?.let { Text(it, style = BloomType.body.copy(fontSize = 14.sp), color = p.muted) }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            ArrowTextButton(stringResource(R.string.grow_continue), { onContinue(feeling) })
        }
    }
}

/** After a check-in in weeks 2 and 4: "Squats  18 → 26" (Q87). */
@Composable
fun GrowCheckInScreen(rows: List<GrowRow>, onContinue: () -> Unit) {
    BeforeAfter(
        title = stringResource(R.string.lovely),
        text = stringResource(R.string.grow_check_in_text),
        rows = rows,
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            ArrowTextButton(stringResource(R.string.grow_continue), onContinue)
        }
    }
}

/** After six weeks: before and after, then another round with the new maximum or new exercises (Q90). */
@Composable
fun GrowResultScreen(rows: List<GrowRow>, onNewExercises: () -> Unit, onAnotherRound: () -> Unit) {
    val p = LocalPalette.current
    BeforeAfter(
        title = stringResource(R.string.grow_six_weeks),
        text = stringResource(R.string.grow_look_how_far),
        rows = rows,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.height(48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onNewExercises).padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.grow_new_exercises), style = BloomType.label.copy(fontSize = 16.sp), color = p.muted)
            }
            ArrowTextButton(stringResource(R.string.grow_another_round), onAnotherRound)
        }
    }
}

@Composable
private fun BeforeAfter(title: String, text: String, rows: List<GrowRow>, actions: @Composable () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().background(p.bg).systemBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BloomFlower(96.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = BloomType.title, color = p.ink, textAlign = TextAlign.Center)
                Text(text, style = BloomType.body, color = p.muted, textAlign = TextAlign.Center)
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                rows.forEach { r ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(r.name, style = BloomType.label.copy(fontSize = 16.sp), color = p.ink, modifier = Modifier.weight(1f))
                        Text("${r.before}", style = BloomType.body, color = p.muted)
                        Text("  →  ", style = BloomType.body.copy(fontSize = 13.sp), color = p.muted)
                        Text("${r.after}", style = BloomType.cardTitle.copy(fontSize = 26.sp), color = p.strong)
                    }
                }
            }
        }
        actions()
    }
}

// ---------------------------------------------------------------- small parts

@Composable
private fun GrowTopBar(title: String, right: String, onEnd: () -> Unit) {
    val p = LocalPalette.current
    val endLabel = stringResource(R.string.end_session)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(p.card).clickable(role = Role.Button, onClick = onEnd)
                .semantics { contentDescription = endLabel },
            contentAlignment = Alignment.Center,
        ) { Glyph(GlyphKind.Close, p.ink, 20.dp) }
        Text(title, style = BloomType.label, color = p.ink, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        Text(right, style = BloomType.label, color = p.muted, modifier = Modifier.padding(end = 4.dp))
    }
}

@Composable
private fun GrowBackButton(onBack: () -> Unit) {
    val p = LocalPalette.current
    val label = stringResource(R.string.back)
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(p.card).clickable(role = Role.Button, onClick = onBack)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Glyph(GlyphKind.Back, p.ink, 20.dp) }
}

/** One bar per set: done ones strong, the current one lighter. */
@Composable
private fun SetBars(done: Int, count: Int) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(count) { i ->
            val color = when {
                i < done -> p.strong
                i == done -> p.t3
                else -> p.line
            }
            Box(Modifier.weight(1f).height(6.dp).background(color, RoundedCornerShape(3.dp)))
        }
    }
}

/** A number with subtle − and + (Q92: no frame, muted colour). */
@Composable
private fun GrowStepper(value: Int, onChange: (Int) -> Unit, step: Int, label: String, big: Boolean) {
    val p = LocalPalette.current
    val less = stringResource(R.string.grow_less, label)
    val more = stringResource(R.string.grow_more, label)
    val button = if (big) 48.dp else 40.dp
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (big) 20.dp else 6.dp)) {
        Box(
            Modifier.size(button).clip(CircleShape).clickable(role = Role.Button, enabled = value > 0) { onChange((value - step).coerceAtLeast(0)) }
                .semantics { contentDescription = less },
            contentAlignment = Alignment.Center,
        ) { Glyph(GlyphKind.Minus, p.muted, if (big) 24.dp else 20.dp) }
        Text(
            "$value",
            style = if (big) BloomType.bigNumber.copy(fontSize = 72.sp) else BloomType.cardTitle.copy(fontSize = 28.sp),
            color = p.strong, textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = if (big) 110.dp else 56.dp),
        )
        Box(
            Modifier.size(button).clip(CircleShape).clickable(role = Role.Button) { onChange(value + step) }
                .semantics { contentDescription = more },
            contentAlignment = Alignment.Center,
        ) { Glyph(GlyphKind.Plus, p.muted, if (big) 24.dp else 20.dp) }
    }
}

private fun groupName(g: Group) = when (g) {
    Group.Legs -> R.string.grow_legs
    Group.Core -> R.string.grow_core
    Group.Arms -> R.string.grow_arms
}

private fun feelingName(f: Feeling) = when (f) {
    Feeling.Easy -> R.string.grow_easy
    Feeling.Right -> R.string.grow_just_right
    Feeling.Tough -> R.string.grow_tough
}

private const val DEFAULT_REPS = 10
private const val DEFAULT_SECONDS = 30
private const val MAX_ENTRY = 999
