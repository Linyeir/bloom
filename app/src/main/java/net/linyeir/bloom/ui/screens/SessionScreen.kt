package net.linyeir.bloom.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import net.linyeir.bloom.R
import net.linyeir.bloom.session.SessionUi
import net.linyeir.bloom.ui.theme.BloomType
import net.linyeir.bloom.ui.theme.LocalPalette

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
    val p = LocalPalette.current
    // The screen stays on during the session (Q10)
    val view = LocalView.current
    DisposableEffect(keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    if (ui.step.type == "stillness") {
        StillnessScreen(ui, onTogglePause, onNext, onFinishEarly)
        return
    }
    val rest = ui.step.type == "rest"
    Column(
        Modifier.fillMaxSize().background(if (rest) p.t1 else p.bg).systemBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val endLabel = stringResource(R.string.end_session)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onEnd, modifier = Modifier.semantics { contentDescription = endLabel }) {
                Glyph(GlyphKind.Close, p.ink, 20.dp)
            }
            Text(ui.step.sectionTitle, style = BloomType.label, color = p.ink, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            // Grow counts sets on its own screens, the warm-up shows no step counter
            if (ui.step.grow == null) Text("${ui.index + 1} / ${ui.count}", style = BloomType.label, color = p.muted, modifier = Modifier.padding(end = 8.dp))
        }
        // Overall progress
        Box(Modifier.fillMaxWidth().height(6.dp).background(p.line, RoundedCornerShape(3.dp))) {
            Box(Modifier.fillMaxWidth(ui.totalProgress).height(6.dp).background(p.strong, RoundedCornerShape(3.dp)))
        }

        // Placeholder for the figure (the jointed puppet comes later)
        Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
            BreathingCircles(220.dp)
            ui.step.pose?.let { Text(it.replace('_', ' '), style = BloomType.overline, color = p.muted) }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (rest) stringResource(R.string.breathe) else ui.step.title, style = BloomType.title, color = p.ink)
            if (ui.step.hint.isNotEmpty()) Text(if (rest) "${stringResource(R.string.up_next)}: ${ui.step.hint}" else ui.step.hint, style = BloomType.body, color = p.muted)
        }

        if (ui.step.showTimer) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    TimerRing(1f - ui.stepProgress, 92.dp)
                    Text(formatSeconds(ui.remainingMs), style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.33f), color = p.ink)
                }
                ui.nextTitle?.takeIf { !rest }?.let {
                    Column {
                        Text(stringResource(R.string.up_next).uppercase(), style = BloomType.overline, color = p.muted)
                        Text(it, style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.ink)
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))
        Controls(ui.paused, onTogglePause, onNext, onPrevious)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Controls(paused: Boolean, onTogglePause: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        RoundControl(56, p.card, onPrevious, stringResource(R.string.previous_step)) { Glyph(GlyphKind.Previous, p.ink, 24.dp) }
        RoundControl(80, p.strong, onTogglePause, stringResource(if (paused) R.string.resume else R.string.pause)) {
            Glyph(if (paused) GlyphKind.Play else GlyphKind.Pause, p.bg, 30.dp)
        }
        RoundControl(56, p.card, onNext, stringResource(R.string.next_step)) { Glyph(GlyphKind.Next, p.ink, 24.dp) }
    }
}

@Composable
private fun RoundControl(sizeDp: Int, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit, label: String, content: @Composable () -> Unit) {
    Box(
        Modifier.size(sizeDp.dp).clip(CircleShape).background(color).clickable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * Meditation (Q54): only a breathing circle, no clock, dimmed. Tapping shows the controls.
 * Settle adds the step name, a mark per formula, the formula to read along and a tint per formula.
 */
@Composable
private fun StillnessScreen(ui: SessionUi, onTogglePause: () -> Unit, onNext: () -> Unit, onFinishEarly: () -> Unit) {
    val p = LocalPalette.current
    var controls by remember { mutableStateOf(false) }
    val settle = ui.programId == "autogenic"
    val (glow, core) = if (settle) formulaTint(ui.step.id) else null to null
    Column(
        Modifier.fillMaxSize().background(p.dim).systemBarsPadding().clickable { controls = !controls },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(48.dp))
        Text(
            (if (settle) ui.step.title else stringResource(R.string.stillness)).uppercase(),
            style = BloomType.overline, color = p.muted,
        )
        if (settle && ui.marks > 1) {
            Spacer(Modifier.height(12.dp))
            FormulaMarks(ui.marks, ui.mark)
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { BreathingCircles(300.dp, glow = glow, core = core) }
        if (settle && ui.step.hint.isNotEmpty()) {
            Text(
                ui.step.hint,
                style = BloomType.title.copy(fontWeight = FontWeight.Normal, fontSize = 28.sp, lineHeight = 36.sp),
                color = p.ink.copy(alpha = 0.85f), textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp).padding(bottom = 48.dp),
            )
        }
        if (controls) {
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp), modifier = Modifier.padding(bottom = if (settle) 14.dp else 56.dp)) {
                RoundControl(56, p.card, onTogglePause, stringResource(if (ui.paused) R.string.resume else R.string.pause)) {
                    Glyph(if (ui.paused) GlyphKind.Play else GlyphKind.Pause, p.ink, 24.dp)
                }
                // Settle: skip to the next formula, as in the mockup
                if (settle) RoundControl(56, p.card, onNext, stringResource(R.string.next_formula)) { Glyph(GlyphKind.Next, p.ink, 24.dp) }
                RoundControl(56, p.card, onFinishEarly, stringResource(R.string.finish_early)) { Glyph(GlyphKind.Check, p.ink, 22.dp) }
            }
            if (settle) {
                Text(
                    stringResource(R.string.finish_early_settle), style = BloomType.body.copy(fontSize = 14.sp),
                    color = p.muted, modifier = Modifier.padding(bottom = 40.dp),
                )
            }
        } else {
            Text(stringResource(R.string.tap_for_controls), style = BloomType.body, color = p.muted.copy(alpha = 0.6f), modifier = Modifier.padding(bottom = 64.dp))
        }
    }
}

/** Small marks under the step name: done ones as dots, the current one longer, the rest faint. */
@Composable
private fun FormulaMarks(count: Int, current: Int) {
    val p = LocalPalette.current
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            Box(
                Modifier
                    .size(width = if (i == current) 16.dp else 6.dp, height = 6.dp)
                    .background(if (i <= current) p.muted.copy(alpha = 0.7f) else p.line, RoundedCornerShape(3.dp)),
            )
        }
    }
}

/**
 * Circle colours per Settle formula, as in the mockup: heaviness lilac, warmth and stomach peach,
 * breath mint, forehead cool. Glow first, core second. null keeps the palette's default.
 */
@Composable
private fun formulaTint(stepId: String): Pair<Color?, Color?> {
    val p = LocalPalette.current
    return when (stepId) {
        "warmth", "solar_plexus" -> p.a2 to p.a2
        "heart" -> p.a2 to p.t3
        "breath" -> p.a3 to p.t3
        "forehead" -> p.a3 to p.t2
        else -> null to null
    }
}

private fun formatSeconds(ms: Long): String {
    val s = ((ms + 999) / 1000).toInt()
    return "%d:%02d".format(s / 60, s % 60)
}
