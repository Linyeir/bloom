package net.linyeir.bloom.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.linyeir.bloom.AppContainer
import net.linyeir.bloom.R
import net.linyeir.bloom.content.Program
import net.linyeir.bloom.content.Section
import net.linyeir.bloom.grow.GrowNext
import net.linyeir.bloom.grow.Group as GrowGroup
import net.linyeir.bloom.settings.Backup
import net.linyeir.bloom.settings.Restored
import net.linyeir.bloom.settings.Settings
import net.linyeir.bloom.settings.WeekView
import net.linyeir.bloom.ui.Phrases
import net.linyeir.bloom.ui.scene.SystemBars
import net.linyeir.bloom.ui.theme.BloomType
import net.linyeir.bloom.ui.theme.LocalPalette
import java.time.LocalDate

/** Settings: groups without boxes, told apart by space and their titles only (Q29). */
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
    val scroll = rememberScrollState()
    var pickingTime by rememberSaveable { mutableStateOf(false) }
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

    if (pickingTime) {
        BackHandler { pickingTime = false }
        TimeScreen(s.reminderMinutes, onDismiss = { pickingTime = false }) { m ->
            c.settings.update { it.copy(reminderMinutes = m) }
            pickingTime = false
        }
        return
    }

    // The sky scrolls away with the header. Behind the status bar the ground is light either way.
    val atEnd by remember { derivedStateOf { scroll.value >= scroll.maxValue - 40 } }
    SystemBars(darkTop = false, darkBottom = atEnd)
    Box(Modifier.fillMaxSize().background(p.ground)) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Header(onBack)
            OnGround {
                // Reminder
                Group(stringResource(R.string.settings_hello)) {
                    SwitchRow(stringResource(R.string.morning_reminder), s.reminderOn, { on ->
                        val needsAsk = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        if (on && needsAsk) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else c.settings.update { it.copy(reminderOn = on) }
                    })
                    if (s.reminderOn) {
                        Sentence(stringResource(R.string.reminder_when, clock(s.reminderMinutes)), p.ink, taps = listOf({ pickingTime = true }), style = BloomType.row, min = 16.sp)
                        DayPicker(s.reminderDays, { days -> c.settings.update { it.copy(reminderDays = days) } })
                    }
                }

                Group(stringResource(R.string.settings_session)) {
                    val access = c.session.environment.hasQuietAccess
                    SwitchRow(stringResource(R.string.quiet_mode), s.quietMode && access, { on ->
                        if (on && !access) {
                            waitingForQuiet = true
                            context.startActivity(Intent(AndroidSettings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                        } else {
                            c.settings.update { it.copy(quietMode = on) }
                        }
                    }, note = stringResource(if (access) R.string.quiet_note else R.string.quiet_needs_access))
                    SwitchRow(stringResource(R.string.keep_screen_on), s.keepScreenOn, { on -> c.settings.update { it.copy(keepScreenOn = on) } })
                    SwitchRow(stringResource(R.string.vibrate_with_gong), s.vibration, { on -> c.settings.update { it.copy(vibration = on) } })
                    HoldStepper(s.holdSeconds) { sec -> c.settings.update { it.copy(holdSeconds = sec) } }
                }

                Group(stringResource(R.string.settings_sound)) {
                    VoiceChoices(s, c)
                    SoundControls(s, c)
                }

                Group(stringResource(R.string.settings_sky)) { PaletteChoices(s.palette) { id -> c.settings.update { it.copy(palette = id) } } }

                Group(stringResource(R.string.settings_week)) { WeekSetting(s.weekView) { v -> c.settings.update { it.copy(weekView = v) } } }

                programs.firstOrNull { it.id == WAKE }?.let { WakeSteps(it, s, c) }
                programs.firstOrNull { it.id == SETTLE }?.let { SettleSteps(it, s, c) }

                Group(stringResource(R.string.settings_grow)) { GrowSettings(c, onGrowPick) }
                Group(stringResource(R.string.backup_title)) { BackupSettings(c) }
            }
            AboutBloom()
        }
    }
}

