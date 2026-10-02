package net.linyeir.bloom.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import net.linyeir.bloom.AppContainer
import net.linyeir.bloom.R
import net.linyeir.bloom.content.Program
import net.linyeir.bloom.settings.Settings
import net.linyeir.bloom.ui.theme.BloomType
import net.linyeir.bloom.ui.theme.LocalPalette

/** Einstellungen: Gruppen ohne Kästen, nur Abstand und feine Linien (Q29). */
@Composable
fun SettingsScreen(c: AppContainer, s: Settings, programs: List<Program>, onBack: () -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    var waitingForQuiet by rememberSaveable { mutableStateOf(false) }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        c.settings.update { it.copy(reminderOn = granted) }
    }
    LifecycleResumeEffect(waitingForQuiet) {
        if (waitingForQuiet) {
            waitingForQuiet = false
            c.settings.update { it.copy(quietMode = c.session.environment.hasQuietAccess) }
        }
        onPauseOrDispose { }
    }
    DisposableEffect(Unit) { onDispose { c.soundCheck.finish() } }

    Column(Modifier.fillMaxSize().background(p.bg).systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            val back = stringResource(R.string.back)
            IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = back }) {
                Glyph(GlyphKind.Back, p.ink, 22.dp)
            }
            Text(stringResource(R.string.settings), style = BloomType.title.copy(fontSize = BloomType.title.fontSize * 0.93f), color = p.ink)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // Erinnerung
            Group {
                SwitchRow(stringResource(R.string.morning_reminder), s.reminderOn, { on ->
                    val needsAsk = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    if (on && needsAsk) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else c.settings.update { it.copy(reminderOn = on) }
                })
                if (s.reminderOn) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.time), style = BloomType.body, color = p.ink)
                        TimeField(s.reminderMinutes, { m -> c.settings.update { it.copy(reminderMinutes = m) } })
                    }
                    DayPicker(s.reminderDays, { days -> c.settings.update { it.copy(reminderDays = days) } })
                }
            }
            Line()

            // Während der Session
            Group {
                SwitchRow(stringResource(R.string.quiet_mode), s.quietMode && c.session.environment.hasQuietAccess, { on ->
                    if (on && !c.session.environment.hasQuietAccess) {
                        waitingForQuiet = true
                        context.startActivity(Intent(AndroidSettings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                    } else {
                        c.settings.update { it.copy(quietMode = on) }
                    }
                })
                if (!c.session.environment.hasQuietAccess) {
                    Text(stringResource(R.string.quiet_needs_access), style = BloomType.body.copy(fontSize = BloomType.body.fontSize * 0.88f), color = p.muted)
                }
                SwitchRow(stringResource(R.string.keep_screen_on), s.keepScreenOn, { on -> c.settings.update { it.copy(keepScreenOn = on) } })
                SwitchRow(stringResource(R.string.vibrate_with_gong), s.vibration, { on -> c.settings.update { it.copy(vibration = on) } })
                HoldStepper(s.holdSeconds) { sec -> c.settings.update { it.copy(holdSeconds = sec) } }
            }
            Line()

            // Klang
            Group { SoundControls(s, c) }
            Line()

            // Aussehen
            Group {
                Text(stringResource(R.string.colours), style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.ink)
                PaletteChoices(s.palette) { id -> c.settings.update { it.copy(palette = id) } }
                SwitchRow(stringResource(R.string.week_dots), s.showDots, { on -> c.settings.update { it.copy(showDots = on) } })
            }

            // Settle: der ganze Ablauf auf einen Blick. Schalter nur bei Herz und Stirn (Q95, Q98),
            // alle anderen Formeln gehören fest zur Grundstufe.
            programs.firstOrNull { it.id == "autogenic" }?.let { settle ->
                Line()
                Group {
                    Text(stringResource(R.string.autogenic), style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.ink)
                    val steps = settle.sections.flatMap { it.steps }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        steps.forEach { step ->
                            val key = "autogenic/${step.id}"
                            val optional = step.id in SETTLE_OPTIONAL
                            val on = key !in s.skippedSteps
                            Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                                // Dauer links und zurückhaltend, der Name trägt die Zeile
                                Text(
                                    formatDuration(step.durationMs),
                                    style = BloomType.body.copy(fontSize = BloomType.body.fontSize * 0.88f),
                                    color = p.muted.copy(alpha = if (on) 0.55f else 0.35f),
                                    textDecoration = if (on) null else TextDecoration.LineThrough,
                                    modifier = Modifier.width(48.dp),
                                )
                                Text(step.title, style = BloomType.body, color = if (on) p.ink else p.muted, modifier = Modifier.weight(1f))
                                Box(Modifier.width(52.dp), contentAlignment = Alignment.CenterEnd) {
                                    if (optional) {
                                        BloomSwitch(on, { v ->
                                            c.settings.update { it.copy(skippedSteps = if (v) it.skippedSteps - key else it.skippedSteps + key) }
                                        }, step.title)
                                    }
                                }
                            }
                        }
                    }
                    val total = steps.filter { "autogenic/${it.id}" !in s.skippedSteps }.sumOf { it.durationMs }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.minutes_short, ((total + 30_000) / 60_000).toInt()),
                            style = BloomType.label, color = p.muted.copy(alpha = 0.8f), modifier = Modifier.width(48.dp),
                        )
                        Text(stringResource(R.string.together), style = BloomType.label, color = p.ink)
                    }
                }
            }

            // Schritte ein- und ausschalten, je Abschnitt (nur Morning, Move bleibt der feste Klassiker)
            programs.filter { it.id == "morning" }.forEach { program ->
                program.sections.filter { it.id !in setOf("arrive", "closing") }.forEach { section ->
                    Line()
                    Group {
                        Text(
                            stringResource(R.string.steps_in, "${program.title} · ${section.title}"),
                            style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.ink,
                        )
                        section.steps.filter { it.type != "transition" }.distinctBy { it.id }.forEach { step ->
                            val key = "${program.id}/${step.id}"
                            SwitchRow(
                                "${step.title} · ${formatDuration(step.durationMs)}",
                                key !in s.skippedSteps,
                                { on -> c.settings.update { it.copy(skippedSteps = if (on) it.skippedSteps - key else it.skippedSteps + key) } },
                                bold = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Formeln, die man bei Settle weglassen kann: Herz (Q95) und Stirn, z. B. bei Migräne (Q98). */
private val SETTLE_OPTIONAL = setOf("heart", "forehead")

@Composable
private fun Group(content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) { content() }
}

@Composable
private fun Line() {
    HorizontalDivider(color = LocalPalette.current.line, thickness = 1.dp)
}

/** Haltedauer der Dehnungen (Q46), dezentes − / + wie bei Grow. */
@Composable
private fun HoldStepper(seconds: Int, onChange: (Int) -> Unit) {
    val p = LocalPalette.current
    val range = Settings.HOLD_RANGE
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.hold_stretches), style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.ink, modifier = Modifier.weight(1f))
        val less = stringResource(R.string.less)
        val more = stringResource(R.string.more)
        IconButton(
            onClick = { onChange((seconds - 5).coerceIn(range)) },
            enabled = seconds > range.first,
            modifier = Modifier.semantics { contentDescription = less },
        ) { Glyph(GlyphKind.Minus, p.muted, 20.dp) }
        Text(
            stringResource(R.string.seconds_short, seconds),
            style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.ink,
            textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 48.dp),
        )
        IconButton(
            onClick = { onChange((seconds + 5).coerceIn(range)) },
            enabled = seconds < range.last,
            modifier = Modifier.semantics { contentDescription = more },
        ) { Glyph(GlyphKind.Plus, p.muted, 20.dp) }
    }
}

private fun formatDuration(ms: Long): String {
    val s = (ms / 1000).toInt()
    return if (s >= 60) "%d:%02d".format(s / 60, s % 60) else "$s s"
}
