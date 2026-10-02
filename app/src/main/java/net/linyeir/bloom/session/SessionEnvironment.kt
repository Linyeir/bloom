package net.linyeir.bloom.session

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.PowerManager
import android.service.notification.Condition
import android.service.notification.ZenPolicy
import android.util.Log
import androidx.core.content.edit
import net.linyeir.bloom.MainActivity
import kotlin.math.roundToInt

/**
 * Alles, was eine Session am Gerät verändert und danach zurückstellt:
 * Ruhemodus (Q32, Q37), Medienlautstärke (Q42), Audiofokus und ein Wake Lock für den gesperrten Bildschirm.
 *
 * Der vorherige Zustand wird in SharedPreferences vermerkt. Stirbt der Prozess mitten in einer Session,
 * räumt [recover] beim nächsten App-Start auf.
 */
class SessionEnvironment(private val context: Context) {
    private val prefs = context.getSharedPreferences("session_env", Context.MODE_PRIVATE)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val power = context.getSystemService(PowerManager::class.java)

    private var focusRequest: AudioFocusRequest? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var appliedVolume = -1

    val attributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    /** Darf die App den Ruhemodus schalten? (Berechtigung „Bitte nicht stören“-Zugriff) */
    val hasQuietAccess: Boolean get() = notifications.isNotificationPolicyAccessGranted

    // ---------- Lautstärke (Q42) ----------

    /** Setzt die Medienlautstärke auf [level] (0..1) und merkt sich die vorherige. */
    fun applyVolume(level: Float) {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val before = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (!prefs.contains(KEY_VOLUME)) prefs.edit(commit = true) { putInt(KEY_VOLUME, before) }
        val target = (level.coerceIn(0f, 1f) * max).roundToInt().coerceIn(1, max)
        runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
        appliedVolume = target
    }

    /**
     * Stellt die vorherige Lautstärke wieder her. Hat die Nutzerin während der Session nachgeregelt,
     * wird der neue Wert als Anteil zurückgegeben, damit er fürs nächste Mal gespeichert werden kann.
     */
    fun restoreVolume(): Float? {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val now = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val adjusted = if (appliedVolume > 0 && now != appliedVolume && now > 0) now.toFloat() / max else null
        val before = prefs.getInt(KEY_VOLUME, -1)
        if (before >= 0) runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, before, 0) }
        prefs.edit(commit = true) { remove(KEY_VOLUME) }
        appliedVolume = -1
        return adjusted
    }

    // ---------- Ruhemodus (Q37) ----------

    /**
     * Schaltet eine eigene Zen-Regel „Bloom“ ein: Priority-Modus, der nur Medien durchlässt
     * (keine Anrufe, auch keine Wiederholungsanrufer, keine Nachrichten, Wecker oder Systemtöne).
     * Eine eigene Regel statt setInterruptionFilter: Android stellt beim Abschalten den vorherigen Zustand
     * selbst wieder her, und ab Android 15 verhält sich setInterruptionFilter ohnehin so.
     */
    fun quietOn() {
        if (!hasQuietAccess) return
        val id = ruleId() ?: return
        prefs.edit(commit = true) { putBoolean(KEY_QUIET, true) }
        runCatching { notifications.setAutomaticZenRuleState(id, Condition(CONDITION, "Bloom", Condition.STATE_TRUE)) }
            .onFailure { Log.w(TAG, "Ruhemodus nicht eingeschaltet", it) }
    }

    fun quietOff() {
        if (!prefs.getBoolean(KEY_QUIET, false)) return
        prefs.edit(commit = true) { remove(KEY_QUIET) }
        if (!hasQuietAccess) return
        val id = prefs.getString(KEY_RULE, null) ?: return
        runCatching { notifications.setAutomaticZenRuleState(id, Condition(CONDITION, "Bloom", Condition.STATE_FALSE)) }
            .onFailure { Log.w(TAG, "Ruhemodus nicht ausgeschaltet", it) }
    }

    private fun ruleId(): String? {
        prefs.getString(KEY_RULE, null)?.let { id ->
            if (runCatching { notifications.getAutomaticZenRule(id) }.getOrNull() != null) return id
        }
        val policy = ZenPolicy.Builder()
            .disallowAllSounds()
            .allowMedia(true)
            .build()
        val rule = AutomaticZenRule(
            "Bloom",
            null,
            ComponentName(context, MainActivity::class.java),
            CONDITION,
            policy,
            NotificationManager.INTERRUPTION_FILTER_PRIORITY,
            true,
        )
        return runCatching { notifications.addAutomaticZenRule(rule) }
            .onFailure { Log.w(TAG, "Zen-Regel nicht angelegt", it) }
            .getOrNull()
            ?.also { prefs.edit(commit = true) { putString(KEY_RULE, it) } }
    }

    // ---------- Audiofokus ----------

    /** [onLoss] bei Verlust (z. B. andere Medien-App startet), [onGain] wenn der Fokus zurückkommt. */
    fun requestFocus(onLoss: (transient: Boolean) -> Unit, onGain: () -> Unit) {
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener { change ->
                when (change) {
                    AudioManager.AUDIOFOCUS_LOSS -> onLoss(false)
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> onLoss(true)
                    AudioManager.AUDIOFOCUS_GAIN -> onGain()
                }
            }
            .build()
        focusRequest = request
        audio.requestAudioFocus(request)
    }

    fun abandonFocus() {
        focusRequest?.let { audio.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    // ---------- Wake Lock ----------

    /** Hält die CPU wach, damit Ansagen auch bei gesperrtem Bildschirm pünktlich kommen. */
    fun holdAwake(forMs: Long) {
        releaseAwake()
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "bloom:session").apply {
            setReferenceCounted(false)
            acquire(forMs.coerceAtLeast(60_000))
        }
    }

    fun releaseAwake() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
    }

    /** Beim App-Start: Reste einer abgebrochenen Session aufräumen. */
    fun recover() {
        quietOff()
        if (prefs.contains(KEY_VOLUME)) restoreVolume()
    }

    private companion object {
        const val TAG = "SessionEnvironment"
        const val KEY_VOLUME = "volume_before"
        const val KEY_QUIET = "quiet_active"
        const val KEY_RULE = "zen_rule_id"
        val CONDITION: Uri = Uri.parse("condition://net.linyeir.bloom/session")
    }
}