/** A last look at the sky before the plain part begins. */
@Composable
private fun Header(onBack: () -> Unit) {
    val p = LocalPalette.current
    val sky = p.dawn
    Box(Modifier.fillMaxWidth().background(sky.rings[0]).clipToBounds()) {
        Canvas(Modifier.matchParentSize()) {
            val u = size.width / 390f
            val centre = Offset(300 * u, size.height)
            listOf(300f, 215f, 145f, 90f).forEachIndexed { i, r -> drawCircle(sky.rings[i + 1], r * u, centre) }
            listOf(0f to -16f, 15.2f to -4.9f, -15.2f to -4.9f).forEach { (x, y) ->
                drawCircle(sky.petal, 12 * 3.2f * u, centre + Offset(x * 3.2f * u, y * 3.2f * u), alpha = 0.8f)
            }
            drawCircle(sky.sun, 44 * u, centre)
        }
        Column(Modifier.statusBarsPadding().padding(bottom = 32.dp)) {
            SceneTopBar(sky.ink, kind = GlyphKind.Back, label = stringResource(R.string.back), onClick = onBack)
            Sentence(stringResource(R.string.settings_title), sky.ink, Modifier.padding(start = 24.dp, end = 24.dp, top = 28.dp))
        }
    }
}

/** "Shown in a sentence." The words open the other ways to see the week. */
@Composable
private fun WeekSetting(view: WeekView, onPick: (WeekView) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val now = stringResource(
        when (view) {
            WeekView.Sentence -> R.string.week_shown_sentence
            WeekView.Lights -> R.string.week_shown_lights
            WeekView.Hidden -> R.string.week_shown_hidden
        },
    )
    Sentence(now, LocalTones.current.text, taps = listOf({ open = !open }), style = BloomType.row, min = 16.sp)
    if (open) WeekChoices(view, onPick)
}

/** Switches for the single steps of Wake, everything after the first part folded away. */
@Composable
private fun WakeSteps(program: Program, s: Settings, c: AppContainer) {
    var all by rememberSaveable { mutableStateOf(false) }
    val sections = program.sections.filter { it.id !in setOf("arrive", "closing") }
    Group(stringResource(R.string.settings_wake)) {
        sections.take(if (all) sections.size else 1).forEach { WakeSection(program, it, titled = all, s, c) }
        if (!all && sections.size > 1) Action(Phrases.listOfTitles(sections.drop(1).map { it.title })) { all = true }
    }
}

@Composable
private fun WakeSection(program: Program, section: Section, titled: Boolean, s: Settings, c: AppContainer) {
    val t = LocalTones.current
    if (titled) Text(section.title, style = BloomType.button, color = t.text, modifier = Modifier.padding(top = 10.dp))
    section.steps.filter { it.type != "transition" }.distinctBy { it.id }.forEach { step ->
        val key = "${program.id}/${step.id}"
        SwitchRow(
            step.title, key !in s.skippedSteps,
            { on -> c.settings.update { it.copy(skippedSteps = if (on) it.skippedSteps - key else it.skippedSteps + key) } },
            note = formatDuration(step.durationMs),
        )
    }
}

/**
 * Settle: the whole sequence at a glance. Switches only for heartbeat and forehead (Q95, Q98),
 * all other formulas are a fixed part of the basic course.
 */
@Composable
private fun SettleSteps(program: Program, s: Settings, c: AppContainer) {
    val t = LocalTones.current
    val steps = program.sections.flatMap { it.steps }
    Group(stringResource(R.string.settings_settle)) {
        Column {
            steps.forEach { step ->
                val key = "${program.id}/${step.id}"
                val on = key !in s.skippedSteps
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    // The duration on the left and quiet, the name carries the row
                    Text(
                        formatDuration(step.durationMs), style = BloomType.small, color = t.soft,
                        textDecoration = if (on) null else TextDecoration.LineThrough, modifier = Modifier.widthIn(min = 58.dp),
                    )
                    Text(step.title, style = BloomType.row, color = if (on) t.text else t.soft, modifier = Modifier.weight(1f))
                    if (step.id in SETTLE_OPTIONAL) {
                        BloomSwitch(on, { v -> c.settings.update { it.copy(skippedSteps = if (v) it.skippedSteps - key else it.skippedSteps + key) } }, step.title)
                    }
                }
            }
        }
        val total = steps.filter { "${program.id}/${it.id}" !in s.skippedSteps }.sumOf { it.durationMs }
        Text(stringResource(R.string.minutes_together, ((total + 30_000) / 60_000).toInt()), style = BloomType.button, color = t.text)
    }
}

