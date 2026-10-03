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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import net.linyeir.bloom.AppContainer
import net.linyeir.bloom.R
import net.linyeir.bloom.settings.DotState
import net.linyeir.bloom.settings.Settings
import net.linyeir.bloom.ui.theme.BloomPalette
import net.linyeir.bloom.ui.theme.BloomType
import net.linyeir.bloom.ui.theme.LocalPalette
import net.linyeir.bloom.ui.theme.Palettes

private const val STEPS = 7

/** Onboarding in seven steps (Q39, Q57, Q100). Everything can be changed later in the settings. */
@Composable
fun OnboardingScreen(c: AppContainer, s: Settings) {
    val p = LocalPalette.current
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(1) }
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

    Column(
        Modifier.fillMaxSize().background(p.bg).systemBarsPadding().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        TopBar(step, onBack = { step-- }, onSkip = ::onSkip)
        Column(
            Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
            horizontalAlignment = if (step == 1) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            when (step) {
                1 -> Welcome()
                2 -> PaletteStep(s.palette) { id -> c.settings.update { it.copy(palette = id) } }
                3 -> DotsStep(s.showDots) { on -> c.settings.update { it.copy(showDots = on) } }
                4 -> HelloStep(s, c)
                5 -> QuietStep()
                6 -> VoiceStep(s, c)
                7 -> VolumeStep(s, c)
            }
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            ArrowTextButton(primary, ::onPrimary)
        }
    }
}

@Composable
private fun TopBar(step: Int, onBack: () -> Unit, onSkip: () -> Unit) {
    val p = LocalPalette.current
    val stepLabel = stringResource(R.string.onb_step, step, STEPS)
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(64.dp)) {
            if (step > 1) {
                val back = stringResource(R.string.back)
                IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = back }) {
                    Glyph(GlyphKind.Back, p.ink, 22.dp)
                }
            }
        }
        Row(
            Modifier.weight(1f).semantics { contentDescription = stepLabel },
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            (1..STEPS).forEach { i ->
                Box(
                    Modifier
                        .size(width = if (i == step) 22.dp else 8.dp, height = 8.dp)
                        .background(if (i <= step) p.strong else p.line, RoundedCornerShape(4.dp)),
                )
            }
        }
        Box(Modifier.width(64.dp), contentAlignment = Alignment.CenterEnd) {
            if (step < STEPS) {
                TextButton(onClick = onSkip) {
                    Text(stringResource(R.string.skip), style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.07f), color = p.muted)
                }
            }
        }
    }
}

@Composable
private fun Heading(title: String, text: String? = null) {
    val p = LocalPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = BloomType.title, color = p.ink)
        text?.let { Text(it, style = BloomType.body, color = p.muted) }
    }
}

@Composable
private fun ColumnScope.Welcome() {
    val p = LocalPalette.current
    BloomFlower(168.dp)
    Text(stringResource(R.string.app_name), style = BloomType.display.copy(fontSize = BloomType.display.fontSize * 1.22f), color = p.ink)
    Text(
        stringResource(R.string.onb_welcome),
        style = BloomType.body.copy(fontSize = BloomType.body.fontSize * 1.06f),
        color = p.muted, textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = 300.dp),
    )
}

/** Palette choice with a live preview: the whole row takes the tint when chosen (Q57). */
@Composable
private fun PaletteStep(selected: String, onPick: (String) -> Unit) {
    Heading(stringResource(R.string.onb_palette_title), stringResource(R.string.onb_palette_text))
    PaletteChoices(selected, onPick)
}

@Composable
fun PaletteChoices(selected: String, onPick: (String) -> Unit) {
    val p = LocalPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Palettes.all.forEach { option ->
            val on = option.id == selected
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(if (on) option.t1 else Color.Transparent)
                    .selectable(selected = on, role = Role.RadioButton) { onPick(option.id) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PaletteIcon(option)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(option.name, style = BloomType.cardTitle.copy(fontSize = BloomType.cardTitle.fontSize * 0.9f), color = p.ink)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(option.t2, option.a2, option.a3).forEach { col ->
                            Box(Modifier.size(18.dp).background(col, CircleShape))
                        }
                    }
                }
            }
        }
    }
}

