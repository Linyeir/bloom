package net.linyeir.bloom

import android.app.NotificationManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.linyeir.bloom.grow.Group
import net.linyeir.bloom.grow.GrowNext
import net.linyeir.bloom.grow.GrowPlanBuilder
import net.linyeir.bloom.grow.GrowPlanner
import net.linyeir.bloom.grow.GrowSaved
import net.linyeir.bloom.grow.GrowStepKind
import net.linyeir.bloom.session.SessionUi
import net.linyeir.bloom.ui.screens.GrowCard
import net.linyeir.bloom.ui.screens.GrowCheckInScreen
import net.linyeir.bloom.ui.screens.GrowFeedbackScreen
import net.linyeir.bloom.ui.screens.GrowPickScreen
import net.linyeir.bloom.ui.screens.GrowResultScreen
import net.linyeir.bloom.ui.screens.GrowRow
import net.linyeir.bloom.ui.screens.GrowSessionScreen
import net.linyeir.bloom.ui.screens.GrowStartingPointScreen
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.LaunchedEffect
import net.linyeir.bloom.reminder.ReminderReceiver
import net.linyeir.bloom.settings.Settings
import net.linyeir.bloom.ui.Phrases
import net.linyeir.bloom.ui.screens.DoneScreen
import net.linyeir.bloom.ui.screens.OnboardingScreen
import net.linyeir.bloom.ui.screens.SessionScreen
import net.linyeir.bloom.ui.screens.SettingsScreen
import net.linyeir.bloom.ui.screens.StartScreen
import net.linyeir.bloom.ui.theme.BloomTheme
import net.linyeir.bloom.ui.theme.Palettes

