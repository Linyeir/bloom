package net.linyeir.bloom.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import net.linyeir.bloom.AppContainer
import net.linyeir.bloom.R
import net.linyeir.bloom.settings.Settings
import net.linyeir.bloom.settings.WeekView
import net.linyeir.bloom.ui.scene.Scene
import net.linyeir.bloom.ui.theme.BloomPalette
import net.linyeir.bloom.ui.theme.BloomType
import net.linyeir.bloom.ui.theme.LocalPalette
import net.linyeir.bloom.ui.theme.Palettes
import net.linyeir.bloom.ui.theme.Sky

private const val STEPS = 7

/** Height of the sun in each step, in the units of the frame. */
private val SunHeights = listOf(320f, 292f, 264f, 236f, 212f, 190f, 170f)

/**
 * Onboarding in seven steps (Q39, Q57, Q100). The sun rises with every step and is a whole flower at the
 * end. Everything can be changed later in the settings. [startAt] is for previews and tests.
 */
@Composable
fun OnboardingScreen(c: AppContainer, s: Settings, startAt: Int = 1) {
    val p = LocalPalette.current
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(startAt) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    var waitingForQuiet by rememberSaveable { mutableStateOf(false) }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        c.settings.update { it.copy(reminderOn = granted) }
        step = 5
    }

    // Back from the Android settings for Do Not Disturb
    LifecycleResumeEffect(waitingForQuiet) {
        if (waitingForQuiet) {
            waitingForQuiet = false
            val granted = c.session.environment.hasQuietAccess
            c.settings.update { it.copy(quietMode = granted) }
            if (granted) step = 6
        }
        onPauseOrDispose { }
    }

    DisposableEffect(Unit) { onDispose { c.soundCheck.finish() } }
    BackHandler(enabled = step > 1) { step-- }

    val quietGranted = c.session.environment.hasQuietAccess
    val primary = when (step) {
        1 -> stringResource(R.string.onb_lets_go)
        4 -> stringResource(R.string.onb_allow)
        5 -> stringResource(if (quietGranted) R.string.onb_next else R.string.onb_open_settings)
        7 -> stringResource(R.string.onb_done)
        else -> stringResource(R.string.onb_next)
    }

    fun onPrimary() {
        when (step) {
            4 -> {
                val needsAsk = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                if (needsAsk) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    c.settings.update { it.copy(reminderOn = true) }
                    step = 5
                }
            }
            5 -> if (quietGranted) {
                c.settings.update { it.copy(quietMode = true) }
                step = 6
            } else {
                waitingForQuiet = true
                context.startActivity(Intent(AndroidSettings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            }
            7 -> {
                c.soundCheck.finish()
                c.settings.update { it.copy(onboarded = true) }
            }
            else -> step++
        }
    }

    fun onSkip() {
        when (step) {
            4 -> c.settings.update { it.copy(reminderOn = false) }
            5 -> c.settings.update { it.copy(quietMode = false) }
        }
        step++
    }

    if (pickingTime) {
        BackHandler { pickingTime = false }
        TimeScreen(s.reminderMinutes, onDismiss = { pickingTime = false }) { m ->
            c.settings.update { it.copy(reminderMinutes = m) }
            pickingTime = false
        }
        return
    }

    val stepLabel = stringResource(R.string.onb_step, step, STEPS)
    val at by animateFloatAsState(SunHeights[step - 1], tween(900), label = "sun")
    val progress by animateFloatAsState((step - 1) / (STEPS - 1f), tween(900), label = "light")
    val sky = morningSky(p, progress)
    Scene(
        sky, if (step == STEPS) 292f else 320f,
        art = {
            rings(at, listOf(400f, 310f, 226f, 150f))
            if (step == 1) petals(at, 4.6f, alpha = 0.8f)
            if (step == STEPS) petals(at, 4.2f, alpha = 0.8f)
            sun(at, when (step) { 1 -> 62f; STEPS -> 44f; else -> 58f })
        },
        surface = { glints(p.light, 124f, 84f, 48f) },
        above = {
            Box(Modifier.fillMaxWidth().padding(end = 24.dp)) {
                if (step > 1) RoundButton(GlyphKind.Back, stringResource(R.string.back), { step-- }, sky.ink, Modifier.padding(start = 12.dp))
                if (step < STEPS) TextAction(stringResource(R.string.skip), ::onSkip, sky.ink, Modifier.align(Alignment.CenterEnd), arrow = false)
            }
        },
    ) {
        OnWater {
            Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 60.dp, bottom = 20.dp)) {
                // A new scroll position for every step
                val scroll = key(step) { rememberScrollState() }
                Column(
                    Modifier.weight(1f).verticalScroll(scroll).semantics { paneTitle = stepLabel },
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    val lead = when (step) {
                        1 -> stringResource(R.string.onb_welcome_title)
                        2 -> stringResource(R.string.onb_palette_title)
                        3 -> stringResource(R.string.onb_week_title)
                        4 -> stringResource(R.string.onb_hello_title, clock(s.reminderMinutes))
                        5 -> stringResource(R.string.onb_quiet_title)
                        6 -> stringResource(R.string.onb_voice_title)
                        else -> stringResource(R.string.onb_volume_title)
                    }
                    Sentence(lead, p.onWater, taps = listOf({ pickingTime = true }), style = BloomType.sentence.copy(fontSize = 35.sp))
                    when (step) {
                        1 -> Hint(stringResource(R.string.onb_welcome))
                        2 -> {
                            Hint(stringResource(R.string.onb_palette_text))
                            PaletteChoices(s.palette) { id -> c.settings.update { it.copy(palette = id) } }
                        }
                        3 -> WeekChoices(s.weekView) { v -> c.settings.update { it.copy(weekView = v) } }
                        4 -> HelloStep(s, c)
                        5 -> Hint(stringResource(R.string.onb_quiet_text))
                        6 -> {
                            VoiceChoices(s, c)
                            Hint(stringResource(R.string.onb_voice_text))
                        }
                        7 -> {
                            Hint(stringResource(R.string.onb_volume_text))
                            SoundControls(s, c)
                        }
                    }
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { TextAction(primary, ::onPrimary, p.light) }
            }
        }
    }
}