/** Small app icon in the given palette. */
@Composable
private fun PaletteIcon(option: BloomPalette) {
    Box(Modifier.size(56.dp).background(option.bg, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalPalette provides option) { BloomFlower(56.dp) }
    }
}

@Composable
private fun DotsStep(on: Boolean, onPick: (Boolean) -> Unit) {
    Heading(stringResource(R.string.onb_dots_title))
    val preview = listOf(DotState.Done, DotState.Done, DotState.Open, DotState.Done, DotState.Today, DotState.Open, DotState.Open)
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        preview.forEachIndexed { i, state ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DotCircle(if (on) state else DotState.Open)
                Text("MTWTFSS"[i].toString(), style = BloomType.overline, color = p.muted)
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ChoiceButton(stringResource(R.string.onb_dots_yes), on, { onPick(true) })
        ChoiceButton(stringResource(R.string.onb_dots_no), !on, { onPick(false) })
    }
}

@Composable
private fun HelloStep(s: Settings, c: AppContainer) {
    val p = LocalPalette.current
    Heading(stringResource(R.string.onb_hello_title), stringResource(R.string.onb_hello_text))
    // Preview of the notification
    Row(
        Modifier.fillMaxWidth().background(p.card, RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MonoFlower(28.dp)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Bloom · %d:%02d".format(s.reminderMinutes / 60, s.reminderMinutes % 60), style = BloomType.overline.copy(letterSpacing = BloomType.body.letterSpacing), color = p.muted)
            Text(stringArrayResource(R.array.reminder_titles).first(), style = BloomType.label, color = p.ink)
            Text(stringArrayResource(R.array.reminder_texts).first(), style = BloomType.body.copy(fontSize = BloomType.body.fontSize * 0.88f), color = p.muted)
            Text(stringResource(R.string.begin), style = BloomType.label, color = p.strong, modifier = Modifier.padding(top = 6.dp))
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.time), style = BloomType.body, color = p.ink)
        TimeField(s.reminderMinutes, { m -> c.settings.update { it.copy(reminderMinutes = m) } })
    }
    DayPicker(s.reminderDays, { days -> c.settings.update { it.copy(reminderDays = days) } })
}

/** Single-colour little flower, as in the notification. */
@Composable
private fun MonoFlower(size: androidx.compose.ui.unit.Dp) {
    val p = LocalPalette.current
    Canvas(Modifier.size(size)) {
        val u = this.size.width / 108f
        drawCircle(p.muted, 12 * u, Offset(69.2f * u, 61.1f * u))
        drawCircle(p.muted, 12 * u, Offset(38.8f * u, 61.1f * u))
        drawCircle(p.ink, 12 * u, Offset(54f * u, 50f * u))
        drawRect(p.card, Offset(10 * u, 70 * u), androidx.compose.ui.geometry.Size(88 * u, 30 * u))
        drawLine(p.ink, Offset(22 * u, 70 * u), Offset(86 * u, 70 * u), 6 * u, androidx.compose.ui.graphics.StrokeCap.Round)
    }
}

@Composable
private fun QuietStep() {
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(140.dp)) {
            val u = size.width / 140f
            drawCircle(p.a3, 62 * u, Offset(70 * u, 70 * u))
            val moon = androidx.compose.ui.graphics.Path().apply {
                // Crescent from two circles
                addOval(androidx.compose.ui.geometry.Rect(Offset(64 * u, 72 * u), 34 * u))
            }
            val cut = androidx.compose.ui.graphics.Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(Offset(82 * u, 60 * u), 30 * u))
            }
            val crescent = androidx.compose.ui.graphics.Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, moon, cut)
            drawPath(crescent, p.t2)
            drawPath(crescent, p.strong, style = androidx.compose.ui.graphics.drawscope.Stroke(3 * u))
            drawCircle(p.strong, 3 * u, Offset(46 * u, 44 * u))
            drawCircle(p.strong, 2.5f * u, Offset(106 * u, 60 * u))
            drawCircle(p.strong, 2 * u, Offset(36 * u, 92 * u))
        }
    }
    Heading(stringResource(R.string.onb_quiet_title), stringResource(R.string.onb_quiet_text))
}

