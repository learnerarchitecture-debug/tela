package app.tela.sms.telephony

import android.content.Context
import app.tela.sms.data.AdaptiveShieldProfile
import app.tela.sms.data.ShieldFeedback
import app.tela.sms.security.SecureStore

/**
 * On-device persistence for Shield's adaptive profile. The profile is encrypted at
 * rest in [SecureStore] (Android Keystore AES-256-GCM) and stays on this phone.
 * Only token weights and feedback counters are stored — never message bodies.
 */
object ShieldLearning {

    private const val KEY_PROFILE = "shield_learning_profile_v1"

    @Synchronized
    fun load(context: Context): AdaptiveShieldProfile =
        runCatching {
            AdaptiveShieldProfile.decode(SecureStore.getString(context, KEY_PROFILE))
        }.getOrElse { AdaptiveShieldProfile.EMPTY }

    @Synchronized
    fun recordFeedback(
        context: Context,
        sender: String,
        feedback: ShieldFeedback,
        body: String? = null,
    ): AdaptiveShieldProfile {
        val updated = load(context).withFeedback(sender, feedback, body)
        save(context, updated)
        return updated
    }

    @Synchronized
    private fun save(context: Context, profile: AdaptiveShieldProfile) {
        SecureStore.putString(context, KEY_PROFILE, profile.encode())
    }

    @Synchronized
    fun reset(context: Context) {
        SecureStore.remove(context, KEY_PROFILE)
    }

    fun stats(context: Context): AdaptiveShieldProfile.Stats = load(context).stats()
}