class MainActivity : ComponentActivity() {
    private val container get() = (application as BloomApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Every screen draws behind the bars and picks light or dark icons itself (SystemBars)
        enableEdgeToEdge(SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        setContent { BloomApp(container) }
        if (savedInstanceState == null) handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** "Begin" in the reminder starts the default program right away (Q55). */
    private fun handle(intent: Intent?) {
        if (intent?.action != ACTION_BEGIN) return
        getSystemService(NotificationManager::class.java).cancel(ReminderReceiver.NOTIFICATION_ID)
        val c = container
        if (c.session.ui.value != null || !c.settings.current.onboarded) return
        val morning = c.content.program("morning")
        c.session.start(morning.id, morning.variants.first().id)
    }

    companion object {
        const val ACTION_BEGIN = "net.linyeir.bloom.BEGIN"
    }
}

@Composable
private fun BloomApp(c: AppContainer) {
    val settings by c.settings.settings.collectAsStateWithLifecycle()
    val current = settings
    BloomTheme(Palettes.byId(current?.palette ?: "lavender")) {
        // Only the background until the settings are loaded, so onboarding never flashes up.
        if (current == null) {
            Box(Modifier.fillMaxSize().background(Palettes.Lavender.dawn.rings.first()))
        } else {
            BloomContent(c, current)
        }
    }
}

@Composable
private fun BloomContent(c: AppContainer, s: Settings) {
    val sessionUi by c.session.ui.collectAsStateWithLifecycle()
    val ui = sessionUi
    val grow = ui?.programId == GrowPlanBuilder.PROGRAM_ID
    when {
        !s.onboarded -> OnboardingScreen(c, s)
        ui == null -> Home(c, s)
        // Grow: "How did today feel?" (or the check-in result) already while the closing line plays
        grow && (ui.finished || ui.step.grow?.kind == GrowStepKind.Closing) -> GrowFinish(c, ui)
        ui.finished -> {
            val fact = remember(ui.programId) { c.funFacts.pick(ui.programId) }
            DoneScreen(funFact = fact, onHome = { c.session.stop() })
        }
        grow -> {
            BackHandler { c.session.end() }
            GrowSessionScreen(
                ui = ui,
                keepScreenOn = s.keepScreenOn,
                onTogglePause = { c.session.togglePause() },
                onNext = { c.session.next() },
                onPrevious = { c.session.previous() },
                onEnd = { c.session.end() },
                onAdjust = { c.session.adjustReps(it) },
                onSetReps = { c.session.setReps(it) },
                onSound = { c.tones.play(it) },
            )
        }
        else -> {
            BackHandler { c.session.end() }
            SessionScreen(
                ui = ui,
                keepScreenOn = s.keepScreenOn,
                onTogglePause = { c.session.togglePause() },
                onNext = { c.session.next() },
                onPrevious = { c.session.previous() },
                onEnd = { c.session.end() },
                onFinishEarly = { c.session.finishEarly() },
            )
        }
    }
}

/** Where the home screen is: the start screen, settings, or one of Grow's own screens. */
private enum class HomeScreen { Start, Settings, GrowPick, GrowStartingPoint, GrowResult }

@Composable
private fun Home(c: AppContainer, s: Settings) {
    var screen by rememberSaveable {
        val pick = c.growPickRequested
        c.growPickRequested = false
        mutableStateOf(if (pick) HomeScreen.GrowPick else HomeScreen.Start)
    }
    val programs = remember { c.content.programIds.map { c.content.program(it) } }
    // The first visits show that the underlined words can be tapped, until one of them was
    var wordHint by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (screen == HomeScreen.Start) {
            wordHint = s.wordHints < Settings.WORD_HINTS
            if (wordHint) c.settings.update { it.copy(wordHints = it.wordHints + 1) }
        }
    }
    val growSaved by c.grow.saved.collectAsStateWithLifecycle()
    val growState = growSaved?.state
    val planner = c.grow.planner
    // Picks between "Pick your three" and "Your starting point", kept as text so they survive rotation
    var pickText by rememberSaveable { mutableStateOf("") }
    val picks = decodePicks(pickText) ?: growState?.let { st -> Group.entries.associateWith { st.pick(it) } } ?: emptyMap()

    fun startGrow(state: net.linyeir.bloom.grow.GrowState) {
        val title = c.content.grow().title
        when (planner.next(state)) {
            is GrowNext.Session -> c.session.startGrow(GrowPlanBuilder.session(planner, state), title)
            is GrowNext.CheckIn -> c.session.startGrow(GrowPlanBuilder.checkIn(planner, state), title)
            GrowNext.Finished -> screen = HomeScreen.GrowResult
        }
    }

    when (screen) {
        HomeScreen.Settings -> {
            BackHandler { screen = HomeScreen.Start }
            SettingsScreen(c, s, programs, onBack = { screen = HomeScreen.Start }, onGrowPick = { screen = HomeScreen.GrowPick })
        }
        HomeScreen.GrowPick -> GrowPickScreen(
            planner = planner,
            initial = picks,
            onBack = { screen = HomeScreen.Start },
            onNext = { chosen ->
                pickText = encodePicks(chosen)
                screen = HomeScreen.GrowStartingPoint
            },
        )
        HomeScreen.GrowStartingPoint -> if (picks.size < Group.entries.size) {
            LaunchedEffect(Unit) { screen = HomeScreen.GrowPick }
        } else {
            // Exercises that stay the same keep their last maximum as the starting value
            val initial = growState?.let { st -> Group.entries.filter { st.picks[it.key] == picks[it] }.associateWith { st.max(it) } }.orEmpty()
            GrowStartingPointScreen(
                planner = planner,
                picks = picks,
                initial = initial,
                onBack = { screen = HomeScreen.GrowPick },
                onStart = { max ->
                    val fresh = planner.start(picks, max)
                    c.grow.save(fresh)
                    screen = HomeScreen.Start
                    startGrow(fresh)
                },
            )
        }
        HomeScreen.GrowResult -> {
            val st = growState
            if (st == null) {
                LaunchedEffect(Unit) { screen = HomeScreen.Start }
            } else {
                BackHandler { screen = HomeScreen.Start }
                GrowResultScreen(
                    rows = beforeAfter(planner, st, st.startMax),
                    onNewExercises = { screen = HomeScreen.GrowPick },
                    onAnotherRound = {
                        c.grow.save(planner.anotherRound(st))
                        screen = HomeScreen.Start
                    },
                )
            }
        }
        HomeScreen.Start -> StartScreen(
            programs = programs,
            settings = s,
            onSettings = { screen = HomeScreen.Settings },
            onBegin = { programId, variantId -> c.session.start(programId, variantId) },
            growCard = growCard(planner, growSaved, growState),
            onBeginGrow = {
                val st = growState
                when {
                    growSaved == null -> Unit // still loading
                    st == null -> screen = HomeScreen.GrowPick
                    else -> startGrow(st)
                }
            },
            initialProgramId = c.lastProgramId,
            onProgramChange = { c.lastProgramId = it },
            wordHint = wordHint,
            onWordTapped = {
                // Found it, so the hint is not needed any more
                wordHint = false
                if (s.wordHints < Settings.WORD_HINTS) c.settings.update { it.copy(wordHints = Settings.WORD_HINTS) }
            },
        )
    }
}

@Composable
private fun growCard(planner: GrowPlanner, saved: GrowSaved?, state: net.linyeir.bloom.grow.GrowState?): GrowCard? {
    if (saved == null) return null
    if (state == null) return GrowCard(R.string.start_grow_first, emptyList(), stringResource(R.string.grow_note_first))
    val names = Phrases.listOfTitles(Group.entries.map { planner.exercise(state, it).title })
    return when (val next = planner.next(state)) {
        is GrowNext.Session -> GrowCard(
            R.string.start_grow_session, listOf(next.week, next.day), stringResource(R.string.grow_note_minutes, names, planner.sessionMinutes()),
        )
        is GrowNext.CheckIn -> GrowCard(R.string.start_grow_check_in, emptyList(), stringResource(R.string.grow_note_minutes, names, CHECK_IN_MINUTES))
        GrowNext.Finished -> GrowCard(R.string.start_grow_finished, emptyList(), stringResource(R.string.grow_note_finished))
    }
}

/**
 * After a Grow session: "How did today feel?" and the plan moves on. After a check-in: the new numbers,
 * after the last one the six-week result. A session that was ended early leaves the plan as it is
 * and goes straight to the done screen.
 */
@Composable
private fun GrowFinish(c: AppContainer, ui: SessionUi) {
    val planner = c.grow.planner
    val outcome = remember { c.session.growOutcome() }
    val state = remember { c.grow.current }
    var phase by rememberSaveable { mutableStateOf(FinishPhase.Main) }
    var finalState by remember { mutableStateOf<net.linyeir.bloom.grow.GrowState?>(null) }
    // Continue during the closing line: let the session end now, so the day counts and everything is restored.
    fun endIfRunning() {
        if (!ui.finished) c.session.next()
    }
    val fact = remember { c.funFacts.pick(GrowPlanBuilder.PROGRAM_ID) }
    val result = finalState
    when {
        phase == FinishPhase.Result && result != null -> GrowResultScreen(
            rows = beforeAfter(planner, result, result.startMax),
            onNewExercises = {
                c.growPickRequested = true
                c.session.stop()
            },
            onAnotherRound = {
                c.grow.save(planner.anotherRound(result))
                c.session.stop()
            },
        )
        phase == FinishPhase.Done || outcome == null || !outcome.complete || state == null ->
            DoneScreen(funFact = fact, onHome = { c.session.stop() })
        !outcome.checkIn -> GrowFeedbackScreen(planner.program.feedback) { feeling ->
            endIfRunning()
            c.grow.save(planner.afterSession(state, outcome.lastSet, feeling))
            phase = FinishPhase.Done
        }
        else -> {
            val final = (planner.next(state) as? GrowNext.CheckIn)?.final == true
            GrowCheckInScreen(rows = beforeAfter(planner, state, state.max, outcome.tested)) {
                endIfRunning()
                val updated = planner.afterCheckIn(state, outcome.tested)
                c.grow.save(updated)
                finalState = updated
                phase = if (final) FinishPhase.Result else FinishPhase.Done
            }
        }
    }
}

private enum class FinishPhase { Main, Done, Result }

/** Rows "name  before → after" for the three chosen exercises. */
private fun beforeAfter(
    planner: GrowPlanner,
    state: net.linyeir.bloom.grow.GrowState,
    before: Map<String, Int>,
    after: Map<Group, Int> = Group.entries.associateWith { state.max(it) },
): List<GrowRow> = Group.entries.map { g ->
    GrowRow(planner.exercise(state, g).title, before[g.key] ?: 0, after[g] ?: state.max(g))
}

private fun encodePicks(picks: Map<Group, String>) = picks.entries.joinToString(",") { "${it.key.key}=${it.value}" }

private fun decodePicks(text: String): Map<Group, String>? {
    if (text.isEmpty()) return null
    val map = text.split(",").mapNotNull { part ->
        val (k, v) = part.split("=").takeIf { it.size == 2 } ?: return@mapNotNull null
        Group.of(k)?.let { it to v }
    }.toMap()
    return map.takeIf { it.size == Group.entries.size }
}

private const val CHECK_IN_MINUTES = 8
