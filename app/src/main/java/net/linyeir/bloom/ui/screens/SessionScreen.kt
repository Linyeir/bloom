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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
) {
    val p = LocalPalette.current
    // Bildschirm bleibt während der Session an (Q10)
    val view = LocalView.current
    DisposableEffect(keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    if (ui.step.type == "stillness") {
        StillnessScreen(ui, onTogglePause, onNext)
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
            Text("${ui.index + 1} / ${ui.count}", style = BloomType.label, color = p.muted, modifier = Modifier.padding(end = 8.dp))
        }
        // Gesamtfortschritt
        Box(Modifier.fillMaxWidth().height(6.dp).background(p.line, RoundedCornerShape(3.dp))) {
            Box(Modifier.fillMaxWidth(ui.totalProgress).height(6.dp).background(p.strong, RoundedCornerShape(3.dp)))
        }

        // Platzhalter für die Figur (Gelenk-Puppe folgt)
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
        Modifier.size(sizeDp.dp).background(color, CircleShape).clickable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Meditation (Q54): nur atmender Kreis, keine Uhr, gedimmt. Antippen blendet Steuerung ein. */
@Composable
private fun StillnessScreen(ui: SessionUi, onTogglePause: () -> Unit, onNext: () -> Unit) {
    val p = LocalPalette.current
    var controls by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(p.dim).systemBarsPadding().clickable { controls = !controls },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(48.dp))
        Text(stringResource(R.string.stillness).uppercase(), style = BloomType.overline, color = p.muted)
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { BreathingCircles(300.dp) }
        if (controls) {
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp), modifier = Modifier.padding(bottom = 56.dp)) {
                RoundControl(56, p.card, onTogglePause, stringResource(if (ui.paused) R.string.resume else R.string.pause)) {
                    Glyph(if (ui.paused) GlyphKind.Play else GlyphKind.Pause, p.ink, 24.dp)
                }
                RoundControl(56, p.card, onNext, stringResource(R.string.finish_early)) { Glyph(GlyphKind.Next, p.ink, 24.dp) }
            }
        } else {
            Text(stringResource(R.string.tap_for_controls), style = BloomType.body, color = p.muted.copy(alpha = 0.6f), modifier = Modifier.padding(bottom = 64.dp))
        }
    }
}

private fun formatSeconds(ms: Long): String {
    val s = ((ms + 999) / 1000).toInt()
    return "%d:%02d".format(s / 60, s % 60)
}
