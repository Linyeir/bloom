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
 * Everything a session changes on the device and restores afterwards: quiet mode (Q32, Q37),
 * media volume (Q42), audio focus and a wake lock for the locked screen.
 *
 * The previous state is noted in SharedPreferences. If the process dies in the middle of a session,
 * [recover] cleans up on the next app start.
 */
class SessionEnvironment(private val context: Context) {
    private val prefs = context.getSharedPreferences("session_env", Context.MODE_PRIVATE)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val power = context.getSystemService(PowerManager::class.java)

    private var focusRequest: AudioFocusRequest? = null
    private var hasFocus = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var appliedVolume = -1

    val attributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    /** May the app switch quiet mode? (Do Not Disturb access) */
    val hasQuietAccess: Boolean get() = notifications.isNotificationPolicyAccessGranted

    // ---------- Volume (Q42) ----------

    /** Sets the media volume to [level] (0..1) and remembers the previous one. */
    fun applyVolume(level: Float) {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val before = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (!prefs.contains(KEY_VOLUME)) prefs.edit(commit = true) { putInt(KEY_VOLUME, before) }
        val target = (level.coerceIn(0f, 1f) * max).roundToInt().coerceIn(1, max)
        runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
        appliedVolume = target
    }

    /**
     * Restores the previous volume. If the user changed the volume during the session, the new value is
     * returned as a share, so it can be saved for next time.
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

    // ---------- Quiet mode (Q37) ----------

    /**
     * Turns on Bloom's own Do Not Disturb rule: priority mode that only lets media and alarms through (no
     * calls, not even repeat callers, no messages or system sounds). Alarms always ring, so nobody misses one. An own rule rather than
     * setInterruptionFilter, because Android restores the previous state by itself when the rule ends,
     * and from Android 15 on setInterruptionFilter behaves like that anyway.
     */
    fun quietOn() {
        if (!hasQuietAccess) return
        val id = ruleId() ?: return
        prefs.edit(commit = true) { putBoolean(KEY_QUIET, true) }
        runCatching { notifications.setAutomaticZenRuleState(id, Condition(CONDITION, "Bloom", Condition.STATE_TRUE)) }
            .onFailure { Log.w(TAG, "Quiet mode not turned on", it) }
    }

    fun quietOff() {
        if (!prefs.getBoolean(KEY_QUIET, false)) return
        prefs.edit(commit = true) { remove(KEY_QUIET) }
        if (!hasQuietAccess) return
        val id = prefs.getString(KEY_RULE, null) ?: return
        runCatching { notifications.setAutomaticZenRuleState(id, Condition(CONDITION, "Bloom", Condition.STATE_FALSE)) }
            .onFailure { Log.w(TAG, "Quiet mode not turned off", it) }
    }

    private fun ruleId(): String? {
        val policy = ZenPolicy.Builder()
            .disallowAllSounds()
            .allowMedia(true)
            .allowAlarms(true)
            .build()
        prefs.getString(KEY_RULE, null)?.let { id ->
            val existing = runCatching { notifications.getAutomaticZenRule(id) }.getOrNull() ?: return@let
            // A rule from an older version still holds alarms back. Updated once, so later changes the user
            // makes to the rule in the Android settings stay.
            if (prefs.getInt(KEY_POLICY, 0) < POLICY_VERSION) {
                existing.zenPolicy = policy
                runCatching { notifications.updateAutomaticZenRule(id, existing) }
                    .onSuccess { updated -> if (updated) prefs.edit(commit = true) { putInt(KEY_POLICY, POLICY_VERSION) } }
                    .onFailure { Log.w(TAG, "Do Not Disturb rule not updated", it) }
            }
            return id
        }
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
            .onFailure { Log.w(TAG, "Do Not Disturb rule not created", it) }
            .getOrNull()
            ?.also {
                prefs.edit(commit = true) {
                    putString(KEY_RULE, it)
                    putInt(KEY_POLICY, POLICY_VERSION)
                }
            }
    }

    // ---------- Audio focus ----------

    /** [onLoss] when focus is lost (for example another media app starts), [onGain] when it comes back. */
    fun requestFocus(onLoss: (transient: Boolean) -> Unit, onGain: () -> Unit) {
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener { change ->
                when (change) {
                    AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> hasFocus = false
                    AudioManager.AUDIOFOCUS_GAIN -> hasFocus = true
                }
                when (change) {
                    AudioManager.AUDIOFOCUS_LOSS -> onLoss(false)
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> onLoss(true)
                    AudioManager.AUDIOFOCUS_GAIN -> onGain()
                }
            }
            .build()
        focusRequest = request
        hasFocus = audio.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    /**
     * Before resuming: asks for focus again if another app took it, so that app stops playing.
     * Returns false when Android refuses, for example during a call.
     */
    fun regainFocus(): Boolean {
        val request = focusRequest ?: return true
        if (!hasFocus) hasFocus = audio.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return hasFocus
    }

    fun abandonFocus() {
        focusRequest?.let { audio.abandonAudioFocusRequest(it) }
        focusRequest = null
        hasFocus = false
    }

    // ---------- Wake Lock ----------

    /** Keeps the CPU awake, so lines arrive on time with the screen locked. */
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

    /** At app start: clean up after a session that was cut off. */
    fun recover() {
        quietOff()
        if (prefs.contains(KEY_VOLUME)) restoreVolume()
    }

    private companion object {
        const val TAG = "SessionEnvironment"
        const val KEY_VOLUME = "volume_before"
        const val KEY_QUIET = "quiet_active"
        const val KEY_RULE = "zen_rule_id"
        const val KEY_POLICY = "zen_policy_version"

        /** Raise when the policy in [ruleId] changes, so existing rules are updated. */
        const val POLICY_VERSION = 1
        val CONDITION: Uri = Uri.parse("condition://net.linyeir.bloom/session")
    }
}
