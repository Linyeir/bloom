package net.linyeir.bloom.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.linyeir.bloom.R
import net.linyeir.bloom.content.Program
import net.linyeir.bloom.content.Variant
import net.linyeir.bloom.engine.PlanBuilder
import net.linyeir.bloom.engine.PlanOptions
import net.linyeir.bloom.grow.GrowPlanBuilder
import net.linyeir.bloom.settings.Dot
import net.linyeir.bloom.settings.DotState
import net.linyeir.bloom.settings.Settings
import net.linyeir.bloom.settings.WeekDots
import net.linyeir.bloom.settings.WeekView
import net.linyeir.bloom.ui.Phrases
import net.linyeir.bloom.ui.scene.Scene
import net.linyeir.bloom.ui.theme.BloomPalette
import net.linyeir.bloom.ui.theme.BloomType
import net.linyeir.bloom.ui.theme.LocalPalette
import net.linyeir.bloom.ui.theme.Sky
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlin.random.Random

const val WAKE = "morning"
const val MOVE = "move"
const val SETTLE = "autogenic"

/** The light a program happens in. */
fun BloomPalette.skyFor(programId: String): Sky = when (programId) {
    WAKE -> dawn
    SETTLE -> dusk
    else -> day
}

private enum class Choosing { Nothing, Program, Length }

/**
 * An invitation in one sentence. The practice and its length are words in it that can be tapped, the sun is
 * "Begin" and its reflection "Maybe later", both the same size.
 */
@Composable
fun StartScreen(
    programs: List<Program>,
    settings: Settings,
    onSettings: () -> Unit,
    onBegin: (programId: String, variantId: String) -> Unit,
    onLater: () -> Unit,
    /** What Grow says instead of a length (week and day, or the first pick). */
    growCard: GrowCard? = null,
    onBeginGrow: () -> Unit = {},
    /** The program the start screen comes back to, for example after Grow's setup. */
    initialProgramId: String? = null,
    onProgramChange: (String) -> Unit = {},
    now: LocalDateTime = remember { LocalDateTime.now() },
) {
    var programId by rememberSaveable { mutableStateOf(initialProgramId ?: programs.first().id) }
    val program = programs.firstOrNull { it.id == programId } ?: programs.first()
    val isGrow = program.id == GrowPlanBuilder.PROGRAM_ID
    var variantId by rememberSaveable(programId) { mutableStateOf(program.variants.firstOrNull()?.id ?: "") }
    var choosing by rememberSaveable { mutableStateOf(Choosing.Nothing) }

    // The length follows the hold length and the steps switched off
    @Composable
    fun minutes(v: Variant) = remember(program.id, v.id, settings.holdSeconds, settings.skippedSteps) {
        val plan = PlanBuilder.build(program, v.id, Random(0), PlanOptions(settings.holdSeconds, settings.skippedSteps))
        ((plan.totalMs + 30_000) / 60_000).toInt()
    }

    when (choosing) {
        Choosing.Program -> ChoiceScreen(
            lead = stringResource(R.string.choose_program),
            options = programs.map { Option(it.id, menuName(it), it.subtitle) },
            selected = program.id,
            onClose = { choosing = Choosing.Nothing },
        ) {
            programId = it
            onProgramChange(it)
            choosing = Choosing.Nothing
        }
        Choosing.Length -> ChoiceScreen(
            lead = stringResource(R.string.choose_length),
            options = program.variants.map { Option(it.id, stringResource(R.string.about_minutes, minutes(it)), variantNote(it.id)) },
            selected = variantId,
            onClose = { choosing = Choosing.Nothing },
        ) {
            variantId = it
            choosing = Choosing.Nothing
        }
        Choosing.Nothing -> {
            val variant = program.variants.firstOrNull { it.id == variantId } ?: program.variants.firstOrNull()
            val hello = stringResource(if (now.hour in 4..11) R.string.hello_morning else R.string.hello_you)
            val sentence = when {
                isGrow -> growCard?.let { stringResource(it.sentence, hello, *it.args.toTypedArray()) } ?: stringResource(R.string.start_grow, hello)
                program.id == SETTLE -> stringResource(R.string.start_settle, variant?.let { minutes(it) } ?: 0)
                program.id == MOVE -> stringResource(R.string.start_move, hello, variant?.let { minutes(it) } ?: 0)
                else -> stringResource(R.string.start_wake, hello, variant?.let { minutes(it) } ?: 0)
            }
            val note = when {
                isGrow -> growCard?.note
                program.id == SETTLE -> stringResource(R.string.start_settle_note)
                else -> null
            }
            Invitation(
                sky = LocalPalette.current.skyFor(program.id),
                sentence = sentence,
                taps = listOf({ choosing = Choosing.Program }, { if (program.variants.size > 1) choosing = Choosing.Length }),
                note = note,
                settings = settings,
                now = now,
                onSettings = onSettings,
                onBegin = { if (isGrow) onBeginGrow() else onBegin(program.id, variantId) },
                onLater = onLater,
            )
        }
    }
}

