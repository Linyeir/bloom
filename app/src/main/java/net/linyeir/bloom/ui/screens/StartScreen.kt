package net.linyeir.bloom.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.foundation.Canvas
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import net.linyeir.bloom.R
import net.linyeir.bloom.content.Program
import net.linyeir.bloom.engine.PlanBuilder
import net.linyeir.bloom.engine.PlanOptions
import net.linyeir.bloom.grow.GrowPlanBuilder
import kotlin.random.Random
import net.linyeir.bloom.settings.Dot
import net.linyeir.bloom.settings.DotState
import net.linyeir.bloom.settings.Settings
import net.linyeir.bloom.settings.WeekDots
import net.linyeir.bloom.ui.theme.BloomType
import net.linyeir.bloom.ui.theme.LocalPalette
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun StartScreen(
    programs: List<Program>,
    settings: Settings,
    onSettings: () -> Unit,
    onBegin: (programId: String, variantId: String) -> Unit,
    /** The card Grow shows instead of variants (week and day, or the first pick). */
    growCard: GrowCard? = null,
    onBeginGrow: () -> Unit = {},
    /** The program the menu starts on, for example after returning from Grow's setup. */
    initialProgramId: String? = null,
    onProgramChange: (String) -> Unit = {},
) {
    val p = LocalPalette.current
    var programId by rememberSaveable { mutableStateOf(initialProgramId ?: programs.first().id) }
    val program = programs.firstOrNull { it.id == programId } ?: programs.first()
    val isGrow = program.id == GrowPlanBuilder.PROGRAM_ID
    var variantId by rememberSaveable(programId) { mutableStateOf(program.variants.firstOrNull()?.id ?: "") }
    var menuOpen by remember { mutableStateOf(false) }
    val today = remember { LocalDate.now() }
    val freshStart = WeekDots.isFreshStart(today, settings.doneDays)
    val freshLines = stringArrayResource(R.array.fresh_start)
    val freshLine = remember(today) { freshLines.random() }

    Column(
        Modifier.fillMaxSize().background(p.bg).systemBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                // Program menu as a dropdown (Q72, Q92)
                Box(Modifier.weight(1f)) {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(p.t1)
                            .clickable(role = Role.Button) { menuOpen = true }
                            .padding(start = 18.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(program.title, style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.strong)
                        Glyph(GlyphKind.Chevron, p.strong, 18.dp)
                    }
                    // Rounded panel as in the mockup: 22 dp corners, soft shadow, rounded rows, current one tinted
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        modifier = Modifier.width(270.dp).padding(horizontal = 8.dp),
                        offset = DpOffset(0.dp, 8.dp),
                        shape = RoundedCornerShape(22.dp),
                        containerColor = p.card,
                        tonalElevation = 0.dp,
                        shadowElevation = 10.dp,
                    ) {
                        programs.forEach { prog ->
                            val on = prog.id == programId
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 1.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (on) p.t1 else Color.Transparent)
                                    .selectable(selected = on, role = Role.RadioButton) {
                                        programId = prog.id
                                        menuOpen = false
                                        onProgramChange(prog.id)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(prog.title, style = BloomType.cardTitle.copy(fontSize = 19.sp), color = p.ink)
                                Text(prog.subtitle, style = BloomType.body.copy(fontSize = 14.sp, lineHeight = 18.sp), color = p.muted)
                            }
                        }
                    }
                }
                val settingsLabel = stringResource(R.string.settings)
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(p.card)
                        .clickable(role = Role.Button, onClick = onSettings)
                        .semantics { contentDescription = settingsLabel },
                    contentAlignment = Alignment.Center,
                ) {
                    Glyph(GlyphKind.Gear, p.ink, 22.dp)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val weekday = today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                val overline = if (LocalTime.now().hour < 12) stringResource(R.string.weekday_morning, weekday) else weekday
                Text(overline.uppercase(), style = BloomType.overline, color = p.muted)
                Text(stringResource(R.string.good_morning), style = BloomType.display, color = p.ink)
            }

            if (settings.showDots) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.this_week).uppercase(), style = BloomType.overline, color = p.muted)
                    WeekDotsRow(WeekDots.week(today, settings.doneDays))
                }
            }
            if (freshStart) {
                Text(freshLine, style = BloomType.body, color = p.ink)
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.todays_practice).uppercase(), style = BloomType.overline, color = p.muted)
                if (isGrow && growCard != null) GrowCardView(growCard)
                if (!isGrow) program.variants.forEach { v ->
                    // Recompute the length with the hold length and the steps switched off
                    val minutes = remember(program.id, v.id, settings.holdSeconds, settings.skippedSteps) {
                        val plan = PlanBuilder.build(program, v.id, Random(0), PlanOptions(settings.holdSeconds, settings.skippedSteps))
                        ((plan.totalMs + 30_000) / 60_000).toInt()
                    }
                    val selected = v.id == variantId
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(if (selected) p.t2 else p.card)
                            .border(2.dp, if (selected) p.strong else p.line, RoundedCornerShape(22.dp))
                            .clickable(role = Role.RadioButton) { variantId = v.id }
                            .semantics { this.selected = selected }
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                            Text(v.title, style = BloomType.cardTitle, color = p.ink)
                            Text(stringResource(R.string.minutes_short, minutes), style = BloomType.label, color = p.ink)
                        }
                        Text(program.subtitle, style = BloomType.body.copy(fontSize = BloomType.body.fontSize * 0.88f), color = p.muted)
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            SoftButton(stringResource(R.string.begin), onClick = { if (isGrow) onBeginGrow() else onBegin(program.id, variantId) })
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** Monday to Sunday. Done: filled without a ring (Q57), today: dashed ring, otherwise a thin ring. */
@Composable
fun WeekDotsRow(dots: List<Dot>, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        dots.forEach { dot ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DotCircle(dot.state)
                Text(
                    dot.day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH),
                    style = BloomType.overline, color = p.muted,
                )
            }
        }
    }
}

@Composable
fun DotCircle(state: DotState, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    when (state) {
        DotState.Done -> Box(modifier.size(30.dp).background(p.t3, CircleShape))
        DotState.Today -> Canvas(modifier.size(30.dp)) {
            val w = 2.dp.toPx()
            drawCircle(
                p.strong, radius = size.minDimension / 2 - w / 2,
                style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
            )
        }
        DotState.Open -> Box(modifier.size(30.dp).border(2.dp, p.line, CircleShape))
    }
}