/** From before sunrise over the dawn to the clear morning, [t] from 0 to 1. */
private fun morningSky(p: BloomPalette, t: Float): Sky {
    val rings = p.dawn.rings.indices.map { i ->
        val early = lerp(p.dawn.rings[i], p.dusk.rings[i], 0.24f)
        if (t < 0.5f) lerp(early, p.dawn.rings[i], t * 2) else lerp(p.dawn.rings[i], p.day.rings[i], t * 2 - 1)
    }
    return p.dawn.copy(rings = rings, sun = lerp(p.dawn.sun, Color(0xFFFFDC98), t))
}

@Composable
private fun Hint(text: String) = Text(text, style = BloomType.body, color = LocalTones.current.soft)

/** The three palettes as little mornings, the way the icon looks. */
@Composable
fun PaletteChoices(selected: String, onPick: (String) -> Unit) {
    val t = LocalTones.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Palettes.all.forEach { option ->
            val on = option.id == selected
            Column(
                Modifier.clip(RoundedCornerShape(24.dp)).selectable(selected = on, role = Role.RadioButton) { onPick(option.id) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.border(3.dp, if (on) t.accent else Color.Transparent, CircleShape).padding(7.dp)) { LittleMorning(option, 88.dp) }
                Text(option.name, style = BloomType.row, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = t.text)
            }
        }
    }
}

@Composable
private fun LittleMorning(option: BloomPalette, size: Dp) {
    val sky = option.dawn
    Canvas(Modifier.size(size).clip(CircleShape)) {
        val u = this.size.width / 100f
        fun circle(x: Float, y: Float, r: Float, color: Color, alpha: Float = 1f) = drawCircle(color, r * u, Offset(x * u, y * u), alpha)
        drawRect(sky.rings[0])
        circle(50f, 60f, 52f, sky.rings[1])
        circle(50f, 60f, 40f, sky.rings[3])
        listOf(0f to -16f, 15.2f to -4.9f, -15.2f to -4.9f).forEach { (x, y) -> circle(50 + x * 1.25f, 60 + y * 1.25f, 15f, sky.petal, 0.8f) }
        circle(50f, 60f, 15f, sky.sun)
        drawRect(sky.water, Offset(0f, 60 * u), Size(100 * u, 40 * u))
        drawRoundRect(option.light, Offset(36 * u, 68 * u), Size(28 * u, 3 * u), CornerRadius(1.5f * u))
        drawRoundRect(option.light, Offset(42 * u, 75 * u), Size(16 * u, 3 * u), CornerRadius(1.5f * u), alpha = 0.6f)
    }
}

/** How the start screen shows the week. */
@Composable
fun WeekChoices(selected: WeekView, onPick: (WeekView) -> Unit) {
    val style = BloomType.choice.copy(fontSize = 26.sp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ChoiceRow(stringResource(R.string.week_as_sentence), stringResource(R.string.week_as_sentence_note), selected == WeekView.Sentence, { onPick(WeekView.Sentence) }, style = style)
        ChoiceRow(stringResource(R.string.week_as_lights), stringResource(R.string.week_as_lights_note), selected == WeekView.Lights, { onPick(WeekView.Lights) }, style = style)
        ChoiceRow(stringResource(R.string.week_hidden), stringResource(R.string.week_hidden_note), selected == WeekView.Hidden, { onPick(WeekView.Hidden) }, style = style)
    }
}

