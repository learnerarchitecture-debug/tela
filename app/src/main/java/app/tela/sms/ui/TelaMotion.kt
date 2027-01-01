package app.tela.sms.ui

import android.content.Context
import android.provider.Settings

/**
 * Respects the system "Remove animations" accessibility setting: when the
 * animator duration scale is 0, Tela's screen transitions become instant
 * instead of sliding or fading. Read fresh on every screen build so toggling
 * the setting in Android takes effect without restarting Tela.
 */
object TelaMotion {

    fun animationsDisabled(context: Context): Boolean = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) <= 0f
    }.getOrDefault(false)
}