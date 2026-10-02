package net.linyeir.bloom

import android.app.NotificationManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.linyeir.bloom.reminder.ReminderReceiver
import net.linyeir.bloom.settings.Settings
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
        enableEdgeToEdge()
        setContent { BloomApp(container) }
        if (savedInstanceState == null) handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** „Begin“ aus der Erinnerung startet direkt das Standardprogramm (Q55). */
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
        // Bis die Einstellungen geladen sind, nur der Hintergrund (kein Aufblitzen des Onboardings).
        if (current == null) {
            Box(Modifier.fillMaxSize().background(Palettes.byId("lavender").bg))
        } else {
            BloomContent(c, current)
        }
    }
}

@Composable
private fun BloomContent(c: AppContainer, s: Settings) {
    val sessionUi by c.session.ui.collectAsStateWithLifecycle()
    val ui = sessionUi
    when {
        !s.onboarded -> OnboardingScreen(c, s)
        ui == null -> Home(c, s)
        ui.finished -> DoneScreen(funFact = null) { c.session.stop() }
        else -> {
            BackHandler { c.session.end() }
            SessionScreen(
                ui = ui,
                keepScreenOn = s.keepScreenOn,
                onTogglePause = { c.session.togglePause() },
                onNext = { c.session.next() },
                onPrevious = { c.session.previous() },
                onEnd = { c.session.end() },
            )
        }
    }
}

@Composable
private fun Home(c: AppContainer, s: Settings) {
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val programs = remember { c.content.programIds.map { c.content.program(it) } }
    if (showSettings) {
        BackHandler { showSettings = false }
        SettingsScreen(c, s, programs, onBack = { showSettings = false })
    } else {
        StartScreen(
            programs = programs,
            settings = s,
            onSettings = { showSettings = true },
            onBegin = { programId, variantId -> c.session.start(programId, variantId) },
        )
    }
}