@Composable
private fun HelloStep(s: Settings, c: AppContainer) {
    val p = LocalPalette.current
    Hint(stringResource(R.string.onb_hello_text))
    DayPicker(s.reminderDays, { days -> c.settings.update { it.copy(reminderDays = days) } })
    // Preview of the notification
    Column(Modifier.fillMaxWidth().background(p.onWater, RoundedCornerShape(22.dp)).padding(horizontal = 18.dp, vertical = 14.dp)) {
        Text(stringArrayResource(R.array.reminder_titles).first(), style = BloomType.body, fontWeight = FontWeight.Bold, color = p.ink)
        Text(stringArrayResource(R.array.reminder_texts).first(), style = BloomType.small, color = p.ink)
    }
}

/** Voice choice (Q91): both voices with the same short line, a tap chooses and plays. */
@Composable
fun VoiceChoices(s: Settings, c: AppContainer) {
    val t = LocalTones.current
    var playing by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(playing) {
        if (playing != null) {
            delay(400)
            while (c.voice.isSpeaking) delay(200)
            playing = null
        }
    }
    fun play(id: String) {
        if (playing == id) {
            c.soundCheck.stopVoice()
            playing = null
            return
        }
        playing = id
        c.soundCheck.voice(id, s.voiceVolume, s.gongVolume, line = "voice_pick")
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf("bella" to R.string.voice_bella, "nicole" to R.string.voice_nicole).forEach { (id, label) ->
            val on = s.voice == id
            val name = stringResource(label)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).selectable(selected = on, role = Role.RadioButton) {
                    c.settings.update { it.copy(voice = id) }
                    play(id)
                },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PlayButton(playing == id, stringResource(if (playing == id) R.string.stop_sample else R.string.play_sample, name), { play(id) }, strong = on)
                Text(name, style = BloomType.choice.copy(fontSize = 28.sp), fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, color = t.text)
                if (on) Text(stringResource(R.string.voice_guides_you), style = BloomType.small, color = t.soft)
            }
        }
    }
}

/** Samples and sliders for voice and gong. Values are saved when a slider is let go. */
@Composable
fun SoundControls(s: Settings, c: AppContainer) {
    var voiceVol by remember { mutableFloatStateOf(s.voiceVolume) }
    var gongVol by remember { mutableFloatStateOf(s.gongVolume) }
    var playing by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(playing) {
        when (playing) {
            "voice" -> {
                delay(400)
                while (c.voice.isSpeaking) delay(200)
                playing = null
            }
            "gong" -> {
                delay(4_500)
                playing = null
            }
        }
    }

    fun play(kind: String) {
        if (playing == kind) {
            c.soundCheck.stopVoice()
            playing = null
            return
        }
        playing = kind
        if (kind == "voice") c.soundCheck.voice(s.voice, voiceVol, gongVol) else c.soundCheck.gong(voiceVol, gongVol)
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Volume(
            stringResource(R.string.voice), stringResource(R.string.voice_volume), stringResource(R.string.voice_hint), playing == "voice", { play("voice") },
            voiceVol, { voiceVol = it; c.soundCheck.adjust(voiceVol, gongVol) }, { c.settings.update { it.copy(voiceVolume = voiceVol) } },
        )
        Volume(
            stringResource(R.string.gong), stringResource(R.string.gong_volume), stringResource(R.string.gong_hint), playing == "gong", { play("gong") },
            gongVol, { gongVol = it; c.soundCheck.adjust(voiceVol, gongVol) }, { c.settings.update { it.copy(gongVolume = gongVol) } },
        )
    }
}

@Composable
private fun Volume(
    name: String, sliderLabel: String, hint: String, playing: Boolean, onPlay: () -> Unit,
    value: Float, onChange: (Float) -> Unit, onDone: () -> Unit,
) {
    val t = LocalTones.current
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(name, style = BloomType.button.copy(fontSize = 23.sp), color = t.text, modifier = Modifier.weight(1f))
            RoundButton(
                if (playing) GlyphKind.Pause else GlyphKind.Play,
                stringResource(if (playing) R.string.stop_sample else R.string.play_sample, name.lowercase()), onPlay, t.accent,
            )
        }
        BloomSlider(value, onChange, sliderLabel, onDone = onDone)
        Text(hint, style = BloomType.small, color = t.soft)
    }
}
