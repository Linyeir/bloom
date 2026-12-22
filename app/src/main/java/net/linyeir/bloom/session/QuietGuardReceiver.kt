package net.linyeir.bloom.session

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import net.linyeir.bloom.BloomApplication

/**
 * Makes sure quiet mode never outlives the session. While quiet mode is on, a system alarm calls this
 * every few minutes. If Android killed Bloom in the meantime, the call starts the process again and
 * [SessionEnvironment.recover] turns quiet mode off, so the next morning alarm rings.
 */
class QuietGuardReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        (context.applicationContext as BloomApplication).container.session.environment.onGuard()
    }
}