@Composable
private fun Invitation(
    sky: Sky,
    sentence: String,
    taps: List<() -> Unit>,
    note: String?,
    settings: Settings,
    now: LocalDateTime,
    onSettings: () -> Unit,
    onBegin: () -> Unit,
    onLater: () -> Unit,
) {
    val p = LocalPalette.current
    Scene(
        sky, 480f,
        art = { rings(480f, listOf(400f, 310f, 226f, 158f)); petals(480f, 6f); sun(480f, 90f) },
        surface = { reflection(90f, 6f) },
        above = { size ->
            Column(Modifier.fillMaxSize().padding(bottom = size.unit * 172)) {
                Box(Modifier.fillMaxWidth().padding(end = 14.dp)) {
                    RoundButton(GlyphKind.Sliders, stringResource(R.string.settings), onSettings, sky.ink, Modifier.align(Alignment.CenterEnd))
                }
                Sentence(sentence, sky.ink, Modifier.padding(start = 24.dp, end = 20.dp, top = 6.dp).weight(1f, fill = false), taps)
            }
            HalfSun(stringResource(R.string.begin), size.unit.value, p.ink, upper = true, onClick = onBegin)
        },
    ) { size ->
        HalfSun(stringResource(R.string.maybe_later), size.unit.value, p.ink, upper = false, onClick = onLater)
        Column(
            Modifier.fillMaxSize().padding(top = size.unit * 104, bottom = 24.dp).padding(horizontal = 24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.Bottom),
        ) {
            note?.let { Text(it, style = BloomType.body, color = p.onWater) }
            Week(settings, now)
        }
    }
}

/** The sun above the horizon and its reflection below it, each a button of the same size. */
@Composable
private fun BoxScope.HalfSun(text: String, unit: Float, color: Color, upper: Boolean, onClick: () -> Unit) {
    val r = (90 * unit).dp
    val shape = if (upper) RoundedCornerShape(topStart = r, topEnd = r) else RoundedCornerShape(bottomStart = r, bottomEnd = r)
    Box(
        Modifier
            .align(if (upper) Alignment.BottomCenter else Alignment.TopCenter)
            .size(width = r * 2, height = r)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(top = if (upper) r * 0.24f else 0.dp, bottom = if (upper) 0.dp else r * 0.24f, start = 12.dp, end = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Sentence(text, color, style = BloomType.button.copy(fontSize = 26.sp), min = 14.sp, align = TextAlign.Center) }
}

/** The week, the way it was chosen. Only days with a session are ever mentioned. */
@Composable
private fun Week(settings: Settings, now: LocalDateTime) {
    val p = LocalPalette.current
    val today = now.toLocalDate()
    val week = WeekDots.week(today, settings.doneDays)
    val freshLines = stringArrayResource(R.array.fresh_start)
    val freshLine = remember(today) { freshLines.random() }
    if (WeekDots.isFreshStart(today, settings.doneDays)) {
        Text(freshLine, style = BloomType.body.copy(fontSize = 20.sp), color = p.onWater)
    } else if (settings.weekView == WeekView.Sentence) {
        weekSentence(week, now)?.let { Text(it, style = BloomType.body.copy(fontSize = 20.sp), color = p.onWater) }
    }
    if (settings.weekView == WeekView.Lights) WeekLights(week)
}

@Composable
private fun weekSentence(week: List<Dot>, now: LocalDateTime): String? {
    val done = week.filter { it.state == DotState.Done }
    val today = now.toLocalDate()
    return when {
        done.isEmpty() -> null
        done.all { it.day == today } -> stringResource(R.string.week_only_today)
        else -> stringResource(R.string.week_sentence, Phrases.doneDays(week, today, stringResource(R.string.today)))
    }
}

/** Monday to Sunday as glints on the water: a strip of light for each done day, today in bold. */
@Composable
fun WeekLights(week: List<Dot>, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val done = week.filter { it.state == DotState.Done }.map { it.day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH) }
    val spoken = if (done.isEmpty()) stringResource(R.string.this_week) else stringResource(R.string.week_sentence, Phrases.list(done))
    Row(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }, horizontalArrangement = Arrangement.SpaceBetween) {
        week.forEach { dot ->
            Column(Modifier.width(36.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(30.dp, 6.dp).background(if (dot.state == DotState.Done) p.light else Color.Transparent, CircleShape))
                Text(
                    dot.day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH), style = BloomType.small,
                    fontWeight = if (dot.state == DotState.Today) FontWeight.Bold else FontWeight.Medium,
                    color = if (dot.state == DotState.Open) p.soft else p.onWater,
                )
            }
        }
    }
}