@Composable
private fun VolumeStep(s: Settings, c: AppContainer) {
    Heading(stringResource(R.string.onb_volume_title), stringResource(R.string.onb_volume_text))
    SoundControls(s, c, showVoiceChoice = false)
}

/** Voice choice (Q91): both voices with the same short line, a tap chooses and plays. */
@Composable
private fun VoiceStep(s: Settings, c: AppContainer) {
    Heading(stringResource(R.string.onb_voice_title), stringResource(R.string.onb_voice_text))
    VoiceChoices(s, c)
}

@Composable
fun VoiceChoices(s: Settings, c: AppContainer) {
    val p = LocalPalette.current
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
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(if (on) p.t1 else Color.Transparent)
                    .selectable(selected = on, role = Role.RadioButton) {
                        c.settings.update { it.copy(voice = id) }
                        play(id)
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PlayButton(
                    playing == id,
                    stringResource(if (playing == id) R.string.stop_sample else R.string.play_sample, name),
                    { play(id) },
                )
                Text(name, style = BloomType.cardTitle.copy(fontSize = BloomType.cardTitle.fontSize * 0.9f), color = p.ink, modifier = Modifier.weight(1f))
            }
        }
    }
}

/**
 * Voice choice, samples and sliders for voice and gong (onboarding step 7 and settings).
 * Values are saved when a slider is let go.
 */
@Composable
fun SoundControls(s: Settings, c: AppContainer, showVoiceChoice: Boolean = true) {
    val p = LocalPalette.current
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

    val voiceName = stringResource(R.string.voice)
    val gongName = stringResource(R.string.gong)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(voiceName, style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.ink)
        if (showVoiceChoice) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("bella" to R.string.voice_bella, "nicole" to R.string.voice_nicole).forEach { (id, label) ->
                    ChoiceButton(
                        stringResource(label), s.voice == id,
                        onClick = {
                            c.settings.update { it.copy(voice = id) }
                            playing = "voice"
                            c.soundCheck.voice(id, voiceVol, gongVol)
                        },
                        modifier = Modifier.weight(1f), height = 44,
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            PlayButton(
                playing == "voice",
                stringResource(if (playing == "voice") R.string.stop_sample else R.string.play_sample, voiceName.lowercase()),
                { play("voice") },
            )
            BloomSlider(
                voiceVol,
                { voiceVol = it; c.soundCheck.adjust(voiceVol, gongVol) },
                stringResource(R.string.voice_volume),
                Modifier.weight(1f),
                onDone = { c.settings.update { it.copy(voiceVolume = voiceVol) } },
            )
        }
        Text(stringResource(R.string.voice_hint), style = BloomType.body.copy(fontSize = BloomType.body.fontSize * 0.88f), color = p.muted)
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(gongName, style = BloomType.label.copy(fontSize = BloomType.label.fontSize * 1.13f), color = p.ink)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            PlayButton(
                playing == "gong",
                stringResource(if (playing == "gong") R.string.stop_sample else R.string.play_sample, gongName.lowercase()),
                { play("gong") },
            )
            BloomSlider(
                gongVol,
                { gongVol = it; c.soundCheck.adjust(voiceVol, gongVol) },
                stringResource(R.string.gong_volume),
                Modifier.weight(1f),
                onDone = { c.settings.update { it.copy(gongVolume = gongVol) } },
            )
        }
        Text(stringResource(R.string.gong_hint), style = BloomType.body.copy(fontSize = BloomType.body.fontSize * 0.88f), color = p.muted)
    }
}
