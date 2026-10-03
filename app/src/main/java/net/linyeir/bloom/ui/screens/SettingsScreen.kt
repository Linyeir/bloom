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
import androidx.compose.runtime.remember
import androidx.compose.material3.TextButton
import net.linyeir.bloom.settings.Backup
import net.linyeir.bloom.settings.Restored
import java.time.LocalDate
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.linyeir.bloom.grow.GrowNext
import net.linyeir.bloom.grow.Group as GrowGroup
import net.linyeir.bloom.AppContainer
import net.linyeir.bloom.R
import net.linyeir.bloom.content.Program
import net.linyeir.bloom.settings.Settings
import net.linyeir.bloom.ui.theme.BloomType
import net.linyeir.bloom.ui.theme.LocalPalette

/** Settings: groups without boxes, only spacing and thin lines (Q29). */
@Composable
fun SettingsScreen(
    c: AppContainer,
    s: Settings,
    programs: List<Program>,
    onBack: () -> Unit,
    /** Opens Grow's "Pick your three", for new exercises in the middle of a cycle. */
    onGrowPick: () -> Unit = {},
) {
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
            // Reminder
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

            // During a session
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

            // Sound
            Group { SoundControls(s, c) }
            Line()

            // Look
            Group {
                Text(stringResource(R.string.colours), style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.ink)
                PaletteChoices(s.palette) { id -> c.settings.update { it.copy(palette = id) } }
                SwitchRow(stringResource(R.string.week_dots), s.showDots, { on -> c.settings.update { it.copy(showDots = on) } })
            }

            // Settle: the whole sequence at a glance. Switches only for heartbeat and forehead (Q95, Q98),
            // all other formulas are a fixed part of the basic course.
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
                                // The duration on the left and quiet, the name carries the row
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

            // Switch steps on and off per section (Wake only, Move stays the fixed classic)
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

            Line()
            Group { GrowSettings(c, onGrowPick) }
            Line()
            Group { BackupSettings(c) }
            Line()
            Group { AboutBloom() }
        }
    }
}

/** Grow: where the cycle stands, and new exercises in the middle of it. */
@Composable
private fun GrowSettings(c: AppContainer, onGrowPick: () -> Unit) {
    val p = LocalPalette.current
    val saved by c.grow.saved.collectAsStateWithLifecycle()
    val state = saved?.state
    val planner = c.grow.planner
    Text(stringResource(R.string.settings_grow), style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.ink)
    if (state == null) {
        Text(stringResource(R.string.grow_settings_none), style = BloomType.body, color = p.muted)
    } else {
        val where = when (val next = planner.next(state)) {
            is GrowNext.Session -> stringResource(R.string.grow_week_day, next.week, next.day)
            is GrowNext.CheckIn -> stringResource(R.string.grow_check_in)
            GrowNext.Finished -> stringResource(R.string.grow_card_finished_title)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(where, style = BloomType.body, color = p.ink)
            Text(
                GrowGroup.entries.joinToString(" · ") { planner.exercise(state, it).title },
                style = BloomType.body.copy(fontSize = BloomType.body.fontSize * 0.88f), color = p.muted,
            )
        }
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        ArrowTextButton(stringResource(if (state == null) R.string.grow_settings_start else R.string.grow_settings_pick), onGrowPick)
    }
    if (state != null) {
        Text(stringResource(R.string.grow_settings_pick_hint), style = BloomType.body.copy(fontSize = BloomType.body.fontSize * 0.88f), color = p.muted)
    }
}

/**
 * Everything Bloom keeps in one file (settings, done days, the Grow cycle), for a new phone or a fresh
 * install. Restoring asks first, because it replaces what is on the phone.
 */
@Composable
private fun BackupSettings(c: AppContainer) {
    val p = LocalPalette.current
    val context = LocalContext.current
    var message by rememberSaveable { mutableStateOf<Int?>(null) }
    var pending by remember { mutableStateOf<Restored?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = Backup.encode(c.settings.current, c.grow.current, LocalDate.now())
        val ok = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } ?: error("no stream")
        }.isSuccess
        message = if (ok) R.string.backup_saved else R.string.backup_save_failed
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching { context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() } }.getOrNull()
        val restored = text?.let { Backup.decode(it) }
        pending = restored
        message = if (restored == null) R.string.backup_not_bloom else null
    }
    val small = BloomType.body.copy(fontSize = BloomType.body.fontSize * 0.88f)
    Text(stringResource(R.string.backup_title), style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.ink)
    Text(stringResource(R.string.backup_text), style = small, color = p.muted)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        ArrowTextButton(stringResource(R.string.backup_save), { save.launch(Backup.fileName(LocalDate.now())) })
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        ArrowTextButton(stringResource(R.string.backup_restore), { open.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) })
    }
    pending?.let { restored ->
        Text(stringResource(R.string.backup_confirm, restored.exported), style = BloomType.body, color = p.ink)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { pending = null }, modifier = Modifier.height(48.dp)) {
                Text(stringResource(R.string.backup_keep), style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.muted)
            }
            ArrowTextButton(stringResource(R.string.backup_replace), {
                c.settings.update { restored.settings }
                c.grow.save(restored.grow)
                pending = null
                message = R.string.backup_restored
            })
        }
    }
    message?.let { Text(stringResource(it), style = small, color = p.strong) }
}

/** Licences and credits (GPL-3.0, OFL fonts, where the voices and routines come from). */
@Composable
private fun AboutBloom() {
    val p = LocalPalette.current
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }
    val small = BloomType.body.copy(fontSize = BloomType.body.fontSize * 0.88f)
    Text(stringResource(R.string.about_title), style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.ink)
    Text(stringResource(R.string.about_version, version), style = small, color = p.ink)
    Text(stringResource(R.string.about_fonts), style = small, color = p.muted)
    Text(stringResource(R.string.about_voices), style = small, color = p.muted)
    Text(stringResource(R.string.about_routines), style = small, color = p.muted)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        ArrowTextButton(stringResource(R.string.about_source_code), { uri.openUri(SOURCE_URL) })
    }
}

private const val SOURCE_URL = "https://forge.linyeir.net/lukasdohn/Bloom"

/** Settle formulas that can be left out: heartbeat (Q95) and forehead, for example with migraine (Q98). */
private val SETTLE_OPTIONAL = setOf("heart", "forehead")

@Composable
private fun Group(content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) { content() }
}

@Composable
private fun Line() {
    HorizontalDivider(color = LocalPalette.current.line, thickness = 1.dp)
}

/** Hold length of the stretches (Q46), subtle − / + as in Grow. */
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