// ---------------------------------------------------------------- choosing

private class Option(val id: String, val title: String, val note: String?)

/** "Today, let's …" and "We could take …": the rest of the sentence is a list on the water. */
@Composable
private fun ChoiceScreen(lead: String, options: List<Option>, selected: String, onClose: () -> Unit, onPick: (String) -> Unit) {
    val p = LocalPalette.current
    BackHandler(onBack = onClose)
    Scene(
        p.dawn, 252f,
        art = { rings(252f, listOf(400f, 310f, 226f, 158f)); petals(252f, 3.4f); sun(252f, 46f) },
        surface = { glints(p.light, 100f, 66f) },
        above = {
            Column {
                SceneTopBar(p.dawn.ink, label = stringResource(R.string.back), onClick = onClose)
                Sentence(lead, p.dawn.ink, Modifier.padding(horizontal = 24.dp, vertical = 6.dp))
            }
        },
    ) {
        OnWater {
            Column(
                Modifier.fillMaxSize().padding(top = 48.dp).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) { options.forEach { o -> ChoiceRow(o.title, o.note, o.id == selected, { onPick(o.id) }, style = BloomType.choice.copy(fontSize = 32.sp)) } }
        }
    }
}

@Composable
private fun menuName(program: Program): String = when (program.id) {
    WAKE -> stringResource(R.string.menu_wake)
    MOVE -> stringResource(R.string.menu_move)
    SETTLE -> stringResource(R.string.menu_settle)
    GrowPlanBuilder.PROGRAM_ID -> stringResource(R.string.menu_grow)
    else -> program.title
}

@Composable
private fun variantNote(id: String): String? = when (id) {
    "standard" -> stringResource(R.string.length_standard)
    "long" -> stringResource(R.string.length_long)
    else -> null
}

// ---------------------------------------------------------------- maybe later

/** A kind goodbye. The sun goes back below the horizon and nothing is asked. A tap comes back to the start. */
@Composable
fun LaterScreen(onBack: () -> Unit) {
    val p = LocalPalette.current
    val label = stringResource(R.string.tap_to_come_back)
    Scene(
        p.dawn, 520f,
        Modifier.clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = label, onClick = onBack),
        art = { rings(530f, listOf(430f, 340f, 250f, 170f)); sun(530f, 74f) },
        surface = { glints(p.light, 110f, 76f, 44f) },
        above = { Sentence(stringResource(R.string.later), p.dawn.ink, Modifier.padding(horizontal = 24.dp).padding(top = 54.dp)) },
    ) {
        Text(label, style = BloomType.small, color = p.soft, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(24.dp))
    }
}