/** Grow: where the cycle stands, and new exercises in the middle of it. */
@Composable
private fun GrowSettings(c: AppContainer, onGrowPick: () -> Unit) {
    val saved by c.grow.saved.collectAsStateWithLifecycle()
    val state = saved?.state
    val planner = c.grow.planner
    val t = LocalTones.current
    val text = if (state == null) stringResource(R.string.grow_settings_none) else {
        val where = when (val next = planner.next(state)) {
            is GrowNext.Session -> stringResource(R.string.grow_week_day, next.week, next.day)
            is GrowNext.CheckIn -> stringResource(R.string.grow_check_in)
            GrowNext.Finished -> stringResource(R.string.grow_settings_finished)
        }
        stringResource(R.string.grow_settings_where, where, Phrases.list(GrowGroup.entries.map { Phrases.inSentence(planner.exercise(state, it).title) }))
    }
    Text(text, style = BloomType.row, color = t.text)
    Action(stringResource(if (state == null) R.string.grow_settings_start else R.string.grow_settings_pick), onGrowPick)
    if (state != null) Text(stringResource(R.string.grow_settings_pick_hint), style = BloomType.small, color = t.soft)
}

/**
 * Everything Bloom keeps in one file (settings, done days, the Grow cycle), for a new phone or a fresh
 * install. Restoring asks first, because it replaces what is on the phone.
 */
@Composable
private fun BackupSettings(c: AppContainer) {
    val t = LocalTones.current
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
    Text(stringResource(R.string.backup_text), style = BloomType.small, color = t.soft)
    Action(stringResource(R.string.backup_save)) { save.launch(Backup.fileName(LocalDate.now())) }
    Action(stringResource(R.string.backup_restore)) { open.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
    pending?.let { restored ->
        Text(stringResource(R.string.backup_confirm, restored.exported), style = BloomType.row, color = t.text)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextAction(stringResource(R.string.backup_keep), { pending = null }, t.text, arrow = false)
            TextAction(stringResource(R.string.backup_replace), {
                c.settings.update { restored.settings.copy(wordHints = it.wordHints) }
                c.grow.save(restored.grow)
                pending = null
                message = R.string.backup_restored
            }, t.accent)
        }
    }
    message?.let { Text(stringResource(it), style = BloomType.small, fontWeight = FontWeight.Bold, color = t.accent) }
}

/** Licences and credits (GPL-3.0, the OFL font, where the voices and routines come from), on the water at the very end. */
@Composable
private fun AboutBloom() {
    val p = LocalPalette.current
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }
    Column(
        Modifier.fillMaxWidth().padding(top = 24.dp).background(p.water).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(Modifier.size(150.dp, 5.dp).background(p.light.copy(alpha = 0.75f), CircleShape))
            Box(Modifier.size(100.dp, 5.dp).background(p.light.copy(alpha = 0.5f), CircleShape))
        }
        Text(stringResource(R.string.about_title), style = BloomType.section, color = p.onWater, modifier = Modifier.semantics { heading() })
        listOf(
            stringResource(R.string.about_version, version), stringResource(R.string.about_fonts),
            stringResource(R.string.about_voices), stringResource(R.string.about_routines),
        ).forEach { Text(it, style = BloomType.small, color = p.soft) }
        TextAction(stringResource(R.string.about_source_code), { uri.openUri(SOURCE_URL) }, p.light)
    }
}

private const val SOURCE_URL = "https://github.com/Linyeir/bloom"

/** Settle formulas that can be left out: heartbeat (Q95) and forehead, for example with migraine (Q98). */
private val SETTLE_OPTIONAL = setOf("heart", "forehead")

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = BloomType.section, color = LocalTones.current.text, modifier = Modifier.semantics { heading() })
        content()
    }
}

@Composable
private fun Action(text: String, onClick: () -> Unit) = TextAction(text, onClick, LocalTones.current.accent)

/** Hold length of the stretches (Q46), subtle − / + as in Grow. */
@Composable
private fun HoldStepper(seconds: Int, onChange: (Int) -> Unit) {
    val t = LocalTones.current
    val range = Settings.HOLD_RANGE
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.hold_stretches), style = BloomType.row, color = t.text, modifier = Modifier.weight(1f))
        RoundButton(GlyphKind.Minus, stringResource(R.string.less), { onChange((seconds - 5).coerceIn(range)) }, t.text, enabled = seconds > range.first)
        Text(stringResource(R.string.seconds_short, seconds), style = BloomType.button, color = t.text, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 48.dp))
        RoundButton(GlyphKind.Plus, stringResource(R.string.more), { onChange((seconds + 5).coerceIn(range)) }, t.text, enabled = seconds < range.last)
    }
}

private fun formatDuration(ms: Long): String {
    val s = (ms / 1000).toInt()
    return if (s >= 60) "%d:%02d".format(s / 60, s % 60) else "$s s"
}
